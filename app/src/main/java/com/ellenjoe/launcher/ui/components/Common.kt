@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.components

import android.graphics.BitmapFactory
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.R
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.theme.accentColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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

    val presetRes = when (settings.wallpaperPreset) {
        "ellen" -> R.drawable.art2_ellen
        "grass" -> R.drawable.art2_grass
        "diamond" -> R.drawable.art2_diamond
        "ender" -> R.drawable.art2_ender
        else -> null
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

/** Khung xem thử điều khiển cảm ứng — joystick kéo được, dùng chung cho trang Chơi và Cài đặt. */
@Composable
fun TouchPreview(controller: AppController, modifier: Modifier = Modifier) {
    val settings = controller.settings
    val (primary) = accentColors(settings.accent)
    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    val btnAlpha = settings.ctlOpacity / 100f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 196.dp)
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
            "MÀN HÌNH NGANG • ĐIỀU KHIỂN THỬ — KÉO JOYSTICK",
            color = Color(0xFFF3B8CA), fontSize = 9.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(10.dp).align(Alignment.TopStart)
        )
        if (settings.showJoystick) {
            val joyAlign = if (settings.joySide == "right") Alignment.BottomEnd else Alignment.BottomStart
            Box(
                modifier = Modifier
                    .align(joyAlign)
                    .padding(18.dp)
                    .size(88.dp)
                    .alpha(0.35f + btnAlpha * 0.65f)
                    .background(Color.White.copy(alpha = 0.07f), CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = { joyX = 0f; joyY = 0f },
                            onDragCancel = { joyX = 0f; joyY = 0f }
                        ) { change, drag ->
                            change.consume()
                            joyX = (joyX + drag.x).coerceIn(-34f, 34f)
                            joyY = (joyY + drag.y).coerceIn(-34f, 34f)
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
            val btnAlign = if (settings.joySide == "right") Alignment.BottomStart else Alignment.BottomEnd
            Column(
                modifier = Modifier.align(btnAlign).padding(16.dp).alpha(btnAlpha),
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
        Column(modifier = Modifier.weight(1f).clickable { onChange(!checked) }) {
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

/** Tải icon thật của dự án từ Modrinth; lỗi mạng hoặc chưa có icon thì hiện chữ cái đầu dự phòng. */
@Composable
fun AsyncModIcon(url: String?, letter: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = url) {
        value = if (url.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            try {
                val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 10_000; readTimeout = 15_000
                    setRequestProperty("User-Agent", "ellen-joe-launcher/0.2.0")
                }
                try {
                    // Giới hạn cứng 512KB cho một icon: file lớn bất thường sẽ bị bỏ qua thay vì nạp hết vào RAM.
                    val bytes = conn.inputStream.use { ins ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val n = ins.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > 512 * 1024) return@use null
                            out.write(buf, 0, n)
                        }
                        out.toByteArray()
                    } ?: return@withContext null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    var w = bounds.outWidth; var h = bounds.outHeight
                    while ((w > 256 || h > 256) && w > 0 && h > 0) { sample *= 2; w /= 2; h /= 2 }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                } finally { conn.disconnect() }
            } catch (_: Exception) { null }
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
