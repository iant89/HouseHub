# HouseHub Project Structure

*Status: Draft for review (Phase 1).*

This document explains how the HouseHub repository is laid out, what exists today, what each folder becomes and when, and the naming and placement rules that apply to new files.

The authoritative layout is [ARCHITECTURE.md](../architecture/ARCHITECTURE.md) section 3. This document expands on it and does not change it. If the two ever disagree, ARCHITECTURE.md wins until the owner decides otherwise, and the disagreement is recorded as an open question here.

Other sources: [MASTER_PROMPT.md](../agents/MASTER_PROMPT.md) sections 12, 13 and 14, [DECISIONS.md](../architecture/DECISIONS.md) (ADR-004, ADR-011, ADR-015, ADR-016, ADR-018, ADR-019), and [ROADMAP.md](ROADMAP.md). Anything not found in those sources is marked **Proposal** or **Open question**.

## 1. What exists today

Only these are in the repository:

```
CLAUDE.md          root entry point (Markdown)
README.md          root readme (Markdown, ADR-004)
docs/              all other documentation
```

No application, backend, package, database, or script folders exist yet. Each is created in the phase shown in section 2, when its work starts (MASTER_PROMPT section 14).

## 2. Folders and the phase each one appears in

Phase names follow [ROADMAP.md](ROADMAP.md). The phase in the table is the phase that first creates the folder.

| Folder | Purpose (ARCHITECTURE.md section 3 unless noted) | First created in |
|--------|--------------------------------------------------|------------------|
| `CLAUDE.md`, `README.md` | Root Markdown only (ADR-004, ADR-016) | Exists |
| `docs/` | All other documentation, grouped by subject | Exists |
| `backend/househub-server/` | Spring Boot modular monolith (section 3 below) | Phase 2 (Backend bootstrap) |
| `database/migrations/` | Flyway migrations (section 4) | Phase 2 (Flyway) |
| `scripts/` | Developer and maintenance scripts | Phase 2 |
| `applications/` | Frontend applications: `househub-web`, `househub-display`, `househub-admin`, `househub-ui-studio` | Phase 2 for the first application, others later. *Open question: which application is bootstrapped first.* |
| `packages/househub-ui/` | Shared component library (see [UI_ARCHITECTURE.md](../ui/UI_ARCHITECTURE.md)) | Phase 3 (HouseHub UI). Design tokens may start in Phase 2 as "initial UI tokens" (ROADMAP). |
| `deployment/` | Docker Compose, Nginx configuration, and deployment scripts | Early drafts in Phase 2, complete in Phase 7 (Hardening) |
| `storage/` | Runtime data: `photos/`, `documents/`, `backups/`. Not committed. | Phase 2 (see section 5) |
| `docs/ui/`, `docs/features/`, `docs/security/`, `docs/deployment/` | Documentation for each subject | When the subject is designed (MASTER_PROMPT section 13). `docs/ui/` is created in Phase 1 for this design. |

Notes:

- ARCHITECTURE.md section 3 says `deployment/` covers Docker Compose, Nginx, and scripts. The `systemd/` folder in MASTER_PROMPT section 12 is **not** used, because ADR-011 makes Docker the only supported deployment and removes the systemd entries.
- ARCHITECTURE.md section 3 names the root `scripts/` folder, and MASTER_PROMPT section 12 names `deployment/scripts/`. Both are listed in the sources. See section 6 for the open question.
- `applications/` is listed in ARCHITECTURE.md section 3 as "later". Its first use is shown above as an open question, not a decision.

## 3. Backend layout

The backend is one Spring Boot modular monolith (ADR-001), at `backend/househub-server/`. The module list follows ARCHITECTURE.md section 4.

**Proposal:** the Java base package is `io.househub`, with one sub-package per module:

```
backend/househub-server/
  src/main/java/io/househub/
    core/                  configuration, logging, errors, health, storage, WebSocket, audit
    auth/
    household/
    calendar/
    tasks/
    planning/
    media/
    importer/
    notifications/
    home/                  name proposed in ARCHITECTURE.md section 4
    devices/
    admin/
```

Each module folder follows the layering in ARCHITECTURE.md section 4: an API layer, a service layer, and a persistence layer.

**Proposal:** inside each module:

| Sub-package | Holds | Rule (MASTER_PROMPT section 16) |
|-------------|-------|----------------------------------|
| `api` | Controllers and request and response DTOs | Controllers hold no business logic and do not access the database directly |
| `service` | Business logic and transaction boundaries | Calls only its own persistence and other modules' services |
| `persistence` | Repositories and JPA entities | Only the owning module's services use them |

Module dependency direction is set in ARCHITECTURE.md section 4 (for example, `core` depends on nothing, and `importer` and `admin` are never depended on). Those rules are enforced in code by package layout and, where practical, by an automated check (proposal, Phase 2). Calendar sync adapters (for example Google) sit inside `calendar` as a sub-package, such as `calendar/sync/google` (**proposal**), because ARCHITECTURE.md section 4 places sync adapters in `calendar`.

The `home` module name is proposed in ARCHITECTURE.md section 4 and is not final.

## 4. Migrations, storage, and scripts

**Migrations.** Schema changes are Flyway migrations (ARCHITECTURE.md section 2) in `database/migrations/` (ARCHITECTURE.md section 3, Phase 2). The schema is described in [DATABASE.md](../architecture/DATABASE.md). **Proposal:** use Flyway's default naming (`V<number>__<description>.sql`) and one folder for all migrations, not one per module, so that the order is in one place.

**Storage.** `storage/` holds runtime data: `photos/`, `documents/`, and `backups/` (ARCHITECTURE.md section 3). It is not committed. The Phase 2 plan to list `storage/` in `.gitignore` is **a proposal** from the Phase 1 brief, not yet in the sources. There is no `.gitignore` in the repository today. Uploaded files are validated before they are stored (MASTER_PROMPT section 17).

**Scripts.** Developer and maintenance scripts go in the root `scripts/` folder (ARCHITECTURE.md section 3, Phase 2). Installation and deployment scripts go under `deployment/` (ARCHITECTURE.md section 3). Where installation scripts live is an open question (section 6).

## 5. Naming rules

| Item | Rule | Source |
|------|------|--------|
| Directories and packages | Begin with `househub-` (for example `packages/househub-ui`, `backend/househub-server`) | ADR-015 |
| Product name | HouseHub. "HomeHub" in MASTER_PROMPT means the same product and is not renamed in that file | ADR-005, ADR-016 |
| Java base package | `io.househub` | **Proposal** |
| TypeScript package scope | `@househub`, for example `@househub/ui` | **Proposal** |
| Markdown file names | `UPPER_SNAKE_CASE.md` in the existing docs (for example `PROJECT_STATUS.md`) | Observed in `docs/` |
| Migration files | Flyway default `V<number>__<description>.sql` | **Proposal** |

The Java and TypeScript names are not decided. Owner confirmation is needed before the first package is created in Phase 2.

## 6. Tooling by phase

Choices are made in the phase shown. Items marked **decided** come from the sources. Everything else is open. This document does not choose any tool.

| Phase | Area | Status |
|-------|------|--------|
| Phase 2 | Frontend language and bundler | **Decided:** TypeScript, React, Vite (ARCHITECTURE.md section 2, MASTER_PROMPT section 8) |
| Phase 2 | Java version | **Decided:** Java 21 minimum and target (ADR-002) |
| Phase 2 | Node, Ubuntu Server, PostgreSQL exact versions | **Open:** confirm before any code is written (ADR-019) |
| Phase 2 | Java build tool | **Open.** Candidates: Maven, Gradle |
| Phase 2 | JavaScript package manager and workspace tool for `applications/` and `packages/` | **Open.** Candidates: npm workspaces, pnpm workspaces, Yarn workspaces |
| Phase 2 | Backend test framework | **Open.** Candidates: JUnit with Spring Boot test support, plus Testcontainers for PostgreSQL |
| Phase 2 | Frontend unit test framework | **Open.** Candidates: Vitest, Jest |
| Phase 2 | Linting and formatting for TypeScript and Java | **Open** |
| Phase 3 | Component and UI test tooling, UI Studio | **Open** (see [UI_ARCHITECTURE.md](../ui/UI_ARCHITECTURE.md)) |
| Phase 7 | End-to-end browser testing | **Open.** Candidates: Playwright |
| Phase 7 | Container images and Compose | **Decided:** Docker is the only deployment (ADR-011). Image and Compose details are open |

Two things are fixed for every phase: Docker is the deployment method (ADR-011), and the repository follows the layout in ARCHITECTURE.md section 3.

## 7. Placement rules

- **Markdown:** only `CLAUDE.md` and `README.md` may sit in the repository root. All other Markdown goes under `docs/` (ADR-004, ADR-016, MASTER_PROMPT section 13).
- **Documentation index:** every new document is linked from [docs/README.md](../README.md). A document is not complete until it is listed there.
- **Authoritative documents:** if a new document is an authoritative project instruction, [CLAUDE.md](../../CLAUDE.md) is updated too (MASTER_PROMPT section 13).
- **Duplicates:** a specification lives in one place. Other documents link to it (MASTER_PROMPT section 13).
- **Links:** documentation links are relative and must resolve from the file they appear in. Links are checked before a change is committed (MASTER_PROMPT section 20).
- **Validation:** an automated check that finds Markdown files outside `CLAUDE.md`, `README.md`, and `docs/` is requested by MASTER_PROMPT section 20. **Proposal:** add it in Phase 2 with the test infrastructure.
- **Non-Markdown files:** do not move non-Markdown files into `docs/` to satisfy the Markdown rule (MASTER_PROMPT section 13).

## 8. Open questions

Each question has a one-line recommendation.

1. **First frontend application.** Which of the four applications is bootstrapped first in Phase 2? *Recommendation: `househub-web`, because it is the family-facing app named first in ARCHITECTURE.md section 5. The owner must confirm.*
2. **Script locations.** Do installation scripts live in `deployment/scripts/` or in root `scripts/`? *Recommendation: developer and maintenance scripts in root `scripts/`, and installation scripts in `deployment/scripts/`, so that each set has one home.*
3. **Java and TypeScript names.** Are `io.househub` and `@househub` accepted? *Recommendation: accept both, since they match the `househub-*` naming in ADR-015.*
4. **`storage/` in version control.** Is it ignored by `.gitignore` from Phase 2? *Recommendation: yes, add `storage/` to `.gitignore` in Phase 2, with an empty placeholder folder if the application needs one at startup.*
5. **`home` module name.** Is `home` kept for weather, countdowns, announcements, household notes, and maintenance reminders? *Recommendation: keep `home` until a better name is agreed, because ARCHITECTURE.md section 4 marks it as proposed.*
6. **Layout of `applications/`.** Does `applications/` stay as the top-level folder for frontend apps? *Recommendation: keep it, because ARCHITECTURE.md section 3 and MASTER_PROMPT section 12 both use it.*
7. **Documentation check.** Should the Markdown placement check run in Phase 2? *Recommendation: yes, run it in CI or as a script from the first Phase 2 commit, as MASTER_PROMPT section 20 asks.*
