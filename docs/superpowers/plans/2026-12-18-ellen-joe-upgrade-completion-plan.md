# Ellen Joe Launcher Upgrade Completion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Sửa lỗi build của đợt nâng cấp trước, nối các backend dang dở vào UI và bổ sung toàn bộ mục còn thiếu theo prompt, giữ nguyên tính năng cũ.

**Architecture:** Kotlin/Compose Android launcher. Mỗi phase là một task tự chạy build được; phần logic thuần (lọc mod, hàng đợi, reset settings) tách thành hàm/object thuần JVM để có unit test, phần UI nối qua `LauncherSettings`/`SettingsManager` và các manager có sẵn. Không thay thế các subsystem đã ổn (instance, renderer, account, control store, crash log).

**Tech Stack:** Kotlin, Jetpack Compose/Material 3, Gradle, Coroutines + StateFlow, OkHttp, Gson, JitPack `TikTokLiveJava:1.13.0-Release`, JUnit4 (mới thêm).

**Spec:** `docs/superpowers/specs/2026-12-18-upgrade-completion-design.md` và `prompt nâng cấp Ellen joe launcher.txt` (file đính kèm).

## Global Constraints

- applicationId `com.ellenjoe.launcher`, minSdk 26, targetSdk 34, compileSdk 37, Java 17, arm64-v8a mặc định.
- **Không xóa tính năng cũ** nếu chưa có thay thế tốt hơn; mọi thay đổi lớn phải có comment/ghi chú.
- Ưu tiên: crash → tải game/mod → control → renderer → UI → live TikTok → mở rộng.
- Code gọn, tên rõ; commit sau mỗi task (`git add -- <file>` rồi commit, không đưa file không liên quan).
- Không đụng vào file prompt gốc của người dùng.
- Build: `ANDROID_HOME=$HOME/android-sdk ANDROID_SDK_ROOT=$HOME/android-sdk sh gradlew <task> --console=plain`. Dùng `--offline` cho `compileDebugKotlin`; `assembleDebug` và dependency TikTok cần mạng.
- Hiện có 7 lỗi biên dịch từ code chưa commit; không bỏ qua chúng bằng cách xóa file.

## Review Focus

- Khi bật/tắt chế độ máy yếu: `commitSettings()` cũ ghi đè giá trị vừa áp dụng → test reset/áp dụng phải giữ `ramMb`, `resolutionRatio`, `uiAnimations`, `skinAnimationEnabled`.
- Khi bấm PLAY với instance có mod xung đột: phải cảnh báo thay vì crash → test `detectModConflicts` trả đúng cảnh báo và được gọi trước launch.
- Khi mạng đứt giữa tải: queue phải pause/resume/retry được, không duplicate file → test chuyển trạng thái `DownloadTask`.
- Khi nhập sessionId TikTok/cookie: không được ghi vào log/crash report → test redaction.
- Khi import instance ZIP trùng tên: phải hỏi xác nhận, không ghi đè âm thầm → test nhập trùng trả kết quả cần xác nhận.

---

### Task 1: Sửa 7 lỗi biên dịch

**Files:**
- Modify: `app/src/main/java/com/israadev/nuxlauncher/core/perf/ConfigDoctor.kt`
- Modify: `app/src/main/java/com/israadev/nuxlauncher/ui/components/NuxComponents.kt`
- Modify: `app/src/main/java/com/israadev/nuxlauncher/ui/dialogs/ControlStoreDialog.kt`

**Interfaces:**
- Consumes: `JavaRuntimeManager.extractRuntime(context, name, onProgress): Result<File>` (suspend).
- Produces: `ConfigDoctor.DiagnosticIssue.autoFix: suspend (Context) -> String`; `NuxTextField(..., singleLine: Boolean = true, maxLines: Int = 1)`.

- [ ] **Step 1: Chạy build để tái hiện lỗi**

Run: `ANDROID_HOME=$HOME/android-sdk sh gradlew compileDebugKotlin --offline --console=plain`
Expected: FAIL đúng 7 lỗi (`ConfigDoctor.kt:79` suspend; 6× `singleLine` trong `ControlStoreDialog.kt`).

- [ ] **Step 2: Sửa ConfigDoctor**

Đổi kiểu `autoFix` thành `suspend (Context) -> String`; tại `java_missing` gọi `extractRuntime` trong coroutine và xử lý `Result` (success/trả lỗi rõ). Giữ nguyên các `DiagnosticIssue` khác.

- [ ] **Step 3: Sửa NuxTextField**

Thêm `singleLine: Boolean = true, maxLines: Int = 1` vào signature `NuxComponents.kt:195`; chuyển tiếp vào `BasicTextField` bên trong (`singleLine = singleLine`, `maxLines = if (singleLine) 1 else maxLines`). Giữ mặc định để 11 call site cũ không đổi hành vi.

- [ ] **Step 4: Xác nhận 6 call site trong ControlStoreDialog biên dịch**

Không sửa nội dung 6 dòng; chúng sẽ dùng tham số mới. Chạy lại lệnh ở Step 1.
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/israadev/nuxlauncher/core/perf/ConfigDoctor.kt app/src/main/java/com/israadev/nuxlauncher/ui/components/NuxComponents.kt app/src/main/java/com/israadev/nuxlauncher/ui/dialogs/ControlStoreDialog.kt
git commit -m "fix compile errors from previous upgrade pass"
```

### Task 2: Nối hoạt ảnh skin vào model Home/Accounts

**Files:**
- Modify: `app/src/main/java/com/israadev/nuxlauncher/ui/screens/AccountsScreen.kt` (`AccountSkinPreview`, `drawSkin3D`)
- Modify: `app/src/main/java/com/israadev/nuxlauncher/ui/screens/DashboardScreen.kt` (truyền flag)
- Test: `app/src/test/java/com/israadev/nuxlauncher/SkinPoseTest.kt`

**Interfaces:**
- Consumes: `SettingsManager.settings: StateFlow<LauncherSettings>`; `LauncherSettings.skinAnimationEnabled`, `skinAnimationPose`, `lowEndMode`, `uiAnimations`.
- Produces: `internal fun skinPoseToAnimKey(pose: String): String` và `internal fun skinAnimPhase(pose: String, t: Float): Float` (thuần JVM để test).

- [ ] **Step 1: Viết test thuần cho 7 tư thế**

Assert `skinPoseToAnimKey("idle"|"wave"|"dance"|"eat"|"sit"|"run"|"work")` trả key không rỗng và khác nhau; `skinAnimPhase("run", 0f) != skinAnimPhase("run", 0.5f)`; `skinAnimPhase("idle", 0f)` biên nhỏ hơn `skinAnimPhase("run", 0f)`.

- [ ] **Step 2: Chạy test, thấy FAIL**

Run: `ANDROID_HOME=$HOME/android-sdk sh gradlew testDebugUnitTest --tests '*SkinPoseTest*' --offline --console=plain`

- [ ] **Step 3: Implement mapping + phase**

Thêm hai hàm thuần trên vào `AccountsScreen.kt` (hoặc file `ui/screens/SkinAnimation.kt` nếu muốn tách). Dùng `rememberInfiniteTransition` + `animateFloat(0f, 1f, infiniteRepeatable(tween(...)))`, tắt khi `!skinAnimationEnabled || lowEndMode || !uiAnimations`. Truyền `pose`, `phase` xuống `drawSkin3D`; áp dịch/góc nhỏ cho `SkinBox` tay/chân/đầu/thân theo key. Không animate `NuxWardrobeDialog`.

- [ ] **Step 4: Chạy test + build**

Run: lệnh Step 2 rồi `sh gradlew compileDebugKotlin --offline`. Expected: PASS.

- [ ] **Step 5: Commit**

### Task 3: Nối cài đặt máy yếu + Config Doctor vào Settings

**Files:**
- Modify: `ui/screens/SettingsScreen.kt`
- Modify: `core/settings/SettingsManager.kt` (nếu cần hàm đồng bộ)
- Test: `app/src/test/java/com/israadev/nuxlauncher/SettingsApplyTest.kt`

**Interfaces:**
- Consumes: `SettingsManager.applyLowEndMode(context, enabled): LauncherSettings`, `checkAndFixSettings(context): Pair<LauncherSettings, List<String>>`, `ConfigDoctor.inspect(context, instance)` từ Task 1.
- Produces: `SettingsScreen` có 2 điều khiển mới; `internal fun mergedFixMessages(a: List<String>, b: List<DiagnosticIssue>): List<String>` và `internal fun lowEndSettings(base: LauncherSettings, enabled: Boolean, totalRamMb: Int): LauncherSettings` (thuần JVM; `applyLowEndMode` gọi tới hàm này).

- [ ] **Step 1: Test gộp kết quả sửa và áp dụng máy yếu**

Assert `mergedFixMessages(listOf("RAM"), emptyList())` trả đúng 1; assert gộp 2 nguồn không trùng id. Assert `lowEndSettings(base, enabled = false, 4096)` trả `lowEndMode = false, uiAnimations = true, skinAnimationEnabled = true, resolutionRatio = 100`; `lowEndSettings(base, enabled = true, 4096)` trả `skinAnimationEnabled = false, resolutionRatio <= 75`.

- [ ] **Step 2: Chạy test thấy FAIL** (lệnh như Task 2).

- [ ] **Step 3: Tách helper và implement toggle máy yếu**

Trong `SettingsManager`, tách thân `applyLowEndMode` thành `lowEndSettings(base, enabled, totalRamMb)` thuần; `applyLowEndMode` chỉ gọi helper rồi `updateSettings`. Trong tab Hiệu năng thêm `SettingSwitchRow("Chế độ máy yếu", ...)`. `onCheckedChange`: gọi `applyLowEndMode`, **không** gọi `commitSettings()` ngay; đồng bộ các biến local (`lowEndMode`, `uiAnimations`, `skinAnimOn`, `resolution`, `ram`, `snow`, `gc`) từ kết quả trả về rồi lưu qua `SettingsManager.updateSettings`.

- [ ] **Step 4: Implement nút Kiểm tra & sửa cấu hình**

Trong tab Nâng cao thêm nút chạy trong `rememberCoroutineScope()`: `checkAndFixSettings` trước, rồi `ConfigDoctor.inspect(context, InstanceManager.selectedInstance.value)`; gộp bằng `mergedFixMessages`; mỗi issue có nút "Sửa" gọi `issue.autoFix?.invoke(context)` (suspend). Dùng `AmberAlert` hiện có để hiển thị.

- [ ] **Step 5: Test + build + commit**

### Task 4: Onboarding lần đầu

**Files:**
- Create: `ui/dialogs/AmberOnboardingDialog.kt`
- Modify: `MainActivity.kt`
- Test: `app/src/test/java/com/israadev/nuxlauncher/OnboardingGateTest.kt`

**Interfaces:**
- Consumes: `LauncherSettings.onboardingCompleted`.
- Produces: `AmberOnboardingDialog(enabled: Boolean, onFinished: () -> Unit)`; `internal fun shouldShowOnboarding(introDone: Boolean, migrationIdle: Boolean, updateOpen: Boolean, whatsNewOpen: Boolean, completed: Boolean): Boolean`.

- [ ] **Step 1: Test gate**

Assert trả `true` chỉ khi `introDone && migrationIdle && !updateOpen && !whatsNewOpen && !completed`.

- [ ] **Step 2: Chạy test thấy FAIL.**

- [ ] **Step 3: Implement dialog 4 trang** (tải game, tạo instance, chỉnh control, hoàn tất) bằng `AmberAlert`; "Bỏ qua" cũng gọi `onFinished`.

- [ ] **Step 4: Nối vào MainActivity** sau `AmberWhatsNewPrompt`, dùng gate trên; `onFinished` ghi `onboardingCompleted = true`.

- [ ] **Step 5: Test + build + commit**

### Task 5: CurseForge key-entry khi thiếu key

**Files:** Modify `ui/screens/ModsScreen.kt`

**Interfaces:**
- Consumes: `CurseForgeKeyDialog` hiện có, `BuildConfig.CURSEFORGE_API_KEY`.
- Produces: nút CurseForge luôn hiển thị; bấm khi thiếu key mở dialog nhập.

- [ ] **Step 1: Build kiểm tra hiện trạng** (compileDebugKotlin) — đảm bảo không lỗi cũ.
- [ ] **Step 2: Sửa luồng bấm CurseForge**: nếu key trống → mở `CurseForgeKeyDialog` thay vì chuyển nguồn; nếu có key → giữ hành vi cũ.
- [ ] **Step 3: Build + commit**

### Task 6: Hàng đợi tải xuống

**Files:**
- Create: `core/download/DownloadQueue.kt`, `ui/dialogs/NuxDownloadQueueDialog.kt`
- Modify: `ui/screens/ModsScreen.kt`, `core/download/MinecraftDownloader.kt`
- Test: `app/src/test/java/com/israadev/nuxlauncher/DownloadQueueTest.kt`

**Interfaces:**
- Consumes: `ResilientHttp`, `LimitedInputStream`, ngưỡng 500 MB hiện có, `DownloadKeepAliveService`.
- Produces: `data class DownloadTask(id, name, url, dest, status, progress, bytes)`; `object DownloadQueue { fun enqueue(task): String; fun pause(id); fun resume(id); fun retry(id); fun cancel(id); val tasks: StateFlow<List<DownloadTask>> }`.

- [ ] **Step 1: Test chuyển trạng thái**

Assert `enqueue` → `QUEUED`; `pause` → `PAUSED`; `resume` → `QUEUED/DOWNLOADING`; `retry` từ `ERROR` → `QUEUED`; `cancel` → task biến mất; không có 2 task `DOWNLOADING` cùng lúc.

- [ ] **Step 2: Chạy test thấy FAIL.**

- [ ] **Step 3: Implement DownloadQueue** (Mutex + StateFlow, retry backoff, ghi file theo stream tới `.part` rồi rename).

- [ ] **Step 4: Implement dialog** với nút pause/resume/retry/xóa; nối entry point từ ModsScreen và luồng tải game.

- [ ] **Step 5: Test + build + commit**

### Task 7: Trình quản lý file

**Files:**
- Create: `ui/screens/FileManagerScreen.kt`
- Modify: `ui/screens/DashboardScreen.kt` (điều hướng)
- Test: không có (UI thuần); verification = build + code review.

**Interfaces:**
- Consumes: `InstanceManager.getNuxDir/getInstanceDir/openFolder`.
- Produces: `fun FileManagerScreen(onBack: () -> Unit)`; `internal fun quickFolders(context): List<Pair<String, File>>`.

- [ ] **Step 1: Implement `quickFolders`** trả đúng các thư mục: gốc, versions, mods, resourcepacks, shaderpacks, saves, skins, capes, backups (bỏ thư mục không tồn tại).
- [ ] **Step 2: Implement screen** liệt kê/diều hướng thư mục, sao chép/xóa/đổi tên có xác nhận, mở file bằng SAF.
- [ ] **Step 3: Nối điều hướng từ Home + build + commit**

### Task 8: Backup & restore đầy đủ

**Files:**
- Modify: `core/instance/InstanceManager.kt`, `core/settings/SettingsManager.kt`, `ui/dialogs/NuxEditInstanceDialog.kt`, `ui/dialogs/NuxControlPresetsDialog.kt`
- Test: `app/src/test/java/com/israadev/nuxlauncher/BackupNameTest.kt`

**Interfaces:**
- Consumes: `exportInstanceZip`, `WorldExporter/WorldInstaller`, control share code `EJC1:`.
- Produces: `fun importInstanceZip(context, uri, conflictPolicy): ImportResult`; `fun exportSettingsBackup(context): Uri`; `fun importSettingsBackup(context, uri): Result<LauncherSettings>`.

- [ ] **Step 1: Test trùng tên**

Assert `resolveImportName("MyPack", existingNames)` trả `"MyPack (2)"` và không trùng; assert schema settings không hợp lệ bị từ chối.

- [ ] **Step 2: Chạy test thấy FAIL.**

- [ ] **Step 3: Implement import instance ZIP** (kiểm tra cấu trúc, trùng tên → hỏi xác nhận) +Settings backup/restore JSON + nút khôi phục control/world.

- [ ] **Step 4: Test + build + commit**

### Task 9: Thông báo cập nhật modpack & phiên bản

**Files:**
- Create: `core/update/ContentUpdateChecker.kt`
- Modify: `core/update/UpdateManager.kt`, `ui/dialogs/AmberUpdatePrompt.kt` (hoặc dialog riêng)
- Test: `app/src/test/java/com/israadev/nuxlauncher/VersionCompareTest.kt`

**Interfaces:**
- Consumes: `MojangManifestService`, `ModUpdatePlanner`, `UpdateManager.promptOpen`.
- Produces: `internal fun hasNewerVersion(current: String, latest: String): Boolean` (so sánh số, không so sánh chuỗi).

- [ ] **Step 1: Test so sánh `"1.20.4" < "1.21"`**, `"1.21" == "1.21"`, snapshot không bị coi là mới hơn release.
- [ ] **Step 2: Chạy test thấy FAIL.**
- [ ] **Step 3: Implement checker + badge + dialog riêng**, không chồng lên dialog update launcher.
- [ ] **Step 4: Test + build + commit**

### Task 10: Live TikTok

**Files:**
- Modify: `settings.gradle.kts`, `app/build.gradle.kts` (JitPack + dependency)
- Modify: `core/models/LauncherSettings.kt` (`tiktokSessionId`)
- Create: `core/streamer/TikTokLiveManager.kt`, `ui/streamer/TikTokLiveOverlay.kt`
- Modify: `ui/screens/SettingsScreen.kt`
- Test: `app/src/test/java/com/israadev/nuxlauncher/TikTokRedactionTest.kt`

**Interfaces:**
- Consumes: `TikTokLive.newClient(username).configure { setSessionId(...) }`, events `onComment/onGift/onRoomInfo/onJoin/onFollow/onError/onDisconnected`.
- Produces: `object TikTokLiveManager { val events: StateFlow<List<TikTokEvent>>; fun connect(user, sessionId?); fun disconnect() }`; `internal fun redactSession(text: String): String`.

- [ ] **Step 1: Test redaction** — sessionId/cookie không xuất hiện trong chuỗi log/ sharing.
- [ ] **Step 2: Chạy test thấy FAIL.**
- [ ] **Step 3: Thêm dependency JitPack** `maven { url = uri("https://jitpack.io") }` và `implementation("com.github.jwdeveloper.TikTok-Live-Java:Client:1.13.0-Release")`; build online để tải.
- [ ] **Step 4: Implement manager** (IO dispatcher, giới hạn 50 event, tự reconnect backoff, dừng khi overlay tắt/lowEndMode/vào game) + overlay + 2 field cài đặt (username, sessionId).
- [ ] **Step 5: Test + build online + commit**

### Task 11: Bổ sung K (version info, renderer, auto-fix, VI+Quilt, lọc mod theo MC)

**Files:**
- Modify: `ui/screens/CreateInstanceScreen.kt`, `core/renderer/NuxRendererRegistry.kt`, `core/perf/ConfigDoctor.kt`, `core/crash/CrashRecovery.kt`, `core/account/*` (i18n default), `core/mods/SmartModPacks.kt`, `ui/i18n/*`
- Test: `app/src/test/java/com/israadev/nuxlauncher/ModSuggestionTest.kt`

**Interfaces:**
- Consumes: `VersionDetail`, `RendererInfo`, `SmartModPacks.ModSuggestion`.
- Produces: `ModSuggestion.supportedMcVersions: List<String>` (khoảng dạng `"1.21+"`, `"1.20.x"`); `internal fun supportsMcVersion(range: String, mc: String): Boolean`; `RendererInfo.deviceHint: String`; `internal fun shouldConfirmBeforeLaunch(jarNames: List<String>): Boolean`.

- [ ] **Step 1: Test lọc version**

Assert `supportsMcVersion("1.21+", "1.21.1") == true`, `"1.21+"` với `"1.20.4" == false`, `"1.20.x"` với `"1.20.4" == true`. Assert hàm kiểm tra trước launch trả `confirmRequired = true` khi danh sách jar có `sodium` + `embeddium`.

- [ ] **Step 2: Chạy test thấy FAIL.**

- [ ] **Step 3: K1 — thông tin phiên bản**

Trong `CreateInstanceScreen`, mỗi `VersionItem` hiện badge Đã cài/Chưa cài, ngày phát hành, loại; dung lượng lấy từ `VersionDetail`, nếu chưa có thì hiển thị "đang tính…" rồi cập nhật (không bịa số).

- [ ] **Step 4: K2 — mô tả renderer**

Thêm `deviceHint: String` vào `NuxRendererRegistry.RendererInfo` và hiển thị dưới mỗi lựa chọn renderer trong Settings.

- [ ] **Step 5: K3 — tự sửa lỗi thật**

Bổ sung `autoFix` trong `ConfigDoctor`/`CrashRecovery` cho: Java thiếu, loader sai, thư viện thiếu, file jar hỏng, dependency mod thiếu; mỗi cái có xác nhận + log, không tự xóa mod.

- [ ] **Step 6: K4 + cảnh báo xung đột trước khi chơi**

Đặt `vi` làm ngôn ngữ mặc định, thêm ô Quilt trong `CreateInstanceScreen`. Gọi `SmartModPacks.detectModConflicts` trước khi `GameLauncher` khởi chạy; nếu có conflict thì hiện `AmberAlert` với nút "Vẫn chơi"/"Hủy" (test: với 2 mod xung đột, launch path trả `confirmRequired = true`).

- [ ] **Step 7: K5 — lọc mod theo MC version**

Thêm `supportedMcVersions` vào `ModSuggestion`, dùng `supportsMcVersion` trong `suggestionsFor`, hiện lý do khi mod bị ẩn.

- [ ] **Step 8: Test + build + commit**

### Task 12: Bổ sung L (FPS, rà soát UI/settings/perf, modpack storage) + tổng kết

**Files:**
- Modify: `core/models/LauncherSettings.kt`, `ui/screens/SettingsScreen.kt`, `ui/screens/CreateInstanceScreen.kt`, `ui/screens/ModsScreen.kt`, `changelog/entries/*`
- Test: `app/src/test/java/com/israadev/nuxlauncher/SettingsDefaultsTest.kt`

**Interfaces:**
- Consumes: `MCOptions`/`options.txt`, `SettingsManager`.
- Produces: `LauncherSettings.fpsCap: Int = 0`; `internal fun normalizeFpsCap(value: Int): Int` (0 hoặc 30..240).

- [ ] **Step 1: Test normalizeFpsCap** — âm → 0, 15 → 0, 60 → 60, 1000 → 240.
- [ ] **Step 2: Chạy test thấy FAIL.**
- [ ] **Step 3: L1 — cài đặt FPS**

Thêm `fpsCap: Int = 0` và `normalizeFpsCap`; thêm dòng chọn FPS trong Settings › Hiệu năng, ghi vào `options.txt` khi khởi chạy; phân biệt với `lockRefresh60`.

- [ ] **Step 4: L2 + L3 — rà soát UI và cài đặt**

Đi qua Home/CreateInstance/Mods/Accounts/Settings/Control editor: touch target ≥ 48dp, bố cục đồng bộ màn hình nhỏ/lớn; kiểm tra từng nút/công tắc lưu và áp dụng thật (RAM, Java, thư mục game, độ phân giải, FPS, renderer, ngôn ngữ, reset). Sửa các điều khiển hỏng.

- [ ] **Step 5: L4 + L5 — hiệu năng và dung lượng modpack**

Chuyển tác vụ nặng lúc mở app sang lazy/background; áp ngưỡng 500 MB cho luồng cài modpack trong `CreateInstanceScreen`/`ModsScreen` với thông báo tiếng Việt.

- [ ] **Step 6: Chạy toàn bộ unit test + `assembleDebug` + commit**

```bash
ANDROID_HOME=$HOME/android-sdk sh gradlew testDebugUnitTest --offline --console=plain
ANDROID_HOME=$HOME/android-sdk sh gradlew assembleDebug --console=plain
```

- [ ] **Step 7: Viết changelog entry** liệt kê A–L và ghi rõ mục chưa test được trên máy thật (chạy game, live TikTok thật).

---

## Execution Handoff

Plan complete. Because the tasks share `LauncherSettings`/`SettingsManager` interfaces but each ends with its own build/test, both approaches work. Recommend **subagent-driven** for the first pass because 7 compile errors must be fixed before anything else and a bad fix in a shared interface would break every later task; a fresh reviewer per task contains that risk. Native is acceptable if time is tighter.
