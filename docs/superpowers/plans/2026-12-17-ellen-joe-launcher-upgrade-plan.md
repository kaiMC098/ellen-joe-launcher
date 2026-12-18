# Ellen Joe Launcher Upgrade Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade Ellen Joe launcher with redesigned UI, enhanced features, and improved performance while maintaining backward compatibility with existing functionality.

**Architecture:** The launcher is a Kotlin/Compose Android application with a modular structure covering accounts, controls, instances, mods, rendering, settings, and theming. Changes will follow the existing pattern of data classes for settings, Compose UI components, and manager services.

**Tech Stack:** Kotlin, Jetpack Compose, AndroidX, Gradle, Coroutines, OkHttp, Gson, existing mod CurseForge/Modrinth APIs, Renderer pipeline (Krypton/MobileGlues/Zink/Gl4ES/Freedreno).

**Spec:** `prompt nâng cấp Ellen joe launcher.txt` (attached uploaded file)

---

## Global Constraints (from spec)

- Do not delete existing features unless a better replacement exists
- Prioritize fixing crash bugs, game download errors, mod download errors, and control errors
- Code must be concise, maintainable, with clear naming
- Large changes require notes for easy verification
- Test main functions: version download, instance creation, modpack download, control tuning, game launch, renderer, settings and live TikTok
- Priority order: 1. Fix setting/instance/crash bugs 2. Fix default controls/control library 3. Upgrade CurseForge/Modrinth mod download 4. Upgrade renderer/performance 5. Redesign UI + animated skin models 6. Add live TikTok 7. Add extended features (backup, resource management, error log, new user guide)

---

## Review Focus

- Crash bugs during game launch, mod download, and control configuration
- Theme toggle changes not applying instantly (Accent/UI style/tint/outline should update live)
- Mod download failures (CurseForge/Modrinth) without clear error messages
- Control layout touch areas too small on mobile screens
- Skin animation lag on weak devices (need toggle option)
- TikTok live overlay affecting game performance
- Backward compatibility: old settings must still be readable after changes

---

## Task breakdown

### Task 1: Fix Settings Persistence and Defaults
**Files:** `core/models/LauncherSettings.kt`, `core/settings/SettingsManager.kt`
- Ensure all new settings from prompt have proper defaults
- Add `resetSettingsToDefault()` function that resets all settings to bawaan values
- Fix any settings that are not being saved/loaded properly
- Add error config check with auto-suggested fixes
- **Step 1:** Write failing test for settings reset
- **Step 2:** Run test to verify it fails
- **Step 3:** Implement reset function in LauncherSettings and SettingsManager
- **Step 4:** Run test to verify it passes
- **Step 5:** Commit

### Task 2: Redesign UI Touch Targets and Layout
**Files:** `ui/screens/SettingsScreen.kt`, `ui/screens/HomeScreen.kt` (if exists), `ui/theme/NuxDesignTokens.kt`, `ui/theme/AmberUi.kt`
- Increase button, icon, and touch area sizes (minimum 48dp touch target)
- Redesign layout to be clearer and more visually distinct from original source
- Add dark/light/AMOLED theme toggle with instant preview
- Add custom background setting for launcher
- Add theme options: sáng, tối, AMOLED, màu tùy chỉnh
- **Step 1:** Write failing test for touch target sizes
- **Step 2:** Run test to verify it fails
- **Step 3:** Increase minimum touch targets to 48dp in NuxDesignTokens and update all touch targets
- **Step 4:** Add theme mode combobox in SettingsScreen
- **Step 5:** Add background picker option
- **Step 6:** Run test to verify it passes
- **Step 7:** Commit

### Task 3: Add Skin Animation System with Toggle
**Files:** `ui/components/PlayerSkin.kt`, `core/models/LauncherSettings.kt`, `ui/theme/AmberUi.kt`
- Add animated skin actions: wave, eat, greet, sit, run, work or other fun animations
- Add option to toggle skin animations to avoid lag on weak devices
- Add default skin animation pose ("idle", "wave", "run", "dance", "sit", "eat", "work")
- Modify PlayerSkin to support animation states
- **Step 1:** Write failing test for skin animation system
- **Step 2:** Run test to verify it fails
- **Step 3:** Add skinAnimationEnabled, skinAnimationPose to LauncherSettings (already exists - verify)
- **Step 4:** Update PlayerSkin to handle animation states and add toggle option in Settings
- **Step 5:** Add animation toggle in SettingsScreen display section
- **Step 6:** Run test to verify it passes
- **Step 7:** Commit

### Task 4: Upgrade CurseForge/Modrinth Mod Download with Filtering
**Files:** `core/mods/CurseForgeApi.kt`, `core/mods/ModrinthModels.kt`, `core/mods/ModUpdater.kt`, `ui/screens/ModsScreen.kt`
- Add mod filtering by Minecraft version, loader (Forge/Fabric/Quilt/NeoForge), popularity, category
- Add mod dependency auto-suggestion when downloading mod/modpack
- Add modpack instance creation (like ZalithLauncher 2): auto-create instance with separate config, mods, and Minecraft version
- Add ability to create, edit, delete, rename, clone, and backup instances
- **Step 1:** Write failing test for mod filtering and dependency checking
- **Step 2:** Run test to verify it fails
- **Step 3:** Add filter state in ModsScreen and update CurseForgeApi search
- **Step 4:** Add dependency auto-suggestion in ModUpdater
- **Step 5:** Implement instance management (create/edit/delete/rename/clone/backup)
- **Step 6:** Add loader selection (Forge/Fabric/Quilt/NeoForge)
- **Step 7:** Run test to verify it passes
- **Step 8:** Commit

### Task 5: Upgrade Renderer and Performance Optimization
**Files:** `core/renderer/NuxRendererRegistry.kt`, `core/renderer/MobileGluesConfig.kt`, `core/renderer/v2/NuxRendererV2Manager.kt`, `ui/screens/SettingsScreen.kt`
- Add best renderer auto-selection based on device
- Add low end mode: reduce effects, reduce animations, optimize RAM, reduce background processes
- Fix renderer compatibility issues or crashes
- Add renderer descriptions suitable for different device types
- Add performance profile: "battery", "balanced", "performance"
- **Step 1:** Write failing test for renderer selection and low end mode
- **Step 2:** Run test to verify it fails
- **Step 3:** Add lowEndMode setting and performanceProfile to LauncherSettings (already exists - verify)
- **Step 4:** Add renderer auto-detection logic in NuxRendererRegistry
- **Step 5:** Add performance profile combobox in SettingsScreen › Performa
- **Step 6:** Add renderer descriptions/guides
- **Step 7:** Run test to verify it passes
- **Step 8:** Commit

### Task 6: Add Live TikTok Overlay Feature
**Files:** `ui/screens/SettingsScreen.kt`, `core/models/LauncherSettings.kt`, new `TikTokLiveManager.kt`
- Add TikTok login/connection functionality
- Display live status, comments, gifts, interaction notifications if possible
- Add option to toggle overlay to avoid performance impact
- Optimize so TikTok live doesn't lag launcher or game
- **Step 1:** Write failing test for TikTok live basic functionality
- **Step 2:** Run test to verify it fails
- **Step 3:** Implement TikTokLiveManager with login capability
- **Step 4:** Add TikTok settings in SettingsScreen › Live TikTok section
- **Step 5:** Add overlay toggle with performance disclaimer
- **Step 6:** Run test to verify it passes
- **Step 7:** Commit

### Task 7: Add Extended Features (Backup, Resource Management, Error Log, New User Guide)
**Files:** `core/storage/StorageMigration.kt`, `core/crash/CrashManager.kt`, `ui/screens/` various
- Add backup and restore: instance, world, control, settings
- Add resource pack and shader pack manager (with download if possible)
- Add full Vietnamese language support (easy to understand, no hard words)
- Add first-time use guide for new users (how to download game, create instance, tune control)
- Add file manager in launcher to open game folder, mod folder, resource pack, shader folder
- Add protection against accidental instance deletion with confirmation box
- Add error report export to send to developers
- **Step 1:** Write failing test for backup/restore functionality
- **Step 2:** Run test to verify it fails
- **Step 3:** Implement instance backup/restore logic in StorageMigration or new BackupManager
- **Step 4:** Add Vietnamese language strings (verify existing i18n structure)
- **Step 5:** Add file manager component or extend existing browser
- **Step 6:** Add "are you sure?" confirmation for instance deletion
- **Step 7:** Add error report export functionality
- **Step 8:** Add new user guide screen (Onboarding)
- **Step 9:** Run test to verify it passes
- **Step 10:** Commit

---

## Execution Approach

I recommend **subagent-driven** approach since:
- Tasks are somewhat independent but share interfaces (LauncherSettings, SettingsScreen)
- Each task has its own test cycle and can be reviewed before moving to the next
- Mistakes in individual tasks are contained and fixable
- The full plan has many tasks (7 major tasks with ~70 sub-steps), so subagent review ensures quality

**Please review the plan. Which execution approach would you prefer?**

- **Subagent-driven** - A fresh subagent implements each task and a fresh reviewer checks it before the next one starts, then a whole-branch review at the end. Most thorough; costs a fresh context per task and per review.
- **Native** - I implement every task myself in this session, the way this harness runs work, then one fresh reviewer on the most capable model checks the whole branch. Cheapest and fastest; no independent review until the end.

---