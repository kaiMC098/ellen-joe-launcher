package com.russoviller.cryogenic.ui.screens.content.companion

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Movimento da Hyoka por cima das animações do GLB. A cada quadro recebe a pose da animação e devolve a pose final:
 *
 * 1. Troca de animação por inércia: a pose nova começa valendo na hora e a diferença para a pose que estava na
 *    tela (com a velocidade que ela tinha) se dissolve numa curva de quinto grau. Nada para nem "derrete" no meio.
 * 2. Molas nos ossos: cabeça, braços, mãos e dedos seguem a animação com um pouco de atraso, passam do ponto e assentam.
 * 3. Vida: microbalanços que nunca se repetem, para ela nunca ficar congelada.
 * 4. Cadeias (cabelo, franja, fita, abas, saia): vários segmentos com mola, vento, inércia e colisão.
 * 5. Mãos: uma nunca entra na outra, nem quando as molas ou a troca de animação levariam para lá ([handsApart]).
 * 6. Sentada de pernas cruzadas: a canela de cima é um pêndulo que encosta na perna de baixo em vez de entrar nela, e as mãos
 *    continuam no joelho (uma em cima dele, a outra em cima da primeira) por mais que o corpo se mexa.
 *
 * Não depende de Android nem do Filament (matrizes 4x4 coluna-maior), então dá para testar fora do aparelho.
 */
class CompanionMotion(val names: Array<String>, private val parent: IntArray, rest: Array<FloatArray>, baseRest: FloatArray) {
    val count = names.size
    private val restT = FloatArray(count * 3)
    private val restQ = FloatArray(count * 4)
    private val restS = FloatArray(count * 3)

    /** pose da animação neste quadro (local) */
    private val inQ = FloatArray(count * 4)
    private val inT = FloatArray(count * 3)
    /** pose mostrada (depois da troca por inércia, antes das molas) */
    private val showQ = FloatArray(count * 4)
    private val showT = FloatArray(count * 3)
    private val prevShowQ = FloatArray(count * 4)
    private val prevShowT = FloatArray(count * 3)
    /** saída: rotação local final */
    private val outQ = FloatArray(count * 4)

    // troca por inércia: x(t) = a t^5 + b t^4 + c t^3 + d t^2 + v t + x0, por componente
    private val offX = FloatArray(count * 6)
    private val offV = FloatArray(count * 6)
    private var offTime = 0f
    private var offDur = 0f
    private var pendingFade = -1f
    private var frames = 0

    // molas dos ossos
    private class Spring(val bone: Int, val w: Float, val z: Float, val follow: Float, val max: Float, val leg: Boolean = false)
    private val springs = ArrayList<Spring>()
    private val sprQ = FloatArray(count * 4)
    private val sprW = FloatArray(count * 3)
    private val lastTarget = FloatArray(count * 4)

    // mundo
    private val wp = FloatArray(count * 3)
    private val wq = FloatArray(count * 4)
    private val wp0 = FloatArray(count * 3)
    private val wq0 = FloatArray(count * 4)
    private var scale = 1f

    /** O que a cena informa a cada quadro. */
    class Scene {
        /** velocidade do giro com o dedo (graus/s): a cabeça e o tronco ficam um pouco para trás */
        var yawVel = 0f
        /** quanto a cintura, o pescoço e a cabeça viram a mais, em graus, para o rosto achar a pessoa */
        var look = 0f
        /** quanto o corpo girou neste quadro (graus) e o eixo do giro */
        var yawStep = 0f
        var yawZ = 0f
        var yawX = 0f
        /** 1 = de pé; menor = mais quietinha (sentada) */
        var life = 1f
        var onSofa = false
        /** sentada de pernas cruzadas, com as mãos no joelho */
        var seated = false
        var wind = 1f
    }

    // ---------------- cadeias ----------------
    private class Kind(
        val hz: Float, val hzTip: Float, val damping: Float, val hang: Float, val wind: Float,
        val maxAngle: Float, val head: Boolean = false, val legs: Boolean = false, val sofa: Boolean = false, val carry: Float = 0f,
        /** quanto da virada do corpo (girar com o dedo) a peça acompanha junto: 1 = gira colada, 0 = inércia toda */
        val spin: Float = 0f,
        /** quanto o ar levanta a peça quando ela sobe ou cai (pulos), e quanto disso é para fora */
        val loft: Float = 0f, val flare: Float = 0f,
        /** o mesmo que [carry], para cima e para baixo: a saia abre no pulo sem virar */
        val rise: Float = carry
    )
    private class Chain(val kind: Kind, val nodes: IntArray, val phase: Float) {
        val n = nodes.size - 1
        val x = FloatArray(n * 3); val v = FloatArray(n * 3)
        val len = FloatArray(n)
        /** direção de repouso de cada segmento no mundo e no espaço do osso pai */
        val dirW = FloatArray(n * 3); val dirP = FloatArray(n * 3)
        /** saia: a mesma direção no espaço de cada coxa */
        val dirL = FloatArray(n * 3); val dirR = FloatArray(n * 3)
        var side = 0.5f
        var skirt = false
        /** abas e fitas laterais: encostam na mão desse lado */
        var hand = false; var right = false; var handDepth = 0.03f
        /** onde o repouso estava no passo anterior (o ar freia a mecha em relação a isso) */
        val goalPrev = FloatArray(n * 3)
        /** quanto a mão está empurrando cada segmento para dentro (suavizado) */
        val press = FloatArray(n)
        /** quanto cada colisor pode empurrar sem deformar o repouso */
        val reach = Array(n) { FloatArray(0) }
        var ringNext: Chain? = null
        val ringLen = FloatArray(n)
        val parentPrevP = FloatArray(3); val parentPrevQ = FloatArray(4)
    }
    private val chains = ArrayList<Chain>()
    private var simReady = false

    private class Capsule(val a: Int, val b: Int, val r: Float, val head: Boolean, val legs: Boolean, val up: Float = 0f) {
        val pa = FloatArray(3); val pb = FloatArray(3)
    }
    private val capsules = ArrayList<Capsule>()

    private val iHead = index("Head"); private val iHips = index("Hips")
    private val iLegL = index("LeftUpLeg"); private val iLegR = index("RightUpLeg")
    private val iSpine = intArrayOf(index("Spine02"), index("Spine01"), index("Spine"), index("neck"), index("Head"))
    private val spineShare = floatArrayOf(0.16f, 0.16f, 0.16f, 0.22f, 0.30f)
    private var time = 0f
    private var lag = 0f

    fun index(n: String) = names.indexOf(n)

    private fun buildSprings() {
        fun add(n: String, hz: Float, z: Float, follow: Float, maxDeg: Float, leg: Boolean = false) {
            val i = index(n); if (i >= 0) springs += Spring(i, hz * TAU, z, follow, maxDeg * DEG, leg)
        }
        for (n in listOf("Spine02", "Spine01", "Spine")) add(n, 3.6f, 0.62f, 0.72f, 6f)
        add("neck", 3.0f, 0.52f, 0.70f, 8f); add("Head", 2.6f, 0.48f, 0.68f, 12f)
        for (sd in listOf("Left", "Right")) {
            add(sd + "Shoulder", 3.8f, 0.60f, 0.72f, 6f)
            add(sd + "Arm", 3.9f, 0.62f, 0.78f, 11f)
            add(sd + "ForeArm", 3.4f, 0.54f, 0.76f, 14f)
            add(sd + "Hand", 2.8f, 0.46f, 0.70f, 18f)
            for (f in listOf("Fingers", "Index", "Ring", "Pinky", "Thumb")) { add(sd + f + "1", 3.0f, 0.45f, 0.62f, 20f); add(sd + f + "2", 2.5f, 0.42f, 0.58f, 24f) }
        }
        //só valem sentada de pernas cruzadas: em pé, as pernas são exatamente as da animação (o pé não escorrega)
        add("RightLeg", 2.4f, 0.42f, 0.80f, 7f, leg = true); add("RightFoot", 2.0f, 0.34f, 0.66f, 12f, leg = true)
    }

    private fun kindOf(n: String) = when {
        //cabelo solto: raiz mais firme, ponta mais mole e atrasada
        n.startsWith("Hair") -> Kind(2.2f, 1.75f, 0.40f, 0.42f, 0.085f, 0.50f, head = true, carry = 0.56f, loft = 0.20f, flare = 0.33f)
        n.startsWith("Bang") -> Kind(2.6f, 2.6f, 0.32f, 0.12f, 0.050f, 0.20f, carry = 0.50f, loft = 0.05f, flare = 0.06f)
        n.startsWith("Ahoge") -> Kind(3.1f, 3.1f, 0.17f, 0.0f, 0.075f, 0.50f, carry = 0.40f)
        n.startsWith("Ribbon") -> Kind(1.9f, 1.6f, 0.34f, 0.55f, 0.080f, 0.60f, carry = 0.40f, loft = 0.28f, flare = 0.28f)
        n.startsWith("Fin") -> Kind(2.3f, 1.9f, 0.36f, 0.25f, 0.050f, 0.55f, legs = true, sofa = true, carry = 0.45f, spin = 0.84f, loft = 0.20f, flare = 0.10f)
        n.startsWith("Tail") -> Kind(1.6f, 1.35f, 0.33f, 0.70f, 0.085f, 1.05f, legs = true, sofa = true, carry = 0.35f, spin = 0.72f, loft = 0.30f, flare = 0.12f)
        n.startsWith("Skirt") -> Kind(2.5f, 2.0f, 0.36f, 0.10f, 0.045f, 0.85f, legs = true, sofa = true, carry = 0.45f, spin = 0.93f, loft = 0.04f, flare = 0.09f, rise = 0.76f)
        else -> null
    }

    private fun buildChains() {
        fun cap(a: String, b: String, r: Float, head: Boolean = false, legs: Boolean = false, up: Float = 0f) {
            val ia = index(a); val ib = index(b); if (ia >= 0 && ib >= 0) capsules += Capsule(ia, ib, r, head, legs, up)
        }
        cap("Head", "Head", 0.088f, head = true, up = 0.075f)
        cap("neck", "Head", 0.050f, head = true)
        cap("LeftShoulder", "LeftArm", 0.045f, head = true); cap("RightShoulder", "RightArm", 0.045f, head = true)
        cap("Spine", "Spine01", 0.085f, head = true)
        cap("LeftUpLeg", "LeftLeg", 0.066f, legs = true); cap("RightUpLeg", "RightLeg", 0.066f, legs = true)
        updateCapsules()

        val roots = names.indices.filter { names[it].endsWith("_0") }
        for (r in roots) {
            val base = names[r].dropLast(2)
            val kind = kindOf(base) ?: continue
            val list = ArrayList<Int>(); var k = 0
            while (true) { val i = index("${base}_$k"); if (i < 0) break; list += i; k++ }
            val end = index("${base}_e"); if (end < 0) continue
            list += end
            val ch = Chain(kind, list.toIntArray(), (chains.size * 2.399f) % TAU)
            ch.skirt = base.startsWith("Skirt")
            ch.hand = base.startsWith("Fin") || base.startsWith("Tail"); ch.right = base.endsWith("R")
            ch.handDepth = if (base.startsWith("Fin")) 0.09f else 0.04f
            for (s in 0 until ch.n) {
                val a = ch.nodes[s]; val b = ch.nodes[s + 1]
                for (c in 0..2) tmpA[c] = wp[b * 3 + c] - wp[a * 3 + c]
                val l = max(1e-5f, len(tmpA)); ch.len[s] = l
                for (c in 0..2) ch.dirW[s * 3 + c] = tmpA[c] / l
                //no espaço do osso pai do segmento (o anterior da cadeia, já girado)
                unrotate(wq, parent[a] * 4, ch.dirW, s * 3, ch.dirP, s * 3)
                if (iLegL >= 0 && iLegR >= 0) {
                    unrotate(wq, iLegL * 4, ch.dirW, s * 3, ch.dirL, s * 3); unrotate(wq, iLegR * 4, ch.dirW, s * 3, ch.dirR, s * 3)
                }
                ch.reach[s] = FloatArray(capsules.size) { ci -> min(capsules[ci].r, capDist(capsules[ci], wp, b * 3) * 0.97f) }
            }
            if (iHips >= 0) {
                val u = ((wp[r * 3] - wp[iHips * 3] + 0.07f) / 0.14f).coerceIn(0f, 1f); ch.side = u * u * (3 - 2 * u)
            }
            chains += ch
        }
        //saia: cada gomo conhece o vizinho (o tecido anda junto)
        val sk = chains.filter { names[it.nodes[0]].startsWith("Skirt") }
        if (sk.size > 2) for (i in sk.indices) {
            val nx = sk[(i + 1) % sk.size]; sk[i].ringNext = nx
            for (s in 0 until min(sk[i].n, nx.n)) sk[i].ringLen[s] = dist(wp, sk[i].nodes[s + 1] * 3, wp, nx.nodes[s + 1] * 3)
        }
        //as fitas nascem na ponta das abas: calcula as abas primeiro
        chains.sortBy { if (names[it.nodes[0]].startsWith("Tail")) 1 else 0 }
        wq.copyInto(wq0); wp.copyInto(wp0)
    }

    // ---------------- entrada e saída ----------------
    /** Pose da animação (matriz local) do osso [i]. */
    fun setLocal(i: Int, m: FloatArray) {
        quatFrom(m, inQ, i * 4); for (c in 0..2) inT[i * 3 + c] = m[12 + c]
    }

    /** true se o osso é de uma cadeia (não vem da animação). */
    fun isChain(i: Int): Boolean = names[i].let { n -> n.length > 2 && n[n.length - 2] == '_' && kindOf(n) != null }

    /** A próxima pose é de outra animação: dissolve a diferença em [dur] segundos. */
    fun transition(dur: Float) { pendingFade = dur }

    fun reset() { frames = 0; simReady = false; pendingFade = -1f; offDur = 0f; lag = 0f; seat = 0f; push.fill(0f); hold = 0f }

    /** Matriz local final do osso [i]. */
    fun getLocal(i: Int, out: FloatArray) {
        val q = i * 4
        val x = outQ[q]; val y = outQ[q + 1]; val z = outQ[q + 2]; val w = outQ[q + 3]
        val sx = restS[i * 3]; val sy = restS[i * 3 + 1]; val sz = restS[i * 3 + 2]
        out[0] = (1 - 2 * (y * y + z * z)) * sx; out[1] = 2 * (x * y + z * w) * sx; out[2] = 2 * (x * z - y * w) * sx; out[3] = 0f
        out[4] = 2 * (x * y - z * w) * sy; out[5] = (1 - 2 * (x * x + z * z)) * sy; out[6] = 2 * (y * z + x * w) * sy; out[7] = 0f
        out[8] = 2 * (x * z + y * w) * sz; out[9] = 2 * (y * z - x * w) * sz; out[10] = (1 - 2 * (x * x + y * y)) * sz; out[11] = 0f
        out[12] = showT[i * 3]; out[13] = showT[i * 3 + 1]; out[14] = showT[i * 3 + 2]; out[15] = 1f
    }

    // ---------------- quadro ----------------
    private val rv = FloatArray(3); private val rq = FloatArray(4); private val rq2 = FloatArray(4)
    private val tmpA = FloatArray(3); private val tmpB = FloatArray(3); private val tmpC = FloatArray(3)

    fun update(dtIn: Float, base: FloatArray, sc: Scene) {
        val dt = dtIn.coerceIn(1f / 500f, 0.05f)
        time += dt
        inertia(dt)
        showQ.copyInto(outQ)
        seat = if (frames == 0) (if (sc.seated) 1f else 0f) else seat + ((if (sc.seated) 1f else 0f) - seat) * (1f - exp(-dt * 13f))
        if (seat < 0.002f) seat = 0f
        alive(sc)
        //giro com o dedo: cintura, pescoço e cabeça chegam um pouco depois do quadril
        lag += ((-sc.yawVel * 0.055f).coerceIn(-24f, 24f) - lag) * (1f - exp(-dt * 9f))
        val turn = lag + sc.look
        if (abs(turn) > 0.01f) for (k in iSpine.indices) worldYaw(iSpine[k], turn * spineShare[k] * DEG, base)
        spring(dt)
        forward(base)
        if (seat > 0f) { crossedLeg(); restHands(base); forward(base) }
        if (seat < 1f && handsApart(dt)) forward(base)
        airflow(dt)
        simulate(dt, sc)
        frames++
    }

    private fun inertia(dt: Float) {
        if (frames == 0) {
            inQ.copyInto(showQ); inT.copyInto(showT); inQ.copyInto(prevShowQ); inT.copyInto(prevShowT)
            pendingFade = -1f; offDur = 0f; return
        }
        if (pendingFade > 0f) {
            //show = pose na tela no quadro passado; prevShow = um quadro antes
            offDur = pendingFade; offTime = 0f; pendingFade = -1f
            for (i in 0 until count) {
                diff(showQ, i * 4, inQ, i * 4, rv)
                diff(prevShowQ, i * 4, inQ, i * 4, tmpB)
                for (c in 0..2) {
                    offX[i * 6 + c] = rv[c]; offV[i * 6 + c] = ((rv[c] - tmpB[c]) / dt).coerceIn(-9f, 9f)
                    val d1 = showT[i * 3 + c] - inT[i * 3 + c]
                    offX[i * 6 + 3 + c] = d1; offV[i * 6 + 3 + c] = (showT[i * 3 + c] - prevShowT[i * 3 + c]) / dt
                }
            }
        }
        showQ.copyInto(prevShowQ); showT.copyInto(prevShowT)
        offTime += dt
        val live = offTime < offDur
        for (i in 0 until count) {
            if (!live) {
                for (c in 0..3) showQ[i * 4 + c] = inQ[i * 4 + c]
                for (c in 0..2) showT[i * 3 + c] = inT[i * 3 + c]
                continue
            }
            for (c in 0..2) rv[c] = decay(offX[i * 6 + c], offV[i * 6 + c])
            fromRotVec(rv, rq); mul(rq, 0, inQ, i * 4, showQ, i * 4)
            for (c in 0..2) showT[i * 3 + c] = inT[i * 3 + c] + decay(offX[i * 6 + 3 + c], offV[i * 6 + 3 + c])
        }
    }

    /** x0 com velocidade v0 até zero em offDur, chegando com velocidade e aceleração zero. */
    private fun decay(x0In: Float, v0In: Float): Float {
        var x0 = x0In; var v0 = v0In
        if (x0 == 0f && v0 == 0f) return 0f
        val s = if (x0 < 0f) -1f else 1f
        x0 *= s; v0 *= s
        var t1 = offDur
        if (v0 < 0f && x0 > 1e-6f) t1 = min(t1, -5f * x0 / v0).coerceAtLeast(offDur * 0.35f)
        val t = offTime; if (t >= t1) return 0f
        val u = t / t1
        //Hermite quíntico: posição, velocidade e aceleração (0) nas duas pontas
        val u3 = u * u * u; val u4 = u3 * u; val u5 = u4 * u
        val h0 = 1 - 10 * u3 + 15 * u4 - 6 * u5
        val h1 = u - 6 * u3 + 8 * u4 - 3 * u5
        return s * (x0 * h0 + v0 * t1 * h1)
    }

    /** microbalanços (somas de senos que não fecham ciclo juntas) */
    private fun alive(sc: Scene) {
        val a = sc.life; if (a <= 0f) return
        val t = time
        fun n(p: Float, f: Float) = 0.6f * sin(t * f + p) + 0.3f * sin(t * f * 1.73f + p * 2.1f) + 0.1f * sin(t * f * 3.31f + p * 3.7f)
        fun add(i: Int, x: Float, y: Float, z: Float) {
            if (i < 0) return
            tmpA[0] = x * a * DEG; tmpA[1] = y * a * DEG; tmpA[2] = z * a * DEG
            fromRotVec(tmpA, rq); mul(outQ, i * 4, rq, 0, rq2, 0); rq2.copyInto(outQ, i * 4)
        }
        add(iSpine[1], 0.5f * n(0.3f, 0.9f), 0.9f * n(1.9f, 0.62f), 0.6f * n(4.1f, 0.71f))
        add(iSpine[3], 0.7f * n(2.2f, 1.02f), 1.0f * n(0.7f, 0.77f), 0.9f * n(5.3f, 0.66f))
        add(iSpine[4], 1.0f * n(3.4f, 1.18f), 1.4f * n(2.7f, 0.83f), 1.5f * n(1.1f, 0.58f))
        for ((k, sd) in SIDES.withIndex()) {
            val p = k * 2.6f
            add(armIdx[k * 5], 0.8f * n(p + .4f, 0.92f), 0f, 0.8f * n(p + 1.6f, 0.74f))
            add(armIdx[k * 5 + 1], 1.1f * n(p + 2.4f, 0.98f), 0.8f * n(p + .9f, 0.8f), 0f)
            add(armIdx[k * 5 + 2], 1.8f * n(p + 3.1f, 1.1f), 0f, 1.8f * n(p + .2f, 0.9f))
            add(armIdx[k * 5 + 3], fingerAxis * 3.0f * n(p + 1.2f, 1.25f), 0f, 0f)
            add(armIdx[k * 5 + 4], fingerAxis * 2.5f * n(p + 2.9f, 1.07f), 0f, 0f)
            add(looseIdx[k * 2], fingerAxis * 3.2f * n(p + .5f, 1.18f), 0f, 0f)
            add(looseIdx[k * 2 + 1], fingerAxis * 3.6f * n(p + 4.4f, 1.12f), 0f, 0f)
        }
    }
    private val armIdx = IntArray(10).also { a ->
        for ((k, sd) in SIDES.withIndex()) for ((j, n) in listOf("Arm", "ForeArm", "Hand", "Fingers1", "Index1").withIndex()) a[k * 5 + j] = index(sd + n)
    }
    private val looseIdx = IntArray(4) { index(SIDES[it / 2] + if (it % 2 == 0) "Ring1" else "Pinky1") }
    private val fingerAxis = 1f

    /** gira o osso em volta do eixo vertical do mundo (antes das molas) */
    private fun worldYaw(i: Int, ang: Float, base: FloatArray) {
        if (i < 0) return
        val p = parent[i]
        //rotação do pai no quadro anterior já basta (o ângulo é pequeno)
        if (p >= 0) { tmpB[0] = 0f; tmpB[1] = 1f; tmpB[2] = 0f; unrotate(wq, p * 4, tmpB, 0, tmpA, 0) } else { tmpA[0] = 0f; tmpA[1] = 1f; tmpA[2] = 0f }
        for (c in 0..2) tmpA[c] *= ang
        fromRotVec(tmpA, rq); mul(rq, 0, outQ, i * 4, rq2, 0); rq2.copyInto(outQ, i * 4)
    }

    private fun spring(dt: Float) {
        for (s in springs) {
            val q = s.bone * 4; val w = s.bone * 3
            if (frames == 0 || s.leg && seat == 0f) {
                for (c in 0..3) { sprQ[q + c] = outQ[q + c]; lastTarget[q + c] = outQ[q + c] }
                for (c in 0..2) sprW[w + c] = 0f
                continue
            }
            diff(outQ, q, lastTarget, q, tmpC)             //quanto o alvo andou
            val n = max(1, ceil(dt * 160f).toInt()); val h = dt / n
            for (k in 1..n) {
                //alvo no meio do quadro
                val f = k.toFloat() / n
                for (c in 0..2) tmpA[c] = tmpC[c] * f
                fromRotVec(tmpA, rq); mul(rq, 0, lastTarget, q, rq2, 0)
                diff(rq2, 0, sprQ, q, rv)
                for (c in 0..2) {
                    sprW[w + c] += (s.w * s.w * rv[c] + 2 * s.z * s.w * (s.follow * tmpC[c] / dt - sprW[w + c])) * h
                    tmpB[c] = sprW[w + c] * h
                }
                fromRotVec(tmpB, rq); mul(rq, 0, sprQ, q, rq2, 0); norm(rq2, 0); rq2.copyInto(sprQ, q)
            }
            for (c in 0..3) lastTarget[q + c] = outQ[q + c]
            //limite: a mola nunca descola demais da animação
            diff(sprQ, q, outQ, q, rv); val a = len(rv)
            if (a > s.max) {
                val k = s.max / a; for (c in 0..2) { rv[c] *= k; sprW[w + c] *= 0.9f }
                fromRotVec(rv, rq); mul(rq, 0, outQ, q, rq2, 0); rq2.copyInto(sprQ, q)
            }
            if (s.leg && seat < 1f) { nlerp(outQ, q, sprQ, q, seat, rq2); rq2.copyInto(outQ, q) } else for (c in 0..3) outQ[q + c] = sprQ[q + c]
        }
    }

    // ---------------- sentada de pernas cruzadas ----------------
    /** 0..1: quanto vale a física das pernas cruzadas e das mãos no joelho */
    private var seat = 0f
    private val iThigh = index("RightUpLeg"); private val iCalf = index("RightLeg"); private val iFoot = index("RightFoot")
    private val iKneeL = index("LeftLeg"); private val iAnkleL = index("LeftFoot")
    private val calfQ = FloatArray(4); private val ankle = FloatArray(3); private val hinge = FloatArray(3); private val hingeP = FloatArray(3)
    private val onA = FloatArray(3); private val onB = FloatArray(3)

    /**
     * A canela de cima balança solta no joelho (nunca duas balançadas iguais) e bate na perna de baixo sem entrar nela: se a mola ou o
     * balanço levariam a canela para dentro, ela gira de volta em volta do joelho até só encostar, e perde a velocidade que ia para lá.
     */
    private fun crossedLeg() {
        if (iThigh < 0 || iCalf < 0 || iFoot < 0 || iLegL < 0 || iKneeL < 0 || iAnkleL < 0) return
        val k = iCalf * 3
        //onde a animação põe o tornozelo: é a folga que a malha tem de verdade
        mul(wq, iThigh * 4, showQ, iCalf * 4, calfQ, 0); ankleOf(calfQ, k)
        val free0 = gap(k, iLegL * 3, iKneeL * 3); val free1 = gap(k, iKneeL * 3, iAnkleL * 3)
        for (c in 0..3) calfQ[c] = wq[iCalf * 4 + c]
        ankleOf(calfQ, k)
        //dobradiça do joelho: positivo fecha (leva o pé para trás)
        for (c in 0..2) { tmpA[c] = wp[k + c] - wp[iThigh * 3 + c]; tmpB[c] = ankle[c] - wp[k + c] }
        cross(tmpA, tmpB, hinge)
        turnCalf(hinge, 1.5f * seat * DEG * (0.6f * sin(time * 0.83f + 1.1f) + 0.4f * sin(time * 1.47f + 4.2f)), k)
        //a mesma dobradiça no espaço da coxa, que é onde a mola da canela guarda a velocidade
        unrotate(wq, iThigh * 4, hinge, 0, hingeP, 0)
        var hit = 0f; var total = 0f
        for (round in 0 until 4) {
            var open = 0f
            for (part in 0..1) {
                val d = if (part == 0) gap(k, iLegL * 3, iKneeL * 3) else gap(k, iKneeL * 3, iAnkleL * 3)
                val need = min(if (part == 0) free0 else free1, if (part == 0) TOUCH_THIGH else TOUCH_CALF) - d
                if (need < 1e-5f || d < 1e-5f) continue
                if (round == 0) hit = max(hit, need)
                //quanto a folga aumenta abrindo o joelho
                for (c in 0..2) { tmpA[c] = onA[c] - wp[k + c]; tmpB[c] = (onA[c] - onB[c]) / d }
                val arm = cross(tmpA, tmpB, tmpC)
                val lever = -arm * (tmpC[0] * hinge[0] + tmpC[1] * hinge[1] + tmpC[2] * hinge[2])
                open = max(open, need / max(lever, 0.05f))
            }
            if (open <= 0f) break
            turnCalf(hinge, -min(open, 6f * DEG), k)
            total += min(open, 6f * DEG)
        }
        if (hit > 0f) {
            //contato macio: encostar de leve quase não empurra; batendo de verdade, segura tudo e sai a velocidade que ia para dentro
            val firm = hit / (hit + SQUEEZE)
            turnCalf(hinge, total * (1f - firm), k)
            val into = sprW[k] * hingeP[0] + sprW[k + 1] * hingeP[1] + sprW[k + 2] * hingeP[2]
            if (into > 0f) for (c in 0..2) sprW[k + c] -= hingeP[c] * into * firm * firm
        }
        conj(wq, iThigh * 4, rq); mul(rq, 0, calfQ, 0, outQ, iCalf * 4); norm(outQ, iCalf * 4)
    }

    private fun ankleOf(q: FloatArray, knee: Int) {
        for (c in 0..2) tmpA[c] = showT[iFoot * 3 + c] * scale
        rotate(q, 0, tmpA, 0, tmpB, 0); for (c in 0..2) ankle[c] = wp[knee + c] + tmpB[c]
    }

    /** gira a canela em volta do joelho */
    private fun turnCalf(axis: FloatArray, angle: Float, knee: Int) {
        for (c in 0..2) tmpA[c] = axis[c] * angle
        fromRotVec(tmpA, rq); mul(rq, 0, calfQ, 0, rq2, 0); norm(rq2, 0); rq2.copyInto(calfQ); ankleOf(calfQ, knee)
    }

    /** distância entre a canela de cima (joelho [k] até o tornozelo) e o osso [a]-[b] da perna de baixo; onA e onB = os pontos mais perto */
    private fun gap(k: Int, a: Int, b: Int): Float {
        var aa = 0f; var ee = 0f; var f = 0f; var cc = 0f; var bb = 0f
        for (c in 0..2) {
            val d1 = ankle[c] - wp[k + c]; val d2 = wp[b + c] - wp[a + c]; val r = wp[k + c] - wp[a + c]
            aa += d1 * d1; ee += d2 * d2; f += d2 * r; cc += d1 * r; bb += d1 * d2
        }
        val den = aa * ee - bb * bb
        var u = if (den > 1e-10f) ((bb * f - cc * ee) / den).coerceIn(0f, 1f) else 0f
        var v = (bb * u + f) / max(ee, 1e-9f)
        if (v < 0f) { v = 0f; u = (-cc / max(aa, 1e-9f)).coerceIn(0f, 1f) } else if (v > 1f) { v = 1f; u = ((bb - cc) / max(aa, 1e-9f)).coerceIn(0f, 1f) }
        for (c in 0..2) { onA[c] = wp[k + c] + (ankle[c] - wp[k + c]) * u; onB[c] = wp[a + c] + (wp[b + c] - wp[a + c]) * v }
        return dist(onA, 0, onB, 0)
    }

    private val armBones = Array(2) { k -> intArrayOf(index(SIDES[k] + "Arm"), index(SIDES[k] + "ForeArm"), index(SIDES[k] + "Hand")) }
    /** caminho do quadril até a mão, para saber onde a animação põe ela */
    private val handPath = Array(2) { k ->
        val l = ArrayList<Int>(); var i = index(SIDES[k] + "Hand"); while (i >= 0) { l.add(0, i); i = parent[i] }; l.toIntArray()
    }
    private val fingers = names.indices.filter { i -> listOf("Fingers", "Index", "Ring", "Pinky", "Thumb").any { f -> names[i] == "Left${f}1" || names[i] == "Left${f}2" || names[i] == "Right${f}1" || names[i] == "Right${f}2" } }.toIntArray()
    private val handP = FloatArray(3); private val handQ = FloatArray(4); private val elbow = FloatArray(3); private val armQ = FloatArray(4); private val foreQ = FloatArray(4)

    /**
     * As molas da coluna e dos braços deixavam as mãos escorregando em cima do joelho. Aqui o braço se dobra (ombro e cotovelo) até a
     * mão ficar onde a animação põe: a direita no joelho e a esquerda em cima dela.
     */
    private fun restHands(base: FloatArray) {
        for (k in 0..1) {
            val (iS, iE, iH) = armBones[k]; if (iS < 0 || iE < 0 || iH < 0) continue
            //a mão na pose da animação, sem as molas
            quatFrom(base, handQ, 0); for (c in 0..2) handP[c] = base[12 + c]
            for (i in handPath[k]) {
                for (c in 0..2) tmpA[c] = showT[i * 3 + c] * scale
                rotate(handQ, 0, tmpA, 0, tmpB, 0); for (c in 0..2) handP[c] += tmpB[c]
                mul(handQ, 0, showQ, i * 4, rq2, 0); rq2.copyInto(handQ)
            }
            for (c in 0..2) handP[c] = wp[iH * 3 + c] + (handP[c] - wp[iH * 3 + c]) * seat
            nlerp(wq, iH * 4, handQ, 0, seat, rq2); rq2.copyInto(handQ)
            reach(k)
        }
        //os dedos também: apoiados, quase não se mexem sozinhos
        for (i in fingers) { nlerp(outQ, i * 4, showQ, i * 4, seat * 0.88f, rq2); rq2.copyInto(outQ, i * 4) }
    }

    /** dobra o ombro e o cotovelo do braço [k] até a mão chegar em handP, na rotação handQ */
    private fun reach(k: Int) {
        val (iS, iE, iH) = armBones[k]
        //braço de dois ossos: comprimento de cada um, distância até a mão e para que lado o cotovelo já aponta
        val a = dist(wp, iS * 3, wp, iE * 3); val b = dist(wp, iE * 3, wp, iH * 3)
        for (c in 0..2) { tmpA[c] = handP[c] - wp[iS * 3 + c]; tmpB[c] = wp[iE * 3 + c] - wp[iS * 3 + c] }
        val far = len(tmpA).coerceAtLeast(1e-5f); val d = far.coerceIn(abs(a - b) + 0.002f, a + b - 0.0005f)
        for (c in 0..2) tmpA[c] /= far
        val along = tmpA[0] * tmpB[0] + tmpA[1] * tmpB[1] + tmpA[2] * tmpB[2]
        for (c in 0..2) tmpC[c] = tmpB[c] - tmpA[c] * along
        val out = len(tmpC); if (out < 1e-4f) return
        val ca = ((a * a + d * d - b * b) / (2f * a * d)).coerceIn(-1f, 1f); val sa = sqrt(max(0f, 1f - ca * ca))
        for (c in 0..2) { elbow[c] = wp[iS * 3 + c] + tmpA[c] * a * ca + tmpC[c] / out * a * sa; handP[c] = wp[iS * 3 + c] + tmpA[c] * d }
        //braço, antebraço e mão no mundo e de volta para o espaço de cada pai
        for (c in 0..2) { tmpB[c] /= a; tmpC[c] = (elbow[c] - wp[iS * 3 + c]) / a }
        between(tmpB, tmpC, rq); mul(rq, 0, wq, iS * 4, armQ, 0); norm(armQ, 0)
        for (c in 0..2) { tmpB[c] = (wp[iH * 3 + c] - wp[iE * 3 + c]) / b; tmpC[c] = (handP[c] - elbow[c]) / b }
        between(tmpB, tmpC, rq); mul(rq, 0, wq, iE * 4, foreQ, 0); norm(foreQ, 0)
        conj(wq, parent[iS] * 4, rq); mul(rq, 0, armQ, 0, outQ, iS * 4)
        conj(armQ, 0, rq); mul(rq, 0, foreQ, 0, outQ, iE * 4)
        conj(foreQ, 0, rq); mul(rq, 0, handQ, 0, outQ, iH * 4)
    }

    // ---------------- uma mão não entra na outra ----------------
    /** quanto as mãos estão sendo afastadas uma da outra (a direita anda metade, a esquerda a outra metade, para o lado contrário) */
    private val push = FloatArray(3)
    /** 1 = as mãos estão encostadas na animação (palmas juntas): na tela elas ficam encostadas do mesmo jeito, sem as molas abrirem uma fresta */
    private var hold = 0f
    private val heldP = Array(2) { FloatArray(3) }; private val heldQ = Array(2) { FloatArray(4) }
    private val besideP = FloatArray(3); private val besideQ = FloatArray(4)
    private val iTip = IntArray(4) { index(SIDES[it / 2] + "Fingers" + (it % 2 + 1)) }
    /** punho, palma e dedos de cada mão: na tela e como a animação desenhou */
    private val shownHand = Array(2) { FloatArray(PADS * 6) }
    private val drawnHand = Array(2) { FloatArray(PADS * 6) }
    private val awayShown = FloatArray(3); private val awayDrawn = FloatArray(3)

    private fun pads(k: Int, hand: FloatArray, q: FloatArray, elbowX: Float, elbowY: Float, elbowZ: Float, o: FloatArray, bend1: FloatArray, bend2: FloatArray) {
        //punho: os últimos 6 cm do antebraço
        val ex = elbowX - hand[0]; val ey = elbowY - hand[1]; val ez = elbowZ - hand[2]; val el = sqrt(ex * ex + ey * ey + ez * ez).coerceAtLeast(1e-5f)
        o[0] = hand[0] + ex / el * 0.06f; o[1] = hand[1] + ey / el * 0.06f; o[2] = hand[2] + ez / el * 0.06f
        for (c in 0..2) { o[3 + c] = hand[c]; o[6 + c] = hand[c] }
        val f1 = iTip[k * 2]; val f2 = iTip[k * 2 + 1]
        for (c in 0..2) tmpA[c] = showT[f1 * 3 + c] * scale
        rotate(q, 0, tmpA, 0, tmpB, 0); for (c in 0..2) { o[9 + c] = hand[c] + tmpB[c]; o[12 + c] = o[9 + c] }
        mul(q, 0, bend1, f1 * 4, rq, 0)
        for (c in 0..2) tmpA[c] = showT[f2 * 3 + c] * scale
        rotate(rq, 0, tmpA, 0, tmpB, 0); mul(rq, 0, bend2, f2 * 4, rq2, 0); rotate(rq2, 0, tmpA, 0, tmpC, 0)
        //o segundo osso tem quase o tamanho do primeiro
        for (c in 0..2) o[15 + c] = o[12 + c] + tmpB[c] + tmpC[c] * 0.8f
    }

    /** a menor folga entre as duas mãos (negativa = uma dentro da outra); [away] = da esquerda para a direita, tamanho 1; devolve também a distância em gapDist */
    private var gapDist = 0f
    private fun clearance(l: FloatArray, r: FloatArray, away: FloatArray): Float {
        var best = 9f
        for (i in 0 until PADS) for (j in 0 until PADS) {
            if (i == 0 && j == 0) continue
            val d = segments(l, i * 6, r, j * 6); val c = d - PAD_R[i] - PAD_R[j]
            if (c < best) { best = c; gapDist = d; for (n in 0..2) away[n] = if (d > 1e-5f) (onB[n] - onA[n]) / d else 0f }
        }
        return best
    }

    /** distância entre o segmento em [i] de a e o em [j] de b; onA e onB = os pontos mais perto */
    private fun segments(a: FloatArray, i: Int, b: FloatArray, j: Int): Float {
        var aa = 0f; var ee = 0f; var f = 0f; var cc = 0f; var bb = 0f
        for (c in 0..2) {
            val d1 = a[i + 3 + c] - a[i + c]; val d2 = b[j + 3 + c] - b[j + c]; val r = a[i + c] - b[j + c]
            aa += d1 * d1; ee += d2 * d2; f += d2 * r; cc += d1 * r; bb += d1 * d2
        }
        val den = aa * ee - bb * bb
        var u = if (den > 1e-12f) ((bb * f - cc * ee) / den).coerceIn(0f, 1f) else 0f
        var v = (bb * u + f) / max(ee, 1e-9f)
        if (v < 0f) { v = 0f; u = (-cc / max(aa, 1e-9f)).coerceIn(0f, 1f) } else if (v > 1f) { v = 1f; u = ((bb - cc) / max(aa, 1e-9f)).coerceIn(0f, 1f) }
        for (c in 0..2) { onA[c] = a[i + c] + (a[i + 3 + c] - a[i + c]) * u; onB[c] = b[j + c] + (b[j + 3 + c] - b[j + c]) * v }
        return dist(onA, 0, onB, 0)
    }

    /**
     * Na animação as mãos no máximo se encostam. O que as molas, o balanço ou a passagem de uma animação para outra puserem a mais
     * é desfeito aqui: as duas se afastam pelo lado em que a animação as desenhou, macio, dobrando os braços.
     */
    private fun handsApart(dt: Float): Boolean {
        val (sL, eL, hL) = armBones[0]; val (sR, eR, hR) = armBones[1]
        if (sL < 0 || sR < 0 || eL < 0 || eR < 0 || hL < 0 || hR < 0 || iTip.any { it < 0 } || handPath[0].isEmpty() || handPath[0][0] != handPath[1][0]) return false
        var want = 0f; var touch = 0f; var loose = false
        if (dist(wp, hL * 3, wp, hR * 3) < 0.34f) {
            for (k in 0..1) {
                val (_, e, h) = armBones[k]
                for (c in 0..2) handP[c] = wp[h * 3 + c]; for (c in 0..3) handQ[c] = wq[h * 4 + c]
                pads(k, handP, handQ, wp[e * 3], wp[e * 3 + 1], wp[e * 3 + 2], shownHand[k], outQ, outQ)
                //as mesmas mãos como a animação deste instante desenhou, no lugar em que o quadril está
                val root = handPath[k][0]
                for (c in 0..3) handQ[c] = wq[root * 4 + c]; for (c in 0..2) handP[c] = wp[root * 3 + c]
                for ((n, i) in handPath[k].withIndex()) {
                    if (n == 0) continue
                    if (i == h) for (c in 0..2) elbow[c] = handP[c]
                    for (c in 0..2) tmpA[c] = inT[i * 3 + c] * scale
                    rotate(handQ, 0, tmpA, 0, tmpB, 0); for (c in 0..2) handP[c] += tmpB[c]
                    mul(handQ, 0, inQ, i * 4, rq2, 0); rq2.copyInto(handQ)
                }
                pads(k, handP, handQ, elbow[0], elbow[1], elbow[2], drawnHand[k], inQ, inQ)
                handP.copyInto(heldP[k]); handQ.copyInto(heldQ[k])
            }
            val drawn = clearance(drawnHand[0], drawnHand[1], awayDrawn); val near = gapDist
            val shown = clearance(shownHand[0], shownHand[1], awayShown); val d = gapDist
            val same = awayShown[0] * awayDrawn[0] + awayShown[1] * awayDrawn[1] + awayShown[2] * awayDrawn[2]
            //já trocaram de lado: o caminho de volta passa pela mão inteira
            val crossed = same < -0.2f && near < 0.12f && drawn < 0.06f
            val need = if (crossed) d + d - shown + min(drawn, 0f) else min(drawn, 0f) - shown
            if (need > 0f) { want = min(need, 0.08f); if (crossed || d < 0.004f) awayDrawn.copyInto(awayShown) }
            //como a direita está em relação à esquerda na animação, e quanto isso está longe do que aparece na tela
            for (c in 0..2) tmpA[c] = heldP[1][c] - heldP[0][c]
            unrotate(heldQ[0], 0, tmpA, 0, tmpC, 0)
            //outra animação (ou as mãos se abrindo depressa): solta como estava, sem puxar para o jeito novo
            loose = hold >= 0.02f && dist(tmpC, 0, besideP, 0) > 0.025f
            if (!loose) { tmpC.copyInto(besideP); conj(heldQ[0], 0, rq); mul(rq, 0, heldQ[1], 0, besideQ, 0) }
            rotate(wq, hL * 4, besideP, 0, tmpB, 0); var off = 0f
            for (c in 0..2) off += sq(wp[hR * 3 + c] - wp[hL * 3 + c] - tmpB[c])
            if (!loose) touch = ease((0.004f - drawn) / 0.012f) * ease((0.16f - sqrt(off)) / 0.09f)
        }
        val was = len(push)
        hold += (touch - hold) * (1f - exp(-dt * (if (touch > hold) 28f else if (loose) 40f else 16f))); if (touch <= 0f && hold < 0.004f) hold = 0f
        if (want <= 0f && was < 2e-4f && hold <= 0f) { push.fill(0f); return false }
        val k = 1f - exp(-dt * (if (want > was) 42f else 14f))
        for (c in 0..2) push[c] += ((if (want > 0f) awayShown[c] * want else 0f) - push[c]) * k
        for (side in 0..1) {
            val h = armBones[side][2]; val sign = if (side == 0) -0.5f else 0.5f
            for (c in 0..2) heldP[side][c] = wp[h * 3 + c] + push[c] * sign; for (c in 0..3) heldQ[side][c] = wq[h * 4 + c]
        }
        if (hold > 0f) {
            //cada mão cede metade: a rotação do meio, e as duas em volta do ponto em que já estão
            conj(besideQ, 0, rq); mul(heldQ[1], 0, rq, 0, rq2, 0); nlerp(heldQ[0], 0, rq2, 0, 0.5f, foreQ)
            rotate(foreQ, 0, besideP, 0, tmpB, 0); mul(foreQ, 0, besideQ, 0, armQ, 0)
            for (c in 0..2) {
                val mid = (heldP[0][c] + heldP[1][c]) / 2f
                heldP[0][c] += (mid - tmpB[c] / 2f - heldP[0][c]) * hold; heldP[1][c] += (mid + tmpB[c] / 2f - heldP[1][c]) * hold
            }
            nlerp(heldQ[0], 0, foreQ, 0, hold, rq); rq.copyInto(heldQ[0]); nlerp(heldQ[1], 0, armQ, 0, hold, rq); rq.copyInto(heldQ[1])
            for (f in iTip) { nlerp(outQ, f * 4, inQ, f * 4, hold, rq); rq.copyInto(outQ, f * 4) }
        }
        for (side in 0..1) { heldP[side].copyInto(handP); heldQ[side].copyInto(handQ); reach(side) }
        return true
    }

    /** posições e rotações no mundo de todos os ossos */
    private fun forward(base: FloatArray) {
        scale = colLen(base, 0)
        quatFrom(base, rq2, 0)
        for (i in 0 until count) {
            val p = parent[i]
            for (c in 0..2) tmpA[c] = showT[i * 3 + c] * scale
            if (p < 0) {
                rotate(rq2, 0, tmpA, 0, tmpB, 0); for (c in 0..2) wp[i * 3 + c] = base[12 + c] + tmpB[c]
                mul(rq2, 0, outQ, i * 4, wq, i * 4)
            } else {
                rotate(wq, p * 4, tmpA, 0, tmpB, 0); for (c in 0..2) wp[i * 3 + c] = wp[p * 3 + c] + tmpB[c]
                mul(wq, p * 4, outQ, i * 4, wq, i * 4)
            }
        }
    }

    // ---------------- simulação das cadeias ----------------
    private fun updateCapsules() {
        for (cp in capsules) for (c in 0..2) { cp.pa[c] = wp[cp.a * 3 + c]; cp.pb[c] = wp[cp.b * 3 + c] }
        for (cp in capsules) if (cp.up != 0f) {
            tmpB[0] = 0f; tmpB[1] = cp.up; tmpB[2] = -0.01f
            //o "pra cima" da cabeça na pose de repouso, girado com ela
            if (simReady) { unrotate(wq0, cp.a * 4, tmpB, 0, tmpC, 0); rotate(wq, cp.a * 4, tmpC, 0, tmpB, 0) }
            for (c in 0..2) { cp.pa[c] += tmpB[c]; cp.pb[c] = cp.pa[c] }
        }
    }

    private fun capDist(cp: Capsule, p: FloatArray, o: Int): Float {
        closest(cp, p, o); return sqrt(sq(p[o] - tmpB[0]) + sq(p[o + 1] - tmpB[1]) + sq(p[o + 2] - tmpB[2]))
    }
    private fun closest(cp: Capsule, p: FloatArray, o: Int) {
        val dx = cp.pb[0] - cp.pa[0]; val dy = cp.pb[1] - cp.pa[1]; val dz = cp.pb[2] - cp.pa[2]
        val l2 = dx * dx + dy * dy + dz * dz
        val u = if (l2 < 1e-8f) 0f else (((p[o] - cp.pa[0]) * dx + (p[o + 1] - cp.pa[1]) * dy + (p[o + 2] - cp.pa[2]) * dz) / l2).coerceIn(0f, 1f)
        tmpB[0] = cp.pa[0] + dx * u; tmpB[1] = cp.pa[1] + dy * u; tmpB[2] = cp.pa[2] + dz * u
    }

    private val pq = FloatArray(4); private val pp = FloatArray(3)
    private val goal = FloatArray(3); private val cdir = FloatArray(3); private val piv = FloatArray(3); private val cur = FloatArray(3)
    private val legA = FloatArray(3); private val legB = FloatArray(3); private val old = FloatArray(3); private val yawQ = FloatArray(4)

    private fun simulate(dt: Float, sc: Scene) {
        if (chains.isEmpty()) return
        val first = !simReady
        if (first) { simReady = true }
        updateCapsules()
        if (!first && sc.yawStep != 0f) for (ch in chains) if (ch.kind.spin > 0f) turn(ch, sc.yawStep * DEG * ch.kind.spin, sc.yawX, sc.yawZ)
        updateHands()
        val steps = if (first) 1 else max(1, ceil(dt * 140f).toInt())
        val h = dt / steps
        for (st in 1..steps) {
            val f = st.toFloat() / steps
            for (ch in chains) stepChain(ch, h, f, first, sc, time - dt + h * st)
            if (!first) for (ch in chains) { val nx = ch.ringNext ?: continue; ring(ch, nx) }
        }
        //guarda o pai deste quadro para interpolar no próximo
        for (ch in chains) {
            val p = parent[ch.nodes[0]]
            for (c in 0..2) ch.parentPrevP[c] = wp[p * 3 + c]
            for (c in 0..3) ch.parentPrevQ[c] = wq[p * 4 + c]
        }
        for (ch in chains) writeChain(ch)
    }

    /** leva a cadeia junto com o giro do corpo (só o que sobra vira inércia) */
    private fun turn(ch: Chain, a: Float, x0: Float, z0: Float) {
        val c = cos(a); val s = sin(a)
        fun pt(p: FloatArray, o: Int) { val x = p[o] - x0; val z = p[o + 2] - z0; p[o] = c * x + s * z + x0; p[o + 2] = -s * x + c * z + z0 }
        fun vec(p: FloatArray, o: Int) { val x = p[o]; val z = p[o + 2]; p[o] = c * x + s * z; p[o + 2] = -s * x + c * z }
        for (k in 0 until ch.n) { pt(ch.x, k * 3); pt(ch.goalPrev, k * 3); vec(ch.v, k * 3) }
        pt(ch.parentPrevP, 0)
        rq[0] = 0f; rq[1] = sin(a * .5f); rq[2] = 0f; rq[3] = cos(a * .5f)
        mul(rq, 0, ch.parentPrevQ, 0, rq2, 0); rq2.copyInto(ch.parentPrevQ)
    }

    // mãos: pulso, nós dos dedos, meio e pontas (as fitas laterais encostam nelas em vez de atravessar)
    private val handBones = Array(2) { k -> intArrayOf(index(SIDES[k] + "Hand"), index(SIDES[k] + "Fingers1"), index(SIDES[k] + "Fingers2"), index(SIDES[k] + "Index1"), index(SIDES[k] + "Index2")) }
    private val hands = Array(2) { FloatArray(7 * 3) }
    private val lateral = FloatArray(3); private val depth = FloatArray(3)
    private fun updateHands() {
        if (iHips < 0) return
        bodyYaw(iHips, wq, iHips * 4)
        tmpA[0] = 1f; tmpA[1] = 0f; tmpA[2] = 0f; rotate(yawQ, 0, tmpA, 0, lateral, 0)
        tmpA[0] = 0f; tmpA[2] = 1f; rotate(yawQ, 0, tmpA, 0, depth, 0)
        for (k in 0..1) {
            val b = handBones[k]; val h = hands[k]; if (b.any { it < 0 }) continue
            for (j in 0..4) for (c in 0..2) h[j * 3 + c] = wp[b[j] * 3 + c]
            //pontas: seguem a última falange
            for (c in 0..2) { h[15 + c] = h[6 + c] + (h[6 + c] - h[3 + c]) * 1.5f; h[18 + c] = h[12 + c] + (h[12 + c] - h[9 + c]) * 1.5f }
        }
    }

    /** quanto o ponto [p] da fita passou do lado de dentro da mão (0 = não encosta) */
    private fun handOver(ch: Chain, px: Float, py: Float, pz: Float): Float {
        val k = if (ch.right) 1 else 0; val h = hands[k]; val sg = if (ch.right) -1f else 1f
        if (handBones[k].any { it < 0 }) return 0f
        val hx = wp[iHips * 3]; val hz = wp[iHips * 3 + 2]
        fun lat(x: Float, z: Float) = sg * ((x - hx) * lateral[0] + (z - hz) * lateral[2])
        fun dep(x: Float, z: Float) = (x - hx) * depth[0] + (z - hz) * depth[2]
        val span = piv[1] - py; if (span < 0.004f) return 0f
        val lp = lat(piv[0], piv[2]); val lx = lat(px, pz); val dz = dep(px, pz)
        var need = 0f
        for (j in 0..6) {
            val u = (piv[1] - h[j * 3 + 1]) / span
            //perto das bordas a mão entra e sai aos poucos
            val wy = ((u + 0.45f) / 0.35f).coerceIn(0f, 1f) * ((1.7f - u) / 0.4f).coerceIn(0f, 1f); if (wy <= 0f) continue
            val lh = lat(h[j * 3], h[j * 3 + 2]); if (lh < 0.07f) continue
            val wz = 1f - ((abs(dep(h[j * 3], h[j * 3 + 2]) - dz) - ch.handDepth) / 0.05f).coerceIn(0f, 1f); if (wz <= 0f) continue
            val over = lp + (lx - lp) * u.coerceIn(0f, 1.2f) - (lh - HAND_GAP)
            //mão bem pra dentro (na cintura, por exemplo): a fita passa por fora dela, não é puxada pro corpo
            val deep = 1f - ((over - 0.055f) / 0.045f).coerceIn(0f, 1f)
            if (over > 0f) need = max(need, over / u.coerceIn(0.45f, 1f) * wy * wz * deep)
        }
        return min(need, 0.12f)
    }

    /** a fita (superfície que se estende para a frente e para trás) fica do lado de dentro da mão: o repouso dela cede macio */
    private fun handPress(ch: Chain, s: Int, L: Float, h: Float) {
        val need = handOver(ch, piv[0] + goal[0] * L, piv[1] + goal[1] * L, piv[2] + goal[2] * L)
        ch.press[s] += (need - ch.press[s]) * (1f - exp(-h * (if (need > ch.press[s]) 26f else 9f)))
        if (ch.press[s] < 1e-4f) return
        val m = ch.press[s] / L * (if (ch.right) -1f else 1f)
        goal[0] -= lateral[0] * m; goal[2] -= lateral[2] * m
        val l = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= l
    }

    /** o que sobrar (a fita ainda vindo com embalo) sai pela posição, sem virar impulso */
    private fun handPush(ch: Chain, o: Int, h: Float) {
        val need = handOver(ch, ch.x[o], ch.x[o + 1], ch.x[o + 2]); if (need <= 0f) return
        val sg = if (ch.right) -1f else 1f; val m = min(need * 0.16f, h * 0.55f) * sg
        ch.x[o] -= lateral[0] * m; ch.x[o + 2] -= lateral[2] * m
        val out = (ch.v[o] * lateral[0] + ch.v[o + 2] * lateral[2]) * sg
        if (out > 0f) { ch.v[o] -= lateral[0] * out * sg * 0.3f; ch.v[o + 2] -= lateral[2] * out * sg * 0.3f }
    }

    /** direção de repouso do segmento [s] com o pai na rotação pq: presa ao pai, puxada pela gravidade ou levada pelas coxas */
    private fun goalDir(ch: Chain, s: Int, rootQ: FloatArray, rootO: Int) {
        rotate(pq, 0, ch.dirP, s * 3, cdir, 0)
        val k = ch.kind
        if (ch.skirt && iLegL >= 0) {
            rotate(wq, iLegL * 4, ch.dirL, s * 3, legA, 0); rotate(wq, iLegR * 4, ch.dirR, s * 3, legB, 0)
            val w = ch.side
            for (c in 0..2) goal[c] = cdir[c] * 0.22f + (legA[c] * w + legB[c] * (1 - w)) * 0.78f
        } else {
            //como ficaria com o corpo reto (só girado de lado): é para onde o peso puxa
            rotate(yawQ, 0, ch.dirW, s * 3, legA, 0)
            for (c in 0..2) goal[c] = cdir[c] * (1 - k.hang) + legA[c] * k.hang
        }
        val l = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= l
        if (k.loft > 0f && abs(air) > 0.05f) {
            //o ar passando por ela no pulo: caindo levanta (e abre) o tecido e o cabelo, subindo gruda um pouco
            val axis = (if (k.head) iHead else iHips) * 3
            val ox = piv[0] - wp[axis]; val oz = piv[2] - wp[axis + 2]; val ol = sqrt(ox * ox + oz * oz).coerceAtLeast(1e-4f)
            val up = if (air < 0f) -air else -0.45f * air; val out = k.flare * abs(air)
            goal[0] += ox / ol * out; goal[1] += k.loft * up; goal[2] += oz / ol * out
            val n = max(1e-5f, len(goal)); for (c in 0..2) goal[c] /= n
        }
    }
    /** velocidade para cima do quadril (m/s), suavizada */
    private var air = 0f
    private var hipsY = 0f
    private fun airflow(dt: Float) {
        val y = if (iHips >= 0) wp[iHips * 3 + 1] else 0f
        val v = if (frames == 0) 0f else ((y - hipsY) / dt).coerceIn(-2.2f, 2.2f)
        hipsY = y; air += (v - air) * (1f - exp(-dt * 34f)); if (frames == 0) air = 0f
    }

    private fun bodyYaw(node: Int, qa: FloatArray, qo: Int) {
        //giro em volta do Y do mundo desde o repouso
        conj(wq0, node * 4, rq); mul(qa, qo, rq, 0, rq2, 0)
        val n = sqrt(rq2[1] * rq2[1] + rq2[3] * rq2[3])
        if (n < 1e-4f) { yawQ[0] = 0f; yawQ[1] = 0f; yawQ[2] = 0f; yawQ[3] = 1f } else { yawQ[0] = 0f; yawQ[1] = rq2[1] / n; yawQ[2] = 0f; yawQ[3] = rq2[3] / n }
    }

    private fun stepChain(ch: Chain, h: Float, f: Float, first: Boolean, sc: Scene, t: Float) {
        val root = parent[ch.nodes[0]]; val k = ch.kind
        if (first) { for (c in 0..2) pp[c] = wp[root * 3 + c]; for (c in 0..3) pq[c] = wq[root * 4 + c] }
        else {
            for (c in 0..2) pp[c] = ch.parentPrevP[c] + (wp[root * 3 + c] - ch.parentPrevP[c]) * f
            nlerp(ch.parentPrevQ, 0, wq, root * 4, f, pq)
        }
        bodyYaw(root, pq, 0)
        for (s in 0 until ch.n) {
            val node = ch.nodes[s]; val o = s * 3; val L = ch.len[s]
            for (c in 0..2) tmpA[c] = restT[node * 3 + c] * scale
            rotate(pq, 0, tmpA, 0, tmpB, 0); for (c in 0..2) piv[c] = pp[c] + tmpB[c]
            goalDir(ch, s, pq, 0)
            if (ch.hand && !sc.onSofa) handPress(ch, s, L, h)
            if (first) { for (c in 0..2) { ch.x[o + c] = piv[c] + goal[c] * L; ch.v[o + c] = 0f; ch.goalPrev[o + c] = ch.x[o + c] } }
            else {
                val u = if (ch.n == 1) 0f else s.toFloat() / (ch.n - 1)
                val w = (k.hz + (k.hzTip - k.hz) * u) * TAU; val d = 2 * k.damping * w
                //vento: onda que desce pela mecha, com rajadas lentas
                val ph = ch.phase - s * 0.75f
                val gust = 0.65f + 0.35f * sin(t * 0.37f + 1.3f) + 0.25f * sin(t * 0.83f + ch.phase * 0.3f)
                val amp = k.wind * sc.wind * w * w * L * gust * (0.7f + 0.5f * u)
                val wx = amp * (sin(t * 1.55f + ph) + 0.40f * sin(t * 3.1f + ph * 1.7f)); val wz = amp * 0.7f * (sin(t * 1.2f + ph * 1.3f) + 0.35f * sin(t * 2.6f + ph))
                for (c in 0..2) {
                    old[c] = ch.x[o + c]
                    val gp = piv[c] + goal[c] * L; val gv = (gp - ch.goalPrev[o + c]) / h; ch.goalPrev[o + c] = gp
                    val a = w * w * (gp - old[c]) - d * (ch.v[o + c] - (if (c == 1) k.rise else k.carry) * gv) + (if (c == 0) wx else if (c == 2) wz else 0f)
                    ch.v[o + c] += a * h
                    ch.x[o + c] = old[c] + ch.v[o + c] * h
                }
                limitLen(ch.x, o, L)
                //a velocidade sai daqui: as correções abaixo só empurram a posição, não viram impulso
                for (c in 0..2) ch.v[o + c] = ((ch.x[o + c] - old[c]) / h).coerceIn(-2.6f, 2.6f)
                if (k.head || k.legs) for (ci in capsules.indices) {
                    val cp = capsules[ci]; if (!((cp.head && k.head) || (cp.legs && k.legs))) continue
                    val r = ch.reach[s][ci]; closest(cp, ch.x, o)
                    var dx = ch.x[o] - tmpB[0]; var dy = ch.x[o + 1] - tmpB[1]; var dz = ch.x[o + 2] - tmpB[2]
                    val dd = sqrt(dx * dx + dy * dy + dz * dz)
                    if (dd >= r) continue
                    //sai sempre pelo lado do repouso (se fosse só pela posição, a ponta podia trocar de lado de uma vez)
                    val ex = piv[0] + goal[0] * L - tmpB[0]; val ey = piv[1] + goal[1] * L - tmpB[1]; val ez = piv[2] + goal[2] * L - tmpB[2]
                    val el = sqrt(ex * ex + ey * ey + ez * ez).coerceAtLeast(1e-5f)
                    dx = dx / r + ex / el; dy = dy / r + ey / el; dz = dz / r + ez / el
                    val nl = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f); val push = (r - dd) * SOFT / nl
                    ch.x[o] += dx * push; ch.x[o + 1] += dy * push; ch.x[o + 2] += dz * push
                    dx /= nl; dy /= nl; dz /= nl
                    val into = ch.v[o] * dx + ch.v[o + 1] * dy + ch.v[o + 2] * dz
                    if (into < 0f) { ch.v[o] -= dx * into; ch.v[o + 1] -= dy * into; ch.v[o + 2] -= dz * into }
                }
                if (ch.hand && !sc.onSofa) handPush(ch, o, h)
                if (k.sofa && sc.onSofa && sofa(ch.x, o)) for (c in 0..2) ch.v[o + c] *= 0.8f
                limitLen(ch.x, o, L)
                //limite do balanço em volta do repouso
                for (c in 0..2) cur[c] = (ch.x[o + c] - piv[c]) / L
                val dot = (cur[0] * goal[0] + cur[1] * goal[1] + cur[2] * goal[2]).coerceIn(-1f, 1f); val an = acos(dot)
                if (an > k.maxAngle && !(k.sofa && sc.onSofa)) {
                    val sn = sin(an).coerceAtLeast(1e-4f); val b = 1f + (k.maxAngle / an - 1f) * SOFT
                    val ka = sin((1 - b) * an) / sn; val kb = sin(b * an) / sn
                    for (c in 0..2) cur[c] = goal[c] * ka + cur[c] * kb
                    val l = max(1e-5f, len(cur)); for (c in 0..2) ch.x[o + c] = piv[c] + cur[c] / l * L
                    for (c in 0..2) ch.v[o + c] *= 0.93f
                }
            }
            advance(ch, s)
        }
    }

    private fun limitLen(x: FloatArray, o: Int, L: Float) {
        for (c in 0..2) cur[c] = x[o + c] - piv[c]
        val l = max(1e-5f, len(cur)); for (c in 0..2) x[o + c] = piv[c] + cur[c] / l * L
    }

    /** o segmento vira o pai do próximo: posição e rotação dele */
    private fun advance(ch: Chain, s: Int) {
        val node = ch.nodes[s]
        rotate(pq, 0, ch.dirP, s * 3, cdir, 0)
        for (c in 0..2) cur[c] = ch.x[s * 3 + c] - piv[c]
        val l = max(1e-5f, len(cur)); for (c in 0..2) cur[c] /= l
        between(cdir, cur, rq)
        mul(pq, 0, restQ, node * 4, rq2, 0); mul(rq, 0, rq2, 0, pq, 0); norm(pq, 0)
        for (c in 0..2) pp[c] = piv[c]
    }

    /** gomos vizinhos da saia: nem amassam nem abrem demais */
    private fun ring(a: Chain, b: Chain) {
        for (s in 0 until min(a.n, b.n)) {
            val o = s * 3; val r = a.ringLen[s]; val d = dist(a.x, o, b.x, o); if (d < 1e-5f) continue
            val want = d.coerceIn(r * 0.72f, r * 1.22f); if (want == d) continue
            val g = (d - want) / d * 0.35f
            for (c in 0..2) { val e = (b.x[o + c] - a.x[o + c]) * g; a.x[o + c] += e; b.x[o + c] -= e }
        }
    }

    /** assento e encosto da poltrona: o tecido deita em cima em vez de atravessar */
    private fun sofa(p: FloatArray, o: Int): Boolean {
        if (abs(p[o]) > 0.26f || p[o + 2] > 0.22f) return false
        var hit = false
        if (p[o + 1] < 0.47f && p[o + 2] > -0.09f) { p[o + 1] += (0.47f - p[o + 1]) * 0.5f; hit = true }
        if (p[o + 2] < -0.09f && p[o + 1] < 0.86f) { p[o + 2] += (-0.09f - p[o + 2]) * 0.5f; hit = true }
        return hit
    }

    private fun writeChain(ch: Chain) {
        val root = parent[ch.nodes[0]]
        for (c in 0..2) pp[c] = wp[root * 3 + c]; for (c in 0..3) pq[c] = wq[root * 4 + c]
        for (s in 0 until ch.n) {
            val node = ch.nodes[s]
            for (c in 0..2) tmpA[c] = restT[node * 3 + c] * scale
            rotate(pq, 0, tmpA, 0, tmpB, 0); for (c in 0..2) piv[c] = pp[c] + tmpB[c]
            conj(pq, 0, yawQ)
            advance(ch, s)
            mul(yawQ, 0, pq, 0, outQ, node * 4); norm(outQ, node * 4)
            for (c in 0..2) wp[node * 3 + c] = pp[c]; for (c in 0..3) wq[node * 4 + c] = pq[c]
        }
    }

    init {
        for (i in 0 until count) {
            val m = rest[i]
            for (c in 0..2) { restT[i * 3 + c] = m[12 + c]; restS[i * 3 + c] = colLen(m, c) }
            quatFrom(m, restQ, i * 4)
        }
        restQ.copyInto(inQ); restT.copyInto(inT); restQ.copyInto(outQ); restQ.copyInto(showQ); restT.copyInto(showT)
        forward(baseRest)
        buildSprings()
        buildChains()
    }

    companion object {
        private const val TAU = 6.2831855f
        /** colisões e limites empurram aos poucos (sem tranco): fração por passo */
        private const val SOFT = 0.28f
        /** folga entre o centro da mão e a fita (meia mão + meia fita) */
        private const val HAND_GAP = 0.043f
        private const val DEG = 0.017453292f
        /** distância entre os ossos quando a canela de cima encosta na coxa e na canela de baixo (medida na malha dela) */
        private const val TOUCH_THIGH = 0.1068f
        private const val TOUCH_CALF = 0.1115f
        /** quanto o contato entre as pernas cede antes de ficar firme */
        private const val SQUEEZE = 0.0016f
        private val SIDES = arrayOf("Left", "Right")
        /** pedaços de cada mão (punho, palma, dedos) e a meia grossura de cada um */
        private const val PADS = 3
        private val PAD_R = floatArrayOf(0.027f, 0.015f, 0.011f)

        private fun sq(x: Float) = x * x
        private fun len(v: FloatArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        /** direção de a × b em [o] (já com tamanho 1); devolve o tamanho que tinha */
        private fun cross(a: FloatArray, b: FloatArray, o: FloatArray): Float {
            val x = a[1] * b[2] - a[2] * b[1]; val y = a[2] * b[0] - a[0] * b[2]; val z = a[0] * b[1] - a[1] * b[0]
            val l = sqrt(x * x + y * y + z * z); val k = if (l < 1e-9f) 0f else 1f / l
            o[0] = x * k; o[1] = y * k; o[2] = z * k; return l
        }
        private fun dist(a: FloatArray, i: Int, b: FloatArray, j: Int) = sqrt(sq(a[i] - b[j]) + sq(a[i + 1] - b[j + 1]) + sq(a[i + 2] - b[j + 2]))
        private fun colLen(m: FloatArray, c: Int) = sqrt(m[c * 4] * m[c * 4] + m[c * 4 + 1] * m[c * 4 + 1] + m[c * 4 + 2] * m[c * 4 + 2]).coerceAtLeast(1e-9f)

        fun mul(a: FloatArray, i: Int, b: FloatArray, j: Int, o: FloatArray, k: Int) {
            val ax = a[i]; val ay = a[i + 1]; val az = a[i + 2]; val aw = a[i + 3]
            val bx = b[j]; val by = b[j + 1]; val bz = b[j + 2]; val bw = b[j + 3]
            o[k] = aw * bx + ax * bw + ay * bz - az * by
            o[k + 1] = aw * by - ax * bz + ay * bw + az * bx
            o[k + 2] = aw * bz + ax * by - ay * bx + az * bw
            o[k + 3] = aw * bw - ax * bx - ay * by - az * bz
        }
        private fun conj(a: FloatArray, i: Int, o: FloatArray) { o[0] = -a[i]; o[1] = -a[i + 1]; o[2] = -a[i + 2]; o[3] = a[i + 3] }
        private fun norm(q: FloatArray, i: Int) {
            val n = sqrt(q[i] * q[i] + q[i + 1] * q[i + 1] + q[i + 2] * q[i + 2] + q[i + 3] * q[i + 3]).coerceAtLeast(1e-9f)
            for (c in 0..3) q[i + c] /= n
        }
        private fun rotate(q: FloatArray, i: Int, v: FloatArray, j: Int, o: FloatArray, k: Int) = rot(q[i], q[i + 1], q[i + 2], q[i + 3], v, j, o, k)
        private fun unrotate(q: FloatArray, i: Int, v: FloatArray, j: Int, o: FloatArray, k: Int) = rot(-q[i], -q[i + 1], -q[i + 2], q[i + 3], v, j, o, k)
        private fun rot(x: Float, y: Float, z: Float, w: Float, v: FloatArray, j: Int, o: FloatArray, k: Int) {
            val vx = v[j]; val vy = v[j + 1]; val vz = v[j + 2]
            val tx = 2 * (y * vz - z * vy); val ty = 2 * (z * vx - x * vz); val tz = 2 * (x * vy - y * vx)
            o[k] = vx + w * tx + y * tz - z * ty; o[k + 1] = vy + w * ty + z * tx - x * tz; o[k + 2] = vz + w * tz + x * ty - y * tx
        }
        /** vetor de rotação de a·b⁻¹ (o caminho mais curto) */
        private fun diff(a: FloatArray, i: Int, b: FloatArray, j: Int, o: FloatArray) {
            val bx = -b[j]; val by = -b[j + 1]; val bz = -b[j + 2]; val bw = b[j + 3]
            val ax = a[i]; val ay = a[i + 1]; val az = a[i + 2]; val aw = a[i + 3]
            var x = aw * bx + ax * bw + ay * bz - az * by; var y = aw * by - ax * bz + ay * bw + az * bx
            var z = aw * bz + ax * by - ay * bx + az * bw; var w = aw * bw - ax * bx - ay * by - az * bz
            if (w < 0f) { x = -x; y = -y; z = -z; w = -w }
            val s = sqrt(x * x + y * y + z * z)
            val k = if (s < 1e-6f) 2f else 2f * atan2(s, w) / s
            o[0] = x * k; o[1] = y * k; o[2] = z * k
        }
        private fun fromRotVec(v: FloatArray, o: FloatArray) {
            val a = len(v)
            if (a < 1e-7f) { o[0] = v[0] * .5f; o[1] = v[1] * .5f; o[2] = v[2] * .5f; o[3] = 1f; return }
            val s = sin(a * .5f) / a; o[0] = v[0] * s; o[1] = v[1] * s; o[2] = v[2] * s; o[3] = cos(a * .5f)
        }
        private fun nlerp(a: FloatArray, i: Int, b: FloatArray, j: Int, t: Float, o: FloatArray) {
            val d = a[i] * b[j] + a[i + 1] * b[j + 1] + a[i + 2] * b[j + 2] + a[i + 3] * b[j + 3]; val s = if (d < 0f) -1f else 1f
            for (c in 0..3) o[c] = a[i + c] * (1 - t) + b[j + c] * s * t
            norm(o, 0)
        }
        /** 0 a 1, saindo e chegando macio */
        private fun ease(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
        /** menor rotação que leva a direção a até b */
        private fun between(a: FloatArray, b: FloatArray, o: FloatArray) {
            val d = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
            if (d < -0.9999f) { o[0] = 1f; o[1] = 0f; o[2] = 0f; o[3] = 0f; return }
            o[0] = a[1] * b[2] - a[2] * b[1]; o[1] = a[2] * b[0] - a[0] * b[2]; o[2] = a[0] * b[1] - a[1] * b[0]; o[3] = 1f + d
            norm(o, 0)
        }
        /** quaternion da rotação de uma matriz coluna-maior (sem a escala) */
        private fun quatFrom(m: FloatArray, o: FloatArray, k: Int) {
            val a = colLen(m, 0); val b = colLen(m, 1); val c = colLen(m, 2)
            val m00 = m[0] / a; val m10 = m[1] / a; val m20 = m[2] / a
            val m01 = m[4] / b; val m11 = m[5] / b; val m21 = m[6] / b
            val m02 = m[8] / c; val m12 = m[9] / c; val m22 = m[10] / c
            val tr = m00 + m11 + m22
            if (tr > 0f) { val r = sqrt(tr + 1f) * 2f; o[k] = (m21 - m12) / r; o[k + 1] = (m02 - m20) / r; o[k + 2] = (m10 - m01) / r; o[k + 3] = .25f * r }
            else if (m00 > m11 && m00 > m22) { val r = sqrt(1f + m00 - m11 - m22) * 2f; o[k] = .25f * r; o[k + 1] = (m01 + m10) / r; o[k + 2] = (m02 + m20) / r; o[k + 3] = (m21 - m12) / r }
            else if (m11 > m22) { val r = sqrt(1f + m11 - m00 - m22) * 2f; o[k] = (m01 + m10) / r; o[k + 1] = .25f * r; o[k + 2] = (m12 + m21) / r; o[k + 3] = (m02 - m20) / r }
            else { val r = sqrt(1f + m22 - m00 - m11) * 2f; o[k] = (m02 + m20) / r; o[k + 1] = (m12 + m21) / r; o[k + 2] = .25f * r; o[k + 3] = (m10 - m01) / r }
            norm(o, k)
        }
    }
}
