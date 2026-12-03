# INTEGRATION RULES — Package 1: Frontend and Stitch UI/UX

## 1. Cross-Module Communication Overview
Package 1 provides the user-facing React UI and delegates all durable state to the Spring Boot REST APIs (Packages 2, 3, 4) and real-time audio/STOMP synchronization to Package 3's client engines.

## 2. Dependencies on Other Modules
- **Package 2 (Auth & Rooms)**:
  - REST endpoints: `/api/auth/register`, `/api/auth/login`, `/api/auth/me`, `/api/rooms/**`, `/api/admin/**`.
  - Expects JWT Bearer token in `Authorization` header and `UserSummary` / `RoomSnapshotDto` payloads.
- **Package 3 (Playback & Real-Time Sync)**:
  - Consumes `AudioPlaybackEngine` (`frontend/src/audio/AudioPlaybackEngine.ts`), `ClockSyncEstimator` (`frontend/src/audio/ClockSyncEstimator.ts`), and `StompRoomClient` (`frontend/src/realtime/StompRoomClient.ts`).
  - Uses `ListeningRoomPage` hooks to call `applyAuthoritativeEvent`, `reconcileNow`, `requestUserGesturePlay`, and `beginSnapshotBuffering` / `completeSnapshotBuffering`.
  - Calls `/api/rooms/{id}/playback` (`GET`, `POST`) and receives `PlaybackEventDto` over `/topic/rooms/{id}/playback`.
- **Package 4 (Music, Queue & Voting)**:
  - Calls `/api/tracks`, `/api/tracks/upload`, `/api/audio/{filename}`, `/api/rooms/{id}/queue/**`, `/api/rooms/{id}/votes/**`.
  - Subscribes (via `StompRoomClient`) to `/topic/rooms/{id}/queue` and `/topic/rooms/{id}/votes`.

## 3. Exposed Interfaces & Contracts
- `frontend/src/store/useAuthStore.ts` & `frontend/src/store/useRoomStore.ts`: hold temporary client/UI state consumed by pages and updated by `StompRoomClient` callbacks.
- `frontend/src/components/SyncDiagnosticsPanel.tsx`: renders `PlaybackDiagnostics` produced by `AudioPlaybackEngine` (Package 3).

## 4. Shared Contracts That Must NOT Change Independently
- REST URL paths and JSON payload schemas in `frontend/src/types/api.ts`.
- `PlaybackDiagnostics` interface consumed from `AudioPlaybackEngine`.
- `RoomRealtimeCallbacks` interface consumed from `StompRoomClient`.
- Autoplay blocked state behavior: UI must NEVER show audio as playing when `diagnostics.autoplayStatus === 'BLOCKED'`, and must always expose the `"Tap to start listening"` action calling `engine.requestUserGesturePlay()`.

## 5. Coordination Protocol
- If UI needs a new field in a DTO, submit a contract change request to the owning backend teammate (Part 2, 3, or 4) before changing `frontend/src/types/api.ts`.
- Any changes to Tailwind config (`tailwind.config.js`) or npm packages (`package.json`) must be approved by the team lead.
