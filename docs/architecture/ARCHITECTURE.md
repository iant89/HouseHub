# HouseHub Architecture

*Status: Draft for review (Phase 1). Open items are listed in [DECISIONS.md](DECISIONS.md).*

## 1. Overview

HouseHub is a self-hosted household platform built as a **modular monolith**: one backend deployable, one database, and a set of frontend applications. Microservices are out of scope (see ADR-001).

Target host: **Ubuntu Server** (ADR-003), with Nginx in front and PostgreSQL as the database. Packaging (systemd, Docker, or both) is open; see DECISIONS, open question 1.

## 2. Technology stack

| Layer | Choice | Notes |
|-------|--------|-------|
| Frontend | React, TypeScript, Vite | PWA-capable; WebSocket client |
| UI library | `packages/homehub-ui` (custom) | No generic UI kit as the visual base |
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA, Hibernate | REST plus WebSocket |
| Database | PostgreSQL | Schema managed by Flyway |
| Document work | Tesseract OCR, Apache Tika | Deferred (see Roadmap, Magic Import) |
| Calendar | iCalendar, CalDAV, Google (two-way, ADR-009) | Microsoft 365 timing: see DECISIONS, open question 2 |
| Web server | Nginx | Reverse proxy and static hosting |
| Local LLM | Optional, not selected | Deferred (ADR-007) |

## 3. Repository layout

PROMPT.md section 12 gives the target layout. Only the parts needed for Phase 1 are created now:

```
CLAUDE.md, README.md     root Markdown (PROMPT.md is also here, pending open question 5)
docs/                    all other documentation
backend/homehub-server/  Spring Boot modular monolith (Phase 2)
applications/            homehub-web, homehub-display, homehub-admin, homehub-ui-studio (later)
packages/homehub-ui/     UI component library (Phase 3)
database/migrations/     Flyway migrations (Phase 2)
deployment/              systemd, nginx, scripts (Phase 7, with early drafts in Phase 2)
storage/                 photos, documents, backups (runtime data, not committed)
```

The `homehub-*` names come from PROMPT.md; see open question 8.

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

Proposed dependency rules: every module may depend on `core`; feature modules may depend on `household` and `auth`; `importer` may call the services of modules it creates records in, and none of them may depend on `importer`; no cycles. Foreign keys may reference another module's primary key, but reads and writes go through that module's service.

Each module has an API layer (controllers and DTOs), a service layer (business logic and transactions), and a persistence layer (repositories and entities). Controllers hold no business logic (PROMPT.md section 16).

## 5. Frontend applications

| App | Purpose |
|-----|---------|
| `homehub-web` | Family use on phones, tablets, and desktops |
| `homehub-display` | Wall display and kiosk mode, landscape and portrait |
| `homehub-admin` | Administration, device management, backups |
| `homehub-ui-studio` | Component preview, token inspection, responsive and touch testing |

All apps consume `packages/homehub-ui`. They share the API client, not the UI state.

## 6. Cross-cutting concerns

- **Security:** local authentication, role-based authorisation, protected admin functions, validated uploads, audit logging. Detailed design is pending (see DECISIONS, open questions on accounts and roles).
- **Offline:** offline operation is required (PROMPT.md section 9), and the system must work without internet access. Behaviour when a client cannot reach the server is open question 7.
- **External services are optional.** The system must remain useful without Google, Microsoft, or LLM access.

## 7. Open architecture items

These are tracked in [DECISIONS.md](DECISIONS.md) and must be settled before Phase 2:

- Docker versus a plain systemd install (PROMPT.md requires no Docker; the owner has said a container would be ideal).
- Calendar conflict resolution between HouseHub and Google (two-way sync is decided, ADR-009; see DECISIONS, open question 2).
- Account and role model: adults log in, children have passwordless profiles, and the wall display has an optional parent PIN (ADR-008). Exact permissions are open (DECISIONS, open question 3).
- Offline behaviour and sync strategy (open question 7).
- Node, PostgreSQL, and Ubuntu Server versions (open question 6).
