package com.israadev.nuxlauncher.ui.dialogs

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.controls.ControlPresetManager
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager
import com.israadev.nuxlauncher.ui.components.AmberActionPill
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.components.AmberField
import com.israadev.nuxlauncher.ui.components.AmberPage
import com.israadev.nuxlauncher.ui.components.AmberPageLabel
import com.israadev.nuxlauncher.ui.components.AmberTile
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.screens.AmberPillButton
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.israadev.nuxlauncher.ui.theme.NuxType
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Halaman "Ubah instance" (tombol pensil di Home): nama, versi Java, tiga kotak pintasan (Kontrol,
 * Performa, Penyimpanan), aksi (Mod & konten, Buka folder), dan Hapus.
 *
 * Bentuknya halaman kaca layar penuh seperti layar Mod/Akun/Pengaturan, bukan kotak di tengah:
 * bar atas melayang berisi panah kembali, judul, dan tombol Simpan; di bawahnya dua kolom (kiri
 * isian, kanan aksi berbentuk pil). Tidak ada tombol di dasar layar, jadi tidak bisa tertutup bar
 * sistem atau taskbar tablet. Di layar sempit (HP portrait) menjadi satu kolom yang bisa digulir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NuxEditInstanceDialog(
    instance: Instance,
    onDismiss: () -> Unit,
    onInstanceUpdated: (Instance) -> Unit,
    onInstanceDeleted: (Instance) -> Unit,
    onOpenContent: () -> Unit,
    // Cek ulang berkas game dan unduh yang kurang atau rusak (null = tombolnya tidak ditampilkan)
    onRepair: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var editName by remember { mutableStateOf(instance.name) }
    var selectedJavaRuntime by remember { mutableStateOf(instance.javaRuntime) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // Penggandaan instance sedang berjalan (dunia besar bisa menyalin lama): tombolnya dikunci selama itu
    var duplicating by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var showSmartModPacks by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pendingImportName by remember { mutableStateOf<String?>(null) }
    var pendingImportExistingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null && !exporting) {
            exporting = true
            Toast.makeText(context, "Sedang mengompres cadangan...", Toast.LENGTH_SHORT).show()
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    InstanceManager.exportInstanceZip(context, instance, uri)
                }
                exporting = false
                if (res.isSuccess) {
                    val count = res.getOrNull() ?: 0L
                    Toast.makeText(context, "Berhasil mengekspor $count file ke berkas .zip!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Gagal mengekspor cadangan: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun runImport(uri: android.net.Uri, policy: com.israadev.nuxlauncher.core.instance.ImportConflictPolicy) {
        if (importing) return
        importing = true
        Toast.makeText(context, "Sedang mengimpor cadangan...", Toast.LENGTH_SHORT).show()
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                InstanceManager.importInstanceZip(context, uri, policy)
            }
            importing = false
            when (res) {
                is com.israadev.nuxlauncher.core.instance.ImportResult.Success -> {
                    pendingImportUri = null; pendingImportName = null; pendingImportExistingId = null
                    Toast.makeText(context, "Instance diimpor: ${res.instance.name}", Toast.LENGTH_LONG).show()
                }
                is com.israadev.nuxlauncher.core.instance.ImportResult.NeedsConfirm -> {
                    pendingImportUri = uri
                    pendingImportName = res.suggestedName
                    pendingImportExistingId = res.existingId
                }
                is com.israadev.nuxlauncher.core.instance.ImportResult.Error -> {
                    Toast.makeText(context, "Impor gagal: ${res.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runImport(uri, com.israadev.nuxlauncher.core.instance.ImportConflictPolicy.ASK)
        }
    }

    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    com.israadev.nuxlauncher.core.settings.SettingsManager.exportSettingsBackupToUri(context, uri)
                }
                if (res.isSuccess) {
                    Toast.makeText(context, "Cadangan pengaturan diekspor", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Gagal mengekspor pengaturan: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    com.israadev.nuxlauncher.core.settings.SettingsManager.importSettingsBackup(context, uri)
                }
                if (res.isSuccess) {
                    Toast.makeText(context, "Pengaturan dipulihkan dari cadangan", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Gagal memulihkan pengaturan: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    var showInstanceSettings by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(false) }
    var showStorage by remember { mutableStateOf(false) }
    var modCount by remember { mutableStateOf<Int?>(null) }
    // Nama preset kontrol milik instance ini (null = ikut global atau preset sudah dihapus), untuk keterangan kotak Kontrol.
    var controlName by remember { mutableStateOf<String?>(null) }

    val autoRecommendedRuntime = remember(instance.mcVersion) {
        JavaRuntimeManager.getRecommendedRuntime(instance.mcVersion)
    }

    // Jumlah mod hanya dihitung dari nama file (cepat), tanpa membuka isi jar.
    LaunchedEffect(instance.id) {
        modCount = withContext(Dispatchers.IO) {
            val files = NuxModManager.getTargetDir(context, instance, "mods").listFiles()
            files?.count { f ->
                f.isFile && (f.name.endsWith(".jar", true) || f.name.endsWith(".jar.disabled", true))
            } ?: 0
        }
    }

    LaunchedEffect(instance.controlPresetId) {
        val id = instance.controlPresetId
        controlName = if (id.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            ControlPresetManager.list(ControlPresetManager.dir(context)).firstOrNull { it.id == id }?.name
        }
    }

    val runtimeOptions = listOf(
        "auto" to "Auto (${autoRecommendedRuntime.replace("jre-", "Java ")})",
        "jre-8" to "Java 8",
        "jre-17" to "Java 17",
        "jre-21" to "Java 21",
        "jre-25" to "Java 25"
    )

    val subtitle = "MC ${instance.mcVersion} · ${instance.loader.uppercase()}" +
        if (instance.loaderVersion.isNotBlank()) " · ${instance.loaderVersion}" else ""

    val save: () -> Unit = {
        val trimmed = editName.trim()
        if (trimmed.isBlank()) {
            Toast.makeText(context, "Nama instance tidak boleh kosong", Toast.LENGTH_SHORT).show()
        } else {
            val updated = instance.copy(
                name = trimmed,
                javaRuntime = selectedJavaRuntime
            )
            onInstanceUpdated(updated)
            Toast.makeText(context, "Instance berhasil diperbarui!", Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }

    // Isi kartu kiri: nama dan versi Java
    val identity: @Composable () -> Unit = {
        AmberPageLabel("Nama")
        AmberField(
            value = editName,
            onValueChange = { editName = it },
            placeholder = "Nama instance",
            icon = Icons.Outlined.Edit
        )
        Spacer(modifier = Modifier.height(16.dp))
        AmberPageLabel("Java")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            runtimeOptions.forEach { (key, label) ->
                AmberChoicePill(
                    text = label,
                    selected = selectedJavaRuntime == key,
                    onClick = { selectedJavaRuntime = key }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        val settingsNow = com.israadev.nuxlauncher.core.settings.SettingsManager.settings.value
        val effectiveRuntime = if (selectedJavaRuntime == "auto") autoRecommendedRuntime else selectedJavaRuntime
        val rendererLabel = settingsNow.selectedRenderer.ifBlank { "auto" }
        Text(
            text = "Runtime yang dipakai: ${JavaRuntimeManager.getRuntimeDisplayName(effectiveRuntime)} • Renderer (global): $rendererLabel",
            color = com.israadev.nuxlauncher.ui.theme.Amber.TextFaint,
            style = NuxType.Label
        )
    }

    // Tiga kotak pintasan di bawah kartu kiri: pengaturan khusus instance ini.
    // Mesin Rust tidak memakai JVM, RAM Java, maupun renderer launcher, jadi kotak Performa mati. Tata letak kontrol
    // Amber tetap dipakai (lewat "Kontrol Amber"), jadi kotak Kontrol menyala.
    val rustEngine = StarlingEngine.isEngine(instance.loader)
    val tiles: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AmberTile(
                icon = Icons.Outlined.TouchApp,
                label = "Kontrol",
                status = controlName ?: "Ikuti global",
                onClick = { showControls = true },
                modifier = Modifier.weight(1f)
            )
            AmberTile(
                icon = Icons.Outlined.Speed,
                label = "Performa",
                status = if (rustEngine) "Bawaan mesin" else if (instance.hasOverrides) "Khusus" else "Ikuti global",
                enabled = !rustEngine,
                onClick = { showInstanceSettings = true },
                modifier = Modifier.weight(1f)
            )
            AmberTile(
                icon = Icons.Outlined.Storage,
                label = "Penyimpanan",
                status = "Ruang & log",
                onClick = { showStorage = true },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Kolom kanan: aksi berbentuk pil. Hapus dipisah paling bawah dan butuh konfirmasi.
    val actions: @Composable () -> Unit = {
        AmberActionPill(
            icon = Icons.Outlined.Extension,
            label = "Mod & konten",
            trailing = modCount?.let { "$it terpasang" },
            showChevron = true,
            onClick = onOpenContent
        )
        val supportsFpsPack = !rustEngine && instance.loader.lowercase() in setOf("fabric", "quilt", "neoforge", "forge")
        if (supportsFpsPack) {
            AmberActionPill(
                icon = Icons.Outlined.Bolt,
                label = "Paket mod (Atasi lag / Survival)",
                trailing = "Pilih mod satu per satu",
                showChevron = true,
                onClick = { showSmartModPacks = true }
            )
        }
        AmberActionPill(
            icon = Icons.Outlined.Archive,
            label = "Ekspor cadangan (.zip)",
            trailing = if (exporting) "Mengompres..." else null,
            showChevron = !exporting,
            onClick = {
                if (!exporting) {
                    val safeName = instance.name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "instance" }
                    exportZipLauncher.launch("$safeName.zip")
                }
            }
        )
        AmberActionPill(
            icon = Icons.Outlined.Refresh,
            label = "Impor cadangan (.zip)",
            trailing = if (importing) "Mengimpor..." else null,
            showChevron = !importing,
            onClick = {
                if (!importing) {
                    importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                }
            }
        )
        AmberActionPill(
            icon = Icons.Outlined.Folder,
            label = "Pulihkan world / control",
            trailing = "Buka bagian konten",
            showChevron = true,
            onClick = onOpenContent
        )
        AmberActionPill(
            icon = Icons.Outlined.Archive,
            label = "Cadangkan pengaturan (.json)",
            showChevron = true,
            onClick = { exportSettingsLauncher.launch("ellenjoe-settings-backup.json") }
        )
        AmberActionPill(
            icon = Icons.Outlined.Refresh,
            label = "Pulihkan pengaturan (.json)",
            showChevron = true,
            onClick = { importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        )
        AmberActionPill(
            icon = Icons.Outlined.Folder,
            label = "Buka folder instance",
            showChevron = true,
            onClick = {
                Toast.makeText(context, "Membuka folder instance...", Toast.LENGTH_SHORT).show()
                InstanceManager.openInstanceFolder(context, instance)
            }
        )
        AmberActionPill(
            icon = Icons.Outlined.ContentCopy,
            label = "Gandakan instance",
            trailing = if (duplicating) "Menyalin..." else null,
            showChevron = !duplicating,
            onClick = {
                if (!duplicating) {
                    duplicating = true
                    Toast.makeText(context, "Menyalin instance... bisa lama bila dunianya besar", Toast.LENGTH_LONG).show()
                    InstanceManager.duplicateInstance(context, instance) { result ->
                        duplicating = false
                        val message = when (result) {
                            is InstanceManager.DuplicateResult.Done -> "Instance digandakan. Salinannya ada di Pilih instance."
                            is InstanceManager.DuplicateResult.Failed -> result.message
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
        if (onRepair != null) {
            AmberActionPill(
                icon = Icons.Outlined.Refresh,
                label = "Verifikasi & perbaiki",
                showChevron = true,
                onClick = onRepair
            )
        }
        if (!showDeleteConfirm) {
            AmberActionPill(
                icon = Icons.Outlined.DeleteOutline,
                label = "Hapus instance",
                danger = true,
                onClick = { showDeleteConfirm = true }
            )
        } else {
            DeleteConfirmCard(
                name = instance.name,
                onCancel = { showDeleteConfirm = false },
                onConfirm = {
                    onInstanceDeleted(instance)
                    onDismiss()
                }
            )
        }
    }

    AmberPage(
        onDismiss = onDismiss,
        title = "Ubah instance",
        icon = Icons.Outlined.Tune,
        subtitle = subtitle,
        actions = {
            AmberPillButton(
                text = "Simpan",
                onClick = save,
                icon = Icons.Outlined.Check
            )
        }
    ) { info ->
        if (info.narrow) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EditCard { identity() }
                tiles()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { actions() }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditCard { identity() }
                    tiles()
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    actions()
                }
            }
        }
    }

    if (showInstanceSettings) {
        // Dibuka di atas halaman ini. Tersimpan lewat tombol Simpan di halamannya; nama dan Java di halaman ini tidak ikut berubah.
        NuxInstanceSettingsDialog(
            instance = instance,
            onDismiss = { showInstanceSettings = false },
            onSave = onInstanceUpdated
        )
    }

    if (showControls) {
        // Seperti Pengaturan instance: tersimpan lewat tombol Simpan di halamannya sendiri.
        NuxInstanceControlsDialog(
            instance = instance,
            onDismiss = { showControls = false },
            onSave = onInstanceUpdated
        )
    }

    if (showStorage) {
        NuxInstanceStorageDialog(
            instance = instance,
            onDismiss = { showStorage = false }
        )
    }

    if (showSmartModPacks) {
        SmartModPacksDialog(
            instance = instance,
            onInstalled = {
                scope.launch {
                    modCount = withContext(Dispatchers.IO) {
                        NuxModManager.getTargetDir(context, instance, "mods").listFiles()?.count { f ->
                            f.isFile && (f.name.endsWith(".jar", true) || f.name.endsWith(".jar.disabled", true))
                        } ?: 0
                    }
                }
            },
            onDismiss = { showSmartModPacks = false }
        )
    }

    val importUri = pendingImportUri
    if (importUri != null) {
        NuxDialog(
            onDismissRequest = {
                pendingImportUri = null
                pendingImportName = null
                pendingImportExistingId = null
            },
            modifier = Modifier.widthIn(max = 460.dp),
            compact = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(AmberUi.Warning.copy(alpha = 0.16f), CircleShape)
                            .border(1.dp, NuxGradients.edge(AmberUi.Warning.copy(alpha = 0.45f)), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = AmberUi.Warning,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Nama instance sama",
                        color = AmberUi.Text,
                        style = NuxType.Title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Sudah ada instance dengan nama yang sama. Timpa instance lama atau impor sebagai salinan baru${pendingImportName?.let { " (\"$it\")" } ?: ""}?",
                    color = AmberUi.TextDim,
                    style = NuxType.Label
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AmberPillButton(
                        text = "Timpa",
                        filled = false,
                        onClick = {
                            val uri = pendingImportUri ?: return@AmberPillButton
                            pendingImportUri = null
                            pendingImportName = null
                            pendingImportExistingId = null
                            runImport(uri, com.israadev.nuxlauncher.core.instance.ImportConflictPolicy.OVERWRITE)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AmberPillButton(
                        text = "Impor salinan",
                        onClick = {
                            val uri = pendingImportUri ?: return@AmberPillButton
                            pendingImportUri = null
                            pendingImportName = null
                            pendingImportExistingId = null
                            runImport(uri, com.israadev.nuxlauncher.core.instance.ImportConflictPolicy.RENAME)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Kartu kaca bersudut besar untuk satu kelompok isian. */
@Composable
private fun EditCard(content: @Composable () -> Unit) {
    val shape = NuxSizes.ShapeLarge
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(16.dp)
    ) {
        content()
    }
}

/** Konfirmasi hapus di tempat (menggantikan pil Hapus): pesan, lalu Batal dan Ya, hapus. */
@Composable
private fun DeleteConfirmCard(
    name: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val shape = NuxSizes.ShapeDefault
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AmberUi.Danger.copy(alpha = 0.10f), shape)
            .drawBehind { drawRect(NuxGradients.SheenSoft) }
            .border(1.dp, NuxGradients.edge(AmberUi.Danger.copy(alpha = 0.55f)), shape)
            .padding(14.dp)
    ) {
        Text(
            text = "Hapus '$name'?",
            color = AmberUi.Danger,
            style = NuxType.BodyStrong,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "Semua world, mod, dan file instance dihapus permanen.",
            color = AmberUi.TextDim,
            style = NuxType.Label,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmberPillButton(
                text = "Batal",
                onClick = onCancel,
                filled = false,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(AmberUi.Danger, CircleShape)
                    .clickable { onConfirm() },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ya, hapus",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1
                )
            }
        }
    }
}
