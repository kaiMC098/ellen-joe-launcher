package com.russoviller.cryogenic.ui.screens.content.companion

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Onde o dedo tocou nela. [bone]: posição de um osso no mundo; [screen]: um ponto do mundo em pixels; [cam]: de onde a pessoa olha.
 * Todo osso usado aqui tem que estar em [BONES]: é essa lista que a tela 3D acompanha.
 */
internal class CompanionHit(private val bone: (String) -> DoubleArray?, private val screen: (DoubleArray) -> FloatArray?, private val cam: DoubleArray) {
    private fun at(name: String): DoubleArray? { check(name in BONES) { name }; return bone(name) }
    private var x = 0f
    private var y = 0f

    /** raio em pixels de r metros na profundidade de p */
    private fun pxRad(p: DoubleArray, r: Double): Float {
        val a = screen(p) ?: return 0f
        val b = screen(doubleArrayOf(p[0], p[1] + r, p[2])) ?: return 0f
        return abs(a[1] - b[1])
    }

    /** o toque está a menos de r metros do segmento a-b? caps=false: só a faixa entre as pontas */
    private fun near(a: DoubleArray?, b: DoubleArray?, r: Double, caps: Boolean): Boolean {
        if (a == null || b == null) return false
        val sa = screen(a) ?: return false
        val sb = screen(b) ?: return false
        val vx = sb[0] - sa[0]; val vy = sb[1] - sa[1]
        val l2 = (vx * vx + vy * vy).coerceAtLeast(1e-4f)
        var u = ((x - sa[0]) * vx + (y - sa[1]) * vy) / l2
        if (!caps && (u < 0f || u > 1f)) return false
        u = u.coerceIn(0f, 1f)
        val px = sa[0] + vx * u - x; val py = sa[1] + vy * u - y
        val rp = pxRad(along(a, b, u.toDouble()), r)
        return px * px + py * py <= rp * rp
    }
    private fun along(a: DoubleArray, b: DoubleArray, u: Double) = DoubleArray(3) { a[it] + (b[it] - a[it]) * u }

    fun test(px: Float, py: Float): Int {
        x = px; y = py
        val head = at("Head") ?: return NONE
        val hc = doubleArrayOf(head[0], head[1] + 0.14, head[2])
        val c = screen(hc) ?: return NONE
        val rad = pxRad(hc, 0.17); val dx = x - c[0]; val dy = y - c[1]
        //frente ou trás: para onde o rosto aponta comparado com a câmera
        val back = at("headfront")?.let { f -> (f[0] - head[0]) * (cam[0] - head[0]) + (f[2] - head[2]) * (cam[2] - head[2]) < 0.0 } == true
        if (dx * dx + dy * dy <= rad * rad) return if (back) HEAD_BACK else HEAD
        //de costas o cabelo cobre até o ombro
        if (back && near(hc, doubleArrayOf(head[0], head[1] + 0.07, head[2]), 0.16, caps = true)) return HEAD_BACK
        //tronco: do pescoço até a cintura (o cinto), sem descer pra saia
        val waist = at("Hips")?.let { doubleArrayOf(it[0], it[1] + 0.02, it[2]) }
        if (near(at("neck") ?: head, waist, 0.14, caps = false)) return BODY
        //braços e mãos (as mangas são fofas: raio maior em cima)
        for (sd in SIDES) {
            val el = at(sd + "ForeArm"); val wr = at(sd + "Hand")
            if (near(at(sd + "Arm"), el, 0.08, caps = true) || near(el, wr, 0.07, caps = true)) return BODY
            if (el != null && wr != null) {
                val l = sqrt((0..2).sumOf { (wr[it] - el[it]) * (wr[it] - el[it]) }).coerceAtLeast(1e-6)
                if (near(wr, along(wr, DoubleArray(3) { wr[it] + (wr[it] - el[it]) / l }, 0.10), 0.05, caps = true)) return BODY
            }
        }
        //pés: a bota inteira, do cano até o bico; vale o mais perto do dedo e, com um na frente do outro, o que está na frente
        var foot = NONE; var best = Float.MAX_VALUE
        for (sd in SIDES) {
            val ankle = at(sd + "Foot") ?: continue; val toe = at(sd + "ToeBase") ?: continue
            val tip = along(ankle, toe, 1.6); val top = at(sd + "Leg")?.let { along(ankle, it, 0.38) } ?: ankle
            if (!near(ankle, toe, 0.10, caps = true) && !near(toe, tip, 0.085, caps = true) && !near(ankle, top, 0.085, caps = true)) continue
            val mid = along(ankle, tip, 0.5); val on = screen(mid) ?: continue
            val far = sqrt((0..2).sumOf { (mid[it] - cam[it]) * (mid[it] - cam[it]) })
            val score = abs(x - on[0]) / pxRad(mid, 0.10).coerceAtLeast(1f) + (far * 8.0).toFloat()
            if (score < best) { best = score; foot = if (sd == "Left") LEFT_FOOT else RIGHT_FOOT }
        }
        return foot
    }

    companion object {
        const val NONE = 0
        /** tronco, braços e mãos */
        const val BODY = 1
        const val HEAD = 2
        /** o cabelo, com ela de costas */
        const val HEAD_BACK = 3
        /** os pés são os dela: de frente, o esquerdo aparece do lado direito da tela */
        const val LEFT_FOOT = 4
        const val RIGHT_FOOT = 5
        private val SIDES = listOf("Left", "Right")
        val BONES: Set<String> = setOf("Head", "headfront", "neck", "Hips") + SIDES.flatMap { s -> listOf("Arm", "ForeArm", "Hand", "Leg", "Foot", "ToeBase").map { s + it } }
    }
}
