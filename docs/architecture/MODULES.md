# HouseHub Module Specifications

*Status: Draft for review (Phase 1). Boundaries are in [ARCHITECTURE.md](ARCHITECTURE.md) section 4; this file adds ownership, public services and events.*

Each module exposes a service interface to other modules and owns its tables (DATABASE.md section 2). Controllers call services only. Other modules never query another module's tables.

## Common pattern

- **Public service:** one interface per module, for example `CalendarService`. Other modules depend on the interface only.
- **Events:** a module publishes Spring application events after a transaction commits (`@TransactionalEventListener`). Events carry identifiers and the new revision, not full entities.
- **Errors:** modules throw typed domain exceptions. `core` maps them to RFC 9457 responses (API.md section 5).
- **Audit:** every write that changes household data calls `core` audit writing in the same transaction.

## Modules

### core
- Owns: `storage_files`, `audit_log`, `idempotency_keys`.
- Provides: configuration, logging, health endpoints, file storage service (path generation, content-type detection, size limits), WebSocket transport, audit writer, RFC 9457 error mapping.
- Depends on: nothing else.

### household
- Owns: `households`, `family_members`.
- Provides: `HouseholdService` (household settings, member lookup and summaries, colour assignment), events `MemberChanged`.
- Depends on: `core`.

### auth
- Owns: `user_accounts`, `sessions`.
- Provides: `AuthService` (login, logout, password change, lockout), `CurrentPrincipal` (who is calling: account, member, or device), role checks used by other modules through `Authorization` helpers.
- Depends on: `core`, `household` (an account belongs to an adult member).

### devices
- Owns: `devices`, `device_pairing_codes`, `display_pin`, `pin_unlocks`.
- Provides: `DeviceService` (pairing, token verification, revoke), `PinService` (set, verify, unlock with expiry and lockout), and the `PinGate` check used by feature modules before a write from a display.
- Depends on: `core`, `household`, `auth`.

### calendar
- Owns: `calendars`, `calendar_revision_counters`, `calendar_events`, `calendar_event_participants`, and all `sync_*` tables (including `sync_oauth_states` and `sync_quarantine`).
- Provides: `CalendarService` (windows, expansion, CRUD, scope handling, completion, changes since revision), `SyncService` (accounts, the choice of house calendar, runs, conflicts). Events: `CalendarEventChanged`.
- Depends on: `core`, `household`, `auth`, `devices`, `notifications`.
- Internal parts: recurrence (RRULE expansion), sync engine, provider adapters (Google first). Adapters are the only code that calls provider APIs.

### tasks
- Owns: `task_definitions`, `task_completions`, `reward_items`, `reward_ledger`, `reward_redemptions`.
- Provides: `TaskService`, `RewardService` (balance is a ledger sum). Events: `TaskCompleted`, `RedemptionDecided`.
- Depends on: `core`, `household`, `auth`, `devices`, `notifications`. Recurrence reuses the calendar's RRULE support through `calendar`'s public recurrence helper, not by reading its tables.

### planning
- Owns: `shopping_lists`, `shopping_items`, `pantry_items`, `recipes`, `recipe_ingredients`, `meal_plan_entries`.
- Provides: `ShoppingService`, `MealPlanService`. Recipe-to-list generation is a service call within `planning`.
- Depends on: `core`, `household`, `auth`, `devices`.

### media
- Owns: `albums`, `album_photos`.
- Provides: `AlbumService`, slideshow schedule reads. Image files live in `core` storage.
- Depends on: `core`, `household`, `auth`, `devices`.

### importer (Phase 5)
- Owns: import jobs and review queue tables (designed in Phase 5).
- Provides: pipeline stages (upload, detection, extraction, classification, validation, duplicates, review, approval). Creates records only through the owning module's service, after human approval (MASTER_PROMPT section 10).
- Depends on: `core`, `calendar`, `tasks`, `planning`. No module depends on `importer`.

### notifications
- Owns: `notifications`.
- Provides: `NotificationService` (schedule, deliver to devices and accounts, mark read). Other modules call it; it never calls them.
- Depends on: `core`, `household`, `devices`.

### home (Phase 5)
- Owns: `countdowns`, `announcements`, `household_notes`.
- Provides: `HomeService`, weather provider adapter (optional external service).
- Depends on: `core`, `household`, `auth`, `calendar` (countdowns may link to an event).

### admin
- Owns: nothing. Reads from other modules' services.
- Provides: backup and restore orchestration (Phase 7), health aggregation, audit log views.
- Depends on: any module's service. No module depends on `admin`.

## Dependency rules

- Dependencies point from feature modules toward `core`, `household`, `auth`, `devices` and `notifications`. Feature modules never depend on each other except as listed above.
- No cycles. A check (ArchUnit or equivalent) is part of Phase 2's test infrastructure.
- Foreign keys follow the same direction and reference only primary keys. Cross-module references are by id, validated through the owning service.

## Open points

- Whether `home` keeps its name (ARCHITECTURE.md section 4 marks it as proposed). Recommendation: keep it.
- Whether recurrence support moves to its own shared module if `tasks` and `calendar` both need it. Recommendation: keep it inside `calendar` until a second real consumer exists, then move it.
