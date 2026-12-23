package com.israadev.nuxlauncher.ui.theme

import android.content.Context
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.israadev.nuxlauncher.core.models.LauncherSettings

/**
 * Satu pilihan warna aksen. [base] isian tombol, [edge] tepi, [soft] teks/ikon terang, [deep] bayangan keras.
 * [end] hanya diisi untuk aksen gradient halus: isian bergeser dari [base] ke [end] (kiri ke kanan).
 */
class AmberAccent(
    val id: String,
    val label: String,
    val base: Color,
    val edge: Color,
    val soft: Color,
    val deep: Color,
    val end: Color? = null
) {
    /** Isian untuk tombol dan penanda terpilih: warna polos, atau gradient bila [end] ada. */
    val brush: Brush
        get() {
            val to = end
            return if (to == null) SolidColor(base) else Brush.horizontalGradient(listOf(base, to))
        }
}

/** Menurunkan warna tepi, teks terang, dan bayangan dari warna dasar (dan warna akhir untuk gradient). */
private fun accentOf(id: String, label: String, base: Color, end: Color? = null): AmberAccent {
    val mid = if (end == null) base else lerp(base, end, 0.5f)
    return AmberAccent(
        id = id,
        label = label,
        base = base,
        edge = lerp(mid, Color.White, 0.55f),
        soft = lerp(mid, Color.White, 0.62f),
        deep = lerp(base, Color.Black, 0.55f),
        end = end
    )
}

/** Aksen identitas Ellen dari token baru: tepi, teks, dan bayangan diturunkan dari warna dasarnya. */
private fun ellenAccent(id: String, label: String, base: Color, highlight: Color, deep: Color): AmberAccent =
    AmberAccent(
        id = id,
        label = label,
        base = base,
        edge = highlight,
        soft = lerp(highlight, Color.White, 0.20f),
        deep = deep
    )

/**
 * Pilihan aksen yang tampil di Pengaturan > Tampilan. Empat pertama adalah identitas Ellen
 * (crimson bawaan, lalu merah muda, amber, ungu); sisanya pilihan lama yang tetap dikenali
 * supaya pengguna lama tidak berubah.
 */
val AMBER_ACCENTS = listOf(
    ellenAccent("crimson", "Crimson", EllenColors.Crimson, EllenColors.CrimsonHighlight, EllenColors.CrimsonDeep),
    ellenAccent("ellen-pink", "Merah muda", EllenColors.Pink, Color(0xFFFBCFE8), Color(0xFF9D174D)),
    ellenAccent("ellen-amber", "Amber", EllenColors.Amber, Color(0xFFFDE68A), Color(0xFF92400E)),
    ellenAccent("ellen-purple", "Ungu", EllenColors.Purple, Color(0xFFDDD6FE), Color(0xFF5B21B6)),
    AmberAccent("navy", "Navy", Color(0xFF1F3380), Color(0xFF8F99C0), Color(0xFFA9BDFF), Color(0xFF0F1A4D)),
    AmberAccent("green", "Hijau", Color(0xFF2FB86C), Color(0xFF9ADDB8), Color(0xFF8DF0B8), Color(0xFF14603A)),
    AmberAccent("purple", "Ungu", Color(0xFF6B4BD1), Color(0xFFB9A8EC), Color(0xFFC9B8FF), Color(0xFF39257D)),
    AmberAccent("teal", "Teal", Color(0xFF14A3A8), Color(0xFF8FD6D9), Color(0xFF8FE6EA), Color(0xFF0A5659)),
    // Warna yang sering menyatu dengan wallpaper Minecraft: langit malam, hutan, senja, laut, bunga sakura, obor.
    accentOf("blue", "Biru", Color(0xFF2F62D8)),
    accentOf("sky", "Biru langit", Color(0xFF1E88C7)),
    accentOf("pink", "Merah muda", Color(0xFFC93F78)),
    accentOf("red", "Merah", Color(0xFFCC3F4A)),
    accentOf("orange", "Jingga", Color(0xFFD9692A)),
    accentOf("amber", "Amber", Color(0xFFC48A14)),
    accentOf("forest", "Hutan", Color(0xFF2E7D4F)),
    accentOf("gray", "Abu-abu", Color(0xFF52627A)),
    // Gradient halus: dua warna berdekatan yang bergeser pelan dari kiri ke kanan.
    accentOf("dusk", "Senja", Color(0xFF6B4BD1), Color(0xFFC04B9C)),
    accentOf("dawn", "Fajar", Color(0xFFD9692A), Color(0xFFC93F78)),
    accentOf("ocean", "Samudra", Color(0xFF1F5FD0), Color(0xFF14A3A8)),
    accentOf("aurora", "Aurora", Color(0xFF14A3A8), Color(0xFF5B6CE0)),
    accentOf("midnight", "Tengah malam", Color(0xFF1F3380), Color(0xFF6B4BD1)),
    accentOf("ember", "Bara", Color(0xFFCC3F4A), Color(0xFFD9892A))
)

/**
 * Pilihan cepat yang tampil di Pengaturan > Tampilan: empat aksen identitas Ellen.
 * Aksen lain di [AMBER_ACCENTS] tetap dikenali (pengguna lama yang sudah memilihnya tidak
 * berubah), dan warna apa pun bisa dipilih lewat tombol +.
 */
val AMBER_QUICK_SOLID_IDS = ELLEN_ACCENT_IDS
val AMBER_QUICK_GRADIENT_IDS = listOf("dusk", "dawn", "ocean", "aurora")

private const val CUSTOM_SOLID_PREFIX = "c:"
private const val CUSTOM_GRADIENT_PREFIX = "g:"

private fun hexOf(color: Color): String = "%06X".format(color.toArgb() and 0xFFFFFF)

private fun colorOfHex(hex: String): Color? {
    if (hex.length != 6) return null
    val v = hex.toLongOrNull(16) ?: return null
    return Color((0xFF000000L or v).toInt())
}

/** Id aksen warna sendiri (polos), mis. "c:1F3380". */
fun customAccentId(color: Color): String = CUSTOM_SOLID_PREFIX + hexOf(color)

/** Id aksen gradient sendiri dari dua warna (kiri ke kanan), mis. "g:6B4BD1:C04B9C". */
fun customGradientId(from: Color, to: Color): String =
    CUSTOM_GRADIENT_PREFIX + hexOf(from) + ":" + hexOf(to)

private fun parseCustomAccent(id: String?): AmberAccent? {
    if (id == null) return null
    if (id.startsWith(CUSTOM_SOLID_PREFIX)) {
        val c = colorOfHex(id.removePrefix(CUSTOM_SOLID_PREFIX)) ?: return null
        return accentOf(id, "Warna sendiri", c)
    }
    if (id.startsWith(CUSTOM_GRADIENT_PREFIX)) {
        val parts = id.removePrefix(CUSTOM_GRADIENT_PREFIX).split(":")
        if (parts.size != 2) return null
        val a = colorOfHex(parts[0]) ?: return null
        val b = colorOfHex(parts[1]) ?: return null
        return accentOf(id, "Gradient sendiri", a, b)
    }
    return null
}

/** Aksen untuk sebuah id: warna sendiri ("c:..." atau "g:..."), pilihan di [AMBER_ACCENTS], atau bawaan bila tidak dikenal. */
fun amberAccentFromId(id: String?): AmberAccent =
    parseCustomAccent(id) ?: AMBER_ACCENTS.firstOrNull { it.id == id } ?: AMBER_ACCENTS.first()

/**
 * Aksen yang dulu dipakai gaya Simple untuk rona dan kepekatan tertentu, sebagai id warna sendiri.
 * Dipakai sekali untuk memindahkan pengguna gaya Simple ke Default tanpa mengubah warna tombolnya.
 */
fun legacySimpleAccentId(hue: Int, tone: Int): String {
    val h = hue.coerceIn(0, 359).toFloat()
    val t = tone.coerceIn(0, 100) / 100f
    return customAccentId(Color.hsv(h, 0.80f * t, 0.50f + 0.10f * t))
}

/**
 * Gaya tampilan: DEFAULT = tema AmberLauncher sendiri, LIQUID = kaca buram (blur) ala liquid glass.
 * Gaya Simple yang dulu ada sudah digabung ke Default sebagai pilihan "Warna UI" (lihat [AmberUi.setTint]);
 * id "simple" di berkas lama dibaca sebagai Default.
 */
enum class AmberStyle(val id: String, val label: String) {
    DEFAULT("default", "Default"),
    LIQUID("liquid", "Liquid Glass");

    companion object {
        fun fromId(id: String?): AmberStyle = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * Warna UI, diturunkan dari satu warna pilihan: [hue] 0 - 359 dan [tone] 0 - 100 (kepekatan warna,
 * 0 = abu-abu netral). Panel gelap tembus pandang yang diwarnai tipis dan tepi tipis yang ikut berwarna,
 * jadi seluruh launcher terlihat satu warna yang serasi dengan wallpaper pilihan.
 */
private class TintPalette(hue: Int, tone: Int) {
    private val h = hue.coerceIn(0, 359).toFloat()
    private val t = tone.coerceIn(0, 100) / 100f

    val surface = Color.hsv(h, 0.80f * t, 0.20f, 0.46f)
    val surfaceRaised = Color.hsv(h, 0.35f * t, 1f, 0.10f)
    val border = Color.hsv(h, 0.30f * t, 1f, 0.26f)
    val borderStrong = Color.hsv(h, 0.30f * t, 1f, 0.44f)
    val homeGlass = Color.hsv(h, 0.70f * t, 0.16f, 0.64f)
    val homeGlassEdge = Color.hsv(h, 0.30f * t, 1f, 0.34f)
    val menuCard = Color.hsv(h, 0.55f * t, 0.11f, 0.94f)
}

/**
 * Warna tampilan baru: kaca gelap dengan aksen. Dipakai Home, Mod, Akun, Pengaturan.
 * Aksen, gaya, Warna UI, tepi, dan kepekatan panel bisa diganti pengguna; karena disimpan sebagai state
 * Compose, semua layar langsung ikut berubah tanpa memulai ulang.
 */
object AmberUi {
    private var accentPreset by mutableStateOf(AMBER_ACCENTS.first())
    private var tintOn by mutableStateOf(false)
    private var tintHue by mutableStateOf(215)
    private var tintTone by mutableStateOf(55)
    private val tint by derivedStateOf { TintPalette(tintHue, tintTone) }

    /** Tepi (outline) panel, kartu, dan tombol: nyala atau mati. */
    var outlineOn by mutableStateOf(true)
        private set

    /** Kekuatan tepi, 1f = bawaan. */
    var outlineStrength by mutableStateOf(1f)
        private set

    private var outlineFollowAccent by mutableStateOf(false)

    /** Kepekatan panel dan kartu, 1f = bawaan. */
    private var panelOpacity by mutableStateOf(1f)

    /** Gaya tampilan aktif. */
    var style by mutableStateOf(AmberStyle.DEFAULT)
        private set

    /** Chế độ chủ đề: "dark", "amoled", "light", "custom". */
    private val _themeMode = mutableStateOf("dark")
    val themeMode: String get() = _themeMode.value

    fun setThemeMode(mode: String?) {
        _themeMode.value = when (mode?.lowercase()) {
            "amoled", "light", "custom" -> mode.lowercase()
            else -> "dark"
        }
    }

    val isLight: Boolean get() = themeMode == "light"
    val isAmoled: Boolean get() = themeMode == "amoled"

    /** Seberapa gelap latar (0f..1f), dari slider "Redupkan latar". Dipakai juga oleh kaca Liquid Glass. */
    var dim by mutableStateOf(0.5f)
        private set

    fun applyDim(value: Float) {
        dim = value.coerceIn(0f, 1f)
    }

    /** [id] boleh id pilihan di [AMBER_ACCENTS] atau warna sendiri ("c:RRGGBB", "g:RRGGBB:RRGGBB"). */
    fun setAccent(id: String?) {
        accentPreset = amberAccentFromId(id)
    }

    fun setStyle(id: String?) {
        style = AmberStyle.fromId(id)
    }

    /** Warna UI (rona 0 - 359, kepekatan 0 - 100). Bila [on] mati, panel memakai warna bawaan. */
    fun setTint(on: Boolean, hue: Int, tone: Int) {
        tintOn = on
        tintHue = hue.coerceIn(0, 359)
        tintTone = tone.coerceIn(0, 100)
    }

    /** Tepi: [strengthPct] 30 - 200 (100 = bawaan); [followAccent] = tepi memakai warna aksen. */
    fun setOutline(on: Boolean, strengthPct: Int, followAccent: Boolean) {
        outlineOn = on
        outlineStrength = strengthPct.coerceIn(30, 200) / 100f
        outlineFollowAccent = followAccent
    }

    /** Kepekatan panel dan kartu, 60 - 140 (100 = bawaan). */
    fun setPanelOpacity(pct: Int) {
        panelOpacity = pct.coerceIn(60, 140) / 100f
    }

    /**
     * Menerapkan semua setelan tampilan sekaligus (dipakai saat launcher dan game dibuka).
     * [context] opsional: bila ada, tingkat kaca juga menyesuaikan RAM perangkat dan
     * Penghemat Baterai Android.
     */
    fun applySettings(s: LauncherSettings, context: Context? = null) {
        setAccent(s.accentColor)
        setStyle(s.uiStyle)
        setThemeMode(s.themeMode)
        setTint(s.uiTintOn || s.themeMode == "custom", s.simpleHue, s.simpleTone)
        setOutline(s.outlineOn, s.outlineStrength, s.outlineFollowAccent)
        setPanelOpacity(s.panelOpacityPct)
        applyDim(s.bgDim / 100f)
        if (context != null) EllenGlassUi.refreshEnvironment(context, s) else EllenGlassUi.applySettings(s)
    }

    val Accent: Color get() = accentPreset.base

    /** Isian aksen untuk tombol dan penanda terpilih. Polos untuk aksen biasa, gradient halus untuk aksen gradient. */
    val AccentBrush: Brush get() = accentPreset.brush
    val AccentEdge: Color get() = accentPreset.edge
    val AccentSoft: Color get() = accentPreset.soft
    val AccentDeep: Color get() = accentPreset.deep

    // --- Identitas tetap: crimson Ellen, teks dingin, ungu editorial, perak dingin ---

    /** Crimson Ellen: penanda merek yang tidak ikut aksen pilihan pengguna. */
    val BrandAmber: Color get() = EllenColors.Crimson
    val BrandAmberSoft: Color get() = EllenColors.CrimsonHighlight
    val BrandCream: Color get() = EllenColors.Text
    val BrandForest: Color get() = EllenColors.Purple

    /**
     * Aksen kedua koral merah muda: tepi bercahaya, penanda informasi, dan detail kaca.
     * Perak dingin tersedia lewat [Silver] untuk detail yang butuh kontras netral.
     */
    val Secondary: Color get() = if (isLight) EllenColors.CoralPinkDeep else EllenColors.CoralPink
    val SecondarySoft: Color get() = if (isLight) EllenColors.CoralPinkDeep else EllenColors.CoralPinkSoft
    val SecondaryDeep: Color get() = EllenColors.CoralPinkDeep

    /** Perak dingin untuk garis, ikon redup, dan detail netral. */
    val Silver: Color get() = EllenColors.ColdSilver

    /** Kilau crimson paling terang. */
    val Highlight: Color get() = EllenColors.CrimsonHighlight

    /** Tint koral tipis untuk isian penanda informasi. */
    val SecondaryTint: Color get() = Secondary.copy(alpha = 0.16f)

    // Permukaan: mendukung Dark, AMOLED (#000000), Light dan Custom tint.

    /** Latar paling dalam (tinta) di balik semua permukaan kaca. */
    val Background: Color
        get() = when {
            isAmoled -> Color(0xFF000000)
            isLight -> Color(0xFFF3F2EE)
            else -> EllenColors.Charcoal
        }

    val Surface: Color
        get() = panelAlpha(
            when {
                tintOn -> tint.surface
                isAmoled -> Color(0xEC000000)
                isLight -> Color(0xE0F5F6FA)
                else -> Color(0x8A0B0D10)
            }
        )
    val SurfaceRaised: Color
        get() = raised(
            when {
                tintOn -> tint.surfaceRaised
                isAmoled -> Color(0x18FFFFFF)
                isLight -> Color(0x16000000)
                else -> Color(0x14FFFFFF)
            }
        )

    /** Lapisan permukaan paling tipis: latar kartu dalam panel. */
    val SurfaceLow: Color
        get() = raised(if (isLight) Color(0x0D000000) else Color(0x0AFFFFFF))

    /** Lapisan permukaan lebih terang: kontrol, pil, dan baris terpilih. */
    val SurfaceHigh: Color
        get() = raised(if (isLight) Color(0x24000000) else Color(0x1AFFFFFF))

    /** Permukaan melayang hampir buram untuk menu dan lembar yang menutupi isi lain. */
    val SurfaceOverlay: Color
        get() = panelAlpha(if (isLight) Color(0xF7FFFFFF) else Color(0xF00B0D10))

    /**
     * Isian untuk tombol dan chip yang tidak terpilih. Dengan tepi nyala cukup transparan; tanpa tepi mereka
     * diberi isian tipis agar tetap terlihat sebagai tombol, bukan teks polos.
     */
    val GhostFill: Color get() = if (outlineOn) Color.Transparent else SurfaceRaised

    /** Garis pembatas, jalur slider, dan lingkaran penanda: selalu terlihat, tidak ikut saklar tepi. */
    val Border: Color
        get() = when {
            tintOn -> tint.border
            isAmoled -> Color(0x30FFFFFF)
            isLight -> Color(0x2814151A)
            else -> Color(0x24FFFFFF)
        }
    val BorderStrong: Color
        get() = when {
            tintOn -> tint.borderStrong
            isAmoled -> Color(0x4DFFFFFF)
            isLight -> Color(0x4814151A)
            else -> Color(0x40FFFFFF)
        }

    /** Tepi panel, kartu, dan tombol: ikut saklar, kekuatan, dan warna tepi di Pengaturan > Tampilan. */
    val Outline: Color get() = outlineOf(Border)
    val OutlineStrong: Color get() = outlineOf(BorderStrong)

    val Text: Color get() = if (isLight) Color(0xFF14151A) else EllenColors.Text
    val TextDim: Color get() = if (isLight) Color(0xFF535663) else EllenColors.TextDim

    /** Teks paling redup: keterangan kecil, nilai kosong, ikon nonaktif. */
    val TextFaint: Color get() = if (isLight) Color(0xFF7A7D88) else EllenColors.TextFaint

    /** Teks/garis paling luar: label pada isian gelap, penanda batas. */
    val TextOutline: Color get() = if (isLight) Color(0xFFB0AEA6) else EllenColors.TextOutline

    val ModrinthGreen = Color(0xFF2FDC7A)

    /** Kaca cho nút/pill trên nền Home. */
    val HomeGlass: Color
        get() = panelAlpha(
            when {
                tintOn -> tint.homeGlass
                isAmoled -> Color(0xDF000000)
                isLight -> Color(0xD8F2F3F7)
                else -> Color(0xD10B0D10)
            }
        )
    val HomeGlassEdge: Color
        get() = outlineOf(
            when {
                tintOn -> tint.homeGlassEdge
                isLight -> Color(0x3314151A)
                else -> Color(0x3DFFFFFF)
            }
        )

    /** Kartu menu akun cepat di Home. */
    val MenuCard: Color
        get() = panelAlpha(
            when {
                tintOn -> tint.menuCard
                isAmoled -> Color(0xFA000000)
                isLight -> Color(0xF5F6F7FB)
                else -> Color(0xF20B0D10)
            }
        )

    /** Merah untuk aksi hapus. */
    val Danger = EllenColors.Danger

    /** Hijau untuk status berhasil/online. */
    val Success: Color get() = if (isLight) Color(0xFF1F8F5B) else Color(0xFF4ECB8D)

    /** Oranye untuk peringatan yang bukan galat. */
    val Warning: Color get() = if (isLight) Color(0xFF9A6410) else Color(0xFFF0B45A)

    /**
     * Tanpa tepi, batas panel hanya terlihat dari selisih warna dengan latar. Karena itu panel dibuat sedikit
     * lebih pekat dan lebih terang dari latar, supaya tidak menyatu dengan wallpaper dan tulisan di belakangnya
     * tidak tembus. Slider kepekatan panel tetap berlaku di atasnya.
     */
    private fun panelAlpha(base: Color): Color {
        val edgeless = !outlineOn
        val tone = if (edgeless) lerp(base, Color.White, 0.07f) else base
        val boost = if (edgeless) 1.25f else 1f
        return tone.copy(alpha = (base.alpha * panelOpacity * boost).coerceIn(0.05f, 0.98f))
    }

    /** Isian tipis (kartu kecil, kolom, tombol bulat) dibuat lebih tegas bila tidak ada tepi. */
    private fun raised(base: Color): Color =
        if (outlineOn) base else base.copy(alpha = (base.alpha * 1.7f).coerceAtMost(0.30f))

    private fun outlineOf(base: Color): Color {
        if (!outlineOn) return Color.Transparent
        val alpha = (base.alpha * outlineStrength).coerceIn(0f, 1f)
        return if (outlineFollowAccent) {
            accentPreset.soft.copy(alpha = (alpha * 1.8f).coerceAtMost(1f))
        } else {
            base.copy(alpha = alpha)
        }
    }
}

/**
 * Lapisan gelap di atas latar pilihan pengguna untuk semua layar selain Home, supaya kartu
 * dan teks tetap terbaca di foto yang terang. [dim] 0f..1f dari slider "Redupkan latar".
 */
fun amberScrimBrush(dim: Float): Brush {
    val d = dim.coerceIn(0f, 1f)
    val top = d * 0.9f
    val bottom = (0.3f + d * 0.85f).coerceAtMost(0.92f)
    val base = when {
        AmberUi.isAmoled -> Color(0xFF000000)
        AmberUi.isLight -> Color(0xFFF3F2EE)
        else -> EllenColors.Charcoal
    }
    return Brush.verticalGradient(
        listOf(
            base.copy(alpha = top),
            base.copy(alpha = (top + bottom) / 2f),
            base.copy(alpha = bottom)
        )
    )
}
