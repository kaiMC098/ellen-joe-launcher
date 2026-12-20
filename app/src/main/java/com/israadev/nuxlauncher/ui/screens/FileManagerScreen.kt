package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLConnection
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun quickFolders(context: Context): List<Pair<String, File>> {
    val root = InstanceManager.getNuxDir(context)
    val selected = InstanceManager.selectedInstance.value
    val gameDir = selected?.let { File(InstanceManager.getInstanceDir(context, it), "minecraft") }
    val candidates = listOf(
        "Akar launcher" to root,
        "versions" to File(root, "versions"),
        "mods" to (gameDir?.resolve("mods") ?: File(root, "mods")),
        "resourcepacks" to (gameDir?.resolve("resourcepacks") ?: File(root, "resourcepacks")),
        "shaderpacks" to (gameDir?.resolve("shaderpacks") ?: File(root, "shaderpacks")),
        "saves" to (gameDir?.resolve("saves") ?: File(root, "saves")),
        "skins" to File(root, "skins"),
        "capes" to File(root, "capes"),
        "backups" to File(root, "backups")
    )
    // "Bỏ thư mục không tồn tại" (theo spec task 7).
    return candidates.filter { (_, f) -> f.exists() }
}

@Composable
fun FileManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val root = remember { InstanceManager.getNuxDir(context) }

    var currentDir by remember { mutableStateOf(root) }
    var entries by remember { mutableStateOf<List<File>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<File?>(null) }
    var showDelete by remember { mutableStateOf<File?>(null) }
    var showRename by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    fun isInsideRoot(target: File): Boolean {
        val rootPath = root.canonicalFile.path
        val targetPath = target.canonicalFile.path
        return targetPath == rootPath || targetPath.startsWith(rootPath + File.separator)
    }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = currentDir
                    if (!isInsideRoot(dir)) error("Di luar cakupan folder launcher")
                    val list = dir.listFiles()?.toList().orEmpty()
                        .sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.getDefault()) })
                    list
                }
            }
            result.onSuccess { entries = it }.onFailure { error = it.message ?: "Gagal membaca folder" }
            loading = false
        }
    }

    LaunchedEffect(currentDir) { refresh() }

    // Đảm bảo luôn ở trong thư mục launcher (an toàn).
    fun navigateTo(target: File) {
        val safe = runCatching { target.canonicalFile }.getOrNull() ?: return
        if (!isInsideRoot(safe)) {
            status = "Tidak bisa membuka di luar folder launcher"
            return
        }
        if (safe.isDirectory) {
            currentDir = safe
            selected = null
        }
    }

    fun goUp() {
        val parent = currentDir.canonicalFile.parentFile ?: return
        if (!isInsideRoot(parent) || currentDir.canonicalFile == root.canonicalFile) {
            // Đang ở gốc: quay về root (không thoát khỏi gốc launcher)
            if (currentDir.canonicalFile != root.canonicalFile) currentDir = root
            return
        }
        currentDir = parent
        selected = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101218))
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .amberPress()
                    .clip(CircleShape)
                    .amberGlass(CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = Tr.t("Kembali"), tint = Color.White)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Kelola file",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = currentDir.canonicalFile.path.removePrefix(root.canonicalFile.parentFile?.path ?: "").ifEmpty { "/" },
                    color = NuxColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (currentDir.canonicalFile != root.canonicalFile) {
                TextButton(onClick = { goUp() }) {
                    Text("Naik", color = NuxColors.Yellow)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick folders
        Text("Folder cepat", color = NuxColors.TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(6.dp))
        val quick = remember(root, currentDir) { quickFolders(context) }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(84.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(quick.chunked(3)) { rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    rowItems.forEach { (label, dir) ->
                        QuickFolderChip(
                            label = label,
                            modifier = Modifier.weight(1f),
                            onClick = { navigateTo(dir) }
                        )
                    }
                    repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Actions for selected item
        val sel = selected
        if (sel != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .amberGlass(RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sel.name,
                    color = Color.White,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ActionIcon(Icons.AutoMirrored.Outlined.OpenInNew, Tr.t("Buka eksternal")) {
                    if (sel.isDirectory) InstanceManager.openFolder(context, sel) else openFileExternal(context, sel) { status = it }
                }
                ActionIcon(Icons.Outlined.DriveFileRenameOutline, Tr.t("Ubah nama")) {
                    renameText = sel.name
                    showRename = sel
                }
                ActionIcon(Icons.Outlined.ContentCopy, Tr.t("Salin")) {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) { copyEntry(sel) }
                        status = msg
                        refresh()
                    }
                }
                ActionIcon(Icons.Outlined.DeleteOutline, Tr.t("Hapus"), tint = Color(0xFFFF8A80)) {
                    showDelete = sel
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        status?.let {
            Text(it, color = AmberUi.AccentSoft, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
        }
        error?.let {
            Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp)
            Spacer(modifier = Modifier.height(4.dp))
        }

        // File list
        if (loading) {
            Text("Memuat...", color = NuxColors.TextMuted, fontSize = 13.sp)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (entries.isEmpty()) {
                    item { Text("Folder kosong", color = NuxColors.TextMuted, fontSize = 13.sp, modifier = Modifier.padding(8.dp)) }
                }
                items(entries, key = { it.absolutePath }) { file ->
                    FileRow(
                        file = file,
                        selected = selected?.absolutePath == file.absolutePath,
                        onClick = {
                            if (file.isDirectory) {
                                navigateTo(file)
                            } else {
                                selected = if (selected?.absolutePath == file.absolutePath) null else file
                            }
                        },
                        onLongAction = { selected = file }
                    )
                }
            }
        }
    }

    // Delete confirm
    val del = showDelete
    if (del != null) {
        AlertDialog(
            onDismissRequest = { showDelete = null },
            confirmButton = {
                TextButton(onClick = {
                    val target = del
                    showDelete = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            if (!isInsideRoot(target)) return@withContext false
                            runCatching { target.deleteRecursively() }.getOrDefault(false)
                        }
                        status = if (ok) "Dihapus ${target.name}" else "Tidak bisa menghapus ${target.name}"
                        if (selected?.absolutePath == target.absolutePath) selected = null
                        refresh()
                    }
                }) { Text("Hapus", color = Color(0xFFFF8A80)) }
            },
            dismissButton = { TextButton(onClick = { showDelete = null }) { Text("Batal") } },
            title = { Text("Hapus item ini?") },
            text = { Text("“${del.name}” akan dihapus permanen. Tindakan ini tidak bisa dibatalkan.") }
        )
    }

    // Rename dialog
    val ren = showRename
    if (ren != null) {
        AlertDialog(
            onDismissRequest = { showRename = null },
            confirmButton = {
                TextButton(onClick = {
                    val target = ren
                    val newName = renameText.trim()
                    showRename = null
                    if (newName.isEmpty() || newName.contains('/') || newName.contains('\\')) {
                        status = "Nama tidak valid"
                        return@TextButton
                    }
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                if (!isInsideRoot(target)) error("Di luar cakupan folder launcher")
                                val dest = File(target.parentFile, newName)
                                if (dest.exists()) error("Nama sudah ada")
                                if (!target.renameTo(dest)) error("Gagal mengubah nama")
                                dest
                            }
                        }
                        result.onSuccess {
                            status = "Nama diubah menjadi ${it.name}"
                            if (selected?.absolutePath == target.absolutePath) selected = it
                            refresh()
                        }.onFailure { status = it.message ?: "Gagal mengubah nama" }
                    }
                }) { Text("Ubah nama") }
            },
            dismissButton = { TextButton(onClick = { showRename = null }) { Text("Batal") } },
            title = { Text("Ubah nama") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Nama baru") }
                )
            }
        )
    }
}

@Composable
private fun QuickFolderChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .amberGlass(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = NuxColors.Yellow, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun FileRow(
    file: File,
    selected: Boolean,
    onClick: () -> Unit,
    onLongAction: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.04f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (file.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description,
            contentDescription = null,
            tint = if (file.isDirectory) NuxColors.Yellow else NuxColors.TextMuted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(file.name, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = buildString {
                if (file.isFile) append(formatSize(file.length()))
                if (file.isDirectory) {
                    val count = runCatching { file.listFiles()?.size ?: 0 }.getOrDefault(0)
                    append("$count item")
                }
                val m = file.lastModified()
                if (m > 0) {
                    append(" • ")
                    append(SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(m)))
                }
            }
            Text(meta, color = NuxColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!file.isDirectory) {
            TextButton(onClick = onLongAction) {
                Text("Pilih", color = NuxColors.Yellow, fontSize = 12.sp)
            }
        } else {
            TextButton(onClick = onLongAction) {
                Text("Pilih", color = NuxColors.TextMuted, fontSize = 12.sp)
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.getDefault(), "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.getDefault(), "%.2f GB", gb)
}

private fun copyEntry(src: File): String {
    return runCatching {
        val parent = src.parentFile ?: error("Tidak ada folder induk")
        val target = uniqueCopyName(parent, src.name)
        if (src.isDirectory) {
            src.copyRecursively(target, overwrite = false)
        } else {
            src.copyTo(target, overwrite = false)
        }
        "Disalin menjadi ${target.name}"
    }.getOrElse { "Gagal menyalin: ${it.message}" }
}

private fun uniqueCopyName(parent: File, name: String): File {
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    var candidate = File(parent, "$base (copy)$ext")
    var i = 2
    while (candidate.exists()) {
        candidate = File(parent, "$base (copy $i)$ext")
        i++
    }
    return candidate
}

private fun openFileExternal(context: Context, file: File, onError: (String) -> Unit) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val mime = URLConnection.guessContentTypeFromName(file.name) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        onError("Tidak bisa membuka file: ${e.message ?: "tidak ada aplikasi yang cocok"}")
    }
}
