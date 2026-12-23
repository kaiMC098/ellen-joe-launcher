package com.israadev.nuxlauncher.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.extension.HudElement
import com.israadev.nuxlauncher.core.extension.HudProfile
import com.israadev.nuxlauncher.core.hud.FileHudDefaultProfileStore
import com.israadev.nuxlauncher.core.hud.FileHudProfileRepository
import com.israadev.nuxlauncher.core.hud.HudCoordinates
import com.israadev.nuxlauncher.core.hud.HudElementCatalog
import com.israadev.nuxlauncher.core.hud.HudProfileManager
import com.israadev.nuxlauncher.core.hud.HudProfileResult
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.storage.DataLocation
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberAlert
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.components.AmberSlider
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.Amber
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.amberGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

// =============================================================================
// EDITOR HUD
//   Profil HUD per instance: buat, duplikat, ganti nama, hapus, ekspor/impor
//   JSON, dan tetapkan bawaan. Elemen disimpan dalam persen layar (HudElement),
//   lalu pratinjau mengubahnya ke piksel memakai ukuran layar saat ini
//   (HudCoordinates) supaya profil tidak bergeser antar resolusi/DPI.
//   Elemen aksi "Virtual Mouse on/off" ikut tersedia di daftar elemen.
// =============================================================================

@Composable
fun HudEditorScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val instance by InstanceManager.selectedInstance.collectAsState()
    val instanceId = instance?.id.orEmpty()

    val manager = remember(context) {
        val root = File(DataLocation.root(context), "hud")
        HudProfileManager(
            repository = FileHudProfileRepository(File(root, "profiles")),
            defaults = FileHudDefaultProfileStore(File(root, "defaults.json"))
        )
    }

    var profiles by remember(instanceId) { mutableStateOf<List<HudProfile>?>(null) }
    var defaultId by remember(instanceId) { mutableStateOf<String?>(null) }
    var loadError by remember(instanceId) { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable(instanceId) { mutableStateOf<String?>(null) }
    var banner by remember { mutableStateOf<Pair<String, String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<HudProfile?>(null) }
    var deleteTarget by remember { mutableStateOf<HudProfile?>(null) }

    // Membaca/menulis profil selalu di thread IO: daftar instance bisa berisi banyak berkas.
    fun load(select: String? = null) {
        if (instanceId.isBlank()) return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    manager.list(instanceId) to manager.defaultProfileId(instanceId)
                }
            }
            result.onSuccess { (list, def) ->
                profiles = list
                defaultId = def
                loadError = null
                if (select != null) selectedId = select
                if (selectedId != null && list.none { it.id == selectedId }) {
                    selectedId = list.firstOrNull()?.id
                }
            }.onFailure {
                loadError = it.message ?: "Gagal membaca profil HUD."
            }
        }
    }

    LaunchedEffect(instanceId) {
        if (instanceId.isBlank()) return@LaunchedEffect
        profiles = null
        loadError = null
        selectedId = null
        load()
    }

    /** Menjalankan satu operasi profil di IO lalu memperbarui daftar dari hasilnya. */
    fun runOp(label: String, block: () -> HudProfileResult) {
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(block) }
            busy = false
            result.onSuccess { outcome ->
                when (outcome) {
                    is HudProfileResult.Ok -> {
                        val saved = outcome.profile
                        val next = (profiles.orEmpty().filterNot { it.id == saved.id } + saved)
                            .sortedBy { it.name.lowercase() }
                        profiles = next
                        selectedId = saved.id
                        banner = null
                    }
                    is HudProfileResult.Error -> banner = label to outcome.message
                }
            }.onFailure {
                banner = label to (it.message ?: "Operasi gagal.")
            }
        }
    }

    // Impor dari berkas JSON lewat pemilih berkas sistem.
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                }.getOrNull()
            }
            if (text.isNullOrBlank()) {
                banner = "Impor gagal" to "Berkas tidak bisa dibaca atau kosong."
            } else {
                importText = text
                showImport = true
            }
        }
    }

    fun export(profile: HudProfile) {
        scope.launch {
            val json = withContext(Dispatchers.IO) { manager.exportJson(instanceId, profile.id) }
            if (json.isNullOrBlank()) {
                banner = "Ekspor gagal" to "Profil tidak ditemukan."
            } else {
                copyToClipboard(context, "HUD ${profile.name}", json)
                Toast.makeText(context, "JSON profil disalin", Toast.LENGTH_SHORT).show()
                banner = "JSON disalin" to "Tempel di mana saja, atau bagikan ke perangkat lain."
            }
        }
    }

    /** Bintang bawaan: menetapkan profil ini, atau membatalkannya bila sudah bawaan. */
    fun toggleDefault(profile: HudProfile) {
        scope.launch {
            val next = if (defaultId == profile.id) null else profile.id
            val ok = withContext(Dispatchers.IO) { manager.setDefault(instanceId, next) }
            if (ok) {
                defaultId = next
            } else {
                banner = "Gagal" to "Profil bawaan tidak bisa disimpan."
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 780.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            HudEditorTopBar(onNavigateBack = onNavigateBack, instanceName = instance?.name)
            Spacer(Modifier.height(10.dp))

            banner?.let { (title, message) ->
                ToolBanner(
                    icon = Icons.Outlined.ErrorOutline,
                    title = title,
                    message = message,
                    onDismiss = { banner = null }
                )
                Spacer(Modifier.height(10.dp))
            }

            val current = profiles
            when {
                instance == null -> ToolMessage(
                    icon = Icons.Outlined.DashboardCustomize,
                    title = "Belum ada instance",
                    subtitle = "Pilih atau buat instance di Home dulu, lalu atur HUD-nya di sini.",
                    modifier = Modifier.fillMaxSize()
                )

                current == null && loadError == null -> ToolLoading(
                    text = "Memuat profil HUD...",
                    modifier = Modifier.fillMaxSize()
                )

                loadError != null -> ToolMessage(
                    icon = Icons.Outlined.ErrorOutline,
                    title = "Gagal memuat profil HUD",
                    subtitle = loadError.orEmpty(),
                    modifier = Modifier.fillMaxSize(),
                    action = {
                        AmberButton(
                            text = "Coba lagi",
                            onClick = { loadError = null; load() },
                            style = AmberButtonStyle.Ghost
                        )
                    }
                )

                current != null && wide -> Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileListPane(
                        profiles = current,
                        defaultId = defaultId,
                        selectedId = selectedId,
                        onCreate = { showCreate = true },
                        onSelect = { selectedId = it },
                        onSetDefault = { profile -> toggleDefault(profile) },
                        modifier = Modifier.width(300.dp).fillMaxHeight()
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        current.firstOrNull { it.id == selectedId }?.let { profile ->
                            ProfileDetailPane(
                                profile = profile,
                                isDefault = profile.id == defaultId,
                                instanceName = instance?.name,
                                onBack = null,
                                onRename = { renameTarget = profile },
                                onDuplicate = {
                                    runOp("Gagal menduplikat") { manager.duplicate(instanceId, profile.id) }
                                },
                                onDelete = { deleteTarget = profile },
                                onExport = { export(profile) },
                                onSetDefault = { toggleDefault(profile) },
                                onSave = { updated ->
                                    runOp("Gagal menyimpan") { manager.save(updated) }
                                }
                            )
                        } ?: ToolMessage(
                            icon = Icons.Outlined.DashboardCustomize,
                            title = "Pilih profil",
                            subtitle = "Ketuk salah satu profil di kiri untuk mengubah elemennya.",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                current != null -> {
                    val selected = current.firstOrNull { it.id == selectedId }
                    if (selected == null) {
                        ProfileListPane(
                            profiles = current,
                            defaultId = defaultId,
                            selectedId = selectedId,
                            onCreate = { showCreate = true },
                            onSelect = { selectedId = it },
                            onSetDefault = { profile -> toggleDefault(profile) },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ProfileDetailPane(
                            profile = selected,
                            isDefault = selected.id == defaultId,
                            instanceName = instance?.name,
                            onBack = { selectedId = null },
                            onRename = { renameTarget = selected },
                            onDuplicate = {
                                runOp("Gagal menduplikat") { manager.duplicate(instanceId, selected.id) }
                            },
                            onDelete = { deleteTarget = selected },
                            onExport = { export(selected) },
                            onSetDefault = { toggleDefault(selected) },
                            onSave = { updated -> runOp("Gagal menyimpan") { manager.save(updated) } }
                        )
                    }
                }
            }
        }
    }

    if (busy) {
        // Penanda kecil: operasi berkas berjalan, tombol tidak menerima ketukan ganda.
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            ToolBusy("Menyimpan...", modifier = Modifier.padding(20.dp))
        }
    }

    if (showCreate) {
        ToolNameDialog(
            title = "Profil HUD baru",
            initial = "",
            placeholder = "Nama profil",
            confirmLabel = "Buat",
            onConfirm = { name ->
                showCreate = false
                runOp("Gagal membuat profil") { manager.create(instanceId, name) }
            },
            onDismiss = { showCreate = false }
        )
    }

    renameTarget?.let { target ->
        ToolNameDialog(
            title = "Ganti nama profil",
            initial = target.name,
            placeholder = "Nama profil",
            onConfirm = { name ->
                renameTarget = null
                runOp("Gagal mengganti nama") { manager.rename(instanceId, target.id, name) }
            },
            onDismiss = { renameTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ToolConfirmDialog(
            title = "Hapus profil HUD?",
            message = "\"${target.name}\" beserta ${target.elements.size} elemennya akan dihapus. " +
                "Profil lain tidak terpengaruh.",
            confirmLabel = "Hapus",
            danger = true,
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    val removed = withContext(Dispatchers.IO) { manager.delete(instanceId, target.id) }
                    if (removed) {
                        profiles = profiles.orEmpty().filterNot { it.id == target.id }
                        if (selectedId == target.id) selectedId = null
                        if (defaultId == target.id) defaultId = null
                        banner = null
                    } else {
                        banner = "Gagal menghapus" to "Profil tidak ditemukan atau penyimpanan menolak."
                    }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }

    if (showImport) {
        AmberAlert(
            onDismissRequest = { showImport = false; importText = "" },
            title = "Impor profil HUD",
            icon = "download",
            accent = Amber.Yellow,
            actions = {
                AmberButton(
                    text = "Batal",
                    onClick = { showImport = false; importText = "" },
                    modifier = Modifier.weight(1f),
                    style = AmberButtonStyle.Ghost
                )
                AmberButton(
                    text = "Impor",
                    onClick = {
                        val json = importText
                        showImport = false
                        importText = ""
                        runOp("Impor gagal") { manager.importJson(instanceId, json) }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = importText.isNotBlank()
                )
            }
        ) {
            Text(
                text = "Tempel JSON hasil ekspor, atau pilih berkasnya.",
                color = Amber.Text,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
            HudJsonInput(value = importText, onValueChange = { importText = it })
            Spacer(Modifier.height(8.dp))
            AmberButton(
                text = "Pilih berkas JSON",
                onClick = { importPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                style = AmberButtonStyle.Ghost,
                icon = "share"
            )
        }
    }
}

@Composable
private fun HudEditorTopBar(onNavigateBack: () -> Unit, instanceName: String?) {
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
                description = "Kembali ke Home",
                onClick = onNavigateBack
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Outlined.DashboardCustomize,
                contentDescription = null,
                tint = AmberUi.AccentSoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.padding(end = 10.dp)) {
                Text(
                    text = "Editor HUD",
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
private fun ProfileListPane(
    profiles: List<HudProfile>,
    defaultId: String?,
    selectedId: String?,
    onCreate: () -> Unit,
    onSelect: (String) -> Unit,
    onSetDefault: (HudProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Profil HUD",
                color = AmberUi.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${profiles.size}",
                color = AmberUi.TextDim,
                fontSize = 12.sp
            )
            Spacer(Modifier.width(8.dp))
            ToolIconButton(
                icon = Icons.Outlined.Add,
                description = "Profil baru",
                onClick = onCreate,
                tint = AmberUi.AccentSoft
            )
        }
        Spacer(Modifier.height(8.dp))
        if (profiles.isEmpty()) {
            ToolMessage(
                icon = Icons.Outlined.DashboardCustomize,
                title = "Belum ada profil",
                subtitle = "Buat profil pertama: susun elemen HUD sesukamu, lalu jadikan bawaan.",
                modifier = Modifier.weight(1f),
                action = {
                    AmberButton(text = "Buat profil", onClick = onCreate, icon = "plus")
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(profiles, key = { it.id }) { profile ->
                    ToolListRow(
                        icon = Icons.Outlined.DashboardCustomize,
                        title = profile.name,
                        subtitle = "${profile.elements.size} elemen" +
                            if (profile.id == defaultId) " · Bawaan instance" else "",
                        modifier = Modifier.clickable { onSelect(profile.id) },
                        actions = {
                            ToolIconButton(
                                icon = if (profile.id == defaultId) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                description = if (profile.id == defaultId) {
                                    "Batalkan bawaan"
                                } else {
                                    "Jadikan bawaan instance"
                                },
                                onClick = { onSetDefault(profile) },
                                tint = if (profile.id == defaultId) AmberUi.AccentSoft else AmberUi.TextDim
                            )
                            if (selectedId != profile.id) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = AmberUi.TextDim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailPane(
    profile: HudProfile,
    isDefault: Boolean,
    instanceName: String?,
    onBack: (() -> Unit)?,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    onSetDefault: () -> Unit,
    onSave: (HudProfile) -> Unit
) {
    var adding by remember(profile.id) { mutableStateOf(false) }
    var selectedElementId by remember(profile.id) { mutableStateOf<String?>(null) }
    val shape = RoundedCornerShape(24.dp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .amberGlass(shape)
                    .padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onBack != null) {
                        ToolIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            description = "Kembali ke daftar profil",
                            onClick = onBack
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name,
                            color = AmberUi.Text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = (instanceName ?: "Instance") + " · ${profile.elements.size} elemen" +
                                if (isDefault) " · Bawaan" else "",
                            color = AmberUi.TextDim,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ToolIconButton(
                        icon = if (isDefault) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        description = if (isDefault) "Batalkan bawaan" else "Jadikan bawaan instance",
                        onClick = onSetDefault,
                        tint = if (isDefault) AmberUi.AccentSoft else AmberUi.TextDim
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToolIconButton(
                        icon = Icons.Outlined.Edit,
                        description = "Ganti nama",
                        onClick = onRename
                    )
                    ToolIconButton(
                        icon = Icons.Outlined.ContentCopy,
                        description = "Duplikat profil",
                        onClick = onDuplicate
                    )
                    ToolIconButton(
                        icon = Icons.Outlined.FileUpload,
                        description = "Ekspor JSON",
                        onClick = onExport
                    )
                    Spacer(Modifier.weight(1f))
                    ToolIconButton(
                        icon = Icons.Outlined.Delete,
                        description = "Hapus profil",
                        onClick = onDelete,
                        tint = AmberUi.Danger
                    )
                }
            }
        }

        item(key = "preview") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .amberGlass(shape)
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Pratinjau layar",
                        color = AmberUi.Text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "geser elemen",
                        color = AmberUi.TextDim,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                HudPreview(
                    profile = profile,
                    selectedId = selectedElementId,
                    onSelect = { selectedElementId = it },
                    onSave = { onSave(it) }
                )
            }
        }

        item(key = "elements-header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Elemen (${profile.elements.size})",
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                AmberChoicePill(
                    text = if (adding) "Tutup" else "Tambah",
                    selected = adding,
                    onClick = { adding = !adding }
                )
            }
        }

        if (adding) {
            item(key = "add-row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    HudElementCatalog.presets().forEach { preset ->
                        AmberChoicePill(
                            text = preset.label,
                            selected = false,
                            onClick = {
                                val element = HudElementCatalog.newElement(preset.kind, profile.elements)
                                if (element == null) {
                                    // Batas elemen: tidak ada yang ditambahkan diam-diam.
                                    adding = false
                                } else {
                                    onSave(profile.copy(elements = profile.elements + element))
                                    adding = false
                                }
                            }
                        )
                    }
                }
            }
        }

        if (profile.elements.isEmpty()) {
            item(key = "empty") {
                ToolMessage(
                    icon = Icons.Outlined.Widgets,
                    title = "Belum ada elemen",
                    subtitle = "Tambahkan FPS, crosshair, koordinat, atau aksi Virtual Mouse on/off.",
                    action = {
                        AmberButton(text = "Tambah elemen", onClick = { adding = true }, icon = "plus")
                    }
                )
            }
        } else {
            items(profile.elements, key = { it.id }) { element ->
                HudElementCard(
                    element = element,
                    onChange = { updated ->
                        onSave(
                            profile.copy(
                                elements = profile.elements.map { if (it.id == element.id) updated else it }
                            )
                        )
                    },
                    onDelete = {
                        onSave(profile.copy(elements = profile.elements.filterNot { it.id == element.id }))
                    }
                )
            }
        }

        item(key = "bottom") { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun HudElementCard(
    element: HudElement,
    onChange: (HudElement) -> Unit,
    onDelete: () -> Unit
) {
    // Nilai sementara selama menggeser: penyimpanan hanya sekali saat jari dilepas.
    var draft by remember(element.id) { mutableStateOf(element) }
    LaunchedEffect(element) { draft = element }

    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AmberUi.AccentSoft.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconFor(element.kind),
                    contentDescription = null,
                    tint = AmberUi.AccentSoft,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = HudElementCatalog.preset(element.kind)?.label ?: element.kind,
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = element.id,
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = element.enabled,
                onCheckedChange = { onChange(element.copy(enabled = it)) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AmberUi.Accent,
                    checkedBorderColor = AmberUi.AccentEdge,
                    uncheckedThumbColor = AmberUi.TextDim,
                    uncheckedTrackColor = AmberUi.SurfaceRaised,
                    uncheckedBorderColor = AmberUi.BorderStrong
                )
            )
            Spacer(Modifier.width(4.dp))
            ToolIconButton(
                icon = Icons.Outlined.Delete,
                description = "Hapus elemen",
                onClick = onDelete,
                tint = AmberUi.Danger
            )
        }

        if (element.enabled) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Posisi: X ${draft.xPercent.roundToInt()}% · Y ${draft.yPercent.roundToInt()}% " +
                    "(persen layar)",
                color = AmberUi.TextDim,
                fontSize = 11.5.sp
            )
            AmberSlider(
                value = { draft.xPercent },
                range = 0f..100f,
                step = 1f,
                onChange = { draft = draft.copy(xPercent = it) },
                onFinished = { if (draft != element) onChange(draft) }
            )
            AmberSlider(
                value = { draft.yPercent },
                range = 0f..100f,
                step = 1f,
                onChange = { draft = draft.copy(yPercent = it) },
                onFinished = { if (draft != element) onChange(draft) }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Ukuran ${"%.2f".format(draft.scale)}x",
                    color = AmberUi.TextDim,
                    fontSize = 11.5.sp,
                    modifier = Modifier.width(92.dp)
                )
                AmberSlider(
                    value = { draft.scale },
                    range = HudElement.MIN_SCALE..HudElement.MAX_SCALE,
                    step = 0.25f,
                    onChange = { draft = draft.copy(scale = it) },
                    onFinished = { if (draft != element) onChange(draft) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (HudElementCatalog.isVirtualMouse(element)) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    val action = element.properties[HudElementCatalog.PROPERTY_ACTION]
                    AmberChoicePill(
                        text = "Sekali tekan (on/off)",
                        selected = action != HudElementCatalog.ACTION_HOLD,
                        onClick = {
                            onChange(
                                element.copy(
                                    properties = element.properties +
                                        (HudElementCatalog.PROPERTY_ACTION to HudElementCatalog.ACTION_TOGGLE)
                                )
                            )
                        }
                    )
                    AmberChoicePill(
                        text = "Tahan",
                        selected = action == HudElementCatalog.ACTION_HOLD,
                        onClick = {
                            onChange(
                                element.copy(
                                    properties = element.properties +
                                        (HudElementCatalog.PROPERTY_ACTION to HudElementCatalog.ACTION_HOLD)
                                )
                            )
                        }
                    )
                }
                Text(
                    text = "Aksi ini tersimpan sebagai tombol kursor virtual on/off; " +
                        "renderer HUD yang menjalankannya saat game berjalan.",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

/**
 * Pratinjau HUD dalam kotak 16:9. Elemen digambar di posisi persennya (dikonversi ke piksel
 * memakai ukuran kotak yang sebenarnya) dan bisa digeser. Geseran ditampung di salinan lokal
 * lalu disimpan sekali saat jari dilepas, jadi tidak menulis berkas di setiap frame.
 */
@Composable
private fun HudPreview(
    profile: HudProfile,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onSave: (HudProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var draft by remember(profile) { mutableStateOf(profile) }
    LaunchedEffect(profile) { draft = profile }
    val chipWidthPx = with(density) { 104.dp.toPx() }
    val chipHeightPx = with(density) { 30.dp.toPx() }
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, AmberUi.BorderStrong, shape)
            .onSizeChanged { boxSize = it }
    ) {
        if (boxSize.width > 0 && boxSize.height > 0) {
            draft.elements.filter { it.enabled }.forEach { element ->
                val anchor = HudCoordinates.toScreenPoint(
                    element.xPercent, element.yPercent, boxSize.width, boxSize.height
                )
                val pos = HudCoordinates.clampInsideScreen(
                    xPercent = element.xPercent,
                    yPercent = element.yPercent,
                    elementWidthPx = chipWidthPx,
                    elementHeightPx = chipHeightPx,
                    screenWidthPx = boxSize.width,
                    screenHeightPx = boxSize.height
                )
                val x = HudCoordinates.percentToPixels(pos.x, boxSize.width) - chipWidthPx / 2f
                val y = HudCoordinates.percentToPixels(pos.y, boxSize.height) - chipHeightPx / 2f
                val selected = element.id == selectedId
                Row(
                    modifier = Modifier
                        .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                        .size(width = 104.dp, height = 30.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) AmberUi.Accent.copy(alpha = 0.55f)
                            else AmberUi.AccentSoft.copy(alpha = 0.22f)
                        )
                        .border(
                            1.dp,
                            if (selected) AmberUi.AccentEdge else AmberUi.AccentSoft.copy(alpha = 0.5f),
                            CircleShape
                        )
                        .pointerInput(element.id, boxSize) {
                            detectDragGestures(
                                onDragStart = { onSelect(element.id) },
                                onDragEnd = { onSave(draft) },
                                onDragCancel = { draft = profile }
                            ) { change, drag ->
                                change.consume()
                                if (boxSize.width > 0 && boxSize.height > 0) {
                                    val dx = drag.x / boxSize.width * 100f
                                    val dy = drag.y / boxSize.height * 100f
                                    draft = draft.copy(
                                        elements = draft.elements.map {
                                            if (it.id != element.id) it else it.copy(
                                                xPercent = HudCoordinates.clampPercent(it.xPercent + dx),
                                                yPercent = HudCoordinates.clampPercent(it.yPercent + dy)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = iconFor(element.kind),
                        contentDescription = null,
                        tint = AmberUi.Text,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = HudElementCatalog.preset(element.kind)?.label ?: element.kind,
                        color = AmberUi.Text,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Titik jangkar persen asli (sebelum dijepit) supaya terlihat bila elemen mentok tepi.
                if (anchor.x >= 0f && anchor.y >= 0f) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (anchor.x - 2f).roundToInt(),
                                    (anchor.y - 2f).roundToInt()
                                )
                            }
                            .size(4.dp)
                            .background(AmberUi.TextDim, CircleShape)
                    )
                }
            }
            if (draft.elements.none { it.enabled }) {
                Text(
                    text = "Semua elemen nonaktif",
                    color = AmberUi.TextDim,
                    fontSize = 11.5.sp,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

@Composable
private fun HudJsonInput(value: String, onValueChange: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(shape)
            .amberGlass(shape)
            .padding(12.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = "{\"id\":\"hud_...\",\"name\":\"Profil\",\"elements\":[...]}",
                color = AmberUi.TextDim.copy(alpha = 0.7f),
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(color = AmberUi.Text, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace),
            cursorBrush = SolidColor(AmberUi.AccentSoft),
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Ikon kecil per jenis elemen; jenis baru cukup memakai ikon umum. */
private fun iconFor(kind: String): ImageVector = when (kind) {
    HudElementCatalog.FPS -> Icons.Outlined.Speed
    HudElementCatalog.CROSSHAIR -> Icons.Outlined.MyLocation
    HudElementCatalog.COORDINATES -> Icons.Outlined.Place
    HudElementCatalog.KEYSTROKES -> Icons.Outlined.Keyboard
    HudElementCatalog.ACTION_VIRTUAL_MOUSE -> Icons.Outlined.Mouse
    else -> Icons.Outlined.Widgets
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
