# HouseHub Project Structure

*Status: Draft for review (Phase 1).*

This document explains how the HouseHub repository is laid out, what exists today, what each folder becomes and when, and the naming and placement rules that apply to new files.

The authoritative layout is [ARCHITECTURE.md](../architecture/ARCHITECTURE.md) section 3. This document expands on it and does not change it. If the two ever disagree, ARCHITECTURE.md wins until the owner decides otherwise, and the disagreement is recorded as an open question here.

Other sources: [MASTER_PROMPT.md](../agents/MASTER_PROMPT.md) sections 12, 13, 14 and 16, [MODULES.md](../architecture/MODULES.md), [DATABASE.md](../architecture/DATABASE.md), [DECISIONS.md](../architecture/DECISIONS.md) (ADR-002, ADR-004, ADR-011, ADR-015, ADR-016, ADR-018, ADR-019, O-2, O-18, O-26), [UI_ARCHITECTURE.md](../ui/UI_ARCHITECTURE.md), and [ROADMAP.md](ROADMAP.md). Anything not found in those sources is marked **Proposal** or **Open question**.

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
| `scripts/` | Developer and maintenance scripts (section 8, question 2) | Phase 2 |
| `applications/` | Frontend applications: `househub-web`, `househub-display`, `househub-admin`, `househub-ui-studio` | Phase 2 for the first application (section 8, question 1). `househub-ui-studio` is created in Phase 3. The others later. |
| `packages/househub-ui/` | Shared component library (see [UI_ARCHITECTURE.md](../ui/UI_ARCHITECTURE.md)) | Phase 3 (HouseHub UI). Design tokens may start in Phase 2 as "initial UI tokens" (ROADMAP). The token layers, naming and location are in UI_ARCHITECTURE.md section 2. The token file format and the CSS build step are not yet decided (UI_ARCHITECTURE.md section 11, question 10). |
| `packages/househub-api-client/` | **Proposal:** shared API client (request functions, payload types, error mapping), kept out of the component library (UI_ARCHITECTURE.md section 1, section 11 question 7). Follows ADR-015. | Phase 2 (proposed). Not yet decided. |
| `deployment/` | Docker Compose, Nginx configuration, and deployment scripts | Early drafts in Phase 2, including a draft Docker Compose file (section 6). Complete in Phase 7 (Hardening) |
| `storage/` | Runtime data: `photos/`, `documents/`, `backups/`. Not committed. | Phase 2 (section 4) |
| `docs/ui/`, `docs/features/`, `docs/security/`, `docs/deployment/` | Documentation for each subject | When the subject is designed (MASTER_PROMPT section 13). `docs/ui/` is created in Phase 1 for this design. |

Notes:

- ARCHITECTURE.md section 3 says `deployment/` covers Docker Compose, Nginx, and scripts. The `systemd/` folder in MASTER_PROMPT section 12 is **not** used, because ADR-011 makes Docker the only supported deployment and removes the systemd entries.
- ARCHITECTURE.md section 3 names the root `scripts/` folder, and MASTER_PROMPT section 12 names `deployment/scripts/`. Both are listed in the sources. See section 8, question 2.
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
| `service` | Business logic and transaction boundaries | Calls only its own persistence and other modules' public services |
| `persistence` | Repositories and JPA entities | Only the owning module's services use them |

**Public package per module (proposal).** MODULES.md says each module exposes one public service interface, and other modules depend on that interface only. The table shows where each one sits. The root package of each module (for example `io.househub.calendar`) holds the public interface. Sub-packages hold the implementation and are not used by other modules. Event types are in a public `event` sub-package.

| Module | Public package (proposal) | Public services (MODULES.md) | Events published (MODULES.md) |
|--------|---------------------------|------------------------------|-------------------------------|
| `core` | `io.househub.core` | Not named in MODULES.md. Proposed: one public interface per capability (configuration, file storage, WebSocket transport, audit writer, error mapping) | None listed |
| `household` | `io.househub.household` | `HouseholdService` | `MemberChanged` |
| `auth` | `io.househub.auth` | `AuthService`, `CurrentPrincipal` | None listed |
| `devices` | `io.househub.devices` | `DeviceService`, `PinService`, `PinGate` | None listed |
| `calendar` | `io.househub.calendar` | `CalendarService`, `SyncService`, and the public recurrence helper that `tasks` uses (name not yet set) | `CalendarEventChanged` |
| `tasks` | `io.househub.tasks` | `TaskService`, `RewardService` | `TaskCompleted`, `RedemptionDecided` |
| `planning` | `io.househub.planning` | `ShoppingService`, `MealPlanService` | None listed |
| `media` | `io.househub.media` | `AlbumService` | None listed |
| `importer` (Phase 5) | `io.househub.importer` | Pipeline stages. Creates records only through the owning module's service, after approval | None listed |
| `notifications` | `io.househub.notifications` | `NotificationService` | None listed |
| `home` (Phase 5) | `io.househub.home` | `HomeService` | None listed |
| `admin` | `io.househub.admin` | None. Reads other modules' public services | None listed |

**Domain events (proposal).** MODULES.md says a module publishes Spring application events after a transaction commits (`@TransactionalEventListener`), and the events carry identifiers and the new revision. Each event type is a record in the publishing module's public `event` sub-package (for example `io.househub.calendar.event`), so a listener depends on the event type and not on the publisher's internals.

**Enforcement of module boundaries.** The boundary is enforced by an automated module-boundary check, not by the package layout. Java package-private access does not extend to sub-packages: a class in `io.househub.calendar.api` cannot use a package-private class in `io.househub.calendar.service`. A class used across sub-packages must therefore be public, and a public class in one module's sub-package can be referenced from another module. Package layout alone does not stop that. MODULES.md requires an ArchUnit or equivalent check, and that check is **part of Phase 2 test infrastructure**, not an optional extra. Dependency direction is set in ARCHITECTURE.md section 4 (for example, `core` depends on nothing, and `importer` and `admin` are never depended on).

Calendar sync adapters (for example Google) sit inside `calendar` as a sub-package, such as `calendar/sync/google` (**proposal**), because ARCHITECTURE.md section 4 places sync adapters in `calendar`. Only the adapters call provider APIs (MODULES.md).

The `home` module name is proposed in ARCHITECTURE.md section 4 and is not final.

## 4. Migrations, storage, and scripts

**Migrations.** Schema changes are Flyway migrations (ARCHITECTURE.md sections 2 and 3, Phase 2) in `database/migrations/`. The schema is described in [DATABASE.md](../architecture/DATABASE.md).

- Flyway in Spring Boot reads `classpath:db/migration` by default. The build must therefore either package the `database/migrations/` folder onto the classpath (for example as `db/migration`), or configure the Flyway location to point at it. This applies to the application, the tests, and the Docker image, and each of the three must load the same migrations.
- **Proposal:** use Flyway's default naming (`V<number>__<description>.sql`) and one folder for all migrations, not one per module, so that the order is in one place.

**Storage.** `storage/` holds runtime data: `photos/`, `documents/`, and `backups/` (ARCHITECTURE.md section 3). It is not committed (ARCHITECTURE.md section 3, DEVELOPMENT_GUIDE.md). There is no `.gitignore` in the repository today.

- **Proposal:** from Phase 2, ignore `storage/*` in `.gitignore`, keep `!storage/.gitkeep`, so the empty folder exists in a fresh clone.
- **Proposal:** in the Compose draft, `storage/` maps to a Docker volume that the server writes to, so runtime data survives when the container is replaced. The mapping (a named volume or a host directory) is set in the Phase 2 Compose draft.
- Uploaded files are validated before they are stored (MASTER_PROMPT section 17, API.md section 3.5).

**Scripts.** Developer and maintenance scripts go in the root `scripts/` folder (ARCHITECTURE.md section 3, Phase 2). Installation and deployment scripts go under `deployment/` (ARCHITECTURE.md section 3). Where installation scripts live is an open question (section 8, question 2).

## 5. Naming rules

| Item | Rule | Source |
|------|------|--------|
| Directories and packages | Begin with `househub-` (for example `packages/househub-ui`, `backend/househub-server`) | ADR-015 |
| Product name | HouseHub. "HomeHub" in MASTER_PROMPT means the same product and is not renamed in that file | ADR-005, ADR-016 |
| Java base package | `io.househub`. Not a `househub-*` name, so it is an exception to ADR-015 to confirm | **Proposal** (section 8, question 3) |
| TypeScript package scope | `@househub`, for example `@househub/ui`. Not a `househub-*` name, so it is an exception to ADR-015 to confirm | **Proposal** (section 8, question 3) |
| Markdown file names | `UPPER_SNAKE_CASE.md` in the existing docs (for example `PROJECT_STATUS.md`) | Observed in `docs/` |
| Migration files | Flyway default `V<number>__<description>.sql` | **Proposal** |

The Java and TypeScript names are not decided. Owner confirmation is needed before the first package is created in Phase 2.

## 6. Tooling by phase

Choices are made in the phase shown. Items marked **decided** come from the sources. Everything else is open. This document does not choose any tool.

| Phase | Area | Status |
|-------|------|--------|
| Phase 2 | Frontend language and bundler | **Decided:** TypeScript, React, Vite (ARCHITECTURE.md section 2, MASTER_PROMPT section 8) |
| Phase 2 | Java version | **Decided:** Java 21 minimum and target (ADR-002) |
| Phase 2 | Node | **Owner-approved (O-2): Node 26 LTS.** Node 26 was first released on 5 May 2026. The latest LTS release is 26.15.1 (nodejs.org release page, cached 24 December 2026). The exact version is confirmed on the release page before code, as ADR-019 requires. |
| Phase 2 | Ubuntu Server | **Owner-approved (O-2): Ubuntu Server 26.04 LTS.** Released April 2026, with standard security maintenance until May 2031 (ubuntu.com release cycle). The exact version is confirmed before code, as ADR-019 requires. |
| Phase 2 | PostgreSQL | **Owner-approved (O-2): PostgreSQL 19.** Released 19 November 2026. The current minor release is 19.0 (postgresql.org versioning page, cached 24 December 2026). The exact minor version is confirmed before code, as ADR-019 requires. PostgreSQL 18 is the fallback if 19 is not ready for production use (O-2). |
| Phase 2 | Spring Boot | **Open: version not yet chosen.** It must support Java 21 (ADR-002). |
| Phase 2 | Java build tool | **Open.** Candidates: Maven, Gradle. The build must package `database/migrations/` (section 4). |
| Phase 2 | JavaScript package manager and workspace tool for `applications/` and `packages/` | **Open.** Candidates: npm workspaces, pnpm workspaces, Yarn workspaces |
| Phase 2 | Backend test framework | **Open.** Candidates: JUnit with Spring Boot test support, plus Testcontainers for PostgreSQL |
| Phase 2 | Module-boundary check | **Required in Phase 2 test infrastructure** (MODULES.md, section 3 above). Candidate: ArchUnit or an equivalent. Tool not yet chosen. |
| Phase 2 | Frontend unit test framework | **Open.** Candidates: Vitest, Jest |
| Phase 2 | Linting and formatting for TypeScript and Java | **Open** |
| Phase 2 | Docker Compose draft | **Draft file in Phase 2**, for the application and its database. Completed in Phase 7. Docker is the only deployment (ADR-011). Image and Compose details are open. |
| Phase 2 | HTTPS on the home network | **Open question O-44 (proposed number, section 8, question 7).** Secure cookies (API.md section 2) and service workers need HTTPS, and a plain LAN address will not work. Google sign-in has its own HTTPS redirect requirement (O-26). |
| Phase 3 | Component and UI test tooling, UI Studio | **Open** (see [UI_ARCHITECTURE.md](../ui/UI_ARCHITECTURE.md)). `applications/househub-ui-studio` is created in Phase 3 (ROADMAP Phase 3). |
| Phase 4 | End-to-end browser testing tool | **Open.** Candidate: Playwright. It is chosen in Phase 4, and end-to-end tests for critical workflows (MASTER_PROMPT section 16) are required before any Phase 4 feature is marked COMPLETE (CLAUDE.md standing rule 5). |
| Phase 7 | Container images and Compose | **Decided:** Docker is the only deployment (ADR-011). Compose is completed in Phase 7, from the Phase 2 draft. |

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

Each question has a one-line recommendation. None is decided here.

1. **First frontend application.** Which of the four applications is bootstrapped first in Phase 2? *Recommendation: `househub-web`, because it is the family-facing app named first in ARCHITECTURE.md section 5, after the backend, as DECISIONS.md O-18 records. The owner must confirm.*
2. **Script locations.** Do installation scripts live in `deployment/scripts/` or in root `scripts/`? *Recommendation: developer and maintenance scripts in root `scripts/`, and installation scripts in `deployment/scripts/`, so that each set has one home. DECISIONS.md O-18 records the same split, pending owner confirmation.*
3. **Java and TypeScript names.** Are `io.househub` (Java base package) and `@househub` (TypeScript scope) accepted as exceptions to the `househub-*` rule in ADR-015? *Recommendation: confirm both as named exceptions in DECISIONS.md. They are package and scope names rather than directory names, so ADR-015 still governs directories such as `packages/househub-ui`. Neither is decided.*
4. **`storage/` in version control.** Is it ignored by `.gitignore` from Phase 2? *Recommendation: yes. Ignore `storage/*`, keep `!storage/.gitkeep`, and map `storage/` to a Docker volume in the Compose draft (section 4). DECISIONS.md O-18 records the same recommendation.*
5. **`home` module name.** Is `home` kept for weather, countdowns, announcements, household notes, and maintenance reminders? *Recommendation: keep `home` until a better name is agreed, because ARCHITECTURE.md section 4 marks it as proposed.*
6. **Documentation check.** Should the Markdown placement check run in Phase 2? *Recommendation: yes, run it in CI or as a script from the first Phase 2 commit, as MASTER_PROMPT section 20 asks.*
7. **HTTPS on the home network (O-44, proposed number).** Should HouseHub be served over HTTPS on the home network from Phase 2? Secure cookies and service workers need HTTPS, and a plain LAN address will not work. *Recommendation: yes, from Phase 2, with a certificate that the household's devices trust. The method (for example a domain with a certificate, or a private certificate authority) is the owner's choice. The Project Lead records this as O-44 in DECISIONS.md. Google's own HTTPS redirect requirement is already covered by O-26.*
