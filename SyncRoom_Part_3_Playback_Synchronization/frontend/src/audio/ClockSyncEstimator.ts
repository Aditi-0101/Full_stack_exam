import type { ClockSyncPong } from '../types/api';

export interface ClockSample {
  offsetMs: number;
  rttMs: number;
  capturedAt: number;
}

/**
 * NTP-style 4-timestamp clock offset estimator.
 * Formula:
 *   RTT = (t4 - t1) - (t3 - t2)
 *   offset = ((t2 - t1) + (t3 - t4)) / 2
 * where:
 *   t1 = clientSendTimeMs
 *   t2 = serverReceiveTimeMs
 *   t3 = serverSendTimeMs
 *   t4 = clientReceiveTimeMs
 * serverNow ≈ Date.now() + offset
 */
export class ClockSyncEstimator {
  private samples: ClockSample[] = [];
  private readonly maxSamples: number;
  private currentOffsetMs = 0;
  private currentRttMs = 0;

  constructor(maxSamples = 8) {
    this.maxSamples = maxSamples;
  }

  recordPong(pong: ClockSyncPong, clientReceiveTimeMs = Date.now()): ClockSample {
    const t1 = pong.clientSendTimeMs;
    const t2 = pong.serverReceiveTimeMs;
    const t3 = pong.serverSendTimeMs;
    const t4 = clientReceiveTimeMs;

    const rttMs = Math.max(0, (t4 - t1) - (t3 - t2));
    const offsetMs = ((t2 - t1) + (t3 - t4)) / 2;

    const sample: ClockSample = { offsetMs, rttMs, capturedAt: clientReceiveTimeMs };
    this.samples.push(sample);
    if (this.samples.length > this.maxSamples) {
      this.samples.shift();
    }

    // Prefer lowest-latency half of the sliding window to reject network spikes
    const sortedByRtt = [...this.samples].sort((a, b) => a.rttMs - b.rttMs);
    const bestCount = Math.max(1, Math.ceil(sortedByRtt.length / 2));
    const bestSlice = sortedByRtt.slice(0, bestCount);
    const offsets = bestSlice.map((s) => s.offsetMs).sort((a, b) => a - b);
    const mid = Math.floor(offsets.length / 2);

    this.currentOffsetMs =
      offsets.length % 2 === 0 ? (offsets[mid - 1] + offsets[mid]) / 2 : offsets[mid];
    this.currentRttMs = bestSlice[0].rttMs;
    return sample;
  }

  getEstimatedServerNow(clientNow = Date.now()): number {
    return clientNow + this.currentOffsetMs;
  }

  getOffsetMs(): number {
    return Math.round(this.currentOffsetMs);
  }

  getRttMs(): number {
    return Math.round(this.currentRttMs);
  }

  getSampleCount(): number {
    return this.samples.length;
  }

  reset(): void {
    this.samples = [];
    this.currentOffsetMs = 0;
    this.currentRttMs = 0;
  }
}
