# Ellen Joe Launcher

`ellen-joe-launcher` — Minecraft Java launcher cho Android, giao diện **màn hình ngang**,
tông đen–hồng neon. App viết bằng **Kotlin + Jetpack Compose** (Android native).

> Fan project, không thuộc sở hữu và không được chứng thực bởi Mojang, Microsoft hay HoYoverse.
> Ellen Joe là nhân vật của HoYoverse; chỉ dùng hình ảnh nhân vật cho mục đích cá nhân nếu bạn tự thêm.
> Minecraft là sản phẩm của Mojang/Microsoft — hãy tôn trọng EULA và chỉ tải nội dung từ nguồn hợp lệ.

## Trạng thái bản 0.1.0

Đã làm thật và build được APK:

- Giao diện ngang 7 màn hình: Chơi ngay, Phiên bản & Hồ sơ, Tải nội dung, Máy chủ, Tải xuống, Tài khoản, Cài đặt.
- **Tải nội dung thật từ Modrinth API**: Mod, Modpack, Thế giới/Map (datapack), Resource Pack, Shader — tìm kiếm + lọc theo phiên bản game và loader (Fabric/Forge/Quilt/NeoForge), tải file có thanh tiến trình, tạm dừng/chạy lại từ file `.part`.
- **Tải phiên bản Minecraft thật từ Mojang** (client.jar + version json chính thức).
- Cài đặt lưu thật xuống máy: hình nền (6 mẫu có sẵn + ảnh tự chọn từ thiết bị + độ tối phủ), điều khiển cảm ứng (joystick kéo thử, kích thước/độ trong suốt nút), gán phím bàn phím bằng phím cứng thật, liệt kê tay cầm/bàn phím thật qua `InputDevice`, RAM 1–8GB, chọn trình kết xuất OpenGL ES / Vulkan (Zink) / VirGL, tỉ lệ phân giải, render distance, giới hạn FPS.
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
- `.../data/` — `SettingsStore` (lưu cài đặt JSON), `ModrinthClient`/`MojangClient` (API chính thức), `DownloadEngine` (tải có tạm dừng/resume), `AppFileManager`.
- `preview/index.html` — bản mẫu HTML đã duyệt trước khi code app.

## Cấu trúc thư mục dữ liệu trong app

Tất cả nằm trong bộ nhớ riêng của app (`filesDir`), không cần quyền truy cập toàn bộ bộ nhớ
điện thoại: `versions/`, `mods/`, `modpacks/`, `saves/`, `resourcepacks/`, `shaderpacks/`,
`downloads/`, `logs/`, `backups/`, `wallpaper/`.
