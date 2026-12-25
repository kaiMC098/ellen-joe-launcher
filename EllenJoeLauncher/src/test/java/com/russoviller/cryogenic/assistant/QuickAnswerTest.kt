package com.russoviller.cryogenic.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/** O que faz a IA do aparelho responder logo: instruções curtas, só os fatos da pergunta, wiki só quando é sobre o jogo e o modelo certo para o celular. */
class QuickAnswerTest {
    @Before fun tables() { ZhScript.source = { File("src/main/assets/companion/zh/$it").inputStream() } }

    @Test fun theLocalInstructionsAreShort() {
        for (l in Lang.entries) {
            val short = AssistantPersona.shortPrompt("Hyoka", l); val full = AssistantPersona.systemPrompt("Hyoka", l)
            assertTrue("$l ${short.length} de ${full.length}", short.length * 3 < full.length && "Hyoka" in short && "$" !in short)
        }
    }

    @Test fun onlyTheFactsTheQuestionNeeds() {
        assertNull(AssistantKnowledge.factsFor("Qual o melhor renderizador?", Lang.PT))
        AssistantKnowledge.factsFor("Como domestica um papagaio?", Lang.PT)!!.let { assertTrue(it, "sementes" in it && "montanha" !in it) }
        AssistantKnowledge.factsFor("Where do I find emeralds?", Lang.EN)!!.let { assertTrue(it, "mountain" in it && "Parrots" !in it) }
        AssistantKnowledge.factsFor("怎么驯服鹦鹉？", Lang.ZH)!!.let { assertTrue(it, "种子" in it && "绿宝石矿石" !in it) }
        val guide = LauncherGuide.context("como eu troco a skin?", Lang.PT, brief = true)!!; val whole = LauncherGuide.context("como eu troco a skin?", Lang.PT)!!
        assertTrue(guide, "Skins" in guide && guide.length < whole.length)
    }

    @Test fun chatDoesNotGoToTheWiki() {
        for (q in listOf("oi, tudo bem com você?", "quem é você?", "me conta uma piada?", "você gosta de creeper?", "o que você acha do Minecraft?", "how are you today?", "你喜欢猫吗？", "你马上要做什么？")) assertFalse(q, AssistantKnowledge.wantsWiki(q))
        for (q in listOf("como domestica um lobo?", "onde acha netherite?", "quanto de vida tem o warden?", "how do I make a nether portal?", "what do foxes eat?", "怎么驯服狼？", "下界合金在哪里找？")) assertTrue(q, AssistantKnowledge.wantsWiki(q))
        assertFalse(AssistantKnowledge.wantsWiki("onde baixar mods?"))
    }

    @Test fun theRecommendedModelFitsTheProcessor() {
        fun phone(ram: Float, ghz: Float) = DeviceHardware(ram, ram / 2, 8, ghz, "", "", true)
        assertEquals(LocalModel.GEMMA4_E2B, LocalModels.recommended(phone(10.9f, 3.2f)))
        assertEquals(LocalModel.GEMMA4_E4B, LocalModels.recommended(phone(15.2f, 4.3f)))
        assertEquals(LocalModel.GEMMA4_E2B, LocalModels.recommended(phone(7.3f, 2.8f)))
        assertEquals(LocalModel.QWEN3_17B, LocalModels.recommended(phone(3.7f, 2.2f)))
    }
}
