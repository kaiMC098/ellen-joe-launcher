package com.israadev.nuxlauncher.core.hud

import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.extension.HudProfile
import com.israadev.nuxlauncher.core.extension.HudProfileRepository
import java.util.UUID

/** Hasil operasi profil HUD: profil terbaru, atau pesan ramah yang bisa ditampilkan. */
sealed interface HudProfileResult {
    data class Ok(val profile: HudProfile) : HudProfileResult
    data class Error(val message: String) : HudProfileResult

    val profileOrNull: HudProfile? get() = (this as? Ok)?.profile
    val errorOrNull: String? get() = (this as? Error)?.message
}

/**
 * Operasi tingkat tinggi di atas [HudProfileRepository]: buat, duplikat, ganti nama, hapus,
 * ekspor/impor JSON, dan profil bawaan per instance.
 *
 * Semua aturan (id unik, nama unik, validasi, penanda waktu) ada di sini supaya layar hanya
 * memanggil satu fungsi dan menampilkan hasilnya. [idFactory] dan [clock] bisa diganti di tes
 * supaya hasilnya tetap sama setiap kali.
 */
class HudProfileManager(
    private val repository: HudProfileRepository,
    private val defaults: HudDefaultProfileStore = InMemoryHudDefaultProfileStore(),
    private val idFactory: () -> String = { "hud_" + UUID.randomUUID().toString().replace("-", "").take(20) },
    private val clock: () -> Long = System::currentTimeMillis
) {

    fun list(instanceId: String): List<HudProfile> = repository.list(instanceId)

    fun byId(instanceId: String, profileId: String): HudProfile? =
        repository.list(instanceId).firstOrNull { it.id == profileId }

    /** Profil baru dengan [elements] (bawaannya FPS + crosshair). */
    fun create(
        instanceId: String,
        name: String,
        elements: List<HudElement> = HudElementCatalog.defaultElements()
    ): HudProfileResult {
        val profile = HudProfile(
            id = newId(instanceId),
            name = uniqueName(instanceId, name.ifBlank { "Profil HUD" }),
            instanceId = instanceId.ifBlank { null },
            elements = elements,
            updatedAt = clock()
        )
        return save(profile)
    }

    fun duplicate(instanceId: String, profileId: String): HudProfileResult {
        val source = byId(instanceId, profileId)
            ?: return HudProfileResult.Error("Profil HUD tidak ditemukan.")
        return save(
            source.copy(
                id = newId(instanceId),
                name = uniqueName(instanceId, source.name + " (salinan)"),
                elements = source.elements.map { it.copy() },
                updatedAt = clock()
            )
        )
    }

    fun rename(instanceId: String, profileId: String, newName: String): HudProfileResult {
        val source = byId(instanceId, profileId)
            ?: return HudProfileResult.Error("Profil HUD tidak ditemukan.")
        val name = newName.trim()
        if (name.isBlank()) return HudProfileResult.Error("Nama profil tidak boleh kosong.")
        return save(source.copy(name = name.take(HudProfile.MAX_NAME), updatedAt = clock()))
    }

    /** Menyimpan perubahan (mis. elemen digeser). False bila tidak ada yang dihapus. */
    fun delete(instanceId: String, profileId: String): Boolean {
        val removed = repository.delete(instanceId, profileId)
        if (removed && defaults.get(instanceId) == profileId) {
            defaults.set(instanceId, null)
        }
        return removed
    }

    /** Validasi lalu simpan; [HudProfile.updatedAt] selalu diisi waktu sekarang. */
    fun save(profile: HudProfile): HudProfileResult {
        val stamped = profile.copy(updatedAt = clock())
        val problems = stamped.validate()
        if (problems.isNotEmpty()) {
            return HudProfileResult.Error("Profil HUD tidak valid: ${problems.first()}")
        }
        return if (repository.save(stamped)) {
            HudProfileResult.Ok(stamped)
        } else {
            HudProfileResult.Error("Profil HUD gagal disimpan.")
        }
    }

    /** Menetapkan profil bawaan; null menghapusnya. False bila profil tidak ada atau gagal disimpan. */
    fun setDefault(instanceId: String, profileId: String?): Boolean {
        if (profileId != null && byId(instanceId, profileId) == null) return false
        return defaults.set(instanceId, profileId)
    }

    fun defaultProfileId(instanceId: String): String? = defaults.get(instanceId)

    /** Profil bawaan yang benar-benar ada; null bila belum dipilih atau sudah dihapus. */
    fun defaultProfile(instanceId: String): HudProfile? =
        defaults.get(instanceId)?.let { byId(instanceId, it) }

    /** JSON untuk dibagikan/diekspor; null bila profil tidak ada. */
    fun exportJson(instanceId: String, profileId: String): String? =
        byId(instanceId, profileId)?.toJson()

    /**
     * Mengimpor JSON dari ekspor profil lain. Id selalu dibuat baru (tidak menimpa profil yang
     * ada) dan instance diarahkan ke instance penerima; nama yang bentrok diberi akhiran.
     * JSON rusak atau tidak valid ditolak dengan pesan, bukan dilempar.
     */
    fun importJson(instanceId: String, json: String): HudProfileResult {
        val parsed = HudProfile.fromJson(json)
            ?: return HudProfileResult.Error("JSON profil HUD tidak valid atau elemennya di luar batas.")
        val imported = parsed.copy(
            id = newId(instanceId),
            name = uniqueName(instanceId, parsed.name),
            instanceId = instanceId.ifBlank { null },
            updatedAt = clock()
        )
        return save(imported)
    }

    /** Nama yang belum dipakai instance ini, dengan akhiran "(2)", "(3)", ... bila perlu. */
    fun uniqueName(instanceId: String, base: String): String {
        val cleaned = base.trim().ifBlank { "Profil HUD" }.take(HudProfile.MAX_NAME)
        val used = repository.list(instanceId).mapTo(HashSet()) { it.name.lowercase() }
        if (cleaned.lowercase() !in used) return cleaned
        var n = 2
        while (true) {
            val suffix = " ($n)"
            val candidate = cleaned.take(HudProfile.MAX_NAME - suffix.length) + suffix
            if (candidate.lowercase() !in used) return candidate
            n++
        }
    }

    /** Id baru yang unik untuk instance ini dan memenuhi aturan [HudElement.ID]. */
    private fun newId(instanceId: String): String {
        val used = repository.list(instanceId).mapTo(HashSet()) { it.id }
        val base = idFactory()
            .takeIf { HudElement.ID.matches(it) }
            ?: ("hud_${clock()}").take(64)
        if (base !in used) return base
        var n = 2
        while (true) {
            val candidate = (base.take(58) + "_$n").take(64)
            if (candidate !in used) return candidate
            n++
        }
    }
}
