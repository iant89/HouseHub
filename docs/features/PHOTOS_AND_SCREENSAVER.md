# Photos and Screensaver

*Status: draft. P-1 and P-13 decided by the owner (2026-12-26). P-2 to P-12 and P-14 to P-18 are defaults, which the owner has not objected to and which are easy to change later. P-16 also needs a per-parent PIN schema change in the device and PIN work. Nothing here is built.*

This document designs two linked features: family photo albums that anyone allowed to manage photos can fill, and an idle screensaver on the wall display that shows one album in random order with motion effects. It is written from the owner's request (2026-12-26) and the existing documents. Where the owner has not decided, the text marks a **Proposal** and lists the question in section 8.

## 1. Owner request

Ian asked for:
- the ability to upload photos into an album;
- a screensaver that goes randomly through that album;
- photo effects such as zooming in on a photo, and sliding.

Sign-in, the display PIN and the wall display are designed in other documents (ADR-008, ADR-017, UI_ARCHITECTURE.md section 8). This feature depends on them. It extends the PIN's scope to photos and screensaver settings, as the owner's rule requires (DECISIONS.md).

## 2. What is already decided

| Topic | Source | Effect on this feature |
|-------|--------|------------------------|
| The PIN keeps kids out of anything that can make modifications; chores need no PIN (owner, 2026-12-25 20:26 ET; ADR-017 for events and tasks) | DECISIONS.md, owner rule | Uploading or editing photos on a display counts as a change and needs a parent unlock. |
| Only admins change network settings and provision devices; members do everything else | O-1 | Members manage albums and photos. Who may change screensaver settings is open (P-15).
| Touching an inactive display opens the profile list; a child taps their own name and picture (owner, 2026-12-25 20:26 ET; recorded in DECISIONS.md) | Owner rule | Touching the screensaver leaves it and opens the profile list. |
| An adult session on a display keeps adult rights for 10 minutes | O-34 | Whether an adult session needs the PIN for uploads in that window is open (P-16). |
| Photo files live in `core` storage on the server; the photo upload limit is 25 MB | MODULES.md, API.md 3.5 | Photos stay on the home server. No upload to a third-party service. |
| Albums and album photos are stored in `albums` and `album_photos`; bytes in `storage_files` | DATABASE.md section 3 (media) | No new tables are needed for version 1. |
| Screensaver and display options are stored in `devices.config` (jsonb) | DATABASE.md 3.3 | Per-display screensaver settings go here. |
| Photos and screensaver are listed in Phase 5 (photos) and Phase 6 (screensaver) | ROADMAP.md | See section 7. |
| Offline displays are read-only | ADR-013 (calendar only) | Offline photo playback is open (P-11). |

## 3. Albums and uploads

Everything in this section is a **Proposal** unless section 2 says otherwise.

- **Albums.** An album has a name and an ordered list of photos (`album_photos.position`). It may have a caption per photo (MASTER_PROMPT section 6, Captions).
- **Upload.** A member or admin uploads one or more images from a phone, tablet or computer. Uploads are multipart requests to `POST /files` with the purpose `photo` (API.md 3.5). The server detects the real type from the content, not the file name.
- **Accepted types.** JPEG, PNG and HEIC. The owner uses iPhones. Browsers may or may not convert HEIC to JPEG before upload, depending on the iOS version and picker setting, so the server accepts HEIC and converts it to JPEG itself (P-8, recommendation adopted as the default). The decoder is chosen at implementation.
- **Stored copy.** HouseHub does not keep the original photo file. Only a re-encoded copy is stored, as set in P-17. The server applies the EXIF orientation once on upload, so rotated phone photos display upright. It converts the colour profile to sRGB, then removes all metadata including GPS. The order matters: once the profile is stripped, it cannot be converted. Colour profiles are converted to sRGB on load so colours do not shift on the display.
- **Remove.** Removing a photo from an album does not delete the file. Deleting a photo is a soft delete (API.md 3.5) and removes it from every album (**Proposal**; P-10 asks about retention).
- **Reorder.** Members can reorder photos in an album. The order is used only when the screensaver is set to play in order (section 5).

## 4. Who can do what

Based on the permission matrix in API.md section 6, with the rows for photos:

| Action | Member or admin (own device) | Display, no unlock | Display, PIN unlocked | Child |
|--------|------------------------------|--------------------|-----------------------|-------|
| View albums and photos | yes | yes | yes | yes |
| Create, rename or delete an album | yes | no | yes, by a parent | no |
| Upload, remove or reorder photos | yes | no | yes, by a parent | no |
| Change screensaver settings for a display | yes (open, P-15) | no | yes, by a parent (open, P-15) | no |

**Decided (owner, 2026-12-26):** the PIN keeps kids out of anything that can make modifications. A display with no unlock cannot upload. A parent's PIN unlock allows it. API.md section 6 is corrected in this PR to match.

## 5. Screensaver

Everything in this section is a **Proposal** unless section 2 says otherwise.

### 5.1 When it starts
- It starts after a display has had no touch for a set time (**Proposal:** 5 minutes; P-6).
- It is shown only on displays with a screensaver album set. A display without one stays on its normal screen.

### 5.2 What it shows
- One album per display (**Proposal**; P-3).
- Photos come in random order. **Proposal:** shuffle, and do not repeat a photo until every photo in the album has been shown once. Plain random order is an option (P-4).
- Each photo shows for a set time (**Proposal:** 10 seconds, configurable per display; P-5).
- Captions are off by default (P-9).

### 5.3 Effects
The owner named zooming and sliding and said "etc." **Proposal** for version 1:

| Effect | Behaviour |
|--------|-----------|
| Crossfade | The next photo fades in over the current one. |
| Slide | The next photo slides in from left, right, top or bottom. |
| Zoom (Ken Burns) | The photo slowly zooms in or out and drifts across the frame over the whole display time. |

- Each photo gets one effect. The effect is chosen at random from the set enabled for that display (**Proposal**), or a single effect can be fixed (P-4).
- Effects use CSS transforms and opacity, so they run on the display's GPU and do not reflow the page.
- Effects must respect the reduced-motion setting of the browser. With reduced motion on, the screensaver uses crossfade only (**Proposal**, WCAG 2.3.3).

### 5.4 Layout
- A photo fills the display. A photo whose shape does not match the display is cropped to fill it (**Proposal**; P-12 asks about letterboxing instead).
- Portrait and landscape displays are both supported (UI_ARCHITECTURE.md section 6).

### 5.5 Leaving the screensaver
- Any touch on the screensaver stops it and opens the profile list (section 2).
- The screensaver does not change chores, calendar or any other data.

## 6. Settings and storage

### 6.1 Per-display settings (`devices.config`)
Proposed keys, stored with the display and changed by an adult:

```json
{
  "screensaver": {
    "enabled": true,
    "albumId": "<uuid>",
    "idleMinutes": 5,
    "secondsPerPhoto": 10,
    "order": "shuffle",
    "effects": ["crossfade", "slide", "zoom"],
    "captions": false
  }
}
```

The keys are a proposal. The schema does not change; only the contents of the existing jsonb column do. The owner's answers may change the keys.

### 6.2 Storage on the server
- Photo bytes are stored under `storage/photos/` (ARCHITECTURE.md section 3), not committed to the repository.
- Whether photos are in the backup set is decided with the backup design (Phase 7).
- No face recognition, tagging or external upload is planned.

### 6.3 Display caching
A display should keep playing photos when the server is unreachable. **Proposal:** the display caches the photos of its screensaver album as it shows them, and plays the cached set offline in read-only mode. Whether this is needed is open (P-11).

## 7. Where it fits in the roadmap

No change to the phase order is proposed in this document:

- **Phase 5 (advanced features):** albums, uploads and photo storage. These need only sign-in and file storage.
- **Phase 6 (display experience):** the screensaver, the per-display settings and the effects. These need the wall display, the profile list and the PIN unlock.

ROADMAP.md currently lists the screensaver in both Phase 5 and Phase 6; Phase 6 is the intended place. The feature stack in progress (sign-in and the wall display) must be merged before Phase 6 work starts. Ian may want albums earlier; that is his decision (P-13).

## 8. Questions for the owner

Only P-1 is decided. Every other item is a recommendation, a default, or a coordinator pick, and the owner is asked to confirm it.

- **P-1. Who uploads photos from a display? DECIDED 2026-12-26 (owner):** a PIN keeps kids out of anything that makes modifications. Uploads from a display need a parent's PIN unlock. A display with no unlock cannot upload.
- **P-2. Can children view albums? Default (owner did not object; easy to change):** yes, view only, as API.md section 6 already says. Children cannot create, upload or remove photos.
- **P-3. Which album does a screensaver use? Default (owner did not object; easy to change):** one album per display. Later: all photos, or several albums.
- **P-4. Order and effect choice.** Recommendation: shuffle with no repeat until all photos are shown, and random effects from a set the adult chooses. Is true random order wanted instead?
- **P-5. Time per photo.** Recommendation: 10 seconds by default, set per display, between 5 and 60 seconds.
- **P-6. When the screensaver starts.** Recommendation: after 5 minutes with no touch, set per display. This ties to the timing questions in O-7.
- **P-7. Effects for version 1. Default (owner did not object; easy to change):** crossfade, slide and zoom (section 5.3).
- **P-8. Photo formats. Default (owner did not object; easy to change):** JPEG, PNG and HEIC accepted; the server converts HEIC to JPEG on upload rather than relying on the browser. Reason: the owner uses iPhones, and iOS browsers do not reliably convert HEIC before upload. Only the converted copy is stored (P-17), so no link between two files is needed.
- **P-9. Captions on the screensaver.** Recommendation: off by default, on per album.
- **P-10. Deleting photos.** Recommendation: deleting removes the photo from all albums (soft delete). How long are deleted files kept before they are removed from disk?
- **P-11. Offline display. Default (owner did not object; easy to change):** the display caches the photos of its screensaver album and plays them, read-only, when the server is unreachable. Nothing new can be uploaded while offline. Open technical issue: a service worker needs a secure context, and the home network is HTTP only (O-44), so the cache must be designed another way.
- **P-12. Photo shape.** Recommendation: crop to fill the display. Or should a photo that does not fit be shown whole, with bars?
- **P-13. Timing of albums. Settled (owner, 2026-12-26):** the team chooses when photos are built. Keep the roadmap order: albums in Phase 5, screensaver in Phase 6. The owner's earlier words, "photos should always be there", are recorded as written.
- **P-14. Reduced motion.** Recommendation: when the browser asks for reduced motion, use crossfade only. Is that acceptable?
- **P-15. Who changes screensaver settings? Default (owner did not object; easy to change):** adults on their own device, and a parent with a PIN unlock on a display. Not a child. API.md section 6 now says so. API.md 3.2 still says "adult" for `PATCH /devices/{id}`; that row is for the device and PIN work to align.
- **P-16. Parents on displays. Default (owner did not object):** a parent who has entered their PIN on the display, or signed in there with their password, is not asked again while that unlock is active. The unlock ends after 10 minutes, on switching to a child, or when the display goes inactive. Nobody else can upload or change albums there. Schema impact: each parent has their own PIN (owner decision), but `display_pin` in DATABASE.md and the PIN rows in API.md hold one PIN per household. That model change belongs to the device and PIN work and is not made here.
- **P-17. Upload safety. Owner confirmed (2026-12-26) that HouseHub may keep a smaller copy of each photo instead of the original.** Starting values (settings):
  - Accepted types: JPEG, PNG, HEIC. Checked by content, not file name.
  - Max file size: 25 MB (existing API limit).
  - Max input: 12000 px on the longest side and 60 megapixels in total, to accept a 48-megapixel iPhone photo (about 8064 by 6048) and to block decompression bombs. Larger inputs are rejected.
  - Max files per upload request: 50.
  - Household photo storage quota: 20 GB.
  - Every upload is decoded and re-encoded on the server to JPEG. EXIF orientation is applied once, and all metadata, including GPS, is removed. The stored copy is scaled down to a maximum of 3840 px on the longest side (4K), which is larger than the 2560 by 1440 reference display. HouseHub does not keep the original file. This also removes the need for two linked files for HEIC (P-8).
  - The HEIC decoder runs in a separate process, or is isolated another way; the choice is made at implementation.
  - Uploads from a display record the display and the unlocked parent, since `uploaded_by_account_id` is empty for display uploads.
  - If an unlock expires during a batch, the server returns `403 PIN_REQUIRED`, and the browser keeps the selection (UI_ARCHITECTURE.md section 8).
  - With no PIN set, uploads from a display are allowed only by an adult session in the 10-minute window (P-16).
- **P-18. Screensaver schedules. Default (owner did not object; easy to change):** none in version 1. Idle trigger only.

## 9. What this PR changes

- `API.md`: section 3.2 (`PATCH /devices/{id}` carries the P-15 exception note; its auth cell still says "adult" and is left to the device and PIN work), section 3.5 (`POST` and `DELETE /files`), the PIN gating text, and section 6 (display unlock rights, and rows for photo uploads, albums and screensaver settings).
- `UI_ARCHITECTURE.md` and `DATABASE.md`: one pointer line each to the owner's wider PIN rule. No schema change.
- `DECISIONS.md`, `docs/README.md`, `CHANGELOG.md`, `PROJECT_STATUS.md`, `MODEL_USAGE.md`: the owner's rule, the open questions and the review records.
- The per-parent PIN (P-16) does need a schema change, which is not made here. Version 1 needs no new table.
- No code is written. Implementation follows the Phase 5 and Phase 6 threads.
- Model assignment and review: drafted as routine documentation (Haiku 5.5). It sets out authorisation rules, so an Opus review applies under CODE_REVIEW_POLICY.md. The first Opus review returned CHANGES REQUIRED; see MODEL_USAGE.md (HH-0028).
