<div align="center">

<img src="app/src/main/res/drawable/nux_icon.png" alt="Ellen Joe Launcher logo" width="112" height="112">

# Ellen Joe Launcher

A **Minecraft: Java Edition** launcher for Android with a dark glass UI inspired by Ellen Joe (*Zenless Zone Zero*).

[![Releases](https://img.shields.io/github/v/release/kaiMC098/ellen-joe-launcher?label=Download%20APK&color=e04f5f)](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
[![GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/github/actions/workflow/status/kaiMC098/ellen-joe-launcher/build-apk.yml?branch=main&label=Build)](https://github.com/kaiMC098/ellen-joe-launcher/actions/workflows/build-apk.yml)

[Download](#download-and-install) · [Features](#features) · [Build from source](#system-requirements-and-build-from-source) · [Usage](#usage) · [Report a bug](#report-a-bug) · [Credits](#credits-and-license)

</div>

> **Unofficial modified version.** Not affiliated with Mojang Studios, Microsoft, or HoYoverse.

## About

Ellen Joe Launcher builds on AmberLauncher, NUX Launcher, Zalith Launcher 2 and PojavLauncher. It bundles Java 8/17/21/25 and mobile renderers, supports multiple isolated instances, and installs mods, shaders, resource packs and modpacks from Modrinth and CurseForge.

## Features

- **Separate instances** with their own Minecraft version, loader, mods, config and renderer.
- **Modpacks get their own instance**: metadata (name, Minecraft version, loader, loader version, mod list) is read from `.mrpack`/`.zip`, then Minecraft, the loader and the mods are installed there. The selected instance is never overwritten. Downloads are parallel with a bounded worker count, retries with backoff, hash checks and `.part` staging; a failed file is reported instead of showing a false success.
- **Vanilla, Fabric (incl. Legacy Fabric), Forge, NeoForge and Quilt** instances; matching mod search.
- **Mods screen**: Modrinth and CurseForge search, dependency resolution, local file import and an install dialog with progress, speed and cancel.
- **Customizable home**: static presets, user photos, animated GIF/WebP and MP4 video wallpapers with a poster fallback, on/off switch, sound, ambient colors, and automatic pause when the app is in the background or Power Saving is active.
- **Touch controls**: editable layouts, macros, gyro, gamepad and physical keyboard support.
- **Performance tools**: one-tap Battery/Balanced/Performance profiles, FPS mod packs, crash log analyzer, screen recorder.
- **Optional AI assistant (off by default)**: explains a sanitized crash log, suggests RAM/renderer/FPS settings from your phone's hardware and gives short launcher guidance. No AI model, 3D model or TTS binary ships in the APK: it calls the cloud API you choose (Google Gemini or an OpenAI-compatible endpoint) with your own API key, stored encrypted with the Android Keystore. Enable it in **Settings → Asisten AI**, and data is only sent when you press **Kirim**. Details: [docs/assistant.md](docs/assistant.md).
- **`.ejmod` launcher mods**: versioned packages for color themes and HUD widgets (**Settings → Launcher Mods**; SDK docs in `ejmod-sdk/`).
- **Content tools**: schematic library, YSM model import and chunk cleanup with a mandatory world backup (**Manage instance content → Content tools**).
- **HUD profiles**: per-instance HUD element profiles with percent-of-screen coordinates and JSON export/import (**Settings → Controls → HUD editor**).
- **Multiplayer rooms (UI ready, transport pending)**: 6-character room codes behind a `MultiplayerService` abstraction; without a room transport the screen explains what is missing and never fakes a connection.
- **Languages**: Vietnamese (default), English, Spanish, Filipino, Portuguese, Thai, Indonesian and Simplified Chinese.

## Screenshots

![Home](docs/screenshots/home-v2.jpg)
![Mods](docs/screenshots/mods.jpg)
![About](docs/screenshots/about.jpg)

## Download and install

1. Open [Releases](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest).
2. Download `EllenJoeLauncher-release.apk` (recommended) or `EllenJoeLauncher-debug.apk`.
3. Install on Android 8.0+ (API 26), `arm64-v8a`; 4 GB RAM and a few GB of free storage are recommended.
4. Later updates can be installed from inside the app (**Settings → Updates**). The signing key is kept consistent across updates.

## System requirements and build from source

Phone: Android 8.0+, arm64-v8a, 4 GB RAM recommended (3 GB minimum), ~3–5 GB free storage.
Build machine: JDK 17+, Android SDK Platform 37 + Build Tools 36+, Internet for the first Gradle/dependency download.

```bash
git clone https://github.com/kaiMC098/ellen-joe-launcher.git
cd ellen-joe-launcher
# Create local.properties (never commit it) containing: sdk.dir=/path/to/Android/Sdk
./gradlew :app:testDebugUnitTest   # unit tests
./gradlew :app:assembleDebug       # debug APK
./gradlew :app:assembleRelease     # release APK (stable local signing config)
# Output: app/build/outputs/apk/<debug|release>/
```

GitHub Actions (`.github/workflows/build-apk.yml`) builds APKs and attaches them as artifacts on pushes to main. Official releases use a private signing key supplied through repository Secrets; forks and local builds use the bundled consistent signing config.

## Usage

1. Add an account (**Microsoft**, **Ely.by** or **Offline**) in the **Accounts** tab.
2. On **Home**, create an instance manually, or use the Modpack flow to create one directly from a `.mrpack`/`.zip`.
3. Tap **DOWNLOAD** and wait for it to finish, then tap **PLAY**. An unfinished instance cannot be launched.
4. Use the **Mods** tab for mods, resource packs, shaders and datapacks. Installing a modpack here also creates a new dedicated instance.
5. Customize wallpaper, theme, controls and performance in **Settings**.
6. Optional: open **Settings → Asisten AI** to enable the assistant, choose a provider (Gemini or OpenAI-compatible) and save your own API key. It is off by default and only sends data when you press **Kirim**.

## Report a bug

Open an issue in this repository and include: phone model, Android version, launcher version, instance/loader/Minecraft version and a log exported from the Crash Analyzer (tokens and API keys are redacted). Never post signing keys or credentials in a public issue.

## Languages

[Tiếng Việt](README.md) · [English](README.en.md) · [Español](README.es.md) · [Filipino](README.fil.md) · [Português](README.pt.md) · [ภาษาไทย](README.th.md) · [中文](README.zh.md)

## Credits and license

Built on the work of [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher), [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs), [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2), [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) and [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher), with MobileGlues, GL4ES, LWJGL 3, SDL3, Mesa/Zink, ByteHook, Jetpack Compose, OkHttp and Modrinth/CurseForge APIs. See [NOTICE.md](NOTICE.md) for full third-party notices.

Licensed under [GNU GPL v3.0](LICENSE).
