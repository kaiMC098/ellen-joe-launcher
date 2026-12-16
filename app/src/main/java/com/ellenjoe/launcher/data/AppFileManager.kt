package com.ellenjoe.launcher.data

import android.content.Context
import android.net.Uri
import java.io.File

/** Thư mục riêng của app trong bộ nhớ trong (filesDir) — không cần quyền lưu trữ ngoài. */
object AppFileManager {

    private val folderDefs = listOf(
        Triple("versions", "versions — Phiên bản game", "▦"),
        Triple("mods", "mods — Mod đã cài", "🧩"),
        Triple("modpacks", "modpacks — Modpack", "📦"),
        Triple("saves", "saves — Thế giới đã nhập", "🗺"),
        Triple("resourcepacks", "resourcepacks", "🎨"),
        Triple("shaderpacks", "shaderpacks", "✨"),
        Triple("downloads", "downloads — File vừa tải", "⬇"),
        Triple("logs", "logs — Nhật ký", "📝"),
        Triple("backups", "backups — Sao lưu", "💾"),
        Triple("wallpaper", "wallpaper — Hình nền tuỳ chỉnh", "🖼")
    )

    fun root(context: Context): File = context.filesDir

    fun dir(context: Context, key: String): File =
        File(context.filesDir, key).apply { if (!exists()) mkdirs() }

    fun ensureAll(context: Context) {
        for ((key, _, _) in folderDefs) dir(context, key)
    }

    fun listFolders(context: Context): List<AppFolder> {
        ensureAll(context)
        return folderDefs.map { (key, label, icon) ->
            val f = dir(context, key)
            AppFolder(key, label, icon, f, sizeOf(f), countOf(f))
        }
    }

    fun sizeOf(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        file.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }

    private fun countOf(file: File): Int {
        if (!file.isDirectory) return 0
        var n = 0
        file.walkTopDown().forEach { if (it.isFile) n++ }
        return n
    }

    fun clearCache(context: Context): Long {
        var freed = 0L
        try {
            context.cacheDir.walkTopDown().forEach { if (it.isFile) freed += it.length() }
            context.cacheDir.deleteRecursively()
            context.cacheDir.mkdirs()
            // File tải dở dang trong downloads cũng là rác tạm.
            dir(context, "downloads").listFiles()?.forEach {
                if (it.name.endsWith(".part")) { freed += it.length(); it.delete() }
            }
        } catch (_: Exception) { }
        return freed
    }

    /** Sao lưu nhanh thư mục cài đặt + hồ sơ (chưa gồm file game lớn). */
    fun backupConfig(context: Context): File? {
        return try {
            val backups = dir(context, "backups")
            val out = File(backups, "backup-${System.currentTimeMillis()}.txt")
            val sb = StringBuilder()
            sb.appendLine("Ellen Joe Launcher - sao luu cau hinh")
            sb.appendLine("Thoi gian: " + java.util.Date().toString())
            try {
                val lines = File(dir(context, "logs"), "app.log")
                    .readLines().takeLast(50)
                sb.appendLine("--- Log gan nhat ---")
                lines.forEach { sb.appendLine(it) }
            } catch (_: Exception) { }
            out.writeText(sb.toString())
            out
        } catch (_: Exception) { null }
    }

    fun copyUriToFolder(context: Context, uri: Uri, folderKey: String): File? {
        return try {
            val name = queryFileName(context, uri) ?: "imported_${System.currentTimeMillis()}.zip"
            val dest = File(dir(context, folderKey), name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            dest
        } catch (_: Exception) { null }
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) { null }
    }

    // ------------------------------------------------------------------
    // Phase 9: nội dung đã tải thật trong mods/, resourcepacks/,
    // shaderpacks/ (các hàm thuần theo File ở dưới không chạm Android API
    // để unit test JVM dùng thư mục tạm được). Quy ước bật/tắt theo đúng
    // Zalith (`LocalMod.DISABLED_MOD_SUFFIX = ".disabled"`): mod
    // `x.jar` <-> `x.jar.disabled`, pack `x.zip` <-> `x.zip.disabled`.
    // Game/loader chỉ nạp đuôi .jar/.zip nên file .disabled tự bị bỏ qua.
    // ------------------------------------------------------------------

    /** Hậu tố đánh dấu file nội dung đang tắt (khớp Zalith `DISABLED_MOD_SUFFIX`). */
    const val DISABLED_SUFFIX: String = ".disabled"

    /** Nhãn loại hiển thị theo tên thư mục nội dung. */
    fun kindLabelForFolder(folderKey: String): String = when (folderKey) {
        "mods" -> "Mod"
        "resourcepacks" -> "Resource pack"
        "shaderpacks" -> "Shader"
        else -> folderKey
    }

    /** File có đang bật không: tên không kết thúc bằng `.disabled`. */
    fun isDownloadedEnabled(file: File): Boolean =
        !file.name.endsWith(DISABLED_SUFFIX, ignoreCase = true)

    /** File đích khi bật/tắt: thêm/bớt đúng một hậu tố `.disabled` ở cuối tên. */
    fun toggledFileFor(file: File): File =
        if (isDownloadedEnabled(file)) {
            File("${file.absolutePath}$DISABLED_SUFFIX")
        } else {
            File(file.absolutePath.dropLast(DISABLED_SUFFIX.length))
        }

    /**
     * Bật/tắt một file nội dung bằng đổi tên trong cùng thư mục.
     * Trả về file sau khi đổi tên; null khi file nguồn không phải file thật,
     * đích đã tồn tại (không ghi đè để tránh mất file đối tác) hoặc đổi tên
     * thất bại. File đã ở đúng trạng thái yêu cầu thì trả nguyên file đó.
     */
    fun setDownloadedEnabled(file: File, enabled: Boolean): File? {
        if (!file.isFile) return null
        if (isDownloadedEnabled(file) == enabled) return file
        val target = toggledFileFor(file)
        if (target.exists()) return null
        return if (file.renameTo(target)) target else null
    }

    /** Đảo trạng thái bật/tắt của một file nội dung; null = không đổi được. */
    fun toggleDownloaded(file: File): File? =
        setDownloadedEnabled(file, enabled = !isDownloadedEnabled(file))

    /** Xoá hẳn một file nội dung (thư mục không xoá qua đường này). */
    fun deleteDownloaded(file: File): Boolean =
        file.isFile && runCatching { file.delete() }.getOrDefault(false)

    /**
     * Liệt kê file nội dung thật ở tầng trên cùng của [dir]: mods chỉ nhận
     * `.jar`/`.jar.disabled`, resourcepacks/shaderpacks chỉ nhận
     * `.zip`/`.zip.disabled`; bỏ qua file tải dở `.part` và thư mục con.
     * Sắp xếp theo tên hiển thị (đã bỏ hậu tố `.disabled`) không phân biệt
     * hoa thường. Thư mục chưa có/không đọc được -> danh sách rỗng, không ném.
     */
    fun listDownloadedContentIn(dir: File, folderKey: String): List<DownloadedContentItem> {
        val files = dir.listFiles() ?: return emptyList()
        val enabledSuffix = when (folderKey) {
            "mods" -> ".jar"
            "resourcepacks", "shaderpacks" -> ".zip"
            else -> return emptyList()
        }
        return files
            .filter { file ->
                file.isFile &&
                    !file.name.endsWith(".part", ignoreCase = true) &&
                    (file.name.endsWith(enabledSuffix, ignoreCase = true) ||
                        file.name.endsWith("$enabledSuffix$DISABLED_SUFFIX", ignoreCase = true))
            }
            .map { file ->
                val enabled = isDownloadedEnabled(file)
                DownloadedContentItem(
                    file = file,
                    folderKey = folderKey,
                    kindLabel = kindLabelForFolder(folderKey),
                    displayName = if (enabled) file.name else toggledFileFor(file).name,
                    sizeBytes = file.length(),
                    enabled = enabled
                )
            }
            .sortedBy { it.displayName.lowercase() }
    }

    /**
     * Liệt kê toàn bộ nội dung đã tải trong `<root>/mods`,
     * `<root>/resourcepacks`, `<root>/shaderpacks` (root thường là
     * `AppFileManager.dir(context, ...)` dùng chung: `context.filesDir`).
     * Thứ tự: mods, resourcepacks, shaderpacks; trong từng thư mục theo tên.
     */
    fun listDownloadedContent(root: File): List<DownloadedContentItem> =
        listOf("mods", "resourcepacks", "shaderpacks").flatMap { folderKey ->
            listDownloadedContentIn(File(root, folderKey), folderKey)
        }

    // ------------------------------------------------------------------
    // Phase 11: thư mục phiên bản đã cài thật trong versions/
    // (`<versionsDir>/<versionId>/`, gồm cả thư mục loader
    // fabric-loader-.../neoforge-... Biến thể thuần theo File để unit
    // test JVM dùng thư mục tạm được (không chạm Android API), giống
    // Phase 9. Khác Zalith gốc (`VersionsManager.loadVersion` chỉ công
    // nhận thư mục có `<id>.json` parse được là phiên bản hợp lệ):
    // Ellen liệt kê MỌI thư mục con trực tiếp để người dùng thấy cả
    // thư mục tải dở/thiếu file mà xoá dọn, rồi nhận diện loại theo
    // tên thư mục + sự hiện diện của `<id>.jar` như dưới đây.
    // ------------------------------------------------------------------

    /**
     * Danh sách id phiên bản Mojang phổ biến để nhận diện vanilla khi
     * thư mục chưa kịp có `<id>.jar` (vd đang tải dở chỉ mới có json).
     */
    val COMMON_VERSION_IDS: Set<String> = setOf(
        "1.21.5", "1.21.4", "1.21.3", "1.21.2", "1.21.1", "1.21",
        "1.20.6", "1.20.5", "1.20.4", "1.20.3", "1.20.2", "1.20.1", "1.20",
        "1.19.4", "1.19.3", "1.19.2", "1.19.1", "1.19",
        "1.18.2", "1.18.1", "1.18",
        "1.17.1", "1.17",
        "1.16.5", "1.16.4", "1.16.3", "1.16.2", "1.16.1", "1.16",
        "1.15.2", "1.15.1", "1.15",
        "1.14.4", "1.14.3", "1.14.2", "1.14.1", "1.14",
        "1.13.2", "1.13.1", "1.13",
        "1.12.2", "1.12.1", "1.12",
        "1.11.2", "1.11.1", "1.11",
        "1.10.2", "1.10.1", "1.10",
        "1.9.4", "1.9.3", "1.9.2", "1.9.1", "1.9",
        "1.8.9", "1.8.8", "1.8.7", "1.8.6", "1.8.5", "1.8.4", "1.8.3",
        "1.8.2", "1.8.1", "1.8",
        "1.7.10", "1.7.9", "1.7.2"
    )

    /**
     * Nhận diện loại thư mục phiên bản từ tên thư mục (theo đúng quy
     * ước Phase 4/5: `fabric-loader-<ver>-<mc>`, `quilt-loader-<ver>-<mc>`,
     * `forge-<ver>`, `neoforge-<ver>` — tiền tố loader thắng trước rồi
     * mới xét vanilla). Còn lại là vanilla khi id thuộc
     * [COMMON_VERSION_IDS] hoặc thư mục có `<id>.jar`; ngược lại là
     * [InstalledVersionKind.UNKNOWN]. Tiền tố loader rỗng sau dấu `-`
     * (vd `forge-` trần) không phải loader thật.
     */
    fun kindForInstalledVersion(versionId: String, hasJar: Boolean): InstalledVersionKind {
        val id = versionId.trim()
        val lower = id.lowercase()
        fun loaderRemainder(prefix: String): String? =
            if (lower.startsWith(prefix)) lower.removePrefix(prefix).takeIf { it.isNotBlank() } else null

        return when {
            loaderRemainder("fabric-loader-") != null -> InstalledVersionKind.FABRIC
            loaderRemainder("quilt-loader-") != null -> InstalledVersionKind.QUILT
            // neoforge- xét trước forge- cho rõ ý (forge- không khớp neoforge-).
            loaderRemainder("neoforge-") != null -> InstalledVersionKind.NEOFORGE
            loaderRemainder("forge-") != null -> InstalledVersionKind.FORGE
            id in COMMON_VERSION_IDS || hasJar -> InstalledVersionKind.VANILLA
            else -> InstalledVersionKind.UNKNOWN
        }
    }

    /**
     * Liệt kê thư mục con trực tiếp của [versionsDir] (thường là
     * `filesDir/versions`): mỗi mục gồm tên thư mục, có `<id>.jar` /
     * `<id>.json` hay không, tổng dung lượng đệ quy và lần sửa gần
     * nhất (lớn nhất giữa thư mục và file json). File lẻ ở tầng trên
     * cùng và thư mục cháu không thành mục riêng. Thư mục chưa có /
     * không đọc được -> danh sách rỗng, không ném. Sắp xếp theo tên
     * thư mục không phân biệt hoa thường.
     */
    fun listInstalledVersions(versionsDir: File): List<InstalledVersionItem> {
        val entries = versionsDir.listFiles() ?: return emptyList()
        return entries
            .filter { it.isDirectory }
            .map { dir ->
                val jarFile = File(dir, "${dir.name}.jar")
                val jsonFile = File(dir, "${dir.name}.json")
                val hasJar = jarFile.isFile
                val hasJson = jsonFile.isFile
                InstalledVersionItem(
                    versionId = dir.name,
                    dir = dir,
                    hasJar = hasJar,
                    hasJson = hasJson,
                    sizeBytes = sizeOf(dir),
                    lastModified = maxOf(dir.lastModified(), if (hasJson) jsonFile.lastModified() else 0L),
                    kind = kindForInstalledVersion(dir.name, hasJar)
                )
            }
            .sortedBy { it.versionId.lowercase() }
    }

    /**
     * Xoá thư mục phiên bản [versionId] — chỉ thư mục con nằm trực
     * tiếp trong [versionsDir]. Trả về dung lượng đã giải phóng
     * (0 hợp lệ với thư mục rỗng), hoặc null khi bị chặn: tên
     * rỗng/`.`/`..`/chứa dấu phân cách đường dẫn, không phải thư mục
     * con trực tiếp (kể cả symlink trỏ ra ngoài), đích không phải thư
     * mục thật, [versionId] nằm trong [inUseVersionIds] (bản đang
     * dùng / loader đang được hồ sơ ghim — caller tính tập này để
     * chặn được ở tầng thuần và test được), hoặc xoá thất bại.
     * Không bao giờ xoá thư mục ngoài [versionsDir].
     */
    fun deleteInstalledVersionDir(
        versionsDir: File,
        versionId: String,
        inUseVersionIds: Set<String> = emptySet()
    ): Long? {
        val cleanId = versionId.trim()
        if (cleanId.isEmpty() || cleanId == "." || cleanId == ".." ||
            cleanId.contains('/') || cleanId.contains('\\')
        ) {
            return null
        }
        if (inUseVersionIds.any { it.trim() == cleanId }) return null
        val rootCanonical = runCatching { versionsDir.canonicalFile }.getOrNull() ?: return null
        val target = File(rootCanonical, cleanId)
        val targetCanonical = runCatching { target.canonicalFile }.getOrNull() ?: return null
        if (targetCanonical.parentFile != rootCanonical) return null
        if (!target.isDirectory) return null
        val freed = sizeOf(target)
        val deleted = runCatching { target.deleteRecursively() }.getOrDefault(false)
        return if (deleted && !target.exists()) freed else null
    }
}

/**
 * Một file nội dung đã tải thật trên máy (Phase 9, màn Tải nội dung → Đã tải).
 * [displayName] là tên file khi đang bật (đã bỏ hậu tố `.disabled` nếu tắt);
 * [folderKey] là `mods`/`resourcepacks`/`shaderpacks`; [enabled] false khi
 * tên file kết thúc bằng `.disabled`.
 */
data class DownloadedContentItem(
    val file: File,
    val folderKey: String,
    val kindLabel: String,
    val displayName: String,
    val sizeBytes: Long,
    val enabled: Boolean
)

/** Loại thư mục phiên bản trong `versions/` (Phase 11), nhận diện từ tên thư mục + `<id>.jar`. */
enum class InstalledVersionKind(val label: String) {
    VANILLA("Vanilla"),
    FABRIC("Fabric"),
    QUILT("Quilt"),
    FORGE("Forge"),
    NEOFORGE("NeoForge"),
    UNKNOWN("Khác")
}

/**
 * Một thư mục phiên bản thật trên máy (Phase 11): [versionId] là tên
 * thư mục con trong `versions/`, [kind] suy từ tên + [hasJar],
 * [sizeBytes] là tổng dung lượng đệ quy, [lastModified] là lần sửa
 * gần nhất giữa thư mục và `<id>.json` (ms epoch).
 */
data class InstalledVersionItem(
    val versionId: String,
    val dir: File,
    val hasJar: Boolean,
    val hasJson: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val kind: InstalledVersionKind
)
