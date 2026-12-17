# MotionX

**Professional video, photo, design and AI creative studio for Android.**

`founded by Amiraligrr, for everyone, everywhere`

MotionX is a local-first creative application: media is decoded and rendered on the
device, projects are non-destructive, and source files are never modified. The video
preview and the final MP4 export are produced from the same Media3 `Composition`, so
what the editor shows is what the encoder writes.

Repository: https://github.com/amiraligrr/MotionX-
website : https://motionx.amiraligrr.ir

---

## Development status

This repository is an actively developed production foundation, not a finished store
release. The current build has a working project library, a real Media3 video editor and
exporter, a real photo pipeline, and three on-device AI tools. Billing, Tapsell ads,
the design studio, editable `.motionx` packages and the full Alight Motion-inspired
redesign are the next milestones. See [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md).

### Implemented and running on an emulator

- Multi-module Kotlin/Compose application with Hilt, Room, DataStore and versioned JSON projects.
- Persian (RTL) and English (LTR) UI with per-app language switching.
- Project library backed by Room, rename/duplicate/delete, thumbnails and autosave.
- **Video editor**: import video/image, real multi-track timeline, split, trim, duplicate,
  delete, move, track visibility/mute, undo/redo, text overlays, music, per-clip volume.
- **Video preview and export** share one Media3 composition. Real MP4 export with H.264/H.265,
  AAC, 480p–4K, progress and cancellation, device encoder capability checks, verified output.
- **Effects engine**: unified effect/keyframe model, GPU GLSL glow/lighting/texture/warp/spectral
  effects, color-matrix grading, filters, shake/pan transforms, animated parameters.
- **Watermark**: burned into the rendered frames for free exports; premium entitlement disables it.
- **Photo studio**: interactive crop, rotate/flip, straighten, light/color/effect controls,
  filters, text/sticker layers, undo/redo, JPEG/PNG/WebP export, free-export watermark.
- **AI Studio (on-device)**: smart enhancement (histogram analysis), background removal
  (ML Kit subject segmentation), smart 9:16 reframe (ML Kit face detection).
- Real instrumentation export test passed on the emulator, including text, a GLSL glow
  effect and the watermark (see [docs/TESTING.md](docs/TESTING.md)).

### Not implemented yet — do not ship as complete

- Myket/Bazaar billing providers and verified subscriptions.
- Tapsell ads and rewarded credits.
- Design Studio and template canvas editor.
- `.motionx` project package import/export and `.motionxcc` presets.
- AI auto-captions/remote AI gateway.
- Background export foreground service, transitions/crossfades, multi-video-track
  compositing, 3D effects, roto brush and the full layer/project-library redesign.

These are tracked in [PROJECT_PLAN.md](PROJECT_PLAN.md) and
[DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md). No placeholder screen in this build
claims that an unimplemented feature works.

---

## Build

Requirements: JDK 17, Android SDK 36, Gradle 8.14.3 (wrapper included).

```bash
./gradlew :app:assembleMyketDebug
./gradlew :app:assembleBazaarDebug
./gradlew :core:model:test
./gradlew :app:connectedMyketDebugAndroidTest
```

The project uses two store flavors that share all source:

```bash
./gradlew :app:assembleMyketRelease
./gradlew :app:assembleBazaarRelease
```

Release signing is read from a local `keystore.properties` which is git-ignored.
Store SDKs, product IDs, Tapsell placement IDs and the AI gateway URL are external
configuration and are not committed.

## Modules

```text
app
core/    model, common, designsystem, database, data, storage
engine/  effects, video, photo
feature/ home, projects, video, photo, ai, design, settings, about
integrations/ billing, ads
```

See [ARCHITECTURE.md](ARCHITECTURE.md) for the module graph and rendering pipeline.

## Branding

The visible developer attribution underneath the MotionX logo is mandatory and is
also rendered into the app's About screen. The `Amiraligrr` word is bolder and links
to https://github.com/amiraligrr.

The MotionX wordmark and free-export watermark are original assets. Third-party
typefaces are used under the SIL Open Font License; see
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## 3D Studio (new)

The app now includes a full 3D motion-graphics studio built on an original OpenGL ES 3
renderer (`engine:three` + `feature:three`):

- Live PBR viewport: orbit/pan/zoom, perspective/orthographic, front/back/left/right/top/bottom views, grid/axes, guides, snapping, transform gizmo (move/rotate/scale, global or local axes), tap selection and cyan selection outline.
- Real scene objects: cube, sphere, cylinder, cone, torus, plane, custom superellipsoid, 3D text, lights (directional/point/spot/area), cameras, imported models, groups; hierarchy, parent/ungroup, multi-select, duplicate, rename, hide, lock, reorder, pivot at object origin, per-object motion blur controls, non-destructive Loop subdivision.
- PBR material editor: base colour, metallic, roughness, emission, opacity, texture/normal/roughness/metallic/emissive maps, 12 presets, per-model material slots and live GL updates.
- More than 30 GPU effects (blur, colour, lighting, distortion, stylisation, texture) with an ordered non-destructive stack per layer. Every effect parameter has its own independent keyframe track with a visual curve editor (linear, ease in/out, hold, custom Bézier).
- Genuine motion blur: temporal sub-frame scene rendering driven by evaluated position, rotation and scale animation; rotational blur uses real angular velocity and shutter angle, producing curved/rotational trails rather than plain linear blur. Per-object and global controls, preview sample budget from Preview Quality.
- Preview Quality section on the main screen and in the editor: Auto, Ultra Low, Low, Medium, High, Ultra presets plus advanced resolution, texture, shadow, AA, AO, reflection, lighting, FPS cap, particle, motion-blur and effect quality controls. Auto uses real measured FPS with hysteresis and cooldown; all statistics shown are measured or explicitly labelled estimates. Preferences persist in DataStore.
- Final export is independent from preview quality: PNG/JPEG frames and H.264 MP4 video always render with the fixed high-quality export budget via an offscreen EGL context, with progress and cancellation.
- 3D asset library: Explore 3D downloads official Khronos glTF Sample Assets (CC0/CC-BY-4.0) with license/attribution metadata, progress, cancellation, offline cache, favourites and live 3D pre-import preview; My Assets stores downloaded/imported models. Imports support GLB, glTF 2.0 (embedded buffers), OBJ and STL; FBX is rejected with a clear message instead of failing silently.
- Projects integrate with the existing Room/JSON pipeline (`MotionXProject.scene3d`, `ProjectType.THREE_D`), autosave, undo/redo (40 states) and the project library.

Known limits (honest scope): vertex/edge/face editing, extrusion/bevel and boolean mesh
ops are not implemented; FBX import is unsupported; depth-of-field is not rendered;
area lights are approximated as soft point lights. The parametric primitives, Loop
subdivision, PBR materials, lighting, effects and animation are fully functional.
