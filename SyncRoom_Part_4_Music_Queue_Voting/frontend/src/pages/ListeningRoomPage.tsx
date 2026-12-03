import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  ArrowDown,
  ArrowUp,
  Copy,
  Crown,
  Disc3,
  Link as LinkIcon,
  Pause,
  Play,
  Plus,
  Radio,
  Settings,
  SkipForward,
  Trash2,
  Upload,
  UserMinus,
  Users,
  Volume2,
  Vote,
} from 'lucide-react';
import { api, ApiError } from '../api/client';
import { AudioPlaybackEngine } from '../audio/AudioPlaybackEngine';
import { ClockSyncEstimator } from '../audio/ClockSyncEstimator';
import { SyncDiagnosticsPanel } from '../components/SyncDiagnosticsPanel';
import { StompRoomClient } from '../realtime/StompRoomClient';
import { useAuthStore } from '../store/useAuthStore';
import { useRoomStore } from '../store/useRoomStore';
import type { RoomRole, TrackDto } from '../types/api';
import { formatDurationMs } from '../utils/format';

export function ListeningRoomPage() {
  const { id } = useParams<{ id: string }>();
  const roomId = Number(id);
  const navigate = useNavigate();

  const { user, token } = useAuthStore();
  const {
    room,
    members,
    queue,
    playback,
    voteStatus,
    wsState,
    diagnostics,
    bannerMessage,
    roomClosedReason,
    applySnapshot,
    setPlayback,
    setQueue,
    applyPresenceEvent,
    setVoteStatus,
    setWsState,
    setDiagnostics,
    setBannerMessage,
    setRoomClosedReason,
    reset,
  } = useRoomStore();

  const clockSyncRef = useRef<ClockSyncEstimator | null>(null);
  const engineRef = useRef<AudioPlaybackEngine | null>(null);
  const stompRef = useRef<StompRoomClient | null>(null);

  const [tracks, setTracks] = useState<TrackDto[]>([]);
  const [activeTab, setActiveTab] = useState<'queue' | 'library'>('queue');
  const [loadingRoom, setLoadingRoom] = useState(true);
  const [roomError, setRoomError] = useState<string | null>(null);
  const [displayPosMs, setDisplayPosMs] = useState(0);
  const [volume, setVolume] = useState(0.85);
  const [copiedLabel, setCopiedLabel] = useState<string | null>(null);

  // Modals / forms
  const [showInviteModal, setShowInviteModal] = useState(false);
  const [inviteUsername, setInviteUsername] = useState('');
  const [generatedInviteUrl, setGeneratedInviteUrl] = useState<string | null>(null);
  const [showSettingsModal, setShowSettingsModal] = useState(false);

  // Settings form state
  const [settingsName, setSettingsName] = useState('');
  const [settingsPrivate, setSettingsPrivate] = useState(false);
  const [settingsDjPlayback, setSettingsDjPlayback] = useState(false);
  const [settingsListenerQueue, setSettingsListenerQueue] = useState(true);
  const [settingsSkipPercent, setSettingsSkipPercent] = useState(50);

  // Upload & external track forms
  const [uploadTitle, setUploadTitle] = useState('');
  const [uploadArtist, setUploadArtist] = useState('');
  const [uploadFile, setUploadFile] = useState<File | null>(null);
  const [uploadDurationSec, setUploadDurationSec] = useState(60);
  const [extTitle, setExtTitle] = useState('');
  const [extArtist, setExtArtist] = useState('');
  const [extUrl, setExtUrl] = useState('');
  const [extDurationSec, setExtDurationSec] = useState(180);
  const [submittingTrack, setSubmittingTrack] = useState(false);

  const currentMember = useMemo(
    () => members.find((m) => m.userId === user?.id),
    [members, user?.id]
  );
  const isHost = currentMember?.role === 'HOST';
  const canControlPlayback =
    isHost || (currentMember?.role === 'DJ' && Boolean(room?.allowDjPlayback));
  const canManageQueue = isHost || currentMember?.role === 'DJ';
  const canAddQueue =
    canManageQueue || (currentMember?.role === 'LISTENER' && Boolean(room?.allowListenerAddQueue));

  const queuedItems = useMemo(() => queue.filter((q) => q.status === 'QUEUED'), [queue]);
  const playedItems = useMemo(
    () => queue.filter((q) => q.status === 'PLAYED' || q.status === 'SKIPPED'),
    [queue]
  );

  const loadSnapshotAndApply = useCallback(async () => {
    if (!Number.isFinite(roomId)) return;
    const stomp = stompRef.current;
    stomp?.beginSnapshotBuffering();
    const snapshot = await api.rooms.getSnapshot(roomId);
    applySnapshot(snapshot);
    setSettingsName(snapshot.room.name);
    setSettingsPrivate(snapshot.room.isPrivate);
    setSettingsDjPlayback(snapshot.room.allowDjPlayback);
    setSettingsListenerQueue(snapshot.room.allowListenerAddQueue);
    setSettingsSkipPercent(snapshot.room.skipThresholdPercent);

    if (engineRef.current) {
      await engineRef.current.applyAuthoritativeEvent(snapshot.playback, true);
    }
    if (stomp) {
      const missed = stomp.completeSnapshotBuffering(snapshot.playback.sequenceNumber);
      for (const ev of missed) {
        setPlayback(ev);
        if (engineRef.current) {
          await engineRef.current.applyAuthoritativeEvent(ev);
        }
      }
    }
  }, [roomId, applySnapshot, setPlayback]);

  useEffect(() => {
    if (!token || !Number.isFinite(roomId)) return;
    reset();
    setLoadingRoom(true);
    setRoomError(null);

    const clockSync = new ClockSyncEstimator();
    const engine = new AudioPlaybackEngine(clockSync);
    clockSyncRef.current = clockSync;
    engineRef.current = engine;
    engine.setOnDiagnosticsChange((diag) => setDiagnostics(diag));

    const stomp = new StompRoomClient(roomId, token, clockSync, {
      onConnectionStateChange: (state) => setWsState(state),
      onPlaybackEvent: (event) => {
        setPlayback(event);
        void engine.applyAuthoritativeEvent(event);
      },
      onQueueUpdate: (updatedQueue) => setQueue(updatedQueue),
      onPresenceEvent: (presence) => {
        applyPresenceEvent(presence);
      },
      onVoteUpdate: (vs) => setVoteStatus(vs),
      onHostChanged: (ev) => {
        setBannerMessage(`Host transferred to @${ev.newHostUsername} (${ev.reason.replace(/_/g, ' ')})`);
        void api.rooms.getSnapshot(roomId).then((snap) => applySnapshot(snap)).catch(() => {});
      },
      onRoomClosed: (reason) => {
        setRoomClosedReason(reason);
        engine.resetRoomSession();
      },
      onRoomSettingsUpdated: () => {
        void api.rooms.getSnapshot(roomId).then((snap) => applySnapshot(snap)).catch(() => {});
      },
      onClockSyncUpdated: () => {
        setDiagnostics(engine.getDiagnostics());
      },
      onError: (msg) => setBannerMessage(msg),
      onReconnect: () => {
        void loadSnapshotAndApply().catch(() => {});
      },
    });
    stompRef.current = stomp;
    stomp.connect();

    Promise.all([loadSnapshotAndApply(), api.tracks.list()])
      .then(([, trackList]) => {
        setTracks(trackList);
        setLoadingRoom(false);
      })
      .catch((err) => {
        setRoomError(err instanceof ApiError ? err.message : 'Unable to enter listening room');
        setLoadingRoom(false);
      });

    // Periodic drift reconciliation & UI timer (every 250ms)
    const driftInterval = window.setInterval(() => {
      if (!engineRef.current) return;
      void engineRef.current.reconcileNow(false);
      const diag = engineRef.current.getDiagnostics();
      setDisplayPosMs(diag.expectedPositionMs);
      setDiagnostics(diag);
    }, 250);

    return () => {
      window.clearInterval(driftInterval);
      stomp.disconnect();
      engine.resetRoomSession();
      reset();
    };
  }, [
    roomId,
    token,
    applyPresenceEvent,
    applySnapshot,
    loadSnapshotAndApply,
    reset,
    setBannerMessage,
    setDiagnostics,
    setPlayback,
    setQueue,
    setRoomClosedReason,
    setVoteStatus,
    setWsState,
  ]);

  const sendPlaybackAction = async (
    action: 'PLAY' | 'PAUSE' | 'SEEK' | 'SKIP' | 'SYNC_REQUEST',
    positionMs?: number
  ) => {
    try {
      const ev = await api.playback.command(roomId, { action, positionMs });
      setPlayback(ev);
      if (engineRef.current) {
        await engineRef.current.applyAuthoritativeEvent(ev);
      }
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Playback command failed');
    }
  };

  const handleSeek = (newPositionMs: number) => {
    if (!canControlPlayback) return;
    setDisplayPosMs(newPositionMs);
    void sendPlaybackAction('SEEK', Math.round(newPositionMs));
  };

  const handleTapToStartListening = async () => {
    if (!engineRef.current) return;
    await engineRef.current.requestUserGesturePlay();
    setDiagnostics(engineRef.current.getDiagnostics());
  };

  const handleResync = () => {
    stompRef.current?.sendClockSyncBurst(5);
    void loadSnapshotAndApply().catch((err) => {
      setBannerMessage(err instanceof ApiError ? err.message : 'Resync failed');
    });
  };

  const handleAddToQueue = async (trackId: number, playImmediately = false) => {
    try {
      const updated = await api.queue.add(roomId, trackId, playImmediately);
      setQueue(updated);
      setActiveTab('queue');
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Could not add track to queue');
    }
  };

  const handleRemoveQueueItem = async (itemId: number) => {
    try {
      const updated = await api.queue.remove(roomId, itemId);
      setQueue(updated);
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Could not remove queue item');
    }
  };

  const handleMoveQueueItem = async (index: number, direction: -1 | 1) => {
    const targetIdx = index + direction;
    if (targetIdx < 0 || targetIdx >= queuedItems.length) return;
    const ids = queuedItems.map((q) => q.id);
    const [moved] = ids.splice(index, 1);
    ids.splice(targetIdx, 0, moved);
    try {
      const updated = await api.queue.reorder(roomId, ids);
      setQueue(updated);
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Could not reorder queue');
    }
  };

  const handleVoteSkip = async (override = false) => {
    try {
      const res = await api.votes.skip(roomId, override);
      setVoteStatus(res);
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Vote failed');
    }
  };

  const handleLeaveRoom = async () => {
    try {
      await api.rooms.leave(roomId);
    } finally {
      navigate('/dashboard');
    }
  };

  const handleCloseRoom = async () => {
    try {
      await api.rooms.close(roomId);
      navigate('/dashboard');
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Could not close room');
    }
  };

  const handleCreateInvite = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const inv = await api.rooms.invite(roomId, {
        targetUsername: inviteUsername.trim() || undefined,
        expiresInHours: 24,
      });
      setGeneratedInviteUrl(`${window.location.origin}/join/${inv.inviteToken}`);
      setInviteUsername('');
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Could not create invitation');
    }
  };

  const handleSaveSettings = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.rooms.updateSettings(roomId, {
        name: settingsName,
        isPrivate: settingsPrivate,
        allowDjPlayback: settingsDjPlayback,
        allowListenerAddQueue: settingsListenerQueue,
        skipThresholdPercent: settingsSkipPercent,
      });
      setShowSettingsModal(false);
      await loadSnapshotAndApply();
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Failed to save room settings');
    }
  };

  const handleChangeRole = async (targetUserId: number, role: RoomRole) => {
    try {
      await api.rooms.updateMemberRole(roomId, targetUserId, role);
      await loadSnapshotAndApply();
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Could not change role');
    }
  };

  const handleTransferHost = async (targetUserId: number) => {
    try {
      await api.rooms.transferHost(roomId, targetUserId);
      await loadSnapshotAndApply();
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Host transfer failed');
    }
  };

  const handleKickMember = async (targetUserId: number) => {
    try {
      await api.rooms.removeMember(roomId, targetUserId);
      await loadSnapshotAndApply();
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Could not remove member');
    }
  };

  const handleUploadTrack = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!uploadFile) return;
    setSubmittingTrack(true);
    try {
      const fd = new FormData();
      fd.append('file', uploadFile);
      fd.append('title', uploadTitle);
      fd.append('artist', uploadArtist);
      fd.append('duration', String(Math.max(1000, uploadDurationSec * 1000)));
      const created = await api.tracks.upload(fd);
      setTracks((prev) => [created, ...prev]);
      setUploadTitle('');
      setUploadArtist('');
      setUploadFile(null);
      await handleAddToQueue(created.id);
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Track upload failed');
    } finally {
      setSubmittingTrack(false);
    }
  };

  const handleRegisterExternal = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmittingTrack(true);
    try {
      const created = await api.tracks.registerExternal({
        title: extTitle,
        artist: extArtist,
        duration: Math.max(1000, extDurationSec * 1000),
        audioSourceUrl: extUrl,
      });
      setTracks((prev) => [created, ...prev]);
      setExtTitle('');
      setExtArtist('');
      setExtUrl('');
      await handleAddToQueue(created.id);
    } catch (err) {
      setBannerMessage(err instanceof ApiError ? err.message : 'Track registration failed');
    } finally {
      setSubmittingTrack(false);
    }
  };

  const copyText = (text: string, label: string) => {
    void navigator.clipboard?.writeText(text);
    setCopiedLabel(label);
    window.setTimeout(() => setCopiedLabel(null), 1800);
  };

  if (loadingRoom) {
    return (
      <div className="flex min-h-[70vh] items-center justify-center text-sm text-slate-400">
        Connecting to room and synchronizing clock...
      </div>
    );
  }

  if (roomError || !room) {
    return (
      <div className="mx-auto max-w-lg px-4 py-16 text-center">
        <div className="rounded-2xl border border-rose-500/40 bg-surface p-6">
          <h1 className="text-lg font-semibold text-rose-300">Unable to Open Room</h1>
          <p className="mt-2 text-sm text-slate-400">{roomError || 'Room not found'}</p>
          <button
            type="button"
            onClick={() => navigate('/dashboard')}
            className="mt-5 rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-black"
          >
            Return to Dashboard
          </button>
        </div>
      </div>
    );
  }

  const currentTrack = playback?.track ?? null;
  const isServerPlaying = playback?.playbackStatus === 'PLAYING';
  const isAutoplayBlocked = diagnostics?.autoplayStatus === 'BLOCKED' && isServerPlaying;
  const durationMs = currentTrack?.duration ?? 0;
  const progressPct = durationMs > 0 ? Math.min(100, (displayPosMs / durationMs) * 100) : 0;

  return (
    <div className="mx-auto max-w-7xl space-y-5 px-4 py-6 sm:px-6">
      {/* Top Room Header */}
      <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-border bg-surface px-5 py-4">
        <div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h1 className="text-xl font-bold text-white">{room.name}</h1>
            <button
              type="button"
              onClick={() => copyText(room.roomCode, 'code')}
              className="inline-flex items-center gap-1.5 rounded-md border border-border bg-elevated px-2.5 py-1 font-mono text-xs text-slate-200 hover:border-slate-500"
            >
              <span>{room.roomCode}</span>
              <Copy className="h-3 w-3 text-slate-400" />
            </button>
            <span
              className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium ${
                wsState === 'CONNECTED'
                  ? 'bg-accent/15 text-accent'
                  : wsState === 'RECONNECTING'
                  ? 'bg-amber-500/15 text-amber-300'
                  : 'bg-rose-500/15 text-rose-300'
              }`}
            >
              <Radio className="h-3 w-3" />
              {wsState}
            </span>
            {copiedLabel && <span className="text-xs text-accent">Copied {copiedLabel}!</span>}
          </div>
          <p className="mt-1 text-xs text-slate-400">
            Host: @{room.hostUsername} · Your role:{' '}
            <span className="font-semibold text-slate-200">{currentMember?.role ?? 'VIEWER'}</span> ·{' '}
            {room.isPrivate ? 'Private Room' : 'Public Room'}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => setShowInviteModal(true)}
            className="inline-flex items-center gap-1.5 rounded-lg border border-border bg-elevated px-3 py-1.5 text-xs font-medium text-white hover:border-slate-500"
          >
            <LinkIcon className="h-3.5 w-3.5" />
            <span>Invite</span>
          </button>
          {isHost && (
            <button
              type="button"
              onClick={() => setShowSettingsModal(true)}
              className="inline-flex items-center gap-1.5 rounded-lg border border-border bg-elevated px-3 py-1.5 text-xs font-medium text-white hover:border-slate-500"
            >
              <Settings className="h-3.5 w-3.5" />
              <span>Settings</span>
            </button>
          )}
          <button
            type="button"
            onClick={handleLeaveRoom}
            className="rounded-lg border border-border px-3 py-1.5 text-xs font-medium text-slate-300 hover:border-slate-500 hover:text-white"
          >
            Leave Room
          </button>
          {isHost && (
            <button
              type="button"
              onClick={handleCloseRoom}
              className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-3 py-1.5 text-xs font-medium text-rose-300 hover:bg-rose-500/20"
            >
              Close Room
            </button>
          )}
        </div>
      </div>

      {roomClosedReason && (
        <div className="flex items-center justify-between rounded-xl border border-rose-500/50 bg-rose-500/10 px-4 py-3 text-sm text-rose-200">
          <span>This listening room has been closed: {roomClosedReason}</span>
          <button
            type="button"
            onClick={() => navigate('/dashboard')}
            className="rounded-md bg-rose-500 px-3 py-1 text-xs font-semibold text-white"
          >
            Exit
          </button>
        </div>
      )}

      {bannerMessage && (
        <div className="flex items-center justify-between rounded-xl border border-amber-500/40 bg-amber-500/10 px-4 py-2.5 text-sm text-amber-200">
          <span>{bannerMessage}</span>
          <button type="button" onClick={() => setBannerMessage(null)} className="text-xs underline">
            Dismiss
          </button>
        </div>
      )}

      {isAutoplayBlocked && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-accent/60 bg-accent/15 px-5 py-3.5">
          <div>
            <div className="text-sm font-semibold text-white">Browser blocked automatic audio playback</div>
            <div className="text-xs text-slate-300">
              Authoritative position is preserved at {formatDurationMs(displayPosMs)}. Tap below to join the live stream.
            </div>
          </div>
          <button
            type="button"
            onClick={handleTapToStartListening}
            className="inline-flex items-center gap-2 rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-black shadow-lg hover:bg-accent-hover"
          >
            <Play className="h-4 w-4 fill-current" />
            <span>Tap to start listening</span>
          </button>
        </div>
      )}

      {diagnostics?.mediaError && (
        <div className="rounded-xl border border-rose-500/40 bg-rose-500/10 px-4 py-2.5 text-xs text-rose-300">
          {diagnostics.mediaError}
        </div>
      )}

      {/* Main Content Grid */}
      <div className="grid gap-6 lg:grid-cols-12">
        {/* Left/Center Column: Player + Queue */}
        <div className="space-y-6 lg:col-span-8">
          {/* Player Card */}
          <div className="rounded-2xl border border-border bg-surface p-6">
            <div className="flex flex-col gap-5 sm:flex-row sm:items-center">
              <div className="flex h-28 w-28 shrink-0 items-center justify-center rounded-xl border border-border bg-elevated">
                {currentTrack?.artworkUrl ? (
                  <img
                    src={currentTrack.artworkUrl}
                    alt={currentTrack.title}
                    className="h-full w-full rounded-xl object-cover"
                  />
                ) : (
                  <Disc3 className={`h-12 w-12 text-accent ${isServerPlaying && !isAutoplayBlocked ? 'animate-spin' : ''}`} />
                )}
              </div>

              <div className="min-w-0 flex-1">
                <div className="flex items-center gap-2">
                  <span className="rounded bg-elevated px-2 py-0.5 font-mono text-[11px] text-slate-300">
                    {isAutoplayBlocked
                      ? 'AWAITING GESTURE'
                      : playback?.playbackStatus ?? 'STOPPED'}
                  </span>
                  {currentTrack && (
                    <span className="rounded bg-elevated px-2 py-0.5 font-mono text-[11px] text-slate-400">
                      {currentTrack.sourceType}
                    </span>
                  )}
                </div>

                <h2 className="mt-2 truncate text-2xl font-bold text-white">
                  {currentTrack ? currentTrack.title : 'Queue is idle'}
                </h2>
                <p className="truncate text-sm text-slate-400">
                  {currentTrack
                    ? `${currentTrack.artist}${currentTrack.album ? ` · ${currentTrack.album}` : ''}`
                    : 'Add a track from the library below to begin synchronized playback'}
                </p>

                {/* Scrubber */}
                <div className="mt-4">
                  <input
                    type="range"
                    min={0}
                    max={Math.max(1, durationMs)}
                    value={Math.min(displayPosMs, durationMs)}
                    disabled={!canControlPlayback || !currentTrack}
                    onChange={(e) => handleSeek(Number(e.target.value))}
                    aria-label="Seek playback position"
                    className="h-1.5 w-full cursor-pointer appearance-none rounded-lg bg-elevated accent-accent disabled:cursor-default"
                    style={{
                      background: `linear-gradient(to right, #1db954 ${progressPct}%, #181f2e ${progressPct}%)`,
                    }}
                  />
                  <div className="mt-1.5 flex justify-between font-mono text-xs text-slate-400">
                    <span>{formatDurationMs(displayPosMs)}</span>
                    <span>{formatDurationMs(durationMs)}</span>
                  </div>
                </div>
              </div>
            </div>

            {/* Transport + Skip Voting */}
            <div className="mt-5 flex flex-wrap items-center justify-between gap-4 border-t border-border pt-4">
              <div className="flex items-center gap-2.5">
                {isServerPlaying ? (
                  <button
                    type="button"
                    disabled={!canControlPlayback || !currentTrack}
                    onClick={() => void sendPlaybackAction('PAUSE')}
                    title={canControlPlayback ? 'Pause for all members' : 'Only Host or authorized DJ can pause'}
                    className="inline-flex h-10 items-center gap-2 rounded-full bg-white px-5 text-sm font-semibold text-black transition hover:bg-slate-200 disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    <Pause className="h-4 w-4 fill-current" />
                    <span>Pause</span>
                  </button>
                ) : (
                  <button
                    type="button"
                    disabled={!canControlPlayback || (queue.length === 0 && !currentTrack)}
                    onClick={() => void sendPlaybackAction('PLAY')}
                    title={canControlPlayback ? 'Play for all members' : 'Only Host or authorized DJ can play'}
                    className="inline-flex h-10 items-center gap-2 rounded-full bg-accent px-5 text-sm font-semibold text-black transition hover:bg-accent-hover disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    <Play className="h-4 w-4 fill-current" />
                    <span>Play</span>
                  </button>
                )}

                <button
                  type="button"
                  disabled={!canControlPlayback || !currentTrack}
                  onClick={() => void sendPlaybackAction('SKIP')}
                  title={canControlPlayback ? 'Skip track immediately' : 'Host/DJ skip only'}
                  className="inline-flex h-10 items-center gap-1.5 rounded-full border border-border bg-elevated px-4 text-xs font-medium text-white hover:border-slate-500 disabled:cursor-not-allowed disabled:opacity-40"
                >
                  <SkipForward className="h-4 w-4" />
                  <span>Skip</span>
                </button>

                <div className="ml-2 flex items-center gap-2">
                  <Volume2 className="h-4 w-4 text-slate-400" />
                  <input
                    type="range"
                    min={0}
                    max={1}
                    step={0.05}
                    value={volume}
                    aria-label="Local volume"
                    onChange={(e) => {
                      const v = Number(e.target.value);
                      setVolume(v);
                      engineRef.current?.setVolume(v);
                    }}
                    className="w-20 accent-accent"
                  />
                </div>
              </div>

              {/* Vote to Skip */}
              <div className="flex flex-wrap items-center gap-2.5">
                {currentTrack && voteStatus && (
                  <div className="flex items-center gap-2 rounded-lg border border-border bg-elevated px-3 py-1.5 text-xs">
                    <span className="text-slate-400">
                      Skip votes:{' '}
                      <strong className="font-mono text-white">
                        {voteStatus.currentVotes}/{voteStatus.requiredVotes}
                      </strong>
                    </span>
                    <button
                      type="button"
                      disabled={voteStatus.userHasVoted}
                      onClick={() => void handleVoteSkip(false)}
                      className="inline-flex items-center gap-1 rounded bg-indigo-pulse px-2.5 py-1 font-semibold text-white transition hover:opacity-90 disabled:cursor-not-allowed disabled:opacity-50"
                    >
                      <Vote className="h-3.5 w-3.5" />
                      <span>{voteStatus.userHasVoted ? 'Voted' : 'Vote Skip'}</span>
                    </button>
                    {isHost && (
                      <button
                        type="button"
                        onClick={() => void handleVoteSkip(true)}
                        className="rounded border border-border px-2 py-1 text-[11px] text-slate-300 hover:border-slate-500"
                      >
                        Host Override
                      </button>
                    )}
                  </div>
                )}
              </div>
            </div>
          </div>

          {/* Queue & Library Tabs */}
          <div className="rounded-2xl border border-border bg-surface">
            <div className="flex items-center justify-between border-b border-border px-5 pt-3">
              <div className="flex gap-6">
                <button
                  type="button"
                  onClick={() => setActiveTab('queue')}
                  className={`border-b-2 pb-3 text-sm font-semibold transition ${
                    activeTab === 'queue'
                      ? 'border-accent text-white'
                      : 'border-transparent text-slate-400 hover:text-white'
                  }`}
                >
                  Shared Queue ({queuedItems.length})
                </button>
                <button
                  type="button"
                  onClick={() => setActiveTab('library')}
                  className={`border-b-2 pb-3 text-sm font-semibold transition ${
                    activeTab === 'library'
                      ? 'border-accent text-white'
                      : 'border-transparent text-slate-400 hover:text-white'
                  }`}
                >
                  Add Tracks & Upload ({tracks.length})
                </button>
              </div>
            </div>

            {activeTab === 'queue' ? (
              <div className="divide-y divide-border p-4">
                {queuedItems.length === 0 ? (
                  <div className="py-8 text-center text-sm text-slate-400">
                    No upcoming tracks in queue. Switch to{' '}
                    <button
                      type="button"
                      onClick={() => setActiveTab('library')}
                      className="font-medium text-accent hover:underline"
                    >
                      Add Tracks
                    </button>{' '}
                    to queue music.
                  </div>
                ) : (
                  queuedItems.map((item, idx) => (
                    <div key={item.id} className="flex items-center justify-between gap-3 py-3">
                      <div className="flex min-w-0 items-center gap-3">
                        <span className="w-6 text-center font-mono text-xs text-slate-500">
                          {idx + 1}
                        </span>
                        <div className="min-w-0">
                          <div className="truncate text-sm font-medium text-white">{item.track.title}</div>
                          <div className="truncate text-xs text-slate-400">
                            {item.track.artist} · Added by @{item.addedByUsername} ·{' '}
                            {formatDurationMs(item.track.duration)}
                          </div>
                        </div>
                      </div>

                      <div className="flex items-center gap-1.5">
                        {canManageQueue && (
                          <>
                            <button
                              type="button"
                              disabled={idx === 0}
                              onClick={() => void handleMoveQueueItem(idx, -1)}
                              aria-label="Move up"
                              className="rounded border border-border p-1 text-slate-300 hover:border-slate-500 disabled:opacity-30"
                            >
                              <ArrowUp className="h-3.5 w-3.5" />
                            </button>
                            <button
                              type="button"
                              disabled={idx === queuedItems.length - 1}
                              onClick={() => void handleMoveQueueItem(idx, 1)}
                              aria-label="Move down"
                              className="rounded border border-border p-1 text-slate-300 hover:border-slate-500 disabled:opacity-30"
                            >
                              <ArrowDown className="h-3.5 w-3.5" />
                            </button>
                          </>
                        )}
                        {(canManageQueue || item.addedByUserId === user?.id) && (
                          <button
                            type="button"
                            onClick={() => void handleRemoveQueueItem(item.id)}
                            aria-label="Remove from queue"
                            className="rounded border border-border p-1 text-rose-300 hover:border-rose-500"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        )}
                      </div>
                    </div>
                  ))
                )}

                {playedItems.length > 0 && (
                  <div className="mt-4 pt-4">
                    <div className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
                      Recently Played
                    </div>
                    <div className="space-y-1.5">
                      {playedItems.slice(-5).reverse().map((item) => (
                        <div key={item.id} className="flex items-center justify-between text-xs text-slate-400">
                          <span className="truncate">
                            {item.track.title} — {item.track.artist}
                          </span>
                          <span className="font-mono text-[11px] text-slate-500">{item.status}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            ) : (
              <div className="space-y-6 p-5">
                {!canAddQueue && (
                  <div className="rounded-lg border border-amber-500/30 bg-amber-500/10 px-3 py-2 text-xs text-amber-200">
                    Only the Host and DJs can add tracks in this room.
                  </div>
                )}

                <div className="space-y-2">
                  <div className="text-xs font-semibold uppercase tracking-wider text-slate-400">
                    Hosted & Uploaded Audio Library
                  </div>
                  <div className="divide-y divide-border rounded-xl border border-border bg-canvas/50">
                    {tracks.map((track) => (
                      <div key={track.id} className="flex items-center justify-between gap-3 px-4 py-2.5">
                        <div className="min-w-0">
                          <div className="truncate text-sm font-medium text-white">{track.title}</div>
                          <div className="truncate text-xs text-slate-400">
                            {track.artist} · {formatDurationMs(track.duration)} · {track.sourceType}
                          </div>
                        </div>
                        <button
                          type="button"
                          disabled={!canAddQueue}
                          onClick={() => void handleAddToQueue(track.id)}
                          className="inline-flex shrink-0 items-center gap-1 rounded-lg bg-accent px-3 py-1.5 text-xs font-semibold text-black hover:bg-accent-hover disabled:opacity-40"
                        >
                          <Plus className="h-3.5 w-3.5" />
                          <span>Queue</span>
                        </button>
                      </div>
                    ))}
                  </div>
                </div>

                {canAddQueue && (
                  <div className="grid gap-4 md:grid-cols-2">
                    <form onSubmit={handleUploadTrack} className="space-y-3 rounded-xl border border-border bg-canvas/50 p-4">
                      <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-300">
                        <Upload className="h-3.5 w-3.5 text-accent" />
                        <span>Upload Audio File</span>
                      </div>
                      <input
                        type="text"
                        required
                        placeholder="Track title"
                        value={uploadTitle}
                        onChange={(e) => setUploadTitle(e.target.value)}
                        className="w-full rounded-lg border border-border bg-surface px-3 py-1.5 text-xs text-white focus:border-accent focus:outline-none"
                      />
                      <input
                        type="text"
                        required
                        placeholder="Artist name"
                        value={uploadArtist}
                        onChange={(e) => setUploadArtist(e.target.value)}
                        className="w-full rounded-lg border border-border bg-surface px-3 py-1.5 text-xs text-white focus:border-accent focus:outline-none"
                      />
                      <div className="flex items-center gap-2">
                        <input
                          type="number"
                          min={5}
                          max={3600}
                          required
                          value={uploadDurationSec}
                          onChange={(e) => setUploadDurationSec(Number(e.target.value))}
                          className="w-24 rounded-lg border border-border bg-surface px-2.5 py-1.5 text-xs text-white"
                        />
                        <span className="text-xs text-slate-400">seconds</span>
                      </div>
                      <input
                        type="file"
                        accept=".mp3,.wav,.ogg,.m4a,.aac,.flac,audio/*"
                        required
                        onChange={(e) => setUploadFile(e.target.files?.[0] || null)}
                        className="w-full text-xs text-slate-300"
                      />
                      <button
                        type="submit"
                        disabled={submittingTrack}
                        className="w-full rounded-lg border border-border bg-elevated py-2 text-xs font-semibold text-white hover:border-slate-500 disabled:opacity-50"
                      >
                        Upload & Queue
                      </button>
                    </form>

                    <form onSubmit={handleRegisterExternal} className="space-y-3 rounded-xl border border-border bg-canvas/50 p-4">
                      <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-slate-300">
                        <LinkIcon className="h-3.5 w-3.5 text-indigo-400" />
                        <span>Licensed Audio URL</span>
                      </div>
                      <input
                        type="text"
                        required
                        placeholder="Track title"
                        value={extTitle}
                        onChange={(e) => setExtTitle(e.target.value)}
                        className="w-full rounded-lg border border-border bg-surface px-3 py-1.5 text-xs text-white focus:border-accent focus:outline-none"
                      />
                      <input
                        type="text"
                        required
                        placeholder="Artist name"
                        value={extArtist}
                        onChange={(e) => setExtArtist(e.target.value)}
                        className="w-full rounded-lg border border-border bg-surface px-3 py-1.5 text-xs text-white focus:border-accent focus:outline-none"
                      />
                      <input
                        type="url"
                        required
                        placeholder="https://example.com/audio.mp3"
                        value={extUrl}
                        onChange={(e) => setExtUrl(e.target.value)}
                        className="w-full rounded-lg border border-border bg-surface px-3 py-1.5 text-xs text-white focus:border-accent focus:outline-none"
                      />
                      <div className="flex items-center gap-2">
                        <input
                          type="number"
                          min={5}
                          max={3600}
                          required
                          value={extDurationSec}
                          onChange={(e) => setExtDurationSec(Number(e.target.value))}
                          className="w-24 rounded-lg border border-border bg-surface px-2.5 py-1.5 text-xs text-white"
                        />
                        <span className="text-xs text-slate-400">seconds</span>
                      </div>
                      <button
                        type="submit"
                        disabled={submittingTrack}
                        className="w-full rounded-lg border border-border bg-elevated py-2 text-xs font-semibold text-white hover:border-slate-500 disabled:opacity-50"
                      >
                        Add URL & Queue
                      </button>
                    </form>
                  </div>
                )}
              </div>
            )}
          </div>
        </div>

        {/* Right Sidebar: Members & Presence */}
        <aside className="space-y-4 lg:col-span-4">
          <div className="rounded-2xl border border-border bg-surface p-5">
            <div className="flex items-center justify-between border-b border-border pb-3">
              <div className="flex items-center gap-2 font-semibold text-white">
                <Users className="h-4 w-4 text-accent" />
                <span>Members ({members.length})</span>
              </div>
              <span className="text-xs text-slate-400">Max {room.maxMembers}</span>
            </div>

            <div className="mt-3 space-y-2.5">
              {members.map((m) => (
                <div
                  key={m.userId}
                  className="flex items-center justify-between gap-2 rounded-xl border border-border bg-canvas/50 px-3 py-2.5"
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <span
                        className={`h-2 w-2 rounded-full ${
                          m.connectionStatus === 'ONLINE' ? 'bg-accent' : 'bg-slate-600'
                        }`}
                        title={m.connectionStatus}
                      />
                      <span className="truncate text-sm font-medium text-white">{m.displayName}</span>
                      {m.role === 'HOST' && <Crown className="h-3.5 w-3.5 text-amber-400" />}
                    </div>
                    <div className="pl-4 text-[11px] text-slate-400">
                      @{m.username} · <span className="font-mono text-slate-300">{m.role}</span>
                    </div>
                  </div>

                  {isHost && m.userId !== user?.id && (
                    <div className="flex items-center gap-1">
                      <button
                        type="button"
                        onClick={() =>
                          void handleChangeRole(m.userId, m.role === 'DJ' ? 'LISTENER' : 'DJ')
                        }
                        className="rounded border border-border px-2 py-1 text-[11px] text-slate-300 hover:border-slate-500"
                      >
                        {m.role === 'DJ' ? 'Demote' : 'Make DJ'}
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleTransferHost(m.userId)}
                        title="Transfer Host Privileges"
                        className="rounded border border-amber-500/40 p-1 text-amber-300 hover:bg-amber-500/10"
                      >
                        <Crown className="h-3.5 w-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleKickMember(m.userId)}
                        title="Remove member"
                        className="rounded border border-rose-500/40 p-1 text-rose-300 hover:bg-rose-500/10"
                      >
                        <UserMinus className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          </div>

          <div className="rounded-2xl border border-border bg-surface p-4 text-xs text-slate-400">
            <div className="font-semibold text-slate-200">Room Permissions</div>
            <ul className="mt-2 space-y-1">
              <li>DJ Playback Controls: {room.allowDjPlayback ? 'Enabled' : 'Host Only'}</li>
              <li>Listener Queue Adds: {room.allowListenerAddQueue ? 'Enabled' : 'Restricted'}</li>
              <li>Skip Threshold: {room.skipThresholdPercent}% of active listeners</li>
            </ul>
          </div>
        </aside>
      </div>

      {/* Diagnostics */}
      <SyncDiagnosticsPanel diagnostics={diagnostics} wsState={wsState} onResync={handleResync} />

      {/* Invite Modal */}
      {showInviteModal && (
        <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/70 px-4">
          <div className="w-full max-w-md rounded-2xl border border-border bg-surface p-6">
            <h3 className="text-lg font-semibold text-white">Invite Listeners</h3>
            <p className="mt-1 text-xs text-slate-400">
              Share room code <span className="font-mono text-white">{room.roomCode}</span> or generate an invite link.
            </p>

            <form onSubmit={handleCreateInvite} className="mt-4 space-y-3">
              <div>
                <label className="block text-xs font-medium text-slate-300">
                  Target Username (optional — leave blank for open link)
                </label>
                <input
                  type="text"
                  value={inviteUsername}
                  onChange={(e) => setInviteUsername(e.target.value)}
                  placeholder="username"
                  className="mt-1 w-full rounded-lg border border-border bg-canvas px-3 py-2 text-sm text-white focus:border-accent focus:outline-none"
                />
              </div>
              <button
                type="submit"
                className="w-full rounded-lg bg-accent py-2 text-sm font-semibold text-black hover:bg-accent-hover"
              >
                Generate Invite Link
              </button>
            </form>

            {generatedInviteUrl && (
              <div className="mt-4 rounded-lg border border-border bg-canvas p-3">
                <div className="text-[11px] text-slate-400">Invitation URL</div>
                <div className="mt-1 break-all font-mono text-xs text-accent">{generatedInviteUrl}</div>
                <button
                  type="button"
                  onClick={() => copyText(generatedInviteUrl, 'invite link')}
                  className="mt-2 rounded border border-border px-2.5 py-1 text-xs text-white"
                >
                  Copy URL
                </button>
              </div>
            )}

            <div className="mt-5 flex justify-end">
              <button
                type="button"
                onClick={() => setShowInviteModal(false)}
                className="rounded-lg border border-border px-4 py-1.5 text-xs text-slate-300"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Host Settings Modal */}
      {showSettingsModal && (
        <div className="fixed inset-0 z-40 flex items-center justify-center bg-black/70 px-4">
          <form onSubmit={handleSaveSettings} className="w-full max-w-md space-y-4 rounded-2xl border border-border bg-surface p-6">
            <h3 className="text-lg font-semibold text-white">Room Settings</h3>
            <div>
              <label className="block text-xs font-medium text-slate-300">Room Name</label>
              <input
                type="text"
                required
                value={settingsName}
                onChange={(e) => setSettingsName(e.target.value)}
                className="mt-1 w-full rounded-lg border border-border bg-canvas px-3 py-2 text-sm text-white"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-300">Skip Vote Threshold (%)</label>
              <input
                type="number"
                min={10}
                max={100}
                value={settingsSkipPercent}
                onChange={(e) => setSettingsSkipPercent(Number(e.target.value))}
                className="mt-1 w-full rounded-lg border border-border bg-canvas px-3 py-2 text-sm text-white"
              />
            </div>
            <label className="flex items-center gap-2 text-sm text-slate-300">
              <input
                type="checkbox"
                checked={settingsPrivate}
                onChange={(e) => setSettingsPrivate(e.target.checked)}
              />
              <span>Private (invite-only)</span>
            </label>
            <label className="flex items-center gap-2 text-sm text-slate-300">
              <input
                type="checkbox"
                checked={settingsDjPlayback}
                onChange={(e) => setSettingsDjPlayback(e.target.checked)}
              />
              <span>Allow DJs to control playback</span>
            </label>
            <label className="flex items-center gap-2 text-sm text-slate-300">
              <input
                type="checkbox"
                checked={settingsListenerQueue}
                onChange={(e) => setSettingsListenerQueue(e.target.checked)}
              />
              <span>Allow listeners to add tracks</span>
            </label>
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowSettingsModal(false)}
                className="rounded-lg border border-border px-4 py-2 text-xs text-slate-300"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="rounded-lg bg-accent px-4 py-2 text-xs font-semibold text-black"
              >
                Save Settings
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
