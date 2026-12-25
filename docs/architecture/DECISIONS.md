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
- **Note:** Packaging (plain systemd versus container) is open; see the open items below.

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
- **Still open:** source of truth and sync direction, whether Google sync is in the first version, and whether and when Microsoft 365 is included (see below).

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
- **Still open:** which side wins a conflict, and whether Google sync is in the first version.

## Open questions

These need the owner's decision before the related design is written. Nothing here is assumed.

1. **Docker or plain install.** PROMPT.md section 8 says the app must be installable without Docker. The owner said a Docker container "would be ideal" on Ubuntu Server. Which is required: plain systemd install with Docker optional, or a Docker-first deployment?
2. **Calendar sync details.** Which side wins a conflict between HouseHub and Google? Is Google sync in the first version? Are Microsoft 365 and CalDAV included, and if so, when? (Two-way Google sync is decided, ADR-009.)
3. **Role list details.** Confirm whether the parent PIN covers adding, editing, or both, and what other permissions exist beyond ADR-008.
4. **Model identifiers.** PROMPT.md specifies Haiku 5.5, Sonnet 5.6 and Opus 5.6. The owner listed 5.5 and 5.6 for all three. Confirm which versions to use and whether falling back to the other version is allowed. Sonnet 5.6 has not been confirmed available.
5. **PROMPT.md location.** `PROMPT.md` is a Markdown file in the repository root, which PROMPT.md section 13 does not allow. It was not moved, because the owner has not decided. Should it move to `docs/` (for example `docs/agents/MASTER_PROMPT.md`), or stay as the one allowed exception, like README.md?
6. **Platform versions.** Node, PostgreSQL, and Ubuntu Server versions are not specified. Propose them, or name them.
7. **Offline behaviour.** When a display or phone cannot reach the HouseHub server, is viewing enough, or must people also be able to make changes that sync later?
8. **Technical names.** PROMPT.md uses `homehub-*` for directories and packages. Should these follow ADR-005 and become `househub-*`?
