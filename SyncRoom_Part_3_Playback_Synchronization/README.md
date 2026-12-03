# SyncRoom — Real-Time Collaborative Music Listening Platform

SyncRoom is a full-stack collaborative music listening platform built with **Spring Boot 3.4 (Java 21)**, **MySQL 8 + Flyway**, **STOMP/WebSocket**, and **React 19 + TypeScript + Tailwind CSS**.

## Key Capabilities
- **Server-Authoritative Playback Synchronization**: Every `PLAY`, `PAUSE`, `SEEK`, `TRACK_CHANGED`, and `PLAYBACK_SYNC` mutation runs inside a MySQL transaction with `PESSIMISTIC_WRITE` row locking and monotonically increasing per-room `sequenceNumber` values.
- **NTP-Style Clock Offset Estimation**: Clients exchange 4-timestamp ping-pong frames over `/app/rooms/{id}/clock-sync` → `/user/queue/clock-sync` and select the lowest-RTT median from a sliding window to reject latency spikes.
- **Adaptive Drift Correction**:
  - `|drift| <= 80 ms`: Tolerated (`playbackRate = 1.0`).
  - `80 ms < |drift| <= 450 ms`: Smooth `playbackRate` adjustment (`0.96x`–`1.04x`) without jarring audio skips.
  - `|drift| > 450 ms`: Hard seek to `expectedPositionMs` (with 1500 ms cooldown).
- **Late-Join & Reconnect Recovery**: Subscribes to `/topic/rooms/{id}/*` before fetching `GET /api/rooms/{id}` snapshot, buffering and replaying any newer sequence events.
- **Browser Autoplay Handling**: Detects `play()` rejections (`NotAllowedError`), preserves authoritative server time, shows **"Tap to start listening"**, and resumes synced playback on user gesture.
- **Collaborative Queue & Vote-to-Skip**: Transactional queue add/remove/reorder, configurable skip-vote percentage threshold, duplicate-vote prevention (`uk_votes_round_user` constraint + `409 Conflict`), and voting round reset on track change.
- **Automatic Track Advance & Host Handover**: `TaskScheduler` advances tracks keyed by `(roomId, sequenceNumber, trackId)` so duplicate advancement is impossible; voluntary host transfer (`POST /api/rooms/{id}/host/transfer`) and graceful disconnect handover (configurable grace period).
- **Legal Audio Sources**: Generates 4 playable studio WAV loops locally on startup, supports user audio file uploads (`.mp3`, `.wav`, `.ogg`, `.m4a`, `.aac`, `.flac`) with HTTP `206 Partial Content` range streaming, and validates external licensed audio URLs.

---

## Prerequisites
- **Java 21**
- **Maven 3.9+**
- **Node.js 20+** & npm
- **MySQL 8.0+**

---

## Database Setup (MySQL 8)

Create the database and user (adjust credentials as needed):

```sql
CREATE DATABASE IF NOT EXISTS syncroom CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'syncroom_user'@'localhost' IDENTIFIED BY 'your_secure_mysql_password';
GRANT ALL PRIVILEGES ON syncroom.* TO 'syncroom_user'@'localhost';
FLUSH PRIVILEGES;
```

Flyway migrations (`backend/src/main/resources/db/migration/V1__init_schema.sql`) run automatically on backend startup (`spring.jpa.hibernate.ddl-auto=validate`).

---

## Environment Variables

Copy `.env.example` and configure your environment:

| Variable | Description | Default |
| --- | --- | --- |
| `DB_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/syncroom?...` |
| `DB_USERNAME` | MySQL username | `syncroom_user` |
| `DB_PASSWORD` | MySQL password | *(empty — set in env)* |
| `JWT_SECRET` | Secret for HMAC-SHA256 JWT signing (min 32 bytes) | *(set in production)* |
| `CORS_ALLOWED_ORIGINS` | Comma-separated frontend origins | `http://localhost:5173,http://127.0.0.1:5173` |
| `AUDIO_STORAGE_DIR` | Directory for demo/uploaded audio files | `./uploads/audio` |
| `HOST_DISCONNECT_GRACE_SECONDS` | Grace window before auto host handover on WS disconnect | `30` |
| `ADMIN_BOOTSTRAP_USERNAME` | Optional initial platform admin username | *(unset)* |
| `ADMIN_BOOTSTRAP_PASSWORD` | Optional initial platform admin password | *(unset)* |

---

## Running Locally

### 1. Start the Backend
```powershell
cd backend
$env:DB_PASSWORD="your_secure_mysql_password"
$env:JWT_SECRET="your-super-secret-32-plus-byte-signing-key"
mvn spring-boot:run
```
The backend listens on `http://localhost:8080`.

### 2. Start the Frontend
```powershell
cd frontend
npm install
npm run dev
```
The Vite dev server runs on `http://localhost:5173` and proxies `/api` and `/ws` to `http://localhost:8080`.

---

## Running Automated Tests

### Backend Integration Tests (JUnit 5 + Spring Boot Test + Flyway + STOMP WebSocket)
```powershell
cd backend
mvn test
```

### Frontend Unit & Component Tests (TypeScript + Vite Build + Vitest)
```powershell
cd frontend
npm run build
npm test
```

---

## Architecture & Sync Details
See [ARCHITECTURE.md](ARCHITECTURE.md) for the full system diagram, clock synchronization equations, drift thresholds, and database schema breakdown.
