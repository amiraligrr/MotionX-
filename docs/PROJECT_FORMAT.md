# MotionX Project and Preset Formats

Status: schema v1 is implemented for local persistence; the `.motionx` archive and
`.motionxcc` preset are designed but not implemented yet.

## Internal document (implemented)

`MotionXProject` is serialized by `ProjectCodec` with `kotlinx.serialization`, stored in
Room `projects.documentJson`, and listed through denormalized columns.

```json
{
  "id": "uuid",
  "schemaVersion": 1,
  "title": "My project",
  "type": "video",
  "canvas": { "width": 1920, "height": 1080, "fps": 30 },
  "assets": [
    { "id": "uuid", "uri": "content://...", "kind": "VIDEO", "durationMs": 10000 }
  ],
  "tracks": [
    {
      "id": "uuid",
      "type": "VIDEO",
      "clips": [
        {
          "id": "uuid",
          "assetId": "uuid",
          "startMs": 0,
          "durationMs": 10000,
          "trimStartMs": 0,
          "trimEndMs": 10000,
          "effects": [
            {
              "id": "uuid",
              "typeId": "motionx.glow.soft",
              "enabled": true,
              "params": { "intensity": 0.35 },
              "colors": { "color": "#FFFFD8A8" },
              "keyframes": { "intensity": [ { "timeMs": 0, "value": 0 } ] }
            }
          ]
        }
      ]
    }
  ],
  "globalEffects": [],
  "watermark": "BOTTOM_END"
}
```

Rules:

- Unknown fields are ignored so newer projects can be opened by older code without
  losing them in memory; unsupported features must warn, not silently disappear.
- `schemaVersion` is incremented and migrated in `ProjectCodec.migrate`.
- Asset Uris are content Uris; missing assets must be reported and relinkable.

## `.motionx` package (planned)

A ZIP with a fixed, documented layout:

```
project.json           # versioned MotionXProject document (schemaVersion >= 2)
manifest.json          # app version, createdBy, asset list, hashes, licenses
assets/                # optional embedded media when the user chooses "include media"
fonts/                 # embedded fonts only when licensing permits
luts/                  # imported LUT files
presets/               # optional effect/CC presets used by the project
thumbnail.jpg
```

Import validation:

1. ZIP signature and entry count/size limits (no zip-slip paths).
2. `manifest.json` presence and checksums.
3. `project.json` schema parse + migration.
4. Unknown effects are preserved as opaque metadata with a warning.
5. Missing assets → relink flow; assets without embedding are listed with expected type.
6. Premium-only features → clear warning (do not silently remove).
7. Fonts missing → fallback + warning.

Export options:

- Project only (no media).
- Project + required assets (size warning).
- Selected layer/composition where supported.
- Share through Android's share sheet; no automatic upload.

## `.motionxcc` color preset (planned)

A small JSON or ZIP with:

```json
{
  "format": "motionxcc",
  "version": 1,
  "name": "Teal & Orange",
  "author": "user",
  "parameters": { "temperature": 0.2, "contrast": 0.15, "saturation": 0.2 },
  "colors": {},
  "keyframes": {},
  "mask": null
}
```

Import/export through the same validation and share mechanisms. Presets never contain
media or personal data.

## Compatibility

- Schema migrations are additive and tested with fixture JSON files.
- The project format is designed so preview and export can reconstruct every visual
  instruction; no flattened thumbnails are used as edit data.
