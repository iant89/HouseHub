# CLAUDE.md

Entry point for anyone (human or agent) working on HouseHub. Read this first.

HouseHub is a free, self-hosted household management platform: a touchscreen-first family calendar and planner that runs on the owner's own Ubuntu Server. It is a modular monolith (React/TypeScript frontend, Java 21 / Spring Boot backend, PostgreSQL).

## Authoritative documents

- [docs/agents/MASTER_PROMPT.md](docs/agents/MASTER_PROMPT.md): the original master prompt. It is the source of the requirements, until the decisions in `docs/` replace them.
- [docs/README.md](docs/README.md): the documentation index.
- [docs/architecture/ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md): system architecture and module boundaries.
- [docs/architecture/DECISIONS.md](docs/architecture/DECISIONS.md): decisions made and open questions.
- [docs/architecture/DATABASE.md](docs/architecture/DATABASE.md): database schema and sync data model.
- [docs/architecture/API.md](docs/architecture/API.md): API contract.
- [docs/architecture/MODULES.md](docs/architecture/MODULES.md): module ownership and services.
- [docs/features/CALENDAR.md](docs/features/CALENDAR.md): calendar and Google sync behaviour.
- [docs/ui/UI_ARCHITECTURE.md](docs/ui/UI_ARCHITECTURE.md): UI foundations.
- [docs/development/PROJECT_STATUS.md](docs/development/PROJECT_STATUS.md): what is done, in progress, and blocked.
- [docs/development/ROADMAP.md](docs/development/ROADMAP.md): phases and priorities.
- [docs/agents/AGENT_RULES.md](docs/agents/AGENT_RULES.md): communication, model, and thread-naming rules for agents.
- [docs/development/DEVELOPMENT_GUIDE.md](docs/development/DEVELOPMENT_GUIDE.md): code, test, and documentation conventions.
- [docs/development/CHANGELOG.md](docs/development/CHANGELOG.md): meaningful changes.
- [docs/agents/AGENT_ROLES.md](docs/agents/AGENT_ROLES.md): agent roles and model assignments.
- [docs/agents/CODE_REVIEW_POLICY.md](docs/agents/CODE_REVIEW_POLICY.md): when Opus review is required.
- [docs/agents/MODEL_USAGE.md](docs/agents/MODEL_USAGE.md): audit log of every agent assignment.

## Standing rules

1. Do not guess. Missing requirements, conflicts, and decisions that change behavior go to the project owner as questions. Do not treat silence as approval.
2. Model hierarchy: Haiku 5.5 for routine work (the default), Sonnet 5.6 for advanced engineering, Opus for architecture and specialist review only. Record every assignment in `docs/agents/MODEL_USAGE.md`.
3. Only `CLAUDE.md` and `README.md` may sit in the repository root (ADR-004, ADR-016). All other Markdown goes under `docs/`. Keep the owner's decisions in `docs/architecture/DECISIONS.md`.
4. Inspect code before changing it. Do not redesign established architecture on your own.
5. Test before declaring anything complete. Do not mark a feature COMPLETE until its tests and acceptance criteria pass.
6. Keep `docs/README.md`, `PROJECT_STATUS.md`, and `MODEL_USAGE.md` current when you change something.

## Current phase

Phase 1, Discovery and Architecture. See [ROADMAP.md](docs/development/ROADMAP.md). No application features have been implemented yet.
