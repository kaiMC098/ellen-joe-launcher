package com.israadev.nuxlauncher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Resep kaca terkendali. Tiga preset di sini adalah satu-satunya nilai yang dibaca
 * [EllenGlassModifier]: OFF, LIGHT (bawaan), dan FULL.
 *
 * Kaca hanya dipakai di permukaan kecil yang melayang: bar atas, lembar unduhan, dialog
 * konfirmasi, dan kartu melayang. Tidak pernah menjadi lapisan penuh satu layar.
 */
data class EllenGlassSpec(
    val level: EllenGlassLevel,
    val blurDp: Dp,
    val tintAlpha: Float,
    val scrimAlpha: Float,
    val borderAlpha: Float,
    val sheenAlpha: Float,
    val fallbackAlpha: Float,
    val elevation: Dp,
    /** Kilau tepi specular di kiri-atas; 0 = tepi mati. */
    val specularAlpha: Float = borderAlpha,
    /** Sorot dalam tipis di bawah tepi atas. */
    val innerHighlightAlpha: Float = sheenAlpha,
    /** Bayangan dalam di tepi bawah. */
    val innerShadowAlpha: Float = 0.10f
)

object EllenGlassPresets {
    val Off = EllenGlassSpec(
        level = EllenGlassLevel.OFF,
        blurDp = EllenBlur.Off,
        tintAlpha = EllenGlassAlphas.TintOff,
        scrimAlpha = EllenGlassAlphas.ScrimOff,
        borderAlpha = EllenGlassAlphas.BorderOff,
        sheenAlpha = EllenGlassAlphas.SheenOff,
        fallbackAlpha = EllenGlassAlphas.FallbackOff,
        elevation = EllenElevation.Level0,
        specularAlpha = EllenGlassAlphas.SpecularOff,
        innerHighlightAlpha = EllenGlassAlphas.InnerHighlightOff,
        innerShadowAlpha = EllenGlassAlphas.InnerShadowOff
    )

    val Light = EllenGlassSpec(
        level = EllenGlassLevel.LIGHT,
        blurDp = EllenBlur.Light,
        tintAlpha = EllenGlassAlphas.TintLight,
        scrimAlpha = EllenGlassAlphas.ScrimLight,
        borderAlpha = EllenGlassAlphas.BorderLight,
        sheenAlpha = EllenGlassAlphas.SheenLight,
        fallbackAlpha = EllenGlassAlphas.FallbackLight,
        elevation = EllenElevation.Level2,
        specularAlpha = EllenGlassAlphas.SpecularLight,
        innerHighlightAlpha = EllenGlassAlphas.InnerHighlightLight,
        innerShadowAlpha = EllenGlassAlphas.InnerShadowLight
    )

    val Full = EllenGlassSpec(
        level = EllenGlassLevel.FULL,
        blurDp = EllenBlur.Full,
        tintAlpha = EllenGlassAlphas.TintFull,
        scrimAlpha = EllenGlassAlphas.ScrimFull,
        borderAlpha = EllenGlassAlphas.BorderFull,
        sheenAlpha = EllenGlassAlphas.SheenFull,
        fallbackAlpha = EllenGlassAlphas.FallbackFull,
        elevation = EllenElevation.Level3,
        specularAlpha = EllenGlassAlphas.SpecularFull,
        innerHighlightAlpha = EllenGlassAlphas.InnerHighlightFull,
        innerShadowAlpha = EllenGlassAlphas.InnerShadowFull
    )

    fun spec(level: EllenGlassLevel): EllenGlassSpec = when (level) {
        EllenGlassLevel.OFF -> Off
        EllenGlassLevel.LIGHT -> Light
        EllenGlassLevel.FULL -> Full
    }

    /** Isian pengganti saat blur tidak tersedia: permukaan gelap tembus pandang, bukan lapisan tebal. */
    fun fallbackFill(level: EllenGlassLevel): Color =
        EllenColors.GlassFallback.copy(alpha = spec(level).fallbackAlpha)
}

/**
 * Tingkat kaca yang benar-benar dipakai setelah lingkungan diperhitungkan.
 *
 * - Hemat baterai (mode Hemat launcher atau Penghemat Baterai Android) menurunkan satu tingkat:
 *   FULL -> LIGHT, LIGHT -> OFF.
 * - RAM kecil (atau perangkat low-RAM) menurunkan dengan aturan yang sama.
 * - Tanpa dukungan blur (Android 8-11) FULL diturunkan ke LIGHT; penggambaran kaca otomatis
 *   memakai permukaan tembus pandang.
 */
fun resolveEllenGlassLevel(
    requested: EllenGlassLevel,
    batterySaver: Boolean,
    lowRam: Boolean,
    blurAvailable: Boolean
): EllenGlassLevel {
    var level = requested
    if (batterySaver || lowRam) {
        level = when (level) {
            EllenGlassLevel.FULL -> EllenGlassLevel.LIGHT
            EllenGlassLevel.LIGHT -> EllenGlassLevel.OFF
            EllenGlassLevel.OFF -> EllenGlassLevel.OFF
        }
    }
    if (!blurAvailable && level == EllenGlassLevel.FULL) level = EllenGlassLevel.LIGHT
    return level
}

/**
 * Aksen cepat identitas Ellen: crimson (bawaan), lalu merah muda, amber, dan ungu.
 * Semua tetap hidup di daftar lama [AMBER_ACCENTS], jadi pengguna yang sudah memilih aksen lain
 * tidak berubah.
 */
val ELLEN_ACCENT_IDS = listOf("crimson", "ellen-pink", "ellen-amber", "ellen-purple")

val ELLEN_ACCENTS: List<AmberAccent>
    get() = AMBER_ACCENTS.filter { it.id in ELLEN_ACCENT_IDS }
