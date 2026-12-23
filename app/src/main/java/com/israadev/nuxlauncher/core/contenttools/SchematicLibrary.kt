package com.israadev.nuxlauncher.core.contenttools

import com.israadev.nuxlauncher.core.instance.InstanceFolders
import com.israadev.nuxlauncher.core.utils.SafePaths
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

/** Satu berkas schematic di folder `schematics/`. */
data class SchematicEntry(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long
)

/** Hasil satu operasi schematic; [Failed] membawa pesan yang aman ditampilkan ke pengguna. */
sealed interface SchematicResult {
    data class Imported(val entry: SchematicEntry) : SchematicResult
    data class Renamed(val entry: SchematicEntry) : SchematicResult
    data class Deleted(val name: String) : SchematicResult
    data class Failed(val message: String) : SchematicResult
}

/**
 * Isi folder `schematics/` satu instance Minecraft: impor, daftar, ganti nama, dan hapus.
 *
 * Murni berkas (tanpa Android) supaya bisa diuji di JVM; UI memberi folder instance lewat
 * `InstanceManager.getInstanceGameDir(context, instance)`. Aturannya:
 * - Hanya `.schem`, `.litematic`, dan `.schematic` yang diterima; nama dari luar dibersihkan
 *   (tanpa folder, tanpa karakter terlarang) dan tidak pernah bisa keluar dari folder tujuan.
 * - Ukuran satu berkas dibatasi [MAX_BYTES]; impor besar ditolak sebelum disalin.
 * - Nama yang sudah dipakai tidak pernah ditimpa: berkas baru mendapat akhiran `_2`, `_3`, dst.
 * - Salinan ditulis ke berkas sementara lalu di-rename, jadi impor yang gagal tidak meninggalkan
 *   berkas setengah jadi.
 */
object SchematicLibrary {
    const val DIR_NAME = "schematics"
    const val MAX_BYTES = 256L * 1024L * 1024L
    val EXTENSIONS = setOf("schem", "litematic", "schematic")

    const val MSG_UNSUPPORTED = "Format tidak didukung. Pilih berkas .schem, .litematic, atau .schematic."
    const val MSG_TOO_BIG = "Berkas schematic terlalu besar (maksimal 256 MB)."
    const val MSG_EMPTY = "Berkas schematic kosong."
    const val MSG_EXISTS = "Nama itu sudah dipakai."
    const val MSG_FAILED = "Operasi schematic gagal."
    const val MSG_UNSAFE = "Nama berkas tidak aman."

    /** Ekstensi (huruf kecil) bila didukung, selain itu null. */
    fun extensionOf(name: String?): String? {
        val raw = name?.trim() ?: return null
        val ext = raw.substringAfterLast('.', "").lowercase()
        return ext.takeIf { it in EXTENSIONS }
    }

    fun isSupported(name: String?): Boolean = extensionOf(name) != null

    /** Nama impor yang aman: hanya nama berkas, karakter terlarang dibuang, ekstensi harus didukung. */
    fun safeImportName(raw: String?): String? {
        if (raw.isNullOrBlank() || !isSupported(raw)) return null
        val cleaned = SafePaths.fileName(raw)
        return cleaned.takeIf { isSupported(it) }
    }

    /** Nama ketat untuk ganti nama: tanpa folder, tanpa karakter terlarang, ekstensi didukung. */
    fun strictName(raw: String?): String? {
        val name = raw?.trim() ?: return null
        if (!ContentFiles.isPlainName(name)) return null
        if (!isSupported(name)) return null
        val cleaned = SafePaths.fileName(name)
        return cleaned.takeIf { it == name }
    }

    /** Daftar schematic di [dir], urut nama. Folder yang belum ada menghasilkan daftar kosong. */
    fun list(dir: File): List<SchematicEntry> {
        val files = dir.listFiles() ?: return emptyList()
        return files
            .filter { it.isFile && isSupported(it.name) }
            .map { SchematicEntry(it.name, it.length(), it.lastModified()) }
            .sortedBy { it.name.lowercase() }
    }

    /** Menyalin [source] ke [dir] dengan nama aman. */
    fun import(dir: File, source: File, rawName: String = source.name): SchematicResult {
        val name = safeImportName(rawName) ?: return SchematicResult.Failed(MSG_UNSUPPORTED)
        if (!source.isFile) return SchematicResult.Failed(MSG_FAILED)
        val size = source.length()
        if (size <= 0L) return SchematicResult.Failed(MSG_EMPTY)
        if (size > MAX_BYTES) return SchematicResult.Failed(MSG_TOO_BIG)
        if (!dir.exists() && !dir.mkdirs()) return SchematicResult.Failed(MSG_FAILED)
        val target = uniqueTarget(dir, name) ?: return SchematicResult.Failed(MSG_UNSAFE)
        val part = File(dir, ".import-${UUID.randomUUID()}.part")
        return try {
            source.inputStream().use { input ->
                FileOutputStream(part).use { out -> input.copyTo(out) }
            }
            if (!ContentFiles.moveNoReplace(part, target)) {
                part.delete()
                return SchematicResult.Failed(MSG_EXISTS)
            }
            SchematicResult.Imported(entryOf(target))
        } catch (_: Exception) {
            part.delete()
            SchematicResult.Failed(MSG_FAILED)
        }
    }

    /** Menyalin aliran dari pemilih berkas (content://) ke [dir], paling banyak [maxBytes]. */
    fun importStream(
        dir: File,
        input: InputStream,
        rawName: String,
        maxBytes: Long = MAX_BYTES
    ): SchematicResult {
        val name = safeImportName(rawName) ?: return SchematicResult.Failed(MSG_UNSUPPORTED)
        if (!dir.exists() && !dir.mkdirs()) return SchematicResult.Failed(MSG_FAILED)
        val temp = File(dir, ".import-${UUID.randomUUID()}.tmp")
        val copied = try {
            ContentFiles.copyCapped(input, temp, maxBytes.coerceAtMost(MAX_BYTES))
        } catch (_: Exception) {
            temp.delete()
            return SchematicResult.Failed(MSG_FAILED)
        }
        if (copied == null) {
            temp.delete()
            return SchematicResult.Failed(MSG_TOO_BIG)
        }
        if (copied <= 0L) {
            temp.delete()
            return SchematicResult.Failed(MSG_EMPTY)
        }
        val target = uniqueTarget(dir, name) ?: run {
            temp.delete()
            return SchematicResult.Failed(MSG_UNSAFE)
        }
        return if (ContentFiles.moveNoReplace(temp, target)) {
            SchematicResult.Imported(entryOf(target))
        } else {
            temp.delete()
            SchematicResult.Failed(MSG_FAILED)
        }
    }

    /** Mengganti nama satu berkas di [dir]; tidak pernah menimpa berkas lain. */
    fun rename(dir: File, oldName: String, newName: String): SchematicResult {
        val source = existingFile(dir, oldName) ?: return SchematicResult.Failed(MSG_UNSAFE)
        val name = strictName(newName) ?: return SchematicResult.Failed(MSG_UNSUPPORTED)
        if (name == source.name) return SchematicResult.Renamed(entryOf(source))
        val target = ContentFiles.child(dir, name) ?: return SchematicResult.Failed(MSG_UNSAFE)
        if (target.exists()) return SchematicResult.Failed(MSG_EXISTS)
        val ok = try {
            if (source.renameTo(target)) {
                true
            } else {
                source.copyTo(target, overwrite = false)
                source.delete()
            }
        } catch (_: Exception) {
            false
        }
        return if (ok) SchematicResult.Renamed(entryOf(target)) else SchematicResult.Failed(MSG_FAILED)
    }

    /** Menghapus satu berkas schematic di [dir]. Hanya berkas dengan ekstensi yang didukung. */
    fun delete(dir: File, name: String): SchematicResult {
        val file = existingFile(dir, name) ?: return SchematicResult.Failed(MSG_UNSAFE)
        return if (file.delete()) SchematicResult.Deleted(file.name) else SchematicResult.Failed(MSG_FAILED)
    }

    /**
     * Berkas yang boleh dibagikan lewat FileProvider, atau null bila nama tidak aman/bukan schematic.
     * Dipanggil UI sebelum membuat Intent ACTION_SEND.
     */
    fun shareFile(dir: File, name: String): File? = existingFile(dir, name)

    /**
     * Berkas yang benar-benar ada dan aman: anak langsung [dir], berkas biasa (bukan folder atau
     * symlink), ekstensi didukung.
     */
    private fun existingFile(dir: File, name: String?): File? {
        val target = ContentFiles.child(dir, name) ?: return null
        if (!isSupported(target.name)) return null
        if (!target.isFile) return null
        if (java.nio.file.Files.isSymbolicLink(target.toPath())) return null
        return target
    }

    private fun entryOf(file: File) = SchematicEntry(file.name, file.length(), file.lastModified())

    /** Nama unik dengan ekstensi tetap di belakang: "rumah.schem" -> "rumah_2.schem" bila sudah ada. */
    private fun uniqueTarget(dir: File, name: String): File? {
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        val taken = (dir.list() ?: emptyArray()).map { it.substringBeforeLast('.', it).lowercase() }.toSet()
        val unique = InstanceFolders.unique(stem, taken)
        return ContentFiles.child(dir, unique + ext)
    }
}
