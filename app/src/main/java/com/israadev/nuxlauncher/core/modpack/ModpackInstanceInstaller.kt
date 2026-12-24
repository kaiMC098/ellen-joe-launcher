package com.israadev.nuxlauncher.core.modpack

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import com.israadev.nuxlauncher.core.instance.InstanceInstaller
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.instance.resolveInstanceImportName
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.utils.SafePaths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Memasang sebuah modpack ke **instance baru yang khusus**, seperti ZalithLauncher: instance yang sedang dipilih
 * tidak pernah ditimpa. Metadata arsip (nama, versi Minecraft, loader, versi loader) menentukan instance baru;
 * Minecraft + loader dipasang oleh [InstanceInstaller], lalu isi modpack dipasang dari penampung ModpackStaging.
 *
 * Karena pemasangan aslinya berjalan di [InstanceInstaller]/[InstallSession], instance baru dibiarkan dengan
 * penanda modpack yang belum selesai bila proses terputus. Tombol UNDUH di Beranda melanjutkannya, dan game
 * tidak bisa diluncurkan sebelum penanda itu hilang.
 */
object ModpackInstanceInstaller {

    /** Batas ukuran arsip modpack yang disalin (sama dengan batas di layar Buat Instance). */
    private const val MAX_PACK_BYTES = 1024L * 1024L * 1024L

    /**
     * Ukuran modpack yang memicu konfirmasi kuota: di atas ini, pemasangan di jaringan berkuota
     * (data seluler) ditanyakan dulu ke pengguna lewat `confirmMobileData` bila pemanggil menyediakannya.
     */
    const val MOBILE_DATA_CONFIRM_BYTES = 50L * 1024L * 1024L

    /** Jaringan aktif dihitung berkuota (mis. data seluler)? Ragu dianggap tidak, supaya tidak menghalangi. */
    fun isMeteredNetwork(context: Context): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        cm?.isActiveNetworkMetered == true
    } catch (_: Throwable) {
        false
    }

    /**
     * true = boleh lanjut. Pertanyaan hanya muncul untuk pack besar di jaringan berkuota dan bila
     * pemanggil menyediakan [confirmMobileData]; pemanggil lama tanpa parameter itu tetap berjalan.
     */
    private suspend fun allowPackOnMeteredNetwork(
        context: Context,
        bytes: Long,
        confirmMobileData: (suspend () -> Boolean)?
    ): Boolean {
        if (confirmMobileData == null) return true
        if (bytes <= MOBILE_DATA_CONFIRM_BYTES) return true
        if (!isMeteredNetwork(context)) return true
        return confirmMobileData()
    }

    /** Menyalin arsip dari URI ke berkas sementara aplikasi, lalu memasangnya sebagai instance baru. */
    suspend fun installFromUri(
        context: Context,
        uri: Uri,
        displayName: String,
        onProgress: (String, Int, Int) -> Unit = { _, _, _ -> },
        onComplete: (Boolean) -> Unit = {},
        instanceName: String? = null,
        confirmMobileData: (suspend () -> Boolean)? = null
    ): Result<Instance> = withContext(Dispatchers.IO) {
        val name = SafePaths.fileName(displayName)
        val temp = File(context.cacheDir, "modpack-import-${System.currentTimeMillis()}-${UUID.randomUUID()}")
        try {
            onProgress("Menyalin $name...", 0, 0)
            // Sisa ruang diperiksa sambil menyalin: arsip dari aplikasi lain bisa sebesar apa pun.
            val freeBytes = try { context.cacheDir.usableSpace } catch (_: Throwable) { Long.MAX_VALUE }
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output ->
                    // Sumber dari aplikasi lain: batasi ukurannya supaya tidak menghabiskan penyimpanan.
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_PACK_BYTES) {
                            throw java.io.IOException("Berkas modpack terlalu besar (lebih dari 1 GB)")
                        }
                        if (freeBytes != Long.MAX_VALUE && total > freeBytes - 64L * 1024 * 1024) {
                            throw java.io.IOException("Ruang penyimpanan tidak cukup untuk berkas modpack ini")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext Result.failure(java.io.IOException("Gagal membaca berkas modpack"))
            createAndInstall(
                context = context,
                archive = temp,
                displayName = name,
                onProgress = onProgress,
                onComplete = onComplete,
                instanceName = instanceName,
                confirmMobileData = confirmMobileData
            )
        } finally {
            temp.delete()
        }
    }

    /**
     * Membaca metadata [archive], membuat instance baru, menaruh arsip di penampung instance itu, lalu memulai
     * pemasangan game + loader + isi modpack. Hasil sukses berarti **pemasangan telah dimulai**; status
     * akhirnya dikirim lewat [onComplete] (true hanya bila semua tahap selesai).
     */
    suspend fun createAndInstall(
        context: Context,
        archive: File,
        displayName: String,
        onProgress: (String, Int, Int) -> Unit = { _, _, _ -> },
        onComplete: (Boolean) -> Unit = {},
        instanceName: String? = null,
        confirmMobileData: (suspend () -> Boolean)? = null
    ): Result<Instance> = withContext(Dispatchers.IO) {
        try {
            onProgress("Membaca metadata modpack...", 0, 0)
            val info = ModpackReader.read(archive)

            // Pack besar di jaringan berkuota: tanya dulu sebelum instance dibuat, supaya batal tidak
            // meninggalkan instance setengah jadi.
            if (!allowPackOnMeteredNetwork(context, archive.length(), confirmMobileData)) {
                return@withContext Result.failure(
                    IllegalStateException("Pemasangan dibatalkan: tidak diizinkan memakai data seluler untuk modpack besar.")
                )
            }

            val names = InstanceManager.instances.value.map { it.name }.toHashSet()
            val baseName = instanceName?.takeIf { it.isNotBlank() } ?: info.title.ifBlank { displayName }
            val name = resolveInstanceImportName(baseName, names)
            val instance = Instance(
                id = "inst_${UUID.randomUUID().toString().replace("-", "")}",
                name = name,
                mcVersion = info.minecraft,
                loader = info.loader,
                loaderVersion = resolveLoaderVersion(info),
                // Modpack yang menyebut alokasi RAM (mis. MultiMC MaxMemAlloc) langsung memakainya.
                overrideRamMb = info.ramMb
            )

            // Buat instance baru dulu: berkas modpack dan semua isinya masuk ke folder instance ini, bukan ke instance
            // yang sedang dipilih. Instance lama tidak disentuh sama sekali.
            InstanceManager.createInstance(context, instance)
            val instanceDir = InstanceManager.getInstanceDir(context, instance)
            onProgress("Menyimpan modpack ke instance $name...", 0, 0)
            ModpackStaging.stage(instanceDir, archive, ModpackStaging.archiveName(displayName, info.source))

            val started = InstanceInstaller.install(context, instance) { ok -> onComplete(ok) }
            if (!started) {
                // Pemasangan lain masih berjalan: penanda tetap ada, UNDUH di Beranda akan melanjutkan instance ini.
                onProgress("Modpack disiapkan. Tekan UNDUH di Beranda setelah pemasangan lain selesai.", 0, 0)
                // Tidak ada callback akhir dari InstanceInstaller karena tidak dimulai: beri tahu pemanggil
                // supaya UI tidak menunggu selamanya dan tidak menganggapnya sudah terpasang.
                onComplete(false)
            }
            Result.success(instance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Versi loader dari metadata modpack dicocokkan dengan build yang benar-benar ditawarkan server untuk
     * versi Minecraft itu (manifest CurseForge kadang menulis "1.20.1-47.2.0" padahal build-nya "47.2.0").
     * Bila tidak ada yang cocok atau server tidak bisa dihubungi, versi dari modpack dipakai apa adanya
     * seperti sebelumnya.
     */
    private suspend fun resolveLoaderVersion(info: ModpackReader.Info): String {
        if (info.loader == "vanilla" || info.loaderVersion.isBlank()) return info.loaderVersion
        return try {
            if (info.loader == "fabric") {
                val available = com.israadev.nuxlauncher.core.fabric.FabricService
                    .getFabricLoaders(info.minecraft).getOrNull() ?: emptyList()
                ModpackReader.matchLoaderVersion(info.loaderVersion, available, info.minecraft) ?: info.loaderVersion
            } else {
                val flavor = com.israadev.nuxlauncher.core.forge.ForgeFlavor.of(info.loader)
                    ?: return info.loaderVersion
                val available = com.israadev.nuxlauncher.core.forge.ForgeService
                    .getBuilds(info.minecraft, flavor).getOrNull()?.map { it.version } ?: emptyList()
                ModpackReader.matchLoaderVersion(info.loaderVersion, available, info.minecraft) ?: info.loaderVersion
            }
        } catch (_: Exception) {
            info.loaderVersion
        }
    }
}
