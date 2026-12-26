# Ellen Joe Launcher — Source Code and Building

Minecraft: Java Edition launcher for Android, themed around Ellen Joe.

## Acknowledgements & License

Ellen Joe Launcher is an unofficial modified fork based on:
- **[Cryogenic Launcher](https://github.com/RussoViller/Cryogenic-Launcher)** by **RussoViller**
- **[Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2)** by **MovTery and contributors** (GNU GPL v3.0)

Please see [`LICENSE`](LICENSE) and [`NOTICE`](NOTICE) for full copyright and attribution terms.

## Building

Requirements:
- JDK 21
- Android SDK (`platforms;android-37.2`, `build-tools;37.0.0`) and NDK `25.2.9519653`
- Rust with `cargo-ndk` and targets `aarch64-linux-android`, `armv7-linux-androideabi` (for `PetLib`)

```bash
# 64-bit arm64-v8a debug APK
./gradlew :EllenJoeLauncher:assembleDebug -Darch=arm64

# 32-bit armeabi-v7a debug APK
./gradlew :EllenJoeLauncher:assembleDebug -Darch=arm

# Release APKs
./gradlew :EllenJoeLauncher:assembleRelease -Darch=arm64
./gradlew :EllenJoeLauncher:assembleRelease -Darch=arm
```

- Microsoft login: set `OAUTH_CLIENT_ID` environment variable (or `.oauth_client_id.txt` in the root).

## Automatic Debug APKs

Pushes to `main` or `phu*` trigger GitHub Actions (`.github/workflows/debug_apk.yml`) to build **2 debug APKs** (`arm64-v8a` 64-bit and `armeabi-v7a` 32-bit), downloadable under **Actions › Debug APKs › Artifacts**.

## Client Bridge

`EllenJoeLauncher/src/main/assets/components/launcher/CryoBridge.jar` is built from [`EllenJoeLauncher/bridge-src`](EllenJoeLauncher/bridge-src) via `EllenJoeLauncher/bridge-src/build.sh`.
