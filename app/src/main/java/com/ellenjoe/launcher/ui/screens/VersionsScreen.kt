package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.TagChip

data class VersionInfo(val id: String, val desc: String)

private val VERSIONS = listOf(
    VersionInfo("1.21.4", "Mới nhất"),
    VersionInfo("1.21.1", "Ổn định"),
    VersionInfo("1.20.1", "Khuyên dùng cho máy yếu"),
    VersionInfo("1.19.4", "Nhiều mod"),
    VersionInfo("1.16.5", "Huyền thoại")
)

@Composable
fun VersionsScreen(controller: AppController) {
    val settings = controller.settings
    // Đọc danh sách tải để màn hình tự cập nhật trạng thái đã tải khi tải xong.
    val downloadsSnapshot = controller.downloads.toList()

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Version Java đã cài", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        PinkButton("+ Tải 1.21.4", onClick = { controller.downloadVersionJar("1.21.4") })
    }
    Text(
        "Tải file client.jar chính thức từ máy chủ Mojang. File được lưu trong thư mục riêng của app, xem ở Cài đặt → Quản lý file.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
        modifier = Modifier.padding(vertical = 8.dp)
    )

    VERSIONS.forEach { v ->
        val jar = controller.versionJar(v.id)
        val installed = jar.exists() && jar.length() > 0
        val active = downloadsSnapshot.firstOrNull { it.name == "Minecraft ${v.id}" && it.status == "Đang tải" }
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).background(Color(0xFF2D631B), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("▦", color = Color.White, fontSize = 20.sp) }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Minecraft ${v.id}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "${v.desc} • ${suggestedRuntime(v.id)}" +
                            if (installed) " • Đã tải ${formatBytes(jar.length())}" else " • Chưa tải",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (active != null) {
                        LinearProgressIndicator(
                            progress = { active.progress },
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        )
                    }
                }
                if (settings.selectedVersion == v.id) TagChip("Đang chọn", Color(0xCC3F9C26))
                Spacer(Modifier.width(8.dp))
                when {
                    active != null -> TagChip("Đang tải ${(active.progress * 100).toInt()}%")
                    installed -> PinkButton("Dùng bản này", onClick = {
                        controller.updateSettings { selectedVersion = v.id; javaRuntime = suggestedRuntime(v.id) }
                        controller.toast("Đã chọn phiên bản ${v.id}")
                    })
                    else -> PinkButton("Tải xuống", onClick = { controller.downloadVersionJar(v.id) })
                }
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    Text("Hồ sơ chơi (Profiles)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    Text(
        "Mỗi hồ sơ giữ riêng phiên bản. Giai đoạn 2, mỗi hồ sơ sẽ giữ riêng mod/shader/resource pack khi vào game.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        ProfileCard(controller, "Hồ sơ Ellen", "1.21.4 • Fabric\nMod riêng, shader BSL", "1.21.4", Modifier.weight(1f))
        ProfileCard(controller, "Hồ sơ Nhẹ FPS", "1.20.1 • Forge\nÍt mod, ưu tiên mượt", "1.20.1", Modifier.weight(1f))
        ProfileCard(controller, "Hồ sơ Sáng Tạo", "1.21.1 • Không mod\nResource pack anime", "1.21.1", Modifier.weight(1f))
    }
}

@Composable
private fun ProfileCard(controller: AppController, name: String, desc: String, version: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(desc, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            PinkButton("Dùng hồ sơ", onClick = {
                controller.updateSettings { selectedVersion = version; javaRuntime = suggestedRuntime(version) }
                controller.toast("Đã dùng $name")
            })
        }
    }
}
