# HouseHub Project Status

*Last updated: 2026-12-25.*

Status values: NOT STARTED, PLANNED, IN PROGRESS, IMPLEMENTED, TESTING, COMPLETE, BLOCKED.

## Current phase

Phase 1, Discovery and Architecture: **IN PROGRESS**.

## Areas

| Area | Status | Notes |
|------|--------|-------|
| Repository and documentation structure | IN PROGRESS | Phase 1 docs drafted; awaiting owner review |
| Architecture (`ARCHITECTURE.md`) | IN PROGRESS | Draft; Opus review HH-0002 returned CHANGES REQUIRED, fixes applied |
| Decisions log (`DECISIONS.md`) | IN PROGRESS | Several open questions |
| Database design (`DATABASE.md`) | BLOCKED | Needs account and calendar decisions |
| API specification (`API.md`) | BLOCKED | Needs account and calendar decisions |
| Agent governance and model usage | IMPLEMENTED | `MODEL_USAGE.md` seeded |
| UI foundation and design system | NOT STARTED | Phase 3 |
| Backend bootstrap | NOT STARTED | Phase 2 |
| Frontend bootstrap | NOT STARTED | Phase 2 |
| Household, calendar, tasks, rewards, planning, media, import | NOT STARTED | Phases 4 and 5 |
| Deployment (systemd, Nginx, Docker decision) | BLOCKED | Blocked on Docker decision |

## Blocked

- Database and API design: waiting on the account and role model and the calendar source-of-truth decision (see [DECISIONS.md](../architecture/DECISIONS.md)).
- Deployment: waiting on the Docker-or-plain-install decision.

## Known issues

- None in code (no code yet).
- The README and PROMPT.md name the product differently (HouseHub versus HomeHub). Resolved as HouseHub (ADR-005).
