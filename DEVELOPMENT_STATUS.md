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

## UI redesign progress (current build)

The first redesign pass is implemented in code:

- Home is now a compact project dashboard: brand + mandatory attribution in the
  header, one creation panel (video / photo / AI), a large "continue editing" card,
  recent project rows, and a restrained premium strip. The oversized marketing hero
  and half-empty action grid are gone.
- Project library: working title search, sort (last edited / created / name / duration),
  grid/list toggle, compact cards, project metadata, and a real new-project sheet with
  name, aspect ratio and frame rate. Video/photo thumbnails are generated at import.
- Editor shell: compact top bar with project meta, a cleaner preview with frame
  stepping and timecode, a five-action bottom dock with a central Add sheet, and a
  simpler layer-action sheet. Timeline paints are hoisted and clips now always show
  video/audio/text lanes with real filmstrip thumbnails.
- Direct media editing: text layers are rendered interactively on the canvas while
  preview composition excludes burned-in text. Drag a selected text to move it, pinch
  to resize or use the corner handle, with a live selection frame. The same TextSpec is
  burned into the export, so preview gestures and output stay consistent.
- Project settings sheet: rename, change aspect ratio / frame rate, with a real
  composition rebuild. Technical metadata is forced LTR so Persian RTL does not scramble
  resolution/fps/duration strings.
- Settings chip groups wrap with FlowRow so they no longer overflow on narrow phones.
- Visual language upgraded: gradient wordmark, aurora backdrops, fixed premium hero
  gradient, gradient primary CTAs, floating glass bottom navigation, project card
  shadows, cyan playhead glow and a gradient Add action in the editor.
- App bottom navigation is a compact floating bar with restrained route fades.
- Preview composition building was moved off the main thread to reduce edit jank.

Still missing from the redesign target: favorites/folders/backup, inline library
playback, background colour/initial duration, canvas pinch/pan/transform handles,
contextual layer toolbar, shapes/drawing/special layers, multi-select/group/timeline
waveforms, the graph editor, and the `.motionx` package flow.

## Feature status

### Foundation — complete

- Kotlin, Compose, Material 3 design system, dark default + light theme.
- Hilt DI, MVVM, repositories, Room, DataStore, WorkManager dependency available.
- Navigation between Home, Video studio, Photo studio, AI studio, Projects,
  Settings, About, editors and Premium placeholder.
- fa-IR RTL / en-US LTR resources for all implemented screens; per-app language switch.
- Clickable `Amiraligrr` attribution on Home, About and Settings, with the required
  bolder word and GitHub link.

### Project library — redesigned core complete

- Real Room-backed project list, generated thumbnails, search, sort, grid/list,
  rename/duplicate/delete with confirmation and a canvas/fps creation sheet.
- Recent and continue-editing surfaces on Home.
- Favorites/folders/import-backup remain for the next pass.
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


## 2026-12 3D Studio milestone

- Added `engine:three` + `feature:three`: GLES3 PBR renderer, primitives/3D text, GLB/glTF/OBJ/STL import, 3D asset library (Explore 3D/My Assets with real downloads/caching/previews), PBR material editor, lights/cameras, ordered per-layer effect stack (30+ effects), universal per-parameter keyframes + curve editor, genuine temporal position/rotational motion blur, preview quality controller (Home + editor, persisted, Auto adaptive), independent PNG/JPEG/MP4 export.
- Main screen now includes Preview Quality section; Home has a 3D Studio entry; Projects library lists 3D projects and opens the 3D editor.
- App launcher/adaptive icons and web favicon/OG icons replaced with the new neon purple icon.
- Verified: JVM tests (`:core:model:test`, `:engine:three:testDebugUnitTest`), instrumentation (`ThreeStudioExportTest`: 33 effect shaders no GL errors, rotational/position motion blur pixel-difference tests, preview quality workload, PNG + MP4 export verification).
- Known limits: mesh vertex/edge/face editing, extrusion/bevel/booleans not implemented; FBX unsupported; depth of field not rendered; area lights approximated.
