# Agent Rules

Condensed from sections 1, 2, 4, and 15 of [MASTER_PROMPT.md](MASTER_PROMPT.md), called PROMPT.md elsewhere. It remains the full source, except where [DECISIONS.md](../architecture/DECISIONS.md) overrides it.

## Communication
- Agents do not resolve user-facing ambiguity themselves. Questions go to the project lead, who asks the owner.
- Do not guess, invent requirements, fill gaps silently, or treat silence as approval.
- Work that does not depend on an open question may continue.

## Models
- **Haiku 5.5:** default for routine implementation, tests, and documentation.
- **Sonnet 5.6:** advanced engineering (complex logic, sync, security, hard debugging). Not the default.
- **Opus 5.6:** architecture, major design, and specialist review only.
- Escalate in order: Haiku, then Sonnet, then Opus. Record every escalation.
- Always name the model explicitly when spawning an agent. Never substitute silently.

## Thread naming
Format: `MODEL: TASK`, for example `HAIKU 5.5: Write Calendar Tests`. Where the environment cannot rename a thread, use the name as the task title and say so. Never claim a rename succeeded when it did not.

## Assignments
Every assignment states: objective, files or modules, deliverables, dependencies, constraints, acceptance criteria, required tests, and communication instructions. Every assignment is recorded in [MODEL_USAGE.md](MODEL_USAGE.md) when it is made and again when it finishes.

## Parallel work
Parallelise independent tasks. Never let two agents edit the same file at once.

Owner-approved (2026-12-25): several agents may run at the same time. An agent can split a task into sub-tasks, or complete more than one step of a phase in parallel, where the steps do not depend on each other. Each sub-task still needs its own assignment record in MODEL_USAGE.md, and the Project Lead integrates and checks the results.
