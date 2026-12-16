package com.ellenjoe.launcher.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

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
                    kind = kindForInstalledVersion(dir.name, hasJar),
                    // Phase 15: versionsDir thường là <gameHome>/versions nên
                    // gameHome là thư mục cha; instanceName chỉ các hàm đa
                    // gameHome mới biết chắc (hàm một thư mục giữ null = gốc).
                    gameHome = versionsDir.parentFile ?: versionsDir,
                    instanceName = null
                )
            }
            .sortedBy { it.versionId.lowercase() }
    }

    // ------------------------------------------------------------------
    // Phase 15: liệt kê phiên bản từ NHIỀU gameHome (thư mục gốc +
    // các instance cách ly Phase 14). Mỗi mục vẫn liệt kê bằng hàm
    // thuần một thư mục ở trên rồi gắn lại đúng gameHome nguồn + nhãn
    // instance, để delete/rename/copy hiện có (đều nhận versionsDir
    // tường minh) dùng lại nguyên vẹn với item.versionsDir của từng
    // mục — không viết lại logic chặn/validate nào.
    // ------------------------------------------------------------------

    /**
     * Nhãn instance mặc định suy từ đường dẫn: thư mục nằm trực tiếp
     * trong `instances/` (khớp `ZalithMappings.INSTANCES_DIR_NAME` của
     * Phase 14) thì nhãn là tên thư mục instance; còn lại (gốc) là null.
     */
    fun defaultInstanceNameForGameHome(gameHome: File): String? {
        if (gameHome.parentFile?.name != "instances") return null
        return gameHome.name.takeIf { it.isNotBlank() }
    }

    /**
     * Liệt kê mọi phiên bản trong `<gameHome>/versions/` của từng
     * gameHome trong [gameHomes] (thường là thư mục gốc trước, rồi mỗi
     * instance cách ly `instances/<tên>/`): giữ nguyên thứ tự [gameHomes]
     * đã truyền, trong từng gameHome sắp xếp theo tên như
     * [listInstalledVersions]. Mỗi mục được gắn đúng `gameHome` nguồn
     * và `instanceName` do [instanceNameForGameHome] cấp (mặc định suy
     * từ đường dẫn như [defaultInstanceNameForGameHome]; controller
     * truyền tên hồ sơ isolated tương ứng làm nhãn hiển thị).
     * GameHome trùng nhau (cùng canonical — kể cả hai hồ sơ chuẩn hoá
     * về cùng một thư mục instance, hoặc symlink) chỉ liệt kê một lần
     * theo phần tử đầu tiên. GameHome không tồn tại/không có `versions/`
     * được bỏ qua êm như thư mục trống. Các hàm xoá/đổi tên/nhân bản
     * thuần phải gọi với `versionsDir` của đúng gameHome của mục
     * (xem `InstalledVersionItem.versionsDir`).
     */
    fun listInstalledVersionsInGameHomes(
        gameHomes: List<File>,
        instanceNameForGameHome: (File) -> String? = { gameHome -> defaultInstanceNameForGameHome(gameHome) }
    ): List<InstalledVersionItem> {
        val seenCanonical = mutableSetOf<String>()
        val result = mutableListOf<InstalledVersionItem>()
        for (gameHome in gameHomes) {
            val canonical = runCatching { gameHome.canonicalFile.path }
                .getOrElse { gameHome.absolutePath }
            if (!seenCanonical.add(canonical)) continue
            val instanceName = instanceNameForGameHome(gameHome)?.trim()?.takeIf { it.isNotEmpty() }
            for (item in listInstalledVersions(File(gameHome, "versions"))) {
                result.add(item.copy(gameHome = gameHome, instanceName = instanceName))
            }
        }
        return result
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

    // ------------------------------------------------------------------
    // Phase 12: đổi tên / nhân bản thư mục phiên bản đã cài và
    // xuất/nhập hồ sơ dạng zip v1. Mọi hàm ở đây thuần theo File/Stream
    // (không chạm Android API) để test JVM dùng thư mục tạm được, giống
    // Phase 9/11. Tham chiếu Zalith gốc (`VersionsManager.renameVersion`
    // / `copyVersion` trong game/version/installed/): chúng đổi tên thư
    // mục rồi đổi luôn file `<id>.jar`/`<id>.json` bên trong cho khớp
    // tên mới — nhưng Zalith xoá thẳng thư mục đích nếu đã tồn tại,
    // còn Ellen chặn ghi đè (trả false/-1) để không mất bản khác.
    // ------------------------------------------------------------------

    /** Số entry tối đa trong một zip hồ sơ nhập vào (Phase 12). */
    const val MAX_PROFILE_ZIP_ENTRIES: Int = 5000

    /** Tổng dung lượng giải nén tối đa của một zip hồ sơ nhập vào: 2GB. */
    const val MAX_PROFILE_ZIP_EXTRACTED_BYTES: Long = 2L * 1024 * 1024 * 1024

    /**
     * Tên thư mục phiên bản có dùng được không, kèm câu lỗi tiếng Việt
     * để dialog báo ngay: rỗng sau trim, là `.`/`..` hoặc chứa `..`,
     * chứa `/`/`\`, hoặc chứa ký tự điều khiển đều bị chặn. Tên hợp lệ
     * vẫn có thể chứa dấu cách ở giữa, dấu `-`, `_`, `.` đơn lẻ — đủ cho
     * id kiểu `1.21.4`, `fabric-loader-...`, `1.20.1-copy`.
     */
    fun installedVersionIdError(rawId: String): String? {
        val id = rawId.trim()
        return when {
            id.isEmpty() -> "Tên phiên bản trống. Hãy nhập tên mới không có khoảng trắng ở hai đầu."
            id == "." || id.contains("..") ->
                "Tên phiên bản không được là \".\" hay chứa \"..\"."
            id.contains('/') || id.contains('\\') ->
                "Tên phiên bản không được chứa dấu phân cách đường dẫn \"/\" hay \"\\\"."
            id.any { it.isISOControl() } ->
                "Tên phiên bản chứa ký tự điều khiển không in được."
            else -> null
        }
    }

    /** Tên thư mục phiên bản có dùng được không (xem [installedVersionIdError]). */
    fun isValidInstalledVersionId(rawId: String): Boolean =
        installedVersionIdError(rawId) == null

    /**
     * File con trực tiếp của [rootCanonical] mang tên [id], hoặc null
     * khi canonical của đích không nằm trực tiếp dưới canonical của
     * thư mục gốc (kể cả symlink trỏ ra ngoài — chặn kiểu Phase 11).
     */
    private fun directChildOf(rootCanonical: File, id: String): File? {
        val target = File(rootCanonical, id)
        val targetCanonical = runCatching { target.canonicalFile }.getOrNull() ?: return null
        if (targetCanonical.parentFile != rootCanonical) return null
        return target
    }

    /**
     * Đổi tên thư mục phiên bản [oldId] trong [versionsDir] thành
     * [newId] và đổi luôn file con `<oldId>.jar`/`<oldId>.json` thành
     * `<newId>.jar`/`<newId>.json` nếu có (giữ nguyên các file còn lại,
     * không sửa nội dung json — đúng cách `renameVersion` của Zalith).
     * Chỉ thư mục con nằm trực tiếp trong [versionsDir] được đụng.
     * Trả false khi bị chặn: [oldId]/[newId] không hợp lệ (xem
     * [installedVersionIdError]), trùng tên nhau, thư mục đích đã tồn
     * tại (không ghi đè như Zalith), [oldId] thuộc [inUseIds] (bản
     * đang dùng / loader đang được ghim — caller tính tập này như
     * Phase 11), nguồn không phải thư mục thật, hoặc đổi tên thất bại.
     */
    fun renameInstalledVersion(
        versionsDir: File,
        oldId: String,
        newId: String,
        inUseIds: Set<String> = emptySet()
    ): Boolean {
        val old = oldId.trim()
        val new = newId.trim()
        if (installedVersionIdError(old) != null || installedVersionIdError(new) != null) return false
        if (old == new) return false
        if (inUseIds.any { it.trim() == old }) return false
        val rootCanonical = runCatching { versionsDir.canonicalFile }.getOrNull() ?: return false
        val source = directChildOf(rootCanonical, old) ?: return false
        val dest = directChildOf(rootCanonical, new) ?: return false
        if (!source.isDirectory) return false
        if (dest.exists()) return false
        if (!runCatching { source.renameTo(dest) }.getOrDefault(false)) return false
        for (ext in listOf("jar", "json")) {
            val child = File(dest, "$old.$ext")
            val renamed = File(dest, "$new.$ext")
            if (child.isFile && !renamed.exists()) {
                runCatching { child.renameTo(renamed) }
            }
        }
        return true
    }

    /**
     * Nhân bản đệ quy thư mục phiên bản [srcId] trong [versionsDir]
     * thành thư mục mới [newId] (cùng thư mục cha), bỏ qua file tải dở
     * `.part`. File con tầng trên cùng `<srcId>.jar`/`<srcId>.json`
     * được chép thành `<newId>.jar`/`<newId>.json` như
     * `copyVersion(copyAllFile = true)` của Zalith; các file cháu khác
     * giữ nguyên tên/đường dẫn tương đối. Trả tổng số byte đã chép
     * (0 hợp lệ với thư mục nguồn rỗng), hoặc -1 khi bị chặn/thất
     * bại: tên không hợp lệ, nguồn = đích, đích đã tồn tại, nguồn
     * không phải thư mục thật, hoặc chép lỗi giữa chừng (thư mục đích
     * chép dở được dọn đi để không để lại bản hỏng một nửa).
     */
    fun copyInstalledVersion(versionsDir: File, srcId: String, newId: String): Long {
        val src = srcId.trim()
        val new = newId.trim()
        if (installedVersionIdError(src) != null || installedVersionIdError(new) != null) return -1L
        if (src == new) return -1L
        val rootCanonical = runCatching { versionsDir.canonicalFile }.getOrNull() ?: return -1L
        val source = directChildOf(rootCanonical, src) ?: return -1L
        val dest = directChildOf(rootCanonical, new) ?: return -1L
        if (!source.isDirectory) return -1L
        if (dest.exists()) return -1L
        if (!runCatching { dest.mkdirs() }.getOrDefault(false)) return -1L
        var copied = 0L
        return try {
            source.walkTopDown().forEach { entry ->
                if (entry == source) return@forEach
                val relPath = entry.relativeTo(source).invariantSeparatorsPath
                val destRel = when (relPath) {
                    "$src.jar" -> "$new.jar"
                    "$src.json" -> "$new.json"
                    else -> relPath
                }
                val target = File(dest, destRel)
                if (entry.isDirectory) {
                    target.mkdirs()
                } else if (entry.isFile && !entry.name.endsWith(".part", ignoreCase = true)) {
                    target.parentFile?.mkdirs()
                    entry.inputStream().use { input ->
                        target.outputStream().use { out -> copied += input.copyTo(out) }
                    }
                }
            }
            copied
        } catch (_: Exception) {
            runCatching { dest.deleteRecursively() }
            -1L
        }
    }

    /** Đếm byte thật ghi xuống stream đích để zip trả đúng tổng byte đã ghi. */
    private class CountingOutputStream(private val delegate: OutputStream) : OutputStream() {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            delegate.write(b)
            count += 1
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            count += len
        }

        override fun flush() = delegate.flush()
        override fun close() = delegate.close()
    }

    /**
     * Xuất một hồ sơ thành zip định dạng v1 (Phase 12) ghi vào [output]:
     * `profile.json` (xem `encodeProfileExportJson` ở Models.kt),
     * `README.txt` ngắn nói rõ mods/resourcepacks/shaders dùng chung ở
     * thư mục gốc của app nên không nằm trong zip, và `version/` chứa
     * toàn bộ `versions/<profile.version>/` nếu thư mục đó tồn tại trên
     * máy lúc xuất (kèm entry thư mục, sắp xếp theo đường dẫn tương
     * đối). Trả tổng số byte đã ghi xuống [output] sau khi nén. Đóng
     * `ZipOutputStream` (và luôn stream đích) trước khi trả — caller
     * không được ghi tiếp lên [output] sau khi gọi hàm này.
     */
    fun exportProfileZip(profile: PlayerProfile, versionsDir: File, output: OutputStream): Long {
        val counting = CountingOutputStream(output)
        ZipOutputStream(counting).use { zip ->
            zip.putNextEntry(ZipEntry("profile.json"))
            zip.write(encodeProfileExportJson(profile).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val readme = "Ellen Joe Launcher — hồ sơ xuất theo định dạng ellen-profile v1.\n" +
                "Gói này gồm profile.json và thư mục version/ (bản game của hồ sơ, nếu có lúc xuất).\n" +
                "Mods, resourcepacks và shaderpacks dùng chung ở thư mục gốc của app nên KHÔNG nằm trong zip này;\n" +
                "khi nhập hồ sơ trên máy khác, hãy tự cài lại các nội dung đó rồi mới chơi.\n"
            zip.putNextEntry(ZipEntry("README.txt"))
            zip.write(readme.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            val versionId = profile.version.trim()
            if (installedVersionIdError(versionId) == null) {
                val rootCanonical = runCatching { versionsDir.canonicalFile }.getOrNull()
                val source = rootCanonical?.let { directChildOf(it, versionId) }
                if (source != null && source.isDirectory) {
                    zip.putNextEntry(ZipEntry("version/"))
                    zip.closeEntry()
                    val entries = source.walkTopDown()
                        .filter { it != source }
                        .sortedBy { it.relativeTo(source).invariantSeparatorsPath }
                    for (entry in entries) {
                        val rel = entry.relativeTo(source).invariantSeparatorsPath
                        val entryName = "version/$versionId/$rel" + if (entry.isDirectory) "/" else ""
                        zip.putNextEntry(ZipEntry(entryName))
                        if (entry.isFile) {
                            entry.inputStream().use { input -> input.copyTo(zip) }
                        }
                        zip.closeEntry()
                    }
                }
            }
        }
        return counting.count
    }

    /**
     * Nhập zip hồ sơ v1 từ [input] (Phase 12), giải nén an toàn vào
     * thư mục tạm nằm ngay trong [versionsDir] rồi mới chuyển thư mục
     * phiên bản đích vào chỗ thật — hỏng/gian lận ở bất kỳ khâu nào
     * cũng không để lại file rác hay ghi đè bản có sẵn:
     * - chặn zip-slip: tên entry rỗng, tuyệt đối (`/…`, `C:/…`),
     *   chứa đoạn `..`, segment rỗng, chứa `\` (dấu phân cách kiểu
     *   Windows), và kiểm tra canonical của file đích luôn nằm trong
     *   thư mục tạm giải nén;
     * - chỉ chấp nhận `profile.json`, `README.txt` (đọc bỏ qua, cho
     *   đúng gói do [exportProfileZip] sinh) và các entry dưới `version/`; entry
     *   lạ/trùng tên/khác loại (thư mục đóng vai file) -> từ chối cả gói;
     * - giới hạn 5000 entry và tổng dung lượng giải nén 2GB
     *   ([MAX_PROFILE_ZIP_ENTRIES]/[MAX_PROFILE_ZIP_EXTRACTED_BYTES]);
     * - `profile.json` phải decode được bằng `decodeProfileExportJson`
     *   và `profile.version` phải là tên thư mục hợp lệ (chặn version
     *   kiểu `../…`); nếu zip có entry dưới `version/` thì dưới đó phải
     *   có đúng một thư mục con, và thư mục đích
     *   `versions/<profile.version>` đã tồn tại -> từ chối, không ghi đè.
     *   Zip chỉ có `profile.json` (+ README) thì không đụng thư mục
     *   phiên bản nào. Trả hồ sơ đã decode, hoặc null khi bị chặn/hỏng.
     */
    fun importProfileZip(input: InputStream, versionsDir: File): PlayerProfile? {
        if (!versionsDir.exists()) versionsDir.mkdirs()
        val rootCanonical = runCatching { versionsDir.canonicalFile }.getOrNull() ?: return null
        if (!rootCanonical.isDirectory) return null
        val staging = File(rootCanonical, ".ellen-profile-import-${UUID.randomUUID()}")
        if (!staging.mkdirs()) return null
        var movedVersionDir: File? = null
        try {
            val stagingCanonical = staging.canonicalFile
            val stagingPath = stagingCanonical.path
            fun insideStaging(target: File): File? {
                val canonical = runCatching { target.canonicalFile }.getOrNull() ?: return null
                if (canonical.path != stagingPath &&
                    !canonical.path.startsWith(stagingPath + File.separator)
                ) {
                    return null
                }
                return canonical
            }

            var entryCount = 0
            var extractedBytes = 0L
            var sawProfileJson = false
            var sawVersionContent = false
            val seenNames = mutableSetOf<String>()
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_PROFILE_ZIP_ENTRIES) return null
                    val rawName = entry.name
                    if (rawName.isEmpty() || rawName.contains('\\')) return null
                    var name = rawName
                    while (name.startsWith("./")) name = name.removePrefix("./")
                    if (name.isEmpty() || name.startsWith("/") || name.contains("://") ||
                        (name.length >= 2 && name[1] == ':')
                    ) {
                        return null
                    }
                    val isDirectoryEntry = entry.isDirectory || name.endsWith("/")
                    val cleanName = name.trimEnd('/')
                    if (cleanName.isEmpty()) return null
                    val segments = cleanName.split('/')
                    if (segments.any { it.isEmpty() || it == ".." }) return null
                    val isProfileJson = cleanName == "profile.json"
                    val isReadme = cleanName == "README.txt"
                    val isVersionRoot = cleanName == "version"
                    val isVersionPath = cleanName.startsWith("version/")
                    if (!isProfileJson && !isReadme && !isVersionRoot && !isVersionPath) return null
                    if ((isProfileJson || isReadme) && isDirectoryEntry) return null
                    if (isVersionRoot && !isDirectoryEntry) return null
                    if (!seenNames.add(cleanName)) return null

                    if (isDirectoryEntry) {
                        val dirTarget = insideStaging(File(staging, cleanName)) ?: return null
                        if (!dirTarget.mkdirs() && !dirTarget.isDirectory) return null
                        if (isVersionPath) sawVersionContent = true
                    } else if (isReadme) {
                        val buffer = ByteArray(8192)
                        while (true) {
                            val n = zip.read(buffer)
                            if (n <= 0) break
                            extractedBytes += n
                            if (extractedBytes > MAX_PROFILE_ZIP_EXTRACTED_BYTES) return null
                        }
                    } else {
                        val target = insideStaging(File(staging, cleanName)) ?: return null
                        target.parentFile?.mkdirs()
                        val buffer = ByteArray(8192)
                        target.outputStream().use { out ->
                            while (true) {
                                val n = zip.read(buffer)
                                if (n <= 0) break
                                extractedBytes += n
                                if (extractedBytes > MAX_PROFILE_ZIP_EXTRACTED_BYTES) return null
                                out.write(buffer, 0, n)
                            }
                        }
                        if (isProfileJson) sawProfileJson = true
                        if (isVersionPath) sawVersionContent = true
                    }
                    entry = zip.nextEntry
                }
            }
            if (!sawProfileJson) return null
            val rawProfile = File(staging, "profile.json").readText(Charsets.UTF_8)
            val profile = decodeProfileExportJson(rawProfile) ?: return null
            val versionId = profile.version.trim()
            if (installedVersionIdError(versionId) != null) return null
            if (sawVersionContent) {
                val stagedVersionRoot = File(staging, "version")
                val children = stagedVersionRoot.listFiles()?.toList().orEmpty()
                if (!stagedVersionRoot.isDirectory || children.size != 1 || !children[0].isDirectory) {
                    return null
                }
                val dest = File(rootCanonical, versionId)
                if (dest.exists()) return null
                if (!children[0].renameTo(dest)) return null
                movedVersionDir = dest
            }
            return profile
        } catch (_: Exception) {
            runCatching { movedVersionDir?.deleteRecursively() }
            return null
        } finally {
            runCatching { staging.deleteRecursively() }
        }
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
 *
 * Phase 15: [gameHome] là thư mục game chứa `versions/` của mục này
 * (thư mục gốc của app, hoặc `instances/<tên>/` của hồ sơ cách ly) và
 * [instanceName] là nhãn nguồn hiển thị — tên hồ sơ isolated (controller
 * cấp) hoặc tên thư mục instance (hàm thuần suy từ đường dẫn); null/rỗng
 * nghĩa là thư mục gốc. Hai mặc định ở cuối giữ các điểm dựng cũ không
 * truyền hai trường này vẫn biên dịch (gameHome mặc định suy từ thư
 * mục cha của thư mục cha của [dir] — tức `<gameHome>/versions/<id>`).
 */
data class InstalledVersionItem(
    val versionId: String,
    val dir: File,
    val hasJar: Boolean,
    val hasJson: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val kind: InstalledVersionKind,
    val gameHome: File = dir.parentFile?.parentFile ?: dir,
    val instanceName: String? = null
) {
    /** Thư mục `versions/` của đúng [gameHome] — truyền thẳng cho delete/rename/copy thuần Phase 11/12. */
    val versionsDir: File
        get() = File(gameHome, "versions")

    /** Nhãn nguồn ngắn cho UI/log: tên instance, hoặc “Thư mục chung” khi ở gốc. */
    val sourceLabel: String
        get() = instanceName?.trim()?.takeIf { it.isNotEmpty() } ?: "Thư mục chung"
}
