package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.israadev.nuxlauncher.core.ejmod.EjmodConflict
import com.israadev.nuxlauncher.core.ejmod.EjmodError
import com.israadev.nuxlauncher.core.ejmod.EjmodInstalled
import com.israadev.nuxlauncher.core.ejmod.EjmodPlan
import com.israadev.nuxlauncher.core.ejmod.EjmodResult
import com.israadev.nuxlauncher.ui.components.AmberActionButton
import com.israadev.nuxlauncher.ui.components.AmberPanel
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.components.AmberTag
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EjmodHost
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// =============================================================================
// LAUNCHER MODS (.ejmod)
//   Pasang, aktifkan, matikan, dan hapus mod launcher dari satu layar.
//   v1 hanya dua kemampuan aman: tema warna (theme.json) dan widget HUD
//   (hud.json). Tidak ada kode mod yang dijalankan.
// =============================================================================

private const val MAX_IMPORT_BYTES = 8L * 1024 * 1024

private data class ModsSnapshot(
    val plan: EjmodPlan,
    val mods: List<EjmodInstalled>,
    val conflicts: List<EjmodConflict>
)

@Composable
fun LauncherModsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mods by remember { mutableStateOf<List<EjmodInstalled>>(emptyList()) }
    var conflicts by remember { mutableStateOf<List<EjmodConflict>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<Pair<String, String>?>(null) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var replaceTarget by remember { mutableStateOf<File?>(null) }

    fun refresh() {
        if (busy) return
        busy = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val plan = EjmodHost.prepare(context)
                    val manager = EjmodHost.manager(context)
                    ModsSnapshot(plan, manager.listInstalled(), manager.conflicts())
                }
            }
            busy = false
            loaded = true
            outcome.onSuccess { snapshot ->
                mods = snapshot.mods
                conflicts = snapshot.conflicts
                try {
                    EjmodHost.apply(context, snapshot.plan)
                } catch (t: Throwable) {
                    banner = "Gagal menerapkan mod" to (t.message ?: "Kesalahan tidak dikenal")
                }
            }.onFailure {
                banner = "Gagal membaca mod" to (it.message ?: "Folder mod tidak bisa dibaca")
            }
        }
    }

    fun install(file: File, replace: Boolean) {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { EjmodHost.manager(context).install(file, replace = replace) }
                    .getOrElse { EjmodResult.Invalid(EjmodError(EjmodError.INSTALL_FAILED, it.message ?: "Gagal memasang")) }
            }
            when (result) {
                is EjmodResult.Ok -> {
                    file.delete()
                    replaceTarget = null
                    banner = "Terpasang" to result.value.name
                }
                is EjmodResult.Invalid -> {
                    if (result.error.code == EjmodError.DUPLICATE_ID && !replace) {
                        replaceTarget = file
                        banner = "Sudah terpasang" to "Mod dengan id yang sama sudah ada. Perbarui atau batalkan."
                    } else {
                        file.delete()
                        replaceTarget = null
                        banner = "Gagal memasang" to result.error.message
                    }
                }
            }
            busy = false
            refresh()
        }
    }

    fun setEnabled(mod: EjmodInstalled, enabled: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val manager = EjmodHost.manager(context)
                    if (enabled) manager.enable(mod.id) else manager.disable(mod.id)
                }.getOrDefault(false)
            }
            busy = false
            if (!ok) banner = "Gagal" to "Mod ini tidak bisa diubah. Periksa berkasnya."
            refresh()
        }
    }

    fun uninstall(id: String) {
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { EjmodHost.manager(context).uninstall(id) }.getOrDefault(false)
            }
            deleteTarget = null
            busy = false
            if (!ok) banner = "Gagal" to "Mod tidak bisa dihapus."
            refresh()
        }
    }

    // .ejmod tidak punya MIME resmi: pemilih berkas menawarkan zip dan semua berkas.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val tmp = File(context.cacheDir, "ejmod-import.ejmod")
            val copied = withContext(Dispatchers.IO) {
                runCatching { copyBounded(context, uri, tmp, MAX_IMPORT_BYTES) }.getOrDefault(false)
            }
            busy = false
            if (copied) {
                install(tmp, replace = false)
            } else {
                tmp.delete()
                banner = "Gagal" to "Berkas terlalu besar (maksimal 8 MB) atau tidak bisa dibaca."
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        ModsTopBar(onNavigateBack = onNavigateBack, count = mods.size)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "banner") {
                banner?.let { (title, message) ->
                    ToolBanner(
                        icon = Icons.Outlined.Info,
                        title = title,
                        message = message,
                        onDismiss = { banner = null }
                    )
                }
            }

            item(key = "install") {
                AmberPanel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pasang mod launcher",
                                color = AmberUi.Text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = ".ejmod adalah ZIP berisi manifest.json, tema, dan/atau widget HUD.",
                                color = AmberUi.TextDim,
                                fontSize = 11.5.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        AmberActionButton(
                            text = "Pilih berkas",
                            onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            icon = Icons.Outlined.Add,
                            loading = busy,
                            enabled = !busy
                        )
                    }
                }
            }

            replaceTarget?.let { file ->
                item(key = "replace") {
                    AmberPanel {
                        Text(
                            text = "Mod sudah terpasang",
                            color = AmberUi.Text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Perbarui dengan isi berkas baru? Setelan aktif/tidaknya mod tetap dipertahankan.",
                            color = AmberUi.TextDim,
                            fontSize = 11.5.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AmberActionButton(
                                text = "Batal",
                                onClick = {
                                    file.delete()
                                    replaceTarget = null
                                },
                                filled = false
                            )
                            AmberActionButton(
                                text = "Perbarui",
                                onClick = { install(file, replace = true) },
                                enabled = !busy
                            )
                        }
                    }
                }
            }

            if (conflicts.isNotEmpty()) {
                item(key = "conflicts") {
                    ToolBanner(
                        icon = Icons.Outlined.Warning,
                        title = "Konflik mod",
                        message = conflicts.joinToString("\n") { conflict ->
                            conflict.reason + ": " + conflict.ids.joinToString()
                        },
                        accent = AmberUi.Danger
                    )
                }
            }

            if (!loaded) {
                item(key = "loading") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AmberSpinner(modifier = Modifier.size(18.dp), color = AmberUi.AccentSoft)
                        Spacer(Modifier.width(10.dp))
                        Text(text = "Memuat mod...", color = AmberUi.TextDim, fontSize = 13.sp)
                    }
                }
            } else if (mods.isEmpty()) {
                item(key = "empty") {
                    ToolMessage(
                        icon = Icons.Outlined.Extension,
                        title = "Belum ada mod",
                        subtitle = "Pasang berkas .ejmod untuk menambah tema atau widget HUD. Mod bawaan tidak diubah."
                    )
                }
            }

            items(mods, key = { it.id }) { mod ->
                ModCard(
                    mod = mod,
                    conflict = conflicts.firstOrNull { mod.id in it.ids },
                    busy = busy,
                    confirmingDelete = deleteTarget == mod.id,
                    onToggle = { setEnabled(mod, it) },
                    onAskDelete = { deleteTarget = mod.id },
                    onCancelDelete = { deleteTarget = null },
                    onDelete = { uninstall(mod.id) }
                )
            }

            item(key = "info") {
                AmberPanel {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = AmberUi.AccentSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Kemampuan aman v1",
                                color = AmberUi.Text,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Mod tidak menjalankan kode. Yang bisa dilakukan: mengganti warna tema dan " +
                                    "menambah widget HUD (FPS, CPS, teks, tombol perintah cepat). Tema mod berlaku " +
                                    "selama mod aktif; warna tersimpan Anda kembali saat mod dimatikan.",
                                color = AmberUi.TextDim,
                                fontSize = 11.5.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Folder: " + EjmodHost.manager(context).directory().absolutePath,
                                color = AmberUi.TextDim,
                                fontSize = 10.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "bottom") { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun ModsTopBar(onNavigateBack: () -> Unit, count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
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
            AmberRoundIcon(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                description = "Kembali ke Pengaturan",
                onClick = onNavigateBack
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.Extension,
                contentDescription = null,
                tint = AmberUi.AccentSoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.padding(end = 14.dp)) {
                Text(
                    text = "Launcher Mods",
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                Text(
                    text = if (count == 0) "Belum ada mod terpasang" else "$count mod terpasang",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ModCard(
    mod: EjmodInstalled,
    conflict: EjmodConflict?,
    busy: Boolean,
    confirmingDelete: Boolean,
    onToggle: (Boolean) -> Unit,
    onAskDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onDelete: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AmberUi.AccentSoft.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Extension,
                    contentDescription = null,
                    tint = if (mod.healthy) AmberUi.AccentSoft else AmberUi.Danger,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mod.name,
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mod.id + " · v" + (mod.manifest?.version ?: "?"),
                    color = AmberUi.TextDim,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = mod.enabled,
                onCheckedChange = onToggle,
                enabled = mod.healthy && !busy,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AmberUi.Accent,
                    uncheckedThumbColor = AmberUi.TextDim,
                    uncheckedTrackColor = AmberUi.SurfaceRaised
                )
            )
        }

        mod.manifest?.let { manifest ->
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AmberTag(text = "oleh ${manifest.author}", color = AmberUi.TextDim)
                manifest.permissions.forEach { AmberTag(text = it) }
                mod.pkg?.theme?.let { theme -> AmberTag(text = "tema #${theme.accentHex}") }
                val widgetCount = mod.pkg?.widgets?.size ?: 0
                if (widgetCount > 0) AmberTag(text = "$widgetCount widget HUD")
            }
            if (manifest.description.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = manifest.description,
                    color = AmberUi.TextDim,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        mod.error?.let { error ->
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Rusak dan tidak bisa diaktifkan: $error",
                color = AmberUi.Danger,
                fontSize = 11.sp
            )
        }
        conflict?.let {
            Spacer(Modifier.height(6.dp))
            Text(text = it.reason, color = AmberUi.Danger, fontSize = 11.sp)
        }

        Spacer(Modifier.height(8.dp))
        if (confirmingDelete) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AmberActionButton(text = "Batal", onClick = onCancelDelete, filled = false, height = 36.dp)
                AmberActionButton(text = "Hapus mod", onClick = onDelete, height = 36.dp, enabled = !busy)
            }
        } else {
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(CircleShape)
                    .clickable { onAskDelete() }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    tint = AmberUi.Danger,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(text = "Hapus", color = AmberUi.Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Copies [uri] to [target] while enforcing [max] bytes; false when unreadable or too large. */
private fun copyBounded(context: Context, uri: Uri, target: File, max: Long): Boolean {
    val input = context.contentResolver.openInputStream(uri) ?: return false
    input.use { source ->
        target.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                total += read
                if (total > max) return false
                out.write(buffer, 0, read)
            }
        }
    }
    return true
}
