# Calendar Feature Specification

*Status: Draft for review (Phase 1). Sync rules have been revised after three Opus reviews; the fixes for the final review have not been rechecked, and an Opus recheck of them is required before Phase 4 implementation starts. Open items are in [DECISIONS.md](../architecture/DECISIONS.md).*

Scope: the household calendar (MASTER_PROMPT section 10), two-way Google Calendar sync (ADR-009, ADR-010, ADR-018), and the offline view (ADR-013). Data model: [DATABASE.md](../architecture/DATABASE.md) sections 3.5 and 4. Endpoints: [API.md](../architecture/API.md) section 3.3 and 3.4.

## 1. User-facing behaviour

- Views: day, week, month and agenda (MASTER_PROMPT section 10). Phase 4 builds them.
- Multiple calendars, each with a colour. Family member colours apply to events that name participants.
- Events have a title, timing (timed with zone, or all-day), location, description, category, participants, visibility, status (CONFIRMED, TENTATIVE, CANCELLED) and completion.
- Recurrence: daily, weekly, monthly and yearly rules, with per-occurrence edits. The edit scope prompt is "This event", "This and following", "All events" (API.md 3.3).
- Conflict detection: overlapping timed events for the same participant are flagged in the UI. It is informational and never blocks a save.
- Drag and drop moves an event or occurrence. Moving is an edit with the same scope rules.
- Reminders, invitations, attachments and countdowns are later items (reminders via `notifications`, countdowns via `home`).

## 2. Local rules

- Event and calendar edits go through the calendar service in one transaction. The service locks the `sync_calendar_links` rows involved and then the event row (lock order: DATABASE.md 4.2), sets `revision` (and `sync_revision` when a synced field changes, section 3.2), writes the outbox row if the change must reach a provider, and writes `audit_log`.
- Edits to events in a read-only calendar, and to read-only events, are rejected (section 3.7).
- Deleting an event or a whole series is a tombstone (`deleted_at`). The UI treats tombstones as deleted. Deleting one occurrence is not a tombstone: it writes a removed-occurrence exception (DATABASE.md 3.5).
- Recurring series are expanded for the requested window by the service, using the RRULE library chosen in Phase 2. Expansion is never stored.

## 3. Google sync

### 3.1 Scope

- Two-way, per provider calendar.
- Provisional, open question O-3: the owner enables each Google calendar explicitly (API.md 3.4), and nothing is imported until enabled.
- HouseHub is the system of record. Every event lives in HouseHub's database, whether or not Google is connected. Google is a synced copy of the calendars the owner enables, and sync rows are written only for those calendars.
- With sync turned off, or with no Google account, every calendar feature works, including adding and editing events by everyone allowed to do so, and no sync tables are written. This is the default state of a new install.
- Google is optional. With no Google account, the calendar works fully (ARCHITECTURE section 6, external services are optional).
- Microsoft 365 and CalDAV are later (ADR-014, Phase 5). The adapter boundary below is designed so they can be added without changing the calendar model.

### 3.2 Adapter boundary and synced fields

The `calendar` module exposes a `SyncProvider` interface (Java): `listCalendars` (with access role), `listChanges` (from a sync token, page by page), `getEvent`, `findInstance` (by series and original start), `newEventId`, `createEvent` (with that id), `patchEvent` (with an etag), `moveEvent` (with an etag), `deleteEvent` (with an etag), and `revokeAccess`. Each provider returns `RemoteEvent` objects with: remote id, iCalUID when available, etag, updated time, status, event kind, and a neutral representation of timing, recurrence and exceptions. The sync engine works only with the neutral form. Google specifics (sync tokens, 410 "full sync required", id format, channel setup) stay inside the Google adapter.

**Synced fields.** Only these are read from and written to the provider:

| HouseHub | Google | Notes |
|----------|--------|-------|
| `title` | `summary` | A missing title is stored as the placeholder "(No title)" with `title_is_placeholder`. The placeholder is never pushed, except inside the "Cancelled: " title below. Editing the title clears the flag. |
| `description` | `description` | |
| `location` | `location` | |
| `all_day`, `start_at`, `end_at`, `start_date`, `end_date`, `start_tz`, `end_tz` | `start`, `end` | Zero-length timed events are accepted and pushed as they are. |
| `recurrence_lines`, `original_start`, `original_start_date`, `occurrence_removed` | `recurrence`, `originalStartTime`, instance status | Section 3.5. |
| `status` | `status` | `CONFIRMED` and `TENTATIVE` map directly. `CANCELLED` is covered below. |
| `visibility` | `visibility` | `PRIVATE` maps to private. Provisional, open question O-6. |

Everything else is not synced. `category`, `completed_at` and participants are HouseHub-only in the first version and do not bump `sync_revision` (provisional, open question O-19). Guests, reminders, conference links, colours and any other Google data are never written.

- **Writes never erase other data.** An update uses patch semantics (or get, modify, update) with the etag, and sends only synced fields.
- **Cleared fields are explicit.** A patch sends an explicit null for a synced field that is empty in HouseHub (`description`, `location`). When it writes `start` and `end`, it also sends an explicit null for the unused member (`date` or `dateTime`, and `timeZone` for all-day), so that switching to or from all-day works.
- **Visibility is sent only when it changed.** Google `private` and `confidential` read as `PRIVATE`; `default` and `public` read as `HOUSEHOLD`. An update includes `visibility` only if HouseHub's value differs from what the provider's current value reads as, so `public` and `confidential` survive. The adapter reads the event to check this.
- **External attendees** are read into `external_attendees_text`, shown with the description, and never pushed back (open question O-12).
- **User-set `CANCELLED`.** A Google status of `cancelled` means deleted, so HouseHub never sends it for this. Provisional, open question O-20: the event stays on Google with the prefix "Cancelled: " on its title. On pull, the prefix is stripped only from an event that is already `CANCELLED` locally; if it has been removed on Google, the status returns to `CONFIRMED`. A `CANCELLED` event with a placeholder title is pushed as "Cancelled: (No title)" (O-20); stripping the prefix leaves the placeholder and keeps `title_is_placeholder`. When such an event stops being `CANCELLED`, an explicit empty `summary` is sent.
- **No truncation.** A provider value that does not fit the column limits quarantines the event. HouseHub never shortens a value and pushes it.
- **Special Google event types** (provisional, open question O-21): `birthday`, `fromGmail`, `focusTime` and `outOfOffice` are imported with `read_only` set and are never pushed; `workingLocation` is skipped.

### 3.3 Sync algorithm

A run is triggered by a timer, by an outbox entry, or by a manual request.

**Preconditions and locking**

- The account is `ACTIVE` and the calendar link is `ACTIVE`.
- No stop is requested for the link (`stop_requested_at`, section 3.6). A run checks this between pages and between items, and stops as at its maximum run time.
- Only one run per calendar link at a time, held by a PostgreSQL session-level advisory lock on the link. Work that needs two links (a move) takes both locks in ascending link id. A run that already holds the higher one only tries for the lower one (`pg_try_advisory_lock`) and, if it is busy, leaves the item for a later run. During a pull, "leaving" an item means writing it to `sync_quarantine`, or not saving the new `sync_token`. A run never skips an item and advances the cursor past it.
- **Connections.** A session-level lock keeps its database connection for the whole run, including provider calls. Each run therefore pins one connection, holds its locks on it and runs its short transactions on it. The number of concurrent runs is capped (default 2, configurable), and the connection pool is sized for the request load plus that cap. Provider calls have connect and read timeouts. A `finally` block releases the locks (`pg_advisory_unlock_all`) before the connection goes back to the pool; a broken connection is discarded, which makes PostgreSQL release them.
- **Limits.** A run has a maximum run time (default 10 minutes, configurable), checked between pages and between items. A run that reaches it stops, releases its locks and keeps the old `sync_token` unless the pull had finished; the remaining work waits for the next run. A full listing that cannot finish within the limit is recorded as `FAILED` and shown to an adult. The run's connection sets `lock_timeout` (default 5 seconds) for row and advisory locks; a timeout rolls the step back and leaves the item as above. A run never sleeps for a retry backoff while it holds a connection: it sets `next_attempt_at` and ends.
- No provider HTTP call is made inside a database transaction. Each step reads, commits, calls the provider, then opens a new transaction to record the result.
- A transaction that applies or records a change locks the `sync_calendar_links` rows involved and then the event rows (`SELECT ... FOR UPDATE`, lock order in DATABASE.md 4.2), and evaluates `L` again inside that transaction. If the link no longer exists, or now names another external id than the result being applied, the result is ignored.

**1. Pull**

1. With no `sync_token`, run a full listing, including deleted items, and set `last_full_sync_at`. Otherwise call the incremental list with the token. If the provider reports that the token is no longer valid (410), discard it and run a full listing.
2. Apply the pages in order. Within a run, series masters are applied before their exceptions (section 3.5). Replaying a page changes nothing: items are matched by external id, and an etag equal to `base_remote_etag` is a no-op.
3. An item that cannot be applied is written to `sync_quarantine` (link, external id, etag, error, attempts). Due quarantine rows are retried with `getEvent` on later runs. If a retry returns 404, 410 or cancelled (after confirming the calendar still exists), a linked event is handled as a remote deletion through the outcome table, a cancelled occurrence of a known series becomes a removed occurrence (only if the master is live, step 2), and anything else has nothing left to apply. The quarantine row is then deleted.
4. **Deletion sweep, after a full listing only.** Once the complete listing has been received (the last page, which carries the new token), fetch each event of this calendar link that was not in it, taking only `LINKED` rows with no `remote_deleted_at` and no pending `MOVE` on the event or its series master. Before treating a 404 or 410 as a deletion, confirm that the calendar itself still exists (section 3.7). Classify each result with the outcome table (step 2), like any other remote item. The sweep never runs on a partial listing.
5. Save the new `sync_token` only after every page has been applied or quarantined, and after the sweep if there was one. A crash before that repeats the run from the old token. If the run itself cleared this link's token (after a move or a series restore), it stays cleared.

**2. Classify each remote item**

- **Abandoned ids come first**, before remote restore, adoption and import. If the item's id is in `sync_abandoned_creates` for this link and `getEvent` shows it live, send `DELETE` with the fetched etag. It is never restored or imported. If the `DELETE` fails, quarantine the item (on 412, fetch and send again first). A cancelled result for such an id needs no call. The row is kept for the retention period (O-9), also after the `DELETE` succeeds; otherwise an old series restored on Google later could have its instances re-linked to the recreated series' exceptions by iCalUID and original start. The one early removal: if an event link still carries the id (a deleted pending create), then after a successful `DELETE` or a cancelled result the link becomes `LINKED` with the fetched etag (DATABASE.md 4.3), keeps `remote_deleted_at`, and the row is removed, so that a later restore on Google works as a remote restore. Instances of that series are still ignored for the rest of the run. When the row names an event (a recreated series, section 3.5), the successful `DELETE` also records `HOUSEHOLD_DELETE_WON`. An item whose series id is in this table (an instance of an abandoned or replaced series) is ignored, in the pull, the sweep and quarantine retries.
- **A cancelled or missing instance** (from a listing, the sweep, a quarantine retry or a push) is treated as a removed or deleted occurrence only after `getEvent` confirms that its series master is live on the provider. If it is not, the master is classified first and its outcome decides (section 3.5); the instance result is not applied.
- **Before any remote restore**, `getEvent` confirms that the copy is live now; if it is not, the fetched result is classified instead. An exception is restored only if its master is live in HouseHub and on the provider, so the master is processed first.
- Match on `external_event_id` among this calendar link's rows first, **including `PENDING_CREATE` rows**, before creating anything.
- Belongs to a series with a pending `MOVE`: do nothing here, except to complete the move as described in the move bullet below. This covers every row of the series, matched or not, the master and its exceptions. A `MOVE` is pending while its outbox row is `PENDING` or `FAILED`. The move processor and the full listing that follows the move read the provider state (section 3.6). A single event with a pending `MOVE` is treated the same way.
- Matches a row whose link has `remote_deleted_at` set, and the provider copy is live: remote restore (DATABASE.md 4.6). This is tested before the etag, equality and adoption rules below.
- Matches a pending row: adopt it (below).
- Matches a `LINKED` row: compare the etag with `base_remote_etag` (R) and `sync_revision` with `base_revision` (L). Test equality as defined in DATABASE.md 4.6 (existence, calendar placement and synced fields). If equal, only advance the snapshots. If the local side is deleted and the provider copy is live, never take that shortcut: apply the deleted-local rule in DATABASE.md 4.6 (`remote_deleted_at` is NULL here). Otherwise apply the outcome table.
- No match on this link, but a link on another calendar link of the same account has this id, and that calendar no longer has the event (`getEvent` there returns 404 or cancelled): this is a move. Before creating anything, take that link's lock (try only; if it is busy, quarantine the item), and change the event and exception links, and their outbox rows, to this link. With a pending `MOVE`, this completes it (section 3.6). Without one, the local series moves to this calendar. Before changing any row's calendar, evaluate `L` for that row (the master and each exception). If `L` was false, set `base_revision` to the new `sync_revision` that the calendar change assigns (a `PENDING_CREATE` link is left as it is). If `L` was true, keep `base_revision` and the outbox row. Then classify the content with the outcome table, and clear this link's `sync_token` so a full listing reconciles the exceptions. Outbox rows are merged as in section 3.6, and a tombstoned row that blocks the target calendar is treated as for a local move (section 3.6); if it cannot be removed yet, the item is quarantined. If the other calendar still has the event, it is a second copy and is handled as a new event (open question O-29).
- No match, a cancelled occurrence of a known series: write a removed-occurrence exception (section 3.5), reviving a tombstoned row for that occurrence if the series is live. Any other unmatched cancelled item is ignored.
- No match, otherwise: create a local event (keeping the provider's iCalUID), link it, and set the snapshots from this apply. If the calendar already holds a row with that original start whose `ical_uid`, or whose link's `external_ical_uid`, equals the provider's iCalUID, use that row instead when it has no link, or when it is tombstoned and its link has `remote_deleted_at`. A live provider item for a removed occurrence that has no link and no pending push clears `occurrence_removed` (remote restore). A tombstoned row is revived, and its existing link takes the new `external_event_id` and etag, is `LINKED`, and loses `remote_deleted_at`. If the row has a pending local push, HouseHub's values are kept: the link is committed with `base_revision = 0` and a conflict is recorded if the fields differ (section 3.5).

**Lookup for a move.** Before any 404, 410 or cancelled result is treated as the deletion of a linked single event or series master, look for the same id in the account's other enabled calendars. If one has it live and holds no link of its own for it, the event was moved, not deleted, and is handled by the move rule above.

**Applying** a remote change bumps `revision`, `sync_revision` and `version` and sets `base_revision` to the new `sync_revision`, in one transaction. When both sides changed, the pull records the conflict and leaves the push to step 3.

**Adopting a pending create** (from the pull, or after a 409 on create): fetch the event with that id. If the link has `remote_deleted_at` and the copy is live, it is a remote restore (DATABASE.md 4.6). Otherwise check the local side first.
- Local side deleted, provider copy live: mark `LINKED` with the fetched etag and `base_revision = 0`, and queue a `DELETE`.
- Local side deleted, provider copy 404 or cancelled: set `remote_deleted_at` and drop the outbox row. On 404 record the id in `sync_abandoned_creates`; on cancelled mark the link `LINKED` with the fetched etag. Never recreate it.
- Live on both sides, equal (DATABASE.md 4.6): mark `LINKED` with the fetched etag and the `sync_revision` that was compared.
- Live on both sides, different: mark `LINKED` with the fetched etag and `base_revision = 0`, so the local version is pushed.
- Provider cancelled, local side live: if `sync_revision` still equals the row's `base_revision`, apply it as a remote deletion; otherwise recreate with a new id (open question O-11). A series master is recreated as in section 3.5. An occurrence of a live series is restored instead (section 3.5).

**3. Push**

For each due `PENDING` outbox row for this link (series masters before their exceptions):

- **Deleted before it reached the provider** (single events and series masters; occurrences follow section 3.5): with no link, drop the outbox row. With a `PENDING_CREATE` link, fetch by the chosen id. On 404 or cancelled, set `remote_deleted_at` and drop the row; a 404 also records the id in `sync_abandoned_creates`, and a cancelled result makes the link `LINKED` with the fetched etag. If it is live, send `DELETE` with the fetched etag; on success the link is `LINKED` with that etag. A tombstoned event is never created or recreated.
- **Create** (live single events and series masters with no link yet, or recreate; exceptions follow section 3.5): commit the link as `PENDING_CREATE` with a new id from `newEventId` (or reuse the id of an existing pending row that has no `remote_deleted_at`), then call `createEvent`. An abandoned id is never reused. A 409 for that id means it already exists: fetch and adopt. If that fetch finds nothing on this calendar, record the id in `sync_abandoned_creates` and take a new one.
- **Update and delete:** send `If-Match: base_remote_etag`.
- **Move:** section 3.6.
- **On 412:** fetch the event, classify it again with the outcome table, record the conflict, and retry with the fetched etag. If the two sides are equal (DATABASE.md 4.6), or a DELETE finds the event cancelled, only advance the snapshots. A DELETE that finds the event live is never equal: unless the link has `remote_deleted_at` (a remote restore, DATABASE.md 4.6), refresh the etag and send the DELETE again, with a conflict row only if the etag had changed and the synced fields differ. After a few 412s in one run, leave the row for the next run.
- **On 404 or 410:** first check that the calendar itself still exists (section 3.7), and do the lookup for a move (step 2). Then, for UPSERT the event was deleted remotely (outcome "edited, deleted": recreate, or follow section 3.5 for an occurrence or a deleted series); for DELETE it is success.
- **On success:** in one transaction, set `base_revision` to the `sync_revision` read when the payload was built and `base_remote_etag` to the etag in the response (for DELETE, set `remote_deleted_at` and set `base_revision` as in DATABASE.md 4.3, on the exception links too for a series). Delete the outbox row only if the event's `sync_revision` still equals the pushed one; otherwise keep it so the newer change is pushed.

**4. Record.** Update `last_sync_at` and `last_sync_status` (`PARTIAL` if anything was quarantined or the listing was incomplete). A failure in one calendar never stops the others.

**Crash windows.** After a crashed create, the pending row finds the event (by 409 or by pull). After a crashed update, the next run sees a changed etag with equal fields and only advances the snapshots. After a crashed delete, both sides are deleted. After a crashed move, the event is found on the destination by its id (section 3.6). If the user edited again between the crash and the next run, the fields differ and a conflict is recorded even though the remote change was HouseHub's own; the data is still correct. The Opus review checks these windows explicitly.

**Assumptions about Google, to verify against a real Google test calendar** in the Phase 4 spike. Until then the rules that depend on them are provisional.

- What a listing returns after a series is deleted, and after it is restored (master, exceptions, cancelled instances).
- What happens to exceptions, including cancelled ones, after the master's time changes.
- Whether the move call honours `If-Match`.
- When a 409 is returned for a reused id (live, cancelled or purged events), and whether a create can land after a 404.
- What an invitation to a single occurrence looks like (series id, iCalUID, whether the master is readable), and what arrives if the whole series is later shared.

### 3.4 Conflict rule

Per ADR-010: when both sides changed since the last sync, HouseHub's copy wins. The HouseHub values of the synced fields overwrite the provider's; other provider data is left alone. The overwrite is recorded in `sync_conflicts` with a summary of the fields that differed, so the owner can see what changed. There is one record per link, event, local revision and remote etag, so retries do not repeat it. No conflict asks a person to choose, because the owner decided the rule.

Open questions on this rule (DECISIONS.md): deletion against an edit (open question O-10), and recreating a locally edited event that was deleted on Google (open question O-11).

### 3.5 Recurrence and exceptions

- A series maps to one provider recurring event. The whole set of `RRULE`, `EXRULE`, `RDATE` and `EXDATE` lines is stored and sent as text lines.
- An exception edited on either side is an exception on both sides. Changes to the master are pushed as the master.
- **New local exception.** It is never created as a new provider event. Find the existing Google instance by series and original start (`findInstance`), commit its link as `PENDING_CREATE` with the instance id, then patch it with the fetched etag, or delete it for a removed occurrence.
- **Instance already modified on Google.** If, when first linked, the instance differs from what its series would produce (edited or cancelled), both sides changed. Record the conflict in the transaction that commits the link: `HOUSEHOLD_EDIT_WON` for a local edit over a Google edit, `REMOTE_RECREATED` for a local edit over a Google cancellation, `HOUSEHOLD_DELETE_WON` for a local removal over a Google edit. A removal of an already cancelled instance is not a conflict. The same applies if the pull sees the instance before the push links it: HouseHub's values are kept.
- **Removing one occurrence** (`occurrence_removed = true`) queues a `DELETE` for the exception row, sent on the instance id. Success sets `remote_deleted_at` on its link.
- **Restoring an occurrence** (a local restore, or "edited, deleted" for one occurrence of a live series) queues an `UPSERT` that patches the existing instance with status `confirmed` and the fetched etag, and clears `remote_deleted_at`. It never creates a new provider event.
- **Queuing a series' exceptions.** Every step that queues the exceptions of a series again (recreating a master, a split, the moves and the disconnect and disable steps of section 3.6) uses one rule for each exception row: nothing if it is tombstoned (`deleted_at` set); otherwise `DELETE` if `occurrence_removed` is true; otherwise (the occurrence is live) `UPSERT`. An `UPSERT` is never queued for a removed occurrence, because on an existing instance it means a restore.
- **Order.** The master is pushed before its exceptions; an exception row waits while its master is pending or has an outbox row on any link. If the master's row is `FAILED`, the exceptions waiting behind it are shown to an adult with it (API.md 3.4).
- **Exception before master on pull** (for example, on an earlier page): fetch and apply the master first. If that fails, quarantine the exception. One case differs: a live occurrence whose master is not readable (not found or permission denied, and no local series for it), as with an invitation to one occurrence, is imported as a single event, with a new HouseHub `ical_uid` (the provider's stays in `external_ical_uid`), and is not quarantined. A cancelled instance of such a series is ignored.
- **Cancelled exceptions** carry only an id, series id, original start and status. The local row copies the title from the master, takes its timing from the original start and the master's duration, and sets `occurrence_removed`. A restored instance clears it.
- **Master time or rule changes** (provisional, open question O-23): exceptions whose original start still occurs are kept. An edited exception whose original start no longer occurs is dropped as Google does: tombstoned, with its link and outbox row removed and no provider call. Removed-occurrence rows are kept and matched against the new series. So after an "All events" time change they match nothing, and the deleted occurrences reappear at the new time. A split ("This and following", below) behaves differently: it shifts the original starts, so deleted occurrences stay deleted. If the series changed on Google while the exception was edited in HouseHub, the edited occurrence becomes a single event in HouseHub (with a new `ical_uid` and no series link) and is pushed, recorded as `REMOTE_RECREATED`.
- **Google deletes a series.** If HouseHub did not change the master, the master and its exceptions are tombstoned, their links get `remote_deleted_at` with `base_revision` set to the current `sync_revision`, and their outbox rows are removed. An occurrence that HouseHub edited and has not yet pushed is kept instead (provisional, open question O-30): it becomes a single event with a new `ical_uid`, its old link is removed, it is pushed as a new event, and `REMOTE_RECREATED` is recorded. If HouseHub did change the master (`L` is true), the series is recreated (open question O-11, below).
- **Splitting a series** ("this and following") ends the old master's rule and creates a new master with its own `ical_uid`, in one transaction. Exceptions from the split point onward are re-parented to the new master: `series_master_id` and `ical_uid` change, the original start shifts by the same amount as the series, and their old links are removed. They are queued by the rule above and pushed as exceptions of the new series after the new master exists on Google.
- **Recreating a master** (open question O-11, provisional). This covers a series deleted on Google while the master was edited in HouseHub, however it is found (pull, sweep, quarantine retry, push or adoption). The one transaction that decides it:
  1. commits the master link as `PENDING_CREATE` with a new `external_event_id` (from `newEventId`, obtained before the transaction), clears `remote_deleted_at`, sets `base_revision` to the current `sync_revision`, records the old id in `sync_abandoned_creates` with the event's id, queues the master's `UPSERT` and records `REMOTE_RECREATED`;
  2. removes all the series' exception links and their outbox rows;
  3. queues the exceptions by the rule under "Queuing a series' exceptions". They wait for the master and are then linked as new local exceptions against the new series.

  Pull and sweep results for instances of the old series id are ignored. Because the old id is abandoned, an old series that later comes back on Google is deleted there instead of being imported a second time. That is HouseHub winning over the restore, so it writes a `HOUSEHOLD_DELETE_WON` record against the recreated event (its current `sync_revision` and the fetched etag).
- **Recreating a single event** (open question O-11, provisional). The transaction that commits the new id also records the old id in `sync_abandoned_creates`, so a later restore of the old copy does not import a duplicate.
- **Deleting a series** in HouseHub tombstones the master and its exceptions, and removes the exceptions' outbox rows. Only the master is deleted on the provider; when that succeeds (or the master is already gone), the exception links get `remote_deleted_at` too, each with `base_revision` set to its row's current `sync_revision`.
- **Google restores a series** that was deleted on either side. The master follows the remote restore rule (DATABASE.md 4.6), and the same transaction clears the link's `sync_token`, so a full listing brings back the exceptions. In that listing a live instance restores its row; a cancelled instance turns its tombstoned row into a removed occurrence again (`deleted_at` cleared, `occurrence_removed` set, `remote_deleted_at` kept), even though DATABASE.md 4.6 would otherwise call the two sides equal. An exception that never reached Google stays tombstoned.

### 3.6 Disconnect, disable, calendar delete and move

**Disconnect** asks the owner to choose, with no default:
1. Keep the events as local-only calendars (`source` becomes LOCAL).
2. Remove the events from HouseHub (tombstones and purge).

**Disabling one calendar** (provisional, open question O-22) offers the same choice. **Deleting a Google-sourced calendar** is choice 2 for that calendar.

All three use this order:
1. Ask running syncs to stop: in a short transaction, set `stop_requested_at` on the links concerned. A run checks it between items (section 3.3), and no new run starts while it is set. Wait up to 60 seconds for the link locks. If a run has not stopped by then, clear the signal and answer with the retryable error 409 `SYNC_RUN_ACTIVE`; nothing is changed. A signal older than 5 minutes is left over from a crash and is ignored. Take the link locks, so no run is in progress. Disconnect takes the locks of all the account's links; the other two take the link's lock, plus the other link's if a `MOVE` involves one. Locks are always taken in ascending link id. User edits take no link lock, so a new `MOVE` can appear at any time: the transaction in step 2 locks the calendar link rows `FOR UPDATE` (which blocks a new outbox row that names them), then the events (lock order: DATABASE.md 4.2), and checks again. If a `MOVE` names a link whose lock is not held, roll back, release all the locks and start over.
2. In one transaction: remove the outbox rows and event links of the calendar link (and of every event in the calendar, on any link), then the calendar link. An event that is waiting to move **out** of this calendar is not in it: its `MOVE` row becomes an `UPSERT` on the destination, and the copy on the source calendar is left as it is. The provider move may already have happened (a crash before the commit), so its event link is not removed: it moves to the destination link with the same `external_event_id`, as `PENDING_CREATE`. The push looks that id up on the destination first, adopts the event if it is there, and otherwise creates it with a new id. Its exceptions are queued on the destination by the rule in section 3.5 ("Queuing a series' exceptions") and wait for the master.
3. In the same transaction, for choice 2 only: tombstone the events and calendar, with outbox writes suppressed. For choice 1: set `source` to LOCAL and clear `read_only`.
4. Disconnect only: after the commit, call `revokeAccess` and delete the account and its tokens.

Neither choice ever sends a delete to the provider, including deletes that were still waiting in the outbox.

**Moving an event to another calendar** applies to a whole series, not to one occurrence. It counts as a local change. The push depends on where the event's link is (old) and where the event now is (new):

| Old | New | Push |
|-----|-----|------|
| LOCAL | Google | Create on the new link. |
| Google | LOCAL | Delete on the old link, then remove that link and, for a series, its exception links. A pending create that is 404 is recorded in `sync_abandoned_creates` first. |
| Google | Google, same account | Provider move (outbox `MOVE`, below). This keeps Google-only data. |
| Google | Google, another account | Create on the new link, then delete on the old link and remove the old link and, for a series, its exception links. Google-only data is lost (open question O-25). |

In the other rows of this table, a moved event counts as locally deleted on the old link when the outcome table is applied. In a move between accounts, any `DELETE` on the old link waits while the event is live and its link on the new calendar link is not `LINKED`, so the old copy stays if the create fails. Exception outbox rows on the old link are dropped by the move transaction; the exceptions are queued on the new link behind the master, by the rule in section 3.5 ("Queuing a series' exceptions"). A move from a LOCAL calendar to Google queues them by the same rule. The old links are removed when the `DELETE` succeeds. A move into a read-only calendar, or out of one, is rejected. A move is also rejected if the destination holds a live event with the same iCalUID and original start. A tombstoned one that has nothing left to push (DATABASE.md 4.5) is hard-deleted in the same transaction, a series' exceptions first (each of them must also have nothing left to push), and `purge_floor` is raised (DATABASE.md 4.5). If it still has something to push, such as a pending delete, the move is rejected with the retryable error 409 `MOVE_PENDING_DELETE`.

**Exceptions in a series move.** Moving a series advances `sync_revision` on every row, but an exception with no unpushed synced-field edit of its own does not count as locally changed: the move transaction sets its `base_revision` to the new `sync_revision` (a `PENDING_CREATE` link is left as it is). An exception with its own edit keeps its `base_revision` and its outbox row.

**Provider move (`MOVE`).** The row sits on the source link and names the destination. A `MOVE` is pending while the row is `PENDING` or `FAILED`; a further move or edit of the event, or of any exception of the series, returns a `FAILED` row to `PENDING`. The processor takes both link locks (ascending link id), then finds the event by its external id: on the source, then on the destination, then in the account's other enabled calendars. It then applies this table. The move call sends `If-Match` with the etag found by this lookup, if Google supports it (to verify, section 3.3). If it does not, fetch again just before the call, and compare the event the move returns with the one looked up: a different etag before the call, or different synced fields afterwards, records `HOUSEHOLD_EDIT_WON` when the synced fields differ.

| HouseHub | Found on Google | Action | Conflict record |
|----------|-----------------|--------|-----------------|
| moved | on the source, etag unchanged | move, then UPSERT | none |
| moved | on the source, edited | move, then UPSERT: the move and HouseHub's values win (open question O-31) | `HOUSEHOLD_EDIT_WON` if synced fields differ |
| moved | already on the destination (crash, or moved there in Google) | no move call: change the links, then compare and UPSERT if needed | `HOUSEHOLD_EDIT_WON` only if the etag changed and synced fields differ |
| moved | in a third calendar | move from there to the destination, then UPSERT | `HOUSEHOLD_EDIT_WON` if synced fields differ |
| moved | nowhere (deleted in Google) | create on the destination with a new id (provisional, open question O-31) | `REMOTE_RECREATED` |
| moved, then deleted | live anywhere | no move: `DELETE` where it is | `HOUSEHOLD_DELETE_WON` if the etag changed and synced fields differ |
| moved, then deleted | nowhere | set `remote_deleted_at`, drop the row | none |

- **A series found nowhere** is recreated on the destination by the steps under "Recreating a master" (section 3.5), so its exceptions are linked and pushed again.
- **After a move** (with or without a move call), one transaction locks the link rows and then the event rows (DATABASE.md 4.2), changes the event and exception links to the destination link, sets the master link's `base_remote_etag` to the returned etag and leaves its `base_revision`. It moves the exception outbox rows to the destination link; where an exception has a row on both links, they are first merged and the newest (`enqueued_at`) is kept, because of `UNIQUE (calendar_link_id, event_id)`. It removes the `MOVE` row (or the `DELETE` it was turned into during the call) and chooses the next operation from the event's **current** state, not from the state when the call started:

  | Event now | Next operation |
  |-----------|----------------|
  | deleted, or in a LOCAL calendar | `DELETE` on the link that now holds it (the destination of the completed move) |
  | in a calendar of another account | `DELETE` on that link, plus a create on the new link |
  | in another calendar of the same account | a new `MOVE` from that link |
  | otherwise | `UPSERT` on the destination |

- **Exceptions after a move.** The same transaction clears the destination link's `sync_token`. The full listing that follows reconciles every exception, including edits and cancellations made in Google while the `MOVE` was pending, through the normal rules of section 3.3: an exception with no local edit takes the Google change, and one with a local edit follows the conflict rule. A queued exception push that runs first gets 412 and is classified the same way.
- **404 or 410** from the move call: find the event again and reapply the table, after confirming that both calendars still exist (section 3.7). **412:** fetch the event, reapply the table and retry; after a few in one run, leave the row for the next run. Any other rejection makes the row `FAILED`.
- **Crash after Google moved, before the commit:** the next run, or the destination's pull (section 3.3 step 2), finds the event on the destination by its external id and adopts it. Nothing is created on the destination before this lookup.
- **Changes while a `MOVE` is pending** apply to the move's target and keep the one row. An edit is pushed by the UPSERT that follows. A deletion is handled by the table. A further move in the same account changes the destination, and moving back sets the destination to the source link; the table then moves the event only if it is not already there. A move to a LOCAL calendar or another account turns the row into a `DELETE` on the source link, with the same lookup first. Exception changes are queued on the destination (`DELETE` for a removed occurrence, `UPSERT` for a live one) and wait for the master.
- **Old link still `PENDING_CREATE`:** fetch by the chosen id first. If it is live, adopt it and then move it. If it is nowhere, record the id in `sync_abandoned_creates` for the source link, delete the link row and create on the destination with a new id; nothing is moved and no conflict is recorded. The same record is written whenever a move, a move to a LOCAL calendar or account, or a deletion gives up on a pending create or a series master id that returned 404 (DATABASE.md 4.3). With no event link at all, the outbox row is simply replaced by an `UPSERT` on the destination.

### 3.7 Failure, access and reauthorisation

| Error | Handling |
|-------|----------|
| Network error, timeout, 429, rate-limit 403, 5xx | Retry with capped exponential backoff. `last_sync_status = FAILED`. Local writes continue and queue in the outbox. |
| Expired or revoked credentials | Account `status = NEEDS_REAUTH`. The local calendar keeps working. The UI asks an adult to reconnect. |
| 409 on create, 412 on update or delete, 404 or 410 on an event, 410 on a list token | Handled in section 3.3. |
| Provider calendar gone | Link `status = PAUSED_REMOTE_GONE`, and an adult is asked what to do (the choices in section 3.6). Events are never tombstoned or recreated in bulk. |
| Any other rejection (bad request, permission denied) | Outbox row `state = 'FAILED'`, shown to an adult. It is not retried until the event is edited or an adult asks. |

- The provider access role is stored on the calendar link and refreshed on each run. A calendar with role `FREE_BUSY` or `READER` is read-only: HouseHub rejects local edits to its events (`CALENDAR_READ_ONLY`) and exposes a `readOnly` flag. The calendar's HouseHub name and colour are local and can still be changed. Pushes still queued when access is reduced become `FAILED`. A change of `access_role` bumps `calendars.revision`, so clients receive the new `readOnly` flag.
- A sync that cannot complete a listing is marked PARTIAL and retried. Partial results never delete local events.

## 4. Offline (ADR-013)

- The client keeps the last snapshot (`/calendar/snapshot`) and applies deltas (`/calendar/changes`). The snapshot window and the amount kept are Phase 6 decisions.
- When the server is unreachable, the calendar is shown read-only with a "last updated" time. Edit controls are disabled. Nothing is queued on the client in the first version.
- The server's outbox covers offline edits on the server side only.

## 5. Test plan

- Unit: the outcome table (DATABASE.md 4.6) and the move table (section 3.6), one test per row, plus the invariants in 4.7.
- Unit: recurrence expansion across daylight saving changes, all-day ranges, `EXDATE` and `RDATE` lines, and removed occurrences.
- Integration: sync engine against a fake provider that records calls, checks etags and can fail on demand, covering each outcome row, token expiry, a provider 410 for a stale token, a calendar that has gone, a read-only calendar, a non-retryable error, moves between calendars, series splits, and an exception that arrives before its master. Named cases:
  - Crash after create: the next run adopts the event; one event on each side.
  - Crash after recreate: the new id is adopted; no duplicate.
  - Edit during push: the newer edit is still pushed.
  - Remote edit between pull and push: 412, conflict recorded once, HouseHub's version pushed.
  - Crash mid-page: the old token is reused and replay changes nothing.
  - Deletion during a 410 gap: found by the sweep; a partial listing deletes nothing.
  - Purge with a removed (cancelled) occurrence: the occurrence does not come back.
  - Disconnect with "remove": zero provider delete calls, also with deletes waiting in the outbox.
  - Title edit on an event with guests: guests survive.
  - Zero-length event push: accepted and unchanged.
  - Delete, then 412 with identical synced fields: the DELETE is sent again with the new etag; no conflict row.
  - Delete, then a pull showing a new etag with identical synced fields: the deletion stays pending and is pushed; no conflict row.
  - Delete of a pending create, adopted from the provider with identical fields: DELETE is sent; nothing is recreated.
  - Delete of a pending create that is 404 or cancelled: tombstone kept, nothing sent.
  - Crash after a provider move: one event, on the destination. Move racing a move in the other direction: no deadlock.
  - Removing and then restoring one occurrence patches the same instance.
  - Series deleted in Google with one occurrence edited in HouseHub: a single event remains.
  - Delta pages: no revision is split, and a cursor below the purge floor gets `RESYNC_REQUIRED`.
  - A provider event returns with the same iCalUID and a new id: the tombstoned row is reused, not quarantined.
  - Remote restore of a single event after a HouseHub deletion: the event comes back; no DELETE is sent.
  - Remote restore of a single event after a Google deletion: the event comes back; no DELETE is sent.
  - Remote restore of a series with exceptions after a HouseHub deletion: master, edited exceptions and removed occurrences come back as on Google.
  - Remote restore of a series with exceptions after a Google deletion: the same result.
  - Remote restore of one occurrence removed in HouseHub: `occurrence_removed` is cleared; no DELETE is sent.
  - Remote restore of one occurrence cancelled in Google: `occurrence_removed` is cleared; no DELETE is sent.
  - Event deleted in HouseHub during the move call: DELETE on the destination.
  - Event moved to a LOCAL calendar during the move call: DELETE on the destination, and the links are removed.
  - Event moved to another account during the move call: DELETE on the destination and a create on the new link.
  - Event moved to a third calendar of the same account during the move call: a new MOVE from the destination.
  - Event edited during the move call: UPSERT on the destination.
  - Exception edited in Google during a series move: the edit is applied after the move.
  - Exception edited in HouseHub before and after a series move: one outbox row remains, with the newest edit, and it is pushed.
  - A move onto a tombstone with a pending delete is rejected with `MOVE_PENDING_DELETE`; onto a finished one it removes the row and a stale delta cursor gets `RESYNC_REQUIRED`.
  - `recreateSeries_masterEditedThenDeletedOnGoogle_keepsExceptions`: the master is edited in HouseHub, the series is deleted on Google, and it has one edited and one removed exception. Run once found by the pull and once by the sweep; both exceptions exist on the new series and in HouseHub.
  - `lateCreate_afterDelete_isDeletedNotImported`: a create lands after a 404 and a HouseHub deletion.
  - `lateCreate_afterSameAccountMove_isDeletedNotImported`: it lands on the source calendar after the event was created on the destination.
  - `lateCreate_afterMoveToLocal_isDeletedNotImported`.
  - `remoteMove_withUnpushedMasterEdit_keepsEdit` and `remoteMove_withUnpushedExceptionEdit_keepsEdit`.
  - `remoteRestore_staleListing_doesNotRestore`: a listed item that `getEvent` no longer shows live, or an exception whose master is not live, restores nothing.
  - An invitation to one occurrence of an unreadable series is imported as a single event.
  - A move between accounts whose create fails leaves the old copy in place.
  - Disconnect during a run: the run stops between items; one that does not stop gives `SYNC_RUN_ACTIVE` and changes nothing.
- Property-style test: random sequences of local and remote edits end in a state where both sides agree, and no edit is lost except where the HouseHub-wins rule applies.
- End-to-end (Phase 4 gate): connect, enable, edit on each side, and verify the result on both.

## 6. Acceptance criteria (Phase 4)

1. Every outcome row in DATABASE.md 4.6 and in the move table (section 3.6) has a passing automated test.
2. No event is deleted by a sync run except through a tombstone and the purge rule.
3. Disconnect never deletes provider events.
4. A calendar with no Google account works with no network access.
5. The Opus Code Reviewer has returned APPROVED or APPROVED WITH RECOMMENDATIONS (CODE_REVIEW_POLICY.md).
