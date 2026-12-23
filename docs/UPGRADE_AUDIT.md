# Phase 1 - Upgrade audit

Ellen Joe Launcher, branch `feat/upgrade-phase1-audit`. This document maps the repository as it
really is today, lists the risks of extending each area, and places the Phase 1 extension
points. Later phases can build on it; nothing here changes runtime behavior.

## Snapshot

- App id / branding: `applicationId = com.ellenjoe.launcher`, Kotlin namespace
  `com.israadev.nuxlauncher`, version from `VERSION` (`1.0.0`). Branding, signing and the update
  mechanism are unchanged by this phase.
- Platform: `minSdk 26` (Android 8.0), `targetSdk 34`, `compileSdk 37`, `arm64-v8a` by default
  (`armeabi-v7a` only via `AMBER_ABI=arm32`). AGP 9.3.0, Kotlin 2.4.10, Jetpack Compose.
- No dependency was added. JSON uses Gson (`libs.gson`), already in `app/build.gradle.kts`;
  kotlinx.serialization is not configured for the app module.
- The launcher is a multi-process app: `:launcher` (UI), `:game` (Java Minecraft),
  `:rust` (Rust engine and its control editor), `:forge` (Forge installer), `:diagnostics`,
  `:vkcheck` (see `app/src/main/AndroidManifest.xml`).

## Module map

### 1. UI layer (Jetpack Compose)

- Entry: `MainActivity.kt` (462 lines) hosts `DashboardScreen()`; `GameActivity.kt` (2732 lines)
  draws the in-game overlay, HUD and menus; `ErrorActivity` shows launcher crashes.
- Screens: `ui/screens/DashboardScreen.kt` (2227 lines, tab switch on plain strings such as
  `"mods"`, `"instance_content"`, `"create_instance"`, `"accounts"`) plus `ModsScreen`,
  `CreateInstanceScreen`, `SettingsScreen`, `AccountsScreen`, `FileManagerScreen`,
  `CustomGuiEditorScreen` (679 lines) and the desktop-mode screens.
- Look and feel: `ui/theme` (`AmberTheme`, `AmberGlass`, `NuxDesignTokens`, `NuxResponsive`),
  `ui/components` (Amber dialog/page parts, sidebar, Christmas effects), `ui/i18n` (`Tr`,
  `Translator`, `AmberText`), translations in `app/src/main/assets/lang/<code>`.
- State comes from global objects (`InstanceManager`, `SettingsManager`, `ControlLayoutManager`,
  `DownloadQueue`) collected with `collectAsState`; there is no ViewModel/DI layer in the app
  module (Hilt/Dagger exist only in the version catalog, unused).
- Risks when extending: `DashboardScreen` and `GameActivity` are already monoliths, so new UI
  tends to grow them further and increases recomposition cost on low-end phones; stringly-typed
  tab navigation has no back-stack contract; state held in singletons is lost on process death
  and can diverge between the launcher and game processes; user-visible strings must go
  through `Tr` so all languages keep falling back cleanly.
- Cryogenic-inspired fit: plugin-provided UI panels and a HUD profile editor belong here as
  separate composables that only read the Phase 1 interfaces, instead of editing the dashboard
  tab switch or the JNI bridge.

### 2. Instance Manager

- `core/instance/InstanceManager.kt` (1074 lines, `object`) is the source of truth: it loads
  `instances.json` from the data root and per-folder `instance.json`, scans `instances/`,
  merges duplicates, renames folders after instance names, tracks the selected instance
  (SharedPreferences plus a text file), creates/deletes/duplicates instances, imports/exports
  instance zips and checks `isDownloaded` per loader.
- Supporting code: `InstanceFolders`, `InstanceInstaller`, `InstanceMerge`; model `Instance` in
  `core/models/MinecraftModels.kt` (immutable, with per-instance overrides such as
  `overrideRamMb`, `controlPresetId`, `dirName`, `pinned`).
- Data location: `core/storage/DataLocation` / `DataLocationLogic` / `StorageMigration*` choose
  `Android/data/<id>/files/amberlauncher` for new users and keep the legacy `nuxlauncher`
  folder for old ones.
- Risks when extending: the JSON files have no schema version - only additive, defaulted
  fields are safe, while renames/removals silently lose data (Gson fills missing fields and
  ignores unknown ones); save() rewrites every instance manifest; folder renames must not run
  while a game or install is active (busy check by process name); the singleton takes an
  Android `Context` everywhere, which makes pure JVM tests hard; concurrent writes rely on
  partial `synchronized` blocks and atomic file writes.
- Cryogenic-inspired fit: `ContentItemHandler` imports content into one instance; per-instance
  HUD profiles (`HudProfileRepository`) key on the same instance id. New instance metadata
  should be added as defaulted fields only.

### 3. Downloader and install pipeline

- `core/download/MinecraftDownloader.kt` (685 lines): version JSON, client jar, libraries and
  assets with SHA-1 checks, bounded parallel workers, `.part` staging and a clear
  `IncompleteInstallException` on missing files.
- `core/download/DownloadQueue.kt` (590 lines): persistent URL-to-file queue (`org.json`
  file), pause/resume/retry/cancel, HTTP Range resume, retries with backoff, `StateFlow` for
  the UI. `InstallSession.kt` coordinates the single instance install in progress and exposes
  Compose state; `DownloadKeepAliveService` keeps it alive in the background.
- Other download paths: `core/manifest/MojangManifestService`, `core/modpack/*`,
  `core/fabric/*`, `core/forge/*`, `core/mods/NuxModManager` + `ModUpdater`, world import
  (`WorldInstaller`, `WorldExporter`), and the separate `core/update/ApkDownloader` for APKs.
- Risks when extending: several independent download implementations with different
  guarantees (hash checks, resume, retry); the queue file is hand-written JSON without a
  schema version; cancellation does not always propagate; install, queue and direct OkHttp
  calls can overlap; the foreground service and notification behavior is easy to break;
  storage-space checks exist only on some paths.
- Cryogenic-inspired fit: content handlers for local files (import from the Mods screen,
  modpacks, worlds, addon bundles) fit the `ContentItemHandler` extension point. Network
  downloading should stay in the existing downloader instead of moving into handlers.

### 4. HUD and Control Editor

- `core/controls` (~13,500 lines across ~30 files): `ControlLayoutManager` (global layout and
  the instance preset currently in play), `ControlPresetManager` (max 40 named presets saved as
  JSON files), `ControlPresetBuiltins`, `ControlLayoutIO` (versioned `amber-controls` JSON,
  strict field validation, limits, `EJC1:` gzip+Base64 share codes, import from
  Pojav/Zalith/Mojo), `ControlStoreManager` (community store over GitHub raw + local publish),
  `ControlLimits`, `EditorGrid`, `MacroRunner`/`MacroScript`, gamepad (`GamepadEmulator`,
  `GamepadRouter`, `GamepadMapping`, `GamepadNav`), `GyroLook`, `HotbarTouch`,
  `KeyboardLayout`, `KeycodeCatalog`, `TouchControllerBridge`, `ForeignLayoutConverter`.
- UI: `ui/control/ControlOverlay.kt` (1041 lines), `CustomGuiEditorScreen`,
  `ControlEditorToolbar`, `ControlButtonDialog`, plus `NuxControlPresetsDialog`,
  `ControlStoreDialog`, `NuxImportLayoutDialog`, `NuxGamepadMapDialog`, `NuxKeyPickerDialog`.
- The HUD today is a set of flags, not profiles: `showFpsHud` in `LauncherSettings` and the
  overlay drawn by `GameActivity`.
- Risks when extending: the launcher and the `:game`/`:rust` processes exchange state through
  files and Intent extras (`EXTRA_CONTROL_PRESET_ID`), so a new HUD model must survive the
  process boundary; percentage coordinates must hold on every aspect ratio; macros can send
  chat and commands, so validation and warnings matter; imported layouts are untrusted input;
  `ControlLayoutManager` is a mutable singleton.
- Cryogenic-inspired fit: `HudProfileRepository` for named HUD profiles per instance (FPS,
  crosshair, custom buttons, Rust HUD widgets), with the existing share-code/import-export
  patterns reused for distribution.

### 5. JNI / native bridge

- Real name: the bridge is `com.movtery.zalithlauncher.bridge.ZLBridge` (Java, `@Keep`,
  static native methods for input, surface/window, clipboard, chdir and lifecycle), backed by
  `ZLNativeInvoker` (native-to-Kotlin callbacks), `ZLBridgeStates` (cursor state),
  `LoggerBridge` and `NativeLibraryLoader` (`libpojavexec`, `libbytehook`, `libexithook`,
  `libpojavexec_awt`). Around it: `org.lwjgl.glfw.CallbackBridge` (GLFW input/clipboard),
  `org.libsdl.app.*` + `com.movtery.zalithlauncher.game.sdl.*` (SDL activity/surface/gamepad),
  `com.oracle.dalvik.VMLauncher` (JVM entry).
- Native libraries are prebuilt in `app/src/main/jniLibs/arm64-v8a` (`libpojavexec.so`,
  `libexithook.so`, `libSDL2.so`, `libSDL3.so`, renderer libraries, ...). The only C++ source in
  the repo is the optional Discord bridge (`app/src/main/cpp`).
- Risks when extending: class/method names and signatures are the ABI (R8 keeps them via
  `@Keep` and `proguard-rules.pro`, but a rename still breaks the native lookup); arm64 only;
  SDL2, SDL3, LWJGL and AWT coexist; most natives cannot be rebuilt from this repo; failures
  are native crashes seen only in tombstone/logcat. Do not add launcher plugin code to the
  `:game` process, and do not expect a new JNI method without a matching native symbol.
- Cryogenic-inspired fit: none directly. HUD/plugin work should stay on the Kotlin overlay side
  and reuse existing input paths rather than extending JNI.

### 6. Crash Analyzer

- `core/crash`: `CrashManager` (`GameCrashInfo` model and persistence), `CrashAdvisor`
  (heuristics from exit code and log markers, builds a prompt for Claude/ChatGPT/Gemini),
  `AnthropicApi` (optional Claude call with `CLAUDE_API_KEY`), `CrashRecovery`, `CrashUtils`,
  `GameLogArchive`, `LauncherLog`, `LogRedactor`, `MCLogsUploader`.
- UI: `NuxCrashDialog`, `AmberCrashPanel`, `ErrorActivity`.
- Risks when extending: logs and crash reports contain account tokens and paths, so redaction
  must stay on every export/upload path; the API key is compiled into `BuildConfig` when set;
  heuristics can mislabel the cause; log sizes are capped in places only; the crash JSON model
  evolves with defaulted fields like the instance model.
- Cryogenic-inspired fit: plugin/content handler failures should be reported through
  `LauncherLog` and the existing crash dialog instead of new fatal paths.

### 7. Rust engine, community mods, compile service, third_party

- Rust engine: `core/horizon/*` (`StarlingEngine` launches the `:rust` process, `StarlingFiles`,
  `RustCompile`/`RustCompileClient`, settings and control sync, `NativeModImport`,
  `HorizonImport`/`Content`/`Mods`/`Registry`, `NowPlayingBridge`), `starling/*`
  (`RustEditorActivity`, `StarlingBridge`, `StarlingInput`, `StarlingOverlay`,
  `StarlingTouchGuard`). The engine is fetched at build time from Releases
  (`scripts/fetch-horizon-engine.sh`) and pinned in `horizon-engine.properties`
  (`source_repo`, `commit`, `patch_set=amber7`, `revision`).
- `third_party/horizon` holds only the engine LICENSE and notices; `third_party/horizon-patches/
  amber7` holds the Amber patch series (`0001`-`0027`, two numbers with two files each).
  `community-mods/` holds `.hnmod`/`.smod` bundles compiled into the engine. `compile-service/` is a Cloudflare Worker (`worker/worker.js`) plus a GitHub
  Actions workflow that builds a player-uploaded `.hnmod` into a native library.
- Risks when extending: upstream pin and patches drift together; the engine binary comes from a
  network fetch (build still works without it); compiled native mods run with full game access;
  the compile service uploads player files to an external service; mod licenses vary. This area
  is GPL/AGPL/MIT-sensitive - keep credits and `NOTICE.md` current.
- Cryogenic-inspired fit: `LauncherPluginHost` is for launcher-side plugins, not native engine
  mods; `.hnmod` imports can go through a `ContentItemHandler` later, and HUD profiles can carry
  Rust widget kinds via the free-form `kind` string.

## Cross-cutting notes

- Storage: one data root chosen by `DataLocation`; instances under `instances/<folder>`,
  shared game files under `versions/`, `libraries/`, `assets/`; launcher-private files under
  `context.filesDir` (`controls/`, `control_presets/`).
- Serialization: Gson almost everywhere; `instances.json`, `instance.json`, control layouts and
  presets are all JSON files without a formal schema. Extension models therefore validate after
  parsing and never trust field types.
- Concurrency: many `object` singletons with `@Volatile`/`@Synchronized` state; the game runs in
  other processes.
- Packaging: R8 does not obfuscate (`-dontobfuscate`) and keeps all `com.israadev.nuxlauncher`
  classes because JNI and Gson depend on names - new extension classes are kept automatically.

## Phase 1 extension points

All three live in `app/src/main/java/com/israadev/nuxlauncher/core/extension/`, are pure
Kotlin/JVM (no `android.*` imports, so they are unit-testable without Robolectric), and are not
wired into the app yet. They change no behavior.

- `ContentItemHandler.kt` - `ContentKind`, `ContentItem` (kind, display name, opaque source,
  size, optional SHA-1), `ContentImportResult` (Imported/Skipped/Failed), the
  `ContentItemHandler` interface (`id`, cheap `canHandle`, blocking `import` into an instance)
  and `ContentItemHandlerRegistry` (first match wins, same id replaces in place).
- `HudProfileRepository.kt` - `HudElement` (id, free-form kind, enabled, percent anchor, scale,
  string properties), `HudProfile` (id, name, owning instance or global, elements, timestamp),
  the `HudProfileRepository` interface (list/save/delete per instance) and the default
  `InMemoryHudProfileRepository`.
- `LauncherPluginHost.kt` - `LauncherPluginDescriptor` (id, name, version, API version, entry
  point, enabled by default), the `LauncherPluginHost` interface (discover/enable/disable/
  isEnabled, `API_VERSION = 1`) and the default `InMemoryLauncherPluginHost`.

Each model has `validate()`, versioned `toJson()`/`fromJson()` (Gson JSON tree, field-by-field
type checks, invalid payloads return null) and limits (name lengths, element counts, coordinate
and scale ranges, id patterns). Tests are in `app/src/test/java/com/israadev/nuxlauncher/`
(`ContentItemHandlerTest`, `HudProfileRepositoryTest`, `LauncherPluginHostTest`).

## Guardrails for later phases

- Do not touch `applicationId`, `namespace`, signing configs, `core/update/*` or
  `.github/workflows/build-apk.yml`; self-update depends on their exact behavior.
- Keep Android 8.0+ (API 26) and arm64-v8a working; no x86-only assumptions.
- Add instance/settings JSON fields only with defaults.
- Keep `@Keep`/JNI class names, credits and `NOTICE.md` intact.
- No third-party code was copied in Phase 1, so `NOTICE.md` is unchanged. If a later phase
  ports logic from Cryogenic (GPL-3.0), Terracotta (AGPL-3.0) or cubiomes (MIT), keep the
  original credits and update `NOTICE.md`.

## Verification

- `:app:compileDebugKotlin` passes on this branch (Gradle 9.5, JDK from `.androidenv`).
- `:app:testDebugUnitTest` / `assembleDebug` cannot run on this aarch64 device: the Android SDK
  build-tools (aapt2) shipped here are x86-64 binaries, so resource processing fails before
  tests. CI (`.github/workflows/build-apk.yml`) runs `:app:testDebugUnitTest` and
  `assembleRelease assembleDebug` on x86-64 runners; this is the only place the full build is
  verified. The new JVM-only tests avoid Android resources so they should run there, but they
  were not executed locally.
