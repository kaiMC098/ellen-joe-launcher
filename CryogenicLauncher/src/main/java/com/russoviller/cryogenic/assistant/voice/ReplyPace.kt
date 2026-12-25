package com.russoviller.cryogenic.assistant.voice

import kotlin.math.max

/**
 * O texto e a voz de uma resposta andando juntos. O texto aparece escrito aos poucos, e ela começa a ler [LEAD] depois da primeira
 * letra. Para isso o texto só começa quando a voz já vai estar pronta nesse tempo: antes ele aparecia sozinho e ela ficava muda
 * esperando o áudio. Se a voz demorar, o texto não fica preso: sai em no máximo [HOLD].
 */
internal class ReplyPace(private val voiced: Boolean) {
    companion object {
        /** quanto depois do texto começar ela começa a ler, em ms */
        const val LEAD = 1_000L
        /** quanto no máximo o texto espera pela voz, contado da primeira letra que a IA mandou */
        const val HOLD = 1_600L
        /** letras por segundo de quem escreve rápido; se a IA está mais na frente, ele alcança em uns [CATCH_UP] segundos */
        private const val SPEED = 60f
        private const val CATCH_UP = 0.45f
    }

    /** quando a primeira letra apareceu (0 = ainda não) */
    var startedAt = 0L; private set
    private var firstAt = 0L
    private var last = 0L
    private var shown = 0f

    /**
     * Quantos caracteres de [text] (o que a IA já escreveu) ficam na tela agora. [voiceIn] = em quantos ms a voz fica pronta para
     * começar (null = ainda não se sabe).
     */
    fun step(now: Long, text: String, voiceIn: Long?): Int {
        if (text.isEmpty()) return 0
        if (firstAt == 0L) firstAt = now
        if (startedAt == 0L) {
            if (voiced && now - firstAt < HOLD && (voiceIn == null || voiceIn > LEAD)) return 0
            startedAt = now; last = now
            //a primeira letra já aparece
            shown = 1f
        }
        val dt = (now - last).coerceIn(0L, 200L) / 1000f; last = now
        val behind = text.length - shown
        //um caractere chinês é uma sílaba inteira: escreve menos por segundo
        val speed = SPEED * text.length / SpeechText.weight(text).coerceAtLeast(1)
        if (behind > 0f) shown = (shown + max(speed, behind / CATCH_UP) * dt).coerceAtMost(text.length.toFloat())
        else shown = text.length.toFloat()
        val n = shown.toInt().coerceIn(0, text.length)
        //nunca corta um símbolo de dois caracteres no meio
        return if (n in 1 until text.length && Character.isHighSurrogate(text[n - 1])) n - 1 else n
    }
}
