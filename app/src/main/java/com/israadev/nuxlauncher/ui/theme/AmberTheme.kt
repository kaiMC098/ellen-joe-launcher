package com.israadev.nuxlauncher.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Warna identitas Ellen Joe Launcher: tinta hijau gelap, kaca berlapis dengan tepi tipis,
 * amber hangat sebagai aksen utama, hijau hutan sebagai warna merek, dan es-biru sebagai aksen kedua.
 * Dipakai oleh layar dan dialog baru. Kode lama masih memakai NuxColors (alias) sampai dipindahkan
 * bertahap.
 */
object Amber {
    // --- Identitas merek (tetap, tidak ikut aksen pilihan pengguna) ---
    /** Amber hangat: aksen utama khas Ellen. */
    val AmberPrimary = Color(0xFFF3B14B)

    /** Amber terang untuk kilau dan gradient. */
    val AmberSoft = Color(0xFFFFD98E)

    /** Amber dalam untuk bayangan gradient dan teks di atas terang. */
    val AmberDeep = Color(0xFFB97C12)

    /** Krem hangat: warna teks utama di atas gelap dan isian terang. */
    val Cream = Color(0xFFF5EFE4)

    /** Hijau hutan: warna pendukung identitas Ellen. */
    val Forest = Color(0xFF2F6B4F)
    val ForestSoft = Color(0xFF5BA97E)
    val ForestDeep = Color(0xFF12301F)

    /** Es-biru: aksen kedua bergaya cryogenic untuk tepi, kilau, dan penanda informasi. */
    val Ice = Color(0xFF8FD8E4)
    val IceSoft = Color(0xFFC6EFF5)
    val IceDeep = Color(0xFF3E8B99)

    // --- Nama lama yang masih dipakai banyak tempat ---
    val Ink = Color(0xFF0B0F0C)
    val Yellow = AmberPrimary
    val YellowSoft = AmberSoft
    val YellowTint = Color(0x26F3B14B)

    /** Panel hampir buram supaya isi tetap terbaca di atas game (tanpa blur, hemat GPU). */
    val Panel = Color(0xF2101713)
    /** Kaca gelap untuk panel kecil yang melayang di atas game. */
    val Glass = Color(0xD90E1511)

    val Fill = Color(0x0FFFFFFF)
    val Line = Color(0x26FFFFFF)
    val LineStrong = Color(0x4DFFFFFF)
    val Press = Color(0x1AFFFFFF)

    val Text = Cream
    val TextDim = Color(0xFFB8B0A2)
    val TextFaint = Color(0xFF8B8375)
    val TextOutline = Color(0xFF5C554A)

    val Danger = Color(0xFFE5575A)
    val DangerSoft = Color(0xFFFFA399)
    val DangerTint = Color(0x1FE5575A)
    val Warning = Color(0xFFF0B45A)
    val Good = Color(0xFF4ECB8D)
}
