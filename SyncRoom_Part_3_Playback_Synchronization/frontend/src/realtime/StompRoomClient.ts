import { Client, type IMessage, type StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import type {
  ClockSyncPong,
  HostChangedEventDto,
  PlaybackEventDto,
  PresenceEventDto,
  QueueItemDto,
  VoteStatusDto,
} from '../types/api';
import { ClockSyncEstimator } from '../audio/ClockSyncEstimator';

export type WsConnectionState = 'DISCONNECTED' | 'CONNECTING' | 'CONNECTED' | 'RECONNECTING';

export interface RoomRealtimeCallbacks {
  onConnectionStateChange: (state: WsConnectionState) => void;
  onPlaybackEvent: (event: PlaybackEventDto) => void;
  onQueueUpdate: (queue: QueueItemDto[]) => void;
  onPresenceEvent: (presence: PresenceEventDto) => void;
  onVoteUpdate: (voteStatus: VoteStatusDto) => void;
  onHostChanged: (event: HostChangedEventDto) => void;
  onRoomClosed: (reason: string) => void;
  onRoomSettingsUpdated: () => void;
  onClockSyncUpdated: (offsetMs: number, rttMs: number) => void;
  onError: (message: string) => void;
  onReconnect: () => void;
}

const WS_URL = (import.meta.env.VITE_WS_URL as string | undefined) || '/ws';

export class StompRoomClient {
  private client: Client | null = null;
  private subscriptions: StompSubscription[] = [];
  private clockSyncTimer: number | null = null;
  private hasConnectedOnce = false;
  private isBufferingSnapshot = false;
  private bufferedPlaybackEvents: PlaybackEventDto[] = [];

  private readonly roomId: number;
  private readonly token: string;
  private readonly clockSync: ClockSyncEstimator;
  private readonly callbacks: RoomRealtimeCallbacks;

  constructor(
    roomId: number,
    token: string,
    clockSync: ClockSyncEstimator,
    callbacks: RoomRealtimeCallbacks
  ) {
    this.roomId = roomId;
    this.token = token;
    this.clockSync = clockSync;
    this.callbacks = callbacks;
  }

  beginSnapshotBuffering(): void {
    this.isBufferingSnapshot = true;
    this.bufferedPlaybackEvents = [];
  }

  completeSnapshotBuffering(snapshotSequence: number): PlaybackEventDto[] {
    this.isBufferingSnapshot = false;
    const pending = this.bufferedPlaybackEvents
      .filter((ev) => ev.sequenceNumber > snapshotSequence)
      .sort((a, b) => a.sequenceNumber - b.sequenceNumber);
    this.bufferedPlaybackEvents = [];
    return pending;
  }

  connect(): void {
    if (this.client) return;
    this.callbacks.onConnectionStateChange('CONNECTING');

    const client = new Client({
      webSocketFactory: () => new SockJS(WS_URL),
      connectHeaders: {
        Authorization: `Bearer ${this.token}`,
      },
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      reconnectDelay: 2500,
      onConnect: () => {
        const isReconnect = this.hasConnectedOnce;
        this.hasConnectedOnce = true;
        this.callbacks.onConnectionStateChange('CONNECTED');
        this.subscribeAll();
        this.startClockSync();
        this.sendPresencePing(false);
        if (isReconnect) {
          this.callbacks.onReconnect();
        }
      },
      onWebSocketClose: () => {
        this.stopClockSync();
        if (this.client?.active) {
          this.callbacks.onConnectionStateChange('RECONNECTING');
        } else {
          this.callbacks.onConnectionStateChange('DISCONNECTED');
        }
      },
      onStompError: (frame) => {
        this.callbacks.onError(frame.headers['message'] || 'WebSocket STOMP error');
      },
    });

    this.client = client;
    client.activate();
  }

  disconnect(): void {
    this.stopClockSync();
    for (const sub of this.subscriptions) {
      try {
        sub.unsubscribe();
      } catch {
        // ignore unsubscribe during teardown
      }
    }
    this.subscriptions = [];
    if (this.client) {
      const c = this.client;
      this.client = null;
      void c.deactivate();
    }
    this.callbacks.onConnectionStateChange('DISCONNECTED');
  }

  sendPlaybackCommand(action: 'PLAY' | 'PAUSE' | 'SEEK' | 'SKIP' | 'SYNC_REQUEST', positionMs?: number, queueItemId?: number): void {
    this.publish(`/app/rooms/${this.roomId}/playback`, { action, positionMs, queueItemId });
  }

  sendPresencePing(requestSnapshot = false): void {
    this.publish(`/app/rooms/${this.roomId}/presence`, { requestSnapshot });
  }

  sendClockSyncBurst(samples = 5): void {
    for (let i = 0; i < samples; i++) {
      window.setTimeout(() => this.sendClockSyncPing(), i * 160);
    }
  }

  private sendClockSyncPing(): void {
    if (!this.client?.connected) return;
    this.publish(`/app/rooms/${this.roomId}/clock-sync`, { clientSendTimeMs: Date.now() });
  }

  private publish(destination: string, body: unknown): void {
    if (!this.client?.connected) return;
    this.client.publish({
      destination,
      body: JSON.stringify(body),
    });
  }

  private subscribeAll(): void {
    if (!this.client) return;
    this.subscriptions.forEach((s) => s.unsubscribe());
    this.subscriptions = [];

    this.subscriptions.push(
      this.client.subscribe(`/user/queue/clock-sync`, (msg: IMessage) => {
        const pong = JSON.parse(msg.body) as ClockSyncPong;
        this.clockSync.recordPong(pong, Date.now());
        this.callbacks.onClockSyncUpdated(this.clockSync.getOffsetMs(), this.clockSync.getRttMs());
      }),
      this.client.subscribe(`/user/queue/errors`, (msg: IMessage) => {
        const err = JSON.parse(msg.body) as { message?: string };
        if (err.message) this.callbacks.onError(err.message);
      }),
      this.client.subscribe(`/topic/rooms/${this.roomId}/playback`, (msg: IMessage) => {
        const event = JSON.parse(msg.body) as PlaybackEventDto;
        if (this.isBufferingSnapshot) {
          this.bufferedPlaybackEvents.push(event);
        } else {
          this.callbacks.onPlaybackEvent(event);
        }
      }),
      this.client.subscribe(`/topic/rooms/${this.roomId}/queue`, (msg: IMessage) => {
        const queue = JSON.parse(msg.body) as QueueItemDto[];
        this.callbacks.onQueueUpdate(queue);
      }),
      this.client.subscribe(`/topic/rooms/${this.roomId}/presence`, (msg: IMessage) => {
        const presence = JSON.parse(msg.body) as PresenceEventDto;
        this.callbacks.onPresenceEvent(presence);
      }),
      this.client.subscribe(`/topic/rooms/${this.roomId}/votes`, (msg: IMessage) => {
        const voteStatus = JSON.parse(msg.body) as VoteStatusDto;
        this.callbacks.onVoteUpdate(voteStatus);
      }),
      this.client.subscribe(`/topic/rooms/${this.roomId}`, (msg: IMessage) => {
        const payload = JSON.parse(msg.body) as Record<string, unknown>;
        if (payload.type === 'ROOM_CLOSED') {
          this.callbacks.onRoomClosed(String(payload.reason || 'Room closed'));
        } else if (payload.type === 'ROOM_SETTINGS_UPDATED') {
          this.callbacks.onRoomSettingsUpdated();
        } else if ('newHostId' in payload && 'previousHostId' in payload) {
          this.callbacks.onHostChanged(payload as unknown as HostChangedEventDto);
        }
      })
    );
  }

  private startClockSync(): void {
    this.stopClockSync();
    this.sendClockSyncBurst(5);
    this.clockSyncTimer = window.setInterval(() => {
      this.sendClockSyncPing();
    }, 10000);
  }

  private stopClockSync(): void {
    if (this.clockSyncTimer !== null) {
      window.clearInterval(this.clockSyncTimer);
      this.clockSyncTimer = null;
    }
  }
}
