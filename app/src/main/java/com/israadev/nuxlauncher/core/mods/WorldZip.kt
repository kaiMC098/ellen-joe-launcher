package com.israadev.nuxlauncher.core.mods

import java.io.File
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Menulis isi satu folder world menjadi arsip zip dengan satu folder akar bernama sama dengan
 * world-nya (`NamaWorld/level.dat`, `NamaWorld/region/...`).
 *
 * Dipakai ekspor world ([WorldExporter]) dan cadangan wajib sebelum pembersihan chunk
 * (`core.contenttools.ChunkCleanup`): satu cara menulis, jadi arsip cadangan selalu berbentuk
 * sama dengan world hasil ekspor dan bisa diimpor kembali lewat tab World.
 *
 * Murni berkas (tanpa Android), sehingga bisa diuji di JVM. `session.lock` dilewati karena itu
 * kunci sesi game, bukan data world. [out] tidak ditutup; pemanggil yang memilikinya.
 */
object WorldZip {
    const val BUFFER_BYTES = 64 * 1024
    const val MAX_DEPTH = 16

    /** Menulis [worldDir] ke [out]; mengembalikan jumlah berkas yang dimasukkan. */
    fun write(worldDir: File, out: OutputStream): Int {
        val zip = ZipOutputStream(out)
        var count = 0
        // Isi region (.mca) sudah terkompresi di dalamnya, jadi kompresi paling cepat sudah cukup
        zip.setLevel(Deflater.BEST_SPEED)
        val root = worldDir.name
        val buffer = ByteArray(BUFFER_BYTES)
        worldDir.walkTopDown().maxDepth(MAX_DEPTH)
            .filter { it.isFile && it.name != "session.lock" }
            .forEach { file ->
                val rel = file.relativeTo(worldDir).path.replace('\\', '/')
                val entry = ZipEntry("$root/$rel")
                entry.time = file.lastModified()
                zip.putNextEntry(entry)
                file.inputStream().use { input ->
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        zip.write(buffer, 0, n)
                    }
                }
                zip.closeEntry()
                count++
            }
        zip.finish()
        zip.flush()
        return count
    }
}
