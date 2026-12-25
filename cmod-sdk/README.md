# Launcher Mod SDK (`.cmod`)

Tools to build `.cmod` launcher mods for **Ellen Joe Launcher**.

- `build.sh` — packages a mod folder into a `.cmod` (uses the API in
  `EllenJoeLauncher/src/main/java/com/russoviller/cryogenic/cmod/api`).
- `example/` — complete example mod (launcher-style UI).
- `example-hud/` — API 2 showcase (HUD overlays & chat/walk utilities).
- `example-widgets/` — API 3 showcase (floating in-game widgets).
- `example-client/` — API 4 showcase (client menu skin & in-game client hooks).

```bash
cd cmod-sdk
ANDROID_HOME=/path/to/android-sdk ./build.sh example
```

Requires JDK 17+ and the Android SDK (`platforms` + `build-tools`).

> ⚠ A `.cmod` runs code inside the launcher (and, with API 2+, inside the game). Only install mods from people you trust.
