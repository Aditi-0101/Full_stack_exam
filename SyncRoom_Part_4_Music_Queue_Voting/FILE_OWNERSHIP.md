# FILE OWNERSHIP — Package 4: Music Library, Queue and Voting

## 1. Primary Owned Paths (Team Member 4 May Modify)
- Controllers:
  - `backend/src/main/java/com/syncroom/controller/AudioStreamController.java`
  - `backend/src/main/java/com/syncroom/controller/QueueController.java`
  - `backend/src/main/java/com/syncroom/controller/TrackController.java`
  - `backend/src/main/java/com/syncroom/controller/VoteController.java`
- Domain Entities & Enums:
  - `backend/src/main/java/com/syncroom/domain/entity/Track.java`
  - `backend/src/main/java/com/syncroom/domain/entity/QueueItem.java`
  - `backend/src/main/java/com/syncroom/domain/entity/Vote.java`
  - Related enums: `TrackSourceType.java`, `QueueItemStatus.java`, `VoteType.java`
- Repositories:
  - `backend/src/main/java/com/syncroom/repository/QueueItemRepository.java`
  - `backend/src/main/java/com/syncroom/repository/TrackRepository.java`
  - `backend/src/main/java/com/syncroom/repository/VoteRepository.java`
- Services:
  - `backend/src/main/java/com/syncroom/service/DemoAudioGenerator.java`
  - `backend/src/main/java/com/syncroom/service/QueueService.java`
  - `backend/src/main/java/com/syncroom/service/TrackService.java`
  - `backend/src/main/java/com/syncroom/service/VoteService.java`
- DTOs:
  - `backend/src/main/java/com/syncroom/dto/track/` (`RegisterTrackRequest.java`, `TrackDto.java`)
  - `backend/src/main/java/com/syncroom/dto/queue/` (`AddQueueItemRequest.java`, `QueueItemDto.java`, `ReorderQueueRequest.java`)
  - `backend/src/main/java/com/syncroom/dto/vote/` (`SkipVoteRequest.java`, `VoteStatusDto.java`)
- Tests:
  - Queue, track upload/streaming, and skip voting test cases in `backend/src/test/java/com/syncroom/SyncroomIntegrationTest.java` (coordinate shared test edits with Parts 2 & 3).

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
- `backend/src/main/java/com/syncroom/controller/PlaybackController.java`, `WsRoomController.java`
- `backend/src/main/java/com/syncroom/domain/entity/PlaybackState.java`
- `backend/src/main/java/com/syncroom/repository/PlaybackStateRepository.java`
- `backend/src/main/java/com/syncroom/service/AfterCommitBroadcaster.java`, `ClockSyncService.java`, `PlaybackSyncService.java`
- `backend/src/main/java/com/syncroom/dto/playback/`
- `frontend/src/audio/`, `frontend/src/realtime/`

### Owned by Package 2 (Authentication & Room Management)
- `backend/src/main/java/com/syncroom/config/SecurityConfig.java`, `SeedDataInitializer.java`
- `backend/src/main/java/com/syncroom/controller/AuthController.java`, `AdminController.java`, `RoomController.java`, `HostController.java`, `HealthController.java`
- `backend/src/main/java/com/syncroom/domain/entity/User.java`, `Room.java`, `Member.java`, `RoomInvitation.java`
- `backend/src/main/java/com/syncroom/repository/MemberRepository.java`, `RoomInvitationRepository.java`, `RoomRepository.java`, `UserRepository.java`
- `backend/src/main/java/com/syncroom/security/`
- `backend/src/main/java/com/syncroom/service/AdminService.java`, `AuthService.java`, `HostHandoverService.java`, `PresenceService.java`, `RoomAuthorizationService.java`, `RoomService.java`, `DtoMapper.java`

### Owned by Package 1 (Frontend & Stitch UI/UX)
- `frontend/src/pages/`, `frontend/src/components/`, `frontend/src/App.tsx`, `frontend/src/index.css`, `frontend/src/main.tsx`, `frontend/src/api/`, `frontend/src/store/`, `frontend/src/types/`, `frontend/src/utils/`

---

## 4. Explicit Restrictions
- **Do NOT** edit `PlaybackSyncService.java`, `PlaybackState.java`, `WsRoomController.java`, or `PlaybackController.java` (owned by Part 3).
- **Do NOT** edit authentication, room creation, or host handover services (owned by Part 2).
- **Do NOT** implement a second `PlaybackState` or custom `TaskScheduler` track-advance timer outside `PlaybackSyncService`.
