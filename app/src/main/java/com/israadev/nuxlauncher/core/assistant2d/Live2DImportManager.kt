package com.israadev.nuxlauncher.core.assistant2d

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

object Live2DImportManager {
    data class ImportResult(val ok: Boolean, val modelPath: String? = null, val message: String = "")

    fun importsRoot(context: Context): File = File(context.filesDir, "live2d_imports").apply { mkdirs() }

    fun listImports(context: Context): List<File> {
        val root = importsRoot(context)
        return root.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    /**
     * Import a .zip Live2D package into filesDir/live2d_imports/<id>/.
     * Safety: Zip Slip protection via canonicalPath, size limit, validate model3.json + .moc3 + texture.
     */
    fun importZip(context: Context, uri: Uri, displayName: String?): ImportResult {
        val root = importsRoot(context)
        val id = sanitizeId(displayName ?: "model_${System.currentTimeMillis()}")
        val dest = File(root, id)
        val tmp = File(root, "_tmp_${System.currentTimeMillis()}")
        try {
            if (tmp.exists()) tmp.deleteRecursively()
            tmp.mkdirs()
            val resolver = context.contentResolver
            resolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input.buffered()).use { zis ->
                    var entry = zis.nextEntry
                    var total = 0L
                    val maxBytes = 120L * 1024L * 1024L
                    while (entry != null) {
                        val name = entry.name ?: ""
                        if (name.isNotBlank()) {
                            val out = safeResolve(tmp, name) ?: return ImportResult(false, message = "ZIP không an toàn (Zip Slip).")
                            if (entry.isDirectory) {
                                out.mkdirs()
                            } else {
                                out.parentFile?.mkdirs()
                                FileOutputStream(out).use { fos ->
                                    val buf = ByteArray(8192)
                                    while (true) {
                                        val r = zis.read(buf)
                                        if (r <= 0) break
                                        total += r
                                        if (total > maxBytes) return ImportResult(false, message = "Gói quá lớn (>120MB).")
                                        fos.write(buf, 0, r)
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: return ImportResult(false, message = "Không đọc được tệp ZIP.")

            val modelJson = findModelJson(tmp) ?: return ImportResult(false, message = "Không tìm thấy model3.json hợp lệ.")
            val modelDir = modelJson.parentFile ?: tmp
            if (!hasMoc3(modelDir) && !hasMoc3(tmp)) return ImportResult(false, message = "Thiếu file .moc3.")
            if (!hasTexture(modelDir) && !hasTexture(tmp)) return ImportResult(false, message = "Thiếu texture (.png/.webp).")

            if (dest.exists()) dest.deleteRecursively()
            if (!tmp.renameTo(dest)) {
                tmp.copyRecursively(dest, overwrite = true)
                tmp.deleteRecursively()
            }
            val finalModel = findModelJson(dest) ?: return ImportResult(false, message = "Không tìm thấy model3.json sau khi nhập.")
            val relative = finalModel.relativeTo(dest).invariantSeparatorsPath
            return ImportResult(true, modelPath = relative, message = "Đã nhập model: ${finalModel.name}")
        } catch (t: Throwable) {
            return ImportResult(false, message = "Lỗi nhập gói: ${t.message ?: "unknown"}")
        } finally {
            if (tmp.exists()) tmp.deleteRecursively()
        }
    }

    fun resolveImportedModelFile(context: Context, packageId: String, modelRelativePath: String): File? {
        val root = importsRoot(context)
        val base = File(root, packageId)
        val file = safeResolve(base, modelRelativePath) ?: return null
        return if (file.isFile) file else null
    }

    fun findFirstImportModel(context: Context): Pair<String, String>? {
        val pkg = listImports(context).firstOrNull() ?: return null
        val model = findModelJson(pkg) ?: return null
        return pkg.name to model.relativeTo(pkg).invariantSeparatorsPath
    }

    private fun sanitizeId(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".zip").removeSuffix(".ZIP")
            .lowercase().replace(Regex("[^a-z0-9._-]+"), "_").trim('_')
        return (if (base.isBlank()) "model" else base).take(40) + "_" + (System.currentTimeMillis() % 100000)
    }

    private fun safeResolve(base: File, name: String): File? {
        val out = File(base, name)
        val basePath = base.canonicalPath + File.separator
        val outPath = out.canonicalPath
        return if (outPath == base.canonicalPath || outPath.startsWith(basePath)) out else null
    }

    private fun findModelJson(dir: File): File? {
        if (!dir.exists()) return null
        val direct = dir.listFiles()?.firstOrNull { it.isFile && it.name.endsWith(".model3.json") }
        if (direct != null) return direct
        dir.listFiles()?.filter { it.isDirectory }?.forEach { child ->
            val found = findModelJson(child)
            if (found != null) return found
        }
        return null
    }

    private fun hasMoc3(dir: File): Boolean = dir.walkTopDown().any { it.isFile && it.name.endsWith(".moc3") }
    private fun hasTexture(dir: File): Boolean = dir.walkTopDown().any { it.isFile && (it.name.endsWith(".png", true) || it.name.endsWith(".webp", true)) }
}
