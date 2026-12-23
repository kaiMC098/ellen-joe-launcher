package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.mods.ModFavorites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModFavoritesTest {

    /** Penyimpanan di memori: pembungkus kecil yang sama perannya dengan SharedPreferences di aplikasi. */
    private class MemoryStorage(var raw: String? = null) : ModFavorites.Storage {
        var saves = 0
        override fun load(): String? = raw
        override fun save(raw: String) {
            this.raw = raw
            saves++
        }
    }

    private fun entry(
        id: String = "hit:mods:sodium",
        type: String = "mods",
        title: String = "Sodium",
        subtitle: String = "oleh komunitas",
        iconUrl: String = "https://example.com/sodium.png"
    ): ModFavorites.Entry = ModFavorites.entry(id, type, title, subtitle, iconUrl)!!

    @Test
    fun `add stores a valid entry and persists it`() {
        val storage = MemoryStorage()
        val store = ModFavorites.Store(storage)
        store.load()

        assertTrue(store.add(entry()))
        assertEquals(1, store.count())
        assertTrue(store.isFavorite("hit:mods:sodium"))
        assertTrue(storage.raw!!.contains("hit:mods:sodium"))
    }

    @Test
    fun `duplicate add keeps one entry and updates it in place`() {
        val storage = MemoryStorage()
        val store = ModFavorites.Store(storage)
        store.load()
        store.add(entry(title = "Sodium lama"))
        store.add(entry(title = "Sodium baru"))

        assertEquals(1, store.count())
        assertEquals("Sodium baru", store.all().first().title)
    }

    @Test
    fun `toggle removes an existing favorite`() {
        val store = ModFavorites.Store(MemoryStorage())
        store.load()

        assertTrue(store.toggle(entry()))
        assertFalse(store.toggle(entry()))
        assertEquals(0, store.count())
        assertFalse(store.isFavorite("hit:mods:sodium"))
    }

    @Test
    fun `remove unknown id returns false and keeps the list`() {
        val store = ModFavorites.Store(MemoryStorage())
        store.load()
        store.add(entry())

        assertFalse(store.remove("hit:mods:tidak-ada"))
        assertEquals(1, store.count())
        assertFalse(store.remove("   "))
    }

    @Test
    fun `invalid entries are rejected`() {
        val storage = MemoryStorage()
        val store = ModFavorites.Store(storage)
        store.load()

        assertNull(ModFavorites.entry("", "mods", "Judul"))
        assertNull(ModFavorites.entry("hit:mods:x", "bukan-jenis", "Judul"))
        assertNull(ModFavorites.entry("hit:mods:x", "mods", "   "))
        assertNull(ModFavorites.entry("hit:mods:x", "mods", "Judul", subtitle = "baris\nbaru"))
        assertFalse(store.add(ModFavorites.Entry(id = "hit:mods:x", type = "bukan-jenis", title = "Judul")))
        assertEquals(0, store.count())
        assertEquals(0, storage.saves)
    }

    @Test
    fun `persistence round trip through the storage interface`() {
        val storage = MemoryStorage()
        val first = ModFavorites.Store(storage)
        first.load()
        first.add(entry(id = "hit:mods:sodium", title = "Sodium"))
        first.add(entry(id = "installed:abc:shaderpacks:bbs.zip", type = "shaderpacks", title = "BSL Shader", subtitle = "bbs.zip"))

        val second = ModFavorites.Store(storage)
        val loaded = second.load()

        assertEquals(first.all(), loaded)
        assertEquals(2, loaded.size)
        assertEquals("BSL Shader", loaded[1].title)
    }

    @Test
    fun `decode skips malformed lines and unknown types`() {
        val raw = listOf(
            "hit:mods:sodium\tmods\tSodium\tkomunitas\thttps://contoh/ikon.png",
            "baris-rusak",
            "hit:mods:x\tbukan-jenis\tX\t\t",
            "hit:mods:y\tmods\tY\t\t",
            "hit:mods:sodium\tmods\tSodium kembar\t\t"
        ).joinToString("\n")

        val entries = ModFavorites.decode(raw)

        assertEquals(listOf("hit:mods:sodium", "hit:mods:y"), entries.map { it.id })
        assertEquals("Sodium", entries.first().title)
    }

    @Test
    fun `decode handles escaped separators`() {
        // Baris mentah: "Judul \\ dan \t tab" dengan tab dan backslash di-escape.
        val raw = "hit:mods:x\tmods\tJudul \\\\ dan \\t tab\t\t"
        val decoded = ModFavorites.decode(raw)

        assertEquals(1, decoded.size)
        assertEquals("Judul \\ dan \t tab", decoded.first().title)
    }

    @Test
    fun `entries are capped at the maximum`() {
        val store = ModFavorites.Store(MemoryStorage())
        store.load()
        repeat(ModFavorites.MAX_ENTRIES) { i ->
            assertTrue(store.add(entry(id = "hit:mods:$i", title = "Mod $i")))
        }
        assertFalse(store.add(entry(id = "hit:mods:extra", title = "Terlalu banyak")))
        assertEquals(ModFavorites.MAX_ENTRIES, store.count())
    }
}
