package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.ejmod.EjmodEffectSink
import com.israadev.nuxlauncher.core.ejmod.EjmodHudPresets
import com.israadev.nuxlauncher.core.ejmod.EjmodHudWidget
import com.israadev.nuxlauncher.core.ejmod.EjmodLogLevel
import com.israadev.nuxlauncher.core.ejmod.EjmodLogger
import com.israadev.nuxlauncher.core.ejmod.EjmodManager
import com.israadev.nuxlauncher.core.ejmod.EjmodRuntime
import com.israadev.nuxlauncher.core.ejmod.EjmodThemePreset
import com.israadev.nuxlauncher.core.hud.HudElementCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class EjmodRuntimeTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun manager() = EjmodManager(tmp.root, "1.2.0")

    private fun archive(id: String = EjmodTestSupport.MOD_ID, name: String = "Ellen Theme"): File {
        val source = File(tmp.root, "src-$id.ejmod")
        if (source.exists()) source.delete()
        return EjmodTestSupport.validEjmod(source, manifest = EjmodTestSupport.manifest(id = id, name = name))
    }

    private class FakeSink : EjmodEffectSink {
        val themes = mutableListOf<Pair<String, EjmodThemePreset>>()
        val hud = mutableListOf<Pair<String, List<EjmodHudWidget>>>()
        var clearThemeCalls = 0
        var clearHudCalls = 0
        var failTheme = false
        var failHud = false

        override fun applyTheme(modId: String, theme: EjmodThemePreset) {
            if (failTheme) throw IllegalStateException("tema gagal")
            themes += modId to theme
        }

        override fun clearTheme() {
            clearThemeCalls++
        }

        override fun setHudWidgets(modId: String, widgets: List<EjmodHudWidget>) {
            if (failHud) throw IllegalStateException("hud gagal")
            hud += modId to widgets
        }

        override fun clearHudWidgets() {
            clearHudCalls++
        }
    }

    private class RecordingLogger : EjmodLogger {
        val entries = mutableListOf<Pair<EjmodLogLevel, String>>()
        override fun log(level: EjmodLogLevel, message: String, error: Throwable?) {
            entries += level to message
        }
    }

    @Test
    fun `refresh applies the theme and hud widgets of enabled mods`() {
        val m = manager()
        m.install(archive())
        val sink = FakeSink()
        val log = RecordingLogger()

        val plan = EjmodRuntime(m, sink, log).refresh()

        assertEquals(EjmodTestSupport.MOD_ID, plan.theme?.first)
        assertEquals(1, sink.themes.size)
        assertEquals("6B4BD1", sink.themes.single().second.accentHex)
        assertEquals(1, sink.hud.size)
        assertEquals(3, sink.hud.single().second.size)
        assertTrue(plan.disabled.isEmpty())
        assertTrue(log.entries.isEmpty())
    }

    @Test
    fun `broken enabled mod is auto disabled and logged`() {
        val m = manager()
        m.install(archive())
        File(tmp.root, "${EjmodTestSupport.MOD_ID}/manifest.json").writeText("rusak")
        val sink = FakeSink()
        val log = RecordingLogger()

        val plan = EjmodRuntime(m, sink, log).refresh()

        assertTrue(plan.disabled.contains(EjmodTestSupport.MOD_ID))
        assertFalse(m.isEnabled(EjmodTestSupport.MOD_ID))
        assertTrue(sink.themes.isEmpty())
        assertTrue(log.entries.any { it.first == EjmodLogLevel.ERROR && it.second.contains("broken") })
    }

    @Test
    fun `only the first theme is applied when two are enabled`() {
        val m = manager()
        m.install(archive(id = "com.example.alpha", name = "Alpha"))
        m.install(archive(id = "com.example.beta", name = "Beta"))
        val sink = FakeSink()

        val plan = EjmodRuntime(m, sink, RecordingLogger()).refresh()

        assertEquals("com.example.alpha", plan.theme?.first)
        assertEquals(1, sink.themes.size)
        assertEquals(1, plan.conflicts.size)
        assertEquals(
            setOf("com.example.alpha", "com.example.beta"),
            plan.conflicts.single().ids.toSet()
        )
    }

    @Test
    fun `a failing sink disables the mod instead of crashing`() {
        val m = manager()
        m.install(archive())
        val sink = FakeSink().apply { failTheme = true }
        val log = RecordingLogger()
        val runtime = EjmodRuntime(m, sink, log)

        val plan = runtime.prepare()
        runtime.apply(plan)

        assertFalse(m.isEnabled(EjmodTestSupport.MOD_ID))
        assertTrue(sink.themes.isEmpty())
        assertTrue(log.entries.any { it.first == EjmodLogLevel.ERROR && it.second.contains("Theme") })
    }

    @Test
    fun `hud presets are registered in the catalog and removed again`() {
        val widget = EjmodHudWidget(
            id = "hello_text",
            label = "Hello",
            kind = "text",
            properties = mapOf("text" to "Halo!")
        )
        val presets = EjmodHudPresets.presetsFor(EjmodTestSupport.MOD_ID, listOf(widget))
        assertEquals(1, presets.size)
        val kind = presets.single().kind
        assertTrue(kind.startsWith("mod:"))
        assertTrue(kind.length <= 64)
        assertEquals("Halo!", presets.single().properties["text"])
        assertEquals("text", presets.single().properties[EjmodHudWidget.PROP_BASE_KIND])

        HudElementCatalog.setExternalPresets("ejmod-test", presets)
        try {
            assertTrue(HudElementCatalog.presets().any { it.kind == kind })
            assertEquals("Hello", HudElementCatalog.preset(kind)?.label)
        } finally {
            HudElementCatalog.clearExternalPresets("ejmod-test")
        }
        assertFalse(HudElementCatalog.presets().any { it.kind == kind })
    }
}
