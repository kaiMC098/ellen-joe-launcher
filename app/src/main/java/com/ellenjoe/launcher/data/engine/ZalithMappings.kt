package com.ellenjoe.launcher.data.engine

import java.util.UUID

/*
 * Ánh xạ thuần Ellen -> Zalith (không chạm Android API) để test JVM được.
 * Xem docs/ZALITH_INTEGRATION.md mục 4.3–4.5.
 */

/** Kế hoạch khởi chạy đã map xong từ [LaunchRequest]. */
data class LaunchPlan(
    val version: String,
    val loader: String,
    val internalJavaRuntime: String,
    val rendererUuid: String,
    val ramMb: Int,
    val accountName: String,
    val accountUuid: String,
    val serverAddress: String?
)

object ZalithMappings {

    // UUID renderer của Zalith (game/renderer/renderers/*.kt), xem docs mục 4.5.
    const val RENDERER_GL4ES = "8b52d82d-8f6d-4d3a-a767-dc93f8b72fc7"
    const val RENDERER_NG_GL4ES = "e7b90ed6-e518-4d4e-93dc-5c7133cd5b31"
    const val RENDERER_KOPPER_ZINK = "0fa435e2-46df-45c9-906c-b29606aaef00"
    const val RENDERER_MOBILE_GLUES = "acaf8100-bbaf-4d68-b30d-38bf42fcd640"
    const val RENDERER_VIRGL = "a3ccc1fe-de3f-4a81-8c45-2485181b63b3"
    const val RENDERER_FREEDRENO = "1ad7249f-5784-4f00-bc72-174b3578ee46"

    /**
     * Chuỗi UI kiểu "Java 21" -> tên runtime nội bộ của Zalith.
     * Không có khái niệm "Java 16" trên Android: 1.17 cần 16 vẫn chạy
     * bằng Internal-17 (docs mục 4.3/4.5). Nhãn lạ thì suy theo bản game.
     */
    fun internalJavaRuntime(uiLabel: String, version: String): String {
        val major = Regex("""(\d+)""").find(uiLabel)?.groupValues?.get(1)?.toIntOrNull()
        return when (major) {
            8 -> "Internal-8"
            11, 16, 17 -> "Internal-17"
            21, 25 -> "Internal-21"
            else -> when {
                version.startsWith("1.20.5") || version.startsWith("1.20.6") ||
                    version.startsWith("1.21") || version.startsWith("1.22") -> "Internal-21"
                version.startsWith("1.17") || version.startsWith("1.18") ||
                    version.startsWith("1.19") || version.startsWith("1.20") -> "Internal-17"
                else -> "Internal-8"
            }
        }
    }

    /** Nhãn renderer của Ellen -> UUID renderer Zalith (docs mục 4.5). */
    fun rendererUuid(uiLabel: String): String = when (uiLabel.trim()) {
        "OpenGL ES" -> RENDERER_GL4ES
        "Vulkan (Zink)" -> RENDERER_KOPPER_ZINK
        "VirGL" -> RENDERER_VIRGL
        "ANGLE" -> RENDERER_MOBILE_GLUES
        "Vulkan Native" -> RENDERER_FREEDRENO
        // Zalith không có backend CPU riêng trong nhóm renderer này; map
        // xuống VirGL (OSMesa phần mềm) như phương án chẩn đoán ở docs 4.5.
        "Phần mềm (CPU)" -> RENDERER_VIRGL
        else -> RENDERER_GL4ES
    }

    /**ramGB (số thực như 3.5) -> MB cho VersionConfig.ramAllocation, tối thiểu 256 theo engine. */
    fun ramAllocationMb(ramGB: Float): Int =
        (ramGB * 1024f).toInt().coerceAtLeast(256)

    /**
     * Tên tài khoản Minecraft hợp lệ (tối đa 16 ký tự [A-Za-z0-9_]);
     * rỗng/không hợp lệ thì dùng EllenPlayer.
     */
    fun sanitizeAccountName(raw: String): String {
        val cleaned = raw.trim()
            // Chỉ [A-Za-z0-9_]: isLetterOrDigit() của Kotlin nhận cả chữ có dấu,
            // tên đó không hợp lệ với Mojang/offline auth.
            .filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '_' }
            .take(16)
        return cleaned.ifBlank { "EllenPlayer" }
    }

    /** UUID offline chuẩn Mojang: nameUUIDFromBytes("OfflinePlayer:<tên>"). */
    fun offlineUuid(accountName: String): String =
        UUID.nameUUIDFromBytes("OfflinePlayer:$accountName".toByteArray(Charsets.UTF_8)).toString()

    fun buildPlan(request: LaunchRequest): LaunchPlan {
        val accountName = sanitizeAccountName(request.offlineName)
        return LaunchPlan(
            version = request.version.trim().ifBlank { "1.21.4" },
            loader = request.loader.trim().lowercase().ifBlank { "vanilla" },
            internalJavaRuntime = internalJavaRuntime(request.javaRuntime, request.version),
            rendererUuid = rendererUuid(request.renderer),
            ramMb = ramAllocationMb(request.ramGB),
            accountName = accountName,
            accountUuid = request.offlineUuid.trim().ifBlank { offlineUuid(accountName) },
            serverAddress = request.serverAddress?.trim()?.takeIf { it.isNotEmpty() }
        )
    }
}
