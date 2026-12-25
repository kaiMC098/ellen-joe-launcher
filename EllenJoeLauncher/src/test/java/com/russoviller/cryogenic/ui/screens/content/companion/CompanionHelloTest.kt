package com.russoviller.cryogenic.ui.screens.content.companion

import com.google.gson.JsonParser
import com.russoviller.cryogenic.assistant.HyokaLines
import com.russoviller.cryogenic.assistant.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** As apresentações e os sustos: cada fala tem a animação dela no modelo, e os gestos caem na palavra certa. */
class CompanionHelloTest {
    /** animation name -> duration from the companion GLB (empty when static) */
    private val clips: Map<String, Float> by lazy {
        val glb = listOf("src/main/assets/companion/ellen_joe.glb", "EllenJoeLauncher/src/main/assets/companion/ellen_joe.glb")
            .map(::File).first { it.exists() }
        val b = ByteBuffer.wrap(glb.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val json = JsonParser.parseString(String(b.array(), 20, b.getInt(12), Charsets.UTF_8)).asJsonObject
        val anims = json.getAsJsonArray("animations") ?: return@lazy emptyMap()
        val acc = json.getAsJsonArray("accessors")
        anims.associate { a -> val o = a.asJsonObject; o["name"].asString to acc[o.getAsJsonArray("samplers")[0].asJsonObject["input"].asInt].asJsonObject.getAsJsonArray("max")[0].asFloat }
    }

    @Test fun everyLineHasItsAnimation() {
        assumeTrue("Model has no authored animations", clips.isNotEmpty())
        for (l in Lang.entries) {
            for (g in HyokaLines.greetings("Hyoka", l)) g.scene?.let { assertTrue(it, it in clips && it in CompanionHello.SCENES) }
            for (s in HyokaLines.startles(l)) assertTrue(s.scene, s.scene in clips && s.scene in CompanionStartle.SCENES)
        }
        //todos os sustos duram o mesmo: o levantar e a neve contam o tempo do mesmo ponto
        assertEquals(1, CompanionStartle.SCENES.keys.map { "%.2f".format(clips.getValue(it)) }.distinct().size)
    }

    /** Toques na cabeça e nos pés, e a bravinha: a animação existe, e o rosto dela termina antes da animação. */
    @Test fun everyTouchHasItsAnimation() {
        assumeTrue("Model has no authored animations", clips.isNotEmpty())
        for (l in Lang.entries) for (spot in HyokaLines.Spot.entries) for (r in HyokaLines.touches(spot, l)) for (n in if (spot == HyokaLines.Spot.HAIR) listOf(1, -1).map { CompanionTouch.sided(r.scene, it) } else listOf(r.scene)) assertTrue(n, n in CompanionTouch.SCENES)
        for ((name, s) in CompanionTouch.SCENES) {
            val long = clips[name] ?: error("sem animação: $name")
            assertTrue(name, s.voiceAt < 1f && s.mark == null || s.mark!!.endInclusive < long - 0.3f)
            for (t in listOf(long - 0.25f, long)) assertTrue("$name $t", !s.mad(t) && !s.eyesShut(t) && !s.wide(t))
        }
    }

    @Test fun gesturesFollowTheVoice() {
        val voices = mapOf("hi_angel" to (floatArrayOf(0.03f, 1.30f, 3.06f, 4.56f) to 5.82f), "hi_bro" to (floatArrayOf(0.07f, 1.12f, 2.78f, 3.54f) to 4.80f), "hi_shake" to (floatArrayOf(0.05f, 0.77f, 1.42f) to 2.56f), "hi_hug" to (floatArrayOf(0.04f, 1.84f, 4.04f, 5.30f) to 6.92f))
        val marks = mapOf("hi_angel" to floatArrayOf(0.50f, 2.00f, 3.65f, 4.95f), "hi_bro" to floatArrayOf(0.45f, 1.50f, 3.16f, 3.92f), "hi_shake" to floatArrayOf(0.45f, 1.35f, 2.45f), "hi_hug" to floatArrayOf(0.45f, 1.75f, 3.70f, 4.75f))
        for ((name, voice) in voices) {
            val hello = CompanionHello.SCENES.getValue(name); val (beats, total) = voice; val w = hello.warp(beats, total)!!; val start = hello.voiceAt(beats) + BeatWarp.SOUND
            assertTrue(name, hello.voiceAt(beats) >= 0f)
            for ((k, m) in marks.getValue(name).withIndex()) assertEquals("$name $k", m, w.at(start + beats[k]), 0.16f)
            //o tempo da animação nunca volta nem dispara
            var last = w.at(0f); var t = 0f
            while (t < total + 2f) { t += 1f / 60f; val c = w.at(t); assertTrue("$name $t", c >= last - 1e-4f && c - last < 3.2f / 60f); last = c }
        }
        //sem voz ela se apresenta no tempo da própria animação
        assertEquals(null, CompanionHello.SCENES.getValue("hi_angel").warp(null, 0f))
    }
}
