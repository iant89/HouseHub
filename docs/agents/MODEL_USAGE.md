# HouseHub Model Usage Registry

Authoritative audit log of agent assignments. Only actual assignments and outcomes are recorded. Token and cost figures are not recorded because the environment does not expose them.

Status values: PLANNED, STARTED, COMPLETED, FAILED, CANCELLED.

## Model Assignment Policy

| Model | Primary Purpose |
|-------|-----------------|
| Haiku 5.5 | Default implementation |
| Sonnet | Advanced engineering |
| Opus 5.6 | Complex planning, design, specialist review |

## Usage Summary

| Model | Assignments | Escalations | Reviews |
|-------|-------------|-------------|---------|
| Haiku 5.5 | 1 | 0 | 0 |
| Sonnet | 0 | 0 | 0 |
| Opus 5.6 | 1 (planned) | 0 | 0 |

## Assignment History

### Assignment: HH-0001
- Date: 2026-12-25
- Thread: HAIKU 5.5: Phase 1 Kickoff Documentation (session task title; no subagent)
- Agent Role: Project Lead (main session)
- Model: Haiku 5.5 (the session's own model; no subagent was spawned)
- Task: Repository inspection, Phase 1 documentation draft, owner questions
- Reason: Routine documentation and coordination
- Files/Modules: `CLAUDE.md`, `docs/**`
- Status: COMPLETED (documentation drafted; awaiting owner review)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Phase 1 documents drafted; open questions recorded in DECISIONS.md
- Review Status: Pending owner review

### Assignment: HH-0002
- Date: 2026-12-25
- Thread: OPUS 5.6: Review Architecture Draft
- Agent Role: Project Architect / Opus Code Reviewer
- Model: Opus 5.6
- Task: Independent architecture review of `docs/architecture/ARCHITECTURE.md` and `DECISIONS.md`
- Reason: Architecture is a PROMPT.md Opus responsibility
- Files/Modules: `docs/architecture/*`
- Status: PLANNED (not started)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Pending
- Review Status: Pending

## Escalation History

No escalations recorded.

## Opus Review History

No Opus reviews recorded.

## Model Policy Exceptions

- **HH-0001:** The Phase 1 architecture draft was written by the Project Lead on Haiku 5.5 instead of the Opus 5.6 Project Architect that PROMPT.md section 3 assigns to architecture. Reason: the owner asked for the Phase 1 document draft as a pull request to review. HH-0002 is the planned Opus review to close this gap.
