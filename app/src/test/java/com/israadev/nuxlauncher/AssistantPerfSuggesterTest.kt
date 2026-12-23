package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.assistant.AssistantPerfSuggester
import com.israadev.nuxlauncher.core.assistant.DeviceSpecs
import com.israadev.nuxlauncher.core.assistant.PerfTopic
import com.israadev.nuxlauncher.core.assistant.RendererOption
import com.israadev.nuxlauncher.core.settings.SettingsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saran performa lokal dari spek HP (tanpa AI). */
class AssistantPerfSuggesterTest {

    private val renderers = listOf(
        RendererOption("krypton", "Krypton", "Stabil untuk Mali & Adreno", adrenoRecommended = true, maliRecommended = true),
        RendererOption("freedreno", "Freedreno", "Khusus Adreno/Turnip", adrenoRecommended = true),
        RendererOption("gl4es", "GL4ES", "MC lama")
    )

    @Test
    fun `recommended ram follows SettingsManager and is suggested when different`() {
        val specs = DeviceSpecs(totalRamMb = 6144, cpuCores = 8, currentRamMb = 1024)
        val suggestions = AssistantPerfSuggester.suggest(specs)
        val ram = suggestions.first { it.topic == PerfTopic.RAM }
        assertTrue(ram.title.contains(SettingsManager.recommendedRamMb(6144).toString()))
    }

    @Test
    fun `no ram suggestion when the current value is already recommended`() {
        val ram = SettingsManager.recommendedRamMb(8192)
        val specs = DeviceSpecs(totalRamMb = 8192, cpuCores = 8, currentRamMb = ram)
        val suggestions = AssistantPerfSuggester.suggest(specs)
        assertFalse(suggestions.any { it.topic == PerfTopic.RAM })
    }

    @Test
    fun `resolution is suggested from the real screen size`() {
        val specs = DeviceSpecs(
            totalRamMb = 4096,
            cpuCores = 8,
            screenMinSidePx = 1080,
            currentResolutionRatio = 100
        )
        val expected = SettingsManager.recommendedResolutionRatio(4096, 1080)
        val res = AssistantPerfSuggester.suggest(specs).first { it.topic == PerfTopic.RESOLUTION }
        assertTrue(res.title.contains("$expected%"))
        assertTrue(expected < 100)
    }

    @Test
    fun `adreno picks an adreno renderer and mali keeps krypton`() {
        val adreno = AssistantPerfSuggester.suggest(
            DeviceSpecs(totalRamMb = 8192, cpuCores = 8, gpuVendor = "Adreno", currentRendererId = "auto"),
            renderers = renderers
        ).first { it.topic == PerfTopic.RENDERER }
        assertTrue(adreno.title.contains("Freedreno") || adreno.title.contains("Krypton"))

        val mali = AssistantPerfSuggester.suggest(
            DeviceSpecs(totalRamMb = 8192, cpuCores = 8, gpuVendor = "Mali", currentRendererId = "auto"),
            renderers = renderers
        ).first { it.topic == PerfTopic.RENDERER }
        assertTrue(mali.title.contains("Krypton"))
    }

    @Test
    fun `fps cap scales with ram and is skipped when already low enough`() {
        assertEquals(60, AssistantPerfSuggester.suggestedFpsCap(2048))
        assertEquals(90, AssistantPerfSuggester.suggestedFpsCap(5000))
        assertEquals(120, AssistantPerfSuggester.suggestedFpsCap(8192))

        val unlimited = DeviceSpecs(totalRamMb = 2048, cpuCores = 4, currentFpsCap = 0)
        assertTrue(AssistantPerfSuggester.suggest(unlimited).any { it.topic == PerfTopic.FPS })

        val capped = DeviceSpecs(totalRamMb = 2048, cpuCores = 4, currentFpsCap = 30)
        assertFalse(AssistantPerfSuggester.suggest(capped).any { it.topic == PerfTopic.FPS })
    }

    @Test
    fun `mod ideas are included but limited to three`() {
        val ideas = (1..5).map { "Mod $it" to "Ringkasan $it" }
        val suggestions = AssistantPerfSuggester.suggest(
            DeviceSpecs(totalRamMb = 4096, cpuCores = 8),
            modIdeas = ideas
        )
        val mods = suggestions.filter { it.topic == PerfTopic.MOD }
        assertEquals(3, mods.size)
        assertEquals("Mod FPS: Mod 1", mods.first().title)
    }

    @Test
    fun `limit is respected and zero returns nothing`() {
        val specs = DeviceSpecs(totalRamMb = 4096, cpuCores = 8, screenMinSidePx = 1080)
        assertEquals(2, AssistantPerfSuggester.suggest(specs, renderers, listOf("A" to "B"), limit = 2).size)
        assertTrue(AssistantPerfSuggester.suggest(specs, renderers, limit = 0).isEmpty())
    }
}
