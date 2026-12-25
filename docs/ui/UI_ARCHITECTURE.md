# HouseHub UI Architecture

*Status: Draft for review (Phase 1).*

This document sets the foundations for HouseHub's user interface: how the applications share one component library, how design tokens are layered, the visual direction, and the baseline for touch, accessibility, responsive layout, offline state, and the display PIN. It does not specify components. Component specifications, the exact palettes, and the design system are Phase 3 deliverables (see [ROADMAP.md](../development/ROADMAP.md)).

Sources: [MASTER_PROMPT.md](../agents/MASTER_PROMPT.md) sections 9 to 11 and 16, [ARCHITECTURE.md](../architecture/ARCHITECTURE.md) sections 2, 5 and 6, and [DECISIONS.md](../architecture/DECISIONS.md) (ADR-013, ADR-017 and the open questions). Anything not found in those sources is marked **Proposal** or **Open question**.

## 1. Applications and the shared package

Four frontend applications consume one shared component library (ARCHITECTURE.md section 5):

| Application | Purpose | Primary input |
|-------------|---------|---------------|
| `househub-web` | Family use on phones, tablets, and desktops | Touch and pointer, keyboard |
| `househub-display` | Wall display and kiosk mode, landscape and portrait | Touch, no keyboard |
| `househub-admin` | Administration, device management, backups | Pointer and keyboard |
| `househub-ui-studio` | Component preview, token inspection, responsive and touch testing | Pointer and keyboard |

All four consume `packages/househub-ui` (ARCHITECTURE.md section 5). The library is the only place visual components and design tokens are defined. Applications compose library components and do not restyle them with ad hoc CSS.

The applications share the **API client**, not the **UI state** (ARCHITECTURE.md section 5). In practice:

- Each application owns its own screen state, navigation state, and any kiosk or display state.
- Data access (request functions, types for API payloads, error mapping) is written once and used by every application.
- The component library holds no data fetching and no application state. Its components receive data and callbacks through props.

**Proposal:** place the API client in its own package, for example `packages/househub-api-client`, so the library stays free of network code. Where the client lives is an open question (section 11).

**Proposal:** the library's internal layout follows the component families in MASTER_PROMPT section 11 (foundation, primitives, navigation, calendar, household, planning, media, display, interactions). The folder names are set in Phase 3.

## 2. Design token layers

Design tokens are the named values (colours, type, spacing, radii, shadows, motion timing) from which all styling is built. They are organised in three layers. Each layer may reference only the layer below it.

| Layer | Question it answers | Example of the kind of name (illustrative only) | Who uses it |
|-------|---------------------|--------------------------------------------------|-------------|
| Primitive | What raw values exist? | a named colour step, a named spacing step | Only the semantic layer |
| Semantic | What is this value for? | a surface colour, a primary text colour, a focus ring | Components and applications |
| Component | What does this value do in one component? | the background of a primary button | One component family only |

Rules:

- Components reference semantic or component tokens. They do not reference primitives directly.
- Applications reference semantic tokens. A component token is never used outside its component.
- A new token is added to the lowest layer that can express it, so that a theme change touches as few places as possible.

**Proposal: naming convention.** Dot-separated names in the source file, with a generated CSS custom property form:

- Source: `<category>.<role>.<variant>.<state>`, for example `color.surface.default`, `color.text.secondary`, `color.focus.ring`, `component.button.primary.background`.
- CSS: a shared prefix, `--hh-`, with dots replaced by hyphens, for example `--hh-color-surface-default`. The prefix is a proposal and needs confirming (section 11).
- Names describe purpose, never appearance. `color.family.1` is acceptable for pastel family colours; `color.light-blue` is not, because a theme may change what the value looks like.
- Enumerations and steps use consistent scales (for example a fixed step scale for spacing), so new values fit the existing set.

**Proposal: location.** Tokens live in `packages/househub-ui/tokens`, a placeholder path until Phase 2 or Phase 3 creates it. The token source is one set of files from which the CSS custom properties are generated, so every application gets the same values. Which token format is used, and the build step that generates CSS, is open (section 11 and [PROJECT_STRUCTURE.md](../development/PROJECT_STRUCTURE.md)).

**Required token categories** (from MASTER_PROMPT section 11, FOUNDATION): colour palettes, typography, spacing, shadows, border radii, animation timing, and themes.

## 3. Visual direction

These are direction only. They are taken from MASTER_PROMPT section 11 and are not a finished design.

- **Warm white backgrounds.** Surfaces are warm off-white rather than stark white.
- **Rounded cards.** Cards and containers use rounded corners as the main grouping device.
- **Pastel family colours.** Each family member has a colour (ARCHITECTURE.md section 4, `household`, and MASTER_PROMPT section 10). The colours are soft and must still be distinguishable from each other and readable with text on top.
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
| Minimum touch target, kiosk and display | 48 CSS px | **Recommendation for owner confirmation** |
| Minimum touch target, other applications | 44 CSS px | **Recommendation for owner confirmation** |
| Reference | WCAG 2.2 sets 24 CSS px as the AA minimum target size (SC 2.5.8) and 44 CSS px as the enhanced target size (SC 2.5.5). | Reference only |
| Keyboard operability (web and admin) | Every control is reachable and operable with a keyboard, in a logical order. | Proposal, from MASTER_PROMPT section 16 |
| Focus visibility | A focus indicator is always visible and meets contrast requirements. | Proposal (WCAG 2.4.7 and 1.4.11) |
| Contrast | 4.5:1 for normal text, 3:1 for large text and essential UI parts. | Proposal (WCAG 2.2 AA) |
| Reduced motion | Respect the operating system "reduce motion" setting. Non-essential transitions are removed or replaced with instant changes. | Proposal |
| Screen reader labels | Every interactive control has an accessible name. | Proposal |

Touch notes:

- Targets are sized by the design tokens, not by each component, so the rule applies everywhere.
- Gestures (swipe, long press, drag and drop; MASTER_PROMPT section 11, INTERACTIONS) must have a single-tap or button alternative. This is a proposal, because a touch-only gesture would be hard to reach on a wall display and for some users.
- The display application has no keyboard by default, so every action must be available by touch.

## 6. Responsive and orientation

The platform must support phones, tablets, desktop browsers, and wall displays in landscape and portrait, including a 27-inch QHD (2560 by 1440) touchscreen at 100 percent scale (MASTER_PROMPT section 9).

**All breakpoints in this section are proposals** and are to be tested in UI Studio (Phase 3). Values are in CSS pixels.

| Device class | Proposed width | Orientation | Notes |
|--------------|----------------|-------------|-------|
| Phone | below 600 | either | Single column, bottom navigation likely |
| Tablet | 600 to 1023 | either | Includes tablets in portrait |
| Desktop | 1024 to 1919 | landscape | Desktop browsers |
| Wall display, smaller | 1920 to 2559 | landscape | Common full HD landscape panels |
| Wall display, QHD | 2560 and above | landscape | Reference layout: 2560 by 1440 CSS px at 100 percent |
| Wall display, portrait | 1200 and above | portrait | A 27-inch QHD panel rotated to portrait is 1440 CSS px wide |

Notes:

- The portrait rule uses both width and orientation so that tablets in portrait are not treated as wall displays.
- Layouts respond to the available space and to orientation, not only to the device name. The `device profiles` and `orientation-aware layouts` items in MASTER_PROMPT section 11 (ADVANCED) are Phase 6 work, so only the breakpoints are set here.
- The 2560 by 1440 layout is the reference for the display, because it is the owner's stated target. Other sizes must still work.

## 7. Offline UI state

ADR-013 decides that when the server cannot be reached, screens show the last synced calendar, read-only. The UI for this state is:

- **Banner:** a persistent, non-blocking banner states that the household is offline and that the view is read-only.
- **Last synced time:** the banner and the calendar show the time of the last successful sync, so people can judge how current the data is.
- **Disabled edit controls:** every control that would create or change data is visibly disabled and cannot be activated. The disabled state is explained by the banner, not by a silent failure.
- **Reconnection:** when the server is reachable again, the banner clears and edit controls return. Any reconnection behaviour beyond this (for example, queued changes) is not decided and is not offered by this design (ADR-013 requires read-only).

**Proposal:** apply the same banner and disabled-control pattern to every application, not only the calendar, because every screen shows cached data when the server is unreachable.

**Open question:** ADR-013 names the calendar. It is not decided whether other cached data (for example chore lists or shopping lists) is also viewable offline, or whether checking off a chore works offline. Recommendation: treat all cached data as read-only offline, until the owner confirms otherwise (section 11).

## 8. Display PIN UX

ADR-008 and ADR-017 decide the following for the wall display:

- An optional 4-digit parent PIN exists. If no PIN is set, nothing is gated.
- The PIN covers **adding and editing events and tasks**.
- **Checking off chores never prompts for the PIN.** Children can check off chores freely.

UX consequences:

- When someone starts to add or edit an event or task on the display, a PIN prompt appears before the editor opens. Cancelling the prompt leaves the data unchanged.
- The PIN prompt uses large, well-spaced keypad keys that meet the display touch target (section 5), and it never shows the entered digits.
- Checking off a chore is a single tap with no prompt. This is a hard rule, not a preference.
- The prompt is shown in front of the screen the person is using and does not navigate away from it.

Open points about the PIN (section 11): how long an unlock lasts (for example, until the screen is idle, or for a fixed period), and whether checking off a task that is not a chore needs the PIN. ADR-017 names chores only, so the second case is not decided.

## 9. Theming

- **Light theme:** the first version ships a light theme only (warm white surfaces, section 3).
- **Dark theme:** not decided. Listed as an open question.
- **Theme editor:** MASTER_PROMPT section 11 lists a theme editor under ADVANCED. It is not decided whether the first version includes it. It is not designed here.
- **Mechanism:** themes change only the semantic token values (section 2), so an added theme does not require component changes. This is a proposal that follows from the token layers.

## 10. Internationalisation

Internationalisation is **out of scope for the first version** unless the owner says otherwise. This is a proposal. No language requirement appears in the sources (MASTER_PROMPT or DECISIONS). To keep the option open at low cost, user-visible strings should be kept out of component code in the design, and dates and times should be formatted through a single shared function. Whether that is needed is an open question (section 11).

## 11. Open questions

Each question has a one-line recommendation. None is decided here.

1. **Palette confirmation.** Which pastel family colours, neutral and surface colours, and contrast-checked text pairs are used? *Recommendation: produce palettes in Phase 3 with contrast checks, and get owner sign-off before any screen uses them.*
2. **Touch target size.** Are 48 CSS px (kiosk and display) and 44 CSS px (other applications) confirmed? *Recommendation: confirm both values, and test them in UI Studio.*
3. **Breakpoints.** Are the section 6 breakpoints acceptable, and is the 2560 by 1440 layout the main display reference? *Recommendation: adopt the proposed breakpoints for Phase 3 and revise them after touchscreen testing.*
4. **Dark theme.** Is a dark theme wanted, and if so, in the first version or later? *Recommendation: ship light only in the first version and design semantic tokens so that a dark theme can be added later.*
5. **Internationalisation.** Is more than one language needed? *Recommendation: out of scope for the first version, with strings and date formatting kept in one place to keep the option open.*
6. **Kiosk browser target.** Which browser runs the wall display in kiosk mode, and which browsers must family devices support? *Recommendation: name one kiosk browser to test first, plus the current versions of the major desktop and mobile browsers, and confirm the list with the owner before Phase 6.*
7. **Shared API client location.** Does the API client live in its own package? *Recommendation: yes, a separate package, so the component library stays free of network code.*
8. **Offline scope.** Is cached data other than the calendar read-only offline, and can a chore be checked off offline? *Recommendation: read-only offline for all cached data until the owner decides.*
9. **PIN unlock duration and non-chore tasks.** How long does a PIN unlock last, and does checking off a non-chore task need the PIN? *Recommendation: unlock until the display is idle for a set period, and treat non-chore check-offs as free, because ADR-017 gives children chores only; the owner must confirm both.*
10. **Token prefix and format.** Is `--hh-` the CSS prefix, and which token format is used? *Recommendation: confirm the prefix in Phase 3, and use one generated source of tokens.*
