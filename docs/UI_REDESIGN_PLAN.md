# MotionX — Professional Editing Workflow Redesign

Status: planned, incremental. The existing working render path must not regress.

## Reference and identity

The workflow is inspired by the *idea* of Alight Motion — layer-first editing, a minimal
canvas, a single add action, contextual tools — but all assets, icons, layout decisions and
animations are original MotionX work. No proprietary screens or artwork are copied.

Design principles:

1. Minimal by default; advanced controls appear only for the selected layer/tool.
2. A single primary action in the editor: **Add (+)**.
3. Canvas is the hero; timeline is compact and scrollable.
4. One tool at a time in a bottom panel, never a wall of buttons.
5. Every layer created is real, editable, undoable and exportable.

## Design tokens (already implemented in `core:designsystem`)

- Dark default: `#07080B` background, `#0F1117` surface, `#8B5CF6` primary,
  `#22D3EE` secondary, `#FFB547` premium accent.
- Light theme complete; no hard-coded screen colours.
- Vazirmatn for Persian/Latin UI; Space Grotesk for the wordmark.
- 6/10/14/20/28 dp shape scale; 4/8/12/16/20/24 dp spacing; 44–50 dp touch targets.
- Motion: 150–250 ms fades/slides only; no decorative loops.

## Screen architecture

### 1. Project Library (Home)

```
[ brand + attribution ]                    [ search ] [ sort ] [ grid|list ]
[ Create + ]  [ Import project ]
[ Continue editing — recent project hero ]
[ Favorites / Folders chips ]
[ Project cards / rows: thumbnail, title, resolution · fps · duration, modified, ⋮ ]
[ bottom navigation: Home · Video · Photo · AI · Projects ]
```

- `ProjectSummary` will gain `favorite`, `folderId`, `previewPositionMs`, `progress`.
- Inline playback: tap a thumbnail → compact `CompositionPlayer` preview; full screen
  button; resume from saved position; uses the real composition (not a preview bitmap).
- Creation sheet: name, aspect preset (16:9, 9:16, 1:1, 4:5, 4:3, Custom), width/height,
  fps (24/25/30/50/60), background colour, initial duration. Preferences persisted in
  DataStore.
- Context menu: rename, duplicate, delete (confirm), favorite, move to folder, share
  project file, export package.
- Search/sort: updated, created, name, duration. Grid/list toggle persisted.

### 2. Minimal Editor

```
[ ← ][ project name ][ undo ][ redo ][ settings ][ play ][ export ]
[                    canvas + gestures                       ]
[                contextual layer toolbar                    ]
[ timeline: toolbar | ruler | playhead | layers              ]
[ + ]  [ tool hints for selection ]              [ zoom ]
```

- Top bar hides export/settings labels on narrow screens; icons keep content descriptions.
- Canvas supports pinch zoom, pan, fit, reset, tap selection, drag, transform handles,
  guides/safe areas toggle, and frame stepping.
- Bottom contextual toolbar: Move · Colour · Effects · Motion · Transform · Blend ·
  Mask · Timing · Layer. Only relevant items are enabled for the selected layer type.
- Add (+) opens a single sheet: Media, Text, Shapes, Drawing, Objects, Audio, Special
  Layers. Each action creates a real clip/layer with defaults and selects it.
- Timeline: layer rows with icon, name, thumbnail/waveform, start/end, visibility,
  lock, mute, selection; horizontal scroll + zoom; frame-accurate playhead; reorder,
  duplicate, delete, group, multi-select, copy/paste, snap, expand/collapse.
- Long-press clip = context menu; drag = move; handles = trim.

### 3. Contextual panels

| Selection | First panel | Advanced panels |
|---|---|---|
| Video/image | Transform | Effects, Colour, Motion, Blend, Mask, Timing |
| Text | Typography | Fill/stroke/shadow/background, animation, layout |
| Shape | Shape | Fill/gradient, stroke, corner radius, animation |
| Audio | Volume | Fade, trim, sync, speed, waveform |
| Adjustment | Effect stack | CC, masks, opacity, preset save |
| 3D | Transform 3D | Camera, depth, lighting, render mode |

### 4. Effects Studio

- Search, category rail, favourites and recent.
- Effect cards: name, description, free/premium badge, one-tap apply.
- Apply → parameter sheet with enable/reset/duplicate/remove/keyframe.
- Effect stack view: reorder (drag), enable, duplicate, remove, copy/paste/stack preset.
- Only effects with real rendering backends are shown as available. Planned effects
  (3D, transitions, roto) remain hidden until the render path exists.

### 5. Motion / keyframes

- Keyframe diamonds on parameter rows and a graph editor sheet.
- Add/delete/move/copy/paste/multi-select; previous/next navigation.
- Linear, ease in/out/in-out, hold, cubic-bezier presets + custom curve.
- Graph editor shows value curves with handles; numeric input for precision.
- Rendering uses `KeyframeEngine` so preview and export match.

## Implemented in the current build

- Home dashboard reorganized around one creation panel, continue-editing card and
  compact recent-project rows; attribution remains under the wordmark.
- Project library search/sort/grid-list, compact cards and a real creation sheet
  (name, aspect ratio, frame rate) feeding the actual project creator.
- Real imported-media thumbnails.
- Minimal editor top bar, frame-step preview controls, five-action dock with an
  Add-content sheet and a separate layer-actions sheet.
- Three always-visible timeline lanes with localized labels, hoisted drawing paints,
  real clip filmstrip thumbnails and a compact zoom control (time flows LTR inside the
  scroll area so RTL layouts still start at the project head).
- Direct-manipulation text on the preview: tap to select, drag to move, pinch or drag
  the corner handle to resize, with the same TextSpec burned into export.
- Project settings sheet for name, canvas aspect and frame rate.
- Compact floating bottom navigation and page fades; FlowRow settings chips.
- Premium visual language: gradient X wordmark, aurora surfaces, a fixed dark studio
  hero in both themes, gradient CTAs, project card elevation and a cyan-glow playhead.
- Composition building moved off the main thread for smoother edits.

## Incremental delivery

| Phase | Deliverable | Risk control |
|---|---|---|
| R1 | Project library search/sort/grid/list/favorites/rename/delete via existing repository | Keep current Home/Projects screens until new components are verified |
| R2 | Creation sheet + preferences; no editor changes | Reuse ProjectCreator and existing project model |
| R3 | Minimal editor shell around existing CompositionPlayer/Transformer | Do not change CompositionFactory; only re-layout |
| R4 | Add (+) sheet and layer creation for text/shapes/media | New layer types extend the model with defaults and tests |
| R5 | Contextual toolbar and transform controls | Existing effect stack remains available |
| R6 | Timeline multi-select/snap/group/waveforms | Add command layer over TimelineEngine |
| R7 | Effects Studio/stack improvements and presets | Rendering untouched |
| R8 | Motion graph editor | Keyframe model already supports easing/bezier |
| R9 | `.motionx` package import/export | Schema versioning first |
| R10 | Localization/accessibility/performance pass | Screen-by-screen checklist |

## Current gaps vs. this plan

The current build already has a polished shell, project list, real editor/export, effect
studio and photo/AI tools. Missing from the redesign target: search/sort/folders,
inline previews, creation sheet, canvas gestures/selection, unified Add (+), contextual
layer toolbar, timeline multiselect/group/waveform, graph editor, project packages.
