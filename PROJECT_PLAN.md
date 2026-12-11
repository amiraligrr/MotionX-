# MotionX — Project Plan

Last updated: 2026-12-11

This plan follows the master development brief and the additional effects / UI-redesign
briefs. It is intentionally honest: a milestone is only "done" when the behaviour is
built, previewed and exported, and has been verified on a device.

## Product constraints

- Android only, minSdk 26, targetSdk 36.
- Kotlin + Compose + Material 3, Hilt, Room, DataStore, Coroutines, Flow, Media3.
- Persian RTL + English LTR from the first release.
- Local-first editing. No source media modification. No cloud upload without explicit consent.
- Two store flavors (`myket`, `bazaar`) sharing one codebase with separate billing providers.
- Free exports carry the MotionX watermark; premium exports do not.
- Do not claim a feature or codec is supported unless the device and pipeline can produce it.

## Milestone status

| # | Milestone | Status | Notes |
|---|-----------|--------|-------|
| 1 | Foundation | Done | Multi-module project, Hilt, Room, DataStore, design system, navigation, Home, About, fa/en. |
| 2 | Video MVP | Done | Import, CompositionPlayer preview, timeline, trim/split/duplicate/delete, text, audio, project autosave, real MP4 export, real burned-in watermark. |
| 3 | Photo Studio | Done (core + QA pending) | Crop/rotate/flip/straighten, light/color/effects, filters, text/sticker layers, undo/redo, autosave, JPEG/PNG/WebP export, watermark policy. |
| 4 | Advanced Video Engine | Partial | GPU effect families, keyframes, shake/pan, adjustment-layer architecture, multiple audio sequences. Missing: transitions/crossfades, multi-video-track/PIP compositing, speed/reverse/freeze, chroma key, masks, 3D, roto brush. |
| 5 | AI Studio | Partial | Real on-device enhancement, background removal, smart reframe. Missing: auto captions (needs a real ASR path supporting Persian), remote AI gateway, job queue/credits. |
| 6 | Monetization | Not started | Billing provider interface and watermark entitlement are modeled; Myket/Bazaar SDK integration and Tapsell are still required. |
| 7 | Backend + Admin | Not started | Planned Node.js/TypeScript/Postgres gateway, admin dashboard, Docker. Must not block local editing. |
| 8 | Release Prep | Partial | Debug builds and an instrumentation export test work. Release signing, store assets, policy docs and full device matrix remain. |

## Current session achievements

- Bootstrapped the Gradle 8.14.3 / AGP 8.13 / Kotlin 2.2.10 project in `Desktop/MotionX`.
- Built a shared design system and Persian/English localized shell.
- Built the video pipeline around a single Media3 `Composition` used by both
  `CompositionPlayer` preview and `Transformer` export.
- Implemented a versioned project model, timeline operations, bounded undo/redo,
  keyframe interpolation and effect catalog (~100 effects/presets).
- Added procedural GLSL effects and a custom shader program that renders on the
  emulator GPU; verified by a real export test.
- Implemented the photo pipeline and on-device AI tools.
- Installed and exercised the app on the `Medium_Phone` API 37 emulator, including a
  real 1080p export using `c2.android.avc.encoder`.

## Next milestones (in priority order)

### M9 — Professional editing workflow redesign (in progress)

- Project library: search, sort, grid/list, favorites, folders, creation sheet with
  aspect/fps/background, inline preview player, backup/import/export.
- Minimal editor shell: top toolbar, canvas + pinch/pan, single Add (+) sheet,
  contextual layer toolbar, timeline with multi-select/group/snap.
- Contextual panels for layer type: transform, text, color, effects, animation,
  blending, masking, timing.
- Motion graph editor and keyframe multi-select.
- Effect stack reorder/duplicate/copy/paste/presets/favorites.

### M10 — Project packages and presets

- `.motionx` ZIP package with manifest, versioned schema and optional embedded media.
- Import validation, missing-asset relinking, schema migration and premium warnings.
- `.motionxcc` color-correction preset package and share sheet integration.

### M11 — Monetization

- Common `BillingProvider`; Myket and Bazaar implementations using their official
  SDK/current documentation.
- Monthly/annual subscriptions, purchase verification, restore, expiry/grace.
- Central entitlement store (already the only source of truth for the UI).
- Tapsell native/rewarded ads behind the ad module; premium removes ads.
- Test product IDs in debug; production IDs only in store config.

### M12 — AI captions and remote gateway

- Replace the planned caption UI with a real ASR service that has been tested on
  Persian audio before claiming support.
- Authenticated backend AI gateway with job queue, cancellation, retries, usage caps,
  privacy consent and cost controls.
- No provider secret in the APK.

### M13 — Backend and admin

- TypeScript API, PostgreSQL migrations, Redis where useful, S3-compatible storage.
- Admin dashboard for users, subscriptions, AI usage, feature flags, templates,
  announcements and supported versions.
- Docker Compose, `.env.example`, API docs.

### M14 — Release

- Foreground export service and recovery.
- Low-storage, thermal, memory and codec fallback testing on multiple devices.
- Release signing, store assets, privacy policy, terms, AI disclosure.
- Signed Myket and Bazaar release artifacts.

## Non-goals for the current build

Do not present these as available: crossfades (Media3 Composition does not support
them yet), 3D cube/pyramid/layer rendering, full roto brush, LUT import, font import,
multi-video-track compositing, remote AI, subscriptions, ads, `.motionx` import/export.
They remain in the model/catalog architecture but are hidden or disabled until real.
