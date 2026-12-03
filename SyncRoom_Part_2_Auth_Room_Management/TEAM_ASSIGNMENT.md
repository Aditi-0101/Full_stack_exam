# TEAM ASSIGNMENT — Package 2: Authentication and Room Management

## Team Member & Assigned Module
- **Team Member**: Member 2
- **Assigned Module**: Package 2 — Spring Boot Authentication, Authorization, Users, and Rooms
- **Feature Branch**: `feature/auth-room-management`

## Responsibilities
- User registration, login, and profile retrieval (`AuthController`, `AuthService`).
- JWT token generation/validation and Spring Security filter chain (`JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `UserPrincipal`, `SecurityConfig`).
- Rate limiting and global API error handling (`RateLimitFilter`, `GlobalExceptionHandler`).
- WebSocket STOMP `CONNECT` JWT authentication and `SUBSCRIBE`/`SEND` room membership authorization (`WebSocketAuthChannelInterceptor`).
- Platform administration endpoints and user/room moderation (`AdminController`, `AdminService`).
- Room creation, joining (by room ID, room code, or invite token), leaving, settings updates, member listing, and closing (`RoomController`, `RoomService`).
- Room invitations (`RoomInvitation`, `/api/rooms/{id}/invite`, `/api/rooms/invitations`).
- Role-based permission enforcement for `HOST`, `DJ`, `LISTENER`, and `ADMIN` (`RoomAuthorizationService`).
- Real-time member presence tracking (`PresenceService`) and voluntary/graceful host handover (`HostController`, `HostHandoverService`).

## Technologies
- Java 21
- Spring Boot 3.4.3
- Spring Security 6
- JJWT (`0.12.6`)
- Spring Data JPA / Hibernate 6
- MySQL 8 & Flyway
- Jakarta Bean Validation
- JUnit 5, Spring Boot Test, MockMvc

## Required Deliverables
1. Secure stateless JWT authentication with BCrypt password hashing and zero hardcoded secrets.
2. Enforced backend authorization for all REST endpoints and STOMP room destinations.
3. Transactional room creation, private-room invite enforcement, capacity checks, role changes, and member removal.
4. Atomic voluntary host transfer and grace-period disconnect reassignment (`HostHandoverService`).
5. Passing integration tests covering auth, private invites, role permissions, host transfer, automatic handover on leave, and admin moderation.

## Testing Requirements
- Run `mvn test` in `backend/` and verify all tests in `SyncroomIntegrationTest` and `WebSocketSecurityIntegrationTest` pass.
- Verify unauthorized requests return `401` / `403` and duplicate registrations return `409`.
- Verify Hibernate `ddl-auto: validate` matches `V1__init_schema.sql`.

## Completion Criteria
- All authentication, room lifecycle, invitation, presence, host handover, and admin APIs pass automated tests.
- No playback state mutation logic or queue/voting business logic is duplicated inside Package 2.
- All PR checks pass cleanly when targeting `develop`.

---

## GitHub Workflow Instructions
The shared repository uses the following branches:
- `main` (protected production release branch)
- `develop` (shared integration branch)
- `feature/frontend-stitch`
- `feature/auth-room-management` **(your assigned branch)**
- `feature/playback-sync`
- `feature/music-queue-voting`

### Rules
1. Always work on **`feature/auth-room-management`**.
2. **Never push directly to `main` or `develop`.**
3. Open a **Pull Request targeting `develop`** once your changes are tested and ready for review.
4. This ZIP archive is a development reference and starting baseline; **the GitHub repository remains the single source of truth for integration**.
