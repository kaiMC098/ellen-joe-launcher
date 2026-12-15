package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.ChipSelector
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.TagChip
import com.ellenjoe.launcher.ui.components.TouchPreview

private val HOME_VERSIONS = listOf("1.21.4", "1.20.1", "1.19.4", "1.16.5")
private val HOME_RUNTIMES = listOf("Java 21", "Java 17", "Java 16")

fun suggestedRuntime(version: String): String = when (version) {
    "1.21.4", "1.21.1" -> "Java 21"
    "1.20.1", "1.19.4", "1.18.2" -> "Java 17"
    "1.16.5" -> "Java 16"
    else -> "Java 17"
}

@Composable
fun HomeScreen(controller: AppController) {
    val settings = controller.settings
    var showPlayDialog by remember { mutableStateOf(false) }
    val activeTask = controller.downloads.firstOrNull {
        it.name == "Minecraft ${settings.selectedVersion}" && it.status == "Đang tải"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B111C).copy(alpha = 0.88f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(modifier = Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(modifier = Modifier.weight(1.6f)) {
                TagChip("● Minecraft ${settings.selectedVersion} • ${suggestedRuntime(settings.selectedVersion)} tự động")
                Spacer(Modifier.height(10.dp))
                Text("Chào mừng đến Ellen Joe Launcher", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Chơi Minecraft Java ở màn hình ngang với điều khiển cảm ứng, bàn phím và tay cầm. Tải mod, shader, resource pack và map ngay trong app.",
                    fontSize = 13.sp, color = Color(0xFFECD3DC)
                )
                Spacer(Modifier.height(12.dp))
                Text("Phiên bản Java", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF0B9C9))
                ChipSelector(HOME_VERSIONS, settings.selectedVersion) { v ->
                    controller.updateSettings {
                        selectedVersion = v
                        javaRuntime = suggestedRuntime(v)
                    }
                    controller.log("Đổi phiên bản chọn: $v (${suggestedRuntime(v)})")
                }
                Text("Java Runtime", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF0B9C9))
                ChipSelector(HOME_RUNTIMES, settings.javaRuntime) { r ->
                    controller.updateSettings { javaRuntime = r }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PinkButton("Tải phiên bản này", onClick = { controller.downloadVersionJar(settings.selectedVersion) })
                    Button(
                        onClick = { showPlayDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Text("▶  CHƠI NGAY", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
                if (activeTask != null) {
                    Spacer(Modifier.height(12.dp))
                    Text("${activeTask.name}: ${(activeTask.progress * 100).toInt()}% — xem ở mục Tải xuống", fontSize = 12.sp)
                    LinearProgressIndicator(progress = { activeTask.progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                TouchPreview(controller)
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        StatCard("Phiên bản", settings.selectedVersion, Modifier.weight(1f))
        StatCard("RAM cấp game", "${settings.ramGB} GB", Modifier.weight(1f))
        StatCard("Trình kết xuất", settings.renderer, Modifier.weight(1f))
        StatCard("Màn hình", if (settings.lockLandscape) "Ngang khoá 16:9" else "Tự xoay", Modifier.weight(1f))
    }

    Spacer(Modifier.height(18.dp))
    Text("Hồ sơ chơi gần đây", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    Spacer(Modifier.height(8.dp))
    ProfileRow(controller, "Hồ sơ Ellen — Sinh tồn", "1.21.4 • Fabric • Sodium + Iris", "1.21.4", true)
    Spacer(Modifier.height(8.dp))
    ProfileRow(controller, "Hồ sơ Nhẹ FPS", "1.20.1 • Forge • Cho máy yếu", "1.20.1", false, "1.20.1")
    Spacer(Modifier.height(8.dp))
    ProfileRow(controller, "Hồ sơ Modpack Bí Ẩn", "1.19.4 • Quilt • Nhiều mod", "1.19.4", false, "84 mod")

    if (showPlayDialog) {
        val jar = controller.versionJar(settings.selectedVersion)
        val installed = jar.exists() && jar.length() > 0
        AlertDialog(
            onDismissRequest = { showPlayDialog = false },
            title = { Text(if (installed) "Bản ${settings.selectedVersion} đã tải xong" else "Chưa có bản ${settings.selectedVersion}") },
            text = {
                Text(
                    if (installed) {
                        "File game nằm ở ${jar.absolutePath} (${formatBytes(jar.length())}).\n\n" +
                            "Phần lõi chạy game (Java Runtime nhúng + LWJGL/OpenGL bridge) là giai đoạn 2 của dự án và chưa tích hợp trong bản 0.1 này nên chưa vào được trận. Mọi phần tải file, cài đặt, điều khiển đã làm thật và sẵn sàng cho engine."
                    } else {
                        "Bấm “Tải ngay” để tải file Minecraft ${settings.selectedVersion} chính thức từ Mojang về app. Tải xong, nút Chơi sẽ chuyển sang trạng thái sẵn sàng cho engine giai đoạn 2."
                    }
                )
            },
            confirmButton = {
                if (!installed) {
                    TextButton(onClick = {
                        showPlayDialog = false
                        controller.downloadVersionJar(settings.selectedVersion)
                    }) { Text("Tải ngay") }
                } else {
                    TextButton(onClick = { showPlayDialog = false }) { Text("Đã hiểu") }
                }
            },
            dismissButton = { TextButton(onClick = { showPlayDialog = false }) { Text("Đóng") } }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProfileRow(controller: AppController, name: String, desc: String, version: String, current: Boolean, tag: String? = null) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) { Text(version.take(2), fontWeight = FontWeight.Bold, color = Color.White) }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(desc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (current) TagChip("⏵ Đang dùng", Color(0xCC3F9C26))
            else if (tag != null) TagChip(tag, Color(0x331F5A86))
            Spacer(Modifier.width(8.dp))
            PinkButton(if (current) "Chơi tiếp" else "Chơi", onClick = {
                controller.updateSettings { selectedVersion = version; javaRuntime = suggestedRuntime(version) }
                controller.toast("Đã chọn hồ sơ $name")
            })
        }
    }
}
