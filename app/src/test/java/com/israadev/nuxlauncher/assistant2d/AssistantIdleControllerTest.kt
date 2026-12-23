package com.israadev.nuxlauncher.assistant2d

import com.israadev.nuxlauncher.core.assistant2d.AssistantAction
import com.israadev.nuxlauncher.core.assistant2d.AssistantActionKind
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleController
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Mesin keadaan menganggur: 15 detik tanpa interaksi, lalu berganti pelan tanpa pengulangan. */
class AssistantIdleControllerTest {

    private fun controller(seed: Int = 7) = AssistantIdleController(startMs = 0L, random = Random(seed))

    @Test
    fun `no mood before fifteen seconds`() {
        val c = controller()
        assertNull(c.tick(14_999))
        assertNull(c.mood)
    }

    @Test
    fun `mood appears at fifteen seconds with a bubble`() {
        val c = controller()
        assertNotNull(c.tick(15_000))
        assertNotNull(c.mood)
        assertTrue(!c.bubble.isNullOrBlank())
    }

    @Test
    fun `interaction resets the timer and clears the bubble`() {
        val c = controller()
        assertNotNull(c.tick(15_000))
        c.onAction(AssistantAction(AssistantActionKind.TAP, 20_000), 20_000)
        assertNull(c.mood)
        assertNull(c.bubble)
        assertNull(c.tick(34_999))
        assertNotNull(c.tick(35_000))
    }

    @Test
    fun `busy state suppresses idle moods`() {
        val c = controller()
        c.onState(AssistantState.SPEAKING, 0)
        assertNull(c.tick(20_000))
    }

    @Test
    fun `returning from busy restarts the idle timer`() {
        val c = controller()
        c.onState(AssistantState.SPEAKING, 0)
        c.onState(AssistantState.READY, 100_000)
        assertNull(c.tick(114_999))
        assertNotNull(c.tick(115_000))
    }

    @Test
    fun `rotation never repeats the same mood twice in a row`() {
        val c = controller()
        var now = 15_000L
        var previous = c.tick(now)
        assertNotNull(previous)
        repeat(12) {
            now += AssistantIdleController.DEFAULT_ROTATE_MS
            val next = c.tick(now)
            assertNotNull(next)
            assertNotEquals(previous, next)
            previous = next
        }
    }

    @Test
    fun `same seed produces the same sequence`() {
        val a = controller(seed = 42)
        val b = controller(seed = 42)
        val times = listOf(15_000L, 26_000L, 37_000L, 48_000L)
        assertEquals(times.map { a.tick(it) }, times.map { b.tick(it) })
    }

    @Test
    fun `idle elapsed is clamped and reported`() {
        val c = controller()
        assertEquals(0L, c.idleElapsedMs(-5))
        assertEquals(1_000L, c.idleElapsedMs(1_000))
    }
}
