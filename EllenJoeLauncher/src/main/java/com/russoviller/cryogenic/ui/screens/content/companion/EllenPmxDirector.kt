package com.russoviller.cryogenic.ui.screens.content.companion

import com.google.android.filament.Engine
import com.google.android.filament.gltfio.FilamentAsset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Full-body procedural animation, secondary physics & real vertex morph facial director
 * for the new Ellen Joe PMX rig (140 joints, 18 facial blendshapes) inside Filament.
 *
 * GLB convention (right-handed Y-up, pure-translation rest joints):
 * - +X = character's LEFT, +Y = UP, +Z = FRONT (facing camera)
 * - Rotation order: q = qY(ry) * qX(rx) * qZ(rz)
 */
internal class EllenPmxDirector {
    enum class Act {
        IDLE,
        ARMS_CROSS,
        HIPS,
        SHY,
        THINK,
        HAPPY,
        SURPRISED,
        WAVE,
        POKE,
        STRETCH,
        HIDE,
        LOOK_BACK,
        TALK,
    }

    private enum class Kind {
        NORMAL,
        EYE_L,
        EYE_R,
        HAIR,
        TAIL,
        SKIRT,
        RIBBON_L,
        RIBBON_R,
        BELT,
        CHEST,
        FINGER_L,
        FINGER_R,
        INDEX_R,
    }

    private class BoneData(
        val name: String,
        val entity: Int,
        val parentIdx: Int,
        val restT: FloatArray,
        val kind: Kind,
        val depth: Int,
        val skirtSignX: Float,
        val skirtSignZ: Float,
        val tailSeg: Int,
    )

    private var bones: Array<BoneData> = emptyArray()
    private var tailIndices: IntArray = IntArray(0)
    private var pelvisIdx = -1
    private var lThighIdx = -1; private var lCalfIdx = -1; private var lFootIdx = -1
    private var rThighIdx = -1; private var rCalfIdx = -1; private var rFootIdx = -1
    private var baseWP = FloatArray(3)
    private var restMinFootY = 0f

    // Real Filament vertex morph target state (EllenFace mesh, 18 blendshapes).
    private var faceEntity = 0
    private val morphWeights = FloatArray(MORPH_COUNT)
    private val targetMorphs = FloatArray(MORPH_COUNT)

    var ready: Boolean = false
        private set

    // 18 core bones driven by character-space FK deltas [rx, ry, rz] degrees.
    private val coreNames = arrayOf(
        "pelvis", "spine", "spine1", "spine2", "neck", "head",
        "lthigh", "lcalf", "lfoot", "rthigh", "rcalf", "rfoot",
        "larm", "lfore", "lhand", "rarm", "rfore", "rhand",
    )
    private val coreMap = HashMap<String, Int>(18)
    private val coreBoneIdx = IntArray(18) { -1 }
    private val targetEul = FloatArray(18 * 3)
    private val curEul = FloatArray(18 * 3)
    private val velEul = FloatArray(18 * 3)

    // Secondary scalar channels (spring/exp smoothed).
    private var targetHipX = 0f; private var curHipX = 0f
    private var targetHipY = 0f; private var curHipY = 0f
    private var targetHipZ = 0f; private var curHipZ = 0f
    private var targetTailY = 10f; private var curTailY = 10f
    private var targetTailX = 4f; private var curTailX = 4f
    private var targetTailCurl = 12f; private var curTailCurl = 12f
    private var targetFingerCurlL = 14f; private var curFingerCurlL = 14f
    private var targetFingerCurlR = 14f; private var curFingerCurlR = 14f

    // Root stage glide (for POKE forward step & HIDE peekaboo).
    var rootOffX = 0f; private set
    var rootOffZ = 0f; private set
    var rootYawOff = 0f; private set

    // State machine.
    var act: Act = Act.WAVE
        private set
    private var actStart = 0f
    private var actDur = 3.2f
    private var nextIdleAt = 4.5f
    private var idleCursor = 0
    private var tapCursor = 0
    private var hideSide = -1f

    // Facial timing & secondary inertia.
    private var blinkTimer = 2.1f
    private var blinkProg = -1f
    private var doubleBlinkPending = false
    private var gazeTimer = 1.6f
    private var gazeX = 0f; private var gazeY = 0f
    private var gazeTargetX = 0f; private var gazeTargetY = 0f
    private var dragLagY = 0f; private var dragLagZ = 0f
    private var tapBounce = 0f; private var tapBounceVel = 0f
    private var happyPulse = 0f
    private var headTiltPrev = 0f; private var headYawPrev = 0f
    private var hairVelX = 0f; private var hairVelZ = 0f
    private var hairAngX = 0f; private var hairAngZ = 0f
    private var skirtFlare = 0f; private var skirtVel = 0f
    private var prevHipY = 0f
    private var headPatBliss = 0f
    private var mouthEnv = 0f
    private val voiceMouthBuf = FloatArray(2)

    // Zero-GC scratch arrays.
    private lateinit var curWQ: Array<FloatArray>
    private lateinit var curDelta: Array<FloatArray>
    private val coreQuats = Array(18) { floatArrayOf(0f, 0f, 0f, 1f) }
    private val tailQuats = Array(10) { floatArrayOf(0f, 0f, 0f, 1f) }
    private val boneTargets = HashMap<Int, FloatArray>(32)
    private val tmpM = FloatArray(16)
    private val tmpQ1 = FloatArray(4)
    private val tmpQ2 = FloatArray(4)
    private val tmpQ3 = FloatArray(4)
    private val tmpV1 = FloatArray(3)
    private val tmpV2 = FloatArray(3)
    private val footP = FloatArray(3)
    private val footQ = FloatArray(4)

    fun setup(ch: FilamentAsset, engine: Engine): Boolean {
        ready = false
        val tm = engine.transformManager
        val pelvisEnt = ch.getFirstEntityByName("下半身")
        if (pelvisEnt == 0 || !tm.hasComponent(pelvisEnt)) return false
        val rootEnt = ch.getFirstEntityByName("EllenPmxRoot")
        if (rootEnt == 0 || !tm.hasComponent(rootEnt)) return false

        // Collect all descendant bones under EllenPmxRoot (skip mesh entities).
        val childrenMap = HashMap<Int, ArrayList<Int>>()
        for (e in ch.entities) {
            if (!tm.hasComponent(e)) continue
            val p = tm.getParent(tm.getInstance(e))
            if (p != 0) childrenMap.getOrPut(p) { ArrayList() }.add(e)
        }
        val order = ArrayList<Int>()
        val parentIdxMap = HashMap<Int, Int>()
        val queue = ArrayDeque<Int>()
        parentIdxMap[pelvisEnt] = -1
        queue.addLast(pelvisEnt)
        while (queue.isNotEmpty()) {
            val e = queue.removeFirst()
            val idx = order.size
            order.add(e)
            childrenMap[e]?.forEach { child ->
                parentIdxMap[child] = idx
                queue.addLast(child)
            }
        }

        val list = ArrayList<BoneData>(order.size)
        val restWPs = Array(order.size) { FloatArray(3) }
        val byName = HashMap<String, Int>(order.size)
        for (i in order.indices) {
            val e = order[i]
            val name = ch.getName(e) ?: ""
            val pIdx = parentIdxMap[e] ?: -1
            tm.getTransform(tm.getInstance(e), tmpM)
            val restT = floatArrayOf(tmpM[12], tmpM[13], tmpM[14])
            if (pIdx < 0) {
                restWPs[i][0] = restT[0]; restWPs[i][1] = restT[1]; restWPs[i][2] = restT[2]
                baseWP[0] = 0f; baseWP[1] = 0f; baseWP[2] = 0f
            } else {
                restWPs[i][0] = restWPs[pIdx][0] + restT[0]
                restWPs[i][1] = restWPs[pIdx][1] + restT[1]
                restWPs[i][2] = restWPs[pIdx][2] + restT[2]
            }
            val kind = classify(name)
            val depth = chainDepthOf(name, kind)
            val tailSeg = if (kind == Kind.TAIL) name.split('_').getOrNull(1)?.toIntOrNull()?.div(2) ?: 0 else 0
            var sx = 0f; var sz = 0f
            if (kind == Kind.SKIRT) {
                val dx = restWPs[i][0]
                val dz = restWPs[i][2]
                val len = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f)
                sx = dx / len; sz = dz / len
            }
            list.add(BoneData(name, e, pIdx, restT, kind, depth, sx, sz, tailSeg))
            byName[name] = i
        }
        bones = list.toTypedArray()
        curWQ = Array(bones.size) { floatArrayOf(0f, 0f, 0f, 1f) }
        curDelta = Array(bones.size) { floatArrayOf(0f, 0f, 0f, 1f) }

        val matchNames = arrayOf(
            "下半身", "上半身", "上半身1", "上半身2", "首", "頭",
            "左足D", "左ひざD", "左足首D", "右足D", "右ひざD", "右足首D",
            "左腕", "左ひじ", "左手首", "右腕", "右ひじ", "右手首",
        )
        coreMap.clear()
        for (i in coreNames.indices) {
            coreMap[coreNames[i]] = i
            coreBoneIdx[i] = byName[matchNames[i]] ?: -1
        }
        pelvisIdx = coreBoneIdx[0]
        lThighIdx = coreBoneIdx[6]; lCalfIdx = coreBoneIdx[7]; lFootIdx = coreBoneIdx[8]
        rThighIdx = coreBoneIdx[9]; rCalfIdx = coreBoneIdx[10]; rFootIdx = coreBoneIdx[11]
        tailIndices = IntArray(10) { s -> byName["W_${s * 2}_1"] ?: -1 }

        faceEntity = ch.getFirstEntityByName("EllenFace")
        morphWeights.fill(0f)
        targetMorphs.fill(0f)

        ready = pelvisIdx >= 0 && coreBoneIdx[5] >= 0 && coreBoneIdx[12] >= 0 && coreBoneIdx[15] >= 0
        if (!ready) return false

        restMinFootY = min(restWPs[lFootIdx][1], restWPs[rFootIdx][1])
        act = Act.WAVE
        actStart = 0f
        actDur = 3.2f
        nextIdleAt = 4.2f
        rootOffX = 0f; rootOffZ = 0f; rootYawOff = 0f

        applyActTargets(Act.IDLE, 0f, 0f, 0f)
        targetEul.copyInto(curEul)
        velEul.fill(0f)
        curHipX = targetHipX; curHipY = targetHipY; curHipZ = targetHipZ
        curTailY = targetTailY; curTailX = targetTailX; curTailCurl = targetTailCurl
        curFingerCurlL = targetFingerCurlL; curFingerCurlR = targetFingerCurlR
        return true
    }

    private fun classify(name: String): Kind = when {
        name == "左目" -> Kind.EYE_L
        name == "右目" -> Kind.EYE_R
        name.startsWith("Ctr_") && name.contains("Hair") -> Kind.HAIR
        name.startsWith("W_") -> Kind.TAIL
        name.startsWith("Q_") -> Kind.SKIRT
        name.startsWith("左D_") -> Kind.RIBBON_L
        name.startsWith("右D_") -> Kind.RIBBON_R
        name.startsWith("Skn_") && name.contains("Belt") -> Kind.BELT
        name == "左胸上2" || name == "右胸上2" -> Kind.CHEST
        name.startsWith("右人指") -> Kind.INDEX_R
        name.startsWith("左") && name.contains("指") && !name.startsWith("左親指") -> Kind.FINGER_L
        name.startsWith("右") && name.contains("指") && !name.startsWith("右親指") -> Kind.FINGER_R
        else -> Kind.NORMAL
    }

    private fun chainDepthOf(name: String, kind: Kind): Int = when (kind) {
        Kind.HAIR -> name.substringAfterLast('_').toIntOrNull()?.coerceIn(1, 4) ?: 1
        Kind.SKIRT -> if (name.startsWith("Q_5_")) 2 else 1
        Kind.RIBBON_L, Kind.RIBBON_R -> (name.split('_').getOrNull(1)?.toIntOrNull() ?: 0) / 4 + 1
        else -> 1
    }

    fun triggerTap(isHead: Boolean, t: Float, talking: Boolean, thinking: Boolean, onVoiceEvent: ((String) -> Unit)?) {
        tapBounceVel = if (isHead) 0.50f else 0.85f
        happyPulse = 1f
        if (isHead) headPatBliss = 1.6f
        if (talking || thinking) return
        if (isHead) {
            val headCycle = arrayOf(Act.SHY, Act.HAPPY, Act.HIPS)
            startAct(headCycle[tapCursor++ % headCycle.size], t, 3.2f, onVoiceEvent)
        } else {
            val bodyCycle = arrayOf(Act.POKE, Act.HIDE, Act.SURPRISED, Act.HAPPY, Act.WAVE, Act.STRETCH, Act.LOOK_BACK, Act.ARMS_CROSS)
            val pick = bodyCycle[tapCursor++ % bodyCycle.size]
            val dur = when (pick) {
                Act.HIDE -> 4.6f
                Act.POKE -> 3.5f
                Act.STRETCH -> 3.8f
                Act.LOOK_BACK -> 4.0f
                Act.SURPRISED -> 2.7f
                else -> 3.4f
            }
            startAct(pick, t, dur, onVoiceEvent)
            if (pick != Act.POKE) onVoiceEvent?.invoke("confirm")
        }
    }

    fun reset(t: Float) {
        act = Act.WAVE
        actStart = t
        actDur = 3.2f
        nextIdleAt = t + 4.4f
        rootOffX = 0f; rootOffZ = 0f; rootYawOff = 0f
        tapBounce = 0f; tapBounceVel = 0f; happyPulse = 0f; headPatBliss = 0f
        morphWeights.fill(0f); targetMorphs.fill(0f)
    }

    private fun startAct(next: Act, t: Float, dur: Float, onVoiceEvent: ((String) -> Unit)?) {
        if (act != next) {
            act = next
            actStart = t
            actDur = dur
            if (next == Act.HIDE) hideSide = if (Random.nextBoolean()) -1f else 1f
            if (next == Act.POKE) onVoiceEvent?.invoke("select")
        }
    }

    fun step(
        t: Float,
        dtIn: Float,
        engine: Engine,
        talking: Boolean,
        thinking: Boolean,
        yawVel: Float,
        mouthProvider: (FloatArray) -> Unit,
        onVoiceEvent: ((String) -> Unit)?,
    ) {
        if (!ready) return
        val dt = dtIn.coerceIn(1f / 240f, 0.05f)

        // State transitions between speaking, thinking, and playful Ellen Joe idle acts.
        when {
            talking -> startAct(Act.TALK, t, 999f, onVoiceEvent)
            thinking -> startAct(Act.THINK, t, 999f, onVoiceEvent)
            act == Act.TALK || act == Act.THINK -> {
                act = Act.IDLE; actStart = t; nextIdleAt = t + 4.0f + Random.nextFloat() * 2.8f
            }
            act != Act.IDLE && t - actStart > actDur -> {
                act = Act.IDLE; actStart = t; nextIdleAt = t + 4.4f + Random.nextFloat() * 3.0f
            }
            act == Act.IDLE && t > nextIdleAt -> {
                val cycle = arrayOf(
                    Act.ARMS_CROSS, Act.POKE, Act.SHY, Act.HIDE, Act.HAPPY,
                    Act.HIPS, Act.LOOK_BACK, Act.STRETCH, Act.WAVE, Act.SURPRISED,
                )
                val pick = cycle[idleCursor++ % cycle.size]
                val dur = when (pick) {
                    Act.HIDE -> 4.6f
                    Act.ARMS_CROSS -> 4.8f
                    Act.LOOK_BACK -> 4.0f
                    Act.STRETCH -> 3.8f
                    Act.POKE -> 3.5f
                    Act.SURPRISED -> 2.7f
                    else -> 3.4f
                }
                startAct(pick, t, dur, onVoiceEvent)
            }
        }
        val u = (t - actStart).coerceAtLeast(0f)

        targetEul.fill(0f)
        targetHipX = 0f; targetHipY = 0f; targetHipZ = 0f
        targetTailY = 10f; targetTailX = 4f; targetTailCurl = 12f
        targetFingerCurlL = 14f; targetFingerCurlR = 14f
        applyActTargets(act, t, u, if (talking) 1f else 0f)

        // Organic breathing & micro-sway.
        val breath = sin(t * (if (talking) 2.35f else 1.75f))
        val sway = sin(t * 0.78f)
        val sway2 = sin(t * 1.18f + 1.3f)
        add("spine", breath * 1.2f, sway * 1.0f, sway2 * 0.7f)
        add("spine1", breath * 1.4f, 0f, -sway * 0.5f)
        add("spine2", breath * 1.5f, 0f, 0f)
        add("neck", -breath * 0.7f, sway * 1.1f, sway2 * 0.8f)
        add("head", breath * 0.5f, sway2 * 1.8f, sway * 1.0f)

        // Drag-spin inertia lag.
        val dragNorm = (yawVel / 180f).coerceIn(-1f, 1f)
        val lk = 1f - exp(-dt * 8f)
        dragLagY += (-dragNorm * 14f - dragLagY) * lk
        dragLagZ += (-dragNorm * 6f - dragLagZ) * lk
        add("spine2", 0f, dragLagY * 0.35f, 0f)
        add("neck", 0f, dragLagY * 0.30f, dragLagZ * 0.45f)
        add("head", 0f, dragLagY * 0.45f, dragLagZ * 0.55f)

        // Tap bounce spring.
        tapBounceVel += (-54f * tapBounce - 8.2f * tapBounceVel) * dt
        tapBounce += tapBounceVel * dt
        if (abs(tapBounce) < 0.0003f && abs(tapBounceVel) < 0.002f) { tapBounce = 0f; tapBounceVel = 0f }
        happyPulse *= exp(-3.6f * dt)
        headPatBliss = (headPatBliss - dt).coerceAtLeast(0f)
        targetHipY += tapBounce * 0.055f

        // Smooth spring-damped FK core angles.
        val omega = when (act) {
            Act.SURPRISED -> 13.5f
            Act.TALK -> 9.8f
            Act.WAVE, Act.POKE, Act.HAPPY -> 8.8f
            Act.HIDE, Act.LOOK_BACK -> 6.8f
            else -> 6.2f
        }
        val zeta = 0.86f
        for (i in curEul.indices) {
            val diff = targetEul[i] - curEul[i]
            val acc = omega * omega * diff - 2f * zeta * omega * velEul[i]
            velEul[i] += acc * dt
            curEul[i] += velEul[i] * dt
        }
        val sk = 1f - exp(-dt * 6.5f)
        curHipX += (targetHipX - curHipX) * sk
        curHipY += (targetHipY - curHipY) * sk
        curHipZ += (targetHipZ - curHipZ) * sk
        curTailY += (targetTailY - curTailY) * sk
        curTailX += (targetTailX - curTailX) * sk
        curTailCurl += (targetTailCurl - curTailCurl) * sk
        curFingerCurlL += (targetFingerCurlL - curFingerCurlL) * sk
        curFingerCurlR += (targetFingerCurlR - curFingerCurlR) * sk

        // Stage glide for POKE & HIDE.
        var tRootX = 0f; var tRootZ = 0f; var tRootYaw = 0f
        when (act) {
            Act.POKE -> tRootZ = 0.34f * sin((u / actDur).coerceIn(0f, 1f) * PI.toFloat())
            Act.HIDE -> when {
                u < 1.8f -> { tRootX = hideSide * 0.56f; tRootYaw = -hideSide * 22f }
                u < 3.4f -> { tRootX = -hideSide * 0.54f; tRootYaw = hideSide * 20f }
                else -> { tRootX = 0f; tRootYaw = 0f }
            }
            else -> Unit
        }
        val rk = 1f - exp(-dt * 4.4f)
        rootOffX += (tRootX - rootOffX) * rk
        rootOffZ += (tRootZ - rootOffZ) * rk
        rootYawOff += (tRootYaw - rootYawOff) * rk

        // Eye gaze drift.
        gazeTimer -= dt
        if (gazeTimer <= 0f) {
            when (act) {
                Act.TALK, Act.POKE, Act.WAVE -> { gazeTargetX = (Random.nextFloat() - 0.5f) * 3.0f; gazeTargetY = 0f; gazeTimer = 1.4f + Random.nextFloat() }
                Act.THINK -> { gazeTargetX = 5.5f; gazeTargetY = -4.0f; gazeTimer = 1.7f }
                Act.HIDE -> { gazeTargetX = -hideSide * 7.5f; gazeTargetY = 0f; gazeTimer = 0.9f }
                Act.SHY -> { gazeTargetX = -5.5f; gazeTargetY = 2.5f; gazeTimer = 1.6f }
                else -> { gazeTargetX = (Random.nextFloat() - 0.45f) * 6.0f; gazeTargetY = (Random.nextFloat() - 0.5f) * 2.2f; gazeTimer = 1.9f + Random.nextFloat() * 2.3f }
            }
        }
        val gk = 1f - exp(-dt * 7.5f)
        gazeX += (gazeTargetX - gazeX) * gk
        gazeY += (gazeTargetY - gazeY) * gk

        // Secondary inertia for hair & skirt.
        val headTilt = curEul[5 * 3 + 2]
        val headYaw = curEul[5 * 3 + 1]
        val hTiltVel = ((headTilt - headTiltPrev) / dt).coerceIn(-120f, 120f)
        val hYawVel = ((headYaw - headYawPrev) / dt).coerceIn(-160f, 160f)
        headTiltPrev = headTilt; headYawPrev = headYaw
        hairVelZ += (60f * (-hTiltVel * 0.045f - dragNorm * 5.5f - hairAngZ) - 9.5f * hairVelZ) * dt
        hairAngZ = (hairAngZ + hairVelZ * dt).coerceIn(-9f, 9f)
        hairVelX += (60f * (-hYawVel * 0.025f - hairAngX) - 9.5f * hairVelX) * dt
        hairAngX = (hairAngX + hairVelX * dt).coerceIn(-6f, 6f)

        val hipVelY = ((curHipY - prevHipY) / dt).coerceIn(-2.0f, 2.0f)
        prevHipY = curHipY
        val targetFlare = (abs(hipVelY) * 8f + (if (act == Act.HIDE) 9f else 0f) + (if (act == Act.SURPRISED) 7f else 0f) + abs(dragNorm) * 6f).coerceIn(0f, 14f)
        skirtVel += (80f * (targetFlare - skirtFlare) - 10f * skirtVel) * dt
        skirtFlare = (skirtFlare + skirtVel * dt).coerceIn(-2f, 16f)

        // Core bone world delta quaternions.
        boneTargets.clear()
        for (i in coreNames.indices) {
            val bi = coreBoneIdx[i]
            if (bi >= 0) {
                quatEuler(curEul[i * 3], curEul[i * 3 + 1], curEul[i * 3 + 2], coreQuats[i])
                boneTargets[bi] = coreQuats[i]
            }
        }

        // Flowing 10-bone shark tail S-wave.
        val tailFreq = 2.0f + (if (talking) 1.5f else 0f) + (if (act == Act.HAPPY || act == Act.WAVE) 1.6f else 0f) + (if (act == Act.POKE) 1.3f else 0f) + happyPulse * 4.5f
        val tailAmp = 3.8f + (if (talking) 2.2f else 0f) + (if (act == Act.HAPPY) 3.8f else 0f) + happyPulse * 4.8f
        var prevTailQ = ID_Q
        for (i in tailIndices.indices) {
            val tn = tailIndices[i]
            if (tn < 0) continue
            val wave = sin(t * tailFreq - i * 0.45f) * tailAmp
            val segY = curTailY * (0.18f + 0.09f * i) + curTailCurl * sin(i * 0.5f) * 0.6f + wave + dragLagY * (0.14f + 0.06f * i)
            val segX = curTailX * (0.14f + 0.06f * i) + cos(t * tailFreq * 0.5f - i * 0.35f) * 1.2f
            quatEuler(segX, segY, 0f, tmpQ1)
            quatMul(tmpQ1, prevTailQ, tailQuats[i])
            quatNorm(tailQuats[i])
            prevTailQ = tailQuats[i]
            boneTargets[tn] = tailQuats[i]
        }

        // Auto-grounding lowest foot.
        val lFootY = evalFootY(lThighIdx, lCalfIdx, lFootIdx)
        val rFootY = evalFootY(rThighIdx, rCalfIdx, rFootIdx)
        val hipOffY = curHipY + (restMinFootY - min(lFootY, rFootY)) + tapBounce * 0.045f

        // Push all 140 joints top-down (rest local rotations are identity!).
        val tm = engine.transformManager
        val breeze = sin(t * 1.6f) * 1.3f
        tm.openLocalTransformTransaction()
        for (i in bones.indices) {
            val b = bones[i]
            val pIdx = b.parentIdx
            val pWQ = if (pIdx < 0) ID_Q else curWQ[pIdx]
            val pDelta = if (pIdx < 0) ID_Q else curDelta[pIdx]
            val tgt = boneTargets[i]
            val useDelta: FloatArray
            when {
                tgt != null -> useDelta = tgt
                b.kind == Kind.EYE_L || b.kind == Kind.EYE_R -> {
                    quatEuler(gazeY, gazeX, 0f, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.HAIR -> {
                    val w = 0.24f + 0.14f * b.depth
                    quatEuler((hairAngX + cos(t * 1.35f + b.depth) * 0.7f) * w, 0f, (hairAngZ + breeze * 0.75f) * w, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.RIBBON_L || b.kind == Kind.RIBBON_R -> {
                    val w = 0.18f + 0.14f * b.depth
                    val sign = if (b.kind == Kind.RIBBON_L) 1f else -1f
                    quatEuler(sin(t * 1.9f - b.depth * 0.4f) * 1.8f * w, 0f, (dragLagZ * 0.5f + breeze * sign) * w, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.SKIRT -> {
                    val w = 0.22f + 0.22f * b.depth
                    val flare = skirtFlare * w
                    // Outward flare rotates skirt away from Pelvis XZ axis.
                    val rx = -flare * b.skirtSignZ + sin(t * 1.2f + i * 0.2f) * 0.5f * w
                    val rz = flare * b.skirtSignX
                    quatEuler(rx, 0f, rz, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.FINGER_L -> {
                    quatEuler(0f, 0f, curFingerCurlL, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.FINGER_R -> {
                    quatEuler(0f, 0f, -curFingerCurlR, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.INDEX_R -> {
                    val curl = if (act == Act.POKE) 4f else curFingerCurlR
                    quatEuler(0f, 0f, -curl, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.CHEST -> {
                    quatEuler(breath * 1.1f + tapBounce * 18f, 0f, 0f, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                else -> useDelta = pDelta
            }

            curDelta[i][0] = useDelta[0]; curDelta[i][1] = useDelta[1]
            curDelta[i][2] = useDelta[2]; curDelta[i][3] = useDelta[3]
            curWQ[i][0] = useDelta[0]; curWQ[i][1] = useDelta[1]
            curWQ[i][2] = useDelta[2]; curWQ[i][3] = useDelta[3]
            // localQ = conj(parentWQ) * curWQ
            quatConj(pWQ, tmpQ1)
            quatMul(tmpQ1, curWQ[i], tmpQ2)
            quatNorm(tmpQ2)
            var tx = b.restT[0]; var ty = b.restT[1]; var tz = b.restT[2]
            if (i == pelvisIdx) {
                tx += curHipX
                ty += hipOffY
                tz += curHipZ
            }
            composeMat(tmpQ2, tx, ty, tz, tmpM)
            tm.setTransform(tm.getInstance(b.entity), tmpM)
        }
        tm.commitLocalTransformTransaction()

        // Drive all 18 real facial vertex morph targets on EllenFace!
        updateMorphs(t, dt, engine, talking, thinking, u, mouthProvider)
    }

    private fun updateMorphs(
        t: Float,
        dt: Float,
        engine: Engine,
        talking: Boolean,
        thinking: Boolean,
        u: Float,
        mouthProvider: (FloatArray) -> Unit,
    ) {
        if (faceEntity == 0) return
        val rm = engine.renderableManager
        if (!rm.hasComponent(faceEntity)) return
        targetMorphs.fill(0f)

        // Blinking timer with occasional natural double-blink.
        blinkTimer -= dt
        if (blinkProg >= 0f) {
            blinkProg += dt / 0.145f
            if (blinkProg >= 1f) {
                blinkProg = -1f
                if (doubleBlinkPending) { doubleBlinkPending = false; blinkTimer = 0.12f }
                else blinkTimer = 2.6f + Random.nextFloat() * 3.1f
            }
        } else if (blinkTimer <= 0f) {
            blinkProg = 0f; doubleBlinkPending = Random.nextFloat() < 0.22f
        }
        val autoBlink = if (blinkProg >= 0f) sin(blinkProg * PI.toFloat()).coerceIn(0f, 1f) else 0f

        when (act) {
            Act.IDLE -> {
                targetMorphs[M_JITO] = 0.28f
                targetMorphs[M_BLINK] = autoBlink
            }
            Act.ARMS_CROSS -> {
                targetMorphs[M_JITO] = 0.48f
                targetMorphs[M_BLINK] = autoBlink
            }
            Act.HIPS -> {
                targetMorphs[M_SMUG] = 0.55f
                targetMorphs[M_BROW_ANGRY] = 0.35f
                targetMorphs[M_BLINK] = autoBlink
            }
            Act.SHY -> {
                targetMorphs[M_BROW_TROUBLE] = 0.65f
                targetMorphs[M_SAD_EYE] = 0.30f
                targetMorphs[M_BLINK] = autoBlink * 0.85f
            }
            Act.THINK -> {
                targetMorphs[M_JITO] = 0.35f
                targetMorphs[M_BROW_TROUBLE] = 0.25f
                targetMorphs[M_BLINK] = autoBlink
            }
            Act.HAPPY -> {
                targetMorphs[M_SMILE] = 0.85f
                targetMorphs[M_BROW_SMILE] = 0.70f
                targetMorphs[M_II] = 0.40f
            }
            Act.SURPRISED -> {
                targetMorphs[M_SURP_L] = 0.90f
                targetMorphs[M_SURP_R] = 0.90f
                targetMorphs[M_OO] = 0.65f
            }
            Act.WAVE -> {
                targetMorphs[M_BROW_SMILE] = 0.60f
                if (u in 0.8f..1.8f) targetMorphs[M_WINK_R] = 0.92f
                else targetMorphs[M_BLINK] = autoBlink
                targetMorphs[M_II] = 0.32f
            }
            Act.POKE -> {
                targetMorphs[M_SMUG] = 0.70f
                targetMorphs[M_BROW_SMILE] = 0.35f
                if (u in 0.9f..2.2f) targetMorphs[M_WINK_R] = 0.95f
                else targetMorphs[M_BLINK] = autoBlink
                targetMorphs[M_AA] = 0.28f
            }
            Act.STRETCH -> {
                val yawn = if (u in 0.9f..2.5f) sin(((u - 0.9f) / 1.6f) * PI.toFloat()).coerceIn(0f, 1f) else 0f
                targetMorphs[M_BLINK] = maxOf(autoBlink, yawn * 0.95f)
                targetMorphs[M_OO] = yawn * 0.65f
            }
            Act.HIDE -> {
                targetMorphs[M_SMUG] = 0.40f
                targetMorphs[M_BROW_SMILE] = 0.50f
                targetMorphs[M_BLINK] = autoBlink
            }
            Act.LOOK_BACK -> {
                targetMorphs[M_SMUG] = 0.50f
                targetMorphs[M_JITO] = 0.25f
                targetMorphs[M_BLINK] = autoBlink
            }
            Act.TALK -> {
                targetMorphs[M_BROW_SMILE] = 0.40f
                targetMorphs[M_BLINK] = autoBlink
            }
        }
        if (headPatBliss > 0.2f && !talking) {
            targetMorphs[M_SMILE] = 0.90f
            targetMorphs[M_BROW_SMILE] = 0.80f
            targetMorphs[M_BLINK] = 0f
            targetMorphs[M_WINK_R] = 0f
        }

        // Real 5-vowel lip-sync while talking!
        if (talking) {
            val rawOpen = runCatching { mouthProvider(voiceMouthBuf); voiceMouthBuf[0].coerceIn(0f, 1f) }.getOrDefault(0f)
            val shape = voiceMouthBuf[1].coerceIn(-1f, 1f)
            val syll = 0.18f + 0.82f * (0.5f + 0.5f * sin(t * 14.0f) * (0.65f + 0.35f * sin(t * 5.2f + 0.8f)))
            val amp = maxOf(rawOpen, syll * 0.85f)
            mouthEnv += (amp - mouthEnv) * (1f - exp(-dt * 20f))
            val cycle = ((t * 3.8f) % 5f)
            when {
                shape < -0.35f -> { targetMorphs[M_OO] = mouthEnv * 0.85f; targetMorphs[M_UU] = mouthEnv * 0.35f }
                shape > 0.35f -> { targetMorphs[M_II] = mouthEnv * 0.72f; targetMorphs[M_EE] = mouthEnv * 0.38f }
                cycle < 1.3f -> targetMorphs[M_AA] = mouthEnv * 0.92f
                cycle < 2.2f -> targetMorphs[M_EE] = mouthEnv * 0.78f
                cycle < 3.1f -> targetMorphs[M_II] = mouthEnv * 0.65f
                cycle < 4.0f -> targetMorphs[M_OO] = mouthEnv * 0.75f
                else -> targetMorphs[M_UU] = mouthEnv * 0.65f
            }
        } else {
            mouthEnv *= exp(-dt * 16f)
        }

        val mk = 1f - exp(-dt * 18f)
        var changed = false
        for (i in 0 until MORPH_COUNT) {
            val next = morphWeights[i] + (targetMorphs[i] - morphWeights[i]) * mk
            if (abs(next - morphWeights[i]) > 0.002f) {
                morphWeights[i] = if (next < 0.003f) 0f else next
                changed = true
            }
        }
        if (changed) {
            runCatching {
                rm.setMorphWeights(rm.getInstance(faceEntity), morphWeights, 0)
            }
        }
    }

    private fun evalFootY(thighI: Int, calfI: Int, footI: Int): Float {
        if (pelvisIdx < 0 || thighI < 0 || calfI < 0 || footI < 0) return restMinFootY
        val pel = bones[pelvisIdx]
        footP[0] = pel.restT[0]; footP[1] = pel.restT[1]; footP[2] = pel.restT[2]
        val pelD = boneTargets[pelvisIdx] ?: ID_Q
        footQ[0] = pelD[0]; footQ[1] = pelD[1]; footQ[2] = pelD[2]; footQ[3] = pelD[3]
        val chain = intArrayOf(thighI, calfI, footI)
        for (idx in chain) {
            val b = bones[idx]
            quatRot(footQ, b.restT, tmpV2)
            footP[0] += tmpV2[0]; footP[1] += tmpV2[1]; footP[2] += tmpV2[2]
            val d = boneTargets[idx] ?: ID_Q
            footQ[0] = d[0]; footQ[1] = d[1]; footQ[2] = d[2]; footQ[3] = d[3]
        }
        return footP[1]
    }

    private fun set(name: String, rx: Float, ry: Float, rz: Float) {
        val i = coreMap[name] ?: return
        targetEul[i * 3] = rx; targetEul[i * 3 + 1] = ry; targetEul[i * 3 + 2] = rz
    }

    private fun add(name: String, rx: Float, ry: Float, rz: Float) {
        val i = coreMap[name] ?: return
        targetEul[i * 3] += rx; targetEul[i * 3 + 1] += ry; targetEul[i * 3 + 2] += rz
    }

    /**
     * Exact pose definitions for PMX rest A-pose (arms at ~±40° below horizontal).
     * Rotation order qY * qX * qZ: rz drops/raises from A-pose, rx swings forward(-)/back(+), ry yaws L(+)/R(-).
     */
    private fun applyActTargets(a: Act, t: Float, u: Float, speak: Float) {
        when (a) {
            Act.IDLE -> {
                val sw = sin(t * 0.72f)
                set("pelvis", 0f, -6f, -2.5f + sw * 1.2f)
                set("spine", 2f, 2f, 1.5f); set("spine1", 1f, 2f, 1.2f); set("spine2", 0f, 2.5f, 1.2f)
                set("neck", -2f, 2f, -2f); set("head", 2f, 4f, -4.5f + sin(t * 0.6f) * 2f)
                set("lthigh", -2f, 4f, 2f); set("lcalf", 4f, 4f, 0f); set("lfoot", -2f, 4f, 0f)
                set("rthigh", 4f, -8f, -2f); set("rcalf", 8f, -8f, 0f); set("rfoot", -10f, -8f, 0f)
                set("larm", -4f + sw * 2f, 0f, -38f); set("lfore", -14f, 0f, -40f); set("lhand", -8f, 0f, -38f)
                set("rarm", -4f - sw * 2f, 0f, 38f); set("rfore", -14f, 0f, 40f); set("rhand", -8f, 0f, 38f)
                targetHipX = 0.018f; targetTailY = 10f; targetTailX = 4f; targetTailCurl = 12f
                targetFingerCurlL = 12f; targetFingerCurlR = 12f
            }
            Act.ARMS_CROSS -> {
                set("pelvis", 0f, -8f, -3f)
                set("spine", 2f, 3f, 1.5f); set("spine1", 2f, 4f, 1.5f); set("spine2", 2f, 5f, 1.5f)
                set("neck", -2f, 2f, -2f); set("head", 4f, 5f + sin(t * 0.65f) * 2f, -5.5f)
                set("lthigh", -2f, 6f, 2.5f); set("lcalf", 4f, 6f, 0f); set("lfoot", -2f, 6f, 0f)
                set("rthigh", -6f, -10f, -2f); set("rcalf", 14f, -10f, 0f); set("rfoot", -8f, -10f, 0f)
                set("larm", -40f, -20f, -34f); set("lfore", -76f, -72f, -32f); set("lhand", -74f, -74f, -28f)
                set("rarm", -46f, 22f, 34f); set("rfore", -78f, 70f, 32f); set("rhand", -74f, 72f, 28f)
                targetHipX = 0.02f; targetTailY = 14f; targetTailX = 6f; targetTailCurl = 18f
                targetFingerCurlL = 22f; targetFingerCurlR = 22f
            }
            Act.HIPS -> {
                val bob = sin(t * 1.4f) * 1.5f
                set("pelvis", 3f, 5f, 3f + bob * 0.5f)
                set("spine", -3f, -2f, -1.5f); set("spine1", -3f, -2f, -1.5f); set("spine2", -2f, -2f, -1.5f)
                set("neck", 2f, -2f, 2f); set("head", 6f, -4f, 4f + bob)
                set("lthigh", 0f, 6f, 4f); set("lcalf", 4f, 6f, 0f); set("lfoot", -4f, 6f, 0f)
                set("rthigh", -4f, -8f, -4f); set("rcalf", 10f, -8f, 0f); set("rfoot", -6f, -8f, 0f)
                // Elbows pushed outward, forearms angled inward & forward to rest on waist crest.
                set("larm", 10f, 0f, -6f); set("lfore", -42f, -12f, -104f); set("lhand", -30f, -8f, -96f)
                set("rarm", 10f, 0f, 6f); set("rfore", -42f, 12f, 104f); set("rhand", -30f, 8f, 96f)
                targetHipX = -0.02f; targetTailY = -14f; targetTailX = 8f; targetTailCurl = -10f
                targetFingerCurlL = 30f; targetFingerCurlR = 30f
            }
            Act.SHY -> {
                set("pelvis", 3f, 10f, 2.5f)
                set("spine", 4f, -4f, -2.5f); set("spine1", 3f, -4f, -2.5f); set("spine2", 3f, -4f, -2f)
                set("neck", 2f, -4f, -3.5f); set("head", 7f, -7f + sin(t * 1.1f) * 2f, -8f)
                set("lthigh", -5f, -6f, -3f); set("lcalf", 12f, -6f, 0f); set("lfoot", -7f, -6f, 0f)
                set("rthigh", 2f, 6f, 3f); set("rcalf", 6f, 6f, 0f); set("rfoot", -8f, 6f, 0f)
                set("larm", -30f, -20f, -34f); set("lfore", -78f, -66f, -32f); set("lhand", -74f, -62f, -28f)
                set("rarm", -62f, 14f, 32f); set("rfore", -136f + sin(t * 2.2f) * 3f, 18f, 28f); set("rhand", -124f, 12f, 24f)
                targetHipX = -0.018f; targetTailY = -11f; targetTailX = 4f; targetTailCurl = 16f
                targetFingerCurlL = 20f; targetFingerCurlR = 10f
            }
            Act.THINK -> {
                set("pelvis", 0f, -6f, -3f)
                set("spine", 2f, 2.5f, 1.5f); set("spine1", 2f, 3f, 1.5f); set("spine2", 2f, 4f, 1.5f)
                set("neck", -2f, 3f, 3.5f); set("head", -7f, 7f, 10f + sin(t * 1.4f) * 2f)
                set("lthigh", -2f, 5f, 2.5f); set("lcalf", 5f, 5f, 0f); set("lfoot", -3f, 5f, 0f)
                set("rthigh", -6f, -8f, -2.5f); set("rcalf", 12f, -8f, 0f); set("rfoot", -6f, -8f, 0f)
                set("larm", -34f, -20f, -34f); set("lfore", -82f, -70f, -32f); set("lhand", -78f, -66f, -28f)
                set("rarm", -58f, 14f, 32f); set("rfore", -142f, 16f, 28f); set("rhand", -130f, 12f, 24f)
                targetHipX = 0.018f; targetTailY = 12f; targetTailX = 5f; targetTailCurl = 16f
                targetFingerCurlL = 22f; targetFingerCurlR = 18f
            }
            Act.HAPPY -> {
                val hop = abs(sin(u * 4.4f)) * 0.042f
                val armBob = sin(u * 4.4f) * 6f
                set("pelvis", -3f, 0f, 2f)
                set("spine", -3f, 0f, -1.5f); set("spine1", -3f, 0f, -1.5f); set("spine2", -4f, 0f, -1.5f)
                set("neck", -2f, 0f, 2.5f); set("head", -5f, 4f, -6f + sin(u * 2.2f) * 3f)
                set("lthigh", -8f, 5f, 3.5f); set("lcalf", 18f, 5f, 0f); set("lfoot", -10f, 5f, 0f)
                set("rthigh", -4f, -5f, -3.5f); set("rcalf", 10f, -5f, 0f); set("rfoot", -6f, -5f, 0f)
                set("larm", -28f, -8f, -12f + armBob); set("lfore", -98f, -12f, -22f); set("lhand", -94f, -8f, -20f)
                set("rarm", -28f, 8f, 12f - armBob); set("rfore", -98f, 12f, 22f); set("rhand", -94f, 8f, 20f)
                targetHipY = hop; targetTailY = 14f; targetTailX = 9f; targetTailCurl = 18f
                targetFingerCurlL = 6f; targetFingerCurlR = 6f
            }
            Act.SURPRISED -> {
                val recoil = exp(-u * 2.2f)
                set("pelvis", -5f, 0f, 0f)
                set("spine", -7f, 0f, 0f); set("spine1", -7f, 0f, 0f); set("spine2", -7f, 0f, 0f)
                set("neck", -3f, 0f, 0f); set("head", -9f, 0f, 2.5f)
                set("lthigh", -12f, 8f, 4f); set("lcalf", 24f, 8f, 0f); set("lfoot", -12f, 8f, 0f)
                set("rthigh", -12f, -8f, -4f); set("rcalf", 24f, -8f, 0f); set("rfoot", -12f, -8f, 0f)
                set("larm", -36f, 0f, 6f); set("lfore", -114f, -12f, -18f); set("lhand", -104f, -8f, -16f)
                set("rarm", -36f, 0f, -6f); set("rfore", -114f, 12f, 18f); set("rhand", -104f, 8f, 16f)
                targetHipY = recoil * 0.052f; targetTailY = 0f; targetTailX = 14f; targetTailCurl = 4f
                targetFingerCurlL = 4f; targetFingerCurlR = 4f
            }
            Act.WAVE -> {
                val wv = sin(u * 10.2f) * 14f
                set("pelvis", 0f, -5f, -3f)
                set("spine", 0f, 2.5f, 1.5f); set("spine1", -2f, 3.5f, 1.5f); set("spine2", -2f, 5f, 1.5f)
                set("neck", -2f, 2f, -3.5f); set("head", -3f, 4f, -6.5f + sin(u * 5.1f) * 2.5f)
                set("lthigh", 0f, 5f, 2.5f); set("lcalf", 4f, 5f, 0f); set("lfoot", -4f, 5f, 0f)
                set("rthigh", -5f, -8f, -2.5f); set("rcalf", 12f, -8f, 0f); set("rfoot", -7f, -8f, 0f)
                set("larm", -4f, 0f, -38f); set("lfore", -16f, 0f, -40f); set("lhand", -8f, 0f, -38f)
                // Raise right upper arm up-right and wave forearm comfortably in front of shoulder!
                set("rarm", -22f, 0f, -22f); set("rfore", 24f, 0f, -114f + wv); set("rhand", 20f, 0f, -120f + wv * 1.15f)
                targetHipX = 0.018f; targetTailY = 12f; targetTailX = 7f; targetTailCurl = 16f
                targetFingerCurlL = 12f; targetFingerCurlR = 4f
            }
            Act.POKE -> {
                val thrust = if (u in 0.45f..2.7f) abs(sin((u - 0.45f) * 4.4f)) else 0f
                set("pelvis", 5f, -8f, -2.5f)
                set("spine", 7f + thrust * 3f, 4f, 1.5f); set("spine1", 5f, 4f, 1.5f); set("spine2", 5f, 6f, 1.5f)
                set("neck", -5f, -4f, -2.5f); set("head", -10f, -5f, -6.5f + thrust * 2.5f)
                set("lthigh", -5f, 5f, 3.5f); set("lcalf", 12f, 5f, 0f); set("lfoot", -7f, 5f, 0f)
                set("rthigh", 3f, -6f, -3f); set("rcalf", 8f, -6f, 0f); set("rfoot", -11f, -6f, 0f)
                set("larm", 10f, 0f, -6f); set("lfore", -42f, -12f, -104f); set("lhand", -30f, -8f, -96f)
                // Right arm reaches straight forward toward viewer & pokes!
                set("rarm", -78f - thrust * 10f, -8f, 38f); set("rfore", -92f - thrust * 4f, -4f, 40f); set("rhand", -90f, 0f, 40f)
                targetHipX = 0.018f; targetTailY = 13f; targetTailX = 7f; targetTailCurl = 16f
                targetFingerCurlL = 30f; targetFingerCurlR = 38f
            }
            Act.STRETCH -> {
                val s = sin((u / actDur).coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
                set("pelvis", 0f, 0f, 0f)
                set("spine", -7f * s, 0f, 0f); set("spine1", -8f * s, 0f, 0f); set("spine2", -8f * s, 0f, 0f)
                set("neck", -7f * s, 0f, 0f); set("head", -12f * s, 3f * s, 3f * s)
                set("lthigh", 0f, 4f, 3f); set("lcalf", 4f, 4f, 0f); set("lfoot", -4f, 4f, 0f)
                set("rthigh", -2f, -4f, -3f); set("rcalf", 6f, -4f, 0f); set("rfoot", -4f, -4f, 0f)
                set("larm", -18f * s - 4f * (1 - s), 0f, 92f * s - 38f * (1 - s))
                set("lfore", -14f * s - 14f * (1 - s), 0f, 118f * s - 40f * (1 - s))
                set("lhand", -10f * s - 8f * (1 - s), 0f, 124f * s - 38f * (1 - s))
                set("rarm", -18f * s - 4f * (1 - s), 0f, -92f * s + 38f * (1 - s))
                set("rfore", -14f * s - 14f * (1 - s), 0f, -118f * s + 40f * (1 - s))
                set("rhand", -10f * s - 8f * (1 - s), 0f, -124f * s + 38f * (1 - s))
                targetTailY = 0f; targetTailX = 10f * s + 4f * (1 - s); targetTailCurl = 18f
                targetFingerCurlL = 6f; targetFingerCurlR = 6f
            }
            Act.HIDE -> {
                val side = if (u < 1.8f) hideSide else if (u < 3.4f) -hideSide else 0f
                val crouch = if (u < 3.4f) 1f else 0f
                set("pelvis", 7f * crouch, -8f * side, -3f * side)
                set("spine", 6f * crouch, 4f * side, 2.5f * side); set("spine1", 5f * crouch, 4f * side, 2.5f * side); set("spine2", 4f * crouch, 4f * side, 2.5f * side)
                set("neck", -2f * crouch, 4f * side, -4f * side); set("head", -4f * crouch, 6f * side, -7f * side)
                set("lthigh", -22f * crouch, 5f, 3f); set("lcalf", 44f * crouch, 5f, 0f); set("lfoot", -22f * crouch, 5f, 0f)
                set("rthigh", -22f * crouch, -5f, -3f); set("rcalf", 44f * crouch, -5f, 0f); set("rfoot", -22f * crouch, -5f, 0f)
                // Peekaboo hands near cheeks!
                set("larm", -58f, -14f, -32f); set("lfore", -138f, -14f, -26f); set("lhand", -128f, -8f, -22f)
                set("rarm", -58f, 14f, 32f); set("rfore", -138f, 14f, 26f); set("rhand", -128f, 8f, 22f)
                targetTailY = 14f * (if (side == 0f) 1f else side); targetTailX = 6f; targetTailCurl = 18f
                targetFingerCurlL = 6f; targetFingerCurlR = 6f
            }
            Act.LOOK_BACK -> {
                set("pelvis", 0f, -148f, 0f)
                set("spine", 0f, 14f, -2.5f); set("spine1", 0f, 20f, -2.5f); set("spine2", 0f, 26f, -2.5f)
                set("neck", 0f, 32f, 2f); set("head", 4f, 52f + sin(t * 1.1f) * 3f, 5f)
                set("lthigh", -5f, 6f, 3f); set("lcalf", 12f, 6f, 0f); set("lfoot", -7f, 6f, 0f)
                set("rthigh", 3f, -6f, -3f); set("rcalf", 6f, -6f, 0f); set("rfoot", -9f, -6f, 0f)
                set("larm", -4f, 0f, -38f); set("lfore", -16f, 0f, -40f); set("lhand", -8f, 0f, -38f)
                set("rarm", 10f, 0f, 6f); set("rfore", -42f, 12f, 104f); set("rhand", -30f, 8f, 96f)
                targetTailY = 12f; targetTailX = 6f; targetTailCurl = 16f
                targetFingerCurlL = 12f; targetFingerCurlR = 28f
            }
            Act.TALK -> {
                val g = 0.5f + 0.5f * sin(t * 2.8f)
                val nod = sin(t * 4.5f) * 3.5f * speak
                set("pelvis", 0f, -5f, -2.5f)
                set("spine", 2.5f, 3f * (g - 0.5f), 1.5f); set("spine1", 2f, 3f * (g - 0.5f), 1f); set("spine2", 2f, 4f * (g - 0.5f), 1f)
                set("neck", -1f + nod * 0.4f, sin(t * 1.9f) * 4f, -1.5f); set("head", nod, sin(t * 1.9f) * 5f, sin(t * 2.5f) * 3f)
                set("lthigh", 0f, 5f, 2.5f); set("lcalf", 4f, 5f, 0f); set("lfoot", -4f, 5f, 0f)
                set("rthigh", -5f, -8f, -2.5f); set("rcalf", 12f, -8f, 0f); set("rfoot", -7f, -8f, 0f)
                set("larm", -30f * g - 4f * (1 - g), -10f * g, -34f * g - 38f * (1 - g))
                set("lfore", -88f * g - 14f * (1 - g), -18f * g, -34f * g - 40f * (1 - g))
                set("lhand", -82f * g - 8f * (1 - g), -14f * g, -32f * g - 38f * (1 - g))
                set("rarm", -30f * (1 - g) - 4f * g, 10f * (1 - g), 34f * (1 - g) + 38f * g)
                set("rfore", -88f * (1 - g) - 14f * g, 18f * (1 - g), 34f * (1 - g) + 40f * g)
                set("rhand", -82f * (1 - g) - 8f * g, 14f * (1 - g), 32f * (1 - g) + 38f * g)
                targetHipX = 0.014f; targetTailY = 10f; targetTailX = 6f; targetTailCurl = 16f
                targetFingerCurlL = 8f; targetFingerCurlR = 8f
            }
        }
    }

    companion object {
        private const val MORPH_COUNT = 18
        private const val M_BLINK = 0
        private const val M_WINK_R = 1
        private const val M_WINK_L = 2
        private const val M_SMILE = 3
        private const val M_SURP_R = 4
        private const val M_SURP_L = 5
        private const val M_JITO = 6
        private const val M_ANGRY_EYE = 7
        private const val M_SAD_EYE = 8
        private const val M_SMUG = 9
        private const val M_BROW_ANGRY = 10
        private const val M_BROW_TROUBLE = 11
        private const val M_BROW_SMILE = 12
        private const val M_AA = 13
        private const val M_II = 14
        private const val M_UU = 15
        private const val M_EE = 16
        private const val M_OO = 17

        private val ID_Q = floatArrayOf(0f, 0f, 0f, 1f)
        private const val DEG2RAD = (PI / 180.0).toFloat()

        private fun quatNorm(q: FloatArray) {
            val l = sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2] + q[3] * q[3]).coerceAtLeast(1e-7f)
            q[0] /= l; q[1] /= l; q[2] /= l; q[3] /= l
        }

        private fun quatConj(q: FloatArray, out: FloatArray) {
            out[0] = -q[0]; out[1] = -q[1]; out[2] = -q[2]; out[3] = q[3]
        }

        private fun quatMul(a: FloatArray, b: FloatArray, out: FloatArray) {
            val ax = a[0]; val ay = a[1]; val az = a[2]; val aw = a[3]
            val bx = b[0]; val by = b[1]; val bz = b[2]; val bw = b[3]
            out[0] = aw * bx + ax * bw + ay * bz - az * by
            out[1] = aw * by - ax * bz + ay * bw + az * bx
            out[2] = aw * bz + ax * by - ay * bx + az * bw
            out[3] = aw * bw - ax * bx - ay * by - az * bz
        }

        private fun quatRot(q: FloatArray, v: FloatArray, out: FloatArray) {
            val x = q[0]; val y = q[1]; val z = q[2]; val w = q[3]
            val vx = v[0]; val vy = v[1]; val vz = v[2]
            val tx = 2f * (y * vz - z * vy)
            val ty = 2f * (z * vx - x * vz)
            val tz = 2f * (x * vy - y * vx)
            out[0] = vx + w * tx + (y * tz - z * ty)
            out[1] = vy + w * ty + (z * tx - x * tz)
            out[2] = vz + w * tz + (x * ty - y * tx)
        }

        private fun quatEuler(rxDeg: Float, ryDeg: Float, rzDeg: Float, out: FloatArray) {
            val hx = rxDeg * DEG2RAD * 0.5f
            val hy = ryDeg * DEG2RAD * 0.5f
            val hz = rzDeg * DEG2RAD * 0.5f
            val sx = sin(hx); val cx = cos(hx)
            val sy = sin(hy); val cy = cos(hy)
            val sz = sin(hz); val cz = cos(hz)
            val yx = cy * sx; val yy = sy * cx; val yz = -sy * sx; val yw = cy * cx
            out[0] = yx * cz + yy * sz
            out[1] = yy * cz - yx * sz
            out[2] = yw * sz + yz * cz
            out[3] = yw * cz - yz * sz
            quatNorm(out)
        }

        private fun composeMat(q: FloatArray, tx: Float, ty: Float, tz: Float, out: FloatArray) {
            val x = q[0]; val y = q[1]; val z = q[2]; val w = q[3]
            out[0] = 1f - 2f * (y * y + z * z)
            out[1] = 2f * (x * y + z * w)
            out[2] = 2f * (x * z - y * w)
            out[3] = 0f
            out[4] = 2f * (x * y - z * w)
            out[5] = 1f - 2f * (x * x + z * z)
            out[6] = 2f * (y * z + x * w)
            out[7] = 0f
            out[8] = 2f * (x * z + y * w)
            out[9] = 2f * (y * z - x * w)
            out[10] = 1f - 2f * (x * x + y * y)
            out[11] = 0f
            out[12] = tx; out[13] = ty; out[14] = tz; out[15] = 1f
        }
    }
}
