package com.israadev.nuxlauncher.core.wardrobe

/**
 * Model lengan skin. Disimpan sebagai [id] pendek di berkas wardrobe, dan [label] dipakai di layar Akun.
 */
enum class SkinModel(val id: String, val label: String) {
    CLASSIC("classic", "Klasik"),
    SLIM("slim", "Slim");

    companion object {
        fun fromId(raw: String?): SkinModel? =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Satu skin yang disimpan pengguna di wardrobe.
 *
 * [filePath] menunjuk berkas PNG di perangkat (bukan URL), jadi daftar ini tetap bisa dipakai tanpa jaringan.
 * [savedAt] hanya untuk urutan/tampilan, bukan bagian dari identitas entri.
 */
data class SavedSkin(
    val id: String,
    val name: String,
    val model: SkinModel,
    val filePath: String,
    val savedAt: Long = 0L
)

/**
 * Isi wardrobe yang tersimpan: daftar skin (urutan dipertahankan) dan id jubah yang sedang dipilih.
 * [selectedCapeId] merujuk preset di [com.israadev.nuxlauncher.core.skin.SkinUtils.PRESET_CAPES] lewat id-nya,
 * bukan berkas, supaya teks yang disimpan kecil dan stabil.
 */
data class WardrobeState(
    val savedSkins: List<SavedSkin> = emptyList(),
    val selectedCapeId: String = WardrobeStore.NO_CAPE
)
