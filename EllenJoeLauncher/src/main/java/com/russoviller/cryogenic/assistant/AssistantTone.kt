package com.russoviller.cryogenic.assistant

/**
 * O jeito como a pessoa pediu uma coisa para ela fazer (instalar, abrir o jogo): ela responde no mesmo clima.
 * [LAZY] só quando a própria pessoa falou em preguiça: fora disso ela nunca chama ninguém de preguiçoso.
 */
enum class Tone {
    /** "instala a 26.4 pra mim", "aperta Jogar" */ PLAIN,
    /** "por favor", "meu amor", "obrigado" */ SWEET,
    /** "você consegue instalar?", "pode abrir pra mim?" */ ASK,
    /** "abre logo", "rápido", GRITANDO */ HURRY,
    /** "bora jogar", "partiu", "!!" */ PUMPED,
    /** "faz isso pra mim, tô com preguiça" */ LAZY;

    companion object {
        private val lazy = Regex("\\bpreguic(a|inha|ona)\\b|\\b(sou|to|tou|estou|fiquei|ando) (muito |meio |bem |um |uma |mo |mega |super )*preguicos[ao]\\b|\\b(i m|i am|im|feeling|being|i feel) (so |too |just |a bit |a little |kinda |really |very |super )*lazy\\b")
        /** "não é preguiça", "não sou preguiçoso", "I'm not lazy" (mas "não quero clicar, tô com preguiça" é preguiça mesmo) */
        private val notLazy = Regex("\\b(nao|n) (e|eh|era|foi|sou|to|tou|estou|ta|tenho|tem|fiquei|ando)( [a-z]+){0,2} preguic|\\b(sem|nada de|nenhuma) preguic|\\b(not|never|isn t|ain t) ([a-z]+ ){0,2}lazy\\b")
        private val sweet = Regex("\\b(por ?favor(zinho)?|porfa|pf|pfv|pfvr|pfr|plis|pls|please|por gentileza|(um|esse|faz|faca) favor(zinho)?|obrigad[ao]|obg|brigad[ao]|valeu|vlw|agradeco|thanks|thank you|meu bem|(meu |mo )?amor(zinho)?|amore|minha (linda|querida|flor|vida|princesa|rainha|fofa)|linda|lindona|querida|fofa|fofinha|princesa|gatinha|anjinho|meu anjo|coracao|te amo|te adoro|sweetie|honey|darling|my love|dear)\\b")
        private val hurry = Regex("\\b(logo|rapido|rapidinho|rapidao|ligeiro|depressa|correndo|corre|anda|agiliza|acelera|urgente|imediatamente|com pressa|sem demora|sem enrolar|para de enrolar|quickly?|hurry|faster|asap|right now)\\b")
        private val pumped = Regex("\\b(bora|borimbora|simbora|partiu|vamos|vamo|vambora|animad[ao]|ansios[ao]|empolgad[ao]|doid[ao] pra|louc[ao] pra|nao vejo a hora|quero muito|finalmente|ebaa*|uhu+l?|let s go|lets go|can t wait|cant wait|so excited|hyped|finally)\\b")
        private val asking = Regex("\\b((voce|vc|ce|tu) (pode|consegue|poderia|conseguiria|sabe|faria)|(pode|consegue|poderia|sera que) (me |voce |vc )?[a-z]+r\\b|tem como|da pra (voce|vc|instalar|abrir|baixar)|can you|could you|would you|will you|are you able)\\b")

        private val lazyZh = Regex("懒")
        private val notLazyZh = Regex("(并不|不是|不|没有|没)(因为)?(很|太|那么)?懒|(别|不要|不许|不准)[^，。！？!?]{0,6}懒")
        private val sweetZh = Regex("请(?!问)|拜托|麻烦|谢谢|多谢|辛苦|亲爱的|宝贝|宝宝|小可爱|美女|爱你|好不好")
        private val hurryZh = Regex("快(点|一点|些|速|来|帮|给|开|打)|赶快|赶紧|马上|立刻|速度|急")
        private val pumpedZh = Regex("走起|出发|冲(?!突)|开玩|太棒|好期待|等不及|迫不及待|终于|来吧|燥起来")
        private val askingZh = Regex("能不能|可不可以|可以.{0,12}吗|能.{0,12}吗|会.{0,8}吗|行不行")

        private fun clauses(text: String) = text.split(Regex("[,.;:!?\\n，。；：！？、]+"))

        fun of(text: String): Tone {
            //duas exclamações já são empolgação; frase inteira em maiúsculas é pressa
            val loud = Regex("[!！]{2,}").containsMatchIn(text)
            if (ZhIntent.isZh(text)) {
                val q = ZhIntent.plain(text)
                return when {
                    clauses(q).any { lazyZh.containsMatchIn(it) && !notLazyZh.containsMatchIn(it) } -> LAZY
                    sweetZh.containsMatchIn(q) -> SWEET
                    hurryZh.containsMatchIn(q) -> HURRY
                    pumpedZh.containsMatchIn(q) || loud -> PUMPED
                    askingZh.containsMatchIn(q) -> ASK
                    else -> PLAIN
                }
            }
            val q = AssistantIntent.plain(text); val letters = text.filter { it.isLetter() }
            val shouting = letters.length >= 10 && letters.count { it.isUpperCase() } >= letters.length * 0.8f
            return when {
                clauses(text).map { AssistantIntent.plain(it) }.any { lazy.containsMatchIn(it) && !notLazy.containsMatchIn(it) } -> LAZY
                sweet.containsMatchIn(q) -> SWEET
                hurry.containsMatchIn(q) || shouting -> HURRY
                pumped.containsMatchIn(q) || loud -> PUMPED
                asking.containsMatchIn(q) -> ASK
                else -> PLAIN
            }
        }
    }
}

/** As falas de um momento da cena: as que servem para qualquer pedido ([any]) e as feitas para um jeito de pedir ([by]). */
internal class ToneLines(val any: List<String>, val by: Map<Tone, List<String>> = emptyMap()) {
    val all: List<String> get() = any + by.values.flatten()

    /**
     * Sorteia sem repetir as que estão em [used]. O clima do pedido manda: com muitas falas próprias ela usa só essas (e as gerais
     * quando acabarem); com poucas, mistura. As da preguiça nunca saem para quem não falou em preguiça. [ready] = a voz desta já
     * está guardada: entre as que servem, sai uma que ela pode falar na hora.
     */
    fun pick(tone: Tone, used: Collection<String>, random: () -> Double = Math::random, ready: (String) -> Boolean = { true }): String {
        val own = by[tone].orEmpty()
        if (tone == Tone.LAZY && own.isNotEmpty()) return draw(own, used, random, ready)
        val fresh = own.filter { it !in used }; val general = any.ifEmpty { own }
        val mine = fresh.isNotEmpty() && (own.size >= MANY || any.isEmpty() || random() < MIX)
        return if (mine && (fresh.any(ready) || general.none { it !in used && ready(it) })) draw(fresh, used, random, ready) else draw(general, used, random, ready)
    }

    companion object {
        private const val MANY = 4
        private const val MIX = 0.6
        fun draw(l: List<String>, used: Collection<String>, random: () -> Double = Math::random, ready: (String) -> Boolean = { true }): String {
            //todas já saíram há pouco: sorteia entre as que ela falou há mais tempo
            val fresh = l.filter { it !in used }.ifEmpty { val said = used.toList(); l.sortedBy { said.lastIndexOf(it) }.take((l.size + 1) / 2) }
            val now = fresh.filter(ready).ifEmpty { fresh }
            return now[(random() * now.size).toInt().coerceIn(0, now.size - 1)]
        }
    }
}
