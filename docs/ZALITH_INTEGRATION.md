# Tích hợp lõi Zalith Launcher 2 vào Ellen Joe Launcher — đối chiếu, file đã chép và các bước nối dây

Ngày lập: 15/12/2026 · Phạm vi repo đích: `/data/user/0/ai.antigem/files/home/projects/ellen-joe-launcher`

> **Trạng thái của đợt việc này:** chỉ chép file vào cây mới `zalith-engine/` + chép
> `zalith-engine/LICENSE-ZALITH` + viết tài liệu này. **Không sửa** bất kỳ file Kotlin/Gradle/AndroidManifest
> hiện có nào của Ellen, **không build thử**, **không chạy thử trên máy thật**, không commit/push.
> Mọi nhận định về API đều dựa trên mã nguồn đã đọc trực tiếp; chỗ chưa đọc kỹ/chưa chắc chắn được ghi rõ ở mục 6.
> Tài liệu này không phải tư vấn pháp lý.

---

## 0. Nguồn và đầu ra (số liệu đã đo)

| Hạng mục | Giá trị |
|---|---|
| File zip nguồn | `/data/user/0/ai.antigem/files/home/.antigem/uploads/9d2ef1a3942e4ba0/ZalithLauncher2-main.zip` (389 MB trên đĩa; `unzip -l`: 2395 entries, 599.673.595 byte giải nén) |
| Thư mục giải nén phân tích | `/data/user/0/ai.antigem/files/usr/tmp/opencode/zalith-src/ZalithLauncher2-main` (579 MB, 1850 file) |
| Cây đích trong Ellen | `zalith-engine/` ở gốc repo — **613 file, 235,9 MB** (247.343.773 byte), giữ nguyên đường dẫn tương đối so với gói nguồn (xem Phụ lục A) |
| Giấy phép nguồn | `LICENSE` ở gốc zip là **GPL-3.0**; đã chép nguyên văn (đã kiểm chứng byte-identical) thành `zalith-engine/LICENSE-ZALITH` |

Cấu trúc module nguồn (từ `settings.gradle.kts` của Zalith, đã đọc trực tiếp):
`:ZalithLauncher` (app), `:LWJGL` + `:LWJGL:patches` (`LWJGL/patches`) + `:LWJGL:lwjgl-3.3.3` (`LWJGL/3.3.3`) +
`:LWJGL:lwjgl-3.4.1` (`LWJGL/3.4.1`), `:LayerController`, `:ColorPicker`, `:CardGrid`, `:Terracotta`,
`:InputMap`, `:Guide`, `:PetLib`. Dung lượng từng module khi giải nén: ZalithLauncher 516,7 MB (1555 file),
Terracotta 30,1 MB, LWJGL 23,3 MB, PetLib 1,0 MB, LayerController 0,3 MB, còn lại ≤0,1 MB mỗi module.

---

## 1. Ellen hiện tại thiếu gì để chạy được Minecraft Java trên Android

Ellen (đã đọc trực tiếp bản hiện tại) mới có: giao diện Compose, tải `client.jar` + lưu `<version>.json`
(`MojangClient.resolveClientJar` trong `data/NetworkClients.kt`, thư mục `filesDir/versions/<id>/<id>.jar`),
tải modpack/mod từ Modrinth, hồ sơ + cài đặt lưu thật, nhân Rust `ejcore` kiểm SHA-1
(`data/NativeCore.kt`). Nút **CHƠI NGAY** ở `ui/screens/HomeScreen.kt` chỉ mở dialog giai đoạn 2;
`data/engine/GameEngine.kt` chỉ là interface + bản giả `AmethystGameEngine` trả `EngineNotReady`
(chưa nơi nào gọi `gameEngine.launch(...)` — đã kiểm chứng bằng tìm kiếm toàn repo).
`AppController` đã giữ sẵn `val gameEngine` (dòng 56–57) để nối vào mà không đổi UI.

Thiếu toàn bộ tầng "chuẩn bị instance → nạp JRE → dựng classpath/args → mở cửa sổ GL → bơm input → chạy main class":

| # | Nhóm thiếu | Hiện trạng Ellen | Zalith có gì (đường dẫn trong zip) |
|---|---|---|---|
| 1 | Lớp khởi chạy phiên bản: đọc version JSON, tải libraries/assets, dựng classpath + JVM/game args | Chỉ tải client.jar + version json; chưa tải libraries, chưa tải assets, chưa có rules-filter, chưa dựng args | `game/launch/*` (Launcher, GameLauncher, LaunchArgs, GameLaunchFlow…), `game/version/**`, `game/versioninfo/models/GameManifest.java`, `game/version/download/*`, `game/download/game/*` + `game/download/engine/*` |
| 2 | Quản lý JRE runtime (nhiều đời Java cho Android) + JNA natives | Không có JRE nào; `suggestedJavaRuntime()` (`data/Models.kt`) mới chỉ map chuỗi "Java 8/17/21" | `assets/runtimes/jre-{8,17,21,25}/` (universal + bin-<arch>.tar.xz), `assets/runtimes/jna/*/natives/`, `game/multirt/*`, `components/jre/*` |
| 3 | LWJGL Android natives + patches (GLFW stub, CallbackBridge, merged jars) | Không có; không thể dùng LWJGL desktop natives trên Android | `LWJGL/3.3.3`, `LWJGL/3.4.1`, `LWJGL/patches`, đầu ra đóng gói sẵn ở `assets/app_runtime/lwjgl/{3.3.3,3.4.1}/` |
| 4 | Thư viện native renderer (gl4es, ANGLE, OSMesa/Mesa, VirGL, shaderconv, Vulkan freedreno…) | Không có `.so` renderer nào (`app/src` không có `jniLibs/` hay `assets/`) | `ZalithLauncher/src/main/jniLibs/<abi>/*.so` + các AAR trong `ZalithLauncher/libs/*.aar` |
| 5 | Cầu nối native khởi chạy JVM + EGL + input (C/C++) | Không có; `NativeCore` (Rust) chỉ làm SHA-1 | `ZalithLauncher/src/main/jni/**` (egl_bridge, jre_launcher, input_bridge_v3, ctxbridges…) — **build ra `.so` bằng NDK, không có sẵn trong zip** (xem mục 4.1) |
| 6 | Cầu nối input: ánh xạ phím Android↔GLFW, gửi chuột/phím/gamepad xuống game, IME chat | Ellen có dữ liệu cấu hình cảm ứng/bàn phím/tay cầm trong `AppSettings` + `TouchPreview` xem thử, chưa phát sự kiện vào game | `InputMap/` (bảng mã phím), `game/input/*`, `game/keycodes/*`, `org/lwjgl/glfw/CallbackBridge.java` (phía app) + `input_bridge_v3.c` (native), `game/sdl/*` + `org/libsdl/**` cho đường LWJGL 3.4.1/SDL |
| 7 | GameActivity / GL surface toàn màn hình | Chỉ có `MainActivity` Compose duy nhất (`app/src/main/AndroidManifest.xml`) | `ui/activities/VMActivity.kt` (TextureView + SurfaceTextureListener, **không chép** — phải viết lại bản Ellen, xem mục 4.6) gọi `ZLBridge.setupBridgeWindow(surface)` rồi `launcher.launch(screenSize)` |
| 8 | Thành phần phụ trợ lúc chạy: CacioCavallo (AWT giả lập), authlib-injector, MioLaunchWrapper/LibPatcher, forge_installer, log4j mặc định | Không có | `assets/components/{caciocavallo,caciocavallo17,auth_libs,launcher}/` + `assets/components/log4j-1.7.xml`, `log4j-1.12.xml`, `assets/game/options.txt` |
| 9 | Tiến trình game riêng + giữ tiến trình + các quyền Android của game | Không có | Manifest của Zalith: VMActivity `android:process=":game"`, `GameService` foreground `specialUse`, quyền `FOREGROUND_SERVICE*`, `allowNativeHeapPointerTagging="false"`… (mục 4.2) |

---

## 2. (a) Bảng đối chiếu: Ellen thiếu → đã chép file nào, từ đường dẫn nguồn nào

Mọi đường dẫn cột "Nguồn (zip)" tính từ gốc `ZalithLauncher2-main/`; cột "Đích" tính từ gốc repo Ellen
(tất cả nằm trong `zalith-engine/`, giữ nguyên cấu trúc tương đối). Chỉ chép `arm64-v8a` cho `jniLibs`
và lọc `arm64` cho các bin-pack JRE/JNA (lý do ở từng dòng).

### 2.1 Lớp khởi chạy phiên bản

| Ellen thiếu | Đã chép (đích) | Nguồn (zip) | Ghi chú |
|---|---|---|---|
| Toàn bộ luồng launch (env → dlopen JRE/engine → `VMLauncher.launchJVM`) | `zalith-engine/ZalithLauncher/src/main/java/com/movtery/zalithlauncher/game/launch/**` (15 file gồm `handler/`) | `ZalithLauncher/src/main/java/com/movtery/zalithlauncher/game/launch/**` | Chép nguyên văn. `GameLaunchFlow.kt`/`handler/GameHandler.kt` còn tham chiếu UI đã loại trừ — xem Rủi ro R5 |
| Quản lý nhiều JRE (chọn/giải nén/kiểm tương thích) | `…/game/multirt/**` (`Runtime.kt`, `RuntimesManager.kt` — 2 file) | `…/game/multirt/**` | Cùng cây với hàng trên; hằng số ở mục 4.4 |
| Điểm gọi JNI vào JVM nhúng | `zalith-engine/ZalithLauncher/src/main/java/com/oracle/dalvik/VMLauncher.java` | `ZalithLauncher/src/main/java/com/oracle/dalvik/VMLauncher.java` | Một `native int launchJVM(String[] args)`, cài đặt thật ở `jni/jre_launcher.c` |
| Cầu nối Java↔native (dlopen, cửa sổ GL, input, clipboard, exit hook) | `zalith-engine/ZalithLauncher/src/main/java/com/movtery/zalithlauncher/bridge/**` (6 file: ZLBridge, NativeLibraryLoader, LoggerBridge, ZLNativeInvoker, ZLBridgeStates, FliteTts) | `…/bridge/**` | `ZLBridge` static-load 3 lib: `exithook`, `pojavexec`, `pojavexec_awt` |
| Mô hình phiên bản, parse manifest, quy tắc libraries, tải libraries/assets | `…/game/version/**` (82 file), `…/game/versioninfo/**` (8 file gồm `models/GameManifest.java`), `…/game/download/game/**` (20), `…/game/download/engine/**` (7), `…/game/addons/**` (36, enum ModLoader…) | các thư mục cùng tên trong `ZalithLauncher/src/main/java/…` | Chép nguyên văn. Chưa đọc kỹ thân các downloader — Rủi ro R7. Lưu ý trùng tên khái niệm với `DownloadEngine` sẵn có của Ellen (`data/NetworkClients.kt`, package khác — chọn một khi nối dây) |
| Giải nén/kiểm tra thành phần (JRE, LWJGL, cacio…) kèm SHA-1 | `…/components/**` (11 file gồm `components/jre/*`: Jre, UnpackJreTask, UnpackJnaTask, JnaNatives, JnaNativeDownloader) | `…/components/**` | Phụ thuộc `manifest.json` do bước build sinh ra — Rủi ro R1 |
| Hằng số đường dẫn trong máy | `…/path/**` (PathManager, LibPath, UrlManager), `…/game/path/**` (4 file) | `…/path/**`, `…/game/path/**` | Giá trị cụ thể ở mục 4.4 |

### 2.2 JRE runtime + JNA

| Ellen thiếu | Đã chép | Nguồn | Ghi chú |
|---|---|---|---|
| JRE 8/17/21 cho Android (aarch64) | `zalith-engine/ZalithLauncher/src/main/assets/runtimes/jre-8/{universal.tar.xz,bin-arm64.tar.xz,version}` (13,3 MB), `jre-17/…` (20,7 MB), `jre-21/…` (22,8 MB) | `ZalithLauncher/src/main/assets/runtimes/jre-{8,17,21}/` | Chỉ lấy `universal` + `bin-arm64` + `version` (đúng bộ mà `UnpackJreTask` mở: `assets/<jrePath>/version`, `universal.tar.xz`, `bin-<arch>.tar.xz` với arch arm64). JRE-25 **hoãn** (mục 5.2) |
| JNA natives theo phiên bản thư viện của game | `…/assets/runtimes/jna/{5.13.0,5.14.0,5.15.0,5.16.0,5.17.0,5.18.0,5.19.1}/natives/arm64-v8a/libjnidispatch.so` (7 file, ~1,1 MB) | `…/assets/runtimes/jna/*/natives/arm64-v8a/` | Bản `arm64-v8a` trong APK `jniLibs` cũng đã chép (dòng dưới) — hai nơi phục vụ hai đường nạp khác nhau |
| Logic chọn/giải nén JRE | `…/game/multirt/**`, `…/components/jre/**` (đã liệt kê ở 2.1) | — | Hằng số ở mục 4.4 |

Nội dung các file `version`: jre-8 = `1.8.0_482`, jre-17 = `17.0.21.1`, jre-21 = `21.0.13.1`, jre-25 = `25.0.5.1` (đã đọc trực tiếp).

### 2.3 LWJGL natives + patches

| Ellen thiếu | Đã chép | Nguồn | Ghi chú |
|---|---|---|---|
| Jar LWJGL đã vá cho Android (đầu vào classpath lúc chạy) | `zalith-engine/ZalithLauncher/src/main/assets/app_runtime/lwjgl/3.3.3/**` (12 jar, gồm `lwjgl-3.3.3-merged-modules.jar`) và `3.4.1/**` (13 jar, gồm `lwjgl-3.4.1-merged-modules.jar`) — tổng 25 file, 21,7 MB | `ZalithLauncher/src/main/assets/app_runtime/lwjgl/{3.3.3,3.4.1}/` | Đây là đầu ra đã build sẵn; `Components.kt` khai báo `assetsDir = "app_runtime/lwjgl/3.3.3"` / `"…/3.4.1"` |
| Native `.so` của LWJGL từng bản | Nằm **bên trong** hai AAR đã chép ở 2.4: `assets/app_runtime/lwjgl/<ver>/natives/<abi>/liblwjgl.so, liblwjgl_opengl.so, libfreetype.so, liblwjgl_stb.so, liblwjgl_vma.so, liblwjgl_nanovg.so, libshaderc.so` | `ZalithLauncher/libs/lwjgl-3.3.3-natives-release.aar`, `lwjgl-3.4.1-natives-release.aar` (đã mở liệt kê bằng `unzip -l`) | Khi build APK, assets của AAR hợp nhất vào assets của app rồi mới giải nén ra `components/lwjgl/<ver>/` — cơ chế ở mục 4.1/Rủi ro R11 |
| Mã nguồn vá GLFW/CallbackBridge + script build merged-jar | `zalith-engine/LWJGL/build.gradle.kts`, `LWJGL/patches/**` (3 file: `CursorRegistry.java`, `SdlCursorRegistry.java`, build file), `LWJGL/3.3.3/{build.gradle.kts,src/**}` (36 file), `LWJGL/3.4.1/{build.gradle.kts,src/**}` (21), `LWJGL/compileOnly/asm-debug-all.jar` | `LWJGL/**` (trừ `*/libs/*.jar` — xem mục 5.1) | Cần khi muốn tự build lại merged-jar hoặc vá tiếp; MVP dùng jar đóng gói sẵn ở trên là đủ |
| CallbackBridge phía app (563 dòng: giữ chuột, clipboard, gamepad buffer, listener xuất hình…) | `zalith-engine/ZalithLauncher/src/main/java/org/lwjgl/glfw/{CallbackBridge.java,GraphicOutputListener.java}` | `ZalithLauncher/src/main/java/org/lwjgl/glfw/` | **Lưu ý:** tồn tại tới 3 bản CallbackBridge (bản app 563 dòng; bản trong `LWJGL/3.3.3/src` 52 dòng; bản `3.4.1/src` 67 dòng) — Rủi ro R3 |

### 2.4 Native renderer trong jniLibs (chỉ arm64-v8a) + thư viện AAR

Đã chép toàn bộ `ZalithLauncher/src/main/jniLibs/arm64-v8a/` (12 file, 77,9 MB) sang cùng đường dẫn trong
`zalith-engine/`:

| File `.so` (arm64-v8a) | Dung lượng | Backend/vai trò (theo mã renderer đã đọc) |
|---|---|---|
| `libgl4es_114.so` | 2,53 MB | GL4ES (Holy) — `GL4ESRenderer.getRendererLibrary()` |
| `libEGL_angle.so` + `libGLESv2_angle.so` | 0,28 + 5,45 MB | ANGLE — tùy chọn driver của MobileGlues (`enableANGLE`) |
| `libOSMesa_2121.so` | 18,05 MB | VirGL — `VirGLRenderer` |
| `libOSMesa_8.so` | 14,52 MB | Freedreno (Gallium) — `FreedrenoRenderer` |
| `libOSMesa_2300d.so` | 15,03 MB | Panfrost (Gallium) — `PanfrostRenderer` |
| `libvirgl_test_server.so` | 3,97 MB | Máy chủ VirGL test (đi cùng VirGLRenderer) |
| `libvulkan_freedreno.so` | 9,91 MB | Driver Vulkan Turnip cho Adreno (đường `CUSTOM_VKDRIVER_POSSIBLE` ở bản arm64) |
| `libshaderconv.so` | 7,65 MB | Chuyển đổi shader (đường Zink/MobileGlues phía native `egl_bridge`) |
| `libVkLayer_khronos_timeline_semaphore.so` | 0,20 MB | Vulkan layer phục vụ đường Zink |
| `libjnidispatch.so` | 0,16 MB | JNA phía APK (đường `jna.boot.library.path` dự phòng) |
| `libunpack200.so` | 0,17 MB | Giải nén pack200 khi cài JRE (`RuntimesManager.unpack200`) |

Đã chép kèm 7 AAR renderer/natives trong `ZalithLauncher/libs/` (9 file trong thư mục đích gồm cả OpenNBT,
tổng 71,7 MB) — đây là các file **atomic** theo cơ chế Gradle `fileTree(libs/*.aar)` của Zalith; bên trong mỗi
AAR chứa cả 4 ABI, việc lọc ABI diễn ra lúc đóng APK chứ không nằm trong repo (Rủi ro R11):

| AAR đã chép | Dung lượng AAR | Chứa (arm64-v8a, đã liệt kê bằng `unzip -l`) |
|---|---|---|
| `lwjgl-3.3.3-natives-release.aar` | 15,5 MB | `assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/*.so` |
| `lwjgl-3.4.1-natives-release.aar` | 16,3 MB | `assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/*.so` (bổ sung `liblwjgl_spng.so`) |
| `openal-soft-release.aar` | 3,5 MB | `jni/arm64-v8a/libopenal.so` — `Launcher.kt` dlopen `DIR_NATIVE_LIB/libopenal.so` và đặt `-Dorg.lwjgl.openal.libname` |
| `NG-GL4ES-release.aar` | 8,8 MB | `jni/arm64-v8a/libng_gl4es.so` — `NGGL4ESRenderer` (**mặc định dự phòng** `renderers[0]`) |
| `MobileGlues-release.aar` | 8,1 MB | `jni/arm64-v8a/libmobileglues.so` — `MobileGluesRenderer` (`LIBGL_EGL=libmobileglues.so`) |
| `kopper-zink-release.aar` | 15,3 MB | `libglxshim.so`, `libEGL_mesa.so`, `libzink_dri.so`, `libglapi.so`, `libcutils.so` — `KopperZinkRenderer` |
| `SDL-release.aar` | 4,0 MB | `libSDL2.so`, `libSDL3.so` — đường LWJGL 3.4.1/SDL |

Hoãn (không chép, chi tiết ở mục 5.2): `spirv-cross-natives.aar` (30,4 MB),
`SimpleFPEWrapper-release.aar` (8,2 MB). Đã chép bổ sung `opennbt-1.6.jar` + `opennbt-1.6-sources.jar`
(0,11 MB) vì mã đã chép (`utils/` NBT, bộ đọc metadata mod) import thật `com.github.steveice10.opennbt…`.

### 2.5 Cầu nối input

| Ellen thiếu | Đã chép | Nguồn | Ghi chú |
|---|---|---|---|
| Bảng ánh xạ phím Android ↔ LWJGL2/GLFW/AWT + mapper Minecraft keybinding | `zalith-engine/InputMap/**` toàn module (11 file: build file, AndroidManifest, `keycodes/*`, `AWTInputEvent.java`, keep rules) | `InputMap/` | Module thuần bảng mã, **không có UI**. Lý do chép: `VMActivity` (mẫu GameActivity), `game/input/LWJGLCharSender.kt`, `game/keycodes/_MinecraftKeyBindingMapper.kt`, `handler/GameHandler.kt` đều dùng `com.movtery.inputmap.keycodes.*` — đã kiểm chứng bằng tìm kiếm import |
| Bộ gửi ký tự/sự kiện phía Kotlin | `…/game/input/**` (6 file: AWTCharSender, LWJGLCharSender, EfficientAndroidLWJGLKeycode, AWTInputEvent, CriticalNativeTest…), `…/game/keycodes/**` (1), `…/game/sdl/**` (4: SdlBridge, SdlTextSender, DirectGamepad…) | `game/input/`, `game/keycodes/`, `game/sdl/` | Đường SDL chỉ dùng cho game LWJGL 3.4.1 — Rủi ro R2 |
| Lớp Java SDL của app (SDLActivity/SDLSurface/SDLInputConnection…) | `…/java/org/libsdl/app/**` (13 file) | `ZalithLauncher/src/main/java/org/libsdl/app/` | Cần cho đường SDL ở trên; không cần cho MVP GLFW |
| Lớp chuyển phím của LWJGL fork (phía game JVM) | Đã có trong merged-jar ở mục 2.3 + mã nguồn ở `LWJGL/3.3.3/src/**`, `LWJGL/3.4.1/src/**` (`org/lwjgl/glfw/GLFW.java`, `CallbackBridge.java`…) | `LWJGL/**` | Natives tương ứng nằm trong AAR natives (mục 2.3) |

**Không chép `LayerController`** (58 file, 0,3 MB): sau khi tìm kiếm, `layer_controller` chỉ được dùng bởi
UI biên tập điều khiển cảm ứng (`ui/screens/main/control_editor/**`, editor activity) và `setting/GameUiSettings.kt`;
**không file nào trong `game/launch`, `game/renderer`, `bridge` import nó**. Ngoại lệ duy nhất là
`game/control/ControlData.kt` import `ObservableControlLayout` — vì vậy cả `game/control/**` cũng không chép
(handler sẽ thành tham chiếu treo, ghi ở Rủi ro R5). Ellen đã có cấu hình cảm ứng riêng trong `AppSettings`;
overlay điều khiển lúc chơi là việc viết mới ở GameActivity (mục 4.6), không cần thư viện editor của Zalith cho MVP.

### 2.6 GameActivity / GL surface

| Ellen thiếu | Đã chép | Nguồn | Ghi chú |
|---|---|---|---|
| Activity chứa GL surface: tạo `TextureView`, gắn `Surface` qua `ZLBridge.setupBridgeWindow()`, vòng đời surface, khởi động lại tiến trình khi thoát game | **Không chép file nào** — chỉ chép các lớp dưới nó: `bridge/ZLBridge.setupBridgeWindow/releaseBridgeWindow/moveWindow` (trong `bridge/**`), `game/launch/handler/**` (AbstractHandler/GameHandler/JVMHandler/HandlerType), `game/launch/GameService.kt` | Mẫu gốc: `ui/activities/VMActivity.kt` (1348 dòng, nằm trong phần **không chép**) | VMActivity dính chặt theme/settings/NoteWeaver/Terracotta menu của Zalith (58 import) nên không chép nguyên văn; Ellen viết `GameActivity` mới theo đúng mẫu đã đọc (checklist chi tiết ở mục 4.6). Đây là khoảng việc nối dây lớn nhất còn lại |

### 2.7 Native `.so` khác (build từ mã C, không có sẵn trong zip)

| Ellen thiếu | Đã chép | Nguồn | Ghi chú |
|---|---|---|---|
| Toàn bộ nhân native: `libpojavexec.so` (JVM launcher + EGL bridge + input bridge), `libexithook.so`, `libdriver_helper.so`, `libpojavexec_awt.so`, `libawt_xawt.so`, `libjsound.so`, `liblinkerhook.so`, `libflite*.so`, `libvulkan_check.so` | `zalith-engine/ZalithLauncher/src/main/jni/**` (85 file C/C++/header, 1,3 MB gồm `Android.mk`, `Application.mk`) | `ZalithLauncher/src/main/jni/**` | Zip **không chứa** các `.so` này trong `jniLibs` (đã liệt kê toàn bộ `jniLibs/arm64-v8a` ở mục 2.4 — không có `libpojavexec.so`); phải build bằng NDK theo `Android.mk` (mục 4.1). Chi tiết module native trong Android.mk đã đọc: `pojavexec`, `vulkan_check`, `exithook` (phụ thuộc `bytehook` prefab + `pojavexec`), `driver_helper`, `linkerhook`, `pojavexec_awt`, `awt_headless` (giả, bị xóa khỏi jniLibs lúc build), `awt_xawt`, `jsound`, `flite`/`fliteWrapper`/`flite_cmu_us_kal16` |

### 2.8 Thành phần phụ trợ trong assets

| Ellen thiếu | Đã chép | Nguồn | Ghi chú |
|---|---|---|---|
| CacioCavallo cho Java 8 và Java 17+ (trao đổi AWT) | `…/assets/components/caciocavallo/**` (3 jar), `caciocavallo17/**` (3 jar gồm `cacio-agent.jar`) | `ZalithLauncher/src/main/assets/components/caciocavallo*/` | `LibPath.CACIO_8/CACIO_17/CACIO_17_AGENT`; args dựng ở `Launcher.getCacioJavaArgs()` |
| authlib-injector + nide8auth (tài khoản ngoại vi) | `…/assets/components/auth_libs/{authlib-injector.jar,nide8auth.jar}` | `…/assets/components/auth_libs/` | Chỉ kích hoạt khi tài khoản local có skin/auth-server (trong `LaunchArgs.getJavaArgs()`) |
| MioLaunchWrapper (main class `mio.Wrapper`), MioLibPatcher, forge_installer, HMCLTransformerDiscoveryService | `…/assets/components/launcher/{MioLaunchWrapper.jar,MioLibPatcher.jar,forge_installer.jar,HMCLTransformerDiscoveryService-1.0.jar}` | `…/assets/components/launcher/` | `LaunchArgs` luôn chèn `mio.Wrapper` trước mainClass thật và `-javaagent:MioLibPatcher.jar` |
| Log4j mặc định | `…/assets/components/log4j-1.7.xml`, `log4j-1.12.xml` | `…/assets/components/` | Ghi ra `log4j2.xml` cạnh version nếu chưa có |
| Mẫu options.txt | `…/assets/game/options.txt` | `…/assets/game/options.txt` | Dùng bởi `MCOptions` phía launch |

### 2.9 Mã Kotlin/Java nền tảng đã chép kèm (để các mục trên tự tham chiếu được)

Chép nguyên văn (đường đích giữ nguyên tiền tố `zalith-engine/ZalithLauncher/src/main/java/`):
`com/movtery/zalithlauncher/bridge/**` (6), `components/**` (11), `context/**` (2), `coroutine/**` (9),
`database/**` (2 — Room; `game/account/Account.kt` là `@Entity`), `notification/**` (4 — `GameService` dùng),
`path/**` (3), `game/launch/**` (15), `game/multirt/**` (2), `game/input/**` (6), `game/keycodes/**` (1),
`game/sdl/**` (4), `game/renderer/**` (19), `game/version/**` (82), `game/versioninfo/**` (8),
`game/download/game/**` (20), `game/download/engine/**` (7), `game/account/**` (35),
`game/plugin/**` (17), `game/path/**` (4), `game/addons/**` (36), `game/support/**` (4), `utils/**` (48),
cộng `com/oracle/**` (1), `org/lwjgl/**` (2), `org/libsdl/**` (13), `org/jackhuang/**` (12 — dùng bởi
`LaunchArgs`/`UniqueLibraries`/`VersionComparator`). Tổng cộng 373 file mã trong `zalith-engine/ZalithLauncher/src/main/java/`.

Chép kèm 2 file tham chiếu build (không phải để include nguyên trạng, xem mục 4.1):
`zalith-engine/ZalithLauncher/build.gradle.kts`, `zalith-engine/ZalithLauncher/proguard-rules.pro`.

---

## 3. (b) Giấy phép và cách tuân thủ khi phân phối Ellen

### 3.1 Hệ quả chính — đọc trước khi nối dây

Mã nguồn Zalith Launcher 2 cấp phép **GPL-3.0** (file `LICENSE` trong zip; từng file nguồn đã chép giữ nguyên
header bản quyền GPL ở đầu file). Đây là copyleft mạnh: **nếu Ellen phân phối APK có chứa mã/đoạn mã phái sinh
từ Zalith (toàn bộ `zalith-engine/` ở trên), toàn bộ bản phân phối đó phải cấp phép GPL-3.0** — bao gồm cả phần
giao diện Kotlin/Compose hiện có của Ellen khi đóng chung một APK — kèm mã nguồn tương ứng của đúng bản phát hành
và toàn văn giấy phép. Không thể vừa dùng lõi GPL này vừa giữ Ellen là mã đóng/ẩn nguồn khi phát hành.

Việc chép file ở đợt này (chưa nối vào build, chưa phát hành) chưa tạo nghĩa vụ phân phối; nghĩa vụ phát sinh
khi phân phối bản build có engine. Cần chốt quyết định này với người chịu trách nhiệm dự án **trước** khi nối dây
ở mục 4 — giống khuyến nghị ở `docs/ENGINE_RESEARCH.md` mục 2.3/6 (đường dùng mã GPL thì chấp nhận mở toàn bộ
theo GPL-3.0 từ đầu).

### 3.2 Điều khoản bổ sung §7 của Zalith (đã đọc trực tiếp trong README của zip, mục License)

Ngoài GPL-3.0 gốc, Zalith áp thêm (trích nội dung):

1. **Đổi tên để phân biệt (§7c):** bản sửa phân phối phải đổi tên/phiên bản một cách hợp lý để phân biệt với bản gốc;
   **tên không được chứa "ZalithLauncher" hay viết tắt "ZL"**, cũng không dùng tên tương tự gây nhầm lẫn với chính thức;
   đồng thời **phải ghi rõ ở trang khởi động hoặc màn hình chính rằng đây là "bản sửa không chính thức"**
   ("非官方修改版" — unofficial modified version). Ellen Joe Launcher thỏa tên (không chứa Zalith/ZL) nhưng
   **chưa có dòng ghi "bản sửa không chính thức"** — cần bổ sung khi phát hành bản có engine.
2. **Không xóa thông báo bản quyền (§7b):** giữ nguyên các thông báo bản quyền hiển thị của chương trình
   (header trong mã nguồn đã giữ khi chép nguyên văn; không gỡ dòng copyright khi sửa).
3. **Tài liệu pháp lý riêng:**《用户协议》/《隐私政策》(thỏa thuận người dùng/chính sách bảo mật) là văn kiện
   sở hữu riêng, **không thuộc GPL-3.0**, chỉ đi kèm bản build chính thức; bản sửa không được đóng gói/sao chép/
   bắt chước các file này. (Trong zip, cơ chế fetch legal-docs nằm ở `ZalithLauncher/build.gradle.kts` +
   `legal-docs.sha256` — phần này **không chép**; Ellen dùng văn kiện của chính mình.)

### 3.3 Giấy phép thành phần đi kèm (theo bảng trong README của zip + kiểm chứng file)

| Thành phần | Giấy phép (theo README nguồn) | Ghi chú cho Ellen |
|---|---|---|
| Zalith Launcher 2 (mã nguồn, native C) | GPL-3.0 (+ điều khoản §7 ở 3.2) | Toàn văn ở `zalith-engine/LICENSE-ZALITH` |
| LWJGL (+ fork Android/patches) | BSD-3-Clause | Giữ thông báo trong APK |
| Mesa (.so OSMesa/Zink/Kopper) | MIT | |
| ANGLE (`libEGL_angle/libGLESv2_angle`) | BSD-3-Clause | |
| gl4es (`libgl4es_114.so`, gl4es_extra_extra) + NG-GL4ES | MIT (cả hai) | |
| MobileGlues | LGPL-2.1 | Phải cho phép thay thế thư viện (relink) — trên Android nghĩa là để `.so` tách bạch + công bố nguồn phần LGPL |
| SimpleFPEWrapper *(hoãn chép)* | LGPL-3.0 | Khi chép phải kèm nguồn của nó |
| OpenAL-Soft (trong `openal-soft-release.aar`) | **Chưa xác minh** trong đợt này (không nằm trong bảng đã đọc; tài liệu cũ của Ellen ghi LGPL-2.1, một số fork ghi GPL-2.0) | Phải kiểm tra LICENSE đi kèm đúng bản AAR trước khi phát hành |
| SDL3 / sdl2-compat | Zlib License | |
| OpenJDK (JRE tarball) + mã `jsound` vendor trong `jni/` | GPL-2.0 + Classpath Exception (ghi chú trong `Android.mk`) | Không lan truyền sang mã Ellen phần Classpath Exception |
| ByteHook (prefab khi build native), Apache Commons/Gson/Ktor/OkHttp, Process Phoenix, OpenNBT, XZ for Java (0BSD), MMKV (BSD-3, nếu dùng) | MIT / Apache-2.0 / 0BSD như bảng README | Thêm vào danh mục giấy phép trong app |

Giấy phép mã nguồn **không** cấp quyền phân phối `client.jar`, assets hay mod của Mojang/Microsoft/Modrinth —
các file đó vẫn do người dùng tự tải như hiện nay (`docs/ENGINE_RESEARCH.md` mục 2.4).

### 3.4 Checklist tuân thủ tối thiểu khi phát hành bản có `zalith-engine/`

- [ ] Toàn bộ repo Ellen công khai theo GPL-3.0 tại tag trùng `versionName` của APK phát hành (kèm `zalith-engine/` đúng trạng thái đã build); tên/phiên bản phân biệt bản sửa, có dòng "bản sửa không chính thức" ở màn hình chính/khởi động; không dùng tên "Zalith/ZL".
- [ ] Giữ `zalith-engine/LICENSE-ZALITH` nguyên văn + header bản quyền trong từng file; danh mục giấy phép thành phần (bảng 3.3) đưa vào APK (`assets/licenses/`) và màn hình Cài đặt → Giấy phép.
- [ ] Công bố "nguồn tương ứng" đủ để build lại: Gradle wrapper, cấu hình NDK (`Android.mk`), danh sách phiên bản JRE/LWJGL/AAR đã dùng; với phần LGPL (MobileGlues, proxy-client nếu dùng) giữ cơ chế thay thế thư viện.
- [ ] Không đóng gói văn kiện thỏa thuận/chính sách của Zalith; Ellen dùng văn kiện riêng.
- [ ] Kiểm tra lại LICENSE của từng file `.so`/AAR (đặc biệt OpenAL-Soft, ANGLE đóng gói lại) theo đúng bản binary thực phát hành.
- [ ] **Tuyệt đối không** đưa khóa ký riêng của Zalith vào repo/phát hành (hai file `.jks` trong zip đã **không** chép — xem mục 5.1).

> Đây là phân tích kỹ thuật để lập kế hoạch, không phải tư vấn pháp lý; trước khi phát hành công khai nên nhờ
> người có chuyên môn pháp lý xem lại.

---

## 4. (c) Các bước nối dây chính còn lại để app chơi được

Thứ tự dưới đây sắp xếp theo mức độ chặn đường (làm từ trên xuống). Mã hiện có của Ellen không bị sửa ở đợt này;
mọi thay đổi đều do lượt nối dây thực hiện sau.

### 4.1 Bước 1 — Đưa `zalith-engine/` vào build (Gradle + NDK)

**Khuyến nghị — Phương án A (MVP, ít phẫu thuật nhất): gộp nguồn vào chính module `:app` hiện có.**
Không include `:ZalithLauncher` của Zalith như một module độc lập (nó đòi Hilt/KSP/Room/MMKV/BuildKeys/legal-docs
đầy đủ — xem `zalith-engine/ZalithLauncher/build.gradle.kts` đã chép kèm làm tham chiếu). Thay vào đó:

1. Trong `ellen-joe-launcher/settings.gradle.kts` chỉ thêm đúng 2 include có remap `projectDir` (giữ nguyên cơ chế
   Zalith dùng cho các submodule con):
   ```kotlin
   include(":InputMap")
   project(":InputMap").projectDir = file("zalith-engine/InputMap")
   // Chỉ cần :LWJGL:patches + hai module con khi muốn TỰ BUILD LẠI merged-jar (xem bước 3);
   // MVP dùng jar đóng gói sẵn trong assets thì có thể bỏ qua ba dòng này:
   include(":LWJGL:patches")
   project(":LWJGL:patches").projectDir = file("zalith-engine/LWJGL/patches")
   include(":LWJGL:lwjgl-3.3.3")
   project(":LWJGL:lwjgl-3.3.3").projectDir = file("zalith-engine/LWJGL/3.3.3")
   include(":LWJGL:lwjgl-3.4.1")
   project(":LWJGL:lwjgl-3.4.1").projectDir = file("zalith-engine/LWJGL/3.4.1")
   ```
   Đồng thời thêm `maven("https://jitpack.io")` vào `dependencyResolutionManagement` nếu chọn giữ plugin BuildKeys;
   **khuyến nghị bỏ qua plugin BuildKeys** và tự định nghĩa một `object BuildKeys` hằng số tương đương
   (`LAUNCHER_NAME`, `LAUNCHER_IDENTIFIER`, `LAUNCHER_SHORT_NAME`, `URL_HOME`, `OAUTH_CLIENT_ID`, `CURSEFORGE_API`,
   `BUILD_ARCH`) để khỏi kéo jitpack/buildscript — các hằng số này được mã đã chép tham chiếu ở 13 file (đã kiểm đếm).
2. Trong `app/build.gradle.kts` (lượt nối dây mới sửa file này):
   - `android.defaultConfig.ndk { abiFilters += "arm64-v8a" }` (và/hoặc `splits.abi` như Zalith) — bắt buộc để APK không phình và đúng giả định arm64-only của cây đã chép.
   - `packaging.jniLibs { useLegacyPackaging = true; pickFirsts += "**/libbytehook.so" }` — Zalith đặt như vậy vì `Launcher` dlopen theo `applicationInfo.nativeLibraryDir` và `PathManager.DIR_NATIVE_LIB`.
   - `externalNativeBuild.ndkBuild { path = file("zalith-engine/ZalithLauncher/src/main/jni/Android.mk") }`, `ndkVersion = "25.2.9519653"` (đúng số Zalith dùng), `buildFeatures.prefab = true` (cho `bytehook`).
   - Chép (hoặc trỏ `sourceSets`) các cây sau vào app: `zalith-engine/ZalithLauncher/src/main/java/com/movtery/**`,
     `com/oracle/**`, `org/lwjgl/**`, `org/libsdl/**`, `org/jackhuang/**` → `app/src/main/java/`;
     `zalith-engine/ZalithLauncher/src/main/jniLibs/arm64-v8a/` → `app/src/main/jniLibs/arm64-v8a/`;
     `zalith-engine/ZalithLauncher/src/main/assets/{app_runtime,runtimes,components}/` + `assets/game/options.txt` → `app/src/main/assets/…`;
     `zalith-engine/ZalithLauncher/libs/*.aar` giữ nguyên vị trí và khai báo
     `implementation(fileTree(mapOf("dir" to "zalith-engine/ZalithLauncher/libs", "include" to listOf("*.jar", "*.aar"))))`
     (đúng cơ chế Zalith: `fileTree(mapOf("dir" to "libs", …))`).
   - **Sinh `manifest.json` cho từng component** (Rủi ro R1): port hàm `writeAssetManifest`/`writeComponentAssetManifests`
     từ `zalith-engine/ZalithLauncher/build.gradle.kts` (tham chiếu) vào một task sau `mergeAssets`, hoặc tự giải nén
     thủ công và bỏ qua bước kiểm SHA-1 của `UnpackComponentsTask`.
   - Dependencies tối thiểu (đã kiểm chứng import thật trong 438 file mã đã chép; phiên bản lấy từ
     `gradle/libs.versions.toml` của Zalith): `project(":InputMap")`; 7 AAR ở trên; `com.bytedance:bytehook:1.0.10` (prefab);
     `commons-io:2.22.0`, `commons-compress:1.28.0`, `commons-codec:1.23.0`, `org.tukaani:xz:1.12`,
     `com.google.code.gson:2.15.0`, `kotlinx-serialization-json` + plugin `kotlin-parcelize` (11 file dùng `@Parcelize`),
     `org.jetbrains:annotations`, `org.jspecify:jspecify`, `androidx.room:room-runtime/ktx` (+ compiler KSP nếu giữ `database/**`),
     `io.ktor:ktor-client-core/okhttp/content-negotiation` + `com.squareup.okhttp3:okhttp:5.5.1` (auth/downloader),
     `com.google.android.material:material` (chỉ cho `MaterialAlertDialogBuilder` trong `JvmLauncher` — có thể thay dialog),
     `com.jakewharton:process-phoenix:3.0.0` (khởi động lại tiến trình), `top.fifthlight.touchcontroller:proxy-client-android:0.0.5`
     (chỉ cho `ControllerProxy` — bỏ được nếu cắt tính năng touch-proxy).
     Cần cân nhắc **shim thay vì thêm**: `com.tencent:mmkv:1.3.14` chỉ phục vụ hệ `setting/**` đã loại trừ —
     khuyến nghị viết shim `GameSettings`/`RendererSettings`… trên nền `AppSettings`/SharedPreferences sẵn có
     (danh sách thành viên phải có ở Phụ lục B) và không kéo MMKV.
3. LWJGL merged-jar: MVP dùng jar đóng gói sẵn trong `assets/app_runtime/` (đã chép). Chỉ khi muốn vá/build lại
   mới cần thêm `LWJGL/*/libs/*.jar` upstream (chưa chép, mục 5.1) rồi chạy task `:LWJGL:buildLwjgl`
   (nó ghi đầu ra thẳng vào `ZalithLauncher/src/main/assets/app_runtime/lwjgl/<ver>/`).

**Phương án B (đường dài, merge upstream dễ hơn):** tạo một Gradle module thư viện riêng đóng gói toàn bộ
`zalith-engine/ZalithLauncher` (kèm `build.gradle.kts` tham chiếu đã chép) và cho `:app` phụ thuộc vào nó,
giữ nguyên package `com.movtery.zalithlauncher.*`. Đổi lại phải giải quyết toàn bộ phần còn tham chiếu treo
ở Phụ lục C (R/BuildKeys/setting/UI helper…) trong module đó. Chỉ nên chọn khi xác định đi theo hướng GPL toàn dự án.

### 4.2 Bước 2 — AndroidManifest của Ellen

Thêm (đối chiếu trực tiếp `ZalithLauncher/src/main/AndroidManifest.xml` trong zip):

- Activity game (bản Ellen viết mới ở mục 4.6) khai báo kiểu VMActivity: `android:process=":game"`,
  `launchMode="standard"`, `screenOrientation="sensorLandscape"`,
  `configChanges="keyboardHidden|orientation|screenSize|smallestScreenSize|screenLayout|keyboard|navigation"`.
  Việc tách tiến trình `:game` là thiết kế gốc: JVM nhúng chạy trong tiến trình game, thoát game = kết thúc
  tiến trình đó (xem mục 4.6).
- `GameService` (`game/launch/GameService.kt` đã chép): foreground `specialUse`, `android:process=":game"`,
  kèm quyền `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` (và `POST_NOTIFICATIONS` nếu bật thông báo).
  Service này chỉ giữ tiến trình khỏi bị giết nền; có thể bỏ qua ở MVP nếu chấp nhận rủi ro bị hệ thống dọn — nhưng
  khi bỏ thì phải bỏ luôn lời gọi `startGameService()` trong mẫu `runGame()`.
- Thuộc tính application nên khớp Zalith ở các điểm ảnh hưởng engine: `allowNativeHeapPointerTagging="false"`,
  `uses-feature android:glEsVersion="0x00020000"`. Cân nhắc `usesCleartextTraffic`: Ellen hiện tại đặt `false`;
  Zalith đặt `true` một phần vì authlib-injector chạy server localhost trong lúc chơi — nếu giữ `false` phải
  dùng network-security-config chỉ mở localhost (quyết định khi nối dây, ghi vào cấu hình chứ không bật toàn cục bừa).
- Quyền lưu trữ rộng (`MANAGE_EXTERNAL_STORAGE`, legacy storage…) của Zalith **không** cần thiết với mô hình
  `filesDir` của Ellen — giữ mô hình thư mục riêng hiện có.

### 4.3 Bước 3 — Điểm gọi từ `GameEngine` của Ellen tới API khởi chạy của Zalith

Chuỗi gọi thật của Zalith (đã đọc mã): màn hình chơi gọi hàm tiện ích

```kotlin
// ui/activities/VMActivity.kt (phần KHÔNG chép — chỉ là mẫu để viết GameActivity cho Ellen)
fun runGame(context: Context, version: Version, account: Account) {
    startGameService(context)              // mở GameService (tiến trình :game)
    context.startActivity(Intent(context, VMActivity::class.java).apply {
        putExtra(INTENT_RUN_GAME, true)
        putExtra(INTENT_GAME_CONFIG, LaunchConfig(version, account)) // @Parcelize
    })
}
```

`VMActivity` dựng `GameLauncher(activity, config, onExit, openPath)` → `initRendererConfig()` →
`GameHandler(...)`; khi surface sẵn sàng: `handler.execute(surface, screenSize, scope)` trong đó
`GameHandler.execute` gọi `ZLBridge.setupBridgeWindow(surface)` + `MCOptions.setup(...)` rồi
`AbstractHandler.execute` chạy nền:

```kotlin
scope.launch(Dispatchers.Default) { val code = launcher.launch(screenSize); onExit(code) }
```

`GameLauncher.launch(screenSize: IntSize): Int` (điểm vào lõi, chặn đến khi game thoát và trả exit code) làm:
đọc `<version>.json` → `GameManifest` (có kế thừa `inheritsFrom`) → dò JNA (`findJnaLibraryVersion`…) →
`CallbackBridge.nativeSetUseInputStackQueue(gameManifest.arguments != null)` → chọn JRE (`getRuntime()`) →
`initLwjglComponent(activity, detectLwjglVersion(gameManifest))` (kiểm SHA-1/giải nén LWJGL) →
`LaunchArgs(...).getAllArgs()` → `Launcher.launchJvm(...)` gồm: `ZLBridge.setLdLibraryPath(getRuntimeLibraryPath())`,
`Os.setenv` toàn bộ env map, `dlopenJavaRuntime()` (libjli/libjvm/libfreetype/libverify/libjava/libnet/libnio/
libawt/libawt_headless/libfontmanager + mọi `.so` trong runtime home), `dlopenEngine()` (libopenal + thư viện
renderer), cuối cùng `VMLauncher.launchJVM(args)` với `args[0] = "$runtimeHome/bin/java"`.
`LaunchArgs.getAllArgs()` dựng theo thứ tự: Java args (authlib/injector nếu cần, Cacio, `-javaagent:MioLibPatcher`,
log4j config, `-Dminecraft.client.jar`…) → JVM args của version (thay `${classpath}` bằng
`LWJGL jars : MioLaunchWrapper.jar : libraries (đã lọc rules, bỏ natives desktop) : client.jar`;
đổi `-Djava.library.path` trỏ về thư mục natives hợp lệ trên Android) → env plugin → `--add-exports` →
`"mio.Wrapper"` + mainClass thật → game args (thay `${auth_access_token}`, `${auth_player_name}`, `${auth_uuid}`
bỏ dấu gạch, `${assets_root}`, `${assets_index_name}`, `${game_directory}`, `${user_type}`…) → quick-play
(`--quickPlayMultiplayer <host:port>` hoặc `--server/--port`) → game args tùy chỉnh của hồ sơ.
`Launcher.getJavaArgs()` cộng các `-D` bắt buộc (`java.home`, `jna.boot.library.path`, `user.home`, `os.name=Linux`,
`org.lwjgl.librarypath=<thư mục natives LWJGL>`, `glfwstub.windowWidth/Height`, `ext.net.resolvPath`…)
và `progressFinalUserArgs()` ép `-Xms/-Xmx<RAM>M`, `-Dorg.lwjgl.openal.libname`, `-Dorg.lwjgl.freetype.libname`,
`-Dorg.lwjgl.spvc.libname=spirv-cross-c-shared`, `-Dorg.lwjgl.system.allocator=system` (chi tiết đã đọc ở
`Launcher.kt`/`LaunchArgs.kt` của cây đã chép).

**Ánh xạ `LaunchRequest` (Ellen) → tham số Zalith — và phần interface phải mở rộng:**

| Trường `LaunchRequest` hiện tại (`data/engine/GameEngine.kt`) | Đích Zalith | Việc phải làm ở lượt nối dây |
|---|---|---|
| `profileName`, `version`, `loader` | `Version` (mô hình `game/version/installed/Version.kt`) + `LaunchConfig(version, account)` | Viết adapter Ellen→`Version`: trỏ đúng `filesDir/versions/<id>/<id>.jar|json` hiện có vào `Version.getVersionPath()/getClientJar()` (phải đọc kỹ `Version.kt`/`VersionInfoParser` — Rủi ro R6). Loader (Fabric/Forge…) đi qua `VersionInfoParser.setInheriting()` + `GameManifest` kế thừa — chưa được kiểm chứng thân mã (R7) |
| `javaRuntime` (chuỗi "Java 8/17/21" của Ellen) | Tên runtime nội bộ `Internal-8` / `Internal-17` / `Internal-21` (mục 4.4) | Map chuỗi UI → tên runtime; **xóa khái niệm "Java 16"** còn sót trong chip UI `RamRenderSettings.kt` (dòng 68, 71) vì Android không có JRE 16 — bản 1.17 chạy bằng Java 17 (xem mục 4.5) |
| `ramGB` | `GameSettings.ramAllocation` (MB) → `-Xms/-Xmx` trong `progressFinalUserArgs` | Shim settings truyền `ramGB*1024` |
| `renderer` (chuỗi nhãn UI) | UUID renderer (mục 4.5) qua `Renderers.setCurrentRenderer(uuid)` + `GameLauncher.initRendererConfig()` | Bảng map nhãn Ellen → UUID ở mục 4.5 |
| `serverAddress` | Quick-play trong `LaunchArgs` (`version.quickPlaySingle` / `version.getServerIp()`) | Gán vào `Version` tương ứng khi dựng adapter |
| *(thiếu)* tài khoản (tên, UUID, token, userType), gameDir riêng, `Surface`, `screenSize`, loaderVersion, jvmArgs riêng | `Account` + `GameLaunchFlow` kiểm tra/tải trước khi `runGame()`; `handler.execute(surface, screenSize, scope)` | **Mở rộng `GameEngine`/`LaunchRequest`** (việc của lượt nối dây, đợt này không sửa): bổ sung account offline (tên từ `AppSettings.offlineName`, UUID offline chuẩn, token rỗng/`0`, `user_type` khi dựng args), thư mục instance theo hồ sơ, và đổi `launch()` đồng bộ hiện tại thành hợp đồng bất đồng bộ có `Surface` (Zalith `launch()` là `suspend` chặn tới lúc game thoát). MVP offline vanilla trước, Microsoft thật sau (chuỗi auth đã có trong `game/account/microsoft/**` đã chép nhưng Ellen chưa có luồng nhận callback — `docs/ENGINE_RESEARCH.md` mục 3.7) |
| *(thiếu)* chuẩn bị instance trước khi mở GameActivity | `GameLaunchFlow.launch(...)` (kiểm tra tài khoản, kiểm tra renderer/Vulkan, tải libraries/assets qua `MinecraftDownloader`/`GameLibDownloader`, vá lwjgl3ify nếu cần) rồi mới `runGame()` | Ellen hiện chỉ tải client.jar — phải nối resolver đầy đủ (libraries + assets + kiểm SHA-1 bằng `NativeCore` sẵn có) trước bước này; nếu không, game mở được menu nhưng thiếu texture/âm thanh. Đây là phần việc lớn thứ hai sau GameActivity |

Trước khi launch lần đầu, app phải khởi tạo nền theo mẫu `ZLApplication` (phần không chép): gọi
`PathManager.refreshPaths(context)` và đặt `GlobalContext.applicationContext` (`context/Contexts.kt` đã chép,
hàm `refreshContext`) — nếu không, mọi đường dẫn/`LibPath` phía trên đều chưa khởi tạo. Đồng thời giải nén sẵn:
JRE qua `UnpackJreTask`/`RuntimesManager.installRuntimeBinPack`, các component qua `UnpackComponentsTask`
(đòi `manifest.json` — R1).

### 4.4 Bước 4 — Hằng số và đường dẫn runtime JRE (đã đọc trực tiếp)

Định nghĩa runtime nội bộ (`components/jre/Jre.kt`):
`JRE_8("Internal-8", "runtimes/jre-8", 8)`, `JRE_17("Internal-17", "runtimes/jre-17", 17)`,
`JRE_21("Internal-21", "runtimes/jre-21", 21)`, `JRE_25("Internal-25", "runtimes/jre-25", 25)` (JRE-25 chưa chép assets — mục 5.2).
Chuỗi `version` đóng gói: 8→`1.8.0_482`, 17→`17.0.21.1`, 21→`21.0.13.1`, 25→`25.0.5.1`.

Đường dẫn trong máy (`path/PathManager.kt`, hàm `refreshPaths`): `DIR_GAME = filesDir/games`,
`DIR_MULTIRT = DIR_GAME/runtimes` (JRE đã giải nén nằm ở `filesDir/games/runtimes/<Internal-xx>/`),
`DIR_JNA = DIR_GAME/jna_dir`, `DIR_COMPONENTS = filesDir/components` (LWJGL giải nén ở
`components/lwjgl/<3.3.3|3.4.1>/`, natives ở `…/natives/<abi>/`), `DIR_NATIVE_LIB = applicationInfo.nativeLibraryDir`,
`DIR_RUNTIME_MOD = getDir("runtime_mod")`. `LibPath` trỏ tiếp: `JNA = DIR_JNA/jna`, `JNA_DOWNLOADS = DIR_JNA/downloads`,
`CACIO_8 = DIR_COMPONENTS/caciocavallo`, `CACIO_17 = DIR_COMPONENTS/caciocavallo17` (+agent),
`MIO_LIB_PATCHER/MIO_LAUNCH_WRAPPER/FORGE_INSTALLER/TRANSFORMER_DISCOVERY_SERVICE` trong `components/launcher/`,
`AUTHLIB_INJECTOR/NIDE_8_AUTH` trong `components/auth_libs/`.

Cài đặt JRE: `RuntimesManager.installRuntimeBinPack(universal.tar.xz, bin-arm64.tar.xz, name, version)`
giải nén 2 gói tar.xz chồng lên nhau vào `DIR_MULTIRT/<name>`, chạy `unpack200` (dùng `libunpack200.so`),
ghi file `version`; sau đó `postPrepare()` đổi tên `libfreetype.so.6→libfreetype.so` và chép
`libawt_xawt.so` (cả `libjsound.so` nếu có) từ `nativeLibraryDir` vào thư mục lib của runtime
(đường `/jre/lib/<arch>` riêng cho JDK8). Đọc trạng thái: `loadRuntime()` parse file `<runtime>/release`
(`JAVA_VERSION="…"`, `OS_ARCH="…"`) — runtime chỉ "tương thích" khi có version string và kiến trúc khớp thiết bị.
Chọn runtime lúc chạy (`GameLauncher.getRuntime()`): ưu tiên runtime riêng của hồ sơ (`Version.getJavaRuntime()`)
→ `GameSettings.javaRuntime`; nếu tên đó không tồn tại thì rớt về `Internal-8`; khi bật tự động chọn,
đích là `gameManifest.javaVersion.majorVersion` (mặc định 8; Babric→17) và lấy qua `getNearestJreName()`.
Lưu ý hệ quả: bản 1.17 khai `javaVersion=16` sẽ chọn runtime 17 gần nhất theo cơ chế này — khớp chủ trương bỏ JRE 16.

JNA: `GameLauncher` dò phiên bản JNA từ thư viện của game (`findJnaLibraryVersion`), bỏ hậu tố `-mojang`
(`resolveJnaNativeVersion`), tìm thư mục `<version>/libjnidispatch.so` trong `LibPath.JNA` trước,
`LibPath.JNA_DOWNLOADS/<abi>` sau; có thì chèn vào `LD_LIBRARY_PATH` và đặt
`-Djna.boot.library.path` ghi đè, không có thì giữ đường mặc định `DIR_NATIVE_LIB`.

LWJGL: `detectLwjglVersion()` đọc tọa độ `org.lwjgl:lwjgl:X.Y.Z` trong manifest → số nguyên (3.3.3→333,
3.4.1→341, 2.9.x→299); `lwjglVersionDir()`: `>=341` dùng component `3.4.1`, còn lại dùng `3.3.3`
(kể cả nhánh LWJGL2 ≤299, khi đó classpath còn thêm `lwjgl-lwjglx.jar` để tương thích ngược).

### 4.5 Bước 5 — Renderer: map nhãn Ellen → UUID Zalith

Ellen định danh renderer bằng chuỗi hiển thị trong `AppSettings.renderer` (mặc định `"OpenGL ES"`);
danh sách nhãn hiện tại xem `ui/screens/settings/RamRenderSettings.kt` (đã liệt kê trong
`docs/ENGINE_RESEARCH.md` mục 0/1.3). Zalith định danh bằng UUID + `getRendererLibrary()` + env (đã đọc toàn bộ
`game/renderer/renderers/*.kt`). Bảng map đề xuất (đổi nhãn "Vulkan Native"/"Phần mềm (CPU)" cho đúng bản chất như
ENGINE_RESEARCH đã khuyến nghị):

| Nhãn Ellen (hiện tại/đề xuất) | Renderer Zalith | UUID | Thư viện nạp | Env chính | Ghi chú |
|---|---|---|---|---|---|
| OpenGL ES (mặc định an toàn cho MVP) | GL4ES (`opengles2`) | `8b52d82d-8f6d-4d3a-a767-dc93f8b72fc7` | `libgl4es_114.so` (jniLibs) | — | Tối đa khuyến nghị tới MC 1.21.4 theo khai báo |
| (ngầm khi UUID lạ) | NG-GL4ES "Krypton Wrapper" (`opengles3`) | `e7b90ed6-e518-4d4e-93dc-5c7133cd5b31` | `libng_gl4es.so` (AAR) | `LIBGL_ES=3, LIBGL_GL=31, LIBGL_NOERROR=1…` | Là `renderers[0]` — `Renderers.setCurrentRenderer()` rớt về đây khi không tìm thấy UUID |
| Vulkan (Zink) | Kopper Zink | `0fa435e2-46df-45c9-906c-b29606aaef00` | `libglxshim.so` + EGL `libEGL_mesa.so` (AAR) | `LIBGL_ES=3` + override driver (`needsZinkDriverOverride`) | Cần Vulkan hợp lệ; có Turnip (`libvulkan_freedreno.so`) cho Adreno tương thích |
| ANGLE | MobileGlues | (đọc từ `MobileGluesRenderer.getUniqueIdentifier()` khi nối dây) | `libmobileglues.so` (AAR) + ANGLE `.so` nếu bật tùy chọn | `LIBGL_ES=3, LIBGL_EGL=libmobileglues.so` + switch SFPEW mặc định bật | Tùy chọn ANGLE (`enableANGLE`) dùng hai file angle trong jniLibs |
| VirGL | VirGLRenderer (`gallium_virgl`) | `a3ccc1fe-de3f-4a51-8c45-2485181b63b3` | `libOSMesa_2121.so` | `VTEST_SOCKET_NAME=<cache>/.virgl_test` | Phương án dự phòng |
| Vulkan Native *(đề xuất đổi tên: Zink/Turnip)* | Freedreno (`gallium_freedreno`) / Panfrost (`gallium_panfrost`) tùy GPU | `1ad7249f-…` / `9b2808c4-…` (đầy đủ trong file renderer) | `libOSMesa_8.so` / `libOSMesa_2300d.so` | Mesa-based | Chọn theo loại GPU lúc chạy như Zalith (`Version.getRenderer()` + kiểm Vulkan) |
| Phần mềm (CPU) *(đề xuất: giữ làm chế độ chẩn đoán)* | Không có backend CPU riêng trong danh sách 7 renderer trên | — | — | — | Zalith không có lựa chọn llvmpipe đóng gói sẵn trong nhóm này; nếu giữ nhãn thì map xuống VirGL/OSMesa và ghi rõ "chẩn đoán" (chưa kiểm chứng đường CPU — R9) |

Ánh xạ Java: `≤1.16.5→Internal-8`, `1.17–1.20.4→Internal-17` (gồm cả 1.17 vốn cần 16),
`≥1.20.5 (gồm 1.21.x)→Internal-21`, đúng `suggestedJavaRuntime()` hiện có của Ellen — chỉ cần đổi cách hiểu
"Java 16" trong UI như đã nêu ở mục 4.3, `Models.kt` không cần sửa ở đợt này (và đợt này cũng không sửa).

### 4.6 Bước 6 — Viết `GameActivity` cho Ellen (phần việc mới lớn nhất)

Không chép `VMActivity.kt`; viết activity mới bám đúng các điểm chạm đã đọc:

1. `TextureView` + `SurfaceTextureListener`: khi `onSurfaceTextureAvailable` → `Surface(surfaceTexture)` →
   `SdlBridge.prepareSurface(...)` (đường SDL) **và** `ZLBridge.setupBridgeWindow(nativeSurface)` →
   `handler.execute(surface, screenSize, scope)` (trong đó `execute` gọi `MCOptions.setup` ghi
   `overrideWidth/Height`, `fullscreen=false`, `touchscreen=false`, khóa phím F11/stream ở bản <1.13, rồi mới `launch()`).
   Khi surface bị hủy/gián đoạn: `releaseBridgeWindow()` + đánh dấu `mIsSurfaceDestroyed` để chặn resize race
   (mẫu Zalith có xử lý này — giữ lại ý tưởng, không nhất thiết chép nguyên văn).
2. Kích thước render: tính từ tỉ lệ phân giải trong `AppSettings.resolutionScale` (mẫu Zalith dùng
   `RendererSettings.resolutionRule/resolutionRatio` + `computeGameRenderSize` trong `utils/GameResolution.kt` đã chép)
   rồi báo xuống game qua `CallbackBridge.sendUpdateWindowSize()` khi đổi kích thước.
3. Input: chuyển `KeyEvent`/`MotionEvent`/gamepad tới (a) `handler.shouldIgnoreKeyEvent(event)` để quyết định nuốt/huyển,
   (b) `CallbackBridge.putMouseEvent/sendCursorPos/sendKeycode/nativeSetUseInputStackQueue…` và
   `ZLBridge.sendInputData/sendChar/sendKey` cho đường AWT, (c) chiến lược gửi ký tự (`LWJGLCharSender` cho game,
   `AWTCharSender` cho chạy jar) kèm IME cho ô chat (Zalith dùng `ui/control/input/HidableInputLayout` +
   `TextInputMode` — **không chép**; Ellen tự dựng IME bằng `InputConnection` của riêng mình, dữ liệu phím lấy từ
   `InputMap` đã chép và `AppSettings.keyMap`).
4. Lắng nghe xuất hình đầu tiên (`CallbackBridge.setGraphicOutputListener` → `handler.onGraphicOutput()`) để ẩn
   màn hình chờ và đổi `logState` tương ứng (log lấy từ `LoggerBridge.setListener`).
5. Thoát game: `ZLNativeInvoker.jvmExit(exitCode, isSignal)` (gọi từ native qua exit hook) → `launcher.exit()` +
   `onExit` → **kết thúc tiến trình `:game` và khởi động lại app** (mẫu Zalith dùng `ProcessPhoenix.triggerRebirth`).
   Đây là đánh đổi đã biết của mô hình JVM-nhúng-cùng-tiến-trình (`docs/ENGINE_RESEARCH.md` mục 5.5):
   ghi rõ cho người dùng là thiết kế, không phải lỗi văng app. Kết nối mạng/host ngầm của Zalith
   (Terracotta menu trong VMActivity) **không** đưa vào bản Ellen.
6. Nút CHƠI NGAY: thay dialog giai đoạn 2 bằng `AppController.launchSelected()` — kiểm tra `isVersionInstalled`
   (nên mở rộng tiêu chí như mục 4.3) → chuẩn bị instance/runtime → mở `GameActivity` với `LaunchConfig` tương đương.

---

## 5. (d) Những phần CHƯA chép và vì sao

### 5.1 Không chép (có chủ đích)

| Phần chưa chép | Nguồn | Lý do |
|---|---|---|
| Giao diện Zalith: module `CardGrid` (16 file), `ColorPicker` (11), `Guide` (26), `PetLib` (49) | `CardGrid/`, `ColorPicker/`, `Guide/`, `PetLib/` | UI trang chủ/editor/thú cưng thuần túy, không liên quan đường launch |
| `LayerController` (58 file) + `game/control/**` (3 file) | `LayerController/`, `…/game/control/` | Editor + overlay điều khiển cảm ứng của Zalith. Launch không phụ thuộc (đã kiểm chứng import); ngoại lệ `ControlData.kt` import `ObservableControlLayout` nên `game/control` bị loại theo — Ellen dùng cấu hình cảm ứng riêng sẵn có. Chỉ chép sau này nếu quyết định dùng editor điều khiển của Zalith |
| `Terracotta` (module 30,1 MB gồm `libterracotta.so` arm64 7,4 MB) + glue Kotlin `terracotta/**`, `game/version/multiplayer/**` vẫn được chép kèm theo `game/version/**` nhưng không có module native đi kèm | `Terracotta/`, `…/terracotta/` | VPN multiplayer LAN (EasyTier). Không cần để khởi động/chơi đơn. `GameHandler`/`VMActivity` gốc có tham chiếu menu Terracotta — bản Ellen không đưa vào |
| `ui/**` (screens, theme, `ui/activities/` gồm `VMActivity.kt`/`ControlEditorActivity`, `ui/control/` overlay+IME, `filemanager/ui/**`), `filemanager/**` (trừ các file logic nằm trong `utils`) | `ZalithLauncher/src/main/java/.../ui/**`, `.../filemanager/**` | Giao diện/quản lý file của Zalith. Ellen đã có giao diện riêng; `GameActivity` viết mới theo mục 4.6. Hệ quả: một số file đã chép còn tham chiếu treo về `ui.*` (Phụ lục C) |
| `viewmodel/**`, `setting/**` (33 file), `library/**` (danh sách giấy phép UI), `crashlogs/**`, `sponsor/**`, `upgrade/**`, `keepalive/**`, `note_weaver/**` | các thư mục cùng tên trong app | Tầng ứng dụng của Zalith (lưu cài đặt MMKV, điều hướng, quảng cáo/hỗ trợ…). Ellen thay bằng shim trên `AppSettings`/`SettingsStore` sẵn có (Phụ lục B) và `AppController` hiện tại. `keepalive` được thay bằng `GameService` tối thiểu nếu cần |
| `res/**` (297 file), `ic_launcher-playstore.png`, cơ chế `legal-docs` (`legal-docs.sha256`, task fetch) | `ZalithLauncher/src/main/res/**` | Tài nguyên giao diện + văn kiện pháp lý sở hữu riêng của Zalith (không thuộc GPL — mục 3.2) |
| **Khóa ký** `zalith_launcher.jks`, `zalith_launcher_debug.jks` | `ZalithLauncher/*.jks` | **Bảo mật:** khóa ký riêng tư của dự án khác — tuyệt đối không chép vào repo/phát hành. Ellen ký bằng khóa của chính mình |
| `jniLibs` các ABI `armeabi-v7a` (58,0 MB), `x86` (15,1 MB), `x86_64` (66,6 MB) | `ZalithLauncher/src/main/jniLibs/<abi>/` | Chỉ arm64-v8a theo yêu cầu tối thiểu (Ellen CI cũng chỉ build arm64) |
| Bin-pack JRE/JNA không phải arm64: `bin-arm/bin-x86/bin-x86_64.tar.xz` của từng JRE; JNA natives của 3 ABI còn lại | `assets/runtimes/**` | Thừa dung lượng, máy đích là arm64. Lấy lại từ zip gốc bằng đúng tên file khi cần đa kiến trúc |
| `LWJGL/*/libs/*.jar` (jar upstream đầu vào, ~20 MB) | `LWJGL/3.3.3/libs/**`, `LWJGL/3.4.1/libs/**` (kể cả `jsr305.jar` vốn bị loại khỏi runtime) | Đầu ra đã build sẵn nằm trong `assets/app_runtime/` (đã chép) nên không cần cho MVP; thiếu chúng thì chưa tự build lại merged-jar được (hướng dẫn bổ sung ở mục 4.1 bước 3) |
| Assets editor/UI: `assets/addon/**` (Sora/textmate, 2,1 MB), `assets/skin/**`, `assets/textmate/**`, các file danh sách phiên bản `assets/game/{versions.txt,unlist_versions.json,version-alias.csv}` | `ZalithLauncher/src/main/assets/…` | Chỉ phục vụ trình soạn thảo/danh sách phiên bản trong UI Zalith; Ellen lấy danh sách từ Mojang như hiện nay. (Riêng `assets/game/options.txt` **đã chép** vì `MCOptions` dùng) |
| `gradle/**`, `gradlew*`, `settings.gradle.kts`, `build.gradle.kts` gốc của Zalith, `.github/**` | gốc zip | Hạ tầng build/CI của dự án nguồn; `build.gradle.kts` của module app đã chép làm tham chiếu còn lại thì không cần. Ellen giữ build hiện có (chỉ thêm các dòng ở mục 4.1 khi nối dây) |

### 5.2 Hoãn chép vì quá lớn/chưa rõ cần (chép sau khi xác định nhu cầu — đường dẫn nguồn chính xác)

| File hoãn | Nguồn chính xác | Dung lượng | Khi nào cần chép |
|---|---|---|---|
| `spirv-cross-natives.aar` | `ZalithLauncher/libs/spirv-cross-natives.aar` | 30,4 MB (bên trong `jni/arm64-v8a/libspirv-cross-c-shared.so` một mình 38,6 MB) | Khi LWJGL SPVC thực sự được nạp (một số mod/đường Vulkan). `Launcher` luôn đặt `-Dorg.lwjgl.spvc.libname=spirv-cross-c-shared` nhưng vanilla OpenGL không khởi tạo SPVC — cần kiểm chứng trên máy thật; nếu thiếu mà game vẫn chạy thì không cần chép file lớn nhất này |
| `SimpleFPEWrapper-release.aar` | `ZalithLauncher/libs/SimpleFPEWrapper-release.aar` | 8,2 MB (`libSimpleFPEWrapper.so` arm64 5,6 MB) | Chỉ khi bật lớp SFPEW (switch mặc định **bật** trong cấu hình MobileGlues; `GameLauncher` có dò mod FPE và `checkAndUsedJSPH`). Bản arm64 native không tự cần giả lập float — tắt switch này ở MVP là được; mã Kotlin `game/renderer/SimpleFPEWrapper.kt` **đã chép** nhưng sẽ trỏ tới thư viện chưa có |
| Toàn bộ `assets/runtimes/jre-25/` | `ZalithLauncher/src/main/assets/runtimes/jre-25/{universal.tar.xz 31,4 MB, bin-arm64.tar.xz 5,2 MB, version}` (cả thư mục 46,8 MB đủ 4 ABI) | 36,6 MB nếu lọc arm64 | Chỉ khi hỗ trợ các bản Minecraft dùng Java 25 (dòng 26.x). `suggestedJavaRuntime()` của Ellen hiện không có nhánh 25; enum `Jre.JRE_25` trong mã đã chép sẽ báo thiếu asset nếu được chọn — giữ mặc định không chọn cho đến khi chép |
| Module `Terracotta` (arm64) | `Terracotta/src/main/jniLibs/arm64-v8a/libterracotta.so` + mã nguồn module | 7,4 MB (+ mã) | Chỉ khi làm multiplayer LAN qua VPN |

---

## 6. (e) Rủi ro và điểm chưa chắc chắn

Các điểm sau **chưa được kiểm chứng bằng build/chạy thật** trong đợt này (đợt này chỉ chép file + đọc mã):

- **R1 — `manifest.json` sinh lúc build:** `UnpackComponentsTask`/`AbstractUnpackTask` kiểm tra trạng thái component
  bằng SHA-1 trong `manifest.json`, nhưng các file này **không có trong assets nguồn** (đã xác minh: không tồn tại
  `assets/**/manifest.json` trong zip) — chúng do task `writeComponentAssetManifests` trong
  `ZalithLauncher/build.gradle.kts` sinh sau bước gộp assets. Không port task này thì bước kiểm tra/giải nén sẽ hỏng.
- **R2 — Điều kiện rẽ nhánh SDL vs GLFW chưa đọc kỹ:** `VMActivity`/`SdlBridge` có hai đường surface (TextureView+
  CallbackBridge cho GLFW; `SDLActivity`/`SDLSurface` cho SDL). Thân hàm `SdlBridge.prepareSurface` và điều kiện
  `sdlEnabled` chưa được đọc hết; chỉ khẳng định được các điểm gọi. MVP nên khóa ở đường GLFW/LWJGL 3.3.3
  (MC ≤1.21.x) và đọc kỹ `SdlBridge.kt` + `VMActivity.kt` (bản gốc trong zip) trước khi bật đường 3.4.1.
- **R3 — Ba bản `CallbackBridge`:** bản phía app (`org/lwjgl/glfw/CallbackBridge.java` 563 dòng, đã chép),
  bản stub trong `LWJGL/3.3.3/src` (52 dòng) và `LWJGL/3.4.1/src` (67 dòng) cùng tên class ở hai classloader
  (app dex vs game JVM). Chữ ký `native` giữa các bản và `libpojavexec` chưa được đối chiếu bằng `nm`/đọc C —
  nguy cơ `UnsatisfiedLinkError`/`NoSuchMethodError` khi chuyển bản LWJGL, cần kiểm tra ở lượt nối dây.
- **R4 — Build native chưa thử:** chưa chạy NDK build trong môi trường này. Các điểm dễ vấp: prefab `bytehook`
  (cần cấu hình `prefab`) phát sinh `libbytehook.so` (Zalith có `pickFirsts`); `Android.mk` có lệnh
  `$(shell rm …/jniLibs/*/libawt_headless.so)` tự sửa cây nguồn lúc build; phải ghim `APP_ABI=arm64-v8a`
  nếu không sẽ build cả 4 ABI; `flite`/`vulkan_check`/`linkerhook` có thể không cần ở MVP nhưng Android.mk vẫn build tất cả.
- **R5 — Tham chiếu treo sau khi loại UI:** một số file đã chép vẫn import các gói đã loại trừ (kiểm đếm tự động:
  `setting.*` ~30 thành viên ở Phụ lục B, `ui.androidText`/`ui.theme.showThemed`, `viewmodel.ErrorViewModel`,
  `terracotta.Terracotta` trong GameHandler, `game.control.ControlManager`). File có mức độ ảnh hưởng cao nhất là
  `game/launch/GameLaunchFlow.kt` và `game/launch/handler/GameHandler.kt` — hoặc shim các đối tượng đó lại,
  hoặc viết lại flow mỏng hơn trong adapter của Ellen. 40 file đã chép tham chiếu `R.*` (tài nguyên) — Ellen cần
  bổ sung các string/drawable tối thiểu hoặc thay hằng số.
- **R6 — Mô hình `Version`/thư mục instance chưa đọc kỹ:** cách `Version.getVersionPath()/getClientJar()/getGameDir()/getGameHome()`
  quy định vị trí file trên đĩa chưa được đọc trong `Version.kt` (file lớn) đợt này. Đây là điểm chạm quan trọng nhất
  với cây thư mục hiện có của Ellen (`filesDir/versions/<id>/…` toàn cục) và với `GamePathManager` (đang dùng
  `StateFlow` đường dẫn hiện tại + DAO). Phải đối chiếu trước khi viết adapter, tránh phá dữ liệu người dùng đã tải.
- **R7 — Downloader chưa đọc thân:** `MinecraftDownloader`/`BaseMinecraftDownloader`/`GameLibDownloader` và bộ lọc
  thư viện (`filterLibrary`, `getLibraryReplacement`, `GameJsonMerger`) mới được xác minh ở mức tên file + các điểm gọi
  từ `LaunchArgs` (đã đọc: bỏ thư viện `isNative`, sửa thư mục tạm của netty/JNA về cache, chuyển hướng `java.library.path`).
  Chưa xác minh: chúng tải assets tới đâu, xử lý `inheritsFrom` của loader (Fabric/Forge) ra sao, có tải natives desktop
  thừa không. Đừng giả định "chép là dùng được ngay" cho loader — MVP vanilla trước.
- **R8 — Tài khoản/args offline:** `LaunchArgs.getMinecraftClientArgs()` đặt `user_type=msa` cố định trong bản đồ
  thay thế (đã đọc) kể cả khi tài khoản là local (có nhánh đổi `accountType` thành LOCAL ở `GameLauncher`).
  Giá trị token rỗng/offline và UUID dạng nào sẽ được game chấp nhận phải kiểm chứng khi nối — Ellen hiện lưu
  `offlineName` thuần, chưa có UUID/token trong hồ sơ. Chuỗi Microsoft đầy đủ (device-code → Xbox → XSTS) có sẵn
  trong `game/account/microsoft/**` đã chép, nhưng tầng lưu tài khoản của nó dựa vào Room + `MiscSettings`
  (chưa chép `setting/**`) nên cũng nằm trong bài toán shim ở R5.
- **R9 — Renderer chi tiết còn thiếu:** thân `setRendererEnv()`, `getGameRendererLibrary()` và toàn bộ
  `ConfigurableRenderer`/`prepareRendererLaunchConfig()` (MobileGlues) chưa đọc hết — bảng 4.5 chỉ dựa trên phần
  khai báo trong từng file renderer (đã đọc trọn). Nhãn "Phần mềm (CPU)" không có backend tương ứng rõ ràng trong
  7 renderer — chưa kiểm chứng đường OSMesa phần mềm có dùng được như CPU fallback không.
- **R10 — Mô hình tiến trình:** VMActivity + GameService chạy ở tiến trình `:game` riêng; `LaunchConfig` là
  `@Parcelize` chứa `Version` + `Account` — tính Parcelable của hai lớp này khi chuyển qua Intent ở tiến trình
  Ellen chưa được xác minh (chưa đọc phần khai báo). Nếu không parcelable được thì phải truyền qua cơ chế khác
  (file cấu hình tạm / singleton trong cùng tiến trình) và đánh đổi mô hình khởi động lại khi thoát.
- **R11 — Lọc ABI trong AAR/assets:** AAR đã chép chứa cả 4 ABI. `abiFilters` chỉ lọc `jni/` trong AAR;
  natives của LWJGL nằm ở `assets/` **bên trong** AAR nên phụ thuộc bước dọn dẹp non-target-arch trong task
  `merge<Variant>Assets` của Zalith (đã đọc trong build.gradle.kts tham chiếu). Không port bước đó, APK sẽ phình
  thêm ~33 MB natives thừa và `manifest.json` (R1) phải sinh **sau** khi dọn — đúng thứ tự Zalith (dọn trước, ghi manifest sau).
- **R12 — Dung lượng & repo:** `zalith-engine/` hiện tại 235,9 MB nhị phân trong git (JRE nén 58,0 MB + jniLibs 77,9 MB +
  AAR 71,7 MB + merged-jar 21,7 MB…). Cần quyết định chính sách (Git LFS? tách khỏi lịch sử git bằng thư mục ngoài
  repo?) cùng người chịu trách nhiệm dự án — quyết định này nằm ngoài đợt chép này. APK đầu ra cũng sẽ lớn tương ứng
  nếu đóng mọi thứ vào assets; phương án tải JRE lúc chạy (kiểu Runtime Manager) là việc tối ưu sau MVP.
- **R13 — Giấy phép từng binary:** mục 3.3 dựa trên bảng README của zip; chưa kiểm tra chuỗi license nhúng trong từng
  `.so` (đặc biệt OpenAL-Soft và ANGLE đóng gói lại), chưa xác minh các thư viện AAR có kèm NOTICE riêng không.
  Cần rà lại tại thời điểm phát hành (checklist 3.4).

---

## Phụ lục A — Cây `zalith-engine/` đã chép (số liệu đo sau khi chép)

```
zalith-engine/
  LICENSE-ZALITH                      1 file — nguyên văn LICENSE (GPL-3.0) của Zalith
  InputMap/                          11 files   0,1 MB — module bảng mã phím (giữ nguyên)
  LWJGL/                             64 files   1,7 MB — patches + src 3.3.3/3.4.1 + build files (+ compileOnly jar)
  ZalithLauncher/
    build.gradle.kts, proguard-rules.pro        — THAM CHIẾU build của Zalith (không include nguyên trạng)
    libs/                            9 files  71,7 MB — 7 AAR renderer/natives + opennbt (sources kèm)
    src/main/
      java/                        373 files   1,9 MB — tập hợp engine thuần liệt kê ở mục 2.9
      jni/                          85 files   1,3 MB — mã C nhân native + Android.mk/Application.mk
      jniLibs/arm64-v8a/            12 files  77,9 MB — renderer .so arm64
      assets/                       56 files  81,3 MB — app_runtime 21,7 + runtimes 58,0 (gồm JNA) + components 1,6 + options.txt
  TỔNG:                            613 files 235,9 MB
```

## Phụ lục B — Các thành viên `setting` mà mã đã chép tham chiếu (để viết shim thay `setting/**`)

Đếm tự động toàn bộ mã đã chép: `GameSettings.autoPickJavaRuntime, disableNativeLibPlugins, javaRuntime, jvmArgs,
ramAllocation, skipGameIntegrityCheck, versionCustomInfo, versionIsolation`;
`RendererSettings.customResolutionHeight/Width, dumpShaders, graphicsApi, renderer, resolutionRatio,
resolutionRule, sfpewPluginLayer, sfpewRelaxedContext, vsyncInZink, vulkanDriver, zinkPreferSystemDriver`;
`ControlSettings.controlLayout, gamepadControl, gamepadInputMode, sdlAutoShowIme`;
`GameUiSettings.showMenuBall`; `LauncherSettings.gameDownloadSource, launcherAnimateSpeedLevel,
launcherLogRetentionDays, launcherSwapAnimEnabled`; `MiscSettings.currentAccount, currentGamePathId`.
Các shim này cần trả về kiểu `.flow`/`StateFlow` và `.getValue()`/`.save()` như bản gốc (đối chiếu
`setting/GameSettings.kt` trong zip khi viết).

## Phụ lục C — Tham chiếu treo còn lại (phải shim/loại bỏ khi nối dây)

- Sinh sẵn bởi build: `R` (40 file), `BuildConfig` (5 file; Ellen có sẵn), `BuildKeys` (13 file — xem mục 4.1).
- Thuộc lớp đã loại trừ: `com.movtery.zalithlauncher.setting.*` (Phụ lục B), `ui.androidText`, `ui.AndroidStringText`,
  `ui.theme.showThemed`, `viewmodel.ErrorViewModel`, `terracotta.*` (trong GameHandler/VMActivity gốc),
  `game.control.*` (ControlManager/ControlData), `library.*`, `crashlogs.*` (nếu điểm gọi nào chạm tới).
- Phụ thuộc Maven ngoài cần thêm hoặc cắt file (mục 4.1): Ktor/OkHttp (auth/downloader), Room (database),
  kotlinx-serialization + parcelize, Material dialog, Process Phoenix, touchcontroller proxy-client, ByteHook.

---

## Phase 1 wiring (đã làm) — compile được, chưa chạy game

Ngày làm: 15/12/2026 · Mục tiêu đợt này chỉ tới mức `:app:compileDebugKotlin` (và `assembleDebug`)
chạy qua. **Không** commit/push, **không** sửa màn hình UI Ellen (`screens/**`, `EllenApp.kt`,
`AppController.kt` giữ nguyên — đã kiểm chứng bằng `git diff --name-only`: chỉ 4 file Gradle thay đổi
trong số file đã track). Thư mục `zalith-engine/` giữ nguyên không xoá/sửa.

### Đã chép/gộp vào `:app`

- **Mã nguồn:** 340 file từ `zalith-engine/ZalithLauncher/src/main/java/{com/movtery,com/oracle,org/lwjgl,org/libsdl,org/jackhuang}`
  chép nguyên văn (giữ header GPL) vào `app/src/main/java/` cùng đường dẫn package
  (tổng cây chép vào app sau đợt này: 379 file gồm cả shim bên dưới).
- **Lấy thêm từ thư mục giải nén gốc (ngoài `zalith-engine/`, vì thiếu rõ ràng cho compile) — 8 file:**
  `ui/AndroidStringText.kt` (cốt lõi của hệ thống Task), toàn bộ `game/download/jvm_server/` (6 file,
  Forge/OptiFine installer chạy JVM tiến trình con đã gọi trong `GameInstaller`/`Install.ForgeLike`),
  và `game/download/addon/platform/mcim/MCIMMirror.kt` (1 file, `GameInstaller` gọi `mapMCIMMirrorUrls()`).
- **Module `:InputMap` thật:** chép `zalith-engine/InputMap/` → `InputMap/` ở gốc repo; thêm
  `include(":InputMap")` + `projectDir = file("InputMap")` trong `settings.gradle.kts`.
  Module này compile qua ngay (`:InputMap:compileDebugKotlin`).
- **OpenNBT:** jar `opennbt-1.6.jar` (trong `zalith-engine/ZalithLauncher/libs/`) chép vào `app/libs/`
  và khai báo `fileTree(dir=libs, *.jar)` vì mã NBT đã chép import thật.
- **Không chép ở đợt này (cố ý, để Phase 2):** toàn bộ binary — `jniLibs/*.so`, assets
  (JRE/LWJGL/components), các AAR renderer trong `zalith-engine/ZalithLauncher/libs/*.aar`
  và mã C trong `jni/`. APK `assembleDebug` đợt này (~26 MB) vì thế **chưa chứa engine native/assets**,
  chỉ là bằng chứng compile/package.

### Module/dependency đã thêm

`gradle/libs.versions.toml` (số phiên bản lấy từ toml của Zalith): `bytehook 1.0.10`, `commons-io 2.22.0`,
`commons-compress 1.28.0`, `commons-codec 1.23.0`, `xz 1.12`, `gson 2.15.0`,
`kotlinx-serialization-json 1.11.0` + plugin `kotlin-serialization`/`kotlin-parcelize` (theo bản Kotlin 2.5.0),
`room-runtime/ktx 2.8.5` + KSP `room-compiler` (plugin KSP 2.3.12), `ktor-client-core/okhttp/content-negotiation`
+ `ktor-serialization-kotlinx-json 3.6.2`, `okhttp 5.5.1`, `material 1.14.0`, `appcompat 1.8.0`
(InputMap cần), `mmkv 1.3.14`, `coil/coil-gif 3.6.3`, `LunarCalendar 4.0.7`, `toml4j 0.7.2`,
`maven-artifact 3.10.2`, `jetbrains annotations 26.1.0`, `process-phoenix 3.0.0`,
`touchcontroller:proxy-client-android 0.0.5` (mã đã chép tham chiếu thật: `ControllerProxy`/`TouchController`).
Các dep ngoài danh sách tối thiểu ban đầu (`mmkv`, `coil`, `lunarcalendar`, `toml4j`, `maven-artifact`,
`ktor-server-*`) được thêm vì mã đã chép import thật (`RendererConfigStore`/mod cache dùng MMKV,
`ImageUtils` dùng Coil, `Festival`/`LocalUtils` dùng LunarCalendar, `ForgeNewModMetadataReader` dùng
toml4j, `_CompareString` dùng maven-artifact, `OfflineYggdrasilServer` dùng ktor-server).
`app/build.gradle.kts`: `abiFilters += "arm64-v8a"`, `packaging.jniLibs.useLegacyPackaging=true` +
`pickFirsts "**/libbytehook.so"`, `buildFeatures.prefab=true` và `buildConfig=true` (mã chép đọc
`BuildConfig.VERSION_NAME`). **Chưa thêm `externalNativeBuild`/NDK ở đợt này** (bước sau, mục 4.1 gốc).
`process-phoenix` và `bytehook` hiện chưa có điểm gọi Kotlin/Java trong cây đã chép
(phục vụ đường thoát game bằng tiến trình và native build ở Phase 2).

### Shim đã viết (31 file mới, cùng package đích)

- `BuildKeys` (object hằng số, package `com.movtery.zalithlauncher`): `LAUNCHER_NAME="Ellen Joe Launcher"`,
  `LAUNCHER_IDENTIFIER="ellen_joe_launcher"`, `LAUNCHER_SHORT_NAME="EllenJoe"`, `URL_HOME=""`,
  `OAUTH_CLIENT_ID=""`, `CURSEFORGE_API=""`, `BUILD_ARCH="arm64"`; để dạng `val` thường để Java
  (`CallbackBridge`) vẫn gọi được `BuildKeys.INSTANCE.get...()` như bản sinh sẵn.
- `ZLApplication` shim: chỉ giữ `companion DEVICE_ARCHITECTURE` (đọc từ `utils/device/Architecture`).
- `setting/*` theo Phụ lục B: `unit/AbstractSettingUnit` + các unit cụ thể + `_Numbers`/`_DefaultRange`
  + `SettingsRegistry`, đúng chữ ký `.flow`/`.state`/`.getValue()`/`.save()`/`.save(v)`/`updateState()`/`reset()`
  và kiểu dữ liệu/mặc định của bản gốc, nhưng lưu **in-memory** (chưa lưu bền SharedPreferences — việc Phase 2).
  Các object: `GameSettings` (gồm cả `ramAllocation` kiểu nullable-int dùng `.getOrMin()`, `disableNativeLibPlugins`),
  `RendererSettings`, `ControlSettings` (4 thành viên Phụ lục B), `GameUiSettings.showMenuBall`,
  `LauncherSettings` (+ `addonPlatformSource` do `MCIMMirror` dùng), `MiscSettings`
  (`currentAccount`, `currentGamePathId` mặc định `GamePathManager.DEFAULT_ID`).
  Enum shim: `enums/ResolutionRule`, `enums/MirrorSourceType` (có `LEGACY_NAMES`), `enums/GamepadInputMode`.
- Treo khác ở Phụ lục C: `ui/theme/NativeThemeUtils.kt` (`createThemed()`/`showThemed()` trả dialog Material
  trần — cả bản Kotlin lẫn `org.libsdl` Java dùng được), `viewmodel/ErrorViewModel` (đủ `ThrowableMessage`,
  `errorEvents`, `showErrorDialog`), `viewmodel/EventViewModel` (tối giản), `ui/control/input/TextInputMode`,
  `ui/control/input/TouchCharInput` (no-op), `ui/control/gamepad` (`isGamepadKeyEvent`/`isGamepadDevice`),
  `ui/components/LocalFileRevisions` (no-op), `ui/screens/content/elements/QuickPlay` (+ `MicrosoftLoginOperation`),
  `ui/activities/runGame`/`runJar` (no-op có chủ đích — chờ GameActivity Phase 2),
  `keepalive/TaskKeepAlive` (chỉ đếm số task, chưa có foreground service),
  `game/download/addon/platform` shim tối thiểu cho Modrinth (`PlatformVersion`, model
  `ModrinthVersion/ModrinthFile` đúng field mã chép dùng, `ModrinthSearcher.getVersions()` gọi API
  Modrinth công khai qua `httpGetJson`, `mirrored*` và `initAllGeneric`).
- `R`/`BuildConfig`: các import `com.movtery.zalithlauncher.R|BuildConfig` trong mã đã chép được đổi
  thành `com.ellenjoe.launcher.R|BuildConfig` (namespace của Ellen). String/drawable được tham chiếu:
  chép nguyên văn 245 entry vào `app/src/main/res/values/strings_zalith.xml` (lấy từ
  `res/values/strings.xml` + `chinese_festivals.xml` + `terracotta.xml` của bản gốc; **không trùng tên**
  với `strings.xml` sẵn có của Ellen nên không phải đổi tên) và 7 drawable vector vào `res/drawable/`
  (`ic_article_outlined`, `ic_assignment_filled`, `ic_auto_delete_outlined`, `ic_build_outlined`,
  `ic_extension_outlined`, `ic_login`, `ic_rocket_launch_filled`). `R.mipmap.ic_launcher` dùng lại
  mipmap sẵn có của Ellen.

### File đã loại khỏi bản chép (33 file, không thuộc lõi khởi chạy)

`game/launch/handler/GameHandler.kt` + `JVMHandler.kt` (phần `ComposableLayout` dính chặt UI
`GameScreen`/`JVMScreen` của Zalith; giữ lại `AbstractHandler`/`HandlerType`),
`game/version/export/**` (10 file xuất pack), `game/version/multiplayer/**` (9 file ping/server —
kéo theo `game.text` + minidns chưa chép), `game/version/mod/{RemoteMod,InstalledMod,InstalledModMatcher,ModFile,ModProject,_MMKV}.kt`
và `game/version/mod/update/**` (5 file — dính cây Platform Modrinth/CurseForge chưa chép),
`game/account/wardrobe/_ArmModels.kt` (dính module PetLib).
Sửa 1 chỗ trong bản chép: bỏ `AllModReader.readAllForRemote()` (chỉ phục vụ `RemoteMod` đã loại;
đường đọc mod local mà `GameLaunchFlow` dùng vẫn nguyên).

### Kết quả compile

- `./gradlew :app:compileDebugKotlin` — **BUILD SUCCESSFUL** (sau khi bật `buildConfig=true` cho
  5 file đọc `BuildConfig`, sửa import `android.view.InputDevice` trong shim gamepad, và thêm shim
  `MicrosoftLoginOperation`). Chỉ còn warning (unused `runCatching`, deprecated…), không còn error.
- `./gradlew :app:assembleDebug` — **BUILD SUCCESSFUL**, APK debug ~26 MB tại
  `app/build/outputs/apk/debug/app-debug.apk` (chưa chứa native engine/assets như đã nêu trên).

### Còn lại cho Phase 2

1. **NDK/native build:** thêm `externalNativeBuild.ndkBuild` trỏ `zalith-engine/ZalithLauncher/src/main/jni/Android.mk`
   (mã C đã chép nằm trong `zalith-engine/`, chưa đưa vào `app/src/main/jni`), ghim NDK `25.2.9519653`,
   chép `jniLibs/arm64-v8a/*.so` + AAR renderer (`fileTree` theo mục 4.1) và assets
   (`app_runtime`, `runtimes` JRE/JNA, `components`) vào `app/src/main/assets`.
2. **`manifest.json` SHA-1:** port task `writeComponentAssetManifests` từ
   `zalith-engine/ZalithLauncher/build.gradle.kts` tham chiếu (Rủi ro R1) hoặc bỏ qua kiểm SHA-1
   ở `UnpackComponentsTask` — phải quyết trước khi chạy thật.
3. **GameActivity:** viết activity tiến trình `:game` theo mục 4.6 (thay VMActivity), nối
   `runGame()` shim sang activity thật, khai báo manifest (`GameService`, quyền foreground,
   `allowNativeHeapPointerTagging=false`…) và thay `AbstractHandler` bằng bản gắn UI Ellen.
4. **Nối `GameEngine`:** adapter `LaunchRequest` (Ellen) → `Version`/`Account`/`LaunchConfig` của Zalith,
   map RAM/renderer/Java-runtime sang shim settings, chuẩn bị instance (tải libraries/assets)
   trước khi mở GameActivity; đồng thời cho shim settings lưu bền (SharedPreferences) và khởi tạo
   `ZLApplication.DEVICE_ARCHITECTURE`/`PathManager`/`GlobalContext` từ `Application` của Ellen.
5. **Thay shim bằng bản thật khi cần:** cây `game/download/addon/platform` (Modrinth/CurseForge đầy đủ)
   nếu muốn quản lý mod từ xa, `GameHandler`/`ControlManager` overlay điều khiển, và dịch lại
   `strings_zalith.xml` (hiện là nguyên văn tiếng Trung của Zalith) sang tiếng Việt/Anh.

---

## Phase 2 wiring (đã làm) — nối lõi để vào được game (MVP vanilla 1.21.x offline)

Ngày làm: 15/12/2026 · Mục tiêu đợt này: app mở được Minecraft Java vanilla 1.21.x offline
trên arm64 (Java 21 + gl4es/NG + tài khoản offline). **Không** commit/push.
`zalith-engine/` giữ nguyên không sửa/xoá; **không** chép khoá ký `.jks`.

### 1. Native build

- Toàn bộ cây C `zalith-engine/ZalithLauncher/src/main/jni/` (85 file, 1,6 MB, gồm
  `Android.mk`/`Application.mk`) chép nguyên văn vào `app/src/main/jni/`
  (đã kiểm chứng `diff -rq` hai cây giống hệt).
- `app/build.gradle.kts`: thêm `ndkVersion = "25.2.9519653"` và
  `externalNativeBuild.ndkBuild { path = file("src/main/jni/Android.mk") }`
  (prefab bytehook đã có từ Phase 1). CI đã cài đúng NDK này
  (`.github/workflows/build-apk.yml`), không cần sửa workflow.

### 2. Thư viện + assets cho APK

- `jniLibs/arm64-v8a/` 12 file `.so` chép vào `app/src/main/jniLibs/arm64-v8a/`.
  Không trùng tên với Rust `libejcore.so` (file đó hiện chưa có ở cây làm việc —
  CI sinh và chép vào đúng thư mục này trước khi build; lần chạy local không xoá nó).
- Assets `app_runtime/` + `runtimes/` (JRE 8/17/21 lọc sẵn arm64 + JNA 7 bản) +
  `components/` + `game/options.txt` chép vào `app/src/main/assets/`
  (82 MB; đã kiểm chứng `diff -rq` giống hệt cây nguồn).
- 7 file AAR trong `app/libs/`; `fileTree` trong `app/build.gradle.kts` nay gồm
  cả `*.aar` (giữ nguyên `*.jar` OpenNBT).
  **Sửa 1 chỗ trong bản sao AAR ở `app/libs/`:** hai AAR natives LWJGL 3.3.3 và
  3.4.1 cùng khai báo namespace `org.angelauramc.lwjgl3x` (chỉ có `package=` +
  `uses-sdk`, classes.jar/R.txt rỗng) khiến AGP 9 lỗi manifest-merger
  "namespace used in multiple modules". Đã đổi namespace trong
  `AndroidManifest.xml` của bản sao `lwjgl-3.4.1-natives-release.aar` thành
  `org.angelauramc.lwjgl3x341` (giữ nguyên toàn bộ assets/jni). Bản trong
  `zalith-engine/` không đổi. Cách tái tạo: giải nén AAR, sửa `package=`,
  đóng gói lại (xem báo cáo đợt Phase 2).

### 3. Manifest SHA-1 cho component

- Port `writeAssetManifest`/`writeComponentAssetManifests` từ
  `zalith-engine/ZalithLauncher/build.gradle.kts` vào `app/build.gradle.kts`
  (kèm hàm `File.sha1Hex` + attribution GPL). Một `MergeSourceSetFolders.doLast`
  đăng ký qua `androidComponents.onVariants` + `afterEvaluate` sẽ: dọn thư mục
  natives khác arm64-v8a trong `app_runtime/lwjgl/*/natives/` và
  `runtimes/jna/*/natives/`, rồi sinh `manifest.json` cho
  `components/{auth_libs,caciocavallo,caciocavallo17,launcher}`, `runtimes/jna`
  và từng `app_runtime/lwjgl/<ver>/`. Định dạng khớp đúng
  `parseAssetManifest` trong `components/AssetManifest.kt` đã chép:
  `{formatVersion:1, component:<đường dẫn assets>, algorithm:"SHA-1",
  files:[{path,size,sha1}]}` (bỏ file `version`/`manifest.json`).
- Kiểm chứng: chạy `:app:mergeDebugAssets` xanh; 7 file manifest được sinh trong
  thư mục merged-assets (`app_runtime/lwjgl/3.3.3` 20 file, `3.4.1` 22 file,
  auth_libs 2, caciocavallo 3, caciocavallo17 3, launcher 4, jna 7).
  Manifest **không** nằm trong `src/main/assets` — tái tạo bằng cách chạy lại
  bất kỳ build nào thực thi mergeAssets (vd `./gradlew :app:mergeDebugAssets`).
- Lưu ý hành vi: `Launcher.verifyLwjglNatives` tự giải nén LWJGL bằng chính
  manifest này khi khởi chạy; các component còn lại
  (`auth_libs`/`caciocavallo*`/`launcher`) được `GameActivity` giải nén sẵn
  trước khi launch (xem mục 4), cùng JRE cần thiết — nếu không, `-javaagent:MioLibPatcher`
  trỏ tới file chưa tồn tại sẽ làm JVM không khởi động được.

### 4. GameActivity (viết mới cho Ellen)

`app/src/main/java/com/ellenjoe/launcher/ui/GameActivity.kt` (không chép VMActivity):
`TextureView` toàn màn hình chờ surface + text trạng thái/OSD nhỏ; khi cả
chuẩn bị xong lẫn surface sẵn sàng thì dựng `GameLauncher` theo mẫu mục 4.6:
`ZLBridge.setupBridgeWindow(surface)` → `EllenGameHandler` (bản tối giản của
`AbstractHandler`/`GameHandler`, ghi `MCOptions` như upstream) →
`GameLauncher.launch(renderSize)`. Trước đó, trong tiến trình `:game`:
đặt `GlobalContext`, `PathManager.refreshPaths` + `Logger.initialize` +
`TLSSecurity.install` (thay `ZLApplication.onCreate`), giải nén components +
JRE đúng loại (theo `VersionConfig.javaRuntime`, không thì theo
`suggestedJavaRuntime`), rồi tải/kiểm tra libraries+assets bằng
`MinecraftDownloader` chế độ `VERIFY_AND_REPAIR` qua `TaskFlowExecutor`
(gameHome = filesDir). Renderer: `Renderers.init()` + `initRendererConfig()`
như VMActivity; `LoggerBridge.start(logFile)` trên main thread;
`CallbackBridge.setGraphicOutputListener` để ẩn màn hình chờ.
Đường SDL: gọi `SdlBridge.prepareSurface(...)` trong `runCatching` như gốc
(không để lỗi SDL chặn đường GLFW của MVP).

Input tối thiểu tự vẽ (không dùng `ControlManager`/Camera của Zalith):
lớp chạm toàn màn hình (chạm = click trái tại toạ độ game, kéo = nhìn quanh,
giữ lâu = giữ chuột trái), joystick ảo → WASD, các nút giữ Đập/Đặt/Nhảy +
nút bấm Túi đồ/Chat; ô chat Compose (IME hệ thống) gửi ký tự qua
`LWJGLCharSender`; phím cứng/gamepad qua `dispatchKeyEvent` +
`EfficientAndroidLWJGLKeycode` (InputMap) và trục tay cầm qua
`dispatchGenericMotionEvent`. BACK = ESC. Thoát game mã 0 →
`ProcessPhoenix.triggerRebirth` khởi động lại app rồi `finish()`;
mã khác 0 → dialog báo mã lỗi + đường dẫn log, nút khởi động lại app.

Manifest: khai báo `.ui.GameActivity` với `process=":game"`,
`launchMode="standard"`, `sensorLandscape`, configChanges đầy đủ như mục 4.2;
thêm `allowNativeHeapPointerTagging="false"` và `uses-feature glEsVersion
0x00020000`. `GameService` đã khai báo từ Phase 1 nên không thêm service nào nữa.

### 5. Adapter ZalithGameEngine

- Mở rộng `LaunchRequest` (`data/engine/GameEngine.kt`): thêm `offlineName`,
  `offlineUuid` (mặc định rỗng); thêm `LaunchResult.Started`; bỏ `AmethystGameEngine`.
- `data/engine/ZalithMappings.kt` — hàm map **thuần** (test JVM được):
  nhãn "Java 21/17/16/8…" → `Internal-21/17/8` (16→17); nhãn renderer →
  UUID Zalith (OpenGL ES→GL4ES, Vulkan (Zink)→KopperZink, VirGL→VirGL,
  ANGLE→MobileGlues, Vulkan Native→Freedreno, Phần mềm (CPU)→VirGL dự phòng,
  lạ→GL4ES); RAM GB→MB (sàn 256); lọc tên tài khoản `[A-Za-z0-9_]` tối đa 16;
  UUID offline chuẩn `OfflinePlayer:<tên>`.
- `data/engine/ZalithGameEngine.kt` (thay stub): dựng `LaunchPlan` → khởi tạo nền
  tối thiểu ở tiến trình chính → `VersionsManager.loadVersion(filesDir, version)`
  (dùng lại cây `versions/<id>/<id>.jar|json` của Ellen) → ghi đè
  `VersionConfig` (runtime/renderer UUID/RAM/serverIp, tắt isolation để
  thư mục game là `filesDir`) → `Account` LOCAL (token "0") → mở
  `GameActivity` bằng Intent từ applicationContext. Thiếu jar/json thì trả
  `LaunchResult.Failed` kèm lý do để UI báo người dùng thay vì mở màn hình trống.
- `AppController.gameEngine = ZalithGameEngine(context)`.
- `HomeScreen`: nhánh CHƠI NGAY khi **đã tải bản game** nay gọi `launch()` thật
  (thành công thì chỉ ghi log vì GameActivity đã mở); khi **chưa tải** giữ nguyên
  dialog hướng dẫn tải. Nội dung nhánh "đã tải" trong dialog cũ được đổi cho khỏi
  sai sự thật (nay engine đã nối).
- `RunGameShim.runGame` (được `GameLaunchFlow` gọi) nay mở GameActivity thật
  với đúng hợp đồng extras của upstream; `runJar` giữ no-op có ghi chú
  (ngoài phạm vi MVP).
- `GameEngineTest` viết lại theo hàm map thuần + `buildPlan`.

### 6. Kết quả kiểm chứng (máy làm việc này, ARM/Termux)

- `./gradlew :app:compileDebugKotlin` — **BUILD SUCCESSFUL**.
- `./gradlew :app:mergeDebugAssets` — **BUILD SUCCESSFUL**, 7 manifest sinh đúng
  (chi tiết mục 3); natives không-arm64 bị dọn khỏi merged assets như thiết kế.
- `./gradlew :app:testDebugUnitTest` (GameEngineTest + ModelsTest +
  NativeCoreFallbackTest; bỏ Robolectric smoke theo yêu cầu vì máy ARM không
  chạy được) — **BUILD SUCCESSFUL**.
- `./gradlew :app:lintDebug` — **BUILD SUCCESSFUL** (90 warning cũ/tồn đọng,
  0 error; 9 lỗi RestrictedApi ở `dispatchKeyEvent` được xử lý bằng
  `@SuppressLint("RestrictedApi")` như VMActivity gốc).
- `./gradlew :app:assembleDebug` — **chưa qua ở máy này, chỉ vì môi trường**:
  Gradle tìm đúng NDK `25.2.9519653`, đúng `app/src/main/jni/Android.mk`,
  `APP_ABI=arm64-v8a`, thư mục prefab bytehook sinh đúng; lỗi duy nhất là
  `ndk-build[3]: .../build/ndk-build: No such file or directory` do script
  `build/ndk-build` của NDK 25 là `#!/bin/bash` mà máy không có `/bin/bash`.
  Chạy tay bằng bash của Termux đi tiếp được một bước nữa rồi dừng ở
  `ERROR: Unknown host CPU architecture: aarch64` (script NDK 25 không nhận
  host ARM). Đây là giới hạn máy kiểm chứng local, không phải lỗi cấu hình;
  **CI Ubuntu (x86_64, có /bin/bash) là nơi kiểm chứng `assembleDebug` thật**.
  APK Phase 1 (~26 MB) không thay đổi ở đợt này.

### Còn thiếu để thật sự vào được game (ngoài phạm vi đã nối)

1. **Chạy thử trên máy thật/CI** là bước duy nhất còn thiếu để khẳng định
   toàn trình: NDK build C, dlopen JRE/renderer, cửa sổ GL, chạm phím đầu tiên.
   Các điểm rủi ro đã biết từ trước vẫn nguyên: 3 bản CallbackBridge (R3),
   tài khoản offline/token (R8), đường SDL 3.4.1 (R2) — MVP khoá ở GLFW+3.3.3.
2. Chuẩn bị instance hiện dựa vào `MinecraftDownloader.VERIFY_AND_REPAIR`
   trong GameActivity (cần mạng lần đầu để tải libraries/assets ~vài trăm MB);
   chưa nối `GameLaunchFlow` đầy đủ (kiểm tra mod/renderer, vá lwjgl3ify,
   thông báo tiến trình chi tiết) và chưa có UI tiến trình tải trong lúc chờ.
3. Chưa hỗ trợ: loader (Fabric/Forge qua adapter này sẽ vào trò như vanilla
   nếu bản đã dựng sẵn manifest kế thừa — chưa kiểm chứng, R7), JRE-25,
   đường CPU renderer thật, clipboard/touch-proxy trong game
   (`ZLNativeInvoker` cần GlobalContext là Activity), lưu bền shim settings
   (vẫn in-memory, nhưng Phase 2 đã truyền toàn bộ cấu hình qua
   `VersionConfig`/`LaunchConfig` nên không phụ thuộc shim ở tiến trình game).
4. Overlay điều khiển là bản tối giản tự vẽ, chưa ăn theo
   `AppSettings.keyMap`/cấu hình bố cục đã lưu ngoài mức cơ bản
   (kích thước/độ mờ joystick+nút, phía joystick, deadzone tay cầm).

---

## Phase 4 wiring (đã làm) — Loader Fabric/Quilt + đồng bộ nội dung vào instance

Ngày làm: 15/12/2026 · Nền: commit `8023766` (0.4.0 Phase 2+3). Phạm vi sửa đúng danh sách được giao:
`ui/GameActivity.kt`, `data/engine/GameEngine.kt`, `data/engine/ZalithMappings.kt`,
`data/engine/ZalithGameEngine.kt`, `app/src/test/.../GameEngineTest.kt` và mục này.
**Không** sửa `AppController.kt`/`HomeScreen.kt` (không cần — lý do ở mục 3 dưới đây),
không sửa mã lõi Zalith đã chép, không xoá `zalith-engine/`, giữ nguyên header GPL mọi file đã đụng.
Không commit/push.

### 1. Nối loader ở `GameActivity`, không nối ở `ZalithGameEngine`

`ZalithGameEngine.launch()` là hàm đồng bộ ở tiến trình chính (đã ghi nhận ở Phase 3 là có đọc/ghi
file trên main thread); cài loader cần gọi mạng + tải libraries nên không đặt ở đó. `GameActivity.prepare()`
(tiến trình `:game`) vốn đã có sẵn thread IO, OSD trạng thái và đường báo lỗi — nối vào đó là chỗ sửa
ít nhất và đúng nơi chuẩn bị instance trước launch. `ZalithGameEngine` chỉ thêm hai extra vào intent
(`ELLEN_LOADER`/`ELLEN_LOADER_VERSION`, qua tham số mặc định rỗng của `GameActivity.createIntent` nên
đường `RunGameShim` cũ không đổi hành vi: không extra thì launch đúng `Version` trong `LaunchConfig` như Phase 2/3).

### 2. Luồng cài Fabric/Quilt (theo đúng các bước của `GameInstaller` gốc, ở mức tối thiểu tự chứa)

Trong `prepare()`, sau bước giải nén component/JRE/JNA và đồng bộ nội dung (mục 4), trước bước
`downloadGameFiles()` hiện có:

1. **Chọn phiên bản loader** cho đúng MC version (`VersionInfo.minecraftVersion` của bản vanilla,
   không có thì tên thư mục phiên bản): (a) `loaderVersion` hồ sơ truyền xuống nếu có; (b) bản mới nhất
   tương thích từ API đã chép — `FabricVersions.fetchFabricLoaderList` (chọn bản ổn định đầu tiên) /
   `QuiltVersions.fetchQuiltLoaderList` (chọn bản đầu tiên không chứa `beta`); (c) thư mục loader đã cài
   sẵn trên máy cho đúng MC version (quét `versions/fabric-loader-*-<mc>` / `quilt-loader-*-<mc>`, lấy JSON
   mới sửa nhất) khi API không gọi được; (d) không có cả hai thì ném lỗi rõ (mục 5).
   Về `MirrorSourceType`/shim: đã kiểm tra — shim Phase 1 có thật, mặc định `AUTO`, ngoài Trung Quốc
   đại lục `FabricLikeVersions` đi thẳng đường chính thức (`meta.fabricmc.net` / `meta.quiltmc.org`),
   nên API dùng được trong bối cảnh máy Việt Nam; `getFabricLikeDownloadTask` cũng chỉ trả URL chính thức
   khi không phải đại lục. Trong cây đã chép **không tồn tại** danh sách phiên bản loader đóng cứng
   (`FabricVersions` chỉ chứa URL máy chủ), nên phương án dự phòng (c) là thư mục đã cài thay vì bịa một
   phiên bản cố định — giới hạn này được ghi log warning mỗi lần rơi xuống dự phòng.
   Lưu ý một lỗi ngược trực giác trong bản chép: `QuiltVersion` đặt `stable = version.contains("beta")`;
   Ellen chủ động **không** dùng cờ này khi chọn bản Quilt (dùng kiểm tra tên chứa `beta` trực tiếp).
2. **Tải profile JSON**: `getFabricLikeDownloadTask(FabricVersion/QuiltVersion, <gameHome>/versions/<loader-id>/<loader-id>.json)`
   (`fabric-loader-<ver>-<mc>` / `quilt-loader-<ver>-<mc>` — đúng quy ước đặt tên của `GameInstaller` và
   các regex nhận dạng trong `VersionInfoUtils`). Loader-id được dựng bằng hàm thuần
   `ZalithMappings.loaderVersionDirName` (có unit test).
3. **Completer tải libraries**: `getFabricLikeCompleterTask(BaseMinecraftDownloader(gameHome), File(gameHome), loaderJson)`
   tải libraries của loader vào `<gameHome>/libraries` thật (thay cho thư mục tạm `.minecraft` của
   `GameInstaller`). Các task được chạy bằng helper `runZalithTask` mới trong `GameActivity` — cùng mẫu
   `TaskFlowExecutor` mà `downloadGameFiles` dùng từ Phase 2 (helper này cũng là chỗ `downloadGameFiles` rút gọn về).
4. **Merge JSON**: `mergeGameJson(info = GameDownloadInfo(mc, loaderId, fabric/quilt), outputFolder = thư mục loader,
   clientFolder = thư mục vanilla, fabricFolder/quiltFolder = thư mục loader)` gộp profile loader với JSON
   vanilla thành `<loader-id>.json` độc lập và chép client jar vanilla thành `<loader-id>.jar` — chính là
   trạng thái cuối mà `GameInstaller.createGameInstalledTask` tạo ra, thay vì giữ `inheritsFrom` nguyên vẹn
   lúc chạy. Lý do chọn dạng đã merge: `MinecraftDownloader` ở chế độ `VERIFY_AND_REPAIR` với JSON còn
   `inheritsFrom` sẽ gọi `findVersion()` → tải lại manifest phiên bản Mojang khi cache cục bộ quá 1 ngày,
   làm lần chơi offline thứ hai phụ thuộc mạng dù mọi file đã có đủ; dạng đã merge là version độc lập,
   không có điểm nghẽn đó (GameLauncher/VersionInfoParser vẫn xử lý được cả hai dạng, nhưng merge là
   đường Zalith tự dùng cho bản cài của mình).
5. **Nạp và chép cấu hình**: `VersionsManager.loadVersion(gameHome, loaderId)` rồi chép cấu hình launch từ
   bản vanilla sang (`javaRuntime`, `renderer`, `ramAllocation`, `serverIp`, `isolationType=DISABLE`,
   jvm/game args, driver, graphicsApi, customPath...) — bản loader vừa load sẽ có cấu hình mặc định
   (RAM tối thiểu 256 MB, renderer trống) nếu không chép, làm mất các giá trị Ellen đặt ở
   `ZalithGameEngine`. `LaunchConfig` mới dựng từ `Version` loader + account cũ; `downloadGameFiles`,
   `GameLauncher` và handler đều nhận bản hiệu lực này. Thư mục vanilla không bị sửa (chỉ đọc lúc merge).

Tái sử dụng khi đã cài: JSON loader được nhận diện là "đã merge xong" khi `id` đúng loader-id, không còn
`inheritsFrom` và libraries chứa đúng artifact loader (`net.fabricmc:fabric-loader:<ver>` /
`org.quiltmc:quilt-loader:<ver>`) — đạt điều kiện này thì bỏ qua tải/merge, kể cả khi API bản mới nhất
không gọi được (rơi xuống dự phòng (c) ở bước 1 rồi dùng lại tại chỗ). Hệ quả cần biết: mỗi lần bấm Chơi
khi có mạng và hồ sơ không chốt `loaderVersion`, app vẫn hỏi danh sách mới nhất một lần; nếu có bản loader
mới hơn cho cùng MC version thì sẽ cài thêm một thư mục loader mới (thư mục cũ không tự xoá).

### 3. `LaunchRequest.loaderVersion` (tuỳ chọn)

Thêm trường cuối cùng `loaderVersion: String = ""` vào `LaunchRequest` (đặt cuối để không phá các điểm gọi
positional hiện có), nối qua `LaunchPlan.loaderVersion` (trim) và hai extra của intent. Hồ sơ Ellen
(`PlayerProfile`) hiện **chưa có** trường lưu loaderVersion và cũng không có UI chọn loaderVersion nên
`HomeScreen`/`AppController` giữ nguyên — đường đang chạy thực tế là "bản mới nhất tương thích / bản đã cài"
ở bước 1 trên. Khi sau này có UI chọn bản loader, chỉ cần truyền trường này từ `HomeScreen`, không phải sửa engine.

### 4. Đồng bộ nội dung đã tải vào instance

Trước khi cài loader/launch, `GameActivity` chép nội dung Ellen đã tải thật về các thư mục của
`Version.getGameDir()`: `filesDir/mods/*.jar` → `<instance>/mods/`, `filesDir/resourcepacks/*` →
`<instance>/resourcepacks/`, `filesDir/shaderpacks/*` → `<instance>/shaderpacks/` (mục thư mục chỉ lấy
tầng trên cùng; mục là thư mục pack thì sao chép đệ quy). Kế hoạch chép là hàm thuần/hàm chỉ-đọc-trạng-thái
trong `ZalithMappings`: lõi `planContentCopies(candidates)` chỉ nhận danh sách `SyncCandidate` (nguồn, đích,
kích thước nguồn, kích thước đích hoặc null) và quyết định chép khi đích chưa có hoặc khác kích thước —
không chép đè file giống hệt, bỏ qua mọi file `.part`, và bỏ qua cặp nguồn-đích trùng cùng một file vật lý.
Lớp vỏ `planInstanceContentSync(sourceRoot, instanceDir)` thu thập ứng viên từ ba thư mục trên (kích thước
thư mục = tổng đệ quy) rồi gọi lõi thuần; cả hai đều test được trên JVM bằng thư mục tạm. Bộ chép thật nằm
ở `GameActivity.syncInstanceContent` (Dispatchers.IO, chạy trước launch): lỗi chép từng file chỉ ghi
`Logger.warning` và đi tiếp vì nội dung là phần cộng thêm, không chặn khởi chạy.

Điểm cần hiểu rõ: với bố cục hiện tại thư mục game của instance chính là `filesDir` (`isolationType=DISABLE`
do `ZalithGameEngine` đặt), nên nguồn và đích của đồng bộ trùng nhau và kế hoạch luôn rỗng — đây là bất biến
được kiểm tra cùng-đường-dẫn bảo vệ và có unit test riêng (`planInstanceContentSync(root, root)` rỗng),
không phải lỗi. Đồng bộ chỉ thực sự chép khi sau này instance tách khỏi `filesDir` (bật cách ly phiên bản
hoặc đặt gameDir riêng); giá trị hiện tại của nó là đảm bảo bất biến đó + sẵn sàng cho cấu hình instance riêng.

### 5. Hành vi khi loader cài không được / chưa hỗ trợ — không lặng lẽ chạy vanilla

Mọi thất bại trong chuỗi cài Fabric/Quilt (không lấy được phiên bản, tải JSON/completer lỗi, không đọc lại
được phiên bản loader...) đều ném `LoaderInstallException` với thông điệp tiếng Việt chỉ rõ loader/phiên bản
đã chọn và việc game **chưa** được khởi chạy; `prepare()` bắt riêng loại này, ghi `Logger.error`, hiện
thông điệp trên OSD (`statusText`) và một hộp thoại riêng "Không khởi chạy được với loader đã chọn"
(thay vì hộp thoại mã `-1` chung của lỗi chuẩn bị khác).

Forge/NeoForge **chưa được nối** ở Phase 4: mẫu completer của Fabric/Quilt không áp dụng được vì
`Download.ForgeLike` chỉ tải installer jar, còn cài đặt thật trong `Install.ForgeLike`/`Analyse.ForgeLike`
phải chạy installer bằng JVM tiến trình con (`GameJVMRunner`/`JvmService`, `runJvmRetryRuntimes`), phân tích
và chạy hàng loạt processor rồi mới merge — rủi ro cao trong tiến trình `:game` hiện tại. Thay vào đó hồ sơ
ghi `forge`/`neoforge` (kể cả hồ sơ mẫu "Nhẹ FPS" dựng sẵn trong `AppController`) nhận hộp thoại lỗi rõ
"chưa hỗ trợ tự cài forge/neoforge ở bản này..." và không vào game như vanilla. Loader lạ ngoài
fabric/quilt/forge/neoforge/vanilla cũng báo lỗi tương tự. Đây là thay đổi hành vi có chủ đích so với
Phase 2/3 (trước đây mọi loader đều lặng lẽ chạy vanilla): hồ sơ mẫu forge trước đây bấm Chơi là vào vanilla,
nay dừng lại với thông báo — người dùng cần đổi hồ sơ sang Fabric/Quilt/Vanilla.

### 6. Kiểm chứng đợt Phase 4

`GameEngineTest` giữ nguyên 7 test cũ và thêm 4 test mới (tên thư mục loader theo quy ước Zalith; chọn bản
Fabric ổn định đầu tiên / bản Quilt không-beta đầu tiên; hàm thuần đồng bộ chỉ chép file thiếu/khác kích
thước và bỏ qua `.part`/cùng-đường-dẫn; thu thập ứng viên từ thư mục tạm cho mods/resourcepacks/shaderpacks
kèm trường hợp đồng nhất nguồn-đích): **11 tests, 0 failures**. Lệnh chạy và kết quả ghi ở báo cáo đợt này
(khối `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "com.ellenjoe.launcher.GameEngineTest" :app:lintDebug`).
Chưa kiểm chứng trên máy thật: toàn bộ chuỗi tải loader từ mạng Fabric/Quilt, merge và launch có mod
(Máy thật + CI vẫn là nơi kiểm chứng `assembleDebug`/native như các phase trước).

---

## Phase 5 wiring (đã làm) — Forge/NeoForge cài thật trong GameActivity

Ngày làm: 15/12/2026 · Nền: commit `bbd95c1` (0.4.0 Phase 4 xanh trên GitHub). Phạm vi sửa:
`ui/GameActivity.kt`, `data/engine/ZalithMappings.kt`, `GameEngineTest.kt`, mục này — và **một vá
tối thiểu ở file chép từ Zalith** `game/download/jvm_server/JvmService.kt` (mục 3 dưới đây, có ghi rõ
theo yêu cầu). Không sửa bất kỳ file nào trong `game/download/game/forge/*` (đối chiếu với thư mục
giải nén gốc: bản trong app chỉ khác dòng import `R` từ Phase 1), không xoá `zalith-engine/`,
giữ nguyên header GPL mọi file đã đụng. Không commit/push.

### 1. Quy ước đặt tên thư mục loader — đối chiếu mã gốc cho ra kết quả khác gợi ý ban đầu

Gợi ý ban đầu là `forge-loader-<ver>-<mc>` / `neoforge-loader-...`, nhưng mã gốc trong thư mục giải
nén (`GameInstaller.kt` dòng 223–224 ở bản giải nén, trùng hệt bản đã chép vào app) quy định:
`File(tempGameVersionsDir, "forge-${it.versionName}")` và
`File(tempGameVersionsDir, "neoforge-${it.versionName}")`. Tức thư mục tạm của loader là
**`forge-<versionName>` / `neoforge-<versionName>` — không có hậu tố `-<mc>`** (số build Forge tự nó
đã đặc trưng cho một bản MC; `ForgeVersion.versionName`=vd `47.2.0`,
`NeoForgeVersion.versionName`=vd `21.1.77` cho hiện đại hoặc `47.1.99` đã rút prefix cho legacy
1.20.1). Ellen dùng đúng quy ước này làm cả thư mục tạm lẫn thư mục phiên bản cuối (như Phase 4 đã
làm với fabric): `ZalithMappings.loaderVersionDirName` mở rộng thêm hai nhánh này (test Phase 4 cũ
kỳ vọng `forge -> null` đã sửa lại). Regex `FORGE_REGEX` trong `VersionInfoUtils` (`<mc>-forge-<ver>`)
chỉ là để nhận diện id kiểu PCL xuất ra, không phải tên thư mục Zalith tự sinh.

### 2. Luồng cài (bản đồ GameInstaller gốc -> GameActivity, thích ứng thư mục như Phase 4)

Nhánh `forge`/`neoforge` trong `resolveEffectiveVersion()` nay gọi `installForgeLike()` thay cho
thông báo "chưa hỗ trợ" cũ. Chuỗi bước bám `GameInstaller.createForgeLikeTask` (dòng 628–696 bản chép):

1. **Chọn phiên bản installer** (`resolveForgeLikeVersionObject`): (a) bản hồ sơ ghim nếu có —
   tìm trong danh sách API theo `versionName` (NeoForge chấp nhận cả dạng raw `1.20.1-47.1.99`);
   không khớp thì tự dựng đối tượng từ bản ghim (Forge: category `installer`,
   fileVersion=versionName sau khi chuẩn hoá theo `normalizeForgePinnedVersion`; NeoForge:
   rawVersion dựng lại qua `neoForgeRawVersion`); (b) không ghim thì bản mới nhất tương thích từ API
   đã chép — `ForgeVersions.fetchForgeList(mc)` chọn bằng hàm thuần
   `pickLatestForgeInstallerVersion` (installer jar + recommended trước, rồi installer, rồi
   recommended bất kỳ; bỏ mục null/trống), `NeoForgeVersions.fetchNeoForgeList(gameVersion=mc)`
   chọn bằng `pickLatestNeoForgeInstallerVersion` (bỏ bản beta khi còn bản thường; toàn beta lấy
   bản đầu); API đã lọc đúng `inherit == mc` và sắp giảm dần theo số build ở phía nguồn;
   (c) API không gọi được: thư mục `forge-<ver>`/`neoforge-<ver>` đã cài+merge xong trên máy cho
   đúng MC (quét thư mục, JSON đạt điều kiện mục 4, lấy bản mới sửa nhất) — như dự phòng Fabric,
   ghi log warning, không bịa phiên bản; (d) không có nguồn nào thì ném lỗi rõ (mục 5).
2. **Tải installer**: `getForgeLikeDownloadTask(installer, obj)` vào
   `targetTempForgeLikeInstaller(PathManager.DIR_CACHE_GAME_DOWNLOADER)`
   (tức `<cache>/temp_game/.temp/forge_like_installer.jar` — đúng vị trí và cách đặt tên của bản gốc;
   `components/launcher/forge_installer.jar` trong assets **không** dùng ở đường này, đó là bootstrapper
   của HMCL dùng cho việc khác trong `LibPath`).
3. **Phân tích (chỉ bản mới: NeoForge mọi đời + Forge từ 1.13, theo `isNew` trong GameInstaller)**:
   `getForgeLikeAnalyseTask(downloader=BaseMinecraftDownloader(gameHome), targetTempInstaller=installer,
   removeFromDownload="${loaderName.lowercase()}-$processedInherit-$versionName"` — nguyên văn công
   thức gốc dòng 670 — `, tempMinecraftFolder=gameHome, sourceInherit=mc, processedInherit=...)`.
   Task này bung các thư viện đóng sẵn trong installer vào `<gameHome>/libraries`, tải mọi library
   còn thiếu và đặt lịch tải Mojang mappings (`client_mappings`) cho processor `DOWNLOAD_MOJMAPS`
   rồi tải tất cả. `processedInherit` tách theo `processedForgeInherit` (chỉ Forge versionName dạng
   `<mc>-<build>` mới khác inherit; khi khác, chính task gốc chép jar/json vanilla sang thư mục
   `versions/<processedInherit>/` — là bản chép, thư mục vanilla không bị sửa). Trước bước chạy
   processor, `ensureInstallerRuntimes()` giải nén thêm cả ba JRE 8/17/21 vì chuỗi thử của bản gốc
   cần cả ba (xem bước 4).
4. **Chạy installer**: `getForgeLikeInstallTask(isNew, ..., tempFolderName=loaderId,
   tempInstaller=installer, tempGameFolder=DIR_CACHE_GAME_DOWNLOADER, tempMinecraftDir=gameHome,
   inherit=processedInherit, logOutputHolder=MutableStateFlow mới)`. Bản mới theo đường HMCL trong
   `Install.ForgeLike`: trích `version.json` vào `versions/<loaderId>/<loaderId>.json`, trích các
   file mapping trong mục `data` của `install_profile.json`, rồi chạy từng processor: dựng
   classpath từ `<gameHome>/libraries`, bỏ qua processor đã có đầu ra đúng SHA-1, chạy phần còn
   lại **bằng JVM tiến trình con** qua `runJvmRetryRuntimes` -> `JvmService` (tiến trình `:jvm` đã
   khai báo trong manifest) -> `JvmLauncher`, thử JRE 8 rồi 17 rồi 21 khi thoát mã khác 0, và
   kiểm tra SHA-1 từng đầu ra sau khi chạy (sai checksum thì xoá file + ném lỗi). Processor
   `DOWNLOAD_MOJMAPS` bị bỏ qua ở bước chạy vì mappings đã tải ở bước 3. Bản cũ (Forge trước 1.13,
   `isLegacy`): `installOldForge` bung trực tiếp/bổ sung thư viện, không cần JVM. Cuối task gốc tự
   vá `-DignoreList=${primary_jar_name}` cho bootstraplauncher >= 0.1.17 (`progressIgnoreList`).
   `logOutputHolder` chỉ là hộp hứng log của JVM con để giữ nguyên chữ ký API của bản gốc (log vẫn
   nằm ở file `latest_process.log` như cũ); Ellen chưa hiển thị log processor trên UI.
5. **Merge JSON**: `mergeGameJson(GameDownloadInfo(mc, loaderId, forge=/neoforge=obj),
   outputFolder=loaderDir, clientFolder=vanilla.getVersionPath(), forgeFolder=/neoForgeFolder=loaderDir)`
   gộp JSON loader với vanilla thành `<loaderId>.json` độc lập + chép client jar vanilla
   (thư mục vanilla chỉ đọc) — đúng trạng thái cuối của `createGameInstalledTask`. Sau đó nạp lại
   bằng `VersionsManager.loadVersion` và chép cấu hình launch từ bản vanilla như Phase 4
   (dùng lại `copyVersionConfig`); các bước tải assets/verify và dựng GameLauncher vẫn dùng chung
   luồng sẵn có với phiên bản hiệu lực mới.

### 3. Vá bắt buộc trong bản chép: khởi tạo tiến trình `:jvm` trong `JvmService.onCreate`

Đây là điểm tắc thật sự, tìm thấy khi đối chiếu bản gốc: ở Zalith gốc, `ZLApplication.onCreate`
(Application chạy trong **mọi** tiến trình, gồm `:jvm`) gọi `GlobalContext = ...`,
`TLSSecurity.install()`, `refreshContext(this)` (= `PathManager.refreshPaths`) và
`Logger.initialize(this)` trước mọi việc khác. Ellen không có lớp Application (shim Phase 1 chỉ giữ
hằng `DEVICE_ARCHITECTURE`), nên tiến trình `:jvm` do `JvmService` mở ra **chưa từng khởi tạo**
`PathManager`/`GlobalContext`: `LATEST_PROCESS_LOG_FILE` (đọc `PathManager.DIR_FILES_EXTERNAL`)
và `GamePathManager` (đọc `DIR_FILES_EXTERNAL` ngay khi khởi tạo tĩnh) sẽ ném
`UninitializedPropertyAccessException`, JVM processor luôn thoát mã 1 và mọi bản Forge/NeoForge mới
đều cài thất bại dù tải đúng. (Đây cũng là nơi từ khoá Fishnet trong gợi ý ban đầu xuất phát:
`ZLApplication.onCreate` gốc có gọi `Fishnet.init(...)` cho nhật ký native — nhưng toàn cây đã chép
vào app không tham chiếu `Fishnet` ở đâu trong `game/download/**`, `game/launch/**` hay
`jvm_server/**` (đã tìm kiếm cả thư mục giải nén gốc: không có trong đường installer), và bản Ellen
đã chơi vanilla/Fabric không có thư viện này nên nó không phải mảnh thiếu cho installer; mảnh
thiếu thật là phần khởi tạo nền của `ZLApplication.onCreate` như trên.)

Vá tối thiểu (20 dòng, giữ nguyên header GPL, có comment ghi rõ lý do trong file):
thêm `onCreate()` vào `JvmService` tự gọi đúng tập lệnh Ellen đang dùng ở `GameActivity.onCreate`
tiến trình `:game` — `GlobalContext`, `refreshContext`, `TLSSecurity.install()`,
`Logger.initialize`, thêm `NotificationManager.initManager` để kênh thông báo foreground của
`:jvm` tồn tại ngay cả khi service này là điểm chạm đầu tiên của tiến trình. Không đổi hành vi
nào khác của `JvmService`/`GameJVMRunner`/`Install.ForgeLike`. Lưu ý tiến trình gọi vẫn là
`:game` (Ellen cài loader trong `GameActivity.prepare()`): mã gốc chờ các tiến trình `:jvm`/`:game`
khác thoát trước khi chạy (`waitForJvmExclusiveProcessesStopped`) nhưng đã loại trừ pid của chính
tiến trình đang chạy, nên gọi từ `:game` hợp lệ — chỉ các tiến trình `:jvm` của processor trước
mới bị chờ đợi/thu hồi, đúng thiết kế gốc.

### 4. Nhận diện bản đã merge để chơi offline các lần sau

JSON `<loaderId>.json` được coi là "đã cài xong" khi đạt đồng thời (hàm thuần
`ZalithMappings.isMergedForgeLikeVersion`, đã test): `id` khớp tên thư mục, không còn
`inheritsFrom`, mục `launchFor` ghi đúng bản Minecraft, và `libraries` chứa thư viện chính của
loader (`net.minecraftforge:forge:`/`fmlloader:` với Forge;
`net.neoforged:neoforge:`/`net.neoforged:forge:`/`net.neoforged.fancymodloader:loader:` với
NeoForge — cùng dấu hiệu `VersionInfoUtils.detectModLoaders` dùng). Đạt điều kiện thì bỏ qua toàn
bộ tải installer/phân tích/processor/merge và nạp thẳng bản đó (dùng lại khi mất mạng), thư mục
vanilla vẫn nguyên vẹn. Thư mục còn dở (JSON của installer chưa merge) không đạt điều kiện nên
lần chơi sau tự cài lại từ đầu ngay trên thư mục đó (processor đã có đầu ra đúng SHA-1 được bỏ
qua ở bước chạy như thiết kế gốc). Hệ quả như Phase 4: khi có mạng và hồ sơ không ghim
`loaderVersion`, mỗi lần bấm Chơi vẫn hỏi danh sách mới nhất một lần; có bản mới hơn thì cài thêm
thư mục loader mới (thư mục cũ không tự xoá).

### 5. Hành vi khi thất bại — không launch nhầm vanilla/Fabric

Mọi thất bại trong chuỗi trên (không lấy được danh sách và không có bản đã cài, tải
installer/thư viện lỗi, JVM processor thoát mã khác 0 sau cả ba JRE -> `JvmCrashException`,
sai checksum đầu ra, thiếu JSON sau khi chạy installer, không đọc lại được phiên bản...) đều được
bọc thành `LoaderInstallException` với thông điệp tiếng Việt ghi rõ loader/phiên bản/MC và việc
game **chưa** được khởi chạy; `prepare()` bắt riêng loại này, ghi `Logger.error`, hiện OSD và hộp
thoại "Không khởi chạy được với loader đã chọn" như Phase 4 — không có đường rơi xuống vanilla.
Hồ sơ ghi loader lạ (ngoài fabric/quilt/forge/neoforge/vanilla) vẫn báo lỗi tương tự.
`LaunchRequest.loaderVersion` (ghim phiên bản, Phase 4) dùng luôn cho forge/neoforge theo cách
như mục 2.1; hiện chưa có UI/hồ sơ nào đặt trường này cho các loader mới nên đường chạy thực tế là
"bản mới nhất tương thích / bản đã cài".

### 6. Kiểm chứng đợt Phase 5

`./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "com.ellenjoe.launcher.GameEngineTest"
--tests "com.ellenjoe.launcher.ModelsTest" --tests "com.ellenjoe.launcher.NativeCoreFallbackTest"
:app:lintDebug` — **BUILD SUCCESSFUL** trên máy làm việc này. `GameEngineTest`: 17 tests, 0 failures
(11 test cũ giữ nguyên trừ kỳ vọng tên thư mục forge đổi theo mục 1; thêm 6 test thuần mới: tách
phiên bản từ tên thư mục `forge-<ver>`/`neoforge-<ver>`; chọn installer Forge từ danh sách mẫu có
mục null/trống/universal/recommended; chọn NeoForge bỏ beta+null; chuẩn hoá pinned +
`processedInherit` đúng logic `createForgeLikeTask`; dựng rawVersion legacy 1.20.1; nhận diện bản
đã merge gồm các trường hợp còn `inheritsFrom`/sai LaunchFor/sai id/thiếu thư viện loader).
`ModelsTest` 4 + `NativeCoreFallbackTest` 3 tests đều đạt; `lintDebug` 0 error (chỉ warning cũ/tồn).
Tất cả test mới thuần JVM, không cần mạng/Android. Không chạy `assembleDebug` native ở máy này
(thiếu `/bin/bash` cho script NDK 25 như các phase trước — CI Ubuntu là nơi kiểm chứng).

**Chưa kiểm chứng trên máy thật (rủi ro còn lại khi chạy thật):** chuỗi tải installer Forge/NeoForge
từ mạng, chạy các processor thật qua tiến trình `:jvm` (đặc biệt các processor cần Java 17/21 bị
thử trượt ở JRE 8 trước — đúng hành vi gốc, chỉ tốn thời gian) và launch có mod. Các điểm cần soi
khi chạy thật lần đầu: thứ tự tải mappings so với processor `DOWNLOAD_MOJMAPS` ở bản NeoForge
hiện đại; bản Forge legacy khác 1.12.2/1.7.10 đi đường universal/client khi API không có installer
jar (task gốc sẽ xử lý/báo lỗi tuỳ nội dung zip); thư mục `versions/<processedInherit>/` bản chép
vanilla sinh ra khi infer khác MC gốc được giữ lại sau khi cài; `JvmLauncher.chdir()` trong `:jvm`
trỏ về thư mục game mặc định của `GamePathManager` (processor dùng đường dẫn tuyệt đối từ tham số
nên không phụ thuộc cwd, nhưng cần xác nhận trên máy thật); mỗi processor chờ tối đa 15 phút trong
`GameJVMRunner` nếu `:jvm` không gửi được mã thoát (OST/hộp thoại giữ nguyên như thiết kế gốc nếu
điều này xảy ra).

---

## Phase 6 wiring (đã làm) — Đăng nhập Microsoft device-code + chơi online bằng tài khoản bản quyền

Ngày làm: 15/12/2026 · Nền: commit `9f9d78d` (0.4.0 Phase 5 xanh trên GitHub). Phạm vi sửa đúng danh sách
được giao: `ui/screens/AccountScreen.kt`, `data/engine/ZalithGameEngine.kt` + `ZalithMappings.kt` (phần
dựng account), `ui/AppController.kt` (chỉ thêm state/hàm đăng nhập), `BuildKeys.kt` (shim), và
`GameEngineTest.kt`; mục này. **Không** sửa `game/account/microsoft/**` (logic gốc giữ nguyên từng dòng),
không sửa `SettingsStore.kt` (không cần — lý do ở mục 3), không sửa `GameActivity`/`HomeScreen`, không xoá
`zalith-engine/`, giữ nguyên header GPL mọi file đã đụng. Không commit/push.

### 1. Client ID: đổi shim `BuildKeys.OAUTH_CLIENT_ID` thành `var` thay vì thêm tham số vào authenticator

`MicrosoftAuthenticator.kt` đã chép đọc `BuildKeys.OAUTH_CLIENT_ID` ở đúng ba chỗ: xin device code
(dòng 96), polling đổi token (dòng 141) và refresh token qua `login.live.com` (dòng 286). Hai phương án:

- **Thêm tham số `clientId`** vào `fetchDeviceCodeResponse`/`getTokenResponse`/`microsoftAuthAsync`:
  phải sửa chữ ký 4 hàm (kể cả `refreshAccessToken` private) và mọi điểm gọi trong bản chép khác
  (`AccountUtils.microsoftLogin`/`microsoftRefresh`) — xâm lấn mã chép nhiều nhất.
- **Đổi shim thành `@Volatile var`** (đã chọn): một dòng ở `BuildKeys.kt`, tầng Ellen đặt giá trị từ
  `settings.microsoftClientId` trước mỗi lần gọi (`AppController.startMicrosoftLogin`, lúc khởi tạo
  controller, và `ZalithGameEngine.launch` trước cả đường refresh). Logic authenticator không đổi một
  dòng; các điểm gọi `BuildKeys` khác (Java `CallbackBridge` đọc `LAUNCHER_IDENTIFIER`) không bị ảnh hưởng.

Device-code là public-client flow: chỉ cần `client_id`, **không có client secret nào** trong app hay repo.
Người dùng tạo Azure app registration loại tài khoản Consumers, bật public client flows, dán Client ID
vào ô sẵn có ở màn Tài khoản — không cần redirect URI như luồng authorization_code cũ.

### 2. Luồng đăng nhập trong AccountScreen + polling

Luồng cũ (mở trình duyệt `authorization_code` rồi bỏ ngỏ) được thay bằng đúng device-code flow của
`AccountUtils.microsoftLogin` gốc, rút gọn vào `AppController` (job IO trong scope của controller):

1. `startMicrosoftLogin(clientId)`: lưu Client ID vào settings, trống thì FAILED với hướng dẫn tạo Azure app.
2. Trạng thái `FETCHING_CODE`: `fetchDeviceCodeResponse(coroutineContext)` xin mã từ
   `login.microsoftonline.com/consumers/oauth2/v2.0/devicecode` (scope `XboxLive.signin offline_access
   openid profile email` như bản gốc).
3. Trạng thái `WAITING_APPROVAL`: màn hình hiện `userCode` cỡ lớn (chọn/sao chép được) + `verificationUrl`
   + số phút hết hạn (`expiresIn`), nút **Sao chép mã** (clipboard), nút **Mở trang Microsoft**
   (`ACTION_VIEW` verificationUrl) và nút **Huỷ đăng nhập**. Polling nằm trong `getTokenResponse` đã chép:
   đúng `interval` của device code, tự tăng interval khi `slow_down`, chịu tối đa 5 lỗi mạng liên tiếp rồi
   bỏ, hết `expiresIn` thì timeout — `checkCancelled` luôn `false` (người dùng ở lại trong app; huỷ qua job).
4. Trạng thái `AUTHENTICATING`: `microsoftAuthAsync(AuthType.Access, refreshToken, accessToken)` với
   callback `AsyncStatus` dịch từng bước sang tiếng Việt (Xbox Live → XSTS → Minecraft Services → kiểm
   tra sở hữu game → lấy hồ sơ). Tải skin/cape qua `downloadYggdrasil()` như luồng gốc nhưng là
   best-effort: lỗi ở bước trang trí không chặn đăng nhập.
5. Thành công: lưu hồ sơ (mục 3), `accountMode="Microsoft"`, màn hình hiện tên Minecraft + UUID
   (định dạng gạch cho dễ đọc) và nút **Đăng xuất Microsoft**.

Job chạy trên `Dispatchers.IO`; dừng khi bấm Huỷ (`cancelMicrosoftLogin`) hoặc **rời màn Tài khoản**
(`DisposableEffect.onDispose` trong `AccountScreen` huỷ job) — polling trong `getTokenResponse` kiểm tra
`ensureActive()` từng vòng và `delay(interval)` huỷ được; các bước HTTP còn lại dừng ở điểm kiểm tra job
kế tiếp (OkHttp đang thực thi không ngắt giữa chừng, đúng thiết kế gốc). Bấm Android Home (app nền) không
dispose màn hình nên polling chạy tiếp tới khi được duyệt hoặc mã hết hạn.

Lỗi được dịch thành câu dễ hiểu (`microsoftFailureMessage` trong `AppController`, dựa trên
`LoginError`/`LoginFailureReason` có sẵn của Zalith): từ chối duyệt, mã hết hạn/sai, phiên hết hạn cần
đăng nhập lại, chưa sở hữu Minecraft (`GameNotOwned`), chưa có hồ sơ Minecraft/Xbox, tài khoản bị khoá,
bị giới hạn tần suất, các trạng thái Xbox (cấm/hạn chế/chưa chấp nhận điều khoản/không khả dụng vùng/
xác minh tuổi/tài khoản trẻ em), lỗi mạng (timeout khi chờ duyệt sẽ nói rõ "mã hết hạn — xin mã mới").
Mọi lỗi đều có nút Đăng nhập lại; UI/log chỉ nhận **mã lỗi/kiểu lỗi và tên tài khoản** — không bao giờ
nhận token hay nguyên văn exception.

### 3. Lưu token/hồ sơ: Room qua `AccountsManager` của Zalith (khởi tạo được ở tiến trình chính)

Đã đối chiếu `ZLApplication.onCreate` gốc (bản giải nén): `GlobalContext` + `TLSSecurity.install()` +
`refreshContext` (= `PathManager.refreshPaths`) + `MMKV.initialize` + `Logger.initialize`, rồi
`AccountsManager.initialize(this)` trong `initializeData()`. Ellen thay bằng đúng tập lệnh tối thiểu đó
trong `ensureZalithMainProcessInit` (top-level dùng chung ở `ZalithGameEngine.kt`, gọi từ cả engine lẫn
`AppController`): bỏ MMKV vì shim `setting/*` Phase 1 vốn in-memory. Hệ quả cần biết: `MiscSettings.
currentAccount` của shim **không bền qua restart app** — nhưng Ellen không dùng `currentAccountFlow`:
controller và engine luôn đọc thẳng `AppDatabase.getInstance(context).accountDao()`, lọc
`accountType = Microsoft` rồi chọn hồ sơ `expiresAt` lớn nhất (`ZalithMappings.pickStoredMicrosoftAccount`).
Vì vậy Room dùng được thật mà không cần `ZLApplication` đầy đủ, và `SettingsStore.kt` không phải đụng gì
(token **không** vào `settings_json_v1`, không vào file log/UI/profile JSON nào).

Lưu như Zalith gốc: `Account` do `createAccount` của authenticator dựng (tên/`profileId` từ
`PlayerProfile`, `accessToken` Minecraft + `expiresAt`, `clientToken` suy từ tên launcher, `refreshToken`,
`xUid`, `skinModelType`) được `AccountsManager.suspendSaveAccount` ghi vào Room `launcher_data.db` bảng
`accounts` (REPLACE theo `uniqueUUID`). Trước khi lưu có tra `getAccountByProfileId`: nếu Room đã có hồ sơ
Microsoft cùng `profileId` mà `uniqueUUID` khác (danh sách trong RAM của `AccountsManager` chưa kịp nạp
lúc `createAccount` tra cứu) thì tái dùng `uniqueUUID` cũ để không nhân đôi hồ sơ. Đăng xuất = xoá mọi
hàng Microsoft khỏi Room + xoá file skin/cape theo `uniqueUUID` + `accountMode="Offline"`.

**Giới hạn bảo mật (ghi rõ):** access/refresh token nằm dạng plaintext trong SQLite riêng của app
(`databases/launcher_data.db`), không mã hoá at-rest (không EncryptedSharedPreferences/Keystore) — đúng
mô hình Zalith gốc. Máy đã root hoặc trích được dữ liệu app thì lộ token (token Minecraft sống ~24h,
refresh token sống lâu hơn và tự đổi mới được). Ngoài ra manifest hiện đặt `allowBackup="true"` nên DB
có thể bị cuốn vào Auto Backup — đợt sau nên loại `launcher_data.db` khỏi backup rules (manifest nằm
ngoài phạm vi được sửa đợt này). Bù lại: token không xuất hiện trong settings chung, log Ellen, log
Zalith của tầng Ellen (chỉ class lỗi + tên tài khoản), `toString()` của các data class snapshot đã che
token, hay bất kỳ file hồ sơ game nào; bản thân game chỉ nhận token qua tham số khởi chạy trong RAM của
tiến trình `:game` như mọi launcher.

### 4. Đấu vào game: `ZalithGameEngine` dựng Account Microsoft (hoặc rơi về LOCAL)

`HomeScreen` giữ nguyên (chỉ truyền `offlineName` trong `LaunchRequest` như cũ, ngoài phạm vi sửa):
engine tự đọc `SettingsStore` trong `launch()` để lấy `accountMode` + `microsoftClientId` (đặt lại
`BuildKeys.OAUTH_CLIENT_ID` tại đây trước mọi đường refresh). Thuật toán `buildLaunchAccount`:

1. Chế độ không phải Microsoft → LOCAL như trước Phase 6, không chạm DB.
2. Chế độ Microsoft → đọc hồ sơ Microsoft mới nhất từ Room (IO, `withTimeoutOrNull(3s)`), kiểm tra bằng
   hàm thuần `ZalithMappings.usableMicrosoftAccount`: tên `[A-Za-z0-9_]{3,16}`, `profileId` đúng dạng
   32-hex/UUID gạch, access token thật (không rỗng/`0`/`NULL`), `expiresAt > now + 60s`.
3. Còn hạn → dựng `Account` kiểu Microsoft để mở game: `accountType = AccountType.MICROSOFT.tag` ("Microsoft"),
   `uniqueUUID` giữ nguyên của hồ sơ đã lưu (thư mục skin khớp), `profileId` không dấu gạch,
   `accessToken`/`expiresAt`/`clientToken`/`refreshToken`/`xUid`/`skinModelType` đúng hồ sơ. Qua
   `LaunchConfig` (Parcelable) sang tiến trình `:game` như cũ; phía game không đổi một dòng:
   `LaunchArgs.getMinecraftClientArgs()` đặt `auth_access_token = account.accessToken`,
   `auth_uuid = profileId` bỏ gạch, `user_type = "msa"` (cố định ở bản gốc), và tài khoản Microsoft
   không đi qua authlib-injector/offline-server như tài khoản Local có skin.
4. Hết hạn/sát hạn nhưng còn refresh token + Client ID → thử làm mới **một lần** bằng đúng chuỗi đã chép
   `microsoftAuthAsync(AuthType.Refresh, ...)` (`runBlocking` IO, `withTimeoutOrNull(15s)` vì hợp đồng
   `launch()` là đồng bộ sẵn có từ Phase 2 — đánh đổi: lần bấm Chơi đầu tiên sau khi token hết hạn
   (thường ~24h/lần) có thể thấy nút Chơi đứng vài giây; mạng tốt thường xong trong 1–3 giây), lưu kết
   quả mới lại Room rồi dùng. Thất bại/timeout → bỏ qua, không xoá hồ sơ đã lưu.
5. Mọi trường hợp còn lại (chưa đăng nhập, chưa có Client ID, refresh hỏng, DB lỗi) → LOCAL offline đúng
   như trước Phase 6 (token `"0"`, UUID `OfflinePlayer:<tên>`) kèm `Logger.warning` chỉ ghi tên tài
   khoản + loại lỗi. Lưu tên offline ở màn Tài khoản đặt `accountMode="Offline"` nên game chơi offline
   ngay cả khi đã có hồ sơ Microsoft đã lưu.

Hai lưu ý hành vi kế thừa từ bản gốc, không đổi đợt này: `GameActivity` không tự refresh/validate tài
khoản (nó không dùng `GameLaunchFlow` như VMActivity gốc) — việc làm mới nằm ở tiến trình chính lúc
`launch()` như trên; và cờ `Version.offlineAccountLogin` (mặc định `false`, Ellen không đặt `true` ở
đâu) nếu bị bật sẽ khiến `GameLauncher` ép tài khoản thành LOCAL trước khi dựng args.

### 5. Hàm thuần + unit test

`ZalithMappings` thêm (thuần JVM, không Android API): `StoredMicrosoftAccount`/`ResolvedLaunchAccount`
(`toString()` che token), `microsoftAccountFromAuth` (dựng từ tên + profileId + `expires_in`),
`pickStoredMicrosoftAccount` (mới nhất theo `expiresAt`), `usableMicrosoftAccount` +
`resolveLaunchAccount` (Microsoft hợp lệ thắng, còn lại LOCAL), `isMicrosoftAccountMode`, và hai hằng
tag khóa với `AccountType` của Zalith. `GameEngineTest` thêm 4 test (tổng 21): dựng hồ sơ từ
`PlayerProfile` JSON mẫu của Minecraft Services + kiểm `toString()` không lộ token; từ chối token
hết hạn/sát hạn/giả, `profileId`/tên sai định dạng, sai chế độ; `resolveLaunchAccount` chọn Microsoft
khi còn hạn và LOCAL khi hết hạn/không có hồ sơ/chế độ Offline (khóa với `AccountType.MICROSOFT.tag` /
`LOCAL.tag`); chọn hồ sơ mới nhất.

### 6. Kiểm chứng đợt Phase 6

`./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "com.ellenjoe.launcher.GameEngineTest"
--tests "com.ellenjoe.launcher.ModelsTest" --tests "com.ellenjoe.launcher.NativeCoreFallbackTest"
:app:lintDebug` — **BUILD SUCCESSFUL** trên máy làm việc này: `GameEngineTest` 21 tests + `ModelsTest` 4
+ `NativeCoreFallbackTest` 3 đều 0 failures; `lintDebug` 0 error (90 warning tồn đọng như các phase trước).

**Chưa kiểm chứng được trên máy này (điểm tắc nghiệm thu thật):** toàn bộ luồng Microsoft thật — xin
mã/duyệt trên thiết bị thật, chuỗi XBL→XSTS→Minecraft, vào máy chủ premium bằng token thật, refresh khi
token hết hạn thật, và đăng xuất/đăng nhập lại trên máy thật — vì máy kiểm chứng không có Client ID thật
của người dùng. Cần một Azure app registration (Consumers + public client flows) để nghiệm thu; ngoài
ra không phát hiện blocker nào trong code ở phạm vi được giao. Nhãn nhỏ còn sót ngoài phạm vi sửa:
header của `EllenApp` vẫn hiện `offlineName` dù `accountMode="Microsoft"` (chỉ là nhãn hiển thị,
`GameActivity`/`HomeScreen`/`EllenApp` không thuộc danh sách được sửa đợt này); `assembleDebug` native
vẫn chỉ kiểm chứng được trên CI như các phase trước.

---

## Phase 7 wiring (đã làm) — Ghim loader theo hồ sơ, tiến độ tải trên OSD, overlay theo cài đặt đã lưu

Ngày làm: 15/12/2026 · Nền: commit `318421b` (0.4.0 Phase 6 xanh trên GitHub). Phạm vi sửa đúng danh sách
được giao: `data/Models.kt`, `data/engine/GameEngine.kt` + `ZalithMappings.kt` + `ZalithGameEngine.kt`,
`ui/AppController.kt` (chỉ phần hồ sơ), `ui/screens/VersionsScreen.kt` (chỉ thẻ hồ sơ + dialog tạo hồ sơ),
`ui/GameActivity.kt`, `GameEngineTest.kt` + `ModelsTest.kt`, mục này. **Không** sửa `HomeScreen.kt`
(nút Chơi giữ nguyên điểm gọi cũ — lý do ở mục 1), không sửa `zalith-engine/` hay mã lõi Zalith đã chép,
giữ nguyên header GPL mọi file đã đụng. Không commit/push.

### 1. Ghim phiên bản loader theo hồ sơ (`PlayerProfile.loaderVersion`)

- `PlayerProfile` thêm trường cuối `loaderVersion: String = ""` (đặt cuối để không phá các điểm dựng
  hồ sơ theo vị trí). Lưu bền trong JSON hồ sơ bằng encode/decode **thuần JVM** ở `Models.kt`
  (`encodePlayerProfiles`/`decodePlayerProfiles`, kotlinx.serialization với DTO mặc định từng trường):
  `AppController.loadProfiles/saveProfiles` chuyển sang dùng hai hàm này (bỏ org.json ở riêng phần hồ sơ),
  tên prefs/khoá gom về `PlayerProfileStore`. **Tương thích ngược:** JSON cũ thiếu `loaderVersion` (hay
  thiếu trường khác) đọc ra mặc định tương ứng — thiếu `loaderVersion` nghĩa là rỗng = "mới nhất", đúng
  hành vi trước Phase 7. `saveCurrentIntoSelectedProfile` dùng `copy()` nên bản ghim được giữ nguyên.
- `createProfile(name, version, loader, loaderVersion = "")`: tham số mới đặt cuối với mặc định rỗng,
  các điểm gọi cũ không đổi; giá trị được trim, rỗng = mới nhất. UI: dialog tạo hồ sơ ở `VersionsScreen`
  thêm ô tuỳ chọn **“Phiên bản loader (để trống = mới nhất)”**; thẻ hồ sơ hiện thêm `= <loaderVersion>`
  ngay sau tên loader khi đã ghim (vd `FABRIC = 0.16.14`). Không thêm màn hình mới.
- Đường truyền xuống game: `HomeScreen` (ngoài phạm vi sửa) dựng `LaunchRequest(loader = profile.loader)`
  nhưng chưa truyền `loaderVersion`. Theo đúng mẫu Phase 6 (engine tự đọc `SettingsStore` vì HomeScreen
  chỉ truyền `offlineName`), `ZalithGameEngine.launch()` khi `request.loaderVersion` trống sẽ tra kho hồ sơ
  đã lưu theo `profileName`, rồi hàm thuần `ZalithMappings.resolvePinnedLoaderVersion` quyết định:
  request đã ghim thì thắng; trống thì lấy bản ghim của hồ sơ **chỉ khi loader trùng** (tránh ghim nhầm
  loader cho hồ sơ cùng tên khác loader); còn lại rỗng. Kết quả vào `LaunchPlan.loaderVersion` rồi intent
  như Phase 4/5. Ở `GameActivity` đường ghim đã có sẵn từ Phase 4/5 và giữ nguyên: Fabric/Quilt dùng
  `requestedLoaderVersion.trim().ifBlank { fetchLatest… }` (có dự phòng bản đã cài khi mất mạng),
  Forge/NeoForge chọn trong `resolveForgeLikeVersionObject` (bản ghim tìm trong danh sách API, không khớp
  thì tự dựng đối tượng từ bản ghim; không có thì mới nhất/đã cài). Rỗng ở mọi tầng đều nghĩa là “mới nhất
  tương thích”, không đổi hành vi cũ.
- **Cách người dùng ghim đúng số phiên bản:** lấy ở trang tải chính thức của loader — Fabric:
  fabricmc.net (trang tải Fabric Loader, chọn dòng phiên bản loader vd `0.16.14` cho MC tương ứng);
  Quilt: quiltmc.org; Forge: files.minecraftforge.net (phần **versionName** của bản installer cho đúng MC,
  vd MC 1.20.1 thì `47.2.0` — dạng đầy đủ `1.20.1-47.2.0` cũng được chấp nhận nhờ
  `normalizeForgePinnedVersion`); NeoForge: neoforged.net (vd `21.1.77` cho MC 1.21.1; riêng đời legacy
  1.20.1 là dạng đã rút prefix như `47.1.99`, mã tự dựng lại rawVersion). Cách khác hoàn toàn nội bộ:
  chơi một lần để trống rồi mở thư mục `versions/` của app (trong `files/` của ứng dụng) — tên thư mục
  loader cho sẵn số đã cài: `fabric-loader-<ver>-<mc>`, `quilt-loader-<ver>-<mc>`, `forge-<ver>`,
  `neoforge-<ver>`; chép phần `<ver>` vào ô ghim của hồ sơ là lần sau dùng đúng bản đó (và chơi offline
  được vì thư mục đã cài+merge sẵn). Ghim một bản không tồn tại cho MC đã chọn thì bước cài loader báo
  lỗi rõ như Phase 4/5, không lặng lẽ rơi xuống vanilla/bản khác.

### 2. Tiến độ tải trên OSD trong `GameActivity`

Đối chiếu mã đã chép cho thấy mọi bước tải/cài đều là một `com.movtery.zalithlauncher.coroutine.Task`
phơi `StateFlow`: `progress` (-1 = không xác định, 0..1), `message` (`AndroidStringText?`) và
`rateBytesPerSec`. `runZalithTask()` (điểm chạy chung của tải game + cài mọi loader) nay thu thập ba flow
này song song với `TaskFlowExecutor`, giải mã message bằng `toAndroidString(context)` có sẵn và hiện lên
OSD qua hàm thuần `ZalithMappings.formatDownloadProgress` (tiêu đề bước • thông điệp task • phần trăm •
tốc độ, cắt thông điệp dài) cộng thêm thanh tiến độ ngang xác định khi `progress >= 0`; không xác định
giữ vòng xoay như cũ. Lỗi vẫn dừng ở game đúng như trước (collector bị huỷ trong `finally`, lỗi ném cho
`prepare()` hiện hộp thoại).

Các bước **nối được** với dữ liệu thật: tải/kiểm tra game (`MinecraftDownloader` + `TaskBatch`:
progress theo byte/số file, message “đang tải X/Y file …”, tốc độ), bổ sung thư viện Fabric/Quilt
(`Completer.FabricLike` qua `GameLibDownloader`/`runBatchDownloads` — cùng cơ chế), phân tích installer
Forge/NeoForge (progress theo mốc 0.2/0.4/0.8/1.0 của task gốc), cài Forge/NeoForge (các mốc progress
của `Install.ForgeLike`), tải installer Forge (chỉ tốc độ — task gốc chỉ gọi `updateSpeed`).

Các bước **chưa nối được tiến độ chi tiết và vì sao** (OSD giữ dòng trạng thái theo tên bước như trước,
không bịa số giả): (a) tải JSON loader Fabric/Quilt (`Download.FabricLike`) — bản chép chỉ fetch chuỗi rồi
ghi file, không gọi `updateProgress`/`updateMessage` lần nào; (b) giải nén components/JRE/JNA ở đầu
`prepare()` — chạy `InstallableItem.run()` trực tiếp chứ không qua `Task`, không có callback tiến độ;
(c) lấy danh sách bản mới nhất (`FabricVersions`/`QuiltVersions`/`ForgeVersions`/`NeoForgeVersions`) —
là lệnh gọi mạng đồng bộ, không có tiến độ; (d) `mergeGameJson` — thao tác file cục bộ tức thì, không có
callback. Muốn chi tiết hơn cho (a)/(b) phải sửa mã lõi đã chép (ngoài phạm vi) hoặc tự chế flow mới
(đề bài cấm), nên đợt này dừng ở dữ liệu task có sẵn.

### 3. Overlay cảm ứng theo cài đặt đã lưu

Trước Phase 7, `TouchOverlay` tự vẽ trong `GameActivity` đọc `ctlSize/ctlOpacity/joySide/showJoystick/
showCtlButtons` (và các setting khác) từ `SettingsStore` **trong tiến trình `:game`** — SharedPreferences
đa tiến trình có thể đọc phải giá trị cũ ngay sau khi người dùng vừa đổi ở Cài đặt rồi bấm Chơi (đã ghi
nhận ở audit Phase 3 mục 3.6). Phase 7 đổi đường truyền: `LaunchRequest` thêm năm trường nullable
`ctlSize/ctlOpacity/joySide/showJoystick/showCtlButtons` (null = tầng gọi không truyền, đúng mẫu
`offlineUuid` sẵn có); `ZalithGameEngine` điền null từ `AppSettings` đã lưu (đọc một lần ở tiến trình
chính như Phase 6), `ZalithMappings.buildPlan` chuẩn hoá/kẹp biên (kích thước 24..200, độ đậm 10..100,
`joySide` về `right`/`left`, mặc định khớp `AppSettings`: 58/100/left/true/true) thành `LaunchPlan`, rồi
`GameActivity.createIntent` đưa qua intent extras. `GameActivity` đọc extras trong `onCreate` và
`TouchOverlay` dùng các giá trị đó; thiếu extra (điểm gọi cũ không truyền) thì rơi về `SettingsStore` như
trước. Hệ quả: chỉnh ở **Cài đặt → Điều khiển** là có tác dụng trong lần chơi kế tiếp, không phụ thuộc
độ tươi của SharedPreferences đa tiến trình. Không làm editor kéo thả mới; `touchSensitivity`/gamepad
giữ nguyên đường cũ (ngoài danh sách đợt này).

### 4. Kiểm chứng đợt Phase 7

`ModelsTest` thêm 3 test thuần JVM: round-trip hồ sơ có ghim + tên có dấu ngoặc kép, JSON cũ trước Phase 7
thiếu `loaderVersion` -> rỗng và thiếu trường khác -> mặc định cũ, JSON rác/trống -> danh sách rỗng.
`GameEngineTest` thêm 3 test: `resolvePinnedLoaderVersion` (ghim ở request thắng, ghim hồ sơ khi trùng
loader, không ghim nhầm khi lệch loader/thiếu hồ sơ), `buildPlan` phân giải overlay (mặc định khớp
AppSettings, giá trị truyền thắng, kẹp biên/chuẩn hoá joySide), `formatDownloadProgress` (đủ dữ kiện,
không bịa phần trăm khi -1/NaN, chỉ tốc độ, cắt thông điệp dài). Lệnh chạy và kết quả ghi ở báo cáo đợt
này (`:app:compileDebugKotlin :app:testDebugUnitTest` ba lớp test nêu trong đề + `:app:lintDebug`).
Chưa kiểm chứng trên máy thật: ghim loader thật từ mạng cho từng loader, tốc độ cập nhật OSD khi tải
thật lần đầu, và overlay đổi kích thước/phía joystick thật trong game — cần máy thật + mạng như các phase trước.

## Phase 8 wiring (đã làm) — Vị trí cụm overlay kéo-thả + sensitivity/gamepad vào game

Ngày làm: 16/12/2026 · Nền: commit `45a7a8c` (0.4.0 Phase 7). Phạm vi sửa đúng danh sách được giao:
`data/SettingsStore.kt`, `data/engine/GameEngine.kt` + `ZalithMappings.kt` + `ZalithGameEngine.kt`,
`ui/components/Common.kt` (chỉ `TouchPreview`), `ui/screens/settings/TouchControlSettings.kt`,
`ui/GameActivity.kt`, `GameEngineTest.kt` + `ModelsTest.kt`, mục này. **Không** sửa
`HomeScreen.kt`/`VersionsScreen.kt`/`AccountScreen.kt`, không sửa mã lõi Zalith đã chép, giữ nguyên
header GPL mọi file đã đụng. Không commit/push, không chạy assemble native trong máy.

### 1. Hệ toạ độ offset và lưu trữ (`SettingsStore.kt`)

`AppSettings` thêm bốn trường Float `joyOffsetX/joyOffsetY/btnOffsetX/btnOffsetY` (mặc định `0f`),
đặt cạnh nhóm cảm ứng sẵn có; `touchSensitivity` giữ nguyên như cũ. Ý nghĩa dùng chung cho cả
khung xem thử lẫn màn hình game:

- Offset đã chuẩn hoá trong `-1..1` theo **tỉ lệ nửa khung**: pixel dịch ngang =
  `offsetX × (chiều rộng khung / 2)`, pixel dịch dọc = `offsetY × (chiều cao khung / 2)`.
  Dương là sang phải (X) / xuống (Y), `0` là vị trí neo mặc định: joystick ở góc dưới phía
  `joySide`, cụm nút ở góc dưới đối diện.
- Hàm thuần chuẩn hoá/kẹp biên đặt trong `ZalithMappings` (cạnh các hàm map Phase 6/7):
  `normalizeCtlOffset` (null/NaN/vô cực -> 0, ngoài biên -> kẹp), `clampCtlOffset` (kẹp pixel
  dịch để hộp cụm **kèm lề neo** không ra khỏi khung, theo vị trí neo mặc định),
  `draggedCtlOffset` (offset hiện hành + độ dịch ngón tay rồi kẹp) và `ctlOffsetPx` (đổi
  chuẩn hoá -> pixel theo khung). `SettingsStore` gọi đúng các hàm này để không có hai định
  nghĩa lệch nhau.
- Lưu bền: phần settings chuyển từ org.json sang encode/decode **thuần JVM**
  `encodeAppSettings`/`decodeAppSettings` bằng kotlinx.serialization (cùng mẫu
  `encodePlayerProfiles` ở `Models.kt`) — tên khoá JSON giữ nguyên định dạng cũ nên tương
  thích ngược: JSON trước Phase 8 thiếu bốn offset -> `0`; thiếu trường khác -> mặc định của
  trường; `keyMap` thiếu phím nào giữ phím mặc định như đường org.json cũ; offset ngoài
  `-1..1` được kẹp khi đọc/ghi; JSON hỏng/trống -> `AppSettings` mặc định. Đây là phần tách
  được hàm thuần nên có test round-trip trực tiếp ở `ModelsTest` (không cần Robolectric).

### 2. Cách người dùng chỉnh vị trí (Settings + khung xem thử dùng chung)

`TouchPreview` (`ui/components/Common.kt`) thêm hai tham số callback tuỳ chọn
`onJoystickOffsetChange`/`onButtonsOffsetChange`. Hai hành vi theo việc có truyền callback hay không:

- **Trang Chơi** (không truyền callback, `HomeScreen` giữ nguyên không sửa): xem thử đúng như
  trước — kéo núm joystick mô phỏng di chuyển, nhả ra núm về giữa, **không sửa cài đặt nào**.
  Cụm vẫn hiện đúng theo offset đã lưu.
- **Cài đặt → Điều khiển cảm ứng** (`TouchControlSettings.kt`, truyền cả hai callback): kéo thả
  trên khung đổi thành kéo **cả cụm joystick** / **cụm nút A/B/Nhảy/Đặt**. Trong lúc kéo chỉ đổi
  offset tạm; **thả tay (`onDragEnd`) mới gọi callback lưu** qua `controller.updateSettings`
  (huỷ kéo thì bỏ offset tạm). Độ dịch ngón tay quy đổi theo kích thước khung xem thử thật
  (đo bằng `onSizeChanged`) bằng `draggedCtlOffset` nên cụm không kéo ra khỏi khung được.
  Dòng chữ trên khung đổi thành “KÉO CỤM JOYSTICK/NÚT ĐỂ ĐẶT VỊ TRÍ — THẢ RA ĐỂ LƯU”. Ngay dưới
  khung có nút **“Đặt lại vị trí”** đưa cả bốn offset về `0` (vô hiệu khi đang ở vị trí mặc định).

Lưu ý trung thực: khung xem thử (joystick 88dp, cụm nút 2×2) nhỏ và khác hình học cụm trong game
(joystick 118dp, hàng 5 nút) nên cùng một offset chuẩn hoá dịch theo tỉ lệ khung chứ không phải
pixel giống hệt; trong game còn kẹp lại lần nữa theo màn hình thật (mục 3).

### 3. Đưa offset + sensitivity vào game

Đường truyền nối tiếp mẫu Phase 7: `LaunchRequest` thêm trường nullable
`joyOffsetX/joyOffsetY/btnOffsetX/btnOffsetY/touchSensitivity` (và gamepad ở mục 4) ->
`ZalithGameEngine` điền từ cài đặt đã lưu ở tiến trình chính khi tầng gọi để null ->
`ZalithMappings.buildPlan` chuẩn hoá thành `LaunchPlan` (offset kẹp -1..1, mặc định khớp
`AppSettings`: `0/0/0/0`, sensitivity `5`) -> `GameActivity.createIntent` qua intent extras
`ELLEN_JOY_OFFSET_*`/`ELLEN_BTN_OFFSET_*`/`ELLEN_TOUCH_SENSITIVITY`. `GameActivity.onCreate` đọc
extras bằng đúng các hàm chuẩn hoá thuần; **thiếu extra thì offset về 0, sensitivity về 5**
(cố ý không rơi về `SettingsStore` như nhóm Phase 7, vì đây chính là phần Phase 7 để lại phải
đọc đa tiến trình ở `:game`; đường gọi cũ qua `RunGameShim` ngoài phạm vi nên nhận mặc định này).

`TouchOverlay` nay bọc trong `BoxWithConstraints` để đo màn hình thật, tính hộp cụm gồm lề neo
18dp (joystick: 118dp + lề; cụm nút: hàng 5 nút, mỗi nút `ctlSize` + lề ngang 4dp hai phía, + lề),
kẹp bằng `clampCtlOffset` rồi áp `Modifier.offset` trước lớp padding của từng cụm — cụm không ra
khỏi màn hình dù offset lưu từ khung xem thử có tỉ lệ khung khác.

`touchSensitivity` từ extras được dùng đúng hai chỗ trong overlay, bằng hàm thuần
`ZalithMappings` ghi rõ hệ số (mặc định 5 cho đúng hành vi cũ):

| Chỗ dùng | Công thức | Nhạy 1 | Mặc định 5 | Nhạy 10 |
|---|---|---|---|---|
| Kéo-nhìn-quanh (`touchLookFactor`, giữ nguyên công thức cũ của GameActivity) | `0.7 + nhạy × 0.22` | 0.92 | **1.8** | 2.9 |
| Ngưỡng joystick -> WASD (`joystickWasdThreshold`, trước Phase 8 cố định 0.35) | `0.55 − nhạy × 0.04`, kẹp 0.15..0.51 | 0.51 | **0.35** | 0.15 |

Phần còn đọc `SettingsStore` trong tiến trình `:game` sau Phase 8: nhóm Phase 7
(`ctlSize/ctlOpacity/joySide/show*`) khi thiếu extra vẫn rơi về giá trị đã nạp như Phase 7,
cùng `accent` (theme) và `resolutionScale` (kích thước render) — ngoài phạm vi đợt này.

### 4. Gamepad

`handleGamepadAxes` trước Phase 8 đọc `appSettings.padDeadzone` trong tiến trình `:game`.
Phase 8 chuyển qua extras: `LaunchRequest.padDeadzone/padVibration` (nullable) ->
`ZalithGameEngine` điền từ settings -> `LaunchPlan` (`ZalithMappings.normalizePadDeadzone` kẹp
0..90, mặc định 12; rung mặc định bật) -> extras `ELLEN_PAD_DEADZONE`/`ELLEN_PAD_VIBRATION` ->
`requestedPadDeadzone` dùng trong `handleGamepadAxes` với công thức cũ giữ nguyên
(`deadzone% / 100`, tối thiểu 0.12). Thiếu extra -> 12/bật, không đọc `SettingsStore`.

Giới hạn còn lại, ghi rõ thay vì cố sức: `padVibration` đã truyền tới `requestedPadVibration`
nhưng **chưa có tác dụng trong game**, vì handler gamepad hiện tại chưa từng có đường rung tay
cầm nào để áp (không có lệnh rung theo gamepad trong `GameActivity` trước Phase 8) — đợt này chỉ
nối dây dữ liệu, không tự chế API rung. `padScheme` cũng không truyền vì handler đang map cứng
WASD bất kể scheme.

### 5. Kiểm chứng đợt Phase 8

- `GameEngineTest` thêm 3 test: `buildPlan` phân giải offset/sensitivity/gamepad Phase 8
  (mặc định, giá trị truyền thắng, kẹp/NaN), chuẩn hoá + kẹp biên offset và kéo-thả
  (`normalizeCtlOffset`/`clampCtlOffset`/`draggedCtlOffset`/`ctlOffsetPx` ở cả neo trái lẫn neo
  phải, kéo quá mép), và hai công thức sensitivity (hệ số nhìn-quanh + ngưỡng WASD ở nhạy
  1/5/10).
- `ModelsTest` thêm 3 test: round-trip `AppSettings` có bốn offset; JSON cũ trước Phase 8 thiếu
  offset -> 0 và thiếu một phần `keyMap` -> giữ phím mặc định; offset ngoài biên bị kẹp và JSON
  rác -> mặc định.
- Lệnh đã chạy tới xanh:
  `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "com.ellenjoe.launcher.GameEngineTest" --tests "com.ellenjoe.launcher.ModelsTest" --tests "com.ellenjoe.launcher.NativeCoreFallbackTest"`
  và `./gradlew :app:lintDebug` đều `BUILD SUCCESSFUL`. Không chạy assemble native trong máy.
- Chưa kiểm chứng trên máy thật: cảm giác kéo cụm trong Settings (touch slop, kéo trên cụm nút
  2×2), vị trí cụm thật trong game ở các tỉ lệ màn hình khác nhau, sensitivity ở các mức 1/10
  khi chơi thật, và deadzone gamepad thật — cần máy thật như các phase trước. Các giới hạn còn
  lại: rung tay cầm chưa có đường áp; `accent`/`resolutionScale` và fallback Phase 7 vẫn đọc
  `SettingsStore` ở `:game`; offset lưu từ khung xem thử bị kẹp theo khung ngang-thấp nên một
  số vị trí cực trị trong game không đặt được từ preview (kẹp lại trong game vẫn đảm bảo
  không ra khỏi màn hình).

## Phase 9 wiring (đã làm) — Nội dung đã tải, JVM args/quick-play theo hồ sơ, driver đồ hoạ chi tiết

### 1. Quản lý nội dung đã tải (màn Tải nội dung → “📂 Đã tải trên máy”)

Logic thuần đặt ở `data/AppFileManager.kt` (theo `java.io.File`, không chạm Android API để test JVM
bằng thư mục tạm được), giao diện Ellen tự vẽ thẻ mới (`DownloadedContentCard` trong
`ui/screens/ContentScreen.kt`, bo góc 16dp + dải gradient theo loại) — không bê danh sách của Zalith:

- `listDownloadedContent(root)` / `listDownloadedContentIn(dir, folderKey)`: liệt kê tầng trên cùng của
  `mods/`, `resourcepacks/`, `shaderpacks/` trong `filesDir` — mods chỉ `.jar`/`.jar.disabled`,
  hai pack chỉ `.zip`/`.zip.disabled`; bỏ qua `.part` và thư mục con. Mỗi mục có tên (đã bỏ hậu tố
  `.disabled`), thư mục, nhãn loại, dung lượng và trạng thái bật/tắt. Hàng đợi trong `AppFileManager.dir`
  qua `context.filesDir` ở tầng gọi.
- `setDownloadedEnabled(file, enabled)` / `toggleDownloaded(file)`: đổi tên trong cùng thư mục theo đúng
  quy ước Zalith `LocalMod.DISABLED_MOD_SUFFIX = ".disabled"` (`x.jar` <-> `x.jar.disabled`,
  `x.zip` <-> `x.zip.disabled`); đích đã tồn tại thì trả null chứ không ghi đè. `deleteDownloaded(file)`
  chỉ xoá file thật.
- Màn hình (chế độ mới cạnh 🔎 Khám phá): chip lọc theo loại + nút ↻ Làm mới, thẻ Ellen hiện tên loại/
  dung lượng/trạng thái, nút Bật/Tắt và nút Xoá (hỏi xác nhận bằng AlertDialog trước khi xoá hẳn).
  Danh sách tính lại (`produceState`) khi tăng tick làm mới, sau bật/tắt/xoá và khi số lượt tải hoàn tất
  thay đổi — nên file vừa tải xong ở tab Khám phá xuất hiện ngay không cần khởi động lại app.
- Đồng bộ vào instance lúc chơi (`ZalithMappings.planInstanceContentSync`) nay loại cả pack đã tắt
  `.zip.disabled` (trước đây collect nhận mọi mục); mod tắt vẫn tự bị loại vì đuôi thực là `.disabled`.

Giới hạn ghi rõ: chỉ quản lý file `.jar`/`.zip` ở tầng trên cùng như yêu cầu — pack đã bung thành thư
mục, file `.jar` trong resourcepacks và modpack (`.mrpack`) không nằm trong danh sách này.

### 2. Chi tiết hồ sơ: JVM args + server chơi nhanh

- `PlayerProfile` thêm hai trường cuối `jvmArgs`, `serverAddress` (đều mặc định `""`), lưu bền cùng JSON
  hồ sơ như `loaderVersion` Phase 7 (`PlayerProfileJson` + encode/decode trim, `encodeDefaults` luôn ghi
  cả trường rỗng). JSON cũ trước Phase 9 thiếu hai trường đọc ra rỗng nguyên vẹn.
- `VersionsScreen`: mỗi thẻ hồ sơ thêm nút “Chi tiết” mở dialog Ellen gồm ô JVM args (nhiều dòng, ví dụ
  `-Dfile.encoding=UTF-8`) và ô Server chơi nhanh (ví dụ `play.example.net:25565`) + nút Lưu;
  `AppController.updateProfileDetail` chỉ ghi hai trường này, không log nội dung JVM args.
- Đường đọc thật của Zalith đã đối chiếu: `GameLauncher.launch` lấy `version.getJvmArgs()`
  (`VersionConfig.jvmArgs`) trước, trống mới rơi về `GameSettings.jvmArgs` toàn cục của shim;
  quick-play không nằm trong `LaunchConfig` (chỉ `version` + `account`) mà ở `Version.quickPlaySingle`
  (Parcelize `QuickPlay.Server`) và `VersionConfig.serverIp`, với `LaunchArgs` ưu tiên quickPlaySingle
  rồi mới serverIp, phát `--quickPlayMultiplayer host:port` hoặc `--server/--port` tuỳ cờ của bản game.
- Nối dây: `LaunchRequest.jvmArgs` (mặc định `""`, cùng quy ước loaderVersion) + `serverAddress` có sẵn;
  `ZalithGameEngine` tra hồ sơ theo `profileName` một lần ở tiến trình chính (`loadProfileForRequest`)
  và phân giải bằng hàm thuần `ZalithMappings.resolveProfileJvmArgs`/`resolveProfileServerAddress`
  (request không rỗng thắng, trống lấy hồ sơ — HomeScreen truyền `serverAddress = null` như cũ nên
  không phải sửa). Engine đặt `VersionConfig.jvmArgs/serverIp/driver` và `Version.quickPlaySingle` cho
  đường vanilla, đồng thời truyền tất cả qua intent extras `ELLEN_JVM_ARGS`/`ELLEN_SERVER_ADDRESS`/
  `ELLEN_VULKAN_DRIVER`/`ELLEN_ZINK_PREFER_SYSTEM_DRIVER`/`ELLEN_SFPEW_PLUGIN_LAYER`/
  `ELLEN_SFPEW_RELAXED_CONTEXT` xuống `GameActivity` như Phase 7/8 đã làm cho ctl (shim setting ở `:game`
  là in-memory nên không đọc lại hồ sơ/settings đa tiến trình ở đó được).

### 3. Driver đồ hoạ chi tiết (Cài đặt → RAM & Trình kết xuất)

- `AppSettings` thêm cuối bốn trường khớp mặc định shim `setting/RendererSettings.kt`:
  `vulkanDriver = "default turnip"`, `zinkPreferSystemDriver/sfpewPluginLayer/sfpewRelaxedContext = false`;
  lưu bền bằng cùng mẫu kotlinx.serialization của `SettingsStore` (JSON cũ thiếu trường rơi về mặc định,
  driver lạ chuẩn hoá bằng `ZalithMappings.normalizeVulkanDriver` khi đọc/ghi).
- Lựa chọn Vulkan driver trung thực với mã đã chép: chỉ một lựa chọn luôn có mặt — id
  `"default turnip"` là đúng giá trị mặc định của `RendererSettings.vulkanDriver` và id của driver
  built-in “Turnip 24.3.4” (`libvulkan_freedreno.so`) do `DriverPluginManager.initDriver` đăng ký.
  Driver plugin FCL cài ngoài máy được Zalith định danh bằng tên gói APK; Ellen chưa liệt kê plugin ở
  màn Cài đặt nên không bịa thêm lựa chọn (vd chuỗi “system” không tồn tại trong Zalith) — id plugin đã
  lưu vẫn được giữ nguyên và hiện thành một chip riêng.
- Cách hiện: nhóm “DRIVER ĐỒ HOẠ (Vulkan / Zink / SFPEW)” hiện mờ kèm chú thích khi renderer hiện hành
  không dùng tới (chọn cách này thay vì ẩn hẳn để thấy giá trị đã lưu và biết phải đổi renderer nào):
  Vulkan driver + `zinkPreferSystemDriver` chỉ sáng với “Vulkan (Zink)”/“Vulkan Native” (Zink: chỉ
  “Vulkan (Zink)”); hai toggle SFPEW chỉ sáng với “ANGLE” (MobileGlues, renderer built-in khai
  `supportsSfpewByDefault()`). Logic liên quan nằm ở hàm thuần `rendererUsesVulkanDriver`/
  `rendererUsesZinkSystemDriverPreference`/`rendererUsesSfpew`.
- Truyền vào game: extras như mục 2, `GameActivity.applyPhase9LaunchSettings` đặt shim
  `GameSettings.jvmArgs` + `RendererSettings.vulkanDriver/zinkPreferSystemDriver/sfpewPluginLayer/
  sfpewRelaxedContext` và áp lên `VersionConfig` của bản hiệu lực (kể cả bản loader vốn không được
  `copyVersionConfig` chép ba SettingState SFPEW/Zink) ngay trước `initRendererConfig`.
  Lưu ý SFPEW: MobileGlues mang công tắc `sfpewLayer` riêng trong `GlobalRendererConfigStore` (mặc định
  bật) và thắng setting toàn cục trong `isSfpewEnabledFor`, nên GameActivity ghi cùng giá trị vào đúng
  store đó (bọc runCatching) để công tắc có tác dụng thật; `sfpewRelaxedContext` đọc qua
  `Version.isSfpewRelaxedContextEnabled()` nên áp dụng khi lớp SFPEW đang bật ở mọi đường.

### 4. Kiểm chứng đợt Phase 9

- `ModelsTest` thêm: round-trip hồ sơ có `jvmArgs`+`serverAddress` (kèm trường rỗng), JSON cũ trước
  Phase 9 (và trước Phase 7) thiếu cả ba trường mới -> rỗng; round-trip `AppSettings` bốn trường driver
  + JSON cũ thiếu chúng -> mặc định shim + driver rác chuẩn hoá; và test thư mục tạm cho
  `AppFileManager` (liệt kê đúng file/thứ tự/dung lượng/trạng thái, bỏ `.part`/thư mục/txt, bật-tắt
  `.jar`/`.zip`, chặn ghi đè khi cả hai bản cùng tồn tại, xoá file thật, thư mục rỗng -> rỗng).
- `GameEngineTest` thêm: phân giải JVM/server (request thắng, trống lấy hồ sơ, cả hai trống -> mặc định);
  `buildPlan` mang đủ Phase 9 (mặc định shim, giá trị truyền thắng, id plugin giữ nguyên); map driver
  (`VULKAN_DRIVER_OPTIONS` duy nhất map `"default turnip"`, “system”/rác -> mặc định, tên gói giữ nguyên);
  liên quan renderer; và đồng bộ instance bỏ qua pack/mod đã tắt.
- Lệnh xanh: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "...GameEngineTest"
  --tests "...ModelsTest" --tests "...NativeCoreFallbackTest"` và `./gradlew :app:lintDebug` đều
  `BUILD SUCCESSFUL`. Không chạy assemble native trong máy theo yêu cầu.
- Chưa kiểm chứng trên máy thật: thao tác bật/tắt/xoá chạm thật ở màn Đã tải (đổi tên trên filesDir
  thật), JVM args tuỳ chỉnh có vào tiến trình game, quick-play vào server thật theo cờ từng bản game,
  và các tổ hợp Vulkan/Zink/SFPEW trên GPU thật (Turnip/Adreno/Mali) — đều cần máy thật như các phase
  trước. Không sửa file Zalith đã chép nào ở Phase 9 (chỉ gọi API sẵn có của chúng từ phía Ellen).

---

## Phase 10 wiring (đã làm) — Nhiều tài khoản đã lưu + skin offline

Ngày làm: 16/12/2026 · Nền: commit `4c58c3f` (0.4.0 Phase 9 xanh trên GitHub). Phạm vi sửa đúng danh sách
được giao: `ui/screens/AccountScreen.kt`, `ui/AppController.kt` (chỉ phần tài khoản),
`data/SettingsStore.kt`, `data/engine/ZalithMappings.kt`, `data/engine/ZalithGameEngine.kt`
(chỉ phần chọn account), `GameEngineTest.kt` + `ModelsTest.kt`, mục này. **Không sửa file nào
trong `game/account/**`** — toàn bộ nối dây dùng API sẵn có của mã đã chép
(`Account.getSkinFile()/getCapeFile()`, `AccountsManager.suspendSaveAccount`,
`File.isSlimModel()`, `OfflineYggdrasilServer`). Không sửa `GameActivity`/`HomeScreen`/
`VersionsScreen`, giữ nguyên header GPL mọi file đã đụng. Không commit/push, không chạy assemble native.

### 1. Danh sách "Tài khoản của bạn" lấy dữ liệu từ đâu

Nguồn duy nhất là bảng `accounts` trong Room của Zalith
(`AppDatabase...accountDao().getAllAccounts()`), đọc ở tiến trình chính qua đúng tập khởi tạo
Phase 6 (`ensureZalithMainProcessInit`). `AppController.readStoredAccounts()` chụp mỗi hàng thành
snapshot thuần `ZalithMappings.StoredAccountSnapshot` (chuyển đổi `Account.toStoredAccountSnapshot()`
ở `ZalithGameEngine.kt`) rồi suy ra dòng hiển thị `StoredAccountListItem` **không chứa token**:
tên, loại (tag `Microsoft`/`Local`), profileId (UI rút gọn 8 đầu…4 cuối), `expiresAt` +
`tokenUsableAtLoad` (tính bằng đúng `usableMicrosoftAccount` tại thời điểm nạp), và trạng thái file
skin (`File(PathManager.DIR_ACCOUNT_SKIN, "<uniqueUUID>.png")` tồn tại + khác rỗng — đúng đường dẫn
`Account.getSkinFile()` quy định). Danh sách nạp lúc khởi động controller, mỗi lần vào màn Tài khoản
(`LaunchedEffect` gọi `refreshStoredAccounts()`), và sau mỗi thao tác đăng nhập/đăng xuất/xoá/lưu
Local/nhập skin. Token của mọi tài khoản chỉ nằm trong Room và cache snapshot nội bộ ở RAM của
controller (để tính lại `microsoftAccount` hiệu lực) — UI list không nhận token. Thứ tự thẻ:
Microsoft trước (hạn token mới nhất trước), Local sau, rồi theo tên.

Chuyển/xoá/đăng xuất (đều chỉ chạm đúng một tài khoản, trừ khi ghi rõ ngược lại):

- **Chuyển sang dùng** (`activateStoredAccount`): Microsoft -> `accountMode="Microsoft"` +
  `microsoftProfileId` đã chuẩn hoá của hồ sơ đó vào `AppSettings`; Local ->
  `accountMode="Offline"` + `offlineName`/`localUniqueUUID` của nó. Không xoá gì.
  `activateOfflineDefault()` chuyển về offline mặc định theo `offlineName` mà **giữ nguyên mọi hồ
  sơ Microsoft trong Room lẫn `microsoftProfileId`** (chỉ đổi người đang dùng). Nút cũ
  "Lưu & dùng tên này" nay qua `useOfflineName()`, gắn kèm `localUniqueUUID` của Local trùng tên
  (rỗng nếu chưa lưu) để engine không dùng nhầm Local của tên cũ.
- **Xoá** (`deleteStoredAccount`, hỏi xác nhận ở UI): xoá hàng Room qua DAO (token đi theo hàng) +
  `Account.getSkinFile().delete()` + `Account.getCapeFile().delete()` của chính account đó, rồi nạp
  lại danh sách. Không dùng `AccountsManager.deleteAccount` gốc vì nó chỉ xoá riêng file skin và
  chạy fire-and-forget. Nếu account bị xoá đang dùng: Microsoft -> rơi về offline mặc định
  (`accountMode="Offline"`, xoá `microsoftProfileId` khớp nó, giữ `offlineName`); Local -> xoá
  `localUniqueUUID` trỏ tới nó, vẫn Offline theo tên mặc định. Xoá một hồ sơ không đụng hồ sơ khác.
- **Đăng xuất Microsoft** (`logoutMicrosoft`): từ Phase 10 chỉ xoá **hồ sơ Microsoft đang dùng**
  (người đã chọn còn hạn, không có thì ứng viên hiệu lực hiện tại) + skin/cape của nó rồi rơi về
  Offline; các hồ sơ Microsoft khác vẫn ở lại danh sách (muốn xoá từng hồ sơ thì dùng nút Xoá trên
  thẻ). Đây là thay đổi hành vi có chủ đích so với Phase 6 (đăng xuất xoá mọi hồ sơ Microsoft):
  chuyển sang offline mà giữ hồ sơ là đường riêng ở trên.
- **Lưu tên offline thành tài khoản** (`saveOfflineNameAsLocalAccount` -> `ensureLocalAccountForName`):
  tạo/cập nhật hàng `Local` trong Room theo tên đã chuẩn hoá — trùng tên (hoặc trùng profileId
  offline chuẩn) thì cập nhật hàng cũ và **giữ nguyên `uniqueUUID`** để file skin đã lưu không mất
  liên kết; chưa có thì tạo mới. Hàng mới dùng `profileId = offlineUuid(tên)` (UUID
  `OfflinePlayer:<tên>` chuẩn mà Ellen đã dùng cho account offline tạm từ Phase 2) để thế giới cũ
  không đổi UUID người chơi; hàng Local cũ từ nơi khác giữ nguyên profileId của nó.

`AppSettings` thêm hai trường lưu bền bằng cùng mẫu kotlinx.serialization
(`microsoftProfileId`, `localUniqueUUID`; JSON cũ thiếu -> rỗng = hành vi cũ). Đăng nhập Microsoft
thành công (Phase 6) nay lưu luôn `microsoftProfileId` của hồ sơ vừa vào.

### 2. Chọn account khởi chạy (hàm thuần + engine)

Hàm thuần mới trong `ZalithMappings` (thuần JVM, nhận thời điểm hiện tại do caller truyền):

- `pickPreferredMicrosoftAccount(snapshots, desiredProfileId, nowMillis)`: chỉ xét snapshot đúng
  tag Microsoft và "dùng thẳng được" đúng hệt `usableMicrosoftAccount` (tên 3..16, profileId đúng
  dạng, access token thật, còn hạn hơn biên 60 giây). Người đã chọn còn dùng được thắng; không có
  người khớp còn dùng được (kể cả người đã chọn đã hết hạn trong khi còn người khác còn hạn) ->
  Microsoft mới nhất còn hạn; không ai dùng thẳng được -> `null`. **LOCAL không bao giờ bị chọn**
  (lọc theo tag trước mọi tiêu chí khác, kể cả khi LOCAL trùng profileId mong muốn).
- `pickMicrosoftRefreshCandidate(snapshots, desiredProfileId)`: ứng viên thử refresh khi kết quả
  trên là `null` — đúng người đã chọn kể cả hết hạn trước, không có/không khớp thì Microsoft mới
  nhất theo `expiresAt`; không có Microsoft -> `null`.
- `pickActiveLocalAccount(snapshots, desiredUniqueUUID, username)`: Local khớp `uniqueUUID` đã lưu
  trước, không khớp thì khớp tên (không phân biệt hoa thường); còn lại `null`.
- `normalizeProfileId`/`profileIdsMatch`: chuẩn hoá bỏ ngoặc/dấu gạch/khoảng trắng, viết thường.

`ZalithGameEngine.buildLaunchAccount` đọc hai trường settings mới cùng `accountMode`/`Client ID`
như Phase 6 (HomeScreen không sửa), nạp snapshot mọi tài khoản rồi: có người dùng thẳng được thì
dùng đúng người đó; không thì giữ nguyên đường refresh Phase 6 (một lần, timeout 15 giây, lưu lại
Room) trên ứng viên refresh ở trên; thất bại thì `resolveLaunchAccount` rơi về LOCAL như cũ. Nhánh
LOCAL nay dùng lại chính tài khoản Local đã lưu đang dùng nếu `pickActiveLocalAccount` khớp (giữ
`uniqueUUID`/`profileId`/`skinModelType` của nó) — đây là điều kiện để skin offline tìm thấy file
(mục 3); không khớp thì giữ nguyên account offline tạm của các phase trước, không đổi hành vi.

### 3. Skin: xem trước và skin offline dùng trong game tới đâu

Đường file do mã Zalith đã chép quy định: Microsoft tải skin/cape ở Phase 6 qua
`Account.downloadYggdrasil()` -> `SkinFileDownloader`/`CapeFileDownloader` (session server theo
profileId) -> file tạm cache -> chuyển vào `Account.getSkinFile()`/`getCapeFile()`, tức
`<DIR_ACCOUNT_SKIN>/<uniqueUUID>.png` và `<DIR_ACCOUNT_CAPE>/<uniqueUUID>.png`
(`DIR_GAME/account_skins|account_capes` trong `PathManager`). UI xem trước mọi tài khoản (kể cả
Microsoft) bằng đúng file đó: giải mã bounds bằng `BitmapFactory` ở IO, chỉ nhận ảnh đạt hàm thuần
`skinImageProblem` (<= 2MB, đọc được bounds, đúng 64x64 hoặc 64x32 như
`LocalSkinUtils.validateSkinFile`), cắt mặt trước `(8,8,8,8)` bằng `skinFaceCrop` và hiện
`FilterQuality.None`; file thiếu/hỏng/sai chuẩn thì hiện mặt vẽ sẵn như trước, không bịa ảnh.

Skin **offline** nhập từ thiết bị bằng SAF `GetContent("image/png")` (không cần quyền thư viện),
controller chép ở IO có đếm dung lượng và dừng ngay khi quá `MAX_SKIN_FILE_BYTES` (2MB) -> temp trong
cache -> bounds-check bằng hàm thuần trên -> suy kiểu tay bằng `File.isSlimModel()` đã chép
(slim -> `SkinModelType.ALEX`, còn lại `STEVE`) -> tạo/cập nhật tài khoản Local theo tên offline
đang dùng (UI gắn tên vừa nhập trước khi mở picker) -> chép ghi đè đúng
`account.getSkinFile()` và lưu `skinModelType` vào hàng Local đó. Lỗi (quá lớn/không đọc được/sai
chuẩn) báo nhẹ qua `skinImportMessage` dưới thẻ Offline và không đụng file skin cũ. Muốn đổi skin
cho một Local khác trong danh sách: chuyển sang dùng nó trước (tên của nó thành `offlineName`) rồi
chọn ảnh — nút nhập skin gắn với tài khoản theo tên đang dùng, không có nút nhập riêng trên từng thẻ.

**Skin offline có vào game**: đối chiếu `LaunchArgs.getJavaArgs()` của bản chép — khi account khởi
chạy là Local và `account.hasSkinFile`, launcher tự khởi động `OfflineYggdrasilServer` trên
localhost, `addCharacter(account)` đọc đúng `<DIR_ACCOUNT_SKIN>/<uniqueUUID>.png`
(sha-256 làm hash, `skinModelType` quyết metadata `slim` khi là ALEX), rồi tiêm
`-javaagent:authlib-injector` vào JVM. Vì engine Phase 10 truyền lại chính account Local đã lưu
(giữ `uniqueUUID`) thay vì account tạm `uniqueUUID` ngẫu nhiên mới mỗi lần chơi như trước, file đã
nhập nay khớp điều kiện đó và **được game dùng khi chơi offline bằng đúng tài khoản Local đó**
(kể cả khi Microsoft hết hạn phải rơi về Local trùng tên/UUID đã chọn). Điều kiện kèm theo: file
phải còn tồn tại lúc launch (LaunchArgs tự bỏ server nếu mất file, rơi về offline không skin như
Zalith gốc), và toàn trình injector/server trong tiến trình `:game` chưa kiểm chứng trên máy thật
(giới hạn chung của mọi phase — cần máy thật để khẳng định trên từng bản game/server offline).

Giới hạn còn lại: chỉ hiện mặt (crop đầu) chứ chưa vẽ nhân vật toàn thân 3D; chưa có nút đổi skin
Microsoft từ ảnh tự chọn (skin Microsoft do Mojang cấp khi đăng nhập); chuỗi refresh token giữ
nguyên hành vi Phase 6 nhưng engine nay giữ `uniqueUUID` của hàng đã lưu khi refresh trả về đúng
`profileId` (tránh nhân đôi hàng và giữ liên kết file skin), còn đăng nhập lại cùng hồ sơ được chép
skin/cape vừa tải sang `uniqueUUID` đã lưu để preview đúng file; header ngoài phạm vi sửa vẫn hiện tên
`microsoftAccount` kể cả khi đang Offline như đã ghi từ Phase 6; token vẫn nằm plaintext trong Room
riêng của app như mô hình Zalith gốc (Phase 6 mục 3).

### 4. Kiểm chứng đợt Phase 10

- `GameEngineTest` thêm 7 test thuần JVM (tổng 39): `pickPreferredMicrosoftAccount` (đúng người
  thắng kể cả lệch dấu gạch/hoa thường; không khớp -> mới nhất còn hạn; người đã chọn hết hạn mà
  còn người khác còn hạn -> người kia; sát hạn 60 giây bị loại); tất cả hết hạn -> `null` trong khi
  ứng viên refresh vẫn lấy đúng người đã chọn; LOCAL mồi trùng profileId/hạn xa không bao giờ bị
  chọn làm Microsoft (kể cả tag khác hoa thường) và `toString()` snapshot không lộ token mẫu;
  `pickActiveLocalAccount` (UUID thắng tên, tên không phân biệt hoa thường, Microsoft không bao giờ
  thành Local); chuẩn hoá/khớp profileId; `skinImageProblem` (64x64/64x32 đạt, quá 2MB bị từ chối
  trước, bounds 0/dung lượng âm là UNREADABLE, kích thước khác là UNSUPPORTED_SIZE);
  `skinFaceCrop` chỉ cho chuẩn 64x64/64x32.
- `ModelsTest` thêm 1 test (tổng 16): round-trip `microsoftProfileId`/`localUniqueUUID` (ghi đúng
  khoá JSON, đọc lại nguyên vẹn), chuẩn hoá khi đọc dạng gạch/chữ hoa thừa khoảng trắng, JSON cũ
  thiếu hai trường -> rỗng và round-trip ổn định.
- Lệnh xanh: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests
  "com.ellenjoe.launcher.GameEngineTest" --tests "com.ellenjoe.launcher.ModelsTest" --tests
  "com.ellenjoe.launcher.NativeCoreFallbackTest" :app:lintDebug` — **BUILD SUCCESSFUL**
  (GameEngineTest 39 + ModelsTest 16 + NativeCoreFallbackTest 3 đều 0 failures; lint 0 error).
  Không chạy assemble native trong máy theo yêu cầu; không log token ở bất kỳ đâu kể cả test
  (token trong test là chuỗi mẫu và có assert `toString()` không chứa chúng).
- Chưa kiểm chứng trên máy thật: đăng nhập nhiều hồ sơ Microsoft rồi chuyển/xoá từng hồ sơ, chọn
  ảnh skin offline từ bộ chọn file thật và nhìn skin trong game qua OfflineYggdrasilServer,
  refresh token hết hạn với người đã chọn không phải mới nhất — đều cần máy thật + Client ID thật
  như các phase trước.

---

## Phase 11 wiring (đã làm) — Quản lý phiên bản đã cài trên máy

Ngày làm: 16/12/2026 · Nền: commit `a83cfff` (0.4.0 Phase 10 xanh trên GitHub). Phạm vi sửa:
`data/AppFileManager.kt`, `ui/AppController.kt` (chỉ thêm hàm liệt kê/xoá tối thiểu),
`ui/screens/VersionsScreen.kt`, `ModelsTest`, tài liệu này. Không sửa GameActivity/engine/download.

### 1. Đối chiếu Zalith gốc và khác biệt chủ đích của Ellen

Zalith gốc nhận diện phiên bản qua `VersionsManager.loadVersion` (`game/version/installed/`):
thư mục con trong `versions/` chỉ là phiên bản hợp lệ khi có `<tên>.json` parse được
thành `VersionInfo`, còn loại (vanilla/loader) lấy từ `VersionInfo.primaryLoader`
(`VersionType`). Ellen **không bê UI Zalith** và cố ý khác ở điểm liệt kê: mục
"Phiên bản đã cài trên máy" liệt kê **mọi thư mục con trực tiếp** của
`filesDir/versions/` (kể cả thư mục tải dở/chưa đủ file) để người dùng thấy và xoá dọn,
rồi nhận diện loại theo **tên thư mục + sự hiện diện của `<id>.jar`** (không đủ điều kiện
parse JSON như Zalith):

- Tiền tố loader theo đúng quy ước Phase 4/5 thắng trước: `fabric-loader-…` -> Fabric,
  `quilt-loader-…` -> Quilt, `neoforge-…` -> NeoForge, `forge-…` -> Forge (không hoa thường
  phân biệt, phần sau tiền tố phải không rỗng — `forge-` trần là Khác).
- Còn lại là Vanilla khi id thuộc danh sách phiên bản phổ biến
  (`AppFileManager.COMMON_VERSION_IDS`, 1.7.2–1.21.5) **hoặc** thư mục có `<id>.jar`;
  ngược lại là Khác (UNKNOWN, nhãn "Khác").

### 2. Logic thuần trong AppFileManager (test JVM được, không chạm Android API)

- `listInstalledVersions(versionsDir)`: mỗi thư mục con trực tiếp thành một
  `InstalledVersionItem(versionId, dir, hasJar, hasJson, sizeBytes, lastModified, kind)` —
  `hasJar`/`hasJson` theo file `<id>.jar`/`<id>.json`, `sizeBytes` là tổng dung lượng đệ quy,
  `lastModified` là lớn nhất giữa thư mục và file json. Sắp xếp theo tên thư mục; thư mục
  chưa có/không đọc được -> danh sách rỗng. File lẻ ở tầng trên và thư mục cháu không thành
  mục riêng (nhưng tính vào dung lượng của thư mục cha).
- `deleteInstalledVersionDir(versionsDir, versionId, inUseVersionIds)`: chỉ xoá thư mục con
  nằm **trực tiếp** trong `versionsDir` — chặn tên rỗng/`.`/`..`/chứa `/`/`\`, chặn khi
  canonical của đích không nằm trực tiếp dưới canonical của `versionsDir` (kể cả symlink
  trỏ ra ngoài), chặn đích không phải thư mục thật và chặn `versionId` thuộc
  `inUseVersionIds` (tập đang dùng do caller tính — đặt ở hàm thuần để test được). Trả
  dung lượng đã giải phóng (0 với thư mục rỗng), hoặc `null` khi bị chặn/xoá thất bại.
  Không bao giờ xoá thư mục ngoài `versions/`.

### 3. Controller + UI (phong cách Ellen hiện có)

- `AppController.listInstalledVersions()` gọi hàm thuần trên `dir(context, "versions")`.
  `deleteInstalledVersion(versionId)` chặn thêm một lớp ở tầng controller: bản đang dùng
  (`settings.selectedVersion` hoặc `version` của hồ sơ đang chọn) và loader đang được
  **bất kỳ hồ sơ nào ghim** — kiểm tra bằng danh sách hồ sơ hiện có, dựng tên thư mục
  loader từ `loader`+`loaderVersion`+`version` của từng hồ sơ đúng quy ước Phase 4/5
  (`ZalithMappings.loaderVersionDirName`, kèm dạng Forge `<mc>-<build>` đã chuẩn hoá và
  dạng `<mc>-<loaderVer>` như NeoForge legacy). Thư mục loader của loaderVersion cũ
  không còn hồ sơ nào ghim thì xoá được. Xoá xong ghi log + toast dung lượng đã giải phóng.
  `installedVersionPinningProfile(versionId)` trả tên hồ sơ đang ghim để UI giải thích rõ.
- `VersionsScreen` thêm mục "Phiên bản đã cài trên máy" sau danh sách gợi ý: tính bằng
  `produceState` trên IO, khoá theo số lượt tải hoàn tất + cỡ danh sách tải + tick Làm mới
  (như các màn khác), nên tải bản mới hoàn tất là danh sách tự làm mới. Mỗi thẻ hiện tên
  thư mục, chip loại (Vanilla/Fabric/Quilt/Forge/NeoForge/Khác), chip "Đang dùng" khi trùng
  `selectedVersion`/version của hồ sơ đang chọn (chip "Đang ghim" khi hồ sơ khác ghim
  loader đó), dung lượng, trạng thái có/chưa `.jar`/`.json` và mốc sửa gần nhất. Nút
  "Dùng bản này" chỉ hiện với vanilla có `.jar` (đặt `selectedVersion` qua
  `controller.updateSettings` rồi lưu vào hồ sơ đang chọn bằng
  `saveCurrentIntoSelectedProfile`). Nút "Xoá": bản đang dùng/đang ghim hiện dialog chặn
  có giải thích thay vì xoá; còn lại hiện `AlertDialog` xác nhận nêu rõ dung lượng sẽ
  giải phóng trước khi gọi controller xoá. Thư mục `versions/` trống hiện trạng thái rỗng
  hướng dẫn tải bản ở mục phía trên.

Giới hạn còn lại: xoá chỉ đụng thư mục con trong `versions/` — libraries/assets dùng chung
(ở `games/`/instance của engine) và mods/saves không bị xoá nên dung lượng thực giải phóng
có thể nhỏ hơn dung lượng thư mục hiển thị nếu thư mục loader dùng chung file ngoài;
nhận diện loại là heuristic theo tên + `<id>.jar` chứ không parse `<id>.json` như Zalith nên
thư mục lạ có jar sẽ hiện Vanilla; chưa có đổi tên/sao chép phiên bản như
`VersionsManager.renameVersion/copyVersion` gốc.

### 4. Kiểm chứng đợt Phase 11

- `ModelsTest` thêm 1 test (tổng 17), `installedVersionsListClassifiesSizesAndDeletesOnlyDirectChildren`:
  thư mục tạm giả lập `versions/` với vanilla đủ file (jar+json+file cháu, dung lượng 115),
  vanilla phổ biến chỉ có json, `fabric-loader-…`, `quilt-loader-…`, `forge-47.2.0`,
  `neoforge-21.1.77` (có cả jar — tiền tố loader vẫn thắng), thư mục rỗng không jar/json
  (Khác), thư mục tuỳ biến có jar (Vanilla) và file lẻ ở tầng trên (bị bỏ qua); assert đúng
  loại/`<id>.jar`/`<id>.json`/dung lượng/lần sửa. Xoá: chặn bản đang dùng và loader được
  ghim khi nằm trong tập in-use; chặn tên rỗng/`.`/`..`/`/`/`../outside`/đường cháu/file lẻ/
  thư mục không tồn tại (thư mục ngoài `versions/` nguyên vẹn); xoá đúng thư mục con trả
  37 byte (neoforge 30+7) và thư mục rỗng trả 0.
- Lệnh xanh: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests
  "com.ellenjoe.launcher.GameEngineTest" --tests "com.ellenjoe.launcher.ModelsTest" --tests
  "com.ellenjoe.launcher.NativeCoreFallbackTest" :app:lintDebug` — **BUILD SUCCESSFUL**
  (GameEngineTest 39 + ModelsTest 17 + NativeCoreFallbackTest 3 đều 0 failures; lint 0 error).
  Không commit/push, không chạy assemble native trong máy theo yêu cầu.
- Chưa kiểm chứng trên máy thật: liệt kê/xoá thư mục versions thật của app sau một lượt
  tải vanilla+loader, xoá loader cũ không còn hồ sơ nào ghim rồi chơi lại (engine phải tự
  tải lại loader) — cần máy thật như các phase trước.

## Phase 12 wiring (đã làm) — Đổi tên/nhân bản phiên bản đã cài + xuất/nhập hồ sơ zip

Ngày làm: 16/12/2026 · Nền: commit `15790e1` (0.4.0 Phase 11 xanh trên GitHub). Phạm vi sửa:
`data/AppFileManager.kt`, `data/Models.kt` (encode/decode một hồ sơ cho export),
`ui/AppController.kt` (chỉ phần hồ sơ/phiên bản), `ui/screens/VersionsScreen.kt`,
`ModelsTest`, tài liệu này. Không sửa GameActivity/engine/download.

### 1. Đối chiếu Zalith gốc và khác biệt chủ đích của Ellen

Zalith gốc có `VersionsManager.renameVersion`/`copyVersion`
(`game/version/installed/`): đổi tên thư mục phiên bản rồi đổi luôn file
`<id>.json`/`<id>.jar` bên trong cho khớp tên mới; nhân bản (`copyAllFile`)
chép cả thư mục rồi đổi tên hai file đó ở bản chép. Ellen làm theo đúng ý
tưởng file đi kèm đó trong logic thuần của mình, nhưng khác ở các điểm an
toàn: Zalith **xoá thẳng thư mục đích** nếu đã tồn tại khi đổi tên, còn
Ellen chặn ghi đè; tên mới phải qua kiểm tra ký tự cấm; bản/copy đang bị
ghim/đang dùng bị chặn có thông báo rõ. Giao diện là kiểu Ellen hiện có
(nút + dialog trong mục "Phiên bản đã cài trên máy"), không bê UI Zalith.

### 2. Logic thuần (test JVM được bằng thư mục tạm)

- `AppFileManager.installedVersionIdError(id)` / `isValidInstalledVersionId(id)`:
  chặn tên rỗng sau trim, `.` hay chứa `..`, chứa `/`/`\`, chứa ký tự điều
  khiển; trả câu lỗi tiếng Việt để dialog báo ngay.
- `renameInstalledVersion(versionsDir, oldId, newId, inUseIds): Boolean`:
  chỉ thư mục con trực tiếp trong `versionsDir` (canonical của nguồn và
  đích đều phải nằm trực tiếp dưới canonical của `versionsDir`); chặn
  tên xấu, nguồn = đích, đích đã tồn tại (không ghi đè như Zalith) và
  `oldId` thuộc `inUseIds` (tập đang dùng do caller tính như Phase 11).
  Đổi thành công thì rename thư mục và rename cả `<oldId>.jar`/`.json`
  thành `<newId>.*` nếu có, giữ nguyên các file còn lại và nội dung json.
- `copyInstalledVersion(versionsDir, srcId, newId): Long`: chép đệ quy
  thư mục nguồn sang thư mục đích mới, bỏ qua file `.part`; file tầng
  trên `<srcId>.jar`/`json` được chép thành `<newId>.*`, file cháu khác
  giữ nguyên đường dẫn tương đối. Trả tổng byte đã chép (0 với thư mục
  nguồn rỗng), hoặc `-1` khi bị chặn (tên xấu, nguồn = đích, đích đã
  tồn tại, nguồn không phải thư mục thật) / chép lỗi giữa chừng (thư
  mục đích chép dở bị dọn đi).
- Định dạng zip v1 ở Models.kt: `encodeProfileExportJson(profile)` /
  `decodeProfileExportJson(raw)` — `profile.json` chứa đúng
  `{"format":"ellen-profile","version":1,"profile":{...}}` (cùng cách
  trim/ghi đủ trường như JSON hồ sơ đã lưu); decode chỉ chấp nhận đúng
  format + version 1 và tên/phiên bản không trống, còn lại trả null.
- `AppFileManager.exportProfileZip(profile, versionsDir, output): Long`
  ghi zip gồm `profile.json`, `README.txt` (nói rõ
  mods/resourcepacks/shaders dùng chung ở thư mục gốc của app nên
  **không** nằm trong zip) và `version/<profile.version>/` chứa toàn bộ
  thư mục `versions/<profile.version>/` nếu tồn tại trên máy lúc xuất
  (entry thư mục, sắp xếp theo đường dẫn tương đối); trả tổng byte đã
  ghi xuống `output` sau nén (đếm bằng stream bọc quanh output).
- `AppFileManager.importProfileZip(input, versionsDir): PlayerProfile?`
  giải nén vào thư mục tạm ngay trong `versionsDir` rồi mới chuyển thư
  mục phiên bản vào chỗ thật và luôn dọn thư mục tạm: chặn zip-slip
  (entry tuyệt đối, chứa đoạn `..`, segment rỗng, chứa `\`, và kiểm tra
  canonical của file đích nằm trong thư mục tạm), chỉ chấp nhận
  `profile.json` + `README.txt` (đọc bỏ qua) + các entry dưới `version/`,
  giới hạn 5000 entry và tổng dung lượng giải nén 2GB; dưới `version/`
  phải có đúng một thư mục con và thư mục đích
  `versions/<profile.version>` đã tồn tại thì từ chối (không ghi đè).
  Zip không kèm `version/` (chỉ `profile.json`) thì không đụng thư mục
  phiên bản nào, kể cả khi máy đích đã có sẵn bản đó.

### 3. Controller + UI (phong cách Ellen hiện có)

- `AppController.renameInstalledVersion(oldId, newId)`: chặn thêm ở
  controller như Phase 11 — bản đang dùng (`settings.selectedVersion`
  hoặc `version` của hồ sơ đang chọn) và loader đang được bất kỳ hồ sơ
  nào ghim, mỗi trường hợp một thông báo rõ; tập chặn này cũng truyền
  xuống hàm thuần. Chỉ khi đổi tên thành công mới cập nhật mọi hồ sơ
  (không phải hồ sơ đang chọn, hồ sơ đó đã bị chặn ở trên) đang dùng
  bản VANILLA cũ sang tên mới (lưu bền qua `saveProfiles`) và
  `settings.selectedVersion` nếu trùng; ghi log kèm số hồ sơ đã trỏ lại.
- `AppController.copyInstalledVersion(srcId, newId)`: chạy trên IO
  trong scope sẵn có của controller, không progress bar; trạng thái
  `copyingInstalledVersionId` khoá nút Nhân bản trong lúc chép và
  `installedVersionRefreshTick` tăng khi xong để danh sách tự làm mới.
- Xuất/nhập zip qua SAF chạy IO qua controller
  (`exportProfileZipTo`/`importProfileZipFrom`), trạng thái
  `profileZipBusy`/`profileZipMessage` hiện ngay dưới đầu mục Hồ sơ:
  nút "Xuất zip" trên thẻ hồ sơ mở `CreateDocument("application/zip")`
  với tên mặc định `ellen-<tên hồ sơ>.zip` (ký tự cấm tên file được thay
  bằng `_`); nút "Nhập hồ sơ" ở đầu mục Hồ sơ mở `OpenDocument`.
  Nhập xong trùng tên hồ sơ hiện có (không phân biệt hoa thường) thì
  báo rõ, giữ nguyên hồ sơ cũ không ghi đè và dọn thư mục phiên bản vừa
  giải nén nếu thư mục đó chưa có trước lần nhập; nhập thành công thì
  thêm hồ sơ vào danh sách và lưu bền (không tự chọn hồ sơ mới).
- `VersionsScreen`: mục "Phiên bản đã cài trên máy" thêm nút "Đổi tên"
  và "Nhân bản" cho mọi mục (hàng nút riêng dưới hàng Dùng bản này/Xoá
  để không tràn bề ngang). Bấm "Đổi tên" trên bản đang dùng/đang ghim
  hiện dialog chặn giải thích rõ (controller cũng chặn lớp hai); bản
  thường hiện dialog nhập tên mới. Cả hai dialog đổi tên/nhân bản đều
  validate ngay khi gõ (tên trống/xấu/trùng tên cũ/đã có thư mục đích)
  bằng lỗi đỏ dưới ô nhập và khoá nút xác nhận; dialog nhân bản gợi ý
  sẵn tên `<id>-copy`.

Giới hạn còn lại của đợt này: zip v1 **không** kèm mods/resourcepacks/
shaderpacks dùng chung ở thư mục gốc của app (README trong zip đã ghi
rõ) và cũng không kèm libraries/assets dùng chung của engine nằm ngoài
`versions/<id>/` — chuyển máy khác phải tự cài lại nội dung dùng chung
rồi mới chơi bằng hồ sơ đã nhập; đổi tên chỉ rename file
`<id>.jar`/`<id>.json` chứ không sửa nội dung bên trong json (giữ cách
làm của Zalith) nên các tham chiếu nội bộ kiểu id kế thừa trong json
vẫn là tên cũ; thư mục loader đổi tên tuỳ ý có thể không còn được engine
nhận diện theo quy ước đặt tên Phase 4/5; nhân bản chưa có progress bar
(chỉ có trạng thái "Đang nhân bản…" khoá nút); thư mục tạm giải nén nằm
trong `versionsDir` nên nếu app bị tắt ngang lúc nhập zip có thể sót
một thư mục `.ellen-profile-import-*` trong `versions/` (xoá tay được
như thư mục lạ ở Phase 11).

### 4. Kiểm chứng đợt Phase 12

- `ModelsTest` thêm 3 test (tổng 20):
  `profileExportJsonRoundTripsAndRejectsForeignFormats` (round-trip đủ
  `loaderVersion`/`jvmArgs`/`serverAddress`, từ chối format/version lạ,
  rác, tên/version trống, hồ sơ khuyết trường rơi về mặc định);
  `installedVersionsRenameAndCopyWithGuards` (đổi tên cả thư mục lẫn
  `<id>.jar`/`<id>.json`, giữ file còn lại; chặn tên
  rỗng/`.`/`..`/`a..b`/`a/b`/`a\b`/trùng tên cũ/trùng đích/chứa ký tự
  điều khiển, chặn bản nằm trong tập in-use và nguồn `../outside`;
  nhân bản đúng nội dung + đổi tên jar/json bản chép, bỏ `.part`, trả
  đúng tổng byte đã chép, chặn đích tồn tại/nguồn=đích/tên xấu/nguồn
  thiếu bằng -1, thư mục rỗng chép được 0 byte);
  `profileZipRoundTripsAndRejectsSlipAndOverwrite` (xuất zip đúng bộ
  entry `profile.json`/`README.txt`/`version/<id>/...` không có `mods/`
  và byte trả về bằng kích thước stream; nhập vào `versionsDir` mới
  decode ra đúng hồ sơ có loaderVersion/jvmArgs/server + đúng thư mục
  phiên bản; nhập lại khi đích đã có bị từ chối không ghi đè; zip chỉ
  có profile vẫn nhập được khi máy đích đã có sẵn thư mục phiên bản;
  chặn zip-slip `../evil`, entry tuyệt đối `/evil`, entry lạ `mods/...`
  và `profile.version` kiểu `../outside`, không sinh file ngoài đích,
  không sót thư mục tạm).
- Lệnh xanh: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests
  "com.ellenjoe.launcher.GameEngineTest" --tests "com.ellenjoe.launcher.ModelsTest"
  --tests "com.ellenjoe.launcher.NativeCoreFallbackTest" :app:lintDebug` —
  **BUILD SUCCESSFUL** (GameEngineTest 39 + ModelsTest 20 +
  NativeCoreFallbackTest 3 đều 0 failures; lint 0 error).
  Không commit/push, không chạy assemble native trong máy theo yêu cầu.
- Chưa kiểm chứng trên máy thật: đổi tên/nhân bản thư mục `versions/`
  thật của app rồi chơi lại bằng engine, và luồng SAF
  `CreateDocument`/`OpenDocument` của hệ điều hành (chọn vị trí lưu,
  ghi/đọc stream thật qua picker) — cần máy thật như các phase trước.

---

## Phase 13 wiring — Nguồn CurseForge bên cạnh Modrinth

Ngày làm: 16/12/2026 · Phạm vi sửa: `data/NetworkClients.kt`,
`data/SettingsStore.kt`, `ui/AppController.kt` (chỉ search/download routing),
`ui/screens/ContentScreen.kt`, test mới `NetworkClientsTest.kt`, tài liệu này.
Không sửa GameActivity/engine. Hành vi Modrinth mặc định giữ nguyên.

### 1. Client mới `CurseForgeClient` (cùng file với `ModrinthClient`)

- Dùng `HttpURLConnection` như `ModrinthClient`, không thêm dependency.
  Header `x-api-key` chỉ đặt trong request (key không nằm trong URL/log).
  Base: `https://api.curseforge.com/v1`.
- Search: `GET /mods/search` với `gameId=432` (Minecraft), `classId`
  theo tab, `index=0&pageSize=18`, `searchFilter` khi có query,
  `gameVersion` khi có bản game, `sortField`+`sortOrder=desc`
  (relevance→1 Featured, downloads→6 TotalDownloads, newest→11
  ReleasedDate; thêm được follows→2, updated→3 nếu caller truyền).
  Theo tài liệu chính thức (docs.curseforge.com/rest-api, mục Search Mods)
  thì `gameId` là bắt buộc; sắp xếp dùng `sortField`/`sortOrder` chứ
  không có `sortFollows`.
- Parse thuần tách riêng, nhận String JSON, không cần mạng/Android stub:
  `parseSearchJson(json, fallbackTab)` và `parseFilesJson(json,
  gameVersion, modLoaderType, title)` (dùng kotlinx.serialization Json,
  cùng mẫu thuần JVM của `SettingsStore`/`Models`). URL cũng dựng bằng
  hàm thuần `buildSearchUrl`/`buildFilesUrl` để test kiểm tra tham số.
- Mỗi kết quả search thành `ContentItem` với `slug="cf:<modId>"`,
  `title=name`, `description=summary`, `downloads=downloadCount`,
  `iconUrl=logo.url` (thiếu logo → null), `source="CurseForge"`,
  `apiType` suy từ `classId` trong JSON. Mục `isAvailable=false` bỏ qua.

### 2. Ánh xạ classId / loader đã dùng (đã đối chiếu)

classId Minecraft theo tài liệu CurseForge (khám phá qua
`GET /v1/categories?gameId=432`) và khớp `CurseForgeClassID` của
Zalith gốc — đủ cả năm loại của Ellen, **không loại nào phải ánh xạ
gần đúng**: Mod→6 (`mc-mods`), Modpack→4471 (`modpacks`),
Thế giới/Map→17 (`worlds`), Resource Pack→12 (`texture-packs`),
Shader→6552 (`shaders`).

`modLoaderType` (enum chính thức trong schema `ModLoaderType`):
Forge=1, Fabric=4, Quilt=5, NeoForge=6 (0=Any, 2=Cauldron,
3=LiteLoader không dùng ở UI Ellen). Hàm thuần
`modLoaderTypeFor(loader)` map chuỗi `forge/fabric/quilt/neoforge`
không phân biệt hoa thường; lạ/rỗng → null (không lọc).
Download chỉ lọc loader cho mod/modpack; resourcepack/shader/world
bỏ loader như yêu cầu.

### 3. Tải file và giới hạn downloadUrl

- Resolve: `GET /mods/{id}/files` với `gameVersion` + `modLoaderType`
  (khi áp dụng), lấy từ slug `cf:<id>`. Hàm thuần
  `parseFilesJson` chọn lại ở client file mới nhất (`fileDate` giảm
  dần) khớp gameVersion và tên loader trong `gameVersions` của file
  (CF ghi cả loader như `"Fabric"` trong mảng này), rồi trả
  `downloadUrl` + `fileName` + `fileLength` + SHA-1 từ `hashes`
  có `algo=1`. Phần tải xuống thư mục theo `ContentTab` và kiểm
  SHA-1 sau tải dùng chung đường cũ của Modrinth trong
  `AppController.downloadContent` (phân nhánh theo `source`/slug).
- **Giới hạn downloadUrl null:** một số file CF trả `downloadUrl`
  rỗng/null (tác giả khoá tải ngoài qua API, hoặc file chưa được
  phân phối trực tiếp). Phase 13 báo lỗi tiếng Việt rõ ràng nêu
  nguyên nhân và hướng mở trang CurseForge trên trình duyệt tải
  thủ công, thay vì đoán URL. (Zalith gốc có đường suy diễn CDN
  `edge.forgecdn.net/files/<id/1000>/<id%1000>/<fileName>` khi
  downloadUrl thiếu; Ellen cố ý chưa dùng đường suy diễn này trong
  Phase 13 để tôn trọng lựa chọn khoá tải của tác giả — cân nhắc
  lại ở đợt sau nếu muốn khớp Zalith hơn.)

### 4. API key, điều phối và UI

- Key lưu bền ở `AppSettings.curseForgeApiKey` (kotlinx.serialization
  như các trường Phase 8+; JSON cũ thiếu → rỗng; trim khi ghi/đọc).
  Key không ghi vào log (mọi log chỉ ghi "chưa có key"/tên mục).
- `AppController.searchContent(..., source="modrinth")`: tham số
  nguồn mới mặc định Modrinth để không phá điểm gọi cũ.
  Quyết định nguồn là hàm thuần `contentSourceFor(source, key)`:
  chọn CurseForge mà key rỗng → `CURSEFORGE_MISSING_KEY`, không gọi
  mạng, báo `CURSEFORGE_MISSING_KEY_MESSAGE` ("Chưa có CurseForge
  API key...") và rơi về danh sách mẫu ngoài tuyến như đường lỗi
  mạng của Modrinth trước đây. `downloadContent` phân nhánh
  CurseForge theo `source=="CurseForge"`/slug `cf:`; thiếu key lúc
  tải cũng báo cùng câu lỗi đó.
- UI: hàng chip "Nguồn: Modrinth | CurseForge" ngay trên hàng Sắp
  xếp (đổi nguồn tìm lại ngay; mọi điểm gọi tìm/tải cũ tự kèm
  nguồn hiện tại). Chọn CurseForge mà chưa có key hiện thẻ nhỏ
  gồm ô nhập key (ẩn ký tự), nút "Lưu key" và dòng hướng dẫn
  "Lấy key tại console.curseforge.com, chỉ lưu trên máy này."
  Đã có key thì hiện dòng "Đang dùng nguồn CurseForge" + nút
  "Đổi key" (mở lại ô nhập). Bố cục còn lại giữ nguyên.
- Cách lấy API key: đăng nhập tại **console.curseforge.com**
  (CurseForge for Studios console được tài liệu chính thức dẫn
  tới cho việc tạo API key trong header `x-api-key`), tạo key
  theo tài khoản của mình rồi dán vào ô ở thẻ trên. Key chỉ dùng
  để gọi `api.curseforge.com` từ máy này.

### 5. Kiểm chứng đợt Phase 13

- Test mới `NetworkClientsTest` (6 test): parse search mẫu (có/không
  logo, downloads, slug `cf:`, apiType theo classId); parse danh
  sách file chọn đúng bản Fabric/1.21.4 mới nhất khớp (loại bản
  Forge mới hơn và bản Fabric của 1.21.1), đúng SHA-1 algo=1;
  file thiếu downloadUrl và không khớp phiên bản đều lỗi tiếng
  Việt rõ; ánh xạ classId đủ 5 tab + loader→modLoaderType +
  URL search/files; thiếu key → quyết định thuần
  `CURSEFORGE_MISSING_KEY`/`shouldCallCurseForge=false` không gọi
  mạng, nguồn mặc định vẫn Modrinth; `curseForgeApiKey` round-trip
  và JSON cũ thiếu trường đọc ra rỗng.
- Lệnh xanh: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
  --tests "com.ellenjoe.launcher.GameEngineTest" --tests
  "com.ellenjoe.launcher.ModelsTest" --tests
  "com.ellenjoe.launcher.NativeCoreFallbackTest" --tests
  "com.ellenjoe.launcher.NetworkClientsTest" :app:lintDebug` —
  **BUILD SUCCESSFUL** (GameEngineTest 39 + ModelsTest 20 +
  NativeCoreFallbackTest 3 + NetworkClientsTest 6 đều 0 failures;
  lint 0 error). Không commit/push,
  không chạy assemble native trong máy theo yêu cầu.
- Chưa kiểm chứng trên máy thật: gọi search/file thật bằng API key
  thật của người dùng (key thuộc tài khoản từng người, không đóng
  gói trong repo như `BuildKeys.CURSEFORGE_API` cũ của Zalith),
  tải một mod CF vào máy rồi chạy bằng engine, và các file bị
  khoá downloadUrl ở trên — cần máy thật + key thật như các phase
  trước.

## Phase 14 wiring — Cách ly thư mục game theo hồ sơ (mặc định tắt)

Ngày làm: 16/12/2026 · Nền: commit `01f26d5` (0.4.0 Phase 13 xanh trên GitHub). Phạm vi sửa:
`data/Models.kt`, `data/engine/ZalithMappings.kt`,
`data/engine/ZalithGameEngine.kt`, `ui/AppController.kt` (chỉ hồ sơ/gameHome/tải
phiên bản), `ui/GameActivity.kt` (chỉ ghi chú đồng bộ), `ui/screens/VersionsScreen.kt`
(checkbox + chip), `ui/screens/HomeScreen.kt` (chỉ điểm gọi `isVersionInstalled`
theo hồ sơ), test `ModelsTest`/`GameEngineTest`, tài liệu này. Không sửa mã Zalith
đã chép, không xoá `zalith-engine/`, giữ nguyên header GPL.

### 1. Dữ liệu hồ sơ

- `PlayerProfile` thêm trường **cuối cùng** `isolated: Boolean = false`
  (sau `serverAddress` của Phase 9) để không phá các điểm dựng hồ sơ theo vị
  trí cũ. `PlayerProfileJson` có mặc định `false` tương ứng: JSON cũ thiếu
  trường (mọi hồ sơ trước Phase 14) đọc ra `false` = dùng thư mục gốc như
  trước, không đổi hành vi và không di chuyển dữ liệu cũ. Encode luôn ghi
  cả `"isolated":false/true`; JSON xuất hồ sơ zip v1 (Phase 12) cũng mang cờ
  này qua lại cho nhất quán (nội dung instance không nằm trong zip v1 như cũ).
- Hai hàm thuần mới trong `ZalithMappings`:
  - `sanitizeInstanceDirName(name)`: giữ chữ/số (kể cả chữ có dấu), `_`, `-`;
    mọi ký tự còn lại (khoảng trắng, `/`, `\`, `:`, dấu chấm, ký tự cấm tên
    file, control) thành `_`; cắt `_` thừa ở hai đầu, tối đa 64 ký tự; rỗng
    hoặc toàn ký tự cấm -> `"profile"`. Kết quả không bao giờ là `.`/`..` và
    không chứa phân tách đường dẫn.
  - `resolveGameHome(filesDir, profile)`: không isolated -> `filesDir`
    nguyên vẹn; isolated -> `filesDir/instances/<tên đã chuẩn hoá>/`. Hàm
    chỉ dựng đường dẫn (không tạo thư mục) để test JVM thuần được; engine
    và `AppController` tạo thư mục khi dùng thật. Thư mục còn tồn tại trên
    đĩa dù hồ sơ được xoá khỏi danh sách hoặc cờ được tắt (xem mục 4).

### 2. Luồng chơi và đồng bộ nội dung

- `ZalithGameEngine.launch` tra hồ sơ theo `profileName` như Phase 7/9 rồi
  phân giải `gameHomeFile = resolveGameHome(filesDir, profile)` (không có
  hồ sơ -> `filesDir`). Khi isolated, engine tạo sẵn trong instance năm thư
  mục con chuẩn `versions/`, `mods/`, `saves/`, `resourcepacks/`,
  `shaderpacks/` trước khi `VersionsManager.loadVersion(gameHome, ...)`.
  `VersionConfig.isolationType` vẫn `DISABLE`: đó là cách ly *theo thư mục
  phiên bản* của Zalith (`getGameDir()` sẽ thành `versions/<id>/`), còn
  Phase 14 cách ly ở mức `gameHome`, nên `version.getGameHome()`/
  `getGameDir()` của cả bản vanilla lẫn bản loader (nạp cùng gameHome,
  `copyVersionConfig` chép nguyên `isolationType`/`customPath`) đều là thư
  mục instance khi bật cách ly — không sửa mã Zalith đã chép.
- Đồng bộ trước khi chơi giữ **nguyên cơ chế Phase 4**: `GameActivity.prepare`
  gọi `syncInstanceContent(cfg.version.getGameDir())`, nguồn là `filesDir`,
  kế hoạch thuần `ZalithMappings.planInstanceContentSync`. Không isolated:
  nguồn = đích nên kiểm tra cùng đường dẫn trong hàm thuần cho kế hoạch
  rỗng như trước. Isolated: đích là `instances/<tên>/` khác nguồn nên các
  file jar trong `mods/` và mọi mục còn bật trong `resourcepacks/`/
  `shaderpacks/` ở thư mục gốc được **chép** (không di chuyển, bản gốc giữ
  nguyên) vào instance nếu thiếu/khác kích thước, vẫn bỏ qua `.part` tải dở
  và file đã tắt `.disabled` như Phase 9. Game tạo/chơi save trong
  `<instance>/saves/` từ lúc này.

### 3. Tải phiên bản theo hồ sơ

- `AppController` thêm `selectedGameHome()`/`gameHomeForProfile(profile)`.
  `versionJar(id, gameHome)`, `isVersionInstalled(id, gameHome)`,
  `downloadVersionJar(id, gameHome)` là overload tường minh; bản không tham
  số gameHome giữ nguyên chữ ký cũ nhưng phân giải theo hồ sơ **đang chọn
  tại lúc gọi** (`downloadVersionJar` chụp `File` ngay khi bấm nên đổi hồ sơ
  giữa chừng không làm file lạc thư mục). Hồ sơ isolated tải jar+json vào
  `<instance>/versions/<id>/`; hồ sơ thường giữ nguyên
  `filesDir/versions/<id>/` như mọi bản trước. `VersionsScreen` (danh sách
  phiên bản gợi ý) và `HomeScreen` (nút Tải bản này/Chơi, dialog đã tải)
  dùng các bản này nên tự theo hồ sơ hiện tại; `HomeScreen` chỉ thêm khoá
  tính lại `remember` theo tên hồ sơ/cờ cách ly.
- Giới hạn còn lại của đợt này: danh sách "Phiên bản đã cài trên máy"
  (Phase 11: liệt kê/xoá/đổi tên/nhân bản) và `listInstalledVersions` vẫn
  đọc thư mục gốc `filesDir/versions/`; thư mục `versions/` của instance
  chưa hiện ở đó. Tải nội dung (mod/pack/shader ở màn Nội dung) vẫn xuống
  thư mục gốc rồi được đồng bộ-chép vào instance lúc chơi như mục 2, không
  tải thẳng vào instance.

### 4. Dung lượng, bật/tắt cách ly và dữ liệu cũ

- **Nhân đôi theo instance:** `libraries/` và `assets/` của Zalith đều suy từ
  `gameHome` (`BaseMinecraftDownloader(gameHome)` và completer của loader
  cũng vậy), nên hồ sơ isolated tải và giữ bản libraries/assets riêng trong
  instance — không dùng chung với thư mục gốc và không symlink trong đợt
  này. Mỗi instance cách ly tốn thêm dung lượng cho jar phiên bản của nó,
  bản libraries/assets đó và bản chép của mod/pack/shader đồng bộ sang.
  Đây là đánh đổi cố ý của cách ly ở mức gameHome; dùng chung
  libraries/assets là việc tối ưu riêng sau này nếu cần.
- **Bật/tắt không mất dữ liệu:** cờ đặt khi tạo hồ sơ (checkbox mặc định
  tắt) và đổi được ở dialog "Chi tiết" hồ sơ. Tắt cờ: lần chơi/tải tiếp theo
  dùng lại thư mục gốc và dữ liệu cũ ở đó nguyên vẹn; thư mục
  `instances/<tên>/` **vẫn nằm trên đĩa, không bị xoá hay khoá**. Bật lại
  đúng hồ sơ đó: đường dẫn instance xác định theo tên nên dùng lại đúng thư
  mục cũ (save/mod trong đó còn nguyên). Xoá hồ sơ cũng chỉ gỡ khỏi danh
  sách, không xoá thư mục instance. Đổi tên hồ sơ (tạo lại trùng tên không
  phân biệt hoa thường như đường `createProfile` cũ) trỏ sang thư mục theo
  tên mới; hai hồ sơ khác nhau nhưng chuẩn hoá về cùng một tên thư mục sẽ
  dùng chung instance — giới hạn đã chấp nhận của quy ước đặt tên này.
- **Không tự động di chuyển dữ liệu cũ:** đợt này tuyệt đối không chép/
  di chuyển/khoá `versions/`, saves hay mod nào từ thư mục gốc sang instance
  nào cả. Instance mới bắt đầu trống saves (thế giới mới tạo trong game sẽ
  nằm riêng), riêng mod/resourcepack/shader ở gốc được đồng bộ-*chép* lúc
  chơi như mục 2. Muốn bản game có trong instance thì chọn hồ sơ isolated
  rồi bấm tải bản đó (đi vào `<instance>/versions/<id>/`); muốn mang save cũ
  sang thì chưa có nút di chuyển chủ động trong đợt này — dữ liệu gốc vẫn
  nguyên vẹn để chơi bằng hồ sơ không cách ly bất cứ lúc nào.

### 5. UI

- Dialog "Tạo hồ sơ chơi mới" thêm checkbox "Cách ly thư mục game
  (mod/save riêng, tốn thêm dung lượng)", mặc định tắt; thẻ hồ sơ ở màn
  Phiên bản hiện chip "Cách ly" khi hồ sơ bật cờ. Dialog "Chi tiết" hồ sơ
  thêm cùng checkbox để bật/tắt lại (kèm ghi chú tắt không xoá instance).
  Không thêm màn hình mới, không đổi bố cục còn lại.

### 6. Kiểm chứng đợt Phase 14

- Test mới `ModelsTest`: round-trip hồ sơ `isolated=true` và `false`
  (kể cả qua JSON xuất zip v1), JSON cũ trước Phase 14 thiếu trường đọc ra
  `false` và ghi lại không trôi dữ liệu. Test mới `GameEngineTest`:
  `sanitizeInstanceDirName` (dấu cách, ký tự đặc biệt/phân tách, điều khiển,
  rỗng, toàn ký tự cấm, `.`/`..`, giới hạn độ dài); `resolveGameHome` hai
  trường hợp và tính xác định; kế hoạch đồng bộ khi đích là instance đã
  phân giải khác nguồn (file bật được chép vào `instances/<tên>/...`, file
  `.disabled` bỏ qua như Phase 9; không isolated thì kế hoạch rỗng) — dùng
  lại hai test đồng bộ Phase 4/9 đã có (`instanceSyncGatheringUsesModsJarsAndPackFiles`,
  `instanceSyncSkipsDisabledPacksAndMods`) làm nền, không viết cơ chế song song.
- Lệnh xanh: `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
  --tests "com.ellenjoe.launcher.GameEngineTest" --tests
  "com.ellenjoe.launcher.ModelsTest" --tests
  "com.ellenjoe.launcher.NativeCoreFallbackTest" --tests
  "com.ellenjoe.launcher.NetworkClientsTest" :app:lintDebug` —
  **BUILD SUCCESSFUL** (GameEngineTest 42 + ModelsTest 22 +
  NativeCoreFallbackTest 3 + NetworkClientsTest 6 đều 0 failures;
  lint 0 error). Không commit/push, không chạy assemble native trong máy.
- Chưa kiểm chứng trên máy thật: tạo hồ sơ cách ly rồi tải bản game + chơi
  (loader cài vào instance, libraries/assets tải riêng trong instance,
  đồng bộ mod/pack lúc mở game, save tạo riêng không thấy ở hồ sơ gốc),
  và bật/tắt lại cách ly trên máy thật như các phase trước.

## Phase 15 wiring — Quản lý phiên bản đã cài trong cả thư mục instance cách ly

Ngày làm: 16/12/2026 · Nền: commit `c913eb9` (0.4.0 Phase 14 xanh trên GitHub).
Phạm vi sửa: `data/AppFileManager.kt`, `ui/AppController.kt` (chỉ liệt
kê/xoá/đổi tên/nhân bản phiên bản), `ui/screens/VersionsScreen.kt` (chỉ
mục "Phiên bản đã cài trên máy"), `ModelsTest.kt`, tài liệu này. Không sửa
GameActivity/engine/download, không sửa `zalith-engine/`, giữ nguyên header
GPL. Vấn đề đóng ở đợt này: mục "Phiên bản đã cài trên máy" (Phase 11/12)
chỉ đọc `filesDir/versions/` nên bản game nằm trong
`instances/<tên>/versions/` của hồ sơ cách ly (Phase 14) không thấy,
không xoá/đổi tên/nhân bản được.

### 1. Logic thuần (`AppFileManager`)

- `InstalledVersionItem` thêm hai trường cuối có mặc định để điểm dựng cũ
  không vỡ: `gameHome: File` (mặc định suy từ thư mục cha của thư mục
  cha của `dir`, tức `<gameHome>/versions/<id>`), và
  `instanceName: String? = null` (null/rỗng = thư mục gốc). Thêm hai
  thuộc tính suy ra không nằm trong constructor: `versionsDir`
  (`File(gameHome, "versions")`) và `sourceLabel` (tên instance, hoặc
  "Thư mục chung" ở gốc). Hàm một thư mục `listInstalledVersions`
  giữ nguyên hành vi Phase 11, chỉ gắn thêm `gameHome` = thư mục cha
  của `versionsDir` và `instanceName = null`.
- Hàm mới `listInstalledVersionsInGameHomes(gameHomes, instanceNameForGameHome = mặc định)`:
  liệt kê `<gameHome>/versions/` của từng gameHome theo đúng thứ tự
  danh sách đã truyền (trong từng gameHome vẫn sắp theo tên như hàm
  một thư mục), mỗi mục gắn lại đúng gameHome nguồn và nhãn instance
  do lambda cấp. Nhãn mặc định `defaultInstanceNameForGameHome` suy
  từ đường dẫn: thư mục nằm trực tiếp trong `instances/` (khớp
  `ZalithMappings.INSTANCES_DIR_NAME`) thì là tên thư mục instance,
  còn lại null. GameHome trùng canonical (truyền lặp, symlink, hai hồ
  sơ chuẩn hoá về cùng instance) chỉ liệt kê một lần theo phần tử đầu;
  gameHome không tồn tại/không có `versions/` bỏ qua êm.
- Ba hàm `deleteInstalledVersionDir`/`renameInstalledVersion`/
  `copyInstalledVersion` giữ nguyên chữ ký và toàn bộ logic chặn/
  validate Phase 11/12 — chúng vốn nhận `versionsDir` tường minh nên
  chỉ cần gọi với `item.versionsDir` của đúng nguồn, không viết lại
  kiểm tra nào. Hệ quả: trùng tên đích chỉ chặn trong cùng
  `versionsDir`, khác gameHome không chặn nhau.

### 2. Controller (`AppController`)

- `listInstalledVersions()` nay tập hợp nguồn từ hồ sơ hiện có: thư
  mục gốc `filesDir` trước, rồi mỗi instance suy từ đúng các hồ sơ
  `isolated` qua `gameHomeForProfile`/`ZalithMappings.resolveGameHome`
  (bên trong dùng `sanitizeInstanceDirName`). Hai hồ sơ isolated chuẩn
  hoá trùng tên thư mục coi là một instance vật lý, chỉ liệt kê một
  lần và lấy tên hồ sơ đầu tiên làm nhãn `instanceName` hiển thị.
  Liệt kê không tạo thư mục instance nào (chỉ giữ việc đảm bảo
  `filesDir/versions/` tồn tại như trước).
- Tập đang dùng tính riêng theo từng gameHome
  (`inUseVersionIdsForGameHome`): chỉ hồ sơ mà `resolveGameHome` trỏ
  vào đúng gameHome đó mới góp `profile.version` và loader đang ghim
  của nó. Hồ sơ isolated chỉ chặn bản trong instance của nó, hồ sơ
  thường chỉ chặn bản ở gốc. Riêng gốc còn tính
  `settings.selectedVersion` toàn cục khi hồ sơ đang chọn dùng gốc
  (hoặc chưa có hồ sơ), giữ hành vi chặn Phase 11/12 cho bản gốc.
  Các helper công khai theo item/gameHome: `installedVersionUsingProfile`,
  `installedVersionPinningProfile(versionId, gameHome)`,
  `isInstalledVersionCurrent(item)`, `isSelectedGameHome(gameHome)`.
- Xoá/đổi tên/nhân bản có overload nhận `InstalledVersionItem` (hoặc
  `versionId + gameHome`) và truyền đúng `versionsDir` của gameHome
  đó xuống hàm thuần, kèm tập chặn riêng của gameHome: bản trùng tên
  ở nguồn khác không bị ngăn. Chữ ký cũ một-nhất-tham-số giữ nguyên,
  nay là trường hợp thư mục gốc. Ngoại lệ hành vi có chủ đích theo
  nguồn khi đổi tên: bản ở gốc đổi tên thành công vẫn trỏ lại mọi hồ
  sơ đang dùng bản vanilla đó và `settings.selectedVersion` như Phase
  12; bản trong instance CHỈ rename thư mục + file con
  `<id>.jar`/`<id>.json`, không sửa hồ sơ hay settings nào. Nhân bản
  ghi thêm `copyingInstalledVersionGameHome` để UI không tô trạng thái
  "đang nhân bản" lên bản trùng tên ở gameHome khác. Xuất/nhập zip hồ
  sơ Phase 12 không đổi (vẫn đọc/ghi thư mục gốc như cũ).

### 3. UI (`VersionsScreen`, chỉ mục "Phiên bản đã cài trên máy")

- Danh sách gom nhóm theo nguồn: controller trả liền nhóm (gốc trước,
  từng instance theo thứ tự hồ sơ) nên mục đầu mỗi nhóm hiện header
  nguồn kèm số bản, và từng thẻ có chip nguồn — "Thư mục chung" cho
  bản ở gốc, chip tên hồ sơ cho bản trong instance — cạnh chip loại
  (Vanilla/Fabric/…). Nhóm trống không có mục nào nên tự ẩn.
- Các nút Xoá/Đổi tên/Nhân bản gọi controller bằng cả
  `InstalledVersionItem` nên thao tác đúng thư mục của mục đó; dialog
  kiểm tra trùng tên chỉ trong cùng gameHome (tên đã có ở nguồn khác
  không chặn) và ghi rõ đường dẫn nguồn
  (`versions/<id>/` hoặc `instances/<tên thư mục>/versions/<id>/`).
  Dialog chặn xoá/đổi tên hiện đúng hồ sơ đang dùng/đang ghim trong
  chính nguồn đó. Nút "Dùng bản này" chỉ hiện cho bản vanilla đủ jar
  thuộc thư mục game của hồ sơ đang chọn (`isSelectedGameHome`) —
  muốn dùng bản trong instance của hồ sơ khác thì chọn hồ sơ đó ở
  mục Hồ sơ phía trên trước. Danh sách tính lại khi danh sách hồ sơ
  thay đổi (tạo hồ sơ cách ly / bật-tắt cờ) bằng cách gộp
  `profiles.toList()` vào khoá `key4` của `produceState` (API này chỉ
  có tối đa key4).
- Hành vi thư mục gốc giữ nguyên Phase 11/12: chip "Đang dùng"/"Đang
  ghim", chặn xoá/đổi tên bản đang dùng, đổi tên trỏ lại hồ sơ, nhân
  bản bỏ file `.part` trên luồng nền.

### 4. Kiểm thử JVM

- Test mới `ModelsTest.installedVersionsAcrossGameHomesListDeleteRenameCopyOnlyInTargetInstance`
  dựng `filesDir` giả lập gồm `versions/` gốc,
  `instances/inst-a/versions/`, `instances/inst-b/versions/` (cùng tên
  `1.20.1` ở cả ba nguồn) cộng một instance thiếu thư mục và một
  instance không có `versions/`: liệt kê đủ ba nguồn kèm đúng
  gameHome/versionsDir/nhãn, nguồn trùng chỉ một lần, nguồn thiếu bỏ
  qua êm; xoá bị chặn ở đúng instance đang dùng (`inUse` riêng) nhưng
  bản trùng tên ở gốc xoá được và ngược lại; đổi tên/nhân bản chỉ
  đụng thư mục đích (kể cả khi tên đích đã tồn tại ở gốc), thư mục
  gốc và instance còn lại nguyên vẹn. Logic tính tập `inUse` theo hồ
  sơ nằm ở controller (cần Android `Context`) nên không có test JVM
  riêng; phần thuần kiểm chứng ở trên bao phủ cơ chế truyền đúng
  `versionsDir` + tập chặn riêng.

### 5. Kiểm chứng đợt Phase 15

- Lệnh `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests
  "com.ellenjoe.launcher.GameEngineTest" --tests
  "com.ellenjoe.launcher.ModelsTest" --tests
  "com.ellenjoe.launcher.NativeCoreFallbackTest" --tests
  "com.ellenjoe.launcher.NetworkClientsTest" :app:lintDebug` chạy ở
  worktree sạch tại `c913eb9` + riêng patch Phase 15 (cây chính đang có
  thay đổi đồng thời ngoài phạm vi đợt này): compile xanh; test xanh —
  GameEngineTest 42 + ModelsTest 23 (gồm test Phase 15 mới) +
  NativeCoreFallbackTest 3 + NetworkClientsTest 6, tất cả 0 failures /
  0 errors (đọc từ `app/build/test-results/testDebugUnitTest/*.xml`).
  `lintDebug` đã chạy tới khâu `lintAnalyzeDebug` nhưng bị dừng trong lượt
  chốt khẩn phát hành (tranh chấp tiến trình build của phiên chính, chưa
  kịp sinh báo cáo lint) — cần chạy lại trọn vẹn trước khi phát hành.
- Chưa kiểm chứng trên máy thật: tạo hồ sơ cách ly, tải bản vào
  instance rồi xoá/đổi tên/nhân bản ngay trên máy như các phase trước.

### 6. Giới hạn còn lại

- Instance chỉ hiện trong danh sách khi còn hồ sơ `isolated` trỏ vào
  nó: xoá hồ sơ cách ly hoặc tắt cờ cách ly thì thư mục
  `instances/<tên>/versions/` còn nằm trên đĩa nhưng không hiện ở mục
  này (quy ước suy nguồn từ hồ sơ của đợt này). Muốn quản lý thư mục
  instance mồ côi thì cần đợt riêng quét `instances/` trên đĩa.
- Hai hồ sơ isolated chuẩn hoá trùng tên thư mục dùng chung một
  instance và một nhãn (hồ sơ đầu tiên) — giới hạn đặt tên đã ghi từ
  Phase 14, không đổi ở đợt này.
- Đổi tên bản trong instance không sửa hồ sơ nào theo thiết kế: hồ sơ
  của instance đó (nếu không bị chặn vì đang dùng đúng bản đó) vẫn
  trỏ tên cũ; người dùng tự chọn lại bản mới cho hồ sơ khi cần.
- Xuất/nhập zip hồ sơ (Phase 12) vẫn chỉ mang thư mục phiên bản ở
  thư mục gốc như cũ; bản trong instance không nằm trong zip v1.

---

*Tài liệu đối chiếu với `docs/ENGINE_RESEARCH.md` (nghiên cứu lõi Amethyst/Pojav trước đó): đợt này bổ sung
đường Zalith-2 (GPL-3.0) theo yêu cầu riêng; khuyến nghị giấy phép trong tài liệu cũ vẫn giữ nguyên hiệu lực —
đặc biệt cảnh báo dùng mã GPL thì toàn bản phân phối thành GPL-3.0 (mục 3.1 ở trên).*
