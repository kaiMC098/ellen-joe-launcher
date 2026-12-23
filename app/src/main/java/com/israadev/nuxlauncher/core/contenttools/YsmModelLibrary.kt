package com.israadev.nuxlauncher.core.contenttools

import com.israadev.nuxlauncher.core.instance.InstanceFolders
import com.israadev.nuxlauncher.core.utils.SafePaths
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipFile

/** Satu model YSM terpasang di `config/yes_steve_model/custom/`. */
data class YsmModelEntry(
    val name: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val hasManifest: Boolean,
    val lastModified: Long
)

/**
 * Apa yang dilakukan bila nama model sudah ada:
 * - [RENAME] impor sebagai nama baru (`Model_2`, `Model_3`, ...).
 * - [REUSE] pakai model yang sudah ada dan lewati impor (tidak pernah menimpa).
 */
enum class YsmDuplicatePolicy { RENAME, REUSE }

/** Hasil impor model YSM; [Failed] membawa pesan yang aman ditampilkan. */
sealed interface YsmImportResult {
    data class Done(
        val imported: List<String>,
        val reused: List<String>,
        val failed: List<String> = emptyList()
    ) : YsmImportResult

    data class Failed(val message: String) : YsmImportResult
}

/** Galat impor dengan pesan siap tampil (arsip rusak, tidak aman, terlalu besar, bukan model YSM). */
class YsmImportException(message: String) : Exception(message)

/**
 * Model Yes Steve Model di `config/yes_steve_model/custom/` satu instance.
 *
 * Satu model adalah satu folder berisi `ysm.json` (boleh dengan subfolder `models/`,
 * `textures/`, `animations/`, ...). Impor menerima arsip `.zip` atau folder:
 * - Arsip diekstrak ke folder sementara di dalam `custom/`; setiap entri di-resolve dengan
 *   [SafePaths.resolveInside], jadi entri `../` atau absolut ditolak (zip slip) dan tidak ada
 *   berkas yang ditulis di luar folder sementara.
 * - Akar model dicari dari `ysm.json` (kedalaman terbatas); satu arsip boleh berisi beberapa model.
 *   `ysm.json` di akar arsip memakai nama arsip/folder sebagai nama model.
 * - Nama yang bentrok mengikuti [YsmDuplicatePolicy]; model yang sudah ada tidak pernah ditimpa.
 * - Ukuran arsip, total isi yang diekstrak, dan jumlah entri dibatasi supaya arsip "bom" ditolak.
 *
 * Murni berkas (tanpa Android) supaya bisa diuji di JVM.
 */
object YsmModelLibrary {
    const val DIR_RELATIVE = "config/yes_steve_model/custom"
    const val MANIFEST = "ysm.json"

    const val MAX_ARCHIVE_BYTES = 512L * 1024L * 1024L
    const val MAX_EXTRACT_BYTES = 2L * 1024L * 1024L * 1024L
    const val MAX_ENTRIES = 20_000
    const val MAX_MODEL_DEPTH = 3
    const val MAX_NAME_CHARS = 64
    private const val MAX_SOURCE_DEPTH = 24

    const val MSG_NOT_A_MODEL = "Arsip/folder ini bukan model Yes Steve Model (ysm.json tidak ditemukan)."
    const val MSG_TOO_BIG = "Isi model terlalu besar, impor dibatalkan."
    const val MSG_ARCHIVE_TOO_BIG = "Arsip model terlalu besar (maksimal 512 MB), impor dibatalkan."
    const val MSG_TOO_MANY = "Arsip berisi terlalu banyak berkas, impor dibatalkan."
    const val MSG_UNSAFE = "Impor ditolak karena berisi path yang tidak aman."
    const val MSG_EMPTY = "Arsip model kosong."
    const val MSG_FAILED = "Impor model gagal."
    const val MSG_NO_SPACE = "Penyimpanan penuh. Kosongkan ruang lalu coba lagi."

    private const val STAGING_PREFIX = ".ysm-staging-"
    private const val STALE_MS = 24L * 60L * 60L * 1000L
    private const val FREE_SPACE_MARGIN = 32L * 1024L * 1024L

    /** Daftar model (folder berisi `ysm.json` atau tidak) di [customDir], urut nama. */
    fun list(customDir: File): List<YsmModelEntry> {
        val dirs = customDir.listFiles() ?: return emptyList()
        return dirs
            .filter { it.isDirectory && !it.name.startsWith(".") }
            .map { dir ->
                YsmModelEntry(
                    name = dir.name,
                    sizeBytes = ContentFiles.dirSize(dir),
                    fileCount = ContentFiles.fileCount(dir),
                    hasManifest = File(dir, MANIFEST).isFile,
                    lastModified = dir.lastModified()
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    /** Impor satu arsip zip model YSM. [fallbackName] dipakai bila `ysm.json` ada di akar arsip. */
    fun importArchive(
        customDir: File,
        archive: File,
        fallbackName: String = archive.nameWithoutExtension,
        policy: YsmDuplicatePolicy = YsmDuplicatePolicy.RENAME
    ): YsmImportResult {
        if (!archive.isFile) return YsmImportResult.Failed(MSG_FAILED)
        if (archive.length() <= 0L) return YsmImportResult.Failed(MSG_EMPTY)
        if (archive.length() > MAX_ARCHIVE_BYTES) return YsmImportResult.Failed(MSG_ARCHIVE_TOO_BIG)
        if (!hasFreeSpace(customDir, archive.length() * 2)) return YsmImportResult.Failed(MSG_NO_SPACE)
        if (!customDir.exists() && !customDir.mkdirs()) return YsmImportResult.Failed(MSG_FAILED)
        val staging = createStaging(customDir) ?: return YsmImportResult.Failed(MSG_FAILED)
        return try {
            try {
                extractZip(archive, staging)
            } catch (e: YsmImportException) {
                return YsmImportResult.Failed(e.message ?: MSG_FAILED)
            } catch (_: Exception) {
                return YsmImportResult.Failed(MSG_FAILED)
            }
            install(staging, customDir, fallbackName, policy)
        } finally {
            runCatching { staging.deleteRecursively() }
        }
    }

    /**
     * Impor sebuah folder model (hasil pemilih folder Android yang sudah disalin ke folder
     * sementara). Isi folder boleh satu model atau beberapa model bersarang.
     */
    fun importFolder(
        customDir: File,
        sourceDir: File,
        policy: YsmDuplicatePolicy = YsmDuplicatePolicy.RENAME
    ): YsmImportResult {
        if (!sourceDir.isDirectory) return YsmImportResult.Failed(MSG_FAILED)
        if (!hasFreeSpace(customDir, ContentFiles.dirSize(sourceDir) * 2)) return YsmImportResult.Failed(MSG_NO_SPACE)
        if (!customDir.exists() && !customDir.mkdirs()) return YsmImportResult.Failed(MSG_FAILED)
        val staging = createStaging(customDir) ?: return YsmImportResult.Failed(MSG_FAILED)
        return try {
            try {
                copyTreeCapped(sourceDir, staging)
            } catch (e: YsmImportException) {
                return YsmImportResult.Failed(e.message ?: MSG_FAILED)
            } catch (_: Exception) {
                return YsmImportResult.Failed(MSG_FAILED)
            }
            install(staging, customDir, sourceDir.name, policy)
        } finally {
            runCatching { staging.deleteRecursively() }
        }
    }

    /** Hapus satu model (folder) di [customDir]. Hanya anak langsung, bukan symlink. */
    fun delete(customDir: File, name: String): Boolean {
        val target = ContentFiles.child(customDir, name) ?: return false
        if (!target.isDirectory) return false
        if (java.nio.file.Files.isSymbolicLink(target.toPath())) return false
        return runCatching { target.deleteRecursively() }.getOrDefault(false)
    }

    /**
     * Akar model di dalam [root]: setiap folder yang berisi `ysm.json`, tanpa leluhur yang juga
     * akar (model bersarang di dalam model dihitung satu). Urut dari yang paling dangkal.
     */
    fun modelRoots(root: File): List<File> {
        if (!root.isDirectory) return emptyList()
        val found = mutableListOf<File>()
        root.walkTopDown().maxDepth(MAX_MODEL_DEPTH).forEach { file ->
            if (file.isDirectory && File(file, MANIFEST).isFile) found += file
        }
        return found
            .filter { candidate ->
                found.none { other ->
                    other != candidate && candidate.toPath().startsWith(other.toPath())
                }
            }
            .sortedBy { it.path }
    }

    /**
     * Nama akhir untuk model [base] bila [takenLower] sudah dipakai, atau null bila model lama
     * dipakai ulang ([YsmDuplicatePolicy.REUSE]).
     */
    fun resolveModelName(base: String, takenLower: Set<String>, policy: YsmDuplicatePolicy): String? {
        val name = safeModelName(base) ?: return null
        if (name.lowercase() !in takenLower) return name
        return when (policy) {
            YsmDuplicatePolicy.REUSE -> null
            YsmDuplicatePolicy.RENAME -> InstanceFolders.unique(name, takenLower)
        }
    }

    /** Nama folder model yang aman: tanpa jalur, tanpa karakter terlarang, maksimal [MAX_NAME_CHARS]. */
    fun safeModelName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = SafePaths.fileName(raw).take(MAX_NAME_CHARS).trim().trim('.')
        if (cleaned.isEmpty() || !InstanceFolders.isSafe(cleaned)) return null
        return cleaned
    }
    // ---------------------------------------------------------------------
    // Impor
    // ---------------------------------------------------------------------

    private fun createStaging(customDir: File): File? {
        // Sisa impor yang mati di tengah jalan (proses dibunuh) dibersihkan setelah sehari, supaya
        // tidak menumpuk; impor yang sedang berjalan tidak pernah seumur itu.
        val now = System.currentTimeMillis()
        customDir.listFiles()?.forEach { old ->
            if (old.name.startsWith(STAGING_PREFIX) && old.isDirectory && now - old.lastModified() > STALE_MS) {
                runCatching { old.deleteRecursively() }
            }
        }
        val dir = File(customDir, STAGING_PREFIX + UUID.randomUUID())
        return if (dir.mkdirs()) dir else null
    }

    /** Ekstrak [archive] ke [staging]; setiap entri wajib lolos [SafePaths.resolveInside]. */
    private fun extractZip(archive: File, staging: File) {
        var entries = 0
        var total = 0L
        ZipFile(archive).use { zip ->
            val list = zip.entries()
            while (list.hasMoreElements()) {
                val entry = list.nextElement()
                if (++entries > MAX_ENTRIES) throw YsmImportException(MSG_TOO_MANY)
                val raw = entry.name ?: continue
                val name = raw.replace('\\', '/')
                if (name.isBlank()) continue
                if (name.startsWith("__MACOSX/") || name.substringAfterLast('/').equals(".DS_Store", true)) continue
                val out = SafePaths.resolveInside(staging, name) ?: throw YsmImportException(MSG_UNSAFE)
                if (entry.isDirectory || name.endsWith("/")) {
                    if (!out.isDirectory && !out.mkdirs()) throw YsmImportException(MSG_FAILED)
                    continue
                }
                val declared = entry.size
                if (declared > 0 && total + declared > MAX_EXTRACT_BYTES) throw YsmImportException(MSG_TOO_BIG)
                out.parentFile?.mkdirs()
                zip.getInputStream(entry).use { input ->
                    FileOutputStream(out).use { output ->
                        val buffer = ByteArray(ContentFiles.COPY_BUFFER)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            if (total > MAX_EXTRACT_BYTES) throw YsmImportException(MSG_TOO_BIG)
                            output.write(buffer, 0, n)
                        }
                    }
                }
            }
        }
    }

    /** Salin [source] ke [staging] dengan batas ukuran dan jumlah berkas yang sama seperti arsip. */
    private fun copyTreeCapped(source: File, staging: File) {
        var entries = 0
        var total = 0L
        source.walkTopDown().maxDepth(MAX_SOURCE_DEPTH).forEach { file ->
            val rel = file.relativeTo(source).path.replace('\\', '/')
            if (rel.isEmpty()) return@forEach
            if (++entries > MAX_ENTRIES) throw YsmImportException(MSG_TOO_MANY)
            val target = SafePaths.resolveInside(staging, rel) ?: throw YsmImportException(MSG_UNSAFE)
            if (file.isDirectory) {
                if (!target.isDirectory && !target.mkdirs()) throw YsmImportException(MSG_FAILED)
                return@forEach
            }
            if (!file.isFile) return@forEach
            total += file.length()
            if (total > MAX_EXTRACT_BYTES) throw YsmImportException(MSG_TOO_BIG)
            target.parentFile?.mkdirs()
            file.copyTo(target, overwrite = false)
        }
    }

    /**
     * Pindahkan model yang ditemukan di [staging] ke [customDir] sesuai kebijakan duplikat.
     * Tidak pernah menimpa: nama akhir selalu unik atau model lama dipakai ulang.
     */
    private fun install(
        staging: File,
        customDir: File,
        fallbackName: String,
        policy: YsmDuplicatePolicy
    ): YsmImportResult {
        val roots = modelRoots(staging)
        if (roots.isEmpty()) return YsmImportResult.Failed(MSG_NOT_A_MODEL)
        val taken = (customDir.list() ?: emptyArray())
            .filter { File(customDir, it).isDirectory }
            .map { it.lowercase() }
            .toMutableSet()
        val imported = mutableListOf<String>()
        val reused = mutableListOf<String>()
        val failed = mutableListOf<String>()
        for (root in roots) {
            val base = safeModelName(if (root == staging) fallbackName else root.name) ?: continue
            val finalName = resolveModelName(base, taken, policy)
            if (finalName == null) {
                reused += base
                continue
            }
            val target = ContentFiles.child(customDir, finalName) ?: continue
            if (target.exists()) {
                // Nama dicek ulang tepat sebelum memindah: jangan pernah menimpa folder yang ada.
                reused += finalName
                continue
            }
            val ok = try {
                if (root == staging) {
                    // Model tepat di akar arsip: pindahkan isinya, bukan folder sementaranya.
                    if (!target.mkdirs()) {
                        false
                    } else {
                        val children = staging.listFiles() ?: emptyArray()
                        val copied = runCatching {
                            children.forEach { child ->
                                child.copyRecursively(File(target, child.name), overwrite = false)
                            }
                        }.isSuccess
                        if (!copied) {
                            runCatching { target.deleteRecursively() }
                        }
                        copied
                    }
                } else if (root.renameTo(target)) {
                    true
                } else {
                    val copied = runCatching { root.copyRecursively(target, overwrite = false) }.getOrDefault(false)
                    if (copied) root.deleteRecursively()
                    copied
                }
            } catch (_: Exception) {
                false
            }
            if (!ok) {
                runCatching { target.deleteRecursively() }
                failed += finalName
                continue
            }
            taken += finalName.lowercase()
            imported += finalName
        }
        if (imported.isEmpty() && reused.isEmpty()) {
            return if (failed.isEmpty()) YsmImportResult.Failed(MSG_NOT_A_MODEL) else YsmImportResult.Failed(MSG_FAILED)
        }
        return YsmImportResult.Done(imported, reused, failed)
    }

    private fun hasFreeSpace(dir: File, neededBytes: Long): Boolean {
        return try {
            val usable = (if (dir.exists()) dir else dir.parentFile ?: dir).usableSpace
            usable <= 0L || usable >= neededBytes + FREE_SPACE_MARGIN
        } catch (_: Exception) {
            true
        }
    }
}
