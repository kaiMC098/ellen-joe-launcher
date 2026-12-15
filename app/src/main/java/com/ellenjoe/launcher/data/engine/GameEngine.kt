package com.ellenjoe.launcher.data.engine

/** Yêu cầu khởi chạy một hồ sơ chơi. Token tài khoản tuyệt đối không nằm ở đây. */
data class LaunchRequest(
    val profileName: String,
    val version: String,
    val loader: String,
    val javaRuntime: String,
    val ramGB: Float,
    val renderer: String,
    val serverAddress: String? = null
)

sealed interface LaunchResult {
    /** Engine chưa được tích hợp trong bản này (giai đoạn 2). */
    data object EngineNotReady : LaunchResult

    data class Failed(val reason: String) : LaunchResult
}

/**
 * Điểm nối duy nhất giữa giao diện Ellen và lõi chạy game.
 * Giai đoạn 2 sẽ có bản cài thật dựa trên Amethyst/Pojav (xem docs/ENGINE_RESEARCH.md);
 * giao diện hiện tại chỉ gọi qua interface này nên không phải sửa màn hình khi nối lõi.
 */
interface GameEngine {
    val name: String
    fun launch(request: LaunchRequest): LaunchResult
}

/** Bản dự phòng trung thực: chưa có lõi game nên trả EngineNotReady thay vì giả vờ đã vào game. */
class AmethystGameEngine : GameEngine {
    override val name: String = "Amethyst (giai đoạn 2)"

    override fun launch(request: LaunchRequest): LaunchResult = LaunchResult.EngineNotReady
}
