package com.israadev.nuxlauncher.ui.assistant2d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.AssistantVfxPolicy
import com.israadev.nuxlauncher.core.assistant2d.AssistantVfxStyle
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import com.israadev.nuxlauncher.core.assistant2d.OutfitVfxConfig
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lapisan partikel 2D di belakang Ellen: kelopak/serbuk/gelembung/kilau sesuai seragam.
 *
 * Ringan dan hemat:
 * - Satu loop bingkai dengan [withFrameNanos], dibatasi ~30 fps (bukan 60).
 * - Jumlah partikel kecil (9-14) dan berkurang saat Hemat Baterai.
 * - Loop berhenti sendiri saat [enabled] mati, panel tidak terlihat, atau aplikasi dijeda
 *   (komposisi dilepas / LaunchedEffect dibatalkan). Tidak ada timer yang hidup di latar.
 */
@Composable
fun AssistantVfxLayer(
    outfit: EllenOutfit,
    state: AssistantState,
    enabled: Boolean,
    densityScale: Float,
    modifier: Modifier = Modifier,
    replySignal: Int = 0
) {
    val config = remember(outfit) { OutfitVfxConfig.of(outfit) }
    val count = remember(config, densityScale) {
        AssistantVfxPolicy.particleCount(config.particleCount, densityScale)
    }
    val particles = remember(outfit, count) {
        buildParticles(count, Random(outfit.id.hashCode()))
    }
    var timeSeconds by remember(outfit) { mutableFloatStateOf(0f) }

    LaunchedEffect(enabled, outfit) {
        if (!enabled) return@LaunchedEffect
        var lastUpdate = 0L
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                if (now - lastUpdate >= FRAME_INTERVAL_NS) {
                    lastUpdate = now
                    timeSeconds = (now - start) / 1_000_000_000f
                }
            }
        }
    }

    val ripple = remember { Animatable(1f) }
    LaunchedEffect(replySignal) {
        if (replySignal > 0 && enabled) {
            ripple.snapTo(0f)
            ripple.animateTo(1f, tween(durationMillis = 650, easing = LinearEasing))
        }
    }

    val primary = remember(config) { Color(config.primaryArgb) }
    val secondary = remember(config) { Color(config.secondaryArgb) }
    val dimFactor = if (config.dimmed) 0.62f else 1f
    val stateBoost = when (state) {
        AssistantState.SPEAKING, AssistantState.ALERT -> 1.35f
        AssistantState.THINKING -> 1.2f
        else -> 1f
    }

    Canvas(modifier = modifier) {
        if (!enabled) return@Canvas
        val t = timeSeconds
        drawGlow(primary, config.glowAlpha * dimFactor * stateBoost)
        particles.forEach { p ->
            val wrappedY = ((p.y - t * config.speed * p.speed * 0.18f) % 1f + 1f) % 1f
            val x = (p.x + sin(t * 0.45f + p.phase) * 0.025f).coerceIn(0f, 1f)
            val center = Offset(x * size.width, wrappedY * size.height)
            val baseAlpha = p.alpha * dimFactor
            when (config.style) {
                AssistantVfxStyle.PETALS -> drawPetal(center, p, baseAlpha, t, primary, secondary)
                AssistantVfxStyle.BOKEH_POLLEN -> drawBokehPollen(center, p, baseAlpha, t, primary, secondary)
                AssistantVfxStyle.BUBBLES_SPARKLE -> drawBubbleSparkle(center, p, baseAlpha, t, primary, secondary)
                AssistantVfxStyle.CUSTOM_SPARKLE -> drawSparkle(center, p.size * 0.6f, baseAlpha, primary, secondary)
            }
        }
        drawReplyRipple(ripple.value, primary)
    }
}

private const val FRAME_INTERVAL_NS = 33_000_000L // ~30 fps

private data class VfxParticle(
    val x: Float,
    val y: Float,
    val speed: Float,
    val phase: Float,
    val size: Float,
    val alpha: Float,
    val spin: Float
)

private fun buildParticles(count: Int, random: Random): List<VfxParticle> = List(count) {
    VfxParticle(
        x = random.nextFloat(),
        y = random.nextFloat(),
        speed = 0.55f + random.nextFloat() * 0.9f,
        phase = random.nextFloat() * 2f * PI.toFloat(),
        size = 0.5f + random.nextFloat(),
        alpha = 0.12f + random.nextFloat() * 0.22f,
        spin = random.nextFloat()
    )
}

private fun DrawScope.drawGlow(color: Color, alpha: Float) {
    if (alpha <= 0.01f) return
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
            center = Offset(size.width * 0.5f, size.height * 0.92f),
            radius = size.maxDimension * 0.62f
        )
    )
}

private fun DrawScope.drawPetal(
    center: Offset,
    p: VfxParticle,
    alpha: Float,
    t: Float,
    primary: Color,
    secondary: Color
) {
    val color = if (p.spin > 0.65f) secondary else primary
    rotate(degrees = p.spin * 360f + t * 22f, pivot = center) {
        drawOval(
            color = color.copy(alpha = alpha),
            topLeft = Offset(center.x - p.size * 2f, center.y - p.size * 5f),
            size = Size(p.size * 4f, p.size * 10f)
        )
    }
    // Butiran tipis di antara kelopak: menjaga latar tetap terasa seperti kaca berdebu.
    drawCircle(color = secondary.copy(alpha = alpha * 0.5f), radius = p.size * 0.7f, center = center)
}

private fun DrawScope.drawBokehPollen(
    center: Offset,
    p: VfxParticle,
    alpha: Float,
    t: Float,
    primary: Color,
    secondary: Color
) {
    val radius = (6f + p.size * 12f) * (0.8f + 0.2f * sin(t * 0.6f + p.phase))
    drawCircle(color = primary.copy(alpha = alpha * 0.55f), radius = radius, center = center)
    drawCircle(color = primary.copy(alpha = alpha * 0.18f), radius = radius * 1.5f, center = center)
    val dir = Offset(1f, 0.38f)
    drawLine(
        color = secondary.copy(alpha = alpha * 0.8f),
        start = center,
        end = center + dir * (8f + p.size * 10f),
        strokeWidth = 1.dp.toPx()
    )
}

private fun DrawScope.drawBubbleSparkle(
    center: Offset,
    p: VfxParticle,
    alpha: Float,
    t: Float,
    primary: Color,
    secondary: Color
) {
    val radius = 3f + p.size * 7f
    drawCircle(
        color = primary.copy(alpha = alpha * 0.5f),
        radius = radius,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
    drawCircle(color = secondary.copy(alpha = alpha * 0.10f), radius = radius * 0.55f, center = center)
    if (p.spin > 0.55f) {
        drawSparkle(center, p.size * 0.45f, alpha * (0.6f + 0.4f * sin(t + p.phase)), primary, secondary)
    }
}

private fun DrawScope.drawSparkle(
    center: Offset,
    sizeFactor: Float,
    alpha: Float,
    primary: Color,
    secondary: Color
) {
    val arm = (2f + sizeFactor * 4f) * density
    drawLine(
        color = secondary.copy(alpha = alpha),
        start = center - Offset(arm, 0f),
        end = center + Offset(arm, 0f),
        strokeWidth = 1.dp.toPx()
    )
    drawLine(
        color = primary.copy(alpha = alpha),
        start = center - Offset(0f, arm),
        end = center + Offset(0f, arm),
        strokeWidth = 1.dp.toPx()
    )
    drawCircle(color = secondary.copy(alpha = alpha * 0.8f), radius = arm * 0.25f, center = center)
}

private fun DrawScope.drawReplyRipple(progress: Float, color: Color) {
    if (progress <= 0f || progress >= 1f) return
    val radius = size.minDimension * (0.12f + 0.34f * progress)
    drawCircle(
        color = color.copy(alpha = (1f - progress) * 0.45f),
        radius = radius,
        center = Offset(size.width * 0.5f, size.height * 0.82f),
        style = Stroke(width = 1.5.dp.toPx())
    )
}
