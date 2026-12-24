package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExtensionOff
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schema
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.israadev.nuxlauncher.ui.components.AmberField
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenGlassRole
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.israadev.nuxlauncher.ui.theme.NuxType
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
    CHUNKS("chunks", "Bersihkan chunk", Icons.Outlined.Layers),
    CHUNK_MAP("chunk_map", "Bản đồ Chunk", Icons.Outlined.Map)
}

/**
 * Layar Alat Konten untuk instance yang sedang dipilih: tiga alat dalam satu layar dengan
 * navigasi tab yang sama seperti layar lain (tanpa mengubah navigasi utama).
 */
@Composable
fun ContentToolsScreen(
    onNavigateBack: () -> Unit,
    initialTab: String? = null,
    modifier: Modifier = Modifier
) {
    val instance by InstanceManager.selectedInstance.collectAsState()
    var tab by rememberSaveable { mutableStateOf(initialTab ?: ContentTool.SCHEMATICS.id) }
    LaunchedEffect(initialTab) {
        if (initialTab != null) tab = initialTab
    }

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
        ContentTool.CHUNK_MAP -> ChunkMapTool(instance, Modifier.fillMaxSize())
    }
}

@Composable
private fun ContentToolsTopBar(onNavigateBack: () -> Unit, instanceName: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ToolPanelShape)
            .amberGlass(ToolPanelShape, role = EllenGlassRole.TopBar)
            .drawBehind {
                drawRect(NuxGradients.Sheen)
                drawRect(
                    brush = Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)),
                    topLeft = Offset(0f, size.height * 0.16f),
                    size = Size(3.dp.toPx(), size.height * 0.68f)
                )
            }
            .padding(start = 8.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ToolIconButton(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            description = "Kembali ke konten instance",
            onClick = onNavigateBack
        )
        Icon(
            imageVector = Icons.Outlined.Handyman,
            contentDescription = null,
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Alat konten",
                color = AmberUi.Text,
                style = NuxType.Title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!instanceName.isNullOrBlank()) {
                Text(
                    text = instanceName,
                    color = AmberUi.TextDim,
                    style = NuxType.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ToolTabRail(current: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        ContentTool.entries.forEach { tool ->
            ToolRailItem(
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
            ToolChoiceChip(
                text = tool.label,
                selected = current == tool.id,
                onClick = { onSelect(tool.id) },
                leading = tool.icon
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Bagian bersama
// -----------------------------------------------------------------------------

// Bentuk editorial bersama layar alat konten: panel besar, baris, dan chip kecil.
internal val ToolPanelShape = NuxSizes.ShapeEditorial
internal val ToolRowShape = NuxSizes.ShapeEditorialAlt
internal val ToolChipShape = NuxSizes.ShapeSmall

/** Tulang crimson ke koral di tepi kiri kartu editorial. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.toolSpine(
    color: Color = AmberUi.BrandAmber,
    heightFraction: Float = 0.68f
) {
    drawRect(
        brush = Brush.verticalGradient(listOf(color, AmberUi.Secondary)),
        topLeft = Offset(0f, size.height * ((1f - heightFraction) / 2f)),
        size = Size(3.dp.toPx(), size.height * heightFraction)
    )
}

/**
 * Judul bagian yang sama di kelima layar konten: tulang crimson, ikon dalam kotak chip,
 * judul besar dan keterangan kecil yang memendek dengan elipsis di layar sempit.
 */
@Composable
internal fun ToolSectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(30.dp)
                .background(Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)))
        )
        Spacer(Modifier.width(9.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(ToolChipShape)
                .background(AmberUi.BrandAmber.copy(alpha = 0.14f), ToolChipShape)
                .border(1.dp, NuxGradients.edge(AmberUi.BrandAmber.copy(alpha = 0.40f)), ToolChipShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AmberUi.SecondarySoft,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = NuxType.Title,
                color = AmberUi.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    style = NuxType.Caption,
                    color = AmberUi.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions
        )
    }
}

/** Chip pilihan editorial: terpilih = crimson, selain itu permukaan tipis bertepi. */
@Composable
internal fun ToolChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: ImageVector? = null
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(ToolChipShape)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                            ToolChipShape
                        )
                        .drawBehind { drawRect(NuxGradients.SheenSoft) }
                        .border(1.dp, NuxGradients.edge(AmberUi.Secondary), ToolChipShape)
                } else {
                    Modifier
                        .background(NuxColors.SurfaceLow, ToolChipShape)
                        .border(1.dp, NuxGradients.edge(AmberUi.Outline), ToolChipShape)
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Icon(
                imageVector = leading,
                contentDescription = null,
                tint = if (selected) Color.White else AmberUi.Secondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = NuxType.Label,
            color = if (selected) Color.White else AmberUi.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Satu tujuan di rel tab (layar lebar): chip editorial bertulang saat terpilih. */
@Composable
internal fun ToolRailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(ToolRowShape)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    AmberUi.BrandAmber.copy(alpha = 0.30f),
                                    AmberUi.Secondary.copy(alpha = 0.14f)
                                )
                            ),
                            ToolRowShape
                        )
                        .drawBehind { toolSpine() }
                        .border(1.dp, NuxGradients.edge(AmberUi.Secondary.copy(alpha = 0.55f)), ToolRowShape)
                } else {
                    Modifier
                        .background(NuxColors.SurfaceLow, ToolRowShape)
                        .border(1.dp, NuxGradients.edge(AmberUi.Outline), ToolRowShape)
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) AmberUi.SecondarySoft else AmberUi.Secondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = NuxType.Label,
            color = if (selected) AmberUi.Text else AmberUi.TextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Pesan keadaan kosong/galat dengan ikon editorial. */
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
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .clip(ToolPanelShape)
                .background(NuxColors.SurfaceLow, ToolPanelShape)
                .drawBehind {
                    drawRect(NuxGradients.Sheen)
                    toolSpine()
                }
                .then(
                    if (AmberUi.outlineOn) {
                        Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), ToolPanelShape)
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(ToolChipShape)
                    .background(AmberUi.BrandAmber.copy(alpha = 0.14f), ToolChipShape)
                    .border(1.dp, NuxGradients.edge(AmberUi.BrandAmber.copy(alpha = 0.40f)), ToolChipShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AmberUi.SecondarySoft,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                color = AmberUi.Text,
                style = NuxType.Title,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = AmberUi.TextDim,
                style = NuxType.Label,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (action != null) {
                Spacer(Modifier.height(14.dp))
                action()
            }
        }
    }
}

/** Keadaan menunggu (memuat/menyalin/mencadangkan) dengan pemutar langkah. */
@Composable
internal fun ToolBusy(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ToolRowShape)
            .background(NuxColors.SurfaceLow, ToolRowShape)
            .drawBehind {
                drawRect(NuxGradients.SheenSoft)
                toolSpine(heightFraction = 0.60f)
            }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), ToolRowShape)
                } else {
                    Modifier
                }
            )
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmberSpinner(modifier = Modifier.size(20.dp), color = AmberUi.SecondarySoft)
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = AmberUi.TextDim,
            style = NuxType.Label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(ToolChipShape)
                .background(AmberUi.BrandAmber.copy(alpha = 0.12f), ToolChipShape)
                .border(1.dp, NuxGradients.edge(AmberUi.BrandAmber.copy(alpha = 0.35f)), ToolChipShape),
            contentAlignment = Alignment.Center
        ) {
            AmberSpinner(color = AmberUi.SecondarySoft, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = text,
            color = AmberUi.TextDim,
            style = NuxType.Label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp)
        )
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
    accent: Color = AmberUi.SecondarySoft,
    onDismiss: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ToolRowShape)
            .background(NuxColors.SurfaceLow, ToolRowShape)
            .drawBehind {
                drawRect(NuxGradients.SheenSoft)
                toolSpine(color = accent, heightFraction = 0.60f)
            }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(accent.copy(alpha = 0.45f)), ToolRowShape)
                } else {
                    Modifier
                }
            )
            .padding(start = 14.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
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
                style = NuxType.Label,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = message,
                color = AmberUi.TextDim,
                style = NuxType.Caption,
                lineHeight = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ToolRowShape)
            .background(NuxColors.SurfaceLow, ToolRowShape)
            .drawBehind {
                drawRect(NuxGradients.SheenSoft)
                toolSpine(
                    color = if (warn) AmberUi.Danger else AmberUi.BrandAmber,
                    heightFraction = 0.58f
                )
            }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(
                        1.dp,
                        NuxGradients.edge(if (warn) AmberUi.Danger.copy(alpha = 0.45f) else AmberUi.Outline),
                        ToolRowShape
                    )
                } else {
                    Modifier
                }
            )
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(ToolChipShape)
                .background(
                    if (warn) AmberUi.Danger.copy(alpha = 0.14f)
                    else AmberUi.BrandAmber.copy(alpha = 0.12f),
                    ToolChipShape
                )
                .border(
                    1.dp,
                    NuxGradients.edge(
                        if (warn) AmberUi.Danger.copy(alpha = 0.35f)
                        else AmberUi.BrandAmber.copy(alpha = 0.30f)
                    ),
                    ToolChipShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (warn) AmberUi.Danger else AmberUi.SecondarySoft,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AmberUi.Text,
                style = NuxType.BodyStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = if (warn) AmberUi.Danger else AmberUi.TextDim,
                style = NuxType.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        actions()
    }
}

/** Tombol ikon kecil bergaya chip editorial untuk aksi baris/atas. */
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
            .clip(ToolChipShape)
            .amberGlass(ToolChipShape)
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
