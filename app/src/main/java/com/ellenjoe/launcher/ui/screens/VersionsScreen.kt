package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.formatRamGB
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
    val downloadsSnapshot = controller.downloads.toList()
    var showCreate by remember { mutableStateOf(false) }
    var pendingDeleteProfile by remember { mutableStateOf<PlayerProfile?>(null) }
    var detailProfile by remember { mutableStateOf<PlayerProfile?>(null) }
    // Kiểm tra file trên luồng nền, chỉ tính lại khi số lượt tải hoàn tất thay đổi.
    val doneCount = downloadsSnapshot.count { it.progress >= 1f }
    val installedMap by produceState<Map<String, Boolean>>(
        initialValue = emptyMap(), key1 = doneCount, key2 = downloadsSnapshot.size
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            VERSIONS.associate { it.id to controller.isVersionInstalled(it.id) }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Hồ sơ chơi", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { controller.saveCurrentIntoSelectedProfile() }) { Text("Lưu cấu hình hiện tại vào hồ sơ") }
        Spacer(Modifier.width(8.dp))
        PinkButton("+ Tạo hồ sơ", onClick = { showCreate = true })
    }
    Text(
        "Mỗi hồ sơ giữ riêng phiên bản, loader, RAM, renderer và hình nền. Bấm “Dùng” là áp cấu hình đó cho toàn app ngay.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)
    )

    controller.profiles.forEach { profile ->
        val selected = profile.name == controller.selectedProfileName
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .border(if (selected) 1.5.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) { Text(profile.name.take(1).uppercase(), fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp) }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "MC ${profile.version} • ${profile.loader.uppercase()}" +
                            profile.loaderVersion.trim().takeIf { it.isNotEmpty() }?.let { " = $it" }.orEmpty() +
                            " • ${suggestedRuntime(profile.version)} • RAM ${formatRamGB(profile.ramGB)} • ${profile.renderer}" +
                            profile.jvmArgs.trim().takeIf { it.isNotEmpty() }?.let { " • JVM tuỳ chỉnh" }.orEmpty() +
                            profile.serverAddress.trim().takeIf { it.isNotEmpty() }
                                ?.let { " • Server ${it.take(28)}" }.orEmpty(),
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selected) TagChip("Đang dùng", Color(0xCC3F9C26))
                Spacer(Modifier.width(8.dp))
                if (!selected) {
                    PinkButton("Dùng", onClick = { controller.selectProfile(profile) })
                    Spacer(Modifier.width(6.dp))
                }
                OutlinedButton(onClick = { detailProfile = profile }) { Text("Chi tiết") }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = { pendingDeleteProfile = profile }) {
                    Text("🗑", fontSize = 16.sp)
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Version Java đã cài", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        PinkButton("+ Tải 1.21.4", onClick = { controller.downloadVersionJar("1.21.4") })
    }
    Text(
        "Tải file client.jar chính thức từ Mojang và kiểm tra SHA-1 bằng Rust sau khi tải xong. File lưu ở Cài đặt → Quản lý file.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)
    )

    VERSIONS.forEach { v ->
        val installed = installedMap[v.id] == true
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
                        "${v.desc} • ${suggestedRuntime(v.id)}" + if (installed) " • Đã tải" else " • Chưa tải",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (active != null) {
                        LinearProgressIndicator(progress = { active.progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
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

    pendingDeleteProfile?.let { p ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            title = { Text("Xoá hồ sơ “${p.name}”?") },
            text = { Text("Hồ sơ này sẽ bị gỡ khỏi danh sách. File game/mod đã tải không bị xoá. Hành động này không hoàn tác được.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteProfile = null
                    controller.deleteProfile(p)
                    controller.toast("Đã xoá ${p.name}")
                }) { Text("Xoá hồ sơ") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteProfile = null }) { Text("Huỷ") } }
        )
    }

    // Phase 9: chi tiết hồ sơ — JVM args riêng + server chơi nhanh, lưu bền
    // vào chính hồ sơ này (engine phân giải và truyền xuống game khi chơi).
    detailProfile?.let { p ->
        var jvmArgs by remember(p.name) { mutableStateOf(p.jvmArgs) }
        var serverAddress by remember(p.name) { mutableStateOf(p.serverAddress) }
        AlertDialog(
            onDismissRequest = { detailProfile = null },
            title = { Text("Chi tiết hồ sơ “${p.name}”") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text(
                        "MC ${p.version} • ${p.loader.uppercase()}" +
                            p.loaderVersion.trim().takeIf { it.isNotEmpty() }?.let { " = $it" }.orEmpty() +
                            " • RAM ${formatRamGB(p.ramGB)} • ${p.renderer}",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = jvmArgs,
                        onValueChange = { jvmArgs = it },
                        label = { Text("JVM args (tuỳ chọn)") },
                        supportingText = {
                            Text(
                                "Tham số JVM thêm riêng cho hồ sơ này, ví dụ -Dfile.encoding=UTF-8 hoặc -XX:+UseG1GC. " +
                                    "RAM tối đa do mục RAM lo sẵn nên không cần -Xmx ở đây. Để trống = không thêm tham số nào."
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = serverAddress,
                        onValueChange = { serverAddress = it },
                        label = { Text("Server chơi nhanh (tuỳ chọn)") },
                        supportingText = {
                            Text(
                                "Địa chỉ máy chủ vào thẳng khi bấm Chơi hồ sơ này, ví dụ play.example.net:25565. " +
                                    "Để trống = vào menu chính như trước."
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Lưu xong, JVM args và server này được truyền xuống game mỗi lần chơi bằng hồ sơ này.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.updateProfileDetail(p, jvmArgs, serverAddress)
                    controller.toast("Đã lưu chi tiết hồ sơ ${p.name}")
                    detailProfile = null
                }) { Text("Lưu") }
            },
            dismissButton = { TextButton(onClick = { detailProfile = null }) { Text("Huỷ") } }
        )
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var version by remember { mutableStateOf(settings.selectedVersion) }
        var loader by remember { mutableStateOf("fabric") }
        var loaderVersion by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Tạo hồ sơ chơi mới") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Tên hồ sơ (vd: Sinh Tồn Với Bạn Bè)") }, singleLine = true)
                    Text("Phiên bản Minecraft", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    VERSIONS.map { it.id }.chunked(3).forEach { rowVersions ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowVersions.forEach { v ->
                                FilterChip(selected = version == v, onClick = { version = v }, label = { Text(v, fontSize = 11.sp) })
                            }
                        }
                    }
                    Text("Loader", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("fabric", "forge", "quilt", "neoforge").forEach { l ->
                            FilterChip(selected = loader == l, onClick = { loader = l }, label = { Text(l, fontSize = 11.sp) })
                        }
                    }
                    OutlinedTextField(
                        value = loaderVersion,
                        onValueChange = { loaderVersion = it },
                        label = { Text("Phiên bản loader (để trống = mới nhất)") },
                        supportingText = {
                            Text(
                                "Tuỳ chọn: ghim đúng một bản, ví dụ Fabric 0.16.14, Forge 47.2.0 (cho MC 1.20.1), NeoForge 21.1.77. " +
                                    "Lấy số này ở fabricmc.net / forge.net / neoforged.net hoặc từ tên thư mục trong thư mục versions/ của app."
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Hồ sơ mới sẽ dùng RAM (${formatRamGB(settings.ramGB)}), renderer (${settings.renderer}) và hình nền hiện tại. Đổi sau trong Cài đặt rồi bấm “Lưu cấu hình vào hồ sơ”.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = controller.createProfile(name, version, loader, loaderVersion)
                    controller.selectProfile(p)
                    controller.toast("Đã tạo & dùng hồ sơ ${p.name}")
                    showCreate = false
                }) { Text("Tạo và dùng ngay") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Huỷ") } }
        )
    }
}
