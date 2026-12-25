# HouseHub Roadmap

Phases follow PROMPT.md section 14. Dates are not set. Each phase starts only after the owner has approved the previous phase's deliverables.

## Phase 1: Discovery and Architecture (current)
- Repository assessment (done)
- Architecture draft, module boundaries, decision log (drafted, awaiting review)
- Database design and API specification (not started; authorization parts wait on open question 1)
- Development roadmap (this document)
- Module specifications, frontend conventions, UI design foundations, and initial project structure (not started)
- Owner review of the Phase 1 pull request

## Phase 2: Foundation
- Backend bootstrap (Spring Boot, Java 21), database connection, Flyway
- Frontend bootstrap (React, TypeScript, Vite)
- Authentication foundation, logging, configuration, health endpoints
- Test infrastructure; initial UI tokens

## Phase 3: HouseHub UI
- Custom component library in `packages/househub-ui`
- UI Studio for preview, tokens, and responsive and touch testing

## Phase 4: Core household features
1. Household management.
2. Family profiles.
3. Calendar (designed for sync from the start, ADR-018).
4. Google Calendar two-way sync (ADR-009, ADR-010, ADR-018).
5. Tasks and chores.
6. Rewards.
7. Shopping lists.
8. Meal planning.

## Phase 5: Advanced features
Calendar integrations other than Google (CalDAV, iCalendar; Microsoft 365 is later, ADR-014), Magic Import, photos and screensaver, weather, notifications, countdowns, announcements, device management. Email import, OCR scanning, and the local AI model are deferred until after the first version (ADR-007).

## Phase 6: Display experience
Wall display and kiosk mode, orientation-aware layouts, multi-display, offline behaviour, touchscreen interactions, screensaver, and device-specific configuration.

## Phase 7: Hardening
Security, integration, performance, offline, and backup and restore testing; installation scripts; deployment documentation.
