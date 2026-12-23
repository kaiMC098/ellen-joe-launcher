package com.israadev.nuxlauncher.core.mods

/**
 * Daftar favorit sederhana untuk layar Downloads.
 *
 * Murni Kotlin: penyimpanan sebenarnya (di aplikasi SharedPreferences) diberikan lewat [Storage],
 * jadi seluruh logika bisa diuji di JVM tanpa Android. Format baris yang disimpan:
 * `id \t jenis \t judul \t subjudul \t url ikon`, satu entri per baris, dengan karakter khusus
 * di-escape. Baris yang rusak atau jenisnya tidak dikenal dilewati saat dibaca.
 */
object ModFavorites {
    const val PREFS_NAME = "mods_favorites"
    const val PREFS_KEY = "favorites_v1"
    const val MAX_ENTRIES = 200

    /** Jenis addon yang boleh disimpan; sama dengan jenis di layar Mod. */
    val ALLOWED_TYPES = setOf("mods", "shaderpacks", "modpacks", "resourcepacks", "worlds", "datapacks")

    private const val MAX_ID = 240
    private const val MAX_TITLE = 160
    private const val MAX_SUBTITLE = 240
    private const val MAX_ICON = 500

    /** Penyimpanan mentah: SharedPreferences di aplikasi, memori biasa di unit test. */
    interface Storage {
        fun load(): String?
        fun save(raw: String)
    }

    /** Satu favorit. [id] stabil per jenis supaya item yang sama tidak masuk dua kali. */
    data class Entry(
        val id: String,
        val type: String,
        val title: String,
        val subtitle: String = "",
        val iconUrl: String = ""
    )

    /** Kunci stabil satu hasil pencarian (per jenis addon). */
    fun hitId(type: String, projectId: String): String = "hit:$type:${projectId.trim()}"

    /** Kunci stabil satu item terpasang (per instance dan jenis addon). */
    fun installedId(instanceId: String, type: String, originalFilename: String): String =
        "installed:$instanceId:$type:${originalFilename.trim()}"

    /** Membuat entri tervalidasi, atau null bila datanya tidak layak disimpan. */
    fun entry(
        id: String,
        type: String,
        title: String,
        subtitle: String = "",
        iconUrl: String = ""
    ): Entry? {
        val cleanId = clean(id, MAX_ID) ?: return null
        val cleanType = type.trim().lowercase().takeIf { it in ALLOWED_TYPES } ?: return null
        val cleanTitle = clean(title, MAX_TITLE) ?: return null
        return Entry(
            id = cleanId,
            type = cleanType,
            title = cleanTitle,
            subtitle = clean(subtitle, MAX_SUBTITLE) ?: "",
            iconUrl = clean(iconUrl, MAX_ICON) ?: ""
        )
    }

    /** Daftar favorit di memori yang selalu menulis ulang seluruh isinya ke [Storage]. */
    class Store(private val storage: Storage) {
        private val items = mutableListOf<Entry>()
        private var loaded = false

        /** Membaca sekali dari penyimpanan; entri rusak dilewati. */
        fun load(): List<Entry> {
            if (!loaded) {
                items.clear()
                items += decode(storage.load())
                loaded = true
            }
            return all()
        }

        fun all(): List<Entry> = items.toList()

        fun count(): Int = items.size

        fun isFavorite(id: String): Boolean {
            val cleanId = clean(id, MAX_ID) ?: return false
            return items.any { it.id == cleanId }
        }

        /**
         * Menambah entri baru, atau memperbarui entri dengan id yang sama di tempatnya.
         * Mengembalikan true hanya bila entri baru benar-benar ditambahkan.
         */
        fun add(candidate: Entry): Boolean {
            val valid = entry(candidate.id, candidate.type, candidate.title, candidate.subtitle, candidate.iconUrl) ?: return false
            val index = items.indexOfFirst { it.id == valid.id }
            if (index >= 0) {
                if (items[index] != valid) {
                    items[index] = valid
                    persist()
                }
                return false
            }
            if (items.size >= MAX_ENTRIES) return false
            items += valid
            persist()
            return true
        }

        /** Menghapus satu id. Mengembalikan false bila id tidak dikenal. */
        fun remove(id: String): Boolean {
            val cleanId = clean(id, MAX_ID) ?: return false
            val removed = items.removeAll { it.id == cleanId }
            if (removed) persist()
            return removed
        }

        /** Bintang: tambah bila belum ada, hapus bila sudah ada. True = sekarang favorit. */
        fun toggle(candidate: Entry): Boolean {
            val valid = entry(candidate.id, candidate.type, candidate.title, candidate.subtitle, candidate.iconUrl) ?: return false
            if (isFavorite(valid.id)) {
                remove(valid.id)
                return false
            }
            add(valid)
            return isFavorite(valid.id)
        }

        private fun persist() {
            storage.save(encode(items))
        }
    }

    /** Menyusun teks simpanan; entri tidak valid dilewati. */
    fun encode(entries: List<Entry>): String = entries.mapNotNull { item ->
        entry(item.id, item.type, item.title, item.subtitle, item.iconUrl)?.let { valid ->
            listOf(valid.id, valid.type, valid.title, valid.subtitle, valid.iconUrl)
                .joinToString("\t") { escape(it) }
        }
    }.joinToString("\n")

    /** Membaca teks simpanan; baris rusak, jenis asing, dan id kembar dilewati. */
    fun decode(raw: String?): List<Entry> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = mutableListOf<Entry>()
        val seen = mutableSetOf<String>()
        for (line in raw.split('\n')) {
            if (out.size >= MAX_ENTRIES) break
            if (line.isBlank()) continue
            val parts = line.split('\t')
            if (parts.size != 5) continue
            val item = entry(
                id = unescape(parts[0]),
                type = unescape(parts[1]),
                title = unescape(parts[2]),
                subtitle = unescape(parts[3]),
                iconUrl = unescape(parts[4])
            ) ?: continue
            if (seen.add(item.id)) out += item
        }
        return out
    }

    /** Teks bersih: tidak kosong, tidak terlalu panjang, tanpa karakter kendali. */
    private fun clean(value: String, max: Int): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty() || trimmed.length > max) return null
        if (trimmed.any { it.isISOControl() }) return null
        return trimmed
    }

    private fun escape(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\t", "\\t")
        .replace("\n", "\\n")
        .replace("\r", "\\r")

    private fun unescape(value: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    't' -> { out.append('\t'); i += 2; continue }
                    'n' -> { out.append('\n'); i += 2; continue }
                    'r' -> { out.append('\r'); i += 2; continue }
                    '\\' -> { out.append('\\'); i += 2; continue }
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }
}
