package com.russoviller.cryogenic.assistant.voice

import com.russoviller.cryogenic.assistant.PlayErrand
import com.russoviller.cryogenic.assistant.Tone
import com.russoviller.cryogenic.assistant.ToneLines
import com.russoviller.cryogenic.assistant.ZalithErrand
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Pedido de voz que não volta (conexão que caiu sem avisar): outro sai por uma conexão nova, e ela não fica muda. */
class FirstOfTest {
    @Test fun deadConnectionIsAskedAgain() = runBlocking {
        var cut = false; val from = System.currentTimeMillis()
        val r = firstOf(120L) { n -> if (n == 0) try { awaitCancellation() } finally { cut = true } else { delay(40); "nova" } }
        val took = System.currentTimeMillis() - from
        assertEquals("nova", r); assertTrue("a presa não foi cortada", cut); assertTrue("demorou $took ms", took in 120..900)
    }
    @Test fun fastAnswerAsksOnce() = runBlocking { var asked = 0; assertEquals(7, firstOf(500L) { asked++; delay(20); 7 }); assertEquals(1, asked) }
    @Test fun aRefusalDoesNotAskAgain() = runBlocking {
        var asked = 0; val e = runCatching { firstOf<Int>(200L) { asked++; throw IOException("chave recusada") } }.exceptionOrNull()
        assertEquals("chave recusada", e?.message); assertEquals(1, asked)
    }
    /** com algumas falas guardadas, ela sempre escolhe uma que sai na hora, e a preguiça continua só para quem falou nela */
    @Test fun prefersWhatSheCanSayRightAway() {
        for (s in listOf(ZalithErrand.leavePt, PlayErrand.readyPt)) for (tone in Tone.entries) {
            val stored = (listOf(s.any) + s.by.values).flatMap { it.take(3) }.toSet(); val used = ArrayDeque<String>()
            repeat(40) { val line = s.pick(tone, used, ready = { it in stored }); assertTrue("$tone: $line", line in stored); if (tone != Tone.LAZY) assertTrue(line !in s.by[Tone.LAZY].orEmpty()); used += line; while (used.size > 2) used.removeFirst() }
        }
        assertEquals("b", ToneLines.draw(listOf("a", "b", "c"), emptyList(), ready = { it == "b" }))
    }
}
