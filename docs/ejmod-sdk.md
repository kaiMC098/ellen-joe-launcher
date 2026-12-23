# Launcher Mods (.ejmod) SDK

**Schema:** `apiVersion` **1** · **Status:** Phase 4 (safe capabilities only)

An `.ejmod` is a ZIP file with a `manifest.json` at the root plus optional resources
(`theme.json`, `hud.json`, assets under `widgets/`). It extends the launcher with a theme
preset and/or extra HUD widget catalog entries.

**A mod never runs code.** There is no entry point, no scripting and no native library.
Version 1 only understands declarative JSON. Anything else in the archive is rejected
(see [Security](#security)).

## Folder layout inside the ZIP

```
manifest.json          required
theme.json             optional, needs permission "theme"
hud.json               optional, needs permission "hud.widgets"
widgets/<file>         optional assets (txt, json, png, jpg, jpeg, webp)
README.md              optional
LICENSE                optional
icon.png               optional
```

Any other entry, a nested folder, an absolute path or a `..` segment makes the whole package
invalid. Directory entries are ignored.

## manifest.json

| Field                | Type            | Required | Rules                                                        |
| -------------------- | --------------- | -------- | ------------------------------------------------------------ |
| `apiVersion`         | integer         | yes      | Must be `1` for this launcher.                                 |
| `id`                 | string          | yes      | Lower-case reverse-domain, 2–5 segments: `com.example.my-mod`. Unique per installed mod. |
| `name`               | string          | yes      | Display name, 1–64 chars.                                     |
| `version`            | string          | yes      | Numeric release: `1.0.0`, `1.2` (optional `-rc1` suffix).      |
| `minLauncherVersion` | string          | yes      | Same format as `version`. The mod is refused on older launchers. |
| `author`             | string          | yes      | 1–64 chars.                                                   |
| `description`        | string          | no       | Up to 240 chars, shown in Launcher Mods.                       |
| `permissions`        | array of string | yes      | May be empty. Unknown values are rejected.                    |

Unknown manifest keys are ignored, so a newer mod can carry extra metadata.

### Permissions

| Permission    | Allows                                       |
| ------------- | -------------------------------------------- |
| `theme`       | Read `theme.json` and apply its colors.       |
| `hud.widgets` | Read `hud.json` and register its HUD widgets. |

Declaring a permission without its resource file (or shipping the file without the permission)
is an error. A mod with `[]` permissions installs but has no effect.

## theme.json

```json
{
  "accent": "6B4BD1",
  "accentEnd": "C04B9C",
  "tintHue": 280,
  "tintTone": 55,
  "themeMode": "dark"
}
```

| Field       | Required | Meaning                                                              |
| ----------- | -------- | -------------------------------------------------------------------- |
| `accent`    | yes      | Six hex digits (a leading `#` is allowed). Applied as the launcher accent. |
| `accentEnd` | no       | Second color: the accent becomes a horizontal gradient.               |
| `tintHue`   | no       | 0–359. Turns on the "UI color" tint used by Settings › Display.       |
| `tintTone`  | no       | 0–100, needs `tintHue`.                                                |
| `themeMode` | no       | `dark`, `amoled`, `light` or `custom`.                                 |

The theme is applied in memory through the same accent mechanism as Settings. It is **not**
written to `settings.json`: disabling the mod brings the saved accent back.

## hud.json

```json
{
  "widgets": [
    { "id": "fps_badge", "label": "FPS", "kind": "fps", "xPercent": 4, "yPercent": 4 },
    { "id": "hello", "label": "Hello", "kind": "text", "properties": { "text": "Halo!" } },
    { "id": "home", "label": "/home", "kind": "action:command",
      "properties": { "command": "/home", "action": "toggle" } }
  ]
}
```

| Widget field  | Required | Rules                                                         |
| ------------- | -------- | ------------------------------------------------------------- |
| `id`          | yes      | Lower-case, 1–24 chars: `[a-z][a-z0-9._-]*`, unique in the mod. |
| `label`       | yes      | 1–48 chars.                                                   |
| `kind`        | yes      | `fps`, `cps`, `text` or `action:command`.                      |
| `description` | no       | Up to 160 chars.                                              |
| `xPercent`    | no       | 0–100, default 50.                                            |
| `yPercent`    | no       | 0–100, default 50.                                            |
| `properties`  | no       | Up to 8 string pairs, key ≤ 24 chars, value ≤ 120 chars.       |

`action:command` widgets must have a non-blank `command` property. The command is only stored on
the HUD button; the mod SDK itself never executes it. `text` widgets usually carry `text`.

Each widget becomes a HUD catalog entry with a namespaced kind
(`mod:<mod tag>:<widget id>`) and the original kind/mod id in its properties
(`baseKind`, `mod`), so two mods can offer a "text" widget without collisions.
The entries appear in the HUD editor while the mod is enabled and disappear when it is disabled.

## Security

- **Zip Slip guard:** every entry name is resolved with `SafePaths.resolveInside` before it is
  read or extracted; `..`, absolute paths and symlinked parents are rejected.
- **Caps:** at most 64 entries, 1 MiB per entry (64 KiB for the manifest), 4 MiB unpacked,
  8 MiB archive.
- **Allowlist:** only the files in the layout above are accepted.
- **Isolation:** every load/parse/apply is wrapped in try-catch. A broken enabled mod is
  disabled automatically, written to the launcher log (`LauncherLog`, tag `LauncherMods`) and
  shown as broken in Launcher Mods. It never crashes the launcher.
- **Conflicts:** two enabled theme mods are flagged; only the first one is applied.
- **No code execution, no network, no native libraries.**

## Install location and state

Mods live in `<launcher data folder>/launcher-mods/<mod id>/`. The enabled flag is kept in
`launcher-mods/state.json` (written atomically). Installing the same id twice is refused; the
Launcher Mods screen can update (replace) an existing mod and keeps its enabled flag.

## Building an .ejmod

Any ZIP tool works; `manifest.json` must be at the ZIP root (not inside a folder):

```sh
cd my-mod
zip -X -r ../my-mod.ejmod manifest.json theme.json hud.json widgets
```

See [`ejmod-sdk/README.md`](../ejmod-sdk/README.md) and the runnable example in
[`ejmod-sdk/example-mod`](../ejmod-sdk/example-mod).

## Versioning

`apiVersion` is the schema version. The launcher supports version 1 and refuses newer ones with
an "unsupported apiVersion" error, so old launchers fail cleanly instead of misreading a new mod.
A future schema bump will keep version 1 readable as long as possible; new optional fields do
not need a bump because unknown fields are ignored.
