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
     * cho đúng phiên bản game). Hồ sơ Ellen hiện chưa lưu trường này.
     */
    val loaderVersion: String = ""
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
