package com.israadev.nuxlauncher.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Warna identitas Ellen Joe Launcher: arang gelap, crimson Ellen sebagai aksen utama,
 * koral merah muda dan perak dingin sebagai aksen kedua.
 *
 * Nama properti lama (Amber, Yellow, Ice, Forest, ...) sengaja dipertahankan supaya semua
 * layar dan dialog lama tetap dikompilasi. Nilainya kini mengikuti [EllenColors].
 */
object Amber {
    // --- Identitas merek (tetap, tidak ikut aksen pilihan pengguna) ---
    /** Crimson Ellen: aksen utama khas Ellen. */
    val AmberPrimary = EllenColors.Crimson

    /** Kilau crimson terang untuk gradient. */
    val AmberSoft = EllenColors.CrimsonHighlight

    /** Crimson dalam untuk bayangan gradient dan teks di atas terang. */
    val AmberDeep = EllenColors.CrimsonDeep

    /** Putih dingin: warna teks utama di atas gelap dan isian terang. */
    val Cream = EllenColors.Text

    /** Ungu editorial: warna pendukung identitas Ellen. */
    val Forest = Color(0xFF4C1D95)
    val ForestSoft = EllenColors.Purple
    val ForestDeep = Color(0xFF2E1065)

    /** Perak dingin: aksen kedua untuk tepi, kilau, dan penanda informasi. */
    val Ice = EllenColors.ColdSilver
    val IceSoft = EllenColors.ColdSilverSoft
    val IceDeep = EllenColors.ColdSilverDeep

    /** Koral merah muda: aksen kedua hangat. */
    val Coral = EllenColors.CoralPink

    // --- Nama lama yang masih dipakai banyak tempat ---
    val Ink = EllenColors.CharcoalDeep
    val Yellow = AmberPrimary
    val YellowSoft = AmberSoft
    val YellowTint = EllenColors.CrimsonMist

    /** Panel hampir buram supaya isi tetap terbaca di atas game (tanpa blur, hemat GPU). */
    val Panel = Color(0xF20B0D10)
    /** Kaca gelap untuk panel kecil yang melayang di atas game. */
    val Glass = Color(0xD90B0D10)

    val Fill = Color(0x0FFFFFFF)
    val Line = EllenColors.Outline
    val LineStrong = EllenColors.OutlineStrong
    val Press = Color(0x1AFFFFFF)

    val Text = EllenColors.Text
    val TextDim = EllenColors.TextDim
    val TextFaint = EllenColors.TextFaint
    val TextOutline = EllenColors.TextOutline

    val Danger = EllenColors.Danger
    val DangerSoft = Color(0xFFFCA5A5)
    val DangerTint = Color(0x1FEF4444)
    val Warning = EllenColors.Warning
    val Good = EllenColors.Success
}
