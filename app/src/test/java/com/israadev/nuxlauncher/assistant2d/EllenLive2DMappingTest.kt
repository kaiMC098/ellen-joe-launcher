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

/** Mapping trạng thái trợ lý -> expression/motion cho Epsilon (mặc định) và Ellen import. */
class EllenLive2DMappingTest {

    @Test
    fun `epsilon expressions are mapped`() {
        assertEquals(
            listOf("Normal", "Smile", "Angry", "Sad", "Surprised", "Blushing", "f01", "f02"),
            EllenLive2DMapping.EPSILON_EXPRESSIONS
        )
        val produced = mutableSetOf<String>()
        for (state in AssistantState.entries) {
            produced += EllenLive2DMapping.expressionFor(state, null)
            for (mood in AssistantIdleMood.entries) {
                produced += EllenLive2DMapping.expressionFor(state, mood)
            }
        }
        assertTrue(produced.isNotEmpty())
        produced.forEach { assertTrue(it in EllenLive2DMapping.EPSILON_EXPRESSIONS) }
    }

    @Test
    fun `assistant state maps to epsilon expression`() {
        assertEquals("Surprised", EllenLive2DMapping.expressionFor(AssistantState.ALERT, null))
        assertEquals("f02", EllenLive2DMapping.expressionFor(AssistantState.THINKING, null))
        assertEquals("Smile", EllenLive2DMapping.expressionFor(AssistantState.SPEAKING, null))
        assertEquals("Smile", EllenLive2DMapping.expressionFor(AssistantState.READY, null))
        assertEquals("Normal", EllenLive2DMapping.expressionFor(AssistantState.IDLE, null))
        assertEquals("Sad", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.SLEEPY))
        assertEquals("Normal", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.BORED))
        assertEquals("Blushing", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.SIPPING_DRINK))
        assertEquals("Smile", EllenLive2DMapping.expressionFor(AssistantState.IDLE, AssistantIdleMood.PLAYING_TAIL))
    }

    @Test
    fun `imported ellen mapping remains available`() {
        assertEquals("shock", EllenLive2DMapping.expressionFor(AssistantState.ALERT, null, modelId = EllenLive2DMapping.MODEL_IMPORTED))
        assertEquals("shou", EllenLive2DMapping.expressionFor(AssistantState.THINKING, null, modelId = EllenLive2DMapping.MODEL_IMPORTED))
        assertEquals("tang", EllenLive2DMapping.expressionFor(AssistantState.SPEAKING, null, modelId = EllenLive2DMapping.MODEL_IMPORTED))
        assertEquals("red", EllenLive2DMapping.expressionFor(AssistantState.READY, null, modelId = EllenLive2DMapping.MODEL_IMPORTED))
        assertEquals("black", EllenLive2DMapping.expressionFor(AssistantState.IDLE, null, modelId = EllenLive2DMapping.MODEL_IMPORTED))
        assertEquals("idle2", EllenLive2DMapping.motionFor(AssistantState.IDLE, AssistantIdleMood.BORED, EllenLive2DMapping.MODEL_IMPORTED))
        assertEquals("idle", EllenLive2DMapping.motionFor(AssistantState.IDLE, null, EllenLive2DMapping.MODEL_IMPORTED))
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
    fun `epsilon motion maps by state`() {
        assertEquals("idle", EllenLive2DMapping.motionFor(AssistantState.IDLE, null))
        assertEquals("flickdown", EllenLive2DMapping.motionFor(AssistantState.IDLE, AssistantIdleMood.BORED))
        assertEquals("tap", EllenLive2DMapping.motionFor(AssistantState.SPEAKING, null))
        assertEquals("shake", EllenLive2DMapping.motionFor(AssistantState.ALERT, null))
    }

    @Test
    fun `texture tiers default and normalize to 1024 2048 4096`() {
        // Mặc định luôn 1024 để giảm lag/RAM.
        assertEquals(1024, EllenLive2DMapping.defaultTextureScale(lowRamDevice = true, lowEndMode = false))
        assertEquals(1024, EllenLive2DMapping.defaultTextureScale(lowRamDevice = false, lowEndMode = true))
        assertEquals(1024, EllenLive2DMapping.defaultTextureScale(lowRamDevice = false, lowEndMode = false))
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

        controller.setMood("Surprised")
        assertEquals("Surprised", controller.uiState.mood)
        controller.setMood("not-a-real-expression")
        assertEquals("Surprised", controller.uiState.mood)

        controller.playMotion("idle")
        assertEquals("idle", controller.uiState.motion)
        controller.setPhysicsEnabled(false)
        assertFalse(controller.uiState.physicsEnabled)
        controller.setTextureScale(4096)
        assertEquals(4096, controller.uiState.textureScale)
    }
}
