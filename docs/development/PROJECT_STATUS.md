# HouseHub Project Status

*Last updated: 2026-12-25.*

Status values: NOT STARTED, PLANNED, IN PROGRESS, IMPLEMENTED, TESTING, COMPLETE, BLOCKED.

## Current phase

Phase 1, Discovery and Architecture: **IN PROGRESS**.

## Areas

| Area | Status | Notes |
|------|--------|-------|
| Repository and documentation structure | IN PROGRESS | Phase 1 docs drafted; awaiting owner review |
| Architecture (`ARCHITECTURE.md`) | IN PROGRESS | Draft; HH-0002 CHANGES REQUIRED (fixed); HH-0003 CHANGES REQUIRED (fixes applied) |
| Decisions log (`DECISIONS.md`) | IN PROGRESS | Several open questions |
| Database design (`DATABASE.md`) | NOT STARTED | Inputs decided (ADR-008, ADR-009, ADR-010) |
| API specification (`API.md`) | NOT STARTED | Inputs decided (ADR-008, ADR-009, ADR-010) |
| Agent governance and model usage | IMPLEMENTED | `MODEL_USAGE.md` seeded |
| UI foundation and design system | NOT STARTED | Phase 3 |
| Backend bootstrap | NOT STARTED | Phase 2 |
| Frontend bootstrap | NOT STARTED | Phase 2 |
| Household, calendar, tasks, rewards, planning, media, import | NOT STARTED | Phases 4 and 5 |
| Deployment (Docker, Nginx) | NOT STARTED | Docker only (ADR-011) |

## Blocked

- Authorization parts of the database and API design: waiting on open question 2 (roles and PIN scope).
- Phase 2 start: waiting on the remaining Phase 1 deliverables and open question 3 (platform versions). The rest of the design can start once this pull request is approved.

## Known issues

- None in code (no code yet).
- The README and the master prompt name the product differently (HouseHub versus HomeHub). Resolved as HouseHub (ADR-005).
