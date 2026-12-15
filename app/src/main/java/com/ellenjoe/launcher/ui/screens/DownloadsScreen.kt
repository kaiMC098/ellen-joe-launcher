package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.SettingsCard
import com.ellenjoe.launcher.ui.components.TagChip
import com.ellenjoe.launcher.ui.components.ToggleRow

@Composable
fun DownloadsScreen(controller: AppController) {
    val settings = controller.settings
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Hàng đợi tải xuống", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        TagChip("Tự chạy lại khi mất mạng", MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    }
    Spacer(Modifier.height(10.dp))

    if (controller.downloads.isEmpty()) {
        SettingsCard("Chưa có tiến trình tải nào") {
            Text(
                "Vào mục “Tải nội dung” để tải mod/modpack/map/resource pack/shader từ Modrinth, hoặc mục Phiên bản để tải Minecraft từ Mojang.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp
            )
        }
    } else {
        controller.downloads.forEach { task ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(task.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        TagChip(task.status)
                        Spacer(Modifier.width(8.dp))
                        PinkButton(
                            when {
                                task.progress >= 1f -> "Xem file"
                                task.paused -> "Chạy tiếp"
                                task.status.startsWith("Lỗi") || task.status == "Đã dừng" -> "Xử lý lỗi"
                                else -> "Tạm dừng"
                            },
                            onClick = { controller.togglePause(task) }
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(task.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(task.targetPath, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(
                        progress = { task.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                    )
                    Text("${(task.progress * 100).toInt()}%", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    SettingsCard("Tuỳ chọn tải") {
        ToggleRow(
            "Chỉ tải qua Wi-Fi",
            "Không tốn 4G khi tải phiên bản lớn (áp dụng cho engine tải giai đoạn sau; bản 0.1 vẫn hiện cảnh báo khi đang dùng dữ liệu di động nếu bạn tắt)",
            settings.wifiOnly
        ) { v -> controller.updateSettings { wifiOnly = v } }
        Text(
            "Mẹo: tải phiên bản game nên cắm sạc. File tải dở nằm dạng .part và sẽ tải tiếp từ chỗ đó khi bấm Tải lại.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
