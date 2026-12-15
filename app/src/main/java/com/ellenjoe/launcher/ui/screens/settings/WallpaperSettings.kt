package com.ellenjoe.launcher.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.ellenjoe.launcher.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.SliderRow
import com.ellenjoe.launcher.ui.components.TagChip
import com.ellenjoe.launcher.ui.theme.accentColors

data class WallpaperPreset(val key: String, val label: String, val colors: List<Color>, val resId: Int = 0)

private val PRESETS = listOf(
    WallpaperPreset("ellen", "Ellen Hồng Đen", listOf(Color(0xFF2B111C), Color(0xFF171014), Color(0xFFFF3B6B)), R.drawable.art2_ellen),
    WallpaperPreset("neon", "Neon Crack Tím Hồng", listOf(Color(0xFF2A1030), Color(0xFF170A12), Color(0xFFFF7AA2))),
    WallpaperPreset("grass", "Minecraft Ban Ngày", listOf(Color(0xFF4DA534), Color(0xFF3F7D2C), Color(0xFF7A4A28)), R.drawable.art2_grass),
    WallpaperPreset("diamond", "Hang Kim Cương", listOf(Color(0xFF16425A), Color(0xFF0B1E28), Color(0xFF22D3EE)), R.drawable.art2_diamond),
    WallpaperPreset("ender", "Ender Tím", listOf(Color(0xFF2A144D), Color(0xFF12081F), Color(0xFFA855F7)), R.drawable.art2_ender),
    WallpaperPreset("plain", "Đen Trơn", listOf(Color(0xFF161616), Color(0xFF111111), Color(0xFF222222)))
)

@Composable
fun WallpaperSettings(controller: AppController) {
    val settings = controller.settings
    val (primary) = accentColors(settings.accent)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val ok = controller.saveCustomWallpaper(uri)
            controller.toast(if (ok) "Đã đặt ảnh của bạn làm hình nền" else "Không đọc được ảnh đã chọn")
        }
    }

    SettingsCard("Hình nền tuỳ chỉnh") {
        Text(
            "Chọn nền cho toàn app, bấm một mẫu để xem đổi ngay. Ảnh nhân vật bạn gửi sẽ được đặt làm mặc định khi có file gốc trong bản sau.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        PRESETS.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp)) {
                row.forEach { p ->
                    val selected = settings.wallpaperPreset == p.key && !settings.hasCustomWallpaper
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(72.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Brush.linearGradient(p.colors), RoundedCornerShape(11.dp))
                            .border(if (selected) 2.5.dp else 1.dp, if (selected) primary else Color.White.copy(alpha = 0.2f), RoundedCornerShape(11.dp))
                            .clickable {
                                controller.updateSettings { wallpaperPreset = p.key; hasCustomWallpaper = false }
                                controller.toast("Hình nền: ${p.label}")
                            },
                        contentAlignment = Alignment.BottomStart
                    ) {
                        if (p.resId != 0) {
                            Image(painterResource(p.resId), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Text(
                            p.label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White,
                            modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 7.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        SliderRow(
            label = "Độ tối phủ nền",
            valueText = "${settings.wallpaperDim}%",
            value = settings.wallpaperDim.toFloat(),
            valueRange = 0f..75f,
            steps = 14
        ) { v -> controller.updateSettings { wallpaperDim = v.toInt() } }
        Text("Chữ khó đọc thì tăng độ tối phủ nền.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PinkButton("Chọn ảnh từ thiết bị…", onClick = { picker.launch("image/*") })
            if (settings.hasCustomWallpaper) {
                TagChip("Đang dùng ảnh tuỳ chọn", Color(0xCC3F9C26))
                OutlinedButton(onClick = {
                    try { controller.customWallpaperFile().delete() } catch (_: Exception) { }
                    controller.updateSettings { hasCustomWallpaper = false; wallpaperPreset = "ellen" }
                    controller.toast("Đã xoá ảnh tuỳ chọn, về nền Ellen Hồng Đen")
                }) { Text("Xoá ảnh tuỳ chọn") }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Ảnh được sao chép vào thư mục riêng của app (wallpaper/) nên không cần quyền truy cập toàn bộ thư viện ảnh.",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
