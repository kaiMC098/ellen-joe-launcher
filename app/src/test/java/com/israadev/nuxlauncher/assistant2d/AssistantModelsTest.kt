package com.israadev.nuxlauncher.assistant2d

import com.israadev.nuxlauncher.core.assistant2d.AssistantEmotion
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleMood
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.AssistantVfxPolicy
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pemetaan emosi dan kebijakan VFX: murni, tanpa Android. */
class AssistantModelsTest {

    @Test
    fun `idle mood overrides idle and ready but not busy states`() {
        assertEquals(AssistantEmotion.READY, AssistantEmotion.of(AssistantState.READY))
        assertEquals(AssistantEmotion.SLEEPY, AssistantEmotion.of(AssistantState.IDLE, AssistantIdleMood.SLEEPY))
        assertEquals(AssistantEmotion.BORED, AssistantEmotion.of(AssistantState.READY, AssistantIdleMood.BORED))
        assertEquals(AssistantEmotion.THINKING, AssistantEmotion.of(AssistantState.THINKING, AssistantIdleMood.SLEEPY))
        assertEquals(AssistantEmotion.ALERT, AssistantEmotion.of(AssistantState.ALERT, AssistantIdleMood.PLAYING_TAIL))
    }

    @Test
    fun `vfx is off when glass is off or animations are disabled`() {
        assertTrue(AssistantVfxPolicy.enabled(glassLevelOff = false, animationsOn = true))
        assertFalse(AssistantVfxPolicy.enabled(glassLevelOff = true, animationsOn = true))
        assertFalse(AssistantVfxPolicy.enabled(glassLevelOff = false, animationsOn = false))
    }

    @Test
    fun `power saver only reduces density`() {
        assertEquals(1f, AssistantVfxPolicy.densityScale(powerSaver = false), 0.0001f)
        assertEquals(AssistantVfxPolicy.POWER_SAVER_DENSITY, AssistantVfxPolicy.densityScale(powerSaver = true), 0.0001f)
        assertEquals(14, AssistantVfxPolicy.particleCount(14, 1f))
        assertEquals(5, AssistantVfxPolicy.particleCount(14, AssistantVfxPolicy.POWER_SAVER_DENSITY))
        assertEquals(0, AssistantVfxPolicy.particleCount(14, 0f))
    }

    @Test
    fun `outfits keep their documented accents`() {
        assertEquals(0xFFE11D48, EllenOutfit.MAID_DEFAULT.accentArgb)
        assertEquals(0xFFF472B6, EllenOutfit.SCHOOL_CASUAL.accentArgb)
        assertEquals(0xFFA78BFA, EllenOutfit.SHARK_NIGHT.accentArgb)
        assertEquals(0xFFFDA4AF, EllenOutfit.CUSTOM_PACK.accentArgb)
        assertTrue(EllenOutfit.CUSTOM_PACK.isCustom)
    }

    @Test
    fun `outfit ids are stable and unknown ids fall back`() {
        assertEquals(EllenOutfit.SHARK_NIGHT, EllenOutfit.fromId("shark_night"))
        assertEquals(EllenOutfit.Default, EllenOutfit.fromId(null))
        assertEquals(EllenOutfit.Default, EllenOutfit.fromId("masa_depan"))
    }
}
