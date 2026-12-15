package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.formatRamGB
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsTest {

    @Test
    fun javaRuntimeMatchesMinecraftEra() {
        assertEquals("Java 21", suggestedJavaRuntime("1.21.4"))
        assertEquals("Java 21", suggestedJavaRuntime("1.21.1"))
        assertEquals("Java 21", suggestedJavaRuntime("1.20.6"))
        assertEquals("Java 17", suggestedJavaRuntime("1.20.1"))
        assertEquals("Java 17", suggestedJavaRuntime("1.19.4"))
        assertEquals("Java 17", suggestedJavaRuntime("1.18.2"))
        assertEquals("Java 17", suggestedJavaRuntime("1.17.1"))
        assertEquals("Java 8", suggestedJavaRuntime("1.16.5"))
        assertEquals("Java 8", suggestedJavaRuntime("1.12.2"))
    }

    @Test
    fun ramFormattingHasNoDoubleUnit() {
        assertEquals("2 GB", formatRamGB(2f))
        assertEquals("2.5 GB", formatRamGB(2.5f).replace(',', '.'))
        assertTrue(formatRamGB(4f).count { it == 'G' } == 1)
    }

    @Test
    fun byteFormattingScales() {
        assertEquals("512 B", formatBytes(512))
        assertTrue(formatBytes(2048).startsWith("2"))
        assertTrue(formatBytes(5L * 1024 * 1024).contains("MB"))
    }

    @Test
    fun contentTabsMapToFolders() {
        assertEquals("mods", ContentTab.MOD.targetFolder)
        assertEquals("modpacks", ContentTab.MODPACK.targetFolder)
        assertEquals("shaderpacks", ContentTab.SHADER.targetFolder)
        assertEquals("resourcepacks", ContentTab.RESPACK.targetFolder)
        assertEquals("saves", ContentTab.WORLD.targetFolder)
    }
}
