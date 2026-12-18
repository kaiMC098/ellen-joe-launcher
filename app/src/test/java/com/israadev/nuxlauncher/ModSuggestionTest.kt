package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.mods.shouldConfirmBeforeLaunch
import com.israadev.nuxlauncher.core.mods.supportsMcVersion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModSuggestionTest {

    @Test
    fun `supportsMcVersion handles plus and x ranges`() {
        assertTrue(supportsMcVersion("1.21+", "1.21.1"))
        assertFalse(supportsMcVersion("1.21+", "1.20.4"))
        assertTrue(supportsMcVersion("1.20.x", "1.20.4"))
    }

    @Test
    fun `shouldConfirmBeforeLaunch detects sodium embeddium conflict`() {
        val jars = listOf("sodium-fabric-0.5.8.jar", "embeddium-0.3.0.jar")
        assertTrue(shouldConfirmBeforeLaunch(jars))
    }
}
