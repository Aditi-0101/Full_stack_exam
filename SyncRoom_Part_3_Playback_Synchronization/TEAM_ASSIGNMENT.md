# TEAM ASSIGNMENT — Package 3: Real-Time Playback and Synchronization

## Team Member & Assigned Module
- **Team Member**: Member 3
- **Assigned Module**: Package 3 — Real-Time WebSocket/STOMP & Server-Authoritative Playback Synchronization
- **Feature Branch**: `feature/playback-sync`

## Responsibilities
- Spring WebSocket & STOMP message broker configuration with heartbeats (`WebSocketConfig`).
- STOMP room message controller (`WsRoomController`) and playback REST endpoints (`PlaybackController`).
- Server-authoritative `PlaybackState` entity, pessimistic row-lock repository (`PlaybackStateRepository`), and monotonic per-room sequence numbers (`PlaybackSyncService`).
- Support for `PLAY`, `PAUSE`, `SEEK`, `TRACK_CHANGED`, `PLAYBACK_SYNC`, and `ROOM_SNAPSHOT` events.
- Client-server NTP-style 4-timestamp clock offset estimation (`ClockSyncService`, `ClockSyncEstimator.ts`).
- Adaptive client-side drift correction, late-join position recovery, and browser autoplay rejection handling (`AudioPlaybackEngine.ts`).
- Race-condition-safe STOMP subscription + snapshot event buffering (`StompRoomClient.ts`).
- Server-side `TaskScheduler` automatic track advancement guarded by `(roomId, sequenceNumber, trackId)` so duplicate track advances cannot occur.
- Transaction-commit-safe WebSocket broadcasting (`AfterCommitBroadcaster`).

## Technologies
- Java 21, Spring Boot 3.4.3, Spring WebSocket / STOMP, Spring TaskScheduler
- Spring Data JPA / Hibernate (`PESSIMISTIC_WRITE` row locking)
- TypeScript, `@stomp/stompjs`, `sockjs-client`, `HTMLAudioElement`, Web Audio API
- JUnit 5, Spring Boot WebSocket Test, Vitest

## Required Deliverables
1. Monotonic per-room `sequenceNumber` generation on every authoritative playback transition.
2. Clock offset ping-pong (`/app/rooms/{id}/clock-sync` → `/user/queue/clock-sync`) with low-RTT median filtering.
3. Adaptive drift correction engine (`<= 80 ms` tolerate, `80–450 ms` `playbackRate` nudge, `> 450 ms` hard seek).
4. Reliable late-join recovery, WebSocket reconnection handling, and browser autoplay rejection recovery.
5. Passing backend & frontend synchronization tests (`AutoAdvanceGuardTest`, `WebSocketSecurityIntegrationTest`, `ClockSyncEstimator.test.ts`, `AudioPlaybackEngine.test.ts`, `StompAndStore.test.ts`).

## Testing Requirements
- Run `mvn test` in `backend/` verifying `AutoAdvanceGuardTest` and `WebSocketSecurityIntegrationTest`.
- Run `npm test` in `frontend/` verifying `ClockSyncEstimator.test.ts`, `AudioPlaybackEngine.test.ts`, and `StompAndStore.test.ts`.

## Completion Criteria
- Stale/duplicate sequence numbers are ignored on both server (auto-advance) and client (`AudioPlaybackEngine`).
- Late joiners resume at `positionMs + elapsedServerTime` without restarting from 0.
- Autoplay blocking preserves authoritative timeline and resumes smoothly on user gesture.
- Zero duplication of queue or auth logic; all PR checks pass targeting `develop`.

---

## GitHub Workflow Instructions
The shared repository uses the following branches:
- `main` (protected production release branch)
- `develop` (shared integration branch)
- `feature/frontend-stitch`
- `feature/auth-room-management`
- `feature/playback-sync` **(your assigned branch)**
- `feature/music-queue-voting`

### Rules
1. Always work on **`feature/playback-sync`**.
2. **Never push directly to `main` or `develop`.**
3. Open a **Pull Request targeting `develop`** once your changes are tested and ready for review.
4. This ZIP archive is a development reference and starting baseline; **the GitHub repository remains the single source of truth for integration**.
