package com.ellenjoe.launcher.data.engine

/** Yêu cầu khởi chạy một hồ sơ chơi. Token tài khoản tuyệt đối không nằm ở đây. */
data class LaunchRequest(
    val profileName: String,
    val version: String,
    val loader: String,
    val javaRuntime: String,
    val ramGB: Float,
    val renderer: String,
    val serverAddress: String? = null,
    /** Tên tài khoản offline (mặc định lấy từ AppSettings.offlineName ở tầng gọi). */
    val offlineName: String = "",
    /** UUID offline; để trống thì adapter tự suy ra chuẩn OfflinePlayer:<tên>. */
    val offlineUuid: String = "",
    /**
     * Phiên bản loader cụ thể (vd Fabric "0.16.14"); để trống nghĩa là
     * adapter/engine tự lấy bản mới nhất tương thích (hoặc bản đã cài sẵn
     * cho đúng phiên bản game). Từ Phase 7 `PlayerProfile` lưu trường này;
     * khi để trống ở đây, `ZalithGameEngine` tự tra bản ghim của hồ sơ theo
     * [profileName] trong kho hồ sơ đã lưu (cùng mẫu với accountMode ở Phase 6).
     */
    val loaderVersion: String = "",
    // ---- Phase 7: cài đặt overlay cảm ứng trong game (Cài đặt → Điều khiển) ----
    // null = tầng gọi không truyền; ZalithGameEngine điền từ cài đặt đã lưu
    // trước khi truyền sang GameActivity qua intent, để chỉnh ở Cài đặt có
    // tác dụng ngay trong game mà không phụ thuộc đọc SharedPreferences đa
    // tiến trình ở tiến trình :game.
    /** Kích thước nút điều khiển (dp); null = dùng giá trị đã lưu. */
    val ctlSize: Int? = null,
    /** Độ đậm nút điều khiển (%), 10..100; null = dùng giá trị đã lưu. */
    val ctlOpacity: Int? = null,
    /** Phía joystick: "left"/"right"; null = dùng giá trị đã lưu. */
    val joySide: String? = null,
    /** Hiện joystick ảo hay không; null = dùng giá trị đã lưu. */
    val showJoystick: Boolean? = null,
    /** Hiện cụm nút Đập/Đặt/Nhảy/... hay không; null = dùng giá trị đã lưu. */
    val showCtlButtons: Boolean? = null,
    // ---- Phase 8: vị trí kéo-thả cụm overlay + độ nhạy cảm ứng/gamepad ----
    // Cùng quy ước nullable như Phase 7: null = tầng gọi không truyền,
    // ZalithGameEngine điền từ cài đặt đã lưu trước khi sang GameActivity.
    /**
     * Dịch chuyển cụm joystick theo chiều ngang, đã chuẩn hoá -1..1
     * (dương = sang phải; pixel = offset × nửa chiều rộng khung).
     */
    val joyOffsetX: Float? = null,
    /** Dịch chuyển cụm joystick theo chiều dọc (dương = xuống). */
    val joyOffsetY: Float? = null,
    /** Dịch chuyển cụm nút theo chiều ngang, chuẩn hoá -1..1. */
    val btnOffsetX: Float? = null,
    /** Dịch chuyển cụm nút theo chiều dọc (dương = xuống). */
    val btnOffsetY: Float? = null,
    /** Độ nhạy cảm ứng 1..10 (nhìn-quanh + ngưỡng joystick); null = đã lưu. */
    val touchSensitivity: Int? = null,
    /** Deadzone gamepad (%); null = dùng giá trị đã lưu (Phase 8 mục gamepad). */
    val padDeadzone: Int? = null,
    /** Rung tay cầm; null = dùng giá trị đã lưu. */
    val padVibration: Boolean? = null,
    // ---- Phase 9: JVM args theo hồ sơ + driver đồ hoạ chi tiết ----
    // Cùng quy ước với loaderVersion Phase 7 cho jvmArgs: không rỗng thắng,
    // rỗng thì ZalithGameEngine tra hồ sơ đã lưu theo profileName. serverAddress
    // có từ trước: không null/không rỗng thắng, còn lại lấy của hồ sơ.
    /**
     * JVM args tuỳ chỉnh của lần chơi này; rỗng = dùng JVM args của hồ sơ
     * (Phase 9, `PlayerProfile.jvmArgs`), vẫn rỗng = không thêm args nào.
     */
    val jvmArgs: String = "",
    /**
     * Id driver Vulkan của Zalith (`RendererSettings.vulkanDriver`, vd
     * `"default turnip"` hoặc tên gói plugin driver); null = dùng giá trị đã
     * lưu trong AppSettings, thiếu nữa thì mặc định đóng gói.
     */
    val vulkanDriver: String? = null,
    /** Ưu tiên driver hệ thống cho Zink; null = dùng giá trị đã lưu. */
    val zinkPreferSystemDriver: Boolean? = null,
    /** Lớp SFPEW cho renderer plugin; null = dùng giá trị đã lưu. */
    val sfpewPluginLayer: Boolean? = null,
    /** SFPEW relaxed context; null = dùng giá trị đã lưu. */
    val sfpewRelaxedContext: Boolean? = null
)

sealed interface LaunchResult {
    /** Engine chưa được tích hợp trong bản này (giai đoạn 2). */
    data object EngineNotReady : LaunchResult

    /** Đã mở GameActivity; game chạy ở tiến trình :game từ đây. */
    data object Started : LaunchResult

    data class Failed(val reason: String) : LaunchResult
}

/**
 * Điểm nối duy nhất giữa giao diện Ellen và lõi chạy game.
 * Bản cài thật là ZalithGameEngine (lõi Zalith Launcher 2, GPL-3.0);
 * giao diện chỉ gọi qua interface này nên không phải sửa màn hình khi nối lõi.
 */
interface GameEngine {
    val name: String
    fun launch(request: LaunchRequest): LaunchResult
}
