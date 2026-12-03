import { describe, expect, it } from 'vitest';
import { ClockSyncEstimator } from '../audio/ClockSyncEstimator';
import { StompRoomClient } from '../realtime/StompRoomClient';
import { useRoomStore } from '../store/useRoomStore';
import type { PlaybackEventDto, QueueItemDto } from '../types/api';

function makeEvent(seq: number): PlaybackEventDto {
  return {
    roomId: 1,
    trackId: 10,
    queueItemId: 100,
    track: null,
    playbackStatus: 'PAUSED',
    positionMs: seq * 1000,
    serverTimestamp: Date.now(),
    sequenceNumber: seq,
    votingRound: 1,
    eventType: 'PAUSE',
    updatedByUserId: 1,
    updatedByUsername: 'host',
  };
}

describe('StompRoomClient snapshot buffering and useRoomStore sequence protection', () => {
  it('filters buffered events older than or equal to snapshot sequence', () => {
    const client = new StompRoomClient(1, 'tok', new ClockSyncEstimator(), {
      onConnectionStateChange: () => {},
      onPlaybackEvent: () => {},
      onQueueUpdate: () => {},
      onPresenceEvent: () => {},
      onVoteUpdate: () => {},
      onHostChanged: () => {},
      onRoomClosed: () => {},
      onRoomSettingsUpdated: () => {},
      onClockSyncUpdated: () => {},
      onError: () => {},
      onReconnect: () => {},
    });

    client.beginSnapshotBuffering();
    const internal = client as unknown as { bufferedPlaybackEvents: PlaybackEventDto[] };
    internal.bufferedPlaybackEvents.push(makeEvent(4), makeEvent(6), makeEvent(5));

    const missed = client.completeSnapshotBuffering(4);
    expect(missed.map((e) => e.sequenceNumber)).toEqual([5, 6]);
  });

  it('ignores stale playback events and updates queue in useRoomStore', () => {
    useRoomStore.getState().reset();
    useRoomStore.getState().setPlayback(makeEvent(10));
    useRoomStore.getState().setPlayback(makeEvent(8));
    expect(useRoomStore.getState().playback?.sequenceNumber).toBe(10);

    const queueItem: QueueItemDto = {
      id: 77,
      roomId: 1,
      track: {
        id: 10,
        title: 'Solar Drift',
        artist: 'Kinetix',
        album: 'EP',
        duration: 60000,
        artworkUrl: null,
        audioSourceUrl: '/api/audio/solar-drift.wav',
        sourceType: 'DEMO',
        uploadedByUsername: 'studio',
        createdAt: '2026-01-01T00:00:00Z',
      },
      addedByUserId: 1,
      addedByUsername: 'host',
      position: 1,
      status: 'QUEUED',
      addedAt: '2026-01-01T00:00:00Z',
    };

    useRoomStore.getState().setQueue([queueItem]);
    expect(useRoomStore.getState().queue).toHaveLength(1);
    expect(useRoomStore.getState().queue[0].track.title).toBe('Solar Drift');
  });
});
