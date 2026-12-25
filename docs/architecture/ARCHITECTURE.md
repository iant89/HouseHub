# HouseHub Architecture

*Status: Draft for review (Phase 1). Open items are listed in [DECISIONS.md](DECISIONS.md).*

## 1. Overview

HouseHub is a self-hosted household platform built as a **modular monolith**: one backend deployable, one database, and a set of frontend applications. Microservices are out of scope (see ADR-001).

Target host: **Ubuntu Server** (ADR-003), with Nginx in front and PostgreSQL as the database. Deployment is Docker only (ADR-011).

## 2. Technology stack

| Layer | Choice | Notes |
|-------|--------|-------|
| Frontend | React, TypeScript, Vite | PWA-capable; WebSocket client |
| UI library | `packages/househub-ui` (custom) | No generic UI kit as the visual base |
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA, Hibernate | REST plus WebSocket |
| Database | PostgreSQL | Schema managed by Flyway |
| Document work | Tesseract OCR, Apache Tika | OCR scanning deferred (ADR-007); Tika is used by Magic Import (Phase 5) |
| Calendar | iCalendar, CalDAV, Google (two-way, ADR-009) | Microsoft 365 later (ADR-014) |
| Web server | Nginx | Reverse proxy and static hosting |
| Local LLM | Optional, not selected | Deferred (ADR-007) |

## 3. Repository layout

PROMPT.md section 12 gives the target layout. Only `docs/` and the root files exist today. The rest is created in the phase shown:

```
CLAUDE.md, README.md     root Markdown (ADR-004, ADR-016)
docs/                    all other documentation
backend/househub-server/  Spring Boot modular monolith (Phase 2)
scripts/                 developer and maintenance scripts (Phase 2)
applications/            househub-web, househub-display, househub-admin, househub-ui-studio (later)
packages/househub-ui/     UI component library (Phase 3)
database/migrations/     Flyway migrations (Phase 2)
deployment/              Docker Compose, nginx, scripts (Phase 7, with early drafts in Phase 2)
storage/                 photos, documents, backups (runtime data, not committed)
```

Directory and package names use `househub-*` (ADR-015).

## 4. Backend module boundaries (proposed)

The backend is split into packages by business capability. Each module owns its tables and exposes services to other modules. Other modules must not query another module's tables directly.

| Module | Responsibility |
|--------|----------------|
| `core` | Configuration, logging, error handling, health endpoints, file storage service, real-time (WebSocket) transport, audit log writing |
| `auth` | Local accounts, sessions, roles, permissions |
| `household` | Household and family member profiles, avatars, colours |
| `calendar` | Events, calendars, recurrence, reminder rules, conflicts, sync adapters |
| `tasks` | Chores, tasks, rewards ledger, approvals |
| `planning` | Meals, recipes, shopping lists, pantry |
| `media` | Photos, albums, screensaver schedules |
| `importer` | Magic Import pipeline (upload, OCR, extraction, review queue) |
| `notifications` | Scheduling and delivery of reminders and notifications raised by other modules |
| `home` (name proposed) | Weather, countdowns, announcements, household notes, maintenance reminders |
| `devices` | Display and kiosk device registration and configuration |
| `admin` | Backups, system health, audit log views |

School and sports schedules are proposed as calendar events, often created through `importer`.

Proposed dependency rules (no cycles):
- `core` depends on no other module; every module may depend on `core`.
- `household` depends only on `core`. `auth` may depend on `household` (an account belongs to a member; a member need not have an account).
- `devices` may depend on `auth` and `household`. `notifications` may depend on `household` and `devices`.
- Feature modules (`calendar`, `tasks`, `planning`, `media`, `home`) may depend on `household`, `auth`, `devices`, and `notifications`. They call `notifications` to raise a reminder; it never calls them.
- `home` may also depend on `calendar` (countdowns).
- `importer` may call the modules it creates records in. `admin` may call any module's service. No module depends on `importer` or `admin`.
- Foreign keys follow the same direction and reference only primary keys. Reads and writes go through the owning module's service.

Each module has an API layer (controllers and DTOs), a service layer (business logic and transactions), and a persistence layer (repositories and entities). Controllers hold no business logic (PROMPT.md section 16).

## 5. Frontend applications

| App | Purpose |
|-----|---------|
| `househub-web` | Family use on phones, tablets, and desktops |
| `househub-display` | Wall display and kiosk mode, landscape and portrait |
| `househub-admin` | Administration, device management, backups |
| `househub-ui-studio` | Component preview, token inspection, responsive and touch testing |

All apps consume `packages/househub-ui`. They share the API client, not the UI state.

## 6. Cross-cutting concerns

- **Security:** local authentication, role-based authorisation, protected admin functions, validated uploads, audit logging. Also required: secure password storage and sessions, kiosk access restrictions, and protected storage of integration credentials (PROMPT.md section 17). The account model is decided (ADR-008); role details and PIN scope are open (DECISIONS, open question 2).
- **Calendar sync:** two-way with Google (ADR-009), built directly after the core calendar (ADR-018). Where an event changed on both sides since the last sync, HouseHub's copy wins; otherwise changes and deletions carry across (ADR-010). The calendar data model must support this from the start (sync state, last-synced revision, external IDs, and tombstones for deletions).
- **Offline:** when the server cannot be reached, screens show the last synced calendar, read-only (ADR-013). The system must work without internet access.
- **External services are optional.** The system must remain useful without Google, Microsoft, or LLM access.

## 7. Open architecture items

These are tracked in [DECISIONS.md](DECISIONS.md) and are still open:

- Other role permissions beyond ADR-008 and ADR-017 (DECISIONS, open question 1). Needed before authorization design.
- Exact Node, PostgreSQL, and Ubuntu Server version numbers (DECISIONS, open question 2, under ADR-019). Needed before Phase 2.
