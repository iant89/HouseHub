# HouseHub Project Status

*Last updated: 2026-12-25.*

Status values: NOT STARTED, PLANNED, IN PROGRESS, IMPLEMENTED, TESTING, COMPLETE, BLOCKED.

## Current phase

Phase 1, Discovery and Architecture: **IN PROGRESS**. Remaining design work is in a separate pull request for owner review. No application code is approved.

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
| Backend bootstrap | NOT STARTED | Phase 2 |
| Frontend bootstrap | NOT STARTED | Phase 2 |
| Household, calendar, tasks, rewards, planning, media, import | NOT STARTED | Phases 4 and 5 |
| Deployment (Docker, Nginx) | NOT STARTED | Docker only (ADR-011) |

## Blocked

- **Google sync: DRAFT design, must not be built.** Sync rules in DATABASE.md section 4 and CALENDAR.md section 3 are a draft. No sync code until the Google test-calendar spike records its results and an Opus check passes (ROADMAP.md, Phase 4 gate).

- Authorisation parts of the database and API design: waiting on O-1 (other role permissions).
- Google sync implementation: waiting on O-26 (how Google sign-in reaches the server) before Phase 4.
- Phase 2 start: waiting on owner approval of the Phase 1 designs and O-2 (exact version numbers).

## Known issues

- None in code (no code yet).
- The README and the master prompt name the product differently (HouseHub versus HomeHub). Resolved as HouseHub (ADR-005).
