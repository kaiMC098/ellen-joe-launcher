package com.israadev.nuxlauncher.core.wardrobe

/**
 * Penyimpan wardrobe murni Kotlin: membaca, memeriksa, dan menulis daftar skin yang disimpan beserta
 * jubah terpilih. Tidak menyentuh Android, jadi seluruh aturannya bisa diuji di JVM.
 *
 * Format berkas sengaja berupa teks baris-per-baris yang mudah diperiksa:
 * ```
 * EJWARDROBE 1
 * cape<TAB>migrator
 * skin<TAB>id<TAB>classic<TAB>1712345678901<TAB>Nama Skin<TAB>/data/.../skin.png
 * ```
 *
 * Aturan ketatnya:
 * - Baris pertama harus [FORMAT_HEADER]; dokumen tanpa header dianggap kosong (bukan separuh terbaca).
 * - Id skin `[A-Za-z0-9_-]` 1-64 karakter, nama 1-40 karakter tanpa tab/baris baru, jalur 1-512 karakter
 *   tanpa karakter kontrol, model hanya `classic`/`slim`, waktu tidak negatif.
 * - Id dan jalur skin unik; maksimal [maxSkins] entri; jubah hanya id yang ada di [allowedCapeIds].
 * - Baris rusak dilewati satu per satu, jadi satu baris salah tidak menghapus seluruh wardrobe.
 * - Dokumen lebih dari [MAX_DOCUMENT_CHARS] ditolak seluruhnya supaya berkas raksasa tidak memakan memori.
 */
class WardrobeStore(
    private val storage: WardrobeStorage,
    private val allowedCapeIds: Set<String> = setOf(NO_CAPE),
    private val maxSkins: Int = MAX_SAVED_SKINS
) {
    init {
        require(maxSkins in 1..HARD_MAX_SKINS) { "maxSkins harus 1..$HARD_MAX_SKINS" }
        require(NO_CAPE in allowedCapeIds) { "allowedCapeIds harus memuat \"$NO_CAPE\"" }
    }

    /** Membaca wardrobe tersimpan. Tidak pernah melempar: isi rusak atau hilang menghasilkan wardrobe kosong. */
    fun load(): WardrobeState {
        val raw = try {
            storage.read()
        } catch (_: Exception) {
            null
        } ?: return WardrobeState()
        return parse(raw)
    }

    /**
     * Menulis [state] bila seluruh isinya valid. Hasil false berarti tidak ada yang ditulis:
     * ada entri tidak valid, duplikat, melebihi batas, jubah tidak dikenal, atau penyimpanan gagal.
     */
    fun save(state: WardrobeState): Boolean {
        if (!isValidState(state)) return false
        val document = serialize(state)
        if (document.length > MAX_DOCUMENT_CHARS) return false
        return try {
            storage.write(document)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Menambah [skin]. Id yang sudah ada diganti di tempatnya (dan entri lain dengan berkas yang sama dibuang),
     * jalur berkas yang sudah dipakai entri lain ditolak sebagai duplikat, dan daftar penuh ditolak dengan [AddSkinResult.Reason.LIMIT].
     */
    fun addSkin(state: WardrobeState, skin: SavedSkin): AddSkinResult {
        val problem = validateSkin(skin)
        if (problem != null) return AddSkinResult.Rejected(problem)

        val byId = state.savedSkins.indexOfFirst { it.id == skin.id }
        val byPath = state.savedSkins.indexOfFirst { it.filePath == skin.filePath }
        if (byId < 0 && byPath >= 0) return AddSkinResult.Rejected(AddSkinResult.Reason.DUPLICATE)
        if (byId < 0 && state.savedSkins.size >= maxSkins) {
            return AddSkinResult.Rejected(AddSkinResult.Reason.LIMIT)
        }

        val next = state.savedSkins.toMutableList()
        if (byId >= 0) {
            next[byId] = skin
        } else {
            next.add(skin)
        }
        // Entri baru selalu menang: entri lain dengan berkas yang sama dibuang, lalu id ganda dirapikan.
        val withoutSamePath = next.filter { it.id == skin.id || it.filePath != skin.filePath }
        val seenIds = HashSet<String>()
        val deduped = withoutSamePath.filter { seenIds.add(it.id) }
        return AddSkinResult.Added(state.copy(savedSkins = deduped), replaced = byId >= 0)
    }

    fun removeSkin(state: WardrobeState, skinId: String): WardrobeState =
        state.copy(savedSkins = state.savedSkins.filterNot { it.id == skinId })

    /** Memilih jubah. Null bila [capeId] tidak dikenal; keadaan lama tidak berubah. */
    fun selectCape(state: WardrobeState, capeId: String): WardrobeState? =
        if (capeId in allowedCapeIds) state.copy(selectedCapeId = capeId) else null

    // ---------------------------------------------------------------- pemeriksaan

    private fun validateSkin(skin: SavedSkin): AddSkinResult.Reason? = when {
        !ID_PATTERN.matches(skin.id) -> AddSkinResult.Reason.INVALID_ID
        !isValidName(skin.name) -> AddSkinResult.Reason.INVALID_NAME
        !isValidPath(skin.filePath) -> AddSkinResult.Reason.INVALID_PATH
        skin.savedAt < 0L -> AddSkinResult.Reason.INVALID_TIME
        else -> null
    }

    private fun isValidName(name: String): Boolean =
        name == name.trim() && name.length in 1..MAX_NAME_CHARS && name.none { it.isControl() }

    private fun isValidPath(path: String): Boolean =
        path == path.trim() && path.length in 1..MAX_PATH_CHARS && path.none { it.isControl() }

    private fun Char.isControl(): Boolean = code < 0x20 || code == 0x7F

    private fun isValidState(state: WardrobeState): Boolean {
        if (state.selectedCapeId !in allowedCapeIds) return false
        if (state.savedSkins.size > maxSkins) return false
        if (state.savedSkins.any { validateSkin(it) != null }) return false
        if (state.savedSkins.map { it.id }.toSet().size != state.savedSkins.size) return false
        if (state.savedSkins.map { it.filePath }.toSet().size != state.savedSkins.size) return false
        return true
    }

    // ---------------------------------------------------------------- teks

    private fun serialize(state: WardrobeState): String = buildString {
        append(FORMAT_HEADER).append('\n')
        append(FIELD_CAPE).append('\t').append(state.selectedCapeId).append('\n')
        state.savedSkins.forEach { skin ->
            append(FIELD_SKIN).append('\t')
                .append(skin.id).append('\t')
                .append(skin.model.id).append('\t')
                .append(skin.savedAt).append('\t')
                .append(skin.name).append('\t')
                .append(skin.filePath).append('\n')
        }
    }

    private fun parse(raw: String): WardrobeState {
        if (raw.length > MAX_DOCUMENT_CHARS) return WardrobeState()
        val lines = raw.split('\n').map { it.trimEnd('\r') }
        val headerIndex = lines.indexOfFirst { it.isNotBlank() }
        if (headerIndex < 0 || lines[headerIndex].trim() != FORMAT_HEADER) return WardrobeState()

        var capeId = NO_CAPE
        val skins = ArrayList<SavedSkin>()
        val seenIds = HashSet<String>()
        val seenPaths = HashSet<String>()

        for (line in lines.drop(headerIndex + 1)) {
            if (line.isBlank()) continue
            val parts = line.split('\t')
            when (parts[0]) {
                FIELD_CAPE -> {
                    val id = parts.getOrNull(1)
                    if (parts.size == 2 && id != null && id in allowedCapeIds) capeId = id
                }

                FIELD_SKIN -> {
                    if (parts.size != 6) continue
                    val model = SkinModel.fromId(parts[2]) ?: continue
                    val savedAt = parts[3].toLongOrNull()?.takeIf { it >= 0L } ?: continue
                    val skin = SavedSkin(
                        id = parts[1],
                        name = parts[4],
                        model = model,
                        filePath = parts[5],
                        savedAt = savedAt
                    )
                    if (validateSkin(skin) != null) continue
                    if (!seenIds.add(skin.id)) continue
                    if (!seenPaths.add(skin.filePath)) continue
                    if (skins.size >= maxSkins) continue
                    skins.add(skin)
                }
                // Baris tak dikenal (versi lain, sisa tulisan lama) diabaikan.
            }
        }
        return WardrobeState(savedSkins = skins, selectedCapeId = capeId)
    }

    /** Hasil [addSkin]: entri diterima (baru atau mengganti id lama) atau ditolak dengan alasannya. */
    sealed interface AddSkinResult {
        data class Added(val state: WardrobeState, val replaced: Boolean) : AddSkinResult
        data class Rejected(val reason: Reason) : AddSkinResult

        enum class Reason {
            INVALID_ID,
            INVALID_NAME,
            INVALID_PATH,
            INVALID_TIME,
            DUPLICATE,
            LIMIT
        }
    }

    companion object {
        /** Id jubah "tanpa jubah"; selalu dianggap sah. */
        const val NO_CAPE = "none"

        /** Batas bawaan daftar skin. Cukup untuk beberapa gaya, tetap kecil supaya berkas dan layar ringan. */
        const val MAX_SAVED_SKINS = 24

        /** Batas tertinggi yang boleh diminta pemanggil (mis. pengujian memakai batas lebih kecil). */
        const val HARD_MAX_SKINS = 100

        /** Dokumen lebih besar dari ini ditolak; wardrobe normal hanya beberapa kilobita. */
        const val MAX_DOCUMENT_CHARS = 64 * 1024

        const val MAX_NAME_CHARS = 40
        const val MAX_PATH_CHARS = 512

        const val FORMAT_HEADER = "EJWARDROBE 1"

        private const val FIELD_CAPE = "cape"
        private const val FIELD_SKIN = "skin"
        private val ID_PATTERN = Regex("^[A-Za-z0-9_-]{1,64}$")
    }
}
