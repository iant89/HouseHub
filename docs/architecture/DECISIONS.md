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
- **Still open:** whether Google sync is in the first version (open question 1). The conflict winner is decided in ADR-010.

### ADR-010: Sync conflicts: HouseHub wins
- **Date:** 2026-12-25
- **Decision:** When HouseHub and Google Calendar disagree, HouseHub's copy wins.
- **Source:** Owner, in project thread.

### ADR-011: Docker only
- **Date:** 2026-12-25
- **Decision:** Docker is the only supported deployment. There is no separate non-Docker install. This overrides PROMPT.md section 8, which requires installation without Docker.
- **Source:** Owner, in project thread.

### ADR-012: Model versions
- **Date:** 2026-12-25
- **Decision:** Haiku 5.5, Sonnet 5.6, and Opus 5.6. If one of these is unavailable, use the other version of the same tier and record the change in MODEL_USAGE.md.
- **Source:** Owner, in project thread ("Those models are fine").

### ADR-013: Offline view is read-only
- **Date:** 2026-12-25
- **Decision:** When the server cannot be reached, screens show the last synced calendar, read-only.
- **Source:** Owner, in project thread ("Offline: Thanks fine", replying to the proposal).

### ADR-014: Microsoft 365 later
- **Date:** 2026-12-25
- **Decision:** Microsoft 365 is not in the first version. It comes after Google.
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

1. **Google sync timing.** Is Google Calendar sync part of the first version, or added after HouseHub's own calendar works?
2. **Role list details.** Confirm whether the parent PIN covers adding, editing, or both, and what other permissions exist beyond ADR-008.
3. **Platform versions.** Node, PostgreSQL, and Ubuntu Server versions are not specified. Propose them, or name them.
4. **Model identifiers.** PROMPT.md specifies Haiku 5.5, Sonnet 5.6 and Opus 5.6. The owner listed 5.5 and 5.6 for all three. Confirm which versions to use and whether falling back to the other version is allowed. Sonnet 5.6 has not been confirmed available.
5. **PROMPT.md location.** `PROMPT.md` is a Markdown file in the repository root, which PROMPT.md section 13 does not allow. It was not moved, because the owner has not decided. Should it move to `docs/` (for example `docs/agents/MASTER_PROMPT.md`), or stay as the one allowed exception, like README.md?
6. **Platform versions.** Node, PostgreSQL, and Ubuntu Server versions are not specified. Propose them, or name them.
7. **Offline behaviour.** When a display or phone cannot reach the HouseHub server, is viewing enough, or must people also be able to make changes that sync later?
8. **Technical names.** PROMPT.md uses `homehub-*` for directories and packages. Should these follow ADR-005 and become `househub-*`?
