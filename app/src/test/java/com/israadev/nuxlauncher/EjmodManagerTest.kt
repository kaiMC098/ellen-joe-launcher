package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.ejmod.EjmodError
import com.israadev.nuxlauncher.core.ejmod.EjmodManager
import com.israadev.nuxlauncher.core.ejmod.errorOrNull
import com.israadev.nuxlauncher.core.ejmod.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EjmodManagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun manager(version: String = "1.2.0") = EjmodManager(tmp.root, version)

    private fun archive(
        id: String = EjmodTestSupport.MOD_ID,
        name: String = "Ellen Theme",
        permissions: List<String> = listOf("theme", "hud.widgets")
    ): File {
        val source = File(tmp.root, "src-$id.ejmod")
        if (source.exists()) source.delete()
        return EjmodTestSupport.validEjmod(
            source,
            manifest = EjmodTestSupport.manifest(id = id, name = name, permissions = permissions)
        )
    }

    @Test
    fun `enable disable state round trips across manager instances`() {
        val first = manager()
        val installed = first.install(archive())
        assertEquals(EjmodTestSupport.MOD_ID, installed.valueOrNull()?.id)
        assertTrue("mod baru langsung aktif", installed.valueOrNull()?.enabled == true)
        assertTrue(first.isEnabled(EjmodTestSupport.MOD_ID))

        assertTrue(first.disable(EjmodTestSupport.MOD_ID))
        val second = manager()
        assertFalse("flag tersimpan di state.json", second.isEnabled(EjmodTestSupport.MOD_ID))

        assertTrue(second.enable(EjmodTestSupport.MOD_ID))
        val third = manager()
        assertTrue(third.isEnabled(EjmodTestSupport.MOD_ID))
        assertEquals(1, third.listInstalled().size)
        assertTrue(third.listInstalled().single().enabled)
    }

    @Test
    fun `duplicate id is rejected unless replacing`() {
        val m = manager()
        m.install(archive())
        assertEquals(EjmodError.DUPLICATE_ID, m.install(archive()).errorOrNull()?.code)

        val replaced = m.install(archive(name = "Ellen Theme 2"), replace = true)
        assertEquals("Ellen Theme 2", replaced.valueOrNull()?.name)
        assertEquals(1, m.listInstalled().size)
    }

    @Test
    fun `corrupt archive is rejected without creating a folder`() {
        val bad = File(tmp.root, "bad.ejmod").apply { writeText("bukan zip") }
        val result = manager().install(bad)
        assertEquals(EjmodError.CORRUPT_ZIP, result.errorOrNull()?.code)
        assertTrue(manager().listInstalled().isEmpty())
    }

    @Test
    fun `uninstall removes folder and state`() {
        val m = manager()
        m.install(archive())
        assertTrue(File(tmp.root, EjmodTestSupport.MOD_ID).isDirectory)

        assertTrue(m.uninstall(EjmodTestSupport.MOD_ID))
        assertFalse(File(tmp.root, EjmodTestSupport.MOD_ID).exists())
        assertFalse(m.uninstall(EjmodTestSupport.MOD_ID))
        assertTrue(m.listInstalled().isEmpty())
    }

    @Test
    fun `broken folder is listed but cannot be enabled`() {
        val m = manager()
        m.install(archive())
        File(tmp.root, "${EjmodTestSupport.MOD_ID}/manifest.json").writeText("rusak")

        val entry = m.listInstalled().single()
        assertFalse(entry.healthy)
        assertNotNull(entry.error)
        assertFalse(entry.enabled)
        assertFalse(m.enable(EjmodTestSupport.MOD_ID))
    }

    @Test
    fun `conflicts reports two enabled theme mods`() {
        val m = manager()
        m.install(archive(id = "com.example.alpha", name = "Alpha"))
        m.install(archive(id = "com.example.beta", name = "Beta"))

        val conflicts = m.conflicts()
        assertEquals(1, conflicts.size)
        assertEquals(
            setOf("com.example.alpha", "com.example.beta"),
            conflicts.single().ids.toSet()
        )

        m.disable("com.example.beta")
        assertTrue(m.conflicts().isEmpty())
    }

    @Test
    fun `corrupt state file does not break listing`() {
        val m = manager()
        m.install(archive())
        File(tmp.root, EjmodManager.STATE_FILE).writeText("{ rusak")
        assertEquals(1, m.listInstalled().size)
        assertFalse(m.isEnabled(EjmodTestSupport.MOD_ID))
    }
}
