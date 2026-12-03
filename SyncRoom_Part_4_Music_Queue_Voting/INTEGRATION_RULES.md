# INTEGRATION RULES — Package 4: Music Library, Queue and Voting

## 1. Cross-Module Communication Overview
Package 4 manages tracks, audio streaming, the collaborative room queue, and skip voting, coordinating closely with Package 3 for playback transitions and Package 2 for room/role authorization.

## 2. Services Package 4 Depends On
- **Package 2 (Auth & Rooms)**:
  - `RoomAuthorizationService` validates `requireActiveRoom`, `requireActiveMember`, `requireQueueAddPermission`, and `requireQueueManagePermission`.
  - `MemberRepository` is queried by `VoteService` to count active/online eligible voters.
  - `DtoMapper` converts `Track` and `QueueItem` entities to DTOs.
- **Package 3 (Playback & Synchronization)**:
  - `PlaybackStateRepository.findByRoomIdForUpdate(roomId)` is locked inside `QueueService` and `VoteService` transactions to serialize concurrent queue/vote mutations with playback state.
  - `PlaybackSyncService.startQueueItemIfRequested(...)` is called by `QueueService.addTrack(...)` when adding a track to an idle room or when `playImmediately=true`.
  - `PlaybackSyncService.advanceToNextTrackLocked(...)` is called by `VoteService.voteSkip(...)` when the skip vote threshold is reached or a host overrides voting.
  - `AfterCommitBroadcaster` publishes `/topic/rooms/{id}/queue` and `/topic/rooms/{id}/votes` updates after DB commit.

## 3. APIs & Interfaces Package 4 Exposes
- `QueueService`: `getQueue`, `addTrack`, `removeItem`, `reorderQueue` (called by `QueueController`, `RoomService`, and `WsRoomController`).
- `VoteService`: `getVoteStatus`, `voteSkip` (called by `VoteController`, `RoomService`, and `WsRoomController`).
- `TrackService`: `listAllTracks`, `getTrackEntity`, `registerExternalTrack`, `uploadAudioTrack`.
- `DemoAudioGenerator`: `ensureDemoTrackFile`, `getStorageDir` (called by `SeedDataInitializer` and `AudioStreamController`).
- REST Endpoints: `/api/tracks/**`, `/api/audio/{filename}`, `/api/rooms/{id}/queue/**`, `/api/rooms/{id}/votes/**`.

## 4. Shared Contracts That Must NOT Change Independently
- `QueueItemStatus` (`QUEUED`, `PLAYING`, `PLAYED`, `SKIPPED`, `REMOVED`) and `VoteType` (`SKIP`).
- `TrackDto`, `QueueItemDto`, and `VoteStatusDto` JSON schemas consumed by Part 1 and Part 3.
- DB uniqueness constraint `uk_votes_round_user (room_id, track_id, voting_round, user_id)` in `V1__init_schema.sql`.

## 5. Coordination Protocol
- Coordinate with **Part 3** before changing how `QueueService` or `VoteService` interacts with `PlaybackState` locks or `PlaybackSyncService` transitions.
- Coordinate with **Part 2** if `SeedDataInitializer` demo track seeding or `SecurityConfig` `/api/audio/**` rules need updates.
- Coordinate with **Part 1** before altering any track/queue/vote REST response field.
