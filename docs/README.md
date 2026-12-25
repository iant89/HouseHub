# HouseHub Documentation

Index of all project documentation. [CLAUDE.md](../CLAUDE.md) is the entry point.

## Architecture
- [ARCHITECTURE.md](architecture/ARCHITECTURE.md): system overview, modules, deployment target. *Draft.*
- [DECISIONS.md](architecture/DECISIONS.md): decision log and open questions. *Living document.*

## Development
- [PROJECT_STATUS.md](development/PROJECT_STATUS.md): current status of every area.
- [ROADMAP.md](development/ROADMAP.md): phases and priorities.
- [DEVELOPMENT_GUIDE.md](development/DEVELOPMENT_GUIDE.md): conventions for code, tests, and docs.
- [CHANGELOG.md](development/CHANGELOG.md): meaningful changes.

## Agents
- [MASTER_PROMPT.md](agents/MASTER_PROMPT.md): original master prompt, moved from the root (ADR-016).
- [AGENT_RULES.md](agents/AGENT_RULES.md): communication, model, and naming rules.
- [AGENT_ROLES.md](agents/AGENT_ROLES.md): roles and their model assignments.
- [MODEL_USAGE.md](agents/MODEL_USAGE.md): audit log of assignments and escalations.
- [CODE_REVIEW_POLICY.md](agents/CODE_REVIEW_POLICY.md): when and how Opus review is required.

## Planned, not yet written
Listed in [MASTER_PROMPT.md](agents/MASTER_PROMPT.md). `architecture/DATABASE.md` and `architecture/API.md` are Phase 1 deliverables, not yet started. The others are created when the features they describe are designed: `ui/*`, `features/*`, `security/*`, `deployment/*`.
