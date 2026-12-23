package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.hud.HudCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HudCoordinatesTest {

    private val eps = 0.001f

    @Test
    fun `percent to pixels uses the current screen size`() {
        assertEquals(0f, HudCoordinates.percentToPixels(0f, 1080), eps)
        assertEquals(540f, HudCoordinates.percentToPixels(50f, 1080), eps)
        assertEquals(1080f, HudCoordinates.percentToPixels(100f, 1080), eps)
        // Resolusi lain: 25% dari 1440 tetap seperempat layar.
        assertEquals(360f, HudCoordinates.percentToPixels(25f, 1440), eps)
    }

    @Test
    fun `percent is clamped and nan or empty screen is safe`() {
        assertEquals(0f, HudCoordinates.percentToPixels(-20f, 1000), eps)
        assertEquals(1000f, HudCoordinates.percentToPixels(150f, 1000), eps)
        assertEquals(0f, HudCoordinates.percentToPixels(Float.NaN, 1000), eps)
        assertEquals(0f, HudCoordinates.percentToPixels(50f, 0), eps)
        assertEquals(0f, HudCoordinates.percentToPixels(50f, -10), eps)
    }

    @Test
    fun `pixels to percent is clamped and safe`() {
        assertEquals(50f, HudCoordinates.pixelsToPercent(540f, 1080), eps)
        assertEquals(0f, HudCoordinates.pixelsToPercent(-5f, 1080), eps)
        assertEquals(100f, HudCoordinates.pixelsToPercent(5000f, 1080), eps)
        assertEquals(0f, HudCoordinates.pixelsToPercent(Float.NaN, 1080), eps)
        assertEquals(0f, HudCoordinates.pixelsToPercent(10f, 0), eps)
    }

    @Test
    fun `percent and pixels round trip`() {
        for (percent in listOf(0f, 12.5f, 50f, 87.25f, 100f)) {
            val pixels = HudCoordinates.percentToPixels(percent, 1440)
            assertEquals(percent, HudCoordinates.pixelsToPercent(pixels, 1440), eps)
        }
        val point = HudCoordinates.toScreenPoint(10f, 75f, 1920, 1080)
        assertEquals(192f, point.x, eps)
        assertEquals(810f, point.y, eps)
        val back = HudCoordinates.fromScreenPoint(point.x, point.y, 1920, 1080)
        assertEquals(10f, back.x, eps)
        assertEquals(75f, back.y, eps)
    }

    @Test
    fun `clamp inside screen keeps the element fully visible`() {
        val p = HudCoordinates.clampInsideScreen(
            xPercent = 0f, yPercent = 100f,
            elementWidthPx = 100f, elementHeightPx = 50f,
            screenWidthPx = 1000, screenHeightPx = 1000
        )
        assertEquals(5f, p.x, eps)
        assertEquals(97.5f, p.y, eps)

        val middle = HudCoordinates.clampInsideScreen(50f, 50f, 100f, 50f, 1000, 1000)
        assertEquals(50f, middle.x, eps)
        assertEquals(50f, middle.y, eps)
    }

    @Test
    fun `oversized element or empty screen centers at 50`() {
        val big = HudCoordinates.clampInsideScreen(
            xPercent = 0f, yPercent = 100f,
            elementWidthPx = 4000f, elementHeightPx = 4000f,
            screenWidthPx = 1000, screenHeightPx = 1000
        )
        assertEquals(50f, big.x, eps)
        assertEquals(50f, big.y, eps)

        val none = HudCoordinates.clampInsideScreen(10f, 10f, 10f, 10f, 0, 0)
        assertEquals(50f, none.x, eps)
        assertEquals(50f, none.y, eps)
    }

    @Test
    fun `anchor of a hud element follows its percentages`() {
        val element = HudElement(id = "fps", kind = "fps", xPercent = 25f, yPercent = 50f)
        val anchor = HudCoordinates.anchorOf(element, 800, 400)
        assertEquals(200f, anchor.x, eps)
        assertEquals(200f, anchor.y, eps)
        assertTrue(HudCoordinates.clampPercent(101f) <= 100f)
    }

    @Test
    fun `validation combines model rules with finite percentages`() {
        val good = HudElement(id = "fps", kind = "fps", xPercent = 25f, yPercent = 50f)
        assertTrue(HudCoordinates.validate(good).isEmpty())

        val bad = good.copy(xPercent = Float.NaN, yPercent = 140f)
        val problems = HudCoordinates.validate(bad)
        assertTrue(problems.any { it.contains("xPercent") })
        assertTrue(problems.any { it.contains("yPercent") })

        // Aturan model tetap ikut: id/kind salah juga dilaporkan.
        val broken = HudElement(id = "bad id", kind = "")
        assertTrue(HudCoordinates.validate(broken).size >= 2)
    }
}
