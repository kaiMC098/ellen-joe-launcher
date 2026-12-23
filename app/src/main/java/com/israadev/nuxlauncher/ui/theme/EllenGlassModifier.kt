package com.israadev.nuxlauncher.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.settings.SettingsManager

/**
 * Peran permukaan kaca. Hanya peran yang [allowsBlur] yang boleh memakai blur; sisanya
 * selalu permukaan tembus pandang biasa. Ini yang menjaga Liquid Glass tetap terkendali:
 * tidak pernah menjadi lapisan penuh satu layar, dan tidak pernah memburamkan isi daftar
 * yang sedang digulir (daftar memakai [Surface]).
 */
enum class EllenGlassRole(val allowsBlur: Boolean) {
    /** Pil bar atas dan navigasi. */
    TopBar(true),

    /** Lembar unduhan dan panel bawah. */
    Sheet(true),

    /** Dialog konfirmasi dan jendela kecil. */
    Dialog(true),

    /** Kartu melayang, pil, dan tombol kecil di atas latar. */
    FloatingCard(true),

    /** Permukaan biasa: tidak pernah memakai blur. */
    Surface(false)
}

/**
 * Kemampuan perangkat. RenderEffect (blur) baru ada di Android 12 (API 31); Android 8-11
 * otomatis memakai permukaan tembus pandang.
 */
object EllenGlassCapabilities {
    val supportsBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

/**
 * Status kaca yang dipakai bersama. Nilai yang diminta (dari pengaturan) dipisahkan dari nilai
 * yang benar-benar dipakai, supaya penurunan otomatis (hemat baterai, RAM kecil, tanpa blur)
 * tidak menimpa pilihan pengguna.
 */
object EllenGlassUi {
    /** Di bawah ini perangkat dianggap RAM kecil (sama dengan batas HP kelas bawah launcher). */
    const val LOW_RAM_MB = 4096

    var requested by mutableStateOf(EllenGlassLevel.LIGHT)
        private set
    var effective by mutableStateOf(EllenGlassLevel.LIGHT)
        private set
    var appPowerSaver by mutableStateOf(false)
        private set
    var systemPowerSaver by mutableStateOf(false)
        private set
    var lowRam by mutableStateOf(false)
        private set

    /** True bila tingkat yang dipakai lebih rendah dari pilihan pengguna. */
    val autoDowngraded: Boolean get() = effective != requested

    /** True bila perangkat ini bisa memakai blur sama sekali. */
    val blurAvailable: Boolean get() = EllenGlassCapabilities.supportsBlur

    private var cachedContext: Context? = null
    private var cachedTotalRamMb = -1

    fun applyLevel(level: EllenGlassLevel) {
        requested = level
        recompute()
    }

    /** Menerapkan pilihan dari pengaturan tanpa menyentuh deteksi lingkungan. */
    fun applySettings(s: LauncherSettings) {
        appPowerSaver = s.powerSaverMode
        applyLevel(EllenGlassLevel.fromId(s.glassLevel))
    }

    /**
     * Membaca lingkungan sekali dan menghitung tingkat yang dipakai. [systemPowerSaver] boleh
     * diberikan bila pemanggil sudah memantau Penghemat Baterai Android (lihat rememberPowerSaveMode).
     */
    fun refreshEnvironment(context: Context, s: LauncherSettings, systemPowerSaver: Boolean? = null) {
        val app = context.applicationContext
        appPowerSaver = s.powerSaverMode
        this.systemPowerSaver = systemPowerSaver
            ?: ((app.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true)
        if (cachedContext !== app || cachedTotalRamMb <= 0) {
            cachedContext = app
            cachedTotalRamMb = SettingsManager.getTotalDeviceMemoryMb(app)
        }
        val lowRamDevice = (app.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice == true
        lowRam = lowRamDevice || cachedTotalRamMb < LOW_RAM_MB
        requested = EllenGlassLevel.fromId(s.glassLevel)
        recompute()
    }

    private fun recompute() {
        effective = resolveEllenGlassLevel(
            requested = requested,
            batterySaver = appPowerSaver || systemPowerSaver,
            lowRam = lowRam,
            blurAvailable = blurAvailable
        )
    }
}

/**
 * Kaca terkendali untuk satu permukaan.
 *
 * Bila blur tersedia dan latar yang diburamkan sudah disediakan induk (lihat LocalGlassBackdrop),
 * latar itu digambar di belakang, lalu ditimpa tabir gelap tipis supaya teks selalu terbaca.
 * Bila tidak (Android 8-11, gaya tanpa latar blur, atau peran [EllenGlassRole.Surface]),
 * hasilnya permukaan tembus pandang gelap dengan kilau dan tepi tipis, bukan lapisan tebal.
 *
 * Semua jalur mendapat bahasa kaca yang sama: tepi specular 1dp yang terang di kiri-atas dan
 * memudar ke kanan-bawah, sorot dalam di tepi atas, dan bayangan dalam di tepi bawah.
 */
fun Modifier.ellenGlass(
    shape: Shape,
    role: EllenGlassRole = EllenGlassRole.FloatingCard,
    level: EllenGlassLevel = EllenGlassUi.effective,
    fill: Color? = null,
    edge: Color? = null
): Modifier = composed {
    val spec = EllenGlassPresets.spec(level)
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current
    // Sudut kaca iOS: bentuk bulat kecil yang seragam dinaikkan; pil dan bentuk editorial tetap.
    val glassShape = remember(shape, density) { shape.glassRoundedShape(density) }
    val outlineOn = AmberUi.outlineOn
    val outlineStrength = AmberUi.outlineStrength
    val useBlur = role.allowsBlur &&
        level != EllenGlassLevel.OFF &&
        backdrop != null &&
        EllenGlassCapabilities.supportsBlur

    val borderWidthPx = with(density) { EllenGlassMetrics.BorderWidth.toPx() }
    val edgeColor = edge ?: EllenColors.GlassEdge

    if (useBlur) {
        var origin by remember { mutableStateOf(Offset.Zero) }
        this
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clip(glassShape)
            .drawBehind {
                translate(-origin.x, -origin.y) { drawLayer(backdrop) }
                // Tabir gelap di belakang teks: kontras selalu terjaga di atas wallpaper apa pun.
                drawRect(scrimColor(spec))
                drawRect(tintBrush(spec))
                drawRect(sheenBrush(spec))
                drawInnerDepth(spec)
            }
            .drawWithContent {
                drawContent()
                drawSpecularBorder(
                    shape = glassShape,
                    widthPx = borderWidthPx,
                    alpha = if (outlineOn) spec.borderAlpha * outlineStrength else 0f,
                    highlight = if (outlineOn) spec.specularAlpha * outlineStrength else 0f,
                    base = edgeColor
                )
            }
    } else {
        val surface = fill ?: EllenGlassPresets.fallbackFill(level)
        this
            .clip(glassShape)
            .background(surface, glassShape)
            .drawBehind {
                drawRect(fallbackScrimBrush(spec))
                drawRect(sheenBrush(spec))
                drawInnerDepth(spec)
            }
            .drawWithContent {
                drawContent()
                drawSpecularBorder(
                    shape = glassShape,
                    widthPx = borderWidthPx,
                    alpha = if (outlineOn) spec.borderAlpha * outlineStrength else 0f,
                    highlight = if (outlineOn) spec.specularAlpha * outlineStrength else 0f,
                    base = edgeColor
                )
            }
    }
}

/** Tabir kaca: gelap di tema gelap, terang di tema terang (teksnya pun berganti). */
private fun scrimColor(spec: EllenGlassSpec): Color {
    val base = if (AmberUi.isLight) Color.White else EllenColors.GlassScrim
    return base.copy(alpha = spec.scrimAlpha)
}

/** Isian kaca bertingkat: sedikit lebih terang di atas, lebih pekat di bawah. */
private fun tintBrush(spec: EllenGlassSpec): Brush {
    val tint = if (AmberUi.isLight) Color.White else EllenColors.GlassTint
    return Brush.verticalGradient(
        0f to tint.copy(alpha = spec.tintAlpha * 0.80f),
        0.55f to tint.copy(alpha = spec.tintAlpha * 0.95f),
        1f to tint.copy(alpha = spec.tintAlpha)
    )
}

/** Kilau lembut dari tepi atas ke bawah (gloss kaca, bukan garis tepi). */
private fun sheenBrush(spec: EllenGlassSpec): Brush {
    val a = spec.sheenAlpha
    if (a <= 0f) return Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Transparent)
    return Brush.verticalGradient(
        0f to Color.White.copy(alpha = a),
        0.42f to Color.White.copy(alpha = a * 0.28f),
        1f to Color.Transparent
    )
}

/** Tabir tipis untuk jalur tanpa blur: tetap menjaga teks terbaca di atas permukaan tembus pandang. */
private fun fallbackScrimBrush(spec: EllenGlassSpec): Brush {
    val base = if (AmberUi.isLight) Color.White else EllenColors.GlassScrim
    return Brush.verticalGradient(
        0f to base.copy(alpha = spec.scrimAlpha * 0.60f),
        0.55f to base.copy(alpha = spec.scrimAlpha * 0.38f),
        1f to base.copy(alpha = spec.scrimAlpha * 0.24f)
    )
}

/**
 * Kedalaman kaca: sorot tipis di bawah tepi atas (pantulan cahaya) dan bayangan dalam
 * di tepi bawah (tebal kaca). Keduanya digambar di belakang konten, jadi teks tidak ikut dibayangi.
 */
private fun DrawScope.drawInnerDepth(spec: EllenGlassSpec) {
    val highlight = spec.innerHighlightAlpha
    if (highlight > 0f) {
        drawRect(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = highlight),
                0.16f to Color.White.copy(alpha = highlight * 0.55f),
                0.50f to Color.White.copy(alpha = highlight * 0.14f),
                0.85f to Color.Transparent
            )
        )
    }
    val shadow = spec.innerShadowAlpha
    if (shadow > 0f) {
        drawRect(
            Brush.verticalGradient(
                0.55f to Color.Transparent,
                0.86f to EllenColors.GlassInnerShadow.copy(alpha = shadow * 0.35f),
                1f to EllenColors.GlassInnerShadow.copy(alpha = shadow)
            )
        )
    }
}

/**
 * Tepi specular 1dp: gradien dari kiri-atas (terang) ke kanan-bawah (redup/transparan),
 * seperti pantulan cahaya di tepi kaca iOS. Digambar setengah tebal ke dalam bentuk supaya
 * seluruh garis terlihat dan tidak terpotong clip.
 */
private fun DrawScope.drawSpecularBorder(
    shape: Shape,
    widthPx: Float,
    alpha: Float,
    highlight: Float,
    base: Color
) {
    if (widthPx <= 0f || alpha <= 0.01f) return
    inset(widthPx / 2f) {
        val brightAlpha = highlight.coerceAtLeast(alpha * 0.6f).coerceIn(0f, 1f)
        val bright = if (AmberUi.isLight) {
            lerp(base, Color.Black, 0.35f).copy(alpha = brightAlpha)
        } else {
            lerp(base, EllenColors.GlassSpecular, 0.85f).copy(alpha = brightAlpha)
        }
        val brush = Brush.linearGradient(
            colorStops = arrayOf(
                0f to bright,
                0.30f to base.copy(alpha = (alpha * 0.60f).coerceIn(0f, 1f)),
                0.62f to base.copy(alpha = (alpha * 0.16f).coerceIn(0f, 1f)),
                1f to base.copy(alpha = (alpha * 0.05f).coerceIn(0f, 1f))
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(outline = outline, brush = brush, style = Stroke(width = widthPx))
    }
}

/**
 * Sudut kaca bergaya iOS/iPadOS tanpa mengubah pemanggil: bentuk bulat yang seragam dan
 * masih kecil dinaikkan ke [EllenGlassMetrics.MinRadius]. Pil penuh (percent 50), bentuk
 * potong editorial, bentuk asimetris, dan sudut yang sudah besar dibiarkan apa adanya.
 */
private fun Shape.glassRoundedShape(density: Density): Shape {
    if (this !is RoundedCornerShape) return this
    val probe = Size(1000f, 1000f)
    val corners = listOf(topStart, topEnd, bottomEnd, bottomStart)
    val px = corners.map { it.toPx(probe, density) }
    val visible = px.filter { it > 0.5f }
    if (visible.isEmpty()) return this
    // Hanya bentuk seragam (atau seragam + sudut rata); asimetris editorial dibiarkan.
    if (visible.any { it != visible.first() }) return this
    // Percent-based (pil) atau sudut yang sudah sangat besar: jangan diubah.
    if (visible.first() > 200f) return this
    val target = with(density) { EllenGlassMetrics.MinRadius.toPx() }
    if (visible.first() >= target) return this

    val radius = EllenGlassMetrics.MinRadius
    return RoundedCornerShape(
        topStart = if (px[0] > 0.5f) radius else 0.dp,
        topEnd = if (px[1] > 0.5f) radius else 0.dp,
        bottomEnd = if (px[2] > 0.5f) radius else 0.dp,
        bottomStart = if (px[3] > 0.5f) radius else 0.dp
    )
}
