package com.israadev.nuxlauncher.assistant2d

import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleMood
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.EllenLive2DController
import com.israadev.nuxlauncher.core.assistant2d.EllenLive2DMapping
import com.israadev.nuxlauncher.core.assistant2d.EllenLive2DStatus
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pemetaan keadaan asisten ke ekspresi/gerakan Live2D Ellen Joe dan siklus hidup controller. */
class EllenLive2DMappingTest {

    @Test
    fun `all six bundled expressions are mapped`() {
        assertEquals(
            listOf("black", "red", "shock", "shou", "shuiyin", "tang"),
            EllenLive2DMapping.EXPRESSIONS
        )
        val produced = mutableSetOf<String>()
        for (state in AssistantState.entries) {
            produced += EllenLive2DMapping.expressionFor(state, null)
            for (mood in AssistantIdleMood.entries) {
                produced += EllenLive2DMapping.expressionFor(state, mood)
            }
        }
        assertEquals(EllenLive2DMapping.EXPRESSIONS.toSet(), produced)
        produced.forEach { assertTrue(it in EllenLive2DMapping.EXPRESSIONS) }
    }

    @Test
    fun `assistant state maps to the intended expression`() {
        assertEquals("shock", EllenLive2DMapping.expressionFor(AssistantState.ALERT, null))
        assertEquals("shou", EllenLive2DMapping.expressionFor(AssistantState.THINKING, null))
        assertEquals("tang", EllenLive2DMapping.expressionFor(AssistantState.SPEAKING, null))
        assertEquals("red", EllenLive2DMapping.expressionFor(AssistantState.READY, null))
        assertEquals("black", EllenLive2DMapping.expressionFor(AssistantState.IDLE, null))
        assertEquals("shuiyin", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.SLEEPY))
        assertEquals("shou", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.BORED))
        assertEquals("tang", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.SIPPING_DRINK))
        assertEquals("red", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.PLAYING_TAIL))
    }

    @Test
    fun `outfit never changes the expression file`() {
        for (outfit in EllenOutfit.entries) {
            for (state in AssistantState.entries) {
                assertEquals(
                    EllenLive2DMapping.expressionFor(state, null, outfit),
                    EllenLive2DMapping.expressionFor(state, null, EllenOutfit.MAID_DEFAULT)
                )
            }
        }
    }

    @Test
    fun `idle motion alternates idle and idle2 only while idle with a mood`() {
        assertEquals("idle", EllenLive2DMapping.motionFor(AssistantState.IDLE, null))
        assertEquals("idle2", EllenLive2DMapping.motionFor(AssistantState.IDLE, AssistantIdleMood.BORED))
        assertEquals("idle", EllenLive2DMapping.motionFor(AssistantState.THINKING, AssistantIdleMood.BORED))
        assertEquals("idle", EllenLive2DMapping.motionFor(AssistantState.SPEAKING, AssistantIdleMood.SLEEPY))
        assertEquals(0, EllenLive2DMapping.motionIndex("idle"))
        assertEquals(1, EllenLive2DMapping.motionIndex("idle2"))
        assertEquals(1, EllenLive2DMapping.motionIndex(" IDLE2 "))
        assertEquals(0, EllenLive2DMapping.motionIndex(null))
        assertEquals(0, EllenLive2DMapping.motionIndex("other"))
    }

    @Test
    fun `texture tiers default and normalize to 1024 2048 4096`() {
        assertEquals(1024, EllenLive2DMapping.defaultTextureScale(lowRamDevice = true, lowEndMode = false))
        assertEquals(1024, EllenLive2DMapping.defaultTextureScale(lowRamDevice = false, lowEndMode = true))
        assertEquals(2048, EllenLive2DMapping.defaultTextureScale(lowRamDevice = false, lowEndMode = false))
        assertEquals(1024, EllenLive2DMapping.normalizeTextureScale(512))
        assertEquals(1024, EllenLive2DMapping.normalizeTextureScale(1024))
        assertEquals(1024, EllenLive2DMapping.normalizeTextureScale(1600))
        assertEquals(2048, EllenLive2DMapping.normalizeTextureScale(2048))
        assertEquals(2048, EllenLive2DMapping.normalizeTextureScale(4095))
        assertEquals(4096, EllenLive2DMapping.normalizeTextureScale(4096))
        assertEquals(4096, EllenLive2DMapping.normalizeTextureScale(8192))
    }

    @Test
    fun `trim memory levels only trigger fallback on real memory pressure`() {
        // RUNNING_MODERATE (5), UI_HIDDEN (20), BACKGROUND (40), RUNNING_MODERATE/background (60)
        assertFalse(EllenLive2DMapping.shouldFallbackOnTrimMemory(5))
        assertFalse(EllenLive2DMapping.shouldFallbackOnTrimMemory(20))
        assertFalse(EllenLive2DMapping.shouldFallbackOnTrimMemory(40))
        assertFalse(EllenLive2DMapping.shouldFallbackOnTrimMemory(60))
        assertTrue(EllenLive2DMapping.shouldFallbackOnTrimMemory(10))
        assertTrue(EllenLive2DMapping.shouldFallbackOnTrimMemory(15))
        assertTrue(EllenLive2DMapping.shouldFallbackOnTrimMemory(80))
    }

    @Test
    fun `controller keeps state flow as single source of truth`() {
        val controller = EllenLive2DController(initialScale = 2048)
        assertEquals(EllenLive2DStatus.LOADING, controller.uiState.status)
        assertEquals(2048, controller.uiState.textureScale)
        assertFalse(controller.uiState.usingFallback)

        controller.setMood("SHOCK")
        assertEquals("shock", controller.uiState.mood)
        controller.setMood("not-a-real-expression")
        assertEquals("shock", controller.uiState.mood)

        controller.playMotion("idle2")
        assertEquals("idle2", controller.uiState.motion)
        controller.playMotion("garbage")
        assertEquals("idle", controller.uiState.motion)

        controller.setPhysicsEnabled(false)
        assertFalse(controller.uiState.physicsEnabled)
        controller.setTextureScale(4096)
        assertEquals(4096, controller.uiState.textureScale)

        controller.setPaused(true)
        assertTrue(controller.uiState.paused)

        controller.onModelReady()
        assertEquals(EllenLive2DStatus.READY, controller.uiState.status)
        assertFalse(controller.uiState.usingFallback)
        assertNull(controller.uiState.fallbackReason)

        controller.onMoodChanged("tang")
        assertEquals("tang", controller.uiState.activeExpression)
    }

    @Test
    fun `error memory warning and retry drive the fallback cycle`() {
        val controller = EllenLive2DController(1024)
        assertEquals(1024, controller.uiState.textureScale)

        controller.onModelError("webgl init failed")
        assertTrue(controller.uiState.usingFallback)
        assertEquals(EllenLive2DStatus.ERROR, controller.uiState.status)
        assertTrue(controller.uiState.fallbackReason!!.startsWith("error:"))
        assertTrue(controller.uiState.paused)

        controller.retry()
        assertFalse(controller.uiState.usingFallback)
        assertEquals(EllenLive2DStatus.LOADING, controller.uiState.status)
        assertNull(controller.uiState.fallbackReason)
        assertFalse(controller.uiState.paused)

        controller.onMemoryWarning()
        assertTrue(controller.uiState.usingFallback)
        assertEquals("low_memory", controller.uiState.fallbackReason)

        controller.retry()
        // The chosen quality tier survives the fallback cycle.
        assertEquals(1024, controller.uiState.textureScale)
    }
}
