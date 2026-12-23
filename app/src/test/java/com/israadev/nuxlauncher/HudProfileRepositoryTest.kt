package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.extension.HudProfile
import com.israadev.nuxlauncher.core.extension.InMemoryHudProfileRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HudProfileRepositoryTest {

    private fun element(
        id: String = "fps",
        kind: String = "fps",
        x: Float = 4f,
        y: Float = 3f,
        scale: Float = 1f
    ) = HudElement(id = id, kind = kind, xPercent = x, yPercent = y, scale = scale)

    private fun profile(
        id: String = "p_main",
        name: String = "Default",
        instanceId: String? = "inst_1",
        elements: List<HudElement> = listOf(element(), element(id = "crosshair", kind = "crosshair", x = 50f, y = 50f))
    ) = HudProfile(id = id, name = name, instanceId = instanceId, elements = elements, updatedAt = 123L)

    @Test
    fun `json round trip keeps elements and properties`() {
        val original = profile(
            elements = listOf(
                element().copy(properties = mapOf("color" to "#ff0000", "size" to "12")),
                element(id = "jump", kind = "control:jump", x = 90f, y = 80f, scale = 1.5f)
            )
        )
        assertEquals(original, HudProfile.fromJson(original.toJson()))
    }

    @Test
    fun `validation rejects duplicate element ids and out of range values`() {
        val duplicates = profile(elements = listOf(element(), element()))
        assertTrue(duplicates.validate().any { it.contains("duplicate element id") })

        val range = profile(elements = listOf(element(x = 101f, y = -1f, scale = 10f)))
        val problems = range.validate()
        assertTrue(problems.any { it.contains("xPercent") })
        assertTrue(problems.any { it.contains("yPercent") })
        assertTrue(problems.any { it.contains("scale") })

        assertTrue(profile().validate().isEmpty())
    }

    @Test
    fun `validation rejects bad profile ids, names and instance ids`() {
        assertTrue(profile(id = "bad id").validate().any { it.contains("id must match") })
        assertTrue(profile(name = "").validate().any { it.contains("name") })
        assertTrue(profile(instanceId = "bad id!").validate().any { it.contains("instanceId") })
    }

    @Test
    fun `fromJson rejects malformed profiles but tolerates wrong field types`() {
        assertNull(HudProfile.fromJson("not json"))
        assertNull(HudProfile.fromJson("""{"id":"bad id","name":"x"}"""))

        // A wrong type falls back to the field default instead of crashing the parser.
        val parsed = HudProfile.fromJson(
            """{"id":"p1","name":"x","elements":[{"id":"fps","kind":"fps","xPercent":"left"}]}"""
        )
        assertEquals(0f, parsed?.elements?.first()?.xPercent)
    }

    @Test
    fun `in-memory repository saves lists and deletes per instance`() {
        val repo = InMemoryHudProfileRepository()
        assertTrue(repo.save(profile(id = "p_b", name = "Zeta")))
        assertTrue(repo.save(profile(id = "p_a", name = "Alpha")))
        assertTrue(repo.save(profile(id = "p_other", name = "Other", instanceId = "inst_2")))

        val first = repo.list("inst_1")
        assertEquals(listOf("Alpha", "Zeta"), first.map { it.name })
        assertEquals(listOf("Other"), repo.list("inst_2").map { it.name })
        assertTrue(repo.list("inst_3").isEmpty())

        // Same id replaces, keeping one entry.
        assertTrue(repo.save(profile(id = "p_a", name = "Alpha 2")))
        assertEquals(listOf("Alpha 2", "Zeta"), repo.list("inst_1").map { it.name })

        assertTrue(repo.delete("inst_1", "p_a"))
        assertFalse(repo.delete("inst_1", "p_a"))
        assertEquals(listOf("Zeta"), repo.list("inst_1").map { it.name })
    }

    @Test
    fun `in-memory repository rejects invalid profiles`() {
        val repo = InMemoryHudProfileRepository()
        assertFalse(repo.save(profile(id = "bad id")))
        assertTrue(repo.list("inst_1").isEmpty())
    }
}
