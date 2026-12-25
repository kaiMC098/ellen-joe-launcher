package com.israadev.nuxlauncher.ui.screens

import com.israadev.nuxlauncher.ui.components.amberPress
import com.israadev.nuxlauncher.ui.components.amberEnter
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.detectTapGestures
import com.israadev.nuxlauncher.ui.theme.AmberGlassKind
import com.israadev.nuxlauncher.ui.theme.amberGlass
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import com.israadev.nuxlauncher.ui.i18n.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.ViewInAr
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.LocalNuxScale
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.israadev.nuxlauncher.ui.theme.rememberCameraSideInsets
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.israadev.nuxlauncher.ui.theme.AmberStyle
import com.israadev.nuxlauncher.ui.theme.EllenBlur
import com.israadev.nuxlauncher.ui.theme.EllenColors
import com.israadev.nuxlauncher.ui.theme.EllenGlassLevel
import com.israadev.nuxlauncher.ui.theme.EllenGlassPresets
import com.israadev.nuxlauncher.ui.theme.EllenGlassRole
import com.israadev.nuxlauncher.ui.theme.EllenGlassUi
import com.israadev.nuxlauncher.ui.theme.LocalGlassBackdrop
import com.israadev.nuxlauncher.ui.theme.amberScrimBrush
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable as scrimClickable
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import com.israadev.nuxlauncher.core.download.InstallSession
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.israadev.nuxlauncher.BuildConfig
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.core.account.AccountManager
import com.israadev.nuxlauncher.core.background.BgImportResult
import com.israadev.nuxlauncher.core.background.HomeVideo
import com.israadev.nuxlauncher.core.crash.CrashManager
import com.israadev.nuxlauncher.core.download.MinecraftDownloader
import com.israadev.nuxlauncher.core.horizon.StarlingEngine
import com.israadev.nuxlauncher.core.horizon.StarlingFiles
import com.israadev.nuxlauncher.core.instance.InstanceInstaller
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.launch.GameLauncher
import com.israadev.nuxlauncher.core.modpack.ModpackStaging
import com.israadev.nuxlauncher.core.mods.NuxAddonImportManager
import com.israadev.nuxlauncher.core.mods.NuxModManager
import com.israadev.nuxlauncher.core.mods.SmartModPacks
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.UserAccount
import com.israadev.nuxlauncher.core.renderer.NuxRendererInfo
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.runtime.JavaRuntimeManager
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.ui.components.AmbientSampler
import com.israadev.nuxlauncher.ui.components.AmbientState
import com.israadev.nuxlauncher.ui.components.HomeInfo
import com.israadev.nuxlauncher.ui.components.HomeVideoLayer
import com.israadev.nuxlauncher.ui.components.LocalChristmasDecor
import com.israadev.nuxlauncher.ui.components.snowCap
import com.israadev.nuxlauncher.ui.components.HomeEffectBackLayer
import com.israadev.nuxlauncher.ui.components.HomeEffectFrontLayer
import com.israadev.nuxlauncher.ui.components.NuxButton
import com.israadev.nuxlauncher.ui.components.NuxDialog
import com.israadev.nuxlauncher.ui.components.NUX_NAV_ITEMS
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import com.israadev.nuxlauncher.ui.components.rememberPowerSaveMode
import com.israadev.nuxlauncher.ui.dialogs.AmberErrorDialog
import com.israadev.nuxlauncher.ui.dialogs.AssistantAboutEntry
import com.israadev.nuxlauncher.ui.dialogs.NuxAboutDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxAddonImportDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxCrashDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxDeleteInstanceDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxDownloadProgressDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxEditInstanceDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxInstancePickerDialog
import com.israadev.nuxlauncher.ui.dialogs.NuxRendererWarningDialog
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxElevation
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxReadable
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.israadev.nuxlauncher.ui.theme.NuxType
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.ui.text.font.FontFamily
import com.israadev.nuxlauncher.core.hud.FileHudDefaultProfileStore
import com.israadev.nuxlauncher.core.hud.FileHudProfileRepository
import com.israadev.nuxlauncher.core.hud.HudProfileManager
import com.israadev.nuxlauncher.core.hud.HudProfileResult
import com.israadev.nuxlauncher.core.models.LauncherSettings
import com.israadev.nuxlauncher.core.storage.DataLocation
import com.israadev.nuxlauncher.core.themes.PresetComponent
import com.israadev.nuxlauncher.core.themes.PresetFormat
import com.israadev.nuxlauncher.core.themes.PresetKind
import com.israadev.nuxlauncher.core.themes.PresetPackage
import com.israadev.nuxlauncher.core.themes.PresetReadResult
import com.israadev.nuxlauncher.core.themes.PresetSettings
import com.israadev.nuxlauncher.core.themes.PresetWriteResult
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

@Composable
fun DashboardScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentTab by rememberSaveable { mutableStateOf("home") }
    // Lembar samping (HUD Editor, Room, Asisten) yang terbuka di atas layar sekarang. Lembar
    // tidak mengganti seluruh tata letak, jadi layar di belakangnya tetap hidup.
    var sideSheet by rememberSaveable { mutableStateOf<String?>(null) }
    // Isi lembar terakhir: selama animasi menutup isinya tetap tampil, bukan kaca kosong.
    var lastSideSheet by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sideSheet) { if (sideSheet != null) lastSideSheet = sideSheet }
    // Info instance di Home bisa disembunyikan dengan ketuk dua kali supaya wallpaper terlihat
    // penuh. Diingat selama sesi (dan saat layar diputar), tidak ditulis ke pengaturan.
    var homeInfoExpanded by rememberSaveable { mutableStateOf(true) }
    // Jenis addon yang dibuka di halaman Mod dan tab tujuan tombol kembali
    // (dari Home = Home, dari layar kelola konten = layar kelola konten).
    var modsInitialType by rememberSaveable { mutableStateOf("mods") }
    var modsBackTab by rememberSaveable { mutableStateOf("home") }
    // Kembali dari alat konten ke layar asalnya (kelola isi instance atau tab Downloads).
    var contentToolsBackTab by rememberSaveable { mutableStateOf("instance_content") }
    // Công cụ nội dung mở trực tiếp từ rail (Xóa chunk / Bản đồ chunk).
    var contentToolsInitialTab by rememberSaveable { mutableStateOf<String?>(null) }
    // Kembali dari layar Buat Instance ke layar asalnya (Beranda atau tab 01 Downloads).
    var createInstanceBackTab by rememberSaveable { mutableStateOf("home") }
    // Sub-tab Pengaturan yang dibuka dari pintasan cepat di Home (null = tab 01).
    var settingsInitialTab by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(currentTab) {
        if (currentTab != "settings" && settingsInitialTab != null) settingsInitialTab = null
    }

    // Tombol Back sistem, gestur Back, dan tombol B gamepad: dari layar mana pun kembali ke layar asalnya
    // (sama dengan panah kembali di tiap layar), bukan menutup launcher. Di Home Back tetap keluar seperti biasa.
    BackHandler(enabled = currentTab != "home" && sideSheet == null) {
        currentTab = when (currentTab) {
            "gui_editor" -> "settings"
            "mods" -> modsBackTab
            "content_tools" -> contentToolsBackTab
            "create_instance" -> createInstanceBackTab
            else -> "home"
        }
    }

    // Controller: LB/RB berpindah antar tab (Home, Akun, Mod, Pengaturan).
    DisposableEffect(Unit) {
        val ids = NUX_NAV_ITEMS.map { it.id }
        val listener: (Int) -> Unit = { step ->
            val index = ids.indexOf(currentTab)
            if (index >= 0) currentTab = ids[(index + step + ids.size) % ids.size]
        }
        com.israadev.nuxlauncher.core.controls.GamepadNav.bumperListener = listener
        onDispose {
            if (com.israadev.nuxlauncher.core.controls.GamepadNav.bumperListener === listener) {
                com.israadev.nuxlauncher.core.controls.GamepadNav.bumperListener = null
            }
        }
    }

    val activeCrash by CrashManager.activeCrash.collectAsState()

    val instances by InstanceManager.instances.collectAsState()
    val selectedInstance by InstanceManager.selectedInstance.collectAsState()
    val currentAccount by AccountManager.currentAccount.collectAsState()
    val launcherSettings by SettingsManager.settings.collectAsState()

    var showEditInstanceDialog by remember { mutableStateOf(false) }
    var showInstancePicker by remember { mutableStateOf(false) }
    var instanceToDelete by remember { mutableStateOf<Instance?>(null) }
    var pendingLaunchInstance by remember { mutableStateOf<Instance?>(null) }
    var unsupportedRendererInfo by remember { mutableStateOf<NuxRendererInfo?>(null) }
    var pendingConflictInstance by remember { mutableStateOf<Instance?>(null) }
    var pendingConflictMessages by remember { mutableStateOf<List<String>>(emptyList()) }
    var showAboutDialog by remember { mutableStateOf(false) }
    // Titik masuk asisten: Tentang mengirim saran cepat (performa, crash, wiki) ke lembar yang sama.
    var assistantEntry by remember { mutableStateOf(AssistantAboutEntry.GENERAL) }
    var assistantSession by remember { mutableIntStateOf(0) }
    val openAssistant: (AssistantAboutEntry) -> Unit = { entry ->
        assistantEntry = entry
        assistantSession += 1
        sideSheet = "assistant"
    }
    val pendingImport by NuxAddonImportManager.pendingImport.collectAsState()

    // Status pemasangan dipegang InstallSession (hidup selama proses), bukan layar ini, supaya unduhan yang sedang
    // berjalan tidak ikut batal bila Beranda keluar dari komposisi atau Activity dibuat ulang. Layar hanya mengamatinya.
    val isDownloading = InstallSession.active
    // Kemajuan dibaca hanya oleh dialog unduhan, sehingga tiap kemajuan tidak menggambar ulang seluruh layar Home.
    val dl = InstallSession.progress

    // Latar belakang Home yang bisa diganti (foto, GIF, atau video dari galeri). Untuk video,
    // bgFile berisi satu bingkai diam (poster) dan videonya disimpan terpisah di bgVideoFile.
    val bgFile = remember { File(context.filesDir, BG_FILE_NAME) }
    val bgVideoFile = remember { HomeVideo.file(context) }
    var hasCustomBg by remember { mutableStateOf(bgFile.exists()) }
    var hasVideoBg by remember { mutableStateOf(bgFile.exists() && bgVideoFile.exists()) }
    var bgVersion by remember { mutableIntStateOf(0) }
    var showBgDialog by remember { mutableStateOf(false) }
    // Dialog paket preset (.ejtheme / .ejconf): jenis paket + aksi awal (ekspor/impor).
    var presetRequest by remember { mutableStateOf<Pair<PresetKind, PresetAction>?>(null) }

    // Animasi latar (GIF/video) boleh jalan atau tidak, plus suara video dan cahaya ambient.
    val powerSave = rememberPowerSaveMode()
    val animateBackground = launcherSettings.homeBgAnimate &&
        !(launcherSettings.homeBgPauseOnPowerSave && powerSave)
    val videoVolume = if (launcherSettings.homeBgSound) {
        val p = launcherSettings.homeBgVolume.coerceIn(0, 100) / 100f
        p * p
    } else {
        0f
    }

    val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            Toast.makeText(context, "Memproses berkas...", Toast.LENGTH_SHORT).show()
            scope.launch {
                val result = withContext(Dispatchers.IO) { importMedia(context, uri, bgFile, bgVideoFile) }
                when (result) {
                    BgImportResult.IMAGE, BgImportResult.VIDEO -> {
                        hasCustomBg = bgFile.exists()
                        hasVideoBg = bgVideoFile.exists()
                        bgVersion++
                        val msg = if (result == BgImportResult.VIDEO) {
                            "Video dipasang sebagai latar. Suara dan ambient diatur di Pengaturan > Tampilan > Latar & efek"
                        } else {
                            "Latar belakang diganti"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                    BgImportResult.TOO_BIG -> Toast.makeText(
                        context,
                        "Terlalu besar: foto atau GIF maksimal 30 MB, video maksimal 200 MB dan resolusi 2560 px",
                        Toast.LENGTH_LONG
                    ).show()
                    BgImportResult.UNSUPPORTED -> Toast.makeText(
                        context,
                        "Berkas tidak bisa dipakai. Pakai foto, GIF, atau video MP4 (H.264)",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    // Status unduhan instance terpilih: dihitung ulang hanya saat instance berganti
    // atau saat proses unduh selesai (hindari cek file di tiap recomposition).
    val isInstanceReady = remember(selectedInstance, isDownloading) {
        selectedInstance?.let { isInstanceReadyToPlay(context, it) } ?: false
    }

    // Pasang instance: siapkan Java, lalu unduh client, library, dan aset game. Dipakai tombol UNDUH
    // dan dipanggil otomatis begitu instance baru dibuat, supaya mod tidak lagi ditaruh sebelum
    // instance terpasang. Dialog unduhan memblokir layar sampai selesai atau dibatalkan.
    //
    // Instance dari modpack (layar Buat Instance): [packFile] adalah modpack yang baru dipilih. Berkasnya
    // disimpan dulu di folder instance sebagai penanda "isi modpack belum terpasang"; setelah game dan loader
    // terpasang, isinya dipasang, lalu penanda dihapus. Bila terputus atau dibatalkan, tombol UNDUH melanjutkan
    // dari penanda itu dengan [packFile] kosong.
    fun installInstance(inst: Instance, packFile: File? = null, packName: String = "") {
        InstanceInstaller.install(context, inst, packFile, packName)
    }

    // "Perbaiki instance": memeriksa ulang berkas versi/client dengan sidik jari resmi lalu mengunduh ulang yang
    // rusak. Lewat InstallSession yang sama dengan UNDUH (progres + Batal). Penanda isDownloaded TIDAK dimatikan
    // lebih dulu: bila perbaikan gagal, tombol PLAY tetap sesuai isi disk.
    fun repairInstance(inst: Instance) {
        if (isDownloading) {
            Toast.makeText(context, "Hãy đợi lần cài đặt đang chạy hoàn tất.", Toast.LENGTH_SHORT).show()
            return
        }
        val appContext = context.applicationContext
        InstallSession.start(appContext, inst.name, "Memeriksa berkas game ${inst.name}...") {
            val res = MinecraftDownloader(appContext).repairInstance(inst) { p, msg ->
                dl.progress = p
                dl.message = msg
            }
            if (!isActive) return@start
            // Status tombol PLAY dihitung ulang dari isi disk, berhasil maupun gagal (sebagian berkas bisa sudah diperbaiki).
            withContext(Dispatchers.IO) { InstanceManager.refreshDownloadStatus(appContext, inst.id) }
            if (res.isSuccess) {
                Toast.makeText(
                    appContext,
                    "Đã sửa instance ${inst.name}. Bấm CHƠI để vào game.",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(
                    appContext,
                    "Gagal memperbaiki ${inst.name}: ${res.exceptionOrNull()?.localizedMessage ?: "kesalahan tidak diketahui"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Starling: berkas resmi Minecraft (client, server, library, aset; ±500 MiB) diunduh launcher dengan dialog yang
    // sama seperti instance Java, bukan oleh layar penyiapan Starling. Setelah selesai, PLAY membuka Starling, yang
    // hanya menyiapkan game di HP (sekali saja). Tidak langsung dibuka: pemain perlu tahu penyiapan itu menyusul.
    fun downloadStarlingFiles(inst: Instance) {
        if (isDownloading) return
        val appContext = context.applicationContext
        // Lewat InstallSession yang sama dengan instance Java: ikut hidup bila layar dibuat ulang, dan Batal menghentikannya.
        InstallSession.start(appContext, inst.name, "Menyiapkan daftar berkas Rust...") {
            val res = StarlingFiles.download(appContext) { p ->
                dl.progress = p.fraction
                dl.message = starlingProgressMessage(p)
            }
            // Dibatalkan lewat tombol Batal: layar sudah dikembalikan oleh pemanggil, jangan disentuh lagi.
            if (!isActive) return@start

            if (res.isSuccess) {
                Toast.makeText(
                    appContext,
                    "Đã tải xong tệp Rust. Bấm CHƠI; lần đầu Rust sẽ tự chuẩn bị game trên máy.",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                Toast.makeText(
                    appContext, "Tải xuống thất bại: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // Tombol Batal di dialog unduhan. Berkas yang sudah selesai tetap dipakai; tekan UNDUH untuk melanjutkan.
    fun cancelInstall() {
        if (InstallSession.cancel()) {
            Toast.makeText(context, "Đã hủy tải xuống. Bấm TẢI để tiếp tục.", Toast.LENGTH_SHORT).show()
        }
    }

    // Tombol PLAY / UNDUH: unduh dulu bila belum lengkap, siapkan Java bila belum ada, lalu luncurkan.
    fun startInstance(inst: Instance, skipConflictCheck: Boolean = false, skipRendererWarning: Boolean = false) {
        val account = currentAccount
        if (account == null) {
            Toast.makeText(context, "Hãy tạo hoặc chọn tài khoản trước!", Toast.LENGTH_SHORT).show()
            currentTab = "accounts"
            return
        }

        // Mesin Rust (Starling): tanpa JVM. Berkas resmi game diunduh launcher dulu (dialog Amber); sesudahnya
        // Starling dibuka dan menyiapkan game di HP.
        if (StarlingEngine.isEngine(inst.loader)) {
            if (StarlingFiles.needsDownload(context)) {
                downloadStarlingFiles(inst)
            } else {
                StarlingEngine.launch(context, inst, account)
            }
            return
        }

        val isFullyDownloaded = inst.isDownloaded && InstanceManager.isInstanceDownloaded(context, inst)
        if (!isFullyDownloaded) {
            installInstance(inst)
        } else {
            // K4: kiểm tra xung đột mod trước khi launch (không tự xóa mod)
            if (!skipConflictCheck) {
                val jarNames = com.israadev.nuxlauncher.core.mods.NuxModManager.getTargetDir(context, inst, "mods")
                    .listFiles()
                    ?.filter { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }
                    ?.map { it.name } ?: emptyList()
                if (com.israadev.nuxlauncher.core.mods.shouldConfirmBeforeLaunch(jarNames)) {
                    val conflicts = SmartModPacks.detectModConflicts(context, inst)
                    pendingConflictMessages = conflicts.map { c -> "${c.title}: ${c.description}" }
                    pendingConflictInstance = inst
                    return
                }
            }

            val targetRuntime = JavaRuntimeManager.getRecommendedRuntime(inst.mcVersion)
            if (!JavaRuntimeManager.isRuntimeInstalled(context, targetRuntime)) {
                val appContext = context.applicationContext
                // Pekerjaan singkat (tanpa unduhan besar): tidak perlu penjaga proses. Lewat sesi yang sama, jadi tombol
                // Batal benar-benar menghentikannya (dulu hanya menutup dialog dan game tetap diluncurkan).
                InstallSession.start(
                    appContext, inst.name,
                    "Menyiapkan OpenJDK (${JavaRuntimeManager.getRuntimeDisplayName(targetRuntime)})...",
                    keepAlive = false
                ) {
                    val extRes = JavaRuntimeManager.extractRuntime(appContext, targetRuntime) { p, msg ->
                        dl.progress = p
                        dl.message = msg
                    }
                    if (!isActive) return@start
                    if (extRes.isSuccess) {
                        Toast.makeText(appContext, "Đang khởi chạy ${inst.name}...", Toast.LENGTH_SHORT).show()
                        GameLauncher.launch(appContext, inst, account)
                    } else {
                        InstallSession.reportFailure("Không chuẩn bị được Java", extRes.exceptionOrNull())
                    }
                }
                return
            }

            // Instance bisa punya renderer sendiri; bila tidak, ikut Pengaturan.
            val currentRendererInfo = NuxRendererRegistry.findRendererById(inst.overrideRenderer?.takeIf { it.isNotBlank() } ?: launcherSettings.selectedRenderer)
            val isSupported = NuxRendererRegistry.isSupportedForVersion(currentRendererInfo, inst.mcVersion)
            if (!isSupported && !skipRendererWarning) {
                unsupportedRendererInfo = currentRendererInfo
                pendingLaunchInstance = inst
            } else {
                Toast.makeText(context, "Đang khởi chạy ${inst.name}...", Toast.LENGTH_SHORT).show()
                GameLauncher.launch(context, inst, account)
            }
        }
    }

    if (currentTab == "gui_editor") {
        CustomGuiEditorScreen(
            onNavigateBack = { currentTab = "settings" },
            modifier = Modifier.fillMaxSize()
        )
        // Pemasangan tetap berjalan di latar saat editor terbuka: progres dan tombol batal harus tetap
        // bisa dijangkau, dan crash dari proses lain tetap dilaporkan.
        if (isDownloading) {
            DownloadDialogHost(name = InstallSession.targetName, state = dl, onCancel = { cancelInstall() })
        }
        activeCrash?.let { crash ->
            NuxCrashDialog(
                crashInfo = crash,
                onDismiss = { CrashManager.dismissCrash(context) }
            )
        }
    } else {
        // Semua layar utama memakai layar penuh dengan latar pilihan pengguna di belakangnya.
        // Jarak kiri/kanan hanya selebar kamera (plus sedikit celah); navigasi sistem tidak dihitung.
        val (leftInset, rightInset) = rememberCameraSideInsets()

        // Đã tắt hiệu ứng Noel mặc định để giao diện gọn gàng hơn.
        val christmasDecor = false

        // Shell navigasi (rel kiri + bar atas) di layar utama. Ambang lebarnya sama dengan HomeScene:
        // rel tegak baru masuk akal saat layar cukup lapang (landscape/tablet), di portrait tetap
        // memakai bar navigasi mendatar yang sudah ada.
        val shellWide = LocalConfiguration.current.screenWidthDp / LocalNuxScale.current.scaleFactor >= 760f
        val shellRailSpace = if (shellWide) (HOME_RAIL_WIDTH_DP + HOME_RAIL_GAP_DP).dp else 0.dp
        // Sorotan rel mengikuti rute yang benar-benar tampil, termasuk dialog yang sedang terbuka.
        val activeRailId = when {
            showInstancePicker -> "instances"
            showAboutDialog -> "support"
            currentTab == "content_tools" && contentToolsInitialTab == "chunk_map" -> "chunk_map"
            else -> railActiveId(currentTab, sideSheet)
        }
        // Tiap entri rel memanggil rute yang sudah ada; tidak ada layar baru yang dibuat di sini.
        val onRailSelect: (String) -> Unit = { id ->
            when (id) {
                "home" -> currentTab = "home"
                "instances" -> showInstancePicker = true
                "download" -> {
                    modsInitialType = "mods"
                    modsBackTab = "home"
                    currentTab = "mods"
                }
                "accounts" -> currentTab = "accounts"
                "settings" -> currentTab = "settings"
                "assistant" -> openAssistant(AssistantAboutEntry.GENERAL)
                "chunk_clean" -> {
                    contentToolsBackTab = "instance_content"
                    contentToolsInitialTab = "chunks"
                    currentTab = "content_tools"
                }
                "chunk_map" -> {
                    contentToolsBackTab = "instance_content"
                    contentToolsInitialTab = "chunk_map"
                    currentTab = "content_tools"
                }
                "launcher_mods" -> currentTab = "launcher_mods"
                "support" -> showAboutDialog = true
            }
        }

        // Latar pilihan pengguna (foto/GIF/video, atau gambar bawaan) dan lapisan gelap tipisnya dipakai
        // di semua layar. Untuk kaca terkendali (LIGHT/FULL) atau gaya Liquid Glass lama, latar direkam
        // lalu diburamkan sekali di sini dan dipakai semua permukaan kaca (Android 12 ke atas; di bawah
        // itu otomatis kembali ke permukaan tembus pandang).
        val glassOn = EllenGlassUi.effective != EllenGlassLevel.OFF
        val legacyLiquid = AmberUi.style == AmberStyle.LIQUID && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val liquid = (legacyLiquid || glassOn) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val rawBackdrop = rememberGraphicsLayer()
        val blurBackdrop = rememberGraphicsLayer()
        // Gaya Liquid lama memakai 26dp; preset Ellen menentukan sendiri tebal blur-nya.
        val blurDp = if (legacyLiquid) EllenBlur.Backdrop else EllenGlassPresets.spec(EllenGlassUi.effective).blurDp
        val blurPx = with(LocalDensity.current) { blurDp.toPx() }
        // Redupkan latar: hanya gaya Liquid lama yang mengurangi lapisan gelapnya; kaca terkendali
        // sudah punya tabir sendiri di belakang teks, jadi latar tetap digelapkan penuh.
        val scrim = remember(launcherSettings.bgDim, legacyLiquid) {
            amberScrimBrush(launcherSettings.bgDim / 100f * (if (legacyLiquid) 0.7f else 1f))
        }
        SideEffect {
            AmberUi.applyDim(launcherSettings.bgDim / 100f)
            // Menyesuaikan tingkat kaca dengan RAM perangkat dan Penghemat Baterai Android.
            EllenGlassUi.refreshEnvironment(context, launcherSettings, powerSave)
            if (liquid) {
                // Latar yang diburamkan dibuat lebih hidup warnanya supaya kaca terasa menyatu dengan wallpaper.
                blurBackdrop.renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                blurBackdrop.colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.5f) })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(NuxColors.Ink)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        rawBackdrop.record { this@drawWithContent.drawContent() }
                        drawLayer(rawBackdrop)
                        // Yang direkam hanya wallpaper (tanpa lapisan gelap), jadi kaca menampilkan warna aslinya.
                        if (liquid) blurBackdrop.record { drawLayer(rawBackdrop) }
                    }
            ) {
                HomeBackground(
                    customFile = if (hasCustomBg) bgFile else null,
                    bgPreset = launcherSettings.bgPreset,
                    version = bgVersion,
                    videoFile = if (hasVideoBg && hasCustomBg) bgVideoFile else null,
                    animate = animateBackground,
                    videoVolume = videoVolume,
                    ambient = null,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (currentTab != "home") {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scrim)
                )
            }

            // Efek pilihan (salju, sakura, daun, dan lainnya) di belakang semua UI: banyak di Home, sedikit dan redup di
            // layar lain (seperti di dalam ruangan).
            if (launcherSettings.snowEnabled) {
                HomeEffectBackLayer(
                    effect = launcherSettings.homeEffect,
                    amount = launcherSettings.snowAmount,
                    indoor = currentTab != "home"
                )
            }

            CompositionLocalProvider(
                LocalGlassBackdrop provides (if (liquid) blurBackdrop else null),
                // Navigasi sudah disediakan shell (bar atas + rel/bilah bawah), jadi pil lama disembunyikan.
                LocalShellNavActive provides true,
                // Salju di tepi UI dan pohon mini: menyala bersama efek Salju di musim Natal, di semua tampilan.
                LocalChristmasDecor provides christmasDecor
            ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Bar kaca atas milik shell: breadcrumb layar sekarang, pintasan kaca, lencana
                // Beta/Dev, File, dan jam sistem. Di layar sempit dipangkas jadi satu baris ringkas.
                val shellBack: (() -> Unit)? = if (currentTab == "home") null else {
                    {
                        currentTab = when (currentTab) {
                            "mods" -> modsBackTab
                            "content_tools" -> contentToolsBackTab
                            "create_instance" -> createInstanceBackTab
                            "launcher_mods" -> "settings"
                            else -> "home"
                        }
                    }
                }
                EllenTopGlassBar(
                    crumbs = shellBreadcrumbs(
                        tab = currentTab,
                        sideSheet = sideSheet,
                        modsType = modsInitialType,
                        instanceName = selectedInstance?.name,
                        contentToolsTab = contentToolsInitialTab
                    ),
                    onBack = shellBack,
                    glassLevel = EllenGlassLevel.fromId(launcherSettings.glassLevel),
                    onGlassLevelChange = { level ->
                        // Pintasan ini menulis pengaturan yang sama dengan Pengaturan > Tampilan.
                        SettingsManager.updateSettings(
                            context,
                            SettingsManager.settings.value.copy(glassLevel = level.id)
                        )
                        EllenGlassUi.applyLevel(level)
                    },
                    onOpenFiles = if (currentTab == "file_manager") null else ({ currentTab = "file_manager" }),
                    onOpenQuickSettings = { currentTab = "settings" },
                    startInset = leftInset,
                    endInset = rightInset
                )
                // Nội dung chính: rail trái cố định + cột nội dung phải (không overlay).
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (shellWide && !launcherSettings.desktopMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(start = leftInset + 8.dp, top = 10.dp, bottom = 10.dp),
                            contentAlignment = Alignment.TopStart
                        ) {
                            EllenShellRail(
                                activeId = activeRailId,
                                onSelect = onRailSelect,
                                modifier = Modifier.amberEnter(delayMs = 40, riseDp = 0.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
            when (currentTab) {
                // Home: layar penuh không sidebar đè nội dung.
                "home" -> NuxReadable {
                    if (launcherSettings.desktopMode) {
                        // Mode Desktop (dinyalakan manual di Pengaturan > Tampilan): layar bergaya PC sebagai ganti Home.
                        // Semua aksinya memakai dialog dan alur yang sama dengan Home biasa.
                        DesktopScreen(
                            instances = instances,
                            account = currentAccount,
                            startInset = leftInset,
                            endInset = rightInset,
                            onPlay = { inst -> startInstance(inst) },
                            onEdit = { inst ->
                                InstanceManager.selectInstance(inst)
                                showEditInstanceDialog = true
                            },
                            onManageContent = { inst ->
                                InstanceManager.selectInstance(inst)
                                currentTab = "instance_content"
                            },
                            onOpenFolder = { inst ->
                                Toast.makeText(context, "Đang mở thư mục instance...", Toast.LENGTH_SHORT).show()
                                InstanceManager.openInstanceFolder(context, inst)
                            },
                            onDelete = { inst -> instanceToDelete = inst },
                            onCreateInstance = {
                                createInstanceBackTab = "home"
                                currentTab = "create_instance"
                            },
                            onChangeWallpaper = { showBgDialog = true },
                            onNavigate = { tab ->
                                if (tab == "mods") {
                                    modsInitialType = "mods"
                                    modsBackTab = "home"
                                }
                                currentTab = tab
                            },
                            onOpenAbout = { showAboutDialog = true },
                            onExitDesktop = {
                                SettingsManager.updateSettings(
                                    context,
                                    SettingsManager.settings.value.copy(desktopMode = false)
                                )
                                Toast.makeText(
                                    context,
                                    "Mode Desktop dimatikan. Nyalakan lagi di Pengaturan > Tampilan.",
                                    Toast.LENGTH_LONG
                                ).show()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val effectiveRenderer = selectedInstance?.overrideRenderer?.takeIf { it.isNotBlank() } ?: launcherSettings.selectedRenderer
                        val rendererLabel = remember(effectiveRenderer) {
                            val info = NuxRendererRegistry.findRendererById(effectiveRenderer)
                            HomeInfo.rendererLabel(info.id, info.displayName)
                        }
                        HomeDashboard(
                            instance = selectedInstance,
                            settings = launcherSettings,
                            account = currentAccount,
                            isReady = isInstanceReady,
                            installing = isDownloading,
                            assistantEnabled = launcherSettings.assistantEnabled,
                            onPlay = { selectedInstance?.let { startInstance(it) } },
                            onEditInstance = { showEditInstanceDialog = true },
                            onPickInstance = { showInstancePicker = true },
                            onCreateInstance = {
                                createInstanceBackTab = "home"
                                currentTab = "create_instance"
                            },
                            onNavigate = { tab ->
                                if (tab == "mods") {
                                    modsInitialType = "mods"
                                    modsBackTab = "home"
                                }
                                currentTab = tab
                            },
                            onOpenSettingsTab = { tab ->
                                settingsInitialTab = tab
                                currentTab = "settings"
                            },
                            onOpenAssistant = { openAssistant(AssistantAboutEntry.GENERAL) },
                            onOpenHudEditor = { sideSheet = "hud_editor" },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 8.dp, end = rightInset)
                        )
                    }
                }

                // Mod, kelola konten, Buat Instance, Akun, dan Pengaturan: layar penuh dengan pil navigasi yang sama
                // di kiri atas (kembali, Mod, Akun, Pengaturan).
                // key(currentTab): tiap pindah layar, layar baru masuk pelan (transparan ke penuh sambil naik sedikit)
                else -> key(currentTab) { Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 8.dp, end = rightInset)
                        .amberEnter(riseDp = 12.dp)
                ) {
                    NuxReadable {
                        val openMods = {
                            modsInitialType = "mods"
                            modsBackTab = "home"
                            currentTab = "mods"
                        }
                        when (currentTab) {
                            "mods" -> ModsScreen(
                                onNavigateBack = { currentTab = modsBackTab },
                                onOpenAccounts = { currentTab = "accounts" },
                                onOpenSettings = { currentTab = "settings" },
                                initialType = modsInitialType,
                                // Tab 01 Minecraft membuka alur versi/instance yang sudah ada.
                                onOpenMinecraftVersions = {
                                    createInstanceBackTab = "mods"
                                    currentTab = "create_instance"
                                },
                                // Tab 07 Schematic membuka alat konten; kembali lagi ke Downloads.
                                onOpenContentTools = {
                                    contentToolsBackTab = "mods"
                                    currentTab = "content_tools"
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            "instance_content" -> ModsScreen(
                                mode = ModsMode.MANAGE,
                                onNavigateBack = { currentTab = "home" },
                                onOpenAccounts = { currentTab = "accounts" },
                                onOpenSettings = { currentTab = "settings" },
                                onOpenBrowse = { type ->
                                    modsInitialType = type
                                    modsBackTab = "instance_content"
                                    currentTab = "mods"
                                },
                                onOpenContentTools = {
                                    contentToolsBackTab = "instance_content"
                                    currentTab = "content_tools"
                                },
                                onOpenMinecraftVersions = {
                                    createInstanceBackTab = "instance_content"
                                    currentTab = "create_instance"
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            // Alat isi instance: schematic, model YSM, pembersih chunk. Dibuka dari
                            // Công cụ nội dung mở từ màn quản lý nội dung hoặc tab tải xuống; quay lại màn trước.
                            "content_tools" -> ContentToolsScreen(
                                onNavigateBack = { currentTab = contentToolsBackTab },
                                initialTab = contentToolsInitialTab,
                                modifier = Modifier.fillMaxSize()
                            )
                            "create_instance" -> CreateInstanceScreen(
                                onNavigateBack = { currentTab = createInstanceBackTab },
                                onInstanceCreated = { newInst ->
                                    InstanceManager.createInstance(context, newInst)
                                    currentTab = "home"
                                    if (StarlingEngine.isEngine(newInst.loader) && StarlingFiles.needsDownload(context)) {
                                        // Starling: berkas resmi game diunduh launcher, langsung setelah instance dibuat
                                        Toast.makeText(context, "Instance ${newInst.name} dibuat. Mengunduh game...", Toast.LENGTH_SHORT).show()
                                        downloadStarlingFiles(newInst)
                                    } else if (newInst.isDownloaded) {
                                        // Mesin Horizon (Rust) tidak butuh unduhan lewat launcher
                                        Toast.makeText(context, "Instance ${newInst.name} berhasil dibuat!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        // Langsung unduh supaya mod tidak ditambahkan sebelum instance terpasang
                                        Toast.makeText(context, "Instance ${newInst.name} dibuat. Mengunduh game...", Toast.LENGTH_SHORT).show()
                                        installInstance(newInst)
                                    }
                                },
                                onModpackImport = { newInst, packFile, archiveName ->
                                    InstanceManager.createInstance(context, newInst)
                                    currentTab = "home"
                                    Toast.makeText(
                                        context,
                                        "Instance ${newInst.name} dibuat. Mengunduh game dan modpack...",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    installInstance(newInst, packFile, archiveName)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            "file_manager" -> FileManagerScreen(
                                onBack = { currentTab = "home" }
                            )
                            "accounts" -> AccountsScreen(
                                onNavigateBack = { currentTab = "home" },
                                onOpenMods = openMods,
                                onOpenSettings = { currentTab = "settings" },
                                modifier = Modifier.fillMaxSize()
                            )
                            // Mod launcher (.ejmod): tema dan widget HUD. Dibuka dari Pengaturan.
                            "launcher_mods" -> LauncherModsScreen(
                                onNavigateBack = { currentTab = "settings" },
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> SettingsScreen(
                                onNavigateBack = { currentTab = "home" },
                                onOpenMods = openMods,
                                onOpenAccounts = { currentTab = "accounts" },
                                onOpenGuiEditor = { currentTab = "gui_editor" },
                                onOpenHudEditor = { sideSheet = "hud_editor" },
                                onOpenMultiplayer = { sideSheet = "multiplayer" },
                                onOpenLauncherMods = { currentTab = "launcher_mods" },
                                onOpenAssistant = { openAssistant(AssistantAboutEntry.GENERAL) },
                                onChangeBackground = { showBgDialog = true },
                                initialTab = settingsInitialTab,
                                modifier = Modifier.fillMaxSize()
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

            // Beberapa partikel efek di atas UI supaya suasananya terasa (tidak menghalangi sentuhan).
            if (launcherSettings.snowEnabled) {
                HomeEffectFrontLayer(
                    effect = launcherSettings.homeEffect,
                    amount = launcherSettings.snowAmount,
                    indoor = currentTab != "home"
                )
            }

            // Lembar samping editorial: HUD Editor, Multipemain, dan Asisten AI terbuka di atas
            // layar yang sedang terbuka (biasanya Pengaturan), bukan mengganti seluruh tata letak.
            // Tabir bisa diketuk, tombol Back menutup lembar, dan isinya layar yang sama seperti dulu.
            CompositionLocalProvider(LocalGlassBackdrop provides (if (liquid) blurBackdrop else null)) {
                EllenSideSheet(
                    open = sideSheet != null,
                    onDismiss = { sideSheet = null }
                ) {
                    when (sideSheet ?: lastSideSheet) {
                        "hud_editor" -> HudEditorScreen(
                            onNavigateBack = { sideSheet = null },
                            modifier = Modifier.fillMaxSize()
                        )
                        "multiplayer" -> MultiplayerScreen(
                            onNavigateBack = { sideSheet = null },
                            modifier = Modifier.fillMaxSize()
                        )
                        "assistant" -> AssistantScreen(
                            onNavigateBack = { sideSheet = null },
                            modifier = Modifier.fillMaxSize(),
                            initialFeature = assistantEntry.feature,
                            initialGuidance = assistantEntry.guidance,
                            sessionKey = assistantSession
                        )
                    }
                }
            }

            // Không vẽ dây đèn Giáng Sinh đè lên thanh điều hướng trên cùng.
        }

        // Dialog ganti latar belakang
        if (showBgDialog) {
            BackgroundDialog(
                hasCustom = hasCustomBg,
                currentPreset = launcherSettings.bgPreset,
                currentAccent = launcherSettings.accentColor,
                onSelectPreset = { presetId ->
                    bgFile.delete()
                    bgVideoFile.delete()
                    hasCustomBg = false
                    hasVideoBg = false
                    bgVersion++
                    SettingsManager.updateSettings(
                        context,
                        SettingsManager.settings.value.copy(bgPreset = presetId)
                    )
                    showBgDialog = false
                },
                onSelectAccent = { accentId ->
                    AmberUi.setAccent(accentId)
                    SettingsManager.updateSettings(
                        context,
                        SettingsManager.settings.value.copy(accentColor = accentId)
                    )
                },
                onPick = {
                    showBgDialog = false
                    pickBackground.launch(arrayOf("image/*", "video/*"))
                },
                onReset = {
                    showBgDialog = false
                    bgFile.delete()
                    bgVideoFile.delete()
                    hasCustomBg = false
                    hasVideoBg = false
                    bgVersion++
                    SettingsManager.updateSettings(
                        context,
                        SettingsManager.settings.value.copy(bgPreset = "default")
                    )
                    Toast.makeText(context, "Latar belakang dikembalikan ke bawaan", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showBgDialog = false }
            )
        }

        // Dialog paket preset: pilih komponen lalu ekspor/impor .ejtheme atau .ejconf.
        presetRequest?.let { request ->
            PresetDialogHost(
                kind = request.first,
                initialAction = request.second,
                instanceId = selectedInstance?.id.orEmpty(),
                onApplyWallpaper = {
                    // Tema membawa wallpaper: latar kustom lama diganti preset dari paket,
                    // sama seperti memilih preset di dialog latar.
                    bgFile.delete()
                    bgVideoFile.delete()
                    hasCustomBg = false
                    hasVideoBg = false
                    bgVersion++
                },
                onDismiss = { presetRequest = null }
            )
        }

        // Pemilih instance (ganti, tambah, ubah, hapus, buka folder)
        if (showInstancePicker) {
            NuxInstancePickerDialog(
                instances = instances,
                selectedId = selectedInstance?.id,
                onSelect = { inst ->
                    InstanceManager.selectInstance(inst)
                    showInstancePicker = false
                },
                onOpenFolder = { inst ->
                    showInstancePicker = false
                    Toast.makeText(context, "Đang mở thư mục instance...", Toast.LENGTH_SHORT).show()
                    InstanceManager.openInstanceFolder(context, inst)
                },
                onEdit = { inst ->
                    showInstancePicker = false
                    InstanceManager.selectInstance(inst)
                    showEditInstanceDialog = true
                },
                onDelete = { inst ->
                    showInstancePicker = false
                    instanceToDelete = inst
                },
                onAdd = {
                    showInstancePicker = false
                    createInstanceBackTab = "home"
                    currentTab = "create_instance"
                },
                onDismiss = { showInstancePicker = false },
                onTogglePin = { inst -> InstanceManager.setPinned(context, inst.id, !inst.pinned) }
            )
        }

        // Edit Instance Dialog
        if (showEditInstanceDialog) {
            selectedInstance?.let { inst ->
                NuxEditInstanceDialog(
                    instance = inst,
                    onDismiss = { showEditInstanceDialog = false },
                    onInstanceUpdated = { updated ->
                        InstanceManager.updateInstance(context, updated)
                    },
                    onOpenContent = {
                        showEditInstanceDialog = false
                        currentTab = "instance_content"
                    },
                    // Mesin Rust tidak memakai berkas game dari launcher: tidak ada yang perlu diverifikasi
                    onRepair = if (StarlingEngine.isEngine(inst.loader)) null else {
                        {
                            showEditInstanceDialog = false
                            // Verifikasi sungguhan: berkas versi/client yang rusak dihapus dan diunduh ulang.
                            repairInstance(inst)
                        }
                    },
                    onInstanceDeleted = { toDelete ->
                        InstanceManager.deleteInstance(context, toDelete.id)
                        Toast.makeText(context, "Instance ${toDelete.name} berhasil dihapus!", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // Delete Instance Confirmation Dialog
        instanceToDelete?.let { inst ->
            NuxDeleteInstanceDialog(
                instance = inst,
                onConfirm = {
                    instanceToDelete = null
                    InstanceManager.deleteInstance(context, inst.id)
                    Toast.makeText(context, "Đã xóa instance ${inst.name}!", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { instanceToDelete = null }
            )
        }

        // Download Progress Dialog
        if (isDownloading) {
            DownloadDialogHost(name = InstallSession.targetName, state = dl, onCancel = { cancelInstall() })
        }

        // Pemasangan gagal: dialog yang menetap (bisa disalin), bukan Toast yang hilang dalam beberapa detik
        InstallSession.failure?.let { failed ->
            val retryId = failed.retryInstanceId
            val retry: (() -> Unit)? = if (retryId == null) {
                null
            } else {
                {
                    val target = InstanceManager.instances.value.firstOrNull { it.id == retryId }
                    InstallSession.dismissFailure()
                    if (target != null) installInstance(target)
                }
            }
            AmberErrorDialog(
                title = failed.title,
                message = failed.message,
                detail = failed.detail,
                onDismiss = { InstallSession.dismissFailure() },
                onRetry = retry
            )
        }

        // K4: Cảnh báo xung đột mod trước khi launch
        val conflictInst = pendingConflictInstance
        if (conflictInst != null) {
            com.israadev.nuxlauncher.ui.components.AmberAlert(
                onDismissRequest = {
                    pendingConflictInstance = null
                    pendingConflictMessages = emptyList()
                },
                title = "Phát hiện xung đột mod",
                icon = "⚠️",
                accent = com.israadev.nuxlauncher.ui.theme.AmberUi.Danger,
                actions = {
                    com.israadev.nuxlauncher.ui.components.AmberButton(
                        text = "Batal",
                        onClick = {
                            pendingConflictInstance = null
                            pendingConflictMessages = emptyList()
                        },
                        style = com.israadev.nuxlauncher.ui.components.AmberButtonStyle.Ghost
                    )
                    com.israadev.nuxlauncher.ui.components.AmberButton(
                        text = "Vẫn chơi",
                        onClick = {
                            val toLaunch = pendingConflictInstance
                            pendingConflictInstance = null
                            pendingConflictMessages = emptyList()
                            if (toLaunch != null) startInstance(toLaunch, skipConflictCheck = true, skipRendererWarning = true)
                        },
                        style = com.israadev.nuxlauncher.ui.components.AmberButtonStyle.Primary
                    )
                }
            ) {
                pendingConflictMessages.forEach { msg ->
                    Text(
                        text = Tr.t(msg),
                        color = com.israadev.nuxlauncher.ui.theme.AmberUi.Text,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        // Unsupported Renderer Warning Dialog (Persis seperti Zalith)
        val warnRenderer = unsupportedRendererInfo
        val launchInst = pendingLaunchInstance
        if (warnRenderer != null && launchInst != null) {
            NuxRendererWarningDialog(
                renderer = warnRenderer,
                mcVersion = launchInst.mcVersion,
                onConfirm = {
                    val toLaunch = pendingLaunchInstance
                    val account = currentAccount
                    unsupportedRendererInfo = null
                    pendingLaunchInstance = null
                    if (toLaunch != null && account != null) {
                        val jarNames = com.israadev.nuxlauncher.core.mods.NuxModManager.getTargetDir(context, toLaunch, "mods")
                            .listFiles()
                            ?.filter { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }
                            ?.map { it.name } ?: emptyList()
                        if (com.israadev.nuxlauncher.core.mods.shouldConfirmBeforeLaunch(jarNames)) {
                            val conflicts = SmartModPacks.detectModConflicts(context, toLaunch)
                            pendingConflictMessages = conflicts.map { c -> "${c.title}: ${c.description}" }
                            pendingConflictInstance = toLaunch
                        } else {
                            Toast.makeText(context, "Meluncurkan ${toLaunch.name}...", Toast.LENGTH_SHORT).show()
                            GameLauncher.launch(context, toLaunch, account)
                        }
                    }
                },
                onDismiss = {
                    unsupportedRendererInfo = null
                    pendingLaunchInstance = null
                }
            )
        }

        // Game Crash Popup Dialog
        activeCrash?.let { crash ->
            NuxCrashDialog(
                crashInfo = crash,
                onDismiss = {
                    CrashManager.dismissCrash(context)
                }
            )
        }

        // External Addon Import Dialog (Open With from File Manager)
        pendingImport?.let { importItem ->
            NuxAddonImportDialog(
                pendingImport = importItem,
                onDismiss = {
                    NuxAddonImportManager.clearPendingImport()
                }
            )
        }

        // About & Open Source Licenses Dialog (GPL-3.0 & Zalith Compliance)
        if (showAboutDialog) {
            NuxAboutDialog(
                onDismissRequest = { showAboutDialog = false },
                // Tentang adalah tempat utama asisten: tutup dialog dulu, lalu buka lembar samping.
                onOpenAssistant = { entry ->
                    showAboutDialog = false
                    openAssistant(entry)
                }
            )
        }
    }
}

/**
 * Layar Home gaya editorial Ellen: banner Minecraft Java, peluncuran cepat instance aktif,
 * pengaturan cepat, deretan instance pengguna, kartu akun & skin, dan dua kartu preset
 * (.ejtheme / .ejconf). Latar (foto/GIF/video) digambar DashboardScreen di belakang semua layar,
 * jadi kartu di sini memakai kaca tipis di atasnya.
 *
 * Semua aksi lama tetap ada: pil pemain (menu akun cepat), ganti/ubah/kelola instance, perbaiki,
 * main/unduh, buat instance, bar navigasi di layar sempit, dan asisten AI bila dinyalakan.
 * Bila [showSkin] menyala, pratinjau skin akun aktif tampil kecil di kartu akun; figurnya hanya
 * diputar jari (geser kiri-kanan), tidak pernah berputar sendiri, dan digambar di kanvas biasa
 * tanpa WebView.
 */
@Composable
private fun HomeScene(
    instance: Instance?,
    instances: List<Instance>,
    settings: LauncherSettings,
    isReady: Boolean,
    installing: Boolean,
    account: UserAccount?,
    showSkin: Boolean,
    skinScale: Float,
    skinAnimationEnabled: Boolean,
    skinAnimationPose: String,
    uiAnimations: Boolean,
    lowEndMode: Boolean,
    rendererLabel: String,
    performanceProfile: String,
    hasVideoBackground: Boolean,
    onCyclePerformance: () -> Unit,
    onOpenAbout: () -> Unit,
    onPickInstance: () -> Unit,
    onSelectInstance: (Instance) -> Unit,
    onPlayInstance: (Instance) -> Unit,
    onPlay: () -> Unit,
    onRepair: () -> Unit,
    onCreateInstance: () -> Unit,
    onEditInstance: () -> Unit,
    onChangeWallpaper: () -> Unit,
    onOpenPreset: (PresetKind, PresetAction) -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSettingsTab: (Int) -> Unit,
    startInset: Dp,
    endInset: Dp,
    infoExpanded: Boolean,
    onToggleInfo: () -> Unit,
    assistantEnabled: Boolean,
    onOpenAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    val freeRamMb = rememberFreeRamMb()
    // PLAY sedang diproses (persiapan berkas di thread latar): tombol menampilkan status dan tidak menerima ketukan lagi
    val launching by GameLauncher.busy.collectAsState()
    val config = LocalConfiguration.current
    // Ambang dihitung dari ukuran rancangan (ukuran layar dibagi skala UI), bukan dp mentah.
    val uiScale = LocalNuxScale.current.scaleFactor
    val designWidthDp = config.screenWidthDp / uiScale
    val designHeightDp = config.screenHeightDp / uiScale
    val compact = designWidthDp < 760f
    // Layar lebar (landscape/tablet): navigasi pindah ke rel tegak di kiri; layar sempit memakai bar bawah.
    val wideLayout = !compact
    val railSpace = if (wideLayout) (HOME_RAIL_WIDTH_DP + HOME_RAIL_GAP_DP).dp else 0.dp
    val contentStart = startInset + 16.dp + railSpace
    val heroHeight = when {
        designHeightDp < 400f -> 124.dp
        compact -> 150.dp
        else -> 172.dp
    }

    // Geometri editorial: kartu asimetris dengan satu sudut terpotong diagonal (chamfer).
    val chipShape = remember { EditorialCutShape(corner = 16.dp, chamfer = 12.dp, cutCorner = 0) }
    val miniShape = remember { EditorialCutShape(corner = 14.dp, chamfer = 10.dp, cutCorner = 2) }

    // Menu akun cepat di bawah pil pemain: ganti, hapus, dan tambah akun tanpa membuka tab Akun
    val context = LocalContext.current
    val accounts by AccountManager.accounts.collectAsState()
    var accountMenuOpen by remember { mutableStateOf(false) }
    var showAddAccount by remember { mutableStateOf(false) }
    var accountToDelete by remember { mutableStateOf<UserAccount?>(null) }

    // Back saat menu akun terbuka: tutup menunya saja.
    BackHandler(enabled = accountMenuOpen) { accountMenuOpen = false }

    // Instance "terbaru" = yang paling akhir dibuat. Lencana hanya muncul bila memang ada
    // pembanding lain, jadi tidak ada data palsu dan tidak ada lencana saat instance hanya satu.
    val latestInstanceId = remember(instances) {
        if (instances.size < 2) null else instances.maxByOrNull { it.createdTime }?.id
    }

    Box(modifier = modifier) {
        // Tabir gelap di tepi layar: teks dan tombol putih tetap terbaca di atas wallpaper.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to NuxColors.Ink.copy(alpha = 0.42f),
                        0.26f to NuxColors.Ink.copy(alpha = 0.10f),
                        0.55f to NuxColors.Ink.copy(alpha = 0.12f),
                        0.80f to NuxColors.Ink.copy(alpha = 0.48f),
                        1f to NuxColors.Ink.copy(alpha = 0.88f)
                    )
                )
                .background(
                    Brush.horizontalGradient(
                        0f to NuxColors.Ink.copy(alpha = 0.50f),
                        0.50f to Color.Transparent
                    )
                )
                .background(
                    Brush.horizontalGradient(
                        0.60f to Color.Transparent,
                        1f to NuxColors.Ink.copy(alpha = 0.26f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = contentStart,
                    end = endInset + 16.dp,
                    top = 16.dp,
                    bottom = 16.dp
                )
        ) {
            // ---- BARIS ATAS: pil pemain di kiri, chip performa dan tombol Tentang di kanan ----
            Row(
                modifier = Modifier.fillMaxWidth().amberEnter(riseDp = (-10).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Grup kiri mengambil sisa ruang setelah grup kanan diukur. Dengan begitu pil akun
                // menyingkat dengan elipsis dan tidak pernah mendorong chip performa / Tentang keluar layar.
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tulang crimson editorial di depan pil pemain (hanya saat ruangnya lapang).
                    if (wideLayout) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(26.dp)
                                .background(
                                    Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary))
                                )
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    // Pil pemain (ketuk = menu akun cepat)
                    Row(
                        modifier = Modifier
                            .height(44.dp)
                            .amberPress()
                            .clip(chipShape)
                            .amberGlass(chipShape, AmberGlassKind.Home)
                            .clickable {
                                // Belum ada akun: langsung buka dialog tambah akun
                                if (accounts.isEmpty()) showAddAccount = true
                                else accountMenuOpen = !accountMenuOpen
                            }
                            .padding(start = 8.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (account != null) {
                            NuxAccountAvatar(
                                account = account,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, NuxGradients.edge(AmberUi.BorderStrong), CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(AmberUi.AccentBrush, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = AmberUi.Text,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = account?.username ?: "Tambah akun",
                            color = AmberUi.Text,
                            style = NuxType.BodyStrong,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            // Nama menyingkat lebih dulu; avatar dan chevron tidak pernah terdorong keluar pil.
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(max = if (compact) 96.dp else 150.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (accountMenuOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = Tr.t("Ganti akun"),
                            tint = AmberUi.SecondarySoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Grup kanan: ukurannya tetap dan diukur lebih dulu oleh Row, jadi selalu utuh.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (perfIcon, perfLabel) = when (performanceProfile) {
                        "battery" -> Icons.Outlined.BatterySaver to "Hemat"
                        "performance" -> Icons.Outlined.Bolt to "Performa"
                        else -> Icons.Outlined.Speed to "Seimbang"
                    }
                    Row(
                        modifier = Modifier
                            .height(40.dp)
                            .widthIn(max = if (compact) 40.dp else 136.dp)
                            .amberPress()
                            .clip(chipShape)
                            .amberGlass(chipShape, AmberGlassKind.Home)
                            .clickable { onCyclePerformance() }
                            .padding(horizontal = if (compact) 10.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = perfIcon,
                            contentDescription = perfLabel,
                            tint = AmberUi.Secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        // Label boleh menyingkat; ikon tetap 16dp dan tidak pernah ikut menyusut.
                        if (!compact) {
                            Text(
                                text = perfLabel,
                                color = AmberUi.Text,
                                style = NuxType.Label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 76.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Tentang & Lisensi (memuat pemberitahuan versi modifikasi tidak resmi dan lisensi GPL-3.0)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .amberPress()
                            .clip(miniShape)
                            .amberGlass(miniShape, AmberGlassKind.Home)
                            .clickable { onOpenAbout() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = Tr.t("Tentang & Lisensi"),
                            tint = AmberUi.Silver,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ---- ISI BERANDA: bergulir, kartu editorial di atas wallpaper ----
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Hero + peluncuran cepat: dua kolom saat layar lebar, bertumpuk saat sempit.
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val twoColumn = maxWidth >= 520.dp
                    if (twoColumn) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            HomeHeroCard(
                                instance = instance,
                                bgDim = settings.bgDim,
                                videoMuted = !settings.homeBgSound,
                                hasVideo = hasVideoBackground,
                                animateBackground = settings.homeBgAnimate,
                                assistantEnabled = assistantEnabled,
                                heroHeight = heroHeight,
                                onChangeWallpaper = onChangeWallpaper,
                                onDimChange = { value ->
                                    SettingsManager.updateSettings(
                                        context,
                                        SettingsManager.settings.value.copy(bgDim = value)
                                    )
                                },
                                onMuteChange = { muted ->
                                    SettingsManager.updateSettings(
                                        context,
                                        SettingsManager.settings.value.copy(homeBgSound = !muted)
                                    )
                                },
                                onToggleAnimate = {
                                    val latest = SettingsManager.settings.value
                                    SettingsManager.updateSettings(
                                        context,
                                        latest.copy(homeBgAnimate = !latest.homeBgAnimate)
                                    )
                                },
                                onOpenAssistant = onOpenAssistant,
                                compact = compact,
                                modifier = Modifier.weight(1.3f)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                HomeQuickLaunchCard(
                                    instance = instance,
                                    isLatest = instance != null && instance.id == latestInstanceId,
                                    isReady = isReady,
                                    installing = installing,
                                    launching = launching,
                                    rendererLabel = rendererLabel,
                                    freeRamMb = freeRamMb,
                                    infoExpanded = infoExpanded,
                                    onToggleInfo = onToggleInfo,
                                    onPickInstance = onPickInstance,
                                    onEditInstance = onEditInstance,
                                    onOpenFiles = { onNavigate("file_manager") },
                                    onRepair = onRepair,
                                    onPlay = onPlay,
                                    onOpenSettings = { onNavigate("settings") },
                                    onCreateInstance = onCreateInstance
                                )
                                HomeQuickSettings(onOpenSettings = onOpenSettingsTab)
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeHeroCard(
                                instance = instance,
                                bgDim = settings.bgDim,
                                videoMuted = !settings.homeBgSound,
                                hasVideo = hasVideoBackground,
                                animateBackground = settings.homeBgAnimate,
                                assistantEnabled = assistantEnabled,
                                heroHeight = heroHeight,
                                onChangeWallpaper = onChangeWallpaper,
                                onDimChange = { value ->
                                    SettingsManager.updateSettings(
                                        context,
                                        SettingsManager.settings.value.copy(bgDim = value)
                                    )
                                },
                                onMuteChange = { muted ->
                                    SettingsManager.updateSettings(
                                        context,
                                        SettingsManager.settings.value.copy(homeBgSound = !muted)
                                    )
                                },
                                onToggleAnimate = {
                                    val latest = SettingsManager.settings.value
                                    SettingsManager.updateSettings(
                                        context,
                                        latest.copy(homeBgAnimate = !latest.homeBgAnimate)
                                    )
                                },
                                onOpenAssistant = onOpenAssistant,
                                compact = compact
                            )
                            HomeQuickLaunchCard(
                                instance = instance,
                                isLatest = instance != null && instance.id == latestInstanceId,
                                isReady = isReady,
                                installing = installing,
                                launching = launching,
                                rendererLabel = rendererLabel,
                                freeRamMb = freeRamMb,
                                infoExpanded = infoExpanded,
                                onToggleInfo = onToggleInfo,
                                onPickInstance = onPickInstance,
                                onEditInstance = onEditInstance,
                                onOpenFiles = { onNavigate("file_manager") },
                                onRepair = onRepair,
                                onPlay = onPlay,
                                onOpenSettings = { onNavigate("settings") },
                                onCreateInstance = onCreateInstance
                            )
                            HomeQuickSettings(onOpenSettings = { onNavigate("settings") })
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                HomeInstancesSection(
                    instances = instances,
                    selectedId = instance?.id,
                    latestId = latestInstanceId,
                    onSelect = onSelectInstance,
                    onPlay = onPlayInstance,
                    onAdd = onCreateInstance,
                    onManage = onPickInstance
                )

                Spacer(modifier = Modifier.height(16.dp))

                HomeAccountSkinCard(
                    account = account,
                    showSkin = showSkin,
                    skinScale = skinScale,
                    skinAnimationEnabled = skinAnimationEnabled,
                    skinAnimationPose = skinAnimationPose,
                    uiAnimations = uiAnimations,
                    lowEndMode = lowEndMode,
                    onOpenAccounts = { onNavigate("accounts") },
                    onOpenAccountMenu = { accountMenuOpen = true }
                )

                Spacer(modifier = Modifier.height(16.dp))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val sideBySide = maxWidth >= 420.dp
                    if (sideBySide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomePresetCard(
                                kind = PresetKind.THEME,
                                onOpen = onOpenPreset,
                                modifier = Modifier.weight(1f)
                            )
                            HomePresetCard(
                                kind = PresetKind.CONFIG,
                                onOpen = onOpenPreset,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomePresetCard(kind = PresetKind.THEME, onOpen = onOpenPreset)
                            HomePresetCard(kind = PresetKind.CONFIG, onOpen = onOpenPreset)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // Navigasi bawah hanya di layar sempit; layar lebar memakai rel kiri milik shell.
            if (compact) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    val fit = ((maxWidth.value - HOME_NAV_CHROME_DP) / (HOME_NAV_ITEM_DP * 4f)).coerceIn(0.2f, 1f)
                    HomeNavBar(
                        selected = "home",
                        onSelect = onNavigate,
                        itemWidth = (HOME_NAV_ITEM_DP * fit).dp
                    )
                }
            }
        }

        // Ketuk di luar menu = tutup
        if (accountMenuOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scrimClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { accountMenuOpen = false }
            )
            HomeAccountMenu(
                accounts = accounts,
                currentAccountId = account?.id,
                onSelect = { picked ->
                    AccountManager.selectAccount(picked)
                    accountMenuOpen = false
                },
                onDelete = { accountToDelete = it },
                onAdd = {
                    accountMenuOpen = false
                    showAddAccount = true
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = contentStart, top = 16.dp + 44.dp + 8.dp)
                    .width(280.dp)
            )
        }
    }

    if (showAddAccount) {
        AddAccountModal(
            onDismiss = { showAddAccount = false },
            onAccountAdded = { newAcc ->
                AccountManager.addAccount(context, newAcc)
                Toast.makeText(context, "Akun ${newAcc.username} berhasil ditambahkan!", Toast.LENGTH_SHORT).show()
                showAddAccount = false
            }
        )
    }
    accountToDelete?.let { target ->
        DeleteAccountDialog(
            target = target,
            onDismiss = { accountToDelete = null }
        )
    }
}

/** Judul bagian editorial: tulang crimson, kicker renggang, garis rambut, dan tautan kanan opsional. */
@Composable
private fun HomeSectionHeader(
    kicker: String,
    trailing: Pair<String, () -> Unit>? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 14.dp, height = 3.dp)
                .background(Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = kicker,
            color = AmberUi.Silver.copy(alpha = 0.86f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.2.sp,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(AmberUi.Border)
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = trailing.first,
                color = AmberUi.SecondarySoft,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clickable { trailing.second() }
            )
        }
    }
}

/** Lencana "TERBARU" untuk instance yang paling akhir dibuat. */
@Composable
private fun TerbaruBadge(compact: Boolean = false, modifier: Modifier = Modifier) {
    val shape = remember { RoundedCornerShape(percent = 50) }
    Row(
        modifier = modifier
            .height(if (compact) 16.dp else 18.dp)
            .clip(shape)
            .background(EllenColors.CrimsonMist)
            .border(1.dp, EllenColors.Crimson.copy(alpha = 0.40f), shape)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .background(AmberUi.Secondary, CircleShape)
        )
        Text(
            text = "TERBARU",
            color = AmberUi.Text,
            fontSize = if (compact) 7.sp else 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Chip kaca kecil di atas banner hero (Asisten, Wallpaper). */
@Composable
private fun HomeHeroAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(percent = 50) }
    Row(
        modifier = Modifier
            .height(32.dp)
            .amberPress()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = AmberUi.Text,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = AmberUi.Text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Tombol kecil bergaya chip untuk pengaturan cepat di hero. */
@Composable
private fun HomeHeroToggle(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    Row(
        modifier = Modifier
            .height(32.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(if (active) EllenColors.CrimsonMist else NuxColors.SurfaceWhite)
            .border(1.dp, if (active) AmberUi.BrandAmber.copy(alpha = 0.45f) else AmberUi.Border, shape)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) AmberUi.Secondary else AmberUi.TextDim,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = if (active) AmberUi.Text else AmberUi.TextDim,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Kartu hero Beranda: banner Minecraft Java, tombol wallpaper (pemilih latar yang sudah ada),
 * slider keredupan latar, dan sakelar bisu/animasi video.
 */
@Composable
private fun HomeHeroCard(
    instance: Instance?,
    bgDim: Int,
    videoMuted: Boolean,
    hasVideo: Boolean,
    animateBackground: Boolean,
    assistantEnabled: Boolean,
    heroHeight: Dp,
    onChangeWallpaper: () -> Unit,
    onDimChange: (Int) -> Unit,
    onMuteChange: (Boolean) -> Unit,
    onToggleAnimate: () -> Unit,
    onOpenAssistant: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 24.dp, chamfer = 28.dp, cutCorner = 0) }
    val textShadow = remember { Shadow(NuxColors.Ink.copy(alpha = 0.55f), Offset(0f, 2f), 10f) }
    // Nilai slider ditahan lokal selama digeser, lalu disimpan sekali saat jari diangkat.
    var dimDraft by remember(bgDim) { mutableIntStateOf(bgDim) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(NuxColors.Ink.copy(alpha = 0.58f), shape)
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Border), shape)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heroHeight)
        ) {
            Image(
                painter = painterResource(id = R.drawable.mc_hero_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.42f to NuxColors.Ink.copy(alpha = 0.30f),
                            1f to NuxColors.Ink.copy(alpha = 0.94f)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (assistantEnabled) {
                    AssistantChip(onClick = onOpenAssistant)
                }
                HomeHeroAction(
                    icon = Icons.Outlined.Image,
                    label = "Wallpaper",
                    onClick = onChangeWallpaper
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 14.dp, height = 3.dp)
                            .background(
                                Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight))
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "MINECRAFT JAVA",
                        color = AmberUi.Silver.copy(alpha = 0.90f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.4.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = "MINECRAFT",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = if (compact) 30.sp else 38.sp,
                    lineHeight = if (compact) 30.sp else 38.sp,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    softWrap = false,
                    style = LocalTextStyle.current.copy(shadow = textShadow)
                )
                Text(
                    text = "JAVA EDITION",
                    color = AmberUi.Secondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 3.sp,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = instance?.name ?: "Belum ada instance",
                    color = AmberUi.TextDim,
                    style = NuxType.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = AmberUi.SecondarySoft,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "REDUP LATAR",
                    color = AmberUi.Silver.copy(alpha = 0.86f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.8.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$dimDraft%",
                    color = AmberUi.Text,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Slider(
                value = dimDraft / 100f,
                onValueChange = { dimDraft = (it * 100f).roundToInt() },
                onValueChangeFinished = { onDimChange(dimDraft) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeHeroToggle(
                    icon = if (videoMuted) Icons.AutoMirrored.Outlined.VolumeOff else Icons.AutoMirrored.Outlined.VolumeUp,
                    label = if (videoMuted) Tr.t("Video diam") else Tr.t("Suara video"),
                    active = videoMuted,
                    enabled = hasVideo,
                    onClick = { onMuteChange(!videoMuted) }
                )
                HomeHeroToggle(
                    icon = Icons.Default.PlayArrow,
                    label = if (animateBackground) "Animasi" else "Diam",
                    active = animateBackground,
                    onClick = onToggleAnimate
                )
            }
        }
    }
}

/** Pil kaca untuk pintasan di dalam kartu peluncuran cepat (mis. Pengaturan). */
@Composable
private fun HomeQuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(13.dp) }
    Row(
        modifier = modifier
            .height(38.dp)
            .amberPress()
            .clip(shape)
            .background(NuxColors.SurfaceWhite)
            .border(1.dp, AmberUi.Border, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = AmberUi.Text,
            style = NuxType.Label,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Kartu peluncuran cepat: instance aktif, lencana terbaru, tombol Main/Pengaturan, dan pintasan
 * kelola instance (ganti, ubah, folder, perbaiki).
 */
@Composable
private fun HomeQuickLaunchCard(
    instance: Instance?,
    isLatest: Boolean,
    isReady: Boolean,
    installing: Boolean,
    launching: Boolean,
    rendererLabel: String,
    freeRamMb: Int,
    infoExpanded: Boolean,
    onToggleInfo: () -> Unit,
    onPickInstance: () -> Unit,
    onEditInstance: () -> Unit,
    onOpenFiles: () -> Unit,
    onRepair: () -> Unit,
    onPlay: () -> Unit,
    onOpenSettings: () -> Unit,
    onCreateInstance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 22.dp, chamfer = 22.dp, cutCorner = 2) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            // Ketuk dua kali = sembunyikan/tampilkan info (perilaku lama kartu Home).
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onToggleInfo() }) }
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(width = 12.dp, height = 3.dp)
                    .background(Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)))
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = Tr.t("Peluncuran cepat"),
                color = AmberUi.Silver.copy(alpha = 0.86f),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.8.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { onToggleInfo() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (infoExpanded) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (infoExpanded) "Sembunyikan info" else "Tampilkan info",
                    tint = AmberUi.Silver.copy(alpha = 0.60f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        if (instance == null) {
            Text(
                text = "Belum ada instance",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Buat instance Minecraft pertamamu untuk mulai bermain.",
                color = AmberUi.TextDim,
                style = NuxType.Body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            HomeMainButton(
                text = "TAMBAH",
                icon = Icons.Default.Add,
                onClick = onCreateInstance,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            val javaLabel = remember(instance.id, instance.mcVersion, instance.javaRuntime, instance.loader) {
                if (StarlingEngine.isEngine(instance.loader)) {
                    "Tanpa Java"
                } else {
                    val rt = if (instance.javaRuntime != "auto") instance.javaRuntime
                    else JavaRuntimeManager.getRecommendedRuntime(instance.mcVersion)
                    rt.replace("jre-", "Java ")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = instance.name,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    letterSpacing = (-0.6).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isLatest) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TerbaruBadge()
                }
            }
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = instance.mcVersion,
                    color = AmberUi.TextDim,
                    style = NuxType.Caption,
                    maxLines = 1,
                    softWrap = false
                )
                HomeMetaDivider()
                Text(
                    text = com.israadev.nuxlauncher.core.forge.ForgeFlavor.label(instance.loader),
                    color = AmberUi.SecondarySoft,
                    fontWeight = FontWeight.Bold,
                    style = NuxType.Caption,
                    maxLines = 1,
                    softWrap = false
                )
                HomeMetaDivider()
                Text(
                    text = javaLabel,
                    color = AmberUi.TextDim,
                    style = NuxType.Caption,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (infoExpanded) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val ramColor = when (HomeInfo.ramLevel(freeRamMb)) {
                        2 -> AmberUi.Secondary
                        1 -> NuxColors.Amber
                        else -> NuxColors.ErrorRed
                    }
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(ramColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = HomeInfo.ramText(freeRamMb),
                        color = AmberUi.TextDim,
                        style = NuxType.Caption,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Renderer $rendererLabel",
                        color = AmberUi.TextDim,
                        style = NuxType.Caption,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            HomeMainButton(
                text = if (launching) "MEMUAT" else if (isReady) "MAIN" else "UNDUH",
                icon = if (isReady) Icons.Default.PlayArrow else Icons.Default.Download,
                onClick = onPlay,
                enabled = !launching,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Baris 1: pengaturan + perbaiki. Baris 2: kelola instance. Dua baris supaya label
            // tidak pernah terpotong di kolom sempit (layar lebar dua kolom).
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeQuickPill(
                    icon = Icons.Outlined.Tune,
                    label = "Pengaturan",
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
                if (!StarlingEngine.isEngine(instance.loader)) {
                    HomeInstanceButton(
                        icon = Icons.Outlined.Refresh,
                        description = "Perbaiki instance",
                        enabled = !installing && !launching,
                        onClick = onRepair
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeInstanceButton(
                    icon = Icons.Default.KeyboardArrowDown,
                    description = "Ganti instance",
                    onClick = onPickInstance
                )
                HomeInstanceButton(
                    icon = Icons.Outlined.Edit,
                    description = "Ubah instance",
                    onClick = onEditInstance
                )
                HomeInstanceButton(
                    icon = Icons.Outlined.Folder,
                    description = Tr.t("Kelola file"),
                    onClick = onOpenFiles
                )
            }
        }
    }
}

/** Baris pengaturan cepat: Grafik, Game, Sentuh, Tampilan — langsung ke sub-tab yang sesuai. */
@Composable
private fun HomeQuickSettings(
    onOpenSettings: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = Tr.t("Pengaturan cepat"),
            color = AmberUi.Silver.copy(alpha = 0.80f),
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.8.sp,
            maxLines = 1,
            softWrap = false
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomeQuickSettingChip(
                icon = Icons.Outlined.Tune,
                label = "Grafik",
                onClick = { onOpenSettings(3) },
                modifier = Modifier.weight(1f)
            )
            HomeQuickSettingChip(
                icon = Icons.Outlined.ViewInAr,
                label = "Game",
                onClick = { onOpenSettings(1) },
                modifier = Modifier.weight(1f)
            )
            HomeQuickSettingChip(
                icon = Icons.Outlined.TouchApp,
                label = "Sentuh",
                onClick = { onOpenSettings(4) },
                modifier = Modifier.weight(1f)
            )
            HomeQuickSettingChip(
                icon = Icons.Outlined.Image,
                label = "Tampilan",
                onClick = { onOpenSettings(0) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HomeQuickSettingChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 12.dp, chamfer = 9.dp, cutCorner = 2) }
    Column(
        modifier = modifier
            .height(52.dp)
            .amberPress()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = AmberUi.Text,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Deretan kartu instance pengguna. Keadaan kosong memakai teks lama yang sama, dan kartu
 * "+ TAMBAH" selalu tersedia di ujung daftar.
 */
@Composable
private fun HomeInstancesSection(
    instances: List<Instance>,
    selectedId: String?,
    latestId: String?,
    onSelect: (Instance) -> Unit,
    onPlay: (Instance) -> Unit,
    onAdd: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 20.dp, chamfer = 18.dp, cutCorner = 0) }
    Column(modifier = modifier.fillMaxWidth()) {
        HomeSectionHeader(
            kicker = "INSTANCE",
            trailing = if (instances.isNotEmpty()) "Quản lý" to onManage else null
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (instances.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(NuxColors.Ink.copy(alpha = 0.55f), shape)
                    .border(1.dp, AmberUi.Border, shape)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Belum ada instance",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Buat instance Minecraft pertamamu untuk mulai bermain.",
                    color = AmberUi.TextDim,
                    style = NuxType.Body,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .amberPress()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmberUi.AccentBrush, RoundedCornerShape(10.dp))
                        .clickable { onAdd() }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "+ TAMBAH",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(instances, key = { it.id }) { inst ->
                    HomeInstanceCard(
                        instance = inst,
                        selected = inst.id == selectedId,
                        isLatest = inst.id == latestId,
                        onSelect = { onSelect(inst) },
                        onPlay = { onPlay(inst) }
                    )
                }
                item {
                    HomeAddInstanceCard(onClick = onAdd)
                }
            }
        }
    }
}

@Composable
private fun HomeInstanceCard(
    instance: Instance,
    selected: Boolean,
    isLatest: Boolean,
    onSelect: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember(selected) {
        EditorialCutShape(corner = 16.dp, chamfer = 12.dp, cutCorner = if (selected) 0 else 2)
    }
    Column(
        modifier = modifier
            .width(156.dp)
            .height(116.dp)
            .clip(shape)
            .background(
                if (selected) EllenColors.CrimsonMist.copy(alpha = 0.55f) else NuxColors.Ink.copy(alpha = 0.50f),
                shape
            )
            .border(
                1.dp,
                if (selected) AmberUi.BrandAmber.copy(alpha = 0.70f) else AmberUi.Border,
                shape
            )
            .clickable { onSelect() }
            .padding(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = instance.mcVersion,
                color = AmberUi.SecondarySoft,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            if (isLatest) TerbaruBadge(compact = true)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = instance.name,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = com.israadev.nuxlauncher.core.forge.ForgeFlavor.label(instance.loader),
                color = AmberUi.TextDim,
                fontSize = 9.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(AmberUi.AccentBrush, CircleShape)
                    .clickable { onPlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Mainkan ${instance.name}",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun HomeAddInstanceCard(onClick: () -> Unit) {
    val shape = remember { EditorialCutShape(corner = 16.dp, chamfer = 12.dp, cutCorner = 2) }
    Column(
        modifier = Modifier
            .width(96.dp)
            .height(116.dp)
            .clip(shape)
            .background(NuxColors.Ink.copy(alpha = 0.35f), shape)
            .border(1.dp, AmberUi.Border, shape)
            .clickable { onClick() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(AmberUi.AccentBrush, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "+ TAMBAH",
            color = AmberUi.Text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Kartu akun & skin: avatar, UUID, pratinjau skin, dan pintasan kelola akun. */
@Composable
private fun HomeAccountSkinCard(
    account: UserAccount?,
    showSkin: Boolean,
    skinScale: Float,
    skinAnimationEnabled: Boolean,
    skinAnimationPose: String,
    uiAnimations: Boolean,
    lowEndMode: Boolean,
    onOpenAccounts: () -> Unit,
    onOpenAccountMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 20.dp, chamfer = 18.dp, cutCorner = 2) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(14.dp)
    ) {
        HomeSectionHeader(kicker = "TÀI KHOẢN & SKIN")
        Spacer(modifier = Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (account != null) {
                NuxAccountAvatar(
                    account = account,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.dp, NuxGradients.edge(AmberUi.BorderStrong), CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(AmberUi.AccentBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = AmberUi.Text,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account?.username ?: "Belum ada akun",
                    color = AmberUi.Text,
                    style = NuxType.BodyStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (account == null) {
                        "Tambahkan akun untuk menyimpan skin."
                    } else {
                        "UUID ${account.uuid.ifBlank { "-" }}"
                    },
                    color = AmberUi.TextDim,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showSkin && account != null) {
                Spacer(modifier = Modifier.width(8.dp))
                AccountSkinPreview(
                    account = account,
                    forHome = true,
                    scale = skinScale,
                    animationEnabled = skinAnimationEnabled,
                    animationPose = skinAnimationPose,
                    uiAnimations = uiAnimations,
                    lowEndMode = lowEndMode,
                    modifier = Modifier
                        .width(58.dp)
                        .height(84.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeQuickPill(
                icon = Icons.Outlined.Person,
                label = "Quản lý tài khoản",
                onClick = onOpenAccounts,
                modifier = Modifier.weight(1f)
            )
            HomeQuickPill(
                icon = Icons.Default.KeyboardArrowDown,
                label = "Ganti",
                onClick = onOpenAccountMenu,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Kartu preset: Gói chủ đề có sẵn (.ejtheme) atau Lưu cấu hình (.ejconf). */
@Composable
private fun HomePresetCard(
    kind: PresetKind,
    onOpen: (PresetKind, PresetAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 18.dp, chamfer = 14.dp, cutCorner = if (kind == PresetKind.THEME) 0 else 2) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (kind == PresetKind.THEME) Icons.Outlined.Palette else Icons.Outlined.Tune,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = kind.label,
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = kind.description,
                    color = AmberUi.TextDim,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = ".${kind.extension}",
                color = AmberUi.SecondarySoft,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            HomePresetAction(
                label = "Ekspor",
                icon = Icons.Outlined.FileDownload,
                onClick = { onOpen(kind, PresetAction.EXPORT) },
                modifier = Modifier.weight(1f)
            )
            HomePresetAction(
                label = "Impor",
                icon = Icons.Outlined.FileUpload,
                onClick = { onOpen(kind, PresetAction.IMPORT) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HomePresetAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(9.dp) }
    Row(
        modifier = modifier
            .height(30.dp)
            .clip(shape)
            .background(NuxColors.SurfaceWhite)
            .border(1.dp, AmberUi.Border, shape)
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = AmberUi.Text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Aksi yang dibuka dari kartu preset: menyiapkan ekspor atau menunggu impor. */
private enum class PresetAction { EXPORT, IMPORT }

/** Membaca paling banyak [max] byte; null bila berkasnya lebih besar (tidak dibaca seluruhnya ke memori). */
private fun readBytesCapped(input: InputStream, max: Long): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        total += n
        if (total > max) return null
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

/**
 * Dialog paket preset: pilih komponen, lalu ekspor ke .ejtheme/.ejconf atau impor dari berkas.
 * Semua aturan format ada di core/themes; dialog ini hanya menghubungkannya ke berkas,
 * pengaturan, wallpaper, dan profil HUD yang sudah ada.
 */
@Composable
private fun PresetDialogHost(
    kind: PresetKind,
    initialAction: PresetAction,
    instanceId: String,
    onApplyWallpaper: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hudManager = remember(context) {
        val root = File(DataLocation.root(context), "hud")
        HudProfileManager(
            repository = FileHudProfileRepository(File(root, "profiles")),
            defaults = FileHudDefaultProfileStore(File(root, "defaults.json"))
        )
    }
    var selected by remember(kind) { mutableStateOf(kind.defaultComponents.toSet()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun toggle(component: PresetComponent) {
        selected = if (component in selected) selected - component else selected + component
    }

    fun exportTo(uri: Uri) {
        val chosen = selected
        if (chosen.isEmpty()) {
            status = "Pilih minimal satu komponen"
            return
        }
        busy = true
        scope.launch {
            val message = withContext(Dispatchers.IO) {
                val hud = if (PresetComponent.HUD in chosen && instanceId.isNotBlank()) {
                    hudManager.defaultProfile(instanceId) ?: hudManager.list(instanceId).firstOrNull()
                } else {
                    null
                }
                val payloads = PresetSettings.capture(SettingsManager.settings.value, chosen, hud)
                val skippedHud = PresetComponent.HUD in chosen && PresetComponent.HUD !in payloads
                when (val encoded = PresetPackage.encode(kind, payloads)) {
                    is PresetWriteResult.Failed -> "Gagal menyiapkan paket: ${encoded.error.message}"
                    is PresetWriteResult.Ok -> {
                        try {
                            val out = context.contentResolver.openOutputStream(uri)
                                ?: return@withContext "Tidak bisa membuka berkas tujuan"
                            out.use { it.write(encoded.bytes) }
                            val names = payloads.keys.joinToString(", ") { it.label }
                            "Paket ${PresetFormat.fileName(kind)} disimpan ($names)" +
                                if (skippedHud) " • HUD dilewati: belum ada profil HUD" else ""
                        } catch (e: Exception) {
                            "Gagal menulis paket: ${e.message.orEmpty()}"
                        }
                    }
                }
            }
            busy = false
            status = message
        }
    }

    fun importFrom(uri: Uri) {
        val chosen = selected
        busy = true
        scope.launch {
            var applyWallpaper = false
            val message = withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(uri)?.use {
                    readBytesCapped(it, PresetFormat.MAX_PACKAGE_BYTES)
                } ?: return@withContext "Tidak bisa membaca berkas"
                when (val result = PresetPackage.decode(bytes, PresetSettings::isValidPayload)) {
                    is PresetReadResult.Failed -> "Paket ditolak: ${result.error.message}"
                    is PresetReadResult.Ok -> {
                        val active = result.payloads.filterKeys { it in chosen }
                        val skipped = result.payloads.keys - active.keys
                        if (active.isEmpty()) {
                            "Tidak ada komponen yang dipilih untuk diimpor"
                        } else {
                            val applied = mutableListOf<String>()
                            val settingPayloads = active.filterKeys { it != PresetComponent.HUD }
                            if (settingPayloads.isNotEmpty()) {
                                SettingsManager.updateSettings(
                                    context,
                                    PresetSettings.applyToSettings(SettingsManager.settings.value, settingPayloads)
                                )
                                applied += settingPayloads.keys.map { it.label }
                            }
                            if (PresetComponent.WALLPAPER in active) applyWallpaper = true
                            if (PresetComponent.HUD in active) {
                                if (instanceId.isBlank()) {
                                    applied += "HUD dilewati (belum ada instance)"
                                } else {
                                    when (val hud = hudManager.importJson(instanceId, active.getValue(PresetComponent.HUD).toString())) {
                                        is HudProfileResult.Ok -> applied += "HUD"
                                        is HudProfileResult.Error -> applied += "HUD gagal: ${hud.message}"
                                    }
                                }
                            }
                            "Diimpor: ${applied.joinToString(", ")}" +
                                if (skipped.isNotEmpty()) " • Dilewati: ${skipped.joinToString(", ") { it.label }}" else ""
                        }
                    }
                }
            }
            busy = false
            status = message
            if (applyWallpaper) onApplyWallpaper()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) importFrom(uri)
    }

    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 520.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = kind.label.uppercase(),
                        color = NuxColors.DarkGray,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${kind.description} • .${kind.extension}",
                        color = NuxColors.GrayNeutral,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                PickerIconButton(
                    icon = Icons.Default.Close,
                    description = "Tutup",
                    tint = NuxColors.DarkGray,
                    onClick = onDismiss
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "KOMPONEN",
                color = NuxColors.DarkGray,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.sp,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PresetComponent.entries.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { component ->
                            PresetComponentChip(
                                component = component,
                                selected = component in selected,
                                modifier = Modifier.weight(1f),
                                onToggle = { toggle(component) }
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            if (PresetComponent.HUD in selected && instanceId.isBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "HUD butuh instance aktif.",
                    color = NuxColors.GrayNeutral,
                    fontSize = 10.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NuxButton(
                    onClick = { exportLauncher.launch(PresetFormat.fileName(kind)) },
                    backgroundColor = if (initialAction == PresetAction.EXPORT) AmberUi.Accent else NuxColors.SurfaceWhite,
                    contentColor = if (initialAction == PresetAction.EXPORT) Color.White else NuxColors.DarkGray,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Ekspor", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                NuxButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    backgroundColor = if (initialAction == PresetAction.IMPORT) AmberUi.Accent else NuxColors.SurfaceWhite,
                    contentColor = if (initialAction == PresetAction.IMPORT) Color.White else NuxColors.DarkGray,
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Impor", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
            }
            if (busy) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Memproses paket...",
                    color = NuxColors.GrayNeutral,
                    fontSize = 11.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
            status?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = it,
                    color = NuxColors.DarkGray,
                    fontSize = 11.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Satu chip komponen di dialog preset: terpilih = crimson + centang. */
@Composable
private fun PresetComponentChip(
    component: PresetComponent,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(10.dp) }
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(if (selected) EllenColors.CrimsonMist else NuxColors.SurfaceWhite)
            .border(
                1.dp,
                if (selected) AmberUi.BrandAmber.copy(alpha = 0.50f) else NuxColors.CardBorder,
                shape
            )
            .clickable { onToggle() }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Default.Check else Icons.Default.Add,
            contentDescription = null,
            tint = if (selected) AmberUi.Secondary else NuxColors.GrayNeutral,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = component.label,
            color = if (selected) NuxColors.DarkGray else NuxColors.GrayNeutral,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Chip asisten AI di sudut Home. Opt-in: hanya digambar bila asisten dinyalakan
 * (bawaan mati di Pengaturan), jadi tanpa asisten tidak ada yang muncul sama sekali.
 * Ketuk membuka lembar asisten yang sudah ada; tidak ada model 3D atau sofa di Home.
 */
@Composable
private fun AssistantChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = remember { EditorialCutShape(corner = 16.dp, chamfer = 10.dp, cutCorner = 2) }
    Row(
        modifier = modifier
            .height(40.dp)
            .widthIn(max = 132.dp)
            .amberPress()
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.FloatingCard)
            .clickable { onClick() }
            .padding(start = 7.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.SmartToy,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = "Asisten",
            color = AmberUi.Text,
            style = NuxType.Label,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/** Garis tegak tipis (perak dingin) pemisah versi | loader | Java. */
@Composable
private fun HomeMetaDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .width(1.dp)
            .height(12.dp)
            .background(AmberUi.Silver.copy(alpha = 0.35f))
    )
}

/** Tombol kecil bersudut editorial di samping nama instance (dropdown, pensil, folder). */
@Composable
private fun HomeInstanceButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = remember { EditorialCutShape(corner = 13.dp, chamfer = 15.dp, cutCorner = 2) }
    Box(
        modifier = Modifier
            .size(38.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .amberPress(enabled = enabled)
            .clip(shape)
            .amberGlass(shape, AmberGlassKind.Home)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = AmberUi.Silver,
            modifier = Modifier.size(20.dp)
        )
    }
}

private val HOME_NAV_ITEMS = listOf(
    Triple("home", "Home", Icons.Outlined.Home),
    Triple("mods", "Mod", Icons.Outlined.FileDownload),
    Triple("accounts", "Akun", Icons.Outlined.Person),
    Triple("settings", "Pengaturan", Icons.Outlined.Tune)
)

// Ukuran tetap baris bawah Home (dp pada skala UI). Bar = 4 item + jarak dan isi pil.
private const val HOME_NAV_ITEM_DP = 100
private const val HOME_NAV_CHROME_DP = 16
private const val HOME_MAIN_BUTTON_HEIGHT_DP = 64

// Rel navigasi tegak di layar lebar: lebar rel dan celah ke isi di kanannya.
private const val HOME_RAIL_WIDTH_DP = 176
private const val HOME_RAIL_GAP_DP = 12

/**
 * Bar navigasi berbentuk pil di kiri bawah: Home, Mod, Akun, Pengaturan (ikon di atas label). Lebarnya mengikuti isi
 * ([itemWidth] per item), tidak melebar mengikuti ruang yang ada. Tingginya sama dengan tombol PLAY supaya satu baris.
 */
@Composable
private fun HomeNavBar(
    selected: String,
    onSelect: (String) -> Unit,
    itemWidth: Dp,
    modifier: Modifier = Modifier
) {
    val barShape = remember { EditorialCutShape(corner = 22.dp, chamfer = 16.dp, cutCorner = 0) }
    val itemShape = remember { EditorialCutShape(corner = 14.dp, chamfer = 10.dp, cutCorner = 2) }
    Row(
        modifier = modifier
            .height(HOME_MAIN_BUTTON_HEIGHT_DP.dp)
            .snowCap(cornerRadius = 24.dp, depth = 7.dp, seed = 1)
            .clip(barShape)
            .amberGlass(barShape, AmberGlassKind.Home)
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HOME_NAV_ITEMS.forEach { (id, label, icon) ->
            val isSelected = id == selected
            val contentColor = if (isSelected) Color.White else AmberUi.Silver.copy(alpha = 0.72f)
            Column(
                modifier = Modifier
                    .width(itemWidth)
                    .fillMaxHeight()
                    .amberPress()
                    .clip(itemShape)
                    .then(
                        if (isSelected) {
                            Modifier.background(
                                Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                                itemShape
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable { if (!isSelected) onSelect(id) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = label,
                    color = contentColor,
                    style = NuxType.Caption,
                    maxLines = 1,
                    softWrap = false,
                    // Bilah menyusut di layar sempit: potong dengan elipsis, jangan terpotong di tengah kata.
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Tombol utama (PLAY / UNDUH / TAMBAH): crimson pekat, bayangan lembut, dan sedikit turun saat ditekan. */
@Composable
private fun HomeMainButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = remember { EditorialCutShape(corner = 22.dp, chamfer = 16.dp, cutCorner = 0) }
    val lift by animateDpAsState(if (pressed && enabled) 1.dp else 0.dp, label = "homeMainLift")
    val shadowDp by animateDpAsState(if (pressed && enabled) 6.dp else 16.dp, label = "homeMainShadow")
    BoxWithConstraints(
        modifier = modifier
            .height(HOME_MAIN_BUTTON_HEIGHT_DP.dp)
            .alpha(if (enabled) 1f else 0.65f)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null) { onClick() }
    ) {
        // Saat baris bawah menyusut di layar sempit, isi tombol ikut mengecil supaya label tidak terpotong.
        val tight = maxWidth < 150.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(HOME_MAIN_BUTTON_HEIGHT_DP.dp - 8.dp)
                .align(Alignment.BottomCenter)
                .offset(y = -lift)
                // Bayangan jatuh yang lembut (bukan garis tepi neon): crimson dalam, memudar ke bawah.
                .shadow(
                    elevation = shadowDp,
                    shape = shape,
                    clip = false,
                    ambientColor = EllenColors.CrimsonDeep.copy(alpha = 0.45f),
                    spotColor = EllenColors.CrimsonDeep.copy(alpha = 0.55f)
                )
                .clip(shape)
                .background(
                    Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                    shape
                )
                .drawBehind { drawRect(NuxGradients.SheenSoft) }
                .padding(horizontal = if (tight) 8.dp else 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (tight) 18.dp else 24.dp)
            )
            Spacer(modifier = Modifier.width(if (tight) 6.dp else 10.dp))
            Text(
                text = text,
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = if (tight) 14.sp else 20.sp,
                letterSpacing = if (tight) 1.2.sp else 2.6.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Sisa RAM HP (dibulatkan 100 MB), diperbarui tiap 5 detik selama Home tampil. */
@Composable
private fun rememberFreeRamMb(): Int {
    val context = LocalContext.current.applicationContext
    val initial = remember { HomeInfo.ramBucket(SettingsManager.getAvailableDeviceMemoryMb(context)) }
    val state = produceState(initialValue = initial) {
        while (true) {
            delay(2000L)
            value = HomeInfo.ramBucket(SettingsManager.getAvailableDeviceMemoryMb(context))
        }
    }
    return state.value
}

/**
 * Lembar samping editorial: tabir gelap yang bisa diketuk, panel kaca yang meluncur dari tepi
 * kanan (kiri pada tata letak RTL), dan tombol Back untuk menutupnya. Isinya layar yang sudah
 * ada (HUD, Room, Asisten), jadi perilaku aslinya tetap utuh.
 */
@Composable
internal fun EllenSideSheet(
    open: Boolean,
    onDismiss: () -> Unit,
    widthFraction: Float = 0.96f,
    maxSheetWidth: Dp = 560.dp,
    content: @Composable () -> Unit
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BackHandler(enabled = open) { onDismiss() }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sheetWidth = minOf(maxWidth * widthFraction, maxSheetWidth)
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EllenColors.GlassScrim.copy(alpha = 0.66f))
                    .scrimClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismiss() }
            )
        }
        AnimatedVisibility(
            visible = open,
            modifier = Modifier
                .align(if (rtl) Alignment.CenterStart else Alignment.CenterEnd)
                .width(sheetWidth)
                .fillMaxHeight(),
            enter = slideInHorizontally(
                animationSpec = tween(280, easing = FastOutSlowInEasing),
                initialOffsetX = { if (rtl) -it else it }
            ) + fadeIn(tween(160)),
            exit = slideOutHorizontally(
                animationSpec = tween(200, easing = FastOutSlowInEasing),
                targetOffsetX = { if (rtl) -it else it }
            ) + fadeOut(tween(160))
        ) {
            val shape = remember(rtl) {
                EditorialCutShape(corner = 26.dp, chamfer = 30.dp, cutCorner = if (rtl) 0 else 1)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp)
                    .padding(
                        start = if (rtl) 8.dp else 0.dp,
                        end = if (rtl) 0.dp else 8.dp
                    )
                    .clip(shape)
                    .amberGlass(shape, role = EllenGlassRole.Sheet)
            ) {
                content()
            }
        }
    }
}

/**
 * Bar atas yang sama untuk lembar HUD, Room, dan Asisten: pil kaca dengan panah kembali,
 * tulang crimson, ikon, judul, dan keterangan kecil yang memakai elipsis di layar sempit.
 * [trailing] dipakai chip status (Room, Asisten) di kanan.
 */
@Composable
internal fun EllenToolHeader(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    backDescription: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val shape = remember { EditorialCutShape(corner = 18.dp, chamfer = 22.dp, cutCorner = 1) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .height(52.dp)
                .amberPress()
                .clip(shape)
                .amberGlass(shape, role = EllenGlassRole.TopBar)
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                description = backDescription,
                onClick = onBack
            )
            Spacer(Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .background(
                        Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary))
                    )
            )
            Spacer(Modifier.width(9.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AmberUi.SecondarySoft,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.padding(end = 12.dp)) {
                Text(
                    text = title,
                    color = AmberUi.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = AmberUi.TextDim,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailing != null) trailing()
    }
}

/**
 * Panel editorial non-kaca: permukaan arang bertingkat, kilau tipis, tulang crimson ke koral
 * di tepi kiri, dan sudut terpotong diagonal. Dipakai lembar HUD, Room, dan Asisten supaya
 * kaca tetap terkendali di bar atas, lembar, dialog, dan chip melayang saja.
 */
@Composable
internal fun EllenEditorialPanel(
    modifier: Modifier = Modifier,
    accent: Color = AmberUi.BrandAmber,
    cutCorner: Int = 0,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = remember(cutCorner) {
        EditorialCutShape(corner = 20.dp, chamfer = 26.dp, cutCorner = cutCorner)
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(AmberUi.Surface, shape)
            .drawBehind {
                drawRect(NuxGradients.Sheen)
                drawRect(
                    brush = Brush.verticalGradient(listOf(accent, AmberUi.Secondary)),
                    topLeft = Offset(0f, size.height * 0.16f),
                    size = Size(2.dp.toPx(), size.height * 0.68f)
                )
            }
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), shape)
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        horizontalAlignment = horizontalAlignment,
        content = content
    )
}

/** Chip status kecil di kanan bar atas (Room, Asisten): titik warna + label pendek. */
@Composable
internal fun EllenStatusChip(
    label: String,
    tone: Color,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 14.dp, chamfer = 16.dp, cutCorner = 2) }
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .amberGlass(shape, role = EllenGlassRole.TopBar)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(tone, CircleShape)
        )
        Text(
            text = label,
            color = AmberUi.Text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Bentuk editorial Ellen: persegi dengan tiga sudut membulat dan satu sudut terpotong
 * diagonal (chamfer), seperti kartu majalah anime. [cutCorner]: 0 kanan atas, 1 kiri atas,
 * 2 kanan bawah, 3 kiri bawah.
 */
internal class EditorialCutShape(
    private val corner: Dp = 22.dp,
    private val chamfer: Dp = 16.dp,
    private val cutCorner: Int = 0
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Generic(Path())
        val r = with(density) { corner.toPx() }.coerceAtMost(minOf(w, h) / 2f)
        val c = with(density) { chamfer.toPx() }.coerceAtMost(minOf(w, h) / 2f)
        // Tiga sudut membulat penuh, searah jarum jam dari kiri atas.
        val base = Path().apply {
            moveTo(r, 0f)
            lineTo(w - r, 0f)
            arcTo(Rect(w - 2 * r, 0f, w, 2 * r), -90f, 90f, false)
            lineTo(w, h - r)
            arcTo(Rect(w - 2 * r, h - 2 * r, w, h), 0f, 90f, false)
            lineTo(r, h)
            arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false)
            lineTo(0f, r)
            arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
            close()
        }
        // Sudut keempat diganti potongan diagonal.
        val cut = when (cutCorner) {
            1 -> Path().apply { moveTo(0f, 0f); lineTo(c, 0f); lineTo(0f, c); close() }
            2 -> Path().apply { moveTo(w, h); lineTo(w - c, h); lineTo(w, h - c); close() }
            3 -> Path().apply { moveTo(0f, h); lineTo(c, h); lineTo(0f, h - c); close() }
            else -> Path().apply { moveTo(w, 0f); lineTo(w - c, 0f); lineTo(w, c); close() }
        }
        val outline = Path()
        outline.op(base, cut, PathOperation.Difference)
        return Outline.Generic(outline)
    }
}

// =============================================================================
// SHELL NAVIGASI: rel kaca tegak dua halaman + bar kaca atas
// =============================================================================

/**
 * Satu entri rel navigasi. [id] stabil dan dipetakan ke rute yang sudah ada di DashboardScreen.
 * [soon] = layarnya belum ada: entri tampil redup dan tidak bisa diketuk, bukan layar palsu.
 */
private class ShellRailEntry(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val soon: Boolean = false
)

/**
 * Hai trang rail điều hướng theo đặc tả: 8 mục chính, không tạo route giả.
 * Tên mục hiển thị tiếng Việt chuẩn (không ellipsis ở label).
 */
private val SHELL_RAIL_PAGES: List<List<ShellRailEntry>> = listOf(
    listOf(
        ShellRailEntry("home", "Trang chủ", Icons.Outlined.Home),
        ShellRailEntry("instances", "Phiên bản & Instance", Icons.Outlined.ViewInAr),
        ShellRailEntry("download", "Kho Tải xuống (Mods/Shaders)", Icons.Outlined.FileDownload),
        ShellRailEntry("accounts", "Tài khoản & Skin", Icons.Outlined.Person),
        ShellRailEntry("assistant", "Trợ lý Ellen AI", Icons.Outlined.SmartToy)
    ),
    listOf(
        ShellRailEntry("chunk_clean", "Công cụ nội dung", Icons.Outlined.Layers),
        ShellRailEntry("settings", "Cài đặt launcher", Icons.Outlined.Tune),
        ShellRailEntry("support", "Giới thiệu", Icons.Outlined.Info)
    )
)

/** Rute tab yang sedang tampil, dipetakan ke entri rel. Null = layar tanpa entri rel (mis. File). */
private fun railActiveId(tab: String, sideSheet: String?): String? = when {
    sideSheet == "assistant" -> "assistant"
    tab == "home" -> "home"
    tab == "mods" || tab == "instance_content" -> "download"
    tab == "content_tools" -> "chunk_clean"
    tab == "accounts" -> "accounts"
    tab == "settings" -> "settings"
    tab == "launcher_mods" -> "launcher_mods"
    tab == "create_instance" -> "instances"
    else -> null
}

/** Label pendek untuk tipe isi yang dibuka di layar Mod (dipakai breadcrumb). */
private fun modsTypeLabel(type: String): String = when (type) {
    "modpacks" -> "Modpack"
    "resourcepacks" -> "Resource Pack"
    "shaderpacks" -> "Shader"
    "datapacks" -> "Data Pack"
    "worlds" -> "World"
    else -> "Mod"
}

/**
 * Breadcrumb layar sekarang, mis. "Home › Nama instance", "Unduh › Mod", "Pengaturan › Launcher Mods".
 * Sub-halaman di dalam Pengaturan/Mod tidak dilaporkan ke sini, jadi bagian terdalamnya adalah
 * nama layar yang dibuka Dashboard.
 */
private fun shellBreadcrumbs(
    tab: String,
    sideSheet: String?,
    modsType: String,
    instanceName: String?,
    contentToolsTab: String? = null
): List<String> = when {
    sideSheet == "assistant" -> listOf("Trợ lý Ellen AI")
    sideSheet == "hud_editor" -> listOf("Cài đặt launcher", "Trình sửa HUD")
    sideSheet == "multiplayer" -> listOf("Cài đặt launcher", "Nhiều người chơi (Sắp ra mắt)")
    tab == "home" -> listOf("Trang chủ", "Tổng quan")
    tab == "mods" -> listOf("Kho Tải xuống (Mods/Shaders)", modsTypeLabel(modsType))
    tab == "accounts" -> listOf("Tài khoản & Skin")
    tab == "settings" -> listOf("Cài đặt launcher")
    tab == "launcher_mods" -> listOf("Cài đặt launcher", "Launcher Mods (.ejmod)")
    tab == "file_manager" -> listOf("Công cụ nội dung", "Tệp")
    tab == "create_instance" -> listOf("Phiên bản & Instance", "Tạo instance")
    tab == "instance_content" -> listOf("Phiên bản & Instance", "Quản lý nội dung")
    tab == "content_tools" -> listOf(
        "Công cụ nội dung",
        when (contentToolsTab) {
            "chunk_map" -> "Bản đồ chunk"
            "chunks" -> "Xóa chunk"
            else -> "Công cụ nội dung"
        }
    )
    else -> listOf("Trang chủ")
}

/**
 * Rel navigasi kaca tegak di kiri (layar lebar), dua halaman dengan kontrol pager "1 / 2" di bawah.
 * Satu sorotan aktif per item: latar crimson digambar per item, tanpa lapisan indikator kedua.
 */
@Composable
private fun EllenShellRail(
    activeId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val railShape = remember { RoundedCornerShape(26.dp) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var userPaged by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(activeId) {
        if (userPaged) return@LaunchedEffect
        val target = SHELL_RAIL_PAGES.indexOfFirst { entries -> entries.any { it.id == activeId } }
        if (target >= 0) page = target
    }
    val safePage = page.coerceIn(0, SHELL_RAIL_PAGES.lastIndex)
    Column(
        modifier = modifier
            .width(HOME_RAIL_WIDTH_DP.dp)
            .clip(railShape)
            .amberGlass(railShape, AmberGlassKind.Home, role = EllenGlassRole.TopBar)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Logo + tên + phiên bản (cố định ở đầu rail).
        Text(
            text = "Ellen Joe\nLauncher",
            color = AmberUi.Text,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            softWrap = true
        )
        Text(
            text = "v1.0.99",
            color = AmberUi.SecondarySoft,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(4.dp))

        SHELL_RAIL_PAGES[safePage].forEach { entry ->
            ShellRailItem(
                entry = entry,
                selected = entry.id == activeId,
                onClick = { onSelect(entry.id) }
            )
        }

        Spacer(Modifier.weight(1f))
        // Pager 2 trang.
        Row(
            modifier = Modifier.fillMaxWidth().height(26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            RailPagerArrow(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                description = "Trang trước",
                enabled = safePage > 0
            ) {
                userPaged = true
                page = safePage - 1
            }
            Text(
                text = "${safePage + 1} / ${SHELL_RAIL_PAGES.size}",
                color = AmberUi.TextDim,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
            RailPagerArrow(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                description = "Trang sau",
                enabled = safePage < SHELL_RAIL_PAGES.lastIndex
            ) {
                userPaged = true
                page = safePage + 1
            }
        }

        Spacer(Modifier.height(6.dp))
        // Footer: badge DEV + nút thoát.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(EllenColors.CharcoalDeep.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(AmberUi.Secondary, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "DEV · 1.0.99",
                color = AmberUi.Text,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .clickable { (context as? android.app.Activity)?.finishAffinity() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Thoát",
                    tint = AmberUi.TextDim,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/** Satu item rel: ikon + label satu baris (elipsis), satu latar aktif, tanpa efek bertumpuk. */
@Composable
private fun ShellRailItem(
    entry: ShellRailEntry,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = remember { RoundedCornerShape(14.dp) }
    val contentColor = when {
        entry.soon -> AmberUi.TextFaint.copy(alpha = 0.55f)
        selected -> Color.White
        else -> AmberUi.TextDim
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 42.dp)
            .clip(shape)
            .then(
                if (selected && !entry.soon) {
                    Modifier.background(
                        Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                        shape
                    )
                } else {
                    Modifier
                }
            )
            .clickable(enabled = !entry.soon, onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = entry.icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.label,
                color = contentColor,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Clip
            )
            if (entry.soon) {
                Text(
                    text = "Sắp ra mắt",
                    color = AmberUi.SecondaryDeep.copy(alpha = 0.85f),
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

/** Panah kecil pager rel; redup dan mati di ujung halaman. */
@Composable
private fun RailPagerArrow(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .alpha(if (enabled) 1f else 0.28f)
            .clip(CircleShape)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = AmberUi.TextDim,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * Bar kaca atas milik shell: breadcrumb, pintasan tingkat kaca, lencana Beta/Dev, tombol File,
 * dan jam sistem. Satu baris tinggi tetap; semua teks memakai elipsis dan tidak pernah
 * membungkus, jadi tepi kaca tidak pernah terpotong isi.
 */
@Composable
private fun EllenTopGlassBar(
    crumbs: List<String>,
    glassLevel: EllenGlassLevel,
    onGlassLevelChange: (EllenGlassLevel) -> Unit,
    onOpenFiles: (() -> Unit)?,
    onOpenQuickSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)?,
    startInset: Dp,
    endInset: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = remember { RoundedCornerShape(22.dp) }
    val clock = rememberClockText()
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            // Aman dari poni/lubang kamera di kiri-kanan, sama seperti isi layar lain.
            .padding(start = startInset + 16.dp, end = endInset + 16.dp, top = 8.dp, bottom = 6.dp)
    ) {
        val compact = maxWidth < 620.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .amberGlass(shape, AmberGlassKind.Home, role = EllenGlassRole.TopBar)
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Di HP, panah kembali menggantikan pil navigasi lama yang disembunyikan shell.
            if (compact && onBack != null) {
                TopBarIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    description = "Quay lại",
                    onClick = onBack
                )
                Spacer(Modifier.width(6.dp))
            }
            // Tulang crimson: penanda identitas Ellen di depan breadcrumb.
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .background(Brush.verticalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)))
            )
            Spacer(Modifier.width(8.dp))
            // HP sempit hanya menampilkan segmen terakhir agar nama layar tidak terpotong.
            val shownCrumbs = if (compact) crumbs.takeLast(1) else crumbs
            androidx.compose.material3.Text(
                text = breadcrumbText(shownCrumbs),
                color = AmberUi.Text,
                style = NuxType.Label,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            // HP sempit: satu tombol yang bergilir Off → Light → Full. Layar lebar: tiga segmen.
            if (compact) {
                GlassLevelCycle(level = glassLevel, onChange = onGlassLevelChange)
            } else {
                TopBarTelemetry()
                Spacer(Modifier.width(8.dp))
                GlassLevelToggle(level = glassLevel, onChange = onGlassLevelChange)
                Spacer(Modifier.width(6.dp))
                TopBarIconButton(
                    icon = Icons.Outlined.Notifications,
                    description = "Thông báo",
                    onClick = { Toast.makeText(context, "Không có thông báo mới", Toast.LENGTH_SHORT).show() }
                )
                TopBarIconButton(
                    icon = Icons.Outlined.Folder,
                    description = "Mở tệp",
                    onClick = { onOpenFiles?.invoke() ?: onOpenQuickSettings?.invoke() }
                )
                if (onOpenQuickSettings != null) {
                    TopBarIconButton(
                        icon = Icons.Outlined.Tune,
                        description = "Cài đặt nhanh",
                        onClick = onOpenQuickSettings
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = clock,
                    color = AmberUi.TextDim,
                    style = NuxType.Caption.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/** Breadcrumb satu Text: bagian lama redup, bagian terakhir terang; dipisah "›". */
private fun breadcrumbText(crumbs: List<String>) = buildAnnotatedString {
    crumbs.forEachIndexed { index, part ->
        if (index > 0) {
            withStyle(SpanStyle(color = AmberUi.TextFaint)) { append("  ›  ") }
        }
        withStyle(
            SpanStyle(
                color = if (index == crumbs.lastIndex) AmberUi.Text else AmberUi.TextDim,
                fontWeight = if (index == crumbs.lastIndex) FontWeight.SemiBold else FontWeight.Medium
            )
        ) {
            append(Tr.t(part))
        }
    }
}

/** Tiga segmen Off / Light / Full (label dari [EllenGlassLevel]) untuk layar lebar. */
@Composable
private fun GlassLevelToggle(
    level: EllenGlassLevel,
    onChange: (EllenGlassLevel) -> Unit
) {
    val trackShape = remember { RoundedCornerShape(percent = 50) }
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(trackShape)
            .background(EllenColors.CharcoalDeep.copy(alpha = 0.45f))
            .border(1.dp, AmberUi.Outline, trackShape)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EllenGlassLevel.entries.forEach { item ->
            val active = item == level
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(trackShape)
                    .then(
                        if (active) {
                            Modifier.background(
                                Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Highlight)),
                                trackShape
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(enabled = !active) { onChange(item) }
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.label,
                    color = if (active) Color.White else AmberUi.Silver.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Satu tombol kaca yang bergilir Off → Light → Full (HP sempit, hemat lebar). */
@Composable
private fun GlassLevelCycle(
    level: EllenGlassLevel,
    onChange: (EllenGlassLevel) -> Unit
) {
    val shape = remember { RoundedCornerShape(percent = 50) }
    val next = EllenGlassLevel.entries[(level.ordinal + 1) % EllenGlassLevel.entries.size]
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(shape)
            .background(EllenColors.CharcoalDeep.copy(alpha = 0.45f))
            .border(1.dp, AmberUi.Outline, shape)
            .clickable { onChange(next) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Butir kaca kecil: crimson ke koral, sama dengan bahasa warna Ellen.
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    Brush.horizontalGradient(listOf(AmberUi.BrandAmber, AmberUi.Secondary)),
                    CircleShape
                )
        )
        Text(
            text = level.label,
            color = AmberUi.Text,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Lencana kecil versi: DEV saat build debug, BETA untuk rilis. */
@Composable
private fun BetaBadge() {
    val dev = BuildConfig.DEBUG
    val shape = remember { RoundedCornerShape(percent = 50) }
    Row(
        modifier = Modifier
            .height(20.dp)
            .clip(shape)
            .background(EllenColors.CrimsonMist)
            .border(1.dp, EllenColors.Crimson.copy(alpha = 0.35f), shape)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .background(if (dev) AmberUi.Secondary else AmberUi.BrandAmber, CircleShape)
        )
        Text(
            text = if (dev) "DEV" else "BETA",
            color = AmberUi.Text,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Tombol ikon kecil tanpa latar (File, jam): target sentuh 30dp, tetap di dalam bar kaca. */
@Composable
private fun TopBarIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = AmberUi.TextDim,
            modifier = Modifier.size(18.dp)
        )
    }
}


@Composable
private fun TopBarTelemetry() {
    val context = LocalContext.current
    val totalMb = remember { totalDeviceRamMbLocal(context) }
    val usedMb by rememberUsedRamMbLocal()
    val usedGb = String.format(java.util.Locale.US, "%.1f", usedMb.coerceAtLeast(0) / 1024f)
    val totalGb = String.format(java.util.Locale.US, "%.1f", totalMb.coerceAtLeast(0) / 1024f)
    val battery = rememberBatterySnapshot()
    val temp = battery.tempC?.let { String.format(java.util.Locale.US, "%.0f", it) } ?: "--"
    val pct = battery.percent?.toString() ?: "--"
    Text(
        text = "Ram: $usedGb/$totalGb GB  •  Pin: $pct% · ${temp}°C",
        color = AmberUi.TextDim,
        style = NuxType.Caption.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

private fun totalDeviceRamMbLocal(context: Context): Int {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        (info.totalMem / 1048576L).toInt().coerceAtLeast(0)
    } catch (_: Throwable) {
        0
    }
}

@Composable
private fun rememberUsedRamMbLocal(): androidx.compose.runtime.State<Int> {
    val context = LocalContext.current.applicationContext
    return produceState(initialValue = usedRamMbLocal(context)) {
        while (true) {
            value = usedRamMbLocal(context)
            delay(2000L)
        }
    }
}

private fun usedRamMbLocal(context: Context): Int {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return 0
        val info = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val total = info.totalMem / 1048576L
        val avail = info.availMem / 1048576L
        (total - avail).coerceAtLeast(0L).toInt()
    } catch (_: Throwable) {
        0
    }
}

private data class BatterySnapshot(val percent: Int?, val tempC: Float?)

@Composable
private fun rememberBatterySnapshot(): BatterySnapshot {
    val context = LocalContext.current.applicationContext
    val state = produceState(initialValue = readBatterySnapshot(context)) {
        while (true) {
            value = readBatterySnapshot(context)
            delay(2000L)
        }
    }
    return state.value
}

private fun readBatterySnapshot(context: Context): BatterySnapshot {
    return try {
        val intent = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        val tempTenths = intent?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, -999) ?: -999
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else null
        val temp = if (tempTenths != -999) tempTenths / 10f else null
        BatterySnapshot(pct, temp)
    } catch (_: Throwable) {
        BatterySnapshot(null, null)
    }
}
/**
 * Jam sistem "HH:mm" yang diperbarui sekali per menit, tepat setelah pergantian menit.
 * Berhenti sendiri saat layar tidak terlihat: efek dibatalkan ketika aplikasi tidak resumed
 * atau composable keluar dari komposisi.
 */
@Composable
private fun rememberClockText(): String {
    val resumed = rememberIsResumed()
    var text by remember { mutableStateOf(clockText()) }
    LaunchedEffect(resumed) {
        if (!resumed) return@LaunchedEffect
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            text = format.format(Date())
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    return text
}

private fun clockText(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

private const val BG_FILE_NAME = "home_bg"
private const val BG_MAX_BYTES = 30L * 1024 * 1024
private const val BG_MAX_SIDE = 1600
private const val BG_ANIM_SIDE = 1280   // GIF/WebP bergerak: sisi terpanjang pas dengan lebar panel Home (tidak diperbesar kasar)

/**
 * Siap dimainkan? Instance Java: unduhan game lengkap. Starling: berkas resminya sudah diunduh (status ini dibaca
 * dari berkas di disk, bukan dari penanda tersimpan di instance, karena semua instance Starling memakai berkas yang sama).
 */
private fun isInstanceReadyToPlay(context: Context, inst: Instance): Boolean =
    if (StarlingEngine.isEngine(inst.loader)) {
        StarlingFiles.ready(context)
    } else {
        inst.isDownloaded && InstanceManager.isInstanceDownloaded(context, inst)
    }

/** Teks dialog unduhan Starling: jumlah MB yang sudah diunduh, total, dan kecepatan bila sudah terukur. */
private fun starlingProgressMessage(p: StarlingFiles.Progress): String {
    if (p.preparing || p.bytesTotal <= 0L) return "Menyiapkan daftar berkas Rust..."
    if (p.filesDone >= p.filesTotal && p.bytesDone >= p.bytesTotal) return "Menyelesaikan unduhan Rust..."
    val mb = 1024L * 1024L
    val done = p.bytesDone / mb
    val total = p.bytesTotal / mb
    val perSecondMb = p.bytesPerSecond.toDouble() / mb
    return if (p.bytesPerSecond > 0L) {
        "Mengunduh sumber daya Rust: $done dari $total MB (${"%.1f".format(java.util.Locale.US, perSecondMb)} MB/dtk)"
    } else {
        "Mengunduh sumber daya Rust: $done dari $total MB"
    }
}

@Composable
private fun DownloadDialogHost(name: String, state: InstallSession.Progress, onCancel: () -> Unit) {
    NuxDownloadProgressDialog(
        instanceName = name,
        progress = state.progress,
        message = state.message,
        onCancel = onCancel
    )
}

/** Hasil muat latar: drawable null berarti gagal. */
private class BgState(val drawable: Drawable?)

/**
 * Decode foto/GIF/WebP jadi Drawable. Foto dikecilkan (sisi terpanjang <= 1600 px) supaya hemat RAM.
 * GIF/WebP animasi menjadi AnimatedImageDrawable (Android 9 ke atas) dan diubah ukurannya saat
 * decode ke sisi terpanjang 1280 px, kira-kira selebar panel Home. Kalau lebih kecil dari itu ikut
 * diperhalus saat decode, bukan diperbesar kasar oleh ImageView (itu yang tampak kotak-kotak).
 */
private fun decodeBackground(file: File): Drawable? = try {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val longSide = maxOf(w, h)
            val mime = info.mimeType
            val maybeAnimated = mime.equals("image/gif", ignoreCase = true) ||
                mime.equals("image/webp", ignoreCase = true)
            val target = if (maybeAnimated) BG_ANIM_SIDE else BG_MAX_SIDE
            // Foto: hanya dikecilkan. GIF/WebP: dibawa ke ukuran target (naik atau turun).
            val needsResize = if (maybeAnimated) longSide != target else longSide > target
            if (needsResize) {
                val scale = target.toFloat() / longSide
                decoder.setTargetSize(maxOf(1, (w * scale).toInt()), maxOf(1, (h * scale).toInt()))
            }
        }
    } else {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.let {
            BitmapDrawable(android.content.res.Resources.getSystem(), it)
        }
    }
} catch (e: Throwable) {
    null
}

/** Salin gambar pilihan ke penyimpanan aplikasi, uji decode, lalu pasang sebagai latar. */
private fun importBackground(context: Context, uri: Uri, target: File): Boolean {
    val tmp = File(target.parentFile, "$BG_FILE_NAME.tmp")
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return false
        input.use { ins ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > BG_MAX_BYTES) throw java.io.IOException("terlalu besar")
                    out.write(buf, 0, n)
                }
            }
        }
        if (decodeBackground(tmp) == null) {
            tmp.delete()
            return false
        }
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    } catch (e: Throwable) {
        tmp.delete()
        false
    }
}

/**
 * Memasang berkas pilihan sebagai latar. Video disimpan bersama poster-nya; foto/GIF menghapus
 * video lama supaya tidak ada dua latar sekaligus.
 */
private fun importMedia(context: Context, uri: Uri, imageTarget: File, videoTarget: File): BgImportResult {
    val mime = try {
        context.contentResolver.getType(uri)
    } catch (_: Throwable) {
        null
    }
    if (mime != null && mime.startsWith("video/")) {
        return HomeVideo.importVideo(context, uri, videoTarget, imageTarget)
    }
    if (importBackground(context, uri, imageTarget)) {
        videoTarget.delete()
        return BgImportResult.IMAGE
    }
    // Jenis berkas tidak dikenali oleh pemilih file: coba sebagai video sebelum menyerah.
    if (mime == null || mime == "application/octet-stream") {
        val result = HomeVideo.importVideo(context, uri, videoTarget, imageTarget)
        if (result != BgImportResult.UNSUPPORTED) return result
    }
    return BgImportResult.UNSUPPORTED
}

/**
 * Latar Home: gambar bawaan, foto/GIF pilihan pengguna, atau video. Video diputar di bawah dan
 * posternya (satu bingkai diam) menutupinya sampai bingkai pertama tampil; bila video gagal diputar
 * atau animasi dimatikan, poster itu tetap jadi latarnya.
 */
@Composable
private fun HomeBackground(
    customFile: File?,
    bgPreset: String,
    version: Int,
    videoFile: File?,
    animate: Boolean,
    videoVolume: Float,
    ambient: AmbientState?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var videoFailed by remember(videoFile, version) { mutableStateOf(false) }
    // animate ikut jadi kunci: saat animasi dimatikan lalu dinyalakan lagi, pemutar video dibuat
    // ulang dan poster harus menutupinya lagi sampai bingkai pertama siap.
    var videoReady by remember(videoFile, version, animate) { mutableStateOf(false) }
    LaunchedEffect(videoFailed) {
        if (videoFailed) {
            Toast.makeText(
                context,
                Tr.t("Video tidak bisa diputar di HP ini, latar memakai gambar diam"),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    if (videoFile != null && animate && !videoFailed) {
        Box(modifier = modifier) {
            HomeVideoLayer(
                file = videoFile,
                volume = videoVolume,
                playing = true,
                ambient = ambient,
                onFrameReady = { videoReady = it },
                onFailed = { videoFailed = true },
                modifier = Modifier.fillMaxSize()
            )
            // Poster diam menutupi video sampai bingkai pertama tampil, lalu hilang seketika (tanpa pudar).
            if (!videoReady) {
                HomeStillBackground(
                    customFile = customFile,
                    bgPreset = bgPreset,
                    version = version,
                    animate = false,
                    ambient = null,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    } else {
        HomeStillBackground(
            customFile = customFile,
            bgPreset = bgPreset,
            version = version,
            animate = animate,
            ambient = ambient,
            modifier = modifier
        )
    }
}

private fun presetBgDrawable(preset: String): Int = when (preset) {
    "ellen" -> R.drawable.art2_ellen
    "ender" -> R.drawable.art2_ender
    "diamond" -> R.drawable.art2_diamond
    else -> R.drawable.mc_hero_bg
}

/** Gambar bawaan, atau foto/GIF pilihan pengguna bila ada (GIF bergerak bila [animate]). */
@Composable
private fun HomeStillBackground(
    customFile: File?,
    bgPreset: String,
    version: Int,
    animate: Boolean,
    ambient: AmbientState?,
    modifier: Modifier = Modifier
) {
    val presetDrawable = presetBgDrawable(bgPreset)
    if (customFile == null) {
        Image(
            painter = painterResource(id = presetDrawable),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        return
    }

    val state by produceState<BgState?>(initialValue = null, customFile, version) {
        value = BgState(withContext(Dispatchers.IO) { decodeBackground(customFile) })
    }
    val st = state
    val drawable = st?.drawable
    when {
        st == null -> Box(modifier = modifier.background(NuxColors.Ink))
        drawable == null -> Image(
            painter = painterResource(id = presetDrawable),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
        else -> {
            // GIF: berhenti otomatis saat keluar dari layar Home
            DisposableEffect(drawable) {
                onDispose {
                    if (Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) drawable.stop()
                }
            }

            // Cahaya ambient dari GIF: ambil warna bingkai yang sedang tampil beberapa kali per detik.
            val resumed = rememberIsResumed()
            // Animasi GIF berhenti saat aplikasi tidak di depan (mis. game berjalan): tidak ada bingkai
            // yang didekode di latar. Mulai lagi saat kembali.
            LaunchedEffect(drawable, animate, resumed) {
                if (Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) {
                    if (animate && resumed) drawable.start() else drawable.stop()
                }
            }
            if (ambient != null && animate && resumed && Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) {
                val sampleBitmap = remember(drawable) { AmbientSampler.newBitmap() }
                val samplePixels = remember(drawable) { AmbientSampler.newPixels() }
                LaunchedEffect(drawable, ambient) {
                    delay(400)
                    while (true) {
                        try {
                            AmbientSampler.fromDrawable(drawable, sampleBitmap, samplePixels, ambient.aspect)
                                ?.let { ambient.colors = it }
                        } catch (_: Throwable) {
                        }
                        delay(AmbientSampler.INTERVAL_MS)
                    }
                }
            }

            AndroidView(
                factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                update = { iv ->
                    iv.setImageDrawable(drawable)
                    if (Build.VERSION.SDK_INT >= 28 && drawable is AnimatedImageDrawable) {
                        drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                        if (animate && resumed) drawable.start() else drawable.stop()
                    }
                },
                modifier = modifier
            )
        }
    }
}

/** Dialog nhỏ: chọn hình nền có sẵn, màu chủ đề nhanh, hoặc chọn ảnh/GIF/video từ máy. */
@Composable
private fun BackgroundDialog(
    hasCustom: Boolean,
    currentPreset: String,
    currentAccent: String,
    onSelectPreset: (String) -> Unit,
    onSelectAccent: (String) -> Unit,
    onPick: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val presets = remember {
        listOf(
            Triple("default", "Bawaan", R.drawable.mc_hero_bg),
            Triple("ellen", "Ellen Tempur", R.drawable.art2_ellen),
            Triple("ender", "Ellen Malam", R.drawable.art2_ender),
            Triple("diamond", "Ellen Eridu", R.drawable.art2_diamond)
        )
    }
    val themeAccents = remember {
        listOf(
            "red" to "Merah Ellen",
            "pink" to "Merah muda",
            "amber" to "Amber",
            "purple" to "Ungu"
        )
    }
    NuxDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 520.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LATAR BELAKANG",
                    color = NuxColors.DarkGray,
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                PickerIconButton(
                    icon = Icons.Default.Close,
                    description = "Tutup",
                    tint = NuxColors.DarkGray,
                    onClick = onDismiss
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Koleksi bawaan",
                color = NuxColors.DarkGray,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            presets.chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { (id, label, resId) ->
                        val selected = !hasCustom && currentPreset == id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) AmberUi.AccentSoft else NuxColors.DarkGray.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectPreset(id) }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(7.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = label,
                                color = if (selected) AmberUi.AccentSoft else NuxColors.DarkGray,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Warna tema cepat",
                color = NuxColors.DarkGray,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                themeAccents.forEach { (id, label) ->
                    val selected = currentAccent == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) AmberUi.Accent else NuxColors.SurfaceWhite)
                            .clickable { onSelectAccent(id) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.White else NuxColors.DarkGray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            NuxButton(
                onClick = onPick,
                backgroundColor = AmberUi.Accent,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PILIH FOTO / GIF / VIDEO",
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasCustom) {
                Spacer(modifier = Modifier.height(8.dp))
                NuxButton(
                    onClick = onReset,
                    backgroundColor = NuxColors.SurfaceWhite,
                    contentColor = NuxColors.DarkGray,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "KEMBALI KE BAWAAN",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Tombol ikon bulat 40dp (target sentuh nyaman) untuk dialog pemilih instance. */
@Composable
private fun PickerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}
