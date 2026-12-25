# HouseHub Roadmap

Phases follow PROMPT.md section 14. Dates are not set. Each phase starts only after the owner has approved the previous phase's deliverables.

## Phase 1: Discovery and Architecture (current)
- Repository assessment (done)
- Architecture draft, module boundaries, decision log (drafted, awaiting review)
- Database design and API specification (not started; authorization parts wait on open question 2)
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
Household management, family profiles, calendar, tasks and chores, rewards, shopping lists, meal planning.

## Phase 5: Advanced features
Calendar integrations (Google timing is open question 1; Microsoft 365 is later, ADR-014), Magic Import, photos and screensaver, weather, notifications, countdowns, announcements, device management. Email import, OCR scanning, and the local AI model are deferred until after the first version (ADR-007).

## Phase 6: Display experience
Wall display and kiosk mode, orientation-aware layouts, multi-display, offline behaviour, touchscreen interactions, screensaver, and device-specific configuration.

## Phase 7: Hardening
Security, integration, performance, offline, and backup and restore testing; installation scripts; deployment documentation.
