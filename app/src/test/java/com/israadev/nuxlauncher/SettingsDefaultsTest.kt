package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.models.normalizeFpsCap
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsDefaultsTest {

    @Test
    fun `normalizeFpsCap clamps negative and low values to 0 and high to 240`() {
        assertEquals(0, normalizeFpsCap(-1))
        assertEquals(0, normalizeFpsCap(15))
        assertEquals(60, normalizeFpsCap(60))
        assertEquals(240, normalizeFpsCap(1000))
    }
}
