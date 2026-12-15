# Thông báo nguồn gốc và giấy phép

Ellen Joe Launcher là **bản sửa không chính thức** (unofficial modified version)
được xây dựng dựa trên mã nguồn của **Zalith Launcher 2** (MovTery Team và cộng đồng),
phát hành theo **GNU General Public License v3.0** (toàn văn ở file `LICENSE` trong repo này).

Tuân thủ điều khoản bổ sung §7 của Zalith Launcher 2:

- Tên dự án đã đổi hoàn toàn (`ellen-joe-launcher`), không chứa "ZalithLauncher" hay "ZL",
  không gây nhầm lẫn với bản chính thức.
- Thông báo "bản sửa không chính thức" hiển thị tại màn hình chính của app.
- Giữ nguyên thông báo bản quyền trong các file mã nguồn được chép từ Zalith Launcher 2
  (thư mục `zalith-engine/` ở máy phát triển; khi nối vào bản build, các file đó nằm trong
  module `:app` với nguyên header GPL).
- Không đóng gói văn kiện thỏa thuận người dùng / chính sách bảo mật riêng của Zalith.

Thành phần bên thứ ba đi kèm (LWJGL dùng BSD-3-Clause, Mesa dùng MIT, ANGLE dùng
BSD-3-Clause, gl4es dùng MIT, MobileGlues dùng LGPL-2.1, SDL dùng Zlib, OpenJDK dùng
GPL-2.0 + Classpath Exception) được liệt kê chi tiết trong `docs/ZALITH_INTEGRATION.md`
mục 3.3. Giấy phép của các thành phần này không cấp quyền đối với Minecraft
(client.jar, assets, mod) của Mojang/Microsoft/Modrinth — người dùng tự tải các file đó.

Ellen Joe Launcher không thuộc sở hữu và không được chứng thực bởi Mojang, Microsoft,
HoYoverse hay MovTery Team. Nhân vật Ellen Joe thuộc về HoYoverse.
