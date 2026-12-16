package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.R
import com.ellenjoe.launcher.data.engine.LaunchRequest
import com.ellenjoe.launcher.data.engine.LaunchResult
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.formatRamGB
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.AppScreen
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.TagChip
import com.ellenjoe.launcher.ui.components.TouchPreview

fun suggestedRuntime(version: String): String = suggestedJavaRuntime(version)

private fun presetImage(preset: String): Int? = when (preset) {
    "grass" -> R.drawable.art2_grass
    "diamond" -> R.drawable.art2_diamond
    "ender" -> R.drawable.art2_ender
    "ellen", "neon" -> R.drawable.art2_ellen
    else -> null
}

/**
 * Màn hình Chơi kiểu "buồng lái": hồ sơ đang chọn phủ ảnh lớn ở giữa,
 * cột phải là thông tin máy thật + tự tối ưu + lối tắt. Khác hẳn bố cục
 * sidebar-danh sách của các launcher hiện nay.
 */
@Composable
fun HomeScreen(
    controller: AppController,
    onNavigate: (AppScreen, SettingsSection?) -> Unit = { _, _ -> }
) {
    val settings = controller.settings
    val profile = controller.selectedProfile
    var showPlayDialog by remember { mutableStateOf(false) }
    var snapshotTick by remember { mutableIntStateOf(0) }
    val snapshot = remember(snapshotTick) { controller.deviceSnapshot() }
    val activeTask = controller.downloads.firstOrNull {
        it.name == "Minecraft ${settings.selectedVersion}" && it.status == "Đang tải"
    }
    val downloadsSnapshot = controller.downloads.toList()
    val installedKey = downloadsSnapshot.filter { it.progress >= 1f }.joinToString("|") { it.name } + "#" + downloadsSnapshot.size
    // Phase 14: bản game nằm trong thư mục game của hồ sơ đang chọn (instance
    // riêng khi hồ sơ isolated, thư mục gốc khi không) nên đổi hồ sơ/cờ cách
    // ly cũng phải tính lại trạng thái đã tải.
    val versionInstalled = remember(
        settings.selectedVersion, installedKey, profile?.name, profile?.isolated
    ) {
        controller.isVersionInstalled(settings.selectedVersion, controller.selectedGameHome())
    }

    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
        // ---------- Cột trái: hồ sơ đang chơi + dải hồ sơ + điều khiển thử ----------
        Column(modifier = Modifier.weight(1.5f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 252.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
            ) {
                val img = presetImage(profile?.wallpaperPreset ?: settings.wallpaperPreset)
                if (img != null) {
                    Image(painterResource(img), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2B111C), Color(0xFF171014)))))
                }
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)))
                    )
                )
                Column(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagChip("● ${profile?.name ?: "Hồ sơ Ellen"} • MC ${settings.selectedVersion}")
                        TagChip("${suggestedRuntime(settings.selectedVersion)} tự động", Color(0x331F5A86))
                        if (versionInstalled) {
                            TagChip("Đã tải bản game", Color(0xCC3F9C26))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(profile?.name ?: "Hồ sơ Ellen", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        "${profile?.loader?.uppercase() ?: "FABRIC"} • RAM ${formatRamGB(settings.ramGB)} • ${settings.renderer} • ${settings.resolutionScale}% phân giải • ${settings.renderDistance} chunk",
                        fontSize = 12.sp, color = Color(0xFFECD3DC)
                    )
                    Text(
                        "Bản sửa không chính thức dựa trên Zalith Launcher 2 • GPL-3.0",
                        fontSize = 10.sp, color = Color(0xFFFFB3C6)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                if (versionInstalled) {
                                    // Đã tải bản game: vào game thật qua ZalithGameEngine.
                                    val request = LaunchRequest(
                                        profileName = profile?.name ?: "Hồ sơ Ellen",
                                        version = settings.selectedVersion,
                                        loader = profile?.loader ?: "vanilla",
                                        javaRuntime = settings.javaRuntime,
                                        ramGB = settings.ramGB,
                                        renderer = settings.renderer,
                                        serverAddress = null,
                                        offlineName = settings.offlineName
                                    )
                                    when (val result = controller.gameEngine.launch(request)) {
                                        is LaunchResult.Failed -> {
                                            controller.toast(result.reason)
                                            controller.log("Không khởi chạy được game: ${result.reason}")
                                        }
                                        LaunchResult.EngineNotReady -> showPlayDialog = true
                                        LaunchResult.Started -> controller.log(
                                            "Đang mở game ${settings.selectedVersion} (lõi Zalith)…"
                                        )
                                    }
                                } else {
                                    showPlayDialog = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.height(52.dp)
                        ) { Text("▶  CHƠI NGAY", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                        OutlinedButton(
                            onClick = { controller.downloadVersionJar(settings.selectedVersion) },
                            modifier = Modifier.height(52.dp)
                        ) { Text("Tải bản này") }
                        TextButton(onClick = { onNavigate(AppScreen.VERSIONS, null) }) {
                            Text("Hồ sơ & phiên bản →", color = Color(0xFFFFB3C6))
                        }
                    }
                    if (activeTask != null) {
                        Spacer(Modifier.height(10.dp))
                        Text("${activeTask.name}: ${(activeTask.progress * 100).toInt()}% — xem ở Tải xuống", fontSize = 12.sp, color = Color.White)
                        LinearProgressIndicator(progress = { activeTask.progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Hồ sơ của bạn", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("Mỗi hồ sơ giữ riêng phiên bản, loader, RAM và renderer như Prism — nhưng bấm vào là áp ngay.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                controller.profiles.forEach { p ->
                    ProfileMiniCard(controller, p, selected = p.name == controller.selectedProfileName) {
                        controller.selectProfile(p)
                    }
                }
                Box(
                    modifier = Modifier.width(150.dp).height(118.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .clickable { onNavigate(AppScreen.VERSIONS, null) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("+", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFB3C6))
                        Text("Tạo hồ sơ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            TouchPreview(controller)
        }

        // ---------- Cột phải: máy thật + tối ưu + lối tắt ----------
        Column(modifier = Modifier.width(326.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Máy của bạn", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Thiết bị", snapshot.model)
                    InfoRow("Hệ điều hành", snapshot.androidVersion)
                    InfoRow("RAM máy", "${snapshot.totalRamText} • trống ${snapshot.availRamText}")
                    InfoRow("Bộ nhớ trống", snapshot.freeStorageText)
                    InfoRow("Kiến trúc", snapshot.abi)
                    InfoRow("Đang đặt cho game", "${formatRamGB(settings.ramGB)} • ${settings.renderer}")
                    Spacer(Modifier.height(10.dp))
                    PinkButton("Tự tối ưu theo máy này", onClick = {
                        controller.applyAutoOptimize()
                        snapshotTick++
                    }, modifier = Modifier.fillMaxWidth())
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Chế độ hiệu năng", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Áp dụng ngay RAM/phân giải/renderer/FPS. Tiết kiệm pin chỉ bật khi bạn muốn.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { controller.applyPerformancePreset("battery"); snapshotTick++ }, modifier = Modifier.weight(1f)) { Text("Pin", fontSize = 12.sp) }
                        OutlinedButton(onClick = { controller.applyPerformancePreset("balanced"); snapshotTick++ }, modifier = Modifier.weight(1f)) { Text("Cân bằng", fontSize = 12.sp) }
                        PinkButton("Hiệu năng", onClick = { controller.applyPerformancePreset("performance"); snapshotTick++ }, modifier = Modifier.weight(1f))
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Đi nhanh", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(10.dp))
                    val actions = listOf(
                        Triple("⬇", "Tải nội dung", AppScreen.CONTENT to null),
                        Triple("☁", "Máy chủ", AppScreen.SERVERS to null),
                        Triple("⇩", "Đang tải (${downloadsSnapshot.count { it.status == "Đang tải" }})", AppScreen.DOWNLOADS to null),
                        Triple("🎮", "Điều khiển", AppScreen.SETTINGS to SettingsSection.CONTROL),
                        Triple("⌨", "Bàn phím", AppScreen.SETTINGS to SettingsSection.KEYBOARD),
                        Triple("📁", "Quản lý file", AppScreen.SETTINGS to SettingsSection.FILES)
                    )
                    actions.chunked(3).forEach { rowActions ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            rowActions.forEach { (glyph, label, target) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .clickable { onNavigate(target.first, target.second) }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                ) {
                                    Text(glyph, fontSize = 19.sp)
                                    Text(label, fontSize = 10.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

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
                            "Lõi Zalith đã được nối: bấm CHƠI NGAY để vào game (lần đầu cần tải thêm thư viện/assets và giải nén Java trong lúc mở game)."
                    } else {
                        "Bấm “Tải ngay” để tải file Minecraft ${settings.selectedVersion} chính thức từ Mojang về app (có kiểm tra SHA-1 bằng Rust). Tải xong, nút Chơi sẽ chuyển sang trạng thái sẵn sàng cho engine giai đoạn 2."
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
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(112.dp))
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProfileMiniCard(controller: AppController, profile: PlayerProfile, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .width(204.dp)
            .heightIn(min = 118.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(if (selected) 2.dp else 1.dp, if (selected) primary else Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        val img = presetImage(profile.wallpaperPreset)
        if (img != null) {
            Image(painterResource(img), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF301826)))
        }
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))))
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TagChip(profile.loader.uppercase(), Color(0x99000000))
                if (selected) TagChip("Đang dùng", Color(0xCC3F9C26))
            }
            Spacer(Modifier.weight(1f))
            Text(profile.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("MC ${profile.version} • ${formatRamGB(profile.ramGB)} • ${profile.renderer}", fontSize = 10.sp, color = Color(0xFFECD3DC), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
