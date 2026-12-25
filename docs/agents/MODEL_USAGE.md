# HouseHub Model Usage Registry

Authoritative audit log of agent assignments. Only actual assignments and outcomes are recorded. Token and cost figures are not recorded because the environment does not expose them.

Status values: PLANNED, STARTED, COMPLETED, FAILED, CANCELLED.

## Model Assignment Policy

| Model | Primary Purpose |
|-------|-----------------|
| Haiku 5.5 | Default implementation |
| Sonnet 5.6 | Advanced engineering |
| Opus 5.6 | Complex planning, design, specialist review |

## Usage Summary

| Model | Assignments | Escalations | Reviews |
|-------|-------------|-------------|---------|
| Haiku 5.5 | 1 (HH-0001, model unverified) | 0 | 0 |
| Sonnet 5.6 | 0 | 0 | 0 |
| Opus 5.6 | 3 | 0 | 2 |

## Assignment History

### Assignment: HH-0001
- Date: 2026-12-25
- Thread: HAIKU 5.5: Phase 1 Kickoff Documentation (session task title; no subagent)
- Agent Role: Project Lead (main session)
- Model: Reported as Haiku 5.5; unverified (the thread was reported as claude-opus-5-6 at start). No subagent was spawned.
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
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6
- Task: Independent review of the Phase 1 documentation against PROMPT.md
- Reason: Architecture review is an Opus responsibility in PROMPT.md; requested by the coordinator
- Files/Modules: `CLAUDE.md`, `docs/**`
- Status: COMPLETED (review-only; no code changes by the reviewer)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (1 critical, 6 major, minor items). Fixes applied by the Project Lead on the same PR.
- Review Status: Findings returned to the Project Lead

### Assignment: HH-0003
- Date: 2026-12-25
- Thread: OPUS 5.6: Recheck Architecture After Owner Decisions
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6
- Task: Recheck of the Phase 1 documentation after owner decisions ADR-008 to ADR-016 and the move of the master prompt into docs
- Reason: HH-0002 returned CHANGES REQUIRED; the coordinator asked for a recheck before owner approval
- Files/Modules: `CLAUDE.md`, `docs/**`
- Status: COMPLETED (review-only; no code changes by the reviewer)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (0 critical, 3 major, 7 minor). Fixes applied by the Project Lead on the same PR.
- Review Status: Findings returned to the Project Lead. Major findings: status-document contradictions, ARCHITECTURE.md out of date with ADR-008/010, unworkable dependency rules.

## Escalation History

No escalations recorded.

## Opus Review History

- **HH-0002** (2026-12-25): Phase 1 documentation. Outcome: CHANGES REQUIRED (1 critical, 6 major). The reviewer's findings were applied to PR #1.
- **HH-0003** (2026-12-25): Recheck after owner decisions. Outcome: CHANGES REQUIRED (0 critical, 3 major, 7 minor). Fixes applied to PR #1 (dependency rules, status consistency, overrides, sync scope question).

## Model Policy Exceptions

- **HH-0001:** The Phase 1 architecture draft was written by the Project Lead, reported as Haiku 5.5 (unverified; the thread was also reported as claude-opus-5-6 at start), instead of the Opus 5.6 Project Architect that PROMPT.md section 3 assigns to architecture. No architect was spawned for the draft. HH-0002 reviewed the draft afterwards.
