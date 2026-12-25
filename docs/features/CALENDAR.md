# Calendar Feature Specification

*Status: Draft for review (Phase 1). Sync rules have been revised after several Opus reviews. The changes made for the last one (HH-0017) have not been rechecked, and an Opus recheck is required before Phase 4 implementation starts. Open items are in [DECISIONS.md](../architecture/DECISIONS.md).*

Scope: the household calendar (MASTER_PROMPT section 10), two-way Google Calendar sync (ADR-009, ADR-010, ADR-018), and the offline view (ADR-013). Data model: [DATABASE.md](../architecture/DATABASE.md) sections 3.5 and 4. Endpoints: [API.md](../architecture/API.md) section 3.3 and 3.4.

## 1. User-facing behaviour

- Views: day, week, month and agenda (MASTER_PROMPT section 10). Phase 4 builds them.
- Multiple calendars, each with a colour. Family member colours apply to events that name participants.
- Events have a title, timing (timed with zone, or all-day), location, description, category, participants, a hide-details choice (`details_hidden`, default off), status (CONFIRMED, TENTATIVE, CANCELLED) and completion.
- Recurrence: daily, weekly, monthly and yearly rules, with per-occurrence edits. The edit scope prompt is "This event", "This and following", "All events" (API.md 3.3).
- Conflict detection: overlapping timed events for the same participant are flagged in the UI. It is informational and never blocks a save.
- Drag and drop changes the time or date of an event or occurrence. It is an edit with the same scope rules. An event cannot be moved to another calendar in version one: a change of `calendarId` is rejected.
- Reminders, invitations, attachments and countdowns are later items (reminders via `notifications`, countdowns via `home`).

## 2. Local rules

- Event and calendar edits go through the calendar service in one transaction. The service locks the `sync_calendar_links` row, if the event is in the house calendar, and then the event row (lock order: DATABASE.md 4.2), sets `revision` (and `sync_revision` when a synced field changes, section 3.2), writes the outbox row if the change must reach Google, and writes `audit_log`.
- **Read-only series.** A series created in Google (`origin = 'GOOGLE'`) is read-only. Edit, delete and completion requests for the series or any occurrence return 403 `READ_ONLY_SERIES`. The one exception: an adult may change `details_hidden` on the series. That change stays in HouseHub and nothing is written to Google. Special Google event types (`read_only`, section 3.2) are rejected as read-only events.
- **Hidden details** (owner decision; open question O-6). The creator of an event can select "hide details" (`details_hidden`, off by default). Adult sessions always see the event in full; an adult session on a display counts only until its `adult_rights_until` (DATABASE.md 3.2). Every other caller receives the event as "Busy", and cannot edit, delete or complete it. The "Busy" form is an allow list: event id, calendar id, timing, `status`, `revision`, `deleted` (boolean), `occurrenceRemoved`, `occurrenceStart` and `isException`. It has no title, description, location, participants, external attendees or provider links. The last five fields are there so that a display can order changes and drop a deleted or removed event that it has cached. The flag changes nothing on Google, which always receives the full details because the house Google calendar is shared only with adults.
  - Changing the flag on a series master bumps `revision` on every exception in the same transaction, so that displays fetch them again.
  - A split made in HouseHub ("this and following") copies all HouseHub-only fields, including `details_hidden`, to the new master (section 3.5).
- **Time zones.** Every timed event keeps its own zone.
- Deleting an event or a whole series is a tombstone (`deleted_at`). The UI treats tombstones as deleted. Deleting one occurrence is not a tombstone: it writes a removed-occurrence exception (DATABASE.md 3.5).
- Recurring series are expanded for the requested window by the service, using the RRULE library chosen in Phase 2. Expansion is never stored.

## 3. Google sync

### 3.1 Scope

- HouseHub is the system of record. Every event lives in HouseHub's database, whether or not Google is connected.
- Google holds a synced copy of **one** house calendar on **one** household Google account. Adults get access to that Google calendar through Google's own sharing. The owner sets the sharing up in Google; HouseHub does not manage it.
- On connecting, the owner chooses that one Google calendar (provisional, open question O-26). It needs write or owner access. HouseHub creates the house calendar for it, and nothing is imported before the choice. Using another Google calendar means disconnecting first.
- Events in HouseHub's local calendars are not synced, and no sync rows are written for them.
- Google is optional. With no Google account, every calendar feature works and no sync tables are written. This is the default state of a new install.
- Direction depends on the event:

  | Event | Direction |
  |-------|-----------|
  | Single (not repeating) | both ways, HouseHub wins when both sides changed (section 3.4) |
  | Series created in HouseHub | to Google only |
  | Series created in Google | from Google only, read-only in HouseHub |

- Microsoft 365 and CalDAV are later (ADR-014, Phase 5). The adapter boundary below is designed so they can be added without changing the calendar model.

### 3.2 Adapter boundary and synced fields

The `calendar` module exposes a `SyncProvider` interface (Java): `listCalendars` (with access role), `listChanges` (from a sync token, page by page), `getEvent`, `findInstance` (by series and original start), `newEventId`, `createEvent` (with that id), `patchEvent` (with an etag), `deleteEvent` (with an etag), and `revokeAccess`. Each provider returns `RemoteEvent` objects with: remote id, iCalUID when available, etag, updated time, status, event kind, and a neutral representation of timing, recurrence and exceptions. The sync engine works only with the neutral form. Google specifics (sync tokens, 410 "full sync required", id format) stay inside the Google adapter.

**Synced fields.** Only these are read from and written to the provider. They are written only where the direction in section 3.1 allows it.

| HouseHub | Google | Notes |
|----------|--------|-------|
| `title` | `summary` | A missing title is stored as the placeholder "(No title)" with `title_is_placeholder`. The placeholder is never pushed, except inside the "Cancelled: " title below. Editing the title clears the flag. |
| `description` | `description` | |
| `location` | `location` | |
| `all_day`, `start_at`, `end_at`, `start_date`, `end_date`, `start_tz`, `end_tz` | `start`, `end` | Zero-length timed events are accepted and pushed as they are. |
| `recurrence_lines`, `original_start`, `original_start_date`, `occurrence_removed` | `recurrence`, `originalStartTime`, instance status | Section 3.5. |
| `status` | `status` | `CONFIRMED` and `TENTATIVE` map directly. `CANCELLED` is covered below. |
| `origin` | none | Part of the sync state: it selects the direction for a series. Set and changed only as in DATABASE.md 3.5, never sent to Google. |

Everything else is not synced. `category`, `completed_at`, participants, reminders and `details_hidden` are HouseHub-only and do not bump `sync_revision` (open question O-19). Guests, reminders, conference links, colours and any other Google data are never written.

- **Writes never erase other data.** An update uses patch semantics (or get, modify, update) with the etag, and sends only synced fields.
- **Cleared fields are explicit.** A patch sends an explicit null for a synced field that is empty in HouseHub (`description`, `location`, and `recurrence` when a series stops repeating). Every update of a non-repeating event (not an exception) also sends an explicit null `recurrence`, so a repeat added in Google is removed by HouseHub's push, because HouseHub wins. Test: a single event edited in HouseHub while Google adds a repeat ends up single on both sides. When it writes `start` and `end`, it also sends an explicit null for the unused member (`date` or `dateTime`, and `timeZone` for all-day), so that switching to or from all-day works.
- **Google visibility is not used.** HouseHub neither reads nor writes Google's `visibility`, so an update leaves it as it is. It does not set `details_hidden`.
- **External attendees** are read into `external_attendees_text`, shown with the description, and never pushed back (open question O-12).
- **User-set `CANCELLED`** (owner answer, open question O-20). A Google status of `cancelled` means deleted, so HouseHub never sends it for this. The event stays on Google with the prefix "Cancelled: " on its title. On pull, the prefix is stripped only from an event that is already `CANCELLED` locally; if the prefix has been removed on Google, the status returns to `CONFIRMED`. A `CANCELLED` event with a placeholder title is pushed as "Cancelled: (No title)"; stripping the prefix leaves the placeholder and keeps `title_is_placeholder`. When such an event stops being `CANCELLED`, an explicit empty `summary` is sent.
- **Deletion on Google is still a deletion.** This includes an event that someone takes out of the house calendar in Google.
- **No truncation.** A provider value that does not fit the column limits quarantines the event. HouseHub never shortens a value and pushes it.
- **Special Google event types** (provisional, open question O-21): `birthday`, `fromGmail`, `focusTime` and `outOfOffice` are imported with `read_only` set and are never pushed; `workingLocation` is skipped.

### 3.3 Sync algorithm

A run is triggered by a timer, by an outbox entry, or by a manual request.

**Preconditions and locking**

- The account is `ACTIVE` and the calendar link is `ACTIVE`.
- No stop is requested for the link (`stop_requested_at`, section 3.6). A run checks this between pages and between items, and stops as at its maximum run time.
- Only one run for the calendar link at a time, held by a PostgreSQL session-level advisory lock on the link. During a pull, "leaving" an item for later means writing it to `sync_quarantine`, or not saving the new `sync_token`. A run never skips an item and advances the cursor past it.
- **Connections.** A session-level lock keeps its database connection for the whole run, including provider calls. The run holds its lock on that connection and runs its short transactions on it. Provider calls have connect and read timeouts. A `finally` block releases the lock before the connection goes back to the pool; a broken connection is discarded, which makes PostgreSQL release it.
- **Limits.** A run has a maximum run time (default 10 minutes, configurable), checked between pages and between items. A run that reaches it stops, releases its lock and keeps the old `sync_token` unless the pull had finished. A full listing that cannot finish within the limit is recorded as `FAILED` and shown to an adult. The connection sets `lock_timeout` (default 5 seconds); a timeout rolls the step back and leaves the item for later. A run never sleeps for a retry backoff: it sets `next_attempt_at` and ends.
- No provider HTTP call is made inside a database transaction. Each step reads, commits, calls the provider, then opens a new transaction to record the result.
- A transaction that applies or records a change locks the `sync_calendar_links` row and then the event rows (`SELECT ... FOR UPDATE`, lock order in DATABASE.md 4.2), and evaluates `L` again inside that transaction. If the link no longer exists, or the event link now names another external id than the result being applied, the result is ignored.

**1. Pull**

1. With no `sync_token`, run a full listing, including deleted items, and set `last_full_sync_at`. Otherwise call the incremental list with the token. If the provider reports that the token is no longer valid (410), discard it and run a full listing.
2. Apply the pages in order. Series masters are applied before their exceptions. Replaying a page changes nothing: items are matched by external id and classified as in step 2.
3. An item that cannot be applied is written to `sync_quarantine` (link, external id, etag, error, attempts). Due quarantine rows are retried with `getEvent` on later runs. A retry that returns 404, 410 or cancelled (after confirming the calendar still exists) is classified like any other deletion; if there is nothing left to apply, the row is deleted.
4. **Deletion sweep, after a full listing only.** Once the complete listing has been received, fetch each event that was not in it, taking only `LINKED` rows with no `remote_deleted_at`. Before treating a 404 or 410 as a deletion, confirm that the calendar itself still exists (section 3.7). Classify each result like any other remote item. The sweep never runs on a partial listing.
5. **Commit point.** Save the new `sync_token` only after every page has been applied or quarantined, and after the sweep if there was one. A crash before that repeats the run from the old token. If the run itself cleared the token (after a restore or a repeat rule change), it stays cleared.

**2. Classify each remote item**

- **Abandoned ids come first**, before remote restore, adoption and import. If the item's id is in `sync_abandoned_creates` and `getEvent` shows it live, send `DELETE` with the fetched etag. It is never restored or imported. If the `DELETE` fails, quarantine the item (on 412, fetch and send again first). A cancelled result needs no call. The row is kept for the retention period (O-9), also after the `DELETE` succeeds. The one early removal: if an event link still carries the id (a deleted pending create), then after a successful `DELETE` or a cancelled result the link becomes `LINKED` with the fetched etag, keeps `remote_deleted_at`, and the row is removed, so that a later restore on Google works. When the row names an event (a recreated series), the successful `DELETE` also records `HOUSEHOLD_DELETE_WON`. An instance of an abandoned series is ignored, in the pull, the sweep and quarantine retries.
- Match on `external_event_id` first, **including `PENDING_CREATE` rows**, before creating anything. A matched pending row is adopted (below).
- **A matched series, or an instance of one, follows its origin** (section 3.5): a HouseHub-created series is overwritten, a Google-created series is applied. A provider series whose local row is still a single event is a repeat added in Google: it is classified as a single event, so the repeat can be applied once (section 3.5).
- **Then, for every matched item** (single event, series master or exception): restores and deletions are checked first. That is the remote restore test (the link has `remote_deleted_at` and the copy is live, DATABASE.md 4.6), then a deletion on either side. Only when the local row is live and the link has no `remote_deleted_at` is an etag equal to `base_remote_etag` a no-op.
- **A matched single event** that is not a no-op: compare the etag with `base_remote_etag` (R) and `sync_revision` with `base_revision` (L). If the two sides are equal (DATABASE.md 4.6), only advance the snapshots. If the local side is deleted and the provider copy is live, never take that shortcut. Otherwise apply the outcome table.
- **A cancelled or missing instance** is treated as a removed occurrence only after `getEvent` confirms that its series master is live on the provider. If it is not, the master is classified first and its outcome decides.
- **Before any remote restore**, `getEvent` confirms that the copy is live now; if it is not, the fetched result is classified instead. A series master is processed before its exceptions.
- **Classify the master first.** If the local master is deleted (including a series DELETE still waiting to push), its instances are ignored and the pending DELETE stands. If the local event is no longer a series, its instances are ignored. If HouseHub has a live exception with no link, the push records the conflict (section 3.5) rather than the pull. The "No match" bullets below never apply to an instance whose master is a HouseHub-created series.
- **An instance of a HouseHub-created series for which HouseHub has no exception row** (or only a tombstoned one): compare it with what the series gives for that original start. If the synced fields are equal, or the series has no such occurrence, do nothing. If the instance was edited or cancelled, record `HOUSEHOLD_EDIT_WON` or `REMOTE_RECREATED` on the master and restore it (section 3.5).
- No match, a cancelled occurrence of a known Google-created series: write a removed-occurrence exception. Any other unmatched cancelled item is ignored.
- No match, otherwise: create a local event in the house calendar with `origin = 'GOOGLE'`, keeping the provider's iCalUID, link it, and set the snapshots from this apply. If the house calendar already holds a row with that iCalUID and original start that has no link, or is tombstoned with `remote_deleted_at` on its link, reuse that row. The iCalUID is compared with both the row's `ical_uid` and its link's `external_ical_uid`, because Google's iCalUID for an event HouseHub created may differ from HouseHub's (to verify in the Phase 4 spike). On reuse, the row's link takes the new id and etag, is `LINKED` and loses `remote_deleted_at`. A deleted HouseHub-created series is not revived in this way: the new item is deleted on Google, as for any change to it.

**Applying** a remote change bumps `revision`, `sync_revision` and `version` and sets `base_revision` to the new `sync_revision`, in one transaction. When both sides changed, the pull records the conflict and leaves the push to step 3.

**Adopting a pending create** (from the pull, or after a 409 on create): fetch the event with that id.
- Local side deleted, provider copy live: mark `LINKED` with the fetched etag and `base_revision = 0`, and queue a `DELETE`.
- Local side deleted, provider copy 404 or cancelled: set `remote_deleted_at` and drop the outbox row. On 404 record the id in `sync_abandoned_creates`; on cancelled mark the link `LINKED` with the fetched etag. Never recreate it.
- Live on both sides, equal: mark `LINKED` with the fetched etag and the `sync_revision` that was compared.
- Live on both sides, different: mark `LINKED` with the fetched etag and `base_revision = 0`, so the local version is pushed, and record `HOUSEHOLD_EDIT_WON`. Nothing is recorded for an instance of a HouseHub-created series that still matches what the series gives for that occurrence: it has simply not been patched yet.
- Provider cancelled, local side live: for a single event, if `sync_revision` still equals the row's `base_revision`, apply it as a remote deletion; otherwise recreate with a new id. A HouseHub-created series is always recreated (section 3.5).

**3. Push**

For each due `PENDING` outbox row (series masters before their exceptions). There is never a row for a Google-created series.

- **Deleted before it reached the provider** (single events and series masters): with no link, drop the outbox row. With a `PENDING_CREATE` link, fetch by the chosen id. On 404 or cancelled, set `remote_deleted_at` and drop the row; a 404 also records the id in `sync_abandoned_creates`, and a cancelled result makes the link `LINKED` with the fetched etag. If it is live, send `DELETE` with the fetched etag. A tombstoned event is never created or recreated.
- **Create** (live single events and series masters with no link yet, or recreate; exceptions follow section 3.5): commit the link as `PENDING_CREATE` with a new id from `newEventId` (or reuse the id of an existing pending row that has no `remote_deleted_at`), then call `createEvent`. An abandoned id is never reused. A 409 for that id means it already exists: fetch and adopt. If that fetch finds nothing on this calendar, record the id in `sync_abandoned_creates` and take a new one.
- **Update and delete:** send `If-Match: base_remote_etag`.
- **On 412:** fetch the event, classify it again (step 2), record the conflict, and retry with the fetched etag. If the two sides are equal, or a DELETE finds the event cancelled, only advance the snapshots. A DELETE that finds the event live is never equal: unless it is a remote restore (DATABASE.md 4.6), refresh the etag and send the DELETE again, with a conflict row only if the synced fields differ. After a few 412s in one run, leave the row for the next run.
- **On 404 or 410:** first check that the calendar itself still exists (section 3.7). Then, for UPSERT the event was deleted on Google: recreate it (single event or HouseHub-created series), or restore the instance (an occurrence). For DELETE it is success.
- **On success:** in one transaction, set `base_revision` to the `sync_revision` read when the payload was built and `base_remote_etag` to the etag in the response (for DELETE, set `remote_deleted_at` and `base_revision` as in DATABASE.md 4.3, on the exception links too for a series). Delete the outbox row only if its `id` and `generation` still equal those read at send time; otherwise keep it so the newer change is pushed. The same test guards every removal of a row after a provider call, and setting a backoff or `FAILED` (DATABASE.md 4.4).

**4. Record.** Update `last_sync_at` and `last_sync_status` (`PARTIAL` if anything was quarantined or the listing was incomplete).

**Crash windows.** After a crashed create, the pending row finds the event (by 409 or by pull). After a crashed update, the next run sees a changed etag with equal fields and only advances the snapshots. After a crashed delete, both sides are deleted. If the user edited again between the crash and the next run, the fields differ and a conflict is recorded even though the remote change was HouseHub's own; the data is still correct. The Opus review checks these windows explicitly.

**Assumptions about Google, to verify in the Phase 4 spike** against a real test calendar. Until then the rules that depend on them are provisional.

- What a listing returns after a series is deleted, and after it is restored (master, exceptions, cancelled instances).
- What happens to exceptions, including cancelled ones, after the master's time or rule changes.
- Whether updates and deletes honour `If-Match`, for events and for instances.
- When a 409 is returned for a reused id (live, cancelled or purged events), and whether a create can land after a 404.
- Whether the recurrence lines Google returns match those sent, or need normalising so that equal series compare as equal.
- What "This and following" made in Google produces (ids and iCalUID of the new series).
- What an invitation to a single occurrence looks like (series id, iCalUID, whether the master is readable), and what arrives if the whole series is later shared.
- Whether Google's iCalUID for an event that HouseHub created equals HouseHub's `ical_uid`, and stays the same when the event comes back under a new id.
- Whether the new series from "This and following" can be tied to the old one (needed to carry `details_hidden` over).
- Whether patching a series master changes an instance that has its own override, including one that HouseHub restored. If it does not, later series edits would miss that occurrence, and section 3.5 must be revisited.

### 3.4 Conflict rule

Per ADR-010: when both sides of a single event changed since the last sync, HouseHub's copy wins. A HouseHub-created series always wins, because Google is only its copy. The HouseHub values of the synced fields overwrite the provider's; other provider data is left alone. The overwrite is recorded in `sync_conflicts` with a summary of the fields that differed, so the owner can see what changed. There is one record per link, event, local revision and remote etag, so retries do not repeat it. No conflict asks a person to choose, because the owner decided the rule.

A deletion against an edit follows the same rule (open questions O-10 and O-11, answered): a HouseHub deletion deletes the Google copy, and a HouseHub edit recreates an event that was deleted on Google.

### 3.5 Recurrence and exceptions

A series maps to one provider recurring event. The whole set of `RRULE`, `EXRULE`, `RDATE` and `EXDATE` lines is stored and sent as text lines. Its `origin` decides the direction. `origin` is set and changed only as in DATABASE.md 3.5.

**Starting and stopping a repeat**

- HouseHub adds a repeat: the series is HouseHub-created (a `GOOGLE` single event becomes `HOUSEHOLD`) and is pushed only.
- Google adds a repeat to a `HOUSEHOLD` single event: the repeat is applied once, under the single-event rules (if both sides changed since the last sync, HouseHub's version wins, with or without the repeat). The origin stays `HOUSEHOLD`, so the series is then pushed only.
- Google adds a repeat to a `GOOGLE` single event: it is now a Google-created series.
- A series stops repeating (in HouseHub for a HouseHub-created series, in Google for a Google-created one): all its exceptions are tombstoned, and their links and outbox rows are removed with no provider call. Removing the repeat of a HouseHub-created series in Google is a change like any other and is overwritten.

**Series created in HouseHub (to Google only)**

HouseHub is the master. Edits and deletes are made in HouseHub and pushed. Only the master and HouseHub's own exceptions are pushed, apart from restoring an occurrence that was changed in Google (below).

- A change made in Google to the master or to a linked exception is overwritten by the next push, which the pull queues at once. It is recorded as `HOUSEHOLD_EDIT_WON`, and a Google deletion that is undone as `REMOTE_RECREATED`. A series or occurrence deleted in HouseHub that Google still has, or restores, is deleted again, with `HOUSEHOLD_DELETE_WON` when the synced fields differ (table in DATABASE.md 4.6). When an overwrite changes the master's time or rule back, the series' exceptions are queued again.
- A Google edit or cancellation of an occurrence for which HouseHub has no exception is recorded and replaced; HouseHub's version is kept on Google (O-41). The pull writes a `sync_conflicts` row on the master, with the instance etag and original start in `summary` (`HOUSEHOLD_EDIT_WON`, or `REMOTE_RECREATED` for a cancellation), and queues the series push. A push of the master may not reset an instance, and there is no local row to queue, so the restore is also sent to the instance itself: after that transaction commits, patch the instance with the series' values for that occurrence (status `confirmed`) and the fetched etag. On 412, fetch and compare again. If the patch fails, quarantine the instance, so a retry compares and sends it again. No exception row or link is created.
- A series split in Google ("This and following") shortens the old series, which HouseHub restores, and adds a new series, which is imported as a Google-created one. The later occurrences then show twice until an adult deletes the new series in Google. If the old series is hidden, the new one is imported with `details_hidden` set, copied from the old one in the same transaction.
- **New local exception.** It is never created as a new provider event. Find the existing Google instance by series and original start (`findInstance`), commit its link as `PENDING_CREATE` with the instance id, then patch it with the fetched etag, or delete it for a removed occurrence. If the instance had already been changed or cancelled in Google, record the conflict in the transaction that commits the link.
- **Removing one occurrence** (`occurrence_removed = true`) queues a `DELETE` for the exception row, sent on the instance id. Success sets `remote_deleted_at` on its link.
- **Restoring an occurrence** queues an `UPSERT` that patches the existing instance with status `confirmed` and the fetched etag, and clears `remote_deleted_at`. It never creates a new provider event.
- **Order.** The master is pushed before its exceptions; an exception row waits while its master is pending or has an outbox row. If the master's row is `FAILED`, the exceptions waiting behind it are shown to an adult with it.
- **Queuing a series' exceptions again** (after a master time or rule change, a split or a recreation) uses one rule for each exception row: nothing if it is tombstoned; otherwise `DELETE` if `occurrence_removed` is true; otherwise `UPSERT`. An `UPSERT` is never queued for a removed occurrence, because on an existing instance it means a restore.
- **Master time or rule changes** (provisional, open question O-23): exceptions whose original start still occurs are kept. An edited exception whose original start no longer occurs is dropped as Google does: tombstoned, with its link and outbox row removed and no provider call. Removed-occurrence rows are kept and matched against the new series, so after an "All events" time change the deleted occurrences reappear at the new time.
- **Splitting a series** ("this and following") ends the old master's rule and creates a new master with its own `ical_uid` and `origin = 'HOUSEHOLD'`, in one transaction. The new master gets a copy of every HouseHub-only field of the old one (category, completion, participants, reminders and `details_hidden`). Exceptions from the split point onward are moved to the new master: `series_master_id` and `ical_uid` change, the original start shifts by the same amount as the series, and their old links are removed. They are queued by the rule above after the new master.
- **Recreating a master** (the series was deleted on Google, however that is found). One transaction:
  1. commits the master link as `PENDING_CREATE` with a new `external_event_id` (obtained before the transaction), clears `remote_deleted_at`, sets `base_revision` to the current `sync_revision`, records the old id in `sync_abandoned_creates` with the event's id, queues the master's `UPSERT` and records `REMOTE_RECREATED`;
  2. removes all the series' exception links and their outbox rows;
  3. queues the exceptions by the rule above. They wait for the master and are then linked as new local exceptions.

  Because the old id is abandoned, an old series that later comes back on Google is deleted there instead of being imported a second time, and a `HOUSEHOLD_DELETE_WON` record is written (open question O-35).
- **Deleting a series** tombstones the master and its exceptions and removes the exceptions' outbox rows. Only the master is deleted on the provider; when that succeeds (or the master is already gone), the exception links get `remote_deleted_at` too.

**Recreating a single event** (deleted on Google while edited in HouseHub) commits the new id and records the old one in `sync_abandoned_creates` in the same transaction.

**Series created in Google (from Google only)**

The series is read-only in HouseHub (section 2), so no occurrence can be edited here and there is never a local change to merge. HouseHub never pushes it. An adult may change `details_hidden`, which is HouseHub-only.

When "This and following" done in Google splits a hidden series, the new series is imported with `details_hidden` set, copied from the old series. *Provisional, pending the Phase 4 spike.* If the link to the old series cannot be established, the new series is imported hidden and an adult is told, so hidden details never show in full by accident.

- Changes to the master and to instances are pulled. A cancelled instance becomes a removed occurrence: the local row copies the title from the master, takes its timing from the original start and the master's duration, and sets `occurrence_removed`. A restored instance clears it.
- A change to the master's time or rule tombstones the exceptions whose original start no longer occurs and clears the `sync_token`, so a full listing brings back what Google has.
- A deletion in Google tombstones the master and its exceptions, and sets `remote_deleted_at` on their links.
- A restore in Google restores the master after `getEvent` confirms it, and clears the `sync_token`, so a full listing brings back the exceptions. A cancelled instance in that listing becomes a removed occurrence again.
- **Exception before master** (for example, on an earlier page): fetch and apply the master first. If that fails, quarantine the exception. A live occurrence whose master is not readable, with no local series for it (an invitation to one occurrence), is imported as a single event with a new HouseHub `ical_uid` (open question O-36). A cancelled instance of such a series is ignored.

### 3.6 Disconnect

**Disconnect** is the only operation that removes the calendar link. It asks the owner to choose, with no default (provisional):

1. **Keep** the events in HouseHub. The house calendar becomes a local calendar (`source` LOCAL), `read_only` is cleared and every series gets `origin = 'HOUSEHOLD'`, so all of them can be edited. `revision` is bumped on the calendar and on every event changed, so that clients fetch them again. Connecting the same Google calendar again would create duplicates, and the UI warns of this.
2. **Remove** the events from HouseHub (tombstones and purge). The warning says that changes not yet sent to Google, failed changes and quarantined changes are lost.

It runs in this order:

1. Ask a running sync to stop: in a short transaction, set `stop_requested_at` on the link. A run checks it between items (section 3.3), and no new run starts while it is set. Wait up to 60 seconds for the link lock. If the run has not stopped by then, clear the signal and answer with the retryable error 409 `SYNC_RUN_ACTIVE`; nothing is changed. A signal older than 5 minutes is left over from a crash and is ignored. Take the link lock.
2. In one transaction, with the link row locked `FOR UPDATE`: apply the chosen option, with no outbox writes, then remove the outbox rows and the calendar link, which removes its event links, quarantine, conflicts and abandoned ids.
3. After the commit, call `revokeAccess` and delete the account and its tokens. The deletion goes ahead even if `revokeAccess` fails; the owner is then told to remove HouseHub's access in the Google account.

Neither choice ever sends a delete to the provider, including deletes that were still waiting in the outbox.

### 3.7 Failure, access and reauthorisation

| Error | Handling |
|-------|----------|
| Network error, timeout, 429, rate-limit 403, 5xx | Retry with capped exponential backoff. `last_sync_status = FAILED`. Local writes continue and queue in the outbox. |
| Expired or revoked credentials | Account `status = NEEDS_REAUTH`. HouseHub's calendar keeps working. The UI asks an adult to reconnect. |
| 409 on create, 412 on update or delete, 404 or 410 on an event, 410 on a list token | Handled in section 3.3. |
| Provider calendar gone | Link `status = PAUSED_REMOTE_GONE`, and an adult is asked to check again or disconnect (section 3.6). Events are never tombstoned or recreated in bulk. |
| Any other rejection (bad request, permission denied, including lost write access) | Outbox row `state = 'FAILED'`, shown to an adult. It is not retried until the event is edited or an adult asks. |

A sync that cannot complete a listing is marked PARTIAL and retried. Partial results never delete local events.

## 4. Offline (ADR-013)

- The client keeps the last snapshot (`/calendar/snapshot`) and applies deltas (`/calendar/changes`). The snapshot window and the amount kept are Phase 6 decisions.
- When the server is unreachable, the calendar is shown read-only with a "last updated" time. Edit controls are disabled. Nothing is queued on the client in the first version.
- The server's outbox covers offline edits on the server side only.

## 5. Test plan

- Unit: the outcome tables in DATABASE.md 4.6, one test per row, plus the invariants in 4.7.
- Unit: recurrence expansion across daylight saving changes, all-day ranges, `EXDATE` and `RDATE` lines, and removed occurrences.
- Integration: the sync engine against a fake provider that records calls, checks etags and can fail on demand. It covers every outcome row, token expiry, a provider 410 for a stale token, a calendar that has gone, a non-retryable error, series splits, and an exception that arrives before its master. Named cases:

  **Single events, two-way**
  - Changed only in HouseHub: pushed. Changed only in Google: applied. Neither records a conflict.
  - Changed on both sides: HouseHub's version is pushed and `HOUSEHOLD_EDIT_WON` is recorded once.
  - Deleted in HouseHub, unchanged in Google: deleted in Google. Deleted in Google, unchanged in HouseHub: tombstoned.
  - Deleted in HouseHub, edited in Google: deleted, `HOUSEHOLD_DELETE_WON`. Edited in HouseHub, deleted in Google: recreated with a new id, `REMOTE_RECREATED`.
  - Remote edit between pull and push: 412, conflict recorded once, HouseHub's version pushed.
  - Edit during push: the newer edit is still pushed.

  **Series**
  - A HouseHub-created series with an edited and a removed occurrence is pushed; the exceptions reach the existing instances.
  - A Google edit of that series is overwritten by the next push and `HOUSEHOLD_EDIT_WON` is recorded. A Google deletion of it: recreated, with both exceptions.
  - `unlinkedOccurrence_googleEdit_recordedAndRestored`: an edit and a cancellation of an occurrence with no HouseHub exception each write one conflict on the master and are restored on Google; replaying the page, or a full listing afterwards, records nothing more. A failed restore is quarantined and retried.
  - A repeat added by HouseHub to a Google-made single event makes it `HOUSEHOLD` and pushed only. A repeat added in Google to a HouseHub event is applied once, the origin stays `HOUSEHOLD`, and later Google changes to the series are overwritten.
  - A series that stops repeating (a HouseHub series in HouseHub, a Google series in Google): every exception is tombstoned and no exception call is made.
  - A Google-created series is pulled with its edited and cancelled instances. A later Google change is applied, and a Google deletion removes it.
  - `googleSeries_editDeleteComplete_return403`: edit, delete and completion each return 403 `READ_ONLY_SERIES`, and the provider receives no call.

  **Failure and recovery**
  - `lateCreate_afterDelete_isDeletedNotImported`: a create lands after a 404 and a HouseHub deletion.
  - Crash after create: the next run adopts the event; one event on each side. Crash after recreate: the new id is adopted; no duplicate.
  - Crash mid-page: the old token is reused and replay changes nothing.
  - Deletion during a 410 gap: found by the sweep; a partial listing deletes nothing.
  - Delete, then 412 or a pull with identical synced fields: the DELETE is sent again with the new etag; no conflict row.
  - Delete of a pending create that is live: DELETE is sent; one that is 404 or cancelled: tombstone kept, nothing sent.
  - Restore after deletion (single event; Google-created series, master first): the item comes back only after `getEvent` confirms it. `remoteRestore_staleListing_doesNotRestore`: a listed item that `getEvent` no longer shows live, or an exception whose master is not live, restores nothing.
  - A provider event returns with the same iCalUID and a new id: the tombstoned row is reused.

  **Outbox, etags and adoption**
  - An edit, or a retry request, made while a push is in flight raises `generation`: the success, backoff or `FAILED` result of the older send leaves the row in place.
  - An unchanged etag does nothing only for a live row whose link has no `remote_deleted_at`: a deleted single event, series master or exception with the same etag is still deleted on Google, and a restore is still seen.
  - Adopting a pending create with different content records `HOUSEHOLD_EDIT_WON`; adopting an unpatched instance does not.

  **Disconnect**
  - Disconnect with "keep" and with "remove": zero provider delete calls, also with deletes waiting in the outbox. After "keep", a former Google series can be edited and `revision` is higher. A failing `revokeAccess` still deletes the account.
  - Disconnect during a run: the run stops between items; one that does not stop gives `SYNC_RUN_ACTIVE` and changes nothing.
  - A request that changes `calendarId` is rejected.

  **Fields**
  - "Cancelled: " round trip: cancel, push, pull, then uncancel; the prefix is never stored on a cancelled event or doubled. A title that starts with the prefix on an event that is not cancelled is left alone.
  - An event with `details_hidden` is "Busy" to a display, on every read and write response, and in full to an adult session. An adult session on a display gets "Busy" after `adult_rights_until`.
  - Hiding a series master bumps `revision` on its exceptions, and the delta sends them as "Busy".
  - The "Busy" form holds only the allow-listed fields, and is enough to drop a deleted event and a removed occurrence from a display's cache.
  - A HouseHub split keeps `details_hidden` and the other HouseHub-only fields. A Google split of a hidden series imports the new series hidden.
  - An adult can change `details_hidden` on a Google-made series, with no provider call; every other change to it returns 403.
  - Google receives the full details of a hidden event.
  - A title edit on an event with guests: guests survive. A zero-length event is pushed unchanged.
  - A change to completion, category or participants queues no push.

- Delta pages: no revision is split, and a cursor below the purge floor gets `RESYNC_REQUIRED`. A purge does not bring back a removed occurrence.
- Property-style test: random sequences of local and remote edits to single events end with both sides agreeing, and no edit is lost except where the HouseHub-wins rule applies.
- End-to-end (Phase 4 gate): connect, choose the calendar, edit on each side, and verify the result on both.

## 6. Acceptance criteria (Phase 4)

1. Every outcome row in DATABASE.md 4.6 has a passing automated test.
2. No event is deleted by a sync run except through a tombstone and the purge rule.
3. Disconnect never deletes provider events.
4. A calendar with no Google account works with no network access.
5. The Opus Code Reviewer has returned APPROVED or APPROVED WITH RECOMMENDATIONS (CODE_REVIEW_POLICY.md).
