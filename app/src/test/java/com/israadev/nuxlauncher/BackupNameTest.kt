package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.instance.resolveInstanceImportName
import com.israadev.nuxlauncher.core.settings.isValidSettingsBackupJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupNameTest {

    @Test
    fun `resolveInstanceImportName returns suffix when duplicate exists`() {
        val existing = setOf("MyPack", "MyPack (2)", "Other")
        val resolved = resolveInstanceImportName("MyPack", existing)
        assertEquals("MyPack (3)", resolved)
        assertFalse(existing.contains(resolved))
    }

    @Test
    fun `resolveInstanceImportName keeps name when no conflict`() {
        val resolved = resolveInstanceImportName("FreshPack", setOf("MyPack"))
        assertEquals("FreshPack", resolved)
    }

    @Test
    fun `invalid settings backup schema is rejected`() {
        assertFalse(isValidSettingsBackupJson("{}"))
        assertFalse(isValidSettingsBackupJson("not-json"))
        assertFalse(isValidSettingsBackupJson("{\"schema\":\"wrong\",\"settings\":{}}"))
        // valid schema marker
        val valid = """
            {"schema":"ellenjoe-settings-backup","version":1,"settings":{"ramMb":2048}}
        """.trimIndent()
        assertTrue(isValidSettingsBackupJson(valid))
    }
}
