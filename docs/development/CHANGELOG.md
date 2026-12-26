# Changelog

## Unreleased

- Phase 2 display PIN: admin-set 4-digit PIN, display unlocks for 10 minutes, lockout after 5 wrong PINs (ADR-026).
- Phase 2 wall display pairing: admin-issued single-use codes, hashed device tokens, device list and revoke (ADR-025).
### Added
- Phase 2 backend bootstrap: Spring Boot 4.2.1 on Java 21 in `backend/househub-server`, Flyway baseline (`database/migrations/V1__baseline.sql`), `GET /api/v1/health`, configuration, and tests including an ArchUnit module-boundary check (ADR-020).
- Phase 2 frontend bootstrap: `applications/househub-web` (React, TypeScript strict, Vite, Vitest), a health status page, and initial UI tokens (`src/styles/tokens.css`).
- CI workflow `.github/workflows/backend.yml`: backend build and tests against a PostgreSQL 19.0 service, and a check that the server reports version 19.
- Repository `.gitignore` for build output, runtime `storage/` data and local secrets.
- Phase 1 design drafts: database (`architecture/DATABASE.md`), API (`architecture/API.md`), module specifications (`architecture/MODULES.md`), calendar and Google sync (`features/CALENDAR.md`), UI foundations (`ui/UI_ARCHITECTURE.md`), and project structure (`development/PROJECT_STRUCTURE.md`).
- Open questions O-1 to O-29 with recommendations in `DECISIONS.md`.
- Parallel-agent rule in `agents/AGENT_RULES.md` (owner request).
- Owner decisions ADR-008 to ADR-016.
- Master prompt moved from `PROMPT.md` to `docs/agents/MASTER_PROMPT.md` (ADR-016).
- Phase 1 documentation: `CLAUDE.md`, documentation index, architecture draft, decision log, project status, roadmap, development guide, and agent governance documents.
