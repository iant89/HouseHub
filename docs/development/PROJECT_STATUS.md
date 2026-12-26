# HouseHub Project Status

*Last updated: 2026-12-25.*

Status values: NOT STARTED, PLANNED, IN PROGRESS, IMPLEMENTED, TESTING, COMPLETE, BLOCKED.

## Current phase

Phase 2, Foundation: **IN PROGRESS**. Owner approved Phase 2 start on 2026-12-25 (Ian: "start on phase 2"). Google sync remains a draft and is not built in this phase.

## Areas

| Area | Status | Notes |
|------|--------|-------|
| Repository and documentation structure | IN PROGRESS | Phase 1 docs drafted; PR 1 merged; design PR awaiting owner review |
| Architecture (`ARCHITECTURE.md`) | IN PROGRESS | Draft; HH-0002 CHANGES REQUIRED (fixed); HH-0003 CHANGES REQUIRED (fixes applied) |
| Decisions log (`DECISIONS.md`) | IN PROGRESS | Several open questions |
| Database design (`DATABASE.md`) | IMPLEMENTED (design) | Draft revised after Opus review; second Opus review of sync sections pending. Authorisation parts blocked on O-1 |
| API specification (`API.md`) | IMPLEMENTED (design) | Draft; authorisation provisional on O-1 |
| Module specifications (`MODULES.md`, `features/CALENDAR.md`) | IMPLEMENTED (design) | Draft; calendar sync revised after Opus review |
| UI foundation (`ui/UI_ARCHITECTURE.md`) | IMPLEMENTED (design) | Foundations only; palette and touch sizes need owner confirmation (O-13 to O-17) |
| Project structure (`development/PROJECT_STRUCTURE.md`) | IMPLEMENTED (design) | Draft; naming proposals need owner confirmation (O-18) |
| Agent governance and model usage | IMPLEMENTED | `MODEL_USAGE.md` seeded |
| Design system and UI Studio | NOT STARTED | Phase 3 |
| Backend bootstrap | IMPLEMENTED | Phase 2. Spring Boot 4.2.1, Flyway baseline, health endpoint, ArchUnit check (ADR-020). Merged (PR #3). PostgreSQL 19 check runs in CI (`.github/workflows/backend.yml`); first CI run pending |
| Frontend bootstrap | TESTING | Phase 2. `applications/househub-web`: React, TypeScript strict, Vite, Vitest; health status page; initial UI tokens. Stacked on PR #3 |
| Household, calendar, tasks, rewards, planning, media, import | NOT STARTED | Phases 4 and 5 |
| Deployment (Docker, Nginx) | NOT STARTED | Docker only (ADR-011) |

| Children's profiles | IMPLEMENTED | Phase 2. GET and POST /api/v1/members for children, adult session only. Edit, avatars, PIN gate, and display access wait for pairing |
| Display PIN | IMPLEMENTED | Phase 2 (ADR-026). Admin sets a 4-digit PIN with the current password. Display unlocks for 10 minutes, 5 wrong PINs lock for 15 minutes. Gate is ready but nothing calls it until events and tasks exist. Flow test is CI-only. Opus review pending |
| Wall display pairing | IMPLEMENTED | Phase 2 (ADR-025). Admin issues a 10-minute single-use code, display exchanges it for a hashed-at-rest token. Flow test is CI-only. Opus review pending. Display PIN not yet built |
| Rate limiting | IMPLEMENTED | Phase 2. Per-address window on sign-in and setup (ADR-023). Docker client-address check pending |
| First-admin setup | IMPLEMENTED | Phase 2. One-time log code (ADR-022). Opus review pending |
| Sign-in foundation | IMPLEMENTED | Phase 2. Accounts, sessions, login, logout, me, lockout (ADR-021). Opus review done (approved with recommendations). CSRF and IP rate limiting not yet built |

## Blocked

- **Google sync: DRAFT design, must not be built.** Sync rules in DATABASE.md section 4 and CALENDAR.md section 3 are a draft. No sync code until the Google test-calendar spike records its results and an Opus check passes (ROADMAP.md, Phase 4 gate).

- Authorisation parts of the database and API design: waiting on O-1 (other role permissions).
- Google sync implementation: waiting on O-26 (how Google sign-in reaches the server) before Phase 4.

## Known issues

- None in code (no code yet).
- The README and the master prompt name the product differently (HouseHub versus HomeHub). Resolved as HouseHub (ADR-005).
