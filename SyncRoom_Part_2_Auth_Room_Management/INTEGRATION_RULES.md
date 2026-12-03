# INTEGRATION RULES — Package 2: Authentication and Room Management

## 1. Cross-Module Communication Overview
Package 2 serves as the security, user identity, room lifecycle, and membership authorization backbone for the entire SyncRoom backend and frontend.

## 2. Services Package 2 Depends On
- **Package 3**:
  - `AfterCommitBroadcaster` — used by `RoomService`, `HostHandoverService`, `PresenceService`, and `AdminService` to publish STOMP events safely after DB commit.
  - `PlaybackSyncService` — called when creating an initial `PlaybackState` or cancelling auto-advance when a room closes, and by `RoomService.getRoomSnapshot` to fetch the current `PlaybackEventDto`.
- **Package 4**:
  - `QueueService` & `VoteService` — called by `RoomService.getRoomSnapshot` to assemble `RoomSnapshotDto`.

## 3. APIs & Interfaces Package 2 Exposes
- `RoomAuthorizationService`:
  - `requireActiveRoom(roomId)`
  - `requireActiveMember(roomId, userId)`
  - `requirePlaybackPermission(room, userId)` (used by Package 3)
  - `requireQueueAddPermission(room, userId)` & `requireQueueManagePermission(room, userId)` (used by Package 4)
  - `requireHost(room, userId)`
- `WebSocketAuthChannelInterceptor`: authenticates STOMP `CONNECT` frames and enforces room membership on `/topic/rooms/{id}/**` and `/app/rooms/{id}/**`.
- REST Endpoints: `/api/auth/**`, `/api/rooms/**`, `/api/rooms/{id}/host/transfer`, `/api/admin/**`.

## 4. Shared Contracts That Must NOT Change Independently
- `UserPrincipal` (`id`, `username`, `platformRole`) relied upon by `@AuthenticationPrincipal` and WebSocket `Principal` across Parts 3 and 4.
- `RoomRole` (`HOST`, `DJ`, `LISTENER`) and `PlatformRole` (`USER`, `ADMIN`) enum values.
- `RoomSnapshotDto` field structure consumed by Package 1 and Package 3.
- Security permit rules in `SecurityConfig` (`/api/auth/**`, `/ws/**`, `/ws-native/**`, `GET /api/audio/**`, `GET /api/health`).

## 5. Coordination Protocol
- Never alter `RoomAuthorizationService` method signatures or permission semantics without notifying Parts 3 and 4.
- Any database column addition to `users`, `rooms`, `members`, or `room_invitations` requires a new sequential Flyway migration (`V2__...sql`) approved by the team lead.
