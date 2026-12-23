package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExtensionOff
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schema
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.ui.components.AmberAlert
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.components.AmberField
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// =============================================================================
// ALAT KONTEN: satu layar, tiga alat instance
//   Schematic  - impor/daftar/ganti nama/hapus/bagikan .schem, .litematic, .schematic
//   Model YSM  - impor/daftar/hapus model Yes Steve Model
//   Chunk      - pindai region world, cadangkan world, lalu hapus region terpilih
// =============================================================================

/** Satu alat di layar ini. [id] stabil karena disimpan di rememberSaveable. */
internal enum class ContentTool(val id: String, val label: String, val icon: ImageVector) {
    SCHEMATICS("schematics", "Schematic", Icons.Outlined.Schema),
    YSM("ysm", "Model YSM", Icons.Outlined.Person),
    CHUNKS("chunks", "Bersihkan chunk", Icons.Outlined.Layers)
}

/**
 * Layar Alat Konten untuk instance yang sedang dipilih: tiga alat dalam satu layar dengan
 * navigasi tab yang sama seperti layar lain (tanpa mengubah navigasi utama).
 */
@Composable
fun ContentToolsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val instance by InstanceManager.selectedInstance.collectAsState()
    var tab by rememberSaveable { mutableStateOf(ContentTool.SCHEMATICS.id) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Layar lebar (tablet/HP miring): tab di kiri, isi di kanan. Sempit: tab mendatar di atas.
        val wide = maxWidth >= 700.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            ContentToolsTopBar(onNavigateBack = onNavigateBack, instanceName = instance?.name)
            Spacer(Modifier.height(10.dp))
            val current = instance
            if (current == null) {
                ToolMessage(
                    icon = Icons.Outlined.ExtensionOff,
                    title = "Belum ada instance",
                    subtitle = "Pilih atau buat instance di Home dulu, lalu buka alat kontennya.",
                    modifier = Modifier.fillMaxSize()
                )
            } else if (wide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ToolTabRail(
                        current = tab,
                        onSelect = { tab = it },
                        modifier = Modifier.width(168.dp)
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        ToolBody(tab, current)
                    }
                }
            } else {
                ToolTabRow(current = tab, onSelect = { tab = it })
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    ToolBody(tab, current)
                }
            }
        }
    }
}

@Composable
private fun ToolBody(tab: String, instance: Instance) {
    when (ContentTool.entries.firstOrNull { it.id == tab } ?: ContentTool.SCHEMATICS) {
        ContentTool.SCHEMATICS -> SchematicsTool(instance, Modifier.fillMaxSize())
        ContentTool.YSM -> YsmModelsTool(instance, Modifier.fillMaxSize())
        ContentTool.CHUNKS -> ChunkCleanupTool(instance, Modifier.fillMaxSize())
    }
}

@Composable
private fun ContentToolsTopBar(onNavigateBack: () -> Unit, instanceName: String?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .clip(CircleShape)
                .amberGlass(CircleShape)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                description = "Kembali ke konten instance",
                onClick = onNavigateBack
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.Handyman,
                contentDescription = null,
                tint = AmberUi.AccentSoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.padding(end = 10.dp)) {
                Text(
                    text = "Alat konten",
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                if (!instanceName.isNullOrBlank()) {
                    Text(
                        text = instanceName,
                        color = AmberUi.TextDim,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolTabRail(current: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ContentTool.entries.forEach { tool ->
            AmberSideItem(
                icon = tool.icon,
                label = tool.label,
                selected = current == tool.id,
                onClick = { onSelect(tool.id) }
            )
        }
    }
}

@Composable
private fun ToolTabRow(current: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ContentTool.entries.forEach { tool ->
            AmberChoicePill(
                text = tool.label,
                selected = current == tool.id,
                onClick = { onSelect(tool.id) }
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Bagian bersama
// -----------------------------------------------------------------------------

/** Pesan keadaan kosong/galat dengan ikon kaca. */
@Composable
internal fun ToolMessage(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .amberGlass(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AmberUi.AccentSoft,
                modifier = Modifier.size(25.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            color = AmberUi.Text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = subtitle,
            color = AmberUi.TextDim,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(14.dp))
            action()
        }
    }
}

/** Keadaan menunggu (memuat/menyalin/mencadangkan) dengan pemutar langkah. */
@Composable
internal fun ToolBusy(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .amberGlass(RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmberSpinner(modifier = Modifier.size(20.dp), color = AmberUi.AccentSoft)
        Spacer(Modifier.width(10.dp))
        Text(text = text, color = AmberUi.TextDim, fontSize = 13.sp, maxLines = 1)
    }
}

/** Keadaan memuat di tengah layar. */
@Composable
internal fun ToolLoading(text: String = "Memuat...", modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AmberSpinner(color = AmberUi.AccentSoft)
        Spacer(Modifier.height(10.dp))
        Text(text = text, color = AmberUi.TextDim, fontSize = 13.sp)
    }
}

/**
 * Pesan hasil (berhasil/galat) yang bisa dibaca utuh: teksnya membungkus, tidak dipotong
 * seperti subjudul baris daftar.
 */
@Composable
internal fun ToolBanner(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    accent: Color = AmberUi.AccentSoft,
    onDismiss: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AmberUi.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = message,
                color = AmberUi.TextDim,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
        if (onDismiss != null) {
            Spacer(Modifier.width(6.dp))
            ToolIconButton(
                icon = Icons.Outlined.Close,
                description = "Tutup pesan",
                onClick = onDismiss
            )
        }
    }
}

/** Satu baris isi: ikon, judul, keterangan kecil, dan aksi di kanan. */
@Composable
internal fun ToolListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    warn: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (warn) AmberUi.Danger.copy(alpha = 0.14f)
                    else AmberUi.AccentSoft.copy(alpha = 0.10f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (warn) AmberUi.Danger else AmberUi.AccentSoft,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AmberUi.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (warn) AmberUi.Danger else AmberUi.TextDim,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        actions()
    }
}

/** Tombol ikon bulat berkaca untuk aksi baris/atas. */
@Composable
internal fun ToolIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = AmberUi.Text,
    enabled: Boolean = true
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .amberPress(enabled = enabled)
            .clip(CircleShape)
            .amberGlass(CircleShape)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = Tr.t(description),
            tint = if (enabled) tint else AmberUi.TextDim,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** Dialog konfirmasi kaca untuk aksi yang menghapus/menimpa. */
@Composable
internal fun ToolConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    danger: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: String = if (danger) "trash" else "warning",
    extra: (@Composable ColumnScope.() -> Unit)? = null
) {
    AmberAlert(
        onDismissRequest = onDismiss,
        title = title,
        icon = icon,
        accent = if (danger) Amber.Danger else Amber.Yellow,
        actions = {
            AmberButton(
                text = "Batal",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Ghost
            )
            AmberButton(
                text = confirmLabel,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                style = if (danger) AmberButtonStyle.Danger else AmberButtonStyle.Primary
            )
        }
    ) {
        Text(text = message, color = Amber.Text, fontSize = 14.sp, lineHeight = 21.sp)
        if (extra != null) {
            Spacer(Modifier.height(10.dp))
            extra()
        }
    }
}

/** Dialog isian nama (ganti nama). */
@Composable
internal fun ToolNameDialog(
    title: String,
    initial: String,
    placeholder: String,
    confirmLabel: String = "Simpan",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by rememberSaveable(initial) { mutableStateOf(initial) }
    AmberAlert(
        onDismissRequest = onDismiss,
        title = title,
        icon = "copy",
        accent = Amber.Yellow,
        actions = {
            AmberButton(
                text = "Batal",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Ghost
            )
            AmberButton(
                text = confirmLabel,
                onClick = { onConfirm(value.trim()) },
                modifier = Modifier.weight(1f),
                style = AmberButtonStyle.Primary,
                enabled = value.isNotBlank()
            )
        }
    ) {
        AmberField(
            value = value,
            onValueChange = { value = it },
            placeholder = placeholder
        )
    }
}

// -----------------------------------------------------------------------------
// Helper Android
// -----------------------------------------------------------------------------

/** Nama tampilan asli dari Uri pemilih berkas (bisa null). */
internal fun queryDisplayName(context: Context, uri: Uri): String? = try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
} catch (_: Exception) {
    null
}

/**
 * Bagikan [file] lewat FileProvider yang sudah dipakai aplikasi. Mengembalikan pesan galat,
 * atau null bila chooser berhasil dibuka.
 */
internal fun shareFile(context: Context, file: File, mime: String = "*/*"): String? = try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(
        Intent.createChooser(send, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    null
} catch (e: Exception) {
    e.message ?: "Tidak ada aplikasi untuk membagikan berkas ini."
}

/** Tanggal ringkas untuk subjudul daftar. */
internal fun formatTimestamp(millis: Long): String =
    SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date(millis))
