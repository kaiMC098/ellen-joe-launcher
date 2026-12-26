package com.russoviller.cryogenic.ui.components

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.russoviller.cryogenic.R
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.russoviller.cryogenic.setting.enums.isLauncherInDarkTheme
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private class Flake(
    val x: Float,
    val y: Float,
    val size: Float,
    val alpha: Float,
    val phase: Float,
    val speed: Float
)

@Composable
fun CryoBackdrop(
    modifier: Modifier = Modifier,
    flakeCount: Int = 0,
    drawBase: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val dark = isLauncherInDarkTheme()
    val baseTop = scheme.surfaceContainerLowest
    val baseMid = scheme.surfaceContainer
    val baseBottom = scheme.surfaceContainerHigh
    val glowA = scheme.primary.copy(alpha = if (dark) 0.14f else 0.18f)
    val glowB = scheme.tertiary.copy(alpha = if (dark) 0.10f else 0.14f)
    val frostLine = scheme.primary.copy(alpha = if (dark) 0.08f else 0.12f)

    // Static obsidian-crimson ambient backdrop (snow particles & infinite loop removed for smoothness).
    Canvas(modifier = modifier) {
        if (drawBase) {
            drawRect(Brush.verticalGradient(listOf(baseTop, baseMid, baseBottom)))
        }
        drawAurora(0f, glowA, glowB)
        drawFrostFloor(frostLine)
    }
}

private fun DrawScope.drawAurora(t: Float, glowA: Color, glowB: Color) {
    val wave = sin(t * 2f * PI.toFloat() * 3f)
    val centerA = Offset(size.width * (0.20f + 0.10f * wave), size.height * 0.05f)
    val centerB = Offset(size.width * (0.85f - 0.08f * wave), size.height * 0.25f)
    val radius = size.maxDimension * 0.55f
    drawCircle(
        brush = safeRadialGradient(listOf(glowA, Color.Transparent), center = centerA, radius = radius),
        radius = radius,
        center = centerA
    )
    drawCircle(
        brush = safeRadialGradient(listOf(glowB, Color.Transparent), center = centerB, radius = radius * 0.8f),
        radius = radius * 0.8f,
        center = centerB
    )
}

private fun DrawScope.drawFrostFloor(color: Color) {
    val height = size.height * 0.28f
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, color),
            startY = size.height - height,
            endY = size.height
        ),
        topLeft = Offset(0f, size.height - height),
        size = Size(size.width, height)
    )
}

fun Modifier.cryoFrostEdge(color: Color, top: Boolean = false): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    val y = if (top) 0f else size.height - stroke
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, color, color.copy(alpha = color.alpha * 0.4f), Color.Transparent)
        ),
        topLeft = Offset(0f, y),
        size = Size(size.width, stroke)
    )
}

@Composable
fun CryoLogo(modifier: Modifier = Modifier, floating: Boolean = false) {
    Image(
        modifier = modifier.clip(CircleShape),
        painter = painterResource(R.drawable.img_cryo_brand),
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        contentDescription = null
    )
}

/**
 * High-resolution static Ellen Joe brand avatar (replaces the old 64x64 animated sprite sheet loop).
 */
@Composable
fun CryoAnimatedLogo(modifier: Modifier = Modifier) {
    CryoLogo(modifier = modifier)
}

@Composable
fun CryoAnimatedTitle(
    modifier: Modifier = Modifier,
    text: String = "ELLEN JOE",
    fontSize: Int = 17,
    letterSpacing: Float = 3.5f
) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.foundation.text.BasicText(
        modifier = modifier,
        text = text,
        maxLines = 1,
        style = TextStyle(
            brush = Brush.horizontalGradient(listOf(Color.White, scheme.primary, scheme.tertiary)),
            fontWeight = FontWeight.Black,
            fontSize = fontSize.sp,
            letterSpacing = letterSpacing.sp,
            lineHeight = fontSize.sp,
            shadow = Shadow(color = scheme.primary.copy(alpha = 0.40f), blurRadius = 8f)
        )
    )
}

@Composable
fun CryoBrandTitle(
    modifier: Modifier = Modifier,
    showIcon: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showIcon) {
            CryoLogo(modifier = Modifier.size(28.dp))
        }
        CryoAnimatedTitle()
    }
}

@Composable
fun CryoRailItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: (@Composable () -> Unit)? = null,
    alwaysShowLabel: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val accent = scheme.primary
    NavigationRailItem(
        selected = selected,
        onClick = onClick,
        icon = icon,
        modifier = modifier.then(
            if (selected) Modifier.drawBehind {
                val bar = 3.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, accent, Color.Transparent)),
                    topLeft = Offset(0f, size.height * 0.10f),
                    size = Size(bar, size.height * 0.80f)
                )
            } else Modifier
        ),
        enabled = enabled,
        label = label,
        alwaysShowLabel = alwaysShowLabel,
        colors = NavigationRailItemDefaults.colors(
            selectedIconColor = scheme.onPrimary,
            selectedTextColor = scheme.primary,
            indicatorColor = scheme.primary,
            unselectedIconColor = scheme.onSurfaceVariant,
            unselectedTextColor = scheme.onSurfaceVariant
        )
    )
}
