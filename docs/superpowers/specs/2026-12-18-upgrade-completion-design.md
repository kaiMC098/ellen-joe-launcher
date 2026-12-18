# Hoàn thiện đợt nâng cấp Ellen Joe Launcher (lần thử lại — phạm vi mở rộng)

- Ngày: 2026-12-18
- Spec gốc: `prompt nâng cấp Ellen joe launcher.txt` (file đính kèm)
- Plan cũ (chưa duyệt): `docs/superpowers/plans/2026-12-17-ellen-joe-launcher-upgrade-plan.md`

## Ý định / lý do

Đợt nâng cấp trước đã viết một lượng lớn code nhưng **dự án hiện không biên dịch được** và nhiều tính năng mới chỉ có backend/cài đặt mà chưa có giao diện hoặc chưa nối vào luồng chạy. Người dùng yêu cầu "thử lại" theo hướng: giữ nguyên tính năng cũ, bỏ qua những mục prompt mà dự án đã có, tập trung sửa lỗi và hoàn thiện phần dang dở.

## Mục tiêu

1. `compileDebugKotlin` và `assembleDebug` chạy thành công; không lỗi biên dịch từ code của đợt trước.
2. Các backend đã viết được nối vào UI và hoạt động thật: hoạt ảnh model skin, chế độ máy yếu, kiểm tra/sửa cấu hình, hướng dẫn lần đầu.
3. Không làm trùng các tính năng đã có (xem danh sách bỏ qua bên dưới).
4. Hiệu ứng Noel đã được tắt giữ nguyên; không khôi phục.
5. Thêm hàng đợi tải xuống có tạm dừng/tiếp tục/tải lại khi lỗi mạng.
6. Thêm trình quản lý file trong launcher (mở/các thư mục game, mod, resource pack, shader, world).
7. Hoàn thiện backup/restore: instance (nhập ZIP), thế giới, control, cài đặt.
8. Thêm thông báo cập nhật cho modpack và phiên bản Minecraft (bên cạnh launcher/mod đã có).
9. Thêm live TikTok: kết nối bằng username, nhận bình luận/quà/tương tác, overlay có thể tắt, tối ưu để không làm lag game.
10. Hiện đầy đủ thông tin phiên bản (đã cài/chưa, dung lượng tải, ngày phát hành, loại).
11. Mô tả rõ từng renderer theo loại máy trong phần chọn.
12. Công cụ sửa lỗi tự động thật sự (Java, loader, thư viện, file hỏng, dependency).
13. Tiếng Việt là ngôn ngữ mặc định và có ô chọn loader Quilt khi tạo instance.
14. Có cài đặt FPS trong game; rà soát giao diện và từng điều khiển trong cài đặt; tối ưu khởi động/tải game; kiểm tra dung lượng trước khi tải modpack.
15. Gợi ý mod fix lag theo cả phiên bản Minecraft lẫn loader; live TikTok hỗ trợ nhập sessionId tuỳ chọn để kết nối ổn định hơn.

## Không làm (non-goals)

- Không dùng API TikTok chính thức (không tồn tại cho trường hợp này); dùng thư viện nguồn mở `TikTokLiveJava` qua JitPack, kết nối bằng **username** thay vì đăng nhập tài khoản TikTok thật. Ghi rõ rủi ro: giao thức nội bộ của TikTok có thể thay đổi.
- Không thay thế các luồng đã ổn: version list, Modrinth/CurseForge, instance, loader, control editor/store, renderer, account, crash log, resource manager, plugin/add-on hiện có.
- Không tự động cài mod bắt buộc; mọi gói mod vẫn để người dùng chọn từng mục (theo spec).

## Điều kiện / ràng buộc

- Kotlin + Jetpack Compose, minSdk 26, targetSdk 34, compileSdk 37; giữ kiến trúc `LauncherSettings` + `SettingsManager` + manager/service hiện có.
- Không đụng vào file gốc đính kèm của người dùng.
- Mọi thay đổi lớn phải ghi chú trong code/doc để dễ kiểm tra.
- Ưu tiên: lỗi crash/build → nối backend đã viết → rà soát giao diện.

## Cách tiếp cận đã chọn

Đã cân nhắc 3 cách; người dùng ban đầu chọn cách 1, sau đó **nâng lên cách 2 (phạm vi mở rộng)**:

1. **Sửa & hoàn thiện nền tảng dang dở.** Sửa 7 lỗi biên dịch, nối backend đã có vào UI. Làm nền tảng cho các bước sau.
2. **Mở rộng: làm cả các mục còn thiếu (được chọn).** Giữ toàn bộ cách 1, rồi thêm hàng đợi tải, file manager, backup/restore, thông báo cập nhật và live TikTok. Chia nhiều phase, build kiểm tra sau mỗi phase.
3. Bỏ hết code chưa commit làm lại: lãng phí phần đã viết, bị loại.

## Các hạng mục đã có trong dự án (bỏ qua / chỉ rà soát)

Theme màu + 4 wallpaper 4K + custom ảnh/GIF/MP4; skin 3D; version release/snapshot/beta/alpha + tìm kiếm/lọc; Modrinth + CurseForge; instance tạo/sửa/xóa/clone/xuất ZIP + 5 loader; dependency & update mod; control editor + preset + kho control + mã chia sẻ `EJC1:`; renderer tự chọn + 3 chế độ hiệu năng; tài khoản Microsoft/Ely.by/offline; crash log + advisor + mclo.gs; resource/shader/world/skin/cape; plugin/add-on; xác nhận xóa instance.

## Chi tiết công việc cần làm

### A. Sửa lỗi biên dịch (bắt buộc, làm đầu tiên)

- `core/perf/ConfigDoctor.kt`: `autoFix` hiện có kiểu `(Context) -> String` nhưng gọi `JavaRuntimeManager.extractRuntime(...)` là hàm `suspend`. Đổi kiểu thành `suspend (Context) -> String` và xử lý `Result` trả về; mọi nơi gọi `autoFix` phải nằm trong coroutine.
- `ui/dialogs/ControlStoreDialog.kt` (6 dòng 169, 472, 473, 474, 549, 550): truyền `singleLine = ...` vào `NuxTextField` nhưng composable này không có tham số đó. Thêm tham số `singleLine: Boolean = true` vào `NuxTextField` (`ui/components/NuxComponents.kt`) và chuyển tiếp tới `BasicTextField` bên trong; với `singleLine = false` dùng `maxLines = 4` để ô mô tả/tã mã nhiều dòng hoạt động đúng (hiện bị ép một dòng).
- Chạy lại `sh gradlew compileDebugKotlin --offline` sau mỗi nhóm sửa.

### B. Nối hoạt ảnh skin vào model ở Home

- `ui/screens/AccountsScreen.kt` — `AccountSkinPreview` (dùng cho Home lẫn trang Accounts): đọc `LauncherSettings.skinAnimationEnabled` / `skinAnimationPose` từ `SettingsManager`; bật hoạt ảnh tại Home và trang Accounts, **không** áp dụng cho `NuxWardrobeDialog` (dialog này đã có bộ chọn hoạt ảnh riêng). Đây là quyết định của người viết doc để khớp với mô tả "Trang chủ và Tài khoản" trong Settings.
- Truyền thêm `pose` + `phase` xuống `drawSkin3D`; dùng `rememberInfiniteTransition` + `animateFloat` để tạo pha lặp, tắt khi `skinAnimationEnabled == false`, `lowEndMode == true` hoặc `uiAnimations == false`.
- Trong `drawSkin3D`, áp dụng dịch/góc nhỏ cho các `SkinBox` (tay, chân, đầu, thân) theo tư thế:
  - `idle` → thở nhẹ (thân/đầu dao động rất nhỏ)
  - `wave` → xoay một cánh tay
  - `run` → chân/tay đan xen
  - `dance` → thân nghiêng + hai tay đung đưa
  - `sit` → hạ thân, gập chân
  - `eat` → đưa tay lên đầu theo nhịp
  - `work` → vung tay như đang đập/đào
- Giữ nguyên phần render Canvas hiện tại và khả năng xoay bằng kéo; không thay bằng WebView (`PlayerSkin`) để tránh thay đổi cảm giác và tăng tải.

### C. Nối các cài đặt còn "chỉ là field"

- `ui/screens/SettingsScreen.kt` → tab Hiệu năng: thêm công tắc **Chế độ máy yếu** gọi `SettingsManager.applyLowEndMode(context, enabled)`. **Quyết định kỹ thuật:** `applyLowEndMode` là nơi ghi duy nhất; không gọi `commitSettings()` ngay sau đó vì hàm này dựng lại settings từ các biến local cũ và sẽ ghi đè các giá trị vừa áp dụng. Thay vào đó đồng bộ lại các biến local trong `SettingsScreen` từ giá trị trả về, rồi lưu nếu cần. Kèm mô tả rõ những gì bị tắt (hiệu ứng, hoạt ảnh, độ phân giải, RAM, GC).
- `SettingsScreen.kt` → tab Nâng cao: thêm nút **Kiểm tra & sửa cấu hình**. **Quyết định kỹ thuật:** chạy `SettingsManager.checkAndFixSettings()` trước để sửa các lỗi ở tầng settings, lấy danh sách kết quả; sau đó chạy `ConfigDoctor.inspect(context, InstanceManager.selectedInstance)` và gộp kết quả để hiển thị. Dùng `selectedInstance` (không truyền `null`) nếu không sẽ mất 4/6 nhóm kiểm tra (Java runtime, renderer, xung đột mod, thiếu jar). Mỗi `DiagnosticIssue` có nút "Sửa" gọi `autoFix` (suspend) trong coroutine; làm mới danh sách sau khi sửa.
- Giữ các field TikTok như hiện tại nhưng không hiển thị nút "đang live"; ghi chú trong code rằng đây là phần nền cho đợt sau.

### D. Hướng dẫn lần đầu (onboarding)

- Dùng field `LauncherSettings.onboardingCompleted` đã có. Thêm một dialog Compose đơn giản (4 trang, tiếng Việt dễ hiểu): (1) chọn/tải phiên bản Minecraft, (2) tạo instance, (3) chỉnh control, (4) hoàn tất → ghi `onboardingCompleted = true`.
- Hiển thị từ `MainActivity` với điều kiện `introDone && migrationIdle && !updateOpen && !whatsNewOpen && !onboardingCompleted` — tức là sau chuỗi `AmberStorageIntro → StorageMigration → AmberUpdatePrompt → AmberWhatsNewPrompt` để không chồng dialog. Đây là quyết định của người viết doc về vị trí trong chuỗi; dùng mẫu `enabled` giống `AmberUpdatePrompt`. Nút "Bỏ qua" cũng đánh dấu đã xem.
- Không thêm asset ảnh mới; dùng text + biểu tượng có sẵn.

### E. Rà soát nhỏ

- CurseForge khi thiếu API key: **quyết định của người viết doc** — giữ nút nguồn hiển thị nhưng khi bấm sẽ mở `CurseForgeKeyDialog` để nhập key, thay vì ẩn hoàn toàn như commit cũ `7ad3129` (ẩn sẽ mất luôn đường vào nhập key). Khi đã có key thì browse bình thường.
- Đảm bảo `lowEndMode` và `skinAnimationEnabled` không xung đột khi bật/tắt (applyLowEndMode đã đặt skinAnimationEnabled = false ở chế độ máy yếu).

### F. Hàng đợi tải xuống (download queue)

- Thêm `core/download/DownloadQueue.kt`: model `DownloadTask` (id, tên, URL, đích, trạng thái QUEUED/DOWNLOADING/PAUSED/DONE/ERROR, progress, bytes), với `Mutex`/`StateFlow` để điều phối tối đa 1–2 task cùng lúc.
- Tích hợp `ResilientHttp`/`LimitedInputStream` hiện có để ghi file theo stream, hỗ trợ `pause()`/`resume()`/`retry()`/`cancel()`; tự retry khi lỗi mạng với backoff; giữ nguyên kiểm tra dung lượng 500 MB hiện có trước khi xếp hàng.
- Giao diện `ui/dialogs/NuxDownloadQueueDialog.kt`: danh sách task, thanh tiến độ, nút tạm dừng/tiếp tục/tải lại/xóa; mở được từ ModsScreen và luồng tải game.
- Đảm bảo `DownloadKeepAliveService` vẫn giữ tiến trình khi app nền.

### G. Trình quản lý file trong launcher

- Thêm `ui/screens/FileManagerScreen.kt` (hoặc dialog) với danh sách thư mục nhanh: gốc launcher, `versions`, `instances/<name>/mods`, `resourcepacks`, `shaderpacks`, `saves`, `skins`, `capes`, `backups`.
- Dùng `InstanceManager.getNuxDir/getInstanceDir/openFolder` hiện có; cho phép sao chép/xóa/đổi tên tệp trong phạm vi thư mục launcher (có xác nhận khi xóa), mở tệp bằng SAF `ACTION_VIEW`.
- Đi sâu từng thư mục, hiện dung lượng; nút "Mở bằng ứng dụng ngoài" cho `.jar/.zip/.png`.

### H. Backup & restore đầy đủ

- Instance: bổ sung `InstanceManager.importInstanceZip(context, zipUri)` (đối xứng với `exportInstanceZip`), xử lý trùng tên, kiểm tra cấu trúc zip, xác nhận trước khi ghi đè.
- Settings: `SettingsManager.exportSettingsBackup()` / `importSettingsBackup(uri)` (JSON, có kiểm tra phiên bản schema).
- Control: đã có file backup + share code; thêm nút khôi phục từ file rõ ràng trong `NuxControlPresetsDialog`.
- World: đã có `WorldExporter`/`WorldInstaller`; thêm nút nhập/khôi phục trong màn hình quản lý thế giới.
- Tất cả thao tác ghi đè đều có hộp xác nhận; ghi log thao tác.

### I. Thông báo cập nhật modpack & phiên bản

- Dùng hạ tầng `UpdateManager`/`UpdateChecker` và `ModUpdatePlanner` hiện có; mở rộng `core/update/` với `ContentUpdateChecker`: đối chiếu modpack đã cài với phiên bản mới trên Modrinth/CurseForge và đối chiếu MC version manifest.
- Hiển thị badge/count trên thanh điều hướng và dialog cập nhật riêng, không chồng lên dialog cập nhật launcher.

### J. Live TikTok

- Thêm dependency JitPack `com.github.jwdeveloper.TikTok-Live-Java:Client:1.13.0-Release` (MIT) vào `settings.gradle.kts` + `app/build.gradle.kts`; cần network khi build (đã có sẵn cache cho phần cũ).
- `core/streamer/TikTokLiveManager.kt`: kết nối theo `tiktokLiveUsername` bằng `TikTokLive.newClient(...)`, lắng nghe `onComment/onGift/onRoomInfo/onJoin/onFollow/onError/onDisconnected`, đưa sự kiện vào `StateFlow`, tự reconnect có backoff, **dừng hẳn** khi tắt overlay hoặc khi vào game nếu `lowEndMode`.
- Mở rộng kết nối: thêm field `tiktokSessionId` (tuỳ chọn) trong `LauncherSettings`, cho người dùng dán `sessionId`/cookie trong phần cài đặt live để nhận đủ bình luận và kết nối ổn định hơn (thư viện hỗ trợ `settings.setSessionId(...)`). Không lưu cookie dạng plaintext vào log; ghi chú rõ rủi ro và cách lấy sessionId. Không yêu cầu đăng nhập tài khoản TikTok chính thức.
- `ui/streamer/TikTokLiveOverlay.kt` + phần cài đặt trong `SettingsScreen`: nhập username, công tắc bật/tắt overlay, hiện trạng thái kết nối + vài sự kiện gần nhất; chỉ chạy khi `tiktokLiveOverlayEnabled = true`, giới hạn số sự kiện lưu (tránh leak) và chạy trên `Dispatchers.IO`.
- Ghi chú rõ trong README/doc: API không chính thức, có thể hỏng khi TikTok đổi giao thức.

### K. Các mục bổ sung theo yêu cầu người dùng

- **K1 — Thông tin phiên bản trước khi tải:** trong `CreateInstanceScreen`, mỗi `VersionItem` hiển thị badge Đã cài/Chưa cài, ngày phát hành, loại (release/snapshot/beta/alpha). Lấy dung lượng tải ước tính từ `VersionDetail` (tổng kích thước client + assets + libraries) hoặc từ API nếu có; nếu không có số liệu chính xác, hiển thị rõ "đang tính…" rồi cập nhật sau khi chọn, không bịa số.
- **K2 — Mô tả renderer:** bổ sung `description`/`deviceHint` vào `NuxRendererRegistry.RendererInfo` (ví dụ: GL4ES cho máy yếu/MC cũ; Zink/Vulkan cho Adreno mạnh; MobileGlues cho MC mới; LWJGL mặc định). Hiện dưới dạng text dễ đọc trong phần chọn renderer, kèm khuyến nghị tự động.
- **K3 — Sửa lỗi tự động thật sự:** mở rộng `ConfigDoctor` và `core/crash/CrashRecovery` với các `autoFix` có thật: (a) tự giải nén Java runtime thiếu, (b) đổi loader instance sai sang loader tương thích với mod đã cài, (c) tải lại thư viện/LWJGL bị thiếu, (d) tải lại file jar/client hỏng, (e) tự cài dependency mod bị thiếu qua `NuxModManager.downloadVersionAndDependencies`. Mọi autoFix đều có xác nhận và log kết quả; không tự ý xóa mod của người dùng.
- **K4 — Tiếng Việt + Quilt:** đặt `vi` làm ngôn ngữ mặc định khi chưa có lựa chọn người dùng (giữ nguyên khả năng đổi sang en/es/fil/pt/th/zh), rà soát các chuỗi gốc tiếng Indonesia còn lộ ra ở màn hình mới; thêm ô loader **Quilt** trong `CreateInstanceScreen` cạnh Fabric/Forge/NeoForge/Vanilla và đảm bảo `effectiveLoader = "quilt"` đi đúng luồng cài đặt.
- **K5 — Lọc mod fix lag theo phiên bản MC:** `SmartModPacks.suggestionsFor()` hiện chỉ lọc loader. Bổ sung `supportedMcVersions`/khoảng phiên bản cho mỗi mod trong catalog và lọc theo `instance.mcVersion` (xử lý cả khoảng "1.21+" lẫn mod chỉ có bản cũ); hiển thị rõ lý do khi một mod bị ẩn. Tránh đề xuất sodium/iris cho phiên bản không tương thích.

### L. Các mục còn sót lại sau khi đối chiếu từng dòng prompt

- **L1 — Cài đặt FPS:** thêm `fpsCap` vào `LauncherSettings` (0 = không giới hạn), ghi vào `options.txt`/thông số khởi chạy game; thêm dòng chọn FPS trong Settings › Hiệu năng cạnh độ phân giải. Phân biệt rõ với `lockRefresh60` (khóa tần số quét màn hình).
- **L2 — Rà soát giao diện toàn app:** đi qua các màn hình chính (Home, CreateInstance, Mods, Accounts, Settings, Control editor), đảm bảo touch target tối thiểu 48dp, khoảng cách/nội dung đồng bộ, hiển thị tốt cả màn hình nhỏ lẫn lớn; sửa các chỗ lệch. Không thiết kế lại từ đầu những chỗ đã ổn.
- **L3 — Rà soát cài đặt:** kiểm tra từng nút/công tắc/tùy chọn trong `SettingsScreen` có lưu và áp dụng thật không (đặc biệt RAM, Java, thư mục game, độ phân giải, FPS, renderer, ngôn ngữ, reset); sửa các điều khiển không hoạt động.
- **L4 — Hiệu năng khởi động/tải game:** giữ `profileinstaller` và `CacheSweeper`; rà các tác vụ nặng chạy ngay lúc mở app, chuyển sang lazy/background; ghi rõ các thay đổi giảm crash.
- **L5 — Kiểm tra dung lượng trước khi tải modpack:** áp dụng cùng ngưỡng 500 MB của `MinecraftDownloader` cho luồng cài modpack trong `CreateInstanceScreen`/`ModsScreen`, báo lỗi tiếng Việt dễ hiểu.
- **L6 — Danh mục test chính:** tải phiên bản, tạo instance, tải modpack, chỉnh control, chạy game, renderer, settings, live TikTok. Lưu ý: môi trường này không chạy được app Android/game thật; kiểm tra bằng build + code review và ghi rõ những gì chưa test được trên máy thật.

## Kiểm tra sau khi làm

1. `sh gradlew compileDebugKotlin --offline` → hết lỗi biên dịch (riêng dependency TikTok cần tải qua mạng, chạy build online riêng).
2. `sh gradlew assembleDebug` → ra APK.
3. Build kiểm tra sau **mỗi phase** (A→B→C→D→E→F→G→H→I→J→K→L) để cô lập lỗi.
4. Rà soát bằng chạy thử/code review các luồng: Home skin chuyển động theo cài đặt; công tắc máy yếu đổi giá trị thật; config doctor hiện danh sách; onboarding chỉ hiện lần đầu; download queue pause/resume/retry; file manager mở đúng thư mục; import instance ZIP; thông báo cập nhật; TikTok overlay bật/tắt và không chạy khi vào game.
5. Ghi chú thay đổi vào `changelog/entries` và comment đầu file theo quy ước dự án.

## Phần còn lại cho người hiện thực

Quyết định nhỏ được phép tự xử lý: tên biến/composable cụ thể, màu nút, số trang onboarding, cách tách dialog thành file riêng. Mọi thay đổi làm ảnh hưởng tới API công khai (`LauncherSettings`, `SettingsManager`) phải ghi rõ trong code.
