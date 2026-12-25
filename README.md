<div align="center">

# Ellen Joe Launcher

### An Ellen Joe-themed Liquid Glass Minecraft: Java Edition launcher for Android.

**Platform:** Android · **Package:** `com.ellenjoe.launcher`

</div>

---

## About

**Ellen Joe Launcher** is a modified Android Minecraft Java Edition launcher featuring an obsidian-charcoal, shark-crimson, and silver Liquid Glass interface along with an interactive 3D Ellen Joe assistant.

> This project is an independent modified fork. Full credits and thanks go to the original upstream source and authors listed below.

## Features

- Minecraft: Java Edition version management, modloaders, downloads, and launch on Android.
- Ellen Joe Liquid Glass interface (Obsidian Charcoal / Shark Crimson / Frost Silver).
- Interactive 3D Ellen Joe AI assistant (on-device LiteRT-LM, Ollama, or cloud LLM + Kokoro/cloud voice).
- Skins/wardrobe, resource downloads (mods, shaders, modpacks, resource packs, saves, schematics).
- ChunkBase and chunk management tools, multiplayer (Terracotta), gamepad & HUD layout editor.
- Save/import launcher presets & configs and launcher logs.

## Acknowledgements & Original Authors

Thanks to the original open-source projects and authors that made this launcher possible:

- **[RussoViller/Cryogenic-Launcher](https://github.com/RussoViller/Cryogenic-Launcher)** — original Cryogenic Launcher source and author **RussoViller**.
- **[Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)** — upstream base by **MovTery and contributors**.
- **3D Assistant Model** — *"Ellen Joe praying in headphones"* by **[XxDeafYesxx](https://sketchfab.com/XxDeafYesxx)** ([CC-BY-4.0](http://creativecommons.org/licenses/by/4.0/)).

Ellen Joe Launcher customizations by **@ellenjoe023**.

### License / Third-Party Notices

Code inherited from Zalith Launcher 2 and Cryogenic Launcher remains under **GNU GPL v3.0** (see [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE)). Keep original copyright and license notices intact.

Third-party components include (non-exhaustive): cubiomes (MIT), sherpa-onnx (Apache-2.0), Kokoro-82M (Apache-2.0), espeak-ng (GPL-3.0), OpenCC dictionaries (Apache-2.0), Filament (Apache-2.0), LiteRT-LM (Apache-2.0), Oxanium font (OFL-1.1), RootEncoder (Apache-2.0), Miuix (Apache-2.0), Terracotta (AGPL-3.0), Fold Craft Launcher HUD parts (GPL-3.0).

## Build

See [`BUILDING.md`](BUILDING.md).

## Technical Notes

- Install identity (`applicationId`): `com.ellenjoe.launcher`.
- Java/Kotlin package/namespace remains `com.russoviller.cryogenic` for JNI/native `.so` binding compatibility (`ZLBridge`, `ZLNativeInvoker`, `FliteTts`, `SeedNative`).
