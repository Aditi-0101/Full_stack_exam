import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { Lock, Globe, Plus, LogIn, Mail, Users, ArrowRight } from 'lucide-react';
import { api, ApiError } from '../api/client';
import type { InvitationDto, RoomDto } from '../types/api';

export function DashboardPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  const [publicRooms, setPublicRooms] = useState<RoomDto[]>([]);
  const [recentRooms, setRecentRooms] = useState<RoomDto[]>([]);
  const [invitations, setInvitations] = useState<InvitationDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Join by code / invite token
  const [joinInput, setJoinInput] = useState(searchParams.get('code') || '');
  const [joining, setJoining] = useState(false);

  // Create room form
  const [showCreate, setShowCreate] = useState(searchParams.get('create') === '1');
  const [roomName, setRoomName] = useState('');
  const [isPrivate, setIsPrivate] = useState(false);
  const [maxMembers, setMaxMembers] = useState(25);
  const [allowDjPlayback, setAllowDjPlayback] = useState(false);
  const [allowListenerAddQueue, setAllowListenerAddQueue] = useState(true);
  const [skipThresholdPercent, setSkipThresholdPercent] = useState(50);
  const [creating, setCreating] = useState(false);

  const loadDashboard = async () => {
    setLoading(true);
    setError(null);
    try {
      const [pub, rec, inv] = await Promise.all([
        api.rooms.listPublic(),
        api.rooms.listRecent(),
        api.rooms.listInvitations(),
      ]);
      setPublicRooms(pub);
      setRecentRooms(rec);
      setInvitations(inv);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load rooms');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    void loadDashboard();
  }, []);

  const handleCreateRoom = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreating(true);
    setError(null);
    try {
      const created = await api.rooms.create({
        name: roomName,
        isPrivate,
        maxMembers,
        allowDjPlayback,
        allowListenerAddQueue,
        skipThresholdPercent,
      });
      navigate(`/rooms/${created.id}`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not create room');
      setCreating(false);
    }
  };

  const handleJoinByCodeOrToken = async (e: React.FormEvent) => {
    e.preventDefault();
    const val = joinInput.trim();
    if (!val) return;
    setJoining(true);
    setError(null);
    try {
      const isToken = val.length > 16;
      const room = await api.rooms.joinByCode(isToken ? { inviteToken: val } : { roomCode: val.toUpperCase() });
      navigate(`/rooms/${room.id}`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not join room');
      setJoining(false);
    }
  };

  const handleEnterPublicRoom = async (roomId: number) => {
    setError(null);
    try {
      await api.rooms.join(roomId);
      navigate(`/rooms/${roomId}`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not join room');
    }
  };

  const handleAcceptInvite = async (inv: InvitationDto) => {
    setError(null);
    try {
      await api.rooms.join(inv.roomId, inv.inviteToken);
      navigate(`/rooms/${inv.roomId}`);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not accept invitation');
    }
  };

  return (
    <div className="mx-auto max-w-7xl space-y-8 px-4 py-8 sm:px-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-white">Listening Hub</h1>
          <p className="text-sm text-slate-400">Create a room, enter a room code, or rejoin an active session.</p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <form onSubmit={handleJoinByCodeOrToken} className="flex items-center gap-2">
            <input
              type="text"
              value={joinInput}
              onChange={(e) => setJoinInput(e.target.value)}
              placeholder="Room code or invite token"
              className="w-52 rounded-lg border border-border bg-surface px-3 py-2 font-mono text-sm text-white placeholder:text-slate-500 focus:border-accent focus:outline-none"
            />
            <button
              type="submit"
              disabled={joining}
              className="inline-flex items-center gap-1.5 rounded-lg border border-border bg-elevated px-3.5 py-2 text-sm font-medium text-white transition hover:border-slate-500 disabled:opacity-60"
            >
              <LogIn className="h-4 w-4" />
              <span>{joining ? 'Joining...' : 'Join'}</span>
            </button>
          </form>

          <button
            type="button"
            onClick={() => setShowCreate((v) => !v)}
            className="inline-flex items-center gap-1.5 rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-black transition hover:bg-accent-hover"
          >
            <Plus className="h-4 w-4" />
            <span>Create Room</span>
          </button>
        </div>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-4 py-3 text-sm text-rose-300">
          {error}
        </div>
      )}

      {showCreate && (
        <form onSubmit={handleCreateRoom} className="rounded-2xl border border-border bg-surface p-6">
          <h2 className="text-lg font-semibold text-white">New Listening Room</h2>
          <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <div>
              <label className="block text-xs font-medium text-slate-300">Room Name</label>
              <input
                type="text"
                required
                minLength={2}
                maxLength={80}
                value={roomName}
                onChange={(e) => setRoomName(e.target.value)}
                placeholder="Late Night Synth"
                className="mt-1.5 w-full rounded-lg border border-border bg-canvas px-3 py-2 text-sm text-white focus:border-accent focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-300">Max Members</label>
              <input
                type="number"
                min={2}
                max={100}
                value={maxMembers}
                onChange={(e) => setMaxMembers(Number(e.target.value))}
                className="mt-1.5 w-full rounded-lg border border-border bg-canvas px-3 py-2 text-sm text-white focus:border-accent focus:outline-none"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-300">Skip Vote Threshold (%)</label>
              <input
                type="number"
                min={10}
                max={100}
                value={skipThresholdPercent}
                onChange={(e) => setSkipThresholdPercent(Number(e.target.value))}
                className="mt-1.5 w-full rounded-lg border border-border bg-canvas px-3 py-2 text-sm text-white focus:border-accent focus:outline-none"
              />
            </div>
          </div>

          <div className="mt-4 flex flex-wrap gap-6 text-sm text-slate-300">
            <label className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={isPrivate}
                onChange={(e) => setIsPrivate(e.target.checked)}
                className="h-4 w-4 rounded border-border accent-accent"
              />
              <span>Private (invite-only)</span>
            </label>
            <label className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={allowDjPlayback}
                onChange={(e) => setAllowDjPlayback(e.target.checked)}
                className="h-4 w-4 rounded border-border accent-accent"
              />
              <span>Allow DJs to control playback</span>
            </label>
            <label className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={allowListenerAddQueue}
                onChange={(e) => setAllowListenerAddQueue(e.target.checked)}
                className="h-4 w-4 rounded border-border accent-accent"
              />
              <span>Allow listeners to queue tracks</span>
            </label>
          </div>

          <div className="mt-5 flex justify-end gap-3">
            <button
              type="button"
              onClick={() => setShowCreate(false)}
              className="rounded-lg border border-border px-4 py-2 text-sm text-slate-300 hover:text-white"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={creating}
              className="rounded-lg bg-accent px-5 py-2 text-sm font-semibold text-black hover:bg-accent-hover disabled:opacity-60"
            >
              {creating ? 'Creating...' : 'Launch Room'}
            </button>
          </div>
        </form>
      )}

      {invitations.length > 0 && (
        <section className="space-y-3">
          <h2 className="flex items-center gap-2 text-base font-semibold text-white">
            <Mail className="h-4 w-4 text-accent" />
            <span>Pending Room Invitations</span>
          </h2>
          <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-3">
            {invitations.map((inv) => (
              <div key={inv.id} className="flex items-center justify-between rounded-xl border border-accent/30 bg-surface p-4">
                <div>
                  <div className="font-semibold text-white">{inv.roomName}</div>
                  <div className="text-xs text-slate-400">
                    Invited by @{inv.invitedByUsername} · Code <span className="font-mono">{inv.roomCode}</span>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => handleAcceptInvite(inv)}
                  className="rounded-lg bg-accent px-3 py-1.5 text-xs font-semibold text-black hover:bg-accent-hover"
                >
                  Accept
                </button>
              </div>
            ))}
          </div>
        </section>
      )}

      <section className="space-y-3">
        <h2 className="text-base font-semibold text-white">Your Active Rooms</h2>
        {loading ? (
          <div className="text-sm text-slate-400">Loading rooms...</div>
        ) : recentRooms.length === 0 ? (
          <div className="rounded-xl border border-dashed border-border bg-surface/50 p-6 text-sm text-slate-400">
            You have not joined any active rooms yet. Create one or join from the public list below.
          </div>
        ) : (
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {recentRooms.map((room) => (
              <RoomCard key={room.id} room={room} actionLabel="Re-enter" onSelect={() => navigate(`/rooms/${room.id}`)} />
            ))}
          </div>
        )}
      </section>

      <section className="space-y-3">
        <h2 className="text-base font-semibold text-white">Public Listening Rooms</h2>
        {loading ? (
          <div className="text-sm text-slate-400">Loading public rooms...</div>
        ) : publicRooms.length === 0 ? (
          <div className="rounded-xl border border-dashed border-border bg-surface/50 p-6 text-sm text-slate-400">
            No public rooms are active right now. Start one!
          </div>
        ) : (
          <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
            {publicRooms.map((room) => (
              <RoomCard key={room.id} room={room} actionLabel="Join Room" onSelect={() => handleEnterPublicRoom(room.id)} />
            ))}
          </div>
        )}
      </section>
    </div>
  );
}

function RoomCard({
  room,
  actionLabel,
  onSelect,
}: {
  room: RoomDto;
  actionLabel: string;
  onSelect: () => void;
}) {
  return (
    <div className="flex flex-col justify-between rounded-xl border border-border bg-surface p-5 transition hover:border-slate-600">
      <div>
        <div className="flex items-start justify-between gap-2">
          <h3 className="font-semibold text-white">{room.name}</h3>
          <span className="inline-flex items-center gap-1 rounded-full border border-border bg-elevated px-2 py-0.5 text-[11px] text-slate-300">
            {room.isPrivate ? <Lock className="h-3 w-3 text-amber-400" /> : <Globe className="h-3 w-3 text-accent" />}
            {room.isPrivate ? 'Private' : 'Public'}
          </span>
        </div>
        <div className="mt-1 text-xs text-slate-400">
          Host: @{room.hostUsername} · Code <span className="font-mono text-slate-200">{room.roomCode}</span>
        </div>
      </div>

      <div className="mt-4 flex items-center justify-between border-t border-border pt-3">
        <div className="flex items-center gap-1.5 text-xs text-slate-400">
          <Users className="h-3.5 w-3.5" />
          <span>
            {room.memberCount} / {room.maxMembers}
          </span>
        </div>
        <button
          type="button"
          onClick={onSelect}
          className="inline-flex items-center gap-1 text-xs font-semibold text-accent hover:text-accent-hover"
        >
          <span>{actionLabel}</span>
          <ArrowRight className="h-3.5 w-3.5" />
        </button>
      </div>
    </div>
  );
}
