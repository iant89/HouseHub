# HouseHub Development Guide

Conventions for working on HouseHub. Phase 2 will add build and run instructions once the projects exist.

## Principles
- Inspect existing code before changing it.
- Follow the decisions in [DECISIONS.md](../architecture/DECISIONS.md). Ask before changing a decision.
- Test before claiming completion. Do not disable or weaken tests to get a green build.
- Keep documentation in step with code changes.

## Repository rules
- Root Markdown: only `CLAUDE.md` and `README.md` (ADR-004). `PROMPT.md` is also in the root, pending open question 5.
- All other Markdown: under `docs/`, and linked from [docs/README.md](../README.md).
- Do not commit secrets, local storage contents, or backups.

## Code conventions (from PROMPT.md section 16)
- **Frontend:** strict TypeScript, no `any`, accessible and touch-friendly controls, no unnecessary dependencies.
- **Backend:** constructor injection, DTOs at the API boundary, Bean Validation, explicit transaction boundaries, centralised exception handling, structured logging, no business logic in controllers.
- **Database:** Flyway migrations for every schema change, explicit foreign keys, indexes where queried, no destructive migration without a plan.

## Testing
Unit, integration, API, UI component, and end-to-end tests for critical workflows. Every discovered bug gets a regression test.

## Pull requests
Each change goes on a branch and into a pull request for owner review. Phase 1 documentation is the first.

## Before committing
Run the checks in PROMPT.md section 20: root Markdown, docs index, links, `MODEL_USAGE.md`, `PROJECT_STATUS.md`, tests, builds, migrations, and no unrelated files. A feature is COMPLETE only when it meets PROMPT.md section 18.
