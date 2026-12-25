<div align="center">

# ❄️ Cryogenic Launcher

### A modern, futuristic and gamer-focused Minecraft launcher experience for Android.

**Release:** `r2.1.0` · **Platform:** Android · **Package architecture:** `arm64-v8a / armeabi-v7a`

[RussoViller WebPage](https://russoviller.github.io/RussoViller-WebPage/index.html#inicio)

</div>

---

## About

**Cryogenic Launcher** is an Android launcher **created by RussoViller**. It aims to bring Minecraft: Java Edition-related features together in a modern interface with its own visual personality, inspired by ice, futuristic technology and gaming aesthetics.

Its visual identity combines dark panels, translucent surfaces, glowing outlines, and shades of ice blue, cyan and turquoise. The goal is to create the feeling of a futuristic, frozen system while keeping navigation and features organized.

> **Cryogenic Launcher — created by RussoViller.** Any copy, modified or not, must keep the creator's credits, and no one may claim to be its creator or owner (see [RVCLapk1.1](RVCLapk1.0.md)).
>
> **Cryogenic Launcher is an independent project, and its official version is developed and published by RussoViller.** It is not an official Zalith Launcher 2 product, is not endorsed by the Zalith Launcher 2 developers, and must not be represented as the original project.

## ✨ Features

- **Customization:** themes, custom colors, home screen wallpapers, rest mode and the theme studio.
- **Liquid Glass**
- **Skins:** save your skins in the Wardrobe and install new skins and capes from skin sites right inside the launcher.
- **Download center:** mods, shaders, modpacks, textures, schematics and worlds.
- **Schematics:** search and download builds, farms and machines from The Schematic Index straight into your version's `schematics` folder, also from the in-game menu.
- **TikTok Live:** stream your game to TikTok straight from the launcher.
- **Streamer mode:** widgets, images, GIFs and texts on your live, inside and outside the game, with an Overlay editor for 16:9 and 9:16.
- **ChunkBase**
- **Delete Chunks:** erase unwanted chunks from your world to free up space!
- **Multiplayer (Terracotta):** create or join a room with friends over the internet, right from the in-game menu.
- **CryoMods API 4:** launcher mods that run inside Minecraft Java like a client (any version and loader), client style menus and a customizable Cryo-Mode menu.
- **Menu skins:** a CryoMod can change the whole Cryo-Mode menu by itself when it is turned on (cards, sidebar or click GUI columns), with its own modules, settings, buttons and HUD widgets (keystrokes, CPS, armor durability, coordinates, effects, compass), without any Minecraft mod.
- **World effects for CryoMods:** game info, entities, player events (hits, damage, jumps, steps) and drawing in the world (trails, rings, hitboxes, cosmetics).
- **YSM Models:** send Yes Steve Model models straight to your version and organize them in folders!
- **In-game menu:** music player, ChunkBase, textures, shaders and schematics without leaving the game.
- **Quick version switch:** long-press the version card on the home screen to switch versions.
- **Clean main card:** double tap the home main card to hide its info and show only the wallpaper (remembered).
- **Hyoka (v1.4):** the launcher's animated 3D assistant (sofa button): sits on her armchair, stands up, waves, blinks, talks with lip movement, jumps when touched and reacts when you touch her head, her hair or either foot, can be turned 360°, breathes, gestures while talking and makes random remarks while idle. She teaches the launcher step by step, checks the Minecraft Wiki for game questions and can install the Zalith Optimized modpack (Fabric, Forge or NeoForge) when asked (she fetches the button and the standard modpack installation runs), opens the game on any installed version (the Play button appears in her palm) and remembers the conversation until the chat is cleared or the room is closed. Chat with a natural offline neural voice or realistic cloud voices (Fish Audio, ElevenLabs, OpenAI, Pollinations), in Portuguese, Mandarin Chinese or English following the launcher language, using local AI (Gemma 4 / Qwen 3 / Qwen 3.5 on device, including the Gemma 4 12B "Super Intelligent" option for devices with 12 GB of RAM, or Ollama), cloud AI (Gemini, Groq, Pollinations, OpenAI or any OpenAI-compatible service) or automatic selection based on the device's hardware.
- **HUD systems:** Cryogenic, FCL and PojaRush HUDs, each with its own editor (launcher style with Liquid Glass), including a special mouse action to turn the virtual mouse on/off in game.
- **Secondary Version:** play a second version in a floating window over the game.
- **Automatic touch:** hold to break blocks, tap to hit, place or interact.
- **Nick icon:** the launcher icon next to the nick of everyone who plays with Cryogenic Launcher.
- **Gamepad support**
- **File manager**
- **CryoMods:** mods for the launcher itself.
- **Save Settings:** export and import your whole launcher setup.
- **Launcher Logs:** view, share, download or clear the launcher logs and crash logs.

## 🧬 Base project and acknowledgements

Cryogenic Launcher is **RussoViller's own project**, with its own name, visual identity, interface, features and direction. It started from the code of **[Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)** as a development base, and the parts of the code that come from it are credited to their original authors.

Cryogenic Launcher is not the official Zalith Launcher 2 project and is not affiliated with or endorsed by its developers.

**License of the inherited code:** the parts derived from Zalith Launcher 2 follow its license, **GNU GPL-3.0**, including the additional terms published by its authors. In practice this means:

- The original copyright and license notices in the inherited code are kept.
- The source code of each release is made available.
- The app keeps a different name from the original and shows, in the app, that it is a modified version, as the Zalith Launcher 2 terms require.

The ChunkBase tab uses **[cubiomes](https://github.com/Cubitect/cubiomes)** (MIT License) for biome and structure generation.

Hyoka's voice uses **[sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)** (Apache-2.0) with the **[Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M)** model (Apache-2.0, downloaded only with the user's permission; her fixed lines ship already recorded with it, so the animations never wait for the voice) and **[espeak-ng](https://github.com/espeak-ng/espeak-ng)** phoneme data (GPL-3.0); Simplified/Traditional Chinese conversion uses the **[OpenCC](https://github.com/BYVoid/OpenCC)** dictionaries (Apache-2.0). Her 3D view uses **[Filament](https://github.com/google/filament)** (Apache-2.0), and on-device AI uses **[LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM)** (Apache-2.0).

Other credits: the game loading screen uses the **[Oxanium](https://github.com/sevmeyer/oxanium)** font (SIL Open Font License 1.1); the TikTok live uses **[RootEncoder](https://github.com/pedroSG94/RootEncoder)** (Apache-2.0); the scroll effect comes from **[Miuix](https://github.com/compose-miuix-ui/miuix)** (Apache-2.0); the multiplayer uses **[Terracotta](https://github.com/burningtnt/Terracotta)** by Burning_TNT (AGPL-3.0), integrated the same way as in Zalith Launcher 2; the FCL HUD system ships the default HUD of **[Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher)** (GPL-3.0); the PojaRush HUD icon and the PojaRush Bedrock HUD system come from **[PojaRush](https://github.com/WandersTest3/Pojarush_Test3)** by WandersTest3, used with the author's permission.

**References:**
- [Zalith Launcher 2 — official repository](https://github.com/ZalithLauncher/ZalithLauncher2)
- [cubiomes — official repository](https://github.com/Cubitect/cubiomes)
- [GNU GPL-3.0 — license text](https://www.gnu.org/licenses/gpl-3.0.html)

## 📱 Release information

| Item | Details |
|---|---|
| Application | Cryogenic Launcher |
| Version | `r2.1.0` |
| APK filename | `CryogenicLauncher-r2.1.0-arm64-v8a.apk/CryogenicLauncher-r2.1.0-armeabi-v7a.apk` |
| APK filename (IS) | `CryogenicLauncher-r2.1.0-arm64-v8a-IS.apk/CryogenicLauncher-r2.1.0-armeabi-v7a-IS.apk` |
| Package architecture | ARM64/ARM32 (`arm64-v8a/armeabi-v7a`) |
| Platform | Android |
| Project identity | RussoViller |
| Website | [russoviller.github.io](https://russoviller.github.io) |

These APKs are built for ARM64 and ARM32 devices. The **IS** (Internal Storage) APKs keep the game files in the `CryogenicLauncher` folder of internal storage and install alongside the regular version. Compatibility with a particular device also depends on the Android version and the application's requirements.

## 📥 Installation

1. Download the APK provided by the project maintainer.
2. Open the APK file on your Android device.
3. If Android asks for permission, allow installation from that source.
4. Complete the installation and launch Cryogenic Launcher.

Only install APK files from sources you trust.

## 🧩 Source code and CryoMods

The full launcher source code is in this repository. Build instructions are in [`BUILDING.md`](BUILDING.md).

**Launcher Mods (.cmod)** add new features to the launcher itself and, with CryoMod API 2, can also act inside the game (overlays over the game, keys and mouse, chat, game log, extra Java/Minecraft arguments). With **CryoMod API 4** a mod can also run **inside Minecraft Java** like a client: read and change the game with the official Mojang names, hook any game method and draw over the game, on any version (1.14.4 to 26.x) and loader (vanilla, Fabric, Quilt, Forge, NeoForge), build client style menus and restyle or replace the in-game Cryo-Mode menu. A **menu skin** (`menu/menu.json`, no code needed) changes the Cryo-Mode menu as soon as the mod is turned on and adds modules with settings and HUD widgets drawn by the launcher; the client side can also draw in the world (trails, jump circles, hitboxes, cosmetics) and react to hits, damage, jumps and steps. Install them in **Settings › Launcher › Launcher Mods** and use them from the **CryoMods** page.

- [`CryoMod-Tutorial.txt`](CryoMod-Tutorial.txt): step-by-step guide, API reference and tips, including how to ask an AI to write a mod.
- [`CryoMod-Example.cmod`](CryoMod-Example.cmod): a ready example to install and study.
- [`CryoMod-CryoHUD.cmod`](CryoMod-CryoHUD.cmod): API 2 example (in-game HUD, quick command, auto-walk, chat alerts).
- [`CryoMod-ClientDemo.cmod`](CryoMod-ClientDemo.cmod): API 4 example (client menu, info HUD drawn from inside Minecraft, fullbright, Cryo-Mode style picker).
- [`cmod-sdk`](cmod-sdk): build script and the example source.
- Client side API (inside Minecraft Java): [`CryogenicLauncher/bridge-src`](CryogenicLauncher/bridge-src) (CryoBridge source; `build.sh` rebuilds the bundled `CryoBridge.jar`).
- API: [`CryogenicLauncher/src/main/java/com/russoviller/cryogenic/cmod/api`](CryogenicLauncher/src/main/java/com/russoviller/cryogenic/cmod/api).

## ⚖️ Licensing

Cryogenic Launcher includes third-party components and code based on Zalith Launcher 2. **A single proprietary license cannot replace the licenses that apply to those components.**

- **Inherited or derivative code covered by GPL-3.0:** remains under GPL-3.0 and its applicable terms.
- **Third-party libraries and components:** remain under their respective licenses.
- **Original Cryogenic materials:** the name, branding, logo, original artwork, visual identity and original project materials are covered by `RVCLapk1.0.md` only to the extent that they are owned by this project and are not subject to another license.

See [`RVCLapk1.0.md`](RVCLapk1.0.md) (**RVCLapk1.1**) for the full terms.

### Attribution required (GPL-3.0, Section 7)

- Every copy, modified or not, must keep visible in the app: **"Cryogenic Launcher — created by RussoViller"**, the official repository link and the creator credits.
- No one may claim to be the creator or owner of Cryogenic Launcher or present a copy as the official release. Modified versions must state: **"Based on Cryogenic Launcher by RussoViller."**
- Republishing the Launcher under another name while removing these credits is prohibited and terminates the right to distribute it.
- Official APKs are signed with RussoViller's certificate (SHA-256 `c73a7377aa07507b2f215291c91f0e2f88e16e3b88219affcef56518ac30aa56`). Copies signed with another certificate show an **unofficial copy** warning inside the Launcher.

## ⚠️ Notices

- Cryogenic Launcher is an independent project, officially developed and published by RussoViller.
- Minecraft is a trademark of its respective owners. This project does not claim official affiliation with Mojang or Microsoft.
- Zalith Launcher 2 is a third-party project. Its authorship and rights remain acknowledged.
- Features relying on external services may change or become unavailable.
- Do not publish passwords, access tokens or other private credentials in screenshots, logs or public posts.

---

<div align="center">

**Cryogenic Launcher r2.1.0**

*Freeze the limits. Play beyond.*

Developed under the **RussoViller** identity.

[RussoViller WebPage](https://russoviller.github.io/RussoViller-WebPage/index.html#inicio)

</div>
