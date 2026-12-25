package com.russoviller.cryogenic.ui.screens.content.companion

/**
 * O rosto e a voz de cada reação ao toque, em segundos da animação (os tempos são os do moods.py): quando a fala entra, os olhos
 * fechados, a cara de brava ([mad], com bico), os olhos arregalados ([wide]), o sorriso de olhinho fechado ([joy]), a piscadela
 * ([wink]) e o símbolo de raiva na testa ([mark]). [look] = de costas, enquanto ela está com o rosto virado para a pessoa.
 */
internal class CompanionTouch(
    val voiceAt: Float,
    private val shut: List<ClosedFloatingPointRange<Float>> = emptyList(),
    private val mad: List<ClosedFloatingPointRange<Float>> = emptyList(),
    private val wide: ClosedFloatingPointRange<Float>? = null,
    val mark: ClosedFloatingPointRange<Float>? = null,
    private val joy: ClosedFloatingPointRange<Float>? = null,
    private val wink: ClosedFloatingPointRange<Float>? = null,
    private val look: ClosedFloatingPointRange<Float>? = null
) {
    fun eyesShut(t: Float) = shut.any { t in it }
    fun mad(t: Float) = mad.any { t in it }
    fun wide(t: Float) = wide != null && t in wide
    fun joy(t: Float) = joy != null && t in joy
    fun winking(t: Float) = wink != null && t in wink
    /** quanto do rosto já está virado para a pessoa, de 0 a 1 */
    fun looking(t: Float): Float = if (look == null) 0f else ease((t - look.start) / 0.55f) * ease((look.endInclusive - t) / 0.60f)

    companion object {
        private fun ease(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
        /** as animações de costas viram o rosto até aqui; o que faltar (ou sobrar) para achar a pessoa a tela completa, um pouco */
        private const val DRAWN = 150f
        private const val SHARE = 0.85f
        private const val MOST = 48f
        /** para que lado ela olha: o do ombro mais perto da pessoa. [yaw] = o giro dela na tela, em graus (0 = de frente) */
        fun side(yaw: Float): Int = if (((-yaw % 360f) + 360f) % 360f <= 180f) 1 else -1
        /** o nome da animação de costas para aquele lado */
        fun sided(scene: String, side: Int) = scene + if (side > 0) "_l" else "_r"
        /** Quanto o rosto vira além do que a animação desenhou, para achar a pessoa de qualquer ângulo em que ela tenha ficado. */
        fun extra(yaw: Float, side: Int): Float {
            val need = (((-yaw * side) % 360f) + 360f) % 360f
            return side * ((need.coerceIn(80f, 200f) - DRAWN) * SHARE).coerceIn(-MOST, MOST)
        }

        /** com ela de costas: durante estas ninguém gira ela */
        val HAIR = mapOf(
            "hair_look" to CompanionTouch(0.62f, joy = 3.05f..4.95f, look = 0.30f..5.35f),
            "hair_fix" to CompanionTouch(0.42f, mad = listOf(0.35f..4.70f), mark = 0.80f..3.00f, look = 0.25f..3.30f),
            "hair_jump" to CompanionTouch(0.10f, shut = listOf(0.05f..0.40f), wide = 0.40f..1.25f, mad = listOf(1.25f..4.20f), mark = 1.40f..3.80f, look = 0.55f..4.30f),
            "hair_soft" to CompanionTouch(0.40f, joy = 1.55f..2.45f, wink = 2.95f..3.65f, look = 1.00f..4.45f)
        ).flatMap { (n, s) -> listOf(sided(n, 1) to s, sided(n, -1) to s) }.toMap()

        /** nome da animação no hyoka.glb */
        val SCENES = HAIR + mapOf(
            "head_who" to CompanionTouch(0.42f, wide = 0.06f..0.62f),
            "head_stop" to CompanionTouch(0.46f, shut = listOf(0.05f..0.44f), mad = listOf(0.44f..3.55f), mark = 0.62f..3.30f),
            "head_hide" to CompanionTouch(0.40f, shut = listOf(0.10f..1.86f), mad = listOf(1.80f..4.15f), mark = 2.05f..3.90f),
            "foot_left" to CompanionTouch(0.45f, shut = listOf(2.62f..3.72f), mad = listOf(0.35f..4.60f), wide = 0.05f..0.35f, mark = 0.80f..2.50f),
            "foot_right" to CompanionTouch(0.12f, mad = listOf(0.95f..3.90f), wide = 0.02f..0.90f, mark = 1.30f..3.60f),
            //"Pergunta algo logo seu besta!": a fala é do AssistantBrain
            "angry" to CompanionTouch(-1f, shut = listOf(0.12f..0.40f, 2.30f..3.02f), mad = listOf(0.40f..3.95f), mark = 0.45f..3.40f)
        )
    }
}
