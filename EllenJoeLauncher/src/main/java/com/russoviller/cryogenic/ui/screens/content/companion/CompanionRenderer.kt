package com.russoviller.cryogenic.ui.screens.content.companion

import android.content.Context
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.russoviller.cryogenic.assistant.HyokaLines
import com.russoviller.cryogenic.utils.logging.Logger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 3D stage for Ellen Joe (Filament, transparent background over the launcher wallpaper).
 *
 * Loads the normalized Ellen Joe PBR glTF model with 3-point studio lighting + spherical-harmonics
 * IBL ambient fill, drag-to-rotate inertia around her body axis, and smooth procedural idle,
 * speaking, and tap feedback when the GLB has no authored animation clips.
 */
/** Movimentos aleatórios de quando ela está parada. */
private val IDLE_EXTRAS = listOf("look_around", "idle_b", "idle_hand_l", "idle_hand_r", "count", "look_up")

class CompanionRenderer(private val context: Context) : Choreographer.FrameCallback {
    //tem que ser a primeira coisa da classe: os campos abaixo são criados antes do bloco init, e qualquer objeto do
    //Filament entre eles precisa da biblioteca nativa já aberta (sem isso o 3D inteiro não inicia)
    init { Filament.init(); Gltfio.init() }

    private val tag = "CompanionRenderer"
    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val camera: Camera
    private val cameraEntity: Int
    private val keyLight: Int
    private val fillLight: Int
    private val rimLight: Int
    private val indirectLight: IndirectLight?
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private var swapChain: SwapChain? = null
    private val materials: UbershaderProvider
    private val assetLoader: AssetLoader
    private val resourceLoader: ResourceLoader
    private var character: FilamentAsset? = null
    private var sofa: FilamentAsset? = null
    private val snow = CompanionSnow(context)
    /** Quando ela começou a se levantar (-1 = ainda sentada). */
    private var standAt = -1f
    private val choreographer = Choreographer.getInstance()
    private var startNanos = 0L
    private var lastNanos = 0L
    private var running = false
    private var drawn = 0

    /** Chamado se o motor 3D falhar em algum aparelho (a tela mostra o retrato 2D em vez de ficar preta). */
    @Volatile var onFailed: (() -> Unit)? = null
    /** Chamado uma vez quando ela vai acenar (hora do "oi"). */
    @Volatile var onGreeting: (() -> Unit)? = null
    /** As duas falas do susto já estão prontas? Ela espera só um instantinho por elas. */
    @Volatile var introReady: () -> Boolean = { true }
    /** O aceno: 0 = a voz da apresentação ainda não está pronta, 1 = pode acenar, 2 = não acena mais (a pessoa já falou com ela). */
    @Volatile var hello: () -> Int = { 1 }
    /** A animação da apresentação de agora (null = o aceno de sempre), onde cada trecho dela começa na voz e quanto a voz dura. */
    @Volatile var helloScene: () -> String? = { null }
    @Volatile var helloBeats: () -> Pair<FloatArray, Float>? = { null }
    private var helloNow: CompanionHello? = null
    private var helloWarp: BeatWarp? = null
    private var helloSayAt = -1f
    /** A animação do susto de agora. */
    @Volatile var startleScene: () -> String = { "stand_up" }
    private var startle = CompanionStartle.SCENES.getValue("stand_up")
    /** Ficou sem acenar. */
    @Volatile var onHelloMissed: (() -> Unit)? = null
    /** de pé, esperando a voz da apresentação, até quando (-1 = não está) */
    private var helloUntil = -1f
    /** Levou o sustinho ("Eita!") e, logo depois, viu quem é ("Calmaê!"). */
    @Volatile var onStartled: (() -> Unit)? = null
    @Volatile var onSeen: (() -> Unit)? = null
    private var startledSaid = false
    private var seenSaid = false
    /** limite de quadros por segundo (0 = o que a tela aguentar) */
    @Volatile var maxFps = 0
    /** true enquanto a voz está falando. */
    @Volatile var talking = false
    /** true while the AI is generating an answer (triggers curious thinking animation). */
    @Volatile var thinking = false
    /** Triggers authentic Ellen Joe voice clips ("greet", "select", "confirm") synced to animations. */
    @Volatile var onVoiceEvent: ((String) -> Unit)? = null
    /** Boca vinda da voz: abertura (0..1) e formato (-1 "u/o" .. 1 "i/e"). */
    @Volatile var mouthShape: (FloatArray) -> Unit = { it.fill(0f) }
    /** Segundos de fala que ainda faltam (grande = ainda vem mais). */
    @Volatile var speechLeft: () -> Float = { 0f }
    /** Arrastar com o dedo gira a personagem livremente (360°, com embalo ao soltar). */
    private var yaw = 0f
    private var yawVel = 0f
    /** velocidade do giro que está aparecendo (suavizada), para a cabeça e o tronco atrasarem */
    private var yawShown = 0f
    private var yawStep = 0f
    private val pendingDrag = java.util.concurrent.atomic.AtomicReference(0f)
    @Volatile var dragging = false
    fun dragBy(dx: Float) { pendingDrag.getAndUpdate { it + dx } }
    private val poked = AtomicBoolean(false)
    /** toque na tela (pixels da view): o quadro decide se foi na cabeça, no corpo ou fora dela */
    private val pendingTap = java.util.concurrent.atomic.AtomicReference<FloatArray?>(null)
    fun tap(x: Float, y: Float) { pendingTap.set(floatArrayOf(x, y)) }
    /** tocaram na cabeça (pela frente) ou num pé: qual animação ela faz desta vez, e a hora em que a fala dela entra */
    @Volatile internal var touchScene: (HyokaLines.Spot) -> String = { "" }
    @Volatile var onTouchSaid: (() -> Unit)? = null
    /** a reação que está acontecendo (rosto e símbolo de raiva dela) */
    private var touchNow: CompanionTouch? = null
    /** de costas, para que lado ela virou o rosto (1 = a esquerda dela) */
    private var hairSide = 1
    private var touchSayAt = -1f
    private var lastJump = "jump_b"
    /** contando nos dedos: fala "1, 2, 3" */
    @Volatile var onCount: (() -> Unit)? = null
    /** quando a voz fala cada número de "1, 2, e 3!" (segundos no áudio) */
    @Volatile var countBeats: () -> FloatArray? = { null }
    private var countSayAt = -1f
    private var countWarp: BeatWarp? = null
    /** reação de uma fala: "look_around", "look_back" (olha o plano de fundo) ou "angry" (bravinha) */
    private val reactRequest = java.util.concurrent.atomic.AtomicReference<String?>(null)
    private var reaction: String? = null
    fun react(name: String) { if (name == "look_around") lookRequest.set(true) else reactRequest.set(name) }
    /** símbolo de raiva na testa: (x, y, tamanho em px, opacidade) na tela; null = escondido */
    val angerMark = androidx.compose.runtime.mutableStateOf<FloatArray?>(null)
    private var angerFrom = 0f
    private var angerUntil = -1f
    /** apontar pra pessoa durante a apresentação (segundos a partir de agora; NaN = nada pedido) */
    private val pointRequest = java.util.concurrent.atomic.AtomicReference<Float?>(null)
    fun pointIn(delaySec: Float) { pointRequest.set(delaySec) }
    private var pointAt = -1f
    /** duas mãos no peito durante a apresentação ("sou sua assistente pessoal") */
    private val heartRequest = java.util.concurrent.atomic.AtomicReference<Float?>(null)
    fun heartIn(delaySec: Float) { heartRequest.set(delaySec) }
    private var heartAt = -1f
    private var lastExtra = ""
    /** a partir de quando ela pode contar "1, 2, e 3!" de novo, e quando falou pela última vez */
    private var nextCount = 0f
    private var lastTalk = 0f
    /** olhos fechados (gostando do carinho), a boca continua seguindo a voz */
    private var eyesShutFrom = 0f
    private var eyesShutUntil = -1f
    private var vpW = 1
    private var vpH = 1
    private val hitBones = HashMap<String, Int>()

    // ---------------- animações ----------------
    private val anims = HashMap<String, Int>()
    private enum class Phase { SIT, STAND, WAVE, LIVE }
    private var phase = Phase.SIT
    private var phaseStart = 0f
    private var cur = -1
    private var curStart = 0f
    private var curLoop = false
    /** molas, inércia, troca de animação e física do cabelo/roupa */
    private var motion: CompanionMotion? = null
    private val motionScene = CompanionMotion.Scene()
    private var bones = IntArray(0)
    private var bonesParent = 0
    private var nextLook = 0f
    private var happyUntil = -1f
    private var happyFrom = 0f
    private var greeted = false

    // ---------------- rosto ----------------
    /** Uma malha de rosto por expressão: só a atual fica na cena (não depende de trocar textura). */
    private val faceEntities = HashMap<String, Int>()
    private var faceKey = ""
    private var nextBlink = 1.5f
    private var blinkEnd = 0f
    private var mouth = 0f
    private val voiceMouth = FloatArray(2)
    /** rosto animado em quadros contínuos (pálpebras e boca); se o aparelho não aceitar, fica o de malhas trocadas */
    private val face = CompanionFace(context)
    private var faceLive = false
    private var faceTried = false
    private var winkFrom = -1f
    private var winkUntil = -1f

    // ---------------- cena do botão (buscar, trazer, clicar) ----------------
    internal val errand = CompanionErrand()
    private val prop = CompanionButton(context)
    private val handL = FloatArray(16)
    private val handR = FloatArray(16)
    private val finger = FloatArray(16)
    private val fingertip = FloatArray(3)
    private val propM = FloatArray(16)
    private var errandClip = ""

    private var headEntity = 0

    companion object {
        /** tocar no corpo dela: um pulo de cada vez */
        private val JUMPS = listOf("jump", "jump_b")
        /** cada lugar com reação própria */
        private val TOUCHED = mapOf(CompanionHit.HEAD to HyokaLines.Spot.HEAD, CompanionHit.HEAD_BACK to HyokaLines.Spot.HAIR, CompanionHit.LEFT_FOOT to HyokaLines.Spot.LEFT_FOOT, CompanionHit.RIGHT_FOOT to HyokaLines.Spot.RIGHT_FOOT)
        /** quanto tempo ela fica distraída depois que a sala termina de clarear, e quanto mais ela espera a voz do susto */
        private const val DISTRACTED = 0.7f
        private const val STARTLED_WAIT = 0.6f
        /** já de pé, quanto ela espera a voz da apresentação para acenar junto com ela */
        private const val HELLO_WAIT = 10f
        /** na animação de levantar: quando ela solta o "Eita!", quando fala o "Calmaê!" e onde o levantar de verdade começa */
        private const val HUH_AT = 0.06f
        private const val SEEN_AT = 1.60f
        private const val RISE_AT = 1.89f
        /** Onde ela fica em pé (na frente do sofá), em metros. */
        private const val STAND_Z = 0.34f
        /** sacudida de cabeça depois do pulinho de levantar: olhos fechados nesse pedaço */
        private const val SHAKE_FROM = 2.32f
        private const val SHAKE_TO = 3.04f
        /** Depois do pouso o tecido da roupa já não encosta mais na poltrona. */
        private const val OFF_SOFA = 1.95f
        private val FACE_KEYS = listOf("e0m0", "e0m1", "e0m2", "e1m0", "e1m1", "e1m2", "happy")
    }

    init {
        engine = Engine.create()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)
        camera.setExposure(1f)
        view.scene = scene
        view.camera = camera
        // Three-point studio lighting + soft SH ambient IBL so PBR glTF materials render cleanly.
        // Intensities are calibrated for camera.setExposure(1f).
        indirectLight = runCatching {
            IndirectLight.Builder()
                .irradiance(
                    3,
                    floatArrayOf(
                        0.50f, 0.51f, 0.56f, // L00: soft neutral-cool ambient fill
                        0.12f, 0.12f, 0.14f, // L1-1: brighter from above
                        0.10f, 0.09f, 0.10f, // L10: gentle front fill
                        0.0f, 0.0f, 0.0f,    // L11
                        0.0f, 0.0f, 0.0f,    // L2-2
                        0.0f, 0.0f, 0.0f,    // L2-1
                        0.0f, 0.0f, 0.0f,    // L20
                        0.0f, 0.0f, 0.0f,    // L21
                        0.0f, 0.0f, 0.0f     // L22
                    )
                )
                .intensity(1.0f)
                .build(engine)
        }.onFailure { Logger.warning(tag, "IndirectLight unavailable", it) }.getOrNull()
        indirectLight?.let { scene.indirectLight = it }

        keyLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.97f, 0.95f)
            .intensity(1.75f)
            .direction(-0.35f, -0.50f, -0.78f)
            .castShadows(false)
            .build(engine, keyLight)
        scene.addEntity(keyLight)

        fillLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.84f, 0.90f, 1.0f)
            .intensity(0.75f)
            .direction(0.65f, -0.22f, -0.68f)
            .castShadows(false)
            .build(engine, fillLight)
        scene.addEntity(fillLight)

        rimLight = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.42f, 0.54f)
            .intensity(0.95f)
            .direction(0.25f, -0.35f, 0.90f)
            .castShadows(false)
            .build(engine, rimLight)
        scene.addEntity(rimLight)
        view.blendMode = View.BlendMode.TRANSLUCENT
        view.colorGrading = ColorGrading.Builder().toneMapper(ToneMapper.Linear()).build(engine)
        view.multiSampleAntiAliasingOptions = View.MultiSampleAntiAliasingOptions().apply { enabled = false }
        view.dithering = View.Dithering.NONE
        renderer.clearOptions = Renderer.ClearOptions().apply { clear = true; setClearColor(0.0, 0.0, 0.0, 0.0) }
        materials = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materials, EntityManager.get())
        resourceLoader = ResourceLoader(engine)
        uiHelper.isOpaque = false
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
            }
            override fun onDetachedFromSurface() {
                swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
                swapChain = null
            }
            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                vpW = max(1, width); vpH = max(1, height)
                camera.setProjection(28.0, width.toDouble() / max(1, height), 0.05, 50.0, Camera.Fov.VERTICAL)
            }
        }
    }

    fun attach(textureView: TextureView) {
        uiHelper.attachTo(textureView)
        if (character == null) {
            runCatching { load() }.onFailure {
                Logger.error(tag, "Failed to load 3D model", it)
                CompanionRoomFade.roomDrawn = true
                tell(onFailed)
                return
            }
        }
        start()
    }

    private fun readAsset(path: String): ByteBuffer? = runCatching {
        context.assets.open(path).use { input ->
            val bytes = input.readBytes()
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.flip() }
        }
    }.onFailure { Logger.warning(tag, "Missing asset $path", it) }.getOrNull()

    private fun loadGlb(path: String): FilamentAsset? {
        val buf = readAsset(path) ?: return null
        val asset = assetLoader.createAsset(buf) ?: return null
        resourceLoader.loadResources(asset)
        asset.releaseSourceData()
        scene.addEntities(asset.entities)
        return asset
    }

    private fun load() {
        // Load the normalized static (skinless) Ellen Joe model asset.
        val ch = loadGlb("companion/ellen_joe.glb") ?: error("ellen_joe.glb failed to load")
        character = ch
        ch.instance.animator.let { a ->
            for (i in 0 until a.animationCount) anims[a.getAnimationName(i)] = i
            Logger.info(tag, "Animations: ${anims.keys}")
        }
        // Only load legacy sofa/snow/face/prop assets when the model actually has animation clips.
        if (anims.isNotEmpty()) {
            face.prepare()
            snow.prepare()
            errand.paths = runCatching { CompanionErrand.Path.read(context.assets.open("companion/ellen_paths.txt").bufferedReader().use { it.readText() }) }.onFailure { Logger.warning(tag, "Paths not loaded", it) }.getOrDefault(emptyMap())
            sofa = loadGlb("companion/sofa.glb")
            sofa?.let { scene.removeEntities(it.entities) }
            snow.load(engine, sofa)
            prop.load(engine)
        }
        // Normalize model framing (Ellen Joe SFM glTF has different scale/origin than old model).
        runCatching { normalizeCharacter(ch) }.onFailure { Logger.warning(tag, "model normalize failed", it) }
        //rosto: uma malha por expressão; começa com olhos abertos e boca fechada
        FACE_KEYS.forEach { k -> ch.getFirstEntityByName("Face_$k").takeIf { it != 0 }?.let { faceEntities[k] = it } }
        faceEntities.forEach { (k, e) -> if (k != "e0m0") scene.remove(e) }
        faceKey = "e0m0"
        Logger.info(tag, "Face expressions: ${faceEntities.keys}")
        for (n in CompanionHit.BONES + listOf("Spine02", "RightIndex2", "LeftUpLeg", "RightUpLeg")) {
            ch.getFirstEntityByName(n).takeIf { it != 0 }?.let { hitBones[n] = it }
        }
        //o tamanho que o motor calcula para a malha com ossos não acompanha a pose: sem isso o corpo podia sumir
        //perto da borda da tela (quando ela sai andando)
        runCatching {
            val rm = engine.renderableManager
            (ch.entities + (sofa?.entities ?: IntArray(0))).forEach { e -> if (rm.hasComponent(e)) rm.setCulling(rm.getInstance(e), false) }
        }.onFailure { Logger.warning(tag, "culling setup failed", it) }
        val skinJoints = runCatching { if (ch.instance.skinCount > 0) ch.instance.getJointsAt(0) else IntArray(0) }.getOrDefault(IntArray(0))
        headEntity = ch.getFirstEntityByName("Head")
        motion = runCatching { buildMotion(ch, skinJoints) }.onFailure { Logger.warning(tag, "motion setup failed", it) }.getOrNull()
        // Set up Ellen Joe Cofe 186-joint full-body director (or fallback to 35-bone rig) when GLB has no clips.
        if (anims.isEmpty()) {
            val cofeOk = runCatching { ellenCofeDirector.setup(ch, engine) }
                .onFailure { Logger.warning(tag, "EllenPoseDirector setup failed", it) }
                .getOrDefault(false)
            if (cofeOk) {
                modelScale = 1f; modelTx = 0f; modelTy = 0f; modelTz = 0f
                hasIdleBase = true
                Logger.info(tag, "Ellen Joe Cofe 186-joint director active")
            } else {
                setupChatbotRig(ch)
                Logger.info(tag, "No animation clips found; chatbot procedural rig active=${rigReady}")
            }
            camera.lookAt(0.0, 0.94, 4.48, 0.0, 0.87, 0.0, 0.0, 1.0, 0.0)
            phase = Phase.LIVE
            phaseStart = 0f
            cur = -1
            staticGreetingAt = 0.7f
        } else {
            camera.lookAt(0.0, 0.98, 4.2, 0.0, 0.80, 0.25, 0.0, 1.0, 0.0)
        }
    }

    /**
     * Normalizes height and vertical grounding while preserving the model's body-axis X/Z pivot
     * so horizontal drag rotates Ellen Joe in place rather than orbiting around her shark tail.
     */
    private fun normalizeCharacter(ch: FilamentAsset) {
        val root = ch.root
        val tm = engine.transformManager
        if (!tm.hasComponent(root)) return
        // Ellen Joe Cofe GLB is pre-normalized by EllenJoeNormRoot (1.74m tall, grounded at y=0, pelvis at x=z=0).
        if (ch.getFirstEntityByName("ValveBiped.Bip01_Pelvis_01") != 0 && ch.instance.animator.animationCount == 0) {
            modelScale = 1f; modelTx = 0f; modelTy = 0f; modelTz = 0f
            idleBaseM.fill(0f); idleBaseM[0] = 1f; idleBaseM[5] = 1f; idleBaseM[10] = 1f; idleBaseM[15] = 1f
            hasIdleBase = true
            Logger.info(tag, "Model pre-normalized via EllenJoeNormRoot (1.74m, y=0 grounded)")
            return
        }
        val box = ch.boundingBox
        val h = (box.halfExtent[1] * 2f).coerceAtLeast(0.001f)
        val w = (box.halfExtent[0] * 2f).coerceAtLeast(0.001f)
        val d = (box.halfExtent[2] * 2f).coerceAtLeast(0.001f)
        val maxDim = maxOf(h, w, d)
        val minY = box.center[1] - box.halfExtent[1]
        val hasClips = ch.instance.animator.animationCount > 0
        val s = if (hasClips || kotlin.math.abs(h - 1.74f) > 0.35f) {
            (1.74f / h).coerceIn(0.0005f, 20f)
        } else {
            1f
        }
        val tx = if (hasClips) -box.center[0] * s else 0f
        val ty = -minY * s
        val tz = if (hasClips) -box.center[2] * s else 0f
        modelScale = s
        modelTx = tx
        modelTy = ty
        modelTz = tz
        val m = floatArrayOf(
            s, 0f, 0f, 0f,
            0f, s, 0f, 0f,
            0f, 0f, s, 0f,
            tx, ty, tz, 1f
        )
        tm.setTransform(tm.getInstance(root), m)
        System.arraycopy(m, 0, idleBaseM, 0, 16)
        hasIdleBase = true
        Logger.info(tag, "Model normalized: h=$h w=$w d=$d scale=$s tx=$tx ty=$ty tz=$tz maxDim=$maxDim")
    }

    /** rotação 3x3 (coluna principal, sem escala) de uma matriz 4x4 */
    private fun rot3(w: FloatArray): FloatArray {
        val r = FloatArray(9)
        for (c in 0..2) {
            val l = sqrt(w[c * 4] * w[c * 4] + w[c * 4 + 1] * w[c * 4 + 1] + w[c * 4 + 2] * w[c * 4 + 2]).coerceAtLeast(1e-6f)
            r[c * 3] = w[c * 4] / l; r[c * 3 + 1] = w[c * 4 + 1] / l; r[c * 3 + 2] = w[c * 4 + 2] / l
        }
        return r
    }

    /** Junta os ossos da pele e as pontas das cadeias (nomes terminados em _e), do pai para o filho. */
    private fun buildMotion(ch: FilamentAsset, skinJoints: IntArray): CompanionMotion? {
        if (skinJoints.isEmpty()) return null
        val tm = engine.transformManager
        val all = LinkedHashSet<Int>(); skinJoints.forEach { all += it }
        ch.entities.forEach { e -> if (ch.getName(e)?.endsWith("_e") == true && tm.hasComponent(e)) all += e }
        fun parentOf(e: Int): Int = tm.getParent(tm.getInstance(e))
        val order = ArrayList<Int>(); val done = HashSet<Int>()
        fun visit(e: Int) { if (e in done) return; val p = parentOf(e); if (p in all) visit(p); done += e; order += e }
        all.forEach { visit(it) }
        val at = HashMap<Int, Int>(); order.forEachIndexed { i, e -> at[e] = i }
        bones = order.toIntArray()
        bonesParent = parentOf(ch.getFirstEntityByName("Hips"))
        val rest = Array(bones.size) { i -> FloatArray(16).also { tm.getTransform(tm.getInstance(bones[i]), it) } }
        val base = FloatArray(16).also { tm.getWorldTransform(tm.getInstance(bonesParent), it) }
        return CompanionMotion(Array(bones.size) { ch.getName(bones[it]) ?: "" }, IntArray(bones.size) { at[parentOf(bones[it])] ?: -1 }, rest, base)
    }

    // Full-body 186-joint director for Ellen Joe Cofe model (primary when GLB has no authored clips).
    private val ellenCofeDirector = EllenPoseDirector()
    // 35-bone full-body live chatbot animation director (legacy fallback).
    private enum class BotAct { RELAXED, HIPS, WAVE, POKE, HIDE, STRETCH, THINK, TALK }
    private data class RigBone(val name: String, val entity: Int, val rx: Float, val ry: Float, val rz: Float)
    private val rigBones = HashMap<String, RigBone>()
    private val rigState = HashMap<String, FloatArray>() // smoothed [rx, ry, rz, ox, oy, oz]
    private var rigReady = false
    private val rigMat = FloatArray(16)
    private val mouthBuf = FloatArray(2)
    private var blinkTimer = 2.4f
    private var blinkProg = -1f
    private var doubleBlinkPending = false
    private var gazeTimer = 1.6f
    private var gazeX = 0f
    private var gazeY = 0f
    private var gazeTargetX = 0f
    private var gazeTargetY = 0f
    private var happyBounce = 0f
    private var happyTilt = 0f
    private var talkEnv = 0f
    private var headLagZ = 0f
    private var headLagY = 0f
    private var rigTapKind = 0 // 0=body, 1=headpat
    private var botAct = BotAct.WAVE
    private var botActStart = 0f
    private var botActDur = 3.2f
    private var nextIdleAction = 4.0f
    private var actCursor = 0
    private var hideSide = -1f
    private var rootOffX = 0f
    private var rootOffZ = 0f
    private var rootYawOff = 0f
    private var spinExtra = 0f

    private fun startBotAct(act: BotAct, t: Float, dur: Float) {
        if (botAct != act) {
            botAct = act
            botActStart = t
            botActDur = dur
            if (act == BotAct.HIDE) hideSide = if (Random.nextBoolean()) -1f else 1f
            if (act == BotAct.POKE) tell { onVoiceEvent?.invoke("select") }
        }
    }

    private fun setupChatbotRig(ch: FilamentAsset) {
        rigBones.clear()
        rigState.clear()
        val tm = engine.transformManager
        val names = listOf(
            "Root", "Hips", "LowerBody",
            "LegL", "KneeL", "AnkleL", "LegR", "KneeR", "AnkleR",
            "Spine", "Spine1", "Chest", "Neck", "Head",
            "Jaw", "EyeL", "EyeR", "LidUL", "LidUR",
            "HairF", "HairL", "HairR", "HairB",
            "ShoulderL", "ArmL", "ElbowL", "WristL",
            "ShoulderR", "ArmR", "ElbowR", "WristR",
            "Tail0", "Tail1", "Tail2", "Tail3"
        )
        val tmp = FloatArray(16)
        for (n in names) {
            val e = ch.getFirstEntityByName(n)
            if (e != 0 && tm.hasComponent(e)) {
                tm.getTransform(tm.getInstance(e), tmp)
                rigBones[n] = RigBone(n, e, tmp[12], tmp[13], tmp[14])
                rigState[n] = FloatArray(6)
            }
        }
        rigReady = ch.instance.skinCount > 0 && rigBones.containsKey("Head") && rigBones.containsKey("ArmR")
        botAct = BotAct.WAVE
        botActStart = 0f
        botActDur = 3.2f
        nextIdleAction = 4.2f
        if (rigReady) Logger.info(tag, "Chatbot 35-bone full-body rig ready: ${rigBones.size} bones")
    }

    private fun blendBone(
        name: String,
        dt: Float,
        speed: Float,
        rotX: Float = 0f,
        rotY: Float = 0f,
        rotZ: Float = 0f,
        offX: Float = 0f,
        offY: Float = 0f,
        offZ: Float = 0f
    ) {
        val b = rigBones[name] ?: return
        val st = rigState[name] ?: return
        val k = (1f - exp(-dt * speed)).coerceIn(0f, 1f)
        st[0] += (rotX - st[0]) * k
        st[1] += (rotY - st[1]) * k
        st[2] += (rotZ - st[2]) * k
        st[3] += (offX - st[3]) * k
        st[4] += (offY - st[4]) * k
        st[5] += (offZ - st[5]) * k
        val tm = engine.transformManager
        val rx = st[0]; val ry = st[1]; val rz = st[2]
        val cx = cos(rx); val sx = sin(rx)
        val cy = cos(ry); val sy = sin(ry)
        val cz = cos(rz); val sz = sin(rz)
        val m = rigMat
        m[0] = cy * cz;                m[1] = cy * sz;                m[2] = -sy;     m[3] = 0f
        m[4] = sx * sy * cz - cx * sz; m[5] = sx * sy * sz + cx * cz; m[6] = sx * cy; m[7] = 0f
        m[8] = cx * sy * cz + sx * sz; m[9] = cx * sy * sz - sx * cz; m[10] = cx * cy; m[11] = 0f
        m[12] = b.rx + st[3];          m[13] = b.ry + st[4];          m[14] = b.rz + st[5]; m[15] = 1f
        tm.setTransform(tm.getInstance(b.entity), m)
    }

    private fun stepChatbotRig(t: Float, dt: Float) {
        val speak = if (talking) 1f else 0f
        val think = if (!talking && thinking) 1f else 0f

        // Smooth state switching between conversational, thinking, and playful idle activities.
        when {
            talking -> startBotAct(BotAct.TALK, t, 999f)
            thinking -> startBotAct(BotAct.THINK, t, 999f)
            botAct == BotAct.TALK || botAct == BotAct.THINK -> {
                botAct = BotAct.RELAXED; botActStart = t; nextIdleAction = t + 4.5f + Random.nextFloat() * 3.0f
            }
            botAct != BotAct.RELAXED && t - botActStart > botActDur -> {
                botAct = BotAct.RELAXED; botActStart = t; nextIdleAction = t + 4.8f + Random.nextFloat() * 3.5f
            }
            botAct == BotAct.RELAXED && t > nextIdleAction -> {
                val cycle = listOf(BotAct.POKE, BotAct.HIPS, BotAct.HIDE, BotAct.WAVE, BotAct.STRETCH)
                val pick = cycle[actCursor++ % cycle.size]
                val dur = when (pick) {
                    BotAct.HIDE -> 4.6f
                    BotAct.POKE -> 3.4f
                    BotAct.STRETCH -> 3.8f
                    BotAct.WAVE -> 3.1f
                    else -> 4.2f
                }
                startBotAct(pick, t, dur)
            }
        }
        val u = (t - botActStart).coerceAtLeast(0f)

        // Lip-sync voice envelope + natural syllable cadence.
        val rawMouth = if (talking) {
            runCatching { mouthShape(mouthBuf); mouthBuf[0].coerceIn(0f, 1f) }.getOrDefault(0f)
        } else 0f
        val syllable = if (talking) 0.20f + 0.80f * (0.5f + 0.5f * sin(t * 14.5f) * (0.65f + 0.35f * sin(t * 5.7f + 0.9f))) else 0f
        val yawnJaw = if (botAct == BotAct.STRETCH && u in 0.9f..2.6f) sin(((u - 0.9f) / 1.7f) * PI.toFloat()).coerceIn(0f, 1f) * 0.22f else 0f
        val targetMouth = max(if (talking) max(rawMouth, syllable * 0.85f) else 0f, yawnJaw)
        talkEnv += (targetMouth - talkEnv) * (1f - exp(-dt * 18f))

        // Natural blinking + playful wink during POKE + blissful eyes-shut on HEADPAT/STRETCH.
        blinkTimer -= dt
        if (blinkProg >= 0f) {
            blinkProg += dt / 0.145f
            if (blinkProg >= 1f) {
                blinkProg = -1f
                if (doubleBlinkPending) { doubleBlinkPending = false; blinkTimer = 0.12f }
                else blinkTimer = 2.6f + Random.nextFloat() * 3.0f
            }
        } else if (blinkTimer <= 0f) {
            blinkProg = 0f; doubleBlinkPending = Random.nextFloat() < 0.22f
        }
        val autoBlink = if (blinkProg >= 0f) sin(blinkProg * PI.toFloat()).coerceIn(0f, 1f) else 0f
        val stretchShut = if (botAct == BotAct.STRETCH && u in 1.0f..2.5f) 1f else 0f
        val headpatShut = if (happyBounce > 0.35f && rigTapKind == 1) 1f else 0f
        val pokeWink = if (botAct == BotAct.POKE && u in 0.9f..2.4f) 1f else 0f
        val blinkL = maxOf(autoBlink, stretchShut, headpatShut)
        val blinkR = maxOf(autoBlink, stretchShut, headpatShut, pokeWink)

        // Eye gaze drift.
        gazeTimer -= dt
        if (gazeTimer <= 0f) {
            when (botAct) {
                BotAct.TALK -> { gazeTargetX = (Random.nextFloat() - 0.5f) * 0.06f; gazeTargetY = -0.01f; gazeTimer = 1.4f + Random.nextFloat() * 1.2f }
                BotAct.THINK -> { gazeTargetX = 0.12f; gazeTargetY = -0.09f; gazeTimer = 1.6f }
                BotAct.HIDE -> { gazeTargetX = -hideSide * 0.18f; gazeTargetY = 0.0f; gazeTimer = 0.9f }
                BotAct.POKE -> { gazeTargetX = 0f; gazeTargetY = -0.02f; gazeTimer = 1.0f }
                else -> { gazeTargetX = (Random.nextFloat() - 0.38f) * 0.13f; gazeTargetY = (Random.nextFloat() - 0.5f) * 0.05f; gazeTimer = 1.8f + Random.nextFloat() * 2.5f }
            }
        }
        val gLerp = 1f - exp(-dt * 7f)
        gazeX += (gazeTargetX - gazeX) * gLerp
        gazeY += (gazeTargetY - gazeY) * gLerp

        happyBounce *= exp(-4.2f * dt)
        happyTilt *= exp(-3.2f * dt)
        spinExtra *= exp(-3.0f * dt)

        val breath = sin(t * (1.85f + speak * 0.55f))
        val brUp = 0.5f + 0.5f * breath
        val dragNorm = (yawVel / 180f).coerceIn(-1f, 1f)
        headLagZ += (-dragNorm * 0.14f - headLagZ) * (1f - exp(-dt * 7f))
        headLagY += (-dragNorm * 0.24f - headLagY) * (1f - exp(-dt * 6f))

        // Target root offsets (HIDE slides sideways & peeks; POKE steps playfully toward user!).
        var tRootX = 0f
        var tRootZ = 0f
        var tRootYaw = 0f
        var hipDrop = 0f
        var hipSway = sin(t * 0.85f) * 0.032f
        var spineX = breath * 0.018f
        var spineZ = -hipSway * 0.45f
        var chestX = breath * 0.022f
        var headX = breath * 0.02f
        var headY = sin(t * 0.55f) * 0.08f + headLagY * 0.4f
        var headZ = sin(t * 0.82f + 0.5f) * 0.045f + headLagZ * 0.35f
        var legLX = 0f; var legLZ = 0.02f; var kneeL = 0f
        var legRX = 0f; var legRZ = -0.02f; var kneeR = 0f

        // Default relaxed standing arms (mathematically solved to hang cleanly beside thighs!).
        var armLX = 0.681f; var armLY = 0.123f; var armLZ = 0.020f
        var elbLX = 1.798f; var elbLY = 0.055f; var elbLZ = 1.037f
        var armRX = 0.760f; var armRY = -0.175f; var armRZ = 0.085f
        var elbRX = 1.730f; var elbRY = -0.392f; var elbRZ = -1.295f

        when (botAct) {
            BotAct.RELAXED -> {
                // Soft living idle sway & breathing arm swing.
                armLX += breath * 0.03f; armLZ += sin(t * 0.85f) * 0.035f
                armRX += breath * 0.03f; armRZ -= sin(t * 0.85f) * 0.035f
                legLX = sin(t * 0.85f) * 0.025f; kneeL = max(0f, -legLX) * 0.8f
                legRX = -sin(t * 0.85f) * 0.025f; kneeR = max(0f, -legRX) * 0.8f
            }
            BotAct.HIPS -> {
                // Confident Ellen Joe hands-on-hips pose.
                armLX = 0.578f; armLY = 0.386f; armLZ = 0.603f
                elbLX = 0.100f; elbLY = -0.090f; elbLZ = 1.068f
                armRX = 0.617f; armRY = -0.446f; armRZ = -0.479f
                elbRX = 0.130f; elbRY = 0.039f; elbRZ = -0.909f
                hipSway = 0.055f + sin(t * 1.1f) * 0.018f
                spineZ = -0.04f; headZ = -0.09f + sin(t * 1.1f) * 0.03f
                legRZ = -0.07f; legRX = -0.06f; kneeR = 0.12f
            }
            BotAct.WAVE -> {
                // Warm right-hand waving greeting!
                val wv = 0.5f + 0.5f * sin(u * 10.5f)
                armRX = -0.611f; armRY = -1.056f; armRZ = -0.759f
                elbRX = 1.628f + (2.039f - 1.628f) * wv
                elbRY = -1.027f + (-0.705f + 1.027f) * wv
                elbRZ = -0.751f + (-1.243f + 0.751f) * wv
                spineZ = -0.05f; headZ = -0.10f + sin(u * 5.2f) * 0.04f; headX = -0.04f
                hipSway = 0.03f
            }
            BotAct.POKE -> {
                // Cheeky "chọc người dùng": leans closer to the screen & pokes playfully 3 times!
                val thrust = if (u in 0.5f..2.6f) absSin((u - 0.5f) * 4.5f) else 0f
                tRootZ = 0.44f * sin((u / botActDur).coerceIn(0f, 1f) * PI.toFloat())
                spineX = 0.15f + thrust * 0.08f; chestX = 0.06f
                headX = -0.12f; headZ = 0.12f; headY = -0.05f
                armRX = -0.465f - thrust * 0.14f; armRY = 0.095f; armRZ = -0.085f
                elbRX = 1.560f; elbRY = -0.547f; elbRZ = -1.093f
                armLX = 0.578f; armLY = 0.386f; armLZ = 0.603f
                elbLX = 0.100f; elbLY = -0.090f; elbLZ = 1.068f
                hipDrop = -0.03f
            }
            BotAct.HIDE -> {
                // Playful "trốn tìm": ducks & slides to edge of screen, peeks back, switches side, pops home!
                when {
                    u < 1.8f -> {
                        tRootX = hideSide * 0.62f; tRootYaw = -hideSide * 26f
                        hipDrop = -0.14f; spineX = 0.10f; spineZ = -hideSide * 0.16f
                        headZ = -hideSide * 0.22f; headY = -hideSide * 0.22f
                        legLX = -0.28f; kneeL = 0.52f; legRX = -0.28f; kneeR = 0.52f
                    }
                    u < 3.4f -> {
                        tRootX = -hideSide * 0.60f; tRootYaw = hideSide * 24f
                        hipDrop = -0.12f; spineX = 0.08f; spineZ = hideSide * 0.14f
                        headZ = hideSide * 0.20f; headY = hideSide * 0.20f
                        legLX = -0.24f; kneeL = 0.44f; legRX = -0.24f; kneeR = 0.44f
                    }
                    else -> {
                        tRootX = 0f; tRootYaw = 0f; hipDrop = 0.04f * sin(((u - 3.4f) / 1.2f) * PI.toFloat())
                    }
                }
                // Cute shy peekaboo hands framing cheeks!
                armLX = -0.148f; armLY = 0.082f; armLZ = 0.108f
                elbLX = 0.147f; elbLY = 0.188f; elbLZ = -0.371f
                armRX = -0.049f; armRY = -0.017f; armRZ = -0.031f
                elbRX = 0.010f; elbRY = -0.164f; elbRZ = 0.597f
            }
            BotAct.STRETCH -> {
                // Sleepy Ellen Joe full-body stretch & yawn!
                val s = sin((u / botActDur).coerceIn(0f, 1f) * PI.toFloat())
                armLX = -1.922f * s + 0.681f * (1f - s); armLY = 0.976f * s + 0.123f * (1f - s); armLZ = 0.113f * s
                elbLX = 1.702f * s + 1.798f * (1f - s); elbLY = 0.193f * s + 0.055f * (1f - s); elbLZ = 0.924f * s + 1.037f * (1f - s)
                armRX = -1.666f * s + 0.760f * (1f - s); armRY = -0.949f * s - 0.175f * (1f - s); armRZ = -0.287f * s + 0.085f * (1f - s)
                elbRX = 1.678f * s + 1.730f * (1f - s); elbRY = -0.583f * s - 0.392f * (1f - s); elbRZ = -1.130f * s - 1.295f * (1f - s)
                spineX = -0.14f * s; chestX = -0.09f * s; headX = -0.12f * s
            }
            BotAct.THINK -> {
                // Hand up by chin, curious head tilt & upward gaze.
                armRX = -0.000f; armRY = -0.024f; armRZ = -0.021f
                elbRX = 0.012f; elbRY = -0.086f; elbRZ = 0.351f
                armLX = 0.578f; armLY = 0.386f; armLZ = 0.603f
                elbLX = 0.100f; elbLY = -0.090f; elbLZ = 1.068f
                headZ = 0.16f + sin(t * 1.4f) * 0.03f; headY = 0.12f; headX = -0.06f
                hipSway = -0.04f
            }
            BotAct.TALK -> {
                // Expressive alternating conversational hand gestures + lively nods!
                val g = 0.5f + 0.5f * sin(t * 3.1f)
                armLX = 0.163f * g + 0.681f * (1f - g); armLY = 0.128f * g + 0.123f * (1f - g); armLZ = 0.123f * g + 0.020f * (1f - g)
                elbLX = 0.625f * g + 1.798f * (1f - g); elbLY = 0.443f * g + 0.055f * (1f - g); elbLZ = -0.028f * g + 1.037f * (1f - g)
                armRX = 0.249f * (1f - g) + 0.760f * g; armRY = -0.104f * (1f - g) - 0.175f * g; armRZ = -0.019f * (1f - g) + 0.085f * g
                elbRX = 0.359f * (1f - g) + 1.730f * g; elbRY = -0.600f * (1f - g) - 0.392f * g; elbRZ = 0.276f * (1f - g) - 1.295f * g
                spineX = 0.04f + absSin(t * 2.8f) * 0.03f
                headX = sin(t * 5.0f) * 0.055f; headY = sin(t * 2.1f) * 0.08f; headZ = sin(t * 2.9f) * 0.045f
            }
        }

        // Apply tap excitement overlay.
        headZ += happyTilt * 0.16f * happyBounce
        if (rigTapKind == 1 && happyBounce > 0.1f) headX += sin(t * 11f) * 0.08f * happyBounce

        // Smoothly glide root offset (for HIDE sideways peek & POKE forward step).
        val rk = 1f - exp(-dt * 4.2f)
        rootOffX += (tRootX - rootOffX) * rk
        rootOffZ += (tRootZ - rootOffZ) * rk
        rootYawOff += (tRootYaw - rootYawOff) * rk

        val tm = engine.transformManager
        tm.openLocalTransformTransaction()

        val bounceY = staticTapBounce.coerceIn(-0.04f, 0.07f)
        blendBone("Hips", dt, 6.5f, rotZ = hipSway * 0.5f, rotY = hipSway * 0.8f, offX = hipSway * 0.18f, offY = hipDrop + bounceY + brUp * 0.005f)
        blendBone("LowerBody", dt, 6.5f, rotZ = -hipSway * 0.35f)
        blendBone("LegL", dt, 6.5f, rotX = legLX, rotZ = legLZ)
        blendBone("KneeL", dt, 6.5f, rotX = kneeL)
        blendBone("AnkleL", dt, 6.5f, rotX = -legLX - kneeL * 0.65f)
        blendBone("LegR", dt, 6.5f, rotX = legRX, rotZ = legRZ)
        blendBone("KneeR", dt, 6.5f, rotX = kneeR)
        blendBone("AnkleR", dt, 6.5f, rotX = -legRX - kneeR * 0.65f)

        blendBone("Spine", dt, 6.5f, rotX = spineX, rotZ = spineZ, rotY = sin(t * 0.5f) * 0.02f)
        blendBone("Spine1", dt, 6.5f, rotX = spineX * 0.55f + breath * 0.015f, rotZ = spineZ * 0.5f)
        blendBone("Chest", dt, 6.5f, rotX = chestX, rotY = sin(t * 1.1f) * 0.02f * speak, offY = brUp * 0.004f)
        blendBone("Neck", dt, 8.5f, rotX = headX * 0.35f, rotY = headY * 0.35f, rotZ = headZ * 0.35f)
        blendBone("Head", dt, 9.0f, rotX = headX * 0.65f, rotY = headY * 0.65f, rotZ = headZ * 0.65f)

        blendBone("Jaw", dt, 24f, rotX = talkEnv * 0.21f + happyBounce * 0.04f)
        blendBone("EyeL", dt, 14f, rotX = gazeY - headX * 0.12f, rotY = gazeX - headY * 0.12f)
        blendBone("EyeR", dt, 14f, rotX = gazeY - headX * 0.12f, rotY = gazeX - headY * 0.12f)
        blendBone("LidUL", dt, 30f, offY = -0.021f * blinkL, offZ = 0.003f * blinkL)
        blendBone("LidUR", dt, 30f, offY = -0.021f * blinkR, offZ = 0.003f * blinkR)

        val breeze = sin(t * 1.7f) * 0.03f
        blendBone("HairF", dt, 10f, rotX = -headX * 0.25f + breeze * 0.6f, rotZ = -headZ * 0.35f + headLagZ * 0.6f)
        blendBone("HairL", dt, 10f, rotZ = -headZ * 0.45f + breeze + headLagZ * 0.9f, rotX = sin(t * 1.3f + 0.8f) * 0.025f)
        blendBone("HairR", dt, 10f, rotZ = -headZ * 0.45f - breeze + headLagZ * 0.9f, rotX = sin(t * 1.4f + 1.5f) * 0.025f)
        blendBone("HairB", dt, 10f, rotX = absSin(t * 1.1f) * 0.03f + breeze * 0.7f, rotZ = -headZ * 0.35f + headLagZ)

        blendBone("ShoulderL", dt, 6.0f, rotZ = breath * 0.02f)
        blendBone("ArmL", dt, 6.0f, rotX = armLX, rotY = armLY, rotZ = armLZ)
        blendBone("ElbowL", dt, 6.5f, rotX = elbLX, rotY = elbLY, rotZ = elbLZ)
        blendBone("WristL", dt, 7.0f, rotX = sin(t * 1.8f) * 0.06f)

        blendBone("ShoulderR", dt, 6.0f, rotZ = -breath * 0.02f)
        blendBone("ArmR", dt, 6.0f, rotX = armRX, rotY = armRY, rotZ = armRZ)
        blendBone("ElbowR", dt, 6.5f, rotX = elbRX, rotY = elbRY, rotZ = elbRZ)
        blendBone("WristR", dt, 7.0f, rotX = sin(t * 1.8f + 0.5f) * 0.06f)

        // Lively Ellen Joe shark tail S-wave across all 4 segments.
        val tailFreq = 2.0f + speak * 2.0f + think * 0.7f + happyBounce * 5.0f + (if (botAct == BotAct.POKE || botAct == BotAct.WAVE) 1.5f else 0f)
        val tailAmp = 0.095f + speak * 0.09f + happyBounce * 0.14f + (if (botAct == BotAct.HIDE) 0.06f else 0f)
        val tailBias = headLagY * 0.42f
        blendBone("Tail0", dt, 10f, rotY = sin(t * tailFreq) * tailAmp * 0.55f + tailBias * 0.3f, rotX = cos(t * tailFreq * 0.5f) * 0.03f)
        blendBone("Tail1", dt, 10f, rotY = sin(t * tailFreq - 0.75f) * tailAmp * 0.85f + tailBias * 0.5f, rotX = cos(t * tailFreq * 0.5f - 0.4f) * 0.035f)
        blendBone("Tail2", dt, 10f, rotY = sin(t * tailFreq - 1.50f) * tailAmp * 1.10f + tailBias * 0.7f, rotZ = sin(t * tailFreq - 1.2f) * 0.045f)
        blendBone("Tail3", dt, 10f, rotY = sin(t * tailFreq - 2.25f) * tailAmp * 1.35f + tailBias * 0.9f, rotZ = sin(t * tailFreq - 1.9f) * 0.065f)

        tm.commitLocalTransformTransaction()
    }

    private fun absSin(v: Float): Float = kotlin.math.abs(sin(v))
    private val bm = FloatArray(16)
    private val baseM = FloatArray(16)
    // Procedural idle/tap/speaking fallback for models without animation clips (Ellen Joe).
    private val idleBaseM = FloatArray(16)
    private var hasIdleBase = false
    private var idleT = 0f
    private var modelScale = 1f
    private var modelTx = 0f
    private var modelTy = 0f
    private var modelTz = 0f
    private var staticTapBounce = 0f
    private var staticTapVel = 0f
    private var staticTapWiggle = 0f
    private var staticGreetingAt = -1f
    /** Pose da animação → motor de movimento → esqueleto. */
    private fun applyMotion(dt: Float, at: Float, onSofa: Boolean) {
        val mo = motion ?: return
        val tm = engine.transformManager
        for (i in bones.indices) if (!mo.isChain(i)) { tm.getTransform(tm.getInstance(bones[i]), bm); mo.setLocal(i, bm) }
        tm.getWorldTransform(tm.getInstance(bonesParent), baseM)
        motionScene.yawVel = if (phase == Phase.LIVE && !errand.active) yawShown else 0f
        motionScene.yawStep = yawStep
        motionScene.look = touchNow?.looking(at)?.takeIf { it > 0f }?.let { it * CompanionTouch.extra(yaw, hairSide) } ?: 0f
        motionScene.onSofa = onSofa
        motionScene.seated = phase == Phase.SIT
        motionScene.life = if (phase == Phase.SIT) 0.55f else 1f
        mo.update(dt, baseM, motionScene)
        tm.openLocalTransformTransaction()
        for (i in bones.indices) { mo.getLocal(i, bm); tm.setTransform(tm.getInstance(bones[i]), bm) }
        tm.commitLocalTransformTransaction()
    }

    fun start() {
        if (running) return
        running = true
        lastNanos = 0L
        choreographer.postFrameCallback(this)
    }

    fun pause() {
        running = false
        choreographer.removeFrameCallback(this)
    }

    private val lookRequest = java.util.concurrent.atomic.AtomicBoolean(false)
    /** Faz ela olhar em volta agora (quando solta uma frase parada). */
    fun lookAround() { lookRequest.set(true) }

    private fun pickTalk(not: String): String {
        val options = listOf("talk", "talk_b", "talk_c", "talk_d").filter { it != not && anims.containsKey(it) }
        return if (options.isEmpty()) "talk" else options[Random.nextInt(options.size)]
    }

    /**
     * Fim de um gesto: fala com as mãos só se der tempo de fazer o gesto inteiro; senão os braços descansam.
     * (Um gesto que começava no finalzinho da fala era cortado no meio: o braço subia e já descia, sem sentido.)
     */
    private fun afterGesture(t: Float, not: String = ""): String {
        val left = if (talking) runCatching { speechLeft() }.getOrDefault(0f) else 0f
        val soon = (pointAt >= 0f && pointAt - t < 2.4f) || (heartAt >= 0f && heartAt - t < 2.4f)
        return if (left > 1.7f && !soon) pickTalk(not) else "idle"
    }

    /** Laço atual chegando no fim de uma volta. */
    private fun loopEnd(now: Float, margin: Float): Boolean {
        val d = max(0.01f, dur(cur)); val local = (now - curStart) % d
        return now - curStart > d * 0.9f && (local > d - margin || local < 0.02f)
    }

    /** Toque nela: pulinhos felizes (depois que ela já levantou). */
    fun poke() { poked.set(true) }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        choreographer.postFrameCallback(this)
        if (maxFps > 0 && lastNanos != 0L && frameTimeNanos - lastNanos < 1_000_000_000L / maxFps - 2_500_000L) return
        if (startNanos == 0L) startNanos = frameTimeNanos
        //pausado: o tempo da cena não anda
        if (lastNanos != 0L && frameTimeNanos - lastNanos > 250_000_000L) startNanos += frameTimeNanos - lastNanos - 16_000_000L
        val dt = if (lastNanos == 0L) 1f / 60f else ((frameTimeNanos - lastNanos) / 1e9f).coerceIn(1f / 240f, 1f / 20f)
        lastNanos = frameTimeNanos
        val t = (frameTimeNanos - startNanos) / 1e9f
        runCatching { update(t, dt) }.onFailure { Logger.warning(tag, "update failed", it) }
        val sc = swapChain ?: return
        if (!uiHelper.isReadyToRender) return
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
            // Fade in as soon as the first couple frames render (static model has no snow/sofa wait).
            val ready = anims.isEmpty() || (face.ready && snow.ready) || t > 0.8f
            if (drawn < 2 && ready && ++drawn == 2) CompanionRoomFade.roomDrawn = true
        }
    }

    /** posição na tela (pixels) de um ponto do mundo; null se estiver atrás da câmera */
    private fun toScreen(p: DoubleArray, view: DoubleArray, proj: DoubleArray): FloatArray? {
        fun mul(m: DoubleArray, v: DoubleArray) = DoubleArray(4) { r -> m[r] * v[0] + m[4 + r] * v[1] + m[8 + r] * v[2] + m[12 + r] * v[3] }
        val c = mul(proj, mul(view, doubleArrayOf(p[0], p[1], p[2], 1.0)))
        if (c[3] <= 1e-6) return null
        return floatArrayOf(((c[0] / c[3] * 0.5 + 0.5) * vpW).toFloat(), ((0.5 - c[1] / c[3] * 0.5) * vpH).toFloat())
    }

    private fun boneWorld(name: String): DoubleArray? {
        val e = hitBones[name] ?: return null
        val tm = engine.transformManager
        val w = FloatArray(16); tm.getWorldTransform(tm.getInstance(e), w)
        return doubleArrayOf(w[12].toDouble(), w[13].toDouble(), w[14].toDouble())
    }

    private fun hitTest(x: Float, y: Float): Int {
        val view = DoubleArray(16).also { camera.getViewMatrix(it) }
        val proj = DoubleArray(16).also { camera.getProjectionMatrix(it) }
        return CompanionHit(::boneWorld, { toScreen(it, view, proj) }, DoubleArray(3).also { camera.getPosition(it) }).test(x, y)
    }

    private fun dur(i: Int): Float = character?.instance?.animator?.getAnimationDuration(i) ?: 0f

    /** Troca de animação: a nova vale na hora e a diferença (com a velocidade) se dissolve em [fade] segundos. */
    private fun play(name: String, now: Float, fade: Float, loop: Boolean) {
        val i = anims[name] ?: return
        if (i == cur) return
        if (cur >= 0 && fade > 0f) motion?.transition(fade.coerceIn(0.16f, if (errand.active) 0.75f else 0.55f))
        cur = i; curStart = now; curLoop = loop; helloNow = null; touchNow = CompanionTouch.SCENES[name]
    }

    private fun animTime(i: Int, local: Float, loop: Boolean): Float {
        val d = max(0.001f, dur(i))
        //o Animator do Filament dá a volta no tempo (fmod): exatamente no fim, a animação pulava pro
        //primeiro quadro, e a mistura com o próximo movimento dava um "corte seco". Para um tiquinho antes.
        return if (loop) local % d else min(local, d - 0.002f).coerceAtLeast(0f)
    }

    /** Há quanto tempo o movimento atual está tocando; contando nos dedos ou se apresentando, no ritmo da voz. */
    private fun clock(now: Float): Float {
        val u = now - curStart
        return when { cur < 0 -> u; helloNow != null -> helloWarp?.at(u) ?: u; cur == anims["count"] -> countWarp?.at(u) ?: u; else -> u }
    }

    private fun curDone(now: Float, early: Float = 0f) = cur < 0 || clock(now) >= dur(cur) - early

    private fun setPhase(p: Phase, now: Float) { phase = p; phaseStart = now }

    private fun update(t: Float, dt: Float) {
        pointRequest.getAndSet(null)?.let { d -> pointAt = t + d }
        heartRequest.getAndSet(null)?.let { d -> heartAt = t + d }
        val now = anims.entries.firstOrNull { it.value == cur }?.key ?: ""
        val busyBody = now in JUMPS || now in CompanionTouch.SCENES
        //mãos no peito: sai do alto do aceno (que já deu pelo menos um tchauzinho) direto pro gesto
        if (heartAt in 0f..t && (phase != Phase.WAVE || t - phaseStart > 1.25f)) {
            heartAt = -1f
            if (anims.containsKey("heart") && (phase == Phase.WAVE || phase == Phase.LIVE) && !busyBody && (pointAt < 0f || pointAt - t > 0.8f)) {
                setPhase(Phase.LIVE, t); play("heart", t, 0.5f, false); nextLook = t + 8f
            }
        }
        //hora de apontar: sai do aceno (ou do gesto de falar) direto pro dedinho apontando, com uma piscadela
        if (pointAt >= 0f && t >= pointAt) {
            pointAt = -1f
            if (anims.containsKey("point") && ((phase == Phase.WAVE && t - phaseStart > 1.2f) || phase == Phase.LIVE) && !busyBody) {
                setPhase(Phase.LIVE, t); play("point", t, 0.4f, false); nextLook = t + 8f; winkFrom = t + 0.62f; winkUntil = t + 1.10f
            }
        }
        val ch = character ?: return
        val tm = engine.transformManager

        // ---------- roteiro ----------
        when (phase) {
            Phase.SIT -> {
                //prestando atenção em alguma coisa, com a perna balançando; um tempinho depois do preto sumir ela percebe a pessoa
                play("sit_idle", t, 0f, true)
                //(se a sala abriu sem o preto da entrada, conta do começo da cena)
                val seen = max(CompanionRoomFade.clearFor(), t - 7f)
                if (seen > DISTRACTED && (seen > DISTRACTED + STARTLED_WAIT || runCatching { introReady() }.getOrDefault(true))) {
                    val scare = runCatching { startleScene() }.getOrDefault("stand_up").takeIf { anims.containsKey(it) && CompanionStartle.SCENES.containsKey(it) } ?: "stand_up"
                    startle = CompanionStartle.SCENES.getValue(scare)
                    setPhase(Phase.STAND, t); standAt = t + RISE_AT; play(scare, t, 0.22f, false)
                }
            }
            Phase.STAND -> {
                val u = t - phaseStart
                if (!startledSaid && u >= HUH_AT) { startledSaid = true; tell(onStartled) }
                if (!seenSaid && u >= SEEN_AT) { seenSaid = true; tell(onSeen) }
                //um pulinho termina de levantar; no pouso a poltrona congela e vira neve (CompanionSnow)
                //o aceno começa antes do fim do levantar e os dois se misturam: sem parada no meio
                //(e só com a voz pronta: acenar calada e falar depois não é se apresentar)
                if (curDone(t, 0.38f)) {
                    if (waveNow()) wave(t) else { setPhase(Phase.LIVE, t); play("idle", t, 0.5f, true); helloUntil = t + HELLO_WAIT; nextLook = helloUntil + 3f }
                }
            }
            Phase.WAVE -> {
                //um movimento só: sobe, dois tchauzinhos e desce (a fala continua com a animação de falar)
                if (curDone(t, 0.25f)) { setPhase(Phase.LIVE, t); play(afterGesture(t), t, 0.5f, true); nextLook = t + 3f + Random.nextFloat() * 2.5f }
            }
            Phase.LIVE -> if (errand.active) {
                pointAt = -1f; heartAt = -1f; reaction = null; reactRequest.set(null); lookRequest.set(false); poked.set(false); pendingTap.set(null)
                errand.step(dt, halfWidth()) { n -> anims[n]?.let { dur(it) } ?: 1f }
                if (errand.clip != errandClip) {
                    errandClip = errand.clip
                    //voltou pra tela do outro lado: o cabelo e a roupa recomeçam parados, sem chicotear
                    if (errand.fade <= 0f) { motion?.reset(); cur = -1 }
                    play(errandClip, t, errand.fade, errand.loop)
                }
                if (!errand.active) { errandClip = ""; play(afterGesture(t), t, 0.6f, true); nextLook = t + 3f }
            } else if (helloUntil >= 0f && !greeted && !talking && cur == anims["idle"] && waveNow()) {
                //a voz da apresentação ficou pronta: agora sim
                helloUntil = -1f; wave(t)
            } else {
                if (helloUntil >= 0f && (t > helloUntil || hello() == 2)) { helloUntil = -1f; greeted = true; nextLook = t + 3f; tell(onHelloMissed) }
                val curName = anims.entries.firstOrNull { it.value == cur }?.key ?: ""
                if (celebrateSoon) { celebrateSoon = false; poked.set(true) }
                val wantLook = lookRequest.getAndSet(false)
                reactRequest.getAndSet(null)?.let { if (anims.containsKey(it)) reaction = it }
                val tapAt = pendingTap.getAndSet(null)
                val hit = if (anims.isEmpty()) 0 else (tapAt?.let { hitTest(it[0], it[1]) } ?: 0)
                if (anims.isEmpty()) {
                    if (staticGreetingAt in 0f..t) {
                        staticGreetingAt = -1f
                        greet()
                    }
                    if (tapAt != null || poked.getAndSet(false) || celebrateSoon) {
                        celebrateSoon = false
                        val isHead = tapAt != null && vpH > 0 && tapAt[1] < vpH * 0.36f
                        rigTapKind = if (isHead) 1 else 0
                        if (ellenCofeDirector.ready) {
                            ellenCofeDirector.triggerTap(isHead, idleT, talking, thinking) { ev ->
                                tell { onVoiceEvent?.invoke(ev) }
                            }
                            if (isHead || talking || thinking) tell(onTouchSaid)
                        } else if (rigReady && !talking && !thinking) {
                            staticTapVel = if (isHead) 0.55f else 0.95f
                            staticTapWiggle = 1f
                            happyBounce = 1f
                            happyTilt = if (Random.nextBoolean()) 1f else -1f
                            if (rigTapKind == 1) {
                                startBotAct(BotAct.HIPS, t, 3.0f)
                                tell(onTouchSaid)
                            } else {
                                // Body tap cycles fun interactive actions (poke user, hide & seek, wave, stretch)!
                                val tapCycle = listOf(BotAct.POKE, BotAct.HIDE, BotAct.WAVE, BotAct.STRETCH)
                                val next = tapCycle[actCursor++ % tapCycle.size]
                                val dur = when (next) { BotAct.HIDE -> 4.6f; BotAct.POKE -> 3.4f; BotAct.STRETCH -> 3.8f; else -> 3.1f }
                                startBotAct(next, t, dur)
                                if (next != BotAct.POKE) tell { onVoiceEvent?.invoke("confirm") }
                            }
                        } else {
                            tell(onTouchSaid)
                        }
                    }
                } else {
                    if (hit == CompanionHit.BODY) poked.set(true)
                }
                when {
                    //reação de uma fala (bravinha, olhar o plano de fundo...)
                    reaction != null && curName !in JUMPS && curName !in CompanionTouch.SCENES -> {
                        val rn = reaction!!; reaction = null
                        play(rn, t, 0.45f, false); nextLook = t + 9f; markAnger(t)
                    }
                    curName in CompanionTouch.SCENES || curName == "look_back" -> { poked.set(false); if (curDone(t, 0.5f)) play(afterGesture(t), t, 0.8f, true) }
                    //tocou na cabeça ou num pé: cada toque tem a reação dele
                    hit in TOUCHED && curName !in JUMPS && touched(TOUCHED.getValue(hit), t) -> Unit
                    poked.getAndSet(false) && curName !in JUMPS -> {
                        //mistura longa: o pulo começa com um instantinho parado, então vem macio de qualquer movimento (falando, olhando...)
                        lastJump = JUMPS.filter { it != lastJump && anims.containsKey(it) }.randomOrNull() ?: "jump"
                        play(lastJump, t, 0.5f, false); happyFrom = t + 0.2f; happyUntil = t + dur(anims[lastJump] ?: 0) - 0.2f
                    }
                    curName in JUMPS -> if (curDone(t, 0.4f)) play(afterGesture(t), t, 0.65f, true)
                    curName == "heart" -> if (curDone(t, 0.45f)) play(afterGesture(t), t, 0.7f, true)
                    curName == "point" -> if (curDone(t, 0.45f)) play(afterGesture(t), t, 0.7f, true)
                    //contando nos dedos: a fala "1, 2, 3" é dela mesma, não troca pra animação de falar
                    curName == "count" -> if (curDone(t, 0.6f)) { play(afterGesture(t), t, 0.9f, true); nextLook = t + 3.5f + Random.nextFloat() * 3f }
                    //falando: troca de gesto no fim de cada laço (nunca o mesmo duas vezes seguidas)
                    curName.startsWith("talk") -> {
                        val local = (t - curStart) % max(0.01f, dur(cur))
                        when {
                            loopEnd(t, 0.06f) -> { play(afterGesture(t, curName), t, 0.9f, true); if (!talking) nextLook = t + 3.5f + Random.nextFloat() * 2.5f }
                            //a fala acabou: o braço que está subindo termina o gesto antes de descer (nunca volta do meio do caminho)
                            !talking && (local < 0.10f || local > 0.95f) -> { play("idle", t, 0.8f, true); nextLook = t + 3.5f + Random.nextFloat() * 2.5f }
                        }
                    }
                    talking && curName == "idle" -> { val g = afterGesture(t); if (g != "idle") play(g, t, 0.7f, true) else nextLook = max(nextLook, t + 2f) }
                    talking -> { val g = afterGesture(t); play(g, t, 0.7f, true); if (g == "idle") nextLook = t + 3f }
                    curName in IDLE_EXTRAS -> if (curDone(t, 0.6f)) {
                        play("idle", t, 0.9f, true); nextLook = t + 3f + Random.nextFloat() * 3f
                    }
                    wantLook -> play("look_around", t, 0.7f, false)
                    t > nextLook -> {
                        //parada: de tempos em tempos faz um movimento aleatório (nunca o mesmo duas vezes seguidas)
                        //a contagem é falada: não vem logo depois de outra fala nem toda hora
                        val options = IDLE_EXTRAS.filter { anims.containsKey(it) && it != lastExtra && (it != "count" || (t > nextCount && t - lastTalk > 15f)) }
                        val pick = if (options.isEmpty()) "look_around" else options[Random.nextInt(options.size)]
                        lastExtra = pick
                        play(pick, t, 0.8f, false)
                        if (pick == "count") {
                            nextCount = t + 100f + Random.nextFloat() * 50f
                            val voice = runCatching { countBeats() }.getOrNull(); val w = BeatWarp.of(voice); countWarp = w
                            //a voz sai um tiquinho antes da batida para o som do "1" cair junto com o dedo
                            countSayAt = t + BeatWarp.BEATS[0] - (voice?.getOrNull(0) ?: 0f) - BeatWarp.SOUND
                            val two = t + (w?.beat(1) ?: BeatWarp.BEATS[1]); val three = t + (w?.beat(2) ?: BeatWarp.BEATS[2])
                            winkFrom = two - 0.02f; winkUntil = two + 0.46f; happyFrom = three - 0.06f; happyUntil = three + 1.05f
                        }
                        nextLook = t + 1000f
                    }
                    else -> play("idle", t, 0.8f, true)
                }
            }
        }
        if (phase != Phase.LIVE) { poked.set(false); pendingTap.set(null) }
        if (talking) lastTalk = t
        if (helloSayAt in 0f..t) { helloSayAt = -1f; greet() }
        if (countSayAt in 0f..t) {
            countSayAt = -1f
            if (anims.entries.firstOrNull { it.value == cur }?.key == "count") onCount?.let { cb -> android.os.Handler(android.os.Looper.getMainLooper()).post { cb() } }
        }
        if (touchSayAt in 0f..t) { touchSayAt = -1f; tell(onTouchSaid) }

        // ---------- corpo inteiro: arrastar gira em volta dela, livre (só de pé) ----------
        val d = pendingDrag.getAndSet(0f) * 0.4f
        val yawBefore = yaw
        if (errand.active) {
            yawVel = 0f; yaw = errand.yaw
        } else if (phase == Phase.LIVE && anims.entries.firstOrNull { it.value == cur }?.key in CompanionTouch.HAIR) {
            //olhando por cima do ombro para quem mexeu no cabelo: até a animação acabar ninguém gira ela
            yaw += yawVel * dt; yawVel *= exp(-16f * dt)
        } else if (phase == Phase.LIVE) {
            if (d != 0f) {
                yaw += d
                if (dt > 0f) yawVel += (d / dt - yawVel) * 0.5f
            } else if (!dragging) {
                //soltou: continua girando um pouquinho e para macio
                yaw += yawVel * dt
                yawVel *= exp(-4.5f * dt)
            } else yawVel *= exp(-12f * dt)
        } else {
            //sentada no sofá ou acenando: volta de frente pelo caminho mais curto
            yawVel = 0f
            yaw = ((yaw + 180f) % 360f + 360f) % 360f - 180f
            yaw *= exp(-4f * dt)
        }
        if (yaw > 3600f || yaw < -3600f) yaw %= 360f
        val m = FloatArray(16)
        yawAround(m, yaw, STAND_Z)
        val rx = if (errand.active) errand.x else 0f; val rz = if (errand.active) errand.z else 0f
        m[12] += rx; m[14] += rz
        tm.setTransform(tm.getInstance(ch.root), m)

        // ---------- esqueleto ----------
        val a = ch.instance.animator
        if (cur >= 0) {
            //na cena do botão, a animação e o caminho do corpo andam no mesmo relógio: o pé não escorrega
            a.applyAnimation(cur, animTime(cur, if (errand.active) errand.clipTime else clock(t), curLoop))
        }
        //depois de uma volta inteira o giro recomeça do zero: é o mesmo lugar, não um giro ao contrário
        yawStep = yaw - yawBefore; if (yawStep > 180f) yawStep -= 360f; if (yawStep < -180f) yawStep += 360f
        if (kotlin.math.abs(yawStep) > 90f) yawStep = 0f
        if (dt > 0f) yawShown += (yawStep / dt - yawShown) * (1f - exp(-dt * 14f))
        motionScene.yawX = rx; motionScene.yawZ = STAND_Z + rz
        applyMotion(dt, clock(t), standAt < 0f || t - standAt < OFF_SOFA)
        // Procedural chatbot rig when no authored clips exist: preserves user drag yaw & animates 186 bones live!
        if (anims.isEmpty() && hasIdleBase) {
            idleT += dt
            if (ellenCofeDirector.ready) {
                val rad = Math.toRadians((yaw + ellenCofeDirector.rootYawOff).toDouble())
                val c = cos(rad).toFloat()
                val sn = sin(rad).toFloat()
                val rootM = FloatArray(16)
                rootM[0] = c;  rootM[1] = 0f; rootM[2] = -sn; rootM[3] = 0f
                rootM[4] = 0f; rootM[5] = 1f; rootM[6] = 0f;  rootM[7] = 0f
                rootM[8] = sn; rootM[9] = 0f; rootM[10] = c;  rootM[11] = 0f
                rootM[12] = ellenCofeDirector.rootOffX
                rootM[13] = 0f
                rootM[14] = ellenCofeDirector.rootOffZ
                rootM[15] = 1f
                if (tm.hasComponent(ch.root)) tm.setTransform(tm.getInstance(ch.root), rootM)
                ellenCofeDirector.step(idleT, dt, engine, talking, thinking, yawVel) { ev ->
                    tell { onVoiceEvent?.invoke(ev) }
                }
            } else {
                val kSpring = 48f
                val damping = 7.5f
                staticTapVel += (-kSpring * staticTapBounce - damping * staticTapVel) * dt
                staticTapBounce += staticTapVel * dt
                if (kotlin.math.abs(staticTapBounce) < 0.0004f && kotlin.math.abs(staticTapVel) < 0.002f) {
                    staticTapBounce = 0f; staticTapVel = 0f
                }
                staticTapWiggle *= exp(-4.8f * dt)
                val rad = Math.toRadians((yaw + rootYawOff + sin(idleT * 12f) * 3.0f * staticTapWiggle).toDouble())
                val c = cos(rad).toFloat()
                val sn = sin(rad).toFloat()
                val rootM = FloatArray(16)
                rootM[0] = c * modelScale;  rootM[1] = 0f;         rootM[2] = -sn * modelScale; rootM[3] = 0f
                rootM[4] = 0f;              rootM[5] = modelScale; rootM[6] = 0f;               rootM[7] = 0f
                rootM[8] = sn * modelScale; rootM[9] = 0f;         rootM[10] = c * modelScale;  rootM[11] = 0f
                rootM[12] = modelTx + rootOffX
                rootM[13] = modelTy + if (rigReady) 0f else (sin(idleT * 1.4f) * 0.009f + staticTapBounce.coerceIn(-0.04f, 0.09f))
                rootM[14] = modelTz + rootOffZ
                rootM[15] = 1f
                if (tm.hasComponent(ch.root)) tm.setTransform(tm.getInstance(ch.root), rootM)
                if (rigReady) stepChatbotRig(idleT, dt)
            }
        }
        if (ch.instance.skinCount > 0 || cur >= 0) {
            a.updateBoneMatrices()
        }
        updateProp(dt)
        frameShot(dt)

        updateFace(t, dt)
        snow.update(engine, scene, if (standAt < 0f || t < standAt) -1f else t - standAt)
        updateAnger(t)
    }

    /** Começa a reação de um toque; false = este modelo não tem a animação. */
    private fun touched(spot: HyokaLines.Spot, t: Float): Boolean {
        if (spot == HyokaLines.Spot.HAIR) hairSide = CompanionTouch.side(yaw)
        val name = runCatching { touchScene(spot) }.getOrDefault("").let { if (spot == HyokaLines.Spot.HAIR) CompanionTouch.sided(it, hairSide) else it }; val s = CompanionTouch.SCENES[name] ?: return false
        if (!anims.containsKey(name)) return false
        play(name, t, 0.35f, false); touchSayAt = t + s.voiceAt; nextLook = t + 9f; markAnger(t)
        return true
    }
    private fun markAnger(t: Float) { touchNow?.mark?.let { angerFrom = t + it.start; angerUntil = t + it.endInclusive } }

    private fun updateAnger(t: Float) {
        val a = when {
            t < angerFrom || t > angerUntil + 0.3f -> 0f
            t < angerFrom + 0.15f -> (t - angerFrom) / 0.15f
            t > angerUntil -> 1f - (t - angerUntil) / 0.3f
            else -> 1f
        }
        if (a <= 0f || headEntity == 0) { if (angerMark.value != null) angerMark.value = null; return }
        val tm = engine.transformManager
        val w = FloatArray(16); tm.getWorldTransform(tm.getInstance(headEntity), w)
        val r = rot3(w)
        //testa, do lado direito da tela (lado esquerdo dela), um pouco pra frente
        //(olhando por cima do ombro, do lado que a pessoa está vendo)
        val ox = if (touchNow != null && touchNow in CompanionTouch.HAIR.values) 0.062f * hairSide else 0.062f; val oy = 0.165f; val oz = 0.07f
        val p = doubleArrayOf(
            (w[12] + r[0] * ox + r[3] * oy + r[6] * oz).toDouble(),
            (w[13] + r[1] * ox + r[4] * oy + r[7] * oz).toDouble(),
            (w[14] + r[2] * ox + r[5] * oy + r[8] * oz).toDouble()
        )
        val view = DoubleArray(16).also { camera.getViewMatrix(it) }
        val proj = DoubleArray(16).also { camera.getProjectionMatrix(it) }
        val eye = DoubleArray(3).also { camera.getPosition(it) }
        //o símbolo é da testa: de lado ele vai sumindo, e de costas a cabeça fica na frente dele
        val shown = a * facing(doubleArrayOf(p[0] - w[12] - r[3] * 0.14f, p[1] - w[13] - r[4] * 0.14f, p[2] - w[14] - r[5] * 0.14f), doubleArrayOf(eye[0] - p[0], eye[1] - p[1], eye[2] - p[2]))
        if (shown <= 0f) { if (angerMark.value != null) angerMark.value = null; return }
        val c = toScreen(p, view, proj) ?: run { angerMark.value = null; return }
        val up = toScreen(doubleArrayOf(p[0], p[1] + 0.045, p[2]), view, proj) ?: return
        //pulsando (o "tique" de raiva de anime) e aparecendo com um pulinho
        val pop = if (t - angerFrom < 0.25f) 0.6f + 0.4f * ((t - angerFrom) / 0.25f) else 1f
        val pulse = 1f + 0.16f * sin((t - angerFrom) * 11f)
        angerMark.value = floatArrayOf(c[0], c[1], kotlin.math.abs(c[1] - up[1]) * pop * pulse, shown)
    }

    /** 1 = virado para a câmera, 0 = escondido atrás da cabeça */
    private fun facing(out: DoubleArray, eye: DoubleArray): Float {
        fun len(v: DoubleArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]).coerceAtLeast(1e-9)
        val d = ((out[0] * eye[0] + out[1] * eye[1] + out[2] * eye[2]) / (len(out) * len(eye))).toFloat()
        val u = ((d - 0.04f) / 0.26f).coerceIn(0f, 1f); return u * u * (3f - 2f * u)
    }

    private fun tell(cb: (() -> Unit)?) { if (cb != null) android.os.Handler(android.os.Looper.getMainLooper()).post { cb() } }

    private fun waveNow() = runCatching { hello() }.getOrDefault(1) == 1
    private fun wave(t: Float) {
        setPhase(Phase.WAVE, t)
        val name = runCatching { helloScene() }.getOrNull(); val own = name?.takeIf { anims.containsKey(it) }?.let { CompanionHello.SCENES[it] }
        if (own == null) { play("wave", t, 0.45f, false); greet(); return }
        //uma animação só para esta fala: a voz entra quando o primeiro gesto está chegando
        val voice = runCatching { helloBeats() }.onFailure { Logger.warning(tag, "greeting timing unavailable", it) }.getOrNull()
        play(name, t, 0.45f, false)
        helloNow = own; helloWarp = own.warp(voice?.first, voice?.second ?: 0f); helloSayAt = t + own.voiceAt(voice?.first)
    }

    private fun greet() {
        if (greeted) return
        greeted = true
        tell(onGreeting)
    }

    // ---------------------------------------------------------------------------------------------
    // rosto: piscar sempre, boca com a voz, carinha feliz nos pulinhos

    private fun updateFace(t: Float, dt: Float) {
        if (faceEntities.isEmpty()) return
        voiceMouth[0] = 0f; voiceMouth[1] = 0f
        //a boca só segue o som de verdade da voz: em silêncio fica fechada
        if (talking) runCatching { mouthShape(voiceMouth) }
        //no susto ela abre os olhos e a boquinha, e aos poucos volta ao normal quando vê quem é
        var scared = 0f
        if (phase == Phase.STAND) {
            val u = t - phaseStart
            val w = startle.wideUntil; scared = if (u < 0.03f) 0f else if (u < w) 1f else (1f - (u - w) / 0.4f).coerceIn(0f, 1f)
            val gasp = (u - 0.05f) / 0.75f
            if (gasp in 0f..1f) { voiceMouth[0] = max(voiceMouth[0], 0.34f * sin(gasp * PI.toFloat())); if (!talking) voiceMouth[1] = -0.7f }
        }
        //o botão se abriu na frente dela: um "ó" de encanto
        if (errand.gasp > 0f) { voiceMouth[0] = max(voiceMouth[0], 0.42f * errand.gasp); if (!talking) voiceMouth[1] = -0.6f }
        val greeting = helloNow; val g = if (greeting != null) clock(t) else 0f
        val reacting = touchNow; val rt = if (reacting != null) clock(t) else 0f
        if (reacting?.wide(rt) == true) scared = max(scared, 0.8f)
        val mad = if (reacting?.mad(rt) == true) 1f else 0f
        val shut = t in eyesShutFrom..eyesShutUntil || reacting?.eyesShut(rt) == true || errand.eyesClosed || greeting?.eyesShut(g) == true ||
            (phase == Phase.STAND && (t - standAt in SHAKE_FROM..SHAKE_TO || startle.eyesShut(t - phaseStart)))
        val glad = t in happyFrom..happyUntil || errand.glad || greeting?.happy(g) == true || reacting?.joy(rt) == true
        val winking = t in winkFrom..winkUntil || errand.aiming || greeting?.winking(g) == true || reacting?.winking(rt) == true
        if (!faceTried && face.ready) {
            faceTried = true
            faceLive = runCatching {
                val rm = engine.renderableManager
                val e = faceEntities.getValue("e0m0")
                face.bind(engine, rm.getMaterialInstanceAt(rm.getInstance(e), 0))
            }.onFailure { Logger.warning(tag, "animated face unavailable", it) }.getOrDefault(false)
            if (faceLive && faceKey != "e0m0") {
                scene.addEntity(faceEntities.getValue("e0m0")); faceEntities[faceKey]?.let { scene.remove(it) }; faceKey = "e0m0"
            }
        }
        if (faceLive) {
            val smile = if (mad > 0f) -1f else if (errand.aiming || greeting != null || (winkUntil >= 0f && t in winkFrom - 0.2f..winkUntil + 0.8f)) 0.9f else if (phase == Phase.LIVE) 0.45f else 0.2f
            face.update(engine, t, dt, voiceMouth[0], voiceMouth[1], glad, shut, winking, smile,
                //no tchauzinho, calada, é só um sorriso aberto: a boca parada bem aberta parecia fala sem som
                if (errand.glad) 0.34f else 0.62f, talking, scared, if (phase == Phase.SIT) 1f else 0f, mad)
            return
        }
        // ---------- reserva: uma malha por expressão ----------
        if (t >= nextBlink) {
            blinkEnd = t + 0.12f
            nextBlink = if (Random.nextFloat() < 0.18f) t + 0.32f else t + 2.2f + Random.nextFloat() * 3.6f
        }
        mouth += (voiceMouth[0] - mouth) * (1f - exp(-dt * 22f))
        val key = when {
            glad && !talking -> "happy"
            else -> "e${if (t < blinkEnd || shut) 1 else 0}m${when { mouth < 0.16f -> 0; mouth < 0.48f -> 1; else -> 2 }}"
        }
        if (key != faceKey) {
            val next = faceEntities[key] ?: return
            //coloca a expressão nova antes de tirar a velha: nunca fica um quadro sem rosto
            scene.addEntity(next)
            faceEntities[faceKey]?.let { scene.remove(it) }
            faceKey = key
        }
    }

    // ---------------------------------------------------------------------------------------------
    // o botão que ela traz

    /** Metade da largura que a câmera mostra na distância dela (metros). */
    private fun halfWidth(): Float = 0.249f * 3.86f * vpW / max(1, vpH)

    /** Começa a cena (só se ela já estiver de pé e à toa). */
    fun startErrand(tone: com.russoviller.cryogenic.assistant.Tone): Boolean {
        if (phase != Phase.LIVE || errand.active || !prop.ready || errand.paths.isEmpty() || !CompanionErrand.CLIPS.all { anims.containsKey(it) }) return false
        yaw = ((yaw + 180f) % 360f + 360f) % 360f - 180f
        errandClip = ""; errand.start(yaw, tone)
        return true
    }
    /** Abre a palma da mão com o botão Jogar (só se ela já estiver de pé e à toa). */
    fun startOffer(): Boolean {
        if (phase != Phase.LIVE || errand.active || !prop.ready || !CompanionErrand.PLAY_CLIPS.all { anims.containsKey(it) }) return false
        yaw = ((yaw + 180f) % 360f + 360f) % 360f - 180f
        errandClip = ""; errand.offer(yaw)
        return true
    }
    val standing: Boolean get() = phase == Phase.LIVE && !errand.active
    /** Pulinho de comemoração assim que ela estiver no lugar. */
    fun celebrate() { celebrateSoon = true }
    @Volatile private var celebrateSoon = false

    /** Texto do botão agora ([next] = só no próximo clique, com a onda que sai do dedo). */
    fun propLabel(ink: android.graphics.Bitmap, next: Boolean) = prop.label(ink, next)

    private fun boneMatrix(name: String, out: FloatArray): Boolean {
        val tm = engine.transformManager
        tm.getWorldTransform(tm.getInstance(hitBones[name] ?: return false), out)
        return true
    }

    /** As mãos seguram e o dedo empurra de verdade: a posição dele sai dos ossos deste quadro. */
    private fun updateProp(dt: Float) {
        val b = errand.button
        val pointing = errand.active && boneMatrix("RightIndex2", finger)
        if (pointing) b.fingertip(finger, fingertip)
        val show = errand.active && b.visible && boneMatrix("LeftHand", handL) && boneMatrix("RightHand", handR) &&
            b.update(dt, handL, handR, if (pointing) fingertip else null, propM)
        prop.update(engine, scene, b, if (show) propM else null, errand.installing, if (pointing) fingertip else null, dt)
    }

    /** Com o botão Jogar a câmera chega mais perto, bem devagar, e volta quando ela guarda ele. */
    private var near = 0f
    private var nearVel = 0f
    private fun frameShot(dt: Float) {
        val to = if (errand.active && errand.close) 1f else 0f
        if (to == 0f && near == 0f) return
        //mola sem passar do ponto: sai e chega macia
        val w = 2.3f; val e = exp(-w * dt); val d = near - to; val q = (nearVel + w * d) * dt
        nearVel = (nearVel - w * q) * e; near = to + (d + q) * e
        if (to == 0f && near < 0.0005f && kotlin.math.abs(nearVel) < 0.001f) { near = 0f; nearVel = 0f }
        fun mix(a: Double, b: Double) = a + (b - a) * near
        if (anims.isEmpty()) {
            camera.lookAt(mix(0.0, 0.04), mix(0.96, 1.24), mix(4.35, 3.05), mix(0.0, 0.02), mix(0.88, 1.15), 0.0, 0.0, 1.0, 0.0)
        } else {
            camera.lookAt(mix(0.0, 0.06), mix(0.98, 1.10), mix(4.2, 3.22), mix(0.0, 0.06), mix(0.80, 0.97), mix(0.25, 0.28), 0.0, 1.0, 0.0)
        }
    }

    /** Giro em Y em volta do ponto (0, 0, z). */
    private fun yawAround(out: FloatArray, yawDeg: Float, z: Float) {
        val r = Math.toRadians(yawDeg.toDouble())
        val c = cos(r).toFloat(); val sn = sin(r).toFloat()
        out.fill(0f)
        out[0] = c; out[2] = -sn
        out[5] = 1f
        out[8] = sn; out[10] = c
        out[12] = -sn * z; out[14] = z - c * z; out[15] = 1f
    }

    /** Recomeça a cena de entrada. */
    fun replay() {
        startNanos = 0L; lastNanos = 0L; greeted = false; startledSaid = false; seenSaid = false; helloUntil = -1f; helloNow = null; helloSayAt = -1f
        phase = if (anims.isEmpty()) Phase.LIVE else Phase.SIT; phaseStart = 0f; nextCount = 0f; lastTalk = 0f; standAt = -1f; cur = -1; happyUntil = -1f; eyesShutUntil = -1f; touchSayAt = -1f;countSayAt = -1f; pointAt = -1f; heartAt = -1f; winkFrom = -1f; winkUntil = -1f; errand.cancel(); errandClip = ""; angerUntil = -1f; reaction = null; angerMark.value = null
        staticTapBounce = 0f; staticTapVel = 0f; staticTapWiggle = 0f; idleT = 0f; staticGreetingAt = if (anims.isEmpty()) 0.4f else -1f
        if (ellenCofeDirector.ready) ellenCofeDirector.reset(0f)
        motion?.reset(); yaw = 0f; yawVel = 0f; yawShown = 0f; near = 0.001f; nearVel = 0f
    }

    fun destroy() {
        pause()
        uiHelper.detach()
        character?.let { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        snow.leave(scene)
        sofa?.let { assetLoader.destroyAsset(it) }
        snow.destroy(engine)
        prop.leave(scene)
        prop.destroy(engine)
        errand.cancel()
        character = null; sofa = null
        face.destroy(engine)
        faceEntities.clear()
        resourceLoader.destroy()
        assetLoader.destroy()
        materials.destroyMaterials()
        materials.destroy()
        scene.remove(keyLight)
        scene.remove(fillLight)
        scene.remove(rimLight)
        scene.indirectLight = null
        engine.destroyEntity(keyLight)
        engine.destroyEntity(fillLight)
        engine.destroyEntity(rimLight)
        EntityManager.get().destroy(keyLight)
        EntityManager.get().destroy(fillLight)
        EntityManager.get().destroy(rimLight)
        indirectLight?.let { engine.destroyIndirectLight(it) }
        swapChain?.let { engine.destroySwapChain(it) }
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }
}
