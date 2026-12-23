package com.israadev.nuxlauncher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.contenttools.ChunkCleanup
import com.israadev.nuxlauncher.core.contenttools.ChunkDeleteResult
import com.israadev.nuxlauncher.core.contenttools.ContentFiles
import com.israadev.nuxlauncher.core.contenttools.WorldBackupResult
import com.israadev.nuxlauncher.core.contenttools.WorldScan
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Alat pembersih chunk untuk satu instance: pilih world, pindai `region/`, pilih region,
 * lalu cadangkan world (wajib, .zip) dan hapus.
 *
 * Semua aturan keselamatan ada di [ChunkCleanup]: penghapusan hanya jalan setelah cadangan
 * ada, tidak lebih lama dari region, dan memuat semua region terpilih. Layar ini tidak
 * punya jalur hapus lain.
 */
@Composable
internal fun ChunkCleanupTool(instance: Instance, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savesDir = remember(instance.id, instance.dirName) {
        File(InstanceManager.getInstanceGameDir(context, instance), "saves")
    }

    var worlds by remember { mutableStateOf<List<File>?>(null) }
    var selectedWorld by remember { mutableStateOf<File?>(null) }
    var scan by remember { mutableStateOf<WorldScan?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmOpen by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(savesDir, refresh) {
        val loaded = withContext(Dispatchers.IO) { ChunkCleanup.listWorlds(savesDir) }
        worlds = loaded
        val current = selectedWorld
        if (current == null || loaded.none { it.absolutePath == current.absolutePath }) {
            selectedWorld = loaded.firstOrNull()
        }
    }

    LaunchedEffect(selectedWorld, refresh) {
        val world = selectedWorld
        if (world == null) {
            scan = null
            selected = emptySet()
            return@LaunchedEffect
        }
        scan = null
        val loaded = withContext(Dispatchers.IO) { ChunkCleanup.scanWorld(world) }
        scan = loaded
        selected = loaded.regionNames
    }

    fun startCleanup() {
        val world = selectedWorld ?: return
        val names = selected
        confirmOpen = false
        if (InstanceManager.isBusy(context)) {
            error = "Game atau pemasangan sedang berjalan. Tutup game dulu supaya world tidak berubah saat dicadangkan."
            return
        }
        scope.launch {
            busyText = "Mencadangkan world lalu menghapus region..."
            error = null
            notice = null
            val result = withContext(Dispatchers.IO) {
                val backup = ChunkCleanup.uniqueBackupFile(
                    savesDir,
                    ChunkCleanup.backupFileName(world.name, System.currentTimeMillis())
                )
                when (val b = ChunkCleanup.backupWorld(world, backup)) {
                    is WorldBackupResult.Failed -> ChunkDeleteResult.Failed(b.message)
                    is WorldBackupResult.Done -> ChunkCleanup.deleteSelected(world, names, b.zip)
                }
            }
            busyText = null
            when (result) {
                is ChunkDeleteResult.Done -> notice =
                    "${result.deleted} region dihapus (${ContentFiles.formatSize(result.freedBytes)}). " +
                        "Cadangan: ${result.backup.name}"
                is ChunkDeleteResult.Failed -> error = result.message
            }
            refresh++
        }
    }

    Column(modifier = modifier) {
        ToolSectionHeader(
            icon = Icons.Outlined.GridOn,
            title = "Bersihkan chunk",
            subtitle = savesDir.absolutePath
        ) {
            ToolIconButton(Icons.Outlined.Refresh, "Muat ulang", { refresh++ }, enabled = busyText == null)
        }
        Spacer(Modifier.height(8.dp))

        val worldList = worlds
        when {
            worldList == null -> ToolLoading(modifier = Modifier.fillMaxSize())
            worldList.isEmpty() -> ToolMessage(
                icon = Icons.Outlined.Inbox,
                title = "Belum ada world",
                subtitle = "Jalankan game sekali supaya folder saves/<world>/region muncul.",
                modifier = Modifier.fillMaxSize()
            )
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    worldList.forEach { world ->
                        ToolChoiceChip(
                            text = world.name,
                            selected = selectedWorld?.absolutePath == world.absolutePath,
                            onClick = {
                                selectedWorld = world
                                error = null
                                notice = null
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (busyText != null) {
                    ToolBusy(busyText!!)
                    Spacer(Modifier.height(8.dp))
                }
                if (error != null) {
                    ToolBanner(
                        icon = Icons.Outlined.ErrorOutline,
                        title = "Gagal",
                        message = error!!,
                        accent = AmberUi.Danger,
                        onDismiss = { error = null }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (notice != null) {
                    ToolBanner(
                        icon = Icons.Outlined.CheckBox,
                        title = "Pembersihan selesai",
                        message = notice!!,
                        onDismiss = { notice = null }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                val current = scan
                when {
                    current == null -> ToolLoading(
                        text = "Memindai region...",
                        modifier = Modifier.fillMaxSize()
                    )

                    current.regions.isEmpty() -> ToolMessage(
                        icon = Icons.Outlined.Inbox,
                        title = "Tidak ada region",
                        subtitle = "World ini belum punya berkas .mca di folder region.",
                        modifier = Modifier.fillMaxSize()
                    )

                    else -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(14.dp)
                                        .background(Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)))
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "${current.regions.size} region · ${ContentFiles.formatSize(current.totalBytes)}",
                                    color = AmberUi.TextDim,
                                    style = NuxType.Caption,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            ToolChoiceChip(
                                text = "Pilih semua",
                                selected = selected.containsAll(current.regionNames),
                                onClick = { selected = current.regionNames }
                            )
                            Spacer(Modifier.width(7.dp))
                            ToolChoiceChip(
                                text = "Kosongkan",
                                selected = selected.isEmpty(),
                                onClick = { selected = emptySet() }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            items(current.regions, key = { it.name }) { region ->
                                val checked = region.name in selected
                                ToolListRow(
                                    icon = Icons.Outlined.GridOn,
                                    title = region.name,
                                    subtitle = ContentFiles.formatSize(region.sizeBytes)
                                ) {
                                    ToolIconButton(
                                        icon = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                        description = if (checked) "Batalkan pilihan" else "Pilih region",
                                        onClick = {
                                            selected = if (checked) selected - region.name else selected + region.name
                                        },
                                        tint = if (checked) AmberUi.AccentSoft else AmberUi.TextDim
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ToolChipShape)
                                .background(AmberUi.Danger.copy(alpha = 0.08f), ToolChipShape)
                                .border(1.dp, NuxGradients.edge(AmberUi.Danger.copy(alpha = 0.35f)), ToolChipShape)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .width(2.dp)
                                    .height(18.dp)
                                    .background(Brush.verticalGradient(listOf(AmberUi.Danger, AmberUi.Secondary)))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Cadangan .zip world dibuat otomatis sebelum menghapus. " +
                                    "Bila cadangan gagal, tidak ada region yang dihapus.",
                                color = AmberUi.TextDim,
                                style = NuxType.Caption,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        AmberButton(
                            text = "Cadangkan & hapus (${selected.size})",
                            onClick = { confirmOpen = true },
                            style = AmberButtonStyle.Danger,
                            enabled = selected.isNotEmpty() && busyText == null,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (confirmOpen) {
        val world = selectedWorld
        val current = scan
        val chosen = current?.let { ChunkCleanup.selected(it, selected) } ?: emptyList()
        val total = chosen.sumOf { it.sizeBytes }
        if (world != null && chosen.isNotEmpty()) {
            ToolConfirmDialog(
                title = "Hapus chunk dari world?",
                message = "${chosen.size} berkas region (${ContentFiles.formatSize(total)}) akan dihapus dari " +
                    "\"${world.name}\". World dicadangkan dulu ke .zip; bila cadangan gagal, tidak ada yang dihapus.",
                confirmLabel = "Cadangkan & hapus",
                danger = true,
                icon = "warning",
                onDismiss = { confirmOpen = false },
                onConfirm = { startCleanup() }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = AmberUi.Danger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Chunk yang dihapus dibuat ulang oleh game saat dimainkan lagi, tetapi isinya hilang.",
                        color = AmberUi.TextDim,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = chosen.take(8).joinToString("\n") { it.name } +
                        if (chosen.size > 8) "\n... dan ${chosen.size - 8} lainnya" else "",
                    color = AmberUi.Text,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Cadangan disimpan di: ${savesDir.absolutePath}",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
