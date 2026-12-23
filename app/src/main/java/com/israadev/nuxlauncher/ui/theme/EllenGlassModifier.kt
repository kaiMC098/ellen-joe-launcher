package com.israadev.nuxlauncher.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.settings.SettingsManager

/**
 * Peran permukaan kaca. Hanya peran yang [allowsBlur] yang boleh memakai blur; sisanya
 * selalu permukaan tembus pandang biasa. Ini yang menjaga Liquid Glass tetap terkendali:
 * tidak pernah menjadi lapisan penuh satu layar.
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
    val useBlur = role.allowsBlur &&
        level != EllenGlassLevel.OFF &&
        backdrop != null &&
        EllenGlassCapabilities.supportsBlur

    val border = if (AmberUi.outlineOn) {
        Modifier.border(
            width = NuxSizes.GlassBorderSoft,
            brush = NuxGradients.edge(
                base = (edge ?: EllenColors.GlassEdge).copy(
                    alpha = (spec.borderAlpha * AmberUi.outlineStrength).coerceIn(0f, 1f)
                ),
                glow = EllenColors.CoralPink
            ),
            shape = shape
        )
    } else {
        Modifier
    }

    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = spec.sheenAlpha),
        0.45f to Color.White.copy(alpha = spec.sheenAlpha * 0.25f),
        1f to Color.Transparent
    )

    if (useBlur) {
        var origin by remember { mutableStateOf(Offset.Zero) }
        this
            .onGloballyPositioned { origin = it.positionInRoot() }
            .clip(shape)
            .drawBehind {
                translate(-origin.x, -origin.y) { drawLayer(backdrop) }
                // Tabir gelap di belakang teks: kontras selalu terjaga di atas wallpaper apa pun.
                drawRect(scrimColor(spec))
                drawRect(tintBrush(spec))
                drawRect(sheen)
            }
            .then(border)
    } else {
        val surface = fill ?: EllenGlassPresets.fallbackFill(level)
        this
            .clip(shape)
            .background(surface, shape)
            .drawBehind {
                drawRect(fallbackScrimBrush(spec))
                drawRect(sheen)
            }
            .then(border)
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
        0f to tint.copy(alpha = spec.tintAlpha * 0.85f),
        1f to tint.copy(alpha = spec.tintAlpha)
    )
}

/** Tabir tipis untuk jalur tanpa blur: tetap menjaga teks terbaca di atas permukaan tembus pandang. */
private fun fallbackScrimBrush(spec: EllenGlassSpec): Brush {
    val base = if (AmberUi.isLight) Color.White else EllenColors.GlassScrim
    return Brush.verticalGradient(
        0f to base.copy(alpha = spec.scrimAlpha * 0.55f),
        1f to base.copy(alpha = spec.scrimAlpha * 0.20f)
    )
}
