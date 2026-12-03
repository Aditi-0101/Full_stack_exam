# FILE OWNERSHIP — Package 3: Real-Time Playback and Synchronization

## 1. Primary Owned Paths (Team Member 3 May Modify)
- Backend Config & Controllers:
  - `backend/src/main/java/com/syncroom/config/WebSocketConfig.java`
  - `backend/src/main/java/com/syncroom/controller/PlaybackController.java`
  - `backend/src/main/java/com/syncroom/controller/WsRoomController.java`
- Domain & Repository:
  - `backend/src/main/java/com/syncroom/domain/entity/PlaybackState.java`
  - `backend/src/main/java/com/syncroom/domain/enums/PlaybackEventType.java`
  - `backend/src/main/java/com/syncroom/domain/enums/PlaybackStatus.java`
  - `backend/src/main/java/com/syncroom/repository/PlaybackStateRepository.java`
- Services:
  - `backend/src/main/java/com/syncroom/service/AfterCommitBroadcaster.java`
  - `backend/src/main/java/com/syncroom/service/ClockSyncService.java`
  - `backend/src/main/java/com/syncroom/service/PlaybackSyncService.java`
- DTOs:
  - `backend/src/main/java/com/syncroom/dto/playback/` (`ClockSyncPingRequest.java`, `ClockSyncPongResponse.java`, `PlaybackCommandRequest.java`, `PlaybackEventDto.java`)
- Frontend Playback & Realtime Engines:
  - `frontend/src/audio/` (`AudioPlaybackEngine.ts`, `ClockSyncEstimator.ts`)
  - `frontend/src/realtime/` (`StompRoomClient.ts`)
- Synchronization Tests:
  - `backend/src/test/java/com/syncroom/service/AutoAdvanceGuardTest.java`
  - `backend/src/test/java/com/syncroom/WebSocketSecurityIntegrationTest.java`
  - `frontend/src/test/AudioPlaybackEngine.test.ts`
  - `frontend/src/test/ClockSyncEstimator.test.ts`
  - `frontend/src/test/StompAndStore.test.ts`

---

## 2. Shared Infrastructure Paths (READ-ONLY for All Team Members)
- `backend/pom.xml`
- `backend/src/main/java/com/syncroom/SyncroomApplication.java`
- `backend/src/main/resources/application.yml`
- `backend/src/main/resources/db/migration/V1__init_schema.sql`
- `frontend/package.json`, `frontend/package-lock.json`, `frontend/vite.config.ts`, `frontend/tailwind.config.js`, `frontend/tsconfig.json`
- `.env.example`, `.gitignore`, `README.md`, `ARCHITECTURE.md`

---

## 3. Paths Owned by Other Team Members (READ-ONLY Context)
### Owned by Package 2 (Authentication & Room Management)
- `backend/src/main/java/com/syncroom/config/SecurityConfig.java`, `SeedDataInitializer.java`
- `backend/src/main/java/com/syncroom/controller/AuthController.java`, `AdminController.java`, `RoomController.java`, `HostController.java`, `HealthController.java`
- `backend/src/main/java/com/syncroom/domain/entity/User.java`, `Room.java`, `Member.java`, `RoomInvitation.java`
- `backend/src/main/java/com/syncroom/repository/MemberRepository.java`, `RoomInvitationRepository.java`, `RoomRepository.java`, `UserRepository.java`
- `backend/src/main/java/com/syncroom/security/` (`WebSocketAuthChannelInterceptor.java`, `JwtService.java`, etc.)
- `backend/src/main/java/com/syncroom/service/AdminService.java`, `AuthService.java`, `HostHandoverService.java`, `PresenceService.java`, `RoomAuthorizationService.java`, `RoomService.java`, `DtoMapper.java`

### Owned by Package 4 (Music Library, Queue & Voting)
- `backend/src/main/java/com/syncroom/controller/AudioStreamController.java`, `QueueController.java`, `TrackController.java`, `VoteController.java`
- `backend/src/main/java/com/syncroom/domain/entity/Track.java`, `QueueItem.java`, `Vote.java`
- `backend/src/main/java/com/syncroom/repository/QueueItemRepository.java`, `TrackRepository.java`, `VoteRepository.java`
- `backend/src/main/java/com/syncroom/service/DemoAudioGenerator.java`, `QueueService.java`, `TrackService.java`, `VoteService.java`
- `backend/src/main/java/com/syncroom/dto/track/`, `dto/queue/`, `dto/vote/`

### Owned by Package 1 (Frontend & Stitch UI/UX)
- `frontend/src/pages/`, `frontend/src/components/`, `frontend/src/App.tsx`, `frontend/src/index.css`, `frontend/src/main.tsx`, `frontend/src/api/`, `frontend/src/store/`, `frontend/src/types/`, `frontend/src/utils/`

---

## 4. Explicit Restrictions
- **Do NOT** edit `WebSocketAuthChannelInterceptor.java` or `SecurityConfig.java` (owned by Part 2).
- **Do NOT** duplicate queue reordering/add/remove logic or voting threshold logic inside `PlaybackSyncService` (owned by Part 4).
- **Do NOT** edit React UI pages or components (`frontend/src/pages/`, `frontend/src/components/`) without coordinating with Part 1.
