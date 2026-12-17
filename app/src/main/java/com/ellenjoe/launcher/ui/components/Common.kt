@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.R
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.theme.accentColors
import coil3.BitmapImage
import coil3.DrawableImage
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Buffer
import okio.Path.Companion.toOkioPath
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Avatar EJ vẽ bằng Canvas: nền tối, vây cá hồng, vết nứt neon và mắt đỏ như ảnh chủ đề. */
@Composable
fun EJLogo(size: Dp = 48.dp, accent: Color = Color(0xFFFF3B6B)) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Nền bo tròn
        drawRoundRect(
            color = Color(0xFF221118),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.22f, w * 0.22f)
        )
        drawRoundRect(
            color = accent,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.22f, w * 0.22f),
            style = Stroke(width = w * 0.045f)
        )
        // Vây
        val fin = Path().apply {
            moveTo(w * 0.70f, h * 0.16f)
            cubicTo(w * 0.84f, h * 0.28f, w * 0.94f, h * 0.38f, w * 0.96f, h * 0.52f)
            cubicTo(w * 0.84f, h * 0.52f, w * 0.74f, h * 0.46f, w * 0.68f, h * 0.38f)
            cubicTo(w * 0.66f, h * 0.29f, w * 0.67f, h * 0.21f, w * 0.70f, h * 0.16f)
            close()
        }
        drawPath(fin, color = accent)
        // Vết nứt neon
        val crack = Path().apply {
            moveTo(w * 0.18f, h * 0.22f)
            lineTo(w * 0.38f, h * 0.32f)
            lineTo(w * 0.30f, h * 0.48f)
            lineTo(w * 0.52f, h * 0.55f)
            lineTo(w * 0.42f, h * 0.73f)
        }
        drawPath(crack, color = accent.copy(alpha = 0.9f), style = Stroke(width = w * 0.05f))
        // Mắt đỏ
        drawCircle(color = Color(0xFFFF2233), radius = w * 0.075f, center = Offset(w * 0.62f, h * 0.38f))
        drawCircle(
            color = Color(0xFFFFD7E2), radius = w * 0.075f,
            center = Offset(w * 0.62f, h * 0.38f), style = Stroke(width = w * 0.02f)
        )
    }
}

private fun presetBrush(preset: String): Brush = when (preset) {
    "neon" -> Brush.linearGradient(listOf(Color(0xFF2A1030), Color(0xFF170A12), Color(0xFF3D0F22)))
    "grass" -> Brush.verticalGradient(listOf(Color(0xFF4DA534), Color(0xFF3F7D2C), Color(0xFF7A4A28), Color(0xFF5D3A1F)))
    "diamond" -> Brush.linearGradient(listOf(Color(0xFF16425A), Color(0xFF0B1E28), Color(0xFF123A4A)))
    "ender" -> Brush.linearGradient(listOf(Color(0xFF2A144D), Color(0xFF12081F), Color(0xFF1D0B36)))
    "plain" -> Brush.linearGradient(listOf(Color(0xFF161616), Color(0xFF0D0D0D)))
    else -> Brush.linearGradient(listOf(Color(0xFF2B111C), Color(0xFF171014), Color(0xFF3A1224)))
}

private fun decodeSampled(file: File, maxDim: Int = 1280): androidx.compose.ui.graphics.ImageBitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        var w = bounds.outWidth; var h = bounds.outHeight
        while (w > maxDim || h > maxDim) { sample *= 2; w /= 2; h /= 2 }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    } catch (_: Exception) { null }
}

@Composable
fun WallpaperBackground(controller: AppController) {
    val settings = controller.settings
    val customFile = remember { controller.customWallpaperFile() }
    val customBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = settings.hasCustomWallpaper,
        key2 = settings.customWallpaperStamp
    ) {
        value = if (settings.hasCustomWallpaper && customFile.exists()) {
            withContext(Dispatchers.IO) { decodeSampled(customFile) }
        } else null
    }

    val isAmber = settings.accent == "Amber Nocturne" || settings.accent == "Amber Alloy"
    val presetRes = when (settings.wallpaperPreset) {
        "amber" -> R.drawable.mc_hero_bg
        "ellen" -> if (isAmber) R.drawable.mc_hero_bg else R.drawable.art2_ellen
        "grass" -> R.drawable.art2_grass
        "diamond" -> R.drawable.art2_diamond
        "ender" -> R.drawable.art2_ender
        else -> if (isAmber) R.drawable.mc_hero_bg else null
    }
    Box(modifier = Modifier.fillMaxSize()) {
        if (settings.hasCustomWallpaper && customBitmap != null) {
            Image(
                bitmap = customBitmap!!,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (presetRes != null) {
            Image(
                painter = painterResource(presetRes),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(presetBrush(settings.wallpaperPreset)))
        }
        Box(
            modifier = Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = settings.wallpaperDim / 100f))
        )
    }
}

/**
 * Khung xem thử điều khiển cảm ứng — dùng chung cho trang Chơi và Cài đặt.
 *
 * Phase 8: cả hai màn hình đều hiện cụm theo offset đã lưu
 * (`joyOffset*`/`btnOffset*`, chuẩn hoá -1..1 theo logic thuần trong
 * [ZalithMappings]). Khi người gọi truyền callback ([onJoystickOffsetChange]
 * / [onButtonsOffsetChange], chỉ trang Cài đặt truyền), việc kéo thả trên
 * khung đổi thành kéo cả cụm và chỉ lưu khi thả tay (onDragEnd) — callback
 * nhận offset chuẩn hoá đã kẹp trong biên khung. Không truyền callback
 * (trang Chơi) thì giữ nguyên hành vi cũ: kéo núm joystick mô phỏng di
 * chuyển rồi nhả ra núm về giữa, không sửa cài đặt nào.
 */
@Composable
fun TouchPreview(
    controller: AppController,
    modifier: Modifier = Modifier,
    onJoystickOffsetChange: ((Float, Float) -> Unit)? = null,
    onButtonsOffsetChange: ((Float, Float) -> Unit)? = null
) {
    val settings = controller.settings
    val (primary) = accentColors(settings.accent)
    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    var frameWidthPx by remember { mutableIntStateOf(0) }
    var frameHeightPx by remember { mutableIntStateOf(0) }
    // Offset tạm trong lúc đang kéo cụm; thả tay mới gọi callback lưu.
    var joyTransient by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var btnTransient by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    val joyCallback by rememberUpdatedState(onJoystickOffsetChange)
    val btnCallback by rememberUpdatedState(onButtonsOffsetChange)
    val density = LocalDensity.current
    val btnAlpha = settings.ctlOpacity / 100f
    val editable = onJoystickOffsetChange != null || onButtonsOffsetChange != null

    // Hình học cụm trong khung xem thử (px), gồm cả lề neo giống hệt hệ toạ
    // độ kẹp biên: joystick 88dp + lề 18dp hai phía; cụm nút 2×2 kích thước
    // ctlSize + khoảng cách 8dp + lề 16dp hai phía.
    val joyClusterPx = with(density) { 124.dp.toPx() }
    val btnClusterPx = with(density) { (settings.ctlSize * 2 + 8 + 16 * 2).dp.toPx() }
    val joyIsRight = settings.joySide == "right"

    fun clampedDisplay(raw: Pair<Float, Float>, clusterPx: Float, rightAnchored: Boolean): Pair<Float, Float> =
        if (frameWidthPx > 0 && frameHeightPx > 0) {
            ZalithMappings.clampCtlOffset(
                raw.first, raw.second,
                frameWidthPx.toFloat(), frameHeightPx.toFloat(),
                clusterPx, clusterPx,
                if (rightAnchored) (frameWidthPx - clusterPx).coerceAtLeast(0f) else 0f,
                (frameHeightPx - clusterPx).coerceAtLeast(0f)
            )
        } else raw

    val effJoy = clampedDisplay(
        joyTransient ?: (ZalithMappings.normalizeCtlOffset(settings.joyOffsetX) to
            ZalithMappings.normalizeCtlOffset(settings.joyOffsetY)),
        joyClusterPx, joyIsRight
    )
    val (joyDxPx, joyDyPx) = ZalithMappings.ctlOffsetPx(
        effJoy.first, effJoy.second, frameWidthPx.toFloat(), frameHeightPx.toFloat()
    )
    val effBtn = clampedDisplay(
        btnTransient ?: (ZalithMappings.normalizeCtlOffset(settings.btnOffsetX) to
            ZalithMappings.normalizeCtlOffset(settings.btnOffsetY)),
        btnClusterPx, !joyIsRight
    )
    val (btnDxPx, btnDyPx) = ZalithMappings.ctlOffsetPx(
        effBtn.first, effBtn.second, frameWidthPx.toFloat(), frameHeightPx.toFloat()
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 196.dp)
            .onSizeChanged { frameWidthPx = it.width; frameHeightPx = it.height }
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
    ) {
        Image(
            painter = painterResource(R.drawable.art2_ellen),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
        Text(
            if (editable) {
                "MÀN HÌNH NGANG • KÉO CỤM JOYSTICK/NÚT ĐỂ ĐẶT VỊ TRÍ — THẢ RA ĐỂ LƯU"
            } else {
                "MÀN HÌNH NGANG • ĐIỀU KHIỂN THỬ — KÉO JOYSTICK"
            },
            color = Color(0xFFF3B8CA), fontSize = 9.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(10.dp).align(Alignment.TopStart)
        )
        if (settings.showJoystick) {
            val joyAlign = if (joyIsRight) Alignment.BottomEnd else Alignment.BottomStart
            Box(
                modifier = Modifier
                    .align(joyAlign)
                    .offset {
                        androidx.compose.ui.unit.IntOffset(joyDxPx.toInt(), joyDyPx.toInt())
                    }
                    .padding(18.dp)
                    .size(88.dp)
                    .alpha(0.35f + btnAlpha * 0.65f)
                    .background(Color.White.copy(alpha = 0.07f), CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .pointerInput(onJoystickOffsetChange != null) {
                        detectDragGestures(
                            onDragEnd = {
                                // Kéo cụm (Settings): thả tay thì lưu offset.
                                // Không callback (trang Chơi): núm về giữa như cũ.
                                if (joyCallback != null) {
                                    joyTransient?.let { (x, y) -> joyCallback?.invoke(x, y) }
                                    joyTransient = null
                                } else {
                                    joyX = 0f; joyY = 0f
                                }
                            },
                            onDragCancel = {
                                if (joyCallback != null) joyTransient = null
                                else { joyX = 0f; joyY = 0f }
                            }
                        ) { change, drag ->
                            change.consume()
                            if (joyCallback != null) {
                                val nowSettings = controller.settings
                                val clusterPx = with(density) { 124.dp.toPx() }
                                val cur = joyTransient ?: (
                                    ZalithMappings.normalizeCtlOffset(nowSettings.joyOffsetX) to
                                        ZalithMappings.normalizeCtlOffset(nowSettings.joyOffsetY)
                                    )
                                joyTransient = ZalithMappings.draggedCtlOffset(
                                    cur.first, cur.second, drag.x, drag.y,
                                    frameWidthPx.toFloat(), frameHeightPx.toFloat(),
                                    clusterPx, clusterPx,
                                    if (nowSettings.joySide == "right") {
                                        (frameWidthPx - clusterPx).coerceAtLeast(0f)
                                    } else 0f,
                                    (frameHeightPx - clusterPx).coerceAtLeast(0f)
                                )
                            } else {
                                joyX = (joyX + drag.x).coerceIn(-34f, 34f)
                                joyY = (joyY + drag.y).coerceIn(-34f, 34f)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .offset { androidx.compose.ui.unit.IntOffset(joyX.toInt(), joyY.toInt()) }
                        .size(38.dp)
                        .background(primary.copy(alpha = 0.8f), CircleShape)
                        .border(1.dp, Color(0xFFFFD7E2), CircleShape)
                )
            }
        }
        if (settings.showCtlButtons) {
            val btnAlign = if (joyIsRight) Alignment.BottomStart else Alignment.BottomEnd
            Column(
                modifier = Modifier
                    .align(btnAlign)
                    .offset {
                        androidx.compose.ui.unit.IntOffset(btnDxPx.toInt(), btnDyPx.toInt())
                    }
                    .padding(16.dp)
                    .alpha(btnAlpha)
                    .then(
                        if (onButtonsOffsetChange != null) {
                            Modifier.pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = {
                                        btnTransient?.let { (x, y) -> btnCallback?.invoke(x, y) }
                                        btnTransient = null
                                    },
                                    onDragCancel = { btnTransient = null }
                                ) { change, drag ->
                                    change.consume()
                                    val nowSettings = controller.settings
                                    val clusterPx = with(density) {
                                        (nowSettings.ctlSize * 2 + 8 + 16 * 2).dp.toPx()
                                    }
                                    val cur = btnTransient ?: (
                                        ZalithMappings.normalizeCtlOffset(nowSettings.btnOffsetX) to
                                            ZalithMappings.normalizeCtlOffset(nowSettings.btnOffsetY)
                                        )
                                    btnTransient = ZalithMappings.draggedCtlOffset(
                                        cur.first, cur.second, drag.x, drag.y,
                                        frameWidthPx.toFloat(), frameHeightPx.toFloat(),
                                        clusterPx, clusterPx,
                                        if (nowSettings.joySide != "right") {
                                            (frameWidthPx - clusterPx).coerceAtLeast(0f)
                                        } else 0f,
                                        (frameHeightPx - clusterPx).coerceAtLeast(0f)
                                    )
                                }
                            }
                        } else Modifier
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CtlButton("A", settings.ctlSize, primary)
                    CtlButton("B", settings.ctlSize, primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CtlButton("Nhảy", settings.ctlSize, primary)
                    CtlButton("Đặt", settings.ctlSize, primary)
                }
            }
        }
    }
}

@Composable
private fun CtlButton(label: String, sizeDp: Int, color: Color) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .background(color.copy(alpha = 0.38f), CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (sizeDp / 3).sp)
    }
}

@Composable
fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { onChange(!checked) },
            verticalArrangement = Arrangement.Center
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (desc.isNotBlank()) Text(desc, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Text(valueText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value = value.coerceIn(valueRange), onValueChange = onValueChange, valueRange = valueRange, steps = steps)
    }
}

@Composable
fun ChipSelector(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { opt ->
            val isSel = opt == selected
            FilterChip(
                selected = isSel,
                onClick = { onSelect(opt) },
                label = { Text(opt, fontSize = 12.sp) }
            )
        }
    }
}

@Composable
fun PinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun TagChip(text: String, container: Color = Color(0x33FF3B6B)) {
    Surface(shape = RoundedCornerShape(99.dp), color = container) {
        Text(
            text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SettingsCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title.isNotBlank()) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
            }
            content()
        }
    }
}

fun <T> simpleText(v: T): String = v.toString()

/**
 * Fetcher http tối thiểu cho icon Modrinth.
 *
 * Ellen hiện chỉ khai `coil` + `coil-gif` (3.6.3): artifact `coil-compose`
 * (chứa `coil3.compose.AsyncImage`) và `coil-network-*` không có trên
 * classpath, nên `ImageLoader` core tự nó không tải được URL http. Fetcher
 * này chỉ làm phần mạng (giữ giới hạn 512KB như cũ) rồi giao bytes cho Coil:
 * memory/disk cache và giải mã/giảm kích thước vẫn do Coil đảm nhiệm.
 */
private class HttpModIconFetcher(private val url: String) : Fetcher {
    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("User-Agent", "ellen-joe-launcher/0.2.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code cho icon Modrinth")
            val buffer = Buffer()
            conn.inputStream.use { ins ->
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = ins.read(buf)
                    if (n <= 0) break
                    total += n
                    // Giới hạn cứng 512KB cho một icon, như cơ chế cũ.
                    if (total > 512 * 1024) throw IOException("Icon Modrinth vượt quá 512KB")
                    buffer.write(buf, 0, n)
                }
            }
            val mimeType = conn.contentType?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() }
            SourceFetchResult(
                source = ImageSource(buffer, okio.FileSystem.SYSTEM),
                mimeType = mimeType,
                dataSource = DataSource.NETWORK
            )
        } finally { conn.disconnect() }
    }
}

private object HttpModIconFetcherFactory : Fetcher.Factory<String> {
    override fun create(data: String, options: Options, imageLoader: ImageLoader): Fetcher? =
        if (data.startsWith("https://", ignoreCase = true) || data.startsWith("http://", ignoreCase = true)) {
            HttpModIconFetcher(data)
        } else {
            null
        }
}

/** Một [ImageLoader] dùng chung cho mọi icon: cache cấu hình một lần, disk cache nằm trong `cacheDir` của app. */
private object ModIconImageLoaderHolder {
    @Volatile private var loader: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        loader?.let { return it }
        return synchronized(this) {
            loader ?: buildLoader(context.applicationContext).also { loader = it }
        }
    }

    private fun buildLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(HttpModIconFetcherFactory)
            add(GifDecoder.Factory())
        }
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .memoryCache {
            MemoryCache.Builder().maxSizePercent(context, 0.25).build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(File(context.cacheDir, "modrinth_icons").toOkioPath())
                .maximumMaxSizeBytes(32L * 1024 * 1024)
                .build()
        }
        .build()
}

private fun coil3.Image.toComposeImageBitmap(): androidx.compose.ui.graphics.ImageBitmap? = when (val img = this) {
    is BitmapImage -> img.bitmap.asImageBitmap()
    is DrawableImage -> try {
        val w = img.drawable.intrinsicWidth.coerceIn(1, 256)
        val h = img.drawable.intrinsicHeight.coerceIn(1, 256)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        img.drawable.setBounds(0, 0, w, h)
        img.drawable.draw(AndroidCanvas(bmp))
        bmp.asImageBitmap()
    } catch (_: Exception) { null }
    else -> null
}

/** Tải icon thật của dự án từ Modrinth qua Coil (memory + disk cache); lỗi mạng hoặc chưa có icon thì hiện chữ cái đầu dự phòng. */
@Composable
fun AsyncModIcon(url: String?, letter: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val loader = remember(appContext) { ModIconImageLoaderHolder.get(appContext) }
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null, key1 = url, key2 = loader
    ) {
        value = if (url.isNullOrBlank()) null else try {
            val request = ImageRequest.Builder(appContext)
                .data(url)
                .size(256, 256)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
            when (val result = loader.execute(request)) {
                is SuccessResult -> result.image.toComposeImageBitmap()
                else -> null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    if (bitmap != null) {
        Image(bitmap!!, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(letter, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
