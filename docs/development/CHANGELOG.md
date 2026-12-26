# Changelog

## Unreleased

### Added
- Photos and screensaver design draft (`features/PHOTOS_AND_SCREENSAVER.md`): albums, uploads, screensaver order and effects, and open questions P-1 to P-14. No code.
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
