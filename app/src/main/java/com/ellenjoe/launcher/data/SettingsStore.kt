package com.ellenjoe.launcher.data

import android.content.Context
import org.json.JSONObject

/** Toàn bộ tuỳ chọn của người dùng, lưu xuống SharedPreferences bằng JSON. */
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
    var accent: String = "Hồng Ellen",

    var ctlSize: Int = 58,
    var ctlOpacity: Int = 100,
    var touchSensitivity: Int = 5,
    var joySide: String = "left",
    var showJoystick: Boolean = true,
    var showCtlButtons: Boolean = true,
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

    var lockLandscape: Boolean = true,
    var keepScreenOn: Boolean = true,
    var batterySaver: Boolean = false,
    var wifiOnly: Boolean = true,
    var autoUpdate: Boolean = true,
    var autoBackup: Boolean = true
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

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("ellen_joe_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val raw = prefs.getString(KEY, null) ?: return AppSettings()
        return try {
            val o = JSONObject(raw)
            val d = AppSettings()
            val km = o.optJSONObject("keyMap")
            AppSettings(
                selectedVersion = o.optString("selectedVersion", d.selectedVersion),
                javaRuntime = o.optString("javaRuntime", d.javaRuntime),
                ramGB = o.optDouble("ramGB", d.ramGB.toDouble()).toFloat(),
                renderer = o.optString("renderer", d.renderer),
                resolutionScale = o.optInt("resolutionScale", d.resolutionScale),
                renderDistance = o.optInt("renderDistance", d.renderDistance),
                fpsLimit = o.optString("fpsLimit", d.fpsLimit),
                fastGraphics = o.optBoolean("fastGraphics", d.fastGraphics),
                wallpaperPreset = o.optString("wallpaperPreset", d.wallpaperPreset),
                wallpaperDim = o.optInt("wallpaperDim", d.wallpaperDim),
                hasCustomWallpaper = o.optBoolean("hasCustomWallpaper", d.hasCustomWallpaper),
                customWallpaperStamp = o.optLong("customWallpaperStamp", d.customWallpaperStamp),
                accent = o.optString("accent", d.accent),
                ctlSize = o.optInt("ctlSize", d.ctlSize),
                ctlOpacity = o.optInt("ctlOpacity", d.ctlOpacity),
                touchSensitivity = o.optInt("touchSensitivity", d.touchSensitivity),
                joySide = o.optString("joySide", d.joySide),
                showJoystick = o.optBoolean("showJoystick", d.showJoystick),
                showCtlButtons = o.optBoolean("showCtlButtons", d.showCtlButtons),
                touchVibration = o.optBoolean("touchVibration", d.touchVibration),
                kbMouse = o.optBoolean("kbMouse", d.kbMouse),
                blockSystemKeys = o.optBoolean("blockSystemKeys", d.blockSystemKeys),
                keyMap = if (km != null) {
                    val m = AppSettings.defaultKeyMap()
                    for (k in m.keys.toList()) m[k] = km.optString(k, m[k] ?: "")
                    m
                } else d.keyMap,
                padScheme = o.optString("padScheme", d.padScheme),
                padDeadzone = o.optInt("padDeadzone", d.padDeadzone),
                padVibration = o.optBoolean("padVibration", d.padVibration),
                padAutoReconnect = o.optBoolean("padAutoReconnect", d.padAutoReconnect),
                offlineName = o.optString("offlineName", d.offlineName),
                accountMode = o.optString("accountMode", d.accountMode),
                microsoftClientId = o.optString("microsoftClientId", d.microsoftClientId),
                lockLandscape = o.optBoolean("lockLandscape", d.lockLandscape),
                keepScreenOn = o.optBoolean("keepScreenOn", d.keepScreenOn),
                batterySaver = o.optBoolean("batterySaver", d.batterySaver),
                wifiOnly = o.optBoolean("wifiOnly", d.wifiOnly),
                autoUpdate = o.optBoolean("autoUpdate", d.autoUpdate),
                autoBackup = o.optBoolean("autoBackup", d.autoBackup)
            )
        } catch (_: Exception) {
            AppSettings()
        }
    }

    fun save(s: AppSettings) {
        try {
            val km = JSONObject()
            for ((k, v) in s.keyMap) km.put(k, v)
            val o = JSONObject()
                .put("selectedVersion", s.selectedVersion)
                .put("javaRuntime", s.javaRuntime)
                .put("ramGB", s.ramGB.toDouble())
                .put("renderer", s.renderer)
                .put("resolutionScale", s.resolutionScale)
                .put("renderDistance", s.renderDistance)
                .put("fpsLimit", s.fpsLimit)
                .put("fastGraphics", s.fastGraphics)
                .put("wallpaperPreset", s.wallpaperPreset)
                .put("wallpaperDim", s.wallpaperDim)
                .put("hasCustomWallpaper", s.hasCustomWallpaper)
                .put("customWallpaperStamp", s.customWallpaperStamp)
                .put("accent", s.accent)
                .put("ctlSize", s.ctlSize)
                .put("ctlOpacity", s.ctlOpacity)
                .put("touchSensitivity", s.touchSensitivity)
                .put("joySide", s.joySide)
                .put("showJoystick", s.showJoystick)
                .put("showCtlButtons", s.showCtlButtons)
                .put("touchVibration", s.touchVibration)
                .put("kbMouse", s.kbMouse)
                .put("blockSystemKeys", s.blockSystemKeys)
                .put("keyMap", km)
                .put("padScheme", s.padScheme)
                .put("padDeadzone", s.padDeadzone)
                .put("padVibration", s.padVibration)
                .put("padAutoReconnect", s.padAutoReconnect)
                .put("offlineName", s.offlineName)
                .put("accountMode", s.accountMode)
                .put("microsoftClientId", s.microsoftClientId)
                .put("lockLandscape", s.lockLandscape)
                .put("keepScreenOn", s.keepScreenOn)
                .put("batterySaver", s.batterySaver)
                .put("wifiOnly", s.wifiOnly)
                .put("autoUpdate", s.autoUpdate)
                .put("autoBackup", s.autoBackup)
            prefs.edit().putString(KEY, o.toString()).apply()
        } catch (_: Exception) {
            // Lưu lỗi không được làm gián đoạn UI.
        }
    }

    companion object { private const val KEY = "settings_json_v1" }
}
