# HouseHub Database Design

*Status: Draft for review (Phase 1). The sync sections went through several Opus reviews. The changes made for the last one (HH-0017) have not been rechecked, and an Opus recheck is required before Phase 4 implementation starts. Open items are in [DECISIONS.md](DECISIONS.md), section "Open questions".*

This document defines the PostgreSQL schema for HouseHub's first version. Calendar and Google sync are specified in full because they carry the most risk. Other modules are specified at table level and are refined when their phase starts.

Inputs: ADR-001 (modular monolith), ADR-008 (accounts), ADR-009 and ADR-010 (two-way Google sync, HouseHub wins only when both sides changed), ADR-013 (offline is read-only), ADR-017 (PIN scope), ADR-018 (sync built right after the core calendar). Schema changes are delivered as Flyway migrations (ARCHITECTURE.md section 2). Versions are not yet fixed (ADR-019, open question O-2).

## 1. Conventions

| Topic | Convention |
|-------|-----------|
| Engine | PostgreSQL (version pending O-2). Uses built-in `uuidv7()` for primary keys (PostgreSQL 18 or later). |
| Naming | `snake_case`, plural table names, `id` as primary key, `<entity>_id` for foreign keys. |
| Time | `timestamptz` in UTC for every instant. Timed events also store their IANA zone (`start_tz`). All-day events store a `date`. |
| Enumerations | `text` with a `CHECK` constraint, not PostgreSQL `ENUM` types. Adding a value is then a simple migration. |
| Foreign keys | Explicit on references that follow the module dependency direction (MODULES.md). Deletes use `RESTRICT` by default; `CASCADE` only for owned child rows (for example, participants of an event). Exception: `core` depends on nothing, so ids held in `core` tables (`household_id`, account, device and entity ids) are plain `uuid` columns with no foreign key (section 3.4). `sessions.device_id` is also plain, because `auth` does not depend on `devices` (section 3.2). |
| Indexes | On every foreign key (a unique constraint that leads with the column counts) and every query path named in API.md. |
| Concurrency | `version integer` (optimistic locking, `If-Match` in the API) on user-edited rows. Calendar rows also carry `revision bigint` for change delivery, and events carry `sync_revision` for sync (section 4.2). |
| Soft delete | Calendar events and sync-relevant rows use a tombstone (`deleted_at`). Other rows are hard-deleted and recorded in `audit_log`. |
| Secrets | Passwords, PINs and device tokens are stored only as hashes (Argon2id for passwords and PINs, SHA-256 for random tokens). Integration credentials are encrypted at the application layer with AES-256-GCM (section 3.6). |
| Households | Each installation holds one household. Tables still carry `household_id`, so the schema does not need rework if that changes. |

## 2. Table ownership by module

Each table has one owning module (MODULES.md). Other modules read through that module's service, never by querying its tables.

| Module | Tables |
|--------|--------|
| `household` | `households`, `family_members` |
| `auth` | `user_accounts`, `sessions`, `password_reset_tokens` (later) |
| `devices` | `devices`, `device_pairing_codes`, `parent_pins`, `pin_unlocks` |
| `core` | `storage_files`, `audit_log`, `idempotency_keys` |
| `calendar` | `calendars`, `calendar_events`, `calendar_event_participants`, `calendar_revision_counters`, `sync_accounts`, `sync_oauth_states`, `sync_calendar_links`, `sync_event_links`, `sync_abandoned_creates`, `sync_outbox`, `sync_quarantine`, `sync_conflicts` |
| `tasks` | `task_definitions`, `task_completions`, `reward_items`, `reward_ledger`, `reward_redemptions` |
| `planning` | `shopping_lists`, `shopping_items`, `pantry_items`, `recipes`, `recipe_ingredients`, `meal_plan_entries` |
| `media` | `albums`, `album_photos` (`storage_files` holds the image) |
| `home` | `countdowns`, `announcements`, `household_notes` |
| `notifications` | `notifications` |

## 3. Core tables

### 3.1 Household and members

```sql
CREATE TABLE households (
  id          uuid PRIMARY KEY DEFAULT uuidv7(),
  name        text NOT NULL CHECK (length(name) BETWEEN 1 AND 100),
  time_zone   text NOT NULL,                       -- IANA zone, default for new events
  created_at  timestamptz NOT NULL DEFAULT now(),
  updated_at  timestamptz NOT NULL DEFAULT now(),
  version     integer NOT NULL DEFAULT 0
);

CREATE TABLE family_members (
  id              uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id    uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  display_name    text NOT NULL CHECK (length(display_name) BETWEEN 1 AND 60),
  kind            text NOT NULL CHECK (kind IN ('ADULT', 'CHILD')),
  colour          text NOT NULL CHECK (colour ~ '^#[0-9A-Fa-f]{6}$'),
  avatar_file_id  uuid,                            -- FK added in 3.4, after storage_files exists
  active          boolean NOT NULL DEFAULT true,
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  version         integer NOT NULL DEFAULT 0
);
CREATE INDEX family_members_household_idx ON family_members (household_id);
CREATE INDEX family_members_avatar_idx ON family_members (avatar_file_id);
```

The member's `avatar_file_id` is the picture a child taps on the wall display to pick their profile (UI_ARCHITECTURE.md). A member need not have a login. Children are `kind = 'CHILD'` with no `user_accounts` row (ADR-008). Adults have one `user_accounts` row. Role permissions beyond ADR-008 are open (O-1); the `kind` column is the only role information until O-1 is answered.

### 3.2 Accounts and sessions (`auth`)

```sql
CREATE TABLE user_accounts (
  id                uuid PRIMARY KEY DEFAULT uuidv7(),
  member_id         uuid NOT NULL UNIQUE REFERENCES family_members(id) ON DELETE RESTRICT,
  username          text NOT NULL CHECK (username ~ '^[a-z0-9._-]{3,40}$'),
  password_hash     text NOT NULL,                 -- Argon2id, encoded with parameters
  is_admin          boolean NOT NULL DEFAULT false, -- admin: network settings and device provisioning (O-1)
  enabled           boolean NOT NULL DEFAULT true,
  failed_logins     integer NOT NULL DEFAULT 0,
  locked_until      timestamptz,
  last_login_at     timestamptz,
  created_at        timestamptz NOT NULL DEFAULT now(),
  updated_at        timestamptz NOT NULL DEFAULT now(),
  version           integer NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX user_accounts_username_idx ON user_accounts (lower(username));
-- The member behind an account must be ADULT: enforced in the auth service and
-- by a check in the same migration (see 3.2 note below).

CREATE TABLE sessions (
  id           uuid PRIMARY KEY DEFAULT uuidv7(),
  account_id   uuid NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
  token_hash   bytea NOT NULL UNIQUE,              -- SHA-256 of the session token
  created_at   timestamptz NOT NULL DEFAULT now(),
  last_seen_at timestamptz NOT NULL DEFAULT now(),
  expires_at   timestamptz NOT NULL,
  revoked_at   timestamptz,
  user_agent   text,
  device_id    uuid,                               -- display the sign-in was made on; no FK (auth does not depend on devices)
  adult_rights_until timestamptz,                  -- adult rights on that display end here
  CHECK ((device_id IS NULL) = (adult_rights_until IS NULL))
);
CREATE INDEX sessions_account_idx ON sessions (account_id) WHERE revoked_at IS NULL;
```

Note: "adults only have accounts" is enforced by a deferred constraint trigger on `user_accounts` (V2 migration). It does not yet cover a member whose `kind` changes to CHILD while an account exists; that needs a second trigger or a service check before member editing ships. Session lifetime is an open choice (O-7).

Adult sessions on a wall display (O-34, answered): a sign-in made on a paired display stores that device in `device_id` and sets `adult_rights_until` to 10 minutes after sign-in (length: O-7). The time is not extended by activity. After it, the session has the display's rights only, including the "Busy" form of hidden events, until the adult signs in again. A sign-in on an adult's own device leaves both columns NULL.

### 3.3 Devices and the wall display PIN (`devices`)

```sql
CREATE TABLE devices (
  id            uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id  uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  name          text NOT NULL CHECK (length(name) BETWEEN 1 AND 60),
  kind          text NOT NULL CHECK (kind IN ('DISPLAY', 'BROWSER', 'ADMIN_CONSOLE')),
  token_hash    bytea NOT NULL UNIQUE,              -- SHA-256 of the device token
  config        jsonb NOT NULL DEFAULT '{}',        -- orientation, screensaver, layout
  last_seen_at  timestamptz,
  revoked_at    timestamptz,
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now(),
  version       integer NOT NULL DEFAULT 0
);

CREATE INDEX devices_household_idx ON devices (household_id);

CREATE TABLE device_pairing_codes (                 -- a device row is created only when a code is exchanged
  id                    uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id          uuid NOT NULL REFERENCES households(id) ON DELETE CASCADE,
  code_hash             bytea NOT NULL UNIQUE,      -- SHA-256 of the pairing code
  device_name           text NOT NULL CHECK (length(device_name) BETWEEN 1 AND 60),
  device_kind           text NOT NULL CHECK (device_kind IN ('DISPLAY', 'BROWSER', 'ADMIN_CONSOLE')),
  created_by_account_id uuid NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
  created_at            timestamptz NOT NULL DEFAULT now(),
  expires_at            timestamptz NOT NULL,       -- lifetime: open question O-24
  used_at               timestamptz,                -- single use
  device_id             uuid REFERENCES devices(id) ON DELETE CASCADE
);
CREATE INDEX device_pairing_codes_household_idx ON device_pairing_codes (household_id);
CREATE INDEX device_pairing_codes_account_idx ON device_pairing_codes (created_by_account_id);
CREATE INDEX device_pairing_codes_device_idx ON device_pairing_codes (device_id);

CREATE TABLE parent_pins (                          -- one PIN per parent (adult account)
  account_id      uuid PRIMARY KEY REFERENCES user_accounts(id) ON DELETE CASCADE,
  household_id    uuid NOT NULL REFERENCES households(id) ON DELETE CASCADE,
  pin_hash        text NOT NULL,                    -- Argon2id of the 4-digit PIN
  failed_attempts integer NOT NULL DEFAULT 0,       -- this parent's wrong PINs only
  locked_until    timestamptz,
  updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX parent_pins_household_idx ON parent_pins (household_id);

CREATE TABLE pin_unlocks (                          -- short-lived grant per display, by one parent
  id          uuid PRIMARY KEY DEFAULT uuidv7(),
  device_id   uuid NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
  account_id  uuid NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
  expires_at  timestamptz NOT NULL,
  created_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX pin_unlocks_device_idx ON pin_unlocks (device_id, expires_at);
CREATE INDEX pin_unlocks_account_idx ON pin_unlocks (account_id);
```

ADR-017 and ADR-026: each parent has their own PIN. A display unlocks with one parent's PIN, and that unlock gates adding and editing events and tasks on the display. Checking off a chore never needs it. Scope rules are in API.md section 3.2. The unlock length is open (O-7).

A pairing code is consumed with one statement (`UPDATE ... SET used_at = now() WHERE code_hash = ? AND used_at IS NULL AND expires_at > now() RETURNING ...`) in the transaction that creates the device row, so it works once. Attempts are rate limited. `devices.token_hash` stays `NOT NULL` because no device row exists while pairing is pending.

### 3.4 Files, audit and idempotency (`core`)

`core` depends on nothing (MODULES.md), so its tables hold ids of households, accounts and devices as plain `uuid` columns with no foreign key. The services that write them validate the ids. This also avoids a foreign-key cycle among `family_members`, `storage_files` and `user_accounts`. The one foreign key between these tables, `family_members.avatar_file_id`, points from `household` into `core` and is added here.

```sql
CREATE TABLE storage_files (
  id             uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id   uuid NOT NULL,                   -- plain id, no FK (core depends on nothing)
  relative_path  text NOT NULL UNIQUE,            -- under storage/, never a client-supplied path
  original_name  text NOT NULL CHECK (length(original_name) <= 255),
  mime_type      text NOT NULL,                   -- detected from content, not the extension
  byte_size      bigint NOT NULL CHECK (byte_size >= 0),
  sha256         bytea NOT NULL,
  uploaded_by_account_id uuid,                    -- plain id, no FK
  created_at     timestamptz NOT NULL DEFAULT now(),
  deleted_at     timestamptz
);
CREATE INDEX storage_files_sha_idx ON storage_files (sha256);

ALTER TABLE family_members
  ADD CONSTRAINT family_members_avatar_fk
  FOREIGN KEY (avatar_file_id) REFERENCES storage_files(id) ON DELETE SET NULL;

CREATE TABLE audit_log (
  id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  household_id  uuid NOT NULL,                    -- plain id, no FK
  occurred_at   timestamptz NOT NULL DEFAULT now(),
  actor_type    text NOT NULL CHECK (actor_type IN ('ACCOUNT', 'MEMBER', 'DEVICE', 'SYSTEM', 'SYNC')),
  actor_id      uuid,
  action        text NOT NULL,                    -- for example 'calendar_event.update'
  entity_type   text NOT NULL,
  entity_id     uuid,
  details       jsonb NOT NULL DEFAULT '{}'
);
CREATE INDEX audit_log_entity_idx ON audit_log (entity_type, entity_id, occurred_at);

CREATE TABLE idempotency_keys (
  id              uuid PRIMARY KEY DEFAULT uuidv7(),
  principal_type  text NOT NULL CHECK (principal_type IN ('ACCOUNT', 'DEVICE')),
  principal_id    uuid NOT NULL,                  -- plain id, no FK
  key_hash        bytea NOT NULL,                 -- SHA-256 of the Idempotency-Key header
  request_hash    bytea NOT NULL,                 -- method, path and body; a reused key with another request is refused
  response_status integer,                        -- NULL while the first request is still running
  response_body   jsonb,
  created_at      timestamptz NOT NULL DEFAULT now(),
  expires_at      timestamptz NOT NULL,           -- 24 hours, as in API.md section 1
  UNIQUE (principal_type, principal_id, key_hash)
);
CREATE INDEX idempotency_keys_expiry_idx ON idempotency_keys (expires_at);
```

`audit_log` is append-only. The database has two roles: an owner role that runs migrations and owns the tables, and a separate application role that the backend connects as. The application role gets only `SELECT` and `INSERT` on `audit_log`; because it does not own the table, it cannot grant itself more. Audit details never contain passwords, PINs, tokens or integration credentials.

A purge job removes expired rows from `idempotency_keys`, `device_pairing_codes` and `sync_oauth_states`, and `sync_abandoned_creates` rows older than the retention period (O-9).

### 3.5 Calendar (`calendar`)

```sql
CREATE TABLE calendar_revision_counters (          -- one row per household (section 4.2)
  household_id  uuid PRIMARY KEY REFERENCES households(id) ON DELETE CASCADE,
  value         bigint NOT NULL,
  purge_floor   bigint NOT NULL DEFAULT 0          -- highest revision removed by the purge job (section 4.5)
);

CREATE TABLE calendars (
  id              uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id    uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  name            text NOT NULL CHECK (length(name) BETWEEN 1 AND 100),
  colour          text NOT NULL CHECK (colour ~ '^#[0-9A-Fa-f]{6}$'),
  owner_member_id uuid REFERENCES family_members(id) ON DELETE SET NULL,  -- NULL = household calendar
  source          text NOT NULL DEFAULT 'LOCAL' CHECK (source IN ('LOCAL', 'GOOGLE')),
  revision        bigint NOT NULL,                 -- from the household counter; no default
  created_at      timestamptz NOT NULL DEFAULT now(),
  updated_at      timestamptz NOT NULL DEFAULT now(),
  deleted_at      timestamptz,
  version         integer NOT NULL DEFAULT 0
);
CREATE INDEX calendars_household_idx ON calendars (household_id, revision);
CREATE INDEX calendars_owner_idx ON calendars (owner_member_id);
CREATE UNIQUE INDEX calendars_house_idx ON calendars (household_id)  -- one synced house calendar (v1)
  WHERE source = 'GOOGLE' AND deleted_at IS NULL;

CREATE TABLE calendar_events (
  id                 uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id       uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  calendar_id        uuid NOT NULL REFERENCES calendars(id) ON DELETE RESTRICT,
  ical_uid           text NOT NULL,               -- RFC 5545 UID; a series and its exceptions share it
  title              text NOT NULL CHECK (length(title) BETWEEN 1 AND 1024),
  title_is_placeholder boolean NOT NULL DEFAULT false,  -- provider sent no title; never pushed back
  description        text CHECK (length(description) <= 65536),
  external_attendees_text text,                   -- from the provider, read-only, never pushed (O-12)
  location           text CHECK (length(location) <= 1024),
  category           text,
  details_hidden     boolean NOT NULL DEFAULT false,  -- "Busy" to callers who are not adult sessions
  origin             text CHECK (origin IN ('HOUSEHOLD', 'GOOGLE')),  -- see "Origin" below; NULL on exceptions
  status             text NOT NULL DEFAULT 'CONFIRMED'
                       CHECK (status IN ('CONFIRMED', 'TENTATIVE', 'CANCELLED')),
  read_only          boolean NOT NULL DEFAULT false,  -- special provider event types (O-21)
  completed_at       timestamptz,                 -- event completion (MASTER_PROMPT section 10)
  -- timing: exactly one of the two forms
  all_day            boolean NOT NULL,
  start_at           timestamptz,
  end_at             timestamptz,                 -- may equal start_at (zero length)
  start_tz           text,
  end_tz             text,
  start_date         date,
  end_date           date,                        -- exclusive, as in RFC 5545
  CHECK (
    (all_day AND start_date IS NOT NULL AND end_date IS NOT NULL AND end_date > start_date
       AND start_at IS NULL AND end_at IS NULL AND start_tz IS NULL AND end_tz IS NULL)
    OR
    (NOT all_day AND start_at IS NOT NULL AND end_at IS NOT NULL AND end_at >= start_at
       AND start_tz IS NOT NULL AND end_tz IS NOT NULL AND start_date IS NULL AND end_date IS NULL)
  ),
  -- recurrence: a series master has recurrence lines; an exception points at its master
  recurrence_lines   text[] CHECK (cardinality(recurrence_lines) > 0),  -- RRULE, EXRULE, RDATE, EXDATE; master only
  series_master_id   uuid,                        -- composite FK below
  original_start     timestamptz,                 -- RECURRENCE-ID for an exception of a timed series
  original_start_date date,                       -- RECURRENCE-ID for an exception of an all-day series
  occurrence_removed boolean NOT NULL DEFAULT false,  -- this occurrence does not happen (not a tombstone)
  CHECK (NOT (recurrence_lines IS NOT NULL AND series_master_id IS NOT NULL)),
  CHECK ((origin IS NOT NULL) = (series_master_id IS NULL)),  -- required on masters and single events
  CHECK (num_nonnulls(original_start, original_start_date)
           = CASE WHEN series_master_id IS NULL THEN 0 ELSE 1 END),
  CHECK (NOT occurrence_removed OR (series_master_id IS NOT NULL AND status = 'CANCELLED')),
  sequence           integer NOT NULL DEFAULT 0,  -- iCalendar SEQUENCE; bumped on material change
  created_by_member_id uuid REFERENCES family_members(id) ON DELETE SET NULL,
  updated_by_member_id uuid REFERENCES family_members(id) ON DELETE SET NULL,
  revision           bigint NOT NULL,             -- last change of any kind (section 4.2)
  sync_revision      bigint NOT NULL,             -- last change of a synced field (section 4.2)
  created_at         timestamptz NOT NULL DEFAULT now(),
  updated_at         timestamptz NOT NULL DEFAULT now(),
  deleted_at         timestamptz,                 -- tombstone; see section 4.5
  version            integer NOT NULL DEFAULT 0,
  CONSTRAINT calendar_events_occurrence_key
    UNIQUE NULLS NOT DISTINCT (calendar_id, ical_uid, original_start, original_start_date),
  CONSTRAINT calendar_events_id_calendar_key UNIQUE (id, calendar_id),
  -- an exception is always in its master's calendar; checked at commit
  CONSTRAINT calendar_events_master_fk
    FOREIGN KEY (series_master_id, calendar_id) REFERENCES calendar_events (id, calendar_id)
    ON DELETE RESTRICT DEFERRABLE INITIALLY DEFERRED
);
CREATE INDEX calendar_events_window_idx ON calendar_events (calendar_id, start_at, end_at) WHERE deleted_at IS NULL;
CREATE INDEX calendar_events_dates_idx  ON calendar_events (calendar_id, start_date, end_date) WHERE deleted_at IS NULL;
CREATE INDEX calendar_events_recurring_idx ON calendar_events (calendar_id)
  WHERE recurrence_lines IS NOT NULL AND deleted_at IS NULL;
CREATE INDEX calendar_events_master_idx ON calendar_events (series_master_id) WHERE series_master_id IS NOT NULL;
CREATE INDEX calendar_events_revision_idx ON calendar_events (household_id, revision);
CREATE INDEX calendar_events_created_by_idx ON calendar_events (created_by_member_id);
CREATE INDEX calendar_events_updated_by_idx ON calendar_events (updated_by_member_id);
```

Notes on the calendar model:

- **Recurrence.** A series is one master row with `recurrence_lines`, the complete set of `RRULE`, `EXRULE`, `RDATE` and `EXDATE` lines as text. Each edited or removed occurrence is one exception row that points at the master through `series_master_id`, with `original_start` (or `original_start_date`, matching the master's form) identifying the occurrence it replaces. Occurrences are expanded in the service for a requested window and are not stored.
- **Removed occurrences.** Removing one occurrence writes an exception row with `status = 'CANCELLED'`, `occurrence_removed = true` and `deleted_at` NULL. Expansion suppresses it. It is durable and, while the series repeats, is purged only together with its master; otherwise the occurrence would come back. A user can also mark one occurrence `CANCELLED` without removing it (`occurrence_removed = false`); it still shows. When a series stops repeating, all its exceptions, removed occurrences included, are tombstoned (CALENDAR.md section 3.5).
- **Origin.** `origin` decides the sync direction of a series (section 4.1). Exceptions have none and follow their master. It is set when the row is created: `HOUSEHOLD` for an event created in HouseHub (including the new master of a HouseHub split), `GOOGLE` for one imported from Google. After that it changes in only two cases:
  1. HouseHub adds a repeat to a `GOOGLE` single event, which becomes `HOUSEHOLD`.
  2. Disconnecting with "keep" sets every series to `HOUSEHOLD` (CALENDAR.md section 3.6).

  A repeat added in Google does not change it. A `HOUSEHOLD` event keeps `HOUSEHOLD`: the repeat is applied once, and the series is then pushed only. A series with `origin = 'GOOGLE'` is read-only in HouseHub, except for `details_hidden`.
- **Hidden details.** `details_hidden` is set by the event's creator. An adult may also change it on a Google-created series; that change stays in HouseHub and nothing is written to Google. When it is true, callers without adult rights get the "Busy" form (CALENDAR.md section 2). An occurrence is hidden if its own row or its master has the flag. It does not affect what is pushed to Google.
  - Changing it on a master bumps `revision` on every exception of the series in the same transaction, so that each one is sent again in the delta.
  - A split made in HouseHub copies every HouseHub-only field to the new master, `details_hidden` included.
  - When "This and following" done in Google splits a hidden series, the imported new series takes `details_hidden` from the old one (CALENDAR.md section 3.5). Provisional: if the old series cannot be linked, the new one is imported hidden and an adult is told.
- **Uniqueness.** `calendar_events_occurrence_key` allows one master or single event per `ical_uid` in a calendar, and one exception per occurrence. A new exception for an occurrence that already has a tombstoned row revives that row. A provider item that returns under a new id with the same `ical_uid` also reuses its tombstoned row (CALENDAR.md section 3.3).
- **Same calendar.** `calendar_events_master_fk` keeps every exception in its master's calendar. An event's `calendar_id` never changes in version one; a request to change it is rejected.
- **Time zones.** Timed events store UTC instants plus their zones (`start_tz`, `end_tz`) so recurrences keep local wall-clock time across daylight saving changes. O-8 asks whether one household zone is enough.
- **Text limits.** The column limits are wider than the limits for text typed in HouseHub, so that provider text fits. A provider value that still does not fit is quarantined (section 4.4). It is never truncated.
- **Calendar deletion.** A calendar is a tombstone while any event or sync link refers to it. The house calendar (`source = 'GOOGLE'`) cannot be deleted while linked; disconnecting is the only way to remove the link ([features/CALENDAR.md](../features/CALENDAR.md) section 3.6).

```sql
CREATE TABLE calendar_event_participants (
  event_id   uuid NOT NULL REFERENCES calendar_events(id) ON DELETE CASCADE,
  member_id  uuid NOT NULL REFERENCES family_members(id) ON DELETE CASCADE,
  role       text NOT NULL DEFAULT 'ATTENDEE' CHECK (role IN ('ATTENDEE', 'ORGANISER', 'ASSIGNEE')),
  PRIMARY KEY (event_id, member_id)
);
CREATE INDEX calendar_event_participants_member_idx ON calendar_event_participants (member_id);
```

Participants are family members. External attendees exist only as provider text in `external_attendees_text`, shown with the description, in the first version (open question O-12).

### 3.6 Sync accounts (`calendar`, sync adapters)

```sql
CREATE TABLE sync_accounts (
  id                    uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id          uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  provider              text NOT NULL CHECK (provider IN ('GOOGLE')),   -- later: 'MICROSOFT', 'CALDAV'
  provider_account_id   text NOT NULL,            -- provider's stable subject id, not the email address
  display_label         text NOT NULL,
  credentials_encrypted bytea NOT NULL,           -- OAuth tokens, AES-256-GCM (nonce stored with the ciphertext)
  credentials_key_id    text NOT NULL,            -- which key version encrypted the blob
  status                text NOT NULL DEFAULT 'ACTIVE'
                          CHECK (status IN ('ACTIVE', 'NEEDS_REAUTH')),  -- NEEDS_REAUTH: credentials expired or revoked
  created_at            timestamptz NOT NULL DEFAULT now(),
  updated_at            timestamptz NOT NULL DEFAULT now(),
  version               integer NOT NULL DEFAULT 0,
  UNIQUE (household_id)                           -- one household Google account (v1)
);

CREATE TABLE sync_oauth_states (
  state_hash              bytea PRIMARY KEY,       -- SHA-256 of the OAuth state parameter
  account_id              uuid NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,  -- who started the flow
  provider                text NOT NULL CHECK (provider IN ('GOOGLE')),
  cookie_hash             bytea NOT NULL,          -- SHA-256 of the browser-binding cookie (API.md section 2)
  code_verifier_encrypted bytea NOT NULL,          -- PKCE verifier; must be read back, so encrypted, not hashed
  key_id                  text NOT NULL,
  created_at              timestamptz NOT NULL DEFAULT now(),
  expires_at              timestamptz NOT NULL,    -- lifetime: open question O-24
  used_at                 timestamptz              -- single use
);
CREATE INDEX sync_oauth_states_account_idx ON sync_oauth_states (account_id);
```

Credentials are encrypted with AES-256-GCM before they reach the database and are never returned by the API. The key is held outside the database; key storage and rotation are designed in Phase 4, and `credentials_key_id` makes rotation possible.

The OAuth callback consumes a state row once (`used_at IS NULL AND expires_at > now()`), and only if the hash of the browser-binding cookie equals `cookie_hash`. It then checks again that the account is still enabled and its member is still an adult, and stores the connection for that account.

### 3.7 Financial, planning and other modules (outline)

These tables are fixed at table level here and get full specs in `features/` when their phase starts.

| Table | Key columns | Notes |
|-------|-------------|-------|
| `task_definitions` | `id`, `household_id`, `title`, `instructions`, `priority` (LOW/NORMAL/HIGH), `recurrence_rule`, `assignee_member_id`, `points`, `requires_approval`, `active`, `version` | Recurrence reuses the calendar RRULE handling. |
| `task_completions` | `id`, `task_definition_id`, `member_id`, `completed_at`, `status` (PENDING_APPROVAL/APPROVED/REJECTED), `approved_by_account_id`, `points_awarded` | Approval needs an adult account (ADR-008). |
| `reward_items` | `id`, `household_id`, `name`, `cost_points`, `active`, `version` | |
| `reward_ledger` | `id` (identity), `household_id`, `member_id`, `delta_points`, `reason` (TASK/REDEMPTION/ADJUSTMENT), `source_id`, `created_at` | Append-only. A balance is the sum of the ledger, never stored and edited. |
| `reward_redemptions` | `id`, `member_id`, `reward_item_id`, `status` (PENDING/APPROVED/DENIED/CANCELLED), `requested_at`, `decided_by_account_id`, `decided_at` | Parent approval is required (ADR-008). |
| `shopping_lists`, `shopping_items` | `name`; `name`, `quantity numeric`, `unit`, `category`, `checked_at`, `source` (MANUAL/RECIPE/FREQUENT), `match_key` | `match_key` is the normalised name used for duplicate detection. |
| `pantry_items` | `name`, `quantity`, `unit`, `low_stock_threshold` | |
| `recipes`, `recipe_ingredients` | `title`, `instructions`; `recipe_id`, `name`, `quantity`, `unit` | |
| `meal_plan_entries` | `date`, `slot` (BREAKFAST/LUNCH/DINNER/SNACK), `recipe_id` or `free_text` | Exactly one of recipe or text. |
| `albums`, `album_photos` | `name`; `album_id`, `file_id`, `position`, `caption` | Image bytes live in `storage_files`. |
| `countdowns` | `title`, `target_date`, `calendar_event_id` (nullable) | |
| `announcements`, `household_notes` | `title`, `body`, `starts_on`, `ends_on`, `pinned` | |
| `notifications` | `recipient_member_id`, `kind`, `payload jsonb`, `scheduled_for`, `delivered_at`, `read_at` | Written by `notifications` only, on request from other modules. |

## 4. Calendar sync design (Google, one house calendar)

This section is the data-integrity core of the first version. The Opus review (CODE_REVIEW_POLICY.md) covers it. The algorithm and its test cases are in [features/CALENDAR.md](../features/CALENDAR.md).

### 4.1 Rule

HouseHub is the system of record. Google holds a synced copy of one house calendar on one household Google account. Adults reach that calendar through Google's own sharing, which the owner sets up in Google.

- **Single events** sync both ways under ADR-010: when an event changed on **both** sides since the last sync, HouseHub's copy wins. Otherwise the change or deletion made on one side carries across to the other.
- **Series created in HouseHub** (`origin = 'HOUSEHOLD'`) are pushed only. HouseHub is their master, and a change made to them in Google is overwritten.
- **Series created in Google** (`origin = 'GOOGLE'`) are pulled only. They are read-only in HouseHub, and HouseHub never pushes to them.

To apply these rules, each synced event remembers **what both sides looked like at the last successful sync**. That is the job of the tables below.

### 4.2 Revisions and locks

- Each household has one change counter, `calendar_revision_counters`. A write transaction takes the next number with `INSERT ... ON CONFLICT (household_id) DO UPDATE SET value = calendar_revision_counters.value + 1 RETURNING value`. The row lock is held until commit, so numbers become visible in order and a delta reader cannot skip a change that commits late. A sequence would not give this.
- `calendars.revision` and `calendar_events.revision` record the last change of any kind. They order WebSocket notices and offline delta requests.
- `calendar_events.sync_revision` takes the same new number, but only when a synced field changes (CALENDAR.md section 3.2), or the event is deleted or restored. A change to a HouseHub-only field (completion, category, participants, reminders, `details_hidden`) does not touch it.
- A local change is detected by `calendar_events.sync_revision > sync_event_links.base_revision`.
- Every change of `revision` reaches displays through the delta, also for hidden events. The "Busy" form therefore carries `revision`, `deleted`, `occurrenceRemoved`, `occurrenceStart` and `isException` (CALENDAR.md section 2); without them a display could not drop a deleted or removed event that it has cached.
- Every write, including applying a remote change, also increments `version`.
- Lock order, to avoid deadlocks: the calendar link advisory lock (held by a sync run and by disconnect, CALENDAR.md section 3.3), then the `sync_calendar_links` row, then `calendar_events` rows in ascending id, then the counter row. A transaction that writes an outbox or event link row locks the link row first (`FOR KEY SHARE` is enough, also for user edits); a transaction that removes the link locks its row `FOR UPDATE`.

### 4.3 Sync link tables

```sql
CREATE TABLE sync_calendar_links (                 -- the one synced house calendar
  id                       uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id             uuid NOT NULL UNIQUE REFERENCES households(id) ON DELETE RESTRICT,  -- one link in v1
  sync_account_id          uuid NOT NULL UNIQUE REFERENCES sync_accounts(id) ON DELETE CASCADE,
  calendar_id              uuid NOT NULL UNIQUE REFERENCES calendars(id) ON DELETE RESTRICT,
  external_calendar_id     text NOT NULL,
  status                   text NOT NULL DEFAULT 'ACTIVE'
                             CHECK (status IN ('ACTIVE', 'PAUSED_REMOTE_GONE')),
  sync_token               text,                  -- provider incremental cursor; NULL = full sync needed
  last_full_sync_at        timestamptz,
  last_sync_at             timestamptz,
  last_sync_status         text CHECK (last_sync_status IN ('OK', 'PARTIAL', 'FAILED')),
  last_error               text,                  -- sanitised; never includes tokens
  stop_requested_at        timestamptz,           -- disconnect asks a run to stop
  created_at               timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE sync_event_links (
  id                  uuid PRIMARY KEY DEFAULT uuidv7(),
  calendar_link_id    uuid NOT NULL REFERENCES sync_calendar_links(id) ON DELETE CASCADE,
  event_id            uuid NOT NULL UNIQUE REFERENCES calendar_events(id) ON DELETE CASCADE,
  state               text NOT NULL CHECK (state IN ('PENDING_CREATE', 'LINKED')),
  external_event_id   text NOT NULL,             -- provider event id; chosen by HouseHub for its own creates
  external_ical_uid   text,                      -- provider iCalUID, when present
  base_revision       bigint,                    -- sync_revision that both sides last agreed on
  base_remote_etag    text,                      -- provider version at that point
  remote_updated_at   timestamptz,               -- provider's updated time at that point
  last_synced_at      timestamptz,
  remote_deleted_at   timestamptz,               -- set when the provider copy is confirmed deleted
  CHECK (state = 'PENDING_CREATE'
         OR (base_revision IS NOT NULL AND base_remote_etag IS NOT NULL AND last_synced_at IS NOT NULL)),
  UNIQUE (calendar_link_id, external_event_id)
);

CREATE TABLE sync_abandoned_creates (              -- provider ids HouseHub gave up on; a late create may still land
  calendar_link_id    uuid REFERENCES sync_calendar_links(id) ON DELETE CASCADE,
  external_event_id   text,                       -- single event or series master id, never an occurrence instance id
  event_id            uuid REFERENCES calendar_events(id) ON DELETE SET NULL,  -- recreated series only
  abandoned_at        timestamptz NOT NULL,
  PRIMARY KEY (calendar_link_id, external_event_id)
);
CREATE INDEX sync_abandoned_creates_event_idx ON sync_abandoned_creates (event_id);
```

- `sync_abandoned_creates` remembers ids that may still appear on the provider after HouseHub stopped tracking them. A row is written when HouseHub gives up on a `PENDING_CREATE` id or a series master id that returned 404 (a deletion, or a new id), and for the old id whenever a single event or a series master is recreated (for a series, with `event_id`, so that deleting a restored old copy can be recorded as a conflict). Giving up means that the link takes another id, or that a pending create is settled as deleted. Applying a remote deletion to a `LINKED` row, or a `DELETE` of one, keeps the link and writes no row, so remote restore still works. An abandoned id is never reused, restored or imported: a live match is deleted on the provider (CALENDAR.md section 3.3). Rows are kept for the retention period (O-9), also after that deletion; otherwise an old series restored on Google could have its instances linked again to the recreated series' exceptions by iCalUID and original start. A row is removed early only when an event link still carries the id (a deleted pending create), so that a later restore works; instances of that series are still ignored for the rest of the run.
- For a locally deleted event, a `PENDING_CREATE` id that returns cancelled, or is found live and then deleted by HouseHub, existed on the provider. Its link becomes `LINKED` with the fetched etag (setting `base_revision` and `last_synced_at`), and no new abandoned row is written for it.
- `base_revision` and `base_remote_etag` are the two snapshots that make the rules work. How they are set:
  - **After a push:** `base_revision` is the `sync_revision` read when the payload was built, not the value at the time the response arrives. An edit made during the push therefore still counts as a local change. `base_remote_etag` is the etag in the provider's response.
  - **After applying a pulled change:** `base_revision` is the `sync_revision` assigned by that apply, and `base_remote_etag` is the etag that was applied.
  - **Refreshing only the etag:** when HouseHub's state must still be sent (a pending deletion, or an overwrite of a Google change to a HouseHub series), `base_remote_etag` takes the fetched etag and `base_revision` stays. The outbox row holds the pending work (section 4.6).
- **Creating on the provider.** HouseHub chooses the provider event id and commits the link row as `PENDING_CREATE` before it calls the provider. A crash at any point then leaves a row that names the event that may exist remotely. `base_revision` is set when the pending id is committed and is not moved while the row is pending. Recreating a single event or a series master uses a new id, committed the same way first: the existing link row returns to `PENDING_CREATE` with the new `external_event_id`, and `remote_deleted_at` is cleared. Recreating a series master also removes all the series' exception links and queues its exceptions again, in the same transaction (CALENDAR.md section 3.5). A single occurrence is never recreated; its existing provider instance is restored.
- A deleted event is never created or recreated on the provider.
- Whenever `remote_deleted_at` is set, `base_revision` is set in the same transaction to the event's current `sync_revision`. This includes every exception link of a deleted series. The one exception: if the event was restored in HouseHub while the DELETE was in flight, `base_revision` takes the `sync_revision` that was pushed, so the restore still counts as a local change.
- A link stays after a deletion, with `remote_deleted_at` set, until the event is purged. A restored provider event then finds its local row (remote restore, section 4.6).
- An event with no link is not on Google. Events in HouseHub's local calendars never have one.

### 4.4 Outbox, quarantine and conflicts

```sql
CREATE TABLE sync_outbox (
  id               uuid PRIMARY KEY DEFAULT uuidv7(),
  household_id     uuid NOT NULL REFERENCES households(id) ON DELETE RESTRICT,
  calendar_link_id uuid NOT NULL REFERENCES sync_calendar_links(id) ON DELETE CASCADE,
  event_id         uuid NOT NULL UNIQUE REFERENCES calendar_events(id) ON DELETE CASCADE,  -- one per event; newest wins
  operation        text NOT NULL CHECK (operation IN ('UPSERT', 'DELETE')),
  state            text NOT NULL DEFAULT 'PENDING' CHECK (state IN ('PENDING', 'FAILED')),
  generation       bigint NOT NULL DEFAULT 1,     -- incremented by every enqueue
  enqueued_at      timestamptz NOT NULL DEFAULT now(),
  attempts         integer NOT NULL DEFAULT 0,
  next_attempt_at  timestamptz NOT NULL DEFAULT now(),
  last_error       text
);
CREATE INDEX sync_outbox_due_idx ON sync_outbox (next_attempt_at) WHERE state = 'PENDING';
CREATE INDEX sync_outbox_link_idx ON sync_outbox (calendar_link_id);
CREATE INDEX sync_outbox_household_idx ON sync_outbox (household_id);

CREATE TABLE sync_quarantine (                    -- remote changes that could not be applied
  id                uuid PRIMARY KEY DEFAULT uuidv7(),
  calendar_link_id  uuid NOT NULL REFERENCES sync_calendar_links(id) ON DELETE CASCADE,
  external_event_id text NOT NULL,
  external_etag     text,
  error             text NOT NULL,                -- sanitised
  attempts          integer NOT NULL DEFAULT 1,
  first_seen_at     timestamptz NOT NULL DEFAULT now(),
  next_attempt_at   timestamptz NOT NULL DEFAULT now(),
  UNIQUE (calendar_link_id, external_event_id)
);

CREATE TABLE sync_conflicts (
  id                uuid PRIMARY KEY DEFAULT uuidv7(),
  event_id          uuid NOT NULL REFERENCES calendar_events(id) ON DELETE CASCADE,
  calendar_link_id  uuid NOT NULL REFERENCES sync_calendar_links(id) ON DELETE CASCADE,
  detected_at       timestamptz NOT NULL DEFAULT now(),
  local_revision    bigint NOT NULL,              -- the event's sync_revision
  remote_etag       text,                         -- NULL when the provider copy is gone without an etag
  outcome           text NOT NULL CHECK (outcome IN
                      ('HOUSEHOLD_EDIT_WON', 'HOUSEHOLD_DELETE_WON', 'REMOTE_RECREATED')),
  summary           jsonb NOT NULL DEFAULT '{}',  -- changed fields on each side, for the history view
  UNIQUE NULLS NOT DISTINCT (calendar_link_id, event_id, local_revision, remote_etag)
);
CREATE INDEX sync_conflicts_event_idx ON sync_conflicts (event_id);
```

- `sync_outbox` is the transactional outbox of local changes waiting to be pushed. It is written in the same transaction as the local change, so no change is lost on a crash. There is one row per event. Every enqueue on an existing row (a new change, or a retry asked for by an edit or an adult) replaces its operation, sets it back to `PENDING` and due, and increments `generation`. A sender reads the row's `id` and `generation` with the payload. When the call returns, it deletes the row, or sets a backoff or `FAILED`, only if both are still the same; otherwise the row is left as it is for the next push. The link snapshots are recorded either way. A retryable failure backs off (`next_attempt_at`). A non-retryable one sets `state = 'FAILED'`, is shown to an adult, and returns to `PENDING` when the event is edited again or an adult asks for a retry.
- `sync_quarantine` lets the sync cursor advance past a change that cannot be applied without losing it. Each run retries the due rows and deletes a row once it applies.
- `sync_conflicts` records each time HouseHub's copy overrode Google's, so the owner can see what was overridden. For an occurrence with no HouseHub exception, the row is on the series master: `local_revision` is the master's `sync_revision`, `remote_etag` is the instance's etag, and `summary` holds that etag and the occurrence's original start. It is kept for the retention period in O-9, and is removed earlier if the calendar link is removed.

### 4.5 Tombstones and purge

- Local deletions set `deleted_at` and bump `revision` and `sync_revision`. Remote deletions are applied as local tombstones (section 4.6), except that a removed occurrence of a live series is stored as `occurrence_removed`.
- "Confirmed deleted on the provider" is stored as `sync_event_links.remote_deleted_at`: set when a DELETE push succeeds, when a remote deletion is applied, or when a pending create is found to have nothing on the provider. Deleting a series, from either side, also sets it on every exception link of the series.
- A tombstone has **nothing left to push** when it has no outbox row, and its link, if it has one, has `remote_deleted_at` set.
- The purge job removes an event and its link row only when the tombstone is older than the retention period (O-9) and has nothing left to push.
- Every transaction that hard-deletes an event or calendar row raises `calendar_revision_counters.purge_floor` in that transaction to at least the highest `revision` among the rows it removes. A delta request from below the floor gets `RESYNC_REQUIRED` (API.md section 3.3), because the client may never have seen a removed tombstone.
- A series is purged as a whole: exceptions first, then the master. A removed occurrence (`occurrence_removed`) is never purged while its series repeats; only one tombstoned because the series stopped repeating (section 3.5) is purged like any other tombstone.
- For the implementer: a delta or snapshot read takes `purge_floor`, the counter value and the rows from one `REPEATABLE READ` transaction. Otherwise a purge that commits between those reads could remove a tombstone the client has not seen without triggering `RESYNC_REQUIRED`.

### 4.6 Sync outcomes by case

Let `L` = local changed since last sync (`sync_revision > base_revision`), and `R` = remote changed since last sync (`etag ≠ base_remote_etag`, or the provider copy is gone).

A side is **deleted** when:
- locally, the event has `deleted_at` set or `occurrence_removed = true`;
- on the provider, the event is not found (404 or 410) or is cancelled.

The sides are **equal** when both are deleted, or both are live with the same normalised synced fields. Then only the snapshots advance and no conflict is recorded. This covers a crash after a successful write. A deleted local side and a live provider copy are never equal, even if their synced fields match. The check against `sync_abandoned_creates` comes before every case below.

**Order of tests** (single events, series masters and exceptions). Restores and deletions are checked first. An unchanged etag means "nothing to do" only when the local side is live (not deleted, as defined above) and the link has no `remote_deleted_at`.

**Single events** (two-way). The remote restore test comes before the etag no-op, the equality test and the adoption of a pending create: if the link has `remote_deleted_at` set and `getEvent` confirms that the provider copy is live now, the provider restored the event after its deletion was complete, no matter which side had deleted it.

| Local | Remote | Outcome |
|-------|--------|---------|
| unchanged | unchanged | nothing |
| changed | unchanged | push the local change (UPSERT or DELETE) |
| unchanged | changed | apply the remote change (or tombstone, if remote was deleted) |
| edited | edited | HouseHub wins: push local state, record `HOUSEHOLD_EDIT_WON` |
| deleted, `remote_deleted_at` NULL | edited | HouseHub wins: refresh the etag, `DELETE` with it, record `HOUSEHOLD_DELETE_WON` only if the etag had changed and the synced fields differ |
| edited | deleted | HouseHub wins: recreate on the provider with a new id, record `REMOTE_RECREATED` |
| deleted | deleted | set `remote_deleted_at` and `base_revision` (section 4.3), keep the tombstone until purge |
| deleted, `remote_deleted_at` set, or live and restored here | live again | remote restore (below) |

A remote restore of an event that is deleted in HouseHub, or has no local change since (`L` false), applies the provider state, clears `deleted_at` and `remote_deleted_at`, marks the link `LINKED`, sets both snapshots as for any applied change and removes the event's outbox row. No conflict is recorded. If the event is live in HouseHub and `L` is true (it was also restored here), both sides changed: clear `remote_deleted_at`, set `base_remote_etag` to the fetched etag, mark the link `LINKED` (setting `last_synced_at`), keep `base_revision`, push HouseHub's values, and record `HOUSEHOLD_EDIT_WON` if the synced fields differ.

**Series created in HouseHub** (push only). Nothing is applied from Google. A difference found by a pull, a sweep or a push is overwritten:

| HouseHub series or exception | Found on Google | Outcome |
|------------------------------|-----------------|---------|
| live, any local state | equal | advance the snapshots |
| live, changed only here | unchanged | push |
| live | master or a linked exception edited | refresh the etag, queue `UPSERT`, record `HOUSEHOLD_EDIT_WON` |
| live | master deleted | recreate with a new id and queue the exceptions again, record `REMOTE_RECREATED` (CALENDAR.md section 3.5) |
| live, edited occurrence | that instance cancelled | restore the instance, record `REMOTE_RECREATED` |
| deleted or occurrence removed | live, or live again | `DELETE`, record `HOUSEHOLD_DELETE_WON` if the etag had changed and the synced fields differ |
| deleted or occurrence removed | deleted | set `remote_deleted_at` |
| live, no exception row for the occurrence | that instance edited (differs from what the series gives) | record `HOUSEHOLD_EDIT_WON` on the master and restore HouseHub's version with the series push (CALENDAR.md section 3.5) |
| live, no exception row for the occurrence | that instance cancelled | record `REMOTE_RECREATED` on the master and restore the instance in the same way |
| master deleted in HouseHub, series DELETE pending | any instance | ignore; the pending DELETE stands (CALENDAR.md section 3.3) |
| master is now a single event in HouseHub | any instance | ignore; no series rules apply (CALENDAR.md section 3.3) |

**Series created in Google** (pull only). HouseHub cannot have a local change, so every Google change, deletion, cancelled instance and restore is applied, and no conflict is recorded. A cancelled instance becomes a removed occurrence. A deleted master tombstones the master and its exceptions. A restore is applied only after `getEvent` confirms that the copy is live, the master before its exceptions.

A pending create that is adopted and found live on both sides with different content records `HOUSEHOLD_EDIT_WON` (CALENDAR.md section 3.3).

After each operation the snapshots are set as in section 4.3.

### 4.7 Invariants

1. A link's `base_revision` and `base_remote_etag` change together, in one transaction with any local change they describe. The only exceptions are the etag refreshes in section 4.3 and a remote restore of an event that HouseHub has also restored and changed (section 4.6).
2. A remote change is never pushed back as a local change. Applying it bumps `revision`, `sync_revision` and `version` (so other devices see it) and sets `base_revision` to the new `sync_revision` in the same transaction.
3. Direction follows origin. HouseHub never creates, updates or deletes a Google-created series or any instance of it, and never applies a Google change to a HouseHub-created series.
4. There is one calendar link per household, and at most one event link and one outbox row per event.
5. No provider HTTP call is made inside a database transaction. A provider event that HouseHub creates has its link committed before the call, and every provider update and delete sends `If-Match`.
6. A locally deleted event is never created, recreated or restored on the provider. An id in `sync_abandoned_creates` is never reused, restored or imported; its row is removed early only as section 4.3 describes.
7. A sync run never hard-deletes an event row. A `sync_token` is saved only after every page has been applied or quarantined.
8. A cancelled or missing instance is a removed occurrence only if its series master is live on the provider, and nothing is restored until `getEvent` confirms that it is live.

## 5. Offline support (ADR-013)

The server does not store offline copies. The client keeps the last calendar snapshot it received and shows it read-only when the server cannot be reached. The delta endpoint (API.md) returns events with `revision > n`, so a reconnecting client catches up without a full reload. Tombstones are included in the delta until purge, so clients remove deleted events. Removed occurrences are included as exception rows, so clients suppress them. Hidden events carry the same deletion and removal markers in their "Busy" form (section 4.2).

## 6. Authorisation (blocked on O-1)

No grants for household roles are designed yet. The only database grant fixed so far is the one on `audit_log` (section 3.4). Role permissions beyond ADR-008 and ADR-017 are needed first (O-1). The proposal in API.md section 6 becomes the basis for those grants once O-1 is answered.

## 7. Migrations and tests

- One Flyway migration per schema change, numbered `V<n>__<description>.sql`, with a rollback note where data is involved.
- Migration tests run against an empty database and a database with seed data (Phase 2).
- Constraint tests cover: timing check (including zero length), recurrence exception rules, the `NULLS NOT DISTINCT` keys, pending-link nullability, outbox uniqueness, single use of pairing codes and OAuth states, and that `audit_log` rejects UPDATE and DELETE from the application role.
- Sync tests cover every row of the table in section 4.6, plus the invariants in 4.7 (Phase 4 gate).
- Constraint tests also cover the `sync_abandoned_creates` primary key, cascade and `event_id` set-null, and `calendar_events_master_fk`: an exception in another calendar is rejected.
- Constraint tests also cover the `sessions` check that `device_id` and `adult_rights_until` are set together.
