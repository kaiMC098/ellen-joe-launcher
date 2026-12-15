# Ellen Joe Launcher

`ellen-joe-launcher` — Minecraft Java launcher cho Android, giao diện **màn hình ngang**,
tông đen–hồng neon. App viết bằng **Kotlin + Jetpack Compose** (Android native).

> Fan project, không thuộc sở hữu và không được chứng thực bởi Mojang, Microsoft hay HoYoverse.
> Ellen Joe là nhân vật của HoYoverse; chỉ dùng hình ảnh nhân vật cho mục đích cá nhân nếu bạn tự thêm.
> Minecraft là sản phẩm của Mojang/Microsoft — hãy tôn trọng EULA và chỉ tải nội dung từ nguồn hợp lệ.
>
> **Giấy phép:** Toàn bộ dự án phát hành theo **GPL-3.0** (xem `LICENSE`) vì lõi chạy game
> được tích hợp từ Zalith Launcher 2 (MovTery Team, GPL-3.0 + điều khoản §7). Đây là
> **bản sửa không chính thức** — xem `NOTICE.md` và `docs/ZALITH_INTEGRATION.md`.

## Trạng thái bản 0.4.0 — giao diện “Ellen Cockpit” + lõi Zalith

Thiết kế lại sau khi đối chiếu các launcher đang dùng nhiều nhất (PojavLauncher/Amethyst,
Zalith Launcher 2, Fold Craft Launcher, HMCL, Prism, Modrinth App):

| Nhóm launcher | Điểm mạnh đáng học | Hạn chế còn lại |
|---|---|---|
| Pojav/Amethyst, MojoLauncher | Lõi chạy game Android, nhiều Java runtime, renderer gl4es/Zink/ANGLE/VirGL, điều khiển tuỳ biến sâu | Giao diện cũ kỹ, cài mod thủ công, người mới dễ cấu hình sai |
| Zalith 2, FCL (Android) | Compose Material hiện đại, quản lý phiên bản + loader, kho mod, file manager, cảm ứng cử chỉ | Vẫn là bố cục danh sách truyền thống, chưa có “máy tự gợi ý cấu hình” |
| HMCL, Prism, Modrinth App (PC) | Instance cách ly tuyệt đối, tự tải Java 8/17/21 theo bản, kho Modrinth/CurseForge trong app, JVM arguments riêng | Chỉ có trên PC, giao diện desktop thu nhỏ không hợp màn hình ngang điện thoại |

Ellen Joe khác ở chỗ:

- **Rail icon hẹp 86dp** thay sidebar chữ rộng — màn hình ngang dành diện tích cho nội dung chính.
- **Trang Chơi kiểu buồng lái**: thẻ hồ sơ phủ ảnh lớn, dải hồ sơ chọn là áp cấu hình ngay, cột phải hiện **RAM/máy thật** và nút **“Tự tối ưu theo máy này”** (đọc RAM thật qua ActivityManager rồi đặt RAM/phân giải/chunk/renderer/FPS).
- **Hồ sơ lưu thật** (phiên bản + loader + RAM + renderer + hình nền), xoá/sửa được, kiểu Prism nhưng thao tác 1 chạm.
- **Kho nội dung có khiên tương thích**: lọc đúng phiên bản game + loader, sắp xếp theo liên quan/lượt tải/mới nhất, hiện trạng thái “đã có trong máy” từ file thật, kiểm tra SHA-1 bằng Rust sau khi tải.
- **6 trình kết xuất + 4 Java runtime** (8/16/17/21) chọn sẵn theo từng dòng phiên bản, preset Pin/Cân bằng/Hiệu năng áp ngay.
- **Chẩn đoán một chạm**: máy/tay cầm/bàn phím thật (đã lọc thiết bị ảo), trạng thái nhân Rust, sao chép log gửi hỗ trợ.

## Tính năng đã làm từ 0.2.0

Đã làm thật và build được APK:

- Giao diện ngang 7 màn hình: Chơi ngay, Phiên bản & Hồ sơ, Tải nội dung, Máy chủ, Tải xuống, Tài khoản, Cài đặt.
- **Tải nội dung thật từ Modrinth API**: Mod, Modpack, Thế giới/Map (datapack), Resource Pack, Shader — tìm kiếm + lọc theo phiên bản game và loader (Fabric/Forge/Quilt/NeoForge), tải file có thanh tiến trình, tạm dừng/chạy lại từ file `.part`.
- **Tải phiên bản Minecraft thật từ Mojang** (client.jar + version json chính thức).
- Cài đặt lưu thật xuống máy: hình nền (ảnh vẽ sẵn theo chủ đề + ảnh tự chọn từ thiết bị + độ tối phủ), điều khiển cảm ứng (joystick kéo thử, kích thước/độ trong suốt nút), gán phím bàn phím bằng phím cứng thật, liệt kê tay cầm/bàn phím thật qua `InputDevice` (đã lọc thiết bị ảo của máy), RAM 1–8GB, Java Runtime 8/16/17/21 tự động theo phiên bản, chọn 1 trong 6 trình kết xuất: OpenGL ES (gl4es), Vulkan qua Zink, VirGL, ANGLE, Vulkan Native, Phần mềm (CPU); tỉ lệ phân giải, render distance, giới hạn FPS.
- **Nhân Rust `ejcore`** (`native-core/`): kiểm tra SHA-1 file game/mod tải về bằng Rust qua JNI cho nhanh và an toàn bộ nhớ; thiếu thư viện `.so` thì app tự dùng Kotlin dự phòng. File sai hash sẽ bị xoá và báo lỗi thay vì để hỏng âm thầm.
- Quản lý thư mục riêng của app (`versions`, `mods`, `modpacks`, `saves`, `resourcepacks`, `shaderpacks`, `downloads`, `logs`, `backups`, `wallpaper`): xem dung lượng, nhập file .zip/.jar/.mrpack, dọn cache, sao lưu cấu hình + log.
- Tài khoản Offline dùng ngay (đặt tên người chơi). Microsoft: có ô cấu hình Client ID và mở luồng đăng nhập web an toàn của Microsoft.
- Máy chủ: thêm/xoá server, đo thời gian kết nối TCP thật tới cổng.

Chưa làm (giai đoạn 2, giao diện đã chừa sẵn chỗ nối):

- Lõi chạy game Java trên Android: nhúng JRE (Java 8/16/17/21 theo phiên bản) + LWJGL bridge + OpenGL ES/Vulkan (Zink/VirGL) để thật sự vào được trận.
- Chuỗi đăng nhập Microsoft đầy đủ: đổi code → Xbox Live → XSTS → Minecraft Services để lấy skin/thành tựu thật (cần Azure Client ID của bạn).

## Build

Yêu cầu: JDK 17+ (khuyên dùng 21), Android SDK platform 37.2, Gradle wrapper có sẵn trong repo.

```bash
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

CI trên GitHub Actions tự build APK debug mỗi lần push lên `main` — tải artifact trong tab **Actions**.

## Kiến trúc

- `app/src/main/java/com/ellenjoe/launcher/ui/` — Compose UI (màn hình ngang, sidebar), `AppController` giữ trạng thái và điều phối.
- `.../data/` — `SettingsStore` (lưu cài đặt JSON), `ModrinthClient`/`MojangClient` (API chính thức), `DownloadEngine` (tải có tạm dừng/resume), `AppFileManager`, `NativeCore` (cầu nối Rust).
- `native-core/` — thư viện Rust `ejcore` (SHA-1 qua JNI). GitHub Actions biên dịch cho `arm64-v8a` trước khi đóng APK; file `.so` không commit vào repo.
- `preview/index.html` — bản mẫu HTML đã duyệt trước khi code app.

### Ngôn ngữ theo từng phần (tối ưu cho từng việc)

| Phần | Ngôn ngữ | Lý do |
|---|---|---|
| Giao diện Android, điều hướng, cài đặt | Kotlin + Jetpack Compose | Native nhẹ nhất, gọi trực tiếp API bàn phím/tay cầm/file của Android |
| Dịch vụ nền: tải, hash, giải nén, đọc/ghi dữ liệu game | Rust (`ejcore`) | Nhanh ngang C/C++, an toàn bộ nhớ, hợp các vòng lặp nặng |
| Lõi chạy Minecraft Java | Java (JVM nhúng JRE 8/16/17/21 theo phiên bản) | Game Java bắt buộc chạy trên JVM |
| Cầu nối đồ hoạ/input hiệu năng cao (giai đoạn 2) | C/C++ qua NDK | Gắn trực tiếp OpenGL ES/Vulkan và xử lý input độ trễ thấp |

## Cấu trúc thư mục dữ liệu trong app

Tất cả nằm trong bộ nhớ riêng của app (`filesDir`), không cần quyền truy cập toàn bộ bộ nhớ
điện thoại: `versions/`, `mods/`, `modpacks/`, `saves/`, `resourcepacks/`, `shaderpacks/`,
`downloads/`, `logs/`, `backups/`, `wallpaper/`.
