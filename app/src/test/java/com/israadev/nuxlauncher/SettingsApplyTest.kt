package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.perf.ConfigDoctor
import com.israadev.nuxlauncher.core.settings.lowEndSettings
import com.israadev.nuxlauncher.core.settings.mergedFixMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsApplyTest {

    @Test
    fun `mergedFixMessages returns one when only settings message exists`() {
        val result = mergedFixMessages(listOf("RAM"), emptyList())
        assertEquals(1, result.size)
    }

    @Test
    fun `mergedFixMessages merges two sources without duplicate ids`() {
        val issueA = ConfigDoctor.DiagnosticIssue(
            id = "ram_high",
            title = "RAM cao",
            detail = "detail",
            severity = ConfigDoctor.Severity.WARN
        )
        val issueADup = issueA.copy(title = "RAM cao duplicate")
        val issueB = ConfigDoctor.DiagnosticIssue(
            id = "storage_low",
            title = "Bộ nhớ thấp",
            detail = "detail",
            severity = ConfigDoctor.Severity.WARN
        )
        val result = mergedFixMessages(listOf("RAM đã sửa"), listOf(issueA, issueADup, issueB))
        // 1 settings message + 2 unique issue ids = 3
        assertEquals(3, result.size)
        assertTrue(result.contains("RAM đã sửa"))
    }

    @Test
    fun `lowEndSettings disables mode and restores defaults`() {
        val base = LauncherSettings(
            lowEndMode = true,
            uiAnimations = false,
            skinAnimationEnabled = false,
            resolutionRatio = 75,
            ramMb = 1024,
            generalGcMode = "serial"
        )
        val result = lowEndSettings(base, enabled = false, totalRamMb = 4096)
        assertFalse(result.lowEndMode)
        assertTrue(result.uiAnimations)
        assertTrue(result.skinAnimationEnabled)
        assertEquals(100, result.resolutionRatio)
    }

    @Test
    fun `lowEndSettings enables low-end constraints`() {
        val base = LauncherSettings(
            lowEndMode = false,
            uiAnimations = true,
            skinAnimationEnabled = true,
            resolutionRatio = 100,
            ramMb = 3000
        )
        val result = lowEndSettings(base, enabled = true, totalRamMb = 4096)
        assertTrue(result.lowEndMode)
        assertFalse(result.skinAnimationEnabled)
        assertTrue(result.resolutionRatio <= 75)
    }
}
