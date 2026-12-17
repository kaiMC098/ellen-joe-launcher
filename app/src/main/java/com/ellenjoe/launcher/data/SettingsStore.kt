package com.ellenjoe.launcher.data

import android.content.Context
import com.ellenjoe.launcher.data.engine.ZalithMappings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Toàn bộ tuỳ chọn của người dùng, lưu xuống SharedPreferences bằng JSON.
 *
 * Phase 8: [joyOffsetX]/[joyOffsetY]/[btnOffsetX]/[btnOffsetY] là độ dịch
 * chuyển cụm joystick/cụm nút so với vị trí neo mặc định, dạng Float đã
 * chuẩn hoá -1..1 (pixel dịch = offset × nửa kích thước khung ngang/dọc).
 * JSON cũ chưa có bốn trường này đọc ra 0 (vị trí neo mặc định).
 *
 * Phase 9: [vulkanDriver] là id driver Vulkan của Zalith (`RendererSettings.
 * vulkanDriver`, mặc định `"default turnip"` của driver Turnip đóng gói;
 * id của plugin driver FCL là tên gói), [zinkPreferSystemDriver] là env
 * `POJAV_ZINK_PREFER_SYSTEM_DRIVER` cho Zink, [sfpewPluginLayer]/
 * [sfpewRelaxedContext] là hai setting SFPEW toàn cục của Zalith. JSON cũ
 * thiếu các trường này rơi về đúng mặc định của shim Zalith.
 *
 * Phase 10: [microsoftProfileId] (đã chuẩn hoá không dấu gạch) là hồ sơ
 * Microsoft người dùng chọn trong danh sách tài khoản; [localUniqueUUID] là
 * `uniqueUUID` của tài khoản Local đang dùng. Cả hai mặc định rỗng: JSON cũ
 * trước Phase 10 (kể cả bản chỉ có một hồ sơ Microsoft Phase 6) đọc ra rỗng
 * và engine giữ hành vi cũ (Microsoft mới nhất còn hạn / offline theo tên).
 *
 * Phase 13: [curseForgeApiKey] là API key CurseForge người dùng tự nhập ở
 * màn Nội dung (chỉ lưu trên máy này, không ghi log). Mặc định rỗng: JSON
 * cũ thiếu trường này đọc ra rỗng và nguồn CurseForge báo chưa có key như
 * đường Modrinth báo lỗi mạng (hiển thị danh sách mẫu).
 */
@Serializable
data class AppSettings(
    var selectedVersion: String = "1.21.4",
    var javaRuntime: String = "Java 21",
    var ramGB: Float = 2f,
    var renderer: String = "OpenGL ES",
    var resolutionScale: Int = 100,
    var renderDistance: Int = 8,
    var fpsLimit: String = "60 FPS",
    var fastGraphics: Boolean = false,

    var wallpaperPreset: String = "ellen",
    var wallpaperDim: Int = 18,
    var hasCustomWallpaper: Boolean = false,
    var customWallpaperStamp: Long = 0L,
    var accent: String = "Amber Nocturne",

    var ctlSize: Int = 58,
    var ctlOpacity: Int = 100,
    var touchSensitivity: Int = 5,
    var joySide: String = "left",
    var showJoystick: Boolean = true,
    var showCtlButtons: Boolean = true,
    var joyOffsetX: Float = 0f,
    var joyOffsetY: Float = 0f,
    var btnOffsetX: Float = 0f,
    var btnOffsetY: Float = 0f,
    var touchVibration: Boolean = false,

    var kbMouse: Boolean = true,
    var blockSystemKeys: Boolean = true,
    var keyMap: MutableMap<String, String> = defaultKeyMap(),

    var padScheme: String = "Xbox",
    var padDeadzone: Int = 12,
    var padVibration: Boolean = true,
    var padAutoReconnect: Boolean = true,

    var offlineName: String = "EllenPlayer",
    var accountMode: String = "Offline",
    var microsoftClientId: String = "",
    // Phase 10: hồ sơ Microsoft người dùng chọn dùng (profileId đã chuẩn hoá
    // trong ZalithMappings.normalizeProfileId; rỗng = chưa chọn/cũ trước
    // Phase 10 thì engine lấy Microsoft mới nhất còn hạn như Phase 6) và
    // uniqueUUID của tài khoản Local đang dùng (rỗng = offline mặc định theo
    // offlineName). Token KHÔNG nằm ở hai trường này — token chỉ ở Room.
    var microsoftProfileId: String = "",
    var localUniqueUUID: String = "",

    var lockLandscape: Boolean = true,
    var keepScreenOn: Boolean = true,
    var batterySaver: Boolean = false,
    var wifiOnly: Boolean = true,
    var autoUpdate: Boolean = true,
    var autoBackup: Boolean = true,

    // Phase 9: driver đồ hoạ chi tiết (Vulkan/Zink/SFPEW), khớp mặc định shim
    // com.movtery.zalithlauncher.setting.RendererSettings.
    var vulkanDriver: String = ZalithMappings.VULKAN_DRIVER_DEFAULT_TURNIP,
    var zinkPreferSystemDriver: Boolean = false,
    var sfpewPluginLayer: Boolean = false,
    var sfpewRelaxedContext: Boolean = false,

    // Phase 13: API key CurseForge do người dùng nhập (chỉ lưu trên máy,
    // không ghi vào log). Rỗng = chưa nhập -> tìm trên CurseForge báo rõ
    // và rơi về danh sách mẫu như đường Modrinth khi lỗi mạng.
    var curseForgeApiKey: String = ""
) {
    companion object {
        fun defaultKeyMap(): MutableMap<String, String> = linkedMapOf(
            "Tiến" to "W",
            "Lùi" to "S",
            "Sang trái" to "A",
            "Sang phải" to "D",
            "Nhảy" to "Space",
            "Chạy nhanh" to "Shift trái",
            "Ngồi xổm" to "Control trái",
            "Túi đồ (Inventory)" to "E",
            "Chat / Gõ lệnh" to "T",
            "Đổi góc nhìn" to "F5",
            "Danh sách người chơi" to "Tab",
            "Tạm dừng" to "Esc"
        )
    }
}

private val appSettingsJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Mã hoá cài đặt thành JSON để lưu bền (hàm thuần JVM, không chạm Android
 * API — test round-trip trực tiếp được, cùng mẫu `encodePlayerProfiles` ở
 * `Models.kt`). Tên khoá/trường giữ nguyên định dạng org.json cũ; bốn
 * offset Phase 8 luôn được kẹp về -1..1 trước khi ghi.
 */
fun encodeAppSettings(s: AppSettings): String =
    appSettingsJson.encodeToString(
        s.copy(
            joyOffsetX = ZalithMappings.normalizeCtlOffset(s.joyOffsetX),
            joyOffsetY = ZalithMappings.normalizeCtlOffset(s.joyOffsetY),
            btnOffsetX = ZalithMappings.normalizeCtlOffset(s.btnOffsetX),
            btnOffsetY = ZalithMappings.normalizeCtlOffset(s.btnOffsetY),
            vulkanDriver = ZalithMappings.normalizeVulkanDriver(s.vulkanDriver),
            microsoftProfileId = ZalithMappings.normalizeProfileId(s.microsoftProfileId),
            localUniqueUUID = s.localUniqueUUID.trim(),
            curseForgeApiKey = s.curseForgeApiKey.trim()
        )
    )

/**
 * Giải mã JSON cài đặt đã lưu. Tương thích ngược: JSON cũ thiếu trường nào
 * (vd bốn offset trước Phase 8, `microsoftClientId` trước Phase 6) thì rơi
 * về mặc định của trường đó; `keyMap` thiếu phím nào thì giữ phím mặc định
 * như đường org.json cũ. Offset ngoài -1..1 (hoặc NaN) được kẹp/sửa về hợp
 * lệ. Chuỗi hỏng/blank -> [AppSettings] mặc định.
 */
fun decodeAppSettings(raw: String?): AppSettings {
    if (raw.isNullOrBlank()) return AppSettings()
    return runCatching {
        val decoded = appSettingsJson.decodeFromString<AppSettings>(raw)
        val mergedKeyMap = AppSettings.defaultKeyMap()
        for ((k, v) in decoded.keyMap) {
            if (k in mergedKeyMap) mergedKeyMap[k] = v
        }
        decoded.copy(
            keyMap = mergedKeyMap,
            joyOffsetX = ZalithMappings.normalizeCtlOffset(decoded.joyOffsetX),
            joyOffsetY = ZalithMappings.normalizeCtlOffset(decoded.joyOffsetY),
            btnOffsetX = ZalithMappings.normalizeCtlOffset(decoded.btnOffsetX),
            btnOffsetY = ZalithMappings.normalizeCtlOffset(decoded.btnOffsetY),
            vulkanDriver = ZalithMappings.normalizeVulkanDriver(decoded.vulkanDriver),
            // Phase 10: JSON cũ thiếu hai trường này rơi về "" (chưa chọn);
            // profileId được chuẩn hoá để so khớp không phụ thuộc dấu gạch/hoa thường.
            microsoftProfileId = ZalithMappings.normalizeProfileId(decoded.microsoftProfileId),
            localUniqueUUID = decoded.localUniqueUUID.trim(),
            // Phase 13: JSON cũ thiếu trường này rơi về "" (chưa có key).
            curseForgeApiKey = decoded.curseForgeApiKey.trim()
        )
    }.getOrDefault(AppSettings())
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("ellen_joe_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val raw = prefs.getString(KEY, null) ?: return AppSettings()
        return decodeAppSettings(raw)
    }

    fun save(s: AppSettings) {
        try {
            prefs.edit().putString(KEY, encodeAppSettings(s)).apply()
        } catch (_: Exception) {
            // Lưu lỗi không được làm gián đoạn UI.
        }
    }

    companion object { private const val KEY = "settings_json_v1" }
}
