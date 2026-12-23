package com.israadev.nuxlauncher.core.hud

import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.extension.HudProfile
import com.israadev.nuxlauncher.core.extension.HudProfileRepository
import java.io.File

/**
 * Penyimpanan profil HUD di berkas: `root/<instance>/<id profil>.json`.
 *
 * Satu berkas per profil supaya menyimpan satu profil tidak menulis ulang semuanya, dan profil
 * yang rusak hanya dibuang saat dibaca (tidak menghapus berkasnya). Instance kosong memakai
 * folder `global`. Nama folder dijepit ke karakter aman karena id instance berasal dari berkas
 * instance yang bisa saja lama/dimodifikasi tangan.
 *
 * Semua metode tersinkron dan aman dipanggil dari thread IO.
 */
class FileHudProfileRepository(private val root: File) : HudProfileRepository {

    @Synchronized
    override fun list(instanceId: String): List<HudProfile> {
        val dir = File(root, groupDir(instanceId))
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(JSON_SUFFIX) } ?: return emptyList()
        return files.asSequence()
            .sortedBy { it.name }
            .mapNotNull { readProfile(it) }
            // Berkas di folder grup harus benar-benar milik instance itu; salinan yang salah
            // tempat (atau dimodifikasi tangan) tidak ditampilkan sebagai profil instance lain.
            .filter { it.instanceId.orEmpty() == instanceId }
            .sortedBy { it.name.lowercase() }
            .toList()
    }

    @Synchronized
    override fun save(profile: HudProfile): Boolean {
        if (profile.validate().isNotEmpty()) return false
        val dir = File(root, groupDir(profile.instanceId.orEmpty()))
        return try {
            dir.mkdirs()
            val target = File(dir, profile.id + JSON_SUFFIX)
            val tmp = File(dir, profile.id + JSON_SUFFIX + ".tmp")
            tmp.writeText(profile.toJson())
            if (target.exists() && !target.delete()) return false
            tmp.renameTo(target)
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    override fun delete(instanceId: String, profileId: String): Boolean {
        if (!HudElement.ID.matches(profileId)) return false
        val dir = File(root, groupDir(instanceId))
        val removed = File(dir, profileId + JSON_SUFFIX).delete()
        // Folder instance kosong tidak perlu ditinggal.
        if (removed) {
            try {
                if (dir.listFiles().isNullOrEmpty()) dir.delete()
            } catch (_: Exception) {
            }
        }
        return removed
    }

    private fun readProfile(file: File): HudProfile? {
        if (file.length() <= 0L || file.length() > MAX_PROFILE_BYTES) return null
        return try {
            // fromJson memvalidasi ulang id, nama, dan elemen: berkas yang dimodifikasi tangan
            // dibuang di sini, bukan membawa nilai aneh ke editor.
            HudProfile.fromJson(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Nama folder untuk satu grup instance. Id yang sah dibiarkan apa adanya supaya mudah
     * dikenali di pengelola berkas; karakter lain diganti garis bawah.
     */
    internal fun groupDir(instanceId: String): String {
        val clean = instanceId.trim().ifEmpty { GLOBAL }
        val safe = clean.map { c ->
            if (c.isLetterOrDigit() || c == '.' || c == '_' || c == '-') c else '_'
        }.joinToString("")
        return safe.trimStart('.', '-', '_').ifBlank { GLOBAL }.take(MAX_GROUP)
    }

    private companion object {
        const val JSON_SUFFIX = ".json"
        const val GLOBAL = "global"
        const val MAX_GROUP = 64

        /** Cukup untuk 100 elemen; berkas lebih besar dari ini pasti bukan profil HUD. */
        const val MAX_PROFILE_BYTES = 1024L * 1024L
    }
}
