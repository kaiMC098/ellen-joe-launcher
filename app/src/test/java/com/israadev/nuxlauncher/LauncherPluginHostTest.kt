package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.extension.InMemoryLauncherPluginHost
import com.israadev.nuxlauncher.core.extension.LauncherPluginDescriptor
import com.israadev.nuxlauncher.core.extension.LauncherPluginHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherPluginHostTest {

    private fun plugin(
        id: String = "com.example.hud-plugin",
        name: String = "HUD Plugin",
        version: String = "1.0.0",
        apiVersion: Int = LauncherPluginHost.API_VERSION,
        entryPoint: String = "com.example.hud.HudPlugin",
        enabledByDefault: Boolean = false
    ) = LauncherPluginDescriptor(
        id = id,
        name = name,
        version = version,
        apiVersion = apiVersion,
        entryPoint = entryPoint,
        enabledByDefault = enabledByDefault
    )

    @Test
    fun `json round trip keeps every field`() {
        val original = plugin(enabledByDefault = true)
        assertEquals(original, LauncherPluginDescriptor.fromJson(original.toJson()))
    }

    @Test
    fun `validation rejects bad ids, entry points and versions`() {
        assertTrue(plugin(id = "Bad Id").validate().any { it.contains("id must match") })
        assertTrue(plugin(id = "com").validate().any { it.contains("id must match") })
        assertTrue(plugin(entryPoint = "NoPackage").validate().any { it.contains("entryPoint") })
        assertTrue(plugin(entryPoint = "com.example.").validate().any { it.contains("entryPoint") })
        assertTrue(plugin(version = "").validate().any { it.contains("version") })
        assertTrue(plugin(apiVersion = 0).validate().any { it.contains("apiVersion") })
        assertTrue(plugin().validate().isEmpty())
    }

    @Test
    fun `fromJson rejects malformed or invalid descriptors`() {
        assertNull(LauncherPluginDescriptor.fromJson("not json"))
        assertNull(LauncherPluginDescriptor.fromJson("""{"id":"com.example.x","name":"X","version":"1","entryPoint":"NoPackage"}"""))
    }

    @Test
    fun `in-memory host discovers valid descriptors sorted by name`() {
        val host = InMemoryLauncherPluginHost(
            listOf(
                plugin(id = "com.example.beta", name = "Beta"),
                plugin(id = "com.example.alpha", name = "Alpha", enabledByDefault = true),
                plugin(id = "com.example.broken", name = "Broken", entryPoint = "")
            )
        )
        assertEquals(listOf("Alpha", "Beta"), host.discover().map { it.name })
        assertTrue(host.isEnabled("com.example.alpha"))
        assertFalse(host.isEnabled("com.example.beta"))
    }

    @Test
    fun `in-memory host enables and disables known plugins only`() {
        val host = InMemoryLauncherPluginHost(listOf(plugin()))
        val id = "com.example.hud-plugin"

        assertTrue(host.enable(id))
        assertTrue(host.isEnabled(id))
        assertTrue(host.disable(id))
        assertFalse(host.isEnabled(id))

        assertFalse(host.enable("com.example.missing"))
        assertFalse(host.disable("com.example.missing"))
    }

    @Test
    fun `incompatible plugin is listed but cannot be enabled`() {
        val incompatible = plugin(apiVersion = LauncherPluginHost.API_VERSION + 1)
        val host = InMemoryLauncherPluginHost(listOf(incompatible))

        assertEquals(1, host.discover().size)
        assertFalse(incompatible.isCompatibleWith())
        assertFalse(host.enable(incompatible.id))
        assertFalse(host.isEnabled(incompatible.id))
    }
}
