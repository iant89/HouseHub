# HouseHub Architecture

*Status: Draft for review (Phase 1). Open items are listed in [DECISIONS.md](DECISIONS.md).*

## 1. Overview

HouseHub is a self-hosted household platform built as a **modular monolith**: one backend deployable, one database, and a set of frontend applications. Microservices are out of scope (see ADR-001).

Target runtime: **Ubuntu Server**, Linux systemd services, behind Nginx, with PostgreSQL on the same host by default (ADR-003).

## 2. Technology stack

| Layer | Choice | Notes |
|-------|--------|-------|
| Frontend | React, TypeScript, Vite | PWA-capable; WebSocket client |
| UI library | `packages/homehub-ui` (custom) | No generic UI kit as the visual base |
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA, Hibernate | REST plus WebSocket |
| Database | PostgreSQL | Schema managed by Flyway |
| Document work | Tesseract OCR, Apache Tika | Deferred (see Roadmap, Magic Import) |
| Calendar | iCalendar, CalDAV | Google and Microsoft: see DECISIONS, open question |
| Web server | Nginx | Reverse proxy and static hosting |

## 3. Repository layout

PROMPT.md section 12 gives the target layout. Only the parts needed for Phase 1 are created now:

```
CLAUDE.md, README.md     root (the only Markdown files allowed here)
docs/                    all other documentation
backend/homehub-server/  Spring Boot modular monolith (Phase 2)
applications/            homehub-web, homehub-display, homehub-admin, homehub-ui-studio (later)
packages/homehub-ui/     UI component library (Phase 3)
database/migrations/     Flyway migrations (Phase 2)
deployment/              systemd, nginx, scripts (Phase 7, with early drafts in Phase 2)
storage/                 photos, documents, backups (runtime data, not committed)
```

## 4. Backend module boundaries (proposed)

The backend is split into packages by business capability. Each module owns its tables and exposes services to other modules. Other modules must not query another module's tables directly.

| Module | Responsibility |
|--------|----------------|
| `core` | Configuration, logging, error handling, health endpoints, shared utilities |
| `auth` | Local accounts, sessions, roles, permissions |
| `household` | Household and family member profiles, avatars, colours |
| `calendar` | Events, calendars, recurrence, reminders, conflicts, sync adapters |
| `tasks` | Chores, tasks, rewards ledger, approvals |
| `planning` | Meals, recipes, shopping lists, pantry |
| `media` | Photos, albums, screensaver schedules |
| `importer` | Magic Import pipeline (upload, OCR, extraction, review queue) |
| `notifications` | Reminders and notification delivery over WebSocket |
| `devices` | Display and kiosk device registration and configuration |
| `admin` | Backups, system health, audit log views |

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
- **Offline:** the display and PWA must keep working when the server or the internet is unavailable. Detailed design is pending.
- **External services are optional.** The system must remain useful without Google, Microsoft, or LLM access.

## 7. Open architecture items

These are tracked in [DECISIONS.md](DECISIONS.md) and must be settled before Phase 2:

- Docker versus a plain systemd install (PROMPT.md requires no Docker; the owner has said a container would be ideal).
- Whether HouseHub's own calendar is the source of truth, synced out to Google Calendar.
- Account and role model: who has a login, and what each role can do.
- Offline sync strategy for the display.
