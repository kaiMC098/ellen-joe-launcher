package com.israadev.nuxlauncher.core.settings

import android.app.ActivityManager
import android.content.Context
import com.google.gson.Gson
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.ui.theme.legacySimpleAccentId
import com.israadev.nuxlauncher.core.utils.NuxVersionUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Pure helper: tính LauncherSettings cho chế độ máy yếu/bình thường (không I/O). */
internal fun lowEndSettings(base: LauncherSettings, enabled: Boolean, totalRamMb: Int): LauncherSettings {
    return if (enabled) {
        base.copy(
            lowEndMode = true,
            uiAnimations = false,
            skinAnimationEnabled = false,
            homeBgAnimate = false,
            snowEnabled = false,
            resolutionRatio = base.resolutionRatio.coerceAtMost(75),
            ramMb = (totalRamMb * 0.35).toInt().coerceIn(1024, 2048),
            generalGcMode = "serial",
            lockRefresh60 = true
        )
    } else {
        base.copy(
            lowEndMode = false,
            uiAnimations = true,
            skinAnimationEnabled = true,
            resolutionRatio = 100,
            generalGcMode = "auto"
        )
    }
}

/** Gộp thông báo sửa cấu hình (chuỗi) với danh sách DiagnosticIssue, khử trùng theo id issue. */
internal fun mergedFixMessages(
    settingsMessages: List<String>,
    issues: List<com.israadev.nuxlauncher.core.perf.ConfigDoctor.DiagnosticIssue>
): List<String> {
    val out = mutableListOf<String>()
    out.addAll(settingsMessages)
    val seenIds = mutableSetOf<String>()
    for (issue in issues) {
        if (seenIds.add(issue.id)) out.add(issue.title)
    }
    return out
}

const val SETTINGS_BACKUP_SCHEMA = "ellenjoe-settings-backup"
const val SETTINGS_BACKUP_VERSION = 1

/** Pure validation for settings backup JSON schema. */
fun isValidSettingsBackupJson(json: String): Boolean {
    return try {
        val obj = com.google.gson.JsonParser.parseString(json).asJsonObject
        val schema = obj.get("schema")?.asString
        val version = obj.get("version")?.asInt
        val settings = obj.get("settings")
        schema == SETTINGS_BACKUP_SCHEMA && version == SETTINGS_BACKUP_VERSION && settings != null && settings.isJsonObject
    } catch (_: Throwable) {
        false
    }
}

internal fun parseSettingsBackupJson(json: String, gson: com.google.gson.Gson): com.israadev.nuxlauncher.core.models.LauncherSettings? {
    if (!isValidSettingsBackupJson(json)) return null
    return try {
        val obj = com.google.gson.JsonParser.parseString(json).asJsonObject
        val settingsEl = obj.getAsJsonObject("settings")
        gson.fromJson(settingsEl, com.israadev.nuxlauncher.core.models.LauncherSettings::class.java)
    } catch (_: Throwable) {
        null
    }
}

object SettingsManager {
    /** Nomor gelombang penyederhanaan bawaan terbaru (lihat [applyPerfDefaults]). */
    private const val PERF_REV = 1

    private val gson = Gson()
    private val _settings = MutableStateFlow(LauncherSettings())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private fun getSettingsFile(context: Context): File {
        return File(context.filesDir, "settings.json")
    }

    // --- Penulisan ke disk -------------------------------------------------------------------
    // Menyimpan = tulis berkas sementara + fsync + rename. Di penyimpanan HP kelas bawah itu bisa memakan
    // puluhan hingga ratusan milidetik, dan dulu dikerjakan di thread UI pada SETIAP langkah slider atau
    // ketukan keyboard, sehingga geser slider terasa tersendat. Di proses utama penulisan kini ditunda
    // sebentar dan digabung (hanya nilai terbaru yang ditulis) di thread latar; [flush] menuntaskannya.
    private const val WRITE_DELAY_MS = 300L
    private val writeLock = Any()
    private val writeScheduled = AtomicBoolean(false)
    @Volatile private var settingsFile: File? = null
    @Volatile private var initialized = false
    @Volatile private var deferWrites = false
    private var lastWrittenJson: String? = null

    private val writer: ScheduledThreadPoolExecutor by lazy {
        ScheduledThreadPoolExecutor(1) { r ->
            Thread(r, "settings-writer").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
        }.apply {
            setKeepAliveTime(5, TimeUnit.SECONDS)
            allowCoreThreadTimeOut(true)
        }
    }

    /**
     * Menyalakan penulisan tertunda untuk proses ini. Dipanggil hanya oleh proses utama (launcher); proses
     * game dan alur pemulihan tetap menulis langsung supaya tidak ada perubahan yang hilang saat proses ditutup.
     */
    fun enableDeferredWrites() {
        deferWrites = true
    }

    /** Menuntaskan penulisan yang masih tertunda. Murah bila tidak ada yang tertunda (tidak menyentuh disk). */
    fun flush() {
        if (!initialized) return
        writeNow()
    }

    // --- Penimpa per instance (hanya proses game) -----------------------------------------------
    // Proses game membaca pengaturan dari berkas global, lalu menimpa sebagian nilainya di memori dengan penimpa milik
    // instance yang sedang dimainkan. Penimpa TIDAK PERNAH ditulis ke berkas global: lihat [persistable].
    private class Overrides(val ramMb: Int?, val renderer: String?, val resolutionRatio: Int?, val jvmArgs: String?)
    @Volatile private var overrides: Overrides? = null
    @Volatile private var baseline: LauncherSettings? = null

    /**
     * Menimpa pengaturan global di memori untuk sesi game ini. Nilai null berarti "ikuti global". Dipanggil setelah [init].
     * Perubahan dari menu dalam game pada nilai yang ditimpa hanya berlaku untuk sesi ini.
     */
    fun applyInstanceOverrides(ramMb: Int?, renderer: String?, resolutionRatio: Int?, jvmArgs: String?) {
        val cur = _settings.value
        if (ramMb == null && renderer == null && resolutionRatio == null && jvmArgs == null) {
            overrides = null
            baseline = null
            return
        }
        baseline = cur
        overrides = Overrides(ramMb, renderer, resolutionRatio, jvmArgs)
        _settings.value = cur.copy(
            ramMb = ramMb?.coerceAtLeast(512) ?: cur.ramMb,
            selectedRenderer = renderer?.takeIf { it.isNotBlank() } ?: cur.selectedRenderer,
            // Mode Hemat membatasi resolusi untuk semua game; resolusi khusus instance tidak boleh menembus batas itu.
            resolutionRatio = resolutionRatio?.coerceIn(40, 125)?.let { if (cur.powerSaverMode) PowerSaver.cappedResolution(it) else it }
                ?: cur.resolutionRatio,
            customJvmArgs = jvmArgs ?: cur.customJvmArgs
        )
    }

    /** Nilai yang boleh ditulis ke berkas global: bagian yang ditimpa dikembalikan ke nilai global aslinya. */
    private fun persistable(s: LauncherSettings): LauncherSettings {
        val o = overrides ?: return s
        val b = baseline ?: return s
        return s.copy(
            ramMb = if (o.ramMb != null) b.ramMb else s.ramMb,
            selectedRenderer = if (o.renderer != null) b.selectedRenderer else s.selectedRenderer,
            resolutionRatio = if (o.resolutionRatio != null) b.resolutionRatio else s.resolutionRatio,
            customJvmArgs = if (o.jvmArgs != null) b.customJvmArgs else s.customJvmArgs
        )
    }

    fun init(context: Context) {
        // Init ulang (mis. dari alur pemulihan) membaca berkas lagi: tuntaskan dulu penulisan yang tertunda
        // supaya perubahan terakhir di memori tidak tertimpa isi berkas yang lebih lama.
        flush()
        // Memuat ulang dari berkas berarti kembali ke nilai global; penimpa sesi sebelumnya (proses game bisa dipakai ulang) hilang.
        overrides = null
        baseline = null
        val file = getSettingsFile(context)
        settingsFile = file
        // Isi berkas bisa saja diubah proses lain (mis. tombol HUD di dalam game): jangan lewati tulis berikutnya
        // hanya karena nilainya sama dengan yang dulu kita tulis.
        synchronized(writeLock) { lastWrittenJson = null }
        if (file.exists()) {
            try {
                val json = file.readText()
                val loaded = gson.fromJson(json, LauncherSettings::class.java)
                if (loaded != null) {
                    val migrated = migrateTheme(applyPerfDefaults(loaded))
                    _settings.value = migrated
                    initialized = true
                    if (migrated !== loaded) save(context)
                    return
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        _settings.value = defaultSettingsFor(context)
        initialized = true
        save(context)
        migrateLegacySecrets(context)
    }

    /**
     * Versi lama menyimpan kunci API CurseForge sebagai teks biasa di berkas pengaturan (dan ikut
     * tercadangkan saat pengaturan diekspor). Dipindahkan sekali ke [SecretStore] yang terenkripsi,
     * lalu dihapus dari pengaturan.
     */
    private fun migrateLegacySecrets(context: Context) {
        val legacy = _settings.value.curseForgeApiKey
        if (legacy.isBlank()) return
        try {
            com.israadev.nuxlauncher.core.security.SecretStore.setCurseForgeKey(legacy.trim())
        } catch (_: Throwable) {
            // Keystore tidak tersedia: kunci lama dibiarkan supaya pengguna tidak kehilangan aksesnya.
            return
        }
        _settings.value = _settings.value.copy(curseForgeApiKey = "")
        save(context)
    }

    /**
     * Membaca ulang berkas pengaturan bila proses lain (game) mengubahnya sejak penulisan terakhir proses ini,
     * mis. overlay streamer yang diatur dari menu di dalam game. Tanpa ini, proses utama akan menimpa
     * perubahan itu dengan salinan lamanya pada penyimpanan berikutnya. Murah: hanya membaca satu berkas kecil
     * dan tidak melakukan apa pun bila isinya sama dengan yang terakhir kita tulis. Aman dari thread mana pun.
     */
    fun syncFromDisk() {
        if (!initialized) return
        val file = settingsFile ?: return
        // Ada perubahan pengguna yang baru menunggu ditulis: itu yang terbaru, jangan ditimpa isi berkas.
        if (writeScheduled.get()) return
        try {
            if (!file.exists()) return
            val json = file.readText()
            synchronized(writeLock) {
                if (json == lastWrittenJson) return
                val loaded = gson.fromJson(json, LauncherSettings::class.java) ?: return
                _settings.value = migrateTheme(applyPerfDefaults(loaded))
                lastWrittenJson = json
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun updateSettings(context: Context, newSettings: LauncherSettings) {
        _settings.value = newSettings
        save(context)
    }

    fun resetToDefaults(context: Context, keepOnboarding: Boolean = true): LauncherSettings {
        val prevOnboarding = if (keepOnboarding) _settings.value.onboardingCompleted else false
        val defaults = defaultSettingsFor(context).copy(onboardingCompleted = prevOnboarding)
        _settings.value = defaults
        save(context)
        return defaults
    }

    /**
     * Penyederhanaan bawaan demi HP kelas bawah, diterapkan sekali per berkas pengaturan: animasi
     * latar Beranda (GIF/video) dan cahaya ambient dimatikan. Keduanya bisa dinyalakan lagi di
     * Pengaturan > Tampilan dan tidak akan dimatikan ulang, karena [LauncherSettings.perfRev] sudah naik.
     */
    private fun applyPerfDefaults(s: LauncherSettings): LauncherSettings {
        if (s.perfRev >= PERF_REV) return s
        return s.copy(homeBgAnimate = false, homeAmbientEnabled = false, perfRev = PERF_REV)
    }

    /**
     * Gaya Simple sudah digabung ke Default. Pengguna yang masih memakainya dipindah ke Default dengan Warna UI
     * menyala (rona dan kepekatan yang sama) dan aksen warna sendiri yang sama dengan tampilannya dulu, jadi
     * launcher terlihat persis seperti sebelumnya. Mengembalikan objek yang sama bila tidak ada yang berubah.
     */
    private fun migrateTheme(s: LauncherSettings): LauncherSettings {
        if (s.uiStyle != "simple") return s
        return s.copy(
            uiStyle = "default",
            uiTintOn = true,
            accentColor = legacySimpleAccentId(s.simpleHue, s.simpleTone)
        )
    }

    /**
     * Pengaturan awal untuk HP ini: RAM game dan skala resolusi menyesuaikan spek HP. Hanya dipakai
     * saat pertama kali dibuka dan saat reset; pengaturan yang sudah tersimpan tidak diubah, selain
     * penyederhanaan sekali jalan di [applyPerfDefaults].
     */
    private fun defaultSettingsFor(context: Context): LauncherSettings {
        val totalRamMb = getTotalDeviceMemoryMb(context)
        val minSidePx = try {
            val metrics = context.resources.displayMetrics
            minOf(metrics.widthPixels, metrics.heightPixels)
        } catch (_: Throwable) {
            0
        }
        return LauncherSettings(
            ramMb = recommendedRamMb(totalRamMb),
            resolutionRatio = recommendedResolutionRatio(totalRamMb, minSidePx),
            perfRev = PERF_REV
        )
    }

    /**
     * Skala resolusi game (persen) yang disarankan. Layar HP sekarang jauh lebih rapat daripada yang
     * sanggup digambar GPU kelas bawah dengan lancar, jadi sisi terpendek layar diturunkan ke sasaran
     * menurut RAM HP: di bawah 4 GB = 540 piksel, di bawah 6 GB = 720 piksel, selebihnya 1080 piksel.
     * Layar yang sudah sekecil itu tetap 100%. Hasilnya kelipatan 5 supaya cocok dengan slider.
     */
    fun recommendedResolutionRatio(totalRamMb: Int, minSidePx: Int): Int {
        if (minSidePx <= 0) return 100
        val targetSide = when {
            totalRamMb < 4096 -> 540
            totalRamMb < 6144 -> 720
            else -> 1080
        }
        if (minSidePx <= targetSide) return 100
        val ratio = 100.0 * targetSide / minSidePx
        val stepped = (Math.ceil(ratio / 5.0) * 5.0).toInt()
        return stepped.coerceIn(40, 100)
    }

    /**
     * RAM game (MB) yang disarankan untuk HP dengan total RAM [totalRamMb]. Dipakai saat pertama
     * kali dibuka dan saat reset, supaya hasilnya selalu sama. HP 4 GB (melapor sekitar 3700 MB)
     * tetap mendapat 1280 MB seperti sebelumnya; HP 3 GB mendapat 1024 MB dan HP 2 GB ke bawah 768 MB,
     * karena sisa RAM kosongnya kecil dan Android mudah mematikan game bila heap terlalu besar.
     */
    fun recommendedRamMb(totalRamMb: Int): Int = when {
        totalRamMb >= 12000 -> 4096
        totalRamMb >= 8000 -> 3072
        totalRamMb >= 6000 -> 2560
        totalRamMb >= 4000 -> 2048
        totalRamMb >= 3000 -> 1280
        totalRamMb >= 2500 -> 1024
        else -> 768
    }

    private fun save(context: Context) {
        if (settingsFile == null) settingsFile = getSettingsFile(context)
        if (!deferWrites) {
            writeNow()
            return
        }
        // Gabungkan: selama satu jadwal menunggu, perubahan berikutnya cukup memperbarui nilai di memori;
        // yang ditulis nanti selalu nilai terbaru.
        if (writeScheduled.compareAndSet(false, true)) {
            try {
                writer.schedule(Runnable {
                    writeScheduled.set(false)
                    writeNow()
                }, WRITE_DELAY_MS, TimeUnit.MILLISECONDS)
            } catch (e: Exception) {
                writeScheduled.set(false)
                writeNow()
            }
        }
    }

    /** Menulis nilai terbaru bila berbeda dari yang terakhir ditulis. Aman dipanggil dari thread mana pun. */
    private fun writeNow() {
        val file = settingsFile ?: return
        synchronized(writeLock) {
            try {
                val json = gson.toJson(persistable(_settings.value))
                if (json == lastWrittenJson) return
                com.israadev.nuxlauncher.core.utils.AtomicFiles.writeText(file, json)
                lastWrittenJson = json
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getTotalDeviceMemoryMb(context: Context): Int {
        return try {
            val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 4096
            val memInfo = ActivityManager.MemoryInfo()
            actManager.getMemoryInfo(memInfo)
            (memInfo.totalMem / (1024 * 1024)).toInt()
        } catch (_: Throwable) {
            4096
        }
    }

    fun getAvailableDeviceMemoryMb(context: Context): Int {
        return try {
            val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 2048
            val memInfo = ActivityManager.MemoryInfo()
            actManager.getMemoryInfo(memInfo)
            (memInfo.availMem / (1024 * 1024)).toInt()
        } catch (_: Throwable) {
            2048
        }
    }

    fun getCpuCoreCount(): Int {
        return Runtime.getRuntime().availableProcessors()
    }

    /** Áp dụng nhanh chế độ Pin / Cân bằng / Hiệu năng dựa trên RAM máy thật. */
    fun applyPerformanceProfile(context: Context, mode: String): LauncherSettings {
        val totalRam = getTotalDeviceMemoryMb(context)
        val cur = _settings.value
        val updated = when (mode) {
            "battery" -> cur.copy(
                performanceProfile = "battery",
                ramMb = (totalRam * 0.30).toInt().coerceIn(1024, 2048),
                resolutionRatio = 75,
                powerSaverMode = true,
                sustainedPerformanceMode = true,
                vsyncInZink = true
            )
            "performance" -> cur.copy(
                performanceProfile = "performance",
                ramMb = (totalRam * 0.60).toInt().coerceIn(2048, 6144),
                resolutionRatio = 100,
                powerSaverMode = false,
                sustainedPerformanceMode = false,
                vsyncInZink = false,
                selectedRenderer = "auto"
            )
            else -> cur.copy(
                performanceProfile = "balanced",
                ramMb = (totalRam * 0.45).toInt().coerceIn(1536, 4096),
                resolutionRatio = 90,
                powerSaverMode = false,
                sustainedPerformanceMode = false,
                vsyncInZink = false
            )
        }
        updateSettings(context, updated)
        return updated
    }

    /** Bật/tắt chế độ máy yếu: giảm hoạt ảnh, giảm phân giải và tối ưu RAM. */
    fun applyLowEndMode(context: Context, enabled: Boolean): LauncherSettings {
        val updated = lowEndSettings(_settings.value, enabled, getTotalDeviceMemoryMb(context))
        updateSettings(context, updated)
        return updated
    }

    /** Kiểm tra và tự sửa lỗi cấu hình phổ biến. */
    fun checkAndFixSettings(context: Context): Pair<LauncherSettings, List<String>> {
        val current = _settings.value
        val issues = mutableListOf<String>()
        var fixed = current

        val totalRam = getTotalDeviceMemoryMb(context)
        val safeRamMax = (totalRam * 0.75f).toInt().coerceAtLeast(1024)
        if (fixed.ramMb > safeRamMax || fixed.ramMb < 512) {
            val targetRam = recommendedRamMb(totalRam)
            fixed = fixed.copy(ramMb = targetRam)
            issues.add("RAM game được đặt lại về $targetRam MB để phù hợp tổng RAM máy ($totalRam MB)")
        }

        if (fixed.initialHeapMb > fixed.ramMb || fixed.initialHeapMb < 128) {
            val targetInit = (fixed.ramMb / 4).coerceIn(128, 512)
            fixed = fixed.copy(initialHeapMb = targetInit)
            issues.add("RAM khởi tạo (-Xms) điều chỉnh về $targetInit MB để nhỏ hơn RAM tối đa")
        }

        if (fixed.resolutionRatio !in 40..125) {
            fixed = fixed.copy(resolutionRatio = 100)
            issues.add("Tỷ lệ độ phân giải đã đặt lại về 100% vì giá trị không hợp lệ")
        }

        val rendererFound = NuxRendererRegistry.availableRenderers.any {
            it.id.equals(fixed.selectedRenderer, ignoreCase = true)
        }
        if (!rendererFound) {
            fixed = fixed.copy(selectedRenderer = "auto")
            issues.add("Trình kết xuất không hợp lệ, đã chuyển về Auto")
        }

        if (fixed.vulkanDriver != "auto" && NuxVersionUtils.isAdrenoGPU() && fixed.zinkPreferSystemDriver) {
            fixed = fixed.copy(zinkPreferSystemDriver = false)
            issues.add("Đã tắt ép driver Vulkan hệ thống cho Zink trên GPU Adreno")
        }

        if (fixed.mobileGluesConfig && fixed.ramMb < 1024) {
            fixed = fixed.copy(mobileGluesConfig = false)
            issues.add("Đã tắt cache MobileGlues vì RAM game nhỏ hơn 1 GB")
        }

        if (issues.isNotEmpty()) {
            updateSettings(context, fixed)
        }

        return Pair(fixed, issues.toList())
    }

    /**
     * Export current settings to a JSON backup file and return a shareable Uri.
     * The backup contains only launcher settings (no tokens/cookies/sessions).
     */
    fun exportSettingsBackup(context: Context): android.net.Uri {
        val payload = mapOf(
            "schema" to SETTINGS_BACKUP_SCHEMA,
            "version" to SETTINGS_BACKUP_VERSION,
            "exportedAt" to System.currentTimeMillis(),
            "settings" to persistable(_settings.value)
        )
        val json = gson.toJson(payload)
        val outDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val outFile = File(outDir, "ellenjoe-settings-backup.json")
        outFile.writeText(json)
        return androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            outFile
        )
    }

    /** Write settings backup JSON to a caller-chosen SAF Uri. */
    fun exportSettingsBackupToUri(context: Context, outUri: android.net.Uri): Result<Unit> {
        return try {
            val payload = mapOf(
                "schema" to SETTINGS_BACKUP_SCHEMA,
                "version" to SETTINGS_BACKUP_VERSION,
                "exportedAt" to System.currentTimeMillis(),
                "settings" to persistable(_settings.value)
            )
            val json = gson.toJson(payload)
            val os = context.contentResolver.openOutputStream(outUri)
                ?: return Result.failure(IllegalStateException("Không mở được tệp đích để ghi"))
            os.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Import settings from a backup JSON Uri. Validates schema; rejects invalid/unknown backups.
     * Applies and persists the imported settings.
     */
    fun importSettingsBackup(context: Context, uri: android.net.Uri): Result<LauncherSettings> {
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return Result.failure(IllegalStateException("Không mở được file backup"))
            val json = input.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parseSettingsBackupJson(json, gson)
                ?: return Result.failure(IllegalArgumentException("File backup cài đặt không hợp lệ hoặc không đúng schema"))
            val migrated = migrateTheme(applyPerfDefaults(parsed))
            _settings.value = migrated
            initialized = true
            save(context)
            Result.success(migrated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
