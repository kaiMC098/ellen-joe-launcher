<div align="center">

<img src="app/src/main/res/drawable/nux_icon.png" alt="Ellen Joe Launcher Logo" width="112" height="112">

# Ellen Joe Launcher

Trình khởi chạy **Minecraft: Java Edition** dành cho Android, tối ưu cho màn hình ngang với giao diện kính tối hiện đại lấy cảm hứng từ **Ellen Joe** (*Zenless Zone Zero*).

[![Releases](https://img.shields.io/github/v/release/kaiMC098/ellen-joe-launcher?label=Tải%20APK&color=e04f5f)](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)
[![License: GPL v3](https://img.shields.io/badge/Giấy%20phép-GPL--3.0-blue.svg)](LICENSE)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![ABI: arm64-v8a](https://img.shields.io/badge/Kiến%20trúc-arm64--v8a-orange.svg)](#tải-về--cài-đặt)

[Tải về](#-tải-về--cài-đặt) • [Tính năng nổi bật](#-tính-năng-nổi-bật) • [Hình ảnh giao diện](#-hình-ảnh-giao-diện) • [Ghi công](#-ghi-công--cảm-ơn-credits)

</div>

> **Unofficial Modified Version** — Dự án phát hành theo giấy phép **GNU General Public License v3.0 (GPL-3.0)**. Không phải sản phẩm chính thức và không liên kết với Mojang Studios, Microsoft hay HoYoverse.

---

## Giới thiệu

**Ellen Joe Launcher** được xây dựng và nâng cấp toàn diện dựa trên nền tảng của **AmberLauncher**, **NUX Launcher**, **Zalith Launcher 2** và **PojavLauncher**. Giao diện được thiết kế theo phong cách tối bán trong suốt (Glassmorphic), gọn gàng trên màn hình ngang, tích hợp sẵn kho hình nền **Ellen Joe 4K (`3840x2160`)**, hệ thống điều khiển cảm ứng mạnh mẽ cùng nhiều tiện ích tối ưu hiệu năng cho điện thoại Android.

---

## ✨ Tính năng nổi bật

### 🎨 Giao diện & Cá nhân hóa
- **Kho hình nền Ellen Joe 4K (`3840x2160`) tích hợp sẵn**: Chọn nhanh giữa 4 hình nền chất lượng 4K (**Mặc định**, **Ellen Chiến**, **Ellen Đêm**, **Ellen Eridu**) hoặc tự chọn **Ảnh / GIF / Video MP4** từ máy.
- **Đổi màu chủ đề nhanh**: Chuyển đổi tức thì giữa **Đỏ Ellen**, **Hồng**, **Amber**, **Tím** hoặc tùy chỉnh màu nhấn theo sở thích, hỗ trợ **Liquid Glass** (Android 12+) và **Chế độ Desktop**.
- **Xem trước Skin 3D**: Hiển thị nhân vật trực tiếp trên màn hình chính, hỗ trợ xoay 360° bằng cảm ứng.

### ⚡ Hiệu năng & Quản lý Instance
- **Chuyển nhanh chế độ Pin / Cân bằng / Hiệu năng**: Nút gạt 1 chạm ngay trên thanh trên cùng màn hình chính, tự động tính toán và áp dụng **RAM theo cấu hình máy**, tỷ lệ phân giải (75% / 90% / 100%) và chế độ tiết kiệm pin.
- **Tạo & quản lý nhiều Instance độc lập**: Mỗi instance lưu riêng phiên bản Minecraft, Mod Loader, mod, resource pack, shader, Java Runtime và cấu hình đồ họa.
- **Cài gói tối ưu FPS 1 chạm**: Tự động tải bộ mod tăng FPS phù hợp nhất trên Modrinth cho từng loader (`Sodium + Lithium + FerriteCore + EntityCulling + Iris` với Fabric/Quilt; `Embeddium + FerriteCore + EntityCulling` với Forge/NeoForge).
- **Xuất / Sao lưu Instance ra `.zip`**: Đóng gói nhanh toàn bộ mod, config và world của instance thành tệp `.zip` để lưu trữ hoặc chia sẻ.

### 🧩 Mod Loader, Nội dung & Đồ họa
- **Hỗ trợ đa dạng Mod Loader**: **Vanilla**, **Fabric** (gồm Legacy Fabric), **Forge**, **NeoForge** và **Quilt**.
- **Tải nội dung trực tiếp từ Modrinth**: Tìm kiếm, lọc phiên bản/loader và cài đặt **Mod**, **Modpack**, **Shader**, **Resource Pack**, **Datapack** tự động tải kèm thư viện phụ thuộc (hỗ trợ duyệt trực tiếp cả khi chưa tạo instance).
- **Tích hợp sẵn Java & Trình kết xuất (Renderer)**: Đi kèm sẵn **Java 8, 17, 21, 25** cùng các renderer **NG-GL4ES**, **Kopper / Zink (Vulkan)**, **MobileGlues** và **LWJGL 3.3.3 / 3.4.1**.

### 🎮 Điều khiển & Tiện ích khi chơi
- **Trình chỉnh sửa Control toàn diện**: Kéo thả, tùy chỉnh kích thước, độ mờ, gán phím, tạo nút **Macro**, bật **Con quay hồi chuyển (Gyro)**, hỗ trợ **Tay cầm (Gamepad)**, **Bàn phím vật lý** và **TouchController**.
- **Quay màn hình tích hợp**: Ghi lại quá trình chơi game (tùy chọn ẩn hoặc hiện nút điều khiển).
- **Tài khoản & Cập nhật**: Đăng nhập **Microsoft bản quyền**, **Ely.by** hoặc chơi **Offline**; tự động kiểm tra và cập nhật phiên bản mới trực tiếp qua **GitHub Releases** với chữ ký APK đồng nhất.
- **Phân tích Crash thông minh**: Tự động lưu log game (che thông tin nhạy cảm/token) và hỗ trợ chia sẻ qua `mclo.gs`.

### 🧩 Hệ sinh thái launcher & Asisten AI
- **Asisten AI (tùy chọn, mặc định TẮT)**: giải thích log crash đã được lọc, gợi ý RAM/renderer/FPS theo cấu hình máy và hướng dẫn nhanh cách dùng launcher. Không có model AI, model 3D hay TTS trong APK: ứng dụng chỉ gọi API đám mây do bạn chọn (Google Gemini hoặc endpoint tương thích OpenAI) bằng khóa API của chính bạn, được lưu mã hóa qua Android Keystore (AES/GCM). Bật tại **Pengaturan → Asisten AI**; dữ liệu chỉ được gửi khi bạn bấm **Kirim**. Chi tiết: [docs/assistant.md](docs/assistant.md).
- **Mod launcher `.ejmod`**: gói mod có phiên bản cho giao diện màu và widget HUD, cài tại **Pengaturan → Launcher Mods** (bộ đọc archive an toàn, SDK có tài liệu tại `ejmod-sdk/`).
- **Công cụ nội dung**: thư viện schematic, nhập model YSM và dọn chunk (luôn sao lưu thế giới trước khi xóa) tại **Quản lý nội dung instance → Công cụ nội dung**.
- **Hồ sơ HUD**: hồ sơ HUD riêng từng instance với tọa độ phần trăm màn hình, xuất/nhập JSON tại **Pengaturan → Kontrol → Editor HUD**.
- **Phòng nhiều người chơi**: mã phòng 6 ký tự và giao diện đã sẵn sàng qua `MultiplayerService`; khi chưa có transport phòng, màn hình giải thích phần còn thiếu và không bao giờ hiển thị kết nối giả.

---

## 📸 Hình ảnh giao diện

### Màn hình chính
![Màn hình chính](docs/screenshots/home-v2.jpg)

### Kho tải Mod / Modpack / Shader (Modrinth)
![Kho tải Mod](docs/screenshots/mods.jpg)

### Giới thiệu & Ghi công nguồn mở
![Giới thiệu](docs/screenshots/about.jpg)

---

## 📥 Tải về & Cài đặt

1. Truy cập mục **[Releases](https://github.com/kaiMC098/ellen-joe-launcher/releases/latest)** trên GitHub.
2. Tải tệp **`EllenJoeLauncher-release.apk`** (khuyên dùng) hoặc `EllenJoeLauncher-debug.apk`.
3. Cài đặt lên điện thoại **Android 8.0 (API 26)** trở lên (hỗ trợ kiến trúc **64-bit `arm64-v8a`**, khuyến nghị RAM từ 4 GB).
4. Các bản cập nhật sau có thể cập nhật trực tiếp ngay bên trong app (**Cài đặt → Giới thiệu → Xem bản cập nhật**).

---

## 🧰 Yêu cầu hệ thống & Build từ mã nguồn

**Yêu cầu:** Android 8.0 (API 26) trở lên, kiến trúc **arm64-v8a**, RAM khuyến nghị từ 4 GB và khoảng 3–5 GB dung lượng trống (client Minecraft, Java runtime và modpack). Máy tính/terminal build cần **JDK 17+**, **Android SDK (Platform 37, Build Tools 36+)** và có kết nối Internet lần đầu để Gradle tải dependency.

```bash
git clone https://github.com/kaiMC098/ellen-joe-launcher.git
cd ellen-joe-launcher
# Tạo local.properties (không commit) với dòng: sdk.dir=/đường/dẫn/Android/Sdk
./gradlew :app:testDebugUnitTest   # unit test
./gradlew :app:assembleDebug       # APK debug
# Release dùng cùng chữ ký ổn định "ejConsistent" đã có trong repo:
./gradlew :app:assembleRelease
# APK kết quả: app/build/outputs/apk/<debug|release>/
```

GitHub Actions (`.github/workflows/build-apk.yml`) tự động build APK và đính kèm artifact khi có push vào nhánh main; bản Release chính thức dùng khóa ký riêng từ Secrets, fork/build local dùng chữ ký debug nhất quán có sẵn. Không thay đổi package name/application ID hay cơ chế cập nhật APK.

## 🎮 Hướng dẫn sử dụng

1. Mở app, thêm tài khoản (**Microsoft**, **Ely.by** hoặc **Offline**) tại tab **Akun**.
2. Tại **Trang chủ**, chọn **Tạo instance** (thủ công) hoặc chọn tab **Modpack** để tạo instance trực tiếp từ tệp `.mrpack`/`.zip` — modpack luôn có instance riêng, không ghi đè instance đang chọn.
3. Nhấn **UNDUH** và đợi hoàn tất (cần Internet); sau đó nhấn **PLAY**. Instance đang tải sẽ không thể khởi chạy.
4. Tab **Mod** dùng để cài mod, resource pack, shader và datapack từ Modrinth/CurseForge hoặc từ tệp local. Cài modpack từ đây cũng tạo instance mới.
5. Tùy chỉnh giao diện, hình nền (ảnh/GIF/MP4), màu chủ đề, điều khiển cảm ứng và hiệu năng tại **Pengaturan**.
6. (Tùy chọn) Mở **Pengaturan → Asisten AI** để bật asisten, chọn nhà cung cấp (Gemini hoặc tương thích OpenAI) và lưu khóa API của chính bạn. Asisten mặc định TẮT và chỉ gửi dữ liệu khi bạn bấm **Kirim**.

## 🐞 Báo lỗi

Mở tab **Issues** của repository, dùng template có sẵn và đính kèm: model điện thoại, phiên bản Android, phiên bản launcher, tên instance/loader/phiên bản Minecraft và log (nút **Sao lưu log** trong phần Crash Analyzer). Log đã tự động che token/API key. Không gửi khóa ký hay thông tin đăng nhập vào issue công khai.

## 🌐 Ngôn ngữ

[Tiếng Việt](README.md) · [English](README.en.md) · [Español](README.es.md) · [Filipino](README.fil.md) · [Português](README.pt.md) · [ภาษาไทย](README.th.md) · [中文](README.zh.md)

---

## 🙏 Ghi công & Cảm ơn (Credits)

Xin chân thành cảm ơn các dự án nguồn mở và tác giả đã xây dựng nền tảng, giao diện, hệ thống điều khiển và trình kết xuất giúp hoàn thiện **Ellen Joe Launcher**:

### Nền tảng chính & Giao diện
| Dự án | Tác giả / Nhóm phát triển | Đóng góp | Giấy phép |
|---|---|---|---|
| [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher) | **ItsVynzzzz** | Giao diện tối hiện đại, hệ thống control editor, quản lý instance & kiến trúc ứng dụng | GPL-3.0 |
| [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs) | **IsraaDeveloper** | Mã nguồn fork gốc của AmberLauncher | GPL-3.0 |
| [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2) | **MovTery & cộng tác viên** | Kiến trúc JNI (`ZLBridge`), tích hợp SDL3 & tối ưu Minecraft Java trên Android | GPL-3.0 |
| [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) | **artdeell, khanhtran & PojavLauncherTeam** | Cầu nối thực thi JVM, porting LWJGL 3 & GLFW/AWT stubs | LGPL-3.0 |
| [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) | **FCL Team** | Tham khảo kiến trúc và tối ưu Android | GPL-3.0 |

### Thư viện, Trình kết xuất & Dịch vụ
- **MobileGlues** (`LGPL-2.1`), **GL4ES** (ptitSeb, `MIT`), **LWJGL 3** (`BSD-3-Clause`), **SDL3** (`Zlib`), **Mesa 3D / Zink / Turnip** (`MIT`), **ANGLE** (`BSD-3-Clause`), **ByteHook** (`MIT`).
- **authlib-injector** (yushijinhun, `AGPL-3.0`), **TouchController** (fifth_light, `LGPL-3.0`), **OpenNBT**.
- **Jetpack Compose & Material 3** (`Apache-2.0`), **OkHttp & Okio** (`Apache-2.0`), **sora-editor** (`LGPL-2.1`), **skinview3d** (`MIT`).
- **Modrinth**, **Ely.by**, **mclo.gs**, **Fabric**, **Forge**, **NeoForge**, **Quilt**, **Mojang Studios & Microsoft**.

---

## 📄 Giấy phép

Dự án phát hành theo giấy phép **GNU General Public License v3.0 (GPL-3.0)** — xem chi tiết tại [LICENSE](LICENSE) và [NOTICE.md](NOTICE.md).
