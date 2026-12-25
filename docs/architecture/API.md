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
| Adult account (web, admin, display operated by an adult) | Session cookie: `HttpOnly`, `Secure`, `SameSite=Strict`. Created by `POST /auth/login`. Expires per O-7. CSRF protection on all unsafe methods (double-submit token). The session cookie is not sent on the redirect back from Google, so the OAuth callback identifies the adult from the single-use `sync_oauth_states` row (DATABASE.md), never from the session cookie. |
| Wall display device | Device token, sent as `Authorization: Bearer`. Issued once at pairing, stored hashed. Revocable in the admin app. |
| Child | No login. Acts through a display device. Chore check-off requires only the device token. |
| Integration callbacks | Provider OAuth redirect to `/api/v1/sync/providers/google/callback` only. The `state` is single use, expires per O-24, and carries a PKCE verifier. The flow is bound to the browser that started it: `connect` sets a short-lived cookie (`HttpOnly`, `Secure`, `SameSite=Lax`, `Path` limited to the callback path, lifetime per O-24), and the callback requires it to match the state row. The callback also checks again that the account is still enabled. `connect` must therefore be called on the same host as the redirect address. |

Login attempts are rate limited per account and per client address. After repeated failures the account locks for a short period (O-7).

## 3. Core endpoints

### 3.1 Auth and household

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/auth/login` | none | Start a session. |
| POST | `/auth/logout` | session | End the session. |
| GET | `/auth/me` | session | Current account and member. |
| GET | `/household` | any | Household name, time zone, and member summaries (no secrets). |
| PATCH | `/household` | adult | Update name or time zone. |
| GET | `/members` | any | Family members (id, name, kind, colour, avatar). |
| POST | `/members` | adult, PIN if device | Add a family member. |
| PATCH | `/members/{id}` | adult, PIN if device | Edit a member. `If-Match` required. |
| POST | `/members/{id}/avatar` | adult | Upload an avatar (multipart, validated, see 3.5). |

### 3.2 Devices and PIN (ADR-017)

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/devices` | adult | Create a pairing code (single use, expires per O-24) for a new display. |
| POST | `/devices/pair` | none, pairing code | Exchange the code for a device token (one time). |
| GET | `/devices` | adult | List devices and last seen time. |
| PATCH | `/devices/{id}` | adult | Rename, change config. |
| DELETE | `/devices/{id}` | adult | Revoke the token. |
| PUT | `/household/display-pin` | adult | Set or change the 4-digit PIN. Requires the current password. |
| DELETE | `/household/display-pin` | adult | Remove the PIN. |
| POST | `/devices/{id}/pin-unlock` | device | Body `{ "pin": "1234" }`. Returns `{ "expiresAt": ... }` on success. `{id}` must be the calling device, otherwise 404. Rate limited, with lockout after repeated failures. |

PIN gating: when a request comes from a display device, adding or editing events, tasks and members requires an unexpired unlock for that device. Checking off a chore or task completion does not. If no PIN is set, no unlock is needed. Changing or removing the PIN expires all existing unlocks. Adult accounts on any device are not asked for the PIN.

### 3.3 Calendar

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| GET | `/calendars` | any | Calendars with colour, owner, source (LOCAL or GOOGLE), and `readOnly` (true for provider calendars with a read-only access role). |
| POST | `/calendars` | adult | Create a local calendar. |
| PATCH | `/calendars/{id}` | adult | Rename, recolour. `If-Match`. Allowed for read-only provider calendars too: name and colour are local to HouseHub. Read-only applies to events only (`CALENDAR_READ_ONLY` on event writes). |
| DELETE | `/calendars/{id}` | adult | Delete a local calendar with no events. A Google calendar is removed with the keep-or-remove choice in 3.4 and never sends provider deletes. |
| GET | `/calendar/events?from=&to=&calendarId=` | any | Expanded occurrences in the window, with removed occurrences suppressed (an occurrence marked `CANCELLED` but not removed is still returned). Each item has `eventId`, `occurrenceStart`, `isException`. Window max 62 days. |
| GET | `/calendar/events/{id}` | any | One event (master or exception). |
| POST | `/calendar/events` | any, PIN if device | Create an event. Rejected (403, `CALENDAR_READ_ONLY`) in a read-only calendar. |
| PATCH | `/calendar/events/{id}` | any, PIN if device | Edit. Rejected (403, `CALENDAR_READ_ONLY`) for read-only calendars and events. `If-Match` required. For recurring events the body includes `scope` (`THIS`, `THIS_AND_FOLLOWING`, `ALL`) and `occurrenceStart` (instant or date) identifying the occurrence. When no exception row exists yet, `If-Match` is checked against the master. |
| DELETE | `/calendar/events/{id}?scope=&occurrenceStart=` | any, PIN if device | Tombstone an event, or remove one occurrence (kept as a removed-occurrence exception, DATABASE.md), per scope. Rejected (403, `CALENDAR_READ_ONLY`) for read-only calendars and events. `If-Match` required. |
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
| GET | `/sync/accounts` | adult | Connected accounts, status (ACTIVE, NEEDS_REAUTH, PAUSED, DISABLED), and last sync. No credentials. |
| DELETE | `/sync/accounts/{id}?choice=KEEP_LOCAL\|REMOVE` | adult | Disconnect. The `choice` parameter is required, never defaulted. Neither choice sends deletes to the provider (CALENDAR.md 3.6). |
| GET | `/sync/accounts/{id}/calendars` | adult | Provider calendars with enabled flag. |
| PUT | `/sync/accounts/{id}/calendars/{externalId}` | adult | Enable or disable sync for one provider calendar. Enabling starts a full sync. Disabling requires the same `choice` parameter as disconnect (O-22). |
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
| Admin | `/admin/backups` (create, list, restore request), `/admin/health`, `/admin/audit?entity=&from=` (adult admin) |

Child check-off of a task completion needs only the device token (ADR-017). Redemptions and approvals need an adult account (ADR-008).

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
| 403 | Authenticated but not allowed (for example a child approving a redemption, a PIN is required and not unlocked, or an event write to a read-only calendar). Body `code` says which: `PIN_REQUIRED`, `ADULT_REQUIRED`, `CALENDAR_READ_ONLY`. |
| 404 | Not found. Also used for resources the caller may not see, so existence is not leaked. |
| 409 | Business conflict. Retryable cases: `RESYNC_REQUIRED` (client must resync), `MOVE_PENDING_DELETE` (the event has a pending delete at the provider; retry after the sync run). |
| 412 | `If-Match` does not match. Body includes the current `ETag`. |
| 423 | Account or PIN temporarily locked. `Retry-After` is set. |
| 429 | Rate limited. |
| 503 | Dependency unavailable (for example the provider during a sync). Core household reads keep working. |

## 6. Authorisation (provisional, blocked on O-1)

Only ADR-008 and ADR-017 are decided. The proposal below becomes the policy after O-1 is answered. Until then, the server enforces the rules marked "decided" and denies everything else by default.

| Action | Adult account | Child (via device) | Display device, no PIN unlock |
|--------|---------------|--------------------|------------------------------|
| View calendar, tasks, lists | yes | yes | yes |
| Add or edit events, tasks, members | yes | no (proposal) | no if PIN set; yes if no PIN set |
| Check off a chore | yes | yes (decided, ADR-017) | yes (ADR-017) |
| Approve task completion | yes | no | no |
| Request a reward redemption | yes | yes (proposal) | yes (proposal) |
| Approve or deny a redemption | yes (decided, ADR-008) | no | no |
| Connect or disconnect sync, manage devices and PIN | yes | no | no |
| Backups and audit log | yes (proposal: admin role only) | no | no |

Items marked "proposal" are for O-1. The admin role split is a proposal, see DECISIONS.md.

## 7. Versioning and deprecation

- Additive changes (new optional fields, new endpoints) stay in v1.
- Removing or renaming a field needs v2. v1 is supported for at least one minor release after v2 ships.
- Each endpoint has an OpenAPI description, generated from the Spring controllers in Phase 2 and checked in CI. The OpenAPI file is the contract that UI and tests use.

## 8. Testing

- API tests for each endpoint: success, validation failure, auth failure (401 and 403), and conflict (412) where `If-Match` applies.
- Contract tests for the calendar recurrence scope rules and the sync delta endpoint.
- Rate-limit and lockout tests for login and PIN unlock.
