# Nghiên cứu kỹ thuật — Lõi chạy game (Giai đoạn 2) cho Ellen Joe Launcher

Ngày nghiên cứu: 15/12/2026 · Phạm vi repo đích:
`/data/user/0/ai.antigem/files/home/projects/ellen-joe-launcher`

> Báo cáo nghiên cứu, không phải tư vấn pháp lý. Phần giấy phép là phân tích kỹ thuật
> thường gặp khi phân phối APK mã nguồn mở — trước khi phát hành công khai nên nhờ
> người có chuyên môn pháp lý xem lại lần cuối.

---

## 0. Hiện trạng Ellen Joe Launcher (điểm nối sẵn có)

Đã đọc trực tiếp mã nguồn bản 0.3.1:

| Thành phần | Hiện trạng | Ý nghĩa cho giai đoạn 2 |
|---|---|---|
| `app/src/main/java/com/ellenjoe/launcher/ui/AppController.kt` | Giữ `settings`, `profiles`, `downloads`, log; comment dòng 48–52 đã ghi rõ "giai đoạn sau sẽ tách Repository/ViewModel khi engine game (JRE + LWJGL) được tích hợp". Chưa có bất kỳ hàm launch game nào | Đây là nơi gắn `GameEngine` (mục 5). UI không phải đổi cấu trúc |
| `ui/screens/HomeScreen.kt` (dòng 228–254) | Nút **CHƠI NGAY** mới mở dialog "lõi chạy game là giai đoạn 2, chưa tích hợp" | Thay dialog bằng lời gọi launch thật |
| `data/NetworkClients.kt` — `MojangClient` | Chỉ resolve + tải `client.jar` và lưu `<version>.json` cạnh jar (`versions/<id>/<id>.json`). **Chưa có** tải libraries, assets, natives | Phải viết thêm resolver phiên bản đầy đủ (mục 3.6) — phần khó bị đánh giá thấp nhất nhưng bắt buộc |
| `data/Models.kt` — `suggestedJavaRuntime()` | Map: 1.17 → "Java 16", 1.18–1.20.x → 17, ≥1.20.5/1.21 → 21, còn lại → 8 | **Cần sửa cách hiểu:** thực tế Android không có JRE 16 phổ biến; Pojav/Amethyst chạy 1.17 bằng **Java 17** (mục 3.2) |
| `data/SettingsStore.kt` — `AppSettings` | Đã có sẵn các trường cho game: `ramGB`, `renderer`, `resolutionScale`, `renderDistance`, `fpsLimit`, `fastGraphics`, `javaRuntime`, `keyMap`, gamepad (`padScheme/padDeadzone/...`), touch (`ctlSize/ctlOpacity/joySide/...`), `offlineName`, `microsoftClientId` | Đủ dữ liệu thô cho launch; chỉ thiếu nằm ở tầng engine, không thiếu ở tầng settings |
| `data/Models.kt` — `PlayerProfile` | Chỉ có `name, version, loader, ramGB, renderer, wallpaperPreset`, lưu JSON trong SharedPreferences (`ellen_joe_profiles`) | Cần bổ sung trường (mục 5.3), theo kiểu `optString/optDouble` có default để tương thích hồ sơ cũ |
| `ui/screens/settings/RamRenderSettings.kt` | Liệt kê 6 renderer dạng chuỗi tự do: "OpenGL ES", "Vulkan (Zink)", "VirGL", "ANGLE", "Vulkan Native", "Phần mềm (CPU)" | Hai tên cuối ("Vulkan Native", "Phần mềm") không tương ứng 1-1 với backend thật của hệ sinh thái (mục 1.3) — cần map lại sang enum |
| `ui/screens/AccountScreen.kt` | Đã mở OAuth bằng trình duyệt tới `.../consumers/oauth2/v2.0/authorize?...&redirect_uri=.../nativeclient` nhưng **không có cơ chế nhận `code` quay lại app** (ACTION_VIEW chỉ mở trình duyệt đi, không bắt callback) | Luồng đăng nhập hiện tại chưa thể hoàn tất; cần device-code flow hoặc deep-link redirect (mục 3.7) |
| `MainActivity.kt` + `AndroidManifest.xml` | Một activity duy nhất, `minSdk 26`, `targetSdk 34`, khoá landscape, đã có quyền INTERNET/VIBRATE/WAKE_LOCK | Game cần **Activity riêng** (GL surface toàn màn hình), không nhồi vào Compose shell hiện tại. CI chỉ build `arm64-v8a` (`.github/workflows/build-apk.yml`, Rust `ejcore`) — armas64 là kiến trúc mục tiêu hợp lý |
| `data/AppFileManager.kt` | Thư mục dùng chung toàn cục: `versions/ mods/ saves/ ...` (chưa có gameDir riêng theo hồ sơ) | Cần thư mục instance riêng theo hồ sơ kiểu Prism (mục 5.4), nếu không mod/save của hai hồ sơ khác loader sẽ đè nhau |
| `data/NativeCore.kt` | Mẫu cầu nối native có sẵn: nạp `.so` Rust qua JNI, thiếu `.so` thì tự rơi xuống Kotlin dự phòng | Mẫu thiết kế tốt để engine áp theo: có/không có native engine phải báo rõ trong chẩn đoán, không được "chạy nửa vời" âm thầm |

**Kết luận hiện trạng:** giao diện + tải nội dung + hồ sơ đã làm thật; thiếu toàn bộ tầng
"chuẩn bị instance → nạp JRE → dựng classpath/args → mở cửa sổ GL → bơm input → chạy main class".

---

## 1. So sánh 3 đường tích hợp lõi chạy game

### 1.1 Tổng quan

| Tiêu chí | (a) Dùng lại lõi PojavLauncher / Amethyst | (b) Tự dựng từ LWJGL 3 + JRE nhúng | (c) Thư viện/launcher khác có sẵn |
|---|---|---|---|
| Mô tả ngắn | Tái dùng nguyên cụm đã chứng minh: JRE Android multi-arch, fork LWJGL3 + GLFW stub, `jre_launcher.c`/`egl_bridge.c`/`input_bridge_v3.c`, gl4es/Zink/Mesa | Tự port OpenJDK cho Android, tự viết GLFW→Android, tự viết context bridge, tự fork LWJGL | Dùng một launcher Android khác làm lõi: **FCL** (HMCL core + Amethyst backend), **Zalith Launcher 2** (Pojav JNI core + Compose UI riêng), **Boat/MCinabox** (LWJGL2, đời cũ) |
| Độ khó tích hợp | **Thấp–trung bình** nếu giữ nguyên module/package `net.kdt.pojavlaunch` và chỉ thay lớp vỏ (UI/launch orchestration) bằng Kotlin của Ellen; trung bình nếu đòi "tách engine thành thư viện sạch" vì code Pojav gắn chặt với Activity/controls/prefs của nó | **Rất cao, tính theo nhiều tháng**: LWJGL upstream chính thức chỉ hỗ trợ Linux/Windows/macOS/FreeBSD — **không có natives Android**; phải tự viết GLFW trên Android EGL + hệ thống callback chuột/bàn phím/gamepad, tự build OpenJDK (NDK, JIT, sandbox Android) | FCL/Zalith: thấp nếu chấp nhận mang cả app của họ làm nền, nhưng **rất khó** nếu muốn trích một phần vì kiến trúc của họ cũng monolith và còn vướng GPL nặng hơn (mục 2). Boat: lõi cũ (LWJGL2 cho ≤1.12.2), không hợp mục tiêu 1.21.4 |
| Thời gian tới MVP vanilla 1.21.4 | **~4–8 tuần** cho 1 lập trình viên (lịch trình mục 4) | **~4–9 tháng+**, rủi ro không về đích cao | FCL/Zalith làm nền: nhanh nhất về mặt "chạy được game", nhưng đổi lại mất quyền kiểm soát UI/kiến trúc và dính GPL toàn ứng dụng |
| Hiệu năng | Là chuẩn tham chiếu của hệ sinh thái Android: gl4es cho vanilla nhẹ, Zink/MobileGlues cho shaders/mod nặng — cùng máy cho FPS tương đương Pojav gốc | Tiềm năng ngang (a) về lý thuyết vì cuối cùng cũng dùng gl4es/Mesa, nhưng thực tế tụt lại nhiều năm "độ mịn" driver/shader-convert | FCL/Zalith dùng chung backend Amethyst/Pojav nên hiệu năng ≈ (a) |
| Java 8/16/17/21 | Pojav & Amethyst đều công bố OpenJDK mobile port **8 / 17 / 21** (ARM32/ARM64/x86/x86_64); bản 1.17 chạy bằng Java **17** thay vì 16 (xem 3.2). FCL còn có 25 cho dòng 26.x mới | Tự build được cả 4 đời nếu đủ sức, nhưng mỗi đời là một nhánh OpenJDK riêng phải vá Android riêng (8u, 17u, 21u...) — chi phí bảo trì nhân theo số đời Java | FCL: 8/17/21/25 (+11). Zalith 2: dùng JRE của Pojav. Boat: chủ yếu Java 8 |
| Renderer | Đủ bộ: gl4es (Holy/NG), Mesa Zink/Kopper + Turnip, VirGL, MobileGlues (+ANGLE driver tuỳ chọn), LTW; chọn theo version/GPU lúc chạy | Chỉ có những gì tự port được — thực tế chỉ làm được 1–2 backend trong thời gian hợp lý | ≈ (a), vì FCL/Zalith đều dựa trên backend Amethyst/Pojav; FCL còn có cơ chế renderer/driver plugin hoá |
| Cảm ứng / tay cầm / bàn phím | Đã có sẵn hệ điều khiển hoàn chỉnh: touch control layout tuỳ biến, gamepad (kể cả passthrough), chuột ảo, bàn phím cứng, zoom surface, input pipe viết lại bằng native. Đây là phần tự làm lại tốn kém nhất nếu đi đường (b) | Phải tự viết toàn bộ: ánh xạ Android `KeyEvent/MotionEvent`/gamepad-axis → GLFW callback, IME cho chat, overlay điều khiển, deadzone... Ellen hiện mới có `TouchPreview` kéo-thử và liệt kê thiết bị thật (chưa phát sự kiện vào game) | FCL/Zalith có hệ điều khiển riêng rất mạnh (ZL2 còn có thư viện chuyển đổi layout FCL↔ZL2) — nhưng cũng là phần dính sâu nhất vào UI của họ |
| Bảo trì dài hạn | Ăn theo upstream: Amethyst đang hoạt động (Pojav gốc đã **archived 09/2025**, successor là Amethyst). Phải có quy trình merge/cherry-pick từ upstream, nếu không fork sẽ trôi xa | Tự chịu trách nhiệm toàn bộ: bản vá bảo mật OpenJDK, driver Mesa/gl4es, thay đổi Android API qua các năm. Chỉ hợp lý với đội có người chuyên native/JVM | FCL/Zalith đang phát triển tích cực; Boat/MCinabox gần như đứng yên |
| Rủi ro giấy phép | LGPL-3.0 (Pojav/Amethyst) — dễ tuân thủ nhất trong 3 đường (mục 2) | Tự viết mới: tự do nhất, nhưng thành phần đi kèm (LWJGL BSD-3, Mesa MIT, OpenJDK GPLv2+CE...) vẫn phải khai báo | GPL-3.0 toàn ứng dụng (FCL, Zalith 2) — nếu copy code vào Ellen thì Ellen phải mở mã nguồn theo GPL-3.0 |
| Kích thước APK / phân phối | JRE + renderer `.so` nặng (mỗi JRE hàng chục MB). Nên tải runtime lúc chạy (như Pojav Runtime Manager) thay vì đóng tất cả vào APK | Tương tự | Tương tự |

### 1.2 Nhận định

- **Khuyến nghị: đường (a) theo kiểu "lõi Amethyst đóng gói riêng + vỏ Kotlin/Compose của Ellen"** —
  giữ nguyên native engine và các lớp Java gốc của Amethyst trong một Gradle module/submodule
  riêng (giữ package để merge upstream dễ), còn tầng lập lịch phát (chuẩn bị instance,
  tải libraries/assets, chọn JRE/renderer, đăng nhập) viết mới bằng Kotlin và nối vào
  `AppController`. Đây chính là mô hình Zalith 2 đã đi (UI Compose mới + lõi JNI Pojav),
  chỉ khác là Zalith dính GPL của chính họ.
- Đường (b) chỉ nên cân nhắc nếu mục tiêu dài hạn là sở hữu công nghệ lõi; chi phí cơ hội
  là đánh đổi toàn bộ tiến độ UI/nội dung đã làm.
- Đường (c) kiểu "lấy FCL làm nền" cho kết quả chạy game nhanh nhất trên giấy, nhưng biến
  Ellen thành bản sửa của FCL (kèm điều khoản §7 của HMCL về đổi tên/phiên bản khi phân
  phối bản sửa — mục 2.2) và mất lợi thế thiết kế "Ellen Cockpit". Chỉ nên dùng FCL/Zalith
  làm **nguồn tham khảo nghiệp vụ** (cách họ tải version, cài loader, map input), không copy mã.

### 1.3 Renderer — chọn backend nào cho từng nhóm máy

Minecraft Java "nói" OpenGL desktop; Android chỉ có OpenGL ES/Vulkan. Mọi đường đều cần lớp
dịch, khác nhau ở mức độ hỗ trợ GL và giá phải trả:

| Backend | Dịch từ | Mức GL | Dùng khi nào | Điểm yếu |
|---|---|---|---|---|
| **gl4es** (Holy GL4ES / NG-GL4ES) | OpenGL 1.1–2.1 → GLES2 | ~GL 2.1 (+ shader converting bù một phần GL3.x) | Vanilla mọi phiên bản, máy yếu, mặc định ổn định nhất | Không chạy được một số mod/shader đòi GL 3.x thật (Iris...) |
| **Mesa Zink / Kopper** (+ driver Turnip cho Adreno) | OpenGL → Vulkan (qua Mesa) | GL 3.1 trên hầu hết Mali; GL 4.5 trên Adreno có Turnip | Mod nặng, shader (Iris), `Create`, Sodium-family trên bản ≥1.17 | Cần Vulkan 1.1+; Adreno không có Turnip dễ crash; Mali đời cũ chỉ đạt GL 3.1 |
| **MobileGlues** | OpenGL 4.x → GLES 3.x trực tiếp | Gần GL 4.x (tuỳ chọn driver ANGLE) | Nhanh + chạy shader tốt trên nhiều máy mới — xu hướng hiện nay của cộng đồng | Còn lỗi hình ảnh cục bộ theo từng GPU/game version (depth/hand-render...) |
| **ANGLE** | OpenGL ES 3.2 → Vulkan | GL 3.2, chỉ bản ≥1.17 | Trường hợp shader/mod thiếu extension trên gl4es; iOS | Pojav đã thay ANGLE bằng LTW trên Android (ghi chú "iOS exclusive") — trên Android hiện nay vai trò này chủ yếu do MobileGlues/ANGLE-driver đảm nhiệm |
| **VirGL** (virglrenderer) | virtio-gpu kiểu máy ảo | Theo driver host | Phương án dự phòng khi các backend trên đều lỗi | Nặng, FPS thấp nhất trong các báo cáo cộng đồng — không nên mặc định |
| **Phần mềm (CPU)** | Mesa llvmpipe / Lavapipe | GL qua CPU | Chỉ để chẩn đoán/mở game khi GPU lỗi | Chậm — giữ làm lựa chọn chẩn đoán, không quảng bá là chế độ chơi |

Ánh xạ sang nhãn UI hiện tại của Ellen (`RamRenderSettings.kt`): "OpenGL ES" → gl4es;
"Vulkan (Zink)" → Zink/Kopper; "ANGLE" → MobileGlues+ANGLE driver; "Vulkan Native" nên đổi
tên thành Zink/Turnip cho đúng bản chất (Minecraft vanilla không có Vulkan backend riêng —
"native" ở đây là driver Vulkan của máy, không phải đường render của game);
"Phần mềm (CPU)" giữ nhưng ghi rõ "chẩn đoán".

---

## 2. Ý nghĩa giấy phép khi fork / liên kết mã nguồn

### 2.1 Giấy phép thực tế của từng dự án (đính chính tiền đề)

| Dự án | Giấy phép công bố | Ghi chú |
|---|---|---|
| **PojavLauncher** | **LGPL-3.0** | Repo đã archived (09/2025); successor là Amethyst |
| **Amethyst-Android** | **LGPL-3.0** | Fork trực tiếp của Pojav, đang phát triển |
| **Fold Craft Launcher (FCL)** | **GPL-3.0** | Dựa trên lõi HMCL + backend Amethyst. Bảng dependencies trong README của FCL tự ghi Amethyst là "GPL-3.0" — mâu thuẫn với LICENSE LGPL-3.0 trong repo Amethyst gốc; khi dùng phải căn cứ **file LICENSE tại commit được ghim**, không căn cứ bảng tóm tắt của downstream |
| **Zalith Launcher 2** | **GPL-3.0** + điều khoản §7 bổ sung (đổi tên để phân biệt bản sửa, giữ nguyên thông báo bản quyền, không dùng văn kiện người dùng riêng của họ) | UI Compose + lõi JNI Pojav |
| **HMCL** | **GPL-3.0-or-later** + điều khoản bổ sung theo §7 (điểm cốt lõi: khi phân phối bản sửa phải đổi tên/phiên bản một cách hợp lý để phân biệt với bản gốc) | FCL port `HMCLCore` sang Android thành `fclcore` — copy phần này là chịu GPL |
| **Prism Launcher** | **GPL-3.0-only** (toàn bộ mã launcher; logo/assets là CC BY-SA 4.0) | C++ / Qt, chỉ để tham khảo nghiệp vụ instance/auth trên PC |

Thư viện thành phần (theo khai báo của upstream): LWJGL 3 **BSD-3-Clause**; Mesa **MIT**;
gl4es **MIT**; virglrenderer **MIT**; MobileGlues **LGPL-2.1**; ANGLE **BSD-3** (một số bản
đóng gói ghi ARR — kiểm tra theo file `.so` thực tế); OpenJDK **GPL-2.0 + Classpath Exception**;
TouchController **LGPL-3.0**; OpenAL-Soft **LGPL-2.1** (một số fork ghi GPL-2.0 — kiểm tra
theo bản dùng); Terracotta/EasyTier có thành phần **AGPL-3.0 / LGPL-3.0** (tránh liên kết
nếu không muốn bị lan truyền AGPL).

### 2.2 Nếu dùng đường (a) — LGPL của Pojav/Amethyst

LGPL cho phép kết hợp với phần mềm khác (kể cả không cùng giấy phép) **với điều kiện**:

1. Giữ nguyên thông báo bản quyền + toàn văn LGPL-3.0/GPL-3.0, kèm danh mục thư viện bên thứ ba
   trong APK và màn hình "Giấy phép" trong app.
2. Cung cấp mã nguồn **của phần LGPL đã sửa** (engine Amethyst + các bản vá) cho người nhận APK,
   kèm đúng phiên bản đã đóng gói (theo tag/commit của APK phân phối).
3. Cho phép thay thế thư viện LGPL bằng bản đã sửa và chạy lại chương trình (relink):
   thực tế trên Android nghĩa là engine đóng gói dạng module/`.so` tách bạch, có script build
   tái tạo được — không được dùng biện pháp kỹ thuật ngăn việc thay thế đó.
4. Không áp thêm hạn chế trái với LGPL lên phần LGPL; ghi rõ phần nào là LGPL, phần nào là của Ellen.
5. Công bố "Corresponding Source": đủ Gradle wrapper, cấu hình NDK/CMake, danh sách phiên bản
   JRE/LWJGL/Mesa đã dùng để người khác build lại được.

Càng giữ engine càng "nguyên khối, ít sửa vào ruột" (chỉ chạm lớp ranh giới Java/JNI),
nghĩa vụ ở điểm 2–3 càng nhẹ và việc merge upstream càng dễ.

### 2.3 Nếu copy mã từ FCL / HMCL / Prism / Zalith (GPL-3.0)

- GPL-3.0 là copyleft mạnh: phân phối APK chứa mã GPL (hoặc tác phẩm phái sinh/liên kết chặt)
  thì **toàn bộ tác phẩm kết hợp phải cấp phép GPL-3.0**, kèm mã nguồn tương ứng và
  "Installation Information" nếu áp dụng. Nói cách khác: copy `fclcore`/mã HMCL vào Ellen
  thì Ellen phải mở nguồn toàn bộ theo GPL-3.0 khi phát hành APK.
- Thêm §7 của HMCL/Zalith: đổi tên/phiên bản để phân biệt bản sửa, không xoá thông báo bản quyền.
- Thực tế đơn giản nhất nếu buộc dùng mã GPL: **chấp nhận mở mã nguồn toàn dự án theo
  GPL-3.0 từ đầu**, gắn LICENSE + nguồn tại tag phát hành, đổi tên/phiên bản phân biệt.
  Với một fan project phân phối miễn phí qua GitHub thì đây là lộ trình khả thi; không thể
  vừa copy lõi GPL vừa giữ kho Ellen là proprietary/ẩn nguồn.

### 2.4 Checklist tuân thủ khi phân phối APK (áp cho cả hai đường)

- [ ] Repo công khai, tag trùng `versionName/versionCode` của APK đang phát hành, chứa
      mã nguồn của mọi phần LGPL/GPL đã dùng (kèm submodule tại đúng commit).
- [ ] Trong APK: `assets/licenses/` (LGPL-3.0, GPL-3.0 nếu có, BSD-3 LWJGL, MIT Mesa/gl4es,
      LGPL-2.1 MobileGlues, GPLv2+CE của OpenJDK...) + màn hình Cài đặt → Giấy phép liệt kê tương ứng.
- [ ] Ghi rõ các bản vá riêng vào engine (nếu có) để merge upstream và để chứng minh nguồn.
- [ ] Không sử dụng tên/nhãn hiệu Pojav/Amethyst/FCL/HMCL/Prism/Zalith gây hiểu lầm là bản chính thức.
- [ ] Tách bạch nghĩa vụ giấy phép mã nguồn với EULA của Mojang/Microsoft về game: giấy phép
      mã nguồn **không** cấp quyền phân phối `client.jar`, tài sản game hay mod của bên thứ ba —
      client/libraries/assets phải do người dùng tự tải từ Mojang/Modrinth như hiện nay.
- [ ] Kiểm tra từng file `.so` đóng gói (đặc biệt ANGLE/OpenAL) theo LICENSE đi kèm đúng bản đó.

---

## 3. Danh sách thành phần bắt buộc của lõi chạy game

### 3.1 Điều phối phiên: "instance" thật (đang thiếu)

Lõi chạy game không chỉ là "mở jar". Mỗi lần chơi cần một instance hoàn chỉnh:

- **libraries**: từ `libraries[]` trong version JSON — tải artifact chính, artifact natives
  (chỉ để *thay bằng bản Android tự cung cấp*, mục 3.3), tôn trọng `rules` (os/arch/features)
  và `downloads.classifiers` với SHA-1/MD5 kiểm chứng (tái dùng `NativeCore` SHA-1 sẵn có).
- **assets**: tải asset index rồi tải từng object về `assets/objects/<2 ký tự đầu>/<hash>`.
  Đây là bước tốn dung lượng nhất sau client và hiện Ellen **chưa làm** — thiếu nó game mở được menu nhưng thiếu texture/âm thanh.
- **natives**: giải nén natives tương ứng kiến trúc vào thư mục natives riêng của instance
  (LWJGL, OpenAL, jemalloc...), nhưng với Android phải **loại natives desktop** và thay bằng
  `.so` Android của fork (3.3).
- **game directory riêng theo hồ sơ**: `saves/`, `mods/`, `resourcepacks/`, `shaderpacks/`,
  `options.txt`, `logs/`... — hiện Ellen dùng thư mục toàn cục (`AppFileManager`), cần chuyển
  sang instance-dir theo hồ sơ (5.4), còn `libraries/` + `assets/` dùng chung toàn cục để tiết kiệm dung lượng.

### 3.2 JRE cho Android (nguồn, kiến trúc, cách chọn)

- **Không dùng** Temurin/Corretto Linux aarch64 nguyên bản: chúng chứa thư viện hệ thống cho
  Linux/glibc, không chạy trực tiếp trong sandbox Android (Bionic, địa chỉ nạp thư viện, JIT...).
- Nguồn dùng được là các bản **OpenJDK mobile port** mà Pojav/Amethyst/FCL đang dùng:
  - PojavLauncherTeam (`android-openjdk-build-multiarch`, các nhánh build JRE 8/17/21; artefact
    dạng `jre8-pojav`, `jre17-pojav` lấy từ GitHub Actions của repo đó, thư mục chứa bản dựng
    cho nhiều kiến trúc — chỉ lấy `aarch64`).
  - Amethyst dùng fork tương ứng (`AngelAuraMC/openjdk-build-multiarch`) cùng cơ chế trên.
  - FCL tự build tại `FCL-Team/Android-OpenJDK-Build` (các nhánh `Build_JRE_8/11/17/21`, cộng 25 mới đây).
- **Kiến trúc:** Ellen hiện chỉ build Rust cho `arm64-v8a` → chỉ cần **aarch64** (đúng nhu cầu đa số thiết bị 2026). Không đóng cả 4 kiến trúc vào APK.
- **Phân phối runtime:** khuyến nghị tải lúc chạy như Pojav Runtime Manager: app tải gói
  `.tar.xz` theo từng đời Java về `filesDir/runtimes/java<major>-aarch64`, kiểm SHA-256,
  giải nén, ghi dấu phiên bản. Đóng sẵn 8+17+21 vào APK sẽ phình APK hàng trăm MB và khó vá bảo mật.
- **Cách chọn theo phiên bản game:** đọc `javaVersion.component` trong version JSON của Mojang
  (trường này là nguồn chuẩn, thay cho việc hard-code theo chuỗi phiên bản):
  ≤1.16.5 → Java 8 · 1.17–1.17.1 vốn cần Java 16 nhưng **dùng Java 17** (cách Pojav/Amethyst đang làm; JRE 16 Android thực tế không tồn tại dạng thương mại) · 1.18–1.20.4 → Java 17 · ≥1.20.5 (gồm 1.21.4) → Java 21. Cho phép ghi đè theo hồ sơ (8.5) nhưng mặc định "tự động".
  * Hệ quả: nhãn "Java 16" trong UI hiện tại nên đổi thành ghi chú "1.17 chạy bằng Java 17 (runtime Android)" để tránh tải một runtime không có.

### 3.3 LWJGL Android natives + lớp GLFW thay thế

- LWJGL upstream không phát hành natives Android. Thứ đang chạy trên Android là **fork riêng**:
  Pojav/Amethyst/FCL đều dùng nhánh LWJGL 3.3.3 đã sửa (repo `PojavLauncherTeam/lwjgl3` /
  bản fork của Amethyst / `FCL-Team/lwjgl3`) + `lwjglx` để tương thích lõi LWJGL2 cho
  Minecraft ≤1.12.2, + stub GLFW tự viết (`jre_lwjgl3glfw`, đóng gói thành
  `lwjgl-glfw-classes.jar`) thay cho `lwjgl-glfw` desktop: mọi lời gọi `glfwInit`,
  `glfwCreateWindow`, `glfwPollEvents`, callback bàn phím/chuột/gamepad được chuyển sang
  cơ chế của Android (EGL surface + hàng đợi sự kiện native).
- Hệ quả thực hành: **không tải natives desktop** từ Mojang (`lwjgl-glfw-natives-linux.jar`...)
  vào classpath lúc chạy Android; thay bằng jar GLFW-stub + các `.so` Android đi kèm fork
  (LWJGL core/glfw/opengl/openal natives bản Android, OpenAL-Soft trên oboe cho âm thanh).
- Thành phần đi kèm: lớp EGL bridge chọn backend theo biến môi trường (`AMETHYST_RENDERER`
  kiểu `opengles2`, `vulkan_zink`, `opengles_mobileglues`...), bảng hàm `br_*` thống nhất
  việc tạo surface/swap buffer cho mọi backend.

### 3.4 Cầu nối input (cảm ứng / bàn phím / tay cầm / chuột)

Kiến trúc đã chứng minh trong Amethyst (tham khảo cấu trúc thư mục, không copy nếu muốn tránh GPL):

- `MinecraftGLSurface` (Android View chứa surface GL) hứng `MotionEvent`, `KeyEvent`,
  gamepad event → `CallbackBridge` (phía Java của VM runtime) → `input_bridge_v3.c` (native)
  → GLFW callback trong JVM của game. Hai JVM tồn tại đồng thời: Dalvik của app và OpenJDK
  runtime của game, cầu nối nằm ở JNI hai chiều.
- Cảm ứng: overlay điều khiển (joystick + cụm nút) phát sự kiện như chuột/bàn phím GLFW;
  có cả chế độ chuột ảo cảm ứng. Ellen đã có dữ liệu cấu hình cảm ứng trong `AppSettings`
  (`ctlSize`, `ctlOpacity`, `touchSensitivity`, `joySide`, `showJoystick/showCtlButtons`) và
  `TouchPreview` kéo thử được — giai đoạn 2 cần biến khung xem thử đó thành overlay thật
  nằm chồng lên GL surface, phát đúng định dạng mà bridge hiểu.
- Bàn phím cứng/chuột USB/Bluetooth: lọc thiết bị thật bằng `InputDevice` (Ellen đã làm ở
  `KeyboardSettings.kt`), ánh xạ `KeyEvent.KEYCODE_*` → `GLFW_KEY_*` theo `keyMap` sẵn có;
  chat cần IME (InputConnection) để gửi ký tự, kể cả tiếng Việt có dấu.
- Tay cầm: `SOURCE_GAMEPAD/JOYSTICK`, deadzone theo `padDeadzone`, rung theo cấu hình;
  lưu ý một số tay cầm cần chế độ "passthrough" để game tự đọc trục/nút thay vì app dịch sẵn.
- Mẹo độ trễ: đường input của Amethyst có hai chế độ — bơm theo hàng đợi mỗi frame khi đang
  chơi, và callback trực tiếp khi ở menu để giảm độ trễ; kèm tối ưu Critical Native khi có.

### 3.5 Lớp dịch OpenGL (đã tóm tắt ở 1.3, đây là vị trí trong hệ thống)

Nằm dưới LWJGL: game gọi OpenGL → LWJGL native (Android build) → EGL bridge → backend
(gl4es / Mesa Zink-Kopper / MobileGlues / VirGL). Biến môi trường điều khiển backend được
đặt từ tầng Kotlin **trước khi** nạp JVM runtime (cách Amethyst làm trong `JREUtils`):
`AMETHYST_RENDERER`, `LIBGL_ES`, `GALLIUM_DRIVER=zink`, `MESA_GL_VERSION_OVERRIDE=4.6COMPAT`,
bật Turnip trên Adreno tương thích... Lỗi renderer thường biểu hiện là crash ngay khi tạo
context — cần cơ chế thử-sai: mặc định gl4es, Zink chỉ bật khi kiểm tra thấy Vulkan hợp lệ.

### 3.6 Truyền tham số: phiên bản / loader / RAM / JVM args

Trình tự dựng lệnh chạy (theo chuẩn version JSON của Mojang + cách mọi launcher lớn làm):

1. **Đọc version JSON** của đúng phiên bản (Ellen đã lưu `<version>.json` cạnh client jar):
   `mainClass`, `libraries[]`, `arguments.jvm/game` (bản cũ dùng `minecraftArguments` chuỗi),
   `assetIndex`, `javaVersion`, `downloads.client`.
2. **Đánh giá `rules`** cho từng library/argument: điều kiện `os.name/arch`, `features`
   (vd `has_custom_resolution`, `is_demo_user`) — bỏ qua phần tử không khớp Android.
3. **Tải** còn thiếu: client jar (đã có), libraries (3.1), assets (3.1). Kiểm SHA-1 bằng
   `NativeCore` sẵn có; sai hash xoá file hỏng như luồng tải hiện tại.
4. **Loader** (sau MVP vanilla):
   - *Fabric/Quilt:* dùng metadata JSON của loader (Fabric Meta API: loader profile chứa
     `libraries` + `mainClass` của Knot) — không cần chạy installer GUI; viết version JSON
     tổng hợp (kế thừa bản Mojang) rồi nạp như vanilla.
   - *Forge/NeoForge:* installer chính thức chạy một loạt "processors" có đầu ra là file.
     Cách cộng đồng làm trên Android: chạy installer headless trong chính JVM nhúng
     (Pojav có module `forge_installer` chạy bằng JVM nền + javaagent điều khiển không tương tác,
     và FCL port logic của HMCL để chạy processors). Đây là phần phức tạp nhất của loader —
     làm sau cùng, không nằm trên đường tới MVP.
5. **Dựng JVM args:** lấy `arguments.jvm` hợp lệ (lọc `-XstartOnFirstThread` của macOS...),
   thay placeholder `${classpath}` (nối `:` toàn bộ jar client + libraries + loader),
   `${natives_directory}`, `${launcher_name}`, `${launcher_version}`; cộng cấu hình người dùng:
   `-Xmx<ramGB>G` (từ hồ sơ/settings, kèm `-Xms256M/512M`), `-Djava.library.path=<natives>`
   và `-Dorg.lwjgl.librarypath`, cờ headless/AWT tuỳ bản cũ, và **JVM args riêng theo hồ sơ** (8.5).
6. **Dựng game args:** thay `${auth_player_name}`, `${auth_uuid}`, `${auth_access_token}`
   (token thật của Microsoft hoặc giá trị offline), `${user_type}` (`msa`/`legacy`),
   `${version_name}`, `${version_type}`, `${game_directory}`, `${assets_root}`,
   `${assets_index_name}` (bản cũ còn `${game_assets}` dạng chuỗi); cộng quick-play nếu chọn
   server/thế giới từ UI (`--quickPlayMultiplayer <địa chỉ>` / `--quickPlaySingleplayer <world>`, bản >1.19).
7. **Khởi động JVM nhúng:** gọi `JLI_Launch` của JRE đã chọn (qua `libjli.so`/`jre_launcher.c`
   của engine) với toàn bộ args trên + biến môi trường renderer/input. Game chạy **trong cùng
   tiến trình app** — hệ quả quan trọng: thoát game là kết thúc JVM nhúng, vòng đời app phải
   thiết kế theo hướng này (5.5).

### 3.7 Xác thực Microsoft / Xbox Live / XSTS / Minecraft Services

Chuỗi chuẩn (đã đối chiếu tài liệu cộng đồng và mã của các launcher lớn):

1. **Microsoft OAuth (Entra ID):** đăng ký ứng dụng Azure loại **Personal Microsoft accounts
   only** (tenant `consumers` — tenant `common`/tenant_id đều lỗi với scope Xbox), lấy
   **Client ID**, không cần client secret (public client). Xin scope `XboxLive.signin offline_access`.
   - *Đường ngắn gọn trên Android:* **device-code flow** — app hiện mã + URL để người dùng mở
     trên trình duyệt bất kỳ, app poll token endpoint tới khi được cấp access+refresh token.
     Không cần deep-link/callback server — hợp với hạn chế hiện tại của `AccountScreen`.
   - *Đường auth-code + PKCE* với redirect deep-link riêng của app là lựa chọn thay thế,
     bắt buộc đăng ký redirect URI trong Azure và bắt callback bằng intent-filter.
   - **Lưu ý thời gian chờ:** ứng dụng Azure tạo sau 05/2023 phải nộp form duyệt quyền truy cập
     Minecraft API của Mojang (`aka.ms/mce-reviewappid`) và chờ duyệt mới đổi được XSTS token
     thành Minecraft access token — đây là rủi ro tiến độ, phải khởi động hồ sơ sớm, song song với engine.
2. **Xbox Live:** `POST https://user.auth.xboxlive.com/user/authenticate` với
   `AuthMethod=RPS`, `RpsTicket=d=<Microsoft access token>`, `RelyingParty=http://auth.xboxlive.com`
   → nhận XBL token + `uhs` (user hash). Lưu ý bắt buộc header `Content-Type: application/json`.
3. **XSTS:** `POST https://xsts.auth.xboxlive.com/xsts/authorize` với XBL token,
   `SandboxId=RETAIL`, `RelyingParty=rp://api.minecraftservices.com/` → XSTS token.
   Mã lỗi `XErr` cần hiển thị dễ hiểu cho người dùng (chưa có tài khoản Xbox 2148916233,
   quốc gia không hỗ trợ 2148916235, trẻ em cần gia đình 2148916238, cần xác thực tuổi Hàn Quốc 2148916236...).
4. **Minecraft Services:** `POST https://api.minecraftservices.com/authentication/login_with_xbox`
   với `identityToken = "XBL3.0 x=<uhs>;<xsts_token>"` → Minecraft access token (hạn ~24h).
5. **Kiểm tra quyền sở hữu:** `GET /entitlements/mcstore` (Bearer) — phải có `game_minecraft`/`product_minecraft`.
6. **Hồ sơ:** `GET /minecraft/profile` → UUID, tên người chơi, skin/cape.
7. **Vòng đời token:** lưu refresh token Microsoft (mã hoá bằng Android KeyStore, không lưu
   plaintext trong SharedPreferences, không ghi log access token); hết hạn thì chạy lại từ
   bước 2 bằng refresh token. Tài khoản offline: bỏ qua toàn bộ chuỗi, UUID tính bằng
   `UUID.nameUUIDFromBytes("OfflinePlayer:<tên>")`, `user_type=legacy`, token để trống/0 theo quy ước launcher.

---

## 4. Lộ trình giai đoạn 2 theo tuần + rủi ro

Giả định 1 lập trình viên toàn thời gian, mốc "chơi được" là vanilla offline trước.

| Tuần | Hạng mục | Tiêu chí hoàn thành (exit criteria) |
|---|---|---|
| 1 | **Spike & chốt hướng:** ghim một commit Amethyst (engine), dựng thử module riêng cạnh app Ellen, build ra APK có cả Compose UI lẫn `.so` của engine cho `arm64-v8a`; viết file giấy phép khung (mục 2.4) | APK build được cả hai phần qua CI; mở được màn hình Ellen bình thường |
| 2 | **Chuẩn bị instance:** resolver version JSON đầy đủ trong `NetworkClients` (kế thừa file `.json` đã lưu ở bản 0.3.1): lọc rules, tải libraries + assets + natives của **1.21.4**, kiểm SHA-1 bằng `NativeCore` | Một instance 1.21.4 tải xong, thiếu file nào báo đúng file đó |
| 3 | **Runtime Manager:** tải/giải nén/kiểm hash JRE 21 aarch64 về `filesDir/runtimes`, chọn runtime theo `javaVersion` của version JSON, bắt đầu nạp JVM nhúng tới màn hình loading của game với renderer gl4es | Thấy logo/loading Minecraft 1.21.4 trên máy thật |
| 4 | **Renderer & hiển thị:** chọn backend theo GPU/Vulkan (mặc định gl4es, Zink khi đủ điều kiện), nối tỉ lệ phân giải/DPI, xử lý thông báo lỗi context có hướng dẫn đổi renderer | Vào được thế giới tạo mới, đi lại không crash trên 2 máy khác hãng GPU |
| 5 | **Input v1:** biến `TouchPreview` thành overlay thật trên GL surface (joystick + nút nhảy/đặt/đánh), bàn phím cứng + chuột đi qua bridge, hiện bàn phím chat (IME) khi mở chat | Chơi được bằng cảm ứng thuần, mở chat gõ được tiếng Việt |
| 6 | **Tay cầm + tài khoản offline hoàn chỉnh + thoát/re-enter:** gamepad mapping/deadzone, nút thoát game đưa về màn hình Chơi (khởi động lại tiến trình nếu cần — 5.5), offline UUID đúng chuẩn | Chơi bằng tay cầm; thoát–vào lại không kẹt trạng thái |
| 7 | **Microsoft thật (song song từ tuần 1 ở mảng hồ sơ duyệt app):** device-code flow → Xbox/XSTS/Minecraft Services → lưu token mã hoá, kiểm entitlements + profile, hiển thị skin/tên thật | Đăng nhập được tài khoản có bản quyền, vào server online-mode; sai XErr hiện thông báo đúng nguyên nhân |
| 8 | **Fabric:** nạp loader qua metadata (không installer), thư mục `mods/` riêng theo hồ sơ, thử Fabric API + Sodium trên 1.21.4 | Một modpack Fabric nhỏ chạy được; chuyển hồ sơ vanilla ↔ Fabric không lẫn mod |
| 9 | **Java 17 + bản 1.20.1, mở rộng renderer:** kiểm thử chuỗi 1.20.1/Forge cơ bản, bật MobileGlues cho máy đủ điều kiện, preset "Tự tối ưu theo máy" (`applyAutoOptimize` sẵn có) map sang renderer/JVM args thật | 1.20.1 vanilla chạy; máy yếu vẫn mở được bằng gl4es |
| 10 | **Forge/NeoForge headless + bản cũ:** processors cho Forge 1.20.1, kiểm tra 1.16.5 (Java 8, LWJGLX) nếu còn nhu cầu | Cài một Forge mod cơ bản thành công qua luồng tải trong app |

Sau tuần 10: đóng gói phát hành (kiểm giấy phép 2.4, APK signed, trang nguồn trùng tag,
thử nghiệm trên máy Mali + Adreno + thiết bị đã root/ROM tuỳ biến).

### Rủi ro chính và cách giảm rủi ro

| Rủi ro | Mức độ | Giảm thiểu |
|---|---|---|
| Lỗi duyệt Client ID với Mojang (app Azure mới sau 05/2023) làm đăng nhập Microsoft tắc nhiều tuần | Cao | Nộp hồ sơ duyệt **ngay tuần 1**, chạy song song; MVP dùng offline trước, Microsoft là điểm nối sau — kiến trúc auth phải tách lớp để thay được Client ID mà không sửa engine |
| JVM nhúng trong tiến trình app: thoát game không sạch, vào lại lần 2 sót trạng thái native/JNI | Cao | Chấp nhận mô hình "mỗi phiên game là một đời tiến trình": thoát game → kết thúc tiến trình → mở lại launcher (giống cách nhiều launcher xử lý); chụp log native/JVM vào thư mục chẩn đoán sẵn có |
| Khác biệt GPU/driver: Zink crash trên Adreno không Turnip, MobileGlues lỗi hình cục bộ, ANGLE chậm | Cao | Mặc định gl4es (an toàn nhất); Zink/MobileGlues bật có điều kiện theo kiểm tra Vulkan/GPU; fallback tự động về gl4es khi tạo context thất bại; ghi rõ trong chẩn đoán máy nào đang dùng backend gì |
| Forge installer processors nặng và khó headless trên Android | Trung bình | Đẩy xuống tuần 10; MVP chỉ vanilla + Fabric; nếu processors quá khó, dùng đường chạy installer bằng JVM nền như Pojav `forge_installer` thay vì tự viết lại |
| Upstream Amethyst thay đổi nhanh / Pojav đã archived | Trung bình | Ghim commit, giữ engine trong module riêng ít sửa nội bộ, merge theo đợt có ghi chú thay đổi; không sửa sâu vào mã gốc ngay từ đầu |
| Ràng buộc Android hiện đại: targetSdk tăng, chính sách Google Play với JRE tải lúc chạy, trang giấy phép Play | Trung bình | Phân phối qua GitHub như hiện nay; giữ targetSdk 34 cho tới khi engine ổn định; runtime tải về được kiểm hash SHA-256 và đặt trong thư mục riêng của app |
| Dung lượng: libraries+assets của một bản game vài trăm MB, nhiều hồ sơ dễ phình bộ nhớ | Trung bình | `libraries/`/`assets/` dùng chung toàn cục; chỉ gameDir riêng theo hồ sơ; thêm chức năng dọn instance cũ ở màn hình Quản lý file (đã có khung) |
| Chi phí nhiệt/pin khi ép renderer nặng trên máy yếu | Thấp | Mặc định phân giải 70–90% theo RAM máy (`applyAutoOptimize` sẵn có), scheduler cảnh báo khi cấp RAM vượt khuyến nghị |

---

## 5. Đề xuất kiến trúc cụ thể nối vào `AppController` hiện tại

### 5.1 Vị trí `GameEngine` và các lớp mới

Tôn trọng cấu trúc hiện tại (`ui/AppController.kt` điều phối; `data/` chứa dịch vụ nền;
`native-core/` là Rust) và giữ engine gốc ở ranh giới hẹp nhất có thể:

```
app/src/main/java/com/ellenjoe/launcher/
  data/
    engine/
      GameEngine.kt            // interface + LaunchRequest/Session/State (thuần Kotlin)
      amethyst/
        AmethystGameEngine.kt  // adapter: dịch LaunchRequest -> lời gọi engine gốc (JREUtils/Tools...)
    launch/
      VersionResolver.kt       // mở rộng MojangClient: libraries/assets/rules/javaVersion
      LibraryAssetDownloader.kt// tận dụng DownloadEngine + NativeCore SHA-1 hiện có
      LoaderInstaller.kt       // Fabric trước (metadata), Forge headless sau
      LaunchArgsBuilder.kt     // dựng jvm/game args + thay placeholder (3.6)
    runtime/
      JreRuntimeManager.kt     // tải/giải nén/kiểm hash JRE aarch64 theo đời Java
    auth/
      MicrosoftAuthClient.kt   // device-code -> Xbox -> XSTS -> Minecraft Services (3.7)
  ui/
    GameActivity.kt            // MỚI: Activity toàn màn hình chứa GL surface + overlay điều khiển
```

- Engine gốc của Amethyst (gồm cả phần Java `net.kdt.pojavlaunch...` và native
  `jre_launcher.c`/`egl_bridge.c`/`input_bridge_v3.c` + fork LWJGL3) được **ghim nguyên trạng**
  trong một Gradle module/submodule riêng, giữ package gốc để việc cập nhật upstream là
  việc "kéo commit mới" chứ không phải "hợp nhất sửa chữa". `AmethystGameEngine` là lớp duy
  nhất biết tới engine gốc; toàn bộ phần còn lại của Ellen chỉ nói chuyện qua `GameEngine`.
- `AppController` giữ vai trò điều phối (đúng như comment hiện tại): thêm
  `val gameEngine: GameEngine` (tiêm vào ở constructor hoặc khởi tạo trong `init`),
  các hàm `prepareLaunch(profile)` / `launchSelected()` / `stopGame()`, và trạng thái
  `engineState: EngineState` (Idle/Preparing/Launching/Running/Failed(message)) để HomeScreen
  hiện tiến trình thay cho dialog giai đoạn 2. Việc tải instance nặng chạy trên
  `Dispatchers.IO` như mọi luồng tải hiện nay; log của game nối vào `logLines` sẵn có.

### 5.2 Hợp đồng interface (phác thảo, chưa phải mã final)

```kotlin
// data/engine/GameEngine.kt
interface GameEngine {
    val isAvailable: Boolean                     // .so/JRE đã sẵn sàng chưa (mẫu NativeCore)
    val state: StateFlow<EngineState>
    fun prepare(request: LaunchRequest, onProgress: (Float, String) -> Unit)
    fun launch(request: LaunchRequest, surface: Surface)
    fun stop()
}

data class LaunchRequest(
    val profile: PlayerProfile,
    val versionId: String,            // 1.21.4
    val loader: String,               // vanilla/fabric/forge/neoforge/quilt
    val loaderVersion: String? = null,
    val javaRuntime: String,          // "auto" | "Java 8" | "Java 17" | "Java 21"
    val renderer: RendererKind,        // enum map từ chuỗi UI (5.3)
    val ramGB: Float,
    val jvmArgs: List<String>,        // args riêng của hồ sơ
    val playerName: String,
    val authUuid: String,
    val authAccessToken: String,      // token Microsoft hoặc offline
    val userType: String,             // "msa" | "legacy"
    val gameDir: File,                // instance dir riêng của hồ sơ
    val width: Int, val height: Int,
    val quickPlayServer: String? = null,
)

enum class RendererKind { GL4ES, ZINK, MOBILEGLUES, VIRGL, ANGLE, SOFTWARE }
```

`GameActivity` không thuộc Compose shell: nó tự dựng `SurfaceView`/GL surface của engine,
xếp overlay điều khiển cảm ứng (tái dùng dữ liệu `AppSettings` sẵn có) và forward
key/gamepad/mouse event xuống bridge. `MainActivity` chỉ mở `GameActivity` kèm request đã chuẩn bị.

### 5.3 Dữ liệu cần thêm vào `PlayerProfile`

Giữ nguyên 6 trường hiện có; bổ sung các trường sau với default an toàn trong
`loadProfiles()/saveProfiles()` của `AppController` (đọc bằng `opt*` như hiện nay nên hồ sơ cũ tự tương thích):

| Trường mới | Kiểu | Mặc định | Dùng cho |
|---|---|---|---|
| `instanceId` | String | slug từ tên hồ sơ | Tên thư mục gameDir riêng (`filesDir/instances/<id>/`) |
| `javaRuntime` | String | `"auto"` | Ghi đè chọn JRE; "auto" = theo `javaVersion` của version JSON |
| `rendererId` | String | map từ `renderer` hiện tại | Enum backend thật (5.2), tách khỏi nhãn hiển thị |
| `loaderVersion` | String? | null | Phiên bản Fabric/Forge cụ thể đã cài |
| `resolutionScale`, `renderDistance`, `fpsLimit`, `fastGraphics` | Int/Int/String/Boolean | null → lấy từ `AppSettings` toàn cục | Hồ sơ tự chứa cấu hình đồ hoạ như đã quảng bá; null nghĩa là "theo cấu hình chung" |
| `jvmArgs` | String | `""` | JVM arguments riêng (giống Prism/HMCL) — tách bằng khoảng trắng, xử lý ngoặc trong lúc dựng lệnh |
| `selectedServer` | String? | null | Quick-play: server bấm "Vào ngay" ở màn hình Máy chủ (đã lưu `ServerItem`) |
| `lastPlayedAt` | Long | 0 | Sắp xếp hồ sơ gần đây, hiển thị chẩn đoán |

Không đặt access/refresh token trong `PlayerProfile`: token thuộc tài khoản dùng chung,
lưu ở kho riêng mã hoá KeyStore (mục 3.7), hồ sơ chỉ tham chiếu `accountMode` qua `AppSettings`.

### 5.4 Bố cục thư mục dữ liệu mới (mở rộng `AppFileManager`)

```
filesDir/
  runtimes/java21-aarch64/        (JRE tải lúc chạy)
  libraries/                      (dùng chung mọi hồ sơ)
  assets/objects/                 (dùng chung)
  versions/<id>/<id>.jar|json     (như hiện tại)
  instances/<instanceId>/         (gameDir riêng theo hồ sơ)
      saves/ mods/ resourcepacks/ shaderpacks/ logs/ options.txt
  downloads/ logs/ backups/       (như hiện tại)
```

`AppFileManager.dir()` chỉ cần thêm khoá `runtimes`, `libraries`, `assets`, `instances`.
Thư mục `mods/` toàn cục hiện tại giữ vai trò "kho chứa chờ kéo vào hồ sơ" hoặc chuyển hẳn
sang instance khi phát hành giai đoạn 2 (chọn một cách duy nhất và ghi rõ trong UI để tránh nhầm).

### 5.5 Vòng đời phiên game (điểm cần chốt khi viết mã)

1. HomeScreen bấm CHƠI NGAY → `AppController.launchSelected()`:
   kiểm tra version đã tải chưa (đã có `isVersionInstalled`) → đảm bảo instance + runtime
   (tải thiếu nếu cần, báo tiến trình) → mở `GameActivity`.
2. `GameActivity` tạo surface, gọi `gameEngine.launch(request, surface)`; nút thoát trong game
   (hoặc phím Back đã được bridge xử lý khi không có tác vụ) → `stop()`.
3. Vì JVM nhúng chạy cùng tiến trình, **đóng phiên game = kết thúc tiến trình app và mở lại
   launcher về màn hình Chơi** (mô hình "recreate after exit"). Đây là đánh đổi chấp nhận được
   cho MVP; ghi rõ trong tài liệu người dùng để không bị coi là lỗi "văng về màn hình chính".
4. Log JVM/native trong phiên được ghi vào `instances/<id>/logs/` và nối vào màn hình
   Chẩn đoán hiện có (đã có nút sao chép log).

---

## 6. Kết luận & khuyến nghị

1. **Đi đường (a) có kiểm soát**: ghim engine Amethyst nguyên trạng trong module riêng
   (LGPL-3.0, GPU/input/JRE/LWJGL đã hoàn thiện), viết mới toàn bộ tầng Kotlin:
   resolver phiên bản, tải libraries/assets, runtime manager, auth, launch-args và
   `GameActivity` + overlay điều khiển bằng dữ liệu cấu hình Ellen đã có.
2. **MVP = vanilla 1.21.4 + Java 21 + gl4es + offline** trong ~6 tuần; Fabric ở tuần 8;
   Microsoft thật phụ thuộc tốc độ duyệt Client ID nên nộp hồ sơ ngay khi bắt đầu;
   Forge headless để sau cùng.
3. **Sửa hai điểm dữ liệu hiện tại trước khi viết engine**: bỏ khái niệm runtime "Java 16"
   khỏi mapping mặc định (1.17 chạy bằng Java 17), và map 6 nhãn renderer UI sang enum
   backend thật (đổi tên "Vulkan Native", hạ "Phần mềm CPU" xuống vai trò chẩn đoán).
4. **Chốt giấy phép trước khi phát hành APK đầu tiên có engine**: giữ engine LGPL tách bạch,
   công bố nguồn của phần đó tại tag phát hành, kèm danh mục giấy phép trong APK;
   tuyệt đối không copy mã GPL của FCL/HMCL/Zalith/Prism vào Ellen nếu không định mở toàn
   bộ Ellen theo GPL-3.0.
5. Không tự dựng LWJGL/JRE từ đầu (đường b) trong giai đoạn này — đó là dự án nhiều tháng
   chỉ để quay lại đúng điểm mà hệ sinh thái đã đứng, và tự dựng phần input/renderer là
   nơi Ellen hiện còn khoảng cách lớn nhất cần lấp bằng cách tái dùng có chọn lọc.

---

## Nguồn tham khảo đã tra cứu

- Hiện trạng mã nguồn Ellen Joe Launcher: `/data/user/0/ai.antigem/files/home/projects/ellen-joe-launcher/README.md`,
  `app/src/main/java/com/ellenjoe/launcher/ui/AppController.kt`,
  `app/src/main/java/com/ellenjoe/launcher/data/NetworkClients.kt`,
  `.../data/Models.kt`, `.../data/SettingsStore.kt`, `.../data/AppFileManager.kt`,
  `.../ui/screens/settings/RamRenderSettings.kt`, `.../ui/screens/AccountScreen.kt`,
  `app/src/main/AndroidManifest.xml`
- PojavLauncher (LGPL-3.0, archived 09/2025, thông báo successor Amethyst; danh sách JRE 8/17/21, OpenGL trong JVM nhúng): https://github.com/PojavLauncherTeam/PojavLauncher
- Amethyst-Android (LGPL-3.0; JRE 8/17/21; MobileGlues LGPL-2.1; cách lấy JRE/LWJGL khi build): https://github.com/AngelAuraMC/Amethyst-Android
- Cấu trúc native layer của Amethyst (JNI hai JVM, `jre_launcher.c`, `egl_bridge.c`, `input_bridge_v3.c`, bảng backend `br_*`, biến môi trường renderer; nguồn thứ cấp dựa trên mã Amethyst): https://deepwiki.com/AngelAuraMC/Amethyst-Android/3-native-layer-and-graphics
- Cài JRE cho Pojav bằng tay (artifact từ GitHub Actions của `android-openjdk-build-multiarch`, chỉ lấy bản `pojav` không lấy JDK): https://www.pojav.ru/wiki/faq/android/JAVARUNTIMES.html
- Repo build OpenJDK cho Android của Pojav (nhánh JRE 8/17/21): https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch
- Wiki renderer của Pojav (Holy GL4ES mặc định, LTW, ANGLE chỉ 1.17+ và đã thay bằng LTW, Zink theo GPU/Turnip): https://pojav.ru/wiki/faq/android/RENDERERS.html
- Fork LWJGL3 cho Pojav (sửa cho Android/iOS, tích hợp `lwjglx` cho bản ≤1.12.2; BSD-3): https://github.com/PojavLauncherTeam/lwjgl3
- LWJGL upstream không có Android natives (chỉ Linux/Windows/macOS/FreeBSD...): https://github.com/LWJGL/lwjgl3
- Fold Craft Launcher (GPL-3.0; dùng lõi HMCL + backend Amethyst; JRE 8/17/21/25; bảng giấy phép thư viện kể cả điểm mâu thuẫn Amethyst): https://github.com/FCL-Team/FoldCraftLauncher
- Bản build OpenJDK của FCL-Team (nhánh theo đời Java, đủ aarch64): https://github.com/FCL-Team/Android-OpenJDK-Build
- Zalith Launcher 2 (GPL-3.0 + điều khoản §7; Compose UI trên lõi JNI Pojav): https://github.com/ZalithLauncher/ZalithLauncher2
- HMCL (GPL-3.0-or-later + điều khoản §7 về đổi tên/phiên bản khi phân phối bản sửa): https://github.com/HMCL-dev/HMCL
- Prism Launcher — trang Copying (GPL-3.0 cho mã launcher, CC BY-SA cho logo/assets): https://prismlauncher.org/wiki/overview/copying/
- Prism Launcher trên GitHub (khai báo GPL-3.0-only): https://github.com/PrismLauncher/PrismLauncher
- Chuỗi xác thực Microsoft → Xbox Live → XSTS → Minecraft Services (endpoint, tenant `consumers`, form duyệt app `aka.ms/mce-reviewappid`, mã XErr, entitlements, profile): https://minecraft.wiki/w/Microsoft_authentication
- MobileGlues (backend GL→GLES3.x thời mới, tuỳ chọn ANGLE driver): https://github.com/MobileGL-Dev/MobileGlues-release
- Boat (lõi Android/LWJGL2 đời cũ, chỉ để đối chiếu hướng (c)): https://github.com/AOF-Dev/Boat

*Ghi chú về thời hạn nguồn: tình trạng repo/tính năng của Amethyst, FCL, Zalith thay đổi liên tục;
mọi nhận định ở trên dựa trên trạng thái công bố tại thời điểm tra cứu và cần kiểm lại LICENSE
cùng commit được ghim trước khi đóng gói phát hành.*
