# TEAM ASSIGNMENT — Package 4: Music Library, Queue and Voting

## Team Member & Assigned Module
- **Team Member**: Member 4
- **Assigned Module**: Package 4 — Music Library, Collaborative Queue, Streaming, and Skip Voting
- **Feature Branch**: `feature/music-queue-voting`

## Responsibilities
- Legal audio source management:
  - Locally hosted demo studio WAV generation (`DemoAudioGenerator`).
  - Multipart audio file uploads with format/size validation (`.mp3`, `.wav`, `.ogg`, `.m4a`, `.aac`, `.flac`, `.webm`) (`TrackController`, `TrackService`).
  - External licensed audio URL registration (rejecting non-direct webpage links like YouTube/Spotify).
  - HTTP `206 Partial Content` byte-range audio streaming for instant seeking (`AudioStreamController`).
- Collaborative shared queue management (`QueueController`, `QueueService`, `QueueItem`, `QueueItemRepository`):
  - Add tracks, remove tracks, reorder queued tracks transactionally, track who added each item, and renumber positions safely.
  - Trigger initial playback via `PlaybackSyncService` when queuing into an idle/stopped room.
- Vote-to-skip system (`VoteController`, `VoteService`, `Vote`, `VoteRepository`):
  - One vote per eligible user per voting round (`uk_votes_round_user` DB constraint + `409 Conflict`).
  - Configurable skip percentage threshold calculation.
  - Automatic skip execution when threshold is reached and host override support.

## Technologies
- Java 21, Spring Boot 3.4.3
- Spring Data JPA / Hibernate 6 (`@Transactional` with `PlaybackState` row locking)
- MySQL 8 & Flyway
- Spring Web `ResourceRegion` HTTP Range streaming
- JUnit 5, Spring Boot Test, MockMvc

## Required Deliverables
1. Reliable legal audio library endpoints (`/api/tracks`, `/api/tracks/upload`, `/api/audio/{filename}`) with range support.
2. Transactional queue operations (`/api/rooms/{id}/queue`, `DELETE /{itemId}`, `PUT /reorder`) preventing concurrent position corruption.
3. Transactional skip voting (`/api/rooms/{id}/votes`, `/api/rooms/{id}/votes/skip`) preventing duplicate votes and triggering skip via Part 3.
4. Passing integration tests for queue reordering, duplicate vote rejection (`409`), threshold auto-skip, and HTTP `206` audio range streaming.

## Testing Requirements
- Run `mvn test` in `backend/` verifying queue reordering, duplicate-vote conflict prevention, vote threshold skip, and `/api/audio/**` `206 Partial Content` responses.

## Completion Criteria
- Queue mutations never corrupt `position` ordering under concurrent requests.
- Duplicate votes in the same voting round are strictly rejected at both service and DB constraint layers.
- Playback state transitions and auto-advance timers remain delegated to Part 3 (`PlaybackSyncService`).
- All PR checks pass targeting `develop`.

---

## GitHub Workflow Instructions
The shared repository uses the following branches:
- `main` (protected production release branch)
- `develop` (shared integration branch)
- `feature/frontend-stitch`
- `feature/auth-room-management`
- `feature/playback-sync`
- `feature/music-queue-voting` **(your assigned branch)**

### Rules
1. Always work on **`feature/music-queue-voting`**.
2. **Never push directly to `main` or `develop`.**
3. Open a **Pull Request targeting `develop`** once your changes are tested and ready for review.
4. This ZIP archive is a development reference and starting baseline; **the GitHub repository remains the single source of truth for integration**.
