# MotionX — Development Status

Last updated: 2026-12-11
Build: `myketDebug` (debug suffix `.debug`), installed and exercised on Medium_Phone AVD, API 37.

## Verification summary

| Area | Status | Evidence |
|---|---|---|
| Gradle build | Passing | `:app:assembleMyketDebug` |
| Core model unit tests | Passing | 15 JVM tests (keyframes, timeline, codec, history) |
| Real video export test | Passing | Instrumentation on emulator: text + GLSL glow + watermark, 480p H.264, output verified with `MediaMetadataRetriever` |
| Manual 1080p export | Observed | Emulator export success at 1920×1080, 5.6 MB, `c2.android.avc.encoder` |
| Persian RTL | Running | Persian UI seen on emulator; language switch persisted via AppCompat locales |
| Photo export | Implemented, needs device matrix pass | Pipeline + MediaStore writer built |
| On-device AI | Implemented, needs QA | ML Kit segmentation/face detection wired; not yet automated |
| Billing / ads | Not implemented | Deliberately not faked |
| Design studio | Not implemented | Hidden in the current build |
| `.motionx` packages | Not implemented | Schema plan documented |

## Feature status

### Foundation — complete

- Kotlin, Compose, Material 3 design system, dark default + light theme.
- Hilt DI, MVVM, repositories, Room, DataStore, WorkManager dependency available.
- Navigation between Home, Video studio, Photo studio, AI studio, Projects,
  Settings, About, editors and Premium placeholder.
- fa-IR RTL / en-US LTR resources for all implemented screens; per-app language switch.
- Clickable `Amiraligrr` attribution on Home, About and Settings, with the required
  bolder word and GitHub link.

### Project library — complete for current scope

- Real Room-backed project list, thumbnails, rename/duplicate/delete with confirmation.
- Recent projects on Home.
- Search/sort/grid-list/favorites/folders/import-backup remain part of the UI redesign.
- Project creation from the home cards; aspect/fps configuration sheet is next.

### Video editor — real, partial professional surface

Working: multi-clip import, image import, composition preview, play/pause, seek,
timeline zoom, selection, clip move by long-press drag, split, trim, duplicate, delete,
track hide/mute, undo/redo, text overlays (position, colour, background, outline,
shadow, fade/slide/pop/typewriter), music import, clip/track volume, autosave,
per-clip effect stack, effect parameters, keyframes, 100+ effect definitions.

Missing or partially surfaced: transitions (Media3 crossfade limitation), multiple
video tracks/PIP, speed/reverse/freeze, masks/chroma key, roto brush, 3D, full
layer panel, effect stack reorder/copy/paste/presets, timeline waveforms/thumbnails,
multi-select/grouping, project settings, background export service.

### Export — real

Resolution 480/720/1080/1440/2160 (device-checked), H.264/H.265 (device-checked),
AAC, progress/cancel, free-space check, output verification, free-export watermark
burned into rendered frames, premium bypass behind centralized entitlement.

### Effective engine — real subset

GPU: glow family (incl. multi-pass deep glow), 30 lighting presets, 20 texture presets,
wave/fractal warp, spectral map. CPU/Media3: colour matrix grading, filters, Gaussian
blur, transform shake/pan. Keyframe engine with linear/ease/step/bezier has JVM tests.
Planned and hidden: genuine 3D cube/pyramid/layer, roto brush, transitions, LUTs,
curves/wheels UI, mask UI.

### Photo studio — real, QA pending

Interactive crop overlay, rotate/flip/straighten, 16 light/colour/effect sliders,
12 filters, text and sticker layers, layer controls, undo/redo, autosave, JPEG/PNG/WebP,
size/quality options, free/premium watermark policy. Full-resolution export is CPU-based
and should be profiled on low-RAM devices.

### AI Studio — on-device, real subset

Smart enhance (local histogram/colour analysis), background removal (ML Kit subject
segmentation, transparent PNG), smart 9:16 reframe (ML Kit face detection). No uploads.
Auto captions and remote gateway are not implemented.

### Monetization — not started

No billing SDK, no products, no ads. The Premium screen explicitly says store billing
is not connected in this build. The entitlement store and watermark policy are ready
for the providers; this must not be represented as a purchasable release.

## Known issues / risks

1. **Background export**: export runs in a ViewModel; a foreground service is required
   for reliable background/process-death handling.
2. **Transitions**: Media3 Composition does not support crossfades; implementing a
   correct transition engine requires a custom compositor/overlap architecture.
3. **Photo sharpening loop** uses per-pixel Kotlin; profile and move to RenderEffect or
   a shader for larger images.
4. **Text overlay caching** allocates full-composition bitmaps; cap/evict on low-memory
   devices and measure 4K overlays.
5. **Track labels/effect names** remain English in some low-level timeline/shader panels;
   full localization pass is in the redesign milestone.
6. **Design/AI/Project-package surfaces** are absent or hidden rather than faked.
7. **Store billing** is absent; do not upload this build as a monetized release.

## External configuration still required

- Myket and Bazaar developer accounts, approved product IDs, store public keys.
- Tapsell app key and placement IDs, store-specific test devices.
- Release keystore (`keystore.properties`, git-ignored).
- AI gateway URL and backend deployment (only for remote AI; local features work offline).
- Signed privacy policy/terms URLs or bundled legal text before store submission.

## Next actions

1. Complete the Alight Motion-inspired project library, creation sheet and minimal
   editor shell from `docs/UI_REDESIGN_PLAN.md` without breaking the working render path.
2. Add `.motionx` package import/export with schema migration and relinking.
3. Wire Myket/Bazaar billing + Tapsell behind the existing entitlement boundary.
4. Add a foreground export service and interruption recovery.
5. Automated UI tests for the edit → save → reopen → export loop.
6. Backend + admin (non-blocking for local editing).
