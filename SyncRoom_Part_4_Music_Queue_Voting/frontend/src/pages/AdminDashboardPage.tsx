import { useEffect, useState } from 'react';
import { api, ApiError } from '../api/client';
import type { AdminStatsDto, RoomDto, UserSummary } from '../types/api';

export function AdminDashboardPage() {
  const [stats, setStats] = useState<AdminStatsDto | null>(null);
  const [users, setUsers] = useState<UserSummary[]>([]);
  const [rooms, setRooms] = useState<RoomDto[]>([]);
  const [error, setError] = useState<string | null>(null);

  const loadAll = async () => {
    setError(null);
    try {
      const [s, u, r] = await Promise.all([api.admin.stats(), api.admin.users(), api.admin.rooms()]);
      setStats(s);
      setUsers(u);
      setRooms(r);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load admin data');
    }
  };

  useEffect(() => {
    void loadAll();
  }, []);

  const toggleUserEnabled = async (u: UserSummary) => {
    try {
      const updated = await api.admin.updateUser(u.id, { enabled: !u.enabled });
      setUsers((prev) => prev.map((x) => (x.id === u.id ? updated : x)));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not update user');
    }
  };

  const togglePlatformRole = async (u: UserSummary) => {
    try {
      const nextRole = u.platformRole === 'ADMIN' ? 'USER' : 'ADMIN';
      const updated = await api.admin.updateUser(u.id, { platformRole: nextRole });
      setUsers((prev) => prev.map((x) => (x.id === u.id ? updated : x)));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not update user role');
    }
  };

  const handleCloseRoom = async (roomId: number) => {
    try {
      const updated = await api.admin.closeRoom(roomId);
      setRooms((prev) => prev.map((r) => (r.id === roomId ? updated : r)));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not close room');
    }
  };

  return (
    <div className="mx-auto max-w-7xl space-y-8 px-4 py-8 sm:px-6">
      <div>
        <h1 className="text-2xl font-bold text-white">Platform Administration</h1>
        <p className="text-sm text-slate-400">Operational metrics, user access controls, and room moderation.</p>
      </div>

      {error && (
        <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-4 py-3 text-sm text-rose-300">
          {error}
        </div>
      )}

      {stats && (
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-6">
          {[
            { label: 'Total Users', value: stats.totalUsers },
            { label: 'Enabled Users', value: stats.enabledUsers },
            { label: 'Total Rooms', value: stats.totalRooms },
            { label: 'Active Rooms', value: stats.activeRooms },
            { label: 'Tracks', value: stats.totalTracks },
            { label: 'Online Sessions', value: stats.onlineConnections },
          ].map((stat) => (
            <div key={stat.label} className="rounded-xl border border-border bg-surface p-4">
              <div className="text-xs text-slate-400">{stat.label}</div>
              <div className="mt-1 font-mono text-2xl font-bold text-white">{stat.value}</div>
            </div>
          ))}
        </div>
      )}

      <section className="rounded-xl border border-border bg-surface">
        <div className="border-b border-border px-5 py-3.5">
          <h2 className="text-base font-semibold text-white">Rooms Moderation</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border text-xs uppercase text-slate-400">
              <tr>
                <th className="px-5 py-3">Room</th>
                <th className="px-5 py-3">Code</th>
                <th className="px-5 py-3">Host</th>
                <th className="px-5 py-3">Members</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {rooms.map((r) => (
                <tr key={r.id}>
                  <td className="px-5 py-3 font-medium text-white">{r.name}</td>
                  <td className="px-5 py-3 font-mono text-xs text-slate-300">{r.roomCode}</td>
                  <td className="px-5 py-3 text-slate-300">@{r.hostUsername}</td>
                  <td className="px-5 py-3 text-slate-300">
                    {r.memberCount} / {r.maxMembers}
                  </td>
                  <td className="px-5 py-3">
                    <span
                      className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                        r.status === 'ACTIVE' ? 'bg-accent/15 text-accent' : 'bg-slate-700 text-slate-300'
                      }`}
                    >
                      {r.status}
                    </span>
                  </td>
                  <td className="px-5 py-3 text-right">
                    {r.status === 'ACTIVE' && (
                      <button
                        type="button"
                        onClick={() => handleCloseRoom(r.id)}
                        className="rounded-md border border-rose-500/40 bg-rose-500/10 px-2.5 py-1 text-xs font-medium text-rose-300 hover:bg-rose-500/20"
                      >
                        Force Close
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="rounded-xl border border-border bg-surface">
        <div className="border-b border-border px-5 py-3.5">
          <h2 className="text-base font-semibold text-white">Users</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-border text-xs uppercase text-slate-400">
              <tr>
                <th className="px-5 py-3">Username</th>
                <th className="px-5 py-3">Email</th>
                <th className="px-5 py-3">Role</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3 text-right">Controls</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {users.map((u) => (
                <tr key={u.id}>
                  <td className="px-5 py-3 font-medium text-white">@{u.username}</td>
                  <td className="px-5 py-3 text-slate-400">{u.email}</td>
                  <td className="px-5 py-3 font-mono text-xs text-slate-300">{u.platformRole}</td>
                  <td className="px-5 py-3">
                    <span className={u.enabled ? 'text-accent' : 'text-rose-400'}>
                      {u.enabled ? 'Enabled' : 'Disabled'}
                    </span>
                  </td>
                  <td className="space-x-2 px-5 py-3 text-right">
                    <button
                      type="button"
                      onClick={() => togglePlatformRole(u)}
                      className="rounded-md border border-border px-2.5 py-1 text-xs text-slate-300 hover:border-slate-500"
                    >
                      Toggle Admin
                    </button>
                    <button
                      type="button"
                      onClick={() => toggleUserEnabled(u)}
                      className="rounded-md border border-border px-2.5 py-1 text-xs text-slate-300 hover:border-slate-500"
                    >
                      {u.enabled ? 'Disable' : 'Enable'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
