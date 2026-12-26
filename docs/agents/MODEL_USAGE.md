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
| Haiku 5.5 | 5 (HH-0001, HH-0004 in part, HH-0005, HH-0021) | 0 | 0 |
| Sonnet 5.6 | 7 (HH-0007, HH-0009, HH-0011, HH-0013, HH-0015, HH-0016, HH-0018) | 0 | 0 |
| Opus 5.6 | 11 (HH-0002, HH-0003, HH-0006, HH-0008, HH-0010, HH-0012, HH-0014, HH-0017, HH-0019, HH-0020) | 0 | 10 (9 complete, 1 pending HH-0019 result recorded) |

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

### Assignment: HH-0004
- Date: 2026-12-25
- Thread: HAIKU 5.5: Design HouseHub Database And API (session task title; Project Lead, main session)
- Agent Role: Project Lead / Documentation Engineer
- Model: Haiku 5.5 (session model)
- Task: Draft DATABASE.md, API.md, MODULES.md and features/CALENDAR.md; record open questions O-1 to O-29; update status and index documents
- Reason: Owner asked for Phase 1 designs. Note: MASTER_PROMPT section 2.3 assigns database architecture planning to Opus 5.6. This draft was written by the Project Lead without an Opus architect, the same exception as HH-0001. Opus review (HH-0006 and HH-0008) covers it.
- Files/Modules: `docs/architecture/DATABASE.md`, `docs/architecture/API.md`, `docs/architecture/MODULES.md`, `docs/features/CALENDAR.md`, `docs/architecture/DECISIONS.md`, `docs/development/PROJECT_STATUS.md`, `docs/development/ROADMAP.md`, `docs/development/CHANGELOG.md`, `docs/README.md`, `CLAUDE.md`
- Status: COMPLETED (drafts; under review)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Drafts written. Sync sections revised after HH-0006 (see HH-0007).
- Review Status: HH-0006 CHANGES REQUIRED; HH-0008 pending

### Assignment: HH-0005
- Date: 2026-12-25
- Thread: HAIKU 5.5: Write UI Foundations And Structure (subagent; run in parallel with HH-0004)
- Agent Role: Documentation Engineer
- Model: Haiku 5.5 (subagent, model set to haiku)
- Task: Write `docs/ui/UI_ARCHITECTURE.md` and `docs/development/PROJECT_STRUCTURE.md`
- Reason: Routine documentation (AGENT_ROLES.md)
- Files/Modules: `docs/ui/UI_ARCHITECTURE.md`, `docs/development/PROJECT_STRUCTURE.md`
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Both files written. Links checked. Open questions O-13 to O-18 recorded.
- Review Status: Pending owner review; included in the design PR

### Assignment: HH-0006
- Date: 2026-12-25
- Thread: OPUS 5.6: Review Database And Sync Design
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: Independent review of DATABASE.md, CALENDAR.md, API.md (sections 1-6), MODULES.md and the ADR list, for data integrity, sync correctness, PostgreSQL correctness, and security
- Reason: CODE_REVIEW_POLICY.md requires Opus review of schema and sync design
- Files/Modules: as HH-0004, read only
- Status: COMPLETED (review-only)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (7 critical, 22 major, minor items). Reviewer ran the DDL on a scratch PostgreSQL 16 with a stub for uuidv7(), and checked Google API behaviour against Google's documentation.
- Review Status: Findings applied through HH-0007. Second review HH-0008 pending.

### Assignment: HH-0007
- Date: 2026-12-25
- Thread: SONNET 5.6: Fix Database And Sync Design
- Agent Role: Technical Reviewer / Integration (sync logic)
- Model: Sonnet 5.6 (subagent, model set to sonnet)
- Task: Apply HH-0006 required changes to DATABASE.md and CALENDAR.md only
- Reason: CODE_REVIEW_POLICY.md and AGENT_ROLES.md give sync logic to Sonnet, not Haiku
- Files/Modules: `docs/architecture/DATABASE.md`, `docs/features/CALENDAR.md`
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: All critical and major findings addressed. New open questions O-19 to O-25 proposed. Verified on a scratch PostgreSQL 16 only (not 18+). API.md and MODULES.md follow-ups applied by the Project Lead.
- Review Status: Pending HH-0008

### Assignment: HH-0008
- Date: 2026-12-25
- Thread: OPUS 5.6: Recheck Database And Sync Design
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6
- Task: Recheck of the revised sync and schema sections after HH-0007
- Reason: HH-0006 required a second Opus review of the sync sections before the design is accepted
- Files/Modules: as HH-0004, read only
- Status: COMPLETED (review-only; no code changes by the reviewer)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (1 critical: equality shortcut ignored local deletion; 7 major: move, occurrence restore, series deletion, delta paging, purge floor, re-import). Findings in HH-0009.
- Review Status: Findings applied through HH-0009. Targeted recheck HH-0010 pending.

### Assignment: HH-0009
- Date: 2026-12-25
- Thread: SONNET 5.6: Fix Sync Edge Cases From Recheck
- Agent Role: Technical Reviewer / Integration (sync logic)
- Model: Sonnet 5.6 (subagent, model set to sonnet)
- Task: Apply HH-0008 findings N1, J1 to J7 and minor items to DATABASE.md, CALENDAR.md, API.md (limited edits) and DECISIONS.md (O-12 line)
- Reason: Sync logic is Sonnet's per AGENT_ROLES.md
- Files/Modules: as above
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: All listed findings addressed; new open questions O-30 and O-31 added. Composite foreign key tested on scratch PostgreSQL 16 only.
- Review Status: Pending HH-0010

### Assignment: HH-0010
- Date: 2026-12-25
- Thread: OPUS 5.6: Targeted Recheck Of Sync Edge Cases
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: Targeted recheck of DATABASE 4.2-4.6, CALENDAR 3.3, 3.5, 3.6 and API 3.3 after HH-0009
- Reason: HH-0008 required a short recheck before sync sections go to implementation planning
- Files/Modules: as HH-0004, read only
- Status: COMPLETED (review-only)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (1 critical: restore after deletion, C1; 3 major: local change during move, exceptions of a moved series, hard deletes outside the purge job).
- Review Status: Findings applied through HH-0011. A final Opus recheck of those fixes is required before Phase 4 starts (not yet run).

### Assignment: HH-0011
- Date: 2026-12-25
- Thread: SONNET 5.6: Fix Restore And Move Findings
- Agent Role: Technical Reviewer / Integration (sync logic)
- Model: Sonnet 5.6 (subagent, model set to sonnet)
- Task: Apply HH-0010 findings C1, M1, M2, M3 and minor items to DATABASE.md and CALENDAR.md
- Reason: Sync logic is Sonnet's per AGENT_ROLES.md
- Files/Modules: `docs/architecture/DATABASE.md`, `docs/features/CALENDAR.md`
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Fixes written with a test list; the tests are not yet executed (documentation only). DDL unchanged; loads on PostgreSQL 16 with a stub. One known edge recorded for the next review: a create request that times out, then a local delete, then a late create on Google can bring the deleted event back under the restore rule. Also: API.md section 5 still needs 409 MOVE_PENDING_DELETE (applied by the Project Lead).
- Review Status: Final Opus recheck pending (required before Phase 4)

### Assignment: HH-0012
- Date: 2026-12-25
- Thread: OPUS 5.6: Final Review Of Sync Rules (PR 2)
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: Final review of DATABASE.md, CALENDAR.md, API.md sync parts and the permission matrix, after HH-0011
- Reason: CODE_REVIEW_POLICY.md requires Opus review of sync and schema design; coordinator asked for it before Phase 4 planning
- Files/Modules: as HH-0004, read only
- Status: COMPLETED (review-only)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (1 critical: recreating a series destroys exceptions, C1; 3 major: late create after delete or move, move in Google swallowing a local edit, restore on unconfirmed data; 2 major on permissions: child and display rights not enforceable, PRIVATE not redacted on reads).
- Review Status: Findings applied through HH-0013 (sync: DATABASE and CALENDAR; permissions: API). Opus recheck of the HH-0013 edits required before Phase 4 code. Not yet run.

### Assignment: HH-0013
- Date: 2026-12-25
- Thread: SONNET 5.6: Fix Final Review Sync Findings
- Agent Role: Technical Reviewer / Integration (sync logic)
- Model: Sonnet 5.6 (subagent, model set to sonnet)
- Task: Apply HH-0012 findings C1, M1, M2, M3 and minor items to DATABASE.md and CALENDAR.md
- Reason: Sync logic is Sonnet's per AGENT_ROLES.md
- Files/Modules: `docs/architecture/DATABASE.md`, `docs/features/CALENDAR.md`
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Fixes written with named tests (not executed; documentation only). DDL loads on PostgreSQL 16 with a stub. New table sync_abandoned_creates and column sync_calendar_links.stop_requested_at. Google behaviour assumptions listed for the Phase 4 spike. API.md permission matrix and redaction rewritten by the Project Lead (section 6 and 3.7).
- Review Status: Opus recheck of these edits required before Phase 4 code

### Assignment: HH-0014
- Date: 2026-12-25
- Thread: OPUS 5.6: Final Check Of Sync Edits And Simpler Option
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: Check the HH-0013 edits (DATABASE 4.2-4.7, CALENDAR 3.3, 3.5, 3.6, API 3.3, 3.4, 3.7, 5, 6); assess simpler first-version rule sets
- Reason: HH-0012 required the check; coordinator asked for it before Phase 4 planning
- Files/Modules: as HH-0004, read only
- Status: COMPLETED (review-only)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: FAIL. Three must-fix items: abandoned ids dropped too early (CALENDAR 3.3 vs DATABASE 4.3); removed occurrences queued as UPSERT in disable and moves (CALENDAR 3.6); redaction applied to reads but not writes (API 3.3, 3.7). Minor: old id of recreated single events not recorded; silent delete of restored old series; permission matrix gaps for members and calendar management; O-23 wording. Simpler options reported to the owner: series one-way (Option 1), delete plus create for moves (Option 2), master-only sync (Option 3, not advised).
- Review Status: Fixes not applied in this round (coordinator asked to list unresolved items instead of another round). Opus recheck required after fixes.

### Assignment: HH-0015
- Date: 2026-12-25
- Thread: SONNET 5.6: Fix Abandoned Ids And Removed Occurrence Pushes
- Agent Role: Technical Reviewer / Integration (sync logic)
- Model: Sonnet 5.6 (subagent, model set to sonnet)
- Task: Apply HH-0014 must-fix items 1 and 2, and minor item 4 (recreated single events and conflict record), to DATABASE.md and CALENDAR.md
- Reason: Sync logic is Sonnet's per AGENT_ROLES.md
- Files/Modules: `docs/architecture/DATABASE.md`, `docs/features/CALENDAR.md`
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Fixes written; added sync_abandoned_creates.event_id. Not independently reviewed. Not recorded in the test plan yet.
- Review Status: Pending the Opus check after the sync option decision

### Assignment: HH-0016
- Date: 2026-12-25
- Thread: SONNET 5.6: Rewrite Sync To Simplified Model
- Agent Role: Technical Reviewer / Integration (sync logic)
- Model: Sonnet 5.6 (subagent, model set to sonnet)
- Task: Rewrite DATABASE.md section 4 and calendar sync in CALENDAR.md for one house calendar, one-way series, details_hidden, no moves
- Reason: Owner chose the simplified model (2026-12-25); sync logic is Sonnet's per AGENT_ROLES.md
- Files/Modules: `docs/architecture/DATABASE.md` (3.5, 3.6, 4), `docs/features/CALENDAR.md` (2, 3, 5)
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Rewritten; DDL loads on PostgreSQL 16 with a stub. Not independently reviewed at time of writing. Project Lead made consistency edits to API.md and DECISIONS.md.
- Review Status: Opus check HH-0017 pending

### Assignment: HH-0017
- Date: 2026-12-25
- Thread: OPUS 5.6: Check Simplified Sync Design
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: Review of the simplified sync rules and permission matrix after HH-0016
- Reason: CODE_REVIEW_POLICY.md requires Opus review of sync and schema design; coordinator asked for one final check
- Files/Modules: as HH-0016 plus API.md 3.3, 3.4, 3.7, 5, 6; read only
- Status: COMPLETED (review-only)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (2 critical: a child can delete events from a display with no PIN; Google edits to unlinked occurrences of HouseHub series are lost without a record. 7 major: outbox generation, etag shortcut for restores, adopted creates, origin changes, hidden-detail leaks, Busy form cannot carry deletions, 10-minute rule not specified). Leftover references to moves and enable/disable remain in several documents.
- Review Status: Fixes not applied in this round (coordinator asked to list unresolved items instead of another round). Owner answers needed: O-39, O-41, O-43, and whether moves between calendars stay.

### Assignment: HH-0018
- Date: 2026-12-25
- Thread: SONNET 5.6: Fix Simplified Sync Review Findings
- Agent Role: Technical Reviewer / Integration (sync logic)
- Model: Sonnet 5.6 (subagent, model set to sonnet)
- Task: Apply HH-0017 items (C2, M1 to M7, minor items, leftovers) to DATABASE.md and CALENDAR.md
- Reason: Sync logic is Sonnet's per AGENT_ROLES.md
- Files/Modules: `docs/architecture/DATABASE.md`, `docs/features/CALENDAR.md`
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Fixes written (generation on outbox, conflict on unlinked-occurrence edits, origin rules, Busy allow list, session device fields). Project Lead applied matrix, session, decision and module edits in API.md, DECISIONS.md and MODULES.md.
- Review Status: Opus check HH-0019

### Assignment: HH-0019
- Date: 2026-12-25
- Thread: OPUS 5.6: Final Check Of Simplified Sync Fixes
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: One check of the fixes from HH-0017 and HH-0018 (sync rules, matrix, session and Busy form). Coordinator asked for no further rounds after this.
- Reason: CODE_REVIEW_POLICY.md requires Opus review of sync and schema design
- Files/Modules: as HH-0016 plus API.md and DECISIONS.md; read only
- Status: COMPLETED (review-only)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (1 critical: API 6 no-PIN note contradicted the matrix, fixed by the Project Lead; 4 major: occurrences of a deleted or non-repeating master, explicit null recurrence on non-repeating events, seriesMasterId missing from the Busy form, Google split of a hidden series without a fallback). Coordinator asked for no further rounds; these remain open.
- Review Status: Remaining items listed for the owner and the Phase 4 spike. No further review round.

### Assignment: HH-0020
- Date: 2026-12-25
- Thread: OPUS 5.6: Review Structure And UI Foundations
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: One review of UI_ARCHITECTURE.md and PROJECT_STRUCTURE.md
- Reason: Coordinator asked for an Opus review of the two documents before Phase 2
- Files/Modules: `docs/ui/UI_ARCHITECTURE.md`, `docs/development/PROJECT_STRUCTURE.md`; read only
- Status: COMPLETED (review-only)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (1 critical: no-PIN wording; 10 major: gating states, unlock rules, restricted events, breakpoints, colour storage, public packages, stale versions, API client location, Flyway location, end-to-end timing). Fixes applied in HH-0021.
- Review Status: Fixes applied; no further review requested

### Assignment: HH-0021
- Date: 2026-12-25
- Thread: HAIKU 5.5: Apply Structure And UI Review Fixes
- Agent Role: Documentation Engineer
- Model: Haiku 5.5 (subagent, model set to haiku)
- Task: Apply HH-0020 findings to UI_ARCHITECTURE.md and PROJECT_STRUCTURE.md
- Reason: Routine documentation
- Files/Modules: `docs/ui/UI_ARCHITECTURE.md`, `docs/development/PROJECT_STRUCTURE.md`
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Fixes applied. Project Lead aligned the display PIN wording with API.md, changed API.md member rows to adult session only, and recorded O-2 check results, O-44 (HTTPS) and O-45 (colour storage) in DECISIONS.md.
- Review Status: Not reviewed again (no further round requested)

### Assignment: HH-0022
- Date: 2026-12-25
- Thread: HAIKU 5.5: Build Backend Bootstrap (Phase 2)
- Agent Role: Project Lead with implementation (no subagent spawned)
- Model: Haiku 5.5 (self-reported; this session's model)
- Task: Phase 2 backend bootstrap: Spring Boot 4.2.1, Flyway baseline, health endpoint, ArchUnit check, tests, local run
- Reason: Routine implementation. Auth and sync are not in this PR and need Sonnet or Opus review when built
- Files/Modules: `backend/househub-server/`, `database/migrations/V1__baseline.sql`, `.gitignore`, `storage/.gitkeep`, docs (DECISIONS ADR-020, PROJECT_STATUS, CHANGELOG)
- Status: COMPLETED (tests pass; PostgreSQL 19 check pending)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: 3 unit and architecture tests pass; jar run against PostgreSQL 16.16 shows Flyway migrating and health returning UP. Opus review NOT yet requested: the auth and sync PRs require it under CODE_REVIEW_POLICY.md, and this bootstrap has no schema or security logic.
- Review Status: Not reviewed

### Assignment: HH-0023
- Date: 2026-12-25
- Thread: HAIKU 5.5: Build Frontend Bootstrap (Phase 2)
- Agent Role: Project Lead with implementation (no subagent spawned)
- Model: Haiku 5.5 (self-reported; this session's model)
- Task: Frontend bootstrap in `applications/househub-web` with a health page and initial UI tokens
- Reason: Routine implementation
- Files/Modules: `applications/househub-web/`, `.gitignore`, docs (DECISIONS ADR-020, PROJECT_STATUS, CHANGELOG)
- Status: COMPLETED (typecheck, 5 unit tests, production build pass on Node 22; Node 26 check pending)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Stacked on PR #3. Not Opus-reviewed: no auth or sync logic.
- Review Status: Not reviewed
### Assignment: HH-0024
- Date: 2026-12-25
- Thread: HAIKU 5.5: Build Sign-in Foundation (Phase 2)
- Agent Role: Project Lead with implementation (no subagent spawned for the build)
- Model: Haiku 5.5 (self-reported; this session's model)
- Task: Accounts, sessions, login, logout, me, lockout (V2 migration, auth module)
- Reason: Routine implementation of a design in DATABASE.md 3.1 and 3.2 and API.md section 2. Touches authentication, so Opus review is required under CODE_REVIEW_POLICY.md.
- Files/Modules: `backend/househub-server/src/main/java/io/househub/auth/`, `database/migrations/V2__household_and_auth.sql`, tests, docs (ADR-021)
- Status: COMPLETED for the build (13 unit tests pass; the database flow test runs in CI on PostgreSQL 19)
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Opus review (HH-0025): CHANGES REQUIRED (1 critical, 6 major). All fixed in the second commit.
- Review Status: Recheck (HH-0026): APPROVED WITH RECOMMENDATIONS. Minor items open: CHILD kind change not covered by the trigger, validation error field names, malformed JSON log, missing tests for races and cookie.

### Assignment: HH-0025
- Date: 2026-12-25
- Thread: OPUS 5.6: Review Sign-in Foundation
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: Mandatory review of the sign-in foundation (auth, schema, sessions)
- Reason: CODE_REVIEW_POLICY.md: authentication and schema changes
- Files/Modules: `backend/househub-server/src/main/java/io/househub/auth/`, `database/migrations/V2__household_and_auth.sql`; read only
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: CHANGES REQUIRED (1 critical: duplicate config key stops startup; 6 major: login and logout races, rejected-value logging, anonymous /me and error format, adult-only rule, sliding cookie).
- Review Status: Fixes applied

### Assignment: HH-0026
- Date: 2026-12-25
- Thread: OPUS 5.6: Recheck Sign-in Fixes
- Agent Role: Opus Code Reviewer
- Model: Opus 5.6 (subagent, model set to opus)
- Task: Recheck of the HH-0025 fixes
- Reason: Required after CHANGES REQUIRED
- Files/Modules: same as HH-0025; read only
- Status: COMPLETED
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: APPROVED WITH RECOMMENDATIONS. All seven items fixed; no new critical or major findings.
- Review Status: Closed. Minor items listed in ADR-021 and the PR.

### Assignment: HH-0027
- Date: 2026-12-25
- Thread: HAIKU 5.5: Add CSRF Protection (Phase 2)
- Agent Role: Project Lead with implementation
- Model: Haiku 5.5 (self-reported)
- Task: Double-submit CSRF filter and token endpoint (API.md section 2)
- Reason: Routine implementation of a specified control. Security-sensitive, so Opus review is required before merge.
- Files/Modules: `backend/househub-server/src/main/java/io/househub/auth/api/`, auth tests
- Status: IMPLEMENTED; Opus review pending
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Pending
- Review Status: Pending

### Assignment: HH-0028
- Date: 2026-12-25
- Thread: HAIKU 5.5: Build First-Admin Setup (Phase 2)
- Agent Role: Project Lead with implementation
- Model: Haiku 5.5 (self-reported)
- Task: One-time setup code and first-admin endpoint (ADR-022)
- Reason: Routine implementation. Creates the first account, so Opus review is required before merge.
- Files/Modules: `backend/househub-server/src/main/java/io/househub/auth/setup/`, tests
- Status: IMPLEMENTED; unit tests pass; Opus review pending
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Pending
- Review Status: Pending

### Assignment: HH-0029
- Date: 2026-12-25
- Thread: HAIKU 5.5: Add Rate Limiting (Phase 2)
- Agent Role: Project Lead with implementation
- Model: Haiku 5.5 (self-reported)
- Task: Per-address fixed-window limiter for sign-in and setup; forwarded headers ignored (ADR-023)
- Reason: Routine implementation. Security-sensitive, so Opus review is required before merge.
- Files/Modules: `backend/househub-server/src/main/java/io/househub/core/ratelimit/`, auth controllers and handlers, `application.yml`
- Status: IMPLEMENTED; unit tests pass; Opus review pending
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Pending
- Review Status: Pending

### Assignment: HH-0030
- Date: 2026-12-25
- Thread: HAIKU 5.5: Add Children's Profiles (Phase 2)
- Agent Role: Project Lead with implementation
- Model: Haiku 5.5 (self-reported)
- Task: GET and POST /api/v1/members (children only), with the CallerResolver interface in core
- Reason: Routine implementation. Adds a caller-resolution boundary, so Opus review is advised.
- Files/Modules: `core/security/`, `auth/api/SessionCallerResolver.java`, `household/`
- Status: IMPLEMENTED for this slice; PATCH, avatars, adults and the PIN gate are not included
- Escalated: No
- Previous Model: None
- Escalation Reason: None
- Outcome: Unit tests pass; Opus review pending
- Review Status: Pending

## Escalation History

No escalations recorded.

## Opus Review History

- **HH-0002** (2026-12-25): Phase 1 documentation. Outcome: CHANGES REQUIRED (1 critical, 6 major). The reviewer's findings were applied to PR #1.
- **HH-0003** (2026-12-25): Recheck after owner decisions. Outcome: CHANGES REQUIRED (0 critical, 3 major, 7 minor). Fixes applied to PR #1 (dependency rules, status consistency, overrides, sync scope question).

- **HH-0031** (2026-12-25): Wall display pairing build (V3 devices migration, DeviceService, DevicesController, flow test, ADR-025). Model: Haiku 5.5 (routine implementation). Opus review HH-0032 (CHANGES REQUIRED: list needed an admin check; fixed with a 403 test, cleanup after each test, Locale.ROOT, control characters rejected in the device name, and a separate rate-limit bucket).
- **HH-0033** (2026-12-25): Opus recheck of PR 12 (CHANGES REQUIRED: the admin check missed disabled accounts and read other modules' tables). Fixed by routing the check through AuthService.isActiveAdmin with a disabled-account test. Model: Opus (specialist review, CODE_REVIEW_POLICY.md).
- **HH-0034** (2026-12-25): Opus second recheck of PR 12 found that the insertion had detached @Transactional from currentAccount, which breaks every signed-in request. Restored in 21716cb. Model: Opus (specialist review).
- **HH-0035** (2026-12-25): Display PIN build (V4 migration, PinService, PinController, unlock endpoint, PinFlowTest, ADR-026). Model: Haiku 5.5 (routine implementation). Opus review pending.
- **HH-0036** (2026-12-25): Opus review of PR 13 (CHANGES REQUIRED: lockout counters rolled back with the refusal, CI red on missing CSRF in PIN tests, edit gate too permissive, expired unlocks not purged). Fixed in the next commit. Model: Opus (specialist review).
- **HH-0037** (2026-12-25): Opus recheck of PR 13 at 2211ef4. Outcome: APPROVED WITH RECOMMENDATIONS (tests for task gate, counter reset and expiry still to add before any endpoint uses the gates; API.md section 6 vs 3.2 wording for displays is an owner question). Model: Opus (specialist review).
- **HH-0038** (2026-12-25): PIN made adult-settable per the coordinator's reading of Ian's permissions message; wrong current passwords count towards the account lock; tests added for the task gate, counter reset, ended-unlock purge and the password lock. Model: Haiku 5.5 (routine change). Opus check pending.

## Model Policy Exceptions

- **HH-0001:** The Phase 1 architecture draft was written by the Project Lead, reported as Haiku 5.5 (unverified; the thread was also reported as claude-opus-5-6 at start), instead of the Opus 5.6 Project Architect that PROMPT.md section 3 assigns to architecture. No architect was spawned for the draft. HH-0002 reviewed the draft afterwards.
- **HH-0039** (2026-12-26): Display modes: tasks need a parent unlock (also with no PIN, so refused), and a DELETE endpoint ends the unlock early. Tests added. Model: Haiku 5.5 (routine change). Opus check pending.
- **HH-0040** (2026-12-26): Per-parent PINs (V4 reshaped to parent_pins, lockout per parent, unlock records the parent), PIN endpoints moved to /me/display-pin, end-unlock endpoint, PinFlowTest rewritten. Owner answer: each parent has their own PIN. Model: Haiku 5.5 (routine change). Opus check pending.
- **HH-0041** (2026-12-26): Opus review of per-parent PINs (CHANGES REQUIRED: inactive or disabled parents could unlock; API.md still had the old endpoints; a missing index on pin_unlocks.account_id). Fixed: active and enabled check, docs and MODULES.md, the index, a test that removing a PIN ends its unlock and an inactive parent is refused. Model: Opus (specialist review). Recheck pending.
- **HH-0042** (2026-12-26): Open unlocks end when their parent is disabled, inactive or removed (gate check and row delete), with a test. Model: Haiku 5.5 (routine change). Opus check pending.
- **HH-0043** (2026-12-26): Opus check of HH-0042: CHANGES REQUIRED (the delete ran inside read-only transactions and failed at runtime). Fixed by making the two gate methods read-write transactional. Model: Opus (specialist review).
- **HH-0044** (2026-12-26): Chooser member list for a display (GET /devices/me/members, HouseholdService.membersOf), with a test. Model: Haiku 5.5 (routine change). Opus check pending.
- **HH-0044 check** (2026-12-26): Opus review of GET /devices/me/members and the unlock gate at 7825ea5: APPROVED, no blocking findings. Low items to add: 401 and household-scope tests for the members endpoint, deactivation tests covering enabled=false and account removal, and deleting unlocks at deactivation time. Model: Opus (specialist review).
- **HH-0045** (2026-12-26): Phase 2 screens layout fixes (grouped and centred family list, PIN pad back button) and a test fix for Node 26's localStorage. Screenshots regenerated. Model: Haiku 5.5 (routine change).
