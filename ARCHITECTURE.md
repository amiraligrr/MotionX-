# MotionX — Architecture

## 1. Principles

1. **The project document is the single source of truth.** Preview and export read the
   same immutable `MotionXProject`; no editor-only state is baked into preview assets.
2. **Non-destructive.** Source media is referenced by content Uri and never rewritten.
   Every visual operation is a value in the project document.
3. **Local-first.** The editor, effects, photo pipeline and on-device AI do not require
   a server. Remote AI is an explicit, consented gateway operation.
4. **The UI never touches a database or a media codec directly.** ViewModels call
   repositories/engines through domain models.
5. **Preview quality may be scaled down; export correctness may not.**

## 2. Module graph

```text
app
 ├── core:model        Versioned project/effect/keyframe models (pure Kotlin, tested)
 ├── core:common       Result types, time/file formatting, coroutine dispatchers
 ├── core:designsystem Theme, typography, brand components, shared UI
 ├── core:database     Room database and project metadata DAO
 ├── core:data         Repositories, DataStore settings/entitlements, project creator
 ├── core:storage      Media probe, MediaStore publication, project file storage
 ├── engine:effects    Effect catalog, keyframes, GLSL effects, text/watermark overlays
 ├── engine:video      Media3 Composition factory, preview controller, Transformer exporter
 ├── engine:photo      Sampled decode, CPU render pipeline, photo filters/exporter
 └── feature/*         Compose screens + Hilt ViewModels
      integrations/*   Billing and ads boundaries (next milestone)
```

Dependency direction: `feature -> engine -> core`; features may depend on `core:data`.
There are no feature-to-feature dependencies.

## 3. Project document

`MotionXProject` (schema version 1) stores:

- canvas (width, height, fps), project type, title, timestamps
- assets (content Uri, kind, duration, dimensions, MIME)
- tracks (video, audio, text, overlay, adjustment) with visibility/lock/mute
- clips with timeline start, trim in/out, speed, volume, effects, text spec, transition
- global effects (adjustment-layer architecture)
- photo document / design document for other project types
- watermark corner

Projects are serialized with `kotlinx.serialization` and stored as JSON in the
`projects.documentJson` Room column. Room also stores denormalized metadata for fast
project lists. `ProjectCodec` owns schema migration; unknown JSON fields are ignored.

### Timeline invariants

- `endMs = startMs + durationMs`; source trim is `[trimStartMs, trimEndMs)`.
- Operations return a new project and are covered by JVM tests (split, trim, duplicate,
  move bounds, text edits, JSON round trip).
- Undo/redo is a bounded immutable history (40 states) to cap memory.

## 4. Video rendering

`CompositionFactory` maps the document to a Media3 `Composition`:

- Video track -> `EditedMediaItemSequence` with clipping, image durations and gaps.
- Audio track -> one sequence per clip so music can overlap and mix.
- Per-clip effects -> `Media3Effects.clipEffects`.
- Global effects -> composition effects (`Composition.Builder.setEffects`).
- Text and watermark -> full-composition transparent bitmaps rendered by
  `CompositionOverlays` and composited by `OverlayEffect` (Persian shaping is handled
  by Android's text stack).
- Export target -> `Presentation` + `FrameDropEffect`; unsupported resolution/codec is
  rejected by `DeviceCapabilities`.

The same composition is used by:

- `VideoPreviewController` (`CompositionPlayer`) for preview
- `VideoExporter` (`Transformer`) for MP4 export

`VideoExporter` runs on the main looper (Media3 requirement), exposes a suspending
cancellable call, verifies the output file with `MediaMetadataRetriever`, and reports
the encoder name/MIME actually used.

### Effects

`EffectInstance` = type id + enabled + time range + float parameters + colors +
per-parameter keyframes + blend/mask metadata. `EffectCatalog` is the registry of
available definitions and presets. Rendering backends:

| Backend | Examples | Implementation |
|---|---|---|
| Color matrix | exposure, contrast, saturation, temperature, filters | `MotionXColorMatrixEffect` |
| Procedural GLSL | glow, lighting, grain/texture, wave/fractal warp, spectral map | `MotionXShaderEffect` + `assets/shaders/*` |
| Transform matrix | shake, pan/Ken Burns | `MotionXTransformEffect` |
| Gaussian blur | blur | Media3 built-in |
| Overlay | text, watermark | `BitmapOverlay` full-frame canvases |

Keyframes are evaluated per frame (`KeyframeEngine`), so animated preview and export
share the same values. Effects that cannot yet be rendered (3D, roto brush, transitions)
are marked `PLANNED` in the catalog and are not exposed as working tools.

## 5. Photo rendering

`PhotoRenderer` is a deterministic CPU pipeline: sampled decode with EXIF orientation ->
rotate/flip/straighten -> normalized crop -> color matrix grade -> blur/sharpen/glow ->
vignette/grain -> text/sticker layers. The preview runs the same code at <=1280 px; the
exporter re-runs it at the requested output size. Photo projects store only the edit
instructions, never flattened pixels.

## 6. Storage and data

- Room `motionx.db`: `projects` metadata + JSON document.
- DataStore `settings`: theme/language/export defaults/watermark corner/AI consent.
- DataStore `entitlements`: verified `PremiumState` only.
- Originals: content Uris with persistable permission when supported.
- Thumbnails: app files `thumbnails/<projectId>.jpg`.
- Exports: app cache -> verified -> published through MediaStore (`Movies/MotionX`,
  `Pictures/MotionX`), no broad storage permission on Android 10+.

## 7. Entitlements and watermark

`EntitlementRepository` derives premium from a verified purchase record and expiry
(including grace), not a boolean in the UI. Free exports set `includeWatermark=true`
and the overlay is rendered into frames; premium runs the same pipeline with the
overlay omitted. This is enforced in the export call sites, not by hiding a preview
indicator.

## 8. AI

- On-device now: histogram-driven enhancement, ML Kit selfie segmentation for transparent
  PNG background removal, ML Kit face detection for 9:16 reframe.
- Planned: authenticated gateway; per-job explicit consent; usage limits; retry/cancel;
  no API keys in the APK. Auto-captions will not be advertised for Persian until a real
  Persian ASR path has been tested.

## 9. Security/privacy

- HTTPS-only network policy for future backend work.
- Secrets only via environment variables; keystore properties are git-ignored.
- Backend authorization, rate limits and purchase verification planned in M11/M13.
- No automatic media upload; AI consent is stored explicitly.

## 10. Performance

- Videos are decoded with hardware codecs through Media3; never loaded fully into RAM.
- Preview bitmaps are downscaled; full-resolution allocation is limited to export.
- Thumbnails and exports stream to disk; effects are GPU shaders where possible.
- Bounded undo history; Room/DataStore work runs off the main thread.
- Export checks free space and device encoder support before starting.
