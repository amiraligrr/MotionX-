# MotionX — Testing

## Automated tests

```bash
./gradlew :core:model:test
./gradlew :app:connectedMyketDebugAndroidTest
```

### Current JVM tests (`core:model`)

- Linear, step, ease and cubic-bezier keyframe evaluation.
- Effect enabled/time-range checks.
- Append/split/trim/delete/duplicate/move invariants.
- Text clip creation/update and project JSON round trip.
- Bounded undo/redo.

### Current instrumentation test (`app`)

`ExportPipelineTest` copies a bundled 6-second test video into app storage, builds a
project with:

- one video clip,
- a real GLSL `motionx.glow.soft` effect,
- a timed text overlay,
- a free-export MotionX watermark,

then exports 480p H.264 using the same `VideoExporter`/`CompositionFactory` as the app.
It verifies:

- output file exists and is non-empty,
- duration is within the source range,
- encoded dimensions are correct,
- a frame can be decoded from the result,
- no frame-processing error occurs (shader compilation + overlay rendering are exercised).

This test **passed** on the Medium_Phone API 37 emulator on 2026-12-11.

## Manual checklist (current build)

1. Home: branding, clickable `Amiraligrr` → GitHub, recent projects update.
2. Create video from picker; multiple clips append to timeline.
3. Preview play/pause, seek; select clip; split, trim, duplicate, delete; undo/redo.
4. Add text; edit text; add music; adjust volume; hide/mute tracks.
5. Add a glow/lighting/texture effect; adjust a slider; add a keyframe.
6. Export free 720p: progress, cancel, output plays, watermark visible.
7. Export premium path (entitlement test build): no watermark.
8. Close and reopen project: edits persisted; source media untouched.
9. Photo: crop handles, rotate, flips, sliders, filter, text layer, export.
10. AI: smart enhance, background removal PNG, smart reframe; original files intact.
11. Language switch fa/en, RTL layout, restart persistence.
12. Low storage: export refuses before starting with a clear error.
13. Device without HEVC: H.265 chip disabled and export blocked.

## Known test gaps

- No UI/instrumentation test yet for save → process death → reopen.
- No automated audio-sync assertion; manual playback check only.
- No photo export test yet; CPU sharpen/blur needs profiling on 108 MP inputs.
- No real premium entitlement path without store SDKs.
- No test for interrupted export recovery (foreground service planned).
- No 4K/1440p test on the current emulator (software encoder limits).

## Device matrix (planned)

At minimum: API 26/28 legacy storage, API 33+ granular media permissions, Android 14/15/16,
low-RAM 3 GB devices, devices with H.264-only encoders, portrait/landscape tablets,
Persian RTL and English LTR configurations.
