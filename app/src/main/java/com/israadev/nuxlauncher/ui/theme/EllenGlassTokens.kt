package com.israadev.nuxlauncher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Token dasar identitas Ellen Joe Launcher yang baru:
 *
 * - Latar arang gelap (#0B0D10), bukan hitam pekat dan bukan hijau.
 * - Aksen utama crimson Ellen (#E11D48) dengan kilau (#FF3B5C).
 * - Aksen kedua koral merah muda (#FDA4AF) dan perak dingin (#CBD5E1).
 * - Aksen cepat lain: merah muda, amber, ungu.
 *
 * Semua warna di sini adalah nilai mentah. Nama lama tetap hidup di [NuxColors], [Amber] dan
 * [AmberUi] sebagai alias ke token ini, jadi layar lama tidak perlu diubah.
 */
object EllenColors {
    // --- Dasar: arang editorial ---
    val Charcoal = Color(0xFF0B0D10)
    val CharcoalDeep = Color(0xFF06080A)
    val CharcoalRaised = Color(0xFF12151A)
    val CharcoalHigh = Color(0xFF1A1F27)

    // --- Aksen utama: crimson Ellen ---
    val Crimson = Color(0xFFE11D48)
    val CrimsonHighlight = Color(0xFFFF3B5C)
    val CrimsonDeep = Color(0xFF9F1239)
    val CrimsonMist = Color(0x26E11D48)

    // --- Aksen kedua: koral dan perak dingin ---
    val CoralPink = Color(0xFFFDA4AF)
    val CoralPinkSoft = Color(0xFFFECDD3)
    val CoralPinkDeep = Color(0xFFBE123C)
    val ColdSilver = Color(0xFFCBD5E1)
    val ColdSilverSoft = Color(0xFFE2E8F0)
    val ColdSilverDeep = Color(0xFF64748B)

    // --- Aksen cepat alternatif ---
    val Pink = Color(0xFFF472B6)
    val Amber = Color(0xFFF59E0B)
    val Purple = Color(0xFFA78BFA)

    // --- Teks ---
    val Text = Color(0xFFF8FAFC)
    val TextDim = Color(0xFFA8B0BD)
    val TextFaint = Color(0xFF6B7280)
    val TextOutline = Color(0xFF475063)

    // --- Garis dan tepi ---
    val Outline = Color(0x2EFFFFFF)
    val OutlineStrong = Color(0x4DFFFFFF)

    // --- Kaca terkendali ---
    /** Tabir gelap yang selalu ada di belakang teks di atas kaca. */
    val GlassScrim = Color(0xFF070A0D)
    /** Isian tipis kaca di atas latar yang diburamkan. */
    val GlassTint = Color(0xFF12161C)
    /** Permukaan pengganti bila blur tidak tersedia (Android 8-11). */
    val GlassFallback = Color(0xFF0D1014)
    val GlassSheen = Color(0x1AFFFFFF)
    val GlassSheenSoft = Color(0x0DFFFFFF)
    val GlassEdge = Color(0x66FFFFFF)

    // --- Status ---
    val Danger = Color(0xFFEF4444)
    val Warning = Color(0xFFF59E0B)
    val Success = Color(0xFF34D399)
}

/**
 * Tiga tingkat kaca terkendali. Disimpan di pengaturan sebagai [id].
 * OFF = permukaan tembus pandang biasa; LIGHT = bawaan; FULL = blur paling tebal.
 */
enum class EllenGlassLevel(val id: String, val label: String) {
    OFF("off", "Mati"),
    LIGHT("light", "Ringan"),
    FULL("full", "Penuh");

    companion object {
        fun fromId(id: String?): EllenGlassLevel =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: LIGHT
    }
}

/** Tingkat blur (dp) dan kepekatan lapisan kaca. Nilai mentah; resepnya ada di [EllenGlassPresets]. */
object EllenGlassAlphas {
    const val TintLight = 0.55f
    const val TintFull = 0.38f
    const val TintOff = 0.90f

    const val ScrimLight = 0.26f
    const val ScrimFull = 0.20f
    const val ScrimOff = 0.50f

    const val BorderLight = 0.22f
    const val BorderFull = 0.30f
    const val BorderOff = 0.16f

    const val SheenLight = 0.10f
    const val SheenFull = 0.16f
    const val SheenOff = 0.06f

    const val FallbackLight = 0.84f
    const val FallbackFull = 0.78f
    const val FallbackOff = 0.92f
}

/** Radius blur. [Backdrop] adalah nilai lama untuk latar yang direkam DashboardScreen. */
object EllenBlur {
    val Off: Dp = 0.dp
    val Light: Dp = 16.dp
    val Full: Dp = 30.dp
    val Backdrop: Dp = 26.dp
}

/**
 * Sudut editorial: sedikit terpotong (chamfer) dan tidak simetris, seperti kartu majalah anime.
 * [Pill] tetap bulat penuh untuk pil navigasi.
 */
object EllenRadii {
    val Chamfer = 6.dp
    val Chip = 12.dp
    val Card = 18.dp
    val CardLarge = 26.dp
    val Sheet = 28.dp
    val Dialog = 24.dp

    /** Kartu editorial: sudut kiri-atas besar, kanan-atas terpotong kecil. */
    val CardAsymmetric = RoundedCornerShape(topStart = 22.dp, topEnd = Chamfer, bottomEnd = 22.dp, bottomStart = Chamfer)

    /** Variasi cermin untuk kartu selang-seling. */
    val CardAsymmetricAlt = RoundedCornerShape(topStart = Chamfer, topEnd = 22.dp, bottomEnd = Chamfer, bottomStart = 22.dp)

    /** Lembar unduhan: sudut atas besar, bawah rata seperti lembar majalah. */
    val SheetEditorial = RoundedCornerShape(topStart = Sheet, topEnd = 10.dp, bottomEnd = 0.dp, bottomStart = 0.dp)

    /** Dialog konfirmasi: asimetris ringan, tidak kotak seragam. */
    val DialogEditorial = RoundedCornerShape(topStart = Dialog + 4.dp, topEnd = Chamfer + 2.dp, bottomEnd = Dialog + 4.dp, bottomStart = Chamfer + 2.dp)

    val Pill = RoundedCornerShape(percent = 50)
}

/**
 * Elevasi editorial: kedalaman dari lapisan warna dan tepi, bukan bayangan berat.
 * Dipakai token kaca; layar lama tetap memakai [NuxElevation].
 */
object EllenElevation {
    val Level0 = 0.dp
    val Level1 = 1.dp
    val Level2 = 3.dp
    val Level3 = 6.dp
}

/** Skala huruf editorial. Warna dan ukuran layar diisi pemanggil seperti [NuxType]. */
object EllenType {
    /** Label kecil huruf renggang di atas judul (gaya majalah). */
    val Kicker = TextStyle(fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
    val Caption = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
    val Label = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    val Body = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
    val BodyStrong = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
    val Title = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val Headline = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = -0.2.sp)
    val Display = TextStyle(fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black, letterSpacing = -0.6.sp)
}
