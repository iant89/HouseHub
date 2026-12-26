# HouseHub Decisions

Decision log. Each entry records the decision, its source, and alternatives considered. Changes to a decided item require the owner's approval first.

## Decided

### ADR-001: Modular monolith
- **Date:** 2026-12-25
- **Decision:** One Spring Boot backend and one PostgreSQL database, split into modules by business capability. No microservices.
- **Source:** PROMPT.md section 8.
- **Alternatives:** Microservices (rejected: operational weight for a single-household self-hosted app).

### ADR-002: Java 21
- **Date:** 2026-12-25
- **Decision:** Java 21 is the minimum and the target. The owner accepted it.
- **Source:** Owner, in project thread.

### ADR-003: Ubuntu Server host
- **Date:** 2026-12-25
- **Decision:** The target host is Ubuntu Server.
- **Source:** Owner, in project thread.
- **Note:** Deployment is Docker only (ADR-011).

### ADR-004: README.md stays in the repository root
- **Date:** 2026-12-25
- **Decision:** The owner asked that `README.md` stay in the root. This is an exception to PROMPT.md section 13, which allows only `CLAUDE.md` as Markdown in the root. The root therefore holds `CLAUDE.md` and `README.md`.
- **Source:** Owner, in project thread.

### ADR-005: Project name HouseHub
- **Date:** 2026-12-25
- **Decision:** The product is named HouseHub, matching the repository. PROMPT.md's "HomeHub" is treated as the same product.
- **Source:** Owner, in project thread (answer "yes" to the naming question).

### ADR-006: Calendar integration direction (partial)
- **Date:** 2026-12-25
- **Decision:** The owner wants a custom HouseHub calendar that can incorporate into Google Calendar.
- **Source:** Owner, in project thread.
- **Still open:** none. Google sync timing is set by ADR-018. Microsoft 365 is later (ADR-014).

### ADR-007: Later, not first version
- **Date:** 2026-12-25
- **Decision:** Email import, OCR-based document scanning, and the local AI model are deferred until after the first version.
- **Source:** Owner, in project thread.

### ADR-008: Account and role model
- **Date:** 2026-12-25
- **Decision:** Adults have logins. Children have profiles without passwords. The wall display is open, with an optional 4-digit parent PIN that locks changes to events and tasks. Reward redemptions need a parent's approval. Based on the Skylight model, as proposed by the coordinator.
- **Source:** Owner, in project thread ("Sounds good to me", replying to the proposal).
- **Still open:** the exact role list and permissions beyond this, and whether the PIN covers adding, editing, or both.

### ADR-009: Two-way Google Calendar sync
- **Date:** 2026-12-25
- **Decision:** HouseHub syncs with Google Calendar in both directions.
- **Source:** Owner, in project thread (same reply as ADR-008).
- **Still open:** none. Google sync is in the first version, directly after the core calendar (ADR-018).

### ADR-010: Sync conflicts: HouseHub wins
- **Date:** 2026-12-25
- **Decision:** When HouseHub and Google Calendar disagree on an event that changed on both sides since the last sync, HouseHub's copy wins. Otherwise, changes and deletions on either side carry across to the other.
- **Source:** Owner, in project thread ("yes", replying to the proposal).

### ADR-017: Wall display PIN scope
- **Date:** 2026-12-25
- **Decision:** The optional 4-digit parent PIN covers adding and editing events and tasks. Kids can check off chores without it.
- **Source:** Owner, in project thread ("that is ok").
- **Still open:** the other permissions beyond ADR-008 (O-1).

### ADR-018: Google sync is in the first version, early
- **Date:** 2026-12-25
- **Decision:** Two-way Google Calendar sync is part of the first version. It is built directly after the core calendar, not after the other features. The calendar data model is designed for sync from the start.
- **Source:** Owner, in project thread ("I would like to add Google sync asap").

### ADR-019: Platform version policy
- **Date:** 2026-12-25
- **Decision:** Node uses its current long-term support release, Ubuntu Server its current long-term support release, and PostgreSQL its latest stable release. The Project Lead confirms the exact version numbers with the owner before any code is written.
- **Source:** Owner, in project thread ("yes").

### ADR-011: Docker only
- **Date:** 2026-12-25
- **Decision:** Docker is the only supported deployment. There is no separate non-Docker install. This overrides PROMPT.md section 8, which requires installation without Docker, and replaces the systemd entries in sections 8 and 12.
- **Source:** Owner, in project thread.

### ADR-012: Model versions
- **Date:** 2026-12-25
- **Decision:** Haiku 5.5, Sonnet 5.6, and Opus 5.6. If one of these is unavailable, use the other version of the same tier and record the change in MODEL_USAGE.md. Report the substitution in the project conversation (PROMPT.md section 2).
- **Source:** Owner, in project thread ("Those models are fine").

### ADR-013: Offline view is read-only
- **Date:** 2026-12-25
- **Decision:** When the server cannot be reached, screens show the last synced calendar, read-only. This narrows "offline operation" in PROMPT.md section 9.
- **Source:** Owner, in project thread ("Offline: Thanks fine", replying to the proposal).

### ADR-014: Microsoft 365 later
- **Date:** 2026-12-25
- **Decision:** Microsoft 365 is not in the first version. Timing after Google is not yet decided.
- **Source:** Owner, in project thread ("no support needed now").

### ADR-015: Code names use househub-*
- **Date:** 2026-12-25
- **Decision:** Directories and packages use `househub-*`, for example `packages/househub-ui` and `backend/househub-server`.
- **Source:** Owner, in project thread.

### ADR-016: PROMPT.md moved into docs
- **Date:** 2026-12-25
- **Decision:** The master prompt moves from the repository root to `docs/agents/MASTER_PROMPT.md`. The root holds only `CLAUDE.md` and `README.md`. Section references such as "PROMPT.md section 8" mean this file. Its content is unchanged, so it still uses the names `homehub-*` and "HomeHub"; ADR-005 and ADR-015 override those names.
- **Source:** Owner, in project thread.

## Open questions

These need the owner's decision before the related design is written. Nothing here is assumed. Each has a recommendation; the design documents use the recommendation only where marked "provisional".

### Accounts and permissions
- **O-1. Role permissions.** *Answered 2026-12-25 (owner): admin can change network settings and provision devices; a regular member can do everything else an adult can do.* Matrix in API.md section 6. Admin holds devices, network settings, sync, backups and audit. Any adult holds the PIN, calendar, tasks, lists, notes and photos (the coordinator reads Ian's 2026-12-25 message as giving adults the PIN; owner to confirm). The exact matrix is in [API.md](API.md) section 6 and still needs the owner's final check, because the HH-0014 review found gaps (members adult-only, calendar management rows).
- **O-46. Child actions beyond chores and reward requests.** *Recommendation:* none until the owner says otherwise.
- **O-5. PIN scope for other tasks.** ADR-017 names chores. Does the PIN also cover creating or editing non-chore tasks and family members? Does checking off a non-chore task need the PIN? *Recommendation:* PIN covers creating and editing events, tasks and members. Any completion is allowed without it.
- **O-7. Durations.** Session lifetime, login lockout, and PIN unlock length. *Recommendation:* adult session 14 days idle; lock an account for 15 minutes after 5 failed logins; PIN unlock lasts 10 minutes, with a 15-minute lock after 5 wrong PINs.

### Calendar and sync
- **O-3. Google calendars imported.** *Superseded 2026-12-25 by the one house calendar (O-26, O-37).* Do all of an account's Google calendars sync, or does the owner enable each one? *Recommendation:* the owner enables each one. Nothing is imported until enabled.
- **O-6. Event visibility.** *Answered 2026-12-25 (owner): events show full details. The creator may choose to hide details, and hidden events show as "Busy" to non-adult callers, such as the wall display. Adults always see details.* (Original question: what does `PRIVATE` mean?) *Recommendation:* a private event is hidden from display devices and visible to its creator and adults. Shown as "Busy" on the display.
- **O-8. Time zones.** *Answered 2026-12-25 (owner): accepted, as recommended (each event keeps its zone).* Is one household time zone enough, or does each timed event keep its own zone? *Recommendation:* keep the per-event zone already in the design, so travel and imported events display correctly.
- **O-9. Tombstone and conflict retention.** How long are deleted events and conflict records kept? *Recommendation:* 90 days, after which the purge job removes them. Conflict records keep only the summary.
- **O-10. Local delete against a remote edit.** *Answered 2026-12-25 (owner): HouseHub wins.* An event is deleted in HouseHub while the same event was edited in Google. ADR-010 says HouseHub wins, which means the deletion stands and Google is updated. Confirm, or choose to keep the event. *Recommendation:* confirm ADR-010 literally (the deletion wins), because it matches the owner's rule. The conflict is still recorded.
- **O-11. Remote delete against a local edit.** *Answered 2026-12-25 (owner): HouseHub wins.* An event is deleted in Google while HouseHub edited it. ADR-010 means HouseHub wins, so the event is recreated on Google. Confirm, or let the Google deletion stand. *Recommendation:* confirm ADR-010 literally (recreate on Google), with the conflict recorded.
- **O-12. External attendees.** Are attendees who are not family members stored? *Recommendation:* for the first version, store them as read-only text in their own column (`external_attendees_text`), shown with the description and never pushed back to Google. Structured external attendees come later.

### Offline and display
- **O-4. Offline data beyond the calendar.** ADR-013 names only the calendar. Are shopping lists, chores and other cached data read-only offline? Can a chore be checked off offline? *Recommendation:* all cached data is read-only offline until decided. No offline queueing in the first version.

### Platform versions (ADR-019)
- **O-2. Exact versions.** *Answered 2026-12-25 (owner): yes to Node 26 LTS, Ubuntu Server 26.04 LTS and PostgreSQL 19.* Checked 2026-12-25 against the official pages (cached copies dated 24 December 2026; confirm on the day of install): Node 26 is the LTS line (first released 5 May 2026), latest LTS 26.15.1 ([nodejs.org releases](https://nodejs.org/en/about/releases/)); Ubuntu Server 26.04 LTS released April 2026, standard security maintenance to May 2031 ([Ubuntu release cycle](https://ubuntu.com/about/release-cycle)); PostgreSQL 19 released 19 November 2026, current minor 19.0 ([PostgreSQL versioning](https://www.postgresql.org/support/versioning/)). No alternative is needed: all three are released. The exact patch version is confirmed on each page before code.
- **O-44. HTTPS on the home network.** *Answered 2026-12-25 (owner): HTTP only for now; HTTPS later.* Consequences: sign-ins and session cookies travel unencrypted, so HouseHub stays on the home network; the secure-cookie setting is configurable so HTTPS can be switched on later; the offline view needs a service worker, which browsers allow only over HTTPS or on localhost, so after a page reload on a LAN address the offline view is not available (the open page keeps its last snapshot). Revisit when a domain is available.
- **O-45. Family colour storage.** The database stores a raw hex value. *Recommendation:* store a palette key, settled before the Phase 2 migration. Current candidates, from a web search on 2026-12-25 (each must be confirmed on its project's release page before code is written):
  - Node.js 26 (first released in 2026; expected to enter LTS in October 2026, to be verified). Recommendation: Node 26 LTS, once its LTS status is confirmed on nodejs.org.
  - Ubuntu Server 26.04 LTS (Resolute Raccoon). Recommendation: confirm this release.
  - PostgreSQL 19 (announced for release on 19 November 2026). Recommendation: PostgreSQL 19, with its exact minor version confirmed before code is written. PostgreSQL 18 is the fallback if 19 is not yet ready for production use.
  The exact patch numbers are confirmed before Phase 2 starts, as ADR-019 requires.

### Sync questions raised in the Opus review (2026-12-25)
- **O-19. Completion, category and participants.** *Answered 2026-12-25 (owner): stay in HouseHub only.* Do they sync to Google? *Recommendation:* HouseHub-only in v1, and they do not count as sync changes.
- **O-20. User-cancelled events.** *Answered 2026-12-25 (owner): stays on Google with the "Cancelled: " prefix.* What does Google show for an event cancelled in HouseHub? *Recommendation:* keep it on Google with a "Cancelled: " title prefix. Deleting it there is not done silently.
- **O-21. Special Google event types.** *Recommendation:* import `birthday`, `fromGmail`, `focusTime` and `outOfOffice` read-only; skip `workingLocation`.
- **O-22. Disabling one Google calendar.** Local events from it: keep or remove? *Recommendation:* the same required choice as disconnect, with a warning that re-enabling after "keep" creates duplicates.
- **O-23. Edited occurrences after a series change.** *Recommendation:* drop edited occurrences that no longer match the series, as Google does. If the series changed on Google while an occurrence was edited in HouseHub, keep that occurrence as a single event.
- **O-24. Lifetime of pairing codes and OAuth states.** *Recommendation:* 10 minutes each, single use.
- **O-25. Moving an event across accounts or to a local calendar.** *Obsolete 2026-12-25: one house calendar, so no cross-account moves.* This deletes it from the old Google calendar and loses guests and the meeting link. *Recommendation:* accept, with a confirmation prompt.
- **O-26. How Google sign-in reaches the server.** *Owner: one household Google account owning the house calendar (agreed 2026-12-25). Still open: redirect method (loopback or SSH tunnel, to verify in the spike) and the 7-day expiry for apps in Testing.* *Owner proposal 2026-12-25: one Google account for the household, owned by a household Google account, with one shared calendar used by all users. Under analysis (see below). The redirect method is still open.* Google requires an HTTPS redirect address on a domain (localhost is the only exception), so a LAN address will not work. Do you have a domain you control with HTTPS, and will you create your own Google Cloud project? *Recommendation:* yes to both. Localhost is a one-time fallback. Also note that apps in Google's "Testing" status get refresh tokens that expire after 7 days. The OAuth callback cookie is tied to the browser that starts sign-in, so sign-in must start on the same host as the redirect address; a localhost fallback therefore only works from that computer. Needed before Phase 4.
- **O-30. Series deleted on Google while HouseHub edited one occurrence.** *Obsolete under the simplified model: a Google deletion of a HouseHub series is not a Google edit, and series are one-way.*
- **O-31. Event moved in HouseHub while Google edited or deleted it.** *Recommendation:* the move and HouseHub's values win. If Google deleted the event, it is recreated in the new calendar.
- **O-27. Reminders, invitations and attachments.** MASTER_PROMPT section 10 lists them as calendar features. CALENDAR.md moves them to later. *Recommendation:* later for invitations and attachments; confirm reminders separately.
- **O-28. Events in HouseHub-only calendars.** *Obsolete 2026-12-25: one house calendar is synced.* Do they also appear in Google, or only events in calendars enabled from Google? *Recommendation:* only enabled Google calendars sync in v1.
- **O-29. Same event in two enabled calendars.** *Obsolete 2026-12-25.* Show once or twice? *Recommendation:* store both, show once.

### O-26 analysis: one household Google account
- **Removes:** several connected Google accounts, moves between accounts (cross-account MOVE), and per-person Google calendar mapping. One sync account and one calendar link cover the household.
- **Does not remove:** the Google Cloud project (an OAuth client is still required), the redirect requirement (a web-app client needs an HTTPS redirect; a desktop-app client accepts a loopback address, but only from a browser on the same machine as the server), or the 7-day expiry for apps in Google's "Testing" status.
- **Costs:** Google-side events are attributed to the household account, so who created an event is kept only in HouseHub. Anyone with the household account password can change the calendar outside HouseHub. The owner must create and secure that account.
- **Loopback and polling:** Google's device sign-in is designed for limited-input devices. Whether Calendar scopes are allowed there has not been confirmed from Google's documentation, so this is an open check for the Phase 4 spike. Polling instead of push notifications removes the need for a public address for change notices, but not for sign-in.

### Sync model decisions (owner, 2026-12-25)
- **O-39 (default, coordinator):** an adult may hide details on a series created in Google, within HouseHub only. Nothing is written to Google for it.
- **O-41 (agreed):** when Google's copy of one occurrence of a HouseHub series is overwritten, HouseHub's version is kept on Google and a conflict is recorded on the series.
- **O-43 (default, coordinator):** a HouseHub event keeps origin HOUSEHOLD when a repeat is added in Google. A Google event becomes HOUSEHOLD only when HouseHub adds the repeat. Origin changes only in those cases and on disconnect with keep.
- **Moves between calendars: removed from version one** (coordinator default, one house calendar). A change of calendar is rejected.
- **O-22 and O-31: obsolete** (no disabling per calendar; no moves).
- **O-40 (open):** who may change details_hidden. The documents currently say the creator and adults on Google series. Recommendation: any adult session.
- One house calendar on one household Google account. Adults get access by Google sharing (O-37, agreed).
- Single events sync both ways under ADR-010. Repeating series are one-way: a series made in HouseHub is pushed and read-only in Google's direction; a series made in Google is pulled and read-only in HouseHub (agreed in principle by the owner, 2026-12-25).
- Only parents add or remove events and members (O-32).

### Open questions from the simplified design (2026-12-25)
- **O-38. Google private events.** Should a Google event marked private import as `details_hidden`? *Recommendation:* yes, set once on first import.
- **O-39. Hiding details on Google-made series.** *Default 2026-12-25 (coordinator): yes, within HouseHub only; nothing is written to Google for it.*
- **O-40. Who changes details_hidden.** *Recommendation:* any adult session. Still open (the documents say the creator and adults on Google series; to be aligned once answered).
- **O-41. Google-side single occurrence edits of HouseHub series.** *Agreed 2026-12-25: HouseHub's version is restored on Google and the overwrite is recorded (see "Sync model decisions").*
- **O-42. "This and following" done in Google on a HouseHub series.** Later occurrences may show twice. *Recommendation:* accept for v1 and check in the spike.
- **O-43. Origin of a single event that becomes a series.** *Decided by default 2026-12-25 (coordinator): origin changes only when the repeat is added on the other side, or on disconnect with keep. See "Sync model decisions".*

### Permissions and final sync questions (2026-12-25 final review)
- **O-32. Who adds events.** *Answered 2026-12-25 (owner): just parents.* Children do not add or edit events. ADR-017 stands as written (the PIN gates adding and editing; chores need no PIN). The server cannot tell a parent from a child at an unlocked display, so this rule relies on the PIN staying with parents (API.md section 6).
- **O-37. Sharing the house calendar with each person.** *Owner question 2026-12-25 (Ian): can new events reach each person?* *Coordinator proposal:* the household Google account owns one house calendar, which the owner shares with each adult's own Google account, so events show in each person's Google Calendar app without a HouseHub connection per person. HouseHub manages only the one shared calendar. Sharing settings are made in Google by the owner, not by HouseHub. Personal Google calendars are not synced in v1 (recommendation).
- **O-33. Claimed member on display actions.** Chore check-offs and redemption requests from a display are recorded with the member named by the child, marked *claimed*. *Recommendation:* accept for v1; approval always stays with an adult.
- **O-34. Adult sessions on displays.** *Answered 2026-12-25 (owner): accepted, as recommended (10 minutes, then display access).* Should an adult session on a wall display keep full adult rights? *Recommendation:* no. It keeps adult rights only for a short window (O-7, 10 minutes), then drops to display rights, so approvals and sync changes need the adult's own device.
- **O-35. Restore of a recreated series.** If a recreated series' old copy is later restored from Google's bin, HouseHub deletes it instead of importing a duplicate. *Recommendation:* accept (CALENDAR 3.5).
- **O-36. Single-occurrence invitations.** An invitation to one occurrence stays a single event even if the whole series is shared later, which can show that occurrence twice. *Recommendation:* accept for v1; check in the Phase 4 spike.

### Design foundations (Phase 1 UI and structure)
- **O-13. Touch targets.** *Recommendation:* 48 CSS px for display and kiosk, 44 CSS px elsewhere. See [UI_ARCHITECTURE.md](../ui/UI_ARCHITECTURE.md).
- **O-14. Breakpoints and main display.** *Recommendation:* use the proposed table, with 2560 x 1440 at 100 percent as the main reference display.
- **O-15. Palette and theme.** Exact colours are a Phase 3 deliverable and need owner review. Dark theme and theme editor: *recommendation:* later, not in the first version.
- **O-16. Internationalisation.** Is more than one language needed? *Recommendation:* English only in the first version.
- **O-17. Browsers.** Which kiosk browser and family devices must be supported? *Recommendation:* the current two latest versions of Chromium-based and Safari browsers, with the kiosk browser chosen in Phase 6.
- **O-18. Structure choices.** Shared API client as a separate package (recommended); which application is bootstrapped first in Phase 2 (recommendation: the backend, then `househub-web`); installation scripts in `deployment/scripts/` and developer scripts in `scripts/`; Java package `io.househub` and TypeScript scope `@househub` (proposed in [PROJECT_STRUCTURE.md](../development/PROJECT_STRUCTURE.md)); `storage/` ignored by Git from Phase 2; the `home` module name kept (see [MODULES.md](MODULES.md)).

### ADR-020: Phase 2 backend stack and build choices (2026-12-25)
- **Status:** Implemented in the Phase 2 backend bootstrap PR. Pending owner confirmation of the tooling choices (the version pins follow O-2 and ADR-019).
- **Versions confirmed on the official pages (2026-12-25):** Java 21 (ADR-002); Spring Boot **4.2.1**, the current release on spring.io, which supports Java 21; Node **26.15.1** LTS (`nodejs.org`); PostgreSQL **19.0** (`postgresql.org/support/versioning`, the current minor of 19); Ubuntu Server **26.04.1** LTS (`ubuntu.com`).
- **Why Spring Boot 4.2.1:** it is the current GA line and is supported on Java 21. The 4.0 line reaches end of life on 31 December 2026, so it is not chosen.
- **Build tool:** Maven, with the Spring Boot parent POM. Maven has no extra dependencies beyond the JDK and the Spring Boot starters. The POM packages `database/migrations/` on the classpath as `db/migration` (PROJECT_STRUCTURE.md section 4).
- **Migrations:** Flyway, with the default `V<number>__<description>.sql` naming. The baseline `V1__baseline.sql` creates no tables.
- **Module-boundary check:** ArchUnit (JUnit 5), run with the backend tests. It checks for cycles between modules and that `core` depends on no feature module.
- **Tests:** JUnit 5 and AssertJ with Spring Boot test support. Testcontainers PostgreSQL is declared for integration tests and runs where Docker is available.
- **Frontend (Phase 2 second PR):** one app package, `applications/househub-web`, with npm (not workspaces yet; workspaces wait for `packages/househub-ui` in Phase 3). React 19, TypeScript (strict), Vite 7, Vitest 3 with jsdom and Testing Library. Node types are used for the Vite config only. The package's `engines` field is Node 26.15.1 or later; the build machine runs Node 22, so the Node 26 check is still to do.
- **Local verification:** the backend was run as a jar against PostgreSQL 16.16 (the only PostgreSQL on the build machine). Flyway ran and `GET /api/v1/health` returned `UP`. PostgreSQL 19.0 is the target and must be tested before release.

### ADR-021: Sign-in foundation (2026-12-25)
- **Status:** Implemented in the Phase 2 auth PR. Opus review (HH-0025) required fixes, which are applied. Opus recheck (HH-0026): approved with recommendations. Values are open (O-7).
- **Open review items (minor):** the trigger does not cover a member changed to CHILD; validation errors do not list field names (API.md section 5); malformed JSON errors are not mapped; tests for the races, the `/me` cookie and the trigger are not yet written.
- **Scope:** `households`, `family_members`, `user_accounts`, `sessions` (V2 migration, DATABASE.md 3.1 and 3.2). `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me`. Adult accounts only.
- **Passwords:** Argon2id through `spring-security-crypto` with Bouncy Castle (1.87). Unknown usernames also run a hash check, so timing does not reveal them.
- **Sessions:** random 32-byte token in an `HttpOnly`, `SameSite=Strict` cookie named `househub_session`. Only the SHA-256 hash is stored. Sliding idle expiry of 14 days (O-7 recommendation).
- **Lockout:** 5 failed sign-ins lock the account for 15 minutes (O-7 recommendation). A locked account returns 423 with `Retry-After`, even for the right password. Values are configuration (`househub.auth.*`).
- **Cookie Secure flag:** off by default, set by configuration (O-44).
- **CSRF (Phase 2, separate PR):** double-submit. `GET /api/v1/auth/csrf` sets the `househub_csrf` cookie (readable by the page) and returns the token. Unsafe methods under `/api/v1/` need the `X-CSRF-Token` header to match the cookie, or they get 403 `CSRF_FAILED`.
- **Not in this PR:** per-address rate limiting, the bootstrap of the first admin account, the deferred trigger that checks `family_members.kind = 'ADULT'`, devices and PIN, and the OAuth cookie. Each needs a decision or its own PR.
- **Coordinator defaults (2026-12-25, owner to confirm):** an inactive adult (`family_members.active = false`) cannot sign in; a session ends at most 90 days after sign-in even while in use (`househub.auth.session-max-days`); the lockout trade-off is accepted on the home network for now.
- **Ownership:** `AuthService` owns sign-in. Other modules call it through the public package. Children have no account (ADR-008).

### ADR-022: First-admin setup (2026-12-25, coordinator default; owner to confirm)
- **Status:** Implemented in the Phase 2 setup PR.
- **Decision:** While no admin exists, the server prints a one-time setup code in its log (valid 60 minutes, one use, discarded after 5 wrong attempts). `POST /api/v1/setup/admin` with the code creates the household, the first adult member and the admin account. After the first admin exists, the endpoint returns 404.
- **Limits:** the code is kept only as a hash in memory, so a restart issues a new code while setup is open. If the insert fails after the code is used, a restart is needed to get a new code.
- **Why:** the password is not stored in configuration or the environment.
- **Open:** the owner may prefer another method for supplying the first password.

### ADR-023: Per-address rate limiting and forwarded headers (2026-12-25, coordinator defaults; owner to confirm)
- **Status:** Implemented in the Phase 2 rate-limiting PR.
- **Limit:** sign-in and first-admin setup allow 20 attempts per client address in a 10-minute fixed window, then 429 with `Retry-After`. Per-account lockout (ADR-021) still applies.
- **Forwarded headers:** ignored (`server.forward-headers-strategy: none`). The key is the TCP peer address. A trusted-proxy setting is for later, when a reverse proxy is in front.
- **Docker:** published ports can show the Docker bridge address instead of the real client, so all clients may share one key. The effect is that one client can use up the limit for everyone. To check on the target host, run a sign-in from two devices and confirm they count separately. Not yet verified.
- **Scope:** in memory, so the counts reset on restart. Fine for a single server on a home network.

### ADR-024: Household service boundary (2026-12-25)
- **Status:** Implemented in the boundary PR, stacked on the children's profiles PR.
- **Decision:** `auth` no longer reads `family_members` or writes `households` directly. It calls `io.househub.household.HouseholdService` (`isMemberActive`, `createHouseholdWithFirstAdult`), as MODULES.md requires ("other modules never query another module's tables"). ArchUnit cannot see SQL, so this is a review rule, not a build rule.
- **Follow-up (minor, from the combined Opus recheck):** pruning in RateLimiter can drop a just-renewed window in a narrow race (use `remove(key, value)`); the limiter still scans at more than 10,000 active windows; a NUL character in household or display names gives a 500 and uses the setup code (validate before `codes.verify`); tests for the 90-day cap, inactive members with live sessions, unusual methods, setup 429, pruning, and control characters; `/auth/me` returns 401 without a problem body; `tsconfig.tsbuildinfo` is still tracked in the frontend branch; PR 6 history holds about 21 MB of node_modules from one earlier commit, so choose squash or a normal merge before merging.


### ADR-026: Wall display PIN (2026-12-25, O-7 defaults; owner to confirm)
- **Status:** Implemented in the Phase 2 display PIN PR, stacked on the pairing PR.
- **Decision:** Each parent has their own optional 4-digit PIN, stored as an Argon2id hash (owner, 2026-12-26). Any adult sets, changes or removes their own PIN with their current password. A wrong password counts towards the account's lock, the same lock as sign-in. A display unlocks with one parent's PIN for 10 minutes (`pin_unlocks`, which records the parent). Five wrong PINs lock that parent's unlocking for 15 minutes, and other parents are not affected. Changing or removing a PIN ends that parent's unlocks. With no PIN set, a display cannot change anything (coordinator default, owner to confirm). Deactivating or disabling a parent ends that parent's access at once: the gate re-reads the parent's account and member on every check and ignores an unlock whose parent is no longer active. The stale row is deleted at that check. No deactivation endpoint exists yet; when one is built it must also delete that parent's unlocks, so that reactivating them within the 10 minutes does not revive an old unlock.
- **Display modes (owner, 2026-12-26; design only, the chooser screen is not built):** the PIN exists only to stop children reaching anything that changes data. An inactive display shows a list of the household's parents and children, with names and pictures. Choosing a child opens the child version, with no PIN, showing that child's chores. Choosing a parent asks for the PIN, then opens the parent version. Chores can be checked off without the PIN (ADR-017), and reward requests follow API.md section 6. The child's identity is only claimed (O-33), so the PIN is what keeps the parent version safe.
- **Parent unlock (built, owner to confirm):** lasts 10 minutes (O-7 proposal). The display ends it early with `DELETE /devices/{id}/pin-unlock` when the parent switches to a child or the display goes inactive.
- **Answered (owner, 2026-12-26):** each parent has their own PIN.
- **Deactivation (coordinator default, 2026-12-26, owner to confirm):** an open unlock stops counting at once when its parent is disabled, made inactive or removed. The gate checks the parent each time and deletes that unlock's row.
- **Default (coordinator, 2026-12-26, owner to confirm):** with no PIN set, a display cannot change anything, including tasks. Unlock returns 409 `PIN_NOT_SET`. Children can still check off chores and ask for rewards.
- **Gate:** `PinService.mayEditTasks` and `PinService.mayEditEventsAndMembers` both need an unexpired parent unlock on the display. Chores need no PIN (ADR-017). No such endpoints exist yet.
- **Password checks:** `AuthService.confirmPassword` counts wrong passwords against the account lock (5 failures, 15 minutes), and the per-address limit on the PIN endpoints applies as well.
- **Open (owner):** whether a display may add events when no PIN is set. This PR says no, which follows section 6, as the coordinator set as the default. The PIN is a 4-digit code, so the lockout and the per-address rate limit are the only brute-force protection on a display.

### ADR-025: Wall display pairing (2026-12-25, O-24 default 10 minutes; owner to confirm)
- **Status:** Implemented in the Phase 2 pairing PR, stacked on the boundary PR.
- **Decision:** An admin creates a pairing code with `POST /api/v1/devices` (name and kind DISPLAY, BROWSER or ADMIN_CONSOLE). The code is shown once, is valid for 10 minutes, and works once. `POST /api/v1/devices/pair` exchanges it for a device token, which is returned once. The server stores only a SHA-256 hash of the token and of the code, and the exchange takes a row lock so a code cannot be used twice. `GET /api/v1/devices/me` checks a token (Bearer).
- **Limits:** only the admin can create, list or revoke devices (owner decision of 2026-12-25, O-1). Pairing is rate limited per address (ADR-023). Revoking a device sets `revoked_at`, so its token stops working at once.
- **Why:** a display needs a credential that does not depend on a person's password, and it can be revoked without touching adult sessions.
- **Open:** the 10-minute code validity (O-24) and whether a display token should expire on its own, which is not yet decided.
