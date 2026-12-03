import type { PlaybackEventDto } from '../types/api';
import { resolveAudioUrl } from '../api/client';
import { ClockSyncEstimator } from './ClockSyncEstimator';

export type AutoplayPermissionStatus = 'UNKNOWN' | 'GRANTED' | 'BLOCKED';

export interface DriftThresholds {
  tolerateMs: number;     // <= 80ms: no adjustment
  nudgeMaxMs: number;     // 80ms..450ms: adjust playbackRate
  hardSeekCooldownMs: number;
}

export const DEFAULT_DRIFT_THRESHOLDS: DriftThresholds = {
  tolerateMs: 80,
  nudgeMaxMs: 450,
  hardSeekCooldownMs: 1500,
};

export interface PlaybackDiagnostics {
  localPositionMs: number;
  expectedPositionMs: number;
  driftMs: number;
  playbackRate: number;
  clockOffsetMs: number;
  rttMs: number;
  autoplayStatus: AutoplayPermissionStatus;
  correctionMode: 'IDLE' | 'IN_SYNC' | 'RATE_NUDGE' | 'HARD_SEEK' | 'PAUSED' | 'AUTOPLAY_BLOCKED';
  lastAppliedSequence: number;
  mediaError: string | null;
}

export class AudioPlaybackEngine {
  private audio: HTMLAudioElement;
  private audioCtx: AudioContext | null = null;
  private gainNode: GainNode | null = null;
  private clockSync: ClockSyncEstimator;
  private thresholds: DriftThresholds;

  private currentEvent: PlaybackEventDto | null = null;
  private lastAppliedSeq = -1;
  private loadedTrackId: number | null = null;
  private loadedSourceUrl: string | null = null;
  private autoplayStatus: AutoplayPermissionStatus = 'UNKNOWN';
  private lastHardSeekAt = 0;
  private correctionMode: PlaybackDiagnostics['correctionMode'] = 'IDLE';
  private mediaError: string | null = null;
  private volume = 0.85;
  private onDiagnosticsChange?: (diag: PlaybackDiagnostics) => void;

  constructor(
    clockSync: ClockSyncEstimator,
    thresholds: DriftThresholds = DEFAULT_DRIFT_THRESHOLDS,
    audioElement?: HTMLAudioElement
  ) {
    this.clockSync = clockSync;
    this.thresholds = thresholds;
    this.audio = audioElement ?? new Audio();
    this.audio.crossOrigin = 'anonymous';
    this.audio.preload = 'auto';
    this.audio.volume = this.volume;

    this.audio.addEventListener('error', () => {
      this.mediaError = 'Audio source failed to load or decode';
      this.emitDiagnostics();
    });
    this.audio.addEventListener('canplay', () => {
      this.mediaError = null;
      if (this.currentEvent) {
        void this.reconcileNow();
      }
    });
  }

  setOnDiagnosticsChange(cb: (diag: PlaybackDiagnostics) => void): void {
    this.onDiagnosticsChange = cb;
  }

  setVolume(vol: number): void {
    this.volume = Math.max(0, Math.min(1, vol));
    this.audio.volume = this.volume;
    if (this.gainNode) {
      this.gainNode.gain.value = this.volume;
    }
  }

  getVolume(): number {
    return this.volume;
  }

  getLastAppliedSequence(): number {
    return this.lastAppliedSeq;
  }

  resetRoomSession(): void {
    this.lastAppliedSeq = -1;
    this.currentEvent = null;
    this.loadedTrackId = null;
    this.loadedSourceUrl = null;
    this.mediaError = null;
    this.audio.pause();
    this.audio.removeAttribute('src');
    this.audio.load();
    this.correctionMode = 'IDLE';
    this.emitDiagnostics();
  }

  computeExpectedPositionMs(event: PlaybackEventDto, clientNow = Date.now()): number {
    if (!event.track) return 0;
    if (event.playbackStatus !== 'PLAYING') {
      return Math.max(0, Math.min(event.positionMs, event.track.duration));
    }
    const serverNow = this.clockSync.getEstimatedServerNow(clientNow);
    const elapsed = Math.max(0, serverNow - event.serverTimestamp);
    return Math.max(0, Math.min(event.positionMs + elapsed, event.track.duration));
  }

  async applyAuthoritativeEvent(event: PlaybackEventDto, isSnapshot = false): Promise<boolean> {
    if (!isSnapshot && event.sequenceNumber <= this.lastAppliedSeq) {
      return false; // Reject stale or duplicate sequence numbers
    }
    if (isSnapshot && event.sequenceNumber < this.lastAppliedSeq) {
      return false;
    }

    this.lastAppliedSeq = event.sequenceNumber;
    this.currentEvent = event;
    this.mediaError = null;

    if (!event.track || event.playbackStatus === 'STOPPED') {
      this.loadedTrackId = null;
      this.loadedSourceUrl = null;
      this.audio.pause();
      this.audio.playbackRate = 1.0;
      this.correctionMode = 'IDLE';
      this.emitDiagnostics();
      return true;
    }

    const targetUrl = resolveAudioUrl(event.track.audioSourceUrl);
    const trackChanged = this.loadedTrackId !== event.track.id || this.loadedSourceUrl !== targetUrl;

    if (trackChanged) {
      this.loadedTrackId = event.track.id;
      this.loadedSourceUrl = targetUrl;
      this.audio.playbackRate = 1.0;
      this.audio.src = targetUrl;
      this.audio.load();
    }

    await this.reconcileNow(trackChanged);
    return true;
  }

  async reconcileNow(forceSeek = false): Promise<void> {
    const event = this.currentEvent;
    if (!event || !event.track || event.playbackStatus === 'STOPPED') {
      this.correctionMode = 'IDLE';
      this.emitDiagnostics();
      return;
    }

    const expectedMs = this.computeExpectedPositionMs(event);
    const expectedSec = expectedMs / 1000;

    if (event.playbackStatus === 'PAUSED') {
      this.audio.pause();
      this.audio.playbackRate = 1.0;
      if (Math.abs(this.audio.currentTime * 1000 - expectedMs) > 60) {
        this.safeSeek(expectedSec);
      }
      this.correctionMode = 'PAUSED';
      this.emitDiagnostics();
      return;
    }

    // PLAYING
    const actualMs = this.audio.currentTime * 1000;
    const driftMs = actualMs - expectedMs;
    const absDrift = Math.abs(driftMs);
    const now = Date.now();

    if (forceSeek || absDrift > this.thresholds.nudgeMaxMs) {
      if (forceSeek || now - this.lastHardSeekAt >= this.thresholds.hardSeekCooldownMs) {
        this.safeSeek(expectedSec);
        this.lastHardSeekAt = now;
        this.correctionMode = 'HARD_SEEK';
      }
      this.audio.playbackRate = 1.0;
    } else if (absDrift > this.thresholds.tolerateMs) {
      // Gentle playbackRate adjustment to converge smoothly
      const rateDelta = Math.min(0.04, Math.max(0.015, absDrift / 6000));
      this.audio.playbackRate = driftMs > 0 ? 1.0 - rateDelta : 1.0 + rateDelta;
      this.correctionMode = 'RATE_NUDGE';
    } else {
      this.audio.playbackRate = 1.0;
      this.correctionMode = 'IN_SYNC';
    }

    if (this.audio.paused) {
      await this.attemptPlay();
    }
    this.emitDiagnostics();
  }

  async requestUserGesturePlay(): Promise<boolean> {
    this.ensureWebAudioInitialized();
    if (this.audioCtx && this.audioCtx.state === 'suspended') {
      await this.audioCtx.resume();
    }
    if (!this.currentEvent || this.currentEvent.playbackStatus !== 'PLAYING') {
      this.autoplayStatus = 'GRANTED';
      this.emitDiagnostics();
      return true;
    }
    const expectedSec = this.computeExpectedPositionMs(this.currentEvent) / 1000;
    this.safeSeek(expectedSec);
    return this.attemptPlay();
  }

  private async attemptPlay(): Promise<boolean> {
    try {
      const playPromise = this.audio.play();
      if (playPromise !== undefined) {
        await playPromise;
      }
      this.autoplayStatus = 'GRANTED';
      if (this.correctionMode === 'AUTOPLAY_BLOCKED') {
        this.correctionMode = 'IN_SYNC';
      }
      this.emitDiagnostics();
      return true;
    } catch (err) {
      const name = err instanceof Error ? err.name : '';
      if (name === 'NotAllowedError' || name === 'AbortError' || this.audio.paused) {
        this.autoplayStatus = 'BLOCKED';
        this.correctionMode = 'AUTOPLAY_BLOCKED';
        this.audio.pause();
        this.emitDiagnostics();
      }
      return false;
    }
  }

  private safeSeek(seconds: number): void {
    try {
      if (Number.isFinite(seconds) && seconds >= 0) {
        this.audio.currentTime = seconds;
      }
    } catch {
      // Metadata not yet loaded; canplay handler will reconcile
    }
  }

  private ensureWebAudioInitialized(): void {
    if (this.audioCtx || typeof window === 'undefined') return;
    const Ctx = window.AudioContext || (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
    if (!Ctx) return;
    try {
      this.audioCtx = new Ctx();
      // Keep AudioContext available for Web Audio clock & gain calibration
      this.gainNode = this.audioCtx.createGain();
      this.gainNode.gain.value = this.volume;
    } catch {
      this.audioCtx = null;
    }
  }

  getDiagnostics(): PlaybackDiagnostics {
    const localPositionMs = Math.round((this.audio.currentTime || 0) * 1000);
    const expectedPositionMs = this.currentEvent
      ? Math.round(this.computeExpectedPositionMs(this.currentEvent))
      : 0;
    const driftMs = this.currentEvent?.track ? localPositionMs - expectedPositionMs : 0;

    return {
      localPositionMs,
      expectedPositionMs,
      driftMs,
      playbackRate: Number(this.audio.playbackRate.toFixed(3)),
      clockOffsetMs: this.clockSync.getOffsetMs(),
      rttMs: this.clockSync.getRttMs(),
      autoplayStatus: this.autoplayStatus,
      correctionMode: this.correctionMode,
      lastAppliedSequence: this.lastAppliedSeq,
      mediaError: this.mediaError,
    };
  }

  private emitDiagnostics(): void {
    this.onDiagnosticsChange?.(this.getDiagnostics());
  }
}
