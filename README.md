<div align="center">

# Ellen Joe Launcher

### A modern, Liquid Glass-styled Minecraft Java Edition launcher for Android.

**Platform:** Android · **Package:** `com.ellenjoe.launcher`

</div>

---

## About

**Ellen Joe Launcher** is a modified Android launcher build based on [RussoViller/Cryogenic-Launcher](https://github.com/RussoViller/Cryogenic-Launcher) (original author: **RussoViller**). It keeps the core launcher logic (version/mod/asset loading, JVM, renderer) while applying Ellen Joe rebranding and a charcoal + icy blue Liquid Glass UI.

> This project is a modified build, not the official Cryogenic Launcher release. Original creator credits for RussoViller are preserved.

## Features

- Minecraft: Java Edition version management, downloads, and launch on Android.
- Liquid Glass-inspired interface with Ellen Joe charcoal / icy blue / cyan-teal theme.
- Skins/wardrobe, resource downloads (mods, shaders, modpacks, textures, saves, schematics).
- ChunkBase and chunk management tools.
- Multiplayer (Terracotta).
- In-game menu, HUD systems, gamepad support, file manager.
- Launcher Mods (`.cmod`) support (core mod system kept).
- Save/import launcher settings and launcher logs.

## Base project and acknowledgements

This project is based on:

- **[RussoViller/Cryogenic-Launcher](https://github.com/RussoViller/Cryogenic-Launcher)** — original source and original author **RussoViller** (credits preserved).
- Upstream base code includes **[Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)** parts credited to their original authors.

Ellen Joe Launcher modifications by **@ellenjoe023**.

### License / third-party notices

Parts derived from Zalith Launcher 2 / Cryogenic Launcher remain under their applicable licenses (including GPL-3.0 for inherited code). Keep original copyright and license notices.

Third-party components used by the upstream project include (non-exhaustive): cubiomes (MIT), sherpa-onnx (Apache-2.0), Kokoro-82M (Apache-2.0), espeak-ng (GPL-3.0), OpenCC dictionaries (Apache-2.0), Filament (Apache-2.0), LiteRT-LM (Apache-2.0), Oxanium font (OFL-1.1), RootEncoder (Apache-2.0), Miuix (Apache-2.0), Terracotta (AGPL-3.0), Fold Craft Launcher HUD parts (GPL-3.0), PojaRush assets (permission from author as noted upstream).

## Build

See [`BUILDING.md`](BUILDING.md).

## Notes

- Install identity (`applicationId`): `com.ellenjoe.launcher`.
- Java/Kotlin package/namespace remains `com.russoviller.cryogenic` for JNI/native binding compatibility.
- Native JNI-bound classes kept unchanged: `com.russoviller.cryogenic.bridge.ZLBridge`, `com.russoviller.cryogenic.bridge.ZLNativeInvoker`, `com.russoviller.cryogenic.bridge.FliteTts`, `com.russoviller.cryogenic.game.seedmap.SeedNative`.


## Community
- Discord: https://discord.gg/MkAPbjuBhR
