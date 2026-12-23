package com.israadev.nuxlauncher.assistant2d

import com.israadev.nuxlauncher.core.assistant2d.AssistantKeyValueStore
import com.israadev.nuxlauncher.core.assistant2d.AssistantOutfitPersistence
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pilihan seragam: simpan lalu baca kembali, dan nilai rusak kembali ke bawaan. */
class AssistantOutfitPersistenceTest {

    private class FakeStore : AssistantKeyValueStore {
        val map = mutableMapOf<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) {
            map[key] = value
        }
    }

    @Test
    fun `every outfit survives a save and load round trip`() {
        val store = FakeStore()
        val persistence = AssistantOutfitPersistence(store)
        for (outfit in EllenOutfit.entries) {
            persistence.save(outfit)
            assertEquals(outfit, persistence.load())
        }
    }

    @Test
    fun `empty store loads the default outfit`() {
        assertEquals(EllenOutfit.Default, AssistantOutfitPersistence(FakeStore()).load())
    }

    @Test
    fun `unknown or blank value loads the default outfit`() {
        val store = FakeStore()
        val persistence = AssistantOutfitPersistence(store)
        store.map[AssistantOutfitPersistence.KEY] = "tidak_ada"
        assertEquals(EllenOutfit.Default, persistence.load())
        store.map[AssistantOutfitPersistence.KEY] = "   "
        assertEquals(EllenOutfit.Default, persistence.load())
    }

    @Test
    fun `stored id is read case-insensitively`() {
        val store = FakeStore()
        store.map[AssistantOutfitPersistence.KEY] = "SHARK_NIGHT"
        assertEquals(EllenOutfit.SHARK_NIGHT, AssistantOutfitPersistence(store).load())
    }
}
