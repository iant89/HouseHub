# HouseHub Documentation

Index of all project documentation. [CLAUDE.md](../CLAUDE.md) is the entry point.

## Architecture
- [ARCHITECTURE.md](architecture/ARCHITECTURE.md): system overview, modules, deployment target. *Draft.*
- [DATABASE.md](architecture/DATABASE.md): PostgreSQL schema, including sync-ready calendar model. *Draft.*
- [API.md](architecture/API.md): REST and WebSocket contract, errors, provisional authorisation. *Draft.*
- [MODULES.md](architecture/MODULES.md): module ownership, services, events, dependency rules. *Draft.*
- [features/CALENDAR.md](features/CALENDAR.md): calendar behaviour and two-way Google sync algorithm. *Draft.*
- [features/PHOTOS_AND_SCREENSAVER.md](features/PHOTOS_AND_SCREENSAVER.md): photo albums, uploads and the wall display screensaver. *Draft, open questions P-1 to P-18.*
- [DECISIONS.md](architecture/DECISIONS.md): decision log and open questions. *Living document.*

## Development
- [PROJECT_STATUS.md](development/PROJECT_STATUS.md): current status of every area.
- [ROADMAP.md](development/ROADMAP.md): phases and priorities.
- [DEVELOPMENT_GUIDE.md](development/DEVELOPMENT_GUIDE.md): conventions for code, tests, and docs.
- [PROJECT_STRUCTURE.md](development/PROJECT_STRUCTURE.md): repository layout, naming, and tooling by phase. *Draft.*
- [CHANGELOG.md](development/CHANGELOG.md): meaningful changes.

## User interface
- [ui/UI_ARCHITECTURE.md](ui/UI_ARCHITECTURE.md): design tokens, touch and accessibility baseline, responsive layout, offline and PIN UI. *Draft.*

## Agents
- [MASTER_PROMPT.md](agents/MASTER_PROMPT.md): original master prompt, moved from the root (ADR-016).
- [AGENT_RULES.md](agents/AGENT_RULES.md): communication, model, and naming rules.
- [AGENT_ROLES.md](agents/AGENT_ROLES.md): roles and their model assignments.
- [MODEL_USAGE.md](agents/MODEL_USAGE.md): audit log of assignments and escalations.
- [CODE_REVIEW_POLICY.md](agents/CODE_REVIEW_POLICY.md): when and how Opus review is required.

## Planned, not yet written
Listed in [MASTER_PROMPT.md](agents/MASTER_PROMPT.md). `ui/DESIGN_SYSTEM.md`, `ui/COMPONENTS.md` and `ui/UI_STUDIO.md` come in Phase 3. `features/*` (other than CALENDAR.md), `security/*` and `deployment/*` are created when the features they describe are designed.
