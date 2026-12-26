package com.russoviller.cryogenic.assistant.providers

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.russoviller.cryogenic.assistant.AiMessage
import com.russoviller.cryogenic.assistant.AiProvider
import com.russoviller.cryogenic.assistant.AssistantException
import com.russoviller.cryogenic.assistant.DeviceHardware
import com.russoviller.cryogenic.assistant.Lang
import com.russoviller.cryogenic.assistant.ZhWords
import com.russoviller.cryogenic.assistant.LocalModel
import com.russoviller.cryogenic.assistant.LocalModels
import com.russoviller.cryogenic.assistant.ProviderKind
import com.russoviller.cryogenic.assistant.ProviderState
import com.russoviller.cryogenic.utils.logging.Logger
import com.russoviller.cryogenic.assistant.ChatLedger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * IA no próprio Android com o LiteRT-LM do Google (Gemma 4 / Qwen 3, formato .litertlm).
 * Roda na CPU (não disputa a GPU com o 3D da personagem) numa única thread de fundo.
 * O motor fica carregado enquanto a sala está aberta, e a conversa também: cada resposta lê só a mensagem nova.
 */
class OnDeviceProvider(private val context: Context) : AiProvider {
    override val id = "on_device"
    override val displayName get() = Lang.say("IA no aparelho", "On-device AI", "设备上的 AI", "AI trên máy")
    override val kind = ProviderKind.LOCAL

    private val lock = Mutex()
    private var engine: Engine? = null
    @Volatile private var loadedModel: LocalModel? = null
    /** a conversa que continua aberta entre uma resposta e outra, e o que ela já sabe */
    @Volatile private var conversation: Conversation? = null
    private val ledger = ChatLedger()
    @Volatile private var generating = false
    /** o Engine atual já respondeu alguma conversa (ver LocalModel.freshEngine) */
    private var engineUsed = false

    /**
     * Uma thread só dela, com prioridade um pouco menor que o normal (as threads do motor herdam): enquanto o modelo pensa, a
     * voz, o 3D e a live passam na frente.
     */
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread({ runCatching { android.os.Process.setThreadPriority(LLM_PRIORITY) }; r.run() }, "HyokaLLM").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val hw by lazy { DeviceHardware.detect(context) }

    /** Modelo escolhido à mão (null = automático). */
    @Volatile var preferred: LocalModel? = null

    /** O escolhido à mão, se ainda estiver instalado. */
    fun chosen(): LocalModel? = preferred?.takeIf { it.isInstalled(context) }
    fun modelToUse(): LocalModel? = chosen() ?: LocalModels.bestInstalled(context, hw)
    /** O modelo que está mesmo aberto no motor (o que escreveu a última resposta). */
    val loaded: LocalModel? get() = loadedModel

    private val supported: Boolean by lazy {
        //o LiteRT-LM só tem biblioteca nativa para arm64
        hw.is64Bit && android.os.Build.SUPPORTED_64_BIT_ABIS.any { it == "arm64-v8a" }
    }

    override suspend fun state(): ProviderState = withContext(Dispatchers.IO) {
        if (!supported) return@withContext ProviderState.Unavailable(Lang.say("A IA no aparelho precisa de um celular arm64 (64 bits).", "On-device AI needs an arm64 (64-bit) phone.", "设备上的 AI 需要 arm64（64 位）手机。", "AI trên máy cần điện thoại arm64 (64-bit)."))
        val model = modelToUse()
        if (model != null) ProviderState.Ready(model.shortLabel)
        else LocalModels.recommended(hw).let { ProviderState.NeedsModel(it.label, it.sizeBytes) }
    }

    private fun ensureEngine(model: LocalModel): Engine {
        engine?.let { if (loadedModel == model && !(model.freshEngine && engineUsed)) return it }
        engineUsed = false
        release()
        Logger.info("OnDeviceAI", "Loading ${model.fileName} (${hw.summary()})")
        //4 threads nos núcleos rápidos: com mais que isso ele não anda mais rápido e tira CPU da voz e da live
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        val e = Engine(
            EngineConfig(
                modelPath = model.file(context).absolutePath,
                backend = Backend.CPU(threads),
                cacheDir = LocalModels.engineCache(context).absolutePath
            )
        )
        val from = System.currentTimeMillis()
        e.initialize()
        Logger.info("OnDeviceAI", "Loaded in ${System.currentTimeMillis() - from} ms")
        engine = e; loadedModel = model
        return e
    }

    override suspend fun reply(history: List<AiMessage>, onPartial: (String) -> Unit): String =
        converse(history.firstOrNull { it.role == AiMessage.Role.SYSTEM }?.text.orEmpty(), history.filter { it.role != AiMessage.Role.SYSTEM }, emptyList(), Lang.now, onPartial)

    private fun load(model: LocalModel): Engine = try { ensureEngine(model) } catch (t: Throwable) {
        release()
        throw AssistantException(Lang.say("Não foi possível carregar o modelo local", "Could not load the local model", "无法加载本地模型", "Không thể tải mô hình AI trên máy") + " (${t.message ?: t.javaClass.simpleName}).", t)
    }

    /** Abre uma conversa que já começa sabendo [system] e [seen]; [ahead] = lê tudo agora, sem esperar a pergunta. */
    private fun openConversation(model: LocalModel, system: String, seen: List<AiMessage>, ahead: Boolean): Conversation {
        dropConversation()
        val llm = load(model)
        val conv = llm.createConversation(
            ConversationConfig(
                systemInstruction = Contents.of(system),
                initialMessages = ChatLedger.merged(seen).map { if (it.role == AiMessage.Role.USER) Message.user(it.text) else Message.model(it.text) },
                //os Qwen inventam palavras quando ficam soltos demais
                samplerConfig = if (model.name.startsWith("QWEN")) SamplerConfig(20, 0.8, 0.6, 0) else SamplerConfig(40, 0.95, 0.8, 0),
                prefillPrefaceOnInit = ahead,
                thinkingConfig = ThinkingConfig(false)
            )
        )
        conversation = conv; engineUsed = true
        ledger.open(system, seen)
        return conv
    }

    private fun dropConversation() {
        val c = conversation; conversation = null; ledger.reset()
        runCatching { c?.close() }
    }

    /** O chat foi limpo: a próxima resposta começa do zero. */
    suspend fun newChat() { lock.withLock { withContext(worker) { dropConversation() } } }

    /** Conversa comprida demais para o que o modelo guarda de uma vez. */
    private fun full(c: Conversation) = runCatching { c.getTokenCount() }.getOrDefault(0) > MAX_TOKENS

    /** Sem memória sobrando, carregar antes da hora faria o Android fechar outros apps (ou este). */
    private fun crowded(): Boolean = runCatching {
        val m = android.app.ActivityManager.MemoryInfo().also { (context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(it) }
        m.lowMemory
    }.getOrDefault(false)

    /**
     * Deixa o modelo carregado e com as instruções já lidas antes da pergunta: a resposta começa logo depois que ela chega.
     * [turns] = a conversa até agora (se a aberta não servir mais, a nova já nasce sabendo).
     */
    suspend fun warm(system: String, turns: List<AiMessage>) {
        if ((engine == null && crowded()) || !lock.tryLock()) return
        try {
            withContext(worker) {
                val model = modelToUse() ?: return@withContext
                val c = conversation
                val probe = turns + AiMessage(AiMessage.Role.USER, "?")
                if (c != null && loadedModel == model && !full(c) && ledger.missing(system, probe) != null) return@withContext
                val at = System.currentTimeMillis()
                runCatching { openConversation(model, system, ChatLedger.split(turns.takeLast(KEEP)).first, true) }
                    .onSuccess { Logger.info("OnDeviceAI", "Ready ahead of the question in ${System.currentTimeMillis() - at} ms") }
                    .onFailure { Logger.warning("OnDeviceAI", "Warm up failed", it); dropConversation() }
            }
        } finally { lock.unlock() }
    }

    /**
     * Responde à última mensagem de [turns] na mesma conversa de antes, lendo só o que é novo. [facts] = o que ela precisa saber
     * para esta resposta (guia, wiki, memória); o que já foi contado nesta conversa não é repetido.
     */
    suspend fun converse(system: String, turns: List<AiMessage>, facts: List<String>, lang: Lang, onPartial: (String) -> Unit): String = lock.withLock {
        withContext(worker) {
            val model = modelToUse() ?: throw AssistantException(Lang.say("Nenhum modelo local baixado ainda.", "No local model downloaded yet.", "还没有下载本地模型。", "Chưa tải mô hình AI nào trên máy."))
            val upTo = turns.indexOfLast { it.role == AiMessage.Role.USER }
            if (upTo < 0) throw AssistantException(Lang.say("Mensagem vazia.", "Empty message.", "消息是空的。", "Tin nhắn trống."))
            val talk = turns.take(upTo + 1)
            val strayHan = model == LocalModel.QWEN3_17B && lang != Lang.ZH
            var retried = false
            val asked = System.currentTimeMillis(); var began = 0L
            while (true) {
                var conv = conversation?.takeIf { loadedModel == model && !full(it) }
                var news = if (conv == null) null else ledger.missing(system, talk)
                if (conv == null || news == null) {
                    val (seen, open) = ChatLedger.split(talk.takeLast(KEEP + 1))
                    conv = openConversation(model, system, seen, false)
                    news = open
                }
                //cópia de antes da pergunta: se a pessoa parar a resposta no meio, é dela que a conversa continua
                val spare = if (model.freshEngine) null else runCatching { conv.clone() }.getOrNull()
                val sb = StringBuilder()
                var finished = false
                generating = true
                try {
                    conv.sendMessageAsync(ledger.compose(news, facts, lang)).collect { msg ->
                        val chunk = msg.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
                        if (chunk.isEmpty()) return@collect
                        if (began == 0L) began = System.currentTimeMillis()
                        //alguns modelos mandam o texto inteiro a cada pedaço, outros só o pedaço novo
                        if (sb.isNotEmpty() && chunk.startsWith(sb)) { sb.setLength(0); sb.append(chunk) } else sb.append(chunk)
                        onPartial(clean(sb.toString(), strayHan))
                    }
                    finished = true
                    //o que fica guardado na conversa é igual ao que foi para a tela, senão ela abriria outra a cada pergunta
                    val answer = clean(sb.toString(), strayHan).let { if (lang == Lang.ZH) ZhWords.written(it) else it }
                    ledger.learned(news, facts, answer)
                    Logger.info("OnDeviceAI", "${model.shortLabel}: first word in ${began - asked} ms, ${answer.length} letters in ${System.currentTimeMillis() - began} ms")
                    return@withContext answer
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    //a conversa aberta pode ter estragado (cheia, cortada...): tenta uma vez com uma nova, se ela ainda não falou nada
                    if (sb.isNotEmpty() || retried) throw AssistantException(Lang.say("A IA local falhou", "The local AI failed", "本地 AI 出错了", "AI trên máy gặp lỗi") + ": ${t.message ?: t.javaClass.simpleName}", t)
                    Logger.warning("OnDeviceAI", "Conversation failed, opening another", t)
                } finally {
                    generating = false
                    if (finished) runCatching { spare?.close() }
                    else {
                        runCatching { conv.close() }
                        if (spare != null) conversation = spare else { conversation = null; ledger.reset() }
                    }
                }
                retried = true
                dropConversation()
            }
            @Suppress("UNREACHABLE_CODE") ""
        }
    }

    /**
     * Tira raciocínio escondido, marcas de fim de turno e enfeites que ela não usa (a resposta é falada). [strayHan] = tira também
     * os ideogramas que o Qwen pequeno deixa escapar no meio de outro idioma.
     */
    private fun clean(t: String, strayHan: Boolean): String = t
        .replace(THINKING, "")
        .replace("<end_of_turn>", "").replace("<|im_end|>", "").replace("<|endoftext|>", "")
        .replace("**", "").replace(SYMBOLS, "")
        .let { if (strayHan) it.replace(HAN, "") else it }
        .trim()

    override fun cancel() { if (generating) runCatching { conversation?.cancelProcess() } }

    override fun release() {
        dropConversation()
        runCatching { engine?.close() }
        engine = null; loadedModel = null
    }

    /** Libera o modelo só depois que a geração em andamento terminar (fechar no meio derruba o app). */
    suspend fun releaseSafely() {
        cancel()
        lock.withLock { withContext(worker) { release() } }
    }

    private companion object {
        /** um pouco abaixo do normal, sem cair no grupo de segundo plano (que só usa os núcleos lentos) */
        const val LLM_PRIORITY = 4
        /** os modelos guardam 4096 tokens: passou disto, a próxima conversa recomeça só com as últimas mensagens */
        const val MAX_TOKENS = 3000
        const val KEEP = 8
        val THINKING = Regex("(?s)<think>.*?(</think>|$)")
        val SYMBOLS = Regex("(?![°©®])\\p{So}|[\\x{1F000}-\\x{1FFFF}\\x{FE0F}\\x{200D}]")
        val HAN = Regex("[\\x{3400}-\\x{4DBF}\\x{4E00}-\\x{9FFF}]+")
    }
}
