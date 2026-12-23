package com.israadev.nuxlauncher.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * AmberLauncher Yellow & Black Palette (gaya kaca gelap, sama dengan Home)
 * Latar hitam, permukaan kaca transparan bertepi putih tipis, teks putih, kuning hanya sebagai aksen.
 * Kuning dipakai sebagai isian (tombol utama, pil terpilih) dan di atasnya selalu teks Ink (hitam).
 * Nama properti lama dipertahankan sebagai alias supaya kode lain tidak perlu diubah:
 * DarkGray = teks utama (putih), GrayNeutral = teks pendukung, CardBorder = garis tepi kaca,
 * SurfaceWhite/SurfaceElevated/SurfaceInput = isian kaca bertingkat, YellowPale = tint kuning.
 */
object NuxColors {
    // Aksen (nama "Yellow" dipertahankan supaya ratusan pemakaian lama tidak perlu diubah).
    // Kini mengikuti warna aksen yang dipilih di Pengaturan > Tampilan, bukan lagi kuning.
    val Yellow: Color get() = AmberUi.AccentSoft                          // Tombol utama, pil terpilih, aksen
    val YellowSoft: Color get() = lerp(AmberUi.AccentSoft, Color.White, 0.35f) // Aksen lebih muda: progres
    val YellowPale: Color get() = AmberUi.AccentSoft.copy(alpha = 0.18f)  // Tint 18% di atas gelap: item terpilih, lencana
    val YellowMist: Color get() = AmberUi.AccentSoft.copy(alpha = 0.08f)  // Tint 8%

    // Identitas Ellen Joe Launcher (tetap, tidak ikut aksen pilihan pengguna)
    val AmberPrimary = Color(0xFFF3B14B)  // Amber hangat: aksen merek
    val AmberGlow = Color(0xFFFFD98E)     // Amber terang untuk gradient dan kilau
    val AmberDeep = Color(0xFFB97C12)     // Amber dalam untuk bayangan gradient
    val Forest = Color(0xFF2F6B4F)        // Hijau hutan: pendukung identitas
    val ForestSoft = Color(0xFF5BA97E)
    val ForestDeep = Color(0xFF12301F)
    val Ice = Color(0xFF8FD8E4)           // Es-biru: aksen kedua (cryogenic)
    val IceSoft = Color(0xFFC6EFF5)
    val IceDeep = Color(0xFF3E8B99)

    // Hitam / kaca
    val Ink = Color(0xFF111111)          // Tinta: teks di atas kuning, bingkai luar, bayangan keras
    val Background: Color get() = AmberUi.Background
    val Panel: Color
        get() = when {
            AmberUi.isAmoled -> Color(0xF6000000)
            AmberUi.isLight -> Color(0xF5FFFFFF)
            else -> Color(0xF2101713)
        }
    val SurfaceWhite: Color get() = if (AmberUi.isLight) Color(0x12000000) else Color(0x0FFFFFFF)
    val SurfaceElevated: Color get() = if (AmberUi.isLight) Color(0x1C000000) else Color(0x17FFFFFF)
    val SurfaceInput: Color get() = if (AmberUi.isLight) Color(0x22000000) else Color(0x1FFFFFFF)

    // Permukaan bertingkat: makin tinggi makin terang, tanpa bayangan (hemat GPU di HP low end).
    val SurfaceLow: Color get() = AmberUi.SurfaceLow
    val SurfaceMid: Color get() = AmberUi.SurfaceRaised
    val SurfaceHigh: Color get() = AmberUi.SurfaceHigh
    val SurfaceOverlay: Color get() = AmberUi.SurfaceOverlay

    val DarkGray: Color get() = if (AmberUi.isLight) Color(0xFF14151A) else Color(0xFFF5EFE4)
    val GrayNeutral: Color get() = if (AmberUi.isLight) Color(0xFF535663) else Color(0xFFB8B0A2)
    val LightGray: Color get() = if (AmberUi.isLight) Color(0x22000000) else Color(0x1FFFFFFF)
    val CardBorder: Color get() = if (AmberUi.isLight) Color(0x2B14151A) else Color(0x2EFFFFFF)
    val ErrorRed = Color(0xFFE11D48)     // Merah galat
    val Amber = Color(0xFFFF8A00)        // Oranye peringatan (dibedakan dari kuning merek)
    val AmberDark = Color(0xFFFBBF24)    // Oranye terang untuk teks di atas gelap
    val SkyBlueDark = Color(0xFF38BDF8)  // Biru terang untuk teks di atas gelap
    val PurpleDark = Color(0xFFC084FC)   // Ungu terang untuk teks di atas gelap
    val TextPrimary = DarkGray
    val SuccessGreen = Color(0xFF16A34A) // Hijau khusus status berhasil/online

    // Teks tambahan
    val TextFaint: Color get() = AmberUi.TextFaint
    val TextOutline: Color get() = AmberUi.TextOutline

    // Warna status
    val Success: Color get() = AmberUi.Success
    val Warning: Color get() = AmberUi.Warning
    val Danger: Color get() = AmberUi.Danger

    // Tepi dan kilau kaca
    val OutlineSoft: Color get() = AmberUi.Border
    val OutlineStrong: Color get() = AmberUi.BorderStrong
    val OutlineGlow: Color get() = Ice.copy(alpha = if (AmberUi.isLight) 0.30f else 0.22f)
    val GlassSheen = Color(0x14FFFFFF)
    val GlassSheenSoft = Color(0x08FFFFFF)

    // Alias lama (jangan dihapus, masih dipakai di kode lain)
    val ForestGreen: Color get() = Yellow             // Dulu hijau utama, sekarang kuning merek
    val MintGreen: Color get() = YellowSoft
    val SageGreen: Color get() = Yellow               // Teks/ikon aksen di atas gelap
    val SoftLime: Color get() = YellowPale
    val LightGreen: Color get() = YellowMist
    val Mint: Color get() = YellowPale
    val MintDark: Color get() = YellowSoft
    val ForestDark = Ink
    val ForestLight = GrayNeutral
    val ForestMuted = GrayNeutral
    val Cream = Background
    val Coral = ErrorRed
    val TextMuted = GrayNeutral
    val SkyBlue = Color(0xFF2AA9F0)
}

object NuxSizes {
    val BorderWidth = 2.dp               // Tombol utama kuning (garis tinta tebal seperti PLAY)
    val GlassBorder = 1.dp               // Tepi kaca tipis untuk kartu, kolom, dialog
    val GlassBorderSoft = 0.8.dp         // Tepi paling tipis: kilau dalam dan garis pemisah
    val CornerRadius = 20.dp
    val CornerRadiusLarge = 28.dp
    val CornerRadiusSmall = 14.dp
    val CornerRadiusXSmall = 10.dp
    val CornerRadiusXLarge = 32.dp
    val ShadowOffset = 3.dp
    val BorderDefault = BorderStroke(BorderWidth, NuxColors.CardBorder)
    val ShapeDefault = RoundedCornerShape(CornerRadius)
    val ShapeLarge = RoundedCornerShape(CornerRadiusLarge)
    val ShapeSmall = RoundedCornerShape(CornerRadiusSmall)
    val ShapeXSmall = RoundedCornerShape(CornerRadiusXSmall)
    val ShapeXLarge = RoundedCornerShape(CornerRadiusXLarge)
    val ShapePill = RoundedCornerShape(percent = 50)
}

/**
 * Elevasi bertingkat gaya kaca: kedalaman bukan dari bayangan, tapi dari kecerahan permukaan
 * dan tepi yang makin terang di tingkat lebih tinggi. Semua berupa warna/dp biasa, jadi murah
 * digambar di HP low end.
 */
object NuxElevation {
    val Level0 = 0.dp
    val Level1 = 1.dp
    val Level2 = 2.dp
    val Level3 = 4.dp

    /** Isian permukaan untuk tiap tingkat (0 = paling dalam, 3 = paling melayang). */
    fun fill(level: Int): Color = when (level.coerceIn(0, 3)) {
        0 -> NuxColors.SurfaceLow
        1 -> NuxColors.SurfaceWhite
        2 -> NuxColors.SurfaceElevated
        else -> NuxColors.SurfaceHigh
    }

    /** Tepi untuk tiap tingkat: makin tinggi makin terang dan sedikit es-biru. */
    fun edge(level: Int): Color = when (level.coerceIn(0, 3)) {
        0 -> NuxColors.OutlineSoft
        1 -> NuxColors.CardBorder
        2 -> NuxColors.OutlineGlow
        else -> NuxColors.CardBorder
    }
}

/**
 * Skala huruf bersama. Ukuran mengikuti skala layar (NuxResponsive), jadi jangan dikalikan lagi
 * di pemanggil. Warna sengaja tidak diisi: pemanggil memilih warna teksnya.
 */
object NuxType {
    val Caption = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
    val Label = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    val Body = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
    val BodyStrong = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val Title = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val Headline = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold)
}

/**
 * Gradien kaca yang dipakai ulang. Semua hanya beberapa lapis warna datar, tanpa blur,
 * jadi tetap ringan di HP low end.
 */
object NuxGradients {
    /** Kilau atas kaca untuk permukaan besar: terang di tepi atas, hilang ke bawah. */
    val Sheen: Brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.10f),
        0.28f to Color.White.copy(alpha = 0.03f),
        1f to Color.Transparent
    )

    /** Kilau tipis untuk permukaan kecil (pil, chip, tombol). */
    val SheenSoft: Brush = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.07f),
        1f to Color.Transparent
    )

    /** Tepi kaca: terang di kiri atas, redup di tengah, sedikit es-biru di kanan bawah. Kepekatan asli dijaga. */
    fun edge(base: Color, glow: Color = NuxColors.Ice): Brush {
        val a = base.alpha
        return Brush.linearGradient(
            0f to lerp(base, Color.White, 0.35f).copy(alpha = a),
            0.45f to base,
            1f to lerp(base, glow, 0.35f).copy(alpha = a * 0.9f)
        )
    }

    /** Isian tombol utama dari warna apa pun: sedikit lebih terang di atas, lebih dalam di bawah. Kepekatan asli dijaga. */
    fun fill(base: Color): Brush {
        val a = base.alpha
        return Brush.verticalGradient(
            0f to lerp(base, Color.White, 0.16f).copy(alpha = a),
            0.5f to base,
            1f to lerp(base, Color.Black, 0.14f).copy(alpha = a)
        )
    }

    /** Isian aksen merek yang berkilau (amber hangat). */
    val Accent: Brush get() = Brush.horizontalGradient(listOf(NuxColors.AmberGlow, NuxColors.AmberPrimary))

    /** Gradien es-biru untuk penanda informasi dan aksen kedua. */
    val Ice: Brush get() = Brush.horizontalGradient(listOf(NuxColors.IceSoft, NuxColors.Ice))
}
