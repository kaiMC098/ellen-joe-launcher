package com.russoviller.cryogenic.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** Ela responde no clima do pedido, e só fala em preguiça com quem falou primeiro. */
class ToneTest {
    private val assets = File("src/main/assets").let { if (it.isDirectory) it else File("CryogenicLauncher/src/main/assets") }
    @Before fun chinese() { ZhScript.source = { File(assets, "companion/zh/$it").inputStream() } }

    @Test fun readsTheWayOfAsking() {
        val cases = listOf(
            Tone.PLAIN to listOf("instala o Zalith Optimized pra mim na 26.4", "Aperta em Jogar", "abre a 26.3", "Hyoka, instala a versão mais nova pra mim", "26.4", "sim", "instala e já abre pra mim",
                "install Zalith Optimized for me", "press play", "帮我安装 Zalith Optimized 26.4", "打开刚才安装的版本"),
            Tone.SWEET to listOf("instala pra mim por favor", "Meu amor, abre o jogo pra mim?", "abre pra mim pfvr", "você pode instalar a 26.4 pra mim, linda?", "please open the game", "麻烦帮我安装 Zalith Optimized", "亲爱的，打开游戏"),
            Tone.ASK to listOf("você consegue instalar o Zalith Optimized?", "vc pode abrir o jogo pra mim?", "pode apertar jogar pra mim", "tem como você instalar a 26.3?", "can you install it for me?", "能不能帮我打开游戏"),
            Tone.HURRY to listOf("abre logo esse jogo", "instala rápido aí", "ABRE O JOGO PRA MIM", "hurry up and press play", "快点打开游戏"),
            Tone.PUMPED to listOf("bora jogar", "Partiu jogar a 26.4", "abre o jogo pra mim!!!", "let's go, open the game", "走起，打开游戏"),
            Tone.LAZY to listOf("instala pra mim, tô com preguiça", "não quero clicar, tô com preguiça", "Não, to com preguiça", "abre aí que eu sou preguiçoso mesmo", "press play for me, I'm so lazy", "我好懒，帮我打开游戏")
        )
        for ((tone, texts) in cases) for (t in texts) assertEquals(t, tone, Tone.of(t))
        //negou a preguiça, ou reclamou de ser chamado assim: nada de preguiça
        for (t in listOf("instala pra mim, mas não é preguiça", "não sou preguiçoso, abre o jogo", "abre o jogo sem me chamar de preguiçoso", "para de me chamar de preguiçoso e instala", "open it, I'm not lazy", "别说我懒，帮我打开游戏", "我不是懒，打开游戏"))
            assertTrue(t, Tone.of(t) != Tone.LAZY)
    }

    private val lazyWord = Regex("(?i)pregui|folgado|dedo cansado|lazy|lazi|sloth|懒")

    @Test fun neverCallsAnyoneLazyFirst() {
        for (l in Lang.entries) {
            val sets = listOf(l.of(ZalithErrand.leavePt, ZalithErrand.leaveEn, ZalithErrand.leaveZh), l.of(ZalithErrand.backPt, ZalithErrand.backEn, ZalithErrand.backZh),
                l.of(ZalithErrand.donePt, ZalithErrand.doneEn, ZalithErrand.doneZh), l.of(PlayErrand.readyPt, PlayErrand.readyEn, PlayErrand.readyZh))
            for (s in sets) {
                assertEquals(s.all.size, s.all.distinct().size)
                for (tone in Tone.entries) assertTrue("$l $tone", s.by[tone].orEmpty().isNotEmpty() || tone == Tone.PLAIN || (s === sets[2] && tone == Tone.ASK))
                for (tone in Tone.entries - Tone.LAZY) {
                    val used = ArrayDeque<String>(); val said = HashSet<String>(); var last = ""
                    repeat(400) {
                        val line = s.pick(tone, used); used += line; while (used.size > 24) used.removeFirst()
                        assertTrue(line, !lazyWord.containsMatchIn(line) && line in s.all); assertTrue(line, line != last); last = line; said += line
                    }
                    //todas as gerais e todas as daquele jeito aparecem
                    assertEquals("$l $tone", (s.any + s.by[tone].orEmpty()).toSet(), said)
                }
            }
            //e desistir também não é preguiça
            val lazy = sets.flatMap { it.by[Tone.LAZY].orEmpty() }.toSet()
            for (line in PlayErrand.lines(l) + ZalithErrand.lines(l)) if (lazyWord.containsMatchIn(line)) assertTrue(line, line in lazy)
        }
    }

    @Test fun theFirstAnswerFollowsTheMood() {
        repeat(50) {
            assertTrue(ZalithErrand.leavePt.pick(Tone.SWEET, emptyList()) in ZalithErrand.leavePt.by.getValue(Tone.SWEET))
            assertTrue(PlayErrand.readyPt.pick(Tone.HURRY, emptyList()) in PlayErrand.readyPt.by.getValue(Tone.HURRY))
            assertTrue(PlayErrand.readyPt.pick(Tone.LAZY, PlayErrand.readyPt.by.getValue(Tone.LAZY)) in PlayErrand.readyPt.by.getValue(Tone.LAZY))
        }
    }
}
