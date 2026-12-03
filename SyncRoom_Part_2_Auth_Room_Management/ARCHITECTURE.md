# SyncRoom — Architecture & Implementation Plan

## 1. Phase 1 Repository Inspection
- **Workspace**: `D:\Web\Full_Stack_Exam\Full_stack_exam` (initially empty).
- **Verified Environment**:
  - Java 21.0.4 LTS (`D:\Java Jdk`)
  - Apache Maven 3.9.9 (`D:\IntelliJ\IntelliJ IDEA Community Edition 2025.1.2\plugins\maven\lib\maven3`)
  - Node.js v24.11.1 (`D:\Nodejs\files\node.exe`) / npm 11.6.2
  - MySQL Server 8.0.46 (`MySQL80` Windows service running)

## 2. System Architecture

```
+-------------------------------------------------------------------+
|                        Frontend (React 19 + TS)                   |
|  - Vite + Tailwind CSS + React Router + Zustand                   |
|  - REST Client (JWT Bearer)                                       |
|  - STOMP over SockJS Client (heartbeat + auto-reconnect)          |
|  - ClockSyncEstimator (NTP 4-timestamp ping-pong)                 |
|  - AudioPlaybackEngine (HTMLAudioElement + Web Audio API + drift) |
+----------------------------------+--------------------------------+
                                   | HTTPS / WSS (REST + STOMP)
+----------------------------------v--------------------------------+
|                  Backend (Spring Boot 3.4 / Java 21)              |
|  - Spring Security + JWT (HTTP & STOMP CONNECT/SUBSCRIBE/SEND)    |
|  - RateLimitFilter + Bean Validation + GlobalExceptionHandler     |
|  - Room / Membership / HostHandover Services (@Transactional)     |
|  - Queue & Vote-to-Skip Services (pessimistic DB locking)         |
|  - PlaybackSyncEngine (authoritative sequence numbers + scheduler)|
|  - Local Legal Audio Store + Track Upload / Demo Audio Synthesizer|
+----------------------------------+--------------------------------+
                                   | JPA / Hibernate + Flyway
+----------------------------------v--------------------------------+
|                            MySQL 8                                |
|  users | rooms | members | tracks | queue_items |                 |
|  playback_states | votes | room_invitations                       |
+-------------------------------------------------------------------+
```

## 3. Monorepo Layout
- `backend/` — Spring Boot 3.4 Maven application (Java 21, Spring Security, JWT, WebSocket/STOMP, JPA/Hibernate, Flyway, MySQL 8, JUnit 5 + MockMvc + H2 MySQL-mode integration tests).
- `frontend/` — React 19 + Vite + TypeScript + Tailwind CSS + Vitest/Testing Library frontend.
- `README.md` — Setup, environment variables, database initialization, and execution instructions.

## 4. Roles & Permissions Matrix
- **Platform Roles** (`users.platform_role`): `USER`, `ADMIN`
- **Room Roles** (`members.role`): `HOST`, `DJ`, `LISTENER` (plus `ADMIN` platform-level override for moderation/inspection)
  - `HOST`: Play, pause, seek, skip, add/remove/reorder queue, manage room settings (`allowDjPlayback`, `allowListenerAddQueue`, `skipThresholdPercent`, `maxMembers`), promote/demote DJs, transfer host, remove members, close room.
  - `DJ`: Add/remove own or reorder queue items; play/pause/seek/skip *only* when `room.allowDjPlayback == true`.
  - `LISTENER`: Listen, view queue/members, vote to skip, add tracks *only* when `room.allowListenerAddQueue == true`.
  - `ADMIN`: Platform-wide user/room administration, moderation (disable users, force-close rooms), view operational metrics.

## 5. Playback Synchronization Design

### A. Authoritative State & Monotonic Sequence Numbers
Every `PlaybackState` row in MySQL holds:
- `room_id` (unique FK)
- `current_track_id` (nullable FK to `tracks`)
- `current_queue_item_id` (nullable FK to `queue_items`)
- `status` (`PLAYING`, `PAUSED`, `STOPPED`)
- `position_ms` (playback offset in ms at `server_timestamp`)
- `server_timestamp` (UTC epoch ms when `position_ms` was captured)
- `sequence_number` (strictly monotonically increasing `BIGINT` per room)
- `voting_round` (incremented on every track change so `votes` are scoped cleanly per round)
- `updated_by` (user ID)

Every mutation acquires a `PESSIMISTIC_WRITE` lock on the `playback_states` row, computes current authoritative `position_ms`, increments `sequence_number`, commits to MySQL, schedules/cancels the server-side track-end auto-advance timer keyed by `(roomId, sequenceNumber)`, and broadcasts the `PlaybackEventDto` after transaction commit.

Clients discard any event where `event.sequenceNumber <= lastAppliedSequenceNumber`.

### B. Clock Offset Estimation (NTP Ping-Pong)
Client sends `Ping(t1)` over `/app/rooms/{id}/clock-sync` where `t1` is `Date.now()`.
Server records `t2` (receive UTC ms) and `t3` (send UTC ms) and replies to `/user/queue/clock-sync`.
Client records `t4` (`Date.now()` on receipt):
$$\text{RTT} = (t_4 - t_1) - (t_3 - t_2)$$
$$\text{offset } \theta = \frac{(t_2 - t_1) + (t_3 - t_4)}{2}$$
So `estimatedServerNow = Date.now() + theta`.
Assumptions: symmetric network path latency, monotonic short-term client clock. The client collects bursts on join (5 samples) and periodic samples (every 10s), retaining the lowest-RTT median from the recent sliding window (`maxSamples = 8`) to reject jitter spikes.

### C. Expected Position & Adaptive Drift Correction
Given authoritative `PlaybackState`:
- If `PLAYING`: `expectedPositionMs = positionMs + max(0, estimatedServerNow - serverTimestamp)`
- If `PAUSED` or `STOPPED`: `expectedPositionMs = positionMs`

`driftMs = actualAudioPositionMs - expectedPositionMs`
Configurable thresholds (`DEFAULT_SYNC_CONFIG`):
- **Tolerance zone** (`|driftMs| <= 80 ms`): No adjustment (`playbackRate = 1.0`).
- **Gentle rate nudge zone** (`80 ms < |driftMs| <= 450 ms`): Smoothly adjust `audio.playbackRate` (`0.96` if ahead, `1.04` if behind, proportional within `[0.96, 1.04]`) until drift returns within `40 ms`.
- **Hard seek zone** (`|driftMs| > 450 ms`): Immediately set `audio.currentTime = expectedPositionMs / 1000` and reset `playbackRate = 1.0` (with a 1500ms cooldown between hard seeks).
- **Track change**: Reset timeline, load new source, apply expected offset once `loadedmetadata` fires.

### D. Late Join & Reconnect Race-Condition Handling
1. Client subscribes to `/topic/rooms/{id}/*` **first**, buffering incoming events while fetching the authoritative snapshot (`GET /api/rooms/{id}` or `/app/rooms/{id}/presence`).
2. Once snapshot with `sequenceNumber = S` arrives, client applies snapshot and replays only buffered events with `event.sequenceNumber > S` in ascending order.

### E. Browser Autoplay Handling
- On `play()` promise rejection (`NotAllowedError`), engine enters `AUTOPLAY_BLOCKED` state, keeps `audio.pause()`, does **not** report playing state, and surfaces a prominent **"Tap to start listening"** action.
- While blocked, expected position continues tracking authoritative server time; clicking **"Tap to start listening"** immediately seeks to the fresh `expectedPositionMs` and calls `audio.play()`.
