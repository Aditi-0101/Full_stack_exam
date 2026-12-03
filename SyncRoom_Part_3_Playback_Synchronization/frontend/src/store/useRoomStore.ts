import { create } from 'zustand';
import type { PlaybackDiagnostics } from '../audio/AudioPlaybackEngine';
import type { WsConnectionState } from '../realtime/StompRoomClient';
import type {
  MemberDto,
  PlaybackEventDto,
  PresenceEventDto,
  QueueItemDto,
  RoomDto,
  RoomSnapshotDto,
  VoteStatusDto,
} from '../types/api';

interface RoomState {
  room: RoomDto | null;
  members: MemberDto[];
  queue: QueueItemDto[];
  playback: PlaybackEventDto | null;
  voteStatus: VoteStatusDto | null;
  wsState: WsConnectionState;
  diagnostics: PlaybackDiagnostics | null;
  bannerMessage: string | null;
  roomClosedReason: string | null;

  applySnapshot: (snapshot: RoomSnapshotDto) => void;
  setPlayback: (event: PlaybackEventDto) => void;
  setQueue: (queue: QueueItemDto[]) => void;
  setMembers: (members: MemberDto[]) => void;
  applyPresenceEvent: (event: PresenceEventDto) => void;
  setVoteStatus: (voteStatus: VoteStatusDto) => void;
  setWsState: (state: WsConnectionState) => void;
  setDiagnostics: (diag: PlaybackDiagnostics) => void;
  setBannerMessage: (msg: string | null) => void;
  setRoomClosedReason: (reason: string | null) => void;
  reset: () => void;
}

export const useRoomStore = create<RoomState>((set) => ({
  room: null,
  members: [],
  queue: [],
  playback: null,
  voteStatus: null,
  wsState: 'DISCONNECTED',
  diagnostics: null,
  bannerMessage: null,
  roomClosedReason: null,

  applySnapshot: (snapshot) =>
    set({
      room: snapshot.room,
      members: snapshot.members,
      queue: snapshot.queue,
      playback: snapshot.playback,
      voteStatus: snapshot.voteStatus,
      roomClosedReason: null,
    }),

  setPlayback: (event) =>
    set((state) => {
      if (state.playback && event.sequenceNumber <= state.playback.sequenceNumber) {
        return state;
      }
      return { playback: event };
    }),

  setQueue: (queue) => set({ queue }),

  setMembers: (members) => set({ members }),

  applyPresenceEvent: (event) =>
    set((state) => {
      let nextMembers = [...state.members];
      const idx = nextMembers.findIndex((m) => m.userId === event.userId);
      if (event.eventType === 'LEFT' || event.eventType === 'REMOVED') {
        nextMembers = nextMembers.filter((m) => m.userId !== event.userId);
      } else if (idx >= 0) {
        nextMembers[idx] = {
          ...nextMembers[idx],
          role: event.role,
          connectionStatus: event.connectionStatus,
          lastActiveAt: new Date(event.serverTimestamp).toISOString(),
        };
      } else {
        nextMembers.push({
          id: event.userId,
          userId: event.userId,
          username: event.username,
          displayName: event.displayName,
          role: event.role,
          connectionStatus: event.connectionStatus,
          joinedAt: new Date(event.serverTimestamp).toISOString(),
          lastActiveAt: new Date(event.serverTimestamp).toISOString(),
        });
      }
      return {
        members: nextMembers,
        room: state.room ? { ...state.room, memberCount: event.memberCount } : null,
      };
    }),

  setVoteStatus: (voteStatus) => set({ voteStatus }),
  setWsState: (wsState) => set({ wsState }),
  setDiagnostics: (diagnostics) => set({ diagnostics }),
  setBannerMessage: (bannerMessage) => set({ bannerMessage }),
  setRoomClosedReason: (roomClosedReason) => set({ roomClosedReason }),
  reset: () =>
    set({
      room: null,
      members: [],
      queue: [],
      playback: null,
      voteStatus: null,
      wsState: 'DISCONNECTED',
      diagnostics: null,
      bannerMessage: null,
      roomClosedReason: null,
    }),
}));
