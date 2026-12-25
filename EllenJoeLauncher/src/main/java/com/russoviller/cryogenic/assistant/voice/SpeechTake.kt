package com.russoviller.cryogenic.assistant.voice

import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.max

/** Áudio pronto: amostras e taxa. */
internal typealias Clip = Pair<FloatArray, Int>

internal val Clip.seconds: Float get() = first.size / second.coerceAtLeast(1).toFloat()

/** Uma fala: os pedaços dela na ordem, cada um ganhando o áudio quando fica pronto (podem ficar prontos fora de ordem). */
internal class SpeechTake {
    class Piece(val text: String) {
        /** quando começou a ser gerado, em ms (0 = ainda na fila) */
        @Volatile var since = 0L
        /** o áudio (sem amostras = não deu para gerar; null = ainda não ficou pronto) */
        @Volatile var audio: Clip? = null
    }

    private val list = CopyOnWriteArrayList<Piece>()
    val pieces: List<Piece> get() = list
    /** não vem mais texto */
    @Volatile var closed = false
    /** letras por segundo que a IA está escrevendo (0 = não se sabe) e quantas já escreveu da frase que ainda não terminou */
    @Volatile var textRate = 0f
    @Volatile var textLeft = 0
    @Volatile var textAt = 0L
    /** a voz da nuvem falhou nesta fala: o resto sai com a do aparelho */
    @Volatile var cloudDown = false
    /** ela não abre a boca antes deste horário, em ms (a voz entra 1 s depois do texto, ver [ReplyPace]) */
    @Volatile var notBefore = 0L
    /** desde quando a pessoa está esperando ouvir esta fala, em ms (0 = ainda é só adiantada) */
    @Volatile var wantedAt = 0L

    fun add(text: String): Piece = Piece(text).also { list += it }
    val complete: Boolean get() = closed && list.all { it.audio != null }
    fun clips(): List<Clip> = list.mapNotNull { it.audio }.filter { it.first.isNotEmpty() }

    companion object {
        /** Uma fala que já nasce pronta. */
        fun of(clips: List<Clip>) = SpeechTake().apply { clips.forEach { c -> add("").audio = c }; closed = true }
    }
}

/** Quanto uma voz leva para gerar o áudio, aprendido nas últimas falas ([start] + [perSec] por segundo de som é só o palpite inicial). */
internal class SynthSpeed(private val start: Float, private val perSec: Float) {
    private var mean = 1f
    private var spread = 0.3f

    /** Segundos que [audio] segundos de fala devem levar (com folga para a variação). */
    @Synchronized fun guess(audio: Float): Float = (start + perSec * audio) * (mean + spread)

    @Synchronized fun learn(audio: Float, took: Float) {
        if (audio <= 0f || took < 0f) return
        val x = (took / (start + perSec * audio)).coerceIn(0.05f, 20f)
        //piorou: acredita logo; melhorou: vai com calma
        val k = if (x > mean) 0.5f else 0.25f
        spread += k * (abs(x - mean) - spread)
        mean += k * (x - mean)
    }
}

/**
 * Decide quando ela pode começar a falar. O áudio chega aos pedaços, e começar no primeiro deixava ela muda no meio da resposta
 * quando o próximo demorava (celular ocupado com uma live, internet cheia). Aqui ela só abre a boca se, pelo ritmo medido, cada
 * pedaço que falta fica pronto antes de a fala chegar nele, ou no máximo com a pausa de quem respira entre duas frases.
 */
internal object SpeechPacer {
    /** tamanho comum da próxima frase quando a IA ainda está escrevendo: a segunda da resposta é curta, as outras nem tanto */
    private const val SECOND_CHARS = 50
    private const val NEXT_CHARS = 80
    /** silêncio que passa por respiração: no fim de uma frase e numa vírgula */
    private const val BREATH = 0.40f
    private const val COMMA = 0.18f

    private fun breath(p: SpeechTake.Piece) = if (p.text.trimEnd().lastOrNull() in SENTENCE) BREATH else COMMA
    private val SENTENCE = setOf('.', '!', '?', '…', '。', '！', '？')

    /**
     * Segundos até dar para tocar a partir do pedaço [from] sem parar no meio (0 = já; null = o texto dele nem chegou). [slots] =
     * quantos pedaços são gerados ao mesmo tempo, [perChar] = segundos de fala por letra.
     */
    fun wait(take: SpeechTake, from: Int, now: Long, speed: SynthSpeed, slots: Int, perChar: Float): Float? {
        val all = take.pieces
        if (from >= all.size) return null
        fun spent(p: SpeechTake.Piece) = (now - p.since).coerceAtLeast(0L) / 1000f
        fun left(p: SpeechTake.Piece): Float { val e = spent(p); return max(speed.guess(SpeechText.weight(p.text) * perChar) - e, e * 0.35f) }
        //as vagas de geração: quanto falta para cada uma ficar livre
        val free = FloatArray(slots.coerceAtLeast(1))
        for (j in from until all.size) { val p = all[j]; if (p.audio == null && p.since > 0L) { val i = free.indices.minBy { free[it] }; free[i] = max(free[i], left(p)) } }
        //[until]: até quando a fala vai com o que existe antes de cada pedaço, contado do instante em que ela começar
        var until = 0f; var need = 0f
        for (j in from until all.size) {
            val p = all[j]; val a = p.audio
            if (a != null) { until += a.seconds; continue }
            val eta = if (p.since > 0L) left(p) else { val i = free.indices.minBy { free[it] }; free[i] += speed.guess(SpeechText.weight(p.text) * perChar); free[i] }
            need = max(need, eta - until - if (j == from) 0f else breath(all[j - 1]))
            until += SpeechText.weight(p.text) * perChar
        }
        if (take.closed) return need
        //a IA ainda está escrevendo: conta também a próxima frase, que nem existe
        val next = if (all.size < 2) SECOND_CHARS else NEXT_CHARS
        val rate = take.textRate
        val writing = if (rate <= 0f) 0.8f else max(0f, (next - take.textLeft).coerceAtLeast(8) / rate - (now - take.textAt) / 1000f)
        return max(need, writing + free.min() + speed.guess(next * perChar) - until - breath(all.last()))
    }
}
