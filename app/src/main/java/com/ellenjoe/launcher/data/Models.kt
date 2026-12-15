package com.ellenjoe.launcher.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ContentTab(
    val apiType: String,
    val label: String,
    val description: String,
    val targetFolder: String
) {
    MOD("mod", "Mod", "Mod: thay đổi cách chơi — cần đúng loader Fabric/Forge/Quilt và đúng phiên bản game.", "mods"),
    MODPACK("modpack", "Modpack", "Modpack: gói nhiều mod cài sẵn — một file .mrpack/.zip là đủ cả bộ.", "modpacks"),
    WORLD(
        "datapack", "Thế giới / Map",
        "Thế giới/Map trên Modrinth hiện là datapack tạo thế giới & phiêu lưu. Tải file .zip về thư mục saves để dùng khi engine giai đoạn 2 chạy.",
        "saves"
    ),
    RESPACK("resourcepack", "Resource Pack", "Resource Pack: đổi hình ảnh, block và âm thanh mặc định.", "resourcepacks"),
    SHADER("shader", "Shader", "Shader: đồ hoạ bóng đổ đẹp — cần Iris/OptiFine và máy đủ khoẻ.", "shaderpacks")
}

data class ContentItem(
    val slug: String,
    val title: String,
    val description: String,
    val apiType: String,
    val downloads: Long = 0,
    val iconUrl: String? = null,
    var source: String = "Modrinth"
)

class DownloadTask(
    val name: String,
    val description: String,
    val targetPath: String
) {
    var progress by mutableFloatStateOf(0f)
    var status by mutableStateOf("Đang tải")
    var paused by mutableStateOf(false)
    val done: Boolean get() = progress >= 1f && status != "Đang tải"
}

class ServerItem(
    val name: String,
    val ip: String,
    val port: Int,
    val version: String
) {
    var pingText by mutableStateOf("Chưa đo")
}

data class AppFolder(
    val key: String,
    val label: String,
    val icon: String,
    val file: java.io.File,
    val sizeBytes: Long,
    val fileCount: Int
)

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB")
    var v = bytes.toDouble() / 1024.0
    var i = 0
    while (v >= 1024 && i < units.lastIndex) { v /= 1024.0; i++ }
    return String.format("%.1f %s", v, units[i]).replace(".0", "")
}

/**
 * Java đúng chuẩn cho từng dòng phiên bản (theo javaVersion trong version JSON của Mojang):
 * <=1.16.5 dùng Java 8; 1.17 đến 1.20.4 dùng Java 17 (Android không có JRE 16 phổ biến,
 * Pojav/Amethyst cũng chạy 1.17 bằng Java 17); từ 1.20.5 dùng Java 21.
 */
fun suggestedJavaRuntime(version: String): String = when {
    version.startsWith("1.21.5") || version.startsWith("1.21.4") || version.startsWith("1.21.3") ||
        version.startsWith("1.21.2") || version.startsWith("1.21.1") || version.startsWith("1.21") ||
        version.startsWith("1.20.5") || version.startsWith("1.20.6") -> "Java 21"
    version.startsWith("1.17") || version.startsWith("1.18") || version.startsWith("1.19") ||
        version.startsWith("1.20") -> "Java 17"
    else -> "Java 8"
}

/** Một hồ sơ chơi độc lập kiểu Prism: phiên bản + loader + RAM + renderer + hình nền riêng. */
data class PlayerProfile(
    val name: String,
    val version: String,
    val loader: String = "fabric",
    val ramGB: Float = 2f,
    val renderer: String = "OpenGL ES",
    val wallpaperPreset: String = "ellen"
)

fun formatRamGB(v: Float): String =
    if (v % 1f == 0f) "${v.toInt()} GB" else String.format("%.1f GB", v)

fun formatCount(n: Long): String = when {
    n >= 1_000_000 -> String.format("%.1ftr", n / 1_000_000.0).replace(".0", "")
    n >= 1_000 -> String.format("%.1fk", n / 1000.0).replace(".0", "")
    else -> n.toString()
}
