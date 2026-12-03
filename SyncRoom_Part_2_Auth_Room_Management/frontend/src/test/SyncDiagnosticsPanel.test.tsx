import { render, screen, fireEvent } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';
import { SyncDiagnosticsPanel } from '../components/SyncDiagnosticsPanel';
import type { PlaybackDiagnostics } from '../audio/AudioPlaybackEngine';

describe('SyncDiagnosticsPanel', () => {
  it('displays drift, clock offset, RTT, sequence, and autoplay status when expanded', () => {
    const diag: PlaybackDiagnostics = {
      localPositionMs: 15240,
      expectedPositionMs: 15200,
      driftMs: 40,
      playbackRate: 1,
      clockOffsetMs: -18,
      rttMs: 24,
      autoplayStatus: 'GRANTED',
      correctionMode: 'IN_SYNC',
      lastAppliedSequence: 12,
      mediaError: null,
    };
    const onResync = vi.fn();

    render(<SyncDiagnosticsPanel diagnostics={diag} wsState="CONNECTED" onResync={onResync} />);

    expect(screen.getByText(/Drift \+40 ms/i)).toBeInTheDocument();
    expect(screen.getByText(/RTT 24ms/i)).toBeInTheDocument();

    fireEvent.click(screen.getByText(/Playback Sync Diagnostics/i));

    expect(screen.getByText('Local Position')).toBeInTheDocument();
    expect(screen.getByText('Expected Position')).toBeInTheDocument();
    expect(screen.getByText('CONNECTED · #12')).toBeInTheDocument();
    expect(screen.getByText('GRANTED')).toBeInTheDocument();

    fireEvent.click(screen.getByText('Re-sync'));
    expect(onResync).toHaveBeenCalledTimes(1);
  });
});
