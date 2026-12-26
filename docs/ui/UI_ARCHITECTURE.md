# HouseHub UI Architecture

*Status: Draft for review (Phase 1).*

This document sets the foundations for HouseHub's user interface: how the applications share one component library, how design tokens are layered, the visual direction, and the baseline for touch, accessibility, responsive layout, offline state, and the display PIN. It does not specify components. Component specifications, the exact palettes, and the design system are Phase 3 deliverables (see [ROADMAP.md](../development/ROADMAP.md)).

Sources: [MASTER_PROMPT.md](../agents/MASTER_PROMPT.md) sections 9 to 11 and 16, [ARCHITECTURE.md](../architecture/ARCHITECTURE.md) sections 2, 5 and 6, [API.md](../architecture/API.md) sections 2, 3.2, 3.3, 3.7, 5 and 6, [CALENDAR.md](../features/CALENDAR.md) section 2, [DATABASE.md](../architecture/DATABASE.md), and [DECISIONS.md](../architecture/DECISIONS.md) (ADR-008, ADR-013, ADR-017 and the open questions). Anything not found in those sources is marked **Proposal** or **Open question**.

## 1. Applications and the shared package

Four frontend applications consume one shared component library (ARCHITECTURE.md section 5):

| Application | Purpose | Primary input (**Proposal**) |
|-------------|---------|------------------------------|
| `househub-web` | Family use on phones, tablets, and desktops | Touch and pointer, keyboard |
| `househub-display` | Wall display and kiosk mode, landscape and portrait | Touch, no keyboard |
| `househub-admin` | Administration, device management, backups | Pointer and keyboard |
| `househub-ui-studio` | Component preview, token inspection, responsive and touch testing | Pointer and keyboard |

All four consume `packages/househub-ui` (ARCHITECTURE.md section 5). The library is the only place visual components and design tokens are defined. Applications compose library components and do not restyle them with ad hoc CSS.

The applications share the **API client**, not the **UI state** (ARCHITECTURE.md section 5). In practice:

- Each application owns its own screen state, navigation state, and any kiosk or display state.
- Data access (request functions, types for API payloads, error mapping) is written once and used by every application.
- The component library holds no data fetching and no application state. Its components receive data and callbacks through props.

**Proposal:** place the API client in its own package, `packages/househub-api-client`, so the library stays free of network code. Where the client lives is an open question (section 11, question 7).

**Proposal:** the library's internal layout follows the component families in MASTER_PROMPT section 11 (foundation, primitives, navigation, calendar, household, planning, media, display, interactions). The folder names are set in Phase 3.

## 2. Design token layers

**Proposal: the three-layer model and the rules in this section.** Design tokens are the named values (colours, type, spacing, radii, shadows, motion timing) from which all styling is built. They are organised in three layers. Each layer may reference only the layer below it.

| Layer | Question it answers | Example of the kind of name (illustrative only) | Who uses it |
|-------|---------------------|--------------------------------------------------|-------------|
| Primitive | What raw values exist? | a named colour step, a named spacing step | Only the semantic layer |
| Semantic | What is this value for? | a surface colour, a primary text colour, a focus ring | Components and applications |
| Component | What does this value do in one component? | the background of a primary button | One component family only |

Rules:

- Components reference semantic or component tokens. They do not reference primitives directly.
- Applications reference semantic tokens. A component token is never used outside its component.
- A new value is added at the layer where its meaning lives: a raw value as a primitive, a meaning shared by several components as a semantic token, and a value that only one component uses as a component token. Themes then change as few values as possible (section 9).

**Proposal: naming convention.** Dot-separated names in the source file, with a generated CSS custom property form:

- Source: `<category>.<role>.<variant>.<state>` (four segments), for example `color.surface.default`, `color.text.secondary`, `color.focus.ring`, and the component token `component.button.primary.default`, the default-state colour of a primary button.
- CSS: a shared prefix, `--hh-`, with dots replaced by hyphens, for example `--hh-color-surface-default`. The prefix is a proposal and needs confirming (section 11, question 10).
- Names describe purpose, never appearance, for semantic and component tokens. A primitive is a raw value and names a step in a scale (for example, a numbered colour step). A name such as `color.light-blue` is not acceptable above the primitive layer, because a theme may change what the value looks like.
- How family colours are named or stored is **not decided**. Section 3 and section 11, question 11 set out the question. No family colour name in this document is a decision.
- Enumerations and steps use consistent scales (for example a fixed step scale for spacing), so new values fit the existing set.

**Proposal: location.** Tokens live in `packages/househub-ui/tokens`, a placeholder path until Phase 2 or Phase 3 creates it. The token source is one set of files from which the CSS custom properties are generated, so every application gets the same values. The token layers, naming and location are set out in this section. **The token file format and the build step that generates the CSS are not yet decided** (section 11, question 10).

**Required token categories** (from MASTER_PROMPT section 11, FOUNDATION): colour palettes, typography, spacing, shadows, border radii, animation timing, and themes.

## 3. Visual direction

These are direction only. They are taken from MASTER_PROMPT section 11 and are not a finished design.

- **Warm white backgrounds.** Surfaces are warm off-white rather than stark white.
- **Rounded cards.** Cards and containers use rounded corners as the main grouping device.
- **Pastel family colours.** Each family member has a colour (ARCHITECTURE.md section 4, `household`, and MASTER_PROMPT section 10). The colours are soft and must still be distinguishable from each other and readable with text on top. The database stores a raw hex value for each family member (DATABASE.md, `family_members.colour`, with a check for `#RRGGBB`), and calendars do the same (`calendars.colour`). **Open question:** whether the family colour is stored as a palette key or as a raw hex value (section 11, question 11). The recommendation is a palette key, settled before the Phase 2 migration.
- **Large readable type.** Text is sized for viewing from a distance on a wall display and for touch on a phone.
- **Minimal navigation.** Few visible controls at any moment. Navigation favours a small number of destinations.
- **Soft transitions.** Motion is gentle and short. Reduced-motion support is required (section 5).
- **Appliance-like touchscreen experience.** The display behaves like a household appliance: predictable, simple, and hard to break by accident.
- **Consistent visual language.** One set of tokens and components across all applications.

**Open:** the exact palettes (hex values, contrast-checked pairs, and family colour assignments) are **not decided here**. They are a Phase 3 deliverable and need owner review before they are used.

## 4. Typography, spacing, and shape (direction only)

- Typography: a readable sans-serif family, large base sizes for display use, and a clear size scale. The typeface itself is not chosen.
- Spacing: a single step scale used for padding and gaps, so that touch targets and gaps stay consistent.
- Shape: radii come from a small token set so that all cards share one corner style.

No values are proposed here. They are set with the tokens in Phase 3.

## 5. Touch and accessibility baseline

**Standard:** WCAG 2.2 level AA is the contrast and accessibility target (MASTER_PROMPT section 16 requires accessible controls and touch-friendly interactions; the WCAG level is a proposal).

| Topic | Baseline | Status |
|-------|----------|--------|
| Minimum touch target, kiosk and display | 48 CSS px | **Recommendation for owner confirmation** (O-13) |
| Minimum touch target, other applications | 44 CSS px | **Recommendation for owner confirmation** (O-13) |
| Reference | WCAG 2.2 sets 24 CSS px as the AA minimum target size (SC 2.5.8) and 44 CSS px as the enhanced target size (SC 2.5.5). | Reference only |
| Keyboard operability (all applications) | Every control is reachable and operable with a keyboard, in a logical order (WCAG 2.1.1, level A). This applies to every application, including the display where a keyboard is attached. The display has no keyboard by default, so touch covers it (section 5, touch notes). | Proposal, from MASTER_PROMPT section 16 and WCAG 2.1.1 |
| Focus visibility | A focus indicator is visible on keyboard focus and meets contrast requirements (WCAG 2.4.7 and 1.4.11). | Proposal |
| Focus not obscured | A focused control is not hidden behind a banner, sticky bar or dialog (WCAG 2.4.11, level AA in WCAG 2.2). | Proposal |
| Contrast | 4.5:1 for normal text, 3:1 for large text and essential UI parts. | Proposal (WCAG 2.2 AA) |
| Reduced motion | Respect the operating system "reduce motion" setting. Non-essential transitions are removed or replaced with instant changes. | Proposal |
| Screen reader labels | Every interactive control has an accessible name. | Proposal |

Touch notes:

- Targets are sized by the design tokens, not by each component, so the rule applies everywhere.
- Gestures (swipe, long press, drag and drop; MASTER_PROMPT section 11, INTERACTIONS) must have a single-tap or button alternative. Path-based and multi-point gestures need a single-pointer alternative (WCAG 2.5.1), and dragging needs an alternative that does not require dragging (WCAG 2.5.7). This is a proposal, because a touch-only gesture would be hard to reach on a wall display and for some users.
- The display application has no keyboard by default, so every action must be available by touch.

## 6. Responsive and orientation

The platform must support phones, tablets, desktop browsers, and wall displays in landscape and portrait, including a 27-inch QHD (2560 by 1440) touchscreen (MASTER_PROMPT section 9). The 2560 by 1440 layout at 100 percent scale is the reference layout because it is the owner's stated target. That reference is the O-14 recommendation, not a MASTER_PROMPT requirement.

**All breakpoints in this section are proposals** and are to be tested in UI Studio (Phase 3). Values are in CSS pixels.

| Width class (CSS px) | Typical use | Notes |
|----------------------|-------------|-------|
| Under 600 | Phones | Single column, bottom navigation likely. Device class is not inferred from width alone. |
| 600 to 1023 | Tablets, in either orientation | Includes tablets in portrait. Device class is not inferred from width alone. |
| 1024 to 1439 | Desktop browsers, smaller wall panels | Device class is not inferred from width alone. |
| 1440 and up | Large desktop browsers, QHD wall panels | Reference layout: 2560 by 1440 CSS px at 100 percent. Device class is not inferred from width alone. |

Notes:

- **Device class is not inferred from width alone.** The wall display is identified by the application (`househub-display`) and its configuration, not by width. A tablet in portrait is therefore not treated as a wall display because of its width, and neither is a wide desktop browser.
- **Wall display, portrait layout (proposal):** the portrait layout applies at 1080 CSS px or less in portrait orientation. This is a layout threshold, not a device class. A 27-inch QHD panel rotated to portrait is 1440 CSS px wide, which is above this threshold, so its portrait layout comes from the display application's configuration. UI Studio testing sets the final threshold.
- Layouts respond to the available space and to orientation, not only to the device name. The `device profiles` and `orientation-aware layouts` items in MASTER_PROMPT section 11 (ADVANCED) are Phase 6 work, so only the width classes and this threshold are set here.
- The 2560 by 1440 layout is the reference for the display (O-14 recommendation). Other sizes must still work.

## 7. Offline UI state

ADR-013 decides that when the server cannot be reached, screens show the last synced calendar, read-only. The UI for this state is:

- **Banner (proposal, design and placement not decided):** a persistent, non-blocking banner states that the household is offline and that the view is read-only. The banner reflects whether HouseHub's server can be reached. Losing internet access alone does not trigger the banner, because the household server on the home network can still be reached. Google sync problems are reported separately (API section 5, 503).
- **Last updated time:** the banner and the calendar show the time the data was last updated, as API section 4 describes, so people can judge how current the data is.
- **Disabled edit controls:** every control that would create or change data is visibly disabled and cannot be activated. The disabled state is explained by the banner, not by a silent failure.
- **Reconnection:** when the server is reachable again, the banner clears and edit controls return. Any reconnection behaviour beyond this (for example, queued changes) is not decided and is not offered by this design (ADR-013 requires read-only).

**Proposal:** apply the same banner and disabled-control pattern to every application, not only the calendar, because every screen shows cached data when the server is unreachable.

**Open question:** ADR-013 names the calendar. It is not decided whether other cached data (for example chore lists or shopping lists) is also viewable offline, or whether checking off a chore works offline. Recommendation: treat all cached data as read-only offline, until the owner confirms otherwise (section 11, question 8).

## 8. Display PIN UX

ADR-008 and ADR-017 decide the following for the wall display:

- An optional 4-digit parent PIN exists.
- The PIN covers adding and editing events and tasks (ADR-017). Its scope for family members and for non-chore tasks is open (O-5, section 11, question 9).
- The owner's wider rule also covers photo uploads, album changes and screensaver settings, so they need a parent's unlock on a display. See `features/PHOTOS_AND_SCREENSAVER.md` (P-1, P-15, P-16).
- Checking off chores never prompts for the PIN. Children can check off chores freely.

### Parent PIN on displays

- With no PIN set, task actions need no unlock. Event changes on a display need an unexpired PIN unlock, and only parents may make them (O-32, API.md section 6).
- Adding or editing a task on a display with a PIN set opens the PIN prompt before the editor opens. Cancelling the prompt leaves the data unchanged.
- **Proposal:** the prompt timing, the keypad, and the masking. The PIN prompt uses large, well-spaced keypad keys that meet the display touch target (section 5), and it never shows the entered digits.
- **Hard rule:** a chore check-off never prompts for a PIN, even when a PIN is set. This is a hard rule, not a preference.
- Naming a child on a chore check-off is recorded as *claimed*, not verified. The server cannot tell who is at the display (API section 2). Approvals stay with an adult (O-33).
- The prompt is shown in front of the screen the person is using and does not navigate away from it.

### Unlock and lock states

These states follow API section 6 (rights by caller type) and section 5 (status codes).

- **Deleting events and tasks:** a locked display cannot delete events or tasks. With a PIN set, deleting a task needs an unlock. Deleting an event needs an adult session or a parent's unlock (API section 6).
- **Wrong PIN and lockout:** a wrong PIN is rejected without revealing the digits. Repeated failures lock the PIN for a period, and the server returns `423` with `Retry-After` (API sections 3.2 and 5). The recommended values are in section 11, question 9 and are not yet confirmed.
- **Unlock expires during an edit (proposal):** if the unlock ends while an edit is open, the save is refused with `403 PIN_REQUIRED` (API section 5). The person is asked for the PIN again, and the entered changes stay on screen so they are not lost.
- **Adult sign-in window on displays (O-34):** an adult who signs in on a wall display keeps adult rights for 10 minutes, then the display drops to display rights (API section 2). The owner accepted this window. The window is fixed and is not extended by activity.

### Restricted events

Restricted events are events whose details are hidden (`details_hidden`). Who may set this is open (O-40).

- **Hidden events show as "Busy" on displays.** A display receives only timing and an allow-list of fields, with no title, description, location, participants, or provider links (API section 3.7, O-6).
- **Not editable on displays.** A caller who cannot read a hidden event in full cannot edit, delete or complete it (API section 6, write redaction).
- **Google-made series are read-only in HouseHub.** Edit, delete and completion requests return `403 READ_ONLY_SERIES` (CALENDAR.md section 2, API section 5). The one exception is an adult changing `details_hidden`, which stays in HouseHub and is not written to Google.
- **Drop cached full copies when the adult window ends.** When the 10-minute adult window ends (O-34), the client drops any cached full copies of hidden events and shows the "Busy" form (API section 2). When `details_hidden` changes, the next `/calendar/changes` item replaces the cached copy (API section 3.7).

## 9. Theming

- **Light theme (proposal, O-15 open):** the first version ships a light theme only (warm white surfaces, section 3). This is a proposal and is not yet confirmed by the owner.
- **Dark theme:** not decided. Listed as an open question (section 11, question 4).
- **Theme editor:** MASTER_PROMPT section 11 lists a theme editor under ADVANCED. It is not decided whether the first version includes it. It is not designed here. The O-15 recommendation is later.
- **Mechanism:** themes change only the semantic token values (section 2), so an added theme does not require component changes. This is a proposal that follows from the token layers.

## 10. Internationalisation

Internationalisation is **out of scope for the first version** unless the owner says otherwise. This is a proposal (O-16 recommendation: English only). No language requirement appears in the sources (MASTER_PROMPT or DECISIONS). To keep the option open at low cost, user-visible strings should be kept out of component code in the design, and dates and times should be formatted through a single shared function. Whether that is needed is an open question (section 11, question 5).

## 11. Open questions

Each question has a one-line recommendation. None is decided here.

1. **Palette confirmation.** Which pastel family colours, neutral and surface colours, and contrast-checked text pairs are used? *Recommendation: produce palettes in Phase 3 with contrast checks, and get owner sign-off before any screen uses them.*
2. **Touch target size.** Are 48 CSS px (kiosk and display) and 44 CSS px (other applications) confirmed? *Recommendation: confirm both values, and test them in UI Studio.*
3. **Breakpoints.** Are the section 6 width classes acceptable, is the wall display portrait threshold (1080 CSS px or less) acceptable, and is the 2560 by 1440 layout the main display reference? *Recommendation: adopt the proposed width classes and threshold for Phase 3, identify the wall display by application and configuration rather than width, and revise after touchscreen testing.*
4. **Dark theme.** Is a dark theme wanted, and if so, in the first version or later? *Recommendation: ship light only in the first version and design semantic tokens so that a dark theme can be added later.*
5. **Internationalisation.** Is more than one language needed? *Recommendation: out of scope for the first version, with strings and date formatting kept in one place to keep the option open.*
6. **Kiosk browser target.** Which browser runs the wall display in kiosk mode, and which browsers must family devices support? *Recommendation: name one kiosk browser to test first, plus the current versions of the major desktop and mobile browsers, and confirm the list with the owner before Phase 6.*
7. **Shared API client location.** Does the API client live in its own package? *Recommendation: yes, a separate package, so the component library stays free of network code.*
8. **Offline scope.** Is cached data other than the calendar read-only offline, and can a chore be checked off offline? *Recommendation: read-only offline for all cached data until the owner decides.*
9. **PIN unlock duration, lockout, and non-chore tasks.** How long does a PIN unlock last, how many wrong PINs lock it and for how long, and does completing a non-chore task need the PIN? *Recommendation: use the O-7 values (a 10-minute unlock, and a 15-minute lock after 5 wrong PINs), and the O-5 recommendation that any completion is free of the PIN. An unlock that lasts until the display is idle is not recommended, because the sources set fixed durations (O-7). The owner must confirm all three values (O-5, O-7).*
10. **Token prefix and format.** Is `--hh-` the CSS prefix, and which token format is used? *Recommendation: confirm the prefix in Phase 3, and use one generated source of tokens.*
11. **Family colour storage.** Is a family member's colour stored as a palette key or as a raw hex value? DATABASE.md currently stores raw hex (`family_members.colour` and `calendars.colour`, each checked for `#RRGGBB`), and section 2 gives no decided name for family colours. *Recommendation: store a palette key that the theme maps to a value, so that palette and contrast changes are made in one place. Settle this before the Phase 2 migration, because it changes the schema. The owner decides, and DATABASE.md changes if the answer is a palette key.*
12. **PIN gating for event changes on a display.** Section 8 says event changes on a display need an adult session (O-32). API.md sections 3.2, 3.3 and 6 allow a display with a PIN unlock to add and edit events, and ADR-017 says the PIN covers event edits. Which rule applies? *Recommendation: the owner decides between an adult session only and an adult session or a parent's PIN unlock. Both readings are in the sources, so the documents must be aligned once the answer is known. Until then, section 8 uses the adult-session rule.*

## Served over HTTP (O-44)
While HouseHub is served over plain HTTP on the home network, browsers do not run the service worker for the offline app shell, except on localhost. A reload with the server unreachable shows no page. The open page keeps its last snapshot and shows the read-only banner. Switch on HTTPS (O-44, later) to restore the full offline shell.

## Profile picker on the wall display (O-33, O-46)
- Children pick their profile by tapping their name and picture on the display. Pictures come from `family_members.avatar_file_id`.
- Picking a profile is not a login. Actions taken that way are recorded under that profile as *claimed*, and the screen says so where it matters (for example, a reward request).
- Only the actions in API.md section 6 appear for a child. Parent-only controls (events, PIN, members) do not appear on the child path.
- Open question O-46: which actions a child may take beyond chores and reward requests. Recommendation: none.
