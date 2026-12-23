package com.israadev.nuxlauncher.core.contenttools

import com.israadev.nuxlauncher.core.utils.SafePaths
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale

/**
 * Helper berkas bersama untuk alat konten (schematic, model YSM, pembersih chunk).
 *
 * Semua fungsi di sini murni `java.io` (tanpa Android), jadi bisa diuji di JVM. Aturan
 * keamanannya satu: berkas yang datang dari luar (pemilih berkas, arsip, isi folder) tidak
 * pernah dipakai sebagai jalur mentah - setiap jalur diperiksa lewat [SafePaths.resolveInside]
 * atau [child] sebelum menyentuh disk.
 */
object ContentFiles {
    const val COPY_BUFFER = 64 * 1024

    /**
     * Anak langsung [parent] bernama tepat [name], atau null bila nama kosong, ".", "..",
     * mengandung pemisah jalur, atau menunjuk keluar dari [parent] (lihat [SafePaths.resolveInside]).
     */
    fun child(parent: File, name: String?): File? {
        val raw = name?.trim() ?: return null
        if (raw.isEmpty() || raw == "." || raw == "..") return null
        if (raw.any { it == '/' || it == '\\' || it == '\u0000' }) return null
        val target = SafePaths.resolveInside(parent, raw) ?: return null
        val base = runCatching { parent.canonicalFile }.getOrNull() ?: return null
        return if (target.parentFile == base) target else null
    }

    /** True bila [name] adalah nama berkas/folder biasa: tidak kosong, bukan "." atau "..", tanpa pemisah jalur. */
    fun isPlainName(name: String?): Boolean {
        val raw = name?.trim() ?: return false
        if (raw.isEmpty() || raw == "." || raw == "..") return false
        return raw.none { it == '/' || it == '\\' || it == '\u0000' }
    }

    /**
     * Menyalin [input] ke [target] lewat berkas `.part`, paling banyak [maxBytes].
     * Mengembalikan jumlah byte yang disalin, atau null bila isinya melebihi batas
     * (berkas sementara dihapus, [target] tidak dibuat).
     */
    fun copyCapped(input: InputStream, target: File, maxBytes: Long): Long? {
        if (maxBytes <= 0L) return null
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        var total = 0L
        var done = false
        try {
            FileOutputStream(part).use { out ->
                val buffer = ByteArray(COPY_BUFFER)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) return null
                    out.write(buffer, 0, n)
                }
                out.flush()
            }
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            done = true
            return total
        } finally {
            if (!done) part.delete()
        }
    }

    /**
     * Memindahkan [source] ke [target] tanpa pernah menimpa: beda dengan `File.renameTo`, yang
     * di Linux menimpa berkas tujuan yang sudah ada. False bila tujuan sudah ada atau gagal.
     */
    fun moveNoReplace(source: File, target: File): Boolean = try {
        java.nio.file.Files.move(source.toPath(), target.toPath())
        true
    } catch (_: Exception) {
        false
    }

    /** Ukuran semua berkas di bawah [dir] (rekursif). Folder kosong dihitung 0. */
    fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        dir.walkTopDown().forEach { if (it.isFile) total += it.length() }
        return total
    }

    /** Jumlah berkas di bawah [dir] (rekursif). */
    fun fileCount(dir: File): Int {
        if (!dir.exists()) return 0
        if (dir.isFile) return 1
        return dir.walkTopDown().count { it.isFile }
    }

    /** Ukuran yang enak dibaca: "512 B", "1.5 KB", "12.3 MB", "1.2 GB". Titik desimal supaya netral bahasa. */
    fun formatSize(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        if (b < 1024L) return "$b B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = b / 1024.0
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        val pattern = if (value >= 100.0) "%.0f %s" else "%.1f %s"
        return String.format(Locale.US, pattern, value, units[index])
    }
}
