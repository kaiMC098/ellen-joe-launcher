package com.israadev.nuxlauncher.core.themes

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.extension.HudProfile
import com.israadev.nuxlauncher.core.models.LauncherSettings

/**
 * Arti isi payload paket preset: menyalin nilai dari [LauncherSettings] (dan profil HUD),
 * memeriksa payload saat diimpor, lalu menerapkannya kembali dengan penjepitan batas.
 *
 * Semua fungsi di sini murni: tidak menyentuh Android, berkas, atau penyimpanan. Layar hanya
 * memanggil [capture], [isValidPayload], [applyToSettings], dan [hudFrom].
 */
object PresetSettings {

    private val GLASS_LEVELS = setOf("off", "light", "full")
    private val GRAPHICS_APIS = setOf("DEFAULT", "OPENGL", "VULKAN")
    private val RENDERER_ID = Regex("^[A-Za-z0-9._-]{1,32}$")
    private val DRIVER_ID = Regex("^[A-Za-z0-9._-]{1,40}$")
    private val JAVA_RUNTIME = Regex("^jre-\\d{1,3}$")
    private val BG_PRESET = Regex("^[a-z0-9_-]{1,32}$")

    /** Panjang maksimum argumen JVM kustom yang disimpan di preset. */
    const val MAX_JVM_ARGS = 2000

    /** Batas RAM yang masuk akal untuk paket preset; nilai lain dijepit. */
    const val MAX_RAM_MB = 16384

    /**
     * Menyalin satu komponen dari pengaturan saat ini. Null bila komponennya tidak punya data
     * (HUD tanpa profil HUD yang bisa disimpan).
     */
    fun capture(
        settings: LauncherSettings,
        component: PresetComponent,
        hudProfile: HudProfile? = null
    ): JsonObject? = when (component) {
        PresetComponent.HUD -> hudProfile?.let {
            runCatching { JsonParser.parseString(it.toJson()).asJsonObject }.getOrNull()
        }
        PresetComponent.GLASS -> JsonObject().apply {
            addProperty("glassLevel", settings.glassLevel)
        }
        PresetComponent.RENDERER -> JsonObject().apply {
            addProperty("selectedRenderer", settings.selectedRenderer)
            addProperty("vulkanDriver", settings.vulkanDriver)
            addProperty("graphicsApi", settings.graphicsApi)
            addProperty("zinkPreferSystemDriver", settings.zinkPreferSystemDriver)
            addProperty("vsyncInZink", settings.vsyncInZink)
        }
        PresetComponent.JAVA -> JsonObject().apply {
            addProperty("ramMb", settings.ramMb)
            addProperty("initialHeapMb", settings.initialHeapMb)
            addProperty("customJvmArgs", settings.customJvmArgs)
            addProperty("defaultJavaRuntime", settings.defaultJavaRuntime)
        }
        PresetComponent.WALLPAPER -> JsonObject().apply {
            // Hanya pengaturan latar. Berkas foto/GIF/video pengguna tidak ikut ke paket:
            // ukurannya bisa puluhan MB dan tetap tersimpan di penyimpanan aplikasi.
            addProperty("bgPreset", settings.bgPreset)
            addProperty("bgDim", settings.bgDim)
            addProperty("homeBgAnimate", settings.homeBgAnimate)
            addProperty("homeBgPauseOnPowerSave", settings.homeBgPauseOnPowerSave)
            addProperty("homeBgSound", settings.homeBgSound)
            addProperty("homeBgVolume", settings.homeBgVolume)
            addProperty("homeAmbientEnabled", settings.homeAmbientEnabled)
            addProperty("homeAmbientIntensity", settings.homeAmbientIntensity)
        }
    }

    /** Menyalin beberapa komponen sekaligus; komponen tanpa data dilewati. */
    fun capture(
        settings: LauncherSettings,
        components: Collection<PresetComponent>,
        hudProfile: HudProfile? = null
    ): Map<PresetComponent, JsonObject> {
        val out = LinkedHashMap<PresetComponent, JsonObject>()
        for (component in PresetComponent.entries) {
            if (component !in components) continue
            capture(settings, component, hudProfile)?.let { out[component] = it }
        }
        return out
    }

    /**
     * Memeriksa arti payload. Kolom yang tidak dikenal diabaikan; kolom yang dikenal tetapi
     * salah jenis atau di luar batas ditolak. Kolom yang tidak ada berarti "biarkan nilai
     * sekarang", jadi paket parsial tetap sah.
     */
    fun isValidPayload(component: PresetComponent, payload: JsonObject): Boolean = when (component) {
        PresetComponent.HUD -> HudProfile.fromJson(payload.toString()) != null
        PresetComponent.GLASS -> payload.checkString("glassLevel") { it.lowercase() in GLASS_LEVELS }
        PresetComponent.RENDERER ->
            payload.checkString("selectedRenderer") { RENDERER_ID.matches(it) } &&
                payload.checkString("vulkanDriver") { DRIVER_ID.matches(it) } &&
                payload.checkString("graphicsApi") { it.uppercase() in GRAPHICS_APIS } &&
                payload.checkBoolean("zinkPreferSystemDriver") &&
                payload.checkBoolean("vsyncInZink")
        PresetComponent.JAVA ->
            payload.checkInt("ramMb", 512..MAX_RAM_MB) &&
                payload.checkInt("initialHeapMb", 128..MAX_RAM_MB) &&
                payload.checkString("customJvmArgs") { it.length <= MAX_JVM_ARGS } &&
                payload.checkString("defaultJavaRuntime") { it == "auto" || JAVA_RUNTIME.matches(it) }
        PresetComponent.WALLPAPER ->
            payload.checkString("bgPreset") { BG_PRESET.matches(it) } &&
                payload.checkInt("bgDim", 0..100) &&
                payload.checkBoolean("homeBgAnimate") &&
                payload.checkBoolean("homeBgPauseOnPowerSave") &&
                payload.checkBoolean("homeBgSound") &&
                payload.checkInt("homeBgVolume", 0..100) &&
                payload.checkBoolean("homeAmbientEnabled") &&
                payload.checkInt("homeAmbientIntensity", 20..100)
    }

    /**
     * Menerapkan payload ke pengaturan. Nilai yang tidak sah (tidak seharusnya lolos
     * [isValidPayload]) diabaikan, dan nilai yang sah tetapi ekstrem dijepit ke batas aman.
     * HUD tidak termasuk: itu urusan profil HUD, lihat [hudFrom].
     */
    fun applyToSettings(
        settings: LauncherSettings,
        payloads: Map<PresetComponent, JsonObject>
    ): LauncherSettings {
        var s = settings

        payloads[PresetComponent.GLASS]?.let { payload ->
            val level = payload.stringField("glassLevel")?.lowercase()?.takeIf { it in GLASS_LEVELS }
            if (level != null) s = s.copy(glassLevel = level)
        }

        payloads[PresetComponent.RENDERER]?.let { payload ->
            val renderer = payload.stringField("selectedRenderer")?.takeIf { RENDERER_ID.matches(it) }
            val driver = payload.stringField("vulkanDriver")?.takeIf { DRIVER_ID.matches(it) }
            val api = payload.stringField("graphicsApi")?.uppercase()?.takeIf { it in GRAPHICS_APIS }
            s = s.copy(
                selectedRenderer = renderer ?: s.selectedRenderer,
                vulkanDriver = driver ?: s.vulkanDriver,
                graphicsApi = api ?: s.graphicsApi,
                zinkPreferSystemDriver = payload.booleanField("zinkPreferSystemDriver") ?: s.zinkPreferSystemDriver,
                vsyncInZink = payload.booleanField("vsyncInZink") ?: s.vsyncInZink
            )
        }

        payloads[PresetComponent.JAVA]?.let { payload ->
            val ram = (payload.intField("ramMb") ?: s.ramMb).coerceIn(512, MAX_RAM_MB)
            val heap = (payload.intField("initialHeapMb") ?: s.initialHeapMb).coerceIn(128, ram)
            s = s.copy(
                ramMb = ram,
                initialHeapMb = heap,
                customJvmArgs = payload.stringField("customJvmArgs")?.take(MAX_JVM_ARGS) ?: s.customJvmArgs,
                defaultJavaRuntime = payload.stringField("defaultJavaRuntime")
                    ?.takeIf { it == "auto" || JAVA_RUNTIME.matches(it) }
                    ?: s.defaultJavaRuntime
            )
        }

        payloads[PresetComponent.WALLPAPER]?.let { payload ->
            s = s.copy(
                bgPreset = payload.stringField("bgPreset")?.takeIf { BG_PRESET.matches(it) } ?: s.bgPreset,
                bgDim = (payload.intField("bgDim") ?: s.bgDim).coerceIn(0, 100),
                homeBgAnimate = payload.booleanField("homeBgAnimate") ?: s.homeBgAnimate,
                homeBgPauseOnPowerSave = payload.booleanField("homeBgPauseOnPowerSave") ?: s.homeBgPauseOnPowerSave,
                homeBgSound = payload.booleanField("homeBgSound") ?: s.homeBgSound,
                homeBgVolume = (payload.intField("homeBgVolume") ?: s.homeBgVolume).coerceIn(0, 100),
                homeAmbientEnabled = payload.booleanField("homeAmbientEnabled") ?: s.homeAmbientEnabled,
                homeAmbientIntensity = (payload.intField("homeAmbientIntensity") ?: s.homeAmbientIntensity)
                    .coerceIn(20, 100)
            )
        }

        return s
    }

    /** Profil HUD dari payload, atau null bila tidak ada / tidak valid. */
    fun hudFrom(payloads: Map<PresetComponent, JsonObject>): HudProfile? =
        payloads[PresetComponent.HUD]?.let { HudProfile.fromJson(it.toString()) }
}

// --- Pembaca kolom JSON: hanya kolom yang dikenal, sisanya diabaikan -------------------------

private fun JsonObject.stringField(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonObject.intField(key: String): Int? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt

private fun JsonObject.booleanField(key: String): Boolean? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }?.asBoolean

private fun JsonObject.checkString(key: String, valid: (String) -> Boolean): Boolean {
    val element = get(key) ?: return true
    if (!element.isJsonPrimitive || !element.asJsonPrimitive.isString) return false
    return valid(element.asString)
}

private fun JsonObject.checkInt(key: String, range: IntRange): Boolean {
    val element = get(key) ?: return true
    if (!element.isJsonPrimitive || !element.asJsonPrimitive.isNumber) return false
    return element.asInt in range
}

private fun JsonObject.checkBoolean(key: String): Boolean {
    val element = get(key) ?: return true
    return element.isJsonPrimitive && element.asJsonPrimitive.isBoolean
}
