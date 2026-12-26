package com.russoviller.cryogenic.ui.screens.content.companion

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlin.math.tan

/** Toca em cada lugar dela com a câmera da sala e o modelo de verdade, parada em pé: cabeça, tronco, mãos e cada um dos pés. */
class CompanionHitTest {
    private val file = ByteBuffer.wrap(
        listOf("src/main/assets/companion/ellen_joe.glb", "EllenJoeLauncher/src/main/assets/companion/ellen_joe.glb")
            .map(::File).first { it.exists() }.readBytes()
    ).order(ByteOrder.LITTLE_ENDIAN)
    private val size = file.getInt(12)
    private val json: JsonObject = JsonParser.parseString(String(file.array(), 20, size, Charsets.UTF_8)).asJsonObject
    private val bin = 20 + size + 8
    private val nodes = json.getAsJsonArray("nodes").map { it.asJsonObject }
    private val names = nodes.map { it["name"]?.asString ?: "" }

    /** o primeiro valor de uma trilha da animação */
    private fun first(accessor: Int, n: Int): FloatArray {
        val a = json.getAsJsonArray("accessors")[accessor].asJsonObject; val v = json.getAsJsonArray("bufferViews")[a["bufferView"].asInt].asJsonObject
        val at = bin + (v["byteOffset"]?.asInt ?: 0) + (a["byteOffset"]?.asInt ?: 0)
        return if (a["componentType"].asInt == 5126) FloatArray(n) { file.getFloat(at + it * 4) } else FloatArray(n) { file.getShort(at + it * 2) / 32767f }
    }

    /** cada osso no mundo, no começo de uma animação */
    private fun pose(clip: String): Map<String, DoubleArray> {
        fun arr(o: JsonObject, k: String, d: FloatArray) = o.getAsJsonArray(k)?.map { it.asFloat }?.toFloatArray() ?: d
        val t = nodes.map { arr(it, "translation", floatArrayOf(0f, 0f, 0f)) }.toTypedArray(); val r = nodes.map { arr(it, "rotation", floatArrayOf(0f, 0f, 0f, 1f)) }.toTypedArray(); val s = nodes.map { arr(it, "scale", floatArrayOf(1f, 1f, 1f)) }
        val an = json.getAsJsonArray("animations").map { it.asJsonObject }.first { it["name"].asString == clip }; val sm = an.getAsJsonArray("samplers")
        for (c in an.getAsJsonArray("channels").map { it.asJsonObject }) {
            val tg = c.getAsJsonObject("target"); val out = sm[c["sampler"].asInt].asJsonObject["output"].asInt
            when (tg["path"].asString) { "translation" -> t[tg["node"].asInt] = first(out, 3); "rotation" -> r[tg["node"].asInt] = first(out, 4) }
        }
        val parent = IntArray(nodes.size) { -1 }; nodes.forEachIndexed { i, n -> n.getAsJsonArray("children")?.forEach { parent[it.asInt] = i } }
        fun local(i: Int): Array<DoubleArray> {
            nodes[i].getAsJsonArray("matrix")?.let { m -> return Array(4) { row -> DoubleArray(4) { m[it * 4 + row].asDouble } } }
            val (x, y, z, w) = r[i].map { it.toDouble() }; val k = s[i].map { it.toDouble() }; val l = sqrt(x * x + y * y + z * z + w * w); val a = x / l; val b = y / l; val c = z / l; val d = w / l
            return arrayOf(
                doubleArrayOf((1 - 2 * (b * b + c * c)) * k[0], 2 * (a * b - c * d) * k[1], 2 * (a * c + b * d) * k[2], t[i][0].toDouble()),
                doubleArrayOf(2 * (a * b + c * d) * k[0], (1 - 2 * (a * a + c * c)) * k[1], 2 * (b * c - a * d) * k[2], t[i][1].toDouble()),
                doubleArrayOf(2 * (a * c - b * d) * k[0], 2 * (b * c + a * d) * k[1], (1 - 2 * (a * a + b * b)) * k[2], t[i][2].toDouble()), doubleArrayOf(0.0, 0.0, 0.0, 1.0))
        }
        val world = HashMap<Int, Array<DoubleArray>>()
        fun at(i: Int): Array<DoubleArray> = world.getOrPut(i) { val m = local(i); if (parent[i] < 0) m else { val p = at(parent[i]); Array(4) { a -> DoubleArray(4) { b -> (0..3).sumOf { p[a][it] * m[it][b] } } } } }
        return CompanionHit.BONES.associateWith { n -> val m = at(names.indexOf(n)); doubleArrayOf(m[0][3], m[1][3], m[2][3]) }
    }

    private val eye = doubleArrayOf(0.0, 0.98, 4.2)
    private val h = 1080.0; private val w = 1100.0
    /** a câmera da sala: lookAt(0, .98, 4.2 -> 0, .80, .25), 28 graus */
    private fun screen(p: DoubleArray): FloatArray {
        val l = sqrt(0.18 * 0.18 + 3.95 * 3.95); val fy = -0.18 / l; val fz = -3.95 / l
        val y = p[1] - eye[1]; val z = p[2] - eye[2]; val depth = y * fy + z * fz; val up = y * -fz + z * fy; val k = h / 2 / tan(Math.toRadians(14.0))
        return floatArrayOf((w / 2 + p[0] / depth * k).toFloat(), (h / 2 - up / depth * k).toFloat())
    }

    @Test fun everyBoneIsInTheModel() {
        assumeTrue("Model uses a different rig than legacy hyoka.glb", json.has("animations"))
        for (b in CompanionHit.BONES) assertTrue("$b not found in model", b in names)
    }

    @Test fun eachPlaceAnswers() {
        assumeTrue("Model has no authored animations", json.has("animations"))
        val b = pose("idle"); val hit = CompanionHit(b::get, ::screen, eye)
        fun tap(p: DoubleArray, dx: Float = 0f, dy: Float = 0f) = screen(p).let { hit.test(it[0] + dx, it[1] + dy) }
        fun mix(p: DoubleArray, q: DoubleArray, u: Double) = DoubleArray(3) { p[it] + (q[it] - p[it]) * u }
        for ((side, id) in listOf("Left" to CompanionHit.LEFT_FOOT, "Right" to CompanionHit.RIGHT_FOOT)) {
            val ankle = b.getValue(side + "Foot"); val toe = b.getValue(side + "ToeBase"); val knee = b.getValue(side + "Leg")
            //cano, tornozelo, meio, bico, e a sola; e uns pixels para cada lado, que dedo não é mira
            for (p in listOf(mix(ankle, knee, 0.25), ankle, mix(ankle, toe, 0.5), toe, mix(ankle, toe, 1.4))) for (dx in listOf(-28f, 0f, 28f)) assertEquals("$side ${p.toList()} $dx", id, tap(p, dx))
        }
        assertTrue("o pé esquerdo dela aparece do lado direito", screen(b.getValue("LeftFoot"))[0] > screen(b.getValue("RightFoot"))[0])
        assertEquals(CompanionHit.HEAD, tap(b.getValue("Head"), dy = -60f))
        assertEquals(CompanionHit.BODY, tap(mix(b.getValue("neck"), b.getValue("Hips"), 0.6)))
        assertEquals(CompanionHit.BODY, tap(b.getValue("RightHand")))
        //de costas, a cabeça inteira e o cabelo até o ombro são do cabelo; as costas continuam sendo do corpo
        val turned = b.mapValues { (_, p) -> doubleArrayOf(-p[0], p[1], 0.68 - p[2]) }; val behind = CompanionHit(turned::get, ::screen, eye)
        fun back(p: DoubleArray, dx: Float = 0f, dy: Float = 0f) = screen(p).let { behind.test(it[0] + dx, it[1] + dy) }
        val head = turned.getValue("Head")
        for (up in listOf(0.26, 0.14, 0.05, -0.04)) for (dx in listOf(-40f, 0f, 40f)) assertEquals("cabelo em $up, $dx", CompanionHit.HEAD_BACK, back(doubleArrayOf(head[0], head[1] + up, head[2]), dx))
        assertEquals(CompanionHit.BODY, back(mix(turned.getValue("neck"), turned.getValue("Hips"), 0.6)))
        //saia e pernas não têm reação, nem o fundo
        assertEquals(CompanionHit.NONE, tap(mix(b.getValue("Hips"), b.getValue("LeftLeg"), 0.6)))
        assertEquals(CompanionHit.NONE, hit.test(40f, 900f))
    }
}
