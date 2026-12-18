package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.ui.screens.skinAnimPhase
import com.israadev.nuxlauncher.ui.screens.skinPoseToAnimKey
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SkinPoseTest {

    @Test
    fun `all seven poses map to non-empty distinct keys`() {
        val poses = listOf("idle", "wave", "dance", "eat", "sit", "run", "work")
        val keys = poses.map { skinPoseToAnimKey(it) }
        assertTrue(keys.all { it.isNotEmpty() })
        assertEqualsDistinct(keys)
    }

    private fun assertEqualsDistinct(keys: List<String>) {
        assertTrue("expected distinct keys, got $keys", keys.toSet().size == keys.size)
    }

    @Test
    fun `run phase changes over time`() {
        val p0 = skinAnimPhase("run", 0f)
        val p1 = skinAnimPhase("run", 0.5f)
        assertNotEquals("run phase at t=0 and t=0.5 should differ", p0, p1)
    }

    @Test
    fun `idle amplitude boundary is smaller than run`() {
        // "biên nhỏ hơn": biên độ/giá trị dao động của idle tại t=0 nhỏ hơn run
        val idle = abs(skinAnimPhase("idle", 0f))
        val run = abs(skinAnimPhase("run", 0f))
        assertTrue("expected idle boundary ($idle) < run boundary ($run)", idle < run)
    }
}
