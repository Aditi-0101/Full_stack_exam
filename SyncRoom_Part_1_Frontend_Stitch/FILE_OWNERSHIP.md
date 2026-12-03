# FILE OWNERSHIP — Package 1: Frontend and Stitch UI/UX

## 1. Primary Owned Paths (Team Member 1 May Modify)
- `frontend/src/pages/`
  - `frontend/src/pages/LandingPage.tsx`
  - `frontend/src/pages/LoginPage.tsx`
  - `frontend/src/pages/RegisterPage.tsx`
  - `frontend/src/pages/DashboardPage.tsx`
  - `frontend/src/pages/JoinInvitePage.tsx`
  - `frontend/src/pages/ListeningRoomPage.tsx`
  - `frontend/src/pages/AdminDashboardPage.tsx`
- `frontend/src/components/`
  - `frontend/src/components/Navbar.tsx`
  - `frontend/src/components/ProtectedRoute.tsx`
  - `frontend/src/components/SyncDiagnosticsPanel.tsx`
- `frontend/src/App.tsx`
- `frontend/src/index.css`
- `frontend/src/main.tsx`
- `frontend/src/api/client.ts`
- `frontend/src/store/`
  - `frontend/src/store/useAuthStore.ts`
  - `frontend/src/store/useRoomStore.ts`
- `frontend/src/types/api.ts`
- `frontend/src/utils/format.ts`
- `frontend/index.html`
- `frontend/postcss.config.js`
- `frontend/src/vite-env.d.ts`
- Frontend UI tests owned by Part 1:
  - `frontend/src/test/setup.ts`
  - `frontend/src/test/SyncDiagnosticsPanel.test.tsx`
  - New page/component UI tests you add under `frontend/src/test/`.

---

## 2. Shared Infrastructure Paths (READ-ONLY for All Team Members)
Do NOT modify independently; any changes require team lead approval and coordinated PRs:
- `backend/pom.xml`
- `backend/src/main/java/com/syncroom/SyncroomApplication.java`
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/db/migration/V1__init_schema.sql`
- `frontend/package.json`
- `frontend/package-lock.json`
- `frontend/vite.config.ts`
- `frontend/tailwind.config.js`
- `frontend/tsconfig.json`
- `.env.example`, `.gitignore`, `README.md`, `ARCHITECTURE.md`

---

## 3. Paths Owned by Other Team Members (READ-ONLY Context)
### Owned by Package 3 (Real-Time Playback & Synchronization)
- `frontend/src/audio/` (`AudioPlaybackEngine.ts`, `ClockSyncEstimator.ts`)
- `frontend/src/realtime/` (`StompRoomClient.ts`)
- `frontend/src/test/AudioPlaybackEngine.test.ts`
- `frontend/src/test/ClockSyncEstimator.test.ts`
- `frontend/src/test/StompAndStore.test.ts` (coordinate with Part 3 if modifying store contracts)
- `backend/src/main/java/com/syncroom/config/WebSocketConfig.java`
- `backend/src/main/java/com/syncroom/controller/PlaybackController.java`
- `backend/src/main/java/com/syncroom/controller/WsRoomController.java`
- `backend/src/main/java/com/syncroom/domain/entity/PlaybackState.java`
- `backend/src/main/java/com/syncroom/repository/PlaybackStateRepository.java`
- `backend/src/main/java/com/syncroom/service/AfterCommitBroadcaster.java`
- `backend/src/main/java/com/syncroom/service/ClockSyncService.java`
- `backend/src/main/java/com/syncroom/service/PlaybackSyncService.java`
- `backend/src/main/java/com/syncroom/dto/playback/`

### Owned by Package 2 (Authentication & Room Management)
- `backend/src/main/java/com/syncroom/config/SecurityConfig.java`, `SeedDataInitializer.java`
- `backend/src/main/java/com/syncroom/controller/AuthController.java`, `AdminController.java`, `RoomController.java`, `HostController.java`, `HealthController.java`
- `backend/src/main/java/com/syncroom/domain/entity/User.java`, `Room.java`, `Member.java`, `RoomInvitation.java`
- `backend/src/main/java/com/syncroom/repository/MemberRepository.java`, `RoomInvitationRepository.java`, `RoomRepository.java`, `UserRepository.java`
- `backend/src/main/java/com/syncroom/security/`
- `backend/src/main/java/com/syncroom/service/AdminService.java`, `AuthService.java`, `HostHandoverService.java`, `PresenceService.java`, `RoomAuthorizationService.java`, `RoomService.java`, `DtoMapper.java`
- Auth, room, host, presence, admin DTOs, enums, exceptions, and backend auth/room tests.

### Owned by Package 4 (Music Library, Queue & Voting)
- `backend/src/main/java/com/syncroom/controller/AudioStreamController.java`, `QueueController.java`, `TrackController.java`, `VoteController.java`
- `backend/src/main/java/com/syncroom/domain/entity/Track.java`, `QueueItem.java`, `Vote.java`
- `backend/src/main/java/com/syncroom/repository/QueueItemRepository.java`, `TrackRepository.java`, `VoteRepository.java`
- `backend/src/main/java/com/syncroom/service/DemoAudioGenerator.java`, `QueueService.java`, `TrackService.java`, `VoteService.java`
- Track, queue, and vote DTOs and tests.

---

## 4. Explicit Restrictions
- **Do NOT** edit any files under `backend/` or `frontend/src/audio/` or `frontend/src/realtime/` without explicit cross-team approval.
- **Do NOT** invent mock arrays or client-side timers as substitutes for backend APIs or WebSocket events.
- **Do NOT** modify `package.json` or add dependencies without team lead approval.
