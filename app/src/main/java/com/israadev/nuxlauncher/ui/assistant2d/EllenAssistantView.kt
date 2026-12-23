package com.israadev.nuxlauncher.ui.assistant2d

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.core.assistant2d.AssistantAssetRegistry
import com.israadev.nuxlauncher.core.assistant2d.AssistantEmotion
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleMood
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenGlassRole
import com.israadev.nuxlauncher.ui.theme.EllenType
import com.israadev.nuxlauncher.ui.theme.ellenGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Ellen 2D di dalam bingkai kaca.
 *
 * Semua gerak dibangun dari animasi Compose biasa (bukan mesin 3D):
 * - [Crossfade] saat emosi/seragam berganti, dengan skala pegas 0,96 → 1,0 (~320 ms).
 * - Garis pindai (shimmer) tipis sekali tiap pergantian.
 * - Napas halus (scaleY 1,00 ↔ 1,015) hanya saat SPEAKING.
 * - Gelembung bicara [AnimatedContent] (pudar + geser 4 dp) dengan efek mesin tik;
 *   ketuk untuk menampilkan seluruh teks.
 * - Ketukan: riak lingkaran + reaksi "headpat" 1,5 detik.
 * - Seret: paralaks maksimal ±6 dp, kembali dengan pegas saat dilepas.
 *
 * [active] = false (aplikasi dijeda / Tentang ditutup) menghentikan semua loop animasi.
 */
@Composable
fun EllenAssistantView(
    state: AssistantState,
    outfit: EllenOutfit,
    mood: AssistantIdleMood?,
    speech: String?,
    active: Boolean,
    voiceEnabled: Boolean,
    onInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emotion = AssistantEmotion.of(state, mood)
    val accent = remember(outfit) { Color(outfit.accentArgb) }
    val density = LocalDensity.current
    val maxParallax = with(density) { 6.dp.toPx() }

    // --- Skala pegas 0,96 → 1,0 tiap emosi berganti -------------------------------------------
    val scale = remember { Animatable(1f) }
    LaunchedEffect(emotion, active) {
        if (!active) {
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        scale.snapTo(0.96f)
        scale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 620f))
    }

    // --- Napas: hanya saat berbicara ----------------------------------------------------------
    val breath = remember { Animatable(1f) }
    LaunchedEffect(state, active) {
        if (state == AssistantState.SPEAKING && active) {
            while (true) {
                breath.animateTo(1.015f, tween(900))
                breath.animateTo(1f, tween(900))
            }
        } else {
            breath.animateTo(1f, tween(180))
        }
    }

    // --- Reaksi ketukan (riak + headpat 1,5 detik) -------------------------------------------
    var tapPoint by remember { mutableStateOf<Offset?>(null) }
    val ripple = remember { Animatable(0f) }
    var rippleToken by remember { mutableIntStateOf(0) }
    LaunchedEffect(rippleToken) {
        if (rippleToken > 0) {
            ripple.snapTo(0f)
            ripple.animateTo(1f, tween(480, easing = LinearEasing))
        }
    }

    var headpatToken by remember { mutableIntStateOf(0) }
    var headpatting by remember { mutableStateOf(false) }
    val squash = remember { Animatable(1f) }
    val hearts = remember { Animatable(0f) }
    LaunchedEffect(headpatToken) {
        if (headpatToken == 0) return@LaunchedEffect
        headpatting = true
        launch {
            squash.animateTo(0.94f, tween(110))
            squash.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 520f))
        }
        launch {
            hearts.snapTo(0f)
            hearts.animateTo(1f, tween(1500))
        }
        delay(1500)
        headpatting = false
    }

    // --- Mesin tik gelembung ----------------------------------------------------------------
    val fullText = speech.orEmpty()
    var revealed by remember(fullText) { mutableIntStateOf(0) }
    LaunchedEffect(fullText, state, active) {
        if (fullText.isEmpty()) {
            revealed = 0
            return@LaunchedEffect
        }
        if (state != AssistantState.SPEAKING || !active) {
            revealed = fullText.length
            return@LaunchedEffect
        }
        revealed = 0
        while (revealed < fullText.length) {
            delay(TYPEWRITER_MS)
            revealed++
        }
    }
    val visibleText = if (revealed >= fullText.length) fullText else fullText.take(revealed)
    val stillTyping = visibleText.length < fullText.length

    // --- Paralaks seret ±6 dp ----------------------------------------------------------------
    var dragging by remember { mutableStateOf(false) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    val parallax by animateOffsetAsState(
        targetValue = if (dragging) drag else Offset.Zero,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 900f),
        label = "ellen-parallax"
    )

    Box(modifier = modifier.clipToBounds()) {
        val tap: (Offset) -> Unit = { point ->
            tapPoint = point
            rippleToken++
            onInteract()
            if (stillTyping) {
                revealed = fullText.length
            } else {
                headpatToken++
            }
        }
        val currentTap by rememberUpdatedState(tap)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { currentTap(it) }) }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            drag = Offset.Zero
                        },
                        onDragCancel = {
                            dragging = false
                            drag = Offset.Zero
                        },
                        onDrag = { change, delta ->
                            change.consume()
                            drag = Offset(
                                (drag.x + delta.x).coerceIn(-maxParallax, maxParallax),
                                (drag.y + delta.y).coerceIn(-maxParallax, maxParallax)
                            )
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = parallax.x
                        translationY = parallax.y
                        scaleX = scale.value
                        scaleY = scale.value * breath.value * squash.value
                    },
                contentAlignment = Alignment.Center
            ) {
                Crossfade(
                    targetState = outfit to emotion,
                    animationSpec = tween(260),
                    label = "ellen-emotion"
                ) { (targetOutfit, targetEmotion) ->
                    EllenSprite(
                        outfit = targetOutfit,
                        emotion = targetEmotion,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(SPRITE_ASPECT)
                    )
                }
            }

            // Garis pindai shimmer: satu kali sapuan tiap emosi berganti.
            val shimmer = remember { Animatable(1f) }
            LaunchedEffect(emotion, active) {
                if (!active) return@LaunchedEffect
                shimmer.snapTo(0f)
                shimmer.animateTo(1f, tween(2200, easing = LinearEasing))
            }
            if (active) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (shimmer.value >= 1f) return@Canvas
                    val band = size.height * 0.30f
                    val y = -band + (size.height + band * 2f) * shimmer.value
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Transparent,
                                0.5f to accent.copy(alpha = 0.09f),
                                1f to Color.Transparent
                            ),
                            startY = y - band,
                            endY = y + band
                        )
                    )
                }
            }

            // Riak ketukan.
            tapPoint?.let { point ->
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = ripple.value
                    if (p <= 0f || p >= 1f) return@Canvas
                    drawCircle(
                        color = accent.copy(alpha = (1f - p) * 0.35f),
                        radius = 10.dp.toPx() + 34.dp.toPx() * p,
                        center = point
                    )
                }
            }

            // Kilau kecil saat headpat (1,5 detik).
            if (headpatting) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val p = hearts.value
                    val alpha = (1f - p).coerceIn(0f, 1f)
                    val baseY = size.height * 0.30f
                    repeat(3) { i ->
                        val spread = (i - 1) * size.width * 0.12f
                        val center = Offset(
                            x = size.width * 0.5f + spread + (i - 1) * 4f,
                            y = baseY - p * size.height * 0.18f - i * 6f
                        )
                        drawSparkle(center, 0.9f - i * 0.15f, alpha * 0.55f, accent, AmberUi.SecondarySoft)
                    }
                }
            }
        }

        // Titik "..." saat berpikir.
        if (state == AssistantState.THINKING && active) {
            ThinkingDots(
                color = accent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 12.dp)
            )
        }

        // Gelombang audio 3-5 bar: hanya bila suara diaktifkan.
        if (voiceEnabled && state == AssistantState.SPEAKING && active) {
            AudioWave(
                color = accent,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 12.dp)
            )
        }

        // Gelembung kaca dengan efek mesin tik.
        AnimatedContent(
            targetState = fullText.ifEmpty { null },
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 10 })
                    .togetherWith(fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 12 })
            },
            label = "ellen-bubble",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) { text ->
            if (text != null) {
                val bubbleShape = remember { RoundedCornerShape(14.dp) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ellenGlass(
                            shape = bubbleShape,
                            role = EllenGlassRole.FloatingCard,
                            edge = accent.copy(alpha = 0.55f)
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = visibleText,
                        color = AmberUi.Text,
                        style = EllenType.Caption,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private const val TYPEWRITER_MS = 26L
private const val SPRITE_ASPECT = 120f / 140f

// -------------------------------------------------------------------------------------------
// Sprite
// -------------------------------------------------------------------------------------------

@Composable
private fun EllenSprite(outfit: EllenOutfit, emotion: AssistantEmotion, modifier: Modifier) {
    val context = LocalContext.current
    val resolved = remember(outfit, emotion, context) { resolveSprite(context, outfit, emotion) }
    when (resolved) {
        is ResolvedSprite.DrawableRes -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(id = resolved.id),
                contentDescription = "Ellen ${emotion.id}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            if (resolved.placeholder) {
                EllenFace(emotion = emotion, accent = Color(outfit.accentArgb), modifier = Modifier.fillMaxSize())
            }
        }
        is ResolvedSprite.FileAsset -> {
            val bitmap = rememberFileBitmap(resolved.file)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "Ellen ${emotion.id}",
                    contentScale = ContentScale.Fit,
                    modifier = modifier
                )
            } else {
                // Berkas tidak bisa dibaca: tampil placeholder.
                PlaceholderSprite(emotion, outfit, modifier)
            }
        }
        ResolvedSprite.Missing -> PlaceholderSprite(emotion, outfit, modifier)
    }
}

@Composable
private fun PlaceholderSprite(emotion: AssistantEmotion, outfit: EllenOutfit, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(id = R.drawable.ellen_assistant_base),
            contentDescription = "Ellen ${emotion.id}",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        EllenFace(emotion = emotion, accent = Color(outfit.accentArgb), modifier = Modifier.fillMaxSize())
    }
}

private sealed interface ResolvedSprite {
    data class DrawableRes(val id: Int, val placeholder: Boolean) : ResolvedSprite
    data class FileAsset(val file: java.io.File) : ResolvedSprite
    data object Missing : ResolvedSprite
}

/**
 * Urutan: berkas pengguna → drawable spesifik → `<seragam>_idle` → `maid_default_<emosi>` → placeholder.
 * `getIdentifier` dipakai dengan sengaja supaya PNG/WebP bisa ditambahkan tanpa perubahan Kotlin.
 */
@Suppress("DiscouragedApi")
private fun resolveSprite(context: Context, outfit: EllenOutfit, emotion: AssistantEmotion): ResolvedSprite {
    val root = AssistantAssetRegistry.customRoot(context.filesDir)
    AssistantAssetRegistry.resolveLocal(root, outfit, emotion)?.let {
        return ResolvedSprite.FileAsset(it.file)
    }
    val resources = context.resources
    val chain = AssistantAssetRegistry.fallbackChain(outfit, emotion)
    chain.forEachIndexed { index, name ->
        val id = resources.getIdentifier(name, "drawable", context.packageName)
        if (id != 0) {
            return ResolvedSprite.DrawableRes(id, placeholder = index == chain.lastIndex)
        }
    }
    return ResolvedSprite.Missing
}

/** Membaca PNG/WebP pengguna di thread latar, diperkecil maksimal 512 px sisi terpanjang. */
@Composable
private fun rememberFileBitmap(file: java.io.File): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sample = 1
                var longest = max(bounds.outWidth, bounds.outHeight)
                while (longest / sample > 512) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
            } catch (_: Throwable) {
                null
            }
        }
    }
    return bitmap
}

// -------------------------------------------------------------------------------------------
// Wajah placeholder (hanya di atas placeholder vektor, bukan di atas gambar pengguna)
// -------------------------------------------------------------------------------------------

@Composable
private fun EllenFace(emotion: AssistantEmotion, accent: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val eyeY = size.height * 0.345f
        val eyeGap = size.width * 0.095f
        val eyeRadius = size.width * 0.022f
        val ink = Color(0xFF3B0A14)

        // Pipi merona tipis.
        drawCircle(accent.copy(alpha = 0.20f), size.width * 0.045f, Offset(cx - eyeGap * 1.9f, eyeY + size.height * 0.045f))
        drawCircle(accent.copy(alpha = 0.20f), size.width * 0.045f, Offset(cx + eyeGap * 1.9f, eyeY + size.height * 0.045f))

        when (emotion) {
            AssistantEmotion.SLEEPY -> {
                drawArc(ink, 200f, 140f, false, Offset(cx - eyeGap - eyeRadius, eyeY), Size(eyeRadius * 2, eyeRadius * 2))
                drawArc(ink, 200f, 140f, false, Offset(cx + eyeGap - eyeRadius, eyeY), Size(eyeRadius * 2, eyeRadius * 2))
            }
            AssistantEmotion.BORED -> {
                drawLine(ink, Offset(cx - eyeGap - eyeRadius, eyeY), Offset(cx - eyeGap + eyeRadius, eyeY), 1.6.dp.toPx())
                drawLine(ink, Offset(cx + eyeGap - eyeRadius, eyeY), Offset(cx + eyeGap + eyeRadius, eyeY), 1.6.dp.toPx())
            }
            AssistantEmotion.THINKING -> {
                drawCircle(ink, eyeRadius * 0.8f, Offset(cx - eyeGap, eyeY - eyeRadius))
                drawCircle(ink, eyeRadius * 0.8f, Offset(cx + eyeGap, eyeY))
            }
            AssistantEmotion.ALERT -> {
                drawCircle(ink, eyeRadius * 1.25f, Offset(cx - eyeGap, eyeY))
                drawCircle(ink, eyeRadius * 1.25f, Offset(cx + eyeGap, eyeY))
                drawCircle(Color.White, eyeRadius * 0.45f, Offset(cx - eyeGap + eyeRadius * 0.4f, eyeY - eyeRadius * 0.4f))
                drawCircle(Color.White, eyeRadius * 0.45f, Offset(cx + eyeGap + eyeRadius * 0.4f, eyeY - eyeRadius * 0.4f))
            }
            AssistantEmotion.SIPPING_DRINK -> {
                drawArc(ink, 200f, 140f, false, Offset(cx - eyeGap - eyeRadius, eyeY), Size(eyeRadius * 2, eyeRadius * 2))
                drawArc(ink, 200f, 140f, false, Offset(cx + eyeGap - eyeRadius, eyeY), Size(eyeRadius * 2, eyeRadius * 2))
                // Cangkir kecil di bawah dagu.
                drawRoundRect(
                    color = accent.copy(alpha = 0.85f),
                    topLeft = Offset(cx - size.width * 0.03f, eyeY + size.height * 0.075f),
                    size = Size(size.width * 0.06f, size.height * 0.045f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                )
            }
            AssistantEmotion.PLAYING_TAIL -> {
                drawArc(ink, 200f, 140f, false, Offset(cx - eyeGap - eyeRadius, eyeY), Size(eyeRadius * 2, eyeRadius * 2))
                drawArc(ink, 200f, 140f, false, Offset(cx + eyeGap - eyeRadius, eyeY), Size(eyeRadius * 2, eyeRadius * 2))
            }
            AssistantEmotion.SPEAKING, AssistantEmotion.READY, AssistantEmotion.IDLE -> {
                drawCircle(ink, eyeRadius, Offset(cx - eyeGap, eyeY))
                drawCircle(ink, eyeRadius, Offset(cx + eyeGap, eyeY))
                drawCircle(Color.White, eyeRadius * 0.35f, Offset(cx - eyeGap + eyeRadius * 0.3f, eyeY - eyeRadius * 0.3f))
                drawCircle(Color.White, eyeRadius * 0.35f, Offset(cx + eyeGap + eyeRadius * 0.3f, eyeY - eyeRadius * 0.3f))
            }
        }

        // Mulut kecil.
        val mouthY = eyeY + size.height * 0.075f
        when (emotion) {
            AssistantEmotion.SPEAKING -> drawOval(
                color = ink,
                topLeft = Offset(cx - eyeRadius, mouthY),
                size = Size(eyeRadius * 2, eyeRadius * 1.4f)
            )
            AssistantEmotion.ALERT -> drawCircle(ink, eyeRadius * 0.6f, Offset(cx, mouthY))
            else -> drawArc(
                color = ink,
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - eyeRadius, mouthY - eyeRadius * 0.6f),
                size = Size(eyeRadius * 2, eyeRadius * 1.4f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
            )
        }

        // Penanda sub-emosi di atas kepala.
        val markX = cx + eyeGap * 2.6f
        val markY = eyeY - size.height * 0.10f
        when (emotion) {
            AssistantEmotion.SLEEPY -> {
                drawLine(accent, Offset(markX, markY), Offset(markX + 7.dp.toPx(), markY), 2.dp.toPx())
                drawLine(accent, Offset(markX + 7.dp.toPx(), markY), Offset(markX, markY + 7.dp.toPx()), 2.dp.toPx())
                drawLine(accent, Offset(markX, markY + 7.dp.toPx()), Offset(markX + 7.dp.toPx(), markY + 7.dp.toPx()), 2.dp.toPx())
            }
            AssistantEmotion.BORED -> repeat(3) { i ->
                drawCircle(accent, 1.2.dp.toPx(), Offset(markX + i * 4.dp.toPx(), markY))
            }
            AssistantEmotion.PLAYING_TAIL -> {
                drawArc(
                    color = accent.copy(alpha = 0.8f),
                    startAngle = 0f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(markX - 3.dp.toPx(), markY - 3.dp.toPx()),
                    size = Size(10.dp.toPx(), 10.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                )
            }
            else -> Unit
        }
    }
}

// -------------------------------------------------------------------------------------------
// Efek kecil
// -------------------------------------------------------------------------------------------

@Composable
private fun ThinkingDots(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "thinking-dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "thinking-phase"
    )
    Canvas(modifier = modifier.size(width = 26.dp, height = 14.dp)) {
        repeat(3) { i ->
            val active = (phase.toInt() % 3) == i
            drawCircle(
                color = color.copy(alpha = if (active) 0.9f else 0.35f),
                radius = (if (active) 2.6f else 2f) * density,
                center = Offset(i * 8.dp.toPx() + 3.dp.toPx(), size.height / 2f)
            )
        }
    }
}

@Composable
private fun AudioWave(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "audio-wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "audio-phase"
    )
    Canvas(modifier = modifier.size(width = 26.dp, height = 18.dp)) {
        val bars = 4
        val gap = 3.dp.toPx()
        val barWidth = 2.dp.toPx()
        repeat(bars) { i ->
            val h = (4.dp.toPx() + 10.dp.toPx() * (0.5f + 0.5f * kotlin.math.sin(phase + i * 1.3f)))
            drawRoundRect(
                color = color.copy(alpha = 0.8f),
                topLeft = Offset(i * (barWidth + gap), size.height / 2f - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
            )
        }
    }
}

private fun DrawScope.drawSparkle(center: Offset, sizeFactor: Float, alpha: Float, primary: Color, secondary: Color) {
    val arm = (2f + sizeFactor * 4f) * density
    drawLine(secondary.copy(alpha = alpha), center - Offset(arm, 0f), center + Offset(arm, 0f), 1.dp.toPx())
    drawLine(primary.copy(alpha = alpha), center - Offset(0f, arm), center + Offset(0f, arm), 1.dp.toPx())
    drawCircle(secondary.copy(alpha = alpha * 0.7f), arm * 0.22f, center)
}
