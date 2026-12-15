@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.screens.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.ChipSelector
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.SliderRow
import com.ellenjoe.launcher.ui.components.ToggleRow

private data class RendererOption(val name: String, val desc: String)

private val RENDERERS = listOf(
    RendererOption("OpenGL ES", "Tương thích nhất, chạy ổn định trên mọi máy. Khuyên dùng khi mới bắt đầu."),
    RendererOption("Vulkan (Zink)", "Mới hơn, máy mạnh thường được FPS cao hơn. Một số shader cũ có thể lỗi."),
    RendererOption("VirGL", "Đồ hoạ kiểu PC, đẹp nhưng nặng máy và hao pin. Chỉ cho máy khoẻ.")
)

@Composable
fun RamRenderSettings(controller: AppController) {
    val settings = controller.settings
    SettingsCard("RAM & Trình kết xuất") {
        Text(
            "Chỉnh đúng máy thì game mượt và mát. Cấp RAM quá tay cho máy yếu thường gây giật vì hệ thống phải thu hồi bộ nhớ.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        SliderRow(
            label = "RAM cấp cho game",
            valueText = String.format("%.1f GB", settings.ramGB).replace(".0", "") + " GB",
            value = settings.ramGB,
            valueRange = 1f..8f,
            steps = 13
        ) { v -> controller.updateSettings { ramGB = v } }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            listOf(2f to "Máy 4GB → 2GB", 3f to "Máy 6GB → 3GB", 4f to "Máy 8GB → 4GB", 6f to "Máy 12GB+ → 6GB").forEach { (v, label) ->
                FilterChip(
                    selected = settings.ramGB == v,
                    onClick = { controller.updateSettings { ramGB = v } },
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("TRÌNH KẾT XUẤT ĐỒ HOẠ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            RENDERERS.forEach { r ->
                val selected = settings.renderer == r.name
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            if (selected) 2.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.18f),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { controller.updateSettings { renderer = r.name } },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(r.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(r.desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        SliderRow("Tỉ lệ phân giải", "${settings.resolutionScale}%", settings.resolutionScale.toFloat(), 50f..100f, steps = 4) { v ->
            controller.updateSettings { resolutionScale = v.toInt() }
        }
        Text("Điện thoại nóng máy: kéo xuống 70–80% để giảm tải đồ hoạ.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        SliderRow("Khoảng cách hiển thị", "${settings.renderDistance} chunk", settings.renderDistance.toFloat(), 4f..16f, steps = 5) { v ->
            controller.updateSettings { renderDistance = v.toInt() }
        }

        Text("Giới hạn FPS", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        ChipSelector(listOf("30 FPS", "60 FPS", "120 FPS", "Không giới hạn"), settings.fpsLimit) { v ->
            controller.updateSettings { fpsLimit = v }
        }

        ToggleRow("Đồ hoạ nhanh (Fast Graphics)", "Tắt mây và bóng đổ để tăng FPS trên máy yếu", settings.fastGraphics) { v ->
            controller.updateSettings { fastGraphics = v }
        }

        Spacer(Modifier.height(6.dp))
        val hint = when {
            settings.ramGB <= 2f -> "Gợi ý: ${settings.ramGB}GB + OpenGL ES + ${settings.renderDistance} chunk là cân bằng cho đa số máy. Game cần Java ${settings.javaRuntime} cho bản ${settings.selectedVersion}."
            settings.ramGB <= 4f -> "Gợi ý: mức này hợp máy 8GB RAM, có thể bật thêm shader nhẹ ở mục Tải nội dung."
            else -> "RAM cao chỉ tốt khi máy thật sự khoẻ — cấp quá nhiều có thể gây giật khi app khác đang chạy nền."
        }
        Text(hint, fontSize = 12.sp, color = Color(0xFFFFB3C6))
    }
}
