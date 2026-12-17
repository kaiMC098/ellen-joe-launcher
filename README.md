# Ellen Joe Launcher

**Ellen Joe Launcher** là trình khởi chạy **Minecraft: Java Edition** dành cho Android, được xây dựng và nâng cấp toàn diện dựa trên nền tảng **AmberLauncher** / **NUX Launcher** / **Zalith Launcher 2**, tối ưu cho màn hình ngang với giao diện tối hiện đại, hệ thống điều khiển cảm ứng tùy biến mạnh mẽ và hỗ trợ đa dạng mod loader.

> Dự án phát hành theo giấy phép **GNU General Public License v3.0 (GPL-3.0)** • Không liên kết với Mojang Studios hay Microsoft.

---

## Tính năng nổi bật

- **Giao diện tối hiện đại & mượt mà**: Thiết kế tối ưu cho màn hình ngang với ảnh nền hero, bố cục thẻ rõ ràng, chuyển đổi nhanh giữa các mục Home, Instance, Mod, Tài khoản và Cài đặt.
- **Hệ thống Control nâng cao**: Tùy chỉnh bố cục nút ảo toàn diện (thêm/sửa/kéo thả nút, joystick, macro, con quay hồi chuyển, tay cầm vật lý, bàn phím và hỗ trợ TouchController).
- **Quản lý nhiều Instance độc lập**: Mỗi instance giữ riêng phiên bản Minecraft, Mod Loader, mod, resource pack, shader, RAM và cấu hình renderer.
- **Hỗ trợ đầy đủ Mod Loader**: Vanilla, **Fabric** (gồm Legacy Fabric), **Forge**, **NeoForge** và **Quilt**, tích hợp tải Mod/Modpack/Shader trực tiếp từ **Modrinth** và **CurseForge**.
- **Java Runtime tích hợp sẵn**: Đi kèm sẵn Java 8, 17, 21, 25 và các trình kết xuất (NG-GL4ES, Kopper/Zink, MobileGlues, LWJGL 3.3.3 & 3.4.1).
- **Tài khoản linh hoạt**: Hỗ trợ đăng nhập **Microsoft bản quyền**, **Ely.by** và chơi **Offline**.
- **Phân tích lỗi thông minh**: Tự động phân tích crash log, che thông tin nhạy cảm và hỗ trợ chia sẻ log lên `mclo.gs`.

---

## Tải về & Cài đặt

1. Vào mục **[Releases](../../releases)** trên GitHub repository này.
2. Chọn bản phát hành mới nhất và tải file **`EllenJoeLauncher-release.apk`** (khuyên dùng) hoặc `EllenJoeLauncher-debug.apk`.
3. Cài đặt lên thiết bị Android 8.0 (API 26) trở lên (hỗ trợ kiến trúc 64-bit `arm64-v8a`).

---

## Ghi công & Cảm ơn (Credits)

Xin chân thành cảm ơn các dự án nguồn mở và các tác giả đã xây dựng nền tảng, giao diện, hệ thống điều khiển và công cụ giúp hoàn thiện **Ellen Joe Launcher**:

### Nền tảng chính & Giao diện
| Dự án | Tác giả / Nhóm phát triển | Đóng góp | Giấy phép |
|---|---|---|---|
| [AmberLauncher](https://github.com/ItsVynzzzz/AmberLauncher) | **ItsVynzzzz** | Toàn bộ giao diện tối, hệ thống control, quản lý instance & kiến trúc ứng dụng | GPL-3.0 |
| [NUX Launcher](https://github.com/IsraaDeveloper/nuxlabs) | **IsraaDeveloper** | Mã nguồn fork gốc của AmberLauncher | GPL-3.0 |
| [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2) | **MovTery & cộng tác viên** | Nền tảng khởi chạy Minecraft Java hiện đại trên Android | GPL-3.0 |
| [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) | **artdeell, khanhtran & nhóm PojavLauncher** | Cầu nối thực thi JVM/LWJGL trên Android | LGPL-3.0 |
| [Fold Craft Launcher](https://github.com/FCL-Team/FoldCraftLauncher) | **FCL Team** | Tham khảo kiến trúc và tối ưu Android | GPL-3.0 |
| Amber Desktop (`amber-launcher`) | Nhóm Amber | Cảm hứng phong cách giao diện tối & bảng màu hổ phách | — |

### Thư viện, Trình kết xuất & Dịch vụ
- **MobileGlues**, **GL4ES** (ptitSeb), **LWJGL**, **SDL3**, **Mesa 3D** (Zink, Turnip, VirGL), **ANGLE**, **ByteHook** (ByteDance).
- **Starling / Horizon Engine**, **authlib-injector** (yushijinhun), **TouchController** (fifth_light).
- **Jetpack Compose & Material 3**, **OkHttp & Okio**, **sora-editor**, **skinview3d**, **OpenNBT**.
- **Modrinth**, **CurseForge**, **Ely.by**, **mclo.gs**, **Fabric**, **Forge**, **NeoForge**, **Quilt**, **Mojang Studios & Microsoft**.

---

## Giấy phép

Dự án phát hành theo giấy phép **GNU General Public License v3.0 (GPL-3.0)** — xem chi tiết tại [LICENSE](LICENSE) và [NOTICE.md](NOTICE.md).
