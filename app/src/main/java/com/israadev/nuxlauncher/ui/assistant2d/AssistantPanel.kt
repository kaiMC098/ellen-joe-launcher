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
import androidx.compose.ui.unit.dp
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
import kotlin.math.sin

/**
 * Bingkai kaca Ellen: aura seragam, partikel 2D, sprirt Ellen, tepi kaca 1 dp, dan deretan pil
 * seragam yang bisa digeser.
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
    modifier: Modifier = Modifier
) {
    val shape = EllenRadii.GlassCardShape
    val accent = Color(outfit.accentArgb)
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var replySignal by remember { mutableIntStateOf(0) }
    LaunchedEffect(speech) {
        if (!speech.isNullOrBlank()) replySignal++
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PANEL_HEIGHT)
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
                            accent.copy(alpha = 0.26f),
                            accent.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.58f),
                        radius = size.maxDimension * 0.62f
                    )
                )
            }

            AssistantVfxLayer(
                outfit = outfit,
                state = state,
                enabled = vfxEnabled,
                densityScale = densityScale,
                replySignal = replySignal,
                modifier = Modifier.matchParentSize()
            )

            EllenAssistantView(
                state = state,
                outfit = outfit,
                mood = mood,
                speech = speech,
                active = active,
                voiceEnabled = voiceEnabled,
                onInteract = onInteract,
                modifier = Modifier.fillMaxSize()
            )

            // Tepi 1 dp: sapuan gradien berputar saat THINKING, kilatan lembut saat ALERT.
            if (state == AssistantState.THINKING && active) {
                ThinkingSweepBorder(accent = accent, modifier = Modifier.matchParentSize())
            }
            AlertBorderFlash(
                alert = state == AssistantState.ALERT,
                modifier = Modifier.matchParentSize()
            )

            // Label kecil seragam di pojok, seperti tag editorial.
            Text(
                text = outfit.label.uppercase(),
                color = AmberUi.SecondarySoft,
                style = EllenType.Kicker,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 12.dp)
            )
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
        OutfitPills(outfit = outfit, onOutfitSelected = onOutfitSelected)
        if (outfit.isCustom) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Taruh PNG/WebP di folder assistant_2d (lihat docs/assistant-2d.md).",
                color = AmberUi.TextFaint,
                style = EllenType.Caption
            )
        }
    }
}

private val PANEL_HEIGHT = 188.dp

/** Deretan pil seragam: bisa digeser mendatar, warna titik mengikuti aksen seragam. */
@Composable
private fun OutfitPills(outfit: EllenOutfit, onOutfitSelected: (EllenOutfit) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EllenOutfit.entries.forEach { option ->
            val selected = option == outfit
            val accent = Color(option.accentArgb)
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .background(
                        color = if (selected) accent.copy(alpha = 0.20f) else AmberUi.SurfaceHigh,
                        shape = CircleShape
                    )
                    .border(
                        width = 1.dp,
                        color = if (selected) accent.copy(alpha = 0.75f) else AmberUi.Outline,
                        shape = CircleShape
                    )
                    .clickable { onOutfitSelected(option) }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(accent, CircleShape)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = option.label,
                    color = if (selected) AmberUi.Text else AmberUi.TextDim,
                    style = EllenType.Caption,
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
