package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.wardrobe.SavedSkin
import com.israadev.nuxlauncher.core.wardrobe.SkinModel
import com.israadev.nuxlauncher.core.wardrobe.WardrobeState
import com.israadev.nuxlauncher.core.wardrobe.WardrobeStorage
import com.israadev.nuxlauncher.core.wardrobe.WardrobeStore
import com.israadev.nuxlauncher.core.wardrobe.WardrobeStore.AddSkinResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Aturan WardrobeStore: bolak-balik teks, duplikat, baris rusak, dan batas ukuran.
 * Semuanya murni JVM, tanpa Android.
 */
class WardrobeStoreTest {

    private val capes = setOf("none", "migrator", "vanilla")

    private fun store(
        storage: WardrobeStorage,
        maxSkins: Int = WardrobeStore.MAX_SAVED_SKINS
    ) = WardrobeStore(storage = storage, allowedCapeIds = capes, maxSkins = maxSkins)

    private fun skin(
        id: String,
        path: String = "/data/skins/$id.png",
        name: String = "Skin $id",
        model: SkinModel = SkinModel.CLASSIC,
        savedAt: Long = 1_700_000_000_000L
    ) = SavedSkin(id = id, name = name, model = model, filePath = path, savedAt = savedAt)

    private class MemoryStorage(var text: String? = null) : WardrobeStorage {
        var writes = 0
        override fun read(): String? = text
        override fun write(text: String) {
            this.text = text
            writes++
        }
    }

    private class BrokenStorage : WardrobeStorage {
        override fun read(): String? = throw IllegalStateException("berkas rusak")
        override fun write(text: String) = throw IllegalStateException("penuh")
    }

    // ------------------------------------------------------------------ bolak-balik

    @Test
    fun `save lalu load mengembalikan isi yang sama`() {
        val storage = MemoryStorage()
        val wardrobe = store(storage)
        val state = WardrobeState(
            savedSkins = listOf(
                skin("skin_1", model = SkinModel.SLIM),
                skin("skin_2", path = "/data/skins/lain.png", name = "Nama Dengan Spasi")
            ),
            selectedCapeId = "migrator"
        )

        assertTrue(wardrobe.save(state))
        assertEquals(1, storage.writes)
        assertEquals(state, wardrobe.load())
    }

    @Test
    fun `jubah tak dikenal saat dimuat diganti tanpa jubah`() {
        val storage = MemoryStorage(
            "EJWARDROBE 1\ncape\tjubah_hilang\nskin\tskin_1\tclassic\t5\tNama\t/data/a.png\n"
        )
        val loaded = store(storage).load()
        assertEquals(WardrobeStore.NO_CAPE, loaded.selectedCapeId)
        assertEquals(1, loaded.savedSkins.size)
    }

    // ------------------------------------------------------------------ duplikat

    @Test
    fun `id yang sama mengganti entri lama di tempatnya`() {
        val wardrobe = store(MemoryStorage())
        val awal = WardrobeState(savedSkins = listOf(skin("skin_1", path = "/data/a.png")))
        val baru = skin("skin_1", path = "/data/b.png", name = "Versi Baru", model = SkinModel.SLIM)

        val hasil = wardrobe.addSkin(awal, baru)

        val added = hasil as AddSkinResult.Added
        assertTrue(added.replaced)
        assertEquals(1, added.state.savedSkins.size)
        assertEquals(baru, added.state.savedSkins.single())
    }

    @Test
    fun `jalur berkas yang sama dengan id lain ditolak`() {
        val wardrobe = store(MemoryStorage())
        val awal = WardrobeState(savedSkins = listOf(skin("skin_1", path = "/data/sama.png")))

        val hasil = wardrobe.addSkin(awal, skin("skin_2", path = "/data/sama.png"))

        assertEquals(AddSkinResult.Rejected(AddSkinResult.Reason.DUPLICATE), hasil)
    }

    @Test
    fun `mengganti id lama tidak menyisakan jalur kembar`() {
        val wardrobe = store(MemoryStorage())
        val awal = WardrobeState(
            savedSkins = listOf(
                skin("lama", path = "/data/a.png"),
                skin("lain", path = "/data/sama.png")
            )
        )

        val hasil = wardrobe.addSkin(awal, skin("lama", path = "/data/sama.png")) as AddSkinResult.Added

        assertTrue(hasil.replaced)
        assertEquals(listOf("lama"), hasil.state.savedSkins.map { it.id })
        assertEquals("/data/sama.png", hasil.state.savedSkins.single().filePath)
    }

    // ------------------------------------------------------------------ baris rusak

    @Test
    fun `dokumen tanpa header dianggap kosong`() {
        val storage = MemoryStorage(
            "cape\tmigrator\nskin\tskin_1\tclassic\t5\tNama\t/data/a.png\n"
        )
        assertEquals(WardrobeState(), store(storage).load())
    }

    @Test
    fun `baris rusak dilewati tanpa menghapus baris yang benar`() {
        val storage = MemoryStorage(
            "EJWARDROBE 1\n" +
                "cape\tbukan_jubah\n" +
                "skin\tid dengan spasi\tclassic\t1\tNama\t/data/x.png\n" +
                "skin\tkurang_kolom\tclassic\t1\tNama\n" +
                "skin\tmodel_salah\tultra\t1\tNama\t/data/y.png\n" +
                "skin\twaktu_salah\tclassic\tkemarin\tNama\t/data/z.png\n" +
                "skin\tnama_kosong\tclassic\t1\t\t/data/k.png\n" +
                "skin\tjalur_kosong\tclassic\t1\tNama\t\n" +
                "skin\tbaik_1\tclassic\t10\tSkin Baik\t/data/baik.png\n" +
                "skin\tbaik_1\tclassic\t11\tDuplikat Id\t/data/lain.png\n" +
                "skin\tbaik_2\tclassic\t12\tDuplikat Jalur\t/data/baik.png\n" +
                "baris_tak_dikenal\tsaja\n"
        )

        val loaded = store(storage).load()

        assertEquals(WardrobeStore.NO_CAPE, loaded.selectedCapeId)
        assertEquals(listOf("baik_1"), loaded.savedSkins.map { it.id })
        assertEquals("Skin Baik", loaded.savedSkins.single().name)
        assertEquals(10L, loaded.savedSkins.single().savedAt)
    }

    // ------------------------------------------------------------------ batas

    @Test
    fun `pemuatan berhenti di batas jumlah skin`() {
        val lines = buildString {
            append("EJWARDROBE 1\n")
            repeat(5) { i -> append("skin\ts$i\tclassic\t$i\tNama $i\t/data/$i.png\n") }
        }
        val loaded = store(MemoryStorage(lines), maxSkins = 2).load()
        assertEquals(listOf("s0", "s1"), loaded.savedSkins.map { it.id })
    }

    @Test
    fun `menambah saat penuh ditolak dengan LIMIT`() {
        val wardrobe = store(MemoryStorage(), maxSkins = 1)
        val penuh = WardrobeState(savedSkins = listOf(skin("skin_1")))

        val hasil = wardrobe.addSkin(penuh, skin("skin_2"))

        assertEquals(AddSkinResult.Rejected(AddSkinResult.Reason.LIMIT), hasil)
    }

    @Test
    fun `nama dan jalur kepanjangan ditolak`() {
        val wardrobe = store(MemoryStorage())
        val kosong = WardrobeState()

        val nama = wardrobe.addSkin(kosong, skin("a", name = "x".repeat(WardrobeStore.MAX_NAME_CHARS + 1)))
        val jalur = wardrobe.addSkin(kosong, skin("b", path = "/" + "x".repeat(WardrobeStore.MAX_PATH_CHARS)))

        assertEquals(AddSkinResult.Rejected(AddSkinResult.Reason.INVALID_NAME), nama)
        assertEquals(AddSkinResult.Rejected(AddSkinResult.Reason.INVALID_PATH), jalur)
    }

    @Test
    fun `waktu negatif dan id tidak sah ditolak`() {
        val wardrobe = store(MemoryStorage())
        val kosong = WardrobeState()

        val waktu = wardrobe.addSkin(kosong, skin("a", savedAt = -1))
        val id = wardrobe.addSkin(kosong, skin("id dengan spasi"))

        assertEquals(AddSkinResult.Rejected(AddSkinResult.Reason.INVALID_TIME), waktu)
        assertEquals(AddSkinResult.Rejected(AddSkinResult.Reason.INVALID_ID), id)
    }

    @Test
    fun `dokumen raksasa ditolak seluruhnya`() {
        val storage = MemoryStorage("EJWARDROBE 1\n" + "x".repeat(WardrobeStore.MAX_DOCUMENT_CHARS))
        assertEquals(WardrobeState(), store(storage).load())
    }

    // ------------------------------------------------------------------ jubah

    @Test
    fun `jubah hanya boleh id yang dikenal`() {
        val wardrobe = store(MemoryStorage())
        val awal = WardrobeState()

        assertEquals("migrator", wardrobe.selectCape(awal, "migrator")?.selectedCapeId)
        assertNull(wardrobe.selectCape(awal, "jubah_liar"))
    }

    // ------------------------------------------------------------------ penyimpanan gagal

    @Test
    fun `penyimpanan rusak tidak melempar`() {
        val wardrobe = store(BrokenStorage())

        assertEquals(WardrobeState(), wardrobe.load())
        assertFalse(wardrobe.save(WardrobeState()))
    }

    @Test
    fun `save menolak keadaan tidak valid`() {
        val storage = MemoryStorage()
        val wardrobe = store(storage)
        val ganda = WardrobeState(
            savedSkins = listOf(
                skin("sama", path = "/data/a.png"),
                skin("sama", path = "/data/b.png")
            )
        )

        assertFalse(wardrobe.save(ganda))
        assertFalse(wardrobe.save(WardrobeState(selectedCapeId = "tidak_ada")))
        assertEquals(0, storage.writes)
    }
}
