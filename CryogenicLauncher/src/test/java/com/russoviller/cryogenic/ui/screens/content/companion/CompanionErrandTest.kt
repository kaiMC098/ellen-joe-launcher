package com.russoviller.cryogenic.ui.screens.content.companion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/** A cena do botão do começo ao fim: ela nunca pula de lugar nem gira de uma vez, e sempre termina parada no lugar dela. */
class CompanionErrandTest {
    private val text = listOf("src/main/assets/companion/hyoka_paths.txt", "CryogenicLauncher/src/main/assets/companion/hyoka_paths.txt").map(::File).first { it.exists() }.readText()
    private val seconds = Regex("(?m)^([a-z_0-9]+) (\\d+)$").findAll(text).associate { it.groupValues[1] to (it.groupValues[2].toInt() - 1) / 60f }
    private fun dur(name: String) = seconds[name]?.takeIf { it > 0f } ?: mapOf("place" to 2.75f, "talk_d" to 4f)[name] ?: 4f

    //quem move o botão é a tela; aqui basta ele existir para poder sumir
    private val hand = FloatArray(16) { if (it % 5 == 0) 1f else 0f }
    private val out = FloatArray(16)

    private class Run(val e: CompanionErrand) { var ended = false; var ready = false; var away = false; var rest = false; var taps = 0 }

    private fun scene(e: CompanionErrand, half: Float, dt: Float): String {
        val r = Run(e); var way = ""
        e.onAway = { r.away = true }; e.onReady = { r.ready = true }; e.onRest = { r.rest = true }; e.onEnd = { r.ended = true }; e.onTap = { r.taps++ }
        e.start(0f)
        var t = 0f; var x = e.x; var z = e.z; var yaw = e.yaw; var cut = false
        while (!r.ended && t < 60f) {
            e.step(dt, half, ::dur); e.button.update(dt, hand, hand, null, out); t += dt
            if (e.active && !cut) {
                val go = hypot(e.x - x, e.z - z) / dt; var turn = abs(e.yaw - yaw) % 360f; if (turn > 180f) turn = 360f - turn
                assertTrue("pulou ${e.clip} em $t: $go m/s", go < 1.6f)
                assertTrue("girou seco ${e.clip} em $t: ${turn / dt} graus/s", turn / dt < 780f)
            }
            cut = false; x = e.x; z = e.z; yaw = e.yaw
            when {
                r.away -> { r.away = false; e.comeBack(true); cut = true }
                r.ready -> { r.ready = false; e.press() }
                e.stage == CompanionErrand.Stage.HOVER -> e.confirm()
                r.rest -> { r.rest = false; e.finish(); way = e.clip }
            }
        }
        assertTrue("não terminou", r.ended); assertEquals(2, r.taps)
        assertEquals(0f, e.x, 1e-3f); assertEquals(0f, e.z, 1e-3f)
        return way
    }

    @Test
    fun walksWithoutJumps() {
        for (half in listOf(0.7f, 1.05f, 1.6f)) for (fps in listOf(30f, 60f, 120f)) {
            val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text); scene(e, half, 1f / fps)
        }
    }

    @Test
    fun comesBackInADifferentWay() {
        val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text)
        val ways = List(30) { scene(e, 1.05f, 1f / 60f) }
        assertTrue("$ways", ways.all { it.startsWith("back_") }); assertTrue(ways.zipWithNext().none { (a, b) -> a == b }); assertEquals(5, ways.toSet().size)
    }

    @Test
    fun givingUpStillEndsInHerPlace() {
        for (at in listOf(0.5f, 2.2f, 3.5f)) {
            val e = CompanionErrand(); e.paths = CompanionErrand.Path.read(text); var end = false; e.onEnd = { end = true }
            e.start(0f); var t = 0f; var done = false
            while (!end && t < 40f) { e.step(1f / 60f, 1.05f, ::dur); e.button.update(1f / 60f, hand, hand, null, out); t += 1f / 60f; if (!done && t > at) { done = true; e.finish() } }
            assertTrue("desistiu em $at", end); assertEquals(0f, e.x, 1e-3f)
        }
    }
}
