package com.israadev.nuxlauncher.ui.dialogs

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.israadev.nuxlauncher.ui.components.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.israadev.nuxlauncher.AppLinks
import com.israadev.nuxlauncher.R
import com.israadev.nuxlauncher.core.assistant2d.AssistantAction
import com.israadev.nuxlauncher.core.assistant2d.AssistantActionKind
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleController
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleMood
import com.israadev.nuxlauncher.core.assistant2d.AssistantOutfitPersistence
import com.israadev.nuxlauncher.core.assistant2d.AssistantSpeechLines
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.AssistantVfxPolicy
import com.israadev.nuxlauncher.core.assistant2d.EllenOutfit
import com.israadev.nuxlauncher.core.assistant2d.SharedPreferencesAssistantStore
import com.israadev.nuxlauncher.core.crash.CrashUtils
import com.israadev.nuxlauncher.core.crash.GameLogArchive
import com.israadev.nuxlauncher.core.security.AssistantKeyVault
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.core.update.UpdateManager
import com.israadev.nuxlauncher.core.update.UpdateState
import com.israadev.nuxlauncher.core.update.WhatsNewStore
import com.israadev.nuxlauncher.ui.assistant2d.AssistantCharacterPanel
import com.israadev.nuxlauncher.ui.components.AmberActionButton
import com.israadev.nuxlauncher.ui.components.AmberChoicePill
import com.israadev.nuxlauncher.ui.components.AmberPage
import com.israadev.nuxlauncher.ui.components.AmberPageLabel
import com.israadev.nuxlauncher.ui.components.AmberPanel
import com.israadev.nuxlauncher.ui.components.AmberTag
import com.israadev.nuxlauncher.ui.components.SettingSwitchRow
import com.israadev.nuxlauncher.ui.components.WhatsNewList
import com.israadev.nuxlauncher.ui.components.amberTap
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import com.israadev.nuxlauncher.ui.components.rememberPowerSaveMode
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Toast
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.screens.AmberPillButton
import com.israadev.nuxlauncher.ui.screens.EditorialCutShape
import com.israadev.nuxlauncher.ui.screens.EllenEditorialPanel
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenGlassLevel
import com.israadev.nuxlauncher.ui.theme.EllenGlassUi
import com.israadev.nuxlauncher.ui.theme.EllenType
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxSizes
import com.israadev.nuxlauncher.ui.theme.NuxType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val COPY = "Copyright \u00A9"
private const val GPL_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

/**
 * Titik masuk cepat dari panel asisten di Tentang. [feature] mengikuti urutan di layar Asisten
 * (0 = jelaskan crash, 1 = saran performa, 2 = panduan) dan [guidance] mengisi kolom panduan.
 */
enum class AssistantAboutEntry(val feature: Int, val guidance: String) {
    GENERAL(0, ""),
    PERFORMANCE(1, ""),
    CRASH(0, ""),
    WIKI(2, "Bantu aku mencari info di Minecraft Wiki: cara memasang mod dan resource pack.")
}

private data class AboutProject(
    val title: String,
    val copyright: String,
    val license: String,
    val description: String,
    val url: String
)

private data class OpenSourceLibrary(
    val name: String,
    val copyright: String,
    val license: String,
    val role: String,
    val url: String
)

private val PROJECTS = listOf(
    AboutProject(
        title = "Ellen Joe Launcher",
        copyright = "$COPY 2026 kaiMC098",
        license = "GNU General Public License v3.0 (GPL-3.0)",
        description = "Trình khởi chạy Minecraft Java Edition cho Android, tùy biến giao diện và tổng hợp tính năng từ các dự án nguồn mở.",
        url = "https://github.com/kaiMC098/ellen-joe-launcher"
    ),
    AboutProject(
        title = "AmberLauncher",
        copyright = "$COPY 2026 ItsVynzzzz",
        license = "GNU General Public License v3.0 (GPL-3.0)",
        description = "Mã nguồn nền tảng giao diện tối, hệ thống control và quản lý instance.",
        url = "https://github.com/ItsVynzzzz/AmberLauncher"
    ),
    AboutProject(
        title = "Zalith Launcher 2",
        copyright = "$COPY 2024-2026 MovTery & Contributors",
        license = "GNU General Public License v3.0 (GPL-3.0)",
        description = "Komponen arsitektur bridge JNI native (ZLBridge), integrasi SDL3 surface, direct gamepad input, penanganan resolusi DNS, dan optimasi eksekusi OpenJDK mobile.",
        url = "https://github.com/ZalithLauncher/ZalithLauncher2"
    ),
    AboutProject(
        title = "PojavLauncher",
        copyright = "$COPY 2020-present PojavLauncherTeam & Contributors",
        license = "GNU Lesser General Public License v3.0 (LGPL-3.0)",
        description = "Proyek pionir peluncuran Minecraft Java Edition di Android. Menyediakan porting LWJGL 3, GLFW Stubs, AWT stubs, dan integrasi grafis renderer mobile.",
        url = "https://github.com/PojavLauncherTeam/PojavLauncher"
    ),
    AboutProject(
        title = "NUX Launcher (nguồn gốc fork)",
        copyright = "$COPY 2026 IsraaDeveloper & Contributors",
        license = "GNU General Public License v3.0 (GPL-3.0)",
        description = "Dự án nguồn gốc mà AmberLauncher được fork từ đó. Mã nguồn mở theo GNU GPL-3.0.",
        url = "https://github.com/IsraaDeveloper/nuxlabs"
    )
)

private val LIBRARIES = listOf(
    OpenSourceLibrary(
        name = "Zalith Launcher 2",
        copyright = "$COPY 2024-2026 MovTery & Contributors",
        license = "GPL-3.0 License",
        role = "Arsitektur runtime JVM, ZLBridge JNI, integrasi SDL3, direct gamepad, dan optimasi Android",
        url = "https://github.com/ZalithLauncher/ZalithLauncher2"
    ),
    OpenSourceLibrary(
        name = "PojavLauncher",
        copyright = "$COPY 2020-present PojavLauncherTeam & Contributors",
        license = "LGPL-3.0 License",
        role = "Mesin peluncuran Java Minecraft Android, LWJGL 3 Android Natives, GLFW Stub",
        url = "https://github.com/PojavLauncherTeam/PojavLauncher"
    ),
    OpenSourceLibrary(
        name = "MobileGlues",
        copyright = "$COPY 2023-2026 MobileGlues Team",
        license = "LGPL-2.1 License",
        role = "Penerjemah modern OpenGL 4.0 ke OpenGL ES 3.2 untuk Minecraft 1.17+",
        url = "https://github.com/FCL-Team/MobileGlues"
    ),
    OpenSourceLibrary(
        name = "LWJGL - Lightweight Java Game Library",
        copyright = "$COPY 2012-present LWJGL All rights reserved",
        license = "BSD 3-Clause License",
        role = "Pustaka binding grafis, audio (OpenAL), dan jendela game Java",
        url = "https://github.com/LWJGL/lwjgl3"
    ),
    OpenSourceLibrary(
        name = "SDL3 & sdl2-compat",
        copyright = "$COPY 1997-2026 Sam Lantinga",
        license = "Zlib License",
        role = "Manajemen surface rendering native, touch input, dan audio output",
        url = "https://github.com/libsdl-org/SDL"
    ),
    OpenSourceLibrary(
        name = "Mesa 3D (Zink / Turnip / VirGL)",
        copyright = "$COPY The Mesa Authors",
        license = "MIT License",
        role = "Vulkan-to-OpenGL translation & driver akselerasi GPU mobile",
        url = "https://mesa3d.org/"
    ),
    OpenSourceLibrary(
        name = "ANGLE",
        copyright = "$COPY 2018 The ANGLE Project Authors",
        license = "BSD 3-Clause License",
        role = "Mesin penerjemah OpenGL ES berbasis backend Vulkan",
        url = "https://angleproject.org/"
    ),
    OpenSourceLibrary(
        name = "ByteHook",
        copyright = "$COPY 2020-2024 ByteDance, Inc.",
        license = "MIT License",
        role = "Dynamic binary instrumentation dan hook Android library",
        url = "https://github.com/bytedance/bhook"
    ),
    OpenSourceLibrary(
        name = "TouchController (proxy client)",
        copyright = "$COPY fifth_light",
        license = "LGPL-3.0",
        role = "Klien proxy untuk mod kontrol sentuh TouchController",
        url = "https://github.com/TouchController/TouchController"
    ),
    OpenSourceLibrary(
        name = "Jetpack Compose & Material 3",
        copyright = "$COPY The Android Open Source Project",
        license = "Apache 2.0",
        role = "Toolkit UI modern, deklaratif, dan responsif",
        url = "https://developer.android.com/jetpack/compose"
    ),
    OpenSourceLibrary(
        name = "Modrinth API",
        copyright = "$COPY Rinth, Inc. & Community",
        license = "Open API / AGPL",
        role = "Katalog publik mod, modpack, shaderpack, dan resource pack",
        url = "https://modrinth.com"
    ),
    OpenSourceLibrary(
        name = "sora-editor",
        copyright = "Copyright (C) 2020-2026 Rosemoe",
        license = "LGPL-2.1 License",
        role = "Editor teks dan log penampil performa tinggi",
        url = "https://github.com/Rosemoe/sora-editor"
    ),
    OpenSourceLibrary(
        name = "skinview3d",
        copyright = "$COPY Kent Rasmussen & contributors",
        license = "MIT License",
        role = "Viewer interaktif 3D skin & jubah Minecraft berbasis WebGL",
        url = "https://github.com/bs-community/skinview3d"
    ),
    OpenSourceLibrary(
        name = "OkHttp & Okio",
        copyright = "$COPY Square, Inc.",
        license = "Apache 2.0",
        role = "Klien HTTP jaringan performa tinggi",
        url = "https://github.com/square/okhttp"
    )
)

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
        // Tidak ada peramban: tidak ada yang bisa dilakukan, biarkan dialog tetap terbuka.
    }
}

private fun appVersionName(context: Context): String {
    return try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }
}

/**
 * Halaman Tentang: ringkasan proyek, daftar pustaka open source, ketentuan GPL-3.0 (termasuk
 * syarat tambahan Zalith), dan panel Asisten Ellen yang opt-in.
 *
 * Bentuknya halaman kaca layar penuh seperti layar Mod/Akun/Pengaturan. Di layar lebar (lanskap/
 * tablet) dua kolom: kiri berisi info build, lisensi/kredit, pemeriksaan pembaruan, log launcher,
 * pil tab, dan isi tab; kanan berisi panel asisten yang ringkas. Di layar sempit kolom itu
 * ditumpuk: merek, panel asisten, alat aplikasi, pil tab, lalu isi. Tombol Tutup diganti panah
 * kembali di bar atas, jadi tidak ada tombol di dasar layar. Tombol Buy Me a Coffee hanya muncul
 * kalau AppLinks.DONATE_URL diisi.
 */
@Composable
fun NuxAboutDialog(
    onDismissRequest: () -> Unit,
    onOpenAssistant: (AssistantAboutEntry) -> Unit = {}
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    LaunchedEffect(tab) { scroll.scrollTo(0) }

    val version = remember(context) { appVersionName(context) }
    val onOpen: (String) -> Unit = remember(context) { { url: String -> openLink(context, url) } }
    val donateUrl = AppLinks.DONATE_URL.trim()
    val onDonate: (() -> Unit)? = if (donateUrl.isNotEmpty()) ({ onOpen(donateUrl) }) else null
    val tabs = remember { listOf("Ringkasan", "Yang baru", "Pustaka (${LIBRARIES.size})", "GPL-3.0") }

    // Asisten tetap opt-in: saklar di panel hanya menulis setelan yang sudah ada, dan status
    // "Siap" baru muncul bila kunci API tersimpan (dibaca dari Keystore di thread latar).
    val settings by SettingsManager.settings.collectAsState()
    val assistantEnabled = settings.assistantEnabled
    var assistantKeyReady by remember { mutableStateOf(false) }
    // true selama pemeriksaan kunci belum selesai: panel 2D menampilkan emosi THINKING.
    var assistantKeyChecked by remember { mutableStateOf(!assistantEnabled) }
    LaunchedEffect(assistantEnabled) {
        if (!assistantEnabled) {
            assistantKeyReady = false
            assistantKeyChecked = true
            return@LaunchedEffect
        }
        assistantKeyChecked = false
        assistantKeyReady = withContext(Dispatchers.IO) {
            try {
                AssistantKeyVault.read().isNotBlank()
            } catch (_: Throwable) {
                false
            }
        }
        assistantKeyChecked = true
    }
    val onToggleAssistant: (Boolean) -> Unit = { on ->
        SettingsManager.updateSettings(
            context,
            SettingsManager.settings.value.copy(assistantEnabled = on)
        )
    }

    AmberPage(
        onDismiss = onDismissRequest,
        title = "Tentang",
        icon = Icons.Outlined.Info,
        subtitle = if (version.isNotBlank()) "Versi $version" else null,
        actions = { info ->
            if (onDonate != null) {
                if (info.narrow) {
                    // Layar sempit: tombol bulat saja supaya bar atas tidak sesak
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(AmberUi.AccentBrush, CircleShape)
                            .border(1.dp, AmberUi.AccentEdge, CircleShape)
                            .clickable { onDonate() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Favorite,
                            contentDescription = "Buy me a coffee",
                            tint = AmberUi.Text,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                } else {
                    AmberPillButton(
                        text = "Buy me a coffee",
                        onClick = onDonate,
                        icon = Icons.Outlined.Favorite
                    )
                }
            }
        }
    ) { info ->
        if (info.narrow) {
            // Satu kolom: panel asisten tetap di atas supaya mudah ditemukan, lalu alat aplikasi,
            // pil tab, dan isi Tentang seperti sebelumnya.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BrandCard(version)
                AssistantAboutPanel(
                    enabled = assistantEnabled,
                    keyReady = assistantKeyReady,
                    keyChecked = assistantKeyChecked,
                    onToggle = onToggleAssistant,
                    onOpen = onOpenAssistant
                )
                AboutAppTools(version = version, onOpen = onOpen)
                TabRail(tabs = tabs, selected = tab, onSelect = { tab = it })
                AboutContent(tab = tab, onOpen = onOpen)
            }
        } else {
            // Lanskap/tablet: dua kolom. Kiri = info build, lisensi/kredit, pembaruan, log, dan isi
            // tab; kanan = panel asisten Ellen yang ringkas dan interaktif.
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val panelWidth = if (maxWidth >= 840.dp) 320.dp else 250.dp
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(scroll),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BrandCard(version)
                        AboutAppTools(version = version, onOpen = onOpen)
                        TabRail(tabs = tabs, selected = tab, onSelect = { tab = it })
                        AboutContent(tab = tab, onOpen = onOpen)
                    }
                    Column(
                        modifier = Modifier
                            .width(panelWidth)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AssistantAboutPanel(
                            enabled = assistantEnabled,
                            keyReady = assistantKeyReady,
                            keyChecked = assistantKeyChecked,
                            onToggle = onToggleAssistant,
                            onOpen = onOpenAssistant
                        )
                    }
                }
            }
        }
    }
}

/** Deretan pil tab yang bisa digeser; dipakai di kedua tata letak supaya perilakunya sama. */
@Composable
private fun TabRail(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEachIndexed { index, label ->
            AmberChoicePill(
                text = label,
                selected = index == selected,
                onClick = { onSelect(index) }
            )
        }
    }
}

/**
 * Panel asisten Ellen di Tentang: karakter 2D di bingkai kaca, deretan pil seragam, status
 * (Mati/Memeriksa/Aktif/Siap), saklar opt-in, tiga saran cepat, dan tombol menuju lembar asisten.
 *
 * Semua animasi berhenti saat Tentang ditutup atau aplikasi dijeda ([rememberIsResumed]) dan
 * tidak pernah berjalan di latar, jadi tidak berebut dengan JVM Minecraft. VFX dimatikan saat
 * preset kaca OFF, dikurangi saat Hemat Baterai.
 */
@Composable
private fun AssistantAboutPanel(
    enabled: Boolean,
    keyReady: Boolean,
    keyChecked: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpen: (AssistantAboutEntry) -> Unit
) {
    val context = LocalContext.current
    val settings by SettingsManager.settings.collectAsState()
    val resumed = rememberIsResumed()
    val systemPowerSave = rememberPowerSaveMode()
    val powerSave = systemPowerSave || settings.powerSaverMode
    val animationsOn = resumed && settings.uiAnimations
    val glassOff = EllenGlassUi.effective == EllenGlassLevel.OFF
    val vfxEnabled = AssistantVfxPolicy.enabled(glassOff, animationsOn)
    val densityScale = AssistantVfxPolicy.densityScale(powerSave)

    // Pilihan seragam disimpan di SharedPreferences privat, bukan di settings.json.
    val store = remember(context) {
        AssistantOutfitPersistence(SharedPreferencesAssistantStore(context))
    }
    var outfit by remember(store) { mutableStateOf(store.load()) }

    val idle = remember { AssistantIdleController(startMs = SystemClock.elapsedRealtime()) }
    var mood by remember { mutableStateOf<AssistantIdleMood?>(null) }
    var idleBubble by remember { mutableStateOf<String?>(null) }
    var speaking by remember { mutableStateOf(false) }
    var speech by remember { mutableStateOf<String?>(null) }
    var speakToken by remember { mutableIntStateOf(0) }

    val baseState = when {
        !enabled -> AssistantState.IDLE
        !keyChecked -> AssistantState.THINKING
        keyReady -> AssistantState.READY
        else -> AssistantState.ALERT
    }
    val state = if (speaking) AssistantState.SPEAKING else baseState
    val shownSpeech = when {
        speaking -> speech
        mood != null -> idleBubble
        state == AssistantState.ALERT -> AssistantSpeechLines.alert()
        else -> null
    }

    LaunchedEffect(state) { idle.onState(state, SystemClock.elapsedRealtime()) }

    // Jam menganggur: 500 ms sekali, hanya selama panel aktif.
    LaunchedEffect(animationsOn, state) {
        if (!animationsOn) return@LaunchedEffect
        while (true) {
            delay(500)
            val next = idle.tick(SystemClock.elapsedRealtime())
            if (next != mood) mood = next
            if (idle.bubble != idleBubble) idleBubble = idle.bubble
        }
    }

    // Kalimat sementara (sapaan/ganti seragam) kembali ke keadaan dasar setelah 2,6 detik.
    LaunchedEffect(speakToken) {
        if (speakToken == 0) return@LaunchedEffect
        delay(2600)
        speaking = false
        speech = null
    }

    val say: (String) -> Unit = { line ->
        speaking = true
        speech = line
        speakToken++
    }
    val resetIdle: () -> Unit = {
        val t = SystemClock.elapsedRealtime()
        idle.onAction(AssistantAction(AssistantActionKind.TAP, t), t)
        mood = null
        idleBubble = null
    }
    val onInteract: () -> Unit = {
        resetIdle()
        if (!speaking) say(AssistantSpeechLines.greeting())
    }
    val onOutfitSelected: (EllenOutfit) -> Unit = { selected ->
        outfit = selected
        store.save(selected)
        val t = SystemClock.elapsedRealtime()
        idle.onAction(AssistantAction(AssistantActionKind.OUTFIT_SELECTED, t, selected), t)
        mood = null
        idleBubble = null
        say(AssistantSpeechLines.outfit(selected))
    }

    val status = when {
        !enabled -> "Mati"
        !keyChecked -> "Memeriksa"
        keyReady -> "Siap"
        else -> "Aktif"
    }
    val tone = when {
        !enabled -> AmberUi.Silver
        !keyChecked -> AmberUi.SecondarySoft
        keyReady -> AmberUi.SecondarySoft
        else -> AmberUi.Warning
    }

    EllenEditorialPanel(
        modifier = Modifier.fillMaxWidth(),
        accent = AmberUi.BrandAmber,
        cutCorner = 1,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(AmberUi.BrandAmber.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SmartToy,
                    contentDescription = null,
                    tint = AmberUi.SecondarySoft,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ELLEN ASSISTANT",
                    color = AmberUi.SecondarySoft,
                    style = EllenType.Kicker,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Trợ lý AI · 2D",
                    color = AmberUi.Text,
                    style = NuxType.Title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AssistantStatusBadge(status = status, tone = tone)
        }
        Spacer(modifier = Modifier.height(10.dp))
        AssistantCharacterPanel(
            state = state,
            outfit = outfit,
            mood = mood,
            speech = shownSpeech,
            active = animationsOn,
            // Belum ada TTS yang dibundel: gelombang audio hanya muncul bila suara diaktifkan nanti.
            voiceEnabled = false,
            vfxEnabled = vfxEnabled,
            densityScale = densityScale,
            onInteract = onInteract,
            onOutfitSelected = onOutfitSelected,
            onAlertLog = { onOpen(AssistantAboutEntry.CRASH) },
            onAlertSuggestion = { onOpen(AssistantAboutEntry.PERFORMANCE) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Tùy chọn (mặc định tắt). Trợ lý dùng khóa API của bạn. Nhân vật 2D render cục bộ bằng Live2D; mặc định dùng Epsilon (nhẹ) và có ảnh tĩnh dự phòng khi lỗi/thiếu bộ nhớ.",
            color = AmberUi.TextDim,
            style = NuxType.Label
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Model mặc định: Epsilon (Live2D Sample Data) © Live2D Inc. Điều khoản: xem assets/live2d/epsilon/ReadMe.txt. Gói import (ví dụ Ellen Joe) chỉ nạp cục bộ từ tệp người dùng chọn; giữ nguyên credit/watermark gốc, không sửa asset gốc.",
            color = AmberUi.TextFaint,
            style = NuxType.Caption
        )
        Spacer(modifier = Modifier.height(8.dp))
        SettingSwitchRow(
            title = "Aktifkan asisten",
            desc = if (enabled) {
                "Aktif. Data hanya dikirim saat kamu menekan Kirim."
            } else {
                "Mati: tidak ada permintaan jaringan yang dibuat."
            },
            checked = enabled,
            onCheckedChange = onToggle
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AboutSuggestionChip("Performa", Icons.Outlined.Speed) {
                onOpen(AssistantAboutEntry.PERFORMANCE)
            }
            AboutSuggestionChip("Crash log", Icons.Outlined.BugReport) {
                onOpen(AssistantAboutEntry.CRASH)
            }
            AboutSuggestionChip("Minecraft Wiki", Icons.Outlined.MenuBook) {
                onOpen(AssistantAboutEntry.WIKI)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        AmberActionButton(
            text = "Buka asisten",
            onClick = { onOpen(AssistantAboutEntry.GENERAL) },
            icon = Icons.Outlined.SmartToy,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Label status kecil: titik warna + teks pendek, selalu satu baris. */
@Composable
private fun AssistantStatusBadge(status: String, tone: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(tone.copy(alpha = 0.14f))
            .border(1.dp, tone.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(tone, CircleShape)
        )
        Text(
            text = status,
            color = tone,
            style = NuxType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Chip saran cepat: ikon kecil + label, dipotong elipsis di layar sempit. */
@Composable
private fun AboutSuggestionChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    val shape = remember { EditorialCutShape(corner = 12.dp, chamfer = 10.dp, cutCorner = 3) }
    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(AmberUi.SurfaceHigh, shape)
            .border(1.dp, AmberUi.Outline, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = AmberUi.Text,
            style = NuxType.Caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Alat aplikasi di kolom kiri Tentang: info build + tanda tangan rilis, lalu empat pintasan
 * (pembaruan, log launcher, GPL-3.0, NOTICE.md). Semua aksi memakai logika yang sudah ada di
 * UpdateManager/GameLogArchive, jadi tidak ada pemeriksaan atau unduhan baru di sini.
 */
@Composable
private fun AboutAppTools(version: String, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateState by UpdateManager.state.collectAsState()
    var preparingLog by remember { mutableStateOf(false) }
    val shape = remember { EditorialCutShape(corner = 18.dp, chamfer = 22.dp, cutCorner = 2) }
    val noticeUrl = "https://github.com/${AppLinks.GITHUB_REPO}/blob/main/NOTICE.md"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AmberUi.Surface, shape)
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), shape)
                } else {
                    Modifier
                }
            )
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "APLIKASI",
                color = AmberUi.SecondarySoft,
                style = EllenType.Kicker,
                modifier = Modifier.weight(1f)
            )
            AmberTag(text = "ejConsistent", color = AmberUi.Silver)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (version.isNotBlank()) "Ellen Joe Launcher · versi $version" else "Ellen Joe Launcher",
            color = AmberUi.Text,
            style = NuxType.BodyStrong,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AboutToolTile(
                icon = Icons.Outlined.Refresh,
                title = "Pembaruan",
                status = updateStatusShort(updateState),
                onClick = {
                    if (updateShowsPrompt(updateState)) {
                        UpdateManager.openPrompt()
                    } else {
                        UpdateManager.checkNow(context)
                    }
                },
                modifier = Modifier.weight(1f)
            )
            AboutToolTile(
                icon = Icons.Outlined.BugReport,
                title = "Log launcher",
                status = if (preparingLog) "Menyiapkan..." else "Bagikan",
                onClick = {
                    if (!preparingLog) {
                        preparingLog = true
                        scope.launch {
                            val report = withContext(Dispatchers.IO) {
                                GameLogArchive.saveLauncherReport(context)
                            }
                            preparingLog = false
                            if (report != null) {
                                CrashUtils.shareLogFile(
                                    context,
                                    report,
                                    Tr.t("Log launcher Ellen Joe Launcher"),
                                    Tr.t("Bagikan log launcher")
                                )
                            } else {
                                Toast.makeText(context, "Gagal menyiapkan log launcher.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AboutToolTile(
                icon = Icons.Outlined.Description,
                title = "GPL-3.0",
                status = "Teks lisensi",
                onClick = { onOpen(GPL_URL) },
                modifier = Modifier.weight(1f)
            )
            AboutToolTile(
                icon = Icons.Outlined.OpenInBrowser,
                title = "NOTICE.md",
                status = "Kredit & lisensi",
                onClick = { onOpen(noticeUrl) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Satu pintasan kecil di [AboutAppTools]: ikon, judul, dan status satu baris. */
@Composable
private fun AboutToolTile(
    icon: ImageVector,
    title: String,
    status: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { EditorialCutShape(corner = 14.dp, chamfer = 14.dp, cutCorner = 0) }
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(AmberUi.SurfaceRaised, shape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmberUi.SecondarySoft,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AmberUi.Text,
                style = NuxType.Label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                color = AmberUi.TextDim,
                style = NuxType.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Status pembaruan yang sangat pendek untuk petak kecil di Tentang. */
private fun updateStatusShort(state: UpdateState): String = when (state) {
    is UpdateState.Idle -> "Periksa versi"
    is UpdateState.Checking -> "Memeriksa..."
    is UpdateState.UpToDate -> "Versi terbaru"
    is UpdateState.NoApk -> "APK belum tersedia"
    is UpdateState.Failed -> "Gagal diperiksa"
    is UpdateState.Available -> "Versi ${state.update.versionName}"
    is UpdateState.Downloading -> "Mengunduh..."
    is UpdateState.ReadyToInstall -> "Siap dipasang"
    is UpdateState.NeedsInstallPermission -> "Butuh izin"
    is UpdateState.Installing -> "Memasang..."
    is UpdateState.ActionFailed -> "Gagal"
}

/** True bila petak pembaruan sebaiknya membuka pop-up yang sudah ada, bukan memeriksa ulang. */
private fun updateShowsPrompt(state: UpdateState): Boolean = when (state) {
    is UpdateState.Available,
    is UpdateState.Downloading,
    is UpdateState.ReadyToInstall,
    is UpdateState.NeedsInstallPermission,
    is UpdateState.Installing,
    is UpdateState.ActionFailed -> true
    else -> false
}

@Composable
private fun AboutContent(
    tab: Int,
    onOpen: (String) -> Unit
) {
    // Dua kolom hanya bila lebar isi cukup untuk dua kartu yang nyaman dibaca
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 520.dp) 2 else 1
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tab) {
                0 -> OverviewTab(onOpen, columns)
                1 -> WhatsNewTab()
                2 -> LibrariesTab(onOpen, columns)
                else -> LicenseTab(onOpen)
            }
        }
    }
}

@Composable
private fun OverviewTab(onOpen: (String) -> Unit, columns: Int) {
    AboutTitle(
        title = "Giới thiệu Ellen Joe Launcher",
        subtitle = "Launcher Minecraft Java cho Android, gọn nhẹ và tùy biến mạnh mẽ.",
        trailing = { SocialLinks(onOpen) }
    )
    AboutNotice(
        title = "Unofficial Modified Version",
        body = "Ellen Joe Launcher là launcher độc lập được tùy biến từ AmberLauncher, NUX Launcher, Zalith Launcher 2 và PojavLauncher. Ứng dụng này không phải ứng dụng chính thức của AmberLauncher, Zalith Launcher Team, NUX Launcher hay Mojang Studios.",
        highlight = true
    )
    Column {
        AmberPageLabel("Proyek dan hak cipta")
        CardGrid(items = PROJECTS, columns = columns) { project, cardModifier ->
            ProjectCard(project, onOpen, cardModifier)
        }
    }
    AboutNotice(
        title = "Penafian Minecraft",
        body = "Bukan produk resmi Minecraft. Tidak disetujui oleh atau terkait dengan Mojang Studios atau Microsoft. Minecraft adalah merek dagang milik Mojang AB / Microsoft Corporation. Seluruh aset game diunduh langsung dari server distribusi resmi Mojang.",
        highlight = false
    )
}

@Composable
private fun WhatsNewTab() {
    val context = LocalContext.current
    val notes = remember(context) { WhatsNewStore.bundled(context) }
    AboutTitle(
        title = "Yang baru",
        subtitle = if (notes != null && notes.version.isNotBlank()) "Perubahan di versi ${notes.version}." else "Catatan perubahan versi ini."
    )
    AmberPanel {
        if (notes != null) {
            // Isi panel ini ikut tergulir bersama halaman Tentang, jadi daftar yang panjang tidak terpotong
            WhatsNewList(notes = notes, textColor = AmberUi.TextDim, headingColor = AmberUi.AccentSoft)
        } else {
            Text(
                text = "Belum ada catatan perubahan untuk versi ini.",
                color = AmberUi.TextDim,
                style = NuxType.Body
            )
        }
    }
}

@Composable
private fun LibrariesTab(onOpen: (String) -> Unit, columns: Int) {
    AboutTitle(
        title = "Pustaka open source",
        subtitle = "Ketuk untuk membuka halaman proyeknya."
    )
    CardGrid(items = LIBRARIES, columns = columns) { lib, cardModifier ->
        LibraryCard(lib, onOpen, cardModifier)
    }
}

@Composable
private fun LicenseTab(onOpen: (String) -> Unit) {
    AboutTitle(
        title = "GNU GPL-3.0",
        subtitle = "Giấy phép áp dụng cho Ellen Joe Launcher."
    )
    AmberPanel {
        Text(
            text = "Proyek ini dilisensikan di bawah ketentuan GNU General Public License versi 3.0.",
            color = AmberUi.TextDim,
            style = NuxType.Body
        )
    }
    Column {
        AmberPageLabel("Empat kebebasan perangkat lunak bebas")
        AmberPanel {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Numbered(1, "Kebebasan untuk menjalankan program untuk keperluan apa pun.")
                Numbered(2, "Kebebasan untuk mempelajari cara kerja program dan menyesuaikannya dengan kebutuhan Anda.")
                Numbered(3, "Kebebasan untuk mendistribusikan kembali salinan untuk membantu sesama.")
                Numbered(4, "Kebebasan untuk menyempurnakan program dan merilis penyempurnaan tersebut kepada publik.")
            }
        }
    }
    Column {
        AmberPageLabel("Ketentuan tambahan (GPLv3 Pasal 7)")
        AmberPanel {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Bullet("Modifikasi tidak boleh menyalahgunakan nama dagang 'ZalithLauncher' atau 'ZL'.")
                Bullet("Modifikasi wajib menampilkan keterangan bahwa ini adalah 'Unofficial Modified Version'.")
                Bullet("Hak cipta penulis asli (Copyright \u00A9 MovTery & PojavLauncherTeam) tidak boleh dihapus.")
            }
        }
    }
    AmberActionButton(
        text = "Baca teks lisensi lengkap",
        onClick = { onOpen(GPL_URL) },
        icon = Icons.Outlined.OpenInBrowser,
        filled = false,
        modifier = Modifier.fillMaxWidth()
    )
}

// ---------------------------------------------------------------------------------------------
// Bagian kecil
// ---------------------------------------------------------------------------------------------

/**
 * Menyusun kartu satu kolom, atau dua kolom dengan tinggi sama per baris. [cell] menerima
 * modifier yang harus dipasang di kartunya (lebar/tinggi sudah diatur di sini).
 */
@Composable
private fun <T> CardGrid(
    items: List<T>,
    columns: Int,
    cell: @Composable (T, Modifier) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (columns <= 1) {
            items.forEach { item -> cell(item, Modifier.fillMaxWidth()) }
        } else {
            items.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        cell(item, Modifier.weight(1f).fillMaxHeight())
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Kartu merek: logo, nama, versi, dan keterangan versi modifikasi tidak resmi. */
@Composable
private fun BrandCard(version: String) {
    EllenEditorialPanel(
        accent = AmberUi.BrandAmber,
        cutCorner = 0,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val logoShape = NuxSizes.ShapeSmall
            Image(
                painter = painterResource(id = R.drawable.nux_icon),
                contentDescription = "Ellen Joe Launcher",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(46.dp)
                    .clip(logoShape)
                    .border(1.dp, NuxGradients.edge(AmberUi.AccentEdge), logoShape)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ELLEN JOE LAUNCHER",
                    color = AmberUi.SecondarySoft,
                    style = EllenType.Kicker,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Ellen Joe Launcher",
                    color = AmberUi.Text,
                    style = NuxType.Title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (version.isNotBlank()) {
                    Text(
                        text = "Versi $version",
                        color = AmberUi.TextDim,
                        style = NuxType.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        // Thông báo versi modifikasi tidak resmi (dulu tampil di Home, kini cukup di sini).
        // Deretannya bisa digeser supaya label panjang tidak terpotong di layar sempit.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AmberTag(
                text = "UNOFFICIAL MODIFIED VERSION",
                color = AmberUi.Warning
            )
            AmberTag(
                text = "GPL-3.0",
                color = AmberUi.Silver
            )
        }
    }
}

/** Judul halaman; [trailing] (bila ada) tampil di ujung kanan, sejajar dengan judul dan keterangannya. */
@Composable
private fun AboutTitle(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = AmberUi.Text,
                style = NuxType.Headline,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = AmberUi.TextDim,
                style = NuxType.Label
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailing()
        }
    }
}

/**
 * Ikon komunitas (Discord dan TikTok) di sebelah judul. Mengetuknya membuka tautan di peramban. Ikon
 * yang tautannya dikosongkan di [AppLinks] tidak ditampilkan. Tanpa animasi dan tanpa blur.
 */
@Composable
private fun SocialLinks(onOpen: (String) -> Unit) {
    val discord = AppLinks.DISCORD_URL.trim()
    val tiktok = AppLinks.TIKTOK_URL.trim()
    if (discord.isEmpty() && tiktok.isEmpty()) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (discord.isNotEmpty()) {
            SocialButton(com.israadev.nuxlauncher.R.drawable.ic_social_discord, "Discord") { onOpen(discord) }
        }
        if (tiktok.isNotEmpty()) {
            SocialButton(com.israadev.nuxlauncher.R.drawable.ic_social_tiktok, "TikTok") { onOpen(tiktok) }
        }
    }
}

@Composable
private fun SocialButton(iconRes: Int, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(AmberUi.SurfaceHigh, CircleShape)
            .border(1.dp, NuxGradients.edge(AmberUi.OutlineStrong), CircleShape)
            .amberTap(onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = AmberUi.Text,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Kartu pemberitahuan. [highlight] = isian crimson (penting), selain itu permukaan editorial. */
@Composable
private fun AboutNotice(title: String, body: String, highlight: Boolean) {
    val shape = remember {
        EditorialCutShape(corner = 20.dp, chamfer = 24.dp, cutCorner = if (highlight) 0 else 2)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (highlight) {
                    Modifier
                        .background(AmberUi.BrandAmber.copy(alpha = 0.22f), shape)
                        .drawBehind { drawRect(NuxGradients.Sheen) }
                        .border(1.dp, NuxGradients.edge(AmberUi.BrandAmberSoft), shape)
                } else {
                    Modifier
                        .background(AmberUi.Surface, shape)
                        .then(
                            if (AmberUi.outlineOn) {
                                Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), shape)
                            } else {
                                Modifier
                            }
                        )
                }
            )
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (highlight) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = AmberUi.AccentSoft,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = title,
                color = if (highlight) AmberUi.AccentSoft else AmberUi.Text,
                style = NuxType.BodyStrong
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            color = AmberUi.TextDim,
            style = NuxType.Label
        )
    }
}

/** Kartu editorial yang bisa diketuk (membuka halaman proyek). */
@Composable
private fun AboutCard(
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = remember { EditorialCutShape(corner = 18.dp, chamfer = 16.dp, cutCorner = 0) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(AmberUi.Surface, shape)
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), shape)
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
            .padding(14.dp),
        content = content
    )
}

@Composable
private fun ProjectCard(project: AboutProject, onOpen: (String) -> Unit, modifier: Modifier) {
    AboutCard(onClick = { onOpen(project.url) }, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = project.title,
                color = AmberUi.Text,
                style = NuxType.BodyStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.OpenInBrowser,
                contentDescription = null,
                tint = AmberUi.TextDim,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = project.copyright,
            color = AmberUi.TextFaint,
            style = NuxType.Caption
        )
        Text(
            text = project.license,
            color = AmberUi.TextFaint,
            style = NuxType.Caption
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = project.description,
            color = AmberUi.TextDim,
            style = NuxType.Label
        )
    }
}

@Composable
private fun LibraryCard(lib: OpenSourceLibrary, onOpen: (String) -> Unit, modifier: Modifier) {
    AboutCard(onClick = { onOpen(lib.url) }, modifier = modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = lib.name,
                color = AmberUi.Text,
                style = NuxType.BodyStrong,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            AmberTag(lib.license.removeSuffix(" License"))
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = lib.copyright,
            color = AmberUi.TextFaint,
            style = NuxType.Caption
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = lib.role,
            color = AmberUi.TextDim,
            style = NuxType.Label
        )
    }
}

@Composable
private fun Numbered(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(AmberUi.Accent.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString(),
                color = AmberUi.Text,
                style = NuxType.Caption,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            color = AmberUi.TextDim,
            style = NuxType.Label,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun Bullet(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp, start = 8.dp)
                .size(6.dp)
                .background(AmberUi.AccentSoft, CircleShape)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = text,
            color = AmberUi.TextDim,
            style = NuxType.Label,
            modifier = Modifier.weight(1f)
        )
    }
}
