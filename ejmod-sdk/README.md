# .ejmod example

An `.ejmod` is a ZIP with `manifest.json` at the root. Full schema:
[`docs/ejmod-sdk.md`](../docs/ejmod-sdk.md).

## Example mod

`example-mod/` is a complete, valid mod:

```
example-mod/
  manifest.json
  theme.json
  hud.json
  widgets/notice.txt
```

It requests the two v1 permissions:

- `theme` – applies a purple gradient accent with a tint from `theme.json`;
- `hud.widgets` – adds three HUD catalog entries from `hud.json`
  (FPS, text, and a quick command button).

No code is included. The launcher only reads the JSON and registers the entries.

## Build it

```sh
./build-example.sh
# or, from example-mod/:
zip -X -r ../example-mod.ejmod manifest.json theme.json hud.json widgets
```

Then open the launcher: **Settings › Tentang › Ekstensi › Launcher Mods › Pilih berkas** and
pick `example-mod.ejmod`. Enable/disable it there; the theme follows the enabled state and the
HUD entries appear in the HUD editor while it is enabled.

## Minimal manifest

```json
{
  "apiVersion": 1,
  "id": "com.example.my-mod",
  "name": "My Mod",
  "version": "1.0.0",
  "minLauncherVersion": "1.0.0",
  "author": "Me",
  "permissions": []
}
```

Useful permissions: `theme` (with `theme.json`), `hud.widgets` (with `hud.json`).
