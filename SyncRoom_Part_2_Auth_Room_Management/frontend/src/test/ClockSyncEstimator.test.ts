import { describe, expect, it } from 'vitest';
import { ClockSyncEstimator } from '../audio/ClockSyncEstimator';

describe('ClockSyncEstimator', () => {
  it('computes clock offset and RTT using NTP 4-timestamp formula', () => {
    const estimator = new ClockSyncEstimator(8);
    // Server clock is +500ms ahead of client; symmetric 20ms one-way latency (40ms RTT)
    // t1 = 1000, t2 = 1520, t3 = 1522, t4 = 1042
    const sample = estimator.recordPong(
      { clientSendTimeMs: 1000, serverReceiveTimeMs: 1520, serverSendTimeMs: 1522 },
      1042
    );

    expect(sample.rttMs).toBe(40);
    expect(sample.offsetMs).toBe(500);
    expect(estimator.getOffsetMs()).toBe(500);
    expect(estimator.getRttMs()).toBe(40);
    expect(estimator.getEstimatedServerNow(2000)).toBe(2500);
  });

  it('rejects high-RTT outlier spikes by preferring low-RTT samples', () => {
    const estimator = new ClockSyncEstimator(8);
    estimator.recordPong({ clientSendTimeMs: 1000, serverReceiveTimeMs: 1110, serverSendTimeMs: 1110 }, 1020); // rtt 20, offset 100
    estimator.recordPong({ clientSendTimeMs: 2000, serverReceiveTimeMs: 2110, serverSendTimeMs: 2110 }, 2020); // rtt 20, offset 100
    // Asymmetric latency spike: rtt 400, distorted offset 250
    estimator.recordPong({ clientSendTimeMs: 3000, serverReceiveTimeMs: 3450, serverSendTimeMs: 3450 }, 3400);

    expect(estimator.getOffsetMs()).toBe(100);
    expect(estimator.getRttMs()).toBe(20);
  });
});
