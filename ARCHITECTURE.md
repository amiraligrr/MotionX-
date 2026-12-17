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
 ├── engine:three      OpenGL ES 3 3D renderer, PBR/effect shaders, pure math/mesh/model parsers,
 │                     preview quality budget, offscreen EGL export, 3D asset catalog
 ├── feature:three     3D Studio editor UI, timeline/curve editor, effect/material panels,
 │                     asset library, ThreeEditorViewModel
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


## 11. 3D Studio subsystem

- `MotionXProject.scene3d: Scene3DDocument?` (schema v1, serialized with the project JSON) stores objects, hierarchy, transforms, per-channel animation (`Map<String, List<Keyframe>>`), primitive/text/light/camera data, ordered `EffectInstance` stacks, PBR materials with texture URIs and animation tracks, motion-blur settings and imported `ModelAsset3D` references. `ProjectType.THREE_D` identifies 3D projects.
- `core:model` owns pure scene editing/evaluation (`Scene3DEngine`, `SceneEvaluator` inputs, `Effect3DCatalog`, `Material3DPresets`, `PreviewQualitySettings`, `RenderBudgetCalculator`, `AdaptivePreviewController`), keeping preview and export on identical keyframe math.
- `engine:three` contains pure-Kotlin math (`Mat4`, `OrbitCamera`, `Picking`), procedural mesh builders with Loop subdivision, GLB/glTF/OBJ/STL parsers, the GLES 3.0 renderer and shaders, `SceneSurfaceView` (Auto quality controller + real FPS/heap stats published to `PreviewRuntime`), and `SceneExporter` (offscreen EGL frame render; MediaCodec/MediaMuxer MP4). FBX import throws a clear unsupported-format error.
- Rendering pipeline: background sky/floor-grid shader → shadow map (directional or spot, PCF) → plain objects PBR pass → objects with enabled effects rendered to an isolated premultiplied layer, processed through their ordered effect chain, then composited → particles → temporal motion-blur accumulation (multi-sample shutter offsets with per-object position/rotation/scale flags) → SSAO → FXAA/display. Preview quality selects resolution scale, supersampling, shadow/PCF, AO, reflection/lighting paths, effect sample budget and motion-blur sample count. Export always uses `PreviewQualityPresets.exportQuality()` (full resolution, 4096 texture limit, max shadow, 8 motion-blur samples, max effects) regardless of preview settings.
- Asset library downloads from `ThreeAssetCatalog` (Khronos glTF Sample Assets URLs + license/attribution), caches local files, extracts embedded textures on import and stores My Assets + favourites + custom presets in `filesDir/three_library.json`.
- Preview Quality preferences persist in DataStore (`preview_quality_3d`) and are visible on Home and in the editor. `PreviewRuntime` holds last real measured stats; nothing is fabricated.
