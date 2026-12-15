# PHASE 3 — Rà soát tĩnh luồng khởi chạy game (bấm CHƠI NGAY lần đầu)

Ngày: 15/12/2026 · Nền tảng kiểm tra: commit `a54ff68` (0.4.0 Phase 2) · Phương pháp: **đọc tĩnh toàn bộ** chuỗi
`HomeScreen → ZalithGameEngine → LaunchConfig (parcel) → GameActivity (:game) → GameLauncher`, đối chiếu mã gốc
Zalith trong `zalith-engine/` và bản giải nén `/data/user/0/ai.antigem/files/usr/tmp/opencode/zalith-src/ZalithLauncher2-main`.
**Chưa chạy trên máy thật** (không có thiết bị). Mọi kết luận dưới đây là suy luận từ mã nguồn đã đọc; chỗ không chắc ghi rõ "chưa kiểm chứng".

> ⚠️ **APK 0.4.0 cũ (artifact của `a54ff68`, file `ellen-joe-launcher-0.4.0-github-debug.apk` ở gốc repo) CHỨA lỗi nghiêm trọng số 1 dưới đây.**
> Phải build lại bằng GitHub Actions từ commit chứa các sửa chữa Phase 3 này rồi mới cài artifact mới lên máy thật.

## Kiểm chứng đã chạy trong đợt này

```
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "com.ellenjoe.launcher.GameEngineTest" :app:lintDebug
→ BUILD SUCCESSFUL (5m39s). GameEngineTest: 7 tests, 0 failures. lintDebug: pass.
```

Không chạy được task assembly native (NDK) trong máy này vì thiếu `/bin/bash` (`ls /bin/bash` → không tồn tại) — phần native
dựa trên việc CI của Phase 2 đã build xanh và APK 0.4.0 đã kiểm tra tay (mục 5).

---

## 1. Lỗi nghiêm trọng đã sửa

### 1.1 `DriverPluginManager.getDriver()` crash `IndexOutOfBounds` — game không bao giờ vào được JVM **[ĐÃ SỬA]**

- `GameLauncher.initEnv()` (gọi trong `Launcher.setEnv()` trước khi tạo JVM) gọi
  `DriverPluginManager.getDriver(version.getDriver())`.
- `DriverPluginManager.getDriver()` là `driverList.find { it.id == driverId } ?: driverList[0]` — danh sách chỉ được điền bởi
  `initDriver(context)`, được gọi duy nhất qua `PluginLoader.loadAllPlugins()`.
- Ellen không hề gọi `PluginLoader.loadAllPlugins()` ở bất cứ đâu (bản gốc gọi ở `MainActivity` và trong `VMActivity.startInitialization()`
  ngay sau `Renderers.init()`) → `driverList` rỗng → **mọi lần bấm Chơi đều chết tại bước dựng env, trước cả khi JRE khởi động**
  (bị `EllenGameHandler` bắt thành mã thoát `-1`, hiện hộp thoại "Game đã dừng (mã -1)").
- **Sửa** (`GameActivity.kt`, `prepare()`, thread IO, ngay sau `Renderers.init()` như `VMActivity` gốc):
  gọi `PluginLoader.loadAllPlugins(this, false)` bọc `runCatching`; nếu hỏng thì fallback `DriverPluginManager.initDriver(this)`
  để chắc chắn driver mặc định ("default turnip", nằm sẵn trong `nativeLibraryDir`) luôn có mặt. Lỗi nạp plugin ngoài
  (query/hiễu APK khác) không còn chặn được việc vào game.

Đây là lỗi chặn cứng (100% khởi chạy thất bại) và là sửa chữa quan trọng nhất của đợt này.

## 2. Các sửa chữa nhỏ khác (đều trong phạm vi cho phép)

| # | File | Sửa gì | Vì sao |
|---|------|--------|--------|
| 2.1 | `ui/GameActivity.kt` (`prepare()`) | Thêm `UnpackJnaTask`: giải nén JNA natives đóng gói trước khi tải game; kèm kiểm tra lại `checkState()` sau giải nén cho components/JRE/JNA | `SplashActivity` gốc unpack JNA, Ellen bỏ sót. Thiếu thì `MinecraftDownloader.ensureJnaNative()` phải tải AAR từ Maven lúc chạy, hỏng khi offline/mạng yếu. Assets + manifest SHA-1 cho `runtimes/jna` đều đã được build sinh (mục 5). |
| 2.2 | `ui/GameActivity.kt` (`prepare()`) | JRE: nếu `UnpackJreTask.isCheckFailed()` thì ném lỗi rõ ràng thay vì bỏ qua lặng lẽ; sau `run()` kiểm tra lại `FINISHED` cho JRE và cho từng component | Trước đây JRE hỏng bị bỏ qua, game rơi xuống JRE 8 qua chuỗi fallback của `GameLauncher.getRuntime()` rồi chết khó hiểu trong JVM. Nay hiện đúng nguyên nhân ở hộp thoại. |
| 2.3 | `ui/GameActivity.kt` (`onCreate()`) | Gọi `NotificationManager.initManager()` trước `startService(GameService)` | Chưa ai tạo notification channel: `GameService.startForeground()` với channel không tồn tại bị hệ thống nuốt/không cho foreground đúng cách → tiến trình `:game` dễ bị hệ thống giết khi tắt màn hình/áp lực RAM lúc đang tải game. Bản gốc tạo ở `MainActivity`. |
| 2.4 | `ui/GameActivity.kt` (`tryStartGame()`) | Bọc `handler.execute()` bằng try/catch → `onLauncherExit(-1)` | Lỗi ở `ZLBridge.setupBridgeWindow()` (native chưa nạp) hay `MCOptions.setup()` trước đây làm coroutine chết lặng: màn hình đen treo, không hộp thoại, không lối thoát (trừ ✕ Thoát). |
| 2.5 | `ui/GameActivity.kt` (`prepare()`) | Chạm `CallbackBridge` lần đầu ở `Dispatchers.IO`, chỉ `LoggerBridge.start()` ở Main | `VMActivity` gốc ghi chú rõ: chạm đầu tiên vào `CallbackBridge` nạp `libpojavexec` + tạo buffer tay cầm qua JNI, phải làm ở nền. Ellen trước đây làm trên main thread. |
| 2.6 | `data/engine/ZalithMappings.kt` | `sanitizeAccountName()`: chỉ giữ `[A-Za-z0-9_]` ASCII | `Char.isLetterOrDigit()` nhận cả chữ tiếng Việt có dấu — tên đó không hợp lệ với Mojang/offline auth và tạo UUID khác chuẩn. Tiêu đề hàm đã ghi `[A-Za-z0-9_]` nhưng code cũ không đúng. Test cũ vẫn xanh. |
| 2.7 | `AndroidManifest.xml` (GameActivity) | `configChanges` thêm `density\|uiMode\|fontScale` | Ellen không có cơ chế giữ session như `VMActivity` của gốc (ViewModel giữ `LaunchSession` qua recreate). Đổi độ đậm chữ/sáng-tối/mật độ lúc đang chơi sẽ recreate activity → tạo `GameLauncher` thứ hai trong cùng tiến trình `:game` đã có JVM → xung đột. Thêm các cờ này để activity không bị recreate vì mấy thay đổi đó (token gốc của Zalith giữ nguyên). |

Không sửa: `ZalithGameEngine.kt`, `GameEngine.kt`, điểm gọi launch trong `HomeScreen.kt` — đã kiểm chứng đúng (mục 4), không cần đụng.

## 3. Bảng kiểm chứng từng mắt xích

### 3.1 Thứ tự khởi tạo & `ZLApplication`

| Mắt xích | Kết luận |
|----------|----------|
| Manifest Ellen không khai báo `android:name` cho `<application>` | **Đúng, phải giữ như vậy.** `ZLApplication` trong Ellen là shim Phase 1 — lớp thường có companion `DEVICE_ARCHITECTURE`, **không phải** `Application` subclass. Khai báo nó vào manifest sẽ crash ngay khi khởi động app. |
| `ZLApplication.onCreate` gốc làm gì mà Ellen phải tự làm thay | Gốc: `GlobalContext`, `TLSSecurity.install()`, `refreshContext()` (= `PathManager.refreshPaths`), `Fishnet.init`, `MMKV.initialize`, `loadAllSettings`, `Logger.initialize`, `TaskKeepAlive.initialize`, `AccountsManager.initialize`, `GamePathManager.initialize`, ghi đè `DIR_FILES_PRIVATE = getDir("files")`, `DEVICE_ARCHITECTURE`. |
| Ellen ở tiến trình chính (`ZalithGameEngine.ensureZalithInit`) | Đủ cho đường main: `GlobalContext` (kiểm tra `Delegates.notNull` rồi mới gán), `PathManager.refreshPaths`, `Logger.initialize` — đúng thứ tự (PathManager trước Logger, vì `Logger.initialize` cần `DIR_FILES_EXTERNAL`). Không cài TLS ở tiến trình chính: chấp nhận được vì `loadVersion()` chỉ đọc file local, không tải mạng. |
| Ellen ở tiến trình `:game` (`GameActivity.onCreate`) | Đủ: `GlobalContext` → `refreshContext` → TLS → `Logger.initialize` → (mới thêm) tạo notification channel → `startService(GameService)`, tất cả **trước** `setContent`/mọi chạm tới `PathManager`/`LibPath`/`GamePathManager`. Quan trọng vì `LibPath`, `RuntimesManager.RUNTIME_FOLDER`, `GamePathManager.defaultGamePath` đều đọc `PathManager.DIR_*` (lateinit) ngay lúc khởi tạo object — chạm sớm sẽ `UninitializedPropertyAccessException`. Đã kiểm tra: không có đường nào chạm các object đó trước `refreshContext()` (kể cả `AppController` khởi tạo ở `MainActivity` — engine chỉ được giữ tham chiếu, không chạm engine lúc khởi tạo). |
| `Fishnet.init` / `MMKV.initialize` / Coil / Hilt | **Không có trong Ellen, không chặn khởi chạy.** Fishnet chỉ là bắt crash native (thiếu nó thì crash native khó có log — xem rủi ro còn lại). MMKV được thay bằng shim setting in-memory (mục 3.6). Coil/Hilt không nằm trên đường launch (activity Ellen tự dựng `ErrorViewModel`/`EventViewModel` bằng constructor thường). |
| `AccountsManager.initialize` / `GamePathManager.initialize` (cần Room DB) | Không gọi ở cả hai tiến trình. **Không chặn** đường launch của Ellen vì: account được truyền qua `LaunchConfig`, không đọc `AccountsManager.currentAccountFlow` (đó là việc của `GameLaunchFlow` gốc, Ellen không dùng); đường dẫn game được truyền tường minh qua `Version` (mục 3.2). Nhưng **không được** gọi `GamePathManager.reloadPath()`/`VersionsManager.refresh()` ở trạng thái hiện tại (lateinit database + `getGameHome()` mặc định sai) — hiện không nơi nào gọi. |

### 3.2 Đường dẫn thư mục game

- Ellen dùng `gameHome = filesDir` (tự `ZalithGameEngine`), đi qua `VersionsManager.loadVersion(gameHome, version)` —
  `getVersionsHome(gameHome)` = `<gameHome>/versions`. Trùng khớp cây Ellen đã tải: `filesDir/versions/<id>/<id>.jar|json`
  (`AppController.versionJar`). `PathManager.refreshPaths()` **không** ghi đè đường này: nó chỉ dựng các thư mục
  `DIR_GAME=filesDir/games`, `DIR_MULTIRT`, `DIR_COMPONENTS`… phục vụ runtime/component, không đụng gameHome tường minh.
- Quirk của gốc bị Ellen bỏ qua một cách có lợi: `ZLApplication` gốc gán lại `DIR_FILES_PRIVATE = getDir("files")` (khác `context.filesDir`)
  *sau* khi `refreshPaths` đã tính mọi `DIR_*` theo `filesDir` cũ. Ellen không làm vậy nên mọi `DIR_*` nhất quán theo `filesDir` thật. Trong đường launch chỉ có một chỗ dùng `DIR_GAME` (đọc `resolv.conf`) — không ảnh hưởng.
- `GamePathManager` mặc định trỏ tới `<externalFiles>/.minecraft` **khác** `filesDir` của Ellen. Đã grep toàn bộ đường launch:
  mọi chỗ dùng `version.getGameHome()` tường minh (`GameLauncher.getMinecraftPath`, `LaunchArgs` libraries/assets,
  `MinecraftDownloader(gameHome = …)`, `MCOptions` qua `getGameDir()` khi isolation tắt). Các chỗ dùng bản không tham số `getGameHome()`:
  `JvmLauncher` (chế độ chạy jar rời, Ellen không dùng — handler là GAME), mặc định tham số của `MinecraftDownloader`/`BaseMinecraftDownloader`
  (Ellen truyền tường minh nên mặc định không được đánh giá), `VersionsManager.refresh/isVersionExists` (Ellen không gọi).
  **Kết luận: không rò rỉ sang `.minecraft` ở tiến trình ngoài, với điều kiện giữ nguyên kiểu truyền tường minh này.**
- `isolationType = DISABLE` do `ZalithGameEngine` đặt lên `VersionConfig` → `getGameDir() = File(gameHome)` = chính `filesDir`:
  saves/options/resourcepacks của người chơi nằm chung cây `filesDir`. `options.txt` được `MCOptions.setup()` tạo từ asset `game/options.txt` nếu chưa có. Đúng thiết kế MVP.

### 3.3 Giải nén components / JRE / LWJGL lần đầu + manifest SHA-1

- `GameActivity.prepare()` lặp mọi `Components.entries` (auth_libs, caciocavallo, caciocavallo17, lwjgl/3.3.3, lwjgl/3.4.1, launcher),
  chỉ chạy khi `checkState() != FINISHED`. `UnpackSingleTask` mở `<assetsDir>/manifest.json` từ merged assets.
- Manifest SHA-1 được sinh lúc build ở `app/build.gradle.kts` (`writeComponentAssetManifests`, chạy sau `merge<Variant>Assets`,
  sau khi cắt natives không phải arm64) cho đúng các thư mục trên **và** `runtimes/jna`. Đã kiểm chứng trong
  `app/build/intermediates/assets/debug/mergeDebugAssets/`: đủ 6 manifest components + 2 LWJGL + `runtimes/jna/manifest.json`
  (format khớp `AssetManifest`: `formatVersion=1`, `component`, `algorithm="SHA-1"`, `files[{path,size,sha1}]`).
  Nếu build bỏ qua bước này (VD ai đó tắt task), `checkState()` trả `FAILED` và `run()` ném lỗi có ghi log — không treo lặng.
- Sau sửa 2.1/2.2 còn có kiểm tra `FINISHED` sau giải nén cho cả 3 nhóm.
- LWJGL: `Launcher.initLwjglComponent()` còn tự kiểm tra lại đúng component theo phiên bản game (`detectLwjglVersion` → 1.21.4 là 3.3.3)
  trước khi chạy JVM — lớp kiểm tra thứ hai, tốt.
- JRE: tài nguyên trong APK đã kiểm chứng tay: `assets/runtimes/jre-21/{bin-arm64.tar.xz, universal.tar.xz, version}` có trong
  APK 0.4.0. `resolveJre()` ưu tiên `version.getJavaRuntime()` (Ellen đặt `Internal-21`) nên map đúng `Jre.JRE_21`.
  Chuỗi fallback của `GameLauncher.getRuntime()`: runtime đã chỉ định mà không tồn tại → rơi về `Internal-8` → auto-pick runtime gần nhất
  **đã cài trên máy**. Hệ quả: nếu JRE cần thiết chưa giải nén được thì dù fallback "cứu" được sang JRE khác đã có sẵn, vẫn có thể sai bản Java.
  Sau sửa 2.2, trường hợp này hiện lỗi rõ ràng ngay từ bước chuẩn bị thay vì chết trong JVM.

### 3.4 `MinecraftDownloader` trước launch

- Có gọi, đúng mẫu `GameLaunchFlow` gốc: `DownloadMode.VERIFY_AND_REPAIR`, `gameHome = version.getGameHome()`,
  `version = minecraftVersion ?: versionName`, `customName = versionName`, `jnaManifestProvider` từ `VersionInfoParser(...).build()`.
  Đọc lại JSON từ `<gameHome>/versions/<customName>/<customName>.json` (đã được `ZalithGameEngine` kiểm tra tồn tại trước đó).
- Đây là bước **bắt buộc** vì Ellen chỉ tải sẵn client jar + json ở màn hình Phiên bản; libraries/assets chưa có cho tới bước này.
- Lan truyền lỗi đã kiểm chứng: task ném → `TaskFlowExecutor` gọi `onError` của task (chỉ `setStatus`) rồi **rethrow** →
  `downloadGameFiles()` nhận qua `onError` của executor và `throw` lại → `prepare()` bắt, hiện hộp thoại mã `-1`.
  Lỗi mạng lúc tải libraries/assets vì thế hiện hộp thoại chứ không treo.
- `ensureJnaNative()` cuối task: tìm JNA đóng gói, không thấy mới tải AAR từ Maven (có mirror BMCL). Sau sửa 2.1, bản đóng gói sẽ có sẵn.
  Lỗi JNA ở bước này chỉ bị log warning rồi cho qua (thiết kế gốc) — nếu cả hai cùng hỏng, JNA jar tự trích native hoặc game lỗi ở tầng JVM, xem log.
- Khác gốc: gốc bỏ qua bước verify nếu `version.skipGameIntegrityCheck()`. Ellen luôn verify — an toàn hơn cho lần chạy đầu.
- `GameLaunchFlow` gốc còn làm `checkMods()` (quét mod, patch lwjgl3ify, bật touch-proxy) và `checkRendererSupport()` (kiểm tra phiên bản renderer hỗ trợ).
  **Ellen bỏ qua cả hai.** Với vanilla 1.21.4 + renderer mặc định thì chấp nhận được (xem mục 3.5 về giới hạn phiên bản renderer);
  với modpack có lwjgl3ify/touchcontroller thì hành vi khác gốc — rủi ro còn lại, không phải lỗi chặn vanilla.

### 3.5 Renderer

- Mọi UUID trong `ZalithMappings` **đều tồn tại thật** trong mã Zalith đã chép, kiểm chứng từng cái:
  GL4ES `8b52d82d…`, NG-GL4ES `e7b90ed6…`, KopperZink `0fa435e2…`, MobileGlues `acaf8100…`, VirGL `a3ccc1fe…`, Freedreno `1ad7249f…`
  (đối chiếu `game/renderer/renderers/*.kt`, hàm `getUniqueIdentifier()`). `Renderers.setCurrentRenderer()` không tìm thấy sẽ rơi về renderer đầu danh sách (NG-GL4ES) và log warning — nay không xảy ra với các nhãn Ellen hỗ trợ.
- `Renderers.init()` được gọi trong bước chuẩn bị (IO) như `VMActivity` gốc; `GameLauncher.initRendererConfig()` đặt current renderer từ `version.getRenderer()` trước khi chạy. Thiếu `init()` sẽ `IllegalStateException("Uninitialized renderer!")` — không xảy ra.
- Giới hạn phiên bản: GL4ES `getMaxMCVersion() = "1.21.4"` — **khớp đúng bản test 1.21.4**, bản cao hơn sẽ ngoài hỗ trợ (gốc có bước kiểm tra/chặn, Ellen bỏ qua bước này nên sẽ thử chạy và lỗi ở tầng native). Các renderer còn lại cho phép tới `26.3-snapshot-3`.
- Thư viện native trong APK 0.4.0 đã kiểm tra tay bằng `unzip -l`: có đủ `libgl4es_114.so`, `libng_gl4es.so`, `libmobileglues.so`,
  `libglxshim.so`, `libOSMesa_8/2121/2300d.so`, `libpojavexec.so`, `libpojavexec_awt.so`, `libexithook.so`, `libSDL2/3.so` (arm64-v8a).
- `graphicsApi` trong `VersionConfig` Ellen để null → shim mặc định `DEFAULT_OPENGL`: đúng cho mọi đường dịch GL→(Zink/VirGL/MobileGlues) ở 1.21.4 (vanilla chưa có backend Vulkan riêng).
- Chưa kiểm chứng: `prepareRendererLaunchConfig()` cho MobileGlues (renderer khả cấu hình duy nhất trong danh sách, nhãn "ANGLE" của Ellen) trên máy thật; mặc định "OpenGL ES" → GL4ES không đi qua đường này.

### 3.6 RAM → JVM args và shim setting trong tiến trình `:game`

- **RAM/versionConfig đi qua parcel, không đọc lại shim.** `ZalithGameEngine` gán `ramAllocation` lên `VersionConfig` ở tiến trình chính;
  `LaunchConfig` parcel mang cả `Version` sang `:game`. Đã đọc `VersionConfig.writeToParcel`/`CREATOR`: ghi/đọc đủ
  `javaRuntime, renderer, isolationType, ramAllocation, serverIp…` theo đúng thứ tự. Ở `:game`,
  `Version.getRamAllocation()` lấy `versionConfig.ramAllocation` (≥256) rồi mới `min(…, maxMemoryForSettings)`;
  `GameLauncher.progressFinalUserArgs()` truyền đúng số này vào `-Xmx` qua `Launcher`.
  Shim `GameSettings.ramAllocation` (null → `getOrMin()` = 256) chỉ là phương án cuối nếu parcel mất giá trị — **không xảy ra trong luồng hiện tại**,
  nhưng là rủi ro nếu sau này ai đổi cách truyền config.
- Ngược lại các setting **không** có trong parcel thì `:game` dùng mặc định của shim in-memory (mỗi tiến trình một bản mới):
  `autoPickJavaRuntime=true`, `jvmArgs=""`, `javaRuntime=""` (chỉ dùng khi version không chỉ định — Ellen luôn chỉ định),
  `versionIsolation=true` (bị `isolationType=DISABLE` trong parcel đè), `RendererSettings.renderer=""` (bị UUID renderer trong parcel đè),
  `vulkanDriver="default turnip"` (khớp id driver mặc định do `initDriver` tạo — mục 1.1), `graphicsApi=DEFAULT_OPENGL` (mục 3.5),
  `resolutionRatio` các cờ hiển thị… không được đọc trên đường launch (đã grep). Kết luận: **các mặc định shim còn sót lại đều vô hại cho lần chạy đầu vanilla.**
- Lưu ý phụ: các setting Ellen riêng (khung cảm ứng, độ phân giải render) do `GameActivity` đọc từ `SettingsStore` (SharedPreferences)
  trong tiến trình `:game`. SharedPreferences đa tiến trình được Android khuyến cáo không an toàn tuyệt đối: nếu người dùng vừa đổi
  độ phân giải rồi bấm Chơi ngay, `:game` có thể đọc giá trị cũ của lần lưu trước. Ảnh hưởng nhỏ (độ phân giải/nút bấm), không chặn vào game.
- `ZalithGameEngine` gán cấu hình lên `VersionConfig` **chỉ trong bộ nhớ** (không `save()` xuống `version.config`). Parcel mang đi nên không cần;
  ghi chú để không ai "sửa" thành đọc lại file config ở `:game` mà mất giá trị vừa gán.
- Việc đọc/ghi file của `loadVersion()` + `VersionConfig.parseConfig()` (tạo `version.config` nếu chưa có) diễn ra trên **main thread**
  trong `ZalithGameEngine.launch()` (nút bấm gọi đồng bộ). File nhỏ nên thực tế khó cảm nhận, nhưng là điểm nghẽn tiềm ẩn nếu thư mục
  version lớn/snapshot chậm. Chưa sửa vì đổi sang async sẽ đụng API đồng bộ của `GameEngine` và điểm gọi ở `HomeScreen`.

### 3.7 Account offline

- Dựng đúng mẫu local của Zalith: `username` đã sanitize (sau sửa 2.6 chỉ ASCII), `profileId` = UUID offline chuẩn Mojang
  `nameUUIDFromBytes("OfflinePlayer:<tên>")`, `accessToken/clientToken/refreshToken = "0"`, `accountType = AccountType.LOCAL.tag` ("Local").
- Khác biệt cố ý so với gốc: Zalith tự sinh UUID local 34 ký tự theo thuật toán riêng (`getLocalUuid`, phục vụ skin parity) trong khi
  Ellen dùng UUID offline chuẩn Mojang (32 hex sau khi bỏ dấu `-` ở `LaunchArgs`). Với thế giới mới tạo trong Ellen thì vô hại và còn
  tương thích ngược với các máy chủ offline khác; chỉ khác nếu người dùng mang save cũ tạo bằng Zalith gốc (UUID khác → "mất" nhân vật trong save đó).
- `LaunchArgs` đặt `auth_player_name/auth_uuid`, `user_type="msa"` như mọi launcher offline khác; không có skin file (`hasSkinFile=false` vì
  `uniqueUUID` ngẫu nhiên mỗi lần tạo, file `.png` không tồn tại) nên không khởi động offline Yggdrasil server — đúng ý đồ, không cần `AccountsManager`.
- Tên rỗng → `EllenPlayer`. Nhà sản xuất không kiểm tra trùng tên trong Ellen (một tên duy nhất ở Settings) — chấp nhận được cho MVP.

### 3.8 `ZLBridge.setupBridgeWindow` / native

- `ZLBridge` là lớp Java thuần khai báo native; khối `static` nạp `libexithook`, `libpojavexec`, `libpojavexec_awt` bằng
  `System.loadLibrary` ngay khi lớp được chạm đầu tiên. Vì vậy `setupBridgeWindow(surface)` ở đầu `EllenGameHandler.execute()`
  đồng thời là bước nạp native — **không cần nạp trước thủ công**, đúng như `GameHandler` gốc. Thư viện đều có trong APK (mục 3.5).
- Thứ tự surface trong Ellen: `tryStartGame()` chỉ chạy khi `prepared && availableSurfaceTexture != null && RESUMED`;
  surface dựng lại khi game đã chạy thì gọi lại `setupBridgeWindow` + `sendUpdateWindowSize`. `SdlBridge.prepareSurface()` được bọc `runCatching`
  nên đường SDL (chỉ cần cho LWJGL 3.4.1/MC mới) hỏng cũng không chặn đường GLFW 3.3.3 của 1.21.4.
- Sau sửa 2.4/2.5, lỗi nạp native ở tầng Java/Kotlin (kể cả `ExceptionInInitializerError`) hiện hộp thoại thoát thay vì treo/crash khó hiểu.

### 3.9 Thoát game & `ProcessPhoenix`

- Thư viện `process-phoenix 3.0.0` có merged manifest riêng (`PhoenixActivity`/`PhoenixService` ở tiến trình `:phoenix`) — đã kiểm chứng trong merged manifest của bản build.
  `triggerRebirth()` không phụ thuộc `Application` tùy biến: nó giết mọi tiến trình của app rồi mở lại launcher intent.
  Việc Ellen dùng `Application` mặc định của Android **không** ảnh hưởng.
- Mã thoát 0 → `rebirthApp()` (giống hệt `VMActivity` gốc); mã khác 0 → hộp thoại hiện đường dẫn `latest_game.log`.
  Nút "✕ Thoát" trên overlay cũng gọi `rebirthApp()` kể cả khi game đang chạy — giết tiến trình giữa chừng là chấp nhận được cho MVP.
- Một điểm cần lưu ý khi test máy thật: intent mở `GameActivity` mang cờ `NEW_TASK` (vì `startActivity` từ `applicationContext`).
  `ProcessPhoenix` mở lại app từ launcher intent nên về màn hình chính là hành vi kỳ vọng; nếu phoenix thất bại (đã `runCatching` nuốt lỗi),
  `finish()` sẽ đóng task game và lộ ra màn hình trước đó tuỳ hệ thống — xem bước 8 trong checklist.

### 3.10 Manifest / service / quyền

- Đã đối chiếu merged manifest của bản build: `GameActivity` (`:game`), `GameService` (`:game`, `specialUse` + property),
  `JvmService` (`:jvm`) đều có mặt. `JvmService` chỉ dành cho chế độ chạy jar rời — luồng GAME của Ellen tạo JVM trong tiến trình `:game` qua JNI (`Launcher.launchJvm`) nên không cần, khai báo thừa không hại.
- Quyền: INTERNET, FOREGROUND_SERVICE(+SPECIAL_USE), POST_NOTIFICATIONS, BLUETOOTH(_CONNECT), RECORD_AUDIO, WAKE_LOCK, VIBRATE có đủ cho đường game cơ bản.
  `POST_NOTIFICATIONS` chưa được xin runtime ở đâu trong Ellen: trên Android 13+ thông báo foreground service có thể bị ẩn nhưng
  `startForeground` vẫn chạy (service tự bắt ngoại lệ và log).
- Thiếu so với gốc: `FolderProvider`/`FileProvider` (trình duyệt thư mục trong game, chia sẻ log) — Ellen cố ý dùng `openPath = {}` no-op và chưa có tính năng chia sẻ log từ trong game nên **không chặn lần chạy đầu**. `TaskKeepAliveService` của gốc không có: bản copy ở Ellen là shim đếm số task (no-op giữ tiến trình), việc giữ tiến trình `:game` do `GameService` foreground đảm nhận.
- `GameActivity.configChanges`: xem sửa 2.7.

### 3.11 Điểm gọi ở `HomeScreen` (nhánh đã tải bản game)

- `versionInstalled` dựa trên file jar thật; tầng tải dùng file `.part` rồi rename khi hoàn tất nên jar chỉ tồn tại khi tải xong
  (hoặc bản cũ hoàn chỉnh) — bấm Chơi giữa lúc đang tải sẽ hiện dialog "chưa có bản" hoặc bị `ZalithGameEngine` từ chối nhẹ nhàng, không vào game với jar dở.
- `LaunchRequest.loader` lấy từ hồ sơ nhưng **toàn bộ đường launch bỏ qua loader**: game luôn chạy **vanilla** theo `<version>.json` của Mojang.
  Fabric/Forge/Quilt chưa được cài bởi Ellen ở bất cứ bước nào (chỉ tải mod lẻ vào `filesDir/mods`). Hồ sơ ghi "FABRIC" vì vậy chỉ là nhãn,
  không phải hành vi thật — giới hạn MVP đã biết, không phải lỗi crash; ghi rõ ở checklist để người dùng không kết luận sai.
- `serverAddress` luôn `null` từ Home: vào thẳng menu chính của game thay vì vào máy chủ. `VersionConfig.serverIp` rỗng an toàn.
- `ZalithGameEngine` kiểm tra jar + json tồn tại trước khi mở activity và trả `LaunchResult.Failed` kèm câu tiếng Việt có hướng dẫn tải lại — nhánh lỗi thân thiện, giữ nguyên.

## 4. Lỗi/rủi ro nghiêm trọng nhất còn lại cho lần chạy máy thật đầu tiên

**Crash native trong tiến trình `:game` không hiện hộp thoại nào cả.**
Toàn bộ đường JRE/LWJGL/EGL/renderer chạy bằng native (libpojavexec, ctxbridges, gl4es…) trong tiến trình riêng.
Nếu một thư viện native tự abort (SIGSEGV/SIGABRT), hoặc JRE 21/LWJGL 3.3.3 không tương thích với GPU/driver của máy,
tiến trình `:game` chết ngay lập tức mà không qua được bất kỳ `try/catch` Kotlin nào của các sửa chữa trên:
người dùng có thể thấy app quay về màn hình chính hoặc đóng hẳn, không có log game để đọc. Đây là rủi ro không thể loại bỏ bằng rà soát tĩnh —
chỉ máy thật mới trả lời được. Vì Fishnet (bộ bắt crash native của gốc) không được tích hợp, bằng chứng duy nhất lúc đó là logcat của hệ thống
(xem bước 9 checklist).

Kế tiếp theo mức độ:

1. **Mod/loader không hoạt động** (3.4, 3.11): modpack và Fabric/Forge sẽ chạy như vanilla hoặc lỗi ở tầng JVM nếu version json là bản loader kế thừa mà chưa có jar cha. Không ảnh hưởng kịch bản test vanilla 1.21.4.
2. **Renderer ngoài mặc định chưa kiểm chứng trên máy thật**, nhất là MobileGlues ("ANGLE") qua `prepareRendererLaunchConfig` và các đường Vulkan (Zink/Freedreno/VirGL) phụ thuộc driver GPU của máy.
3. **TransactionTooLarge khi parcel `LaunchConfig`** với version loader lớn (danh sách libraries dài): bản vanilla 1.21.4 nhỏ nên an toàn; `startActivity` ném lỗi sẽ được `ZalithGameEngine` bắt thành thông báo lỗi thay vì crash.
4. **Chậm/khựng ở nút Chơi** vì `loadVersion()` đọc/ghi file trên main thread (3.6) và `PluginLoader.loadAllPlugins()` quét danh sách app installed ở lần vào game đầu trong tiến trình `:game` (đã ở thread IO; trên Android 11+ thiếu `<queries>` nên chủ yếu mất thời gian quét mà không thấy plugin ngoài — driver mặc định vẫn được nạp trước khi quét nên an toàn).

## 5. Danh sách kiểm chứng máy thật (10 bước)

Chuẩn bị: một máy Android arm64, bản **build mới sau các sửa chữa Phase 3** (artifact từ lần chạy GitHub Actions của commit chứa
`docs/PHASE3_AUDIT.md` này — **không** dùng lại file `ellen-joe-launcher-0.4.0-github-debug.apk` cũ trong repo, bản đó còn lỗi mục 1.1).
Cần mạng tốt trong lần đầu (tải libraries/assets ~hundreds MB). Đặt renderer "OpenGL ES", RAM 2–3 GB, tải bản **1.21.4**.

1. **Cài APK mới lên máy** (artifact GitHub Actions của commit Phase 3). Mở app, kiểm tra vào thẳng màn hình Chơi không crash
   (bước này bắt lỗi khởi tạo sớm nếu có, VD khai báo application sai).
2. **Tải bản 1.21.4**: bấm "Tải bản này", chờ task hoàn tất ở màn hình Tải xuống (file `.part` biến mất, trạng thái "Hoàn tất",
   SHA-1 khớp). Chưa bấm Chơi ở bước này.
3. **Bấm ▶ CHƠI NGAY lần đầu**: phải thấy màn hình đen/radio "Đang giải nén thành phần lõi (LWJGL/JRE/JNA)…" không bị đóng sập về màn hình chính.
   Lần đầu giải nén + tải libraries/assets có thể mất vài phút — giữ màn hình sáng, cắm sạc nếu được, không thoát ứng dụng.
4. **Xuất hiện menu chính Minecraft 1.21.4**: nghe/thấy vào được menu, ảnh game hiển thị đúng (không phải màn hình đen treo).
   Đây là bước kiểm chứng toàn bộ đường native/JRE/renderer trên máy thật — quan trọng nhất.
5. **Chơi thử tối thiểu**: tạo một thế giới mới (đúng tên người chơi EllenPlayer ở Tài khoản nếu đã đặt), đi lại bằng joystick,
   phá/đặt một khối bằng nút Đập/Đặt, nhảy bằng nút Nhảy. Kiểm tra cảm ứng không lệch trục.
6. **Mở Chat**: bấm nút Chat, gõ một dòng trong ô chat của overlay, bấm Gửi — chữ phải hiện trong game.
   Gõ phím của bàn phím thật/ngoài (nếu có) kiểm tra chữ không bị lặp/mất (đường `LWJGLCharSender`).
7. **Thoát có kiểm soát**: bấm BACK cứng (hoặc nút ✕ Thoát trên overlay) → về menu tạm dừng của Minecraft → lưu và thoát ra menu chính của game.
   Kỳ vọng: app tự khởi động lại về màn hình Chơi của Ellen (ProcessPhoenix). Ghi lại thời gian chờ và có bị văng về màn hình Android không.
8. **Vào lại lần hai** (kiểm tra đường tắt cache): bấm CHƠI NGAY lần nữa, mở lại cùng thế giới. Kỳ vọng: vào nhanh hơn hẳn
   (components/JRE/libraries đã có sẵn, không giải nén/tải lại từ đầu; lỗi ở đây thường là kiểm tra SHA-1 hoặc JNA).
9. **Khi có lỗi bất kỳ bước nào, chụp đủ ba thứ trước khi tắt app**:
   (a) ảnh chụp màn hình nguyên trạng (kể cả hộp thoại "Game đã dừng (mã …)" nếu có — mã và đường dẫn log trong hộp thoại rất quan trọng);
   (b) màn hình **Nhật ký** trong app (cuộn lên phần có mốc thời gian tương ứng lúc bấm Chơi);
   (c) nếu có máy tính: `adb logcat -v time | grep -i -E "ellen|zalith|pojavexec|FATAL|AndroidRuntime"` trong lúc tái hiện —
   crash native chỉ thấy được ở logcat hệ thống.
10. **Lấy file log ra khỏi máy để gửi lại phát triển**: log game nằm tại đường dẫn hiện trong hộp thoại thoát
    (dạng `…/files/versions/1.21.4/ellen_joe_launcher/latest_game.log` — thư mục nội bộ, cần quyền đọc `Android/data` hoặc adb);
    log launcher nằm ở `Android/data/com.ellenjoe.launcher/files/logs/`. Gửi kèm: mẫu máy + Android version (màn "Máy của bạn" ở trang Chơi),
    renderer/RAM đã đặt, bước số mấy xảy ra lỗi, và ba bằng chứng ở bước 9.

## 6. Phạm vi đã sửa trong đợt này (không commit)

- `app/src/main/java/com/ellenjoe/launcher/ui/GameActivity.kt` — mục 1.1, 2.1–2.5.
- `app/src/main/java/com/ellenjoe/launcher/data/engine/ZalithMappings.kt` — mục 2.6.
- `app/src/main/AndroidManifest.xml` — mục 2.7 (chỉ `configChanges` của GameActivity).
- `docs/PHASE3_AUDIT.md` — tài liệu này.

Không sửa `ZalithGameEngine.kt`, `GameEngine.kt`, `HomeScreen.kt` (đã kiểm chứng đúng ở mục 3.2/3.6/3.7/3.11),
không sửa mã lõi Zalith đã chép, không sửa UI nào khác. Chưa kiểm chứng trên máy thật: toàn bộ tầng native/JRE/renderer/GPU (mục 4),
đường MobileGlues/Vulkan, gamepad thật, SDL (LWJGL 3.4.1 / MC 26.x), mod/loader.
