package com.russoviller.cryogenic.assistant

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Uma versão instalada, só com o que interessa para achar qual abrir. [time] = quando foi instalada (ms). */
data class InstalledGame(val name: String, val minecraft: String?, val loader: String?, val time: Long = 0L)

/** Uma versão que a pessoa pediu para abrir nesta conversa; a lista fica na ordem dos pedidos. */
data class Asked(val name: String, val cancelled: Boolean = false)

/** "Aperta Jogar pra mim", "entra na versão que você acabou de instalar", "abre a 26.4": o pedido de abrir o jogo. */
object PlayIntent {
    /**
     * [version] = versão do Minecraft citada; [just] = a que ela acabou de instalar; [words] = as palavras do pedido, para achar
     * a versão pelo nome; [pick] = escolheu pela posição na lista que ela falou (-1 = a última); [again] = pediu para instalar de
     * novo o que ela acabou de instalar; [recall] = uma versão lembrada ("a primeira que eu pedi"); [tell] = só quer saber qual foi,
     * não é para abrir; [which] = quer abrir uma versão, mas não deu pra saber qual: ela pergunta; [among] = as versões que
     * combinam com o nome falado, quando quem procurou já achou (o chinês não tem palavras separadas para [words]).
     */
    data class Play(
        val version: String? = null, val loader: String? = null, val just: Boolean = false, val words: Set<String> = emptySet(),
        val pick: Int? = null, val name: String? = null, val again: Boolean = false,
        val recall: Recall? = null, val tell: Boolean = false, val which: Boolean = false, val among: List<String> = emptyList()
    )

    /**
     * Uma versão apontada pela memória: [pos] 0 = a primeira, 1 = a segunda..., [LAST] = a última, [BEFORE] = a de antes dela,
     * [OTHER] = "a outra". [said] = a pessoa falou do pedido ("que eu pedi", "que você abriu"), não só "a primeira".
     */
    data class Recall(val from: From, val pos: Int, val said: Boolean) { enum class From { ASKED, CANCELLED, INSTALLED } }
    const val LAST = -1
    const val BEFORE = -2
    const val OTHER = -3

    /**
     * Abrir o jogo está em assunto. [offered] = a versão que um "sim" (ou um "aperta também") abre; [asked] = ela fez mesmo a
     * pergunta, então um "sim" solto vale; [choices] = as versões que ela acabou de listar; [opening] = o assunto é qual versão
     * abrir, então só o nome ("a de Survival Técnico") já é o pedido; [quiet] = ninguém está falando disso agora, mas ela instalou
     * [offered] há pouco: é essa que um "abre pra mim" quer.
     */
    data class Topic(val offered: String? = null, val asked: Boolean = false, val choices: List<String> = emptyList(), val opening: Boolean = false, val quiet: Boolean = false)

    private val open = Regex("\\b(abr[aei]|abrir|abri|inici[ae]|iniciar|inicializ[ae]|comec[ae]|rod[ae]|rodar|entr[ae]|entrar|execut[ae]|executar|ligu?[ae]|ligar|open|launch|start|run|enter|boot)\\b")
    private val press = Regex("\\b(apert[ae]|apertar|clica|clique|clicar|toc[ao]|toque|tocar|da play|de play|dar play|press|tap|click|hit)\\b")
    private val gameplay = Regex("\\b(jog[aeo]|jogue|jogar|play)\\b")
    private val want = Regex("\\b(quero|queria|bora|vamos|vamo|vou|deixa eu|me deixa|partiu|simbora|i want|i wanna|let s|let me|lets)\\b")
    private val justNow = Regex("\\b(acab(ou|aste|o|amos) de (instalar|baixar|colocar|por|botar)|(que|q) (voce |vc |ce |tu |a gente |ela )?(ja |agora |me )?(instalou|baixou|instalaste|botou|colocou)|recem (instalad|baixad)[ao]|(just|you|have) (just |ve |have )?(installed|downloaded)|(ultima|ultimo|last)( versao| one| version)? (instalad[ao]|(que|q) (voce |vc |ce )?instalou|installed)|(foi|ta|esta) (recem )?instalad[ao] agora" +
        "|(que|q) (eu |a gente )?(ja |te |lhe |acabei de |tinha )*(pedi|pedir|mandei|mandar|falei|disse|pedido) ((pra|para|p|de|pro) )?((voce|vc|ce|tu|ela|te|ti) )?(instalar|baixar|colocar|botar|por)|(i|you) (just )?(asked|told) (you |me )?to (install|download))\\b")
    private val installing = Regex("\\b(instal[ae]|instalar|reinstal[ae]|baix[ae]|baixar|install|download)\\b")
    private val game = Regex("\\b(jogo|joguinho|game|minecraft|mine|minezinho)\\b")
    private val mine = Regex("\\b(minha|meu|my) (versao|version|jogo|game|modpack|mine)\\b|\\b(versao|version) (atual|selecionada|de sempre|current)\\b|\\b(essa|esta|dessa|nessa|that|this) (versao|version|one)\\b")
    private val howTo = Regex("\\b(como|onde|aonde|qual|quais|o que e|que e|por que|porque|quando|how|where|what|which|why|when)\\b")
    private val polite = Regex("\\b((pra|para|por|p) (mim|eu|min|nois|nos|gente)|for me|(voce|vc|ce) (pode|consegue|poderia)|pode (abrir|iniciar|entrar|apertar|clicar|rodar)|consegue (abrir|iniciar|entrar|apertar|clicar|rodar)|tem como (voce|vc)|quero que (voce|vc)|can you|could you)\\b")
    private val no = Regex("\\b(nao|don t|dont|do not|never|nunca) (quero|precisa|preciso|abr|inici|entr|apert|cliqu|clic|rod|jog|want|open|launch|start|play|press)")
    private val never = Regex("^(nao|nop|nope|no|nah|deixa|deixa pra la|esquece|cancela|cancel|forget it|never ?mind|agora nao|depois)\\b")
    private val yes = Regex("^(sim|s|ss|isso|isso mesmo|pode|pode ser|pode sim|quero|quero sim|claro|bora|ok|okay|beleza|blz|manda|manda ver|aham|uhum|vai|fechou|com certeza|por favor|yes|yep|yeah|sure|please|do it|go ahead|let s go|lets go)\\b")
    /** Outras coisas que também se abrem: não é o jogo. */
    private val other = Regex("\\b(config[a-z]*|ajustes?|settings?|aba|abas|menu|tela|site|link|pagina|page|mapas?|mundos?|worlds?|servidor|servidores|server|servers|live|lives|discord|youtube|tiktok|chat|pastas?|folder|arquivos?|files?|musica|music|mods?|texturas?|shaders?|skins?|contas?|account|loja|portal|bau|porta|chest|door|amig[a-z]*|friends?|online|multiplayer|call|gravacao|video|navegador|browser|instagram|curseforge|modrinth|comigo|with me)\\b")
    private val filler = ("a o e as os um uma na no nas nos da do de das dos em com pra para pro por mim eu min me nos nois gente voce vc ce tu ela ele esse essa este esta isso aquele aquela dessa desse nessa nesse agora entao ai la aqui ja so logo sim " +
        "tambem tb tbm ta to tou te lhe ok pode ser consegue poderia quero queria que vai vou bora vamos vamo manda faz favor pfv pfvr plis please hyoka mano meu minha bem amor linda gata bb fofa cara vei veio ne hein botao tecla opcao " +
        "versao versoes edicao modpack mod pack minecraft mine java launcher jogo joguinho game cryogenic nela nele dela dele nova novo mais recente agr aq aki la mn mno man oh oi ei pf pfr porfavor obg obrigado obrigada valeu vlw princesa gatinha fofinha lindona amore vida bota bote botar poe ponha coloca coloque consegues dai newest latest new right fabric forge neo neoforge quilt acabou acabaste de instalar instalou instalada baixar baixou recem ultima ultimo mesma mesmo atual selecionada " +
        "partiu simbora deixa favorzinho rapidinho direto logo novo novamente outra vez again play the an of on in for with to it this that one version just installed downloaded you your can could want wanna need i my now then also and let s lets last button current pls").split(' ').toSet()

    // ---------------- "a primeira que eu pedi" ----------------
    private const val WHO = "(eu |a gente |nos |voce |vc |ce |tu |ela |i |you |we )?"
    private const val WHICH = "(qual|which|what) (versao|version|delas|one|modpack|jogo|game)? ?(did )?"
    private const val JUST = "(ja |te |lhe |tinha |havia |acabei de |acabou de |acabo de |had |just |first |last |already )*"
    private const val DID = "(pedi|pedir|pediu|pedido|falei|mandei|disse|citei|escolhi|mencionei|comentei|queria|abri|abrir|abriu|abrimos|iniciei|iniciar|iniciou|entrei|entrar|entrou|joguei|jogar|jogamos|rodei|rodou|asked|requested|said|mentioned|wanted|opened|launched|started|played)"
    private const val GAVE_UP = "(cancelei|cancelar|cancelou|desisti|desistir|fechei|fechar|cancelled|canceled|closed)"
    private const val PUT = "(instalei|instalou|baixou|baixei|installed|downloaded)"
    private const val TAIL = "( (pra|para|de|to|for)( (voce|vc|ce|tu|mim|eu|you|me))?( (abrir|iniciar|entrar|rodar|jogar|open|launch|start|play))?)?( (la )?(no|at the|in the) (comeco|inicio|start|beginning))?( (primeiro|antes|first|before))?"
    private val iAsked = Regex("\\b(que|q|that|which) $WHO$JUST$DID$TAIL\\b|\\b(i|you|we) $JUST(asked|requested|said|mentioned|opened|launched|started|played)$TAIL\\b|\\b(pedida|pedido|aberta|citada|requested|opened) (primeiro|antes|por mim|first|before)\\b|\\b$WHICH$WHO$JUST$DID$TAIL\\b")
    private val iGaveUp = Regex("\\b(que|q|that|which) $WHO$JUST$GAVE_UP\\b|\\b(i|you) $JUST(cancelled|canceled|closed)\\b|\\b(cancelada|cancelled) ?(antes|before)?\\b|\\b$WHICH$WHO$JUST$GAVE_UP\\b")
    private val iPut = Regex("\\b(que|q|that|which) $WHO$JUST$PUT\\b|\\b(i|you) $JUST(installed|downloaded)\\b")
    private val again = Regex("\\b(de novo|denovo|dnv|novamente|outra vez|mais uma vez|again|once more)\\b")
    private val places = listOf(
        LAST to Regex("\\b(a|o|essa|esse|na|no|da|nessa|nesse|the) (mesm[ao]|same)( one)?( de antes| as before)?\\b"),
        BEFORE to Regex("\\b(penultim[ao]|anterior|de antes|antes d[aeo]ss?[ae]?|antes|previous|before)\\b"),
        0 to Regex("\\b(primeir[ao]|1a|1o|1|first|(do|no|la do|la no) (comeco|inicio)|(the )?(start|beginning))\\b"),
        1 to Regex("\\b(segund[ao]|2a|2o|second)\\b"), 2 to Regex("\\b(terceir[ao]|3a|3o|third)\\b"),
        3 to Regex("\\b(quart[ao]|4a|4o|fourth)\\b"), 4 to Regex("\\b(quint[ao]|5a|5o|fifth)\\b"),
        LAST to Regex("\\b(ultim[ao]|last)\\b"),
        OTHER to Regex("\\b(outr[ao]|other( one)?)\\b(?! coisa| vez)")
    )

    /** Para qual versão da memória a frase aponta (null = nenhuma). */
    private fun recallOf(q: String): Recall? {
        //"a primeira vez que joguei" não é uma versão
        if (Regex("\\bvez(es)?\\b|\\btimes?\\b").containsMatchIn(q.replace(again, " "))) return null
        val c = iGaveUp.containsMatchIn(q); val i = !c && iPut.containsMatchIn(q); val a = !c && !i && iAsked.containsMatchIn(q)
        val said = a || c || i
        //a ordem ("primeira") pode estar dentro da própria frase do pedido: "a que eu pedi primeiro"
        val pos = places.firstOrNull { (_, r) -> r.containsMatchIn(q.replace(again, " ")) }?.first
        if (!said && pos == null) return null
        return Recall(if (c) Recall.From.CANCELLED else if (i) Recall.From.INSTALLED else Recall.From.ASKED, pos ?: LAST, said)
    }
    /** A frase sem a parte que aponta para a memória. */
    private fun bare(q: String): String = places.fold(q.replace(iGaveUp, " ").replace(iAsked, " ").replace(iPut, " ").replace(again, " ")) { s, (_, r) -> s.replace(r, " ") }.replace(Regex("\\s+"), " ").trim()

    /** "você não abriu", "não aconteceu nada": o pedido de antes não saiu. */
    private val failed = Regex("\\b(nao|n) (abriu|iniciou|entrou|apertou|clicou|rodou|foi|aconteceu( nada)?|fez nada)\\b|\\b(didn t|did not) (open|launch|start|press|work)\\b|\\bnothing happened\\b")
    private val fix = Regex("(?i)^\\s*(n[aã]o|nn?|nop|nope|no|nah|errou|errado|wrong)\\b\\s*(?:(?:[eéÉ]|era|foi|quero|that s|it s|not)\\s+(?:n[aã]o\\s+)?(?:ess[ae]|est[ae]|iss?o|a[ií]|that|this)(?:\\s+(?:a[ií]|n[aã]o|one|vers[aã]o))*)?\\s*[,.;:!…-]*\\s*(?:(?:[eéÉ]|era|eu quero|quero|eu falei|falei|i want|i meant)\\s+)?")

    private fun words(q: String) = q.split(' ').filter { it.length > 1 }.toSet()
    private fun rest(q: String): List<String> = q.split(' ').filter { w ->
        w.isNotEmpty() && w !in filler && !open.matches(w) && !press.matches(w) && !gameplay.matches(w) && w.none(Char::isDigit) }

    /** "...e abre pra mim": o pedido de instalar também quer que o jogo abra depois. */
    fun wantsOpenAfter(text: String): Boolean {
        if (ZhIntent.isZh(text)) return ZhIntent.wantsOpenAfter(text)
        val q = AssistantIntent.plain(text)
        return installing.containsMatchIn(q) && !no.containsMatchIn(q) &&
            Regex("\\b(e|depois|entao|and|then) (ja |tambem |depois |me |then )?(abr[ae]|abrir|inici[ae]|iniciar|entr[ae]|entrar|rod[ae]|apert[ae]|clica|clique|jog[ae]|open|launch|start|run|play|press)\\b").containsMatchIn(q)
    }

    /**
     * null = não é um pedido para abrir o jogo. [names] = os nomes das versões instaladas; [asked] = o que já foi pedido para abrir
     * nesta conversa, em ordem ("a primeira que eu pedi", "a outra", "a que eu cancelei").
     */
    fun understand(text: String, topic: Topic?, names: List<String>, asked: List<Asked> = emptyList()): Play? {
        if (ZhIntent.isZh(text)) return ZhIntent.play(text, topic, names, asked)
        val q = AssistantIntent.plain(text.replace('ª', 'a').replace('º', 'o'))
        if (q.isEmpty()) return null
        val near = (topic != null && !topic.quiet) || asked.isNotEmpty()
        //"você não abriu!": tenta de novo a que estava em assunto
        if (near && failed.containsMatchIn(q) && !howTo.containsMatchIn(q) && !other.containsMatchIn(q)) {
            val hit = match(names, words(q))
            if (hit.size == 1) return Play(words = words(q), name = hit[0])
            if (topic?.offered != null || asked.isNotEmpty()) return Play(name = topic?.offered, recall = Recall(Recall.From.ASKED, LAST, true))
        }
        //"não, a de Survival Técnico": corrige qual é
        if (near) fix.find(text)?.takeIf { it.value.isNotBlank() && it.range.last + 1 < text.length }?.let { f ->
            pointer(AssistantIntent.plain(text.substring(f.range.last + 1)), topic, names, asked)?.let { return it }
        }
        if (no.containsMatchIn(q)) return null
        val just = justNow.containsMatchIn(q)
        val body = if (just) q.replace(justNow, " ") else q
        val version = AssistantIntent.version(text); val loader = AssistantIntent.loader(text)
        val all = words(q)
        fun play(pick: Int? = null, name: String? = null) = Play(version, loader, just, all, pick, name)

        //"instale a versão que você acabou de instalar": já está instalada, então ela avisa e oferece abrir
        if (installing.containsMatchIn(body)) return if (just && !howTo.containsMatchIn(q)) play().copy(again = true) else null

        //o nome inteiro (ou quase) vale sozinho; uma palavra só do nome vale se não for outra coisa ("abre o site do russo")
        val hits = match(names, all); val strong = names.any { score(it, all) >= 0.5f }
        val named = strong || (hits.isNotEmpty() && !other.containsMatchIn(body))
        //"a primeira que você instalou" não é a que ela acabou de instalar
        val recall = (if (named || version != null) null else recallOf(q))?.takeIf { !just || (it.pos != LAST && it.from == Recall.From.INSTALLED) }
        //os verbos da lembrança ("que eu pedi pra abrir") não são o pedido
        val told = if (recall?.said == true) bare(body) else body
        val opens = open.containsMatchIn(told) || (recall?.said == true && open.containsMatchIn(body) && !howTo.containsMatchIn(q)); val presses = press.containsMatchIn(told); val plays = gameplay.containsMatchIn(told)
        val asking = howTo.containsMatchIn(body) && !polite.containsMatchIn(q)
        if (asking) {
            //"qual foi a primeira versão que eu pedi?": ela lembra
            val versions = Regex("\\b(versao|version|jogo|game|modpack|abr[a-z]+|open[a-z]*)\\b").containsMatchIn(q)
            return if (recall?.said == true && recall.from != Recall.From.INSTALLED && versions && asked.isNotEmpty() && Regex("\\b(qual|which|what)\\b").containsMatchIn(q) && !Regex("\\bpor ?que|\\bwhy").containsMatchIn(q)) Play(recall = recall, tell = true) else null
        }
        //"você joga Minecraft?" é conversa, não pedido
        if (Regex("\\b(voce|vc|ce|tu|you) (ja |tambem |ever )?(jog[a-z]*|gosta|play|like)\\b").containsMatchIn(q)) return null

        //"a primeira versão que eu pedi", "abre a que eu cancelei"
        if (recall?.said == true && (opens || presses || plays || near) && rest(bare(q)).none { it !in vague }) return Play(loader = loader, words = all, recall = recall)

        //ela listou versões ou perguntou se pode abrir: a resposta pode ser curta
        if (topic != null) {
            if (never.containsMatchIn(q) && version == null && !named) return null
            val extra = rest(q).size
            if (topic.choices.isNotEmpty()) {
                position(q)?.let { return play(pick = it) }
                if (version != null || loader != null || named) return play()
            }
            if (topic.offered != null && extra == 0 && version == null && recall == null && !just) {
                if (presses || opens || (plays && !named)) return play(name = topic.offered)
                if (topic.asked && yes.containsMatchIn(q)) return play(name = topic.offered)
            }
            if (topic.asked && yes.containsMatchIn(q) && topic.choices.isEmpty() && topic.offered != null && extra <= 1 && !named) return play(name = topic.offered)
            //"abre logo pra mim jogar um pouquinho": sobrou uma palavra qualquer, mas ela não é o nome de outra coisa ("abre a porta")
            if (topic.offered != null && opens && !named && version == null && recall == null && !just && extra == 1 && !other.containsMatchIn(body) &&
                !Regex("\\b(o|a|os|as|um|uma|meu|minha|meus|minhas|seu|sua|teu|tua|esse|essa|the|an|my|your) ${Regex.escape(rest(q)[0])}\\b").containsMatchIn(q)) return play(name = topic.offered)
            //"a de Survival Técnico", "agora a outra": só apontou qual
            if (topic.opening) pointer(q, topic, names, asked)?.let { return it }
        }
        //"abre a outra", "abre a mesma de antes", "abre de novo"
        if (near && opens && !named && version == null && !other.containsMatchIn(body)) {
            if (recall != null && rest(bare(q)).none { it !in vague }) return Play(loader = loader, words = all, recall = recall)
            if (again.containsMatchIn(q) && rest(bare(q)).none { it !in vague }) return Play(loader = loader, words = all, name = topic?.offered, recall = Recall(Recall.From.ASKED, LAST, false))
        }
        //"aperta em Jogar", "clica no botão de jogar"
        if (presses && plays) return play()
        val precise = just || version != null || named
        if (opens && precise && !(other.containsMatchIn(body) && !just && !strong)) return play()
        if (opens && !other.containsMatchIn(body) && recall == null && (game.containsMatchIn(body) || mine.containsMatchIn(body)) && rest(q).isEmpty()) return play()
        //"quero jogar a 26.3", "bora jogar na que você instalou", "joga na 26.4 pra mim"
        if (plays && precise && !other.containsMatchIn(body) && (want.containsMatchIn(q) || polite.containsMatchIn(q) || rest(q).size <= 1)) return play()
        if (plays && want.containsMatchIn(q) && !other.containsMatchIn(body) && rest(q).isEmpty()) return play()
        //quer abrir uma versão, mas não deu pra saber qual: ela pergunta, em vez de deixar a IA prometer
        if (opens && !other.containsMatchIn(body) && Regex("\\b(versao|version|modpack|instancia|instance)\\b").containsMatchIn(body)) return play().copy(which = true)
        return null
    }

    /** Palavras que cercam o pedido sem dizer nada: "é a primeira versão, tá?" */
    private val vague = setOf("nao", "eh", "era", "foi", "sim", "mas", "mano", "moca", "aquela", "aquele", "coisa", "is", "was", "oxe", "ue", "po", "to", "com", "preguica", "essas", "dessas", "todas", "lista", "volta", "volte", "voltar", "pedi", "falei", "disse", "queria", "back", "go", "asked", "meant", "said")

    /** Só apontou uma versão, sem verbo: pelo nome, pelo número ou pela memória. Qualquer palavra a mais e já é outra conversa. */
    private fun pointer(q: String, topic: Topic?, names: List<String>, asked: List<Asked>): Play? {
        if (q.isEmpty() || (howTo.containsMatchIn(q) && !polite.containsMatchIn(q)) || no.containsMatchIn(q)) return null
        val all = words(q); val hits = match(names, all); val v = AssistantIntent.version(q); val l = AssistantIntent.loader(q)
        val left = rest(bare(q)).filter { it !in vague }
        if (hits.isNotEmpty() && left.all { w -> hits.any { h -> own(h).any { alike(it, w) } } }) return Play(v, l, words = all)
        if (left.isNotEmpty()) return null
        if (v != null || l != null) return if (topic?.opening == true) Play(v, l, words = all) else null
        if (topic?.choices?.isNotEmpty() == true) position(q)?.takeIf { recallOf(q)?.said != true }?.let { return Play(words = all, pick = it) }
        if (topic?.opening == true && again.containsMatchIn(q) && recallOf(q) == null) return Play(words = all, name = topic.offered, recall = Recall(Recall.From.ASKED, LAST, false))
        return recallOf(q)?.takeIf { it.said || asked.isNotEmpty() }?.let { Play(words = all, recall = it) }
    }

    /** A conversa é sobre as versões instaladas? */
    fun aboutVersions(text: String, topic: Topic?): Boolean = topic?.opening == true || (ZhIntent.isZh(text) && ZhIntent.aboutVersions(text)) ||
        Regex("\\b(vers(ao|oes)|versions?|modpacks?|instanc(e|es|ia|ias)|abr[a-z]+|open[a-z]*|launch|jogar|play)\\b").containsMatchIn(AssistantIntent.plain(text))

    // ---------------- o que a IA falou ----------------
    private val promise = Regex(
        "(?<!nao )\\b(vou|irei|to|tou|estou|deixa (que )?eu|pode deixar que eu)\\b[^.?!]{0,28}\\b(abr(ir|indo|o)|inici(ar|ando|o)|apert(ar|ando|o)|clic(ar|ando|o)|rod(ar|ando|o)|coloc(ar|ando))\\b" +
        "|\\b(abrindo|iniciando) (a|o|ela|ele|aqui|agora|sua|seu|pra|para)\\b|\\bta pronto\\b|\\bta na mao\\b|(?<!nao )\\b(abri|apertei|iniciei) (a|o|ela|ele|jogar|aqui|pra|para)\\b|\\bseparei (a|o)\\b" +
        "|\\b(i ll|i will|i m going to|i am going to|let me|i m)\\b[^.?!]{0,24}\\b(open(ing)?|launch(ing)?|start(ing)?|press(ing)?)\\b|\\b(opening|launching) (it|the|your)\\b|\\bare you ready\\b")

    /**
     * A IA disse que está abrindo o jogo, mas falar não abre nada. Se a pessoa queria mesmo abrir uma versão, devolve o pedido de
     * verdade, para ela cumprir o que disse (ou perguntar qual); null = não prometeu nada.
     */
    fun promised(answer: String, text: String, topic: Topic?, names: List<String>, asked: List<Asked>): Play? {
        if (ZhIntent.isZh(answer)) return ZhIntent.promised(answer, text, topic, names, asked)
        if (!promise.containsMatchIn(AssistantIntent.plain(answer))) return null
        val q = AssistantIntent.plain(text)
        if (howTo.containsMatchIn(q) && !polite.containsMatchIn(q)) return null
        val hits = match(names, words(q)); val recall = if (asked.isEmpty()) null else recallOf(q)
        val a = words(AssistantIntent.plain(answer)); val told = match(names, a)
        //disse o nome da versão que ia abrir e a pessoa falou em jogar: também cumpre
        val byName = told.size == 1 && score(told[0], a) >= 0.5f && (open.containsMatchIn(q) || gameplay.containsMatchIn(q))
        val clear = rest(bare(q)).none { it !in vague } || Regex("\\b(versao|version|modpack|vontade|quero|queria|bora|want|wanna)\\b").containsMatchIn(q)
        val wanted = byName || ((open.containsMatchIn(q) || press.containsMatchIn(q) || gameplay.containsMatchIn(q)) && !other.containsMatchIn(q) && clear)
        if (!wanted && !(topic?.opening == true && (hits.isNotEmpty() || recall != null || AssistantIntent.version(text) != null)) && recall?.said != true) return null
        val v = AssistantIntent.version(text)
        if (hits.isNotEmpty() || v != null) return Play(v, AssistantIntent.loader(text), words = words(q))
        if (recall != null) return Play(words = words(q), recall = recall)
        return if (told.size == 1) Play(name = told[0]) else Play(which = true)
    }

    /** "a primeira", "a segunda", "a última": a posição na lista que ela falou. */
    private fun position(q: String): Int? = when {
        Regex("\\b(primeir[ao]|first)\\b").containsMatchIn(q) -> 0
        Regex("\\b(segund[ao]|second)\\b").containsMatchIn(q) -> 1
        Regex("\\b(terceir[ao]|third)\\b").containsMatchIn(q) -> 2
        Regex("\\b(quart[ao]|fourth)\\b").containsMatchIn(q) -> 3
        Regex("\\b(ultim[ao]|last)\\b").containsMatchIn(q) -> -1
        else -> null
    }

    /** Palavras que quase toda versão tem no nome: não servem para reconhecer uma. */
    private val common = setOf("fabric", "forge", "neoforge", "quilt", "optifine", "versao", "version", "minecraft", "java", "mod", "mods", "modpack", "pack", "com", "de", "do", "da", "para", "pra", "the", "and", "jogo", "game", "loader", "release", "client")
    private fun own(name: String): List<String> = AssistantIntent.plain(name).split(' ').filter { it.length > 2 && it.any(Char::isLetter) && it !in common && !Regex("v[\\d.]+").matches(it) }.distinct()

    /** O mesmo nome dito de outro jeito: "sobrevivência" é o Survival. */
    private val synonyms = mapOf("sobrevivencia" to "survival", "criativo" to "creative", "criativa" to "creative", "aventura" to "adventure", "otimizado" to "optimized", "otimizada" to "optimized", "magia" to "magic", "tecnica" to "tecnico", "technical" to "tecnico")
    /** A mesma palavra, com um errinho de digitação ou outra terminação ("survivel", "técnica"). */
    private fun alike(a: String, b: String): Boolean {
        val x = synonyms[a] ?: a; val y = synonyms[b] ?: b
        if (x == y) return true
        if (x.length < 5 || y.length < 5 || kotlin.math.abs(x.length - y.length) > 1) return false
        var i = 0; while (i < x.length && i < y.length && x[i] == y[i]) i++
        var j = 0; while (j < x.length - i && j < y.length - i && x[x.length - 1 - j] == y[y.length - 1 - j]) j++
        if (maxOf(x.length, y.length) - i - j <= 1) return true
        //duas letras trocadas de lugar
        return x.length == y.length && x.length - i - j == 2 && x[i] == y[i + 1] && x[i + 1] == y[i]
    }
    /** Quanto do nome da versão apareceu no pedido (0 a 1). */
    internal fun score(name: String, words: Set<String>): Float {
        val own = own(name); if (own.isEmpty()) return 0f
        return own.count { o -> words.any { alike(o, it) } } / own.size.toFloat()
    }
    /** As versões que combinam com o que foi dito; uma palavra só basta quando ela existe no nome de uma única versão ("a do técnico"). */
    internal fun match(names: List<String>, words: Set<String>): List<String> {
        val scores = names.associateWith { score(it, words) }; val best = scores.values.maxOrNull() ?: 0f
        if (best <= 0f) return emptyList()
        val top = scores.filterValues { it >= best - 0.001f }.keys.toList()
        return if (best >= 0.34f || top.size == 1) top else emptyList()
    }

    /** O assunto depois de uma resposta da IA: se ela perguntou "quer que eu abra o jogo?", um "sim" abre [current]. */
    fun topicOfReply(answer: String, current: String?): Topic? {
        if (ZhIntent.isZh(answer)) return ZhIntent.playTopicOfReply(answer, current)
        val question = answer.split('\n', '!').flatMap { it.split(Regex("(?<=\\?)|(?<!\\d)\\.|\\.(?!\\d)")) }.lastOrNull { it.trim().endsWith('?') }?.let { AssistantIntent.plain(it) } ?: return null
        //"qual versão você quer que eu abra?": o nome dela é a resposta; um "sim" não diz qual
        if (Regex("\\b(qual|which|what)\\b.*\\b(abr[a-z]*|inici[a-z]*|jog[a-z]*|open|launch|start|play)\\b").containsMatchIn(AssistantIntent.plain(answer)) && !other.containsMatchIn(question) && Regex("\\b(versao|version|delas|which one|modpack)\\b").containsMatchIn(AssistantIntent.plain(answer))) return Topic(opening = true)
        val offers = Regex("\\b(quer|quiser|posso|devo|bora|want|should|shall|can i)\\b.*\\b(abr[aei]|abrir|inici[ae]|iniciar|apert[ae]|apertar|entr[ae]|open|launch|start|press)\\b").containsMatchIn(question)
        if (!offers || other.containsMatchIn(question) || !(game.containsMatchIn(question) || gameplay.containsMatchIn(question) || mine.containsMatchIn(question) || "versao" in question)) return null
        return current?.let { Topic(offered = it, asked = true, opening = true) }
    }
}

/** Acha qual versão instalada a pessoa quer abrir. */
object PlayFinder {
    sealed interface Pick {
        data class One(val game: InstalledGame) : Pick
        /** Mais de uma serve: ela pergunta qual. */
        data class Many(val games: List<InstalledGame>) : Pick
        /** Nenhuma serve ([asked] = o que foi pedido); [games] = as que existem. */
        data class None(val asked: String?, val games: List<InstalledGame>) : Pick
        /** Não deu pra saber qual: ela pergunta. [recall] = a lembrança que não existe; [games] = as que ela oferece. */
        data class Ask(val recall: PlayIntent.Recall?, val games: List<InstalledGame>, val known: Boolean = false) : Pick
    }

    /** Não deu pra saber qual: o que ela pergunta. [names] = as versões, já por extenso. */
    fun askLine(ask: Pick.Ask, names: String, lang: Lang): String {
        val r = ask.recall ?: return lang.of("Claro! Mas qual delas eu abro? Você tem $names.", "Sure! But which one should I open? You have $names.", "好呀！不过要打开哪一个呢？你有$names。")
        val one = ask.games.size == 1
        return when (r.from) {
            PlayIntent.Recall.From.INSTALLED -> lang.of("Hum, eu ainda não instalei nenhuma nesta conversa. Você tem $names. Qual eu abro?", "Hmm, I haven't installed any in this chat yet. You have $names. Which one should I open?", "唔，这次聊天里我还没有装过版本呢。你有$names，要打开哪一个？")
            PlayIntent.Recall.From.CANCELLED -> lang.of("Hum, você não cancelou nenhuma ainda. Você tem $names. Qual eu abro?", "Hmm, you haven't cancelled any yet. You have $names. Which one should I open?", "唔，你还没有取消过哪个版本呢。你有$names，要打开哪一个？")
            PlayIntent.Recall.From.ASKED -> when {
                !ask.known -> lang.of("Hum, você ainda não me pediu pra abrir nenhuma nesta conversa. Você tem $names. Qual eu abro?", "Hmm, you haven't asked me to open any in this chat yet. You have $names. Which one should I open?", "唔，这次聊天里你还没让我打开过版本呢。你有$names，要打开哪一个？")
                one -> lang.of("Até agora você só me pediu a $names. Quer que eu abra ela?", "So far you only asked me for $names. Want me to open it?", "到现在为止你只让我打开过$names。要我打开它吗？")
                else -> lang.of("Até agora você me pediu $names. Qual delas eu abro?", "So far you asked me for $names. Which one should I open?", "到现在为止你让我打开过$names。要打开哪一个？")
            }
        }
    }

    /** "Qual foi a primeira que eu pedi?": a resposta dela. */
    fun tellLine(r: PlayIntent.Recall?, name: String, lang: Lang): String {
        val n = r?.pos ?: PlayIntent.LAST; val gone = r?.from == PlayIntent.Recall.From.CANCELLED
        val which = when (n) {
            0 -> lang.of("A primeira", "The first one", "第一个"); 1 -> lang.of("A segunda", "The second one", "第二个"); 2 -> lang.of("A terceira", "The third one", "第三个")
            3 -> lang.of("A quarta", "The fourth one", "第四个"); 4 -> lang.of("A quinta", "The fifth one", "第五个")
            PlayIntent.BEFORE -> lang.of("A de antes", "The one before", "再之前那个"); PlayIntent.OTHER -> lang.of("A outra", "The other one", "另一个")
            else -> lang.of("A última", "The last one", "最后一个")
        }
        return lang.of("$which que você ${if (gone) "cancelou" else "me pediu"} foi a $name. Quer que eu abra ela?", "$which you ${if (gone) "cancelled" else "asked me for"} was $name. Want me to open it?",
            "你${if (gone) "取消" else "让我打开"}的${which}是$name。要我打开它吗？")
    }

    /** A versão lembrada: [asked] e [installs] na ordem em que aconteceram. */
    private fun recall(list: List<InstalledGame>, r: PlayIntent.Recall, asked: List<Asked>, installs: List<String>, fresh: InstalledGame?): Pick {
        //"a última", "a que eu pedi": se depois disso ela só instalou uma, é essa (o pedido foi o de instalar)
        if (fresh != null && r.from == PlayIntent.Recall.From.ASKED && r.pos == PlayIntent.LAST) return Pick.One(fresh)
        val pool = when (r.from) {
            //ainda não pediu para abrir nenhuma: "a primeira que eu pedi" é a primeira que pediu para instalar
            PlayIntent.Recall.From.ASKED -> asked.map { it.name }.ifEmpty { installs }
            PlayIntent.Recall.From.CANCELLED -> asked.filter { it.cancelled }.map { it.name }
            PlayIntent.Recall.From.INSTALLED -> installs
        }.filter { n -> list.any { it.name == n } }
        //"a primeira" conta cada versão uma vez, na ordem em que apareceu; "a última" é o pedido mais recente
        val order = pool.distinct(); val recent = pool.asReversed().distinct()
        val name = when (r.pos) {
            PlayIntent.LAST -> recent.firstOrNull()
            PlayIntent.BEFORE -> recent.getOrNull(1) ?: recent.firstOrNull()
            PlayIntent.OTHER -> recent.getOrNull(1) ?: list.filter { it.name != recent.firstOrNull() }.singleOrNull()?.name
            else -> order.getOrNull(r.pos)
        }
        list.firstOrNull { it.name == name }?.let { return Pick.One(it) }
        val known = order.mapNotNull { n -> list.firstOrNull { it.name == n } }
        return Pick.Ask(r, known.ifEmpty { list }, known.isNotEmpty())
    }

    /**
     * [last] = a que ela instalou nesta conversa; [current] = a selecionada na tela inicial; [choices] = as que ela acabou de listar;
     * [asked] = os pedidos de abrir desta conversa; [installs] = o que ela instalou nesta conversa, em ordem; [fresh] = a que ela
     * instalou há pouco, se a pessoa ainda não partiu para outra: quando o pedido não diz qual, é essa, sem perguntar.
     */
    fun choose(list: List<InstalledGame>, play: PlayIntent.Play, last: String?, current: String?, choices: List<String> = emptyList(),
               asked: List<Asked> = emptyList(), installs: List<String> = emptyList(), fresh: String? = null): Pick {
        if (list.isEmpty()) return Pick.None(play.version, list)
        fun named(n: String?) = n?.let { x -> list.firstOrNull { it.name == x } }
        play.pick?.let { p -> named(choices.getOrNull(if (p < 0) choices.size - 1 else p))?.let { return Pick.One(it) } }
        named(play.name)?.let { return Pick.One(it) }
        val new = named(fresh)
        play.recall?.let { return recall(list, it, asked, installs, new) }
        if (play.which) return new?.let { Pick.One(it) } ?: Pick.Ask(null, list)
        val just = if (play.just) named(last) ?: list.maxByOrNull { it.time }?.takeIf { it.time > 0L } else null
        if (just != null && play.version == null && play.loader == null) return Pick.One(just)

        var left = list.filter { it.name in choices }.ifEmpty { list }
        var filtered = false
        //pelo nome
        val hits = play.among.ifEmpty { PlayIntent.match(left.map { it.name }, play.words) }.filter { n -> left.any { it.name == n } }; val best = left.maxOf { PlayIntent.score(it.name, play.words) }
        if (hits.isNotEmpty()) { left = left.filter { it.name in hits }; filtered = true }
        //pela versão do Minecraft: "26.1" também acha a 26.1.2 se não houver a 26.1 pura
        play.version?.let { v ->
            val exact = left.filter { it.minecraft == v }
            left = exact.ifEmpty { left.filter { it.minecraft?.startsWith("$v.") == true } }.ifEmpty { left.filter { Regex("(?<![\\d.])${Regex.escape(v)}(?![\\d])").containsMatchIn(it.name) } }
            if (left.isEmpty()) return Pick.None(v, list)
            filtered = true
        }
        play.loader?.let { l ->
            val same = left.filter { it.loader.equals(l, true) }
            if (same.isEmpty()) return Pick.None(listOfNotNull(play.version, l).joinToString(" "), list)
            left = same; filtered = true
        }
        if (just != null) left.firstOrNull { it.name == just.name }?.let { return Pick.One(it) }
        if (!filtered) return Pick.One(new ?: named(current) ?: named(last) ?: list.first())
        if (left.size == 1) return Pick.One(left[0])
        //"abre a 1.21.1" e existe uma que se chama exatamente assim
        if (play.loader == null && best < 0.34f) left.firstOrNull { it.name == play.version }?.let { return Pick.One(it) }
        //empate: a que ela acabou de instalar, a última que a pessoa abriu, a que ela instalou antes, depois a selecionada
        left.firstOrNull { it.name == fresh }?.let { return Pick.One(it) }
        asked.lastOrNull { a -> left.any { it.name == a.name } }?.let { a -> return Pick.One(left.first { it.name == a.name }) }
        left.firstOrNull { it.name == last }?.let { return Pick.One(it) }
        left.firstOrNull { it.name == current }?.let { return Pick.One(it) }
        return Pick.Many(left)
    }
}

/**
 * A cena de abrir o jogo: ela junta o frio entre as mãos e puxa dele o botão Jogar, que fica na palma; pergunta se a pessoa tá
 * pronta, espera uns dois segundos, toca nele com o indicador e se despede. O jogo só abre depois que ela termina de falar e o
 * tchauzinho dá pra ver. Se a pessoa cancelar, [giveUp] é o que ela fala.
 */
internal class PlayErrand(
    private val lang: Lang,
    private val actor: () -> StageActor?,
    /** fala (e escreve no chat) uma linha e volta quando ela terminou; o segundo parâmetro é chamado quando a voz começa */
    private val speak: suspend (String, () -> Unit) -> Unit,
    private val prepare: (String) -> Unit,
    private val mood: Mood = Mood.FIRST,
    /** o jeito como a pessoa pediu */
    private val tone: Tone = Tone.PLAIN,
    /** a voz de uma linha já está pronta para sair na hora (ou ela vai ficar calada)? */
    private val voiced: (String) -> Boolean = { true },
    /** a voz desta fala já está guardada no aparelho? */
    private val stored: (String) -> Boolean = { true },
    private val launch: () -> Unit
) {
    /** O que veio antes: nada, a pessoa cancelou esta mesma versão (uma vez ou várias) ou cancelou outra e trocou. */
    enum class Mood { FIRST, BACK, BACK_AGAIN, SWITCHED }


    /** já apertou o botão: a desistência a partir daqui tem outra graça */
    @Volatile private var pressed = false

    suspend fun run(scope: CoroutineScope, name: String) {
        val stage = withTimeoutOrNull(14_000) { while (actor()?.standing != true) { if (actor() == null) return@withTimeoutOrNull null; delay(120) }; actor() }
        val ready = opening().replace("%", spoken(name)); val bye = pick(lang.of(byePt, byeEn, byeZh))
        prepare(ready); prepare(bye)
        val offered = CompletableDeferred<Unit>(); val tapped = CompletableDeferred<Unit>(); val waving = CompletableDeferred<Unit>()
        stage?.onCue = { when (it) { "offer" -> offered.complete(Unit); "tap" -> tapped.complete(Unit); "bye" -> waving.complete(Unit) } }
        try {
            stage?.playLabel(ZhScript.shown(lang.of("Jogar", "Play", "开始游戏")), next = false)
            val acting = stage?.offer() == true
            //a voz entra quando o botão já se abriu na mão dela
            if (acting) withTimeoutOrNull(8_000) { offered.await() }
            speak(ready) {}
            //o tempo da pessoa se ajeitar
            delay(WAIT_MS)
            if (acting) {
                //o tchau tem que sair junto com o aceno: ela só aperta quando a voz da despedida já está pronta
                withTimeoutOrNull(BYE_MS) { while (!voiced(bye)) delay(60) }
                stage.playLabel(ZhScript.shown(lang.of("Abrindo…", "Opening…", "启动中…")), next = true)
                stage.tapOffer(kiss = isKiss(bye))
                withTimeoutOrNull(6_000) { tapped.await() }
                delay(420)
            }
            pressed = true
            val line = scope.async { speak(bye) {} }
            //o tchauzinho aparece inteiro, mesmo com uma frase curtinha
            if (acting) { withTimeoutOrNull(4_000) { waving.await() }; delay(if (isKiss(bye)) 4_900L else 3_400L) }
            line.await()
            delay(350)
            launch()
            //o jogo está abrindo por cima: ela guarda o botão e volta pro lugar
            delay(1_600)
        } finally {
            stage?.finish()
        }
    }

    /** O que ela fala com o botão na mão; se a pessoa tinha cancelado, ela brinca com isso. */
    private fun opening(): String = when (mood) {
        Mood.FIRST -> pick(lang.of(readyPt, readyEn, readyZh), tone)
        Mood.BACK -> pick(lang.of(backPt, backEn, backZh))
        Mood.BACK_AGAIN -> pick(lang.of(backAgainPt, backAgainEn, backAgainZh))
        Mood.SWITCHED -> pick(lang.of(switchedPt, switchedEn, switchedZh))
    }

    /** A pessoa cancelou: o que ela fala. */
    fun giveUp(): String = pick(lang.of(cancelPt, cancelEn, cancelZh) + if (pressed) lang.of(cancelLatePt, cancelLateEn, cancelLateZh) else lang.of(cancelSoonPt, cancelSoonEn, cancelSoonZh))

    /** Sorteia sem repetir as últimas que ela já usou. */
    private fun pick(l: List<String>): String = synchronized(used) { keep(ToneLines.draw(l, used, ready = stored)) }
    private fun pick(l: ToneLines, tone: Tone): String = synchronized(used) { keep(l.pick(tone, used, ready = stored)) }
    private fun spoken(name: String) = name.replace(Regex("\\s*[-+_|•]\\s*"), " ").trim()

    companion object {
        /** quanto ela espera depois do "tá pronto?", e quanto mais ela espera pela voz do tchau */
        private const val WAIT_MS = 2_000L
        private const val BYE_MS = 6_000L
        /** As falas de cada momento (as que levam o nome da versão ficam de fora: a voz delas só existe na hora). */
        fun groups(lang: Lang): List<List<String>> = (lang.of(readyPt, readyEn, readyZh).let { listOf(it.any) + it.by.values } +
            lang.of(listOf(byePt, backPt, switchedPt, cancelSoonPt), listOf(byeEn, backEn, switchedEn, cancelSoonEn), listOf(byeZh, backZh, switchedZh, cancelSoonZh))).map { g -> g.filter { '%' !in it } }
        /** Todas as falas desta cena (ver [HyokaLines.fixed]). */
        fun lines(lang: Lang): List<String> = lang.of(readyPt.all + backPt + backAgainPt + switchedPt + byePt + cancelPt + cancelSoonPt + cancelLatePt,
            readyEn.all + backEn + backAgainEn + switchedEn + byeEn + cancelEn + cancelSoonEn + cancelLateEn,
            readyZh.all + backZh + backAgainZh + switchedZh + byeZh + cancelZh + cancelSoonZh + cancelLateZh)
        internal fun isKiss(line: String) = line.contains("beij", true) || line.contains("kiss", true) || "亲亲" in line || "么么" in line
        private val used = ArrayDeque<String>()
        private fun keep(line: String) = line.also { used.addLast(it); while (used.size > 24) used.removeFirst() }
        val readyPt = ToneLines(listOf(
            "Tá pronto?",
            "Deixa comigo! Tá pronto?",
            "Olha só o que eu tenho aqui na mão... Tá pronto?",
            "Tcharam! O botão de jogar! Tá pronto, meu bem?",
            "É pra já! Separei a % pra você. Tá pronto?",
            "Prontinho, a % tá aqui na minha mão. Tá pronto?",
            "Hihi, essa parte eu adoro! Tá pronto?",
            "Tá na mão, literalmente! Tá pronto?",
            "Deixa que eu aperto pra você, meu bem! Tá pronto?",
            "Um botão fresquinho, saindo agora! Tá pronto?",
            "Eba, vamos abrir o jogo! Tá pronto?",
            "Hora de jogar! Eu abro a porta e você entra. Tá pronto?"),
            mapOf(
                Tone.SWEET to listOf(
                    "Claro, meu amor! Com esse carinho todo, eu até capricho mais. Tá pronto?",
                    "Awn, assim eu derreto! Olha o botão aqui. Tá pronto, meu anjo?",
                    "Por você eu aperto quantas vezes quiser! Tá pronto?",
                    "Pedindo com jeitinho assim, é claro que eu abro! Tá pronto?"),
                Tone.ASK to listOf(
                    "Claro que eu posso! Olha ele aqui na minha mão. Tá pronto?",
                    "Posso sim, meu bem! É só eu tocar aqui. Tá pronto?",
                    "Com todo prazer! Eu adoro apertar esse botão. Tá pronto?",
                    "Consigo sim! Olha só como eu faço. Tá pronto?"),
                Tone.HURRY to listOf(
                    "Já vai, já vai! Olha o botão aqui. Tá pronto?",
                    "Calma, que o gelo tem que juntar primeiro! Prontinho. Tá pronto?",
                    "Rapidinho, do jeito que você gosta! Tá pronto?",
                    "Eita, que vontade de jogar! Tá na mão. Tá pronto?"),
                Tone.PUMPED to listOf(
                    "Bora! O jogo tá te esperando! Tá pronto?",
                    "Partiu Minecraft! Segura firme! Tá pronto?",
                    "É hoje que você acha diamante! Tá pronto?",
                    "Vamos nessa! Eu já tô torcendo por você! Tá pronto?"),
                Tone.LAZY to listOf(
                    "Nem o botão de jogar, preguiçoso? Hihi, tá bom, eu aperto! Tá pronto?",
                    "Que preguicinha gostosa, hein? Deixa que eu aperto pra você. Tá pronto?",
                    "Fica aí deitadinho, que eu trouxe o botão até você. Tá pronto?",
                    "Preguiça de apertar um botão? Sorte sua que eu tô aqui! Tá pronto?")))
        val readyEn = ToneLines(listOf(
            "Are you ready?",
            "Leave it to me! Are you ready?",
            "Look what I've got in my hand... Are you ready?",
            "Ta-da! The play button! Are you ready, sweetie?",
            "Right away! I picked % for you. Are you ready?",
            "Here it is, % is right here in my hand. Are you ready?",
            "Hehe, I love this part! Are you ready?",
            "Let me press it for you, sweetie! Are you ready?",
            "One fresh button, coming right up! Are you ready?",
            "Yay, let's open the game! Are you ready?"),
            mapOf(
                Tone.SWEET to listOf(
                    "Of course, my love! When you're this sweet I try even harder. Are you ready?",
                    "Aww, you're melting me! Here's the button. Are you ready, my angel?",
                    "For you, I'd press it as many times as you like! Are you ready?",
                    "Asking so nicely, of course I'll open it! Are you ready?"),
                Tone.ASK to listOf(
                    "Of course I can! Look, it's right here in my hand. Are you ready?",
                    "Sure, sweetie! I just have to tap here. Are you ready?",
                    "With pleasure! I love pressing this button. Are you ready?",
                    "Yes, I can! Watch how I do it. Are you ready?"),
                Tone.HURRY to listOf(
                    "Coming, coming! Here's the button. Are you ready?",
                    "Easy, the ice has to gather first! There we go. Are you ready?",
                    "Nice and quick, just how you like it! Are you ready?",
                    "Wow, you really want to play! Here it is. Are you ready?"),
                Tone.PUMPED to listOf(
                    "Let's go! The game is waiting for you! Are you ready?",
                    "Off to Minecraft! Hold on tight! Are you ready?",
                    "Today's the day you find diamonds! Are you ready?",
                    "Let's do this! I'm already cheering for you! Are you ready?"),
                Tone.LAZY to listOf(
                    "Not even the play button, lazybones? Hehe, fine, I'll press it! Are you ready?",
                    "Feeling cozy and lazy, huh? Let me press it for you. Are you ready?",
                    "Stay right there, I brought the button to you. Are you ready?",
                    "Too lazy to press one button? Lucky you, I'm here! Are you ready?")))
        //a pessoa tinha cancelado e pediu a mesma versão de novo
        val backPt = listOf(
            "Humm, voltou atrás, é? Tá bom, vamos de novo!",
            "Ué, não tinha desistido? Hihi, tá bom, vamos de novo! Tá pronto?",
            "Eu sabia que você ia voltar atrás! Vamos lá, tá pronto?",
            "Ah, agora você quer, né? Tá bom, meu bem, lá vamos nós de novo!",
            "Se arrependeu, foi? Hihi, ainda bem que eu guardei o botão! Tá pronto?",
            "Olha só quem mudou de ideia! Tá bom, fiz outro botão pra você.",
            "Hum, bateu a vontade de jogar, é? Então vamos de novo, meu bem!",
            "De novo? Tá bom, mas só porque é você! Tá pronto agora?",
            "Tá, mas dessa vez é pra valer, hein? Tá pronto?")
        val backEn = listOf(
            "Hmm, changed your mind again, huh? Okay, let's go again!",
            "Huh, didn't you give up? Hehe, okay, let's go again! Are you ready?",
            "I knew you'd come back! Come on, are you ready?",
            "Oh, now you want it, huh? Okay sweetie, here we go again!",
            "Regretted it? Hehe, good thing I kept the button! Are you ready?",
            "Again? Fine, but only because it's you! Ready this time?",
            "Okay, but this time for real, alright? Are you ready?")
        //cancelou a mesma versão duas vezes ou mais
        val backAgainPt = listOf(
            "Outra vez? Assim eu vou ficar sem gelo, hein! Tá bom, vamos lá.",
            "Vai e volta, vai e volta... Você tá brincando comigo, né? Tá bom, tá pronto?",
            "Humm, de novo voltou atrás? Se desistir mais uma vez eu faço biquinho, hein! Vamos lá.",
            "Você gosta mesmo é de me ver fazendo o botão, né? Hihi, pode falar! Tá pronto?",
            "Lá vamos nós, mais uma vez! Agora vai, né, meu bem?")
        val backAgainEn = listOf(
            "Again? I'm going to run out of ice at this rate! Okay, let's go.",
            "Back and forth, back and forth... You're teasing me, aren't you? Okay, are you ready?",
            "Changed your mind again? If you give up one more time I'll pout, okay? Let's go.",
            "You just like watching me make the button, don't you? Hehe! Are you ready?")
        //cancelou uma e agora quer outra
        val switchedPt = listOf(
            "Ah, então agora é a %? Tá bom, vamos nessa! Tá pronto?",
            "Trocou de versão, é? Tudo bem, essa também é boa! Tá pronto?",
            "Hum, tá difícil escolher hoje, hein? Hihi, vamos de % então! Tá pronto?",
            "Mudou de ideia? Sem problema, meu bem, tá aqui a %. Tá pronto?")
        val switchedEn = listOf(
            "Oh, so now it's %? Okay, let's do it! Are you ready?",
            "Switched versions, huh? That's fine, this one is great too! Are you ready?",
            "Hmm, hard to choose today, huh? Hehe, % it is! Are you ready?")
        val byePt = listOf(
            "Tchauzinho, meu bem!",
            "Até logo, meu anjo!",
            "Tchauzinho, meu amor!",
            "Vai lá, meu amor! Bom jogo!",
            "Até já, meu docinho! Eu fico te esperando aqui, tá?",
            "Se diverte bastante, meu bem! Depois me conta tudo!",
            "Um beijinho, meu amor! Volta logo, hein?",
            "Até mais tarde, meu floquinho de neve!",
            "Tchauzinho, coração! Não esquece de mim, tá?",
            "Vai com cuidado, meu anjinho! Nada de cavar reto pra baixo, hein?",
            "Bom jogo, minha estrelinha! Vou ficar torcendo por você!",
            "Já tô com saudade... Tchauzinho, meu bem!",
            "Até logo, meu amorzinho! Traz um diamante pra mim?",
            "Beijinho, beijinho e tchau, tchau, meu bem!",
            "Vai lá e arrasa, meu amor! Eu acredito em você!",
            "Até daqui a pouquinho, meu dengo!",
            "Tchau, tchau, meu chuchuzinho! Cuidado com os creepers!",
            "Te vejo daqui a pouco, meu tesouro! Boa sorte!",
            "Um beijo bem gelado, meu anjo! Até já!",
            "Pode ir tranquilo, meu bem, que eu cuido de tudo aqui. Até logo!")
        val byeEn = listOf(
            "Bye-bye, sweetie!",
            "See you soon, my angel!",
            "Bye-bye, my love!",
            "Off you go, my love! Have fun!",
            "See you in a bit, sweetheart! I'll be waiting right here, okay?",
            "Have lots of fun! Tell me everything later!",
            "A little kiss, my love! Come back soon, okay?",
            "See you later, my little snowflake!",
            "Bye, sweetheart! Don't forget about me!",
            "Be careful, my angel! No digging straight down, okay?",
            "Have a good game, my little star! I'll be cheering for you!",
            "I miss you already... Bye-bye, sweetie!",
            "See you soon, my love! Bring me a diamond?",
            "Kiss, kiss and bye-bye, sweetie!",
            "Go get them, my love! I believe in you!",
            "Bye-bye, honey! Watch out for creepers!")
        //desistiu de abrir o jogo: em qualquer hora, antes dela apertar o botão e depois de apertar
        val cancelPt = listOf(
            "Ué, desistiu? Depois de todo esse meu show com o botão? Tá bom, quando quiser é só pedir.",
            "Ué, não vai mais jogar? Tudo bem, então fica aqui comigo mais um pouquinho.",
            "Hum, mudou de ideia, é? Tá bom, meu bem, quando der vontade é só me chamar.",
            "Desistiu? Nem jogar você quer mais? Hihi, tá bom, quando quiser eu abro.",
            "Cancelou? Poxa, e eu caprichei tanto! Tudo bem, quando quiser é só pedir.",
            "Ué, voltou atrás? Foi saudade de mim, né? Pode falar! Quando quiser jogar é só pedir.")
        val cancelSoonPt = listOf(
            "Ah, desistiu? E eu aqui, toda animada pra apertar Jogar... Tá bom, guardei o botão pra você.",
            "Ué, logo agora que eu ia apertar? Tá bom, tá bom, guardei o botão. É só pedir de novo.",
            "Aff, me faz tirar um botão do nada e depois desiste! Brincadeira, quando quiser eu faço outro.",
            "Tá bom, parei! Olha, juntar esse gelo todo dá trabalho, viu? Quando quiser é só pedir.")
        val cancelLatePt = listOf(
            "Ué, desistiu? Eu já tinha até me despedido! Tá bom, quando quiser é só pedir.",
            "Ué, já voltou? Eu nem terminei de sentir saudade! Quando quiser jogar é só falar, tá?",
            "Desistiu na porta do jogo? Ai, ai... Tá bom, meu bem, quando quiser eu aperto de novo.",
            "Hum, me fez dar tchauzinho à toa, foi? Tudo bem, eu gosto quando você fica.")
        val cancelEn = listOf(
            "Huh, you gave up? After my whole show with the button? Fine, just ask whenever you want.",
            "Huh, not playing anymore? That's okay, stay here with me a little longer then.",
            "Hmm, changed your mind? Okay sweetie, just call me whenever you feel like it.",
            "Gave up? You don't even want to play now? Hehe, fine, I'll open it whenever you want.",
            "Cancelled? Aw, and I did my best! It's okay, just ask whenever you want.",
            "Huh, you came back? You missed me, didn't you? Just ask whenever you want to play.")
        val cancelSoonEn = listOf(
            "Oh, you gave up? And I was so excited to press Play... Fine, I put the button away for you.",
            "Huh, right when I was about to press it? Okay, okay, I put the button away. Just ask again.",
            "Hmph, you make me pull a button out of thin air and then give up! Just kidding, I'll make another one whenever you want.")
        val cancelLateEn = listOf(
            "Huh, you gave up? I had already said goodbye! Fine, just ask whenever you want.",
            "Huh, back already? I didn't even have time to miss you! Just tell me when you want to play, okay?",
            "You made me wave goodbye for nothing? That's okay, I like it when you stay.")
        val readyZh = ToneLines(listOf(
            "准备好了吗？",
            "交给我吧！准备好了吗？",
            "看看我手里拿着什么……准备好了吗？",
            "锵锵！开始游戏的按钮！准备好了吗，亲爱的？",
            "马上就来！我帮你选好了%。准备好了吗？",
            "好啦，%就在我手里。准备好了吗？",
            "嘿嘿，我最喜欢这个环节啦！准备好了吗？",
            "我来帮你按，亲爱的！准备好了吗？",
            "新鲜出炉的按钮来啦！准备好了吗？",
            "太好啦，我们打开游戏吧！准备好了吗？"),
            mapOf(
                Tone.SWEET to listOf(
                    "当然啦，亲爱的！你这么温柔，我会更用心的。准备好了吗？",
                    "哎呀，我的心都要化了！按钮在这里。准备好了吗，我的小天使？",
                    "只要是你，让我按多少次都行！准备好了吗？",
                    "你这么有礼貌，我当然帮你打开啦！准备好了吗？"),
                Tone.ASK to listOf(
                    "当然可以！你看，它就在我手里。准备好了吗？",
                    "可以呀，亲爱的！我点一下就好。准备好了吗？",
                    "非常乐意！我最喜欢按这个按钮了。准备好了吗？",
                    "没问题！看看我是怎么做的。准备好了吗？"),
                Tone.HURRY to listOf(
                    "来了来了！按钮在这里。准备好了吗？",
                    "别急，冰雪要先聚起来嘛！好啦。准备好了吗？",
                    "动作很快吧，就是你喜欢的那样！准备好了吗？",
                    "哇，你真的很想玩呀！给你拿来啦。准备好了吗？"),
                Tone.PUMPED to listOf(
                    "走起！游戏正等着你呢！准备好了吗？",
                    "出发去我的世界！抓稳啦！准备好了吗？",
                    "今天你一定能找到钻石！准备好了吗？",
                    "我们开始吧！我已经在为你加油啦！准备好了吗？"),
                Tone.LAZY to listOf(
                    "连开始按钮都不想按呀，小懒虫？嘿嘿，好吧，我来按！准备好了吗？",
                    "懒洋洋的也很舒服，对吧？我来帮你按。准备好了吗？",
                    "你躺着就好，我把按钮给你拿来啦。准备好了吗？",
                    "懒得按按钮？还好有我在呀！准备好了吗？")))
        val backZh = listOf(
            "哦？又改变主意啦？好吧，那我们再来一次！",
            "咦，刚才不是不玩了吗？嘿嘿，好呀，再来一次！准备好了吗？",
            "我就知道你会回来的！来吧，准备好了吗？",
            "哼，现在又想玩了是吧？好啦好啦，亲爱的，我们再来！",
            "后悔了吧？嘿嘿，还好我把按钮留着呢！准备好了吗？",
            "又来？好吧，谁让是你呢！这次准备好了吗？",
            "好，不过这次可是认真的哦？准备好了吗？")
        val backAgainZh = listOf(
            "又来啦？再这样下去我的冰都要用光啦！好吧，走吧。",
            "一会儿玩一会儿不玩……你是在逗我吧？好啦，准备好了吗？",
            "又改主意了？要是再反悔，我可要嘟嘴了哦！走吧。",
            "你就是喜欢看我变按钮，对不对？嘿嘿！准备好了吗？")
        val switchedZh = listOf(
            "哦，现在换成%啦？好，那就走吧！准备好了吗？",
            "换版本了呀？没问题，这个也很好玩！准备好了吗？",
            "唔，今天选起来好纠结呀？嘿嘿，那就%吧！准备好了吗？")
        val byeZh = listOf(
            "拜拜，亲爱的！",
            "待会儿见，我的小天使！",
            "拜拜，我的宝贝！",
            "去吧，亲爱的！玩得开心哦！",
            "一会儿见啦！我就在这里等你，好不好？",
            "好好玩哦！回来要把有趣的事都告诉我！",
            "亲亲！要早点回来哦！",
            "回头见，我的小雪花！",
            "拜拜，小心肝！可别忘了我哦！",
            "小心一点哦，我的小天使！千万别垂直往下挖！",
            "祝你玩得开心，我的小星星！我会给你加油的！",
            "人家已经开始想你了……拜拜，亲爱的！",
            "待会儿见，宝贝！帮我带一颗钻石回来好不好？",
            "么么哒，拜拜啦，亲爱的！",
            "去大显身手吧！我相信你！",
            "拜拜，亲爱的！小心苦力怕哦！",
            "放心去玩吧，这里交给我就好。待会儿见！")
        val cancelZh = listOf(
            "咦，不玩了？我刚才变按钮变得那么辛苦呢！好吧，想玩的时候再叫我。",
            "咦，不玩啦？没关系，那就再陪我待一会儿吧。",
            "唔，改主意了？好的亲爱的，想玩的时候叫我就好。",
            "放弃啦？连玩都不想玩了？嘿嘿，好吧，想玩了我再帮你开。",
            "取消啦？唉，我可是很用心的呢！没事，想玩的时候说一声就好。",
            "咦，你又回来啦？是不是想我了？想玩的时候跟我说哦。")
        val cancelSoonZh = listOf(
            "啊，不玩了？我都兴奋地准备按下去了……好吧，按钮我先替你收着。",
            "咦，我正要按呢？好啦好啦，按钮收起来了，想玩再跟我说。",
            "哼，让我凭空变出一个按钮又说不要了！开玩笑的，想要的时候我再变一个。")
        val cancelLateZh = listOf(
            "咦，不玩了？我都跟你说过再见了！好吧，想玩的时候再叫我。",
            "咦，这么快就回来啦？我都还没来得及想你呢！想玩的时候说一声哦。",
            "害我白白挥了手？没关系，你留下来我也很开心。")
    }
}
