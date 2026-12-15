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
}
