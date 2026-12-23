package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.ejmod.EjmodArchive
import com.israadev.nuxlauncher.core.ejmod.EjmodError
import com.israadev.nuxlauncher.core.ejmod.EjmodLimits
import com.israadev.nuxlauncher.core.ejmod.EjmodResult
import com.israadev.nuxlauncher.core.ejmod.errorOrNull
import com.israadev.nuxlauncher.core.ejmod.valueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EjmodArchiveTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun file(name: String = "mod.ejmod"): File = File(tmp.root, name)

    private fun code(result: EjmodResult<*>): String? = result.errorOrNull()?.code

    @Test
    fun `valid mod parses manifest theme and widgets`() {
        val archive = EjmodTestSupport.validEjmod(file())
        val content = EjmodArchive.read(archive, launcherVersion = "1.2.0").valueOrNull()

        assertNotNull(content)
        assertEquals(EjmodTestSupport.MOD_ID, content!!.pkg.manifest.id)
        assertEquals("Ellen Theme", content.pkg.manifest.name)
        assertEquals(listOf("theme", "hud.widgets"), content.pkg.manifest.permissions)
        assertEquals("6B4BD1", content.pkg.theme?.accentHex)
        assertEquals("C04B9C", content.pkg.theme?.accentEndHex)
        assertEquals(3, content.pkg.widgets.size)
        assertTrue(content.files.containsKey("widgets/notice.txt"))
        assertTrue(content.pkg.assets.containsKey("widgets/notice.txt"))
    }

    @Test
    fun `missing manifest is rejected`() {
        val archive = EjmodTestSupport.validEjmod(file(), manifest = null)
        assertEquals(EjmodError.MISSING_MANIFEST, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `invalid manifest is rejected`() {
        val brokenJson = EjmodTestSupport.validEjmod(file("a.ejmod"), manifest = "{ not json")
        assertEquals(EjmodError.INVALID_MANIFEST, code(EjmodArchive.read(brokenJson, "1.2.0")))

        val badId = EjmodTestSupport.validEjmod(file("b.ejmod"), manifest = EjmodTestSupport.manifest(id = "Bad Id"))
        assertEquals(EjmodError.INVALID_MANIFEST, code(EjmodArchive.read(badId, "1.2.0")))

        val noPermissionsField = EjmodTestSupport.writeZip(
            file("c.ejmod"),
            mapOf(
                "manifest.json" to """{"apiVersion":1,"id":"com.example.x","name":"X","version":"1.0.0","minLauncherVersion":"1.0.0","author":"A"}"""
            )
        )
        assertEquals(EjmodError.INVALID_MANIFEST, code(EjmodArchive.read(noPermissionsField, "1.2.0")))
    }

    @Test
    fun `zip slip entry is rejected`() {
        val archive = EjmodTestSupport.writeZip(
            file(),
            mapOf(
                "manifest.json" to EjmodTestSupport.manifest(),
                "../escape.txt" to "keluar dari folder"
            )
        )
        assertEquals(EjmodError.UNSAFE_ENTRY, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `backslash traversal entry is rejected`() {
        val archive = EjmodTestSupport.writeZip(
            file(),
            mapOf(
                "manifest.json" to EjmodTestSupport.manifest(),
                "widgets\\..\\..\\escape.txt" to "keluar"
            )
        )
        assertEquals(EjmodError.UNSAFE_ENTRY, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `oversized entry is rejected`() {
        val archive = EjmodTestSupport.validEjmod(file())
        val limits = EjmodLimits.Default.copy(maxEntryBytes = 16)
        assertEquals(EjmodError.TOO_LARGE, code(EjmodArchive.read(archive, "1.2.0", limits)))
    }

    @Test
    fun `too many entries is rejected`() {
        val archive = EjmodTestSupport.validEjmod(file())
        val limits = EjmodLimits.Default.copy(maxEntries = 1)
        assertEquals(EjmodError.TOO_MANY_ENTRIES, code(EjmodArchive.read(archive, "1.2.0", limits)))
    }

    @Test
    fun `corrupt zip is rejected`() {
        val archive = file().apply { writeText("ini bukan zip") }
        assertEquals(EjmodError.CORRUPT_ZIP, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `unsupported api version is rejected`() {
        val archive = EjmodTestSupport.validEjmod(
            file(),
            manifest = EjmodTestSupport.manifest(apiVersion = 2)
        )
        assertEquals(EjmodError.UNSUPPORTED_API, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `newer minimum launcher version is rejected`() {
        val archive = EjmodTestSupport.validEjmod(
            file(),
            manifest = EjmodTestSupport.manifest(minLauncherVersion = "9.0.0")
        )
        assertEquals(EjmodError.INCOMPATIBLE_VERSION, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `unknown permission is rejected`() {
        val archive = EjmodTestSupport.validEjmod(
            file(),
            manifest = EjmodTestSupport.manifest(permissions = listOf("theme", "execute-code"))
        )
        assertEquals(EjmodError.UNKNOWN_PERMISSION, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `resource without its permission is rejected`() {
        val archive = EjmodTestSupport.validEjmod(
            file(),
            manifest = EjmodTestSupport.manifest(permissions = listOf("hud.widgets"))
        )
        assertEquals(EjmodError.PERMISSION_MISSING, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `permission without its resource is rejected`() {
        val archive = EjmodTestSupport.validEjmod(file(), theme = null)
        assertEquals(EjmodError.MISSING_RESOURCE, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `invalid theme and hud are rejected`() {
        val badTheme = EjmodTestSupport.validEjmod(file("a.ejmod"), theme = """{"accent":"zzz"}""")
        assertEquals(EjmodError.INVALID_THEME, code(EjmodArchive.read(badTheme, "1.2.0")))

        val duplicateWidgets = EjmodTestSupport.validEjmod(
            file("b.ejmod"),
            hud = """{"widgets":[{"id":"same","label":"A","kind":"fps"},{"id":"same","label":"B","kind":"cps"}]}"""
        )
        assertEquals(EjmodError.INVALID_HUD, code(EjmodArchive.read(duplicateWidgets, "1.2.0")))
    }

    @Test
    fun `unexpected entry is rejected`() {
        val archive = EjmodTestSupport.validEjmod(
            file(),
            extra = mapOf("lib/evil.jar" to "bukan bagian ejmod")
        )
        assertEquals(EjmodError.UNEXPECTED_ENTRY, code(EjmodArchive.read(archive, "1.2.0")))
    }

    @Test
    fun `extracted folder is read with the same rules`() {
        val dir = File(tmp.root, "mod-folder").apply { mkdirs() }
        File(dir, "manifest.json").writeText(EjmodTestSupport.manifest(permissions = listOf("theme")))
        File(dir, "theme.json").writeText(EjmodTestSupport.theme())

        val pkg = EjmodArchive.readDirectory(dir, "1.2.0").valueOrNull()
        assertNotNull(pkg)
        assertEquals("6B4BD1", pkg!!.theme?.accentHex)

        File(dir, "extra.bin").writeText("tidak dikenal")
        assertEquals(EjmodError.UNEXPECTED_ENTRY, code(EjmodArchive.readDirectory(dir, "1.2.0")))
    }
}
