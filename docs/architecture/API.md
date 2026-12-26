# HouseHub API Specification

*Status: Draft for review (Phase 1). Open items are in [DECISIONS.md](DECISIONS.md), section "Open questions".*

This document specifies the REST and real-time interface between HouseHub's applications and the Spring Boot backend. Data shapes follow [DATABASE.md](DATABASE.md). Authorisation is provisional until open question O-1 is answered (section 6).

## 1. Conventions

| Topic | Convention |
|-------|-----------|
| Base path | `/api/v1`. A breaking change needs `/api/v2`, and both versions run for a deprecation period. |
| Format | JSON, UTF-8. Dates use ISO 8601. Instants are UTC with `Z`. All-day dates are `YYYY-MM-DD`. |
| Identifiers | UUIDs in paths and bodies. |
| Errors | RFC 9457 `application/problem+json`, with `type`, `title`, `status`, `detail`, and a stable `code` (for example `CALENDAR_EVENT_CONFLICT`). Validation errors list field paths. No stack traces leave the server. |
| Concurrency | Every user-edited resource returns an `ETag` made of its id and `version`, for example `"<id>:<version>"`, so a matching version number can never apply to another row. Updates and deletes send `If-Match`. A mismatch returns `412 Precondition Failed`. |
| Idempotency | `POST` that creates a resource accepts an `Idempotency-Key` header. A repeated key within 24 hours returns the first response. |
| Pagination | Cursor based: `?limit=` (default 50, max 200) and `?cursor=`. Responses carry `nextCursor`. Calendar uses time windows instead. |
| Validation | Bean Validation on DTOs. API input limits are stricter than the database checks, which allow larger values for synced provider data (DATABASE.md). |
| Time zones | Calendar windows take `from` and `to` as instants. The response includes the household zone. |

## 2. Authentication and identity

| Caller | Mechanism |
|--------|-----------|
| Adult account (web, admin, display operated by an adult) | Session cookie: `HttpOnly`, `SameSite=Strict`, and `Secure` by configuration (on for HTTPS; off while HouseHub is served over HTTP, O-44, so sessions are unencrypted and HouseHub stays on the home network). Created by `POST /auth/login`. Expires per O-7. CSRF protection on all unsafe methods (double-submit token). The session cookie is not sent on the redirect back from Google, so the OAuth callback identifies the adult from the single-use `sync_oauth_states` row (DATABASE.md), never from the session cookie. |
| Wall display device | Device token, sent as `Authorization: Bearer`. Issued once at pairing, stored hashed. Revocable in the admin app. |
| Child | No login. Acts through a display device, with that device's rights. The server cannot verify which person is at the device, so every member action taken from a display is recorded as *claimed*, not verified. |
| Integration callbacks | Provider OAuth redirect to `/api/v1/sync/providers/google/callback` only. The `state` is single use, expires per O-24, and carries a PKCE verifier. The flow is bound to the browser that started it: `connect` sets a short-lived cookie (`HttpOnly`, `Secure`, `SameSite=Lax`, `Path` limited to the callback path, lifetime per O-24), and the callback requires it to match the state row. The callback also checks again that the account is still enabled. `connect` must therefore be called on the same host as the redirect address. |

If a request carries both a session cookie and a device token, the session is used while it is valid and its `adult_rights_until` has not passed; otherwise the device token applies. A sign-in made from a paired display sends the display's device token. The server then sets `device_id` and `adult_rights_until` on the session to sign-in plus 10 minutes (O-34). The window is fixed and not extended by activity. After it, the session has display rights only, including "Busy" redaction, and clients must drop cached full copies of hidden events. On an adult's own device both fields stay empty. A display sign-in without the device token cannot be detected as one.

Login attempts are rate limited per account and per client address. After repeated failures the account locks for a short period (O-7).

## 3. Core endpoints

### 3.1 Auth and household

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/auth/login` | none | Start a session. |
| POST | `/auth/logout` | session | End the session. |
| GET | `/auth/me` | session | Current account and member. |
| GET | `/auth/csrf` | none | Sets the `househub_csrf` cookie and returns the token. Send it back in `X-CSRF-Token` on unsafe methods. Unsafe requests without a matching token get 403 `CSRF_FAILED`. |
| GET | `/household` | any | Household name, time zone, and member summaries (no secrets). |
| PATCH | `/household` | adult | Update name or time zone. |
| GET | `/members` | any | Family members (id, name, kind, colour, avatar). |
| POST | `/members` | adult session, or display with PIN unlocked by a parent | Add a family member. |
| PATCH | `/members/{id}` | adult session, or display with PIN unlocked by a parent | Edit a member. `If-Match` required. |
| POST | `/members/{id}/avatar` | adult | Upload an avatar (multipart, validated, see 3.5). |

### 3.2 Devices and PIN (ADR-017)

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/devices` | admin | Create a pairing code (single use, expires per O-24) for a new display. |
| POST | `/devices/pair` | none, pairing code | Exchange the code for a device token (one time). |
| GET | `/devices` | admin | List devices and last seen time. |
| PATCH | `/devices/{id}` | adult | Rename, change config. |
| DELETE | `/devices/{id}` | admin | Revoke the token. |
| GET | `/devices/me/members` | device | The household's members for the chooser: `id`, `displayName`, `kind`, `colour`. No account data. |
| GET | `/devices/me` | device | Returns the device behind the Bearer token (`deviceId`, `householdId`, `kind`). 401 if the token is unknown or revoked. |
| PUT | `/me/display-pin` | adult | Set or change the caller's own 4-digit PIN. Requires the caller's current password (403 `PASSWORD_INCORRECT`). Wrong passwords count towards the account lock (423 `ACCOUNT_LOCKED`). Rate limited per address. |
| DELETE | `/me/display-pin` | adult | Remove the caller's own PIN. Body `{ "currentPassword": "..." }`. Ends that parent's unlocks. |
| DELETE | `/devices/{id}/pin-unlock` | device | Ends the display's parent unlock at once (switch to child mode, or the display goes inactive). `{id}` must be the calling device, otherwise 404. |
| POST | `/devices/{id}/pin-unlock` | device | Body `{ "memberId": "...", "pin": "1234" }`: the parent chosen on the display and their own PIN. Returns `{ "expiresAt": ... }` on success. `{id}` must be the calling device, otherwise 404. Rate limited, with lockout after repeated failures: 5 wrong PINs for that parent lock their unlocking for 15 minutes (423 `PIN_LOCKED`, `Retry-After`). Other parents are not affected. Wrong PIN is 401 `PIN_INVALID`. No PIN set for that parent, a parent not in this household, or a disabled or inactive parent, is 409 `PIN_NOT_SET`. |

Display modes (ADR-026): an inactive display lists the household's parents and children. A child opens their own version with no PIN. A parent enters the PIN, which records an unlock for 10 minutes and opens the parent version. The chooser reads `GET /devices/me/members` (device token): each member's id, display name, kind and colour, with no account data. Pictures (avatars) are not included yet. PIN gating: when a request comes from a display device, adding or editing events and tasks, and adding, editing or deleting members, requires an unexpired unlock for that device. Adding, editing or deleting events is for parents only (O-32), so a display with no unlock cannot do it. Checking off a chore or task completion does not need the PIN. With no PIN set, a display cannot change tasks, events or members (no unlock is possible), which is the coordinator's default for the owner's principle (ADR-026). Changing or removing a parent's PIN expires that parent's existing unlocks. Adult accounts on any device are not asked for the PIN.

### 3.3 Calendar

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| GET | `/calendars` | any | Calendars with colour, owner, source (LOCAL or GOOGLE), and `readOnly` (true for provider calendars with a read-only access role). |
| POST | `/calendars` | adult | Create a local calendar. |
| PATCH | `/calendars/{id}` | adult | Rename, recolour. `If-Match`. Allowed for read-only provider calendars too: name and colour are local to HouseHub. Read-only applies to events only (`CALENDAR_READ_ONLY` on event writes). |
| DELETE | `/calendars/{id}` | adult | Delete a local calendar with no events. A Google calendar is removed with the keep-or-remove choice in 3.4 and never sends provider deletes. |
| GET | `/calendar/events?from=&to=&calendarId=` | any | Expanded occurrences in the window, with removed occurrences suppressed (an occurrence marked `CANCELLED` but not removed is still returned). Each item has `eventId`, `occurrenceStart`, `isException`. Window max 62 days. |
| GET | `/calendar/events/{id}` | any | One event (master or exception). |
| POST | `/calendar/events` | adult session, or display with PIN unlocked | Create an event. Rejected (403, `CALENDAR_READ_ONLY`) in a read-only calendar. |
| PATCH | `/calendar/events/{id}` | adult session, or display with PIN unlocked | Edit. Rejected (403, `CALENDAR_READ_ONLY`) for read-only calendars and events. `If-Match` required. For recurring events the body includes `scope` (`THIS`, `THIS_AND_FOLLOWING`, `ALL`) and `occurrenceStart` (instant or date) identifying the occurrence. When no exception row exists yet, `If-Match` is checked against the master. |
| DELETE | `/calendar/events/{id}?scope=&occurrenceStart=` | adult session, or display with PIN unlocked | Tombstone an event, or remove one occurrence (kept as a removed-occurrence exception, DATABASE.md), per scope. Rejected (403, `CALENDAR_READ_ONLY`) for read-only calendars and events. `If-Match` required. |
| POST | `/calendar/events/{id}/completion` | any | Mark completed (`completedAt`) or clear it. Takes `occurrenceStart` for recurring events. Completion is HouseHub-only in v1 (O-19). |
| GET | `/calendar/changes?since=<cursor>&limit=` | any | Delta for offline catch-up. Returns changed events, removed occurrences, calendars, and tombstones, plus `nextSince` and `hasMore`. Cursor rules are below. Clients page until `hasMore` is false, then store `nextSince`. Below the purge floor the response is `409 RESYNC_REQUIRED`, and the client calls `/calendar/snapshot`. Used to refresh the read-only snapshot (ADR-013). |
| GET | `/calendar/snapshot` | any | Full snapshot for a fresh client, with `latestRevision` (the counter value read in the same transaction). |

Delta cursor: `since` is `<revision>:<id>`, or a bare `<revision>` (such as `latestRevision` from the snapshot), which means everything after that revision. Calendar and event rows are returned in (`revision`, `id`) order, and `nextSince` is the pair of the last row returned, or the request's `since` if there were none. A page never splits a revision: it ends on a revision boundary, so `limit` is a target, and one revision larger than `limit` is returned whole. The request is below the purge floor when its revision is lower than `purge_floor` (DATABASE.md section 4.5).

Recurrence scope: editing "this" occurrence writes an exception row (DATABASE.md 3.5). "This and following" splits the series in one transaction: the old master's rule is cut and a new master starts at the chosen occurrence. "All" edits the master. An event body is validated against the database checks before save.

Example request:

```http
PATCH /api/v1/calendar/events/0196f0c2-7b1e-7d4a-9c1e-2f1d3a4b5c6d HTTP/1.1
If-Match: "0196f0c2-7b1e-7d4a-9c1e-2f1d3a4b5c6d:7"
Content-Type: application/json

{
  "title": "Football practice",
  "startAt": "2027-01-11T17:00:00Z",
  "endAt": "2027-01-11T18:30:00Z",
  "startTz": "Europe/London",
  "scope": "ALL"
}
```

Response `200` returns the event with its new `ETag` and `revision`.

### 3.4 Google sync (ADR-009, ADR-010)

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/sync/providers/google/connect` | adult | Start OAuth. Returns the provider consent URL. |
| GET | `/sync/providers/google/callback` | provider redirect | Completes OAuth, stores encrypted tokens, lists the account's calendars. |
| GET | `/sync/accounts` | adult | Connected accounts, status (ACTIVE, NEEDS_REAUTH), and last sync. No credentials. |
| DELETE | `/sync/accounts/{id}?choice=KEEP_LOCAL\|REMOVE` | adult | Disconnect. The `choice` parameter is required, never defaulted. Neither choice sends deletes to the provider (CALENDAR.md 3.6). |
| GET | `/sync/accounts/{id}/calendars` | adult | Provider calendars the account can write to, for choosing the house calendar. |
| PUT | `/sync/accounts/{id}/calendar` | adult | Choose the one house calendar to sync (write access required). Choosing it starts a full sync. Changing it later is not allowed in v1. |
| POST | `/sync/accounts/{id}/run` | adult | Request an immediate sync. Rate limited. |
| GET | `/sync/conflicts?since=` | adult | Conflict history (HOUSEHOLD_EDIT_WON, HOUSEHOLD_DELETE_WON, REMOTE_RECREATED), for the owner's review. |
| GET | `/sync/failures` | adult | Items that need attention: FAILED outbox rows (with the exceptions waiting behind a failed series), quarantined items and `PAUSED_REMOTE_GONE` calendars. Each item has `linkId`, the kind, the event or external id, a sanitised error and the last attempt time. |
| POST | `/sync/links/{id}/retry` | adult | `{id}` is a `sync_calendar_links.id` (the `linkId` above). Retries that link's FAILED outbox rows and quarantined items, or rechecks a `PAUSED_REMOTE_GONE` calendar, after the adult has looked. |

Sync runs in the background on a schedule and on change (outbox, DATABASE.md 4.4). Failed items, quarantined items and paused calendars are shown to adults (`GET /sync/failures`) with a retry action. Status is pushed to clients over WebSocket. Errors shown to users are sanitised; no token or provider payload is exposed.

### 3.5 Files

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/files` | adult, or any with purpose | Upload. Multipart. Max size per purpose (for example avatar 5 MB, photo 25 MB). |
| GET | `/files/{id}` | any | Download. Served with the stored MIME type, `X-Content-Type-Options: nosniff`, and `Content-Disposition: attachment` for non-image types. |
| DELETE | `/files/{id}` | owner or adult | Soft delete. |

Upload limits for text fields are the API limits in section 1 (200 characters for titles, 10,000 for descriptions, 300 for locations). The database allows larger values only so that provider data is never truncated (DATABASE.md).

Uploads are accepted only when the detected type (by content, not extension) is on the allow list for that purpose. Storage paths are server-generated.

### 3.6 Chores, rewards and other modules (outline)

Full resource lists are added with each module's spec in `features/`. Shape at this stage:

| Area | Resources |
|------|-----------|
| Tasks | `/tasks` (CRUD, recurrence), `/tasks/{id}/completions` (POST to complete, which may create PENDING_APPROVAL), `/tasks/completions/{id}/approval` (adult POST approve or reject) |
| Rewards | `/rewards/items` (CRUD), `/rewards/balance/{memberId}`, `/rewards/ledger?memberId=`, `/rewards/redemptions` (POST request), `/rewards/redemptions/{id}/decision` (adult only) |
| Shopping | `/shopping/lists`, `/shopping/lists/{id}/items`, `/shopping/items/{id}` (PATCH checked, quantity) |
| Planning | `/recipes`, `/meal-plan?from=&to=`, `/meal-plan/entries` |
| Media | `/albums`, `/albums/{id}/photos` |
| Home | `/countdowns`, `/announcements`, `/notes` |
| Notifications | `/notifications` (list for the caller), `/notifications/{id}/read` |
| Admin | `/admin/backups` (create, list, restore request), `/admin/health`, `/admin/audit?entity=&from=` (any adult) |

Child check-off of a task completion needs only the device token (ADR-017). Redemptions and approvals need an adult account (ADR-008).

### 3.7 Redaction (O-6)

All read endpoints (`/calendar/events`, `/calendar/events/{id}`, `/calendar/changes`, `/calendar/snapshot`) and the WebSocket `calendar` topic apply the caller's rights on the server:
- An event with `details_hidden` false is returned in full to every caller.
- Every other caller receives a `details_hidden` event as "Busy": no title, description, location, participants or external attendees, and no provider links.
- Adult sessions always receive full details. If an event's `details_hidden` changes after a display has cached it, the next `/calendar/changes` item is the form the display may see, and clients must replace the cached copy.
- The "Busy" form is an allow list: `eventId`, `calendarId`, `seriesMasterId` (for exceptions and removed occurrences), timing (for a master, including its recurrence lines), `status`, `revision`, `deleted` (boolean), `occurrenceRemoved`, `occurrenceStart` and `isException`. Nothing else is returned, so new fields are hidden by default. The deletion fields let a display remove an event it still shows.
- Write responses (`POST`, `PATCH`, `DELETE`, completion) use the same rule.

## 4. Real-time (WebSocket)

- Endpoint: `/api/v1/ws`, authenticated with the same session or device token at connect time.
- Messages are JSON envelopes: `{ "type": "...", "revision": n, "payload": { ... } }`.
- Clients subscribe by topic: `calendar`, `tasks`, `shopping`, `devices`, `sync`.
- Notices are hints. A client that receives `revision: n` and is behind calls `/calendar/changes`. Clients never trust a notice for data.
- The server sends a heartbeat every 30 seconds. Clients reconnect with backoff. A client that has been disconnected for more than the snapshot window does a full `/calendar/snapshot`.
- Offline (ADR-013): when the socket is down, screens show the last snapshot read-only with a "last updated" time. Writes are disabled, not queued (O-4).

Protocol choice (raw JSON envelopes vs STOMP) is a Phase 2 decision with a recommendation of raw JSON: fewer dependencies, and the topic set is small.

## 5. Errors and status codes

| Status | Use |
|--------|-----|
| 200, 201, 204 | Success. `201` includes `Location`. |
| 400 | Validation failure, with field errors. |
| 401 | No or expired session or device token. |
| 403 | Authenticated but not allowed (`READ_ONLY_SERIES`: an edit, delete or completion of a series created in Google; for example a child approving a redemption, a PIN is required and not unlocked, or an event write to a read-only calendar). Body `code` says which: `PIN_REQUIRED`, `ADULT_REQUIRED`, `CALENDAR_READ_ONLY`. |
| 404 | Not found. Also used for resources the caller may not see, so existence is not leaked. |
| 409 | Business conflict. Retryable cases: `RESYNC_REQUIRED` (client must resync), `SYNC_RUN_ACTIVE` (disconnect is waiting for a sync run to stop; retry in a minute). |
| 412 | `If-Match` does not match. Body includes the current `ETag`. |
| 423 | Account or PIN temporarily locked. `Retry-After` is set. |
| 429 | Rate limited. |
| 503 | Dependency unavailable (for example the provider during a sync). Core household reads keep working. |

## 6. Authorisation

Decided by the owner (O-1, 2026-12-25): there are two kinds of adult. An **admin** can change network settings and provision devices (pair, revoke, configure). A **member** can do everything else an adult can do. Children are not logins: a child picks their own profile on the wall display, which records the action under that profile (claimed, O-33). Only parents add or edit events (O-32). Chores need no PIN (ADR-017).

**Caller types.** The server knows the caller type from the credential presented:

| Caller type | Credential | Rights |
|-------------|------------|--------|
| Adult (admin or member) on their own device | Session cookie | Adult rights; admin adds the device and network rights |
| Adult session on a display | Session cookie, with `device_id` and `adult_rights_until` set | Adult rights until `adult_rights_until`, then display rights (O-34) |
| Display, no unlock | Device token | Display rights: view, chore check-off, reward requests (for a picked profile) |
| Display, PIN unlocked | Device token plus an unexpired `pin_unlocks` row | Display rights plus event and task edits, by a parent (O-32) |

A child picks their profile by tapping their name and picture on the display. This is a way to choose a person, not a login, so a child could tap another profile. Every action taken that way is recorded under the picked profile as *claimed*.

| Action | Adult member | Admin | Display, no unlock | Display, PIN unlocked | Child (picked profile) |
|--------|--------------|-------|--------------------|-----------------------|------------------------|
| View calendar, tasks, lists, notes, photos | yes | yes | yes | yes | yes |
| Add, edit or delete events (O-32, parents only) | yes | yes | no | yes, by a parent | no |
| Add, edit or delete tasks | yes | yes | yes | yes | no (add or edit) |
| Check off a chore (ADR-017) | yes | yes | yes | yes | yes |
| Request a reward | yes | yes | yes (claimed) | yes (claimed) | yes (claimed) |
| Approve or deny a reward redemption (ADR-008) | yes | yes | no | no | no |
| Approve a task completion that needs approval | yes | yes | no | no | no |
| Add, edit or remove family members | yes | yes | no | yes, by a parent | no |
| Create, edit or delete calendars; household name and time zone | yes | yes | no | no | no |
| Connect or disconnect Google sync; retry failures | yes | yes | no | no | no |
| Set or remove the display PIN (current password needed) | yes | yes | no | no | no |
| Backups and audit log | yes | yes | no | no | no |
| Pair, revoke or configure devices | no | yes | no | no | no |
| Network settings | no | yes | no | no | no |
| Upload files and photos | yes | yes | upload only | yes | no |
| WebSocket `sync` topic | yes | yes | no | no | no |

Notes:
- Actions that could be done by any adult, such as sync, PIN and backups, are open to members too (owner decision, O-1).
- Which actions a child may perform beyond chores and reward requests is open (O-46). Until answered, none.
- Display PIN unlock: 10 minutes, then the display locks again (O-7). An adult session on a display drops to display rights after its 10-minute window (O-34).
- Read redaction applies to every caller type (section 3.7, `details_hidden` events).
- Items marked "claimed" are recorded but not verified (O-33).

## 7. Versioning and deprecation

- Additive changes (new optional fields, new endpoints) stay in v1.
- Removing or renaming a field needs v2. v1 is supported for at least one minor release after v2 ships.
- Each endpoint has an OpenAPI description, generated from the Spring controllers in Phase 2 and checked in CI. The OpenAPI file is the contract that UI and tests use.

## 8. Testing

- API tests for each endpoint: success, validation failure, auth failure (401 and 403), and conflict (412) where `If-Match` applies.
- Contract tests for the calendar recurrence scope rules and the sync delta endpoint.
- Rate-limit and lockout tests for login and PIN unlock.
