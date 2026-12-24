package com.israadev.nuxlauncher.ui.screens

import androidx.compose.ui.res.painterResource
import com.israadev.nuxlauncher.ui.theme.amberGlass
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import java.io.File
import android.provider.OpenableColumns
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import com.israadev.nuxlauncher.ui.dialogs.NuxDownloadQueueDialog
import com.israadev.nuxlauncher.core.download.DownloadQueue
import com.israadev.nuxlauncher.core.download.DownloadStatus
import com.israadev.nuxlauncher.core.download.DownloadTask
import com.israadev.nuxlauncher.core.modpack.ModpackInstanceInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import com.israadev.nuxlauncher.ui.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.core.utils.FriendlyError
import com.israadev.nuxlauncher.core.horizon.HorizonContent
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.horizon.HorizonMods
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.*
import com.israadev.nuxlauncher.core.mods.CurseForgeApi
import com.israadev.nuxlauncher.core.mods.ModFavorites
import com.israadev.nuxlauncher.core.mods.ModUpdater
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.mods.SearchCache
import com.israadev.nuxlauncher.core.mods.WorldInfo
import com.israadev.nuxlauncher.core.mods.WorldInstaller
import com.israadev.nuxlauncher.core.mods.WorldExporter
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.*
import com.israadev.nuxlauncher.ui.dialogs.SmartModPacksPanel
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.israadev.nuxlauncher.ui.theme.NuxType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import com.israadev.nuxlauncher.ui.components.AmberSpinner
import com.israadev.nuxlauncher.ui.components.AmberWaitBar

private fun getMimeTypesForType(type: String, rust: Boolean = false): Array<String> {
    return when (type) {
        // Mod mesin Rust (.hmod) tidak punya jenis MIME resmi; pilih semua berkas lalu periksa ekstensinya
        "mods" -> if (rust) arrayOf("*/*") else arrayOf(
            "application/java-archive",
            "application/x-java-archive",
            "application/x-jar",
            "application/jar",
            "application/octet-stream"
        )
        "modpacks" -> arrayOf(
            "application/zip",
            "application/x-zip-compressed",
            "application/octet-stream"
        )
        else -> arrayOf(
            "application/zip",
            "application/x-zip-compressed"
        )
    }
}

/** Akhiran berkas mod yang diterima untuk mesin Rust selain .hmod (lihat NativeModImport). */
private val RUST_MOD_EXTENSIONS = listOf(".hnmod", ".zip", ".tar.gz", ".tgz", ".tar", ".smod")

private fun isValidExtensionForType(itemType: String, filename: String, rust: Boolean = false, starling: Boolean = false): Boolean {
    val lower = filename.lowercase()
    return when (itemType) {
        // Starling juga menerima mod native (.hnmod), arsip berisi mod (zip, tar.gz) dan .smod (hanya untuk dijelaskan); Horizon hanya .hmod
        "mods" -> if (rust) lower.endsWith(".hmod") || (starling && RUST_MOD_EXTENSIONS.any { lower.endsWith(it) }) else lower.endsWith(".jar")
        "modpacks" -> lower.endsWith(".mrpack") || lower.endsWith(".zip")
        "shaderpacks", "resourcepacks", "datapacks", "worlds" -> lower.endsWith(".zip")
        else -> false
    }
}

private fun getAllowedExtensionLabel(itemType: String, rust: Boolean = false, starling: Boolean = false): String {
    return when (itemType) {
        "mods" -> if (rust) (if (starling) ".hnmod, .hmod, .zip, .tar.gz, .smod" else ".hmod") else ".jar"
        "modpacks" -> ".mrpack, .zip"
        "shaderpacks" -> ".zip (Shaderpack)"
        "resourcepacks" -> ".zip (Resource Pack)"
        "datapacks" -> ".zip (Datapack)"
        "worlds" -> ".zip (World)"
        else -> "format yang didukung"
    }
}

private fun getFileNameFromUri(context: android.content.Context, uri: Uri): String {
    var name: String? = null
    if (uri.scheme == "content") {
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex)
                }
            }
        } catch (_: Exception) {}
    }
    if (name.isNullOrBlank()) {
        name = uri.lastPathSegment?.substringAfterLast('/')
    }
    return name ?: "unknown_file"
}

data class ModCategoryItem(val id: String, val label: String)

private val CATEGORIES_MAP = mapOf(
    "mods" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("optimization", "⚡ Optimization"),
        ModCategoryItem("technology", "⚙️ Technology"),
        ModCategoryItem("magic", "🪄 Magic"),
        ModCategoryItem("adventure", "🗺️ Adventure"),
        ModCategoryItem("utility", "🛠️ Utility"),
        ModCategoryItem("decoration", "🎨 Decoration")
    ),
    "modpacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("adventure", "🗺️ Adventure"),
        ModCategoryItem("optimization", "⚡ Optimization"),
        ModCategoryItem("technology", "⚙️ Technology"),
        ModCategoryItem("magic", "🪄 Magic"),
        ModCategoryItem("quests", "📜 Quests")
    ),
    "resourcepacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("16x", "16x"),
        ModCategoryItem("32x", "32x"),
        ModCategoryItem("simplistic", "✨ Simplistic"),
        ModCategoryItem("traditional", "🏛️ Traditional"),
        ModCategoryItem("medieval", "🏰 Medieval")
    ),
    "shaderpacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("realistic", "🌅 Realistic"),
        ModCategoryItem("stylized", "🎨 Stylized"),
        ModCategoryItem("fantasy", "🔮 Fantasy")
    ),
    "datapacks" to listOf(
        ModCategoryItem("Semua", "Semua"),
        ModCategoryItem("adventure", "🗺️ Adventure"),
        ModCategoryItem("utility", "🛠️ Utility"),
        ModCategoryItem("magic", "🪄 Magic"),
        ModCategoryItem("worldgen", "🌍 Worldgen")
    )
)

/**
 * BROWSE = jelajah dan pasang dari Modrinth (tab Mod di Home).
 * MANAGE = kelola isi instance yang terpasang (dibuka dari Ubah instance).
 */
enum class ModsMode { BROWSE, MANAGE }

// Bentuk bersama layar Mod: panel besar (catatan, keadaan kosong), baris daftar, dan kotak di dalamnya.
// Semua dari token tema editorial Ellen: sudut asimetris dengan satu sisi terpotong (chamfer).
private val ModsPanelShape = NuxSizes.ShapeEditorial
private val ModsRowShape = NuxSizes.ShapeEditorialAlt
private val ModsInnerShape = NuxSizes.ShapeSmall
private val ModsChipShape = NuxSizes.ShapeSmall

@Composable
fun ModsScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAccounts: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    mode: ModsMode = ModsMode.BROWSE,
    initialType: String = "mods",
    onOpenBrowse: (String) -> Unit = {},
    // Alat isi instance (schematic, model YSM, pembersih chunk) di layar terpisah; hanya tampil saat kelola isi.
    onOpenContentTools: () -> Unit = {},
    // Tab 01 Minecraft: membuka layar versi/instance yang sudah ada (release & snapshot), bukan daftar tiruan.
    onOpenMinecraftVersions: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val instances by InstanceManager.instances.collectAsState()
    val selectedInstance by InstanceManager.selectedInstance.collectAsState()

    // Mode: "installed" (kelola isi instance) | "browse" (jelajah Modrinth)
    val mainMode = if (mode == ModsMode.MANAGE) "installed" else "browse"

    // Mesin Rust (Horizon) memakai Mod, Shader, Resource Pack, dan World. Mod, Shader, dan Resource Pack punya
    // katalog sendiri; World sama dengan world Java, jadi memakai alur yang sama dengan instance Java.
    val rustEngine = StarlingEngine.isRust(selectedInstance?.loader)
    val starlingInstance = StarlingEngine.isEngine(selectedInstance?.loader)

    // Tab bernomor Downloads (01-09). Tab isi memakai activeType yang sama seperti rel jenis lama;
    // tab khusus (Minecraft, Optimisasi, Schematic, Favorit) punya isinya sendiri.
    // "Dunia" bisa berisi World atau Datapack: keduanya tetap bisa dipakai lewat pilihan kecil di tabnya.
    var worldKind by remember {
        mutableStateOf(if (initialType == "datapacks") "datapacks" else WorldInstaller.ITEM_TYPE)
    }
    var activeTabName by rememberSaveable { mutableStateOf(DownloadsTab.forType(initialType).name) }
    val activeTab = DownloadsTab.entries.firstOrNull { it.name == activeTabName } ?: DownloadsTab.MOD
    // Item Type: "mods" | "modpacks" | "resourcepacks" | "shaderpacks" | "datapacks" | "worlds"
    val activeTypeState = if (activeTab == DownloadsTab.WORLD) worldKind else (activeTab.itemType ?: "mods")
    // Mesin Rust belum punya katalog untuk sebagian jenis; tampilkan pesan, jangan menukar tab diam-diam.
    val rustUnsupported = rustEngine && activeTab.isContent &&
        activeTypeState != WorldInstaller.ITEM_TYPE && !HorizonContent.supports(activeTypeState)
    val activeType = activeTypeState
    // Jalur khusus mesin Rust (katalog Horizon, folder mesin). Di tab World nilainya false: pakai alur Java.
    val rustInstance = rustEngine && activeType != WorldInstaller.ITEM_TYPE

    // Favorit lokal (SharedPreferences) untuk semua jenis: hasil pencarian maupun item terpasang.
    val favoritesStore = remember { ModFavorites.Store(FavoritesPrefsStorage(context)) }
    var favorites by remember { mutableStateOf<List<ModFavorites.Entry>>(emptyList()) }
    LaunchedEffect(Unit) { favorites = favoritesStore.load() }
    fun toggleFavorite(entry: ModFavorites.Entry?) {
        if (entry == null) return
        favoritesStore.toggle(entry)
        favorites = favoritesStore.all()
    }

    // World state for Datapacks
    var worlds by remember { mutableStateOf<List<WorldInfo>>(emptyList()) }
    var selectedWorld by remember { mutableStateOf("") }
    var showWorldMenu by remember { mutableStateOf(false) }

    // Installed list state
    var installedItems by remember { mutableStateOf<List<InstalledModItem>>(emptyList()) }
    var isInstalledLoading by remember { mutableStateOf(false) }
    var installedSearch by remember { mutableStateOf("") }
    // Urutan daftar terpasang (lihat INSTALLED_SORT_OPTIONS); "name" = urutan bawaan, nama A-Z
    var installedSort by remember { mutableStateOf("name") }
    var showInstalledSortMenu by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<InstalledModItem?>(null) }

    // Perbarui semua mod (hanya tab Mod di Manajemen Mod, bukan mesin Rust)
    val modUpdate = remember(selectedInstance?.id) { ModUpdateState() }
    val autoUpdateMods = SettingsManager.settings.collectAsState().value.autoUpdateMods
    val modUpdateVisible = mainMode == "installed" && activeTab.isContent &&
        activeType == "mods" && !rustInstance && selectedInstance != null

    // Browse Modrinth state
    var browseQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var searchHits by remember { mutableStateOf<List<ModrinthSearchHit>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchErrorMessage by remember { mutableStateOf<String?>(null) }
    // Bawaan: tampilkan semua versi/loader. Saringan "Auto" (cocok dengan instance) tetap bisa
    // dipilih lewat pil Versi/Loader bila pengguna ingin daftar yang lebih sempit.
    var filterByGameVersion by remember { mutableStateOf(false) }
    var filterByLoader by remember { mutableStateOf(false) }
    var selectedSort by remember { mutableStateOf("relevance") }
    // Sumber unduhan: Modrinth atau CurseForge (butuh kunci API; lihat CurseForgeApi)
    var browseSource by remember { mutableStateOf(NuxModManager.SOURCE_MODRINTH) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var keyProblem by remember { mutableStateOf(false) }
    // World hanya ada di CurseForge (Modrinth tidak punya jenis ini), jadi sumbernya dikunci di tab World
    val worldsTab = activeType == WorldInstaller.ITEM_TYPE
    val isCurseForge = (browseSource == NuxModManager.SOURCE_CURSEFORGE || worldsTab) && !rustInstance
    // Mesin Rust: mod selalu dari katalog Horizon; shader dan resource pack dari Horizon atau Modrinth (pilihan pengguna)
    var rustSource by remember { mutableStateOf(NuxModManager.SOURCE_HORIZON) }
    val rustMods = rustInstance && activeType == HorizonContent.TYPE_MODS
    val rustHorizon = rustInstance && (rustMods || rustSource == NuxModManager.SOURCE_HORIZON)
    val activeSource = if (rustInstance) {
        if (rustHorizon) NuxModManager.SOURCE_HORIZON else NuxModManager.SOURCE_MODRINTH
    } else if (worldsTab) {
        NuxModManager.SOURCE_CURSEFORGE
    } else {
        browseSource
    }
    val sourceLabel = if (isCurseForge) "CurseForge" else if (rustHorizon) "Horizon" else "Modrinth"
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showVersionMenu by remember { mutableStateOf(false) }
    var showLoaderMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var currentPage by remember { mutableStateOf(1) }
    var totalHits by remember { mutableStateOf(0) }
    // Job pencarian yang sedang berjalan; dibatalkan saat pencarian baru dimulai atau layar ditinggalkan.
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var downloadingProjectIds by remember { mutableStateOf<Map<String, String>>(emptyMap()) } // projectId -> status

    // Detail Modal state
    var detailModalHit by remember { mutableStateOf<ModrinthSearchHit?>(null) }
    var detailProject by remember { mutableStateOf<ModrinthProject?>(null) }
    var compatibleVersions by remember { mutableStateOf<List<ModrinthVersion>>(emptyList()) }
    var selectedVersion by remember { mutableStateOf<ModrinthVersion?>(null) }
    var isDetailLoading by remember { mutableStateOf(false) }
    var isDetailInstalling by remember { mutableStateOf(false) }
    var detailProgressText by remember { mutableStateOf("") }
    var detailTab by remember { mutableStateOf("overview") } // "overview" | "versions"
    var previewGalleryUrl by remember { mutableStateOf<String?>(null) }

    // Instance switch dropdown
    var showInstanceMenu by remember { mutableStateOf(false) }

    // Load available worlds for selected instance
    fun reloadWorlds() {
        val inst = selectedInstance ?: return
        val list = NuxModManager.getInstanceWorlds(context, inst)
        worlds = list
        if (list.isNotEmpty()) {
            if (selectedWorld.isBlank() || list.none { it.folderName == selectedWorld }) {
                selectedWorld = list.first().folderName
            }
        } else {
            selectedWorld = ""
        }
    }

    // Reload installed items
    fun reloadInstalled() {
        val inst = selectedInstance ?: return
        isInstalledLoading = true
        scope.launch {
            val targetWorld = if (activeType == "datapacks") selectedWorld else null
            installedItems = NuxModManager.getInstalledItems(context, inst, activeType, targetWorld)
            isInstalledLoading = false
        }
    }

    val browseFallbackInstance = remember {
        Instance(id = "", name = "Belum ada instance", mcVersion = "1.21.4", loader = "fabric")
    }

    // Search Modrinth/CurseForge/Horizon
    fun performSearch(page: Int = 1) {
        // Tab khusus (Minecraft, Optimisasi, Schematic, Favorit) tidak punya daftar pencarian.
        if (!activeTab.isContent || rustUnsupported) return
        val inst = selectedInstance ?: browseFallbackInstance
        val hasRealInstance = selectedInstance != null
        val source = activeSource
        // Modpack membuat instance sendiri: daftarnya tidak boleh disaring oleh instance yang sedang dipilih,
        // kalau tidak hanya modpack yang cocok dengan versi/loader instance itu yang muncul.
        val isModpackTab = activeType == "modpacks"
        val cat = if (selectedCategory == "Semua") null else selectedCategory
        val useGameVersion = hasRealInstance && filterByGameVersion && !isModpackTab
        val useLoader = hasRealInstance && filterByLoader && !isModpackTab
        // Nilai saat pencarian dimulai; perubahan berikutnya membatalkan job ini (lihat onQueryChanged/LaunchedEffect).
        val queryText = browseQuery
        val itemType = activeType
        val sortIndex = selectedSort
        val cacheKey = SearchCache.key(
            source,
            itemType,
            queryText,
            cat,
            page.toString(),
            sortIndex,
            "mc=" + if (useGameVersion) inst.mcVersion else "",
            "loader=" + if (useLoader) NuxModManager.effectiveLoader(inst) else ""
        )

        // Pencarian lama dibatalkan supaya jawabannya tidak menimpa hasil pencarian baru.
        searchJob?.cancel()
        searchErrorMessage = null
        keyProblem = false

        val cached = SearchCache.get(cacheKey)
        if (cached != null) {
            searchHits = cached.hits
            totalHits = cached.totalHits
            currentPage = page
            isSearching = false
            return
        }

        isSearching = true
        searchJob = scope.launch {
            try {
                val res = NuxModManager.searchProjects(
                    query = queryText,
                    itemType = itemType,
                    instance = inst,
                    category = cat,
                    filterByGameVersion = useGameVersion,
                    page = page,
                    sortIndex = sortIndex,
                    filterByLoader = useLoader,
                    source = source
                )
                // Bisa saja dibatalkan selagi menunggu jaringan: jangan sentuh state lagi.
                if (!isActive) return@launch
                if (res.isSuccess) {
                    val data = res.getOrNull()
                    if (data != null) SearchCache.put(cacheKey, data)
                    searchHits = data?.hits ?: emptyList()
                    totalHits = data?.totalHits ?: 0
                    currentPage = page
                    searchErrorMessage = null
                } else {
                    searchHits = emptyList()
                    totalHits = 0
                    val failure = res.exceptionOrNull()
                    keyProblem = failure is CurseForgeApi.KeyException
                    searchErrorMessage = failure?.message
                        ?: "Gagal terhubung ke ${if (source == NuxModManager.SOURCE_CURSEFORGE) "CurseForge" else "Modrinth"}"
                }
            } finally {
                if (isActive) isSearching = false
            }
        }
    }

    // Saat layar ditinggalkan, hentikan pencarian yang masih berjalan.
    DisposableEffect(Unit) {
        onDispose { searchJob?.cancel() }
    }

    // Trigger reload when tab, type, world or instance changes
    LaunchedEffect(selectedInstance, activeType, mainMode, selectedWorld, filterByGameVersion, filterByLoader, selectedSort, browseSource, rustSource, activeTabName, rustUnsupported) {
        if (selectedInstance != null) {
            reloadWorlds()
            reloadInstalled()
        }
        if (mainMode == "browse" && activeTab.isContent && !rustUnsupported) {
            performSearch(1)
        } else {
            // Pindah ke tab khusus/kelola: hentikan pencarian yang masih berjalan.
            searchJob?.cancel()
        }
    }

    // Hasil pemeriksaan pembaruan jadi usang bila berkas mod berubah di luar pembaruan (diaktifkan/dinonaktifkan, dihapus)
    LaunchedEffect(installedItems, isInstalledLoading) {
        if (!isInstalledLoading) modUpdate.reconcile(installedItems.map { it.originalFilename }.toSet())
    }

    // Mode otomatis: periksa dan pasang pembaruan saat tab Mod di Manajemen Mod dibuka, paling sering sekali per 6 jam
    LaunchedEffect(selectedInstance?.id, modUpdateVisible, autoUpdateMods) {
        val inst = selectedInstance
        if (autoUpdateMods && modUpdateVisible && inst != null && !modUpdate.busy && ModUpdater.isAutoCheckDue(context, inst.id)) {
            modUpdate.startCheck(context, inst, scope, applyAfterCheck = true, onChanged = { reloadInstalled() })
        }
    }

    // Debounce search query
    var queryDebounceJob by remember { mutableStateOf<Job?>(null) }
    fun onQueryChanged(newQuery: String) {
        browseQuery = newQuery
        // Hasil untuk kata kunci lama tidak boleh muncul selagi menunggu jeda ketik.
        searchJob?.cancel()
        queryDebounceJob?.cancel()
        queryDebounceJob = scope.launch {
            delay(300)
            currentPage = 1
            performSearch(1)
        }
    }

    var isImportingModpack by remember { mutableStateOf(false) }
    var modpackImportStatus by remember { mutableStateOf("") }
    var modpackImportCurrent by remember { mutableStateOf(0) }
    var modpackImportTotal by remember { mutableStateOf(0) }
    var modpackImportName by remember { mutableStateOf("") }
    var modpackImportJob by remember { mutableStateOf<Job?>(null) }

    // Voice Chat (dikompilasi ke dalam mesin) memakai mikrofon. Mesin Amber tidak punya server pembangun yang memberi
    // tahu aktivitas mesin izin apa yang dibutuhkan mod, jadi izinnya ditanyakan di sini saat mod dinyalakan.
    val micPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "Izin mikrofon ditolak: Voice Chat tidak bisa menangkap suaramu. Beri izinnya di pengaturan Android bila berubah pikiran.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // File Picker for local addon import with strict extension filtering and modpack extraction
    // Ekspor world: pemilih lokasi simpan, lalu world dibungkus .zip di sana (lihat WorldExporter)
    var worldToExport by remember { mutableStateOf<InstalledModItem?>(null) }
    var exportingWorld by remember { mutableStateOf<String?>(null) }
    val exportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        val item = worldToExport
        worldToExport = null
        if (uri != null && item != null) {
            exportingWorld = item.originalFilename
            Toast.makeText(context, "Mengekspor world... bisa lama bila dunianya besar", Toast.LENGTH_LONG).show()
            WorldExporter.export(context, File(item.filePath), uri) { result ->
                exportingWorld = null
                val message = when (result) {
                    is WorldExporter.Result.Done -> "World diekspor."
                    is WorldExporter.Result.Failed -> result.message
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri>? ->
        if (!uris.isNullOrEmpty() && selectedInstance != null) {
            val inst = selectedInstance!!
            val appContext = context.applicationContext
            modpackImportJob = scope.launch {
                val targetWorld = if (activeType == "datapacks") selectedWorld else null

                // 1. Filter file berdasarkan ekstensi yang di-support
                val validUris = mutableListOf<Pair<Uri, String>>()
                val rejectedNames = mutableListOf<String>()

                for (uri in uris) {
                    val fileName = getFileNameFromUri(context, uri)
                    if (isValidExtensionForType(activeType, fileName, rustInstance, starlingInstance)) {
                        validUris.add(Pair(uri, fileName))
                    } else {
                        rejectedNames.add(fileName)
                    }
                }

                if (rejectedNames.isNotEmpty()) {
                    val hint = getAllowedExtensionLabel(activeType, rustInstance, starlingInstance)
                    val msg = if (rejectedNames.size == 1) {
                        "File \"${rejectedNames.first()}\" diabaikan! Format yang didukung untuk $activeType hanya $hint"
                    } else {
                        "${rejectedNames.size} file diabaikan karena format tidak didukung ($hint)!"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }

                if (validUris.isEmpty()) return@launch

                // 2. Import file yang valid
                if (activeType == WorldInstaller.ITEM_TYPE) {
                    isImportingModpack = true
                    var importedWorlds = 0
                    var failedFiles = 0
                    var lastWorld = ""
                    var lastError: String? = null

                    for ((uri, fileName) in validUris) {
                        modpackImportName = fileName
                        modpackImportStatus = "Menyalin file $fileName..."
                        modpackImportCurrent = 0
                        modpackImportTotal = 0

                        val importRes = NuxModManager.importLocalFile(
                            context = context,
                            instance = inst,
                            itemType = activeType,
                            uri = uri,
                            onProgress = { statusText, cur, tot ->
                                modpackImportStatus = statusText
                                modpackImportCurrent = cur
                                modpackImportTotal = tot
                            }
                        )

                        if (importRes.isSuccess) {
                            // Nama world yang dibuat dipisah baris baru (satu arsip bisa berisi beberapa world)
                            val names = importRes.getOrNull().orEmpty().split("\n").filter { it.isNotBlank() }
                            importedWorlds += names.size
                            lastWorld = names.lastOrNull().orEmpty()
                        } else {
                            failedFiles++
                            lastError = importRes.exceptionOrNull()?.message
                        }
                    }

                    isImportingModpack = false
                    reloadInstalled()

                    if (importedWorlds > 0 && failedFiles > 0) {
                        Toast.makeText(
                            context,
                            "Berhasil mengimpor $importedWorlds world, $failedFiles file gagal diimpor!",
                            Toast.LENGTH_LONG
                        ).show()
                    } else if (importedWorlds == 1 && lastWorld.isNotBlank()) {
                        Toast.makeText(context, "World \"$lastWorld\" berhasil diimpor!", Toast.LENGTH_SHORT).show()
                    } else if (importedWorlds > 0) {
                        Toast.makeText(context, "Berhasil mengimpor $importedWorlds world!", Toast.LENGTH_SHORT).show()
                    } else if (lastError != null) {
                        Toast.makeText(context, "Gagal mengimpor world: $lastError", Toast.LENGTH_LONG).show()
                    }
                } else if (activeType == "modpacks") {
                    val freeBytes = context.filesDir.usableSpace
                    val minBytes = 500L * 1024L * 1024L
                    if (freeBytes in 1 until minBytes) {
                        Toast.makeText(
                            context,
                            "Ruang penyimpanan terlalu rendah (butuh minimal 500 MB) untuk memasang modpack. Sisa ruang: ${freeBytes / (1024L * 1024L)} MB.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                    isImportingModpack = true
                    var successCount = 0
                    var lastError: String? = null

                    for ((uri, fileName) in validUris) {
                        modpackImportName = fileName
                        modpackImportStatus = "Membaca arsip modpack..."
                        modpackImportCurrent = 0
                        modpackImportTotal = 0

                        // Modpack tidak pernah dipasang ke instance yang sedang dipilih: selalu buat instance baru
                        // dengan versi Minecraft dan loader sesuai metadata arsip.
                        val importRes = ModpackInstanceInstaller.installFromUri(
                            context = appContext,
                            uri = uri,
                            displayName = fileName,
                            onProgress = { statusText, cur, tot ->
                                modpackImportStatus = statusText
                                modpackImportCurrent = cur
                                modpackImportTotal = tot
                            },
                            onComplete = { ok ->
                                scope.launch(Dispatchers.Main) {
                                    if (ok) {
                                        Toast.makeText(appContext, "Modpack terpasang di instance baru.", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(appContext, "Pemasangan modpack belum selesai. Tekan UNDUH di Beranda untuk melanjutkan.", Toast.LENGTH_LONG).show()
                                    }
                                    reloadInstalled()
                                }
                            }
                        )

                        if (importRes.isSuccess) {
                            successCount++
                        } else {
                            lastError = importRes.exceptionOrNull()?.message
                        }
                    }

                    isImportingModpack = false
                    reloadInstalled()

                    if (successCount > 0) {
                        Toast.makeText(
                            context,
                            "Menyiapkan $successCount instance modpack baru. Pemasangan selesai di Beranda.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (lastError != null) {
                        Toast.makeText(
                            context,
                            "Gagal mengimpor modpack: $lastError",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    }
                } else {
                    var successCount = 0
                    var lastError: String? = null

                    for ((uri, _) in validUris) {
                        val importRes = NuxModManager.importLocalFile(
                            context = context,
                            instance = inst,
                            itemType = activeType,
                            uri = uri,
                            worldName = targetWorld
                        )
                        if (importRes.isSuccess) {
                            successCount++
                        } else {
                            lastError = importRes.exceptionOrNull()?.message
                        }
                    }

                    reloadInstalled()

                    if (successCount > 0) {
                        Toast.makeText(
                            context,
                            "Berhasil mengimpor $successCount file $activeType!",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (lastError != null) {
                        Toast.makeText(
                            context,
                            "Gagal mengimpor file: $lastError",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    // Apakah hasil pencarian ini sudah terpasang di instance aktif
    fun isHitInstalled(hit: ModrinthSearchHit): Boolean = installedItems.any { inst ->
        // Modul bawaan mesin Rust bukan hasil katalog; hanya berkas .hmod yang dihitung
        if (rustMods && !HorizonMods.removable(inst)) return@any false
        val titleMatches = inst.name.equals(hit.title, ignoreCase = true)
        val slugMatches = !hit.slug.isNullOrBlank() && inst.filename.contains(hit.slug, ignoreCase = true)
        val idMatches = inst.id.equals(hit.projectId, ignoreCase = true)
        titleMatches || slugMatches || idMatches
    }

    // Entri favorit dari hasil pencarian atau item terpasang; id-nya stabil per jenis.
    fun favoriteForHit(hit: ModrinthSearchHit): ModFavorites.Entry? = ModFavorites.entry(
        id = ModFavorites.hitId(activeType, hit.projectId),
        type = activeType,
        title = hit.title,
        subtitle = hit.author ?: hit.description.orEmpty(),
        iconUrl = hit.iconUrl.orEmpty()
    )

    fun favoriteForInstalled(item: InstalledModItem): ModFavorites.Entry? {
        val inst = selectedInstance ?: return null
        return ModFavorites.entry(
            id = ModFavorites.installedId(inst.id, activeType, item.originalFilename),
            type = activeType,
            title = item.name,
            subtitle = item.filename
        )
    }

    fun selectTab(tab: DownloadsTab) {
        activeTabName = tab.name
        selectedCategory = "Semua"
        currentPage = 1
    }

    // Membuka favorit: pindah ke tab jenisnya lalu cari judulnya (atau saring daftar terpasang).
    fun openFavorite(entry: ModFavorites.Entry) {
        val tab = DownloadsTab.forType(entry.type)
        val sameTab = tab.name == activeTabName
        if (entry.type == "datapacks") {
            worldKind = "datapacks"
        } else if (tab == DownloadsTab.WORLD) {
            worldKind = WorldInstaller.ITEM_TYPE
        }
        activeTabName = tab.name
        if (mainMode == "installed") {
            installedSearch = entry.title
        } else {
            browseQuery = entry.title
            if (sameTab) performSearch(1)
        }
    }

    // Buka jendela detail untuk satu proyek Modrinth
    fun openDetail(hit: ModrinthSearchHit) {
        val inst = selectedInstance ?: browseFallbackInstance
        detailModalHit = hit
        detailProject = null
        detailTab = "overview"
        compatibleVersions = emptyList()
        selectedVersion = null
        isDetailLoading = true
        scope.launch {
            val pRes = NuxModManager.getProjectDetails(hit.projectId, horizon = rustHorizon)
            val vRes = NuxModManager.getCompatibleVersions(hit.projectId, inst, activeType, source = activeSource)
            detailProject = pRes.getOrNull()
            val vers = vRes.getOrNull() ?: emptyList()
            compatibleVersions = vers
            selectedVersion = vers.firstOrNull()
            isDetailLoading = false
        }
    }

    // Pasang cepat dari daftar (versi paling cocok + dependensi)
    fun quickInstall(hit: ModrinthSearchHit) {
        val inst = selectedInstance
        // Modpack membuat instance sendiri dari metadata arsipnya: tidak perlu instance terpilih.
        if (inst == null && activeType != "modpacks") {
            Toast.makeText(context, Tr.t("Buat instance di Beranda sebelum memasang!"), Toast.LENGTH_SHORT).show()
            return
        }
        val appContext = context.applicationContext
        val taskId = "mod:${hit.projectId}:${System.currentTimeMillis()}"
        downloadingProjectIds = downloadingProjectIds + (hit.projectId to "Menunggu antrean...")
        DownloadQueue.enqueue(
            DownloadTask(
                id = taskId,
                name = hit.title,
                url = "modrinth://${hit.projectId}",
                // Modpack tidak menulis ke instance mana pun; pakai jalur cache supaya pembersihan .part aman.
                dest = inst?.id ?: File(context.cacheDir, "modpack-queue").absolutePath,
                status = DownloadStatus.QUEUED
            )
        ) { _, report ->
            try {
                report(0f, 0L)
                downloadingProjectIds = downloadingProjectIds + (hit.projectId to "Mencari versi...")
                // Untuk modpack, semua versi ditampilkan: tidak disaring oleh instance yang sedang dipilih.
                val versionInstance = if (activeType == "modpacks") null else inst
                val vRes = NuxModManager.getCompatibleVersions(hit.projectId, versionInstance, activeType, source = activeSource)
                val compList = vRes.getOrNull()
                if (compList.isNullOrEmpty()) {
                    val failure = vRes.exceptionOrNull()
                    if (failure is CurseForgeApi.KeyException) {
                        withContext(Dispatchers.Main) { showKeyDialog = true }
                    }
                    throw failure ?: IllegalStateException(
                        if (rustInstance) HorizonContent.MSG_NO_ZIP
                        else if (inst != null) "Tidak ada versi cocok untuk ${inst.mcVersion}!"
                        else "Tidak ada versi yang tersedia!"
                    )
                }

                val targetVer = compList.first()
                if (activeType == "modpacks") {
                    // Modpack selalu mendapat instance baru; instance terpilih tidak diubah isinya.
                    downloadingProjectIds = downloadingProjectIds + (hit.projectId to "Mengunduh arsip modpack...")
                    val archiveRes = NuxModManager.downloadModpackArchive(appContext, targetVer) { status ->
                        downloadingProjectIds = downloadingProjectIds + (hit.projectId to status)
                        report(0.3f, 0L)
                    }
                    val archive = archiveRes.getOrNull()
                        ?: throw (archiveRes.exceptionOrNull() ?: IllegalStateException("Gagal mengunduh modpack"))
                    val res = ModpackInstanceInstaller.createAndInstall(
                        context = appContext,
                        archive = archive,
                        displayName = hit.title,
                        onProgress = { status, cur, total ->
                            downloadingProjectIds = downloadingProjectIds + (hit.projectId to status)
                            if (total > 0) report(0.3f + 0.7f * cur / total, cur.toLong())
                        },
                        onComplete = { ok ->
                            scope.launch(Dispatchers.Main) {
                                if (ok) Toast.makeText(appContext, "Modpack ${hit.title} terpasang di instance baru.", Toast.LENGTH_LONG).show()
                                else Toast.makeText(appContext, "Pemasangan modpack belum selesai. Tekan UNDUH di Beranda untuk melanjutkan.", Toast.LENGTH_LONG).show()
                                reloadInstalled()
                            }
                        }
                    )
                    res.getOrNull() ?: throw (res.exceptionOrNull() ?: IllegalStateException("Gagal menyiapkan instance modpack"))
                    report(1f, 1L)
                    return@enqueue
                }
                downloadingProjectIds = downloadingProjectIds + (hit.projectId to "Mengunduh...")
                val targetWorld = if (activeType == "datapacks") selectedWorld else null
                val downRes = NuxModManager.downloadVersionAndDependencies(
                    context = appContext,
                    instance = inst ?: throw IllegalStateException("Pilih instance dulu"),
                    version = targetVer,
                    itemType = activeType,
                    worldName = targetWorld,
                    onProgress = { status ->
                        downloadingProjectIds = downloadingProjectIds + (hit.projectId to status)
                        report(0.5f, 0L)
                    }
                )

                val downloaded = downRes.getOrNull()
                    ?: throw (downRes.exceptionOrNull() ?: IllegalStateException("Gagal mengunduh"))

                val depCount = (downloaded.size - 1).coerceAtLeast(0)
                val msg = if (activeType == WorldInstaller.ITEM_TYPE) {
                    // Untuk world, daftar hasil berisi nama folder world yang dibuat (bukan dependensi)
                    if (downloaded.size > 1) "Berhasil memasang ${downloaded.size} world dari ${hit.title}!"
                    else "World ${hit.title} berhasil dipasang!"
                } else if (activeType == "modpacks") {
                    "Modpack ${hit.title} berhasil dipasang!"
                } else if (depCount > 0) {
                    "Berhasil memasang ${hit.title} beserta $depCount dependensi!"
                } else {
                    "Berhasil memasang ${hit.title}!"
                }
                report(1f, (downloaded.size).toLong())
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                    reloadInstalled()
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, "Gagal mengunduh. " + FriendlyError.describe(e).message, Toast.LENGTH_LONG).show()
                }
                throw e
            } finally {
                downloadingProjectIds = downloadingProjectIds - hit.projectId
            }
        }
    }

    // Pasang dari jendela detail (versi yang dipilih)
    fun installFromDetail(hit: ModrinthSearchHit) {
        val ver = selectedVersion ?: compatibleVersions.firstOrNull()
        val inst = selectedInstance
        if (inst == null && activeType != "modpacks") {
            Toast.makeText(context, Tr.t("Buat instance di Beranda sebelum memasang!"), Toast.LENGTH_SHORT).show()
            return
        }
        if (ver == null) return
        val appContext = context.applicationContext
        val taskId = "mod-detail:${hit.projectId}:${System.currentTimeMillis()}"
        isDetailInstalling = true
        detailProgressText = "Menunggu antrean..."
        DownloadQueue.enqueue(
            DownloadTask(
                id = taskId,
                name = hit.title,
                url = "modrinth://${hit.projectId}",
                dest = inst?.id ?: File(context.cacheDir, "modpack-queue").absolutePath,
                status = DownloadStatus.QUEUED
            )
        ) { _, report ->
            try {
                report(0f, 0L)
                if (activeType == "modpacks") {
                    detailProgressText = "Mengunduh arsip modpack..."
                    val archiveRes = NuxModManager.downloadModpackArchive(appContext, ver) { status ->
                        detailProgressText = status
                        report(0.3f, 0L)
                    }
                    val archive = archiveRes.getOrNull()
                        ?: throw (archiveRes.exceptionOrNull() ?: IllegalStateException("Gagal mengunduh modpack"))
                    val res = ModpackInstanceInstaller.createAndInstall(
                        context = appContext,
                        archive = archive,
                        displayName = hit.title,
                        onProgress = { status, cur, total ->
                            detailProgressText = status
                            if (total > 0) report(0.3f + 0.7f * cur / total, cur.toLong())
                        },
                        onComplete = { ok ->
                            scope.launch(Dispatchers.Main) {
                                if (ok) Toast.makeText(appContext, "Modpack ${hit.title} terpasang di instance baru.", Toast.LENGTH_LONG).show()
                                else Toast.makeText(appContext, "Pemasangan modpack belum selesai. Tekan UNDUH di Beranda untuk melanjutkan.", Toast.LENGTH_LONG).show()
                                reloadInstalled()
                            }
                        }
                    )
                    res.getOrNull() ?: throw (res.exceptionOrNull() ?: IllegalStateException("Gagal menyiapkan instance modpack"))
                    report(1f, 1L)
                    return@enqueue
                }
                val targetWorld = if (activeType == "datapacks") selectedWorld else null
                val res = NuxModManager.downloadVersionAndDependencies(
                    context = appContext,
                    instance = inst ?: throw IllegalStateException("Pilih instance dulu"),
                    version = ver,
                    itemType = activeType,
                    worldName = targetWorld,
                    onProgress = { status ->
                        detailProgressText = status
                        report(0.5f, 0L)
                    }
                )
                val files = res.getOrNull() ?: throw (res.exceptionOrNull() ?: IllegalStateException("Gagal mengunduh"))
                val depCount = (files.size - 1).coerceAtLeast(0)
                val msg = if (activeType == WorldInstaller.ITEM_TYPE) {
                    if (files.size > 1) "Berhasil memasang ${files.size} world dari ${hit.title}!"
                    else "World ${hit.title} berhasil dipasang!"
                } else if (activeType == "modpacks") {
                    "Modpack ${hit.title} berhasil dipasang!"
                } else if (depCount > 0) {
                    "Berhasil memasang ${hit.title} beserta $depCount dependensi!"
                } else {
                    "Berhasil memasang ${hit.title}!"
                }
                report(1f, files.size.toLong())
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
                    reloadInstalled()
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, "Gagal mengunduh. " + FriendlyError.describe(e).message, Toast.LENGTH_LONG).show()
                }
                throw e
            } finally {
                isDetailInstalling = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)
    ) {
        val sourceOrActionPill: @Composable () -> Unit = {
            if (mainMode == "browse") {
                if (!rustInstance && !worldsTab) ModsSourcePill(
                    selectedSource = browseSource,
                    onSelect = { src ->
                        // Tanpa kunci: selalu buka dialog kunci, bukan pindah sumber (walau CurseForge sudah dipilih).
                        if (src == NuxModManager.SOURCE_CURSEFORGE && !CurseForgeApi.isConfigured()) {
                            showKeyDialog = true
                        } else if (src != browseSource) {
                            browseSource = src
                            selectedCategory = "Semua"
                            selectedSort = "relevance"
                            currentPage = 1
                        }
                    }
                ) else if (rustInstance && !rustMods) {
                    // Shader dan resource pack mesin Rust: katalog Horizon atau Modrinth (mod hanya dari Horizon)
                    RustSourcePill(
                        selectedSource = rustSource,
                        onSelect = { src ->
                            if (src != rustSource) {
                                rustSource = src
                                selectedCategory = "Semua"
                                selectedSort = "relevance"
                                currentPage = 1
                            }
                        }
                    )
                }
            } else {
                ModsActionPill(
                    onAdd = { onOpenBrowse(activeType) },
                    onImport = {
                        if (selectedInstance == null) {
                            Toast.makeText(context, "Pilih instance terlebih dahulu!", Toast.LENGTH_SHORT).show()
                        } else {
                            filePicker.launch(getMimeTypesForType(activeType, rustInstance))
                        }
                    }
                )
            }
        }

        // =========================================================================
        // BARIS ATAS: navigasi (kembali, jenis, akun, pengaturan) | pencarian
        // =========================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AmberNavPill(
                active = "mods",
                // Tab khusus memakai namanya sendiri; tab isi memakai label jenis yang sama seperti dulu.
                activeLabel = if (activeTab.isContent) modsTypeShortLabel(activeType) else activeTab.label,
                activeIcon = when {
                    activeTab == DownloadsTab.FAVORITE -> Icons.Outlined.Star
                    activeTab == DownloadsTab.MINECRAFT -> Icons.Outlined.Public
                    activeTab == DownloadsTab.SCHEMATIC -> Icons.Outlined.Schema
                    activeTab == DownloadsTab.OPTIMIZATION -> Icons.Outlined.Bolt
                    mainMode == "installed" -> Icons.Outlined.Inventory2
                    else -> Icons.Outlined.FileDownload
                },
                onBack = onNavigateBack,
                onMods = {},
                onAccounts = onOpenAccounts,
                onSettings = onOpenSettings
            )
            // Tab khusus tanpa daftar tidak menampilkan kolom cari; Favorit memakainya untuk menyaring daftar.
            if (activeTab.isContent || activeTab == DownloadsTab.FAVORITE) {
                AmberSearchPill(
                    value = if (activeTab == DownloadsTab.FAVORITE || mainMode == "browse") browseQuery else installedSearch,
                    onValueChange = {
                        when {
                            activeTab == DownloadsTab.FAVORITE -> browseQuery = it
                            mainMode == "browse" -> onQueryChanged(it)
                            else -> installedSearch = it
                        }
                    },
                    placeholder = when {
                        activeTab == DownloadsTab.FAVORITE -> "Cari di ${favorites.size} favorit..."
                        mainMode == "browse" -> modsSearchPlaceholder(activeType)
                        else -> "Cari di ${installedItems.size} item..."
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (selectedInstance == null && mainMode != "browse") {
            ModsMessage(
                icon = Icons.Outlined.ExtensionOff,
                title = "Belum ada instance",
                subtitle = "Pilih atau buat instance di Home untuk mulai memasang mod.",
                actionLabel = "Kembali ke Home",
                onAction = { onNavigateBack() }
            )
            return
        }

        val currentInst = selectedInstance ?: browseFallbackInstance
        val categories = CATEGORIES_MAP[activeType] ?: listOf(ModCategoryItem("Semua", "Semua"))
        val selectedCategoryLabel = categories.firstOrNull { it.id == selectedCategory }?.label ?: "Semua"
        val sortOptions = if (isCurseForge) MODS_SORT_OPTIONS_CF else MODS_SORT_OPTIONS
        val selectedSortLabel = sortOptions.firstOrNull { it.first == selectedSort }?.second ?: "Relevansi"

        // =========================================================================
        // PITA FILTER: sumber (Modrinth/CurseForge/Horizon) + tab bernomor 01-09
        // dalam satu baris yang bisa digeser. Logika pilihan jenis tetap sama.
        // =========================================================================
        ModsFilterBand(
            source = sourceOrActionPill,
            showSource = activeTab.isContent && !rustUnsupported,
            activeTab = activeTab,
            onTabSelect = { selectTab(it) }
        )

        // =========================================================================
        // ISI: filter + daftar memakai lebar penuh (pita jenis ada di atas)
        // =========================================================================
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Filter (bisa digeser ke samping bila layar sempit)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    val rowMinWidth = maxWidth
                    // Bar "Perbarui semua mod" duduk sebaris dengan pil Instance bila cukup lebar, supaya daftar mod
                    // dapat ruang vertikal lebih. Di layar sempit ia jadi satu baris ringkas tepat di atas pil.
                    // Pil urutan ikut sebaris, jadi ambang lebarnya sedikit lebih besar dari sebelumnya (560dp).
                    val updateInline = modUpdateVisible && rowMinWidth >= 600.dp
                    // Bar hanya melebar bila punya judul/kabar; keadaan diam cukup selebar isinya.
                    val barFills = modUpdate.hasStatus
                    val updateBar: @Composable (Modifier) -> Unit = { barModifier ->
                        ModUpdateBar(
                            state = modUpdate,
                            autoEnabled = autoUpdateMods,
                            onCheck = {
                                modUpdate.startCheck(context, currentInst, scope, applyAfterCheck = false, onChanged = { reloadInstalled() })
                            },
                            onApplyAll = {
                                modUpdate.startApply(context, currentInst, scope, onChanged = { reloadInstalled() })
                            },
                            onCancel = { modUpdate.cancel() },
                            onAutoChange = { on ->
                                SettingsManager.updateSettings(context, SettingsManager.settings.value.copy(autoUpdateMods = on))
                            },
                            modifier = barModifier
                        )
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (modUpdateVisible && !updateInline) {
                            updateBar(
                                (if (barFills) Modifier.fillMaxWidth() else Modifier)
                                    .padding(bottom = 8.dp)
                            )
                        }
                        Row(
                            modifier = if (updateInline) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .widthIn(min = rowMinWidth)
                            },
                            horizontalArrangement = if (updateInline) {
                                Arrangement.spacedBy(9.dp)
                            } else {
                                Arrangement.spacedBy(9.dp, Alignment.End)
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (updateInline) {
                                if (barFills) {
                                    updateBar(Modifier.weight(1f))
                                } else {
                                    updateBar(Modifier)
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                            if (activeTab.isContent) {
                                if (mainMode == "installed" && !worldsTab) {
                                    AmberFilterPill(
                                        // Sama seperti pil Instance: label dibuang pada lebar sedang agar bar tidak terdesak.
                                        label = if (updateInline && rowMinWidth < 760.dp) "" else "Urutkan",
                                        value = installedSortShortLabel(installedSort),
                                        onClick = { showInstalledSortMenu = true }
                                    )
                                }
                                AmberFilterPill(
                                    // Sebaris dengan bar, label dibuang pada lebar sedang agar judul bar tidak terpotong.
                                    label = if (updateInline && rowMinWidth < 680.dp) "" else "Instance",
                                    value = currentInst.name,
                                    showChevron = mainMode == "browse" && instances.size > 1,
                                    onClick = { if (mainMode == "browse" && instances.size > 1) showInstanceMenu = true }
                                )

                                if (activeType == "datapacks") {
                                    AmberFilterPill(
                                        label = "World",
                                        value = if (worlds.isNotEmpty()) selectedWorld else "Tidak ada world",
                                        showChevron = worlds.isNotEmpty(),
                                        onClick = { if (worlds.isNotEmpty()) showWorldMenu = true }
                                    )
                                }

                                if (activeTab == DownloadsTab.WORLD) {
                                    // Satu tab Dunia untuk dua isi: world dan datapack (mis. dari impor atau menu lama).
                                    AmberFilterPill(
                                        label = "Isi",
                                        value = if (worldKind == "datapacks") "Datapack" else "Dunia",
                                        onClick = {
                                            worldKind = if (worldKind == "datapacks") WorldInstaller.ITEM_TYPE else "datapacks"
                                            selectedCategory = "Semua"
                                            currentPage = 1
                                        }
                                    )
                                }

                                if (mainMode == "browse") {
                                    // Kategori CurseForge berbeda dari Modrinth, jadi pilihan kategori hanya untuk Modrinth
                                    if (!isCurseForge && !rustHorizon) {
                                        AmberFilterPill(
                                            label = "Kategori",
                                            value = modsPlainLabel(selectedCategoryLabel),
                                            onClick = { showCategoryMenu = true }
                                        )
                                    }
                                    // Shader, resource pack, dan modpack tidak disaring per versi game/loader
                                    if (!rustInstance && activeType != "modpacks") {
                                        AmberFilterPill(
                                            label = "Versi",
                                            value = if (filterByGameVersion) "Auto" else "Semua",
                                            onClick = { showVersionMenu = true }
                                        )
                                    }
                                    if (!rustInstance && activeType == "mods") {
                                        AmberFilterPill(
                                            label = "Loader",
                                            value = if (filterByLoader) "Auto" else "Semua",
                                            onClick = { showLoaderMenu = true }
                                        )
                                    }
                                    AmberFilterPill(
                                        label = "Urutkan",
                                        value = selectedSortLabel,
                                        onClick = { showSortMenu = true }
                                    )
                                }
                            } else if (activeTab == DownloadsTab.OPTIMIZATION) {
                                // Saran optimasi memakai instance aktif; pilihannya tetap bisa diganti dari sini.
                                AmberFilterPill(
                                    label = "Instance",
                                    value = currentInst.name,
                                    showChevron = mainMode == "browse" && instances.size > 1,
                                    onClick = { if (mainMode == "browse" && instances.size > 1) showInstanceMenu = true }
                                )
                            }
                            // Kunci API CurseForge tetap bisa dibuka dari area atas Downloads (kolom isian disamarkan).
                            if (!rustInstance) {
                                ModsIconButton(
                                    icon = Icons.Outlined.VpnKey,
                                    description = "Kunci API CurseForge",
                                    onClick = { showKeyDialog = true },
                                    tint = if (CurseForgeApi.isConfigured()) AmberUi.SecondarySoft else AmberUi.TextDim
                                )
                            }
                            ModsIconButton(
                                icon = Icons.Outlined.Download,
                                description = "Antrian unduhan",
                                onClick = { showQueueDialog = true },
                                tint = AmberUi.TextDim
                            )
                        }
                    }
                }

                // Tab khusus punya isinya sendiri; tab isi memakai daftar di bawah.
                if (activeTab == DownloadsTab.MINECRAFT) {
                    DownloadsMinecraftTab(
                        instances = instances,
                        selected = selectedInstance,
                        onOpenVersions = onOpenMinecraftVersions
                    )
                } else if (activeTab == DownloadsTab.OPTIMIZATION) {
                    DownloadsOptimizationTab(
                        instance = selectedInstance,
                        onInstalled = { reloadInstalled() },
                        onBackHome = onNavigateBack
                    )
                } else if (activeTab == DownloadsTab.SCHEMATIC) {
                    DownloadsSchematicTab(onOpenContentTools = onOpenContentTools)
                } else if (activeTab == DownloadsTab.FAVORITE) {
                    DownloadsFavoritesTab(
                        favorites = favorites,
                        query = browseQuery,
                        onOpen = { openFavorite(it) },
                        onRemove = { toggleFavorite(it) }
                    )
                } else if (rustUnsupported) {
                    ModsMessage(
                        icon = Icons.Outlined.ExtensionOff,
                        title = Tr.t("Jenis ini belum didukung mesin Rust"),
                        subtitle = Tr.t("Coba tab Mod, Shader pack, Resource pack, atau Dunia."),
                        actionLabel = Tr.t("Buka Shader pack"),
                        onAction = { selectTab(DownloadsTab.SHADER) }
                    )
                } else {
                    if (rustInstance) {
                        RustNotice(type = activeType, horizon = rustHorizon, starling = starlingInstance)
                    }
                // Impor mod dari link GitHub, lalu Compile mod native lewat layanan GitHub (kartu Compile hanya tampil bila
                // alamat layanannya diisi di aplikasi).
                if (rustMods && starlingInstance && mainMode == "installed") {
                    RustGithubImportCard(instance = selectedInstance, onChanged = { reloadInstalled() })
                    RustCompileCard(refreshKey = installedItems, onChanged = { reloadInstalled() })
                }

                // =====================================================================
                // DAFTAR
                // =====================================================================
                if (mainMode == "installed") {
                    val filteredInstalled = remember(installedItems, installedSearch, installedSort) {
                        val searched = if (installedSearch.isBlank()) installedItems
                        else installedItems.filter {
                            it.name.contains(installedSearch, ignoreCase = true) ||
                                it.filename.contains(installedSearch, ignoreCase = true)
                        }
                        sortInstalledItems(searched, installedSort)
                    }

                    if (isInstalledLoading) {
                        ModsLoading()
                    } else if (filteredInstalled.isEmpty()) {
                        ModsMessage(
                            icon = Icons.Outlined.FolderOpen,
                            title = if (activeType == "datapacks" && worlds.isEmpty())
                                "Belum ada world di instance ini. Buka game untuk membuat world terlebih dahulu."
                            else if (installedSearch.isBlank() && worldsTab)
                                "Belum ada world di instance ini. Unduh dari CurseForge atau impor file .zip."
                            else if (installedSearch.isBlank())
                                "Belum ada ${activeType} terpasang di instance ini"
                            else "Tidak ada item yang cocok",
                            actionLabel = if (worldsTab) "Jelajahi CurseForge" else "Jelajahi Modrinth",
                            onAction = { onOpenBrowse(activeType) }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            // Kunci dari nama berkas asli (unik per folder). Jangan pakai `id`: namanya tanpa ".disabled",
                            // jadi "X.jar" dan "X.jar.disabled" yang sama-sama ada di folder mods kembar kuncinya dan
                            // LazyColumn melempar "Key ... was already used" lalu launcher menutup diri.
                            items(filteredInstalled, key = { it.originalFilename }) { item ->
                                val rustModItem = rustInstance && activeType == HorizonContent.TYPE_MODS
                                val favoriteEntry = favoriteForInstalled(item)
                                InstalledItemRow(
                                    item = item,
                                    isFavorite = favoriteEntry != null && favorites.any { it.id == favoriteEntry.id },
                                    onFavorite = if (favoriteEntry != null) {
                                        { toggleFavorite(favoriteEntry) }
                                    } else {
                                        null
                                    },
                                    deletable = !rustModItem || HorizonMods.removable(item),
                                    subtitle = if (worldsTab && exportingWorld == item.originalFilename) {
                                        "Mengekspor..."
                                    } else if (worldsTab) {
                                        // World: tanggal terakhir dimainkan (disimpan di kolom versi) dan ukuran folder
                                        if (item.version.isBlank()) formatBytes(item.sizeBytes)
                                        else "Terakhir dimainkan ${item.version} · ${formatBytes(item.sizeBytes)}"
                                    } else if (rustModItem && (!HorizonMods.removable(item) || item.description in HorizonMods.ROW_NOTES)) {
                                        item.description
                                    } else {
                                        null
                                    },
                                    showToggle = !worldsTab,
                                    updateText = if (modUpdateVisible) {
                                        modUpdate.updateFor(item.originalFilename)?.let { "${it.fromVersion} → ${it.toVersion}" }
                                    } else {
                                        null
                                    },
                                    onToggle = {
                                        scope.launch {
                                            if (rustInstance) {
                                                // Mesin Rust: pilihan disimpan di pengaturan mesin, bukan ganti nama berkas
                                                val enabling = !item.isEnabled
                                                val picked = NuxModManager.toggleEngineItem(context, activeType, item, selectedInstance?.loader)
                                                val problem = picked.exceptionOrNull()
                                                if (problem != null) {
                                                    Toast.makeText(
                                                        context,
                                                        problem.message ?: HorizonContent.MSG_SELECT,
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                } else if (enabling && activeType == HorizonContent.TYPE_MODS &&
                                                    item.filename == HorizonMods.VOICE_CHAT_ID &&
                                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                                                    PackageManager.PERMISSION_GRANTED
                                                ) {
                                                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            } else {
                                                val targetWorld = if (activeType == "datapacks") selectedWorld else null
                                                NuxModManager.toggleItemEnabled(context, currentInst, activeType, item, targetWorld)
                                            }
                                            reloadInstalled()
                                        }
                                    },
                                    onDelete = { itemToDelete = item },
                                    // Hanya di tab World, dan tidak selagi ada ekspor yang berjalan
                                    onExport = if (worldsTab && exportingWorld == null) {
                                        {
                                            worldToExport = item
                                            exportPicker.launch(WorldExporter.suggestedFileName(item.name))
                                        }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // ==========================================
                    // JELAJAH MODRINTH
                    // ==========================================
                    if (isSearching) {
                        ModsLoading(text = "Memuat data dari $sourceLabel...")
                    } else if (searchErrorMessage != null) {
                        ModsMessage(
                            icon = Icons.Outlined.CloudOff,
                            iconTint = NuxColors.ErrorRed,
                            title = "Gagal memuat dari $sourceLabel",
                            subtitle = searchErrorMessage ?: "Terjadi kesalahan jaringan",
                            actionLabel = if (keyProblem) Tr.t("Ubah kunci API") else Tr.t("Coba lagi"),
                            onAction = {
                                if (keyProblem) showKeyDialog = true else performSearch(currentPage)
                            }
                        )
                    } else if (searchHits.isEmpty()) {
                        ModsMessage(
                            icon = Icons.Outlined.SearchOff,
                            title = if (filterByGameVersion && !rustInstance) {
                                "Tidak ada hasil cocok untuk Minecraft ${currentInst.mcVersion} (${currentInst.loader.uppercase()})"
                            } else {
                                "Tidak ada hasil ditemukan untuk kata kunci ini"
                            },
                            subtitle = if (rustInstance && rustHorizon && !rustMods) {
                                "Coba ubah kata kunci atau pindah ke sumber Modrinth"
                            } else if (rustInstance) {
                                "Coba ubah kata kunci"
                            } else {
                                "Coba ubah kata kunci atau nonaktifkan filter versi"
                            },
                            actionLabel = if (filterByGameVersion && !rustInstance) "Cari di semua versi Minecraft" else null,
                            onAction = {
                                filterByGameVersion = false
                                currentPage = 1
                                performSearch(1)
                            }
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(searchHits, key = { it.projectId }) { hit ->
                                val favoriteEntry = favoriteForHit(hit)
                                ModrinthHitRow(
                                    hit = hit,
                                    isInstalled = isHitInstalled(hit),
                                    isDownloading = downloadingProjectIds.containsKey(hit.projectId),
                                    downloadStatus = downloadingProjectIds[hit.projectId] ?: "",
                                    isFavorite = favoriteEntry != null && favorites.any { it.id == favoriteEntry.id },
                                    onFavorite = if (favoriteEntry != null) {
                                        { toggleFavorite(favoriteEntry) }
                                    } else {
                                        null
                                    },
                                    onOpen = { openDetail(hit) },
                                    onInstall = { quickInstall(hit) }
                                )
                            }

                            // Halaman
                            item {
                                val totalPages = ((totalHits + 17) / 18).coerceAtLeast(1)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AmberPillButton(
                                        text = "Sebelumnya",
                                        filled = false,
                                        enabled = currentPage > 1,
                                        onClick = { performSearch(currentPage - 1) }
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .height(32.dp)
                                            .clip(ModsChipShape)
                                            .background(NuxColors.SurfaceWhite, ModsChipShape)
                                            .drawBehind { drawRect(NuxGradients.SheenSoft) }
                                            .border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsChipShape)
                                            .padding(horizontal = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$currentPage / $totalPages",
                                            style = NuxType.Label,
                                            color = AmberUi.TextDim,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    AmberPillButton(
                                        text = "Selanjutnya",
                                        filled = false,
                                        enabled = currentPage < totalPages,
                                        onClick = { performSearch(currentPage + 1) }
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

    // --- PILIH INSTANCE ---
    if (showInstanceMenu) {
        AmberPickerDialog(
            title = "Pilih instance",
            options = InstanceManager.pinnedFirst(instances).map { it.id to "${it.name} · ${it.mcVersion} · ${it.loader.uppercase()}" },
            selectedId = selectedInstance?.id,
            onPick = { id ->
                instances.firstOrNull { it.id == id }?.let { InstanceManager.selectInstance(it) }
                showInstanceMenu = false
            },
            onDismiss = { showInstanceMenu = false }
        )
    }

    // --- PILIH WORLD (DATAPACK) ---
    if (showWorldMenu) {
        AmberPickerDialog(
            title = "Pilih world",
            options = worlds.map { it.folderName to it.displayName },
            selectedId = selectedWorld,
            onPick = { id ->
                selectedWorld = id
                showWorldMenu = false
                reloadInstalled()
            },
            onDismiss = { showWorldMenu = false }
        )
    }

    // --- PILIH KATEGORI / VERSI / LOADER / URUTAN ---
    if (showCategoryMenu) {
        AmberPickerDialog(
            title = "Pilih kategori",
            options = (CATEGORIES_MAP[activeType] ?: listOf(ModCategoryItem("Semua", "Semua"))).map { it.id to it.label },
            selectedId = selectedCategory,
            onPick = { id ->
                selectedCategory = id
                showCategoryMenu = false
                currentPage = 1
                performSearch(1)
            },
            onDismiss = { showCategoryMenu = false }
        )
    }
    if (showVersionMenu) {
        AmberPickerDialog(
            title = "Pilih versi",
            options = listOf(
                "auto" to "Auto (${selectedInstance?.mcVersion ?: ""})",
                "all" to "Semua versi"
            ),
            selectedId = if (filterByGameVersion) "auto" else "all",
            onPick = { id ->
                filterByGameVersion = id == "auto"
                currentPage = 1
                showVersionMenu = false
            },
            onDismiss = { showVersionMenu = false }
        )
    }
    if (showLoaderMenu) {
        AmberPickerDialog(
            title = "Pilih loader",
            options = listOf(
                "auto" to "Auto (${(selectedInstance?.loader ?: "").uppercase()})",
                "all" to "Semua loader"
            ),
            selectedId = if (filterByLoader) "auto" else "all",
            onPick = { id ->
                filterByLoader = id == "auto"
                currentPage = 1
                showLoaderMenu = false
            },
            onDismiss = { showLoaderMenu = false }
        )
    }
    if (showSortMenu) {
        AmberPickerDialog(
            title = "Urutkan",
            options = if (isCurseForge) MODS_SORT_OPTIONS_CF else MODS_SORT_OPTIONS,
            selectedId = selectedSort,
            onPick = { id ->
                selectedSort = id
                currentPage = 1
                showSortMenu = false
            },
            onDismiss = { showSortMenu = false }
        )
    }
    if (showInstalledSortMenu) {
        AmberPickerDialog(
            title = "Urutkan",
            options = INSTALLED_SORT_OPTIONS,
            selectedId = installedSort,
            onPick = { id ->
                installedSort = id
                showInstalledSortMenu = false
            },
            onDismiss = { showInstalledSortMenu = false }
        )
    }
    if (showQueueDialog) {
        NuxDownloadQueueDialog(onDismissRequest = { showQueueDialog = false })
    }
    // --- KUNCI API CURSEFORGE ---
    if (showKeyDialog) {
        CurseForgeKeyDialog(
            hasOwnKey = com.israadev.nuxlauncher.core.security.SecretStore.curseForgeKey().isNotBlank() ||
                SettingsManager.settings.value.curseForgeApiKey.isNotBlank(),
            onDismiss = { showKeyDialog = false },
            onSave = { key ->
                val cleaned = CurseForgeApi.sanitizeKey(key)
                // Rahasia disimpan terenkripsi (Android Keystore), bukan di berkas pengaturan.
                if (!com.israadev.nuxlauncher.core.security.SecretStore.setCurseForgeKey(cleaned)) {
                    Toast.makeText(context, "Gagal menyimpan kunci dengan aman. Coba lagi.", Toast.LENGTH_LONG).show()
                    return@CurseForgeKeyDialog
                }
                if (SettingsManager.settings.value.curseForgeApiKey.isNotEmpty()) {
                    SettingsManager.updateSettings(
                        context,
                        SettingsManager.settings.value.copy(curseForgeApiKey = "")
                    )
                }
                showKeyDialog = false
                keyProblem = false
                if (CurseForgeApi.isConfigured()) {
                    if (browseSource != NuxModManager.SOURCE_CURSEFORGE && !worldsTab) {
                        // Berganti sumber memicu pencarian otomatis (LaunchedEffect di atas)
                        browseSource = NuxModManager.SOURCE_CURSEFORGE
                        selectedCategory = "Semua"
                        selectedSort = "relevance"
                        currentPage = 1
                    } else {
                        performSearch(1)
                    }
                } else if (browseSource == NuxModManager.SOURCE_CURSEFORGE) {
                    // Kunci dihapus dan tidak ada kunci bawaan: kembali ke Modrinth
                    browseSource = NuxModManager.SOURCE_MODRINTH
                    selectedSort = "relevance"
                    currentPage = 1
                }
            }
        )
    }
    // --- DIALOG HAPUS ---
    itemToDelete?.let { item ->
        NuxDialog(
            onDismissRequest = { itemToDelete = null },
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            compact = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ModsInnerShape)
                        .background(AmberUi.Danger.copy(alpha = 0.14f), ModsInnerShape)
                        .border(1.dp, NuxGradients.edge(AmberUi.Danger.copy(alpha = 0.40f)), ModsInnerShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = AmberUi.Danger,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (activeType == "modpacks") "Hapus modpack?" else if (activeType == WorldInstaller.ITEM_TYPE) "Hapus world?" else "Hapus ${item.category}?",
                    style = NuxType.Title,
                    color = AmberUi.Text,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (activeType == "modpacks") {
                        "Yakin ingin menghapus modpack \"${item.name}\"? Semua mod yang terpasang dari modpack ini juga akan dihapus dari instance."
                    } else if (activeType == WorldInstaller.ITEM_TYPE) {
                        "Yakin ingin menghapus world \"${item.name}\"? Semua bangunan dan progres di dalamnya hilang permanen dan tidak bisa dikembalikan."
                    } else {
                        "Yakin ingin menghapus \"${item.name}\" dari instance ini?"
                    },
                    style = NuxType.Label,
                    color = AmberUi.TextDim,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    NuxButton(
                        onClick = { itemToDelete = null },
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Batal", style = NuxType.Label, color = AmberUi.Text, maxLines = 1)
                    }
                    NuxButton(
                        onClick = {
                            if (selectedInstance != null) {
                                scope.launch {
                                    val targetWorld = if (activeType == "datapacks") selectedWorld else null
                                    val deleted = NuxModManager.deleteItem(context, selectedInstance!!, activeType, item, targetWorld)
                                    itemToDelete = null
                                    reloadInstalled()
                                    val toastMsg = if (activeType == "modpacks") {
                                        "Modpack dan semua mod berhasil dihapus!"
                                    } else if (activeType == WorldInstaller.ITEM_TYPE && !deleted) {
                                        "Gagal menghapus world. Pastikan game sedang tidak berjalan."
                                    } else {
                                        "${item.name} berhasil dihapus!"
                                    }
                                    Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        backgroundColor = AmberUi.Danger,
                        contentColor = Color.White,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hapus", style = NuxType.Label, maxLines = 1)
                    }
                }
            }
        }
    }

    // --- PROGRES IMPOR MODPACK ---
    if (isImportingModpack) {
        val importingWorld = activeType == WorldInstaller.ITEM_TYPE
        NuxDialog(
            onDismissRequest = { /* Tidak bisa ditutup saat sedang mengunduh */ },
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.9f)
                .wrapContentHeight(),
            compact = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ModsInnerShape)
                        .background(AmberUi.Accent.copy(alpha = 0.14f), ModsInnerShape)
                        .border(1.dp, NuxGradients.edge(AmberUi.Accent.copy(alpha = 0.45f)), ModsInnerShape),
                    contentAlignment = Alignment.Center
                ) {
                    AmberSpinner(
                        modifier = Modifier.size(22.dp),
                        color = AmberUi.AccentSoft,
                        strokeWidth = 2.5.dp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (importingWorld) "Mengimpor world" else "Mengimpor & memasang modpack",
                    style = NuxType.Title,
                    color = AmberUi.Text,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                if (modpackImportName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = modpackImportName,
                        style = NuxType.Label,
                        color = AmberUi.AccentSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (modpackImportStatus.isNotBlank()) {
                        modpackImportStatus
                    } else if (importingWorld) {
                        "Membaca arsip world..."
                    } else {
                        "Membaca daftar mod dan mengunduh file..."
                    },
                    style = NuxType.Caption,
                    color = AmberUi.TextDim,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (modpackImportTotal > 0) {
                    val progressRatio = (modpackImportCurrent.toFloat() / modpackImportTotal.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = AmberUi.Accent,
                        trackColor = AmberUi.SurfaceHigh
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (importingWorld) "$modpackImportCurrent / $modpackImportTotal file" else "$modpackImportCurrent / $modpackImportTotal file mod",
                        style = NuxType.Caption,
                        color = AmberUi.TextDim
                    )
                } else {
                    AmberWaitBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = AmberUi.Accent,
                        trackColor = AmberUi.SurfaceHigh
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = if (importingWorld) {
                        "Launcher sedang memeriksa dan mengekstrak world. Mohon tunggu."
                    } else {
                        "Launcher sedang membaca daftar mod dan mengunduh modpack. Mohon tunggu."
                    },
                    style = NuxType.Caption,
                    color = AmberUi.TextFaint,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))
                NuxButton(
                    onClick = {
                        modpackImportJob?.cancel()
                        modpackImportJob = null
                        isImportingModpack = false
                        modpackImportStatus = ""
                    },
                    backgroundColor = NuxColors.SurfaceWhite,
                    contentColor = AmberUi.Text,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(text = "BATAL", style = NuxType.Label, maxLines = 1)
                }
            }
        }
    }

    // --- DETAIL PROYEK MODRINTH ---
    detailModalHit?.let { hit ->
        ModDetailDialog(
            hit = hit,
            project = detailProject,
            versions = compatibleVersions,
            selectedVersion = selectedVersion,
            isLoading = isDetailLoading,
            isInstalling = isDetailInstalling,
            progressText = detailProgressText,
            isInstalled = isHitInstalled(hit),
            tab = detailTab,
            instance = selectedInstance,
            onTab = { detailTab = it },
            onPickVersion = { selectedVersion = it },
            onOpenGallery = { previewGalleryUrl = it },
            onInstall = { installFromDetail(hit) },
            onClose = { detailModalHit = null }
        )
    }

    // --- PENAMPIL SCREENSHOT (layar penuh, gambar tidak dipotong, bisa digeser) ---
    previewGalleryUrl?.let { url ->
        ModGalleryViewer(
            gallery = detailProject?.gallery ?: emptyList(),
            initialUrl = url,
            onClose = { previewGalleryUrl = null }
        )
    }
}

// ============================================================================
// BAHAN PENYUSUN LAYAR MOD
// ============================================================================

/** Tombol ikon bulat: kaca tipis dengan tepi gradien, sama dengan pil di layar lain. */
@Composable
private fun ModsIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = AmberUi.TextDim,
    ring: Boolean = true,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(ModsChipShape)
            .then(
                if (ring) {
                    Modifier
                        .background(NuxColors.SurfaceHigh, ModsChipShape)
                        .drawBehind { drawRect(NuxGradients.SheenSoft) }
                        .border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsChipShape)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

// =============================================================================
// TAMPILAN BARU LAYAR MOD (kaca gelap dengan aksen biru, semua bentuk pil)
// =============================================================================

/**
 * Pita filter tunggal: pil sumber/aksi (Modrinth/CurseForge/Horizon atau Tambah/Impor),
 * garis pemisah editorial, lalu sembilan tab Downloads bernomor 01-09.
 * Semua bisa digeser mendatar; pilihan tetap ditangani pemanggil.
 */
@Composable
private fun ModsFilterBand(
    source: @Composable () -> Unit,
    showSource: Boolean,
    activeTab: DownloadsTab,
    onTabSelect: (DownloadsTab) -> Unit
) {
    val listState = rememberLazyListState()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        val compact = maxWidth < 620.dp
        val tabIndex = DownloadsTab.entries.indexOf(activeTab).coerceAtLeast(0)
        val scrollIndex = if (showSource && !compact) tabIndex + 1 else tabIndex
        LaunchedEffect(scrollIndex) {
            listState.animateScrollToItem(scrollIndex)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Di layar sempit pil sumber berbaris sendiri agar tab 01-09 tidak terdorong keluar layar.
            if (showSource && compact) {
                Row(verticalAlignment = Alignment.CenterVertically) { source() }
            }
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSource && !compact) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            source()
                            ModsBandDivider()
                        }
                    }
                }
                itemsIndexed(DownloadsTab.entries) { _, tab ->
                    ModsNumberedTab(
                        tab = tab,
                        selected = activeTab == tab,
                        onClick = { onTabSelect(tab) }
                    )
                }
            }
        }
    }
}

/** Garis pemisah crimson ke koral di antara sumber dan tab bernomor. */
@Composable
private fun ModsBandDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(2.dp)
            .height(26.dp)
            .background(Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)))
    )
}

/**
 * Tab Downloads bernomor: nomor kecil di kotak, ikon, lalu label.
 * Terpilih = isian crimson, selain itu permukaan tipis. Label memendek (elipsis) di layar sempit.
 */
@Composable
private fun ModsNumberedTab(
    tab: DownloadsTab,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(ModsChipShape)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                            ModsChipShape
                        )
                        .drawBehind { drawRect(NuxGradients.SheenSoft) }
                        .border(1.dp, NuxGradients.edge(AmberUi.Secondary), ModsChipShape)
                } else {
                    Modifier
                        .background(NuxColors.SurfaceLow, ModsChipShape)
                        .border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsChipShape)
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(22.dp)
                .clip(ModsInnerShape)
                .background(
                    if (selected) Color.White.copy(alpha = 0.20f) else AmberUi.BrandAmber.copy(alpha = 0.14f),
                    ModsInnerShape
                )
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tab.number,
                color = if (selected) Color.White else AmberUi.SecondarySoft,
                style = NuxType.Caption,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = if (selected) Color.White else AmberUi.Secondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = tab.label,
            color = if (selected) Color.White else AmberUi.Text,
            style = NuxType.Label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 116.dp)
        )
    }
}

/**
 * Kartu editorial ke Alat konten: tulang crimson di tepi kiri, ikon Handyman, dan tiga nama alat.
 * Membuka layar yang sama dengan pintu lama di rel jenis (lewat [onOpenContentTools]).
 */
@Composable
private fun ModsContentToolsCard(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(ModsPanelShape)
            .background(NuxColors.SurfaceLow, ModsPanelShape)
            .drawBehind {
                drawRect(NuxGradients.SheenSoft)
                drawRect(
                    brush = Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)),
                    topLeft = Offset(0f, size.height * 0.18f),
                    size = Size(3.dp.toPx(), size.height * 0.64f)
                )
            }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsPanelShape)
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(ModsInnerShape)
                .background(AmberUi.BrandAmber.copy(alpha = 0.16f), ModsInnerShape)
                .border(1.dp, NuxGradients.edge(AmberUi.BrandAmber.copy(alpha = 0.45f)), ModsInnerShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Handyman,
                contentDescription = null,
                tint = AmberUi.SecondarySoft,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Alat konten",
                style = NuxType.Title,
                color = AmberUi.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = "Schematic · Model YSM · Bersihkan chunk",
                style = NuxType.Caption,
                color = AmberUi.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = AmberUi.Secondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

// =============================================================================
// ISI TAB KHUSUS DOWNLOADS (01 Minecraft, 02 Optimisasi, 07 Schematic, 09 Favorit)
// =============================================================================

/** Penyimpanan favorit di SharedPreferences; logika daftarnya tetap murni di [ModFavorites]. */
private class FavoritesPrefsStorage(context: android.content.Context) : ModFavorites.Storage {
    private val prefs = context.getSharedPreferences(ModFavorites.PREFS_NAME, android.content.Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(ModFavorites.PREFS_KEY, null)

    override fun save(raw: String) {
        prefs.edit().putString(ModFavorites.PREFS_KEY, raw).apply()
    }
}

/** Panel editorial bersama tab khusus: kaca tipis dengan tulang crimson di tepi kiri. */
@Composable
private fun ModsEditorialPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(ModsPanelShape)
            .background(NuxColors.SurfaceLow, ModsPanelShape)
            .drawBehind {
                drawRect(NuxGradients.Sheen)
                drawRect(
                    brush = Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)),
                    topLeft = Offset(0f, size.height * 0.16f),
                    size = Size(3.dp.toPx(), size.height * 0.68f)
                )
            }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsPanelShape)
                } else {
                    Modifier
                }
            )
            .padding(16.dp),
        content = content
    )
}

/**
 * Tab 01: pintu ke alur versi/instance yang sudah ada (release & snapshot di layar Buat Instance).
 * Tidak ada daftar versi tiruan di sini.
 */
@Composable
private fun ColumnScope.DownloadsMinecraftTab(
    instances: List<Instance>,
    selected: Instance?,
    onOpenVersions: () -> Unit
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModsEditorialPanel(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ModsInnerShape)
                        .background(AmberUi.BrandAmber.copy(alpha = 0.16f), ModsInnerShape)
                        .border(1.dp, NuxGradients.edge(AmberUi.BrandAmber.copy(alpha = 0.45f)), ModsInnerShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = null,
                        tint = AmberUi.SecondarySoft,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Minecraft resmi",
                        style = NuxType.Title,
                        color = AmberUi.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Release & snapshot",
                        style = NuxType.Caption,
                        color = AmberUi.TextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Daftar versi resmi Mojang ada di layar Buat Instance: pilih Release atau Snapshot, " +
                    "lalu pasang. Tab ini hanya membuka alur itu, tanpa daftar versi tiruan.",
                style = NuxType.Label,
                color = AmberUi.TextDim
            )
            Spacer(modifier = Modifier.height(12.dp))
            AmberPillButton(
                text = "Buka daftar versi",
                icon = Icons.Outlined.Public,
                onClick = onOpenVersions
            )
        }
        if (instances.isNotEmpty()) {
            ModsEditorialPanel(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Instance aktif",
                    style = NuxType.Title,
                    color = AmberUi.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = selected?.let { "${it.name} · ${it.mcVersion} · ${it.loader.uppercase()}" }
                        ?: "${instances.size} instance tersimpan. Pilih salah satu di Beranda.",
                    style = NuxType.Label,
                    color = AmberUi.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Tab 02: saran optimasi SmartModPacks untuk instance aktif, ditanam langsung (bukan dialog). */
@Composable
private fun ColumnScope.DownloadsOptimizationTab(
    instance: Instance?,
    onInstalled: () -> Unit,
    onBackHome: () -> Unit
) {
    if (instance == null) {
        ModsMessage(
            icon = Icons.Outlined.Bolt,
            title = "Belum ada instance",
            subtitle = "Pilih atau buat instance di Beranda untuk memakai saran optimasi.",
            actionLabel = "Kembali",
            onAction = onBackHome
        )
    } else {
        SmartModPacksPanel(
            instance = instance,
            onInstalled = onInstalled,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

/** Tab 07: satu pintu ke alat isi instance (schematic, model YSM, pembersih chunk). */
@Composable
private fun ColumnScope.DownloadsSchematicTab(onOpenContentTools: () -> Unit) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModsContentToolsCard(onClick = onOpenContentTools)
        ModsEditorialPanel(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Schematic & alat konten",
                style = NuxType.Title,
                color = AmberUi.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Impor, ganti nama, hapus, dan bagikan schematic; kelola model YSM dan bersihkan chunk " +
                    "dari satu layar konten instance.",
                style = NuxType.Label,
                color = AmberUi.TextDim
            )
            Spacer(modifier = Modifier.height(12.dp))
            AmberPillButton(
                text = "Buka alat konten",
                icon = Icons.Outlined.Handyman,
                onClick = onOpenContentTools
            )
        }
    }
}

/** Tab 09: daftar favorit lokal (hasil pencarian dan item terpasang), terbaru di atas. */
@Composable
private fun ColumnScope.DownloadsFavoritesTab(
    favorites: List<ModFavorites.Entry>,
    query: String,
    onOpen: (ModFavorites.Entry) -> Unit,
    onRemove: (ModFavorites.Entry) -> Unit
) {
    val ordered = remember(favorites) { favorites.asReversed() }
    val shown = remember(ordered, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            ordered
        } else {
            ordered.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true) ||
                    downloadsTypeLabel(it.type).contains(q, ignoreCase = true)
            }
        }
    }

    if (favorites.isEmpty()) {
        ModsMessage(
            icon = Icons.Outlined.Star,
            title = "Belum ada favorit",
            subtitle = "Tekan bintang pada hasil pencarian atau item terpasang untuk menyimpannya di sini."
        )
    } else if (shown.isEmpty()) {
        ModsMessage(
            icon = Icons.Outlined.SearchOff,
            title = "Tidak ada favorit yang cocok",
            subtitle = "Coba kata kunci lain."
        )
    } else {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(shown, key = { it.id }) { entry ->
                FavoriteRow(
                    entry = entry,
                    onOpen = { onOpen(entry) },
                    onRemove = { onRemove(entry) }
                )
            }
        }
    }
}

/** Satu baris favorit: ikon/judul, jenis, tombol buka (seluruh baris) dan bintang untuk menghapus. */
@Composable
private fun FavoriteRow(
    entry: ModFavorites.Entry,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ModsRowShape)
            .amberGlass(ModsRowShape)
            .clickable { onOpen() }
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (entry.iconUrl.isNotBlank()) {
            NuxNetworkImage(
                model = entry.iconUrl,
                contentDescription = entry.title,
                modifier = Modifier
                    .size(44.dp)
                    .border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsInnerShape),
                fallbackInitials = entry.title.take(2).uppercase(),
                shape = ModsInnerShape,
                maxSidePx = 192
            )
        } else {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(ModsInnerShape)
                    .background(AmberUi.BrandAmber.copy(alpha = 0.14f), ModsInnerShape)
                    .border(1.dp, NuxGradients.edge(AmberUi.BrandAmber.copy(alpha = 0.40f)), ModsInnerShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Star,
                    contentDescription = null,
                    tint = AmberUi.SecondarySoft,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = NuxType.BodyStrong,
                color = AmberUi.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.subtitle.ifBlank { downloadsTypeLabel(entry.type) },
                style = NuxType.Caption,
                color = AmberUi.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        ModsTagChip(text = downloadsTypeLabel(entry.type))
        Spacer(modifier = Modifier.width(4.dp))
        ModsIconButton(
            icon = Icons.Filled.Star,
            description = "Hapus dari favorit",
            onClick = onRemove,
            tint = AmberUi.Secondary,
            ring = false
        )
    }
}

/** Nama pendek jenis addon untuk daftar favorit. */
private fun downloadsTypeLabel(type: String): String = when (type) {
    "mods" -> "Mod"
    "shaderpacks" -> "Shader"
    "modpacks" -> "Modpack"
    "resourcepacks" -> "Resource"
    "worlds" -> "Dunia"
    "datapacks" -> "Datapack"
    else -> type
}


private enum class DownloadsTab(
    val number: String,
    val label: String,
    val itemType: String?,
    val icon: ImageVector
) {
    MINECRAFT("01", "Minecraft", null, Icons.Outlined.Public),
    OPTIMIZATION("02", "Optimisasi", null, Icons.Outlined.Bolt),
    MOD("03", "Mod", "mods", Icons.Outlined.ViewInAr),
    SHADER("04", Tr.t("Shader pack"), "shaderpacks", Icons.Outlined.LightMode),
    MODPACK("05", "Modpack", "modpacks", Icons.Outlined.Layers),
    RESOURCE("06", "Resource pack", "resourcepacks", Icons.Outlined.Image),
    SCHEMATIC("07", "Schematic", null, Icons.Outlined.Schema),
    WORLD("08", "Dunia", WorldInstaller.ITEM_TYPE, Icons.Outlined.Landscape),
    FAVORITE("09", "Favorit", null, Icons.Outlined.Star);

    /** Tab dengan daftar addon (punya jenis), bukan tab khusus. */
    val isContent: Boolean get() = itemType != null

    companion object {
        fun forType(type: String): DownloadsTab = when (type) {
            "shaderpacks" -> SHADER
            "modpacks" -> MODPACK
            "resourcepacks" -> RESOURCE
            "worlds", "datapacks" -> WORLD
            else -> MOD
        }
    }
}

private val MODS_SORT_OPTIONS = listOf(
    "relevance" to "Relevansi",
    "downloads" to "Unduhan",
    "follows" to "Pengikut",
    "newest" to "Terbaru",
    "updated" to "Diperbarui"
)

/** Pilihan urutan CurseForge (tidak punya "pengikut"; "Populer" memakai peringkat popularitasnya). */
private val MODS_SORT_OPTIONS_CF = listOf(
    "relevance" to "Relevansi",
    "downloads" to "Unduhan",
    "follows" to "Populer",
    "updated" to "Diperbarui"
)

/** Pilihan urutan daftar item terpasang (Manajemen Mod). "name" sama dengan urutan bawaan pemuat daftar. */
private val INSTALLED_SORT_OPTIONS = listOf(
    "name" to "Nama A-Z",
    "name_desc" to "Nama Z-A",
    "enabled" to "Aktif di atas",
    "disabled" to "Nonaktif di atas",
    "size_desc" to "Ukuran terbesar",
    "size_asc" to "Ukuran terkecil"
)

/** Nilai singkat untuk pil urutan di baris filter. */
private fun installedSortShortLabel(id: String): String = when (id) {
    "name_desc" -> "Nama Z-A"
    "enabled" -> "Aktif"
    "disabled" -> "Nonaktif"
    "size_desc" -> "Terbesar"
    "size_asc" -> "Terkecil"
    else -> "Nama A-Z"
}

/** Mengurutkan daftar terpasang; yang setara (mis. sama-sama aktif) tetap urut nama A-Z. */
private fun sortInstalledItems(items: List<InstalledModItem>, sort: String): List<InstalledModItem> {
    val byName = compareBy<InstalledModItem> { it.name.lowercase() }
    return when (sort) {
        "name_desc" -> items.sortedWith(byName.reversed())
        "enabled" -> items.sortedWith(compareBy<InstalledModItem> { !it.isEnabled }.then(byName))
        "disabled" -> items.sortedWith(compareBy<InstalledModItem> { it.isEnabled }.then(byName))
        "size_desc" -> items.sortedWith(compareByDescending<InstalledModItem> { it.sizeBytes }.then(byName))
        "size_asc" -> items.sortedWith(compareBy<InstalledModItem> { it.sizeBytes }.then(byName))
        else -> items
    }
}

private val MODS_LOADER_IDS = setOf("fabric", "forge", "neoforge", "quilt")

private fun modsTypeShortLabel(type: String): String = when (type) {
    "modpacks" -> "Modpack"
    "shaderpacks" -> "Shader"
    "resourcepacks" -> "Resource"
    "datapacks" -> "Datapack"
    "worlds" -> "World"
    else -> "Mod"
}

private fun modsSearchPlaceholder(type: String): String = when (type) {
    "modpacks" -> "Cari modpack..."
    "shaderpacks" -> "Cari shader..."
    "resourcepacks" -> "Cari resource pack..."
    "datapacks" -> "Cari datapack..."
    "worlds" -> "Cari world di CurseForge..."
    else -> "Cari mod..."
}

/** "⚡ Optimization" menjadi "Optimization" (buang emoji di depan label kategori). */
private fun modsPlainLabel(label: String): String {
    val firstSpace = label.indexOf(' ')
    return if (firstSpace > 0 && !label[0].isLetterOrDigit()) label.substring(firstSpace + 1) else label
}

private fun modsCategoryTag(id: String): String = when (id) {
    "optimization" -> "Optimasi"
    "technology" -> "Teknologi"
    "magic" -> "Sihir"
    "adventure" -> "Petualangan"
    "utility" -> "Utilitas"
    "decoration" -> "Dekorasi"
    "equipment" -> "Perlengkapan"
    "food" -> "Makanan"
    "storage" -> "Penyimpanan"
    "library" -> "Pustaka"
    "lightweight" -> "Ringan"
    "realistic" -> "Realistis"
    "fantasy" -> "Fantasi"
    else -> id.replace('-', ' ').replaceFirstChar { it.uppercase() }
}

private fun modsLoaderTag(id: String): String = when (id) {
    "neoforge" -> "NeoForge"
    else -> id.replaceFirstChar { it.uppercase() }
}

/** Label kecil di kartu: maksimal 2 kategori lalu 2 loader, mis. "Optimasi", "Fabric". */
private fun modsTagsFor(hit: ModrinthSearchHit): List<String> {
    val all = (hit.displayCategories ?: hit.categories ?: emptyList()).map { it.lowercase() }.distinct()
    val loaders = all.filter { it in MODS_LOADER_IDS }
    val topics = all.filter { it !in MODS_LOADER_IDS }
    return topics.take(2).map { modsCategoryTag(it) } + loaders.take(2).map { modsLoaderTag(it) }
}

/** Pil sumber unduhan: Modrinth atau CurseForge. Yang dipilih tampil menonjol. */
@Composable
private fun ModsSourcePill(
    selectedSource: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(ModsChipShape)
            .amberGlass(ModsChipShape)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_MODRINTH,
            iconRes = com.israadev.nuxlauncher.R.drawable.ic_source_modrinth,
            iconSize = 20.dp,
            label = "Modrinth",
            onClick = { onSelect(NuxModManager.SOURCE_MODRINTH) }
        )
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_CURSEFORGE,
            iconRes = com.israadev.nuxlauncher.R.drawable.ic_source_curseforge,
            iconSize = 18.dp,
            label = "CurseForge",
            onClick = { onSelect(NuxModManager.SOURCE_CURSEFORGE) }
        )
    }
}

/** Pil sumber untuk shader dan resource pack mesin Rust: katalog Horizon atau Modrinth. */
@Composable
private fun RustSourcePill(
    selectedSource: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(ModsChipShape)
            .amberGlass(ModsChipShape)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_HORIZON,
            iconRes = null,
            iconSize = 0.dp,
            label = "Horizon",
            onClick = { onSelect(NuxModManager.SOURCE_HORIZON) }
        )
        ModsSourceChip(
            selected = selectedSource == NuxModManager.SOURCE_MODRINTH,
            iconRes = com.israadev.nuxlauncher.R.drawable.ic_source_modrinth,
            iconSize = 20.dp,
            label = "Modrinth",
            onClick = { onSelect(NuxModManager.SOURCE_MODRINTH) }
        )
    }
}

@Composable
private fun ModsSourceChip(
    selected: Boolean,
    iconRes: Int?,
    iconSize: androidx.compose.ui.unit.Dp,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .clip(ModsChipShape)
            .then(
                if (selected) {
                    Modifier
                        .background(AmberUi.SurfaceHigh, ModsChipShape)
                        .drawBehind { drawRect(NuxGradients.SheenSoft) }
                        .border(1.dp, NuxGradients.edge(AmberUi.AccentEdge), ModsChipShape)
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = if (selected) AmberUi.AccentSoft else AmberUi.TextDim,
                modifier = Modifier.size(iconSize)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = if (selected) AmberUi.Text else AmberUi.TextDim,
            style = NuxType.BodyStrong,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Isian kunci API CurseForge. Kunci disimpan hanya di HP ini (pengaturan launcher) dan hanya dikirim
 * ke api.curseforge.com. Dipakai bila build ini tidak membawa kunci sendiri.
 */
@Composable
private fun CurseForgeKeyDialog(
    hasOwnKey: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun openKeyPage() {
        try {
            context.startActivity(
                android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://console.curseforge.com/")
                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {
        }
    }

    // Kunci diperiksa ke CurseForge dulu; hanya kunci yang diterima server yang disimpan.
    fun checkAndSave() {
        if (checking || text.isBlank()) return
        checking = true
        error = null
        scope.launch {
            val key = CurseForgeApi.sanitizeKey(text)
            val result = CurseForgeApi.validateKey(key)
            checking = false
            result.fold(
                onSuccess = { onSave(key) },
                onFailure = { e -> error = e.message ?: "Kunci tidak bisa diperiksa." }
            )
        }
    }

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth(0.9f)
            .wrapContentHeight(),
        compact = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(
                text = "Kunci API CurseForge",
                style = NuxType.Title,
                color = AmberUi.Text
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasOwnKey) {
                    "Kunci tersimpan terenkripsi di perangkat ini. Isi kunci baru untuk menggantinya, atau hapus."
                } else {
                    "CurseForge memakai kunci API gratis. Buat kunci di situs resmi CurseForge, lalu tempel di sini. " +
                        "Kunci disimpan terenkripsi di perangkat ini dan hanya dikirim ke api.curseforge.com."
                },
                style = NuxType.Label,
                color = AmberUi.TextDim
            )
            Spacer(modifier = Modifier.height(8.dp))
            NuxButton(
                onClick = { openKeyPage() },
                backgroundColor = Color.Transparent,
                cornerRadius = 20.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Buka halaman kunci CurseForge", style = NuxType.Label, color = AmberUi.SecondarySoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.height(8.dp))
            NuxTextField(
                value = text,
                onValueChange = {
                    text = it
                    error = null
                },
                placeholder = "Tempel kunci di sini",
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
            )
            error?.let { message ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = NuxType.Caption,
                    color = AmberUi.Danger
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NuxButton(
                    onClick = onDismiss,
                    backgroundColor = Color.Transparent,
                    cornerRadius = 20.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Batal", style = NuxType.Label, color = AmberUi.Text, maxLines = 1)
                }
                if (hasOwnKey) {
                    NuxButton(
                        onClick = { onSave("") },
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hapus", style = NuxType.Label, color = AmberUi.Danger, maxLines = 1)
                    }
                }
                NuxButton(
                    onClick = { checkAndSave() },
                    enabled = text.isNotBlank() && !checking,
                    cornerRadius = 20.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when {
                            checking -> "Memeriksa..."
                            error != null -> Tr.t("Coba lagi")
                            else -> "Periksa & Simpan"
                        },
                        style = NuxType.Label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Pil aksi layar kelola: Tambah (buka jelajah Modrinth) dan Impor berkas dari penyimpanan. */
@Composable
private fun ModsActionPill(
    onAdd: () -> Unit,
    onImport: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(ModsChipShape)
            .amberGlass(ModsChipShape)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AmberPillButton(text = "Tambah", icon = Icons.Outlined.Add, onClick = onAdd)
        AmberPillButton(text = "Impor", icon = Icons.Outlined.FileUpload, filled = false, onClick = onImport)
    }
}

/** Label kecil berbentuk pil di bawah deskripsi kartu (kategori, loader). */
@Composable
private fun ModsTagChip(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(ModsChipShape)
            .background(NuxColors.SurfaceWhite, ModsChipShape)
            .drawBehind { drawRect(NuxGradients.SheenSoft) }
            .border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsChipShape)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = AmberUi.TextDim,
            style = NuxType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Lencana status kecil di baris item; ikut menyusut (elipsis) bila barisnya sempit. */
@Composable
private fun ModsStatusBadge(text: String, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(ModsChipShape)
            .background(tint.copy(alpha = 0.16f), ModsChipShape)
            .drawBehind { drawRect(NuxGradients.SheenSoft) }
            .border(1.dp, NuxGradients.edge(tint.copy(alpha = 0.40f)), ModsChipShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = tint,
            style = NuxType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Catatan singkat di atas daftar untuk instance mesin Rust (Horizon). */
@Composable
private fun RustNotice(type: String, horizon: Boolean, starling: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(ModsPanelShape)
            .background(NuxColors.SurfaceWhite, ModsPanelShape)
            .drawBehind { drawRect(NuxGradients.Sheen) }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsPanelShape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(14.dp)
                    .background(Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Mesin Rust: hidupkan saklar di daftar Terpasang untuk memakainya. Berlaku saat game dibuka lagi.",
                color = AmberUi.TextDim,
                style = NuxType.Label
            )
        }
        if (type == HorizonContent.TYPE_SHADERS) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Shader di mesin Rust masih tahap uji dan bisa memberatkan HP.",
                color = AmberUi.TextDim,
                style = NuxType.Label
            )
        }
        if (type == HorizonContent.TYPE_SHADERS || type == HorizonContent.TYPE_RESOURCES) {
            val sourceNote = when {
                type == HorizonContent.TYPE_SHADERS && horizon -> "Sumber Horizon: shader asli mesin Rust (.hshader)."
                type == HorizonContent.TYPE_SHADERS -> "Sumber Modrinth: shader klasik, kompatibilitas dengan mesin Rust masih terbatas."
                horizon -> "Sumber Horizon: resource pack yang dibuat atau diuji untuk mesin Rust."
                else -> null
            }
            if (sourceNote != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = sourceNote,
                    color = AmberUi.TextDim,
                    style = NuxType.Label
                )
            }
        }
        if (type == HorizonContent.TYPE_MODS) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (starling) {
                    "Mod Rust: .hmod (konten, atau berkode native) dan .hnmod (mod native), bukan .jar Fabric atau Forge. Mod WebAssembly (mod.wasm) tidak jalan lagi di Rust. Modul native bawaan sudah dikompilasi ke dalam mesin oleh build Amber dan hidup lewat saklar di daftar. Compile di dalam game dimatikan, jadi berkas .hnmod yang dipasang hanya disimpan."
                } else {
                    "Mod mesin Rust berformat .hmod (bukan .jar Fabric atau Forge). Mod berkode dipasang dalam keadaan mati; hidupkan setelah memeriksa izinnya di Options > Mods dalam game."
                },
                color = AmberUi.TextDim,
                style = NuxType.Label
            )
            if (!android.os.Process.is64Bit()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = HorizonMods.MSG_NEED_64,
                    color = AmberUi.TextDim,
                    style = NuxType.Label
                )
            }
        }
    }
}

/** Pesan di tengah daftar (kosong, galat, belum ada instance) dengan tombol aksi opsional. */
@Composable
private fun ColumnScope.ModsMessage(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String? = null,
    iconTint: Color = AmberUi.TextDim,
    actionLabel: String? = null,
    onAction: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .padding(horizontal = 16.dp)
                .clip(ModsPanelShape)
                .background(NuxColors.SurfaceWhite, ModsPanelShape)
                .drawBehind {
                    drawRect(NuxGradients.Sheen)
                    drawRect(
                        brush = Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)),
                        topLeft = Offset(0f, size.height * 0.16f),
                        size = Size(3.dp.toPx(), size.height * 0.68f)
                    )
                }
                .then(
                    if (AmberUi.outlineOn) {
                        Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsPanelShape)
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
                    .clip(ModsInnerShape)
                    .background(iconTint.copy(alpha = 0.14f), ModsInnerShape)
                    .border(1.dp, NuxGradients.edge(iconTint.copy(alpha = 0.40f)), ModsInnerShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                color = AmberUi.Text,
                style = NuxType.Title,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = AmberUi.TextDim,
                    style = NuxType.Label,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (actionLabel != null) {
                Spacer(modifier = Modifier.height(12.dp))
                AmberPillButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

/** Indikator memuat di tengah daftar. */
@Composable
private fun ColumnScope.ModsLoading(text: String? = null) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AmberSpinner(
                color = AmberUi.AccentSoft,
                modifier = Modifier.size(28.dp)
            )
            if (text != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .clip(ModsChipShape)
                        .background(NuxColors.SurfaceWhite, ModsChipShape)
                        .drawBehind { drawRect(NuxGradients.SheenSoft) }
                        .border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsChipShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = text,
                        color = AmberUi.TextDim,
                        style = NuxType.Label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Baris addon yang sudah terpasang: ikon, nama, berkas, saklar aktif, tombol hapus. */
@Composable
private fun InstalledItemRow(
    item: InstalledModItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    deletable: Boolean = true,
    subtitle: String? = null,
    showToggle: Boolean = true,
    updateText: String? = null,
    // Tombol ekspor (hanya untuk world); null = tidak ditampilkan
    onExport: (() -> Unit)? = null,
    // Bintang favorit; null = tombol tidak ditampilkan
    onFavorite: (() -> Unit)? = null,
    isFavorite: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ModsRowShape)
            .background(if (item.isEnabled) NuxColors.SurfaceWhite else NuxColors.SurfaceLow, ModsRowShape)
            .drawBehind {
                drawRect(NuxGradients.Sheen)
                drawRect(
                    brush = Brush.verticalGradient(
                        if (item.isEnabled) {
                            listOf(AmberUi.BrandAmber, AmberUi.Secondary)
                        } else {
                            listOf(AmberUi.TextDim, AmberUi.Silver)
                        }
                    ),
                    topLeft = Offset(0f, size.height * 0.20f),
                    size = Size(2.5.dp.toPx(), size.height * 0.60f)
                )
            }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(
                        1.dp,
                        NuxGradients.edge(if (item.isEnabled) AmberUi.Outline else AmberUi.Border.copy(alpha = 0.6f)),
                        ModsRowShape
                    )
                } else {
                    Modifier
                }
            )
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModIcon(
            item = item,
            size = 46.dp,
            dimmed = !item.isEnabled
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = NuxType.BodyStrong,
                    color = if (item.isEnabled) AmberUi.Text else AmberUi.TextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(2f)
                )
                if (!item.isEnabled) {
                    Spacer(modifier = Modifier.width(6.dp))
                    ModsStatusBadge(
                        text = "NONAKTIF",
                        tint = NuxColors.GrayNeutral,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (updateText != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    ModsStatusBadge(
                        text = "ADA UPDATE",
                        tint = AmberUi.AccentSoft,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
            Text(
                text = subtitle ?: updateText ?: "${item.filename} · ${formatBytes(item.sizeBytes)}",
                style = NuxType.Caption,
                color = AmberUi.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // World tidak punya saklar aktif/nonaktif (cukup dihapus bila tidak dipakai)
        if (showToggle) {
            Switch(
                checked = item.isEnabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = AmberUi.Accent,
                    checkedBorderColor = AmberUi.AccentEdge,
                    uncheckedThumbColor = AmberUi.TextDim,
                    uncheckedTrackColor = NuxColors.SurfaceElevated
                )
            )
        }

        if (onExport != null) {
            ModsIconButton(
                icon = Icons.Outlined.FileDownload,
                description = "Ekspor",
                onClick = onExport,
                tint = AmberUi.AccentSoft,
                ring = false
            )
        }

        if (onFavorite != null) {
            ModsIconButton(
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.Star,
                description = if (isFavorite) "Hapus dari favorit" else "Simpan ke favorit",
                onClick = onFavorite,
                tint = if (isFavorite) AmberUi.Secondary else AmberUi.TextDim,
                ring = false
            )
        }

        if (deletable) {
            ModsIconButton(
                icon = Icons.Outlined.Delete,
                description = "Hapus",
                onClick = onDelete,
                tint = NuxColors.ErrorRed,
                ring = false
            )
        }
    }
}

/** Kartu hasil pencarian Modrinth: ikon, judul, deskripsi, label, tombol Pasang / Terpasang. */
@Composable
private fun ModrinthHitRow(
    hit: ModrinthSearchHit,
    isInstalled: Boolean,
    isDownloading: Boolean,
    downloadStatus: String,
    onOpen: () -> Unit,
    onInstall: () -> Unit,
    isFavorite: Boolean = false,
    onFavorite: (() -> Unit)? = null
) {
    val tags = remember(hit.projectId, hit.displayCategories, hit.categories) { modsTagsFor(hit) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ModsRowShape)
            .amberGlass(ModsRowShape)
            .clickable { onOpen() }
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NuxNetworkImage(
            model = hit.iconUrl,
            contentDescription = hit.title,
            modifier = Modifier
                .size(48.dp)
                .border(1.dp, NuxGradients.edge(AmberUi.Outline), ModsInnerShape),
            fallbackInitials = hit.title.take(2).uppercase(),
            shape = ModsInnerShape,
            maxSidePx = 192
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = hit.title,
                    style = NuxType.Title,
                    color = AmberUi.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hit.projectType == "modpack") {
                    Spacer(modifier = Modifier.width(8.dp))
                    NuxBadge(
                        text = "PACK",
                        backgroundColor = AmberUi.Accent.copy(alpha = 0.28f),
                        textColor = AmberUi.AccentSoft
                    )
                }
            }

            Text(
                text = hit.description ?: "Tidak ada deskripsi",
                style = NuxType.Label,
                color = AmberUi.TextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Penulis dan jumlah unduhan
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "oleh ${hit.author ?: "Komunitas"}",
                    style = NuxType.Caption,
                    color = AmberUi.TextDim.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (hit.downloads > 0) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = AmberUi.Secondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = formatCompactNumber(hit.downloads),
                        style = NuxType.Caption,
                        color = AmberUi.TextDim.copy(alpha = 0.8f),
                        maxLines = 1
                    )
                }
            }

            if (tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Berbagi sisa lebar: label panjang memendek dengan elipsis, tidak menabrak tombol.
                    tags.forEach { tag -> ModsTagChip(tag, Modifier.weight(1f, fill = false)) }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        if (onFavorite != null) {
            ModsIconButton(
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.Star,
                description = if (isFavorite) "Hapus dari favorit" else "Simpan ke favorit",
                onClick = onFavorite,
                tint = if (isFavorite) AmberUi.Secondary else AmberUi.TextDim,
                ring = false
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        if (isDownloading) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AmberSpinner(
                    color = AmberUi.AccentSoft,
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = downloadStatus.ifBlank { "Unduh..." },
                    style = NuxType.Caption,
                    color = AmberUi.AccentSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 96.dp)
                )
            }
        } else if (isInstalled) {
            AmberPillButton(
                text = "Terpasang",
                icon = Icons.Outlined.Check,
                filled = false,
                onClick = onOpen
            )
        } else {
            AmberPillButton(
                text = if (hit.projectType == "modpack") "Pasang pack" else "Pasang",
                onClick = onInstall
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, 3)
    return DecimalFormat("#,##0.#").format(bytes / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
}

private fun formatCompactNumber(number: Long): String {
    return when {
        number >= 1_000_000 -> DecimalFormat("#,##0.#").format(number / 1_000_000.0) + "M"
        number >= 1_000 -> DecimalFormat("#,##0.#").format(number / 1_000.0) + "K"
        else -> number.toString()
    }
}
