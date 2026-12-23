package com.israadev.nuxlauncher.core.contenttools

import com.israadev.nuxlauncher.core.mods.WorldZip
import com.israadev.nuxlauncher.core.utils.SafePaths
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipFile

/** Satu berkas region (`region/r.x.z.mca`) beserta ukurannya saat dipindai. */
data class RegionEntry(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long
)

/** Hasil pindai satu world: semua berkas region, urut nama. */
data class WorldScan(
    val worldName: String,
    val regions: List<RegionEntry>
) {
    val totalBytes: Long get() = regions.sumOf { it.sizeBytes }
    val regionNames: Set<String> get() = regions.map { it.name }.toSet()
}

/** Hasil pembuatan cadangan world. */
sealed interface WorldBackupResult {
    data class Done(val zip: File, val entries: Int) : WorldBackupResult
    data class Failed(val message: String) : WorldBackupResult
}

/** Hasil penghapusan region. [backup] selalu ada, juga saat sebagian sudah terhapus. */
sealed interface ChunkDeleteResult {
    data class Done(val deleted: Int, val freedBytes: Long, val backup: File) : ChunkDeleteResult
    data class Failed(val message: String, val deleted: Int = 0, val backup: File? = null) : ChunkDeleteResult
}

/**
 * Pembersih chunk: memindai berkas `.mca` di `saves/<world>/region/`, membuat cadangan world
 * `.zip` (memakai [WorldZip] yang sama dengan ekspor world), lalu menghapus region yang dipilih.
 *
 * Aturan keselamatan:
 * - Cadangan WAJIB berhasil dan terverifikasi sebelum ada berkas dihapus. [deleteSelected]
 *   menolak bila cadangan tidak ada, kosong, lebih lama dari perubahan terakhir region, atau
 *   tidak memuat semua region yang dipilih.
 * - Hanya berkas `.mca` anak langsung folder `region/` yang pernah dihapus; world, folder,
 *   level.dat, dan berkas lain tidak disentuh.
 * - Cadangan ditulis ke `.part` lalu di-rename, jadi cadangan setengah jadi tidak pernah
 *   dianggap utuh.
 *
 * Bagian pemindaian, penamaan, pemilihan, dan pencadangan murni berkas (tanpa Android),
 * sehingga bisa diuji di JVM; UI hanya menampilkan daftar dan meminta konfirmasi.
 */
object ChunkCleanup {
    const val REGION_DIR = "region"
    const val MCA_EXTENSION = ".mca"

    const val MSG_NO_WORLD = "Folder world tidak ditemukan."
    const val MSG_NO_REGIONS = "Tidak ada berkas region (.mca) di world ini."
    const val MSG_NOTHING_SELECTED = "Pilih minimal satu region."
    const val MSG_UNSAFE = "Berkas region tidak aman, operasi dibatalkan."
    const val MSG_CHANGED = "World berubah setelah dipindai. Pindai ulang lalu coba lagi."
    const val MSG_BACKUP_FAILED = "Cadangan world gagal dibuat. Tidak ada berkas yang dihapus."
    const val MSG_BACKUP_MISSING = "Cadangan world belum ada atau kosong. Tidak ada berkas yang dihapus."
    const val MSG_BACKUP_STALE = "Cadangan lebih lama dari perubahan terakhir world. Buat ulang cadangan."
    const val MSG_BACKUP_INCOMPLETE = "Cadangan tidak memuat semua region yang dipilih. Tidak ada berkas yang dihapus."
    const val MSG_BACKUP_INSIDE = "Cadangan tidak boleh disimpan di dalam folder world."
    const val MSG_DELETE_FAILED = "Sebagian region gagal dihapus. Cadangan tetap disimpan."

    /** World di [savesDir] yang punya folder `region/`, urut nama. */
    fun listWorlds(savesDir: File): List<File> {
        val dirs = savesDir.listFiles() ?: return emptyList()
        return dirs
            .filter { it.isDirectory && File(it, REGION_DIR).isDirectory }
            .sortedBy { it.name.lowercase() }
    }

    /** Pindai semua berkas `.mca` di `region/` world ini. */
    fun scanWorld(worldDir: File): WorldScan {
        val regionDir = File(worldDir, REGION_DIR)
        val files = regionDir.listFiles() ?: emptyArray()
        val regions = files
            .filter { it.isFile && it.name.endsWith(MCA_EXTENSION, ignoreCase = true) }
            .map { RegionEntry(it.name, it.length(), it.lastModified()) }
            .sortedBy { it.name.lowercase() }
        return WorldScan(worldDir.name, regions)
    }

    /** Nama berkas cadangan, mis. `Dunia Saya-chunks-backup-20261223-153000.zip`. */
    fun backupFileName(
        worldName: String,
        timeMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val safe = SafePaths.fileName(worldName).take(48).ifBlank { "World" }
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(zone)
            .format(Instant.ofEpochMilli(timeMillis))
        return "$safe-chunks-backup-$stamp.zip"
    }

    /** Region dari [names] yang benar-benar ada di hasil pindai. */
    fun selected(scan: WorldScan, names: Set<String>): List<RegionEntry> =
        scan.regions.filter { it.name in names }

    /**
     * Berkas cadangan yang belum dipakai: [preferredName], atau `...-2.zip`, `...-3.zip`, ...
     * Dua cadangan pada detik yang sama tidak pernah saling menimpa.
     */
    fun uniqueBackupFile(parent: File, preferredName: String): File {
        var candidate = File(parent, preferredName)
        if (!candidate.exists()) return candidate
        val stem = preferredName.substringBeforeLast('.', preferredName)
        val ext = preferredName.substringAfterLast('.', "")
        var n = 2
        while (candidate.exists()) {
            candidate = File(parent, if (ext.isEmpty()) "${stem}_$n" else "$stem-$n.$ext")
            n++
        }
        return candidate
    }

    /** Total ukuran region terpilih. */
    fun selectedBytes(scan: WorldScan, names: Set<String>): Long =
        selected(scan, names).sumOf { it.sizeBytes }

    /**
     * Membuat cadangan seluruh [worldDir] ke [targetZip]; [targetZip] tidak boleh berada di
     * dalam world. Mengembalikan [WorldBackupResult.Done] hanya bila zip selesai dan tidak kosong.
     */
    fun backupWorld(worldDir: File, targetZip: File): WorldBackupResult {
        if (!worldDir.isDirectory || !File(worldDir, REGION_DIR).isDirectory) {
            return WorldBackupResult.Failed(MSG_NO_WORLD)
        }
        val parent = targetZip.parentFile ?: return WorldBackupResult.Failed(MSG_BACKUP_FAILED)
        val worldCanon = runCatching { worldDir.canonicalFile }.getOrNull()
            ?: return WorldBackupResult.Failed(MSG_BACKUP_FAILED)
        val targetCanon = runCatching { targetZip.canonicalFile }.getOrNull()
            ?: return WorldBackupResult.Failed(MSG_BACKUP_FAILED)
        if (targetCanon.path.startsWith(worldCanon.path + File.separator)) {
            return WorldBackupResult.Failed(MSG_BACKUP_INSIDE)
        }
        if (!parent.exists() && !parent.mkdirs()) return WorldBackupResult.Failed(MSG_BACKUP_FAILED)
        val part = File(parent, targetZip.name + ".part")
        return try {
            var entries = 0
            FileOutputStream(part).use { raw ->
                val buffered = BufferedOutputStream(raw, WorldZip.BUFFER_BYTES)
                entries = WorldZip.write(worldDir, buffered)
                buffered.flush()
                raw.fd.sync()
            }
            if (entries <= 0) {
                part.delete()
                return WorldBackupResult.Failed(MSG_BACKUP_FAILED)
            }
            if (!ContentFiles.moveNoReplace(part, targetZip)) {
                part.delete()
                return WorldBackupResult.Failed(MSG_BACKUP_FAILED)
            }
            if (targetZip.length() <= 0L) {
                targetZip.delete()
                WorldBackupResult.Failed(MSG_BACKUP_FAILED)
            } else {
                WorldBackupResult.Done(targetZip, entries)
            }
        } catch (_: Throwable) {
            part.delete()
            WorldBackupResult.Failed(MSG_BACKUP_FAILED)
        }
    }

    /**
     * True bila [backupZip] berisi setiap region terpilih sebagai entri
     * `<nama world>/region/<nama region>` dengan ukuran yang sama.
     */
    fun verifyBackup(worldDir: File, selected: List<RegionEntry>, backupZip: File): Boolean {
        if (!backupZip.isFile || backupZip.length() <= 0L) return false
        return try {
            ZipFile(backupZip).use { zip ->
                selected.all { region ->
                    val entry = zip.getEntry("${worldDir.name}/$REGION_DIR/${region.name}")
                    entry != null && (entry.size < 0L || entry.size == region.sizeBytes)
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Menghapus region terpilih HANYA setelah cadangan terverifikasi. Urutannya:
     * cek cadangan ada -> cek tidak lebih lama dari region -> cek isi cadangan -> baru hapus.
     * Dengan begitu tidak pernah ada region yang hilang tanpa salinan di zip.
     */
    fun deleteSelected(worldDir: File, names: Set<String>, backupZip: File): ChunkDeleteResult {
        val scan = scanWorld(worldDir)
        if (scan.regions.isEmpty()) return ChunkDeleteResult.Failed(MSG_NO_REGIONS)
        val chosen = selected(scan, names)
        if (chosen.isEmpty()) return ChunkDeleteResult.Failed(MSG_NOTHING_SELECTED)
        if (!backupZip.isFile || backupZip.length() <= 0L) {
            return ChunkDeleteResult.Failed(MSG_BACKUP_MISSING)
        }
        val backupTime = backupZip.lastModified()
        if (chosen.any { it.lastModified > backupTime }) {
            return ChunkDeleteResult.Failed(MSG_BACKUP_STALE, backup = backupZip)
        }
        if (!verifyBackup(worldDir, chosen, backupZip)) {
            return ChunkDeleteResult.Failed(MSG_BACKUP_INCOMPLETE, backup = backupZip)
        }
        val regionDir = File(worldDir, REGION_DIR)
        var deleted = 0
        var freed = 0L
        for (region in chosen) {
            val file = ContentFiles.child(regionDir, region.name)
                ?: return ChunkDeleteResult.Failed(MSG_UNSAFE, deleted, backupZip)
            if (!file.isFile || file.length() != region.sizeBytes || file.lastModified() != region.lastModified) {
                return ChunkDeleteResult.Failed(MSG_CHANGED, deleted, backupZip)
            }
            if (!file.delete()) {
                return ChunkDeleteResult.Failed(MSG_DELETE_FAILED, deleted, backupZip)
            }
            deleted++
            freed += region.sizeBytes
        }
        return ChunkDeleteResult.Done(deleted, freed, backupZip)
    }
}
