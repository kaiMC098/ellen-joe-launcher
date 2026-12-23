package com.israadev.nuxlauncher.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.contenttools.ContentFiles
import com.israadev.nuxlauncher.core.contenttools.SchematicEntry
import com.israadev.nuxlauncher.core.contenttools.SchematicLibrary
import com.israadev.nuxlauncher.core.contenttools.SchematicResult
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.theme.AmberUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Alat Schematic untuk satu instance: impor `.schem`/`.litematic`/`.schematic` ke folder
 * `schematics/`, lihat ukuran, ganti nama, bagikan, dan hapus. Semua operasi berkas ada di
 * [SchematicLibrary] (murni, teruji); layar ini hanya memilih berkas dan menampilkan hasil.
 */
@Composable
internal fun SchematicsTool(instance: Instance, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dir = remember(instance.id, instance.dirName) {
        File(InstanceManager.getInstanceGameDir(context, instance), SchematicLibrary.DIR_NAME)
    }

    var entries by remember { mutableStateOf<List<SchematicEntry>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var renameTarget by remember { mutableStateOf<SchematicEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<SchematicEntry?>(null) }

    LaunchedEffect(dir, refresh) {
        entries = null
        error = null
        try {
            entries = withContext(Dispatchers.IO) { SchematicLibrary.list(dir) }
        } catch (e: Exception) {
            error = e.message ?: "Gagal membaca folder schematic."
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            busyText = "Mengimpor ${uris.size} berkas..."
            val failures = mutableListOf<String>()
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    val name = queryDisplayName(context, uri) ?: "schematic.schem"
                    try {
                        val stream = context.contentResolver.openInputStream(uri)
                        if (stream == null) {
                            failures += "$name: tidak bisa dibaca"
                        } else {
                            stream.use { input ->
                                val result = SchematicLibrary.importStream(dir, input, name)
                                if (result is SchematicResult.Failed) failures += "$name: ${result.message}"
                            }
                        }
                    } catch (e: Exception) {
                        failures += "$name: ${e.message ?: "gagal diimpor"}"
                    }
                }
            }
            busyText = null
            if (failures.isEmpty()) {
                Toast.makeText(context, "${uris.size} schematic diimpor.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, failures.first(), Toast.LENGTH_LONG).show()
            }
            refresh++
        }
    }

    val launchImport: () -> Unit = { importer.launch(arrayOf("*/*")) }

    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Schematic",
                color = AmberUi.Text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            ToolIconButton(Icons.Outlined.Refresh, "Muat ulang", { refresh++ }, enabled = busyText == null)
            ToolIconButton(Icons.Outlined.Add, "Impor schematic", launchImport, enabled = busyText == null)
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = dir.absolutePath,
            color = AmberUi.TextDim,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        if (busyText != null) {
            ToolBusy(busyText!!)
            Spacer(Modifier.height(8.dp))
        }
        val list = entries
        when {
            error != null -> ToolMessage(
                icon = Icons.Outlined.ErrorOutline,
                title = "Gagal memuat schematic",
                subtitle = error!!,
                modifier = Modifier.fillMaxSize(),
                action = {
                    AmberButton(text = "Coba lagi", onClick = { refresh++ })
                }
            )

            list == null -> ToolLoading(modifier = Modifier.fillMaxSize())

            list.isEmpty() -> ToolMessage(
                icon = Icons.Outlined.Inbox,
                title = "Belum ada schematic",
                subtitle = "Impor berkas .schem, .litematic, atau .schematic dari perangkat.",
                modifier = Modifier.fillMaxSize(),
                action = {
                    AmberButton(text = "Impor", onClick = launchImport, icon = null)
                }
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(list, key = { it.name }) { entry ->
                    ToolListRow(
                        icon = Icons.Outlined.Description,
                        title = entry.name,
                        subtitle = "${ContentFiles.formatSize(entry.sizeBytes)} · ${formatTimestamp(entry.lastModified)}"
                    ) {
                        ToolIconButton(Icons.Outlined.Edit, "Ganti nama", { renameTarget = entry })
                        Spacer(Modifier.width(6.dp))
                        ToolIconButton(Icons.Outlined.Share, "Bagikan", {
                            val file = SchematicLibrary.shareFile(dir, entry.name)
                            if (file == null) {
                                Toast.makeText(context, "Berkas tidak ditemukan.", Toast.LENGTH_SHORT).show()
                            } else {
                                shareFile(context, file)?.let {
                                    Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                                }
                            }
                        })
                        Spacer(Modifier.width(6.dp))
                        ToolIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            description = "Hapus",
                            onClick = { deleteTarget = entry },
                            tint = AmberUi.Danger
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        ToolNameDialog(
            title = "Ganti nama schematic",
            initial = target.name,
            placeholder = "Nama berkas (.schem)",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) { SchematicLibrary.rename(dir, target.name, newName) }
                    if (result is SchematicResult.Failed) {
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                    refresh++
                }
            }
        )
    }

    deleteTarget?.let { target ->
        ToolConfirmDialog(
            title = "Hapus schematic?",
            message = "\"${target.name}\" akan dihapus dari instance ini. Tindakan ini tidak bisa dibatalkan.",
            confirmLabel = "Hapus",
            danger = true,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) { SchematicLibrary.delete(dir, target.name) }
                    if (result is SchematicResult.Failed) {
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                    refresh++
                }
            }
        )
    }
}
