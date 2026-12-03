# FILE OWNERSHIP — Package 2: Authentication and Room Management

## 1. Primary Owned Paths (Team Member 2 May Modify)
- Config & Initialization:
  - `backend/src/main/java/com/syncroom/config/SecurityConfig.java`
  - `backend/src/main/java/com/syncroom/config/SeedDataInitializer.java` (user/admin bootstrap parts; coordinate track seed changes with Part 4)
- Controllers:
  - `backend/src/main/java/com/syncroom/controller/AuthController.java`
  - `backend/src/main/java/com/syncroom/controller/AdminController.java`
  - `backend/src/main/java/com/syncroom/controller/RoomController.java`
  - `backend/src/main/java/com/syncroom/controller/HostController.java`
  - `backend/src/main/java/com/syncroom/controller/HealthController.java`
- Domain Entities & Enums:
  - `backend/src/main/java/com/syncroom/domain/entity/User.java`
  - `backend/src/main/java/com/syncroom/domain/entity/Room.java`
  - `backend/src/main/java/com/syncroom/domain/entity/Member.java`
  - `backend/src/main/java/com/syncroom/domain/entity/RoomInvitation.java`
  - Related enums: `PlatformRole.java`, `RoomRole.java`, `RoomStatus.java`, `ConnectionStatus.java`, `InvitationStatus.java`
- Repositories:
  - `backend/src/main/java/com/syncroom/repository/MemberRepository.java`
  - `backend/src/main/java/com/syncroom/repository/RoomInvitationRepository.java`
  - `backend/src/main/java/com/syncroom/repository/RoomRepository.java`
  - `backend/src/main/java/com/syncroom/repository/UserRepository.java`
- Security Package:
  - `backend/src/main/java/com/syncroom/security/` (`JwtService.java`, `JwtAuthenticationFilter.java`, `CustomUserDetailsService.java`, `UserPrincipal.java`, `RateLimitFilter.java`, `WebSocketAuthChannelInterceptor.java`)
- Services & Mappers:
  - `backend/src/main/java/com/syncroom/service/AdminService.java`
  - `backend/src/main/java/com/syncroom/service/AuthService.java`
  - `backend/src/main/java/com/syncroom/service/HostHandoverService.java`
  - `backend/src/main/java/com/syncroom/service/PresenceService.java`
  - `backend/src/main/java/com/syncroom/service/RoomAuthorizationService.java`
  - `backend/src/main/java/com/syncroom/service/RoomService.java`
  - `backend/src/main/java/com/syncroom/service/DtoMapper.java` (auth/room/member/invitation mappings; coordinate playback/track/queue DTO changes with Parts 3 & 4)
- DTOs & Exceptions:
  - `backend/src/main/java/com/syncroom/dto/auth/`, `dto/room/`, `dto/host/`, `dto/presence/`, `dto/admin/`, `dto/common/`
  - `backend/src/main/java/com/syncroom/exception/`
- Tests:
  - Auth, room, role authorization, host handover, and admin tests in `backend/src/test/java/com/syncroom/SyncroomIntegrationTest.java` (coordinate shared test edits with Parts 3 & 4).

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
### Owned by Package 3 (Real-Time Playback & Synchronization)
- `backend/src/main/java/com/syncroom/config/WebSocketConfig.java`
- `backend/src/main/java/com/syncroom/controller/WsRoomController.java`
- `backend/src/main/java/com/syncroom/controller/PlaybackController.java`
- `backend/src/main/java/com/syncroom/domain/entity/PlaybackState.java`
- `backend/src/main/java/com/syncroom/repository/PlaybackStateRepository.java`
- `backend/src/main/java/com/syncroom/service/AfterCommitBroadcaster.java`, `ClockSyncService.java`, `PlaybackSyncService.java`
- `backend/src/main/java/com/syncroom/dto/playback/`
- `frontend/src/audio/`, `frontend/src/realtime/`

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
- **Do NOT** edit `WebSocketConfig.java`, `WsRoomController.java`, `PlaybackController.java`, `PlaybackState.java`, or `PlaybackSyncService.java` (owned by Part 3).
- **Do NOT** edit `Track.java`, `QueueItem.java`, `Vote.java`, `QueueService.java`, `TrackService.java`, or `VoteService.java` (owned by Part 4).
- **Do NOT** edit frontend files (`frontend/`) without coordinating with Part 1 / Part 3.
