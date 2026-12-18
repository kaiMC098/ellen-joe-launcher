package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.ui.dialogs.shouldShowOnboarding
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingGateTest {

    @Test
    fun `shows only when intro and migration done and no other dialog and not completed`() {
        assertTrue(
            shouldShowOnboarding(
                introDone = true,
                migrationIdle = true,
                updateOpen = false,
                whatsNewOpen = false,
                completed = false
            )
        )
    }

    @Test
    fun `does not show when intro not done`() {
        assertFalse(
            shouldShowOnboarding(
                introDone = false,
                migrationIdle = true,
                updateOpen = false,
                whatsNewOpen = false,
                completed = false
            )
        )
    }

    @Test
    fun `does not show when migration not idle`() {
        assertFalse(
            shouldShowOnboarding(
                introDone = true,
                migrationIdle = false,
                updateOpen = false,
                whatsNewOpen = false,
                completed = false
            )
        )
    }

    @Test
    fun `does not show when update prompt is open`() {
        assertFalse(
            shouldShowOnboarding(
                introDone = true,
                migrationIdle = true,
                updateOpen = true,
                whatsNewOpen = false,
                completed = false
            )
        )
    }

    @Test
    fun `does not show when whats new is open`() {
        assertFalse(
            shouldShowOnboarding(
                introDone = true,
                migrationIdle = true,
                updateOpen = false,
                whatsNewOpen = true,
                completed = false
            )
        )
    }

    @Test
    fun `does not show when already completed`() {
        assertFalse(
            shouldShowOnboarding(
                introDone = true,
                migrationIdle = true,
                updateOpen = false,
                whatsNewOpen = false,
                completed = true
            )
        )
    }
}
