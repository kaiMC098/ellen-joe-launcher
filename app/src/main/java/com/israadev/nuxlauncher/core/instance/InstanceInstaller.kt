package com.israadev.nuxlauncher.core.instance

import android.content.Context
import android.widget.Toast
import com.israadev.nuxlauncher.core.download.InstallSession
import com.israadev.nuxlauncher.core.download.MinecraftDownloader
import com.israadev.nuxlauncher.core.launch.GameLauncher
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.modpack.ModpackStaging
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Pemasangan instance (Java + modpack tertunda) yang dipakai bersama oleh Beranda dan pemasangan modpack.
 *
 * Dulunya logika ini hanya ada di DashboardScreen, sehingga modpack yang dipasang dari layar Mod tidak bisa
 * memakai jalur yang sama dan langsung menimpa instance yang sedang dipilih. Sekarang semua pemasangan lewat
 * [InstallSession], memakai Context aplikasi (bukan Activity), dan dapat dilanjutkan lewat tombol UNDUH.
 */
object InstanceInstaller {

    /**
     * Menyiapkan Java, game, loader, lalu isi modpack yang tertunda. Mengembalikan false bila ada pemasangan
     * lain yang sedang berjalan. [onComplete] dipanggil sekali dengan true hanya bila semua tahap berhasil.
     */
    fun install(
        context: Context,
        inst: Instance,
        packFile: java.io.File? = null,
        packName: String = "",
        onComplete: ((Boolean) -> Unit)? = null
    ): Boolean {
        val targetRuntime = JavaRuntimeManager.getRecommendedRuntime(inst.mcVersion)
        val runtimeMessage = "Menyiapkan OpenJDK (${JavaRuntimeManager.getRuntimeDisplayName(targetRuntime)})..."
        val appContext = context.applicationContext
        val started = InstallSession.start(appContext, inst.name, runtimeMessage) {
            fun finish(ok: Boolean) = onComplete?.invoke(ok)
            if (packFile != null) {
                dl.message = "Menyimpan modpack..."
                val saved = withContext(Dispatchers.IO) {
                    runCatching { ModpackStaging.stage(InstanceManager.getInstanceDir(appContext, inst), packFile, packName) }
                }
                if (!isActive) {
                    finish(false)
                    return@start
                }
                if (saved.isFailure) {
                    // Tanpa penanda modpack-nya akan hilang diam-diam: batalkan instance ini seluruhnya
                    InstanceManager.deleteInstance(appContext, inst.id)
                    finish(false)
                    Toast.makeText(
                        appContext,
                        "Gagal menyimpan modpack: ${saved.exceptionOrNull()?.localizedMessage}. Instance dibatalkan.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@start
                }
                dl.message = runtimeMessage
            }

            JavaRuntimeManager.extractRuntime(appContext, targetRuntime) { p, msg ->
                dl.progress = p
                dl.message = msg
            }
            if (!isActive) {
                finish(false)
                return@start
            }

            val res = MinecraftDownloader(appContext).downloadInstance(inst) { p, msg ->
                dl.progress = p
                dl.message = msg
            }
            if (!isActive) {
                finish(false)
                return@start
            }
            if (res.isSuccess) GameLauncher.prewarm(appContext, inst)

            // Game dan loader sudah terpasang; bila ada modpack yang menunggu, pasang isinya sekarang
            val instDir = InstanceManager.getInstanceDir(appContext, inst)
            val waiting = if (res.isSuccess) ModpackStaging.pending(instDir) else null
            val packRes = if (waiting != null) {
                dl.progress = 0f
                dl.message = "Memasang modpack..."
                NuxModManager.installStagedModpack(appContext, inst, waiting) { text, cur, total ->
                    dl.message = text
                    if (total > 0) dl.progress = (cur.toFloat() / total).coerceIn(0f, 1f)
                }
            } else {
                null
            }
            if (!isActive) {
                finish(false)
                return@start
            }

            val packReport = packRes?.getOrNull()
            // Berkas yang gagal maupun yang dilewati (tidak bisa diunduh/path tidak aman) berarti isi modpack
            // belum lengkap. Penanda hanya dihapus bila semuanya terpasang; kalau tidak, UNDUH mengulang dan
            // melengkapi, dan PLAY tetap tertahan.
            val packProblems = packReport?.let { it.failed + it.skipped } ?: 0
            if (packReport != null && packProblems == 0) ModpackStaging.clear(instDir)

            var success = false
            when {
                !res.isSuccess -> InstallSession.reportFailure(
                    "Gagal memasang ${inst.name}", res.exceptionOrNull(), retryInstanceId = inst.id
                )
                packRes == null -> {
                    success = true
                    Toast.makeText(appContext, "Instalasi selesai! Tekan PLAY untuk bermain.", Toast.LENGTH_SHORT).show()
                }
                packRes.isFailure -> Toast.makeText(
                    appContext,
                    "Game terpasang, tapi modpack gagal: ${packRes.exceptionOrNull()?.localizedMessage}. Tekan UNDUH untuk mencoba lagi.",
                    Toast.LENGTH_LONG
                ).show()
                packReport != null && packProblems > 0 -> Toast.makeText(
                    appContext,
                    "$packProblems berkas modpack gagal atau dilewati. Periksa koneksi lalu tekan UNDUH untuk melengkapi.",
                    Toast.LENGTH_LONG
                ).show()
                else -> {
                    success = true
                    Toast.makeText(appContext, "Instalasi selesai! Modpack terpasang. Tekan PLAY untuk bermain.", Toast.LENGTH_LONG).show()
                }
            }
            finish(success)
        }
        // Không dừng keep-alive ở đây: khi đã có pemasangan lain, dịch vụ của họ vẫn cần chạy.
        return started
    }

    private val dl: InstallSession.Progress get() = InstallSession.progress
}
