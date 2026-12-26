package com.russoviller.cryogenic.assistant

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

/**
 * O idioma em que a Hyoka fala, escreve e entende: português, chinês ou inglês (que vale para todos os outros). O chinês é um só
 * por dentro: ela pensa e fala mandarim, e quem usa o tradicional lê o mesmo texto convertido (ver [ZhScript]).
 */
enum class Lang {
    PT, EN, ZH;

    fun <T> of(pt: T, en: T, zh: T): T = when (this) { PT -> pt; EN -> en; ZH -> zh }

    companion object {
        /** o idioma de agora, para as mensagens de quem não tem a tela à mão (provedores de IA, downloads...) */
        @Volatile var now = EN
        /** true when the launcher UI locale is Vietnamese (AI prompts & UI status messages use Vietnamese). */
        @Volatile var isVi = false
        fun say(pt: String, en: String, zh: String, vi: String = en): String =
            if (isVi && now == EN) vi else now.of(pt, en, zh)

        /** o idioma escolhido no Launcher; sem escolha, o do aparelho */
        private fun locale(context: Context): Locale =
            runCatching { AppCompatDelegate.getApplicationLocales()[0] }.getOrNull() ?: context.resources.configuration.locales[0]

        fun of(context: Context): Lang {
            val l = locale(context).language.lowercase(Locale.ROOT)
            isVi = (l == "vi")
            return when (l) { "pt" -> PT; "zh" -> ZH; else -> EN }.also { now = it }
        }

        /** O contexto no idioma do Launcher (o do app inteiro pode estar no do aparelho). */
        fun localized(context: Context): Context =
            context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { setLocale(locale(context)) })

        /** Chinês tradicional (Taiwan, Hong Kong, Macau)? */
        fun traditional(context: Context): Boolean = locale(context).let { l ->
            l.language == "zh" && (l.script == "Hant" || (l.script.isEmpty() && l.country in setOf("TW", "HK", "MO")))
        }
    }
}
