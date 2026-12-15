# UI Audit — Ellen Joe Launcher (từ rà soát QA tự động)

Rà soát tĩnh toàn bộ `ui/` + `ui/screens/`, giả định máy thật: font scale 1.3, chiều cao ngang ~400dp, bề ngang 640–900dp.

## Ưu tiên đã xử lý trong 0.3.2

| Mã | Vấn đề | Cách sửa |
|---|---|---|
| C1 | Icon Modrinth nạp toàn bộ file vào RAM, không giới hạn dung lượng | Giới hạn cứng 512KB/icon trong `AsyncModIcon` |
| C2/C3/C4 | `exists()/listFiles()/StatFs` chạy trong lúc vẽ giao diện, lặp lại mỗi tick tiến độ tải | Chuyển sang `produceState` trên `Dispatchers.IO`, khóa theo số lượt tải hoàn tất |
| C5 | Đọc `lastModified()` của ảnh nền mỗi lần vẽ lại | Dùng `customWallpaperStamp` lưu trong settings làm khóa |
| K1 | Hàng Game + Loader tràn ngang ở bề ngang nhỏ | Bọc `horizontalScroll` |
| K2 | Chỉ có 1 breakpoint 640dp khiến bề ngang 640–900dp bị ép cột | Nâng breakpoint compact lên 900dp (dùng thanh điều hướng ngang trên cùng) |
| K13 | Cỡ nút điều khiển cho phép 40px quá nhỏ; khung thử cao cứng 196dp | Tối thiểu 48px, khung đổi sang `heightIn(min)` |
| K17 | Chữ trắng trên nút cyan không đọc nổi | Accent Xanh Kim Cương dùng `onPrimary` tối |
| K19 | Chuyển màn hình nhưng giữ nguyên vị trí cuộn giữa trang | Khóa `rememberScrollState` theo màn hình + mục cài đặt |
| K21 | Thông báo số thiết bị sau quét hiển thị số cũ | Bỏ số khỏi toast, đếm lại ở lần vẽ sau |
| K22 | Chip Loader tưởng như lọc tìm kiếm nhưng không có tác dụng | Ghi chú rõ loader chỉ áp khi tải |

## Còn lại cho các bản sau

- Chưa có mô tả TalkBack (`contentDescription`) cho các nút biểu tượng và trạng thái `selected` cho thẻ bấm được (K8/K9/K10).
- Vùng chạm tự chế (nav pill, avatar rail, mục Settings) còn nhỏ hơn 48dp ở một số chỗ (K6/K7).
- Danh sách dài vẫn vẽ toàn bộ một lần thay vì lazy (H3); icon chưa có cache đĩa như Coil (C1 mới chỉ chặn tràn RAM).
- Một số chiều cao cứng (thẻ hồ sơ, sơ đồ tay cầm, ô preset) và hộp log chưa cuộn riêng (K12/K14/K15).
- Tương phản chữ trên ảnh nền sáng khi người dùng kéo độ tối phủ về 0% (K18).
