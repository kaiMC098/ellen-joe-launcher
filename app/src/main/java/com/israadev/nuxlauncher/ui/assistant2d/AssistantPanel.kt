package com.israadev.nuxlauncher.ui.assistant2d

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleMood
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenColors
import com.israadev.nuxlauncher.ui.theme.EllenGlassRole
import com.israadev.nuxlauncher.ui.theme.EllenRadii
import com.israadev.nuxlauncher.ui.theme.EllenType
import com.israadev.nuxlauncher.ui.theme.ellenGlass
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Bingkai kaca Ellen: aura seragam, partikel 2D, sprite Ellen, tepi kaca 1 dp, kartu pilihan
 * seragam dengan pratinjau gambar asli, serta pratinjau 5 ekspresi interaktif.
 *
 * Kaca mengikuti sistem Liquid Glass yang sudah ada ([ellenGlass]):
 * - API 31+ : aura di belakang diburamkan dengan RenderEffect lewat [Modifier.blur];
 *   bila induk menyediakan backdrop, kaca ikut memakai blur penuh.
 * - API 26-30: tanpa blur, hanya permukaan tembus pandang + tepi specular 1 dp.
 */
@Composable
fun AssistantCharacterPanel(
    state: AssistantState,
    outfit: EllenOutfit,
    mood: AssistantIdleMood?,
    speech: String?,
    active: Boolean,
    voiceEnabled: Boolean,
    vfxEnabled: Boolean,
    densityScale: Float,
    onInteract: () -> Unit,
    onOutfitSelected: (EllenOutfit) -> Unit,
    onAlertLog: () -> Unit,
    onAlertSuggestion: () -> Unit,
    modifier: Modifier = Modifier,
    stageHeight: Dp = DEFAULT_PANEL_HEIGHT,
    showExpressionPreview: Boolean = true
) {
    val shape = EllenRadii.GlassCardShape
    val accent = Color(outfit.accentArgb)
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Pratinjau ekspresi opsional: kembali otomatis ke keadaan asli setelah 4,5 detik.
    var preview by remember { mutableStateOf<ExpressionPreset?>(null) }
    var previewToken by remember { mutableIntStateOf(0) }
    LaunchedEffect(previewToken) {
        if (previewToken == 0) return@LaunchedEffect
        delay(4500)
        preview = null
    }
    LaunchedEffect(state) {
        if (state == AssistantState.THINKING || state == AssistantState.ALERT) {
            preview = null
        }
    }

    val shownState = preview?.state ?: state
    val shownMood = if (preview != null) preview?.mood else mood
    val shownSpeech = preview?.caption ?: speech

    var replySignal by remember { mutableIntStateOf(0) }
    LaunchedEffect(shownSpeech) {
        if (!shownSpeech.isNullOrBlank()) replySignal++
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeight)
                .ellenGlass(shape = shape, role = EllenGlassRole.FloatingCard)
        ) {
            // Aura seragam: gradien lembut, diburamkan hanya di Android 12+.
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (canBlur) Modifier.blur(28.dp, BlurredEdgeTreatment.Unbounded) else Modifier)
            ) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.30f),
                            accent.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.56f),
                        radius = size.maxDimension * 0.65f
                    )
                )
            }

            // Vinyet bawah tipis agar karakter berdiri jelas di atas bingkai kaca.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.28f)
                        )
                    )
            )

            AssistantVfxLayer(
                outfit = outfit,
                state = shownState,
                enabled = vfxEnabled,
                densityScale = densityScale,
                replySignal = replySignal,
                modifier = Modifier.matchParentSize()
            )

            EllenAssistantView(
                state = shownState,
                outfit = outfit,
                mood = shownMood,
                speech = shownSpeech,
                active = active,
                voiceEnabled = voiceEnabled,
                onInteract = {
                    preview = null
                    onInteract()
                },
                modifier = Modifier.fillMaxSize()
            )

            // Tepi 1 dp: sapuan gradien berputar saat THINKING, kilatan lembut saat ALERT.
            if (shownState == AssistantState.THINKING && active) {
                ThinkingSweepBorder(accent = accent, modifier = Modifier.matchParentSize())
            }
            AlertBorderFlash(
                alert = shownState == AssistantState.ALERT,
                modifier = Modifier.matchParentSize()
            )

            // Tag kecil seragam + status ekspresi di sudut atas.
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = outfit.label.uppercase(),
                    color = AmberUi.SecondarySoft,
                    style = EllenType.Kicker,
                    maxLines = 1
                )
            }
        }

        if (state == AssistantState.ALERT) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AlertChip(
                    text = "Lihat log asli",
                    color = EllenColors.Warning,
                    onClick = onAlertLog,
                    modifier = Modifier.weight(1f)
                )
                AlertChip(
                    text = "Saran cepat",
                    color = EllenColors.CrimsonHighlight,
                    onClick = onAlertSuggestion,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutfitThumbnails(
            outfit = outfit,
            onOutfitSelected = { selected ->
                preview = null
                onOutfitSelected(selected)
            }
        )

        if (showExpressionPreview) {
            Spacer(modifier = Modifier.height(6.dp))
            ExpressionPreviewRow(
                activePreset = preview,
                accent = accent,
                onSelect = { chosen ->
                    if (preview == chosen) {
                        preview = null
                    } else {
                        preview = chosen
                        previewToken++
                    }
                }
            )
        }

        if (outfit.isCustom) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Default memakai Paket S. Bisa diganti PNG/WebP di filesDir/assistant_2d/custom_pack/.",
                color = AmberUi.TextFaint,
                style = EllenType.Caption
            )
        }
    }
}

private val DEFAULT_PANEL_HEIGHT = 248.dp

private enum class ExpressionPreset(
    val label: String,
    val state: AssistantState,
    val mood: AssistantIdleMood? = null,
    val caption: String
) {
    IDLE("Biasa", AssistantState.IDLE, null, "Aku di sini. Siap bantu kapan saja."),
    READY("Siap", AssistantState.READY, null, "Semua siap! Mau mulai main?"),
    SLEEPY("Ngantuk", AssistantState.IDLE, AssistantIdleMood.SLEEPY, "Zzz... bangunkan aku kalau perlu."),
    THINKING("Mikir", AssistantState.THINKING, null, "Hmm... sedang kubaca dulu."),
    ALERT("Alert", AssistantState.ALERT, null, "Ada masalah! Cek log atau saran cepat.")
}

private fun outfitPreviewRes(outfit: EllenOutfit): Int = when (outfit) {
    EllenOutfit.MAID_DEFAULT -> R.drawable.ellen_outfit_maid
    EllenOutfit.SCHOOL_CASUAL -> R.drawable.ellen_school_casual_idle
    EllenOutfit.SHARK_NIGHT -> R.drawable.ellen_shark_night_idle
    EllenOutfit.CUSTOM_PACK -> R.drawable.ellen_custom_pack_idle
}

/** Kartu seragam mini dengan pratinjau karakter asli, mudah dipilih satu ketukan. */
@Composable
private fun OutfitThumbnails(outfit: EllenOutfit, onOutfitSelected: (EllenOutfit) -> Unit) {
    val cardShape = remember { RoundedCornerShape(14.dp) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EllenOutfit.entries.forEach { option ->
            val selected = option == outfit
            val accent = Color(option.accentArgb)
            val displayLabel = if (option == EllenOutfit.CUSTOM_PACK) "Paket S" else option.label
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .clip(cardShape)
                    .background(
                        color = if (selected) accent.copy(alpha = 0.22f) else AmberUi.SurfaceHigh,
                        shape = cardShape
                    )
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accent.copy(alpha = 0.85f) else AmberUi.Outline,
                        shape = cardShape
                    )
                    .clickable { onOutfitSelected(option) }
                    .padding(start = 5.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = outfitPreviewRes(option)),
                        contentDescription = displayLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = displayLabel,
                        color = if (selected) AmberUi.Text else AmberUi.TextDim,
                        style = EllenType.Caption.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(width = 14.dp, height = 2.dp)
                                .background(accent, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

/** Deretan tombol pratinjau 5 ekspresi utama (Biasa, Siap, Ngantuk, Mikir, Alert). */
@Composable
private fun ExpressionPreviewRow(
    activePreset: ExpressionPreset?,
    accent: Color,
    onSelect: (ExpressionPreset) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpressionPreset.entries.forEach { preset ->
            val selected = preset == activePreset
            val pillColor = if (preset == ExpressionPreset.ALERT) EllenColors.Warning else accent
            Box(
                modifier = Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(
                        color = if (selected) pillColor.copy(alpha = 0.22f) else AmberUi.SurfaceHigh.copy(alpha = 0.7f),
                        shape = CircleShape
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) pillColor.copy(alpha = 0.8f) else AmberUi.Outline.copy(alpha = 0.7f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(preset) }
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.label,
                    color = if (selected) AmberUi.Text else AmberUi.TextFaint,
                    style = EllenType.Caption.copy(
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun AlertChip(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(28.dp)
            .background(color.copy(alpha = 0.14f), CircleShape)
            .border(1.dp, color.copy(alpha = 0.45f), CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = color,
            style = EllenType.Caption,
            maxLines = 1
        )
    }
}

/**
 * Sapuan gradien berputar pelan di tepi 1 dp saat berpikir.
 * Satu loop animasi, hanya ada selama keadaan THINKING dan panel aktif.
 */
@Composable
private fun ThinkingSweepBorder(accent: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "thinking-sweep")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "thinking-angle"
    )
    Canvas(modifier = modifier) {
        val brush = Brush.sweepGradient(
            colors = listOf(
                Color.Transparent,
                accent.copy(alpha = 0.0f),
                accent.copy(alpha = 0.85f),
                Color.Transparent
            ),
            center = center
        )
        rotate(degrees = angle, pivot = center) {
            drawOutline(
                outline = EllenRadii.GlassCardShape.createOutline(size, layoutDirection, this),
                brush = brush,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

/** Satu kilatan tepi oranye/merah lembut saat ALERT, lalu diam. Tanpa loop. */
@Composable
private fun AlertBorderFlash(alert: Boolean, modifier: Modifier = Modifier) {
    val flash = remember { Animatable(1f) }
    LaunchedEffect(alert) {
        if (alert) {
            flash.snapTo(0f)
            flash.animateTo(1f, tween(900, easing = LinearEasing))
        }
    }
    val warning = EllenColors.Warning
    Canvas(modifier = modifier) {
        if (!alert || flash.value >= 1f) return@Canvas
        val alpha = (sin(Math.PI * flash.value).toFloat()).coerceIn(0f, 1f)
        drawOutline(
            outline = EllenRadii.GlassCardShape.createOutline(size, layoutDirection, this),
            brush = Brush.linearGradient(
                colors = listOf(warning.copy(alpha = alpha * 0.9f), EllenColors.Crimson.copy(alpha = alpha * 0.55f)),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            ),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
