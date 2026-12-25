# HouseHub Decisions

Decision log. Each entry records the decision, its source, and alternatives considered. Changes to a decided item require the owner's approval first.

## Decided

### ADR-001: Modular monolith
- **Date:** 2026-12-25
- **Decision:** One Spring Boot backend and one PostgreSQL database, split into modules by business capability. No microservices.
- **Source:** PROMPT.md section 8.
- **Alternatives:** Microservices (rejected: operational weight for a single-household self-hosted app).

### ADR-002: Java 21
- **Date:** 2026-12-25
- **Decision:** Java 21 is the minimum and the target. The owner accepted it.
- **Source:** Owner, in project thread.

### ADR-003: Ubuntu Server host
- **Date:** 2026-12-25
- **Decision:** The target host is Ubuntu Server.
- **Source:** Owner, in project thread.
- **Note:** Deployment is Docker only (ADR-011).

### ADR-004: README.md stays in the repository root
- **Date:** 2026-12-25
- **Decision:** The owner asked that `README.md` stay in the root. This is an exception to PROMPT.md section 13, which allows only `CLAUDE.md` as Markdown in the root. The root therefore holds `CLAUDE.md` and `README.md`.
- **Source:** Owner, in project thread.

### ADR-005: Project name HouseHub
- **Date:** 2026-12-25
- **Decision:** The product is named HouseHub, matching the repository. PROMPT.md's "HomeHub" is treated as the same product.
- **Source:** Owner, in project thread (answer "yes" to the naming question).

### ADR-006: Calendar integration direction (partial)
- **Date:** 2026-12-25
- **Decision:** The owner wants a custom HouseHub calendar that can incorporate into Google Calendar.
- **Source:** Owner, in project thread.
- **Still open:** Google sync timing (open question 1). Microsoft 365 is later (ADR-014).

### ADR-007: Later, not first version
- **Date:** 2026-12-25
- **Decision:** Email import, OCR-based document scanning, and the local AI model are deferred until after the first version.
- **Source:** Owner, in project thread.

### ADR-008: Account and role model
- **Date:** 2026-12-25
- **Decision:** Adults have logins. Children have profiles without passwords. The wall display is open, with an optional 4-digit parent PIN that locks changes to events and tasks. Reward redemptions need a parent's approval. Based on the Skylight model, as proposed by the coordinator.
- **Source:** Owner, in project thread ("Sounds good to me", replying to the proposal).
- **Still open:** the exact role list and permissions beyond this, and whether the PIN covers adding, editing, or both.

### ADR-009: Two-way Google Calendar sync
- **Date:** 2026-12-25
- **Decision:** HouseHub syncs with Google Calendar in both directions.
- **Source:** Owner, in project thread (same reply as ADR-008).
- **Still open:** none. Google sync is in the first version, directly after the core calendar (ADR-018).

### ADR-010: Sync conflicts: HouseHub wins
- **Date:** 2026-12-25
- **Decision:** When HouseHub and Google Calendar disagree on an event that changed on both sides since the last sync, HouseHub's copy wins. Otherwise, changes and deletions on either side carry across to the other.
- **Source:** Owner, in project thread ("yes", replying to the proposal).

### ADR-017: Wall display PIN scope
- **Date:** 2026-12-25
- **Decision:** The optional 4-digit parent PIN covers adding and editing events and tasks. Kids can check off chores without it.
- **Source:** Owner, in project thread ("that is ok").
- **Still open:** the other permissions beyond ADR-008 (open question 2).

### ADR-018: Google sync is in the first version, early
- **Date:** 2026-12-25
- **Decision:** Two-way Google Calendar sync is part of the first version. It is built directly after the core calendar, not after the other features. The calendar data model is designed for sync from the start.
- **Source:** Owner, in project thread ("I would like to add Google sync asap").

### ADR-019: Platform version policy
- **Date:** 2026-12-25
- **Decision:** Node uses its current long-term support release, Ubuntu Server its current long-term support release, and PostgreSQL its latest stable release. The Project Lead confirms the exact version numbers with the owner before any code is written.
- **Source:** Owner, in project thread ("yes").

### ADR-011: Docker only
- **Date:** 2026-12-25
- **Decision:** Docker is the only supported deployment. There is no separate non-Docker install. This overrides PROMPT.md section 8, which requires installation without Docker, and replaces the systemd entries in sections 8 and 12.
- **Source:** Owner, in project thread.

### ADR-012: Model versions
- **Date:** 2026-12-25
- **Decision:** Haiku 5.5, Sonnet 5.6, and Opus 5.6. If one of these is unavailable, use the other version of the same tier and record the change in MODEL_USAGE.md. Report the substitution in the project conversation (PROMPT.md section 2).
- **Source:** Owner, in project thread ("Those models are fine").

### ADR-013: Offline view is read-only
- **Date:** 2026-12-25
- **Decision:** When the server cannot be reached, screens show the last synced calendar, read-only. This narrows "offline operation" in PROMPT.md section 9.
- **Source:** Owner, in project thread ("Offline: Thanks fine", replying to the proposal).

### ADR-014: Microsoft 365 later
- **Date:** 2026-12-25
- **Decision:** Microsoft 365 is not in the first version. Timing after Google is not yet decided.
- **Source:** Owner, in project thread ("no support needed now").

### ADR-015: Code names use househub-*
- **Date:** 2026-12-25
- **Decision:** Directories and packages use `househub-*`, for example `packages/househub-ui` and `backend/househub-server`.
- **Source:** Owner, in project thread.

### ADR-016: PROMPT.md moved into docs
- **Date:** 2026-12-25
- **Decision:** The master prompt moves from the repository root to `docs/agents/MASTER_PROMPT.md`. The root holds only `CLAUDE.md` and `README.md`. Section references such as "PROMPT.md section 8" mean this file. Its content is unchanged, so it still uses the names `homehub-*` and "HomeHub"; ADR-005 and ADR-015 override those names.
- **Source:** Owner, in project thread.

## Open questions

These need the owner's decision before the related design is written. Nothing here is assumed.

1. **Other role permissions.** Beyond ADR-008 and ADR-017, what can each role do? Are there any roles other than adult, child, and display?
2. **Exact version numbers.** Under ADR-019, the exact Node, Ubuntu Server, and PostgreSQL versions are to be confirmed before any code is written.
