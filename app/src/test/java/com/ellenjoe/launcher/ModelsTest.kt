package com.ellenjoe.launcher

import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.decodePlayerProfiles
import com.ellenjoe.launcher.data.encodePlayerProfiles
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
    fun profileJsonRoundTripsLoaderVersionPin() {
        val profiles = listOf(
            PlayerProfile(
                "Sinh Tồn \"Bạn Bè\"", "1.21.4", "fabric", 3.5f, "OpenGL ES", "ellen",
                loaderVersion = "0.16.14"
            ),
            PlayerProfile("Chưa ghim", "1.20.1", "forge", 2f, "Vulkan (Zink)", "grass")
        )
        val encoded = encodePlayerProfiles(profiles)
        // JSON ghi rõ cả bản ghim lẫn trường rỗng (đọc lại không bị thiếu khoá).
        assertTrue(encoded.contains("\"loaderVersion\":\"0.16.14\""))
        assertTrue(encoded.contains("\"loaderVersion\":\"\""))
        assertEquals(profiles, decodePlayerProfiles(encoded))
        // Đọc lại lần hai vẫn nguyên vẹn (không trôi dữ liệu qua round-trip).
        assertEquals(profiles, decodePlayerProfiles(encodePlayerProfiles(decodePlayerProfiles(encoded))))
    }

    @Test
    fun profileJsonFromBeforePhase7DefaultsLoaderVersionToLatest() {
        // JSON cũ đúng định dạng org.json trước Phase 7: không có trường loaderVersion.
        val legacy = """[{"name":"Hồ sơ Ellen","version":"1.21.4","loader":"fabric",""" +
            """"ramGB":2.0,"renderer":"OpenGL ES","wallpaperPreset":"ellen"}]"""
        val decoded = decodePlayerProfiles(legacy)
        assertEquals(1, decoded.size)
        assertEquals("Hồ sơ Ellen", decoded[0].name)
        assertEquals("", decoded[0].loaderVersion)
        assertEquals(2f, decoded[0].ramGB)

        // Thiếu vài trường khác cũng rơi về mặc định như bản org.json cũ (optString/optDouble).
        val sparse = """[{"name":"X"}]"""
        val sparseDecoded = decodePlayerProfiles(sparse)
        assertEquals(1, sparseDecoded.size)
        assertEquals("1.21.4", sparseDecoded[0].version)
        assertEquals("fabric", sparseDecoded[0].loader)
        assertEquals("", sparseDecoded[0].loaderVersion)
    }

    @Test
    fun profileJsonDecodeRejectsGarbageAsEmpty() {
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles(null))
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles("  "))
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles("không phải json"))
        assertEquals(emptyList<PlayerProfile>(), decodePlayerProfiles("[]"))
        assertEquals(emptyList<PlayerProfile>(), encodePlayerProfiles(emptyList()).let { decodePlayerProfiles(it) })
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
