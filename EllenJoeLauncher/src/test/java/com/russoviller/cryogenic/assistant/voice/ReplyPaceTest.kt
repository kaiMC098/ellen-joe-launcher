package com.russoviller.cryogenic.assistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyPaceTest {
    private val text = "Oi! Tudo bem por aqui, e com você? Me conta o que você quer fazer hoje no Minecraft."

    /** Anda de 40 em 40 ms a partir de [from] até a primeira letra aparecer; devolve quando foi. */
    private fun firstLetter(p: ReplyPace, from: Long, limit: Long = 5_000, voiceIn: (Long) -> Long?): Long {
        var t = from
        while (t < from + limit) { if (p.step(t, text, voiceIn(t)) > 0) return t; t += 40 }
        return -1
    }

    @Test fun textStartsOneSecondBeforeTheVoice() {
        //a voz fica pronta 1,5 s depois da primeira letra da IA: o texto espera 0,5 s
        val p = ReplyPace(true); val ready = 10_000L + 1_500L
        val at = firstLetter(p, 10_000) { (ready - it).coerceAtLeast(0) }
        assertTrue("começou em $at", at - (ready - ReplyPace.LEAD) in 0..40)
        assertEquals(at, p.startedAt)
    }

    @Test fun aSlowVoiceNeverHoldsTheTextForLong() {
        assertTrue(firstLetter(ReplyPace(true), 1_000) { 9_000 } - 1_000 in ReplyPace.HOLD..ReplyPace.HOLD + 40)
        assertTrue(firstLetter(ReplyPace(true), 1_000) { null } - 1_000 in ReplyPace.HOLD..ReplyPace.HOLD + 40)
    }

    @Test fun withoutVoiceTheTextComesAtOnce() { assertEquals(1_000L, firstLetter(ReplyPace(false), 1_000) { null }) }

    @Test fun writesLetterByLetterAndCatchesUp() {
        val p = ReplyPace(false); var t = 0L; var before = 0; var steps = 0
        assertEquals(0, p.step(1, "", 0))
        while (before < text.length && t < 5_000) { t += 40; val n = p.step(t + 1, text, 0); assertTrue(n >= before); if (n > before) steps++; before = n }
        assertEquals(text.length, before)
        assertTrue("em $t ms, $steps passos", t in 600..1_800 && steps > 12)
        //a resposta final pode ser um pouco menor do que estava na tela
        assertEquals(20, p.step(t + 41, text.take(20), 0))
    }

    @Test fun neverSplitsASymbol() {
        val s = "\uD83D\uDE00".repeat(40); val p = ReplyPace(false); var t = 1L
        repeat(60) { val n = p.step(t, s, 0); assertTrue(n % 2 == 0 || n == 0); t += 17 }
    }
}
