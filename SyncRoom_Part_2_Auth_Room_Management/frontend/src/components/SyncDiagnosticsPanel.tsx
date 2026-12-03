import { useState } from 'react';
import { Activity, ChevronDown, ChevronUp, RefreshCw } from 'lucide-react';
import type { PlaybackDiagnostics } from '../audio/AudioPlaybackEngine';
import type { WsConnectionState } from '../realtime/StompRoomClient';
import { formatPreciseMs, formatSignedMs } from '../utils/format';

interface SyncDiagnosticsPanelProps {
  diagnostics: PlaybackDiagnostics | null;
  wsState: WsConnectionState;
  onResync: () => void;
}

export function SyncDiagnosticsPanel({ diagnostics, wsState, onResync }: SyncDiagnosticsPanelProps) {
  const [expanded, setExpanded] = useState(false);

  const driftAbs = diagnostics ? Math.abs(diagnostics.driftMs) : 0;
  const driftBadgeColor =
    driftAbs <= 80
      ? 'text-accent bg-accent/10 border-accent/30'
      : driftAbs <= 450
      ? 'text-amber-300 bg-amber-500/10 border-amber-500/30'
      : 'text-rose-300 bg-rose-500/10 border-rose-500/30';

  return (
    <section className="rounded-xl border border-border bg-surface/90">
      <div className="flex flex-wrap items-center justify-between gap-2 px-4 py-2.5">
        <button
          type="button"
          onClick={() => setExpanded((v) => !v)}
          className="flex items-center gap-2 text-left text-xs font-medium text-slate-300 hover:text-white"
        >
          <Activity className="h-4 w-4 text-accent" />
          <span>Playback Sync Diagnostics</span>
          {diagnostics && (
            <span className={`rounded-full border px-2 py-0.5 font-mono text-[11px] ${driftBadgeColor}`}>
              Drift {formatSignedMs(diagnostics.driftMs)}
            </span>
          )}
          <span className="hidden rounded-full border border-border bg-elevated px-2 py-0.5 font-mono text-[11px] text-slate-400 sm:inline">
            {diagnostics?.correctionMode ?? 'IDLE'}
          </span>
          {expanded ? <ChevronUp className="h-4 w-4 text-slate-400" /> : <ChevronDown className="h-4 w-4 text-slate-400" />}
        </button>

        <div className="flex items-center gap-3 text-xs">
          <span className="font-mono text-slate-400">
            RTT {diagnostics?.rttMs ?? 0}ms · Offset {formatSignedMs(diagnostics?.clockOffsetMs ?? 0)}
          </span>
          <button
            type="button"
            onClick={onResync}
            className="flex items-center gap-1 rounded-md border border-border bg-elevated px-2.5 py-1 text-xs font-medium text-slate-200 transition hover:border-slate-500"
          >
            <RefreshCw className="h-3.5 w-3.5" />
            <span>Re-sync</span>
          </button>
        </div>
      </div>

      {expanded && (
        <div className="grid grid-cols-2 gap-3 border-t border-border px-4 py-3 text-xs sm:grid-cols-4 lg:grid-cols-7">
          <div>
            <div className="text-slate-500">Local Position</div>
            <div className="mt-0.5 font-mono text-slate-100">
              {formatPreciseMs(diagnostics?.localPositionMs ?? 0)}
            </div>
          </div>
          <div>
            <div className="text-slate-500">Expected Position</div>
            <div className="mt-0.5 font-mono text-slate-100">
              {formatPreciseMs(diagnostics?.expectedPositionMs ?? 0)}
            </div>
          </div>
          <div>
            <div className="text-slate-500">Current Drift</div>
            <div className="mt-0.5 font-mono text-slate-100">
              {formatSignedMs(diagnostics?.driftMs ?? 0)} ({diagnostics?.playbackRate ?? 1}x)
            </div>
          </div>
          <div>
            <div className="text-slate-500">Clock Offset</div>
            <div className="mt-0.5 font-mono text-slate-100">
              {formatSignedMs(diagnostics?.clockOffsetMs ?? 0)}
            </div>
          </div>
          <div>
            <div className="text-slate-500">Network RTT</div>
            <div className="mt-0.5 font-mono text-slate-100">{diagnostics?.rttMs ?? 0} ms</div>
          </div>
          <div>
            <div className="text-slate-500">WS / Sequence</div>
            <div className="mt-0.5 font-mono text-slate-100">
              {wsState} · #{diagnostics?.lastAppliedSequence ?? 0}
            </div>
          </div>
          <div>
            <div className="text-slate-500">Autoplay Permission</div>
            <div className="mt-0.5 font-mono text-slate-100">{diagnostics?.autoplayStatus ?? 'UNKNOWN'}</div>
          </div>
        </div>
      )}
    </section>
  );
}
