package com.israadev.nuxlauncher.core.mods

import com.israadev.nuxlauncher.core.models.ModrinthSearchResponse

/**
 * Cache hasil pencarian katalog di memori (LRU, maksimal [MAX_ENTRIES] halaman).
 *
 * Setiap entri kedaluwarsa setelah [TTL_MS] (5 menit): hasil pencarian bergerak cepat di kedua
 * sumber, jadi data lama tidak boleh ditampilkan terus. Hanya respons yang berhasil yang disimpan.
 * Akses disinkronkan karena bisa datang dari thread UI maupun thread IO.
 */
object SearchCache {
    private const val MAX_ENTRIES = 32
    private const val TTL_MS = 5 * 60 * 1000L

    /** Pemisah antar-bagian kunci; karakter kontrol ini tidak mungkin muncul di kata kunci biasa. */
    private const val SEPARATOR = "\u001F"

    private class Entry(val value: ModrinthSearchResponse, val storedAt: Long)

    // accessOrder = true: entri yang baru dibaca dipindah ke akhir, yang paling lama dipakai dibuang lebih dulu.
    private val entries = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > MAX_ENTRIES
    }

    /** Menyusun kunci dari bagian-bagian permintaan (sumber, jenis, kueri, halaman, saringan, instance). */
    fun key(vararg parts: String?): String = parts.joinToString(SEPARATOR) { it.orEmpty() }

    @Synchronized
    fun get(key: String, now: Long = System.currentTimeMillis()): ModrinthSearchResponse? {
        val entry = entries[key] ?: return null
        if (now - entry.storedAt > TTL_MS) {
            entries.remove(key)
            return null
        }
        return entry.value
    }

    @Synchronized
    fun put(key: String, value: ModrinthSearchResponse, now: Long = System.currentTimeMillis()) {
        entries[key] = Entry(value, now)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
