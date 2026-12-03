# SyncRoom — 4-Part Team Development & Integration Guide

This guide explains how the **Team Lead** and all **4 Team Members** should extract, run, develop, test, and integrate the four SyncRoom team packages without breaking shared contracts or causing merge conflicts.

> **Important**: Each ZIP contains the **complete project baseline** plus three team-specific documents at the root (`TEAM_ASSIGNMENT.md`, `FILE_OWNERSHIP.md`, `INTEGRATION_RULES.md`). Teammates do **not** delete other modules' files—they keep the full baseline runnable and only edit the paths they own.

---

## 1. Package Overview & Branch Mapping

| Part | ZIP File | Owner Role | GitHub Branch | Primary Scope |
| --- | --- | --- | --- | --- |
| **Part 1** | `SyncRoom_Part_1_Frontend_Stitch.zip` | Frontend & UI/UX | `feature/frontend-stitch` | React 19 + TypeScript pages, Google Stitch UI/UX, REST client, Zustand stores, diagnostics UI |
| **Part 2** | `SyncRoom_Part_2_Auth_Room_Management.zip` | Auth & Rooms | `feature/auth-room-management` | Spring Security, JWT, User/Admin APIs, Room CRUD, invites, roles, presence, host handover |
| **Part 3** | `SyncRoom_Part_3_Playback_Synchronization.zip` | Playback & Sync | `feature/playback-sync` | WebSocket/STOMP, `PlaybackState`, sequence numbers, NTP clock sync, drift correction, auto-advance |
| **Part 4** | `SyncRoom_Part_4_Music_Queue_Voting.zip` | Music, Queue & Votes | `feature/music-queue-voting` | Track uploads/URLs, demo WAV generator, HTTP `206` range streaming, shared queue, vote-to-skip |

---

## 2. Team Lead Initial GitHub & Database Setup

### A. Initialize Repository Branches
1. Push the clean baseline to `main`.
2. Create `develop` from `main`.
3. Create the four feature branches from `develop`:
   ```bash
   git checkout -b develop main
   git push -u origin develop

   git checkout -b feature/frontend-stitch develop && git push -u origin feature/frontend-stitch
   git checkout -b feature/auth-room-management develop && git push -u origin feature/auth-room-management
   git checkout -b feature/playback-sync develop && git push -u origin feature/playback-sync
   git checkout -b feature/music-queue-voting develop && git push -u origin feature/music-queue-voting
   ```
4. Enable **Branch Protection** on `main` and `develop`:
   - Disallow direct pushes to `main` and `develop`.
   - Require Pull Requests targeting `develop` before merging.

### B. Local MySQL 8 Setup (Every Developer)
Each developer needs MySQL 8 running locally with a `syncroom` database:
```sql
CREATE DATABASE IF NOT EXISTS syncroom CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'syncroom_user'@'localhost' IDENTIFIED BY 'your_local_mysql_password';
GRANT ALL PRIVILEGES ON syncroom.* TO 'syncroom_user'@'localhost';
FLUSH PRIVILEGES;
```
Flyway automatically applies `backend/src/main/resources/db/migration/V1__init_schema.sql` on startup.

---

## 3. How Each Team Member Uses Their Package

### Step 1 — Extract & Read Your Docs
1. Unzip your assigned archive (e.g., `SyncRoom_Part_1_Frontend_Stitch.zip`) into a working directory.
2. Read these three files at the root of your extracted folder **before editing any code**:
   - `TEAM_ASSIGNMENT.md` (responsibilities, deliverables, Git workflow)
   - `FILE_OWNERSHIP.md` (exact paths you own vs read-only files)
   - `INTEGRATION_RULES.md` (cross-module contracts and dependencies)

### Step 2 — Sync With GitHub
Clone the shared GitHub repository and switch to your feature branch (using the ZIP as your verified baseline/reference):
```bash
git clone <repo-url>
cd syncroom
git checkout <your-feature-branch>
```

### Step 3 — Run Backend + Frontend Locally
Every teammate can run the **entire** full-stack app locally while working on their part:

#### Start Backend (`http://localhost:8080`)
```powershell
cd backend
$env:DB_URL="jdbc:mysql://localhost:3306/syncroom?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="syncroom_user"
$env:DB_PASSWORD="your_local_mysql_password"
$env:JWT_SECRET="replace-with-local-dev-secret-at-least-32-chars"
mvn spring-boot:run
```
> Note: Do not commit personal passwords or `.env` files to Git.

#### Start Frontend (`http://localhost:5173`)
```powershell
cd frontend
npm install
npm run dev
```

### Step 4 — Work Strictly Within Your Owned Files

- **Part 1 (`feature/frontend-stitch`)**:
  - Edit: `frontend/src/pages/`, `frontend/src/components/`, `frontend/src/App.tsx`, `frontend/src/index.css`, `frontend/src/main.tsx`, `frontend/src/api/`, `frontend/src/store/`, `frontend/src/types/`, `frontend/src/utils/`.
  - **Do NOT edit**: `frontend/src/audio/`, `frontend/src/realtime/` (Part 3), or anything in `backend/`.

- **Part 2 (`feature/auth-room-management`)**:
  - Edit: `SecurityConfig`, `SeedDataInitializer`, `AuthController`, `AdminController`, `RoomController`, `HostController`, `User`/`Room`/`Member`/`RoomInvitation` entities & repositories, `security/`, `AdminService`, `AuthService`, `HostHandoverService`, `PresenceService`, `RoomAuthorizationService`, `RoomService`.
  - **Do NOT edit**: `WebSocketConfig`, `WsRoomController`, `PlaybackController`, `PlaybackState`, `PlaybackSyncService` (Part 3), or `Track`/`QueueItem`/`Vote` & `QueueService`/`TrackService`/`VoteService` (Part 4).

- **Part 3 (`feature/playback-sync`)**:
  - Edit: `WebSocketConfig`, `PlaybackController`, `WsRoomController`, `PlaybackState`, `PlaybackStateRepository`, `AfterCommitBroadcaster`, `ClockSyncService`, `PlaybackSyncService`, `dto/playback/`, `frontend/src/audio/`, `frontend/src/realtime/`.
  - **Do NOT edit**: `WebSocketAuthChannelInterceptor` / `SecurityConfig` (Part 2), queue/vote logic (Part 4), or UI pages/components (Part 1).

- **Part 4 (`feature/music-queue-voting`)**:
  - Edit: `AudioStreamController`, `QueueController`, `TrackController`, `VoteController`, `Track`/`QueueItem`/`Vote` entities & repositories, `DemoAudioGenerator`, `QueueService`, `TrackService`, `VoteService`, and track/queue/vote DTOs.
  - **Do NOT edit**: `PlaybackSyncService` / `PlaybackState` (Part 3) or auth/room/host services (Part 2).

---

## 4. Shared Read-Only Infrastructure (Team Lead Approval Required)
Do **not** modify these files independently on a feature branch:
- `backend/pom.xml`
- `backend/src/main/java/com/syncroom/SyncroomApplication.java`
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/db/migration/V1__init_schema.sql`
- `frontend/package.json`, `frontend/package-lock.json`, `frontend/vite.config.ts`, `frontend/tailwind.config.js`, `frontend/tsconfig.json`
- `.env.example`, `.gitignore`, `README.md`, `ARCHITECTURE.md`

If a schema change is required, create a **new sequential Flyway migration** (e.g., `V2__add_feature.sql`) after coordinating with the Team Lead—never edit `V1__init_schema.sql`.

---

## 5. How the 4 Parts Connect at Runtime

```
[Part 1: React UI Pages & Stores]
   ├── REST (JWT Bearer) ──────────────► [Part 2: Auth / Rooms / Host / Admin]
   ├── REST + STOMP via Part 3 client ─► [Part 3: PlaybackSyncService & ClockSync]
   │                                           │ calls next/played queue items
   └── REST (Tracks / Queue / Votes) ──► [Part 4: Track / Queue / Vote Services]
                                               │ triggers start/skip via Part 3
                                               ▼
                                      [MySQL 8 + Flyway]
```

Key shared contracts that must stay synchronized across PRs:
1. **REST & DTOs**: `PlaybackEventDto`, `RoomSnapshotDto`, `QueueItemDto`, `VoteStatusDto`, `TrackDto`, `UserSummaryDto`.
2. **STOMP Destinations**:
   - Client -> Server: `/app/rooms/{id}/playback`, `/app/rooms/{id}/queue`, `/app/rooms/{id}/vote`, `/app/rooms/{id}/clock-sync`, `/app/rooms/{id}/presence`
   - Server -> Client: `/topic/rooms/{id}`, `/topic/rooms/{id}/playback`, `/topic/rooms/{id}/queue`, `/topic/rooms/{id}/presence`, `/topic/rooms/{id}/votes`, `/user/queue/clock-sync`, `/user/queue/errors`
3. **Locking & Authority**:
   - Part 2 (`RoomAuthorizationService` + `WebSocketAuthChannelInterceptor`) owns authentication & permission checks.
   - Part 3 (`PlaybackSyncService`) owns `sequenceNumber`, `serverTimestamp`, and `TaskScheduler` auto-advance.
   - Part 4 (`QueueService` & `VoteService`) locks `PlaybackStateRepository.findByRoomIdForUpdate(roomId)` and delegates playback transitions to Part 3.

---

## 6. Testing Before Opening a Pull Request

Every teammate must run both test suites before opening a PR to `develop`:

```powershell
# Backend integration tests (JUnit 5 + Flyway + STOMP WebSocket)
cd backend
mvn test

# Frontend TypeScript check, Vite build, and Vitest suite
cd ../frontend
npm run build
npm test
```

### Pull Request Checklist
1. Rebase or merge latest `develop` into your `feature/*` branch.
2. Confirm `git diff --name-only origin/develop` only touches your owned paths from `FILE_OWNERSHIP.md`.
3. Confirm `mvn test`, `npm run build`, and `npm test` all pass.
4. Open a Pull Request targeting **`develop`** (never `main`).

---

## 7. Final Integration Verification (After Merging All 4 PRs into `develop`)
Run the backend and frontend together and verify all 9 collaborative scenarios across **two independent browser sessions** (e.g., regular window + incognito):
1. **Create & Join**: User A creates room; User B joins via code/invite; both see live presence.
2. **Synchronized Play**: Host starts playback; both clients play in sync.
3. **Pause & Resume**: Host pauses and resumes; both stay aligned.
4. **Seek**: Host seeks; both jump to the authoritative position.
5. **Late Join**: User C joins mid-track and starts at the current elapsed position (after tapping *"Tap to start listening"* if browser autoplay is blocked).
6. **Drift Monitoring**: Expand **Playback Sync Diagnostics** to verify local vs expected position, drift (ms), clock offset, RTT, and sequence numbers.
7. **Vote to Skip**: Reach skip threshold; track skips exactly once and resets votes.
8. **Auto-Advance**: Let a track finish; next queued track starts automatically once.
9. **Host Handover**: Transfer host to another member; old host loses host controls and new host gains them.
