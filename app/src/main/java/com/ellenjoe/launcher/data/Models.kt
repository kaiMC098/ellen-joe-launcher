package com.ellenjoe.launcher.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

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

/**
 * Một hồ sơ chơi độc lập kiểu Prism: phiên bản + loader + RAM + renderer + hình nền riêng.
 *
 * [loaderVersion] (Phase 7): phiên bản loader cụ thể người dùng ghim trong hồ sơ
 * (vd Fabric "0.16.14", Forge "47.2.0"); rỗng nghĩa là mỗi lần chơi lấy bản mới
 * nhất tương thích (hoặc bản đã cài sẵn) như trước Phase 7. Đặt cuối để không
 * phá các điểm dựng hồ sơ theo vị trí hiện có.
 *
 * Phase 9: [jvmArgs] là JVM args tuỳ chỉnh riêng của hồ sơ (vd `-D...`), rỗng
 * nghĩa là không thêm args nào ngoài mặc định của engine/ramAllocation;
 * [serverAddress] là địa chỉ server chơi nhanh (quick-play, vd
 * `play.example.net:25565`), rỗng nghĩa là vào menu chính như trước. Cả hai
 * đều đặt cuối cùng, lưu bền cùng JSON hồ sơ và có mặc định "" để JSON cũ
 * (trước Phase 9) đọc được nguyên vẹn.
 *
 * Phase 14: [isolated] bật cách ly thư mục game theo hồ sơ — game dùng thư
 * mục riêng `filesDir/instances/<tên đã chuẩn hoá>/` (versions/mods/saves/
 * ...) thay cho `filesDir` dùng chung. Mặc định `false` đặt cuối cùng để
 * không phá dữ liệu cũ: hồ sơ hiện có và JSON cũ thiếu trường đều đọc ra
 * `false` = dùng thư mục gốc như trước, không tự di chuyển dữ liệu nào.
 */
data class PlayerProfile(
    val name: String,
    val version: String,
    val loader: String = "fabric",
    val ramGB: Float = 2f,
    val renderer: String = "OpenGL ES",
    val wallpaperPreset: String = "ellen",
    val loaderVersion: String = "",
    val jvmArgs: String = "",
    val serverAddress: String = "",
    val isolated: Boolean = false
)

/** Tên SharedPreferences + khoá lưu hồ sơ (dùng chung bởi AppController và engine). */
object PlayerProfileStore {
    const val PREFS_NAME = "ellen_joe_profiles"
    const val KEY_PROFILES_JSON = "profiles_json"
    const val KEY_SELECTED_PROFILE = "selected_profile"
}

/**
 * Dạng JSON trên đĩa của một hồ sơ. Mọi trường đều có giá trị mặc định để JSON
 * cũ (từ trước Phase 7, chưa có `loaderVersion`; từ trước Phase 9, chưa có
 * `jvmArgs`/`serverAddress`; từ trước Phase 14, chưa có `isolated`) đọc được
 * nguyên vẹn — trường thiếu rơi về mặc định, tức `loaderVersion = ""` = "mới
 * nhất", JVM/server rỗng = không dùng, `isolated = false` = dùng thư mục gốc.
 */
@Serializable
private data class PlayerProfileJson(
    val name: String = "",
    val version: String = "1.21.4",
    val loader: String = "fabric",
    val ramGB: Float = 2f,
    val renderer: String = "OpenGL ES",
    val wallpaperPreset: String = "ellen",
    val loaderVersion: String = "",
    val jvmArgs: String = "",
    val serverAddress: String = "",
    val isolated: Boolean = false
)

private val playerProfilesJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Mã hoá danh sách hồ sơ thành một chuỗi JSON để lưu bền (hàm thuần JVM,
 * không chạm Android API — test được trực tiếp). Luôn ghi cả `loaderVersion`,
 * `jvmArgs`, `serverAddress`, `isolated` (kể cả khi rỗng/false) để JSON trên
 * đĩa tự mô tả rõ ràng.
 */
fun encodePlayerProfiles(profiles: List<PlayerProfile>): String =
    playerProfilesJson.encodeToString(
        profiles.map {
            PlayerProfileJson(
                name = it.name,
                version = it.version,
                loader = it.loader,
                ramGB = it.ramGB,
                renderer = it.renderer,
                wallpaperPreset = it.wallpaperPreset,
                loaderVersion = it.loaderVersion.trim(),
                jvmArgs = it.jvmArgs.trim(),
                serverAddress = it.serverAddress.trim(),
                isolated = it.isolated
            )
        }
    )

/**
 * Giải mã chuỗi JSON hồ sơ đã lưu. Tương thích ngược: JSON cũ thiếu
 * `loaderVersion`, `jvmArgs`, `serverAddress` hoặc `isolated` (hoặc thiếu bất
 * kỳ trường nào) dùng mặc định tương ứng (rỗng = mới nhất / không dùng,
 * `isolated = false` = dùng thư mục gốc như trước).
 * Chuỗi hỏng/blank/trống -> danh sách rỗng để người gọi dựng hồ sơ mặc định.
 */
fun decodePlayerProfiles(raw: String?): List<PlayerProfile> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        playerProfilesJson.decodeFromString<List<PlayerProfileJson>>(raw).map {
            PlayerProfile(
                name = it.name,
                version = it.version,
                loader = it.loader,
                ramGB = it.ramGB,
                renderer = it.renderer,
                wallpaperPreset = it.wallpaperPreset,
                loaderVersion = it.loaderVersion.trim(),
                jvmArgs = it.jvmArgs.trim(),
                serverAddress = it.serverAddress.trim(),
                isolated = it.isolated
            )
        }
    }.getOrDefault(emptyList())
}

/**
 * Phase 12: định dạng zip xuất/nhập một hồ sơ (v1). File `profile.json`
 * trong zip chứa đúng một JSON `{"format":"ellen-profile","version":1,
 * "profile":{...PlayerProfile...}}`; thư mục `version/` (nếu hồ sơ có
 * thư mục phiên bản trên máy lúc xuất) nằm ngoài JSON này và do
 * `AppFileManager` đóng gói (xem `exportProfileZip`). Mods/resourcepacks/
 * shaders dùng chung ở thư mục gốc của app nên không nằm trong zip v1.
 */
const val PROFILE_EXPORT_FORMAT: String = "ellen-profile"
const val PROFILE_EXPORT_VERSION: Int = 1

@Serializable
private data class PlayerProfileExportJson(
    val format: String = PROFILE_EXPORT_FORMAT,
    val version: Int = PROFILE_EXPORT_VERSION,
    val profile: PlayerProfileJson = PlayerProfileJson()
)

/**
 * Mã hoá một hồ sơ đơn cho file `profile.json` của zip v1 (hàm thuần JVM,
 * test được trực tiếp). Cùng cách ghi từng trường như
 * [encodePlayerProfiles] (`loaderVersion`/`jvmArgs`/`serverAddress` được
 * trim và luôn ghi cả khi rỗng; `isolated` luôn ghi cả khi false).
 */
fun encodeProfileExportJson(profile: PlayerProfile): String =
    playerProfilesJson.encodeToString(
        PlayerProfileExportJson(
            format = PROFILE_EXPORT_FORMAT,
            version = PROFILE_EXPORT_VERSION,
            profile = PlayerProfileJson(
                name = profile.name,
                version = profile.version,
                loader = profile.loader,
                ramGB = profile.ramGB,
                renderer = profile.renderer,
                wallpaperPreset = profile.wallpaperPreset,
                loaderVersion = profile.loaderVersion.trim(),
                jvmArgs = profile.jvmArgs.trim(),
                serverAddress = profile.serverAddress.trim(),
                isolated = profile.isolated
            )
        )
    )

/**
 * Giải mã `profile.json` của zip v1. Chỉ chấp nhận đúng
 * `format == "ellen-profile"` và `version == 1`; tên hồ sơ hoặc phiên
 * bản trống (sau trim) thì coi như hỏng -> null để bên nhập từ chối
 * cả gói thay vì tạo hồ sơ rác/trỏ tới thư mục phiên bản nguy hiểm.
 * Trường thiếu trong `profile` dùng mặc định của [PlayerProfileJson]
 * như JSON hồ sơ đã lưu thông thường.
 */
fun decodeProfileExportJson(raw: String?): PlayerProfile? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val parsed = playerProfilesJson.decodeFromString<PlayerProfileExportJson>(raw)
        if (parsed.format != PROFILE_EXPORT_FORMAT || parsed.version != PROFILE_EXPORT_VERSION) {
            return null
        }
        val p = parsed.profile
        if (p.name.isBlank() || p.version.isBlank()) return null
        PlayerProfile(
            name = p.name,
            version = p.version,
            loader = p.loader,
            ramGB = p.ramGB,
            renderer = p.renderer,
            wallpaperPreset = p.wallpaperPreset,
            loaderVersion = p.loaderVersion.trim(),
            jvmArgs = p.jvmArgs.trim(),
            serverAddress = p.serverAddress.trim(),
            isolated = p.isolated
        )
    }.getOrNull()
}

fun formatRamGB(v: Float): String =
    if (v % 1f == 0f) "${v.toInt()} GB" else String.format("%.1f GB", v)

fun formatCount(n: Long): String = when {
    n >= 1_000_000 -> String.format("%.1ftr", n / 1_000_000.0).replace(".0", "")
    n >= 1_000 -> String.format("%.1fk", n / 1000.0).replace(".0", "")
    else -> n.toString()
}
