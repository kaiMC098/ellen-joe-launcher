package com.ellenjoe.launcher.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.InstalledVersionItem
import com.ellenjoe.launcher.data.InstalledVersionKind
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

/** Tên file zip mặc định khi xuất hồ sơ (Phase 12): `ellen-<tên hồ sơ>.zip`, ký tự cấm trong tên file của SAF được thay bằng `_`. */
private fun suggestedProfileZipFileName(profileName: String): String {
    val safe = profileName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "profile" }
    return "ellen-$safe.zip"
}

/** Hàng checkbox cách ly thư mục game (Phase 14): dùng chung ở dialog tạo hồ sơ và dialog Chi tiết hồ sơ. */
@Composable
private fun IsolatedProfileRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(
            "Cách ly thư mục game (mod/save riêng, tốn thêm dung lượng)",
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun VersionsScreen(controller: AppController) {
    val settings = controller.settings
    val downloadsSnapshot = controller.downloads.toList()
    var showCreate by remember { mutableStateOf(false) }
    var pendingDeleteProfile by remember { mutableStateOf<PlayerProfile?>(null) }
    var detailProfile by remember { mutableStateOf<PlayerProfile?>(null) }
    // Kiểm tra file trên luồng nền, chỉ tính lại khi số lượt tải hoàn tất thay đổi.
    // Phase 14: isVersionInstalled theo hồ sơ đang chọn nên đổi hồ sơ/cờ cách ly
    // cũng phải tính lại (instance có thư mục versions riêng so với thư mục gốc);
    // gameHome được chụp ở luồng UI rồi truyền tường minh xuống khối IO.
    val doneCount = downloadsSnapshot.count { it.progress >= 1f }
    val selectedGameHome = controller.selectedGameHome()
    val installedMap by produceState<Map<String, Boolean>>(
        initialValue = emptyMap(), key1 = doneCount, key2 = downloadsSnapshot.size,
        key3 = selectedGameHome
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            VERSIONS.associate { it.id to controller.isVersionInstalled(it.id, selectedGameHome) }
        }
    }
    // Phase 11: thư mục phiên bản thật trong versions/ — tính lại khi bấm
    // Làm mới / xoá xong (installedRefreshTick) và khi tải mới hoàn tất
    // (doneCount/Downloads size) như các màn khác đã làm.
    var installedRefreshTick by remember { mutableIntStateOf(0) }
    var pendingDeleteInstalled by remember { mutableStateOf<InstalledVersionItem?>(null) }
    var pendingBlockedInstalled by remember { mutableStateOf<InstalledVersionItem?>(null) }
    // Phase 12: đổi tên / nhân bản phiên bản đã cài.
    var pendingRenameInstalled by remember { mutableStateOf<InstalledVersionItem?>(null) }
    var pendingBlockedRenameInstalled by remember { mutableStateOf<InstalledVersionItem?>(null) }
    var pendingCopyInstalled by remember { mutableStateOf<InstalledVersionItem?>(null) }
    var pendingExportProfile by remember { mutableStateOf<PlayerProfile?>(null) }
    val installedVersions by produceState<List<InstalledVersionItem>>(
        initialValue = emptyList(),
        key1 = doneCount,
        key2 = downloadsSnapshot.size,
        key3 = installedRefreshTick,
        // Nhân bản/nhập zip chạy nền ở controller xong mới tăng tick này.
        key4 = controller.installedVersionRefreshTick
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            controller.listInstalledVersions()
        }
    }

    // Phase 12: xuất/nhập hồ sơ zip v1 qua SAF (file do người dùng chọn).
    val exportProfileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val target = pendingExportProfile
        pendingExportProfile = null
        if (uri != null && target != null) {
            controller.exportProfileZipTo(target, uri)
        }
    }
    val importProfileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            controller.importProfileZipFrom(uri)
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Hồ sơ chơi", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        PinkButton("+ Tạo hồ sơ", onClick = { showCreate = true })
    }
    Text(
        "Mỗi hồ sơ giữ riêng phiên bản, loader, RAM, renderer và hình nền. Bấm “Dùng” là áp cấu hình đó cho toàn app ngay.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
    ) {
        OutlinedButton(
            onClick = { controller.saveCurrentIntoSelectedProfile() },
            modifier = Modifier.weight(1f)
        ) { Text("Lưu cấu hình hiện tại vào hồ sơ", fontSize = 11.sp) }
        OutlinedButton(
            onClick = { importProfileLauncher.launch(arrayOf("application/zip", "*/*")) },
            enabled = !controller.profileZipBusy
        ) { Text("Nhập hồ sơ", fontSize = 11.sp) }
    }
    if (controller.profileZipMessage.isNotBlank()) {
        Text(
            controller.profileZipMessage,
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
    }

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
                    if (profile.isolated) {
                        Spacer(Modifier.height(4.dp))
                        TagChip("Cách ly")
                    }
                }
                if (selected) TagChip("Đang dùng", Color(0xCC3F9C26))
                Spacer(Modifier.width(8.dp))
                if (!selected) {
                    PinkButton("Dùng", onClick = { controller.selectProfile(profile) })
                    Spacer(Modifier.width(6.dp))
                }
                OutlinedButton(
                    onClick = {
                        pendingExportProfile = profile
                        exportProfileLauncher.launch(suggestedProfileZipFileName(profile.name))
                    },
                    enabled = !controller.profileZipBusy
                ) { Text("Xuất zip", fontSize = 11.sp) }
                Spacer(Modifier.width(4.dp))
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

    // Phase 11: phiên bản đã cài thật trên máy (thư mục con trong
    // versions/, gồm cả thư mục loader) — khác danh sách gợi ý phía
    // trên ở chỗ đây là file thật đang nằm trên máy.
    Spacer(Modifier.height(14.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Phiên bản đã cài trên máy", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { installedRefreshTick++ }) { Text("↻ Làm mới") }
    }
    Text(
        "Thư mục versions/ thật của app: bản vanilla, loader (Fabric/Quilt/Forge/NeoForge) và thư mục lạ. " +
            "Xoá chỉ xoá thư mục con trong versions/ — libraries/assets dùng chung không bị đụng. " +
            "Đổi tên đổi cả file <tên>.jar/<tên>.json bên trong; nhân bản chép cả thư mục (bỏ file .part tải dở) trên luồng nền. " +
            "Tải bản mới xong danh sách tự làm mới.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp)
    )

    val selectedProfileVersion = controller.selectedProfile?.version
    if (installedVersions.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                "Chưa có thư mục phiên bản nào trong versions/. Tải một bản ở mục Version Java đã cài phía trên " +
                    "(hoặc chơi bằng loader) rồi quay lại đây — danh sách tự làm mới sau khi tải hoàn tất.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp)
            )
        }
    }

    installedVersions.forEach { item ->
        val isCurrent = item.versionId == settings.selectedVersion || item.versionId == selectedProfileVersion
        val pinningProfile = controller.installedVersionPinningProfile(item.versionId)
        val copyingThis = controller.copyingInstalledVersionId == item.versionId
        val modifiedText = if (item.lastModified > 0L) {
            " • sửa " + java.text.SimpleDateFormat("dd/MM/yyyy HH:mm").format(java.util.Date(item.lastModified))
        } else {
            ""
        }
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp).background(Color(0xFF2D631B), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("▦", color = Color.White, fontSize = 20.sp) }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.versionId, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            TagChip(item.kind.label)
                            if (isCurrent) {
                                TagChip("Đang dùng", Color(0xCC3F9C26))
                            } else if (pinningProfile != null) {
                                TagChip("Đang ghim")
                            }
                        }
                        Text(
                            "${formatBytes(item.sizeBytes)} • ${if (item.hasJar) "có .jar" else "chưa có .jar"}" +
                                " • ${if (item.hasJson) "có .json" else "chưa có .json"}$modifiedText",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    // Chỉ bản vanilla đủ file mới đặt làm bản dùng cho hồ sơ
                    // đang chọn; loader/khác và bản tải dở không có nút này.
                    if (item.kind == InstalledVersionKind.VANILLA && item.hasJar) {
                        PinkButton("Dùng bản này", onClick = {
                            controller.updateSettings {
                                selectedVersion = item.versionId
                                javaRuntime = suggestedRuntime(item.versionId)
                            }
                            controller.saveCurrentIntoSelectedProfile()
                        })
                        Spacer(Modifier.width(6.dp))
                    }
                    OutlinedButton(onClick = {
                        if (isCurrent || pinningProfile != null) {
                            pendingBlockedInstalled = item
                        } else {
                            pendingDeleteInstalled = item
                        }
                    }) { Text("Xoá") }
                }
                // Phase 12: đổi tên/nhân bản hiện cho mọi mục — bản đang
                // dùng/đang ghim bấm Đổi tên sẽ hiện dialog chặn (và
                // controller cũng chặn lớp hai); nhân bản chạy nền ở
                // controller nên nút khoá tạm trong lúc chép.
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                ) {
                    OutlinedButton(onClick = {
                        if (isCurrent || pinningProfile != null) {
                            pendingBlockedRenameInstalled = item
                        } else {
                            pendingRenameInstalled = item
                        }
                    }) { Text("Đổi tên", fontSize = 11.sp) }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = { pendingCopyInstalled = item },
                        enabled = controller.copyingInstalledVersionId == null
                    ) { Text(if (copyingThis) "Đang nhân bản…" else "Nhân bản", fontSize = 11.sp) }
                }
            }
        }
    }

    pendingRenameInstalled?.let { item ->
        var newName by remember(item.versionId) { mutableStateOf(item.versionId) }
        val trimmedName = newName.trim()
        val nameError: String? = when {
            trimmedName == item.versionId ->
                "Tên mới đang trùng tên cũ. Hãy nhập một tên khác."
            else -> AppFileManager.installedVersionIdError(trimmedName)
                ?: if (installedVersions.any { it.versionId == trimmedName }) {
                    "Đã có thư mục phiên bản “$trimmedName” trong versions/."
                } else {
                    null
                }
        }
        AlertDialog(
            onDismissRequest = { pendingRenameInstalled = null },
            title = { Text("Đổi tên phiên bản “${item.versionId}”?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text(
                        "Thư mục versions/${item.versionId}/ và file ${item.versionId}.jar/${item.versionId}.json bên trong " +
                            "sẽ đổi theo tên mới; các file còn lại giữ nguyên. Hồ sơ khác đang dùng bản vanilla này sẽ tự trỏ sang tên mới.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Tên phiên bản mới") },
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = {
                            if (nameError != null) {
                                Text(nameError, color = MaterialTheme.colorScheme.error)
                            } else {
                                Text("Không chứa \"/\", \"\\\" hay \"..\"; thư mục đích chưa tồn tại.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (controller.renameInstalledVersion(item.versionId, newName)) {
                            pendingRenameInstalled = null
                            installedRefreshTick++
                        }
                    },
                    enabled = nameError == null
                ) { Text("Đổi tên") }
            },
            dismissButton = { TextButton(onClick = { pendingRenameInstalled = null }) { Text("Huỷ") } }
        )
    }

    pendingBlockedRenameInstalled?.let { item ->
        val isCurrent = item.versionId == settings.selectedVersion || item.versionId == selectedProfileVersion
        val pinningProfile = controller.installedVersionPinningProfile(item.versionId)
        AlertDialog(
            onDismissRequest = { pendingBlockedRenameInstalled = null },
            title = { Text("Chưa đổi tên được “${item.versionId}”") },
            text = {
                Text(
                    when {
                        isCurrent ->
                            "Hồ sơ đang chọn đang dùng phiên bản này (selectedVersion hiện tại) nên không đổi tên được lúc này. " +
                                "Hãy chọn bản khác ở mục Version Java đã cài phía trên trước rồi mới đổi tên."
                        pinningProfile != null ->
                            "Hồ sơ “$pinningProfile” đang ghim loader này. " +
                                "Hãy bỏ ghim/đổi hồ sơ đó trước rồi mới đổi tên."
                        else ->
                            "Phiên bản này đang được giữ nên chưa đổi tên được."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { pendingBlockedRenameInstalled = null }) { Text("Đã hiểu") }
            },
            dismissButton = { TextButton(onClick = { pendingBlockedRenameInstalled = null }) { Text("Huỷ") } }
        )
    }

    pendingCopyInstalled?.let { item ->
        var newName by remember(item.versionId) { mutableStateOf("${item.versionId}-copy") }
        val trimmedName = newName.trim()
        val nameError: String? = when {
            trimmedName == item.versionId ->
                "Tên mới đang trùng tên nguồn. Hãy nhập một tên khác."
            else -> AppFileManager.installedVersionIdError(trimmedName)
                ?: if (installedVersions.any { it.versionId == trimmedName }) {
                    "Đã có thư mục phiên bản “$trimmedName” trong versions/."
                } else {
                    null
                }
        }
        AlertDialog(
            onDismissRequest = { pendingCopyInstalled = null },
            title = { Text("Nhân bản phiên bản “${item.versionId}”?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text(
                        "Toàn bộ thư mục versions/${item.versionId}/ (${formatBytes(item.sizeBytes)}) sẽ được chép sang tên mới trên luồng nền " +
                            "(bỏ qua file .part tải dở); file ${item.versionId}.jar/.json đi kèm theo tên mới. Thư mục lớn có thể chép một lúc lâu.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Tên phiên bản nhân bản") },
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = {
                            if (nameError != null) {
                                Text(nameError, color = MaterialTheme.colorScheme.error)
                            } else {
                                Text("Không chứa \"/\", \"\\\" hay \"..\"; thư mục đích chưa tồn tại.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.copyInstalledVersion(item.versionId, newName)
                        pendingCopyInstalled = null
                    },
                    enabled = nameError == null && controller.copyingInstalledVersionId == null
                ) { Text("Nhân bản") }
            },
            dismissButton = { TextButton(onClick = { pendingCopyInstalled = null }) { Text("Huỷ") } }
        )
    }

    pendingDeleteInstalled?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteInstalled = null },
            title = { Text("Xoá phiên bản “${item.versionId}”?") },
            text = {
                Text(
                    "Thư mục versions/${item.versionId}/ (${formatBytes(item.sizeBytes)}) sẽ bị xoá hẳn, " +
                        "giải phóng khoảng ${formatBytes(item.sizeBytes)}. Libraries/assets dùng chung, " +
                        "file trong mods/ và saves/ không bị xoá. Hành động này không hoàn tác được; " +
                        "muốn dùng lại phải tải lại."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteInstalled = null
                    controller.deleteInstalledVersion(item.versionId)
                    installedRefreshTick++
                }) { Text("Xoá hẳn") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteInstalled = null }) { Text("Huỷ") } }
        )
    }

    pendingBlockedInstalled?.let { item ->
        val isCurrent = item.versionId == settings.selectedVersion || item.versionId == selectedProfileVersion
        val pinningProfile = controller.installedVersionPinningProfile(item.versionId)
        AlertDialog(
            onDismissRequest = { pendingBlockedInstalled = null },
            title = { Text("Chưa xoá được “${item.versionId}”") },
            text = {
                Text(
                    when {
                        isCurrent ->
                            "Hồ sơ đang chọn đang dùng phiên bản này (selectedVersion hiện tại). " +
                                "Hãy chọn bản khác ở mục Version Java đã cài phía trên trước rồi mới xoá."
                        pinningProfile != null ->
                            "Hồ sơ “$pinningProfile” đang ghim loader này. " +
                                "Hãy bỏ ghim/đổi hồ sơ đó trước rồi mới xoá."
                        else ->
                            "Phiên bản này đang được giữ nên chưa xoá được."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { pendingBlockedInstalled = null }) { Text("Đã hiểu") }
            },
            dismissButton = { TextButton(onClick = { pendingBlockedInstalled = null }) { Text("Huỷ") } }
        )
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
        var isolated by remember(p.name) { mutableStateOf(p.isolated) }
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
                    IsolatedProfileRow(checked = isolated, onCheckedChange = { isolated = it })
                    Text(
                        "Tắt cách ly không xoá thư mục instance đã có trên đĩa; bật lại đúng hồ sơ này sẽ dùng lại thư mục đó. " +
                            "Dữ liệu ở thư mục gốc của app giữ nguyên cả khi bật lẫn tắt.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Lưu xong, JVM args và server này được truyền xuống game mỗi lần chơi bằng hồ sơ này.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    controller.updateProfileDetail(p, jvmArgs, serverAddress, isolated)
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
        var isolated by remember { mutableStateOf(false) }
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
                    IsolatedProfileRow(checked = isolated, onCheckedChange = { isolated = it })
                    Text(
                        "Hồ sơ mới sẽ dùng RAM (${formatRamGB(settings.ramGB)}), renderer (${settings.renderer}) và hình nền hiện tại. Đổi sau trong Cài đặt rồi bấm “Lưu cấu hình vào hồ sơ”.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = controller.createProfile(name, version, loader, loaderVersion, isolated)
                    controller.selectProfile(p)
                    controller.toast("Đã tạo & dùng hồ sơ ${p.name}")
                    showCreate = false
                }) { Text("Tạo và dùng ngay") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Huỷ") } }
        )
    }
}
