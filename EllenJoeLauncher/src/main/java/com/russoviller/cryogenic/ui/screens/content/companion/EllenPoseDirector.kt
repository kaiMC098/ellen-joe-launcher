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
 * Full-body procedural animation & secondary-physics director for the 186-joint
 * "Ellen Joe Cofe By Ghost73" rig inside Filament.
 *
 * Uses top-down character-space world-delta FK so poses stay anatomically clean
 * regardless of ValveBiped local joint roll conventions, with helperbone twist
 * interpolation, natural finger curl, auto-grounding, 9-bone shark tail S-waves,
 * and inertial hair/skirt/ribbon secondary motion.
 */
internal class EllenPoseDirector {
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

    private class BoneData(
        val name: String,
        val entity: Int,
        val parentIdx: Int, // -1 for Pelvis (parent is _rootJoint outside array)
        val restT: FloatArray,
        val restS: FloatArray,
        val restLQ: FloatArray,
        val restWQ: FloatArray,
        val kind: Kind,
        val chainDepth: Int,
        val skirtSignX: Float,
        val skirtSignZ: Float,
    )

    private enum class Kind {
        NORMAL,
        HELPER_FOREARM_L,
        HELPER_FOREARM_R,
        HELPER_HAND_L,
        HELPER_HAND_R,
        TAIL,
        EYE_L,
        EYE_R,
        HAIR,
        SKIRT,
        STRING,
        FINGER_L,
        FINGER_R,
    }

    private var bones: Array<BoneData> = emptyArray()
    private var keyIdx: Map<String, Int> = emptyMap()
    private var tailIndices: IntArray = IntArray(0)
    private var pelvisIdx = -1
    private var lThighIdx = -1; private var lCalfIdx = -1; private var lFootIdx = -1
    private var rThighIdx = -1; private var rCalfIdx = -1; private var rFootIdx = -1
    private var baseWQ = floatArrayOf(0f, 0f, 0f, 1f)
    private var baseWP = FloatArray(3)
    private var baseScale = 1f
    private var restMinFootY = 0f

    var ready: Boolean = false
        private set

    // Pose target channels: 18 core bones × 3 Euler degrees [rx, ry, rz]
    private val coreNames = arrayOf(
        "pelvis", "spine", "spine1", "spine2", "neck", "head",
        "lthigh", "lcalf", "lfoot", "rthigh", "rcalf", "rfoot",
        "larm", "lfore", "lhand", "rarm", "rfore", "rhand",
    )
    private val coreMap = HashMap<String, Int>(18)
    private val targetEul = FloatArray(18 * 3)
    private val curEul = FloatArray(18 * 3)
    private val velEul = FloatArray(18 * 3) // angular velocity for subtle inertia overshoot
    private var coreBoneIdx = IntArray(18) { -1 }

    // Extra scalar pose channels (smoothed with spring damping)
    private var targetHipX = 0f; private var curHipX = 0f
    private var targetHipY = 0f; private var curHipY = 0f
    private var targetHipZ = 0f; private var curHipZ = 0f
    private var targetTailY = 8f; private var curTailY = 8f
    private var targetTailX = 6f; private var curTailX = 6f
    private var targetTailCurl = 16f; private var curTailCurl = 16f
    private var targetFingerCurlL = 12f; private var curFingerCurlL = 12f
    private var targetFingerCurlR = 12f; private var curFingerCurlR = 12f

    // Root stage glide (for POKE forward step & HIDE peekaboo)
    var rootOffX = 0f; private set
    var rootOffZ = 0f; private set
    var rootYawOff = 0f; private set

    // State machine
    var act: Act = Act.WAVE
        private set
    private var actStart = 0f
    private var actDur = 3.2f
    private var nextIdleAt = 4.5f
    private var idleCursor = 0
    private var tapCursor = 0
    private var hideSide = -1f

    // Reactive secondary motion
    private var gazeTimer = 1.4f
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

    // Scratch arrays (zero GC per frame)
    private lateinit var curWQ: Array<FloatArray>
    private lateinit var curDelta: Array<FloatArray>
    private val tmpM = FloatArray(16)
    private val tmpQ1 = FloatArray(4)
    private val tmpQ2 = FloatArray(4)
    private val tmpQ3 = FloatArray(4)
    private val tmpV1 = FloatArray(3)
    private val tmpV2 = FloatArray(3)
    private val coreQuats: Array<FloatArray> = Array(18) { floatArrayOf(0f, 0f, 0f, 1f) }
    private val boneTargets: MutableMap<Int, FloatArray> = HashMap(32)
    private val tailQuats: Array<FloatArray> = Array(9) { floatArrayOf(0f, 0f, 0f, 1f) }
    private val footTmpP = FloatArray(3)
    private val footTmpQ = FloatArray(4)

    fun setup(ch: FilamentAsset, engine: Engine): Boolean {
        ready = false
        val tm = engine.transformManager
        val pelvisEnt = ch.getFirstEntityByName("ValveBiped.Bip01_Pelvis_01")
        if (pelvisEnt == 0 || !tm.hasComponent(pelvisEnt)) return false
        val pelvisInst = tm.getInstance(pelvisEnt)
        val rootJointEnt = tm.getParent(pelvisInst)
        if (rootJointEnt == 0 || !tm.hasComponent(rootJointEnt)) return false

        // Base transform of _rootJoint inside EllenJoeNormRoot (ch.root must still be identity!).
        val rjInst = tm.getInstance(rootJointEnt)
        tm.getWorldTransform(rjInst, tmpM)
        baseWP[0] = tmpM[12]; baseWP[1] = tmpM[13]; baseWP[2] = tmpM[14]
        baseScale = colLen(tmpM, 0).coerceAtLeast(1e-4f)
        matToQuat(tmpM, baseWQ)

        // Collect all descendant entities under _rootJoint in topological parent-first order.
        val allEnts = ArrayList<Int>()
        val parentEntMap = HashMap<Int, Int>()
        val childrenMap = HashMap<Int, ArrayList<Int>>()
        for (e in ch.entities) {
            if (!tm.hasComponent(e)) continue
            val p = tm.getParent(tm.getInstance(e))
            if (p != 0) childrenMap.getOrPut(p) { ArrayList() }.add(e)
        }
        val queue = ArrayDeque<Int>()
        childrenMap[rootJointEnt]?.forEach { child ->
            parentEntMap[child] = -1
            queue.addLast(child)
        }
        val entToIdx = HashMap<Int, Int>()
        while (queue.isNotEmpty()) {
            val e = queue.removeFirst()
            val idx = allEnts.size
            entToIdx[e] = idx
            allEnts.add(e)
            childrenMap[e]?.forEach { chEnt ->
                parentEntMap[chEnt] = idx
                queue.addLast(chEnt)
            }
        }

        // Compute rest local TRS and rest world quaternions top-down.
        val tempData = ArrayList<BoneData>(allEnts.size)
        val nameToIdx = HashMap<String, Int>(allEnts.size)
        val restWQs = Array(allEnts.size) { FloatArray(4) }
        val restWPs = Array(allEnts.size) { FloatArray(3) }

        for (i in allEnts.indices) {
            val e = allEnts[i]
            val name = ch.getName(e) ?: ""
            val pIdx = parentEntMap[e] ?: -1
            tm.getTransform(tm.getInstance(e), tmpM)
            val restT = floatArrayOf(tmpM[12], tmpM[13], tmpM[14])
            val restS = floatArrayOf(colLen(tmpM, 0), colLen(tmpM, 1), colLen(tmpM, 2))
            val restLQ = FloatArray(4)
            matToQuat(tmpM, restLQ)

            val pWQ = if (pIdx < 0) baseWQ else restWQs[pIdx]
            val pWP = if (pIdx < 0) baseWP else restWPs[pIdx]
            quatMul(pWQ, restLQ, restWQs[i])
            quatNorm(restWQs[i])
            tmpV1[0] = restT[0] * baseScale
            tmpV1[1] = restT[1] * baseScale
            tmpV1[2] = restT[2] * baseScale
            quatRot(pWQ, tmpV1, tmpV2)
            restWPs[i][0] = pWP[0] + tmpV2[0]
            restWPs[i][1] = pWP[1] + tmpV2[1]
            restWPs[i][2] = pWP[2] + tmpV2[2]

            val kind = classify(name)
            val depth = chainDepthOf(name)
            // Compute outward radial direction for skirt flare from Pelvis XZ.
            var sx = 0f; var sz = 0f
            if (kind == Kind.SKIRT) {
                val dx = restWPs[i][0] - baseWP[0]
                val dz = restWPs[i][2] - baseWP[2]
                val d = sqrt(dx * dx + dz * dz).coerceAtLeast(1e-4f)
                sx = dx / d; sz = dz / d
            }
            tempData.add(BoneData(name, e, pIdx, restT, restS, restLQ, restWQs[i], kind, depth, sx, sz))
            if (name.isNotEmpty() && !name.contains("_end_")) {
                nameToIdx[name] = i
            }
        }

        bones = tempData.toTypedArray()
        keyIdx = nameToIdx
        curWQ = Array(bones.size) { FloatArray(4) }
        curDelta = Array(bones.size) { floatArrayOf(0f, 0f, 0f, 1f) }

        fun find(substr: String): Int = bones.indexOfFirst { it.name.contains(substr) && !it.name.contains("_end_") }

        val matchers = arrayOf(
            "Bip01_Pelvis_", "Bip01_Spine_", "Bip01_Spine1_", "Bip01_Spine2_",
            "Bip01_Neck1_", "Bip01_Head1_",
            "Bip01_L_Thigh_", "Bip01_L_Calf_", "Bip01_L_Foot_",
            "Bip01_R_Thigh_", "Bip01_R_Calf_", "Bip01_R_Foot_",
            "Bip01_L_UpperArm_", "Bip01_L_Forearm_0", "Bip01_L_Hand_0",
            "Bip01_R_UpperArm_", "Bip01_R_Forearm_0", "Bip01_R_Hand_0",
        )
        coreMap.clear()
        for (i in coreNames.indices) {
            coreMap[coreNames[i]] = i
            coreBoneIdx[i] = find(matchers[i])
        }
        pelvisIdx = coreBoneIdx[0]
        lThighIdx = coreBoneIdx[6]; lCalfIdx = coreBoneIdx[7]; lFootIdx = coreBoneIdx[8]
        rThighIdx = coreBoneIdx[9]; rCalfIdx = coreBoneIdx[10]; rFootIdx = coreBoneIdx[11]
        tailIndices = IntArray(9) { find("shark_tail_${it}_") }

        ready = pelvisIdx >= 0 && coreBoneIdx[5] >= 0 && coreBoneIdx[12] >= 0 && coreBoneIdx[15] >= 0
        if (!ready) return false

        restMinFootY = min(restWPs[lFootIdx][1], restWPs[rFootIdx][1])
        act = Act.WAVE
        actStart = 0f
        actDur = 3.2f
        nextIdleAt = 4.2f
        rootOffX = 0f; rootOffZ = 0f; rootYawOff = 0f
        // Initialize immediately at relaxed idle so entry blends smoothly into WAVE.
        applyActPoseTargets(Act.IDLE, 0f, 0f, 0f)
        targetEul.copyInto(curEul)
        velEul.fill(0f)
        curHipX = targetHipX; curHipY = targetHipY; curHipZ = targetHipZ
        curTailY = targetTailY; curTailX = targetTailX; curTailCurl = targetTailCurl
        curFingerCurlL = targetFingerCurlL; curFingerCurlR = targetFingerCurlR
        return true
    }

    private fun classify(name: String): Kind = when {
        name.contains("L_Forearm_Helperbone") -> Kind.HELPER_FOREARM_L
        name.contains("R_Forearm_Helperbone") -> Kind.HELPER_FOREARM_R
        name.contains("L_Hand_Helperbone") -> Kind.HELPER_HAND_L
        name.contains("R_Hand_Helperbone") -> Kind.HELPER_HAND_R
        name.startsWith("shark_tail_") && !name.contains("_end_") -> Kind.TAIL
        name.startsWith("Eye_L_") && !name.contains("_end_") -> Kind.EYE_L
        name.startsWith("Eye_R_") && !name.contains("_end_") -> Kind.EYE_R
        (name.startsWith("fronthair_") || name.startsWith("sidehair_") || name.startsWith("backhair_") || name.startsWith("hairdress_")) && !name.contains("_end_") -> Kind.HAIR
        name.startsWith("skirt_") && !name.startsWith("skirt_chain_") && !name.contains("_end_") -> Kind.SKIRT
        (name.startsWith("back_string_") || name.startsWith("shoulder_")) && !name.contains("_end_") -> Kind.STRING
        name.contains("Bip01_L_Finger") && !name.contains("Finger0") && !name.contains("_end_") -> Kind.FINGER_L
        name.contains("Bip01_R_Finger") && !name.contains("Finger0") && !name.contains("_end_") -> Kind.FINGER_R
        else -> Kind.NORMAL
    }

    private fun chainDepthOf(name: String): Int {
        val parts = name.split('_')
        for (i in parts.size - 2 downTo 1) {
            parts[i].toIntOrNull()?.let { if (it in 0..9) return it }
        }
        return 0
    }

    fun triggerTap(isHead: Boolean, t: Float, talking: Boolean, thinking: Boolean, onVoiceEvent: ((String) -> Unit)?) {
        tapBounceVel = if (isHead) 0.55f else 0.90f
        happyPulse = 1f
        if (talking || thinking) return
        if (isHead) {
            val headCycle = arrayOf(Act.SHY, Act.HAPPY, Act.HIPS)
            val pick = headCycle[tapCursor++ % headCycle.size]
            startAct(pick, t, 3.3f, onVoiceEvent)
        } else {
            val bodyCycle = arrayOf(Act.POKE, Act.HIDE, Act.SURPRISED, Act.HAPPY, Act.WAVE, Act.STRETCH, Act.LOOK_BACK, Act.ARMS_CROSS)
            val pick = bodyCycle[tapCursor++ % bodyCycle.size]
            val dur = when (pick) {
                Act.HIDE -> 4.8f
                Act.POKE -> 3.6f
                Act.STRETCH -> 3.9f
                Act.LOOK_BACK -> 4.2f
                Act.SURPRISED -> 2.8f
                else -> 3.3f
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
        tapBounce = 0f; tapBounceVel = 0f; happyPulse = 0f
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
        onVoiceEvent: ((String) -> Unit)?,
    ) {
        if (!ready) return
        val dt = dtIn.coerceIn(1f / 240f, 0.05f)

        // State transitions between speaking, thinking, and rich ZZZ-inspired idle cycle.
        when {
            talking -> startAct(Act.TALK, t, 999f, onVoiceEvent)
            thinking -> startAct(Act.THINK, t, 999f, onVoiceEvent)
            act == Act.TALK || act == Act.THINK -> {
                act = Act.IDLE; actStart = t; nextIdleAt = t + 4.2f + Random.nextFloat() * 2.8f
            }
            act != Act.IDLE && t - actStart > actDur -> {
                act = Act.IDLE; actStart = t; nextIdleAt = t + 4.5f + Random.nextFloat() * 3.0f
            }
            act == Act.IDLE && t > nextIdleAt -> {
                val cycle = arrayOf(
                    Act.ARMS_CROSS, Act.POKE, Act.SHY, Act.HIDE, Act.HAPPY,
                    Act.HIPS, Act.LOOK_BACK, Act.STRETCH, Act.WAVE, Act.SURPRISED,
                )
                val pick = cycle[idleCursor++ % cycle.size]
                val dur = when (pick) {
                    Act.HIDE -> 4.8f
                    Act.ARMS_CROSS -> 5.0f
                    Act.LOOK_BACK -> 4.2f
                    Act.STRETCH -> 3.9f
                    Act.POKE -> 3.6f
                    Act.SURPRISED -> 2.7f
                    else -> 3.5f
                }
                startAct(pick, t, dur, onVoiceEvent)
            }
        }
        val u = (t - actStart).coerceAtLeast(0f)

        // Reset target channels to neutral before applying act pose.
        targetEul.fill(0f)
        targetHipX = 0f; targetHipY = 0f; targetHipZ = 0f
        targetTailY = 8f; targetTailX = 6f; targetTailCurl = 16f
        targetFingerCurlL = 14f; targetFingerCurlR = 14f
        applyActPoseTargets(act, t, u, if (talking) 1f else 0f)

        // Continuous organic breathing & micro-sway so she never freezes like a statue.
        val breath = sin(t * (if (talking) 2.35f else 1.75f))
        val sway = sin(t * 0.78f)
        val sway2 = sin(t * 1.19f + 1.3f)
        add("spine", breath * 1.2f, sway * 1.0f, sway2 * 0.7f)
        add("spine1", breath * 1.4f, 0f, -sway * 0.5f)
        add("spine2", breath * 1.5f, 0f, 0f)
        add("neck", -breath * 0.8f, sway * 1.2f, sway2 * 0.9f)
        add("head", breath * 0.6f, sway2 * 1.8f, sway * 1.1f)

        // Smooth drag-spin inertia lag on head/torso/tail.
        val dragNorm = (yawVel / 180f).coerceIn(-1f, 1f)
        val lk = 1f - exp(-dt * 8f)
        dragLagY += (-dragNorm * 14f - dragLagY) * lk
        dragLagZ += (-dragNorm * 6f - dragLagZ) * lk
        add("spine2", 0f, dragLagY * 0.35f, 0f)
        add("neck", 0f, dragLagY * 0.30f, dragLagZ * 0.45f)
        add("head", 0f, dragLagY * 0.45f, dragLagZ * 0.55f)

        // Soft tap spring bounce.
        tapBounceVel += (-54f * tapBounce - 8.2f * tapBounceVel) * dt
        tapBounce += tapBounceVel * dt
        if (abs(tapBounce) < 0.0003f && abs(tapBounceVel) < 0.002f) { tapBounce = 0f; tapBounceVel = 0f }
        happyPulse *= exp(-3.6f * dt)
        targetHipY += tapBounce * 0.06f

        // Smooth spring-damped interpolation on all 18 core bones (natural overshoot, zero snaps!).
        val omega = when (act) {
            Act.SURPRISED -> 13.5f
            Act.TALK -> 9.5f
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

        // Root stage glide for POKE & HIDE.
        var tRootX = 0f; var tRootZ = 0f; var tRootYaw = 0f
        when (act) {
            Act.POKE -> {
                val p = sin((u / actDur).coerceIn(0f, 1f) * PI.toFloat())
                tRootZ = 0.34f * p
            }
            Act.HIDE -> {
                when {
                    u < 1.85f -> { tRootX = hideSide * 0.56f; tRootYaw = -hideSide * 22f }
                    u < 3.45f -> { tRootX = -hideSide * 0.54f; tRootYaw = hideSide * 20f }
                    else -> { tRootX = 0f; tRootYaw = 0f }
                }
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
                Act.TALK, Act.POKE, Act.WAVE -> { gazeTargetX = (Random.nextFloat() - 0.5f) * 3.5f; gazeTargetY = 0f; gazeTimer = 1.4f + Random.nextFloat() }
                Act.THINK -> { gazeTargetX = 6.0f; gazeTargetY = -4.0f; gazeTimer = 1.7f }
                Act.HIDE -> { gazeTargetX = -hideSide * 7.5f; gazeTargetY = 0f; gazeTimer = 0.9f }
                Act.SHY -> { gazeTargetX = -5.5f; gazeTargetY = 3.0f; gazeTimer = 1.6f }
                else -> { gazeTargetX = (Random.nextFloat() - 0.45f) * 6.5f; gazeTargetY = (Random.nextFloat() - 0.5f) * 2.5f; gazeTimer = 1.9f + Random.nextFloat() * 2.3f }
            }
        }
        val gk = 1f - exp(-dt * 7.5f)
        gazeX += (gazeTargetX - gazeX) * gk
        gazeY += (gazeTargetY - gazeY) * gk

        // Secondary inertia for hair & skirt (driven by head tilt velocity + hip vertical bounce).
        val headTilt = curEul[5 * 3 + 2]
        val headYaw = curEul[5 * 3 + 1]
        val hTiltVel = ((headTilt - headTiltPrev) / dt).coerceIn(-120f, 120f)
        val hYawVel = ((headYaw - headYawPrev) / dt).coerceIn(-160f, 160f)
        headTiltPrev = headTilt; headYawPrev = headYaw
        hairVelZ += (60f * (-hTiltVel * 0.04f - dragNorm * 5f - hairAngZ) - 9.5f * hairVelZ) * dt
        hairAngZ = (hairAngZ + hairVelZ * dt).coerceIn(-9f, 9f)
        hairVelX += (60f * (-hYawVel * 0.02f - hairAngX) - 9.5f * hairVelX) * dt
        hairAngX = (hairAngX + hairVelX * dt).coerceIn(-6f, 6f)

        val hipVelY = ((curHipY - prevHipY) / dt).coerceIn(-2.0f, 2.0f)
        prevHipY = curHipY
        val targetFlare = (abs(hipVelY) * 8f + (if (act == Act.HIDE) 9f else 0f) + (if (act == Act.SURPRISED) 7f else 0f) + abs(dragNorm) * 6f).coerceIn(0f, 14f)
        skirtVel += (80f * (targetFlare - skirtFlare) - 10f * skirtVel) * dt
        skirtFlare = (skirtFlare + skirtVel * dt).coerceIn(-2f, 16f)

        // Build per-bone desired world delta map for the 18 core bones.
        boneTargets.clear()
        for (i in coreNames.indices) {
            val bi = coreBoneIdx[i]
            if (bi >= 0) {
                quatEuler(curEul[i * 3], curEul[i * 3 + 1], curEul[i * 3 + 2], coreQuats[i])
                boneTargets[bi] = coreQuats[i]
            }
        }

        // Compute flowing 9-bone shark tail wave!
        val tailFreq = 2.0f + (if (talking) 1.5f else 0f) + (if (act == Act.HAPPY || act == Act.WAVE) 1.6f else 0f) + (if (act == Act.POKE) 1.2f else 0f) + happyPulse * 4.5f
        val tailWaveAmp = 4.2f + (if (talking) 2.5f else 0f) + (if (act == Act.HAPPY) 4.0f else 0f) + happyPulse * 5.0f
        var prevTailQ = floatArrayOf(0f, 0f, 0f, 1f)
        for (i in tailIndices.indices) {
            val tn = tailIndices[i]
            if (tn < 0) continue
            val wave = sin(t * tailFreq - i * 0.48f) * tailWaveAmp
            val segY = curTailY * (0.28f + 0.14f * i) + curTailCurl * sin(i * 0.55f) + wave + dragLagY * (0.18f + 0.08f * i)
            val segX = curTailX * (0.20f + 0.08f * i) + cos(t * tailFreq * 0.5f - i * 0.35f) * 1.4f
            quatEuler(segX, segY, 0f, tmpQ1)
            quatMul(tmpQ1, prevTailQ, tailQuats[i])
            quatNorm(tailQuats[i])
            prevTailQ = tailQuats[i]
            boneTargets[tn] = tailQuats[i]
        }

        // Auto-grounding: compute lowest foot Y in current pose so shoes never float/clip!
        val lFootY = evalFootY(lThighIdx, lCalfIdx, lFootIdx)
        val rFootY = evalFootY(rThighIdx, rCalfIdx, rFootIdx)
        val autoShiftY = (restMinFootY - min(lFootY, rFootY)) + tapBounce * 0.045f
        val worldHipOffX = curHipX
        val worldHipOffY = curHipY + autoShiftY
        val worldHipOffZ = curHipZ

        // Helperbone interpolated deltas (eliminates cuff/wrist twisting).
        val lArmD = boneTargets[coreBoneIdx[12]]
        val lForeD = boneTargets[coreBoneIdx[13]]
        val lHandD = boneTargets[coreBoneIdx[14]]
        val rArmD = boneTargets[coreBoneIdx[15]]
        val rForeD = boneTargets[coreBoneIdx[16]]
        val rHandD = boneTargets[coreBoneIdx[17]]

        // Solve all 186 bones top-down and push local transforms in one atomic Filament transaction!
        val tm = engine.transformManager
        val breeze = sin(t * 1.65f) * 1.4f
        tm.openLocalTransformTransaction()
        for (i in bones.indices) {
            val b = bones[i]
            val pIdx = b.parentIdx
            val pWQ = if (pIdx < 0) baseWQ else curWQ[pIdx]
            val pDelta = if (pIdx < 0) ID_Q else curDelta[pIdx]

            val tgt = boneTargets[i]
            val useDelta: FloatArray
            var extraLocalZDeg = 0f
            when {
                tgt != null -> useDelta = tgt
                b.kind == Kind.HELPER_FOREARM_L && lArmD != null && lForeD != null -> {
                    nlerp(lArmD, lForeD, 0.5f, tmpQ3); useDelta = tmpQ3
                }
                b.kind == Kind.HELPER_FOREARM_R && rArmD != null && rForeD != null -> {
                    nlerp(rArmD, rForeD, 0.5f, tmpQ3); useDelta = tmpQ3
                }
                b.kind == Kind.HELPER_HAND_L && lForeD != null && lHandD != null -> {
                    nlerp(lForeD, lHandD, 0.5f, tmpQ3); useDelta = tmpQ3
                }
                b.kind == Kind.HELPER_HAND_R && rForeD != null && rHandD != null -> {
                    nlerp(rForeD, rHandD, 0.5f, tmpQ3); useDelta = tmpQ3
                }
                b.kind == Kind.EYE_L || b.kind == Kind.EYE_R -> {
                    quatEuler(gazeY, gazeX, 0f, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.HAIR -> {
                    val w = 0.22f + 0.14f * b.chainDepth
                    quatEuler((hairAngX + cos(t * 1.4f + b.chainDepth) * 0.8f) * w, 0f, (hairAngZ + breeze * 0.7f) * w, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.STRING -> {
                    val w = 0.18f + 0.14f * b.chainDepth
                    quatEuler(sin(t * 1.9f - b.chainDepth * 0.4f) * 1.6f * w, 0f, (dragLagZ * 0.6f + breeze) * w, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.SKIRT -> {
                    val w = 0.20f + 0.10f * b.chainDepth
                    val flareRad = skirtFlare * w
                    // Outward flare rotates skirt away from Pelvis XZ axis.
                    val rx = flareRad * b.skirtSignZ + sin(t * 1.2f + i * 0.2f) * 0.55f * w
                    val rz = -flareRad * b.skirtSignX
                    quatEuler(rx, 0f, rz, tmpQ1)
                    quatMul(pDelta, tmpQ1, tmpQ3)
                    useDelta = tmpQ3
                }
                b.kind == Kind.FINGER_L -> {
                    useDelta = pDelta
                    extraLocalZDeg = -curFingerCurlL
                }
                b.kind == Kind.FINGER_R -> {
                    useDelta = pDelta
                    // Straighten right index finger slightly during POKE!
                    extraLocalZDeg = if (act == Act.POKE && b.name.contains("Finger1")) -4f else -curFingerCurlR
                }
                else -> useDelta = pDelta
            }

            if (tgt != null || b.kind != Kind.NORMAL || pIdx < 0 || !isIdentity(pDelta)) {
                curDelta[i][0] = useDelta[0]; curDelta[i][1] = useDelta[1]
                curDelta[i][2] = useDelta[2]; curDelta[i][3] = useDelta[3]
                quatMul(useDelta, b.restWQ, curWQ[i])
                quatNorm(curWQ[i])

                quatConj(pWQ, tmpQ1)
                quatMul(tmpQ1, curWQ[i], tmpQ2)
                quatNorm(tmpQ2)
                if (extraLocalZDeg != 0f) {
                    // Compound curl in finger local space directly on restLQ (avoids canceling parent curl).
                    val half = Math.toRadians(extraLocalZDeg.toDouble()).toFloat() * 0.5f
                    tmpQ1[0] = 0f; tmpQ1[1] = 0f; tmpQ1[2] = sin(half); tmpQ1[3] = cos(half)
                    quatMul(b.restLQ, tmpQ1, tmpQ3)
                    quatNorm(tmpQ3)
                    quatMul(pWQ, tmpQ3, curWQ[i])
                    quatNorm(curWQ[i])
                    composeMat(tmpQ3, b.restT[0], b.restT[1], b.restT[2], b.restS, tmpM)
                } else {
                    var tx = b.restT[0]; var ty = b.restT[1]; var tz = b.restT[2]
                    if (i == pelvisIdx) {
                        tmpV1[0] = worldHipOffX / baseScale
                        tmpV1[1] = worldHipOffY / baseScale
                        tmpV1[2] = worldHipOffZ / baseScale
                        quatConj(baseWQ, tmpQ1)
                        quatRot(tmpQ1, tmpV1, tmpV2)
                        tx += tmpV2[0]; ty += tmpV2[1]; tz += tmpV2[2]
                    }
                    composeMat(tmpQ2, tx, ty, tz, b.restS, tmpM)
                }
                tm.setTransform(tm.getInstance(b.entity), tmpM)
            } else {
                curDelta[i][0] = 0f; curDelta[i][1] = 0f; curDelta[i][2] = 0f; curDelta[i][3] = 1f
                curWQ[i][0] = b.restWQ[0]; curWQ[i][1] = b.restWQ[1]
                curWQ[i][2] = b.restWQ[2]; curWQ[i][3] = b.restWQ[3]
            }
        }
        tm.commitLocalTransformTransaction()
    }

    /** Fast 4-bone world Y evaluation for lowest-foot auto-grounding. */
    private fun evalFootY(thighI: Int, calfI: Int, footI: Int): Float {
        if (pelvisIdx < 0 || thighI < 0 || calfI < 0 || footI < 0) return restMinFootY
        val pel = bones[pelvisIdx]
        val pelDelta = boneTargets[pelvisIdx] ?: ID_Q
        footTmpP[0] = baseWP[0]; footTmpP[1] = baseWP[1]; footTmpP[2] = baseWP[2]
        // Pelvis world pos with rest offset (hipOffset applied outside)
        tmpV1[0] = pel.restT[0] * baseScale; tmpV1[1] = pel.restT[1] * baseScale; tmpV1[2] = pel.restT[2] * baseScale
        quatRot(baseWQ, tmpV1, tmpV2)
        footTmpP[0] += tmpV2[0]; footTmpP[1] += tmpV2[1]; footTmpP[2] += tmpV2[2]
        quatMul(pelDelta, pel.restWQ, footTmpQ); quatNorm(footTmpQ)

        val chain = intArrayOf(thighI, calfI, footI)
        for (idx in chain) {
            val b = bones[idx]
            tmpV1[0] = b.restT[0] * baseScale; tmpV1[1] = b.restT[1] * baseScale; tmpV1[2] = b.restT[2] * baseScale
            quatRot(footTmpQ, tmpV1, tmpV2)
            footTmpP[0] += tmpV2[0]; footTmpP[1] += tmpV2[1]; footTmpP[2] += tmpV2[2]
            val d = boneTargets[idx] ?: ID_Q
            quatMul(d, b.restWQ, footTmpQ); quatNorm(footTmpQ)
        }
        return footTmpP[1]
    }

    private fun set(name: String, rx: Float, ry: Float, rz: Float) {
        val i = coreMap[name] ?: return
        targetEul[i * 3] = rx; targetEul[i * 3 + 1] = ry; targetEul[i * 3 + 2] = rz
    }

    private fun add(name: String, rx: Float, ry: Float, rz: Float) {
        val i = coreMap[name] ?: return
        targetEul[i * 3] += rx; targetEul[i * 3 + 1] += ry; targetEul[i * 3 + 2] += rz
    }

    /** Exact pose definitions visually verified against Ellen Joe ZZZ reference video. */
    private fun applyActPoseTargets(a: Act, t: Float, u: Float, speak: Float) {
        when (a) {
            Act.IDLE -> {
                val sw = sin(t * 0.72f)
                set("pelvis", 0f, -8f, -4f + sw * 1.4f)
                set("spine", 2f, 2f, 2f - sw * 0.6f); set("spine1", 1f, 2f, 2f); set("spine2", 0f, 3f, 2f)
                set("neck", -2f, 3f, -3f); set("head", 2f, 5f, -6f + sin(t * 0.6f) * 2f)
                set("lthigh", 4f, 6f, 4f); set("lcalf", 8f, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", -8f, -10f, -2f); set("rcalf", 14f, -10f, 0f); set("rfoot", 0f, -10f, 0f)
                set("larm", -2f + sw * 2f, 0f, -34f); set("lfore", -16f, -10f, -28f); set("lhand", -8f, -10f, -22f)
                set("rarm", 2f - sw * 2f, 0f, 34f); set("rfore", -16f, 10f, 28f); set("rhand", -8f, 10f, 22f)
                targetHipX = 0.02f; targetTailY = 8f; targetTailX = 6f; targetTailCurl = 16f
                targetFingerCurlL = 12f; targetFingerCurlR = 12f
            }
            Act.ARMS_CROSS -> {
                // ZZZ Idle (city / story): cool folded arms across waist/chest + subtle bored head tilt.
                set("pelvis", 0f, -10f, -4f)
                set("spine", 2f, 4f, 2f); set("spine1", 2f, 4f, 2f); set("spine2", 2f, 6f, 2f)
                set("neck", -2f, 3f, -2f); set("head", 5f, 5f + sin(t * 0.65f) * 2f, -6f)
                set("lthigh", 2f, 8f, 5f); set("lcalf", 5f, 8f, 0f); set("lfoot", 0f, 8f, 0f)
                set("rthigh", -10f, -12f, -3f); set("rcalf", 18f, -12f, 0f); set("rfoot", 0f, -12f, 0f)
                set("larm", -42f, -16f, -24f); set("lfore", -86f, -72f, -28f); set("lhand", -82f, -76f, -22f)
                set("rarm", -46f, 20f, 26f); set("rfore", -80f, 72f, 26f); set("rhand", -76f, 76f, 20f)
                targetHipX = 0.025f; targetTailY = 14f; targetTailX = 8f; targetTailCurl = 24f
                targetFingerCurlL = 22f; targetFingerCurlR = 22f
            }
            Act.HIPS -> {
                // Confident / playful hands-on-hips (ZZZ Story Angry/Sassy).
                val bob = sin(t * 1.4f) * 1.5f
                set("pelvis", 4f, 6f, 4f + bob * 0.6f)
                set("spine", -4f, -3f, -2f); set("spine1", -4f, -2f, -2f); set("spine2", -3f, -2f, -2f)
                set("neck", 3f, -2f, 2f); set("head", 8f, -4f, 4f + bob)
                set("lthigh", 2f, 8f, 7f); set("lcalf", 4f, 8f, 0f); set("lfoot", 0f, 8f, 0f)
                set("rthigh", -5f, -10f, -6f); set("rcalf", 10f, -10f, 0f); set("rfoot", 0f, -10f, 0f)
                set("larm", 6f, -15f, 2f); set("lfore", -55f, -70f, -65f); set("lhand", -40f, -60f, -45f)
                set("rarm", 6f, 15f, -2f); set("rfore", -55f, 70f, 65f); set("rhand", -40f, 60f, 45f)
                targetHipX = -0.025f; targetTailY = -16f; targetTailX = 10f; targetTailCurl = -12f
                targetFingerCurlL = 32f; targetFingerCurlR = 32f
            }
            Act.SHY -> {
                // ZZZ Story Shy: bashful hand near cheek/collar, tucked shoulders.
                set("pelvis", 3f, 12f, 3f)
                set("spine", 4f, -4f, -3f); set("spine1", 4f, -4f, -3f); set("spine2", 3f, -5f, -2f)
                set("neck", 2f, -5f, -4f); set("head", 8f, -8f + sin(t * 1.1f) * 2f, -10f)
                set("lthigh", -6f, -8f, -5f); set("lcalf", 14f, -8f, 0f); set("lfoot", 0f, -8f, 0f)
                set("rthigh", 4f, 10f, 5f); set("rcalf", 8f, 10f, 0f); set("rfoot", 0f, 10f, 0f)
                set("larm", -30f, -18f, -26f); set("lfore", -82f, -70f, -28f); set("lhand", -76f, -68f, -22f)
                set("rarm", -60f, 20f, 22f); set("rfore", -142f + sin(t * 2.2f) * 3f, 20f, 16f); set("rhand", -128f, 12f, 8f)
                targetHipX = -0.02f; targetTailY = -12f; targetTailX = 6f; targetTailCurl = 20f
                targetFingerCurlL = 20f; targetFingerCurlR = 10f
            }
            Act.THINK -> {
                // ZZZ Story Thinking: chin-resting hand, head tilted up-right curiously.
                set("pelvis", 0f, -8f, -4f)
                set("spine", 2f, 3f, 2f); set("spine1", 2f, 4f, 2f); set("spine2", 2f, 5f, 2f)
                set("neck", -2f, 3f, 4f); set("head", -8f, 8f, 12f + sin(t * 1.5f) * 2f)
                set("lthigh", 2f, 6f, 4f); set("lcalf", 6f, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", -7f, -10f, -3f); set("rcalf", 14f, -10f, 0f); set("rfoot", 0f, -10f, 0f)
                set("larm", -36f, -20f, -24f); set("lfore", -86f, -74f, -26f); set("lhand", -82f, -72f, -18f)
                set("rarm", -58f, 20f, 22f); set("rfore", -145f, 22f, 16f); set("rhand", -132f, 16f, 10f)
                targetHipX = 0.02f; targetTailY = 12f; targetTailX = 7f; targetTailCurl = 20f
                targetFingerCurlL = 22f; targetFingerCurlR = 18f
            }
            Act.HAPPY -> {
                // ZZZ Story Happy: joyful bounce with open raised arms & energetic shark tail!
                val hop = abs(sin(u * 4.4f)) * 0.045f
                val armBob = sin(u * 4.4f) * 6f
                set("pelvis", -3f, 0f, 2f)
                set("spine", -3f, 0f, -2f); set("spine1", -3f, 0f, -2f); set("spine2", -4f, 0f, -2f)
                set("neck", -2f, 0f, 3f); set("head", -6f, 4f, -8f + sin(u * 2.2f) * 3f)
                set("lthigh", -10f, 6f, 5f); set("lcalf", 20f, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", -4f, -6f, -5f); set("rcalf", 10f, -6f, 0f); set("rfoot", 0f, -6f, 0f)
                set("larm", -24f, -10f, -20f + armBob); set("lfore", -98f, -18f, -24f); set("lhand", -96f, -12f, -20f)
                set("rarm", -24f, 10f, 20f - armBob); set("rfore", -98f, 18f, 24f); set("rhand", -96f, 12f, 20f)
                targetHipY = hop; targetTailY = 14f; targetTailX = 11f; targetTailCurl = 24f
                targetFingerCurlL = 6f; targetFingerCurlR = 6f
            }
            Act.SURPRISED -> {
                // ZZZ Story Surprised: startled recoil, arms popped up & shark tail shoots UP!
                val recoil = exp(-u * 2.2f)
                set("pelvis", -6f, 0f, 0f)
                set("spine", -8f, 0f, 0f); set("spine1", -8f, 0f, 0f); set("spine2", -8f, 0f, 0f)
                set("neck", -4f, 0f, 0f); set("head", -10f, 0f, 3f)
                set("lthigh", -14f, 10f, 6f); set("lcalf", 28f, 10f, 0f); set("lfoot", 0f, 10f, 0f)
                set("rthigh", -14f, -10f, -6f); set("rcalf", 28f, -10f, 0f); set("rfoot", 0f, -10f, 0f)
                set("larm", -34f, 8f, 10f); set("lfore", -118f, -18f, -22f); set("lhand", -106f, -14f, -16f)
                set("rarm", -34f, -8f, -10f); set("rfore", -118f, 18f, 22f); set("rhand", -106f, 14f, 16f)
                targetHipY = recoil * 0.055f; targetTailY = 0f; targetTailX = 16f; targetTailCurl = 6f
                targetFingerCurlL = 4f; targetFingerCurlR = 4f
            }
            Act.WAVE -> {
                // Warm right-hand waving greeting.
                val wv = sin(u * 10.5f) * 16f
                set("pelvis", 0f, -6f, -4f)
                set("spine", 0f, 3f, 2f); set("spine1", -2f, 4f, 2f); set("spine2", -2f, 6f, 2f)
                set("neck", -2f, 2f, -4f); set("head", -4f, 4f, -8f + sin(u * 5.2f) * 2.5f)
                set("lthigh", 2f, 6f, 4f); set("lcalf", 6f, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", -6f, -10f, -3f); set("rcalf", 12f, -10f, 0f); set("rfoot", 0f, -10f, 0f)
                set("larm", -2f, 0f, -34f); set("lfore", -18f, -10f, -26f); set("lhand", -8f, -10f, -20f)
                set("rarm", -22f, -10f, -62f); set("rfore", -18f, -10f, -138f + wv); set("rhand", -15f, -5f, -148f + wv * 1.15f)
                targetHipX = 0.02f; targetTailY = 12f; targetTailX = 9f; targetTailCurl = 20f
                targetFingerCurlL = 12f; targetFingerCurlR = 4f
            }
            Act.POKE -> {
                // Playful "chọc người dùng": leans forward & pokes straight at the screen 3 times!
                val thrust = if (u in 0.45f..2.8f) abs(sin((u - 0.45f) * 4.4f)) else 0f
                set("pelvis", 6f, -10f, -3f)
                set("spine", 8f + thrust * 3f, 4f, 2f); set("spine1", 6f, 5f, 2f); set("spine2", 6f, 8f, 2f)
                set("neck", -6f, -4f, -3f); set("head", -12f, -6f, -8f + thrust * 3f)
                set("lthigh", -6f, 6f, 5f); set("lcalf", 14f, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", 4f, -8f, -4f); set("rcalf", 10f, -8f, 0f); set("rfoot", 0f, -8f, 0f)
                set("larm", 6f, -15f, 2f); set("lfore", -55f, -70f, -65f); set("lhand", -40f, -60f, -45f)
                set("rarm", -72f - thrust * 10f, 14f, 22f); set("rfore", -90f - thrust * 5f, 6f, 18f); set("rhand", -88f, 0f, 12f)
                targetHipX = 0.02f; targetTailY = 13f; targetTailX = 9f; targetTailCurl = 20f
                targetFingerCurlL = 32f; targetFingerCurlR = 38f
            }
            Act.STRETCH -> {
                // Sleepy Ellen Joe overhead full-body stretch & sigh!
                val s = sin((u / actDur).coerceIn(0f, 1f) * PI.toFloat())
                val a = s.coerceIn(0f, 1f)
                set("pelvis", 0f, 0f, 0f)
                set("spine", -8f * a, 0f, 0f); set("spine1", -10f * a, 0f, 0f); set("spine2", -10f * a, 0f, 0f)
                set("neck", -8f * a, 0f, 0f); set("head", -14f * a, 4f * a, 4f * a)
                set("lthigh", 0f, 6f, 4f); set("lcalf", 4f, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", -2f, -6f, -4f); set("rcalf", 6f, -6f, 0f); set("rfoot", 0f, -6f, 0f)
                set("larm", -26f * a - 2f * (1 - a), 0f, 108f * a - 34f * (1 - a))
                set("lfore", -18f * a - 16f * (1 - a), -10f * (1 - a), 128f * a - 28f * (1 - a))
                set("lhand", -12f * a - 8f * (1 - a), -10f * (1 - a), 136f * a - 22f * (1 - a))
                set("rarm", -26f * a + 2f * (1 - a), 0f, -108f * a + 34f * (1 - a))
                set("rfore", -18f * a - 16f * (1 - a), 10f * (1 - a), -128f * a + 28f * (1 - a))
                set("rhand", -12f * a - 8f * (1 - a), 10f * (1 - a), -136f * a + 22f * (1 - a))
                targetTailY = 0f; targetTailX = 10f * a + 5f * (1 - a); targetTailCurl = 22f
                targetFingerCurlL = 6f; targetFingerCurlR = 6f
            }
            Act.HIDE -> {
                // Playful "trốn tìm": crouches, slides to edge peeking back, switches side, pops home!
                val side = if (u < 1.85f) hideSide else if (u < 3.45f) -hideSide else 0f
                val crouch = if (u < 3.45f) 1f else 0f
                set("pelvis", 8f * crouch, -8f * side, -3f * side)
                set("spine", 6f * crouch, 4f * side, 3f * side); set("spine1", 5f * crouch, 4f * side, 3f * side); set("spine2", 4f * crouch, 5f * side, 3f * side)
                set("neck", -2f * crouch, 4f * side, -5f * side); set("head", -4f * crouch, 6f * side, -8f * side)
                set("lthigh", -24f * crouch, 6f, 4f); set("lcalf", 48f * crouch, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", -24f * crouch, -6f, -4f); set("rcalf", 48f * crouch, -6f, 0f); set("rfoot", 0f, -6f, 0f)
                set("larm", -60f, -18f, -22f); set("lfore", -142f, -18f, -14f); set("lhand", -132f, -10f, -6f)
                set("rarm", -60f, 18f, 22f); set("rfore", -142f, 18f, 14f); set("rhand", -132f, 10f, 6f)
                targetTailY = 16f * (if (side == 0f) 1f else side); targetTailX = 8f; targetTailCurl = 24f
                targetFingerCurlL = 6f; targetFingerCurlR = 6f
            }
            Act.LOOK_BACK -> {
                // Over-the-shoulder glance showing off Ellen Joe's graffiti shark tail & ribbons!
                set("pelvis", 0f, -152f, 0f)
                set("spine", 0f, 14f, -3f); set("spine1", 0f, 22f, -3f); set("spine2", 0f, 28f, -3f)
                set("neck", 0f, 34f, 2f); set("head", 4f, 54f + sin(t * 1.1f) * 3f, 6f)
                set("lthigh", -6f, 8f, 4f); set("lcalf", 14f, 8f, 0f); set("lfoot", 0f, 8f, 0f)
                set("rthigh", 4f, -8f, -4f); set("rcalf", 6f, -8f, 0f); set("rfoot", 0f, -8f, 0f)
                set("larm", -2f, 0f, -34f); set("lfore", -18f, -10f, -26f); set("lhand", -8f, -10f, -20f)
                set("rarm", 6f, 15f, -2f); set("rfore", -55f, 70f, 65f); set("rhand", -40f, 60f, 45f)
                targetTailY = 12f; targetTailX = 8f; targetTailCurl = 22f
                targetFingerCurlL = 12f; targetFingerCurlR = 30f
            }
            Act.TALK -> {
                // Expressive conversational speaking gestures alternating smoothly between hands.
                val g = 0.5f + 0.5f * sin(t * 2.8f)
                val nod = sin(t * 4.6f) * 3.5f * speak
                set("pelvis", 0f, -6f, -3f)
                set("spine", 3f, 3f * (g - 0.5f), 2f); set("spine1", 2f, 3f * (g - 0.5f), 1f); set("spine2", 2f, 4f * (g - 0.5f), 1f)
                set("neck", -1f + nod * 0.4f, sin(t * 1.9f) * 4f, -2f); set("head", nod, sin(t * 1.9f) * 5f, sin(t * 2.5f) * 3.5f)
                set("lthigh", 2f, 6f, 4f); set("lcalf", 6f, 6f, 0f); set("lfoot", 0f, 6f, 0f)
                set("rthigh", -6f, -10f, -3f); set("rcalf", 12f, -10f, 0f); set("rfoot", 0f, -10f, 0f)
                // Left hand gestures up when g -> 1, right hand gestures up when g -> 0.
                set("larm", -28f * g - 2f * (1 - g), -14f * g, -22f * g - 34f * (1 - g))
                set("lfore", -88f * g - 16f * (1 - g), -22f * g - 10f * (1 - g), -24f * g - 28f * (1 - g))
                set("lhand", -84f * g - 8f * (1 - g), -16f * g - 10f * (1 - g), -18f * g - 22f * (1 - g))
                set("rarm", -28f * (1 - g) + 2f * g, 14f * (1 - g), 22f * (1 - g) + 34f * g)
                set("rfore", -88f * (1 - g) - 16f * g, 22f * (1 - g) + 10f * g, 24f * (1 - g) + 28f * g)
                set("rhand", -84f * (1 - g) - 8f * g, 16f * (1 - g) + 10f * g, 18f * (1 - g) + 22f * g)
                targetHipX = 0.015f; targetTailY = 10f; targetTailX = 8f; targetTailCurl = 20f
                targetFingerCurlL = 8f; targetFingerCurlR = 8f
            }
        }
    }

    companion object {
        private val ID_Q = floatArrayOf(0f, 0f, 0f, 1f)
        private const val DEG2RAD = (PI / 180.0).toFloat()

        private fun colLen(m: FloatArray, col: Int): Float {
            val o = col * 4
            return sqrt(m[o] * m[o] + m[o + 1] * m[o + 1] + m[o + 2] * m[o + 2])
        }

        private fun isIdentity(q: FloatArray): Boolean =
            abs(q[0]) < 1e-4f && abs(q[1]) < 1e-4f && abs(q[2]) < 1e-4f && abs(abs(q[3]) - 1f) < 1e-4f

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

        /** q = qY(ry) * qX(rx) * qZ(rz) matching the Python render verifier. */
        private fun quatEuler(rxDeg: Float, ryDeg: Float, rzDeg: Float, out: FloatArray) {
            val hx = rxDeg * DEG2RAD * 0.5f
            val hy = ryDeg * DEG2RAD * 0.5f
            val hz = rzDeg * DEG2RAD * 0.5f
            val sx = sin(hx); val cx = cos(hx)
            val sy = sin(hy); val cy = cos(hy)
            val sz = sin(hz); val cz = cos(hz)
            // qY * qX
            val yx = cy * sx; val yy = sy * cx; val yz = -sy * sx; val yw = cy * cx
            // (qY * qX) * qZ
            out[0] = yx * cz + yy * sz
            out[1] = yy * cz - yx * sz
            out[2] = yw * sz + yz * cz
            out[3] = yw * cz - yz * sz
            quatNorm(out)
        }

        private fun nlerp(a: FloatArray, b: FloatArray, f: Float, out: FloatArray) {
            val dot = a[0] * b[0] + a[1] * b[1] + a[2] * b[2] + a[3] * b[3]
            val s = if (dot < 0f) -f else f
            val o = 1f - f
            out[0] = a[0] * o + b[0] * s
            out[1] = a[1] * o + b[1] * s
            out[2] = a[2] * o + b[2] * s
            out[3] = a[3] * o + b[3] * s
            quatNorm(out)
        }

        private fun matToQuat(m: FloatArray, out: FloatArray) {
            val l0 = colLen(m, 0).coerceAtLeast(1e-7f)
            val l1 = colLen(m, 1).coerceAtLeast(1e-7f)
            val l2 = colLen(m, 2).coerceAtLeast(1e-7f)
            val c00 = m[0] / l0; val c01 = m[1] / l0; val c02 = m[2] / l0
            val c10 = m[4] / l1; val c11 = m[5] / l1; val c12 = m[6] / l1
            val c20 = m[8] / l2; val c21 = m[9] / l2; val c22 = m[10] / l2
            val tr = c00 + c11 + c22
            if (tr > 0f) {
                val s = sqrt(tr + 1f) * 2f
                out[0] = (c12 - c21) / s; out[1] = (c20 - c02) / s; out[2] = (c01 - c10) / s; out[3] = 0.25f * s
            } else if (c00 > c11 && c00 > c22) {
                val s = sqrt(1f + c00 - c11 - c22) * 2f
                out[0] = 0.25f * s; out[1] = (c10 + c01) / s; out[2] = (c20 + c02) / s; out[3] = (c12 - c21) / s
            } else if (c11 > c22) {
                val s = sqrt(1f + c11 - c00 - c22) * 2f
                out[0] = (c10 + c01) / s; out[1] = 0.25f * s; out[2] = (c21 + c12) / s; out[3] = (c20 - c02) / s
            } else {
                val s = sqrt(1f + c22 - c00 - c11) * 2f
                out[0] = (c20 + c02) / s; out[1] = (c21 + c12) / s; out[2] = 0.25f * s; out[3] = (c01 - c10) / s
            }
            quatNorm(out)
        }

        private fun composeMat(q: FloatArray, tx: Float, ty: Float, tz: Float, s: FloatArray, out: FloatArray) {
            val x = q[0]; val y = q[1]; val z = q[2]; val w = q[3]
            val sx = s[0]; val sy = s[1]; val sz = s[2]
            out[0] = (1f - 2f * (y * y + z * z)) * sx
            out[1] = 2f * (x * y + z * w) * sx
            out[2] = 2f * (x * z - y * w) * sx
            out[3] = 0f
            out[4] = 2f * (x * y - z * w) * sy
            out[5] = (1f - 2f * (x * x + z * z)) * sy
            out[6] = 2f * (y * z + x * w) * sy
            out[7] = 0f
            out[8] = 2f * (x * z + y * w) * sz
            out[9] = 2f * (y * z - x * w) * sz
            out[10] = (1f - 2f * (x * x + y * y)) * sz
            out[11] = 0f
            out[12] = tx; out[13] = ty; out[14] = tz; out[15] = 1f
        }
    }
}
