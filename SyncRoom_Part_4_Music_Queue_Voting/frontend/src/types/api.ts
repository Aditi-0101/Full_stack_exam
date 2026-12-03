export type PlatformRole = 'USER' | 'ADMIN';
export type RoomRole = 'HOST' | 'DJ' | 'LISTENER';
export type RoomStatus = 'ACTIVE' | 'CLOSED';
export type ConnectionStatus = 'ONLINE' | 'OFFLINE' | 'RECONNECTING';
export type QueueItemStatus = 'QUEUED' | 'PLAYING' | 'PLAYED' | 'SKIPPED' | 'REMOVED';
export type PlaybackStatus = 'PLAYING' | 'PAUSED' | 'STOPPED';
export type PlaybackEventType =
  | 'PLAY'
  | 'PAUSE'
  | 'SEEK'
  | 'TRACK_CHANGED'
  | 'PLAYBACK_SYNC'
  | 'ROOM_SNAPSHOT';

export interface UserSummary {
  id: number;
  username: string;
  email: string;
  displayName: string;
  platformRole: PlatformRole;
  enabled: boolean;
  createdAt: string;
}

export interface AuthResponse {
  token: string;
  user: UserSummary;
}

export interface RoomDto {
  id: number;
  roomCode: string;
  name: string;
  hostId: number;
  hostUsername: string;
  isPrivate: boolean;
  maxMembers: number;
  allowDjPlayback: boolean;
  allowListenerAddQueue: boolean;
  skipThresholdPercent: number;
  status: RoomStatus;
  memberCount: number;
  createdAt: string;
}

export interface MemberDto {
  id: number;
  userId: number;
  username: string;
  displayName: string;
  role: RoomRole;
  connectionStatus: ConnectionStatus;
  joinedAt: string;
  lastActiveAt: string;
}

export interface TrackDto {
  id: number;
  title: string;
  artist: string;
  album: string | null;
  duration: number;
  artworkUrl: string | null;
  audioSourceUrl: string;
  sourceType: 'DEMO' | 'UPLOADED' | 'EXTERNAL_LICENSED';
  uploadedByUsername: string;
  createdAt: string;
}

export interface QueueItemDto {
  id: number;
  roomId: number;
  track: TrackDto;
  addedByUserId: number;
  addedByUsername: string;
  position: number;
  status: QueueItemStatus;
  addedAt: string;
}

export interface PlaybackEventDto {
  roomId: number;
  trackId: number | null;
  queueItemId: number | null;
  track: TrackDto | null;
  playbackStatus: PlaybackStatus;
  positionMs: number;
  serverTimestamp: number;
  sequenceNumber: number;
  votingRound: number;
  eventType: PlaybackEventType;
  updatedByUserId: number | null;
  updatedByUsername: string | null;
}

export interface VoteStatusDto {
  roomId: number;
  trackId: number | null;
  votingRound: number;
  currentVotes: number;
  requiredVotes: number;
  eligibleVoters: number;
  thresholdPercent: number;
  userHasVoted: boolean;
  skipped: boolean;
}

export interface RoomSnapshotDto {
  room: RoomDto;
  members: MemberDto[];
  playback: PlaybackEventDto;
  queue: QueueItemDto[];
  voteStatus: VoteStatusDto;
  serverTimestamp: number;
}

export interface InvitationDto {
  id: number;
  roomId: number;
  roomName: string;
  roomCode: string;
  inviteToken: string;
  invitedByUsername: string;
  invitedUsername: string | null;
  status: 'PENDING' | 'ACCEPTED' | 'REVOKED' | 'EXPIRED';
  expiresAt: string;
  createdAt: string;
}

export interface PresenceEventDto {
  roomId: number;
  userId: number;
  username: string;
  displayName: string;
  role: RoomRole;
  connectionStatus: ConnectionStatus;
  eventType: string;
  memberCount: number;
  serverTimestamp: number;
}

export interface HostChangedEventDto {
  roomId: number;
  previousHostId: number;
  previousHostUsername: string;
  newHostId: number;
  newHostUsername: string;
  reason: string;
  serverTimestamp: number;
}

export interface ClockSyncPong {
  clientSendTimeMs: number;
  serverReceiveTimeMs: number;
  serverSendTimeMs: number;
}

export interface AdminStatsDto {
  totalUsers: number;
  enabledUsers: number;
  totalRooms: number;
  activeRooms: number;
  totalTracks: number;
  onlineConnections: number;
}
