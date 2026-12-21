<div align="center">
<img src="app/src/main/res/drawable/nux_icon.png" alt="Logo ng Ellen Joe Launcher" width="112" height="112">

# Ellen Joe Launcher

Isang launcher ng **Minecraft: Java Edition** para sa Android na may dark glass UI na inspirado kay Ellen Joe (*Zenless Zone Zero*).

[![Download](https://img.shields.io/github/v/release/kaiMC098/ellen-joe-launcher?label=APK&color=e04f5f)](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
[![GPL-3.0](https://img.shields.io/badge/Lisensya-GPL--3.0-blue.svg)](LICENSE)

</div>

> **Unofficial modified version.** Hindi ito kaugnay ng Mojang Studios, Microsoft o HoYoverse.

## Tungkol

Itinayo sa AmberLauncher, NUX Launcher, Zalith Launcher 2 at PojavLauncher. May kasamang Java 8/17/21/25 at mobile renderer, hiwalay na instance, at pag-install ng mods, shader, resource pack at modpack mula sa Modrinth at CurseForge.

## Mga tampok

- **Hiwalay na instance**: sariling bersyon, loader, mods at setting.
- **Ang modpack ay may sariling instance**: binabasa ang pangalan, bersyon ng Minecraft, loader, bersyon ng loader at listahan ng mods mula sa `.mrpack`/`.zip`; hindi binubura ang napiling instance. May limitadong parallel download, retry with backoff, hash check at `.part`; ang failed file ay itinuturo, hindi itinatago.
- **Vanilla, Fabric (incl. Legacy Fabric), Forge, NeoForge at Quilt**.
- **Mods screen**: paghahanap sa Modrinth/CurseForge, dependency, local import, progreso at cancel button.
- **Wallpaper**: photo, GIF/MP4 na may poster fallback, on/off switch, tunog at awtomatikong pause sa background o power saving.
- **Touch controls**: macro, gyro, gamepad at physical keyboard.
- **Performance**: battery/balanced/performance profile, crash log analyzer at screen recorder.
- **Wika**: Vietnamese (default), English, Spanish, Filipino, Portuguese, Thai, Chinese at Indonesian.

## Screenshot

![Home](docs/screenshots/home-v2.jpg)
![Mods](docs/screenshots/mods.jpg)
![About](docs/screenshots/about.jpg)

## Download at pag-install

1. Buksan ang [Releases](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest).
2. I-download ang `EllenJoeLauncher-release.apk` (inirerekomenda) o `EllenJoeLauncher-debug.apk`.
3. I-install sa Android 8.0+ (API 26), `arm64-v8a`; 4 GB RAM at ilang GB na espasyo ang inirerekomenda.
4. Ang update ay nasa loob ng app (**Settings → Updates**) gamit ang parehong signature.

## Requirement at build

Telepono: Android 8.0+, arm64-v8a, 4 GB RAM, 3–5 GB libreng espasyo.
Build: JDK 17+, Android SDK Platform 37 + Build Tools 36+ at Internet sa unang download.

```bash
git clone https://github.com/kaiMC098/ellen-joe-launcher.git
cd ellen-joe-launcher
# Gumawa ng local.properties (huwang i-commit): sdk.dir=/path/to/Android/Sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

Ang GitHub Actions ay nagbubuild ng APK at nag-aattach bilang artifact.

## Paggamit

1. Magdagdag ng account (**Microsoft**, **Ely.by** o offline) sa tab na Accounts.
2. Sa Home, gumawa ng instance o gamitin ang modpack flow mula sa `.mrpack`/`.zip`.
3. Pindutin ang **DOWNLOAD**, hintayin, pagkatapos ay **PLAY**. Ang hindi pa tapos na instance ay hindi mailulunsad.
4. Mag-install ng mods sa tab na Mods; ang pag-install ng modpack ay gumagawa din ng bagong instance.
5. I-customize ang wallpaper, theme, controls at performance sa Settings.

## Pag-report ng bug

Magbukas ng issue at isama ang modelo, Android version, launcher version, instance/loader/Minecraft at log mula sa crash analyzer (walang token o key).

## Wika

[Tiếng Việt](README.md) · [English](README.en.md) · [Español](README.es.md) · [Filipino](README.fil.md) · [Português](README.pt.md) · [ภาษาไทย](README.th.md) · [中文](README.zh.md)

## Kredito at lisensya

Batay sa [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher), [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs), [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2), [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) at [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher). Buong kredito sa [NOTICE.md](NOTICE.md). Lisensya: [GNU GPL v3.0](LICENSE).
