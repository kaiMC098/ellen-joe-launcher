package com.ellenjoe.launcher.ui

import android.content.Context
import android.net.Uri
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
import com.ellenjoe.launcher.data.ServerItem
import com.ellenjoe.launcher.data.SettingsStore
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

/**
 * Bộ điều khiển trung tâm của bản 0.1: giữ trạng thái cài đặt, danh sách tải và
 * điều phối mạng/file. Giai đoạn sau sẽ tách Repository/ViewModel khi engine game
 * (JRE + LWJGL) được tích hợp, nhưng giao diện không phải đổi.
 */
class AppController(private val context: Context) {

    private val store = SettingsStore(context)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var settings by mutableStateOf(store.load())
        private set

    val downloads = mutableStateListOf<DownloadTask>()
    private val jobs = mutableMapOf<String, Job>()

    val servers = mutableStateListOf<ServerItem>()

    var contentItems = mutableStateListOf<ContentItem>()
    var contentLoading by mutableStateOf(false)
    var contentError by mutableStateOf("")

    val logLines = mutableStateListOf<String>()

    init {
        AppFileManager.ensureAll(context)
        loadServers()
        readLogTail()
        log("Ellen Joe Launcher 0.1 khởi động • Android ${android.os.Build.VERSION.RELEASE}")
        log("Renderer đã chọn: ${settings.renderer} • RAM ${settings.ramGB}GB • Phiên bản ${settings.selectedVersion}")
    }

    fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun updateSettings(block: AppSettings.() -> Unit) {
        val copy = settings.copy(keyMap = LinkedHashMap(settings.keyMap))
        copy.block()
        settings = copy
        store.save(copy)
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
    fun searchContent(tab: ContentTab, query: String, gameVersion: String) {
        if (contentLoading) return
        contentLoading = true
        contentError = ""
        scope.launch(Dispatchers.IO) {
            try {
                val result = ModrinthClient.search(tab, query, gameVersion)
                contentItems.clear()
                if (result.isEmpty()) {
                    contentItems.addAll(fallbackItems(tab))
                    contentError = "Modrinth không có mục nào khớp đúng bộ lọc này. Đang hiển thị mục mẫu phổ biến để bạn tải thử."
                } else {
                    contentItems.addAll(result)
                }
                log("Tìm ${tab.label}: ${result.size} kết quả từ Modrinth")
            } catch (e: Exception) {
                contentItems.clear()
                contentItems.addAll(fallbackItems(tab))
                contentError = "Chưa tải được từ Modrinth (${e.message ?: "lỗi mạng"}). Đang hiển thị mục mẫu ngoại tuyến."
                log("Lỗi tìm nội dung: ${e.message}")
            } finally {
                contentLoading = false
            }
        }
    }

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
                startDownloadJob(task, resolved.url, dest)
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
                startDownloadJob(task, client.url, dest)
            } catch (e: Exception) {
                toast("Không tải được bản $versionId: ${e.message}")
                log("Lỗi tải phiên bản $versionId: ${e.message}")
            }
        }
    }

    private fun startDownloadJob(task: DownloadTask, url: String, dest: File) {
        jobs[task.name]?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            try {
                DownloadEngine.downloadFile(url, dest, task)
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
            updateSettings { hasCustomWallpaper = true; wallpaperPreset = "custom" }
            log("Đã đặt ảnh tuỳ chọn làm hình nền")
            true
        } catch (_: Exception) { false }
    }
}
