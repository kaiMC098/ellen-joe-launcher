package com.israadev.nuxlauncher.core.mods

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import com.israadev.nuxlauncher.core.instance.InstanceManager
import java.io.BufferedOutputStream
import java.io.File

/**
 * Mengekspor satu world (folder di saves, instance Java maupun mesin Rust) menjadi berkas .zip di lokasi yang
 * dipilih pengguna lewat pemilih berkas Android.
 *
 * Di dalam zip, isinya satu folder bernama sama dengan world-nya (`NamaWorld/level.dat`, `NamaWorld/region/...`), sama
 * seperti arsip world dari tempat lain, jadi bisa diimpor kembali lewat tab World di launcher ini (juga di launcher
 * lain). Hanya `session.lock` yang dilewati: berkas itu kunci sesi game, bukan data world.
 *
 * Ditolak selama game atau pemasangan sedang berjalan, karena berkas world bisa sedang ditulis dan zip-nya bisa jadi
 * campuran dua keadaan yang tidak cocok. Berjalan di thread sendiri (dunia besar bisa lama) dan terus berjalan walau
 * layarnya ditinggalkan; [onResult] dipanggil di thread utama. Bila gagal, berkas setengah jadi dihapus.
 */
object WorldExporter {

    const val MSG_BUSY = "Game atau pemasangan sedang berjalan. Tutup game dulu supaya world tidak berubah saat diekspor."
    const val MSG_MISSING = "Folder world tidak ditemukan."
    const val MSG_FAILED = "Gagal mengekspor world."
    const val MSG_ALREADY = "Masih mengekspor world lain. Tunggu sampai selesai."

    sealed class Result {
        data class Done(val files: Int) : Result()
        data class Failed(val message: String) : Result()
    }

    // Satu ekspor sekaligus
    @Volatile private var running = false

    /** Nama berkas zip yang disarankan di pemilih berkas. */
    fun suggestedFileName(worldName: String): String {
        val base = WorldInstaller.cleanName(worldName).ifBlank { "World" }
        return "$base.zip"
    }

    /** Mengekspor [worldDir] ke [target] (Uri dari pemilih berkas "buat dokumen"). */
    fun export(context: Context, worldDir: File, target: Uri, onResult: (Result) -> Unit) {
        val app = context.applicationContext
        if (running) {
            onResult(Result.Failed(MSG_ALREADY))
            return
        }
        if (!WorldInstaller.isWorldDir(worldDir)) {
            onResult(Result.Failed(MSG_MISSING))
            return
        }
        if (InstanceManager.isBusy(app)) {
            onResult(Result.Failed(MSG_BUSY))
            return
        }
        running = true
        val main = Handler(Looper.getMainLooper())
        Thread({
            val result = try {
                Result.Done(writeZip(app, worldDir, target))
            } catch (_: Throwable) {
                // Berkas tujuan yang setengah jadi tidak berguna: dihapus supaya tidak disangka ekspor yang utuh
                try {
                    DocumentsContract.deleteDocument(app.contentResolver, target)
                } catch (_: Throwable) {
                }
                Result.Failed(MSG_FAILED)
            }
            main.post {
                running = false
                onResult(result)
            }
        }, "amber-world-export").start()
    }

    /** Menulis zip ke [target]; mengembalikan jumlah berkas yang dimasukkan. */
    private fun writeZip(context: Context, worldDir: File, target: Uri): Int {
        val out = context.contentResolver.openOutputStream(target, "w")
            ?: throw java.io.IOException("tidak bisa membuka berkas tujuan")
        BufferedOutputStream(out, WorldZip.BUFFER_BYTES).use { buffered ->
            return WorldZip.write(worldDir, buffered)
        }
    }
}
