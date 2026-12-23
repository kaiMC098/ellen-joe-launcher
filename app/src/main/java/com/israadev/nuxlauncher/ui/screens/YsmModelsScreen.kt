package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.contenttools.ContentFiles
import com.israadev.nuxlauncher.core.contenttools.YsmDuplicatePolicy
import com.israadev.nuxlauncher.core.contenttools.YsmImportResult
import com.israadev.nuxlauncher.core.contenttools.YsmModelEntry
import com.israadev.nuxlauncher.core.contenttools.YsmModelLibrary
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.utils.SafePaths
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Alat Model YSM untuk satu instance: impor arsip/folder Yes Steve Model ke
 * `config/yes_steve_model/custom/`, lihat daftar, dan hapus.
 *
 * Ekstraksi, zip-slip, dan kebijakan nama duplikat ada di [YsmModelLibrary] (murni, teruji).
 * Layar ini menyalin dulu isi Uri pemilih berkas ke folder sementara dengan batas ukuran,
 * lalu menyerahkan folder itu ke pustaka.
 */
@Composable
internal fun YsmModelsTool(instance: Instance, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customDir = remember(instance.id, instance.dirName) {
        File(InstanceManager.getInstanceGameDir(context, instance), YsmModelLibrary.DIR_RELATIVE)
    }

    var entries by remember { mutableStateOf<List<YsmModelEntry>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var deleteTarget by remember { mutableStateOf<YsmModelEntry?>(null) }
    var policyName by rememberSaveable { mutableStateOf(YsmDuplicatePolicy.RENAME.name) }
    val policy = YsmDuplicatePolicy.valueOf(policyName)

    LaunchedEffect(customDir, refresh) {
        entries = null
        error = null
        try {
            entries = withContext(Dispatchers.IO) { YsmModelLibrary.list(customDir) }
        } catch (e: Exception) {
            error = e.message ?: "Gagal membaca folder model."
        }
    }

    fun report(result: YsmImportResult) {
        when (result) {
            is YsmImportResult.Failed -> Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
            is YsmImportResult.Done -> {
                val parts = buildList {
                    if (result.imported.isNotEmpty()) add("${result.imported.size} model diimpor")
                    if (result.reused.isNotEmpty()) add("${result.reused.size} sudah ada")
                    if (result.failed.isNotEmpty()) add("${result.failed.size} gagal")
                }
                Toast.makeText(context, parts.joinToString(", ").ifEmpty { "Tidak ada model baru." }, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val archivePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyText = "Mengimpor arsip model..."
            val result = withContext(Dispatchers.IO) {
                val display = queryDisplayName(context, uri) ?: "model.zip"
                val temp = File(context.cacheDir, "ysm-import-${System.currentTimeMillis()}.zip")
                try {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: return@withContext YsmImportResult.Failed("Arsip tidak bisa dibaca.")
                    val copied = stream.use { input ->
                        ContentFiles.copyCapped(input, temp, YsmModelLibrary.MAX_ARCHIVE_BYTES)
                    }
                    when {
                        copied == null -> YsmImportResult.Failed(YsmModelLibrary.MSG_ARCHIVE_TOO_BIG)
                        copied <= 0L -> YsmImportResult.Failed(YsmModelLibrary.MSG_EMPTY)
                        else -> YsmModelLibrary.importArchive(
                            customDir,
                            temp,
                            fallbackName = display.substringBeforeLast('.').ifBlank { "Model" },
                            policy = policy
                        )
                    }
                } catch (e: Exception) {
                    YsmImportResult.Failed(e.message ?: YsmModelLibrary.MSG_FAILED)
                } finally {
                    temp.delete()
                }
            }
            busyText = null
            report(result)
            refresh++
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busyText = "Menyalin folder model..."
            val result = withContext(Dispatchers.IO) {
                val temp = File(context.cacheDir, "ysm-folder-${System.currentTimeMillis()}")
                try {
                    temp.mkdirs()
                    if (!copyDocumentTree(context, uri, temp)) {
                        YsmImportResult.Failed("Folder tidak bisa dibaca atau terlalu besar.")
                    } else {
                        YsmModelLibrary.importFolder(customDir, temp, policy)
                    }
                } catch (e: Exception) {
                    YsmImportResult.Failed(e.message ?: YsmModelLibrary.MSG_FAILED)
                } finally {
                    temp.deleteRecursively()
                }
            }
            busyText = null
            report(result)
            refresh++
        }
    }

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Model YSM",
                color = AmberUi.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            ToolIconButton(Icons.Outlined.Refresh, "Muat ulang", { refresh++ }, enabled = busyText == null)
            ToolIconButton(
                Icons.Outlined.Archive,
                "Impor arsip",
                { archivePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                enabled = busyText == null
            )
            ToolIconButton(
                Icons.Outlined.FolderOpen,
                "Impor folder",
                { folderPicker.launch(null) },
                enabled = busyText == null
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = customDir.absolutePath,
            color = AmberUi.TextDim,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Bila nama sama:", color = AmberUi.TextDim, fontSize = 12.sp)
            AmberChoicePill(
                text = "Ganti nama",
                selected = policy == YsmDuplicatePolicy.RENAME,
                onClick = { policyName = YsmDuplicatePolicy.RENAME.name }
            )
            AmberChoicePill(
                text = "Pakai yang ada",
                selected = policy == YsmDuplicatePolicy.REUSE,
                onClick = { policyName = YsmDuplicatePolicy.REUSE.name }
            )
        }
        Spacer(Modifier.height(8.dp))
        if (busyText != null) {
            ToolBusy(busyText!!)
            Spacer(Modifier.height(8.dp))
        }
        val list = entries
        when {
            error != null -> ToolMessage(
                icon = Icons.Outlined.ErrorOutline,
                title = "Gagal memuat model",
                subtitle = error!!,
                modifier = Modifier.fillMaxSize(),
                action = { AmberButton(text = "Coba lagi", onClick = { refresh++ }) }
            )

            list == null -> ToolLoading(modifier = Modifier.fillMaxSize())

            list.isEmpty() -> ToolMessage(
                icon = Icons.Outlined.Inbox,
                title = "Belum ada model YSM",
                subtitle = "Impor arsip .zip atau folder model Yes Steve Model dari perangkat.",
                modifier = Modifier.fillMaxSize(),
                action = {
                    AmberButton(
                        text = "Impor arsip",
                        onClick = { archivePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
                    )
                }
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(list, key = { it.name }) { entry ->
                    ToolListRow(
                        icon = Icons.Outlined.Person,
                        title = entry.name,
                        subtitle = "${entry.fileCount} berkas · ${ContentFiles.formatSize(entry.sizeBytes)}" +
                            if (entry.hasManifest) "" else " · ysm.json tidak ditemukan",
                        warn = !entry.hasManifest
                    ) {
                        ToolIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            description = "Hapus model",
                            onClick = { deleteTarget = entry },
                            tint = AmberUi.Danger
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ToolConfirmDialog(
            title = "Hapus model YSM?",
            message = "\"${target.name}\" beserta semua tekstur dan animasinya akan dihapus. Tindakan ini tidak bisa dibatalkan.",
            confirmLabel = "Hapus",
            danger = true,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { YsmModelLibrary.delete(customDir, target.name) }
                    if (!ok) Toast.makeText(context, "Model gagal dihapus.", Toast.LENGTH_LONG).show()
                    refresh++
                }
            }
        )
    }
}

/**
 * Menyalin pohon dokumen SAF (folder yang dipilih lewat OpenDocumentTree) ke [target].
 * Nama tiap dokumen dibersihkan dengan [SafePaths.fileName] dan ukurannya dibatasi supaya folder
 * raksasa tidak memenuhi penyimpanan sementara.
 */
private fun copyDocumentTree(context: Context, treeUri: Uri, target: File): Boolean {
    val resolver = context.contentResolver
    val rootId = try {
        DocumentsContract.getTreeDocumentId(treeUri)
    } catch (_: Exception) {
        return false
    }
    val rootUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootId)
    var total = 0L
    var entries = 0

    fun copyDir(uri: Uri, dir: File, depth: Int): Boolean {
        if (depth > MAX_TREE_DEPTH) return false
        val childrenUri = try {
            DocumentsContract.buildChildDocumentsUriUsingTree(uri, DocumentsContract.getDocumentId(uri))
        } catch (_: Exception) {
            return false
        }
        val cursor = resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null, null, null
        ) ?: return false
        cursor.use { c ->
            while (c.moveToNext()) {
                if (++entries > YsmModelLibrary.MAX_ENTRIES) return false
                val docId = c.getString(0)
                val name = SafePaths.fileName(c.getString(1))
                val mime = c.getString(2)
                val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val sub = File(dir, name)
                    if (!sub.mkdirs()) return false
                    if (!copyDir(childUri, sub, depth + 1)) return false
                } else {
                    val remaining = YsmModelLibrary.MAX_EXTRACT_BYTES - total
                    if (remaining <= 0L) return false
                    val input = resolver.openInputStream(childUri) ?: return false
                    val copied = input.use { ContentFiles.copyCapped(it, File(dir, name), remaining) } ?: return false
                    total += copied
                }
            }
        }
        return true
    }

    if (!target.isDirectory && !target.mkdirs()) return false
    return copyDir(rootUri, target, 0)
}

private const val MAX_TREE_DEPTH = 16
