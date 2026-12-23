package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.extension.HudProfile
import com.israadev.nuxlauncher.core.hud.FileHudDefaultProfileStore
import com.israadev.nuxlauncher.core.hud.FileHudProfileRepository
import com.israadev.nuxlauncher.core.hud.HudElementCatalog
import com.israadev.nuxlauncher.core.hud.HudProfileManager
import com.israadev.nuxlauncher.core.hud.HudProfileResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class HudProfileManagerTest {

    private val instance = "inst_1"
    private val other = "inst_2"

    /** Id dan waktu yang bisa ditebak supaya hasil tes sama setiap kali. */
    private class Fixed(seed: Int = 0) {
        var n = seed
        fun id(): String = "hud_${++n}"
        fun time(): Long = 1_000L + n
    }

    private fun manager(
        repo: FileHudProfileRepository = FileHudProfileRepository(tempDir()),
        defaults: FileHudDefaultProfileStore = FileHudDefaultProfileStore(File(tempDir(), "defaults.json")),
        fixed: Fixed = Fixed()
    ) = HudProfileManager(repo, defaults, fixed::id, fixed::time)

    private fun tempDir(): File = Files.createTempDirectory("hud-profile").toFile()

    private fun ok(result: HudProfileResult): HudProfile {
        assertTrue("expected Ok but was $result", result is HudProfileResult.Ok)
        return (result as HudProfileResult.Ok).profile
    }

    @Test
    fun `create duplicate rename and delete keep one entry per id`() {
        val m = manager()
        val first = ok(m.create(instance, "Main"))
        assertEquals("hud_1", first.id)
        assertEquals(2, first.elements.size)
        assertEquals(1_001L, first.updatedAt)

        val dup = ok(m.duplicate(instance, first.id))
        assertEquals("hud_2", dup.id)
        assertEquals("Main (salinan)", dup.name)
        assertEquals(first.elements, dup.elements)
        assertEquals(2, m.list(instance).size)

        val renamed = ok(m.rename(instance, dup.id, "  Kedua  "))
        assertEquals("Kedua", renamed.name)
        assertEquals(dup.id, renamed.id)

        assertTrue(m.delete(instance, renamed.id))
        assertFalse(m.delete(instance, renamed.id))
        assertEquals(listOf("Main"), m.list(instance).map { it.name })
    }

    @Test
    fun `names are unique per instance and blank names fall back`() {
        val m = manager()
        val a = ok(m.create(instance, "HUD"))
        val b = ok(m.create(instance, "HUD"))
        val c = ok(m.create(instance, "HUD"))
        assertEquals("HUD", a.name)
        assertEquals("HUD (2)", b.name)
        assertEquals("HUD (3)", c.name)
        assertEquals("Profil HUD", ok(m.create(instance, "   ")).name)
        // Instance lain punya ruang nama sendiri.
        assertEquals("HUD", ok(m.create(other, "HUD")).name)
    }

    @Test
    fun `default profile is per instance and cleared when deleted`() {
        val m = manager()
        val a = ok(m.create(instance, "Satu"))
        val b = ok(m.create(instance, "Dua"))
        assertNull(m.defaultProfileId(instance))
        assertTrue(m.setDefault(instance, b.id))
        assertEquals(b.id, m.defaultProfileId(instance))
        assertEquals("Dua", m.defaultProfile(instance)?.name)
        assertNull(m.defaultProfileId(other))

        assertTrue(m.delete(instance, b.id))
        assertNull(m.defaultProfileId(instance))
        assertNull(m.defaultProfile(instance))

        // Profil yang tidak ada tidak bisa dijadikan bawaan.
        assertFalse(m.setDefault(instance, "hud_tidak_ada"))
        assertTrue(m.setDefault(instance, a.id))
        assertTrue(m.setDefault(instance, null))
        assertNull(m.defaultProfileId(instance))
    }

    @Test
    fun `json round trip through export and import`() {
        val m = manager()
        val source = ok(
            m.create(
                instance,
                "Dengan aksi",
                elements = listOf(
                    HudElement(
                        id = "virtual_mouse",
                        kind = HudElementCatalog.ACTION_VIRTUAL_MOUSE,
                        xPercent = 91.5f,
                        yPercent = 12.25f,
                        properties = mapOf(HudElementCatalog.PROPERTY_ACTION to HudElementCatalog.ACTION_TOGGLE)
                    )
                )
            )
        )
        val json = m.exportJson(instance, source.id)
        assertNotNull(json)

        val imported = ok(m.importJson(other, json!!))
        assertEquals(other, imported.instanceId)
        assertTrue(imported.id != source.id)
        assertEquals(source.elements, imported.elements)
        assertEquals(source.name, imported.name)

        // Id baru: impor dua kali tidak menimpa.
        val again = ok(m.importJson(other, json))
        assertTrue(again.id != imported.id)
        assertEquals("Dengan aksi (2)", again.name)
        assertEquals(2, m.list(other).size)
    }

    @Test
    fun `malformed or invalid json is rejected with a message`() {
        val m = manager()
        assertTrue(m.importJson(instance, "bukan json") is HudProfileResult.Error)
        assertTrue(m.importJson(instance, "{}") is HudProfileResult.Error)
        assertTrue(
            m.importJson(instance, """{"id":"bad id","name":"x"}""") is HudProfileResult.Error
        )
        // Elemen di luar batas ditolak validasi, bukan diterima diam-diam.
        assertTrue(
            m.importJson(
                instance,
                """{"id":"p1","name":"x","elements":[{"id":"fps","kind":"fps","xPercent":200}]}"""
            ) is HudProfileResult.Error
        )
        assertTrue(m.list(instance).isEmpty())
    }

    @Test
    fun `file repository stores per instance and skips broken files`() {
        val root = tempDir()
        val repo = FileHudProfileRepository(root)
        val profile = HudProfile(
            id = "hud_a",
            name = "A",
            instanceId = instance,
            elements = listOf(HudElement(id = "fps", kind = "fps")),
            updatedAt = 1L
        )
        assertTrue(repo.save(profile))
        assertTrue(repo.save(profile.copy(id = "hud_b", name = "B", instanceId = other)))
        assertEquals(listOf("A"), repo.list(instance).map { it.name })
        assertEquals(listOf("B"), repo.list(other).map { it.name })

        // Berkas rusak / bukan profil diabaikan, bukan crash.
        val dir = File(root, repo.groupDir(instance))
        File(dir, "hud_rusak.json").writeText("bukan json")
        File(dir, "hud_besar.json").writeText("{}".repeat(600_000))
        assertEquals(listOf("A"), repo.list(instance).map { it.name })

        assertTrue(repo.delete(instance, "hud_a"))
        assertFalse(repo.delete(instance, "hud_a"))
        assertTrue(repo.list(instance).isEmpty())
    }

    @Test
    fun `file repository rejects invalid profiles and sanitizes instance folders`() {
        val repo = FileHudProfileRepository(tempDir())
        assertFalse(repo.save(HudProfile(id = "bad id", name = "x")))
        assertEquals("inst_1", repo.groupDir("inst_1"))
        assertEquals("global", repo.groupDir(""))
        assertEquals("global", repo.groupDir("../../../"))
        assertEquals("a_b", repo.groupDir("a b"))
    }

    @Test
    fun `default store persists and tolerates a broken file`() {
        val file = File(tempDir(), "defaults.json")
        val store = FileHudDefaultProfileStore(file)
        assertNull(store.get(instance))
        assertTrue(store.set(instance, "hud_1"))
        assertTrue(store.set(other, "hud_2"))
        assertEquals("hud_1", FileHudDefaultProfileStore(file).get(instance))
        assertEquals("hud_2", FileHudDefaultProfileStore(file).get(other))

        assertTrue(store.set(instance, null))
        assertNull(store.get(instance))

        file.writeText("bukan json")
        assertNull(store.get(other))
    }

    @Test
    fun `element catalog offers the virtual mouse action`() {
        val existing = listOf(HudElement(id = "virtual_mouse", kind = "fps"))
        val mouse = HudElementCatalog.newElement(
            HudElementCatalog.ACTION_VIRTUAL_MOUSE,
            existing = existing
        )
        assertNotNull(mouse)
        assertEquals("virtual_mouse_2", mouse!!.id)
        assertEquals(
            HudElementCatalog.ACTION_TOGGLE,
            mouse.properties[HudElementCatalog.PROPERTY_ACTION]
        )
        assertTrue(HudElementCatalog.isVirtualMouse(mouse))

        // Jenis tak dikenal tidak membuat elemen, dan batas profil dihormati.
        assertNull(HudElementCatalog.newElement("tidak_dikenal"))
        val full = (0 until HudProfile.MAX_ELEMENTS).map { HudElement(id = "e$it", kind = "fps") }
        assertNull(HudElementCatalog.newElement(HudElementCatalog.FPS, existing = full))
    }
}
