package com.russoviller.cryogenic.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Cada toque nela tem a reação dele, e nunca a mesma duas vezes seguidas no mesmo lugar. */
class TouchMemoryTest {
    @Test fun neverTheSameTwice() {
        for (l in Lang.entries) for (spot in HyokaLines.Spot.entries) {
            val m = TouchMemory(Random(7)); val seen = HashSet<String>(); var last = ""; var now = 1_000L
            repeat(60) {
                now += if (it % 9 == 8) 60_000 else 6_000
                val ready = m.upcoming(l); val t = m.next(spot, l, now)
                assertNotEquals(last, t.text); assertTrue("${t.text} sem voz pronta", t.text in ready)
                last = t.text; seen += t.text
            }
            assertEquals(HyokaLines.touches(spot, l).map { it.text }.toSet(), seen)
        }
    }

    @Test fun whoTouchedMyHeadOnlyWhenSheDoesNotKnow() {
        val m = TouchMemory(Random(1)); val head = HyokaLines.Spot.HEAD
        assertEquals("Oii? Quem tocou na minha cabeça?", m.next(head, Lang.PT, 0L).text)
        //cutucando sem parar: só as bravinhas
        for (i in 1..8) assertNotEquals("head_who", m.next(head, Lang.PT, i * 5_000L).scene)
        assertEquals("head_who", m.next(head, Lang.PT, 200_000L).scene)
    }

    @Test fun theFirstTimeInTheHairIsAlwaysTheSame() {
        for (l in Lang.entries) for (seed in 1..6) {
            val m = TouchMemory(Random(seed)); val hair = HyokaLines.Spot.HAIR; val first = m.next(hair, l, 0L)
            assertEquals("hair_look", first.scene); assertNotEquals("hair_look", m.next(hair, l, 90_000L).scene)
        }
    }

    @Test fun everyLanguageHasTheSameScenes() {
        for (spot in HyokaLines.Spot.entries) assertEquals(1, Lang.entries.map { l -> HyokaLines.touches(spot, l).map { it.scene } }.distinct().size)
    }
}
