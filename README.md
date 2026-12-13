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
