package com.russoviller.cryogenic.ui.screens.splash

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.safeRadialGradient
import com.russoviller.cryogenic.ui.screens.game.BootText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

internal val DoneGreen = Color(0xFF4ADE80)
internal val UpdateAmber = Color(0xFFFBBF24)
internal const val RAD = PI.toFloat() / 180f
internal fun polar(c: Offset, r: Float, deg: Float) = Offset(c.x + cos(deg * RAD) * r, c.y + sin(deg * RAD) * r)

@Stable
internal class EntranceState {
    var time by mutableFloatStateOf(0f)
    var travel by mutableFloatStateOf(0f)
    var speed by mutableFloatStateOf(0.05f)
    var light by mutableFloatStateOf(1f)
    var flash by mutableFloatStateOf(9f)
    var cruise = 0.05f
    var brightness = 1f
    var focus by mutableStateOf(Offset.Zero)
    var aim = Offset.Zero
    private var boost = 0f

    fun rush(power: Float = 0.8f) { boost = maxOf(boost, power) }
    fun freeze() { boost = 0f; flash = 0f }
    fun burst() { flash = 0f }

    fun step(dt: Float) {
        time += dt
        flash += dt
        boost *= exp(-dt * 2.4f)
        speed += (maxOf(cruise, boost) - speed) * (1f - exp(-dt * 6f))
        travel += speed * dt
        light += (brightness - light) * (1f - exp(-dt * 3.5f))
        val d = aim - focus
        if (d.getDistanceSquared() > 1e-8f) focus += d * (1f - exp(-dt * 3.8f))
    }
}

internal val LocalEntrance = staticCompositionLocalOf { EntranceState() }

@Composable
internal fun rememberEntrance(): EntranceState {
    val s = remember { EntranceState() }
    LaunchedEffect(s) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                last = now
                s.step(dt)
            }
        }
    }
    return s
}

@Composable
internal fun EntranceFrame(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val base = LocalDensity.current
        val k = min(maxHeight / 404.dp, maxWidth / 820.dp).coerceIn(0.62f, 1.55f)
        CompositionLocalProvider(LocalDensity provides Density(base.density * k, min(base.fontScale, 1.05f))) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}

/**
 * Original Ellen Joe Obsidian-Violet Liquid Glass backdrop.
 * Soft drifting amethyst aurora glow + subtle velvet grid shimmer (zero Cryogenic tunnel/rings!).
 */
@Composable
internal fun EntranceStage(state: EntranceState, modifier: Modifier = Modifier) {
    val ice = CryoGlassColors.Ice
    val soft = CryoGlassColors.IceSoft
    val aurora = CryoGlassColors.Aurora
    val deep = CryoGlassColors.Deep
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF07050E), deep, Color(0xFF0D081B))))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val t = state.time
            val b = state.light.coerceIn(0.2f, 1f)

            // Three calm drifting aurora orbs in violet / indigo / lavender
            val c1 = Offset(w * (0.18f + 0.06f * sin(t * 0.25f)), h * (0.28f + 0.08f * cos(t * 0.21f)))
            drawCircle(
                safeRadialGradient(
                    0f to soft.copy(alpha = 0.28f * b),
                    0.55f to soft.copy(alpha = 0.09f * b),
                    1f to Color.Transparent,
                    center = c1,
                    radius = h * 0.92f
                ),
                radius = h * 0.92f,
                center = c1
            )
            val c2 = Offset(w * (0.82f + 0.05f * cos(t * 0.22f)), h * (0.72f + 0.06f * sin(t * 0.19f)))
            drawCircle(
                safeRadialGradient(
                    0f to ice.copy(alpha = 0.24f * b),
                    0.5f to aurora.copy(alpha = 0.08f * b),
                    1f to Color.Transparent,
                    center = c2,
                    radius = h * 0.85f
                ),
                radius = h * 0.85f,
                center = c2
            )
            val c3 = Offset(w * 0.50f, h * (0.50f + 0.08f * sin(t * 0.16f)))
            drawCircle(
                safeRadialGradient(
                    0f to Color(0xFF4C1D95).copy(alpha = 0.20f * b),
                    1f to Color.Transparent,
                    center = c3,
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = c3
            )

            // Subtle fine diagonal liquid-glass sheen ribbon
            val sheenX = ((t * 0.04f) % 1.6f - 0.3f) * w
            drawLine(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, aurora.copy(alpha = 0.08f * b), Color.Transparent),
                    start = Offset(sheenX - h * 0.4f, 0f),
                    end = Offset(sheenX + h * 0.4f, h)
                ),
                start = Offset(sheenX - h * 0.4f, 0f),
                end = Offset(sheenX + h * 0.4f, h),
                strokeWidth = w * 0.18f
            )

            // Delicate floating sparkle motes (sparse & lightweight)
            for (i in 0 until 20) {
                val px = ((i * 0.3719f + t * 0.008f * (if (i % 2 == 0) 1f else -1f)) % 1f + 1f) % 1f * w
                val py = ((i * 0.6180f - t * (0.012f + 0.005f * (i % 3))) % 1f + 1f) % 1f * h
                val twinkle = 0.25f + 0.75f * (0.5f + 0.5f * sin(t * (1.2f + i * 0.17f) + i))
                drawCircle(
                    color = (if (i % 3 == 0) aurora else Color.White).copy(alpha = 0.26f * twinkle * b),
                    radius = (1.1f + (i % 3) * 0.55f).dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }
    }
}

/**
 * Clean Ellen Joe Liquid Glass avatar badge (replaces Cryogenic's spinning claw/tick logo).
 */
@Composable
internal fun LogoCore(
    state: EntranceState,
    modifier: Modifier = Modifier,
    open: () -> Float = { 1f },
    charge: () -> Float = { 1f },
    tint: () -> Float = { 0f }
) {
    val ice = CryoGlassColors.Ice
    val soft = CryoGlassColors.IceSoft
    val aurora = CryoGlassColors.Aurora
    Box(
        modifier = modifier.graphicsLayer {
            val k = (0.78f + 0.22f * open().coerceIn(0f, 1.05f))
            scaleX = k
            scaleY = k
            alpha = (open() * 1.4f).coerceIn(0f, 1f)
        },
        contentAlignment = Alignment.Center
    ) {
        // Soft ambient violet aura
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val pulse = 0.85f + 0.15f * sin(state.time * 2.1f)
                    val col = if (tint() > 0.5f) DoneGreen else ice
                    drawCircle(
                        brush = safeRadialGradient(
                            0f to col.copy(alpha = 0.42f * pulse),
                            0.55f to soft.copy(alpha = 0.14f * pulse),
                            1f to Color.Transparent,
                            center = center,
                            radius = size.minDimension * 0.65f
                        ),
                        radius = size.minDimension * 0.65f
                    )
                }
        )
        // Slim outer glass progress ring
        Canvas(Modifier.fillMaxSize(0.92f)) {
            val sw = 2.6.dp.toPx()
            val inset = sw / 2f
            val arcSize = Size(size.width - sw, size.height - sw)
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(sw)
            )
            val sweep = (charge().coerceIn(0f, 1f) * 360f)
            if (sweep > 1f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(soft, ice, aurora, soft)),
                    startAngle = -90f + state.time * 24f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(sw)
                )
            }
        }
        // Ellen Joe crisp circular avatar glass medallion
        Box(
            modifier = Modifier
                .fillMaxSize(0.76f)
                .clip(CircleShape)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), aurora, ice)),
                    shape = CircleShape
                )
        ) {
            Image(
                painter = painterResource(R.drawable.img_cryo_brand),
                contentDescription = "Ellen Joe",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun EntranceButton(
    state: EntranceState,
    text: String,
    icon: Int?,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconFirst: Boolean = false
) {
    val ice = CryoGlassColors.Ice
    val soft = CryoGlassColors.IceSoft
    val aurora = CryoGlassColors.Aurora
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.95f else 1f, spring(0.6f, 600f), label = "press")
    val onAlpha by animateFloatAsState(if (enabled) 1f else 0.45f, label = "on")
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = press
                scaleY = press
                alpha = onAlpha
            }
            .clip(CircleShape)
            .drawBehind {
                val cr = CornerRadius(size.height / 2f)
                val sw = 1.2.dp.toPx()
                if (primary) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(soft, ice, Color(0xFFC084FC))),
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)),
                        size = Size(size.width, size.height * 0.52f),
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.65f),
                        topLeft = Offset(sw / 2f, sw / 2f),
                        size = Size(size.width - sw, size.height - sw),
                        cornerRadius = cr,
                        style = Stroke(sw)
                    )
                } else {
                    drawRoundRect(color = Color.White.copy(alpha = 0.08f), cornerRadius = cr)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(aurora.copy(alpha = 0.45f), ice.copy(alpha = 0.30f))),
                        topLeft = Offset(sw / 2f, sw / 2f),
                        size = Size(size.width - sw, size.height - sw),
                        cornerRadius = cr,
                        style = Stroke(sw)
                    )
                }
            }
            .clickable(touch, null, enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val ink = Color.White
            val pic: @Composable () -> Unit = {
                icon?.let {
                    Icon(
                        painter = painterResource(it),
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                        tint = ink
                    )
                }
            }
            if (iconFirst) pic()
            BootText(text, 14.sp, ink, spacing = 0.4.sp, fit = 10.sp, modifier = Modifier.weight(1f, fill = false))
            if (!iconFirst) pic()
        }
    }
}

/** Kept as no-op stub for API compatibility; Cryogenic ice crystal burst removed. */
@Composable
internal fun IceBloom(modifier: Modifier, u: () -> Float, fade: () -> Float) = Unit
