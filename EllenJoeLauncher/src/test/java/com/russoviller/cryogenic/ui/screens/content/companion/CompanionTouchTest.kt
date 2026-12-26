package com.russoviller.cryogenic.ui.screens.content.companion

import com.google.gson.JsonParser
import com.russoviller.cryogenic.assistant.HyokaLines
import com.russoviller.cryogenic.assistant.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** Mexeram no cabelo dela, com ela de costas em qualquer ângulo: ela olha pelo ombro mais perto e o rosto acha a pessoa. */
class CompanionTouchTest {
    /** quanto o rosto dela já vira na animação, medido no modelo */
    private val drawn = 125f

    @Test fun looksOverTheNearestShoulder() {
        for (turns in listOf(-720f, -360f, 0f, 360f, 1080f)) {
            assertEquals(1, CompanionTouch.side(turns - 100f)); assertEquals(1, CompanionTouch.side(turns - 170f))
            assertEquals(-1, CompanionTouch.side(turns + 100f)); assertEquals(-1, CompanionTouch.side(turns + 170f))
            for (yaw in 90..270 step 5) {
                val y = turns + yaw; val side = CompanionTouch.side(y); val face = y + side * drawn + CompanionTouch.extra(y, side)
                val off = abs(((face % 360f) + 540f) % 360f - 180f)
                assertTrue("giro $yaw: o rosto ficou a $off graus da pessoa", off < 40f)
            }
        }
    }

    /** ela não dá um pulo de lado se ainda vier girando um pouco quando a animação começa */
    @Test fun turnsSmoothlyWithTheBody() {
        var last = CompanionTouch.extra(150f, -1); for (i in 1..70) { val now = CompanionTouch.extra(150f + i, -1); assertTrue(abs(now - last) < 1.1f); last = now }
    }

    @Test fun everyReactionHasItsAnimation() {
        val glb = listOf("src/main/assets/companion/ellen_joe.glb", "EllenJoeLauncher/src/main/assets/companion/ellen_joe.glb").map(::File).first { it.exists() }
        val file = ByteBuffer.wrap(glb.readBytes()).order(ByteOrder.LITTLE_ENDIAN); val size = file.getInt(12)
        val json = JsonParser.parseString(String(file.array(), 20, size, Charsets.UTF_8)).asJsonObject
        val anims = json.getAsJsonArray("animations") ?: return
        val accessors = json.getAsJsonArray("accessors")
        val length = anims.map { it.asJsonObject }.associate { a -> a["name"].asString to accessors[a.getAsJsonArray("samplers")[0].asJsonObject["input"].asInt].asJsonObject.getAsJsonArray("max")[0].asFloat }
        for (l in Lang.entries) for (spot in HyokaLines.Spot.entries) for (t in HyokaLines.touches(spot, l)) for (n in if (spot == HyokaLines.Spot.HAIR) listOf(CompanionTouch.sided(t.scene, 1), CompanionTouch.sided(t.scene, -1)) else listOf(t.scene)) {
            assertTrue("$n sem animação", n in length); val s = CompanionTouch.SCENES[n]; assertTrue("$n sem rosto", s != null)
            //o rosto volta para a frente antes de a próxima animação entrar
            assertEquals(n, 0f, s!!.looking(length.getValue(n) - 0.5f), 0f)
        }
        for (n in CompanionTouch.HAIR.keys) { var last = 0f; for (i in 0..700) { val v = CompanionTouch.HAIR.getValue(n).looking(i / 100f); assertTrue(abs(v - last) < 0.05f); last = v } }
    }
}
