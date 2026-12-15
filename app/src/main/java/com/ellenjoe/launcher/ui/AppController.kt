package com.ellenjoe.launcher.ui

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.ContentItem
import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.DownloadEngine
import com.ellenjoe.launcher.data.DownloadTask
import com.ellenjoe.launcher.data.ModrinthClient
import com.ellenjoe.launcher.data.MojangClient
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.ServerItem
import com.ellenjoe.launcher.data.SettingsStore
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/** Ảnh chụp cấu hình máy thật để màn hình tự gợi ý RAM/renderer phù hợp. */
data class DeviceSnapshot(
    val model: String,
    val androidVersion: String,
    val abi: String,
    val totalRamText: String,
    val availRamText: String,
    val freeStorageText: String,
    val totalRamGB: Double
)

/**
 * Bộ điều khiển trung tâm của bản 0.2: giữ trạng thái cài đặt, danh sách tải và
 * điều phối mạng/file. Giai đoạn sau sẽ tách Repository/ViewModel khi engine game
 * (JRE + LWJGL) được tích hợp, nhưng giao diện không phải đổi.
 */
class AppController(private val context: Context) {

    /** Lõi game Zalith (GPL-3.0) nối qua interface này (xem docs/ZALITH_INTEGRATION.md mục 4.3). */
    val gameEngine: com.ellenjoe.launcher.data.engine.GameEngine =
        com.ellenjoe.launcher.data.engine.ZalithGameEngine(context)

    private val store = SettingsStore(context)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var settings by mutableStateOf(store.load())
        private set

    val downloads = mutableStateListOf<DownloadTask>()
    private val jobs = mutableMapOf<String, Job>()

    val servers = mutableStateListOf<ServerItem>()

    val profiles = mutableStateListOf<PlayerProfile>()
    var selectedProfileName by mutableStateOf("")
    val selectedProfile: PlayerProfile?
        get() = profiles.firstOrNull { it.name == selectedProfileName } ?: profiles.firstOrNull()

    var contentItems = mutableStateListOf<ContentItem>()
    var contentLoading by mutableStateOf(false)
    var contentError by mutableStateOf("")

    val logLines = mutableStateListOf<String>()

    init {
        AppFileManager.ensureAll(context)
        loadServers()
        loadProfiles()
        readLogTail()
        log("Ellen Joe Launcher 0.4.0 khởi động • Android ${Build.VERSION.RELEASE}")
        log("Renderer đã chọn: ${settings.renderer} • RAM ${settings.ramGB}GB • Phiên bản ${settings.selectedVersion}")
    }

    fun toast(msg: String) {
        // Toast bắt buộc hiện trên main thread; các tiến trình tải chạy ở Dispatchers.IO.
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            try {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (_: Exception) { }
        }
    }

    fun updateSettings(block: AppSettings.() -> Unit) {
        val copy = settings.copy(keyMap = LinkedHashMap(settings.keyMap))
        copy.block()
        settings = copy
        store.save(copy)
    }

    // ---------- Hồ sơ chơi (Profiles) ----------
    private fun profilesPrefs() = context.getSharedPreferences("ellen_joe_profiles", Context.MODE_PRIVATE)

    private fun loadProfiles() {
        profiles.clear()
        val raw = profilesPrefs().getString("profiles_json", null)
        if (!raw.isNullOrBlank()) {
            try {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    profiles.add(
                        PlayerProfile(
                            name = o.optString("name"),
                            version = o.optString("version", "1.21.4"),
                            loader = o.optString("loader", "fabric"),
                            ramGB = o.optDouble("ramGB", 2.0).toFloat(),
                            renderer = o.optString("renderer", "OpenGL ES"),
                            wallpaperPreset = o.optString("wallpaperPreset", "ellen")
                        )
                    )
                }
            } catch (_: Exception) { }
        }
        if (profiles.isEmpty()) {
            profiles.addAll(
                listOf(
                    PlayerProfile("Hồ sơ Ellen", "1.21.4", "fabric", 2f, "OpenGL ES", "ellen"),
                    PlayerProfile("Nhẹ FPS", "1.20.1", "fabric", 2f, "OpenGL ES", "grass"),
                    PlayerProfile("Sáng Tạo", "1.21.1", "fabric", 3f, "OpenGL ES", "diamond")
                )
            )
            saveProfiles()
        }
        selectedProfileName = profilesPrefs().getString("selected_profile", null)
            ?.takeIf { n -> profiles.any { it.name == n } }
            ?: profiles.first().name
    }

    private fun saveProfiles() {
        try {
            val arr = JSONArray()
            for (p in profiles) {
                arr.put(
                    JSONObject()
                        .put("name", p.name).put("version", p.version).put("loader", p.loader)
                        .put("ramGB", p.ramGB.toDouble()).put("renderer", p.renderer)
                        .put("wallpaperPreset", p.wallpaperPreset)
                )
            }
            profilesPrefs().edit()
                .putString("profiles_json", arr.toString())
                .putString("selected_profile", selectedProfileName)
                .apply()
        } catch (_: Exception) { }
    }

    fun selectProfile(profile: PlayerProfile) {
        selectedProfileName = profile.name
        saveProfiles()
        updateSettings {
            selectedVersion = profile.version
            javaRuntime = suggestedJavaRuntime(profile.version)
            ramGB = profile.ramGB
            renderer = profile.renderer
            wallpaperPreset = profile.wallpaperPreset
            hasCustomWallpaper = false
        }
        log("Chọn hồ sơ ${profile.name}: MC ${profile.version} • ${profile.loader}")
    }

    fun createProfile(name: String, version: String, loader: String): PlayerProfile {
        val clean = name.trim().ifBlank { "Hồ sơ ${profiles.size + 1}" }
        val profile = PlayerProfile(
            name = clean,
            version = version,
            loader = loader.lowercase(),
            ramGB = settings.ramGB,
            renderer = settings.renderer,
            wallpaperPreset = if (settings.hasCustomWallpaper) "ellen" else settings.wallpaperPreset
        )
        val idx = profiles.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
        if (idx >= 0) profiles[idx] = profile else profiles.add(profile)
        saveProfiles()
        log("Đã tạo hồ sơ $clean (MC $version • $loader)")
        return profile
    }

    fun deleteProfile(profile: PlayerProfile) {
        if (profiles.size <= 1) {
            toast("Cần giữ ít nhất một hồ sơ")
            return
        }
        val wasSelected = selectedProfileName == profile.name
        profiles.remove(profile)
        if (wasSelected) {
            selectedProfileName = profiles.first().name
        }
        saveProfiles()
        if (wasSelected) selectProfile(profiles.first())
        log("Đã xoá hồ sơ ${profile.name}")
    }

    fun saveCurrentIntoSelectedProfile() {
        val current = selectedProfile ?: return
        val updated = current.copy(
            version = settings.selectedVersion,
            ramGB = settings.ramGB,
            renderer = settings.renderer,
            wallpaperPreset = if (settings.hasCustomWallpaper) current.wallpaperPreset else settings.wallpaperPreset
        )
        val idx = profiles.indexOf(current)
        if (idx >= 0) profiles[idx] = updated
        saveProfiles()
        toast("Đã lưu cấu hình hiện tại vào ${updated.name}")
        log("Lưu cấu hình vào hồ sơ ${updated.name}")
    }

    // ---------- Thông tin máy & tự tối ưu ----------
    fun deviceSnapshot(): DeviceSnapshot {
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val stat = try { StatFs(context.filesDir.path) } catch (_: Exception) { null }
        return DeviceSnapshot(
            model = listOfNotNull(Build.MANUFACTURER, Build.MODEL).distinct().joinToString(" "),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            totalRamText = formatBytes(mi.totalMem),
            availRamText = formatBytes(mi.availMem),
            freeStorageText = formatBytes(stat?.availableBytes ?: 0L),
            totalRamGB = mi.totalMem / 1_073_741_824.0
        )
    }

    fun applyAutoOptimize() {
        val total = deviceSnapshot().totalRamGB
        updateSettings {
            when {
                total <= 4.0 -> {
                    ramGB = 2f; resolutionScale = 70; renderDistance = 6
                    renderer = "OpenGL ES"; fastGraphics = true; fpsLimit = "60 FPS"
                }
                total <= 8.0 -> {
                    ramGB = 3f; resolutionScale = 90; renderDistance = 10
                    renderer = "OpenGL ES"; fastGraphics = false; fpsLimit = "60 FPS"
                }
                else -> {
                    ramGB = 4f; resolutionScale = 100; renderDistance = 12
                    renderer = "Vulkan (Zink)"; fastGraphics = false; fpsLimit = "120 FPS"
                }
            }
            batterySaver = false
        }
        log("Tự tối ưu theo máy ${total.toInt()}GB RAM: RAM ${settings.ramGB}GB • ${settings.renderer}")
        toast("Đã áp cấu hình tối ưu cho máy ${formatRamText(total)}")
    }

    fun applyPerformancePreset(kind: String) {
        val total = deviceSnapshot().totalRamGB
        updateSettings {
            when (kind) {
                "battery" -> {
                    ramGB = 2f; resolutionScale = 60; renderDistance = 5
                    fpsLimit = "30 FPS"; fastGraphics = true
                    renderer = "OpenGL ES"; batterySaver = true
                }
                "performance" -> {
                    ramGB = if (total > 8) 6f else if (total > 4) 3.5f else 2f
                    resolutionScale = 100; renderDistance = if (total > 8) 14 else 10
                    fpsLimit = "120 FPS"; fastGraphics = false
                    renderer = if (total > 8) "Vulkan Native" else "OpenGL ES"
                    batterySaver = false
                }
                else -> { // balanced -> auto theo máy
                    batterySaver = false
                }
            }
        }
        if (kind == "balanced") applyAutoOptimize()
        log("Preset hiệu năng: $kind")
    }

    private fun formatRamText(gb: Double): String =
        if (gb % 1.0 == 0.0) "${gb.toInt()}GB" else String.format("%.1fGB", gb)

    /** Tập tên file đã chuẩn hoá trong một thư mục đích — gọi một lần cho cả một màn hình thay vì mỗi thẻ một lần. */
    fun downloadedFileNames(tab: ContentTab): Set<String> {
        fun norm(s: String) = s.lowercase().replace("_", "").replace("-", "").replace(" ", "").replace(".", "")
        val dir = AppFileManager.dir(context, tab.targetFolder)
        val files = dir.listFiles() ?: return emptySet()
        return files.filter { it.isFile && !it.name.endsWith(".part") }.map { norm(it.name) }.toSet()
    }

    /** Đã tải nội dung này chưa? Quét tên file thật trong thư mục đích (bỏ file .part). */
    fun isDownloaded(item: ContentItem, tab: ContentTab): Boolean {
        fun norm(s: String) = s.lowercase().replace("_", "").replace("-", "").replace(" ", "").replace(".", "")
        val slug = norm(item.slug)
        if (slug.isBlank()) return false
        val dir = AppFileManager.dir(context, tab.targetFolder)
        val files = dir.listFiles() ?: return false
        return files.any { f ->
            f.isFile && !f.name.endsWith(".part") && norm(f.name).contains(slug)
        }
    }

    // ---------- Log ----------
    private fun logFile() = File(AppFileManager.dir(context, "logs"), "app.log")

    fun log(msg: String) {
        val line = "[${java.text.SimpleDateFormat("HH:mm:ss").format(java.util.Date())}] $msg"
        try {
            logFile().appendText(line + "\n")
        } catch (_: Exception) { }
        logLines.add(line)
        if (logLines.size > 120) logLines.removeAt(0)
    }

    fun readLogTail() {
        try {
            val lines = logFile().readLines().takeLast(80)
            logLines.clear()
            logLines.addAll(lines)
        } catch (_: Exception) { }
    }

    // ---------- Nội dung Modrinth ----------
    private var searchSeq = 0

    fun searchContent(tab: ContentTab, query: String, gameVersion: String, sortIndex: String = "relevance") {
        // Mỗi lần tìm mới huỷ lần trước để kết quả không bao giờ lẫn giữa hai tab/bộ lọc.
        val seq = ++searchSeq
        contentLoading = true
        contentError = ""
        lastSearchJob?.cancel()
        lastSearchJob = scope.launch(Dispatchers.IO) {
            try {
                val result = ModrinthClient.search(tab, query, gameVersion, sortIndex)
                if (seq != searchSeq) return@launch
                contentItems.clear()
                if (result.isEmpty()) {
                    contentItems.addAll(fallbackItems(tab))
                    contentError = "Modrinth không có mục nào khớp đúng bộ lọc này. Đang hiển thị mục mẫu phổ biến để bạn tải thử."
                } else {
                    contentItems.addAll(result)
                }
                log("Tìm ${tab.label}: ${result.size} kết quả từ Modrinth")
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (seq == searchSeq) contentLoading = false
                throw e
            } catch (e: Exception) {
                if (seq != searchSeq) return@launch
                contentItems.clear()
                contentItems.addAll(fallbackItems(tab))
                contentError = "Chưa tải được từ Modrinth (${e.message ?: "lỗi mạng"}). Đang hiển thị mục mẫu ngoại tuyến."
                log("Lỗi tìm nội dung: ${e.message}")
            } finally {
                if (seq == searchSeq) contentLoading = false
            }
        }
    }

    private var lastSearchJob: Job? = null

    private fun fallbackItems(tab: ContentTab): List<ContentItem> = when (tab) {
        ContentTab.MOD -> listOf(
            ContentItem("sodium", "Sodium", "Tăng FPS rõ rệt cho Fabric", "mod", 48_000_000, source = "Mẫu ngoại tuyến"),
            ContentItem("iris", "Iris Shaders", "Chạy shader đẹp, bóng đổ", "mod", 31_000_000, source = "Mẫu ngoại tuyến"),
            ContentItem("appleskin", "AppleSkin", "Hiện độ no/đói chính xác", "mod", 19_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.MODPACK -> listOf(
            ContentItem("fabulously-optimized", "Fabulously Optimized", "Modpack tối ưu đồ hoạ nhẹ máy", "modpack", 12_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.WORLD -> listOf(
            ContentItem("terralith", "Terralith", "Datapack tạo thế giới mới lạ", "datapack", 9_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.RESPACK -> listOf(
            ContentItem("faithful-32x", "Faithful 32x", "Nét gốc rõ nét hơn", "resourcepack", 15_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.SHADER -> listOf(
            ContentItem("complementary-reimagined", "Complementary Reimagined", "Shader đẹp, dễ chạy", "shader", 18_000_000, source = "Mẫu ngoại tuyến")
        )
    }

    fun downloadContent(item: ContentItem, tab: ContentTab, gameVersion: String, loader: String) {
        scope.launch(Dispatchers.IO) {
            try {
                toast("Đang tìm bản ${gameVersion.ifBlank { "mới nhất" }} của ${item.title}…")
                val resolved = ModrinthClient.resolveDownload(item, gameVersion, loader)
                val destDir = AppFileManager.dir(context, tab.targetFolder)
                val dest = File(destDir, resolved.fileName)
                if (dest.exists() && dest.length() > 0) {
                    val t = DownloadTask(item.title, "Thư mục /${tab.targetFolder} • ${resolved.fileName}", dest.absolutePath)
                    t.progress = 1f; t.status = "Hoàn tất"
                    downloads.add(0, t)
                    toast("${item.title} đã có sẵn trong máy")
                    log("Đã có sẵn: ${dest.name}")
                    return@launch
                }
                val task = DownloadTask(item.title, "Thư mục /${tab.targetFolder} • ${resolved.fileName}", dest.absolutePath)
                downloads.add(0, task)
                startDownloadJob(task, resolved.url, dest) { file ->
                    verifyDownloadedFile(file, resolved.sha1, item.title)
                }
            } catch (e: Exception) {
                toast("Không tải được ${item.title}: ${e.message}")
                log("Lỗi tải ${item.title}: ${e.message}")
            }
        }
    }

    // ---------- Phiên bản Minecraft (Mojang) ----------
    fun versionJar(versionId: String): File {
        val dir = AppFileManager.dir(context, "versions")
        val sub = File(dir, versionId)
        if (!sub.exists()) sub.mkdirs()
        return File(sub, "$versionId.jar")
    }

    fun isVersionInstalled(versionId: String): Boolean {
        val f = versionJar(versionId)
        return f.exists() && f.length() > 0
    }

    fun downloadVersionJar(versionId: String) {
        if (downloads.any { it.name == "Minecraft $versionId" && it.status == "Đang tải" }) {
            toast("Đang tải Minecraft $versionId rồi")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                toast("Đang lấy link tải Minecraft $versionId từ Mojang…")
                val client = MojangClient.resolveClientJar(versionId)
                val dest = versionJar(versionId)
                // Lưu json mô tả phiên bản cho engine giai đoạn 2 dùng.
                try {
                    val jsonText = MojangClient.fetchText(client.versionJsonUrl)
                    File(dest.parentFile, "$versionId.json").writeText(jsonText)
                } catch (_: Exception) { }
                val task = DownloadTask("Minecraft $versionId", "Phiên bản game chính thức • ${com.ellenjoe.launcher.data.formatBytes(client.size)}", dest.absolutePath)
                downloads.add(0, task)
                startDownloadJob(task, client.url, dest) { file ->
                    verifyDownloadedFile(file, client.sha1, "Minecraft $versionId")
                }
            } catch (e: Exception) {
                toast("Không tải được bản $versionId: ${e.message}")
                log("Lỗi tải phiên bản $versionId: ${e.message}")
            }
        }
    }

    /** Kiểm tra SHA-1 sau tải bằng nhân Rust ejcore (hoặc Kotlin dự phòng). Sai hash thì xoá file hỏng. */
    private fun verifyDownloadedFile(file: File, expectedSha1: String, label: String) {
        if (expectedSha1.isBlank()) {
            log("Bỏ qua kiểm tra SHA-1 cho $label (nguồn không cấp hash)")
            return
        }
        val ok = com.ellenjoe.launcher.data.NativeCore.verifyFile(file, expectedSha1)
        log("Kiểm tra SHA-1 $label bằng ${com.ellenjoe.launcher.data.NativeCore.engineName()}: ${if (ok) "OK" else "KHÔNG KHỚP"}")
        if (!ok) {
            try { file.delete() } catch (_: Exception) { }
            throw IllegalStateException("File $label không đúng SHA-1, đã xoá file hỏng")
        }
    }

    private fun startDownloadJob(
        task: DownloadTask,
        url: String,
        dest: File,
        onSuccess: (suspend (File) -> Unit)? = null
    ) {
        jobs[task.name]?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            try {
                DownloadEngine.downloadFile(url, dest, task)
                onSuccess?.invoke(dest)
                log("Tải xong: ${dest.name} (${com.ellenjoe.launcher.data.formatBytes(dest.length())})")
                toast("${task.name}: tải xong")
            } catch (e: kotlinx.coroutines.CancellationException) {
                task.status = "Đã dừng"
                log("Đã dừng tải: ${task.name}")
                throw e
            } catch (e: Exception) {
                task.status = "Lỗi: ${e.message ?: "không rõ"}"
                log("Lỗi tải ${task.name}: ${e.message}")
                toast("${task.name}: lỗi tải")
            } finally {
                jobs.remove(task.name)
            }
        }
        jobs[task.name] = job
    }

    fun togglePause(task: DownloadTask) {
        if (task.progress >= 1f && jobs[task.name] == null) {
            val f = File(task.targetPath)
            toast(if (f.exists()) "File nằm tại: ${task.targetPath}" else "Không thấy file")
            return
        }
        if (task.status.startsWith("Lỗi") || task.status == "Đã dừng") {
            task.paused = false
            task.status = "Đang tải"
            val f = File(task.targetPath)
            // URL nguồn không còn trong task nên tải lại được lưu trong job cũ đã huỷ:
            // người dùng bấm Tải lại ở màn hình Nội dung/Phiên bản.
            toast("Bấm Tải lại ở màn hình Nội dung để tải tiếp từ chỗ dở dang")
            return
        }
        task.paused = !task.paused
        task.status = if (task.paused) "Đã tạm dừng" else "Đang tải"
    }

    // ---------- Máy chủ ----------
    private fun serversPrefs() = context.getSharedPreferences("ellen_joe_servers", Context.MODE_PRIVATE)

    private fun loadServers() {
        val raw = serversPrefs().getString("servers_json", null)
        servers.clear()
        if (raw.isNullOrBlank()) {
            servers.add(ServerItem("Hypixel (máy chủ công khai)", "mc.hypixel.net", 25565, "Nhiều phiên bản"))
            saveServers()
            return
        }
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                servers.add(ServerItem(o.optString("name"), o.optString("ip"), o.optInt("port", 25565), o.optString("version")))
            }
        } catch (_: Exception) { }
    }

    private fun saveServers() {
        try {
            val arr = JSONArray()
            for (s in servers) {
                arr.put(JSONObject().put("name", s.name).put("ip", s.ip).put("port", s.port).put("version", s.version))
            }
            serversPrefs().edit().putString("servers_json", arr.toString()).apply()
        } catch (_: Exception) { }
    }

    fun addServer(name: String, ip: String, port: Int, version: String) {
        servers.add(ServerItem(name.ifBlank { ip }, ip.trim(), port, version.ifBlank { "Bất kỳ" }))
        saveServers()
        log("Đã thêm máy chủ $ip:$port")
    }

    fun removeServer(server: ServerItem) {
        servers.remove(server)
        saveServers()
    }

    /** Đo thời gian bắt tay TCP tới cổng máy chủ (không phải ping trong game). */
    fun pingServer(server: ServerItem) {
        server.pingText = "Đang đo cổng ${server.port}…"
        scope.launch(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(server.ip, server.port), 2500)
                }
                server.pingText = "Cổng mở • phản hồi ${System.currentTimeMillis() - start}ms"
            } catch (e: Exception) {
                server.pingText = "Không kết nối được (${e.message ?: "timeout"})"
            }
        }
    }

    // ---------- File & hình nền ----------
    fun clearCache(): Long {
        val freed = AppFileManager.clearCache(context)
        log("Dọn cache, giải phóng ${com.ellenjoe.launcher.data.formatBytes(freed)}")
        return freed
    }

    fun backupConfig(): File? {
        val f = AppFileManager.backupConfig(context)
        if (f != null) log("Đã sao lưu cấu hình: ${f.name}")
        return f
    }

    fun customWallpaperFile(): File = File(AppFileManager.dir(context, "wallpaper"), "custom_wallpaper.img")

    fun saveCustomWallpaper(uri: Uri): Boolean {
        return try {
            val dest = customWallpaperFile()
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return false
            updateSettings {
                hasCustomWallpaper = true
                wallpaperPreset = "custom"
                customWallpaperStamp = System.currentTimeMillis()
            }
            log("Đã đặt ảnh tuỳ chọn làm hình nền")
            true
        } catch (_: Exception) { false }
    }
}
