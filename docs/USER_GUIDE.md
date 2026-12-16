# Hướng dẫn người dùng — Ellen Joe Launcher

Minecraft Java trên Android (màn hình ngang), chạy bằng lõi Zalith. Đây là fan
project, không thuộc sở hữu và không được chứng thực bởi Mojang, Microsoft hay
HoYoverse. Muốn chơi online/bản quyền, bạn cần Minecraft Java hợp lệ.

Máy cần: **Android 8.0 (API 26) trở lên, chip arm64-v8a**, màn hình ngang,
OpenGL ES 2.0. Máy x86/64-bit intel và bản APK 32-bit không chạy được bản này.

## 1. Cài APK từ GitHub Actions

1. Mở repo trên GitHub → tab **Actions** → chọn lượt chạy **Build APK** ở
   nhánh `main` gần nhất đã xanh → mục **Artifacts** tải
   `ellen-joe-launcher-debug-apk` (file `.zip`).
2. Giải nén `.zip`, lấy `app-debug.apk`. Dung lượng APK khoảng **140–150 MB**
   tuỳ lượt build (các lượt gần đây ~147 MB).
3. **Gỡ bản cũ trước khi cài lượt mới.** Mỗi lượt build ký APK bằng chứng chỉ
   debug khác nhau, Android sẽ báo lỗi/không cho cập nhật đè lên bản cũ.
   Gỡ xong mới cài file mới (dữ liệu game đã tải trong app cũ sẽ mất theo nếu
   gỡ ứng dụng — hãy cân nhắc trước khi gỡ).
4. Mở file APK để cài. Android thường hỏi cho phép cài từ nguồn không rõ
   (trình duyệt/Files đang giữ file) — cấp quyền này cho đúng lần cài.

Quyền app cần, Android hỏi thì cấp:

- **Internet/trạng thái mạng**: tải bản game, mod, đăng nhập Microsoft.
- **Thông báo**: báo tiến trình tải (Android 13+ có thể hỏi riêng).
- **Bluetooth kết nối, micro, rung, foreground service**: cho tay cầm và
  tiến trình chạy game của lõi Zalith khi vào game.
- Không cần quyền truy cập toàn bộ bộ nhớ điện thoại: game/mod/save nằm trong
  thư mục riêng của app (`filesDir`). Khi cần chọn file (ảnh skin, zip hồ sơ)
  app mở bộ chọn file của hệ thống.

## 2. Chơi lần đầu

### 2.1 Tải bản game (1.21.4)

Mở app, màn **Chơi ngay** sẽ hiện hồ sơ mẫu **“Hồ sơ Ellen”** (Fabric,
Minecraft 1.21.4). Chọn 1 trong 2 cách:

- Ở màn Chơi ngay, bấm **“Tải bản này”**, hoặc bấm **“CHƠI NGAY”** rồi bấm
  **“Tải ngay”** trong hộp thoại “Chưa có bản 1.21.4”.
- Hoặc vào **Phiên bản & Hồ sơ** → **“+ Tải 1.21.4”** / **“Tải xuống”** ở dòng
  Minecraft 1.21.4.

Theo dõi tiến trình ở màn **Tải xuống**. Tải xong, thẻ hồ sơ hiện nhãn
**“Đã tải bản game”**.

### 2.2 Bấm CHƠI NGAY lần đầu — màn hình chờ

Lần đầu bấm **“CHƠI NGAY”** app chưa vào menu ngay. Màn hình chờ sẽ hiện lần
lượt các bước như “Đang giải nén thành phần lõi (LWJGL/JRE/JNA)…”, “Đang kiểm
tra/tải thư viện & assets của game…”, “Đang khởi tạo renderer…”, “Sẵn sàng —
đang mở game…”. Hãy chờ tới khi vào menu chính của Minecraft.

Lần đầu thường lâu và tải thêm nhiều dữ liệu (thư viện + assets + Java
runtime), nên cắm sạc, dùng Wi-Fi và chừa trống vài GB. Những lần vào sau
nhanh hơn nếu file còn nguyên. Đừng tắt app giữa chừng khi đang tải ở màn này.

Chơi thử bằng tên Offline mặc định là vào được rồi; khi nào muốn skin/thành
tựu online thì xem mục 3.

Tuỳ chọn: muốn FPS cao hơn, vào **Tải nội dung** → tab **Mod** → tìm
**Sodium**, lọc đúng Minecraft 1.21.4 + loader Fabric của hồ sơ rồi tải. Sodium
không bắt buộc — chơi vanilla trước vẫn được.

### 2.3 Chuyển hồ sơ, và “cách ly thư mục” là gì

- Ở màn Chơi ngay, chạm vào thẻ ở dải **“Hồ sơ của bạn”** là áp ngay hồ sơ đó;
  ở **Phiên bản & Hồ sơ** bấm **“Dùng”** trên thẻ hồ sơ.
- App có sẵn 3 hồ sơ mẫu: “Hồ sơ Ellen” (1.21.4, Fabric), “Nhẹ FPS” (1.20.1,
  Fabric), “Sáng Tạo” (1.21.1, Fabric). Mỗi hồ sơ giữ riêng phiên bản, loader,
  RAM và renderer. Muốn chỉnh RAM/renderer của hồ sơ đang chọn: **Cài đặt →
  RAM & Kết xuất**, rồi quay lại **Phiên bản & Hồ sơ** bấm
  **“Lưu cấu hình hiện tại vào hồ sơ”**.
- **Cách ly thư mục game** (ô chọn khi tạo hồ sơ, hoặc trong **Chi tiết** của
  hồ sơ): mặc định tắt — hồ sơ dùng chung thư mục gốc của app như trước. Khi
  bật, hồ sơ có thư mục game riêng trong app: mod/save/thế giới tách riêng với
  hồ sơ khác, đổi lại phải tải bản game lại trong thư mục riêng đó và tốn thêm
  dung lượng. Tắt cách ly không xoá thư mục riêng đã có; bật lại đúng hồ sơ
  đó sẽ dùng lại thư mục cũ.

## 3. Tài khoản

### 3.1 Chơi Offline (nhanh nhất)

Vào **Tài khoản** → thẻ **Chơi Offline** → nhập **Tên người chơi offline** →
**“Lưu & dùng tên này”**. Không có skin/thành tựu online, nhưng vào game ngay.

### 3.2 Đăng nhập Microsoft

App đăng nhập bằng mã thiết bị (device code) của Microsoft: app không bao giờ
thấy mật khẩu của bạn. Cần tự tạo một **Client ID** trên Azure trước:

1. Trên Azure, tạo một app registration loại **Consumers** (tài khoản
   Microsoft cá nhân), bật **public client / device-code flows**, **không tạo
   client secret**. Chép **Application (client) ID**.
2. Trong app: **Tài khoản** → thẻ **Tài khoản Microsoft** → dán Client ID vào
   ô “Microsoft OAuth Client ID (Azure app registration)” → **“Lưu Client ID”**.
3. Bấm **“Đăng nhập bằng Microsoft”**. App hiện mã thiết bị kèm hạn dùng
   (theo số phút app hiển thị) và nút **“Sao chép mã”** / **“Mở trang
   Microsoft”**.
4. Mở trang Microsoft, đăng nhập tài khoản có Minecraft Java bản quyền, nhập
   mã đó và duyệt. Hết hạn mà chưa duyệt thì bấm **“Huỷ đăng nhập”** rồi đăng
   nhập lại để lấy mã mới.
5. Sau khi duyệt, app tự đổi token, lấy tên + UUID Minecraft và hiện
   “Đã đăng nhập Microsoft”.

Token của bạn chỉ lưu **trên máy này**, trong app; hết hạn thì app tự làm mới
khi bấm Chơi, làm mới thất bại sẽ rơi về Offline — lúc đó đăng nhập lại. Đừng
bao giờ dán token hay mật khẩu vào chỗ báo lỗi. Muốn tạm chơi Offline mà vẫn
giữ hồ sơ Microsoft, dùng nút **“Chỉ chuyển sang Offline, giữ hồ sơ
Microsoft”** trong thẻ Microsoft.

## 4. Lỗi thường gặp (đoán nguyên nhân) và cách lấy nhật ký

- **Cài APK lỗi / không cập nhật đè được**: gỡ bản cũ trước (mục 1); kiểm tra
  máy arm64, Android 8.0+.
- **Bấm CHƠI NGAY lại hiện hộp thoại tải**: bản game của hồ sơ đang chọn chưa
  tải — quay lại mục 2.1. Lưu ý đổi hồ sơ là đổi cả phiên bản cần tải.
- **Màn hình chờ lần đầu rất lâu**: bình thường khi tải libraries/assets lần
  đầu. Kiểm tra Wi-Fi, dung lượng trống (**Cài đặt → Quản lý file app**), chờ
  thêm; bật **“Chỉ tải qua Wi-Fi”** ở **Cài đặt → Chung & Hệ thống** nếu sợ
  tốn dữ liệu di động.
- **Vào game đen màn hình, văng game, FPS thấp**: vào **Chơi ngay** bấm
  **“Tự tối ưu theo máy này”**, hoặc thử preset **Pin/Cân bằng** ở thẻ
  **Chế độ hiệu năng**; khi nghi renderer, đổi sang **OpenGL ES** và giảm
  RAM, render distance, tỉ lệ phân giải trong **Cài đặt → RAM & Kết xuất**
  rồi thử lại.
- **Mod/Sodium không có tác dụng**: mod phải đúng phiên bản game + loader của
  hồ sơ đang chọn, và hồ sơ **Cách ly** dùng thư mục mod riêng. Kiểm tra ở
  **Tải nội dung → Đã tải trên máy**.
- **Microsoft báo thiếu Client ID / mã hết hạn / hết hạn token**: làm lại mục
  3.2; tài khoản phải sở hữu Minecraft Java.

Gửi báo lỗi kèm nhật ký như sau:

1. Vào **Cài đặt → Chung & Hệ thống**.
2. Ở thẻ **“Kiểm tra nhanh trên máy thật”** (ngay trên mục Nhật ký), bấm
   **“Chép chẩn đoán máy”** — đoạn này gồm máy/Android, RAM, dung lượng trống,
   phiên bản app, renderer/RAM đang đặt, hồ sơ đang chọn và trạng thái nhân
   Rust. Nút **“Chép đường dẫn thư mục dữ liệu”** chép thư mục dữ liệu của app
   nếu bên hỗ trợ cần hỏi.
3. Trong mục **Nhật ký (Log) gần nhất**: bấm **“Sao chép nhật ký”**, hoặc
   **“Đọc lại nhật ký”** rồi **“Xuất sao lưu + log”** để lấy file kèm log.
4. Dán cả hai vào báo lỗi, kèm mô tả ngắn: bấm nút nào, hồ sơ/bản game/loader
   nào, lỗi hiện đúng chữ gì. Không gửi token/mật khẩu.

## 5. Giới hạn cần biết trước

- **Forge/NeoForge đã nối trong code** (chọn loader khi tạo hồ sơ) nhưng
  **chưa kiểm chứng trên máy thật** — hãy thử hồ sơ Fabric mẫu trước, gặp lỗi
  với Forge/NeoForge thì gửi nhật ký như mục 4.
- **Hiệu năng tuỳ máy/GPU**: cùng một bản game, máy yếu sẽ FPS thấp hơn,
  renderer này hợp máy này nhưng không hợp máy khác. Không ai đảm bảo mức FPS

  cụ thể; máy yếu nên dùng hồ sơ “Nhẹ FPS”/preset Pin.
- **Dung lượng**: APK ~147 MB ở các lượt gần đây; lần đầu tải thêm bản game +
  libraries/assets (chưa kể loader/mod) có thể vài trăm MB trở lên tuỳ phiên
  bản — chừa trống vài GB, và hồ sơ cách ly tốn thêm một bản riêng.
- Đây là **bản debug** ký bằng chứng chỉ debug (không phải Play Store): phải
  gỡ bản cũ mỗi khi cài lượt build mới, và đừng dùng nó cho mục đích thương mại.
