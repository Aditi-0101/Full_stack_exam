import { describe, expect, it, vi } from 'vitest';
import { AudioPlaybackEngine } from '../audio/AudioPlaybackEngine';
import { ClockSyncEstimator } from '../audio/ClockSyncEstimator';
import type { PlaybackEventDto } from '../types/api';

function makeMockAudio(initialTimeSec = 0) {
  let currentTime = initialTimeSec;
  let paused = true;
  let playbackRate = 1.0;
  const listeners = new Map<string, () => void>();
  const playMock = vi.fn().mockImplementation(() => {
    paused = false;
    return Promise.resolve();
  });
  const pauseMock = vi.fn().mockImplementation(() => {
    paused = true;
  });

  const el = {
    crossOrigin: '',
    preload: '',
    volume: 1,
    src: '',
    get currentTime() {
      return currentTime;
    },
    set currentTime(val: number) {
      currentTime = val;
    },
    get paused() {
      return paused;
    },
    get playbackRate() {
      return playbackRate;
    },
    set playbackRate(val: number) {
      playbackRate = val;
    },
    play: playMock,
    pause: pauseMock,
    load: vi.fn(),
    removeAttribute: vi.fn(),
    addEventListener: (ev: string, fn: () => void) => listeners.set(ev, fn),
  } as unknown as HTMLAudioElement;

  return { el, playMock, pauseMock, setPaused: (v: boolean) => (paused = v) };
}

function makeEvent(overrides: Partial<PlaybackEventDto> = {}): PlaybackEventDto {
  return {
    roomId: 1,
    trackId: 10,
    queueItemId: 100,
    track: {
      id: 10,
      title: 'Midnight Horizon',
      artist: 'Aether',
      album: 'Test',
      duration: 60000,
      artworkUrl: null,
      audioSourceUrl: '/api/audio/midnight-horizon.wav',
      sourceType: 'DEMO',
      uploadedByUsername: 'studio',
      createdAt: '2026-01-01T00:00:00Z',
    },
    playbackStatus: 'PLAYING',
    positionMs: 10000,
    serverTimestamp: Date.now(),
    sequenceNumber: 1,
    votingRound: 1,
    eventType: 'PLAY',
    updatedByUserId: 1,
    updatedByUsername: 'host',
    ...overrides,
  };
}

describe('AudioPlaybackEngine', () => {
  it('rejects stale and duplicate sequence numbers', async () => {
    const clock = new ClockSyncEstimator();
    const { el } = makeMockAudio(0);
    const engine = new AudioPlaybackEngine(clock, undefined, el);

    const first = await engine.applyAuthoritativeEvent(makeEvent({ sequenceNumber: 5 }));
    const duplicate = await engine.applyAuthoritativeEvent(makeEvent({ sequenceNumber: 5 }));
    const stale = await engine.applyAuthoritativeEvent(makeEvent({ sequenceNumber: 3 }));

    expect(first).toBe(true);
    expect(duplicate).toBe(false);
    expect(stale).toBe(false);
    expect(engine.getLastAppliedSequence()).toBe(5);
  });

  it('computes late-join expected position and seeks accurately', async () => {
    const clock = new ClockSyncEstimator();
    const { el } = makeMockAudio(0);
    const engine = new AudioPlaybackEngine(clock, undefined, el);

    const now = Date.now();
    // Server started track at 5000ms, 15 seconds ago -> expected 20000ms
    const event = makeEvent({
      positionMs: 5000,
      serverTimestamp: now - 15000,
      sequenceNumber: 2,
      eventType: 'ROOM_SNAPSHOT',
    });

    await engine.applyAuthoritativeEvent(event, true);
    expect(Math.round(el.currentTime * 1000)).toBeGreaterThanOrEqual(19900);
    expect(Math.round(el.currentTime * 1000)).toBeLessThanOrEqual(20200);
  });

  it('applies adaptive drift correction: tolerate, rate nudge, and hard seek', async () => {
    const clock = new ClockSyncEstimator();
    const { el, setPaused } = makeMockAudio(10.0);
    const engine = new AudioPlaybackEngine(clock, undefined, el);
    const now = Date.now();

    await engine.applyAuthoritativeEvent(
      makeEvent({ positionMs: 10000, serverTimestamp: now, sequenceNumber: 1 })
    );
    setPaused(false);

    // 1. Small drift (30ms) -> tolerate
    el.currentTime = 10.03;
    await engine.reconcileNow(false);
    expect(el.playbackRate).toBe(1.0);
    expect(engine.getDiagnostics().correctionMode).toBe('IN_SYNC');

    // 2. Moderate drift (-250ms behind) -> speed up playbackRate slightly
    el.currentTime = (Date.now() - now + 10000 - 250) / 1000;
    await engine.reconcileNow(false);
    expect(el.playbackRate).toBeGreaterThan(1.0);
    expect(engine.getDiagnostics().correctionMode).toBe('RATE_NUDGE');

    // 3. Large drift (3000ms) -> hard seek back to expected
    el.currentTime = 1.0;
    // bypass cooldown for test
    await engine.reconcileNow(true);
    expect(el.playbackRate).toBe(1.0);
    expect(engine.getDiagnostics().correctionMode).toBe('HARD_SEEK');
    expect(el.currentTime).toBeGreaterThan(9.5);
  });

  it('handles browser autoplay rejection and resumes on user gesture', async () => {
    const clock = new ClockSyncEstimator();
    const { el, playMock } = makeMockAudio(0);
    const blockedErr = new Error('Autoplay blocked');
    blockedErr.name = 'NotAllowedError';
    playMock.mockRejectedValueOnce(blockedErr);

    const engine = new AudioPlaybackEngine(clock, undefined, el);
    await engine.applyAuthoritativeEvent(makeEvent({ positionMs: 12000, sequenceNumber: 1 }));

    expect(engine.getDiagnostics().autoplayStatus).toBe('BLOCKED');
    expect(engine.getDiagnostics().correctionMode).toBe('AUTOPLAY_BLOCKED');
    expect(el.paused).toBe(true);

    // User clicks "Tap to start listening"
    const resumed = await engine.requestUserGesturePlay();
    expect(resumed).toBe(true);
    expect(engine.getDiagnostics().autoplayStatus).toBe('GRANTED');
    expect(el.paused).toBe(false);
  });
});
