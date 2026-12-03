# TEAM ASSIGNMENT — Package 1: Frontend and Stitch UI/UX

## Team Member & Assigned Module
- **Team Member**: Member 1
- **Assigned Module**: Package 1 — Frontend and Google Stitch UI/UX
- **Feature Branch**: `feature/frontend-stitch`

## Responsibilities
- Google Stitch design system integration and consistent UI tokens.
- Landing page (`LandingPage.tsx`).
- Login and registration views (`LoginPage.tsx`, `RegisterPage.tsx`).
- Listening hub dashboard: create room, join by code/invite token, recent/public rooms, pending invitations (`DashboardPage.tsx`, `JoinInvitePage.tsx`).
- Listening room interface (`ListeningRoomPage.tsx`):
  - Current track display and artwork.
  - Synchronized playback controls (role-gated for Host and authorized DJ).
  - Collaborative queue UI (add, remove, reorder, library/upload/URL tabs).
  - Member presence UI with live online/offline indicators and host controls.
  - Vote-to-skip progress and trigger UI.
  - Synchronization diagnostics UI (`SyncDiagnosticsPanel.tsx`).
  - Autoplay permission blocked banner ("Tap to start listening").
- Admin dashboard (`AdminDashboardPage.tsx`).
- Responsive layouts, accessible controls, and frontend REST API integration (`client.ts`, Zustand stores, TypeScript DTO types).

## Technologies
- React 19
- TypeScript 5.7
- Vite 6
- Tailwind CSS 3
- React Router DOM 7
- Zustand 5
- Lucide React icons
- Vitest & React Testing Library

## Required Deliverables
1. Polished, responsive UI across all routes (`/`, `/login`, `/register`, `/dashboard`, `/join/:token`, `/rooms/:id`, `/admin`) preserving all existing functional bindings.
2. Clean Google Stitch design system styling in `index.css` / components without breaking shared Tailwind/Vite configs.
3. Role-aware UI controls matching backend authorization (`HOST`, `DJ`, `LISTENER`, `ADMIN`) and clear error/loading/empty states.
4. Maintained TypeScript types (`frontend/src/types/api.ts`) and REST client (`frontend/src/api/client.ts`) aligned with backend DTOs.
5. Frontend UI/unit tests passing cleanly via `npm run build` and `npm test`.

## Testing Requirements
- Run `npm run build` (`tsc -b && vite build`) with zero TypeScript or bundling errors.
- Run `npm test` (`vitest run`) covering component rendering, diagnostics UI, store behavior, and UI state transitions.
- Manually verify two-browser responsive flows (Host + Listener) against the running Spring Boot backend.

## Completion Criteria
- All pages render cleanly on desktop and mobile viewports.
- No broken routes, missing error states, or bypassed backend permissions.
- `frontend/src/audio/` and `frontend/src/realtime/` remain unmodified (owned by Member 3).
- All PR checks and Vitest tests pass cleanly.

---

## GitHub Workflow Instructions
The shared repository uses the following branches:
- `main` (protected production release branch)
- `develop` (shared integration branch)
- `feature/frontend-stitch` **(your assigned branch)**
- `feature/auth-room-management`
- `feature/playback-sync`
- `feature/music-queue-voting`

### Rules
1. Always work on **`feature/frontend-stitch`**.
2. **Never push directly to `main` or `develop`.**
3. Open a **Pull Request targeting `develop`** once your changes are tested and ready for review.
4. This ZIP archive is a development reference and starting baseline; **the GitHub repository remains the single source of truth for integration**.
