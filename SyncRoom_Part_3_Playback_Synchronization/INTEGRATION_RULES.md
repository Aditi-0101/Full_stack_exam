# INTEGRATION RULES — Package 3: Real-Time Playback and Synchronization

## 1. Cross-Module Communication Overview
Package 3 owns the authoritative server playback timeline (`PlaybackState` + `PlaybackSyncService`), STOMP transport (`WebSocketConfig` + `WsRoomController`), and client synchronization/audio engines (`AudioPlaybackEngine`, `ClockSyncEstimator`, `StompRoomClient`).

## 2. Services Package 3 Depends On
- **Package 2 (Auth & Rooms)**:
  - `WebSocketAuthChannelInterceptor` (Part 2) authenticates STOMP connections and checks room membership on every `/topic/rooms/{id}/**` and `/app/rooms/{id}/**` frame.
  - `RoomAuthorizationService` validates `requireActiveRoom`, `requireActiveMember`, and `requirePlaybackPermission`.
  - `PresenceService` & `RoomService` are invoked by `WsRoomController` on `/app/rooms/{id}/presence`.
- **Package 4 (Music, Queue & Voting)**:
  - `QueueItemRepository` is queried inside `PlaybackSyncService.advanceToNextTrackLocked(...)` to mark the finished item `PLAYED`/`SKIPPED` and promote the next `QUEUED` item.
  - `QueueService` and `VoteService` are invoked by `WsRoomController` for `/app/rooms/{id}/queue` and `/app/rooms/{id}/vote`.

## 3. APIs & Interfaces Package 3 Exposes
- **Backend**:
  - `PlaybackSyncService.executeCommand(...)`, `startQueueItemIfRequested(...)`, `advanceToNextTrack(...)`, `advanceToNextTrackLocked(...)`, `cancelAutoAdvance(...)`
  - `AfterCommitBroadcaster.send(...)` and `sendToUser(...)`
  - REST endpoints: `GET /api/rooms/{id}/playback`, `POST /api/rooms/{id}/playback`
  - STOMP endpoints: `/app/rooms/{id}/playback`, `/app/rooms/{id}/clock-sync`, plus routing `/queue`, `/vote`, `/presence`
- **Frontend**:
  - `AudioPlaybackEngine` (`applyAuthoritativeEvent`, `reconcileNow`, `requestUserGesturePlay`, `getDiagnostics`, `setVolume`, `resetRoomSession`)
  - `ClockSyncEstimator` (`recordPong`, `getEstimatedServerNow`, `getOffsetMs`, `getRttMs`)
  - `StompRoomClient` (`connect`, `disconnect`, `beginSnapshotBuffering`, `completeSnapshotBuffering`, `sendClockSyncBurst`)

## 4. Shared Contracts That Must NOT Change Independently
- `PlaybackEventDto` fields (`roomId`, `trackId`, `queueItemId`, `track`, `playbackStatus`, `positionMs`, `serverTimestamp`, `sequenceNumber`, `votingRound`, `eventType`).
- STOMP destination names:
  - `/topic/rooms/{id}`, `/topic/rooms/{id}/playback`, `/topic/rooms/{id}/queue`, `/topic/rooms/{id}/presence`, `/topic/rooms/{id}/votes`, `/user/queue/clock-sync`, `/user/queue/errors`.
- `PlaybackDiagnostics` fields consumed by Part 1's `SyncDiagnosticsPanel.tsx`.

## 5. Coordination Protocol
- Coordinate with **Part 4** whenever modifying how `PlaybackSyncService` selects the next `QueueItem` or resets `votingRound`.
- Coordinate with **Part 2** before changing STOMP prefixes or user-destination routing (`/user`).
- Coordinate with **Part 1** before changing `AudioPlaybackEngine` or `StompRoomClient` public method signatures.
