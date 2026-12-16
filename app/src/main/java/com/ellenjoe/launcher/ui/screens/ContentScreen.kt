@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ellenjoe.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.DownloadedContentItem
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.formatCount
import com.ellenjoe.launcher.ui.AppController
import com.ellenjoe.launcher.ui.components.PinkButton
import com.ellenjoe.launcher.ui.components.TagChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val GAME_VERSIONS = listOf("", "1.21.4", "1.21.1", "1.20.1", "1.19.4")
private val LOADERS = listOf("fabric", "forge", "quilt", "neoforge")

/** Hai chế độ của màn Tải nội dung: tìm trên Modrinth, hoặc quản lý file đã tải trên máy. */
private enum class ContentViewMode { EXPLORE, DOWNLOADED }

@Composable
fun ContentScreen(controller: AppController) {
    var tab by remember { mutableStateOf(ContentTab.MOD) }
    var query by remember { mutableStateOf("") }
    var gameVersion by remember { mutableStateOf(controller.settings.selectedVersion) }
    var loader by remember { mutableStateOf("fabric") }
    var sortIndex by remember { mutableStateOf("relevance") }
    // Phase 13: nguồn tìm kiếm — mặc định Modrinth như trước; ô nhập key
    // CurseForge chỉ là chuỗi tạm trong màn này, key thật nằm ở settings.
    var contentSource by remember { mutableStateOf("modrinth") }
    var curseForgeKeyInput by remember { mutableStateOf("") }
    var showChangeCurseForgeKey by remember { mutableStateOf(false) }
    val downloadsSnapshot = controller.downloads.toList()
    val downloadedNames = remember(tab, downloadsSnapshot.size, downloadsSnapshot.count { it.progress >= 1f }) {
        controller.downloadedFileNames(tab)
    }
    // Phase 9: chế độ "Đã tải trên máy" — liệt kê file thật bằng hàm thuần
    // của AppFileManager. Danh sách tính lại khi bấm Làm mới (refreshTick),
    // khi bật/tắt/xoá xong (cũng tăng tick) và khi có lượt tải hoàn tất mới
    // (doneDownloadCount) để file vừa tải xong xuất hiện ngay.
    var viewMode by remember { mutableStateOf(ContentViewMode.EXPLORE) }
    var downloadedKind by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var pendingDeleteDownloaded by remember { mutableStateOf<DownloadedContentItem?>(null) }
    val appContext = LocalContext.current.applicationContext
    val doneDownloadCount = downloadsSnapshot.count { it.progress >= 1f && it.status != "Đang tải" }
    val downloadedItems by produceState(
        initialValue = emptyList<DownloadedContentItem>(),
        key1 = refreshTick,
        key2 = doneDownloadCount,
        key3 = downloadsSnapshot.size
    ) {
        value = withContext(Dispatchers.IO) {
            AppFileManager.listDownloadedContent(appContext.filesDir)
        }
    }

    LaunchedEffect(Unit) {
        controller.searchContent(tab, query, gameVersion, sortIndex, contentSource)
    }

    // Phase 9: chuyển Khám phá (Modrinth) <-> Đã tải trên máy (file thật).
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(
            selected = viewMode == ContentViewMode.EXPLORE,
            onClick = { viewMode = ContentViewMode.EXPLORE },
            label = { Text("🔎 Khám phá", fontSize = 12.sp) }
        )
        FilterChip(
            selected = viewMode == ContentViewMode.DOWNLOADED,
            onClick = { viewMode = ContentViewMode.DOWNLOADED },
            label = { Text("📂 Đã tải trên máy", fontSize = 12.sp) }
        )
    }
    Spacer(Modifier.height(10.dp))

    if (viewMode == ContentViewMode.DOWNLOADED) {
        val filteredDownloaded = downloadedItems.filter {
            downloadedKind == null || it.folderKey == downloadedKind
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
        ) {
            Text("Loại:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            FilterChip(
                selected = downloadedKind == null,
                onClick = { downloadedKind = null },
                label = { Text("Tất cả · ${downloadedItems.size}", fontSize = 11.sp) }
            )
            listOf("mods" to "Mod", "resourcepacks" to "Resource pack", "shaderpacks" to "Shader")
                .forEach { (key, label) ->
                    val count = downloadedItems.count { it.folderKey == key }
                    FilterChip(
                        selected = downloadedKind == key,
                        onClick = { downloadedKind = key },
                        label = { Text("$label · $count", fontSize = 11.sp) }
                    )
                }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                "File thật trong thư mục của app — tải xong ở tab Khám phá là thấy ngay tại đây.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { refreshTick++ }) { Text("↻ Làm mới") }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Bật/tắt chỉ đổi đuôi file thành .disabled — game bỏ qua file đang tắt. Xoá là xoá hẳn khỏi máy.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        if (filteredDownloaded.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    if (downloadedItems.isEmpty()) {
                        "Chưa có nội dung nào trong máy. Sang tab 🔎 Khám phá, tải một mod/resource pack/shader rồi quay lại đây để bật/tắt và xoá."
                    } else {
                        "Không có file nào thuộc loại đang chọn."
                    },
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            filteredDownloaded.chunked(2).forEach { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    rowItems.forEach { item ->
                        DownloadedContentCard(
                            item = item,
                            modifier = Modifier.weight(1f),
                            onToggle = {
                                val target = AppFileManager.toggleDownloaded(item.file)
                                if (target != null) {
                                    val nowEnabled = AppFileManager.isDownloadedEnabled(target)
                                    refreshTick++
                                    controller.toast(
                                        "Đã ${if (nowEnabled) "bật" else "tắt"} ${item.displayName}"
                                    )
                                    controller.log(
                                        "Đã ${if (nowEnabled) "bật" else "tắt"} nội dung " +
                                            "${item.folderKey}/${target.name}"
                                    )
                                } else {
                                    controller.toast(
                                        "Không đổi được trạng thái ${item.displayName} " +
                                            "(file ở trạng thái kia có thể đã tồn tại)"
                                    )
                                }
                            },
                            onDeleteRequest = { pendingDeleteDownloaded = item }
                        )
                    }
                    repeat(2 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        pendingDeleteDownloaded?.let { item ->
            AlertDialog(
                onDismissRequest = { pendingDeleteDownloaded = null },
                title = { Text("Xoá “${item.displayName}”?") },
                text = {
                    Text(
                        "File ${item.folderKey}/${item.file.name} (${formatBytes(item.sizeBytes)}) sẽ bị xoá hẳn khỏi máy. " +
                            "Hành động này không hoàn tác được; muốn dùng lại phải tải lại từ tab Khám phá."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val ok = AppFileManager.deleteDownloaded(item.file)
                        pendingDeleteDownloaded = null
                        refreshTick++
                        if (ok) {
                            controller.toast("Đã xoá ${item.displayName}")
                            controller.log("Đã xoá file nội dung ${item.folderKey}/${item.file.name}")
                        } else {
                            controller.toast("Xoá không được ${item.displayName}")
                        }
                    }) { Text("Xoá hẳn") }
                },
                dismissButton = { TextButton(onClick = { pendingDeleteDownloaded = null }) { Text("Huỷ") } }
            )
        }
    } else {
    // Hàng tìm kiếm + lọc
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Tìm ${tab.label.lowercase()}…") },
            singleLine = true,
            modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { controller.searchContent(tab, query, gameVersion, sortIndex, contentSource) })
        )
        PinkButton("Tìm", onClick = { controller.searchContent(tab, query, gameVersion, sortIndex, contentSource) })
    }
    Spacer(Modifier.height(10.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        ContentTab.entries.forEach { t ->
            FilterChip(
                selected = tab == t,
                onClick = {
                    tab = t
                    controller.searchContent(t, query, gameVersion, sortIndex, contentSource)
                },
                label = { Text(t.label, fontSize = 11.sp) }
            )
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Text("Game:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        GAME_VERSIONS.forEach { v ->
            FilterChip(
                selected = gameVersion == v,
                onClick = {
                    gameVersion = v
                    controller.searchContent(tab, query, v, sortIndex, contentSource)
                },
                label = { Text(if (v.isBlank()) "Mọi bản" else v, fontSize = 11.sp) }
            )
        }
        if (tab == ContentTab.MOD) {
            Spacer(Modifier.width(6.dp))
            Text("Loader:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            LOADERS.forEach { l ->
                FilterChip(selected = loader == l, onClick = { loader = l }, label = { Text(l, fontSize = 11.sp) })
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    // Phase 13: chọn nguồn ngay cạnh hàng Sắp xếp; đổi nguồn tìm lại ngay.
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Nguồn:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        FilterChip(
            selected = contentSource == "modrinth",
            onClick = {
                if (contentSource != "modrinth") {
                    contentSource = "modrinth"
                    showChangeCurseForgeKey = false
                    controller.searchContent(tab, query, gameVersion, sortIndex, "modrinth")
                }
            },
            label = { Text("Modrinth", fontSize = 11.sp) }
        )
        FilterChip(
            selected = contentSource == "curseforge",
            onClick = {
                if (contentSource != "curseforge") {
                    contentSource = "curseforge"
                    controller.searchContent(tab, query, gameVersion, sortIndex, "curseforge")
                }
            },
            label = { Text("CurseForge", fontSize = 11.sp) }
        )
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("Sắp xếp:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        listOf("relevance" to "Liên quan", "downloads" to "Nhiều lượt tải", "newest" to "Mới nhất").forEach { (idx, label) ->
            FilterChip(
                selected = sortIndex == idx,
                onClick = {
                    sortIndex = idx
                    controller.searchContent(tab, query, gameVersion, idx, contentSource)
                },
                label = { Text(label, fontSize = 11.sp) }
            )
        }
    }

    // Phase 13: thẻ key CurseForge — chưa có key thì mời nhập, đã có key
    // thì chỉ hiện nguồn đang dùng + nút Đổi key. Key không ghi vào log.
    if (contentSource == "curseforge") {
        Spacer(Modifier.height(8.dp))
        if (controller.settings.curseForgeApiKey.isBlank() || showChangeCurseForgeKey) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("CurseForge cần API key riêng của bạn", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Lấy key tại console.curseforge.com, chỉ lưu trên máy này.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = curseForgeKeyInput,
                            onValueChange = { curseForgeKeyInput = it },
                            label = { Text("CurseForge API key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                val key = curseForgeKeyInput.trim()
                                if (key.isBlank()) {
                                    controller.toast("Hãy dán CurseForge API key trước khi lưu")
                                } else {
                                    controller.updateSettings { curseForgeApiKey = key }
                                    curseForgeKeyInput = ""
                                    showChangeCurseForgeKey = false
                                    controller.toast("Đã lưu CurseForge API key trên máy này")
                                    controller.searchContent(tab, query, gameVersion, sortIndex, "curseforge")
                                }
                            })
                        )
                        PinkButton("Lưu key", onClick = {
                            val key = curseForgeKeyInput.trim()
                            if (key.isBlank()) {
                                controller.toast("Hãy dán CurseForge API key trước khi lưu")
                            } else {
                                controller.updateSettings { curseForgeApiKey = key }
                                curseForgeKeyInput = ""
                                showChangeCurseForgeKey = false
                                controller.toast("Đã lưu CurseForge API key trên máy này")
                                controller.searchContent(tab, query, gameVersion, sortIndex, "curseforge")
                            }
                        })
                    }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Đang dùng nguồn CurseForge",
                    fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = {
                    curseForgeKeyInput = ""
                    showChangeCurseForgeKey = true
                }) { Text("Đổi key") }
            }
        }
    }

    if (tab == ContentTab.MOD) {
        Text("Loader chỉ áp dụng khi bấm Tải (Modrinth lọc theo phiên bản game khi tìm).", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
    }
    Spacer(Modifier.height(8.dp))
    Text(tab.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (controller.contentError.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFF3D2F08)) {
            Text(controller.contentError, fontSize = 12.sp, color = Color(0xFFFFD96B), modifier = Modifier.padding(10.dp))
        }
    }
    Spacer(Modifier.height(12.dp))

    if (controller.contentLoading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(if (contentSource == "curseforge") "Đang tìm trên CurseForge…" else "Đang tìm trên Modrinth…")
        }
        Spacer(Modifier.height(12.dp))
    }

    if (controller.contentItems.isEmpty() && !controller.contentLoading) {
        Text("Không có kết quả. Thử đổi phiên bản game hoặc xoá từ khoá tìm kiếm.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    controller.contentItems.chunked(3).forEach { rowItems ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            rowItems.forEach { item ->
                ContentCard(
                    controller = controller,
                    title = item.title,
                    desc = item.description,
                    downloads = item.downloads,
                    source = item.source,
                    downloaded = downloadedNames.any { it.contains(item.slug.lowercase().replace("-", "").replace("_", "")) },
                    iconUrl = item.iconUrl,
                    modifier = Modifier.weight(1f),
                    onDownload = { controller.downloadContent(item, tab, gameVersion, loader) }
                )
            }
            repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    } // else của viewMode: nhánh Khám phá ở trên giữ nguyên như trước Phase 9
}

/** Thẻ một file đã tải thật trong máy (Phase 9) — phong cách Ellen Cockpit, khác danh sách của Zalith. */
@Composable
private fun DownloadedContentCard(
    item: DownloadedContentItem,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val (emoji, c1, c2) = when (item.folderKey) {
        "mods" -> Triple("🧩", Color(0xFFFF3B6B), Color(0xFF2B111C))
        "resourcepacks" -> Triple("🎨", Color(0xFF54C8FF), Color(0xFF0F2B3D))
        else -> Triple("✨", Color(0xFFC99AFF), Color(0xFF2A144D))
    }
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier.fillMaxWidth().height(56.dp)
                    .background(Brush.linearGradient(listOf(c1, c2)), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(Modifier.height(9.dp))
            Text(
                item.displayName,
                fontWeight = FontWeight.Bold, fontSize = 13.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 34.dp)
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TagChip(item.kindLabel, Color(0x331F5A86))
                if (item.enabled) {
                    TagChip("Đang bật", Color(0xCC3F9C26))
                } else {
                    TagChip("Đang tắt", Color(0xFF8A6D1F))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${item.folderKey}/ • ${formatBytes(item.sizeBytes)}",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PinkButton(
                    if (item.enabled) "Tắt" else "Bật",
                    onClick = onToggle,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onDeleteRequest,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Xoá") }
            }
        }
    }
}

@Composable
private fun ContentCard(
    controller: AppController,
    title: String,
    desc: String,
    downloads: Long,
    source: String,
    downloaded: Boolean = false,
    iconUrl: String? = null,
    modifier: Modifier = Modifier,
    onDownload: () -> Unit
) {
    val hueColors = listOf(
        Color(0xFFFF3B6B) to Color(0xFF2B111C),
        Color(0xFF54C8FF) to Color(0xFF0F2B3D),
        Color(0xFFFFCA3A) to Color(0xFF3D2F08),
        Color(0xFF67D63F) to Color(0xFF173D10),
        Color(0xFFC99AFF) to Color(0xFF2A144D)
    )
    val (c1, c2) = hueColors[(title.hashCode() and 0x7fffffff) % hueColors.size]
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier.fillMaxWidth().height(64.dp)
                    .background(Brush.linearGradient(listOf(c1, c2)), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                com.ellenjoe.launcher.ui.components.AsyncModIcon(
                    url = iconUrl,
                    letter = title.take(1).uppercase(),
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(9.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                desc.ifBlank { "Chưa có mô tả." },
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 44.dp)
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TagChip("⬇ " + formatCount(downloads), Color(0x331F5A86))
                if (downloaded) TagChip("Đã có trong máy", Color(0xCC3F9C26))
                if (source != "Modrinth") TagChip(source, Color(0xFF3D2F08))
            }
            Spacer(Modifier.height(9.dp))
            PinkButton(if (downloaded) "Tải lại bản này" else "Tải xuống", onClick = onDownload, modifier = Modifier.fillMaxWidth())
        }
    }
}
