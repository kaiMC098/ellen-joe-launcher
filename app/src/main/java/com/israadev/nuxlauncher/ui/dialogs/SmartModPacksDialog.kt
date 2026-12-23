package com.israadev.nuxlauncher.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.mods.SmartModPacks
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.israadev.nuxlauncher.ui.theme.NuxType
import kotlinx.coroutines.launch

/**
 * Dialog "Optimisasi mod": saran mod per kelompok tujuan (optimasi FPS, bertahan hidup,
 * grafis ringan, utilitas, peta, PvP), pilihan mod, peringatan konflik, lalu pemasangan.
 * Isi yang sama bisa ditanam di tab Optimisasi Downloads lewat [SmartModPacksPanel].
 */
@Composable
fun SmartModPacksDialog(
    instance: Instance,
    onInstalled: () -> Unit,
    onDismiss: () -> Unit
) {
    // Dipakai penjaga tutup: dialog tidak boleh hilang saat mod sedang dipasang.
    var installing by remember { mutableStateOf(false) }

    NuxDialog(
        onDismissRequest = { if (!installing) onDismiss() },
        modifier = Modifier.widthIn(max = 600.dp)
    ) {
        BoxWithConstraints {
            // Daftar mod menyesuaikan tinggi layar supaya baris tombol bawah tetap terlihat di HP landscape pendek.
            val listMaxHeight = (maxHeight * 0.30f).coerceIn(80.dp, 230.dp)
            SmartModPacksBody(
                instance = instance,
                onInstalled = onInstalled,
                onDismiss = onDismiss,
                onInstallingChange = { installing = it },
                embedded = false,
                listMaxHeight = listMaxHeight
            )
        }
    }
}

/**
 * Isi Optimisasi yang ditanam langsung di tab Downloads (tanpa dialog). Seluruh panel
 * digulir bersama, jadi tidak ada daftar bergulir bersarang di dalam layar.
 */
@Composable
fun SmartModPacksPanel(
    instance: Instance,
    onInstalled: () -> Unit,
    modifier: Modifier = Modifier
) {
    SmartModPacksBody(
        instance = instance,
        onInstalled = onInstalled,
        onDismiss = {},
        onInstallingChange = {},
        embedded = true,
        listMaxHeight = null,
        modifier = modifier
    )
}

@Composable
private fun SmartModPacksBody(
    instance: Instance,
    onInstalled: () -> Unit,
    onDismiss: () -> Unit,
    onInstallingChange: (Boolean) -> Unit,
    embedded: Boolean,
    listMaxHeight: Dp?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeCategory by remember { mutableStateOf(SmartModPacks.Category.FIX_LAG) }
    val selectedSlugs = remember(instance.id) {
        mutableStateMapOf<String, Boolean>().apply {
            SmartModPacks.suggestionsFor(instance, SmartModPacks.Category.FIX_LAG).forEach {
                this[it.slug] = true
            }
        }
    }
    var installing by remember { mutableStateOf(false) }
    var progressLabel by remember { mutableStateOf("") }
    val conflicts = remember(instance.id, installing) {
        SmartModPacks.detectModConflicts(context, instance)
    }
    val suggestions = remember(instance.id, activeCategory) {
        SmartModPacks.suggestionsFor(instance, activeCategory)
    }
    val hiddenByVersion = remember(instance.id, activeCategory) {
        SmartModPacks.hiddenForVersion(instance, activeCategory)
    }

    Column(
        modifier = if (embedded) {
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 2.dp, vertical = 2.dp)
        } else {
            modifier
                .fillMaxWidth()
                .padding(16.dp)
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "OPTIMISASI MOD",
                    color = AmberUi.Text,
                    style = NuxType.Headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "MC ${instance.mcVersion} • ${instance.loader.uppercase()} — pilih mod yang ingin dipasang",
                    color = AmberUi.TextDim,
                    style = NuxType.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!embedded && !installing) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(NuxColors.SurfaceWhite, CircleShape)
                        .drawBehind { drawRect(NuxGradients.SheenSoft) }
                        .border(1.dp, NuxGradients.edge(AmberUi.Outline), CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Tutup",
                        tint = AmberUi.Text,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bar pilih kelompok tujuan
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmartModPacks.Category.entries.forEach { cat ->
                AmberChoicePill(
                    text = smartCategoryLabel(cat),
                    selected = activeCategory == cat,
                    onClick = { if (!installing) activeCategory = cat }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = smartCategoryDescription(activeCategory),
            color = AmberUi.TextDim,
            style = NuxType.Caption,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (conflicts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(NuxSizes.ShapeSmall)
                    .background(AmberUi.Warning.copy(alpha = 0.12f), NuxSizes.ShapeSmall)
                    .drawBehind { drawRect(NuxGradients.SheenSoft) }
                    .border(1.dp, NuxGradients.edge(AmberUi.Warning.copy(alpha = 0.45f)), NuxSizes.ShapeSmall)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                conflicts.forEach { conflict ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = AmberUi.Warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${conflict.title}: ${conflict.description}",
                            color = AmberUi.Text,
                            style = NuxType.Caption,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Daftar mod dalam kelompok, dicentang sendiri oleh pengguna.
        val listModifier = if (embedded) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp, max = listMaxHeight ?: 230.dp)
                .verticalScroll(rememberScrollState())
        }
        Column(
            modifier = listModifier,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (suggestions.isEmpty()) {
                Text(
                    text = "Belum ada saran untuk loader ${instance.loader.uppercase()} di kelompok ini.",
                    color = AmberUi.TextDim,
                    style = NuxType.Label,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                suggestions.forEach { item ->
                    val checked = selectedSlugs[item.slug] == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(NuxSizes.ShapeSmall)
                            .background(
                                if (checked) AmberUi.Accent.copy(alpha = 0.14f) else NuxColors.SurfaceWhite,
                                NuxSizes.ShapeSmall
                            )
                            .drawBehind { drawRect(NuxGradients.SheenSoft) }
                            .border(
                                1.dp,
                                NuxGradients.edge(if (checked) AmberUi.AccentEdge else AmberUi.Outline),
                                NuxSizes.ShapeSmall
                            )
                            .clickable {
                                if (!installing) selectedSlugs[item.slug] = !checked
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (checked) AmberUi.Accent else Color.Transparent)
                                .border(1.5.dp, if (checked) AmberUi.AccentEdge else AmberUi.TextDim, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                color = AmberUi.Text,
                                style = NuxType.BodyStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.summary,
                                color = AmberUi.TextDim,
                                style = NuxType.Caption,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (hiddenByVersion.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Disembunyikan karena tidak cocok dengan MC ${instance.mcVersion}:",
                    color = AmberUi.TextDim,
                    style = NuxType.Caption,
                    fontWeight = FontWeight.Bold
                )
                hiddenByVersion.forEach { item ->
                    val ranges = item.supportedMcVersions.joinToString(", ")
                    Text(
                        text = "• ${item.name}: butuh $ranges",
                        color = AmberUi.TextDim,
                        style = NuxType.Caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val chosenCount = selectedSlugs.count { it.value }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmberButton(
                text = if (installing) progressLabel.ifBlank { "Memasang..." } else "Pasang $chosenCount mod terpilih",
                style = AmberButtonStyle.Primary,
                enabled = !installing && chosenCount > 0,
                modifier = Modifier.weight(1f),
                onClick = {
                    val slugsToInstall = selectedSlugs.filterValues { it }.keys.toList()
                    installing = true
                    onInstallingChange(true)
                    scope.launch {
                        var okCount = 0
                        for ((idx, slug) in slugsToInstall.withIndex()) {
                            progressLabel = "Mengunduh ${idx + 1}/${slugsToInstall.size}: $slug"
                            val vRes = NuxModManager.getCompatibleVersions(
                                slug,
                                instance,
                                "mods",
                                filterByGameVersion = true,
                                source = NuxModManager.SOURCE_MODRINTH
                            )
                            val ver = vRes.getOrNull()?.firstOrNull() ?: continue
                            val dlRes = NuxModManager.downloadVersionAndDependencies(
                                context = context,
                                instance = instance,
                                version = ver,
                                itemType = "mods",
                                onProgress = {}
                            )
                            if (dlRes.isSuccess) okCount++
                        }
                        installing = false
                        onInstallingChange(false)
                        progressLabel = ""
                        Toast.makeText(
                            context,
                            if (okCount > 0) "Berhasil memasang $okCount/${slugsToInstall.size} mod terpilih!"
                            else "Tidak ada versi yang cocok untuk MC ${instance.mcVersion}.",
                            Toast.LENGTH_LONG
                        ).show()
                        if (okCount > 0) onInstalled()
                    }
                }
            )
            if (!embedded) {
                AmberButton(
                    text = "Tutup",
                    style = AmberButtonStyle.Ghost,
                    enabled = !installing,
                    onClick = onDismiss
                )
            }
        }
    }
}

/** Label kelompok dalam bahasa Indonesia (label bawaan inti masih bahasa lain). */
private fun smartCategoryLabel(category: SmartModPacks.Category): String = when (category) {
    SmartModPacks.Category.FIX_LAG -> "Optimasi (FPS)"
    SmartModPacks.Category.SURVIVAL -> "Bertahan hidup"
    SmartModPacks.Category.LIGHT_GRAPHICS -> "Grafis ringan"
    SmartModPacks.Category.UTILITY -> "Utilitas"
    SmartModPacks.Category.MAP -> "Peta"
    SmartModPacks.Category.PVP -> "PvP"
}

/** Keterangan singkat tiap kelompok dalam bahasa Indonesia. */
private fun smartCategoryDescription(category: SmartModPacks.Category): String = when (category) {
    SmartModPacks.Category.FIX_LAG -> "Mengurangi lag dan mengoptimalkan CPU/RAM untuk HP Android."
    SmartModPacks.Category.SURVIVAL -> "Resep, info block, dan alat bantu bertahan hidup."
    SmartModPacks.Category.LIGHT_GRAPHICS -> "Dukungan shader, langit, dan pencahayaan yang lebih halus."
    SmartModPacks.Category.UTILITY -> "Zoom, perapian antarmuka, dan info perangkat."
    SmartModPacks.Category.MAP -> "Minimap dan peta dunia yang mudah dibaca."
    SmartModPacks.Category.PVP -> "Bantuan bertarung, status armor, dan sudut pandang."
}
