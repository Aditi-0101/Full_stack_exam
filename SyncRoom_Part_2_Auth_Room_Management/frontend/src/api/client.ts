import type {
  AdminStatsDto,
  AuthResponse,
  HostChangedEventDto,
  InvitationDto,
  MemberDto,
  PlaybackEventDto,
  QueueItemDto,
  RoomDto,
  RoomRole,
  RoomSnapshotDto,
  TrackDto,
  UserSummary,
  VoteStatusDto,
} from '../types/api';

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) || '';

export class ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

export function resolveAudioUrl(url: string): string {
  if (url.startsWith('http://') || url.startsWith('https://')) {
    return url;
  }
  return `${API_BASE}${url}`;
}

function getStoredToken(): string | null {
  return localStorage.getItem('syncroom_token');
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const token = getStoredToken();
  const headers = new Headers(options.headers);
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (!(options.body instanceof FormData) && options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  if (res.status === 204) {
    return undefined as T;
  }

  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) {
    const msg = data?.message || data?.error || `Request failed (${res.status})`;
    throw new ApiError(res.status, msg);
  }
  return data as T;
}

export const api = {
  auth: {
    register: (body: { username: string; email: string; password: string; displayName: string }) =>
      request<AuthResponse>('/api/auth/register', { method: 'POST', body: JSON.stringify(body) }),
    login: (body: { usernameOrEmail: string; password: string }) =>
      request<AuthResponse>('/api/auth/login', { method: 'POST', body: JSON.stringify(body) }),
    me: () => request<UserSummary>('/api/auth/me'),
  },
  rooms: {
    listPublic: () => request<RoomDto[]>('/api/rooms'),
    listRecent: () => request<RoomDto[]>('/api/rooms/recent'),
    listInvitations: () => request<InvitationDto[]>('/api/rooms/invitations'),
    create: (body: {
      name: string;
      isPrivate: boolean;
      maxMembers?: number;
      allowDjPlayback?: boolean;
      allowListenerAddQueue?: boolean;
      skipThresholdPercent?: number;
    }) => request<RoomDto>('/api/rooms', { method: 'POST', body: JSON.stringify(body) }),
    getSnapshot: (roomId: number) => request<RoomSnapshotDto>(`/api/rooms/${roomId}`),
    join: (roomId: number, inviteToken?: string) =>
      request<RoomDto>(`/api/rooms/${roomId}/join`, {
        method: 'POST',
        body: JSON.stringify({ inviteToken: inviteToken || null }),
      }),
    joinByCode: (body: { roomCode?: string; inviteToken?: string }) =>
      request<RoomDto>('/api/rooms/join-by-code', { method: 'POST', body: JSON.stringify(body) }),
    leave: (roomId: number) => request<void>(`/api/rooms/${roomId}/leave`, { method: 'POST' }),
    members: (roomId: number) => request<MemberDto[]>(`/api/rooms/${roomId}/members`),
    invite: (roomId: number, body: { targetUsername?: string; expiresInHours?: number }) =>
      request<InvitationDto>(`/api/rooms/${roomId}/invite`, { method: 'POST', body: JSON.stringify(body) }),
    updateSettings: (
      roomId: number,
      body: {
        name?: string;
        isPrivate?: boolean;
        maxMembers?: number;
        allowDjPlayback?: boolean;
        allowListenerAddQueue?: boolean;
        skipThresholdPercent?: number;
      }
    ) => request<RoomDto>(`/api/rooms/${roomId}/settings`, { method: 'PATCH', body: JSON.stringify(body) }),
    updateMemberRole: (roomId: number, userId: number, role: RoomRole) =>
      request<MemberDto>(`/api/rooms/${roomId}/members/${userId}/role`, {
        method: 'PUT',
        body: JSON.stringify({ role }),
      }),
    removeMember: (roomId: number, userId: number) =>
      request<void>(`/api/rooms/${roomId}/members/${userId}`, { method: 'DELETE' }),
    close: (roomId: number) => request<void>(`/api/rooms/${roomId}/close`, { method: 'POST' }),
    transferHost: (roomId: number, targetUserId: number) =>
      request<HostChangedEventDto>(`/api/rooms/${roomId}/host/transfer`, {
        method: 'POST',
        body: JSON.stringify({ targetUserId }),
      }),
  },
  playback: {
    get: (roomId: number) => request<PlaybackEventDto>(`/api/rooms/${roomId}/playback`),
    command: (
      roomId: number,
      body: { action: 'PLAY' | 'PAUSE' | 'SEEK' | 'SKIP' | 'SYNC_REQUEST'; positionMs?: number; queueItemId?: number }
    ) => request<PlaybackEventDto>(`/api/rooms/${roomId}/playback`, { method: 'POST', body: JSON.stringify(body) }),
  },
  queue: {
    get: (roomId: number) => request<QueueItemDto[]>(`/api/rooms/${roomId}/queue`),
    add: (roomId: number, trackId: number, playImmediately = false) =>
      request<QueueItemDto[]>(`/api/rooms/${roomId}/queue`, {
        method: 'POST',
        body: JSON.stringify({ trackId, playImmediately }),
      }),
    remove: (roomId: number, itemId: number) =>
      request<QueueItemDto[]>(`/api/rooms/${roomId}/queue/${itemId}`, { method: 'DELETE' }),
    reorder: (roomId: number, orderedItemIds: number[]) =>
      request<QueueItemDto[]>(`/api/rooms/${roomId}/queue/reorder`, {
        method: 'PUT',
        body: JSON.stringify({ orderedItemIds }),
      }),
  },
  votes: {
    status: (roomId: number) => request<VoteStatusDto>(`/api/rooms/${roomId}/votes`),
    skip: (roomId: number, override = false) =>
      request<VoteStatusDto>(`/api/rooms/${roomId}/votes/skip`, {
        method: 'POST',
        body: JSON.stringify({ override }),
      }),
  },
  tracks: {
    list: () => request<TrackDto[]>('/api/tracks'),
    registerExternal: (body: {
      title: string;
      artist: string;
      album?: string;
      duration: number;
      audioSourceUrl: string;
    }) => request<TrackDto>('/api/tracks', { method: 'POST', body: JSON.stringify(body) }),
    upload: (formData: FormData) =>
      request<TrackDto>('/api/tracks/upload', { method: 'POST', body: formData }),
  },
  admin: {
    stats: () => request<AdminStatsDto>('/api/admin/stats'),
    users: () => request<UserSummary[]>('/api/admin/users'),
    updateUser: (userId: number, body: { enabled?: boolean; platformRole?: 'USER' | 'ADMIN' }) =>
      request<UserSummary>(`/api/admin/users/${userId}`, { method: 'PATCH', body: JSON.stringify(body) }),
    rooms: () => request<RoomDto[]>('/api/admin/rooms'),
    closeRoom: (roomId: number) => request<RoomDto>(`/api/admin/rooms/${roomId}/close`, { method: 'POST' }),
  },
};
