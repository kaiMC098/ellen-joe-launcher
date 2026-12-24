package com.israadev.nuxlauncher.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.israadev.nuxlauncher.core.assistant.AssistantConfig
import com.israadev.nuxlauncher.core.assistant.AssistantErrorKind
import com.israadev.nuxlauncher.core.assistant.AssistantKey
import com.israadev.nuxlauncher.core.assistant.AssistantPerfSuggester
import com.israadev.nuxlauncher.core.assistant.AssistantPrompt
import com.israadev.nuxlauncher.core.assistant.AssistantPrompts
import com.israadev.nuxlauncher.core.assistant.AssistantProviderType
import com.israadev.nuxlauncher.core.assistant.AssistantProviders
import com.israadev.nuxlauncher.core.assistant.AssistantResult
import com.israadev.nuxlauncher.core.assistant.AssistantService
import com.israadev.nuxlauncher.core.assistant.DeviceSpecs
import com.israadev.nuxlauncher.core.assistant.PerfSuggestion
import com.israadev.nuxlauncher.core.assistant.RendererOption
import com.israadev.nuxlauncher.core.crash.CrashAdvisor
import com.israadev.nuxlauncher.core.crash.CrashManager
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.mods.SmartModPacks
import com.israadev.nuxlauncher.core.mods.supportsMcVersion
import com.israadev.nuxlauncher.core.renderer.NuxRendererRegistry
import com.israadev.nuxlauncher.core.security.AssistantKeyVault
import com.israadev.nuxlauncher.core.settings.SettingsManager
import com.israadev.nuxlauncher.core.utils.NuxVersionUtils
import android.os.SystemClock
import com.israadev.nuxlauncher.core.assistant2d.AssistantAction
import com.israadev.nuxlauncher.core.assistant2d.AssistantActionKind
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleController
import com.israadev.nuxlauncher.core.assistant2d.AssistantIdleMood
import com.israadev.nuxlauncher.core.assistant2d.AssistantOutfitPersistence
import com.israadev.nuxlauncher.core.assistant2d.AssistantSpeechLines
import com.israadev.nuxlauncher.core.assistant2d.AssistantState
import com.israadev.nuxlauncher.core.assistant2d.AssistantVfxPolicy
import com.israadev.nuxlauncher.core.assistant2d.SharedPreferencesAssistantStore
import com.israadev.nuxlauncher.ui.assistant2d.AssistantCharacterPanel
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberField
import com.israadev.nuxlauncher.ui.components.SettingChip
import com.israadev.nuxlauncher.ui.components.SettingSwitchRow
import com.israadev.nuxlauncher.ui.components.rememberIsResumed
import com.israadev.nuxlauncher.ui.components.rememberPowerSaveMode
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenGlassLevel
import com.israadev.nuxlauncher.ui.theme.EllenGlassUi
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// =============================================================================
// ASISTEN AI (opsional, bawaan mati)
//   Tidak ada model AI di APK: layar ini menghubungkan launcher ke API awan pilihan
//   pengguna dengan kunci API miliknya sendiri (SecretStore/Android Keystore).
//   Semua fitur hanya memberi saran; tidak ada yang mengubah pengaturan otomatis.
// =============================================================================

/** Satu pesan hasil (berhasil/galat) yang ditampilkan di atas isi. */
private data class AssistantNotice(
    val title: String,
    val message: String,
    val kind: AssistantErrorKind? = null
)

/** Jawaban AI yang sedang ditampilkan. */
private data class AssistantAnswer(val title: String, val text: String)

@Composable
fun AssistantScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    // Titik masuk cepat dari panel Tentang: fitur yang langsung dipilih dan isi panduan awal.
    // [sessionKey] berubah tiap lembar dibuka supaya pilihan lama tidak dipulihkan.
    initialFeature: Int = 0,
    initialGuidance: String = "",
    sessionKey: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by SettingsManager.settings.collectAsState()
    val selectedInstance by InstanceManager.selectedInstance.collectAsState()

    val provider = AssistantProviderType.fromId(settings.assistantProvider)
    val enabled = settings.assistantEnabled

    // Kunci API: dibaca dari Keystore di thread latar, tidak pernah ditampilkan utuh.
    var savedKeyMask by remember { mutableStateOf("") }
    var keyChecked by remember { mutableStateOf(false) }
    var keyVersion by remember { mutableIntStateOf(0) }
    var keyEditing by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf("") }
    var keyBusy by remember { mutableStateOf(false) }
    LaunchedEffect(keyVersion) {
        val stored = withContext(Dispatchers.IO) { AssistantKeyVault.read() }
        savedKeyMask = AssistantKey.mask(stored)
        keyChecked = true
    }
    val hasKey = savedKeyMask.isNotEmpty()

    // Pilihan fitur dan isi panduan dipulihkan saat layar diputar, tetapi direset tiap lembar
    // dibuka dari titik masuk yang berbeda (sessionKey).
    var feature by rememberSaveable(sessionKey) {
        mutableIntStateOf(initialFeature.coerceIn(0, 2))
    }
    var crashInput by rememberSaveable { mutableStateOf("") }
    var guidanceInput by rememberSaveable(sessionKey) { mutableStateOf(initialGuidance) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<AssistantNotice?>(null) }
    var answer by remember { mutableStateOf<AssistantAnswer?>(null) }
    var testResult by remember { mutableStateOf<AssistantNotice?>(null) }

    fun updateSettings(transform: (com.israadev.nuxlauncher.core.models.LauncherSettings) -> com.israadev.nuxlauncher.core.models.LauncherSettings) {
        SettingsManager.updateSettings(context, transform(SettingsManager.settings.value))
    }

    fun currentConfig(): AssistantConfig = AssistantConfig(
        provider = AssistantProviderType.fromId(SettingsManager.settings.value.assistantProvider),
        baseUrl = SettingsManager.settings.value.assistantBaseUrl,
        model = SettingsManager.settings.value.assistantModel
    )

    // ------------------------------------------------------------------ data HP
    val totalRamMb = remember { SettingsManager.getTotalDeviceMemoryMb(context) }
    val cpuCores = remember { SettingsManager.getCpuCoreCount() }
    val screenMinSidePx = remember {
        val m = context.resources.displayMetrics
        minOf(m.widthPixels, m.heightPixels)
    }
    val adreno = remember { NuxVersionUtils.isAdrenoGPU() }
    val mcVersion = selectedInstance?.mcVersion.orEmpty()
    val loader = selectedInstance?.loader.orEmpty()
    val currentSettings = settings
    val specs = remember(
        totalRamMb, cpuCores, screenMinSidePx, adreno, mcVersion,
        currentSettings.ramMb, currentSettings.resolutionRatio, currentSettings.fpsCap, currentSettings.selectedRenderer
    ) {
        DeviceSpecs(
            totalRamMb = totalRamMb,
            cpuCores = cpuCores,
            screenMinSidePx = screenMinSidePx,
            androidSdk = Build.VERSION.SDK_INT,
            gpuVendor = if (adreno) "Adreno" else "",
            mcVersion = mcVersion,
            currentRamMb = currentSettings.ramMb,
            currentResolutionRatio = currentSettings.resolutionRatio,
            currentFpsCap = currentSettings.fpsCap,
            currentRendererId = currentSettings.selectedRenderer
        )
    }
    val rendererOptions = remember(mcVersion) {
        NuxRendererRegistry.availableRenderers
            .filter { mcVersion.isBlank() || NuxRendererRegistry.isSupportedForVersion(it, mcVersion) }
            .map {
                RendererOption(
                    id = it.id,
                    displayName = it.displayName,
                    summary = it.summary,
                    requiresVulkan = it.requiresVulkan,
                    adrenoRecommended = it.isAdrenoRecommended,
                    maliRecommended = it.isMaliRecommended
                )
            }
    }
    val modIdeas = remember(loader, mcVersion) {
        SmartModPacks.catalog
            .filter { it.category == SmartModPacks.Category.FIX_LAG }
            .filter { loader.isBlank() || it.supportedLoaders.contains(loader.lowercase()) }
            .filter {
                mcVersion.isBlank() || it.supportedMcVersions.isEmpty() ||
                    it.supportedMcVersions.any { r -> supportsMcVersion(r, mcVersion) }
            }
            .map { it.name to it.summary }
    }
    val perfSuggestions = remember(specs, rendererOptions, modIdeas) {
        AssistantPerfSuggester.suggest(specs, rendererOptions, modIdeas).take(6)
    }
    val deviceLine = remember {
        "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, RAM ${totalRamMb / 1024} GB, ${cpuCores} inti"
    }

    fun startRequest(title: String, prompt: AssistantPrompt) {
        if (busy) return
        if (!SettingsManager.settings.value.assistantEnabled) {
            notice = AssistantNotice("Asisten masih mati", "Nyalakan asisten dulu di kartu atas.", AssistantErrorKind.NOT_CONFIGURED)
            return
        }
        if (!hasKey) {
            notice = AssistantNotice("Kunci API belum ada", "Simpan kunci API milikmu di kartu penyedia.", AssistantErrorKind.NOT_CONFIGURED)
            return
        }
        notice = null
        answer = null
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { AssistantService.ask(currentConfig(), prompt) }
            busy = false
            when (result) {
                is AssistantResult.Success -> answer = AssistantAnswer(title, result.text)
                is AssistantResult.Failure -> notice = noticeFor(result)
            }
        }
    }

    fun sendCrash() {
        if (crashInput.isBlank()) {
            notice = AssistantNotice("Log masih kosong", "Tempel log crash atau tekan \"Pakai crash terakhir\".", AssistantErrorKind.NOT_CONFIGURED)
            return
        }
        startRequest("Penjelasan crash", AssistantPrompts.explainCrash(crashInput, deviceLine))
    }

    fun sendPerformance() {
        if (perfSuggestions.isEmpty()) {
            notice = AssistantNotice("Belum ada saran", "Perangkat ini sudah memakai nilai yang disarankan.", null)
            return
        }
        startRequest("Saran performa", AssistantPrompts.tunePerformance(specs, perfSuggestions))
    }

    fun sendGuidance() {
        val question = guidanceInput.trim()
        if (question.isEmpty()) {
            notice = AssistantNotice("Pertanyaan masih kosong", "Tulis pertanyaanmu dulu.", AssistantErrorKind.NOT_CONFIGURED)
            return
        }
        startRequest("Panduan launcher", AssistantPrompts.usageGuidance(question))
    }

    // Blok yang sama dipakai tata letak lebar (dua kolom) dan sempit (satu kolom), jadi isinya
    // hanya ditulis sekali.
    val enableBlock: @Composable () -> Unit = {
        EnableCard(enabled = enabled, onToggle = { on -> updateSettings { it.copy(assistantEnabled = on) } })
    }
    val providerBlock: @Composable () -> Unit = {
        ProviderCard(
            provider = provider,
            enabled = enabled,
            baseUrl = settings.assistantBaseUrl,
            model = settings.assistantModel,
            savedKeyMask = savedKeyMask,
            keyChecked = keyChecked,
            keyEditing = keyEditing,
            keyDraft = keyDraft,
            keyBusy = keyBusy,
            hasKey = hasKey,
            testResult = testResult,
            busy = busy,
            onProviderChange = { p -> updateSettings { it.copy(assistantProvider = p.id) } },
            onBaseUrlChange = { v -> updateSettings { it.copy(assistantBaseUrl = v) } },
            onModelChange = { v -> updateSettings { it.copy(assistantModel = v) } },
            onKeyDraftChange = { keyDraft = it },
            onStartKeyEdit = {
                keyEditing = true
                keyDraft = ""
            },
            onCancelKeyEdit = {
                keyEditing = false
                keyDraft = ""
            },
            onSaveKey = {
                keyBusy = true
                scope.launch {
                    val clean = AssistantKey.sanitize(keyDraft)
                    val ok = withContext(Dispatchers.IO) {
                        if (clean.isEmpty()) false else AssistantKeyVault.write(clean)
                    }
                    keyBusy = false
                    if (ok) {
                        keyDraft = ""
                        keyEditing = false
                        savedKeyMask = AssistantKey.mask(clean)
                        keyVersion++
                        testResult = AssistantNotice(
                            "Kunci tersimpan",
                            "Kunci disimpan terenkripsi di HP (Android Keystore)."
                        )
                    } else {
                        testResult = AssistantNotice(
                            "Kunci tidak tersimpan",
                            "Android Keystore menolak. Coba lagi atau isi kunci yang valid.",
                            AssistantErrorKind.NOT_CONFIGURED
                        )
                    }
                }
            },
            onRemoveKey = {
                keyBusy = true
                scope.launch {
                    withContext(Dispatchers.IO) { AssistantKeyVault.remove() }
                    keyBusy = false
                    keyEditing = false
                    keyDraft = ""
                    savedKeyMask = ""
                    keyVersion++
                    testResult = AssistantNotice("Kunci dihapus", "Tidak ada kunci asisten yang tersimpan.")
                }
            },
            onTest = test@{
                if (busy) return@test
                testResult = null
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        AssistantService.testConnection(currentConfig())
                    }
                    busy = false
                    testResult = when (result) {
                        is AssistantResult.Success -> AssistantNotice(
                            "Sambungan berhasil",
                            "Kunci dan model diterima penyedia."
                        )
                        is AssistantResult.Failure -> noticeFor(result)
                    }
                }
            }
        )
    }
    val privacyBlock: @Composable () -> Unit = { PrivacyCard() }
    val featureBlock: @Composable () -> Unit = {
        FeatureCard(
            feature = feature,
            onFeatureChange = { feature = it },
            enabled = enabled,
            hasKey = hasKey,
            busy = busy,
            crashInput = crashInput,
            onCrashChange = { crashInput = it },
            onUseLastCrash = {
                scope.launch {
                    val info = withContext(Dispatchers.IO) { CrashManager.readSavedCrash(context) }
                    if (info == null) {
                        notice = AssistantNotice(
                            "Belum ada crash tersimpan",
                            "Crash terakhir tidak ditemukan. Tempel log-nya sendiri.",
                            AssistantErrorKind.NOT_CONFIGURED
                        )
                    } else {
                        crashInput = withContext(Dispatchers.IO) { readCrashText(info) }
                        notice = null
                    }
                }
            },
            onSendCrash = ::sendCrash,
            perfSuggestions = perfSuggestions,
            deviceSummary = deviceLine,
            onSendPerformance = ::sendPerformance,
            guidanceInput = guidanceInput,
            onGuidanceChange = { guidanceInput = it },
            onSendGuidance = ::sendGuidance
        )
    }
    val answerBlock: @Composable () -> Unit = {
        answer?.let { a ->
            AnswerCard(
                answer = a,
                onCopy = { copyToClipboard(context, a.text, "Jawaban asisten") },
                onDismiss = { answer = null }
            )
        }
    }

    // Model 2D Ellen langsung sinkron ke status permintaan AI yang sesungguhnya.
    val resumed = rememberIsResumed()
    val systemPowerSave = rememberPowerSaveMode()
    val powerSave = systemPowerSave || settings.powerSaverMode
    val animationsOn = resumed && settings.uiAnimations
    val glassOff = EllenGlassUi.effective == EllenGlassLevel.OFF
    val vfxEnabled = AssistantVfxPolicy.enabled(glassOff, animationsOn)
    val densityScale = AssistantVfxPolicy.densityScale(powerSave)
    val outfitStore = remember(context) {
        AssistantOutfitPersistence(SharedPreferencesAssistantStore(context))
    }
    var ellenOutfit by remember(outfitStore) { mutableStateOf(outfitStore.load()) }
    val ellenIdle = remember { AssistantIdleController(startMs = SystemClock.elapsedRealtime()) }
    var ellenMood by remember { mutableStateOf<AssistantIdleMood?>(null) }
    var ellenIdleBubble by remember { mutableStateOf<String?>(null) }
    var ellenSpeaking by remember { mutableStateOf(false) }
    var ellenSpeech by remember { mutableStateOf<String?>(null) }
    var ellenSpeakToken by remember { mutableIntStateOf(0) }

    val ellenState = when {
        busy -> AssistantState.THINKING
        ellenSpeaking -> AssistantState.SPEAKING
        answer != null -> AssistantState.SPEAKING
        notice?.kind != null -> AssistantState.ALERT
        enabled && hasKey -> AssistantState.READY
        else -> AssistantState.IDLE
    }
    val ellenShownSpeech = when {
        busy -> "Sedang berpikir..."
        ellenSpeaking -> ellenSpeech
        answer != null -> "Jawaban siap! Cek kartu di bawah."
        notice?.kind != null -> notice?.title
        ellenMood != null -> ellenIdleBubble
        else -> null
    }
    LaunchedEffect(ellenState) { ellenIdle.onState(ellenState, SystemClock.elapsedRealtime()) }
    LaunchedEffect(animationsOn, ellenState) {
        if (!animationsOn) return@LaunchedEffect
        while (true) {
            delay(500)
            val next = ellenIdle.tick(SystemClock.elapsedRealtime())
            if (next != ellenMood) ellenMood = next
            if (ellenIdle.bubble != ellenIdleBubble) ellenIdleBubble = ellenIdle.bubble
        }
    }
    LaunchedEffect(ellenSpeakToken) {
        if (ellenSpeakToken == 0) return@LaunchedEffect
        delay(2600)
        ellenSpeaking = false
        ellenSpeech = null
    }
    val companionBlock: @Composable () -> Unit = {
        AssistantCharacterPanel(
            state = ellenState,
            outfit = ellenOutfit,
            mood = ellenMood,
            speech = ellenShownSpeech,
            active = animationsOn,
            voiceEnabled = false,
            vfxEnabled = vfxEnabled,
            densityScale = densityScale,
            stageHeight = 228.dp,
            showExpressionPreview = true,
            onInteract = {
                val now = SystemClock.elapsedRealtime()
                ellenIdle.onAction(AssistantAction(AssistantActionKind.TAP, now), now)
                ellenMood = null
                ellenIdleBubble = null
                ellenSpeaking = true
                ellenSpeech = AssistantSpeechLines.greeting()
                ellenSpeakToken++
            },
            onOutfitSelected = { selected ->
                ellenOutfit = selected
                outfitStore.save(selected)
                val now = SystemClock.elapsedRealtime()
                ellenIdle.onAction(AssistantAction(AssistantActionKind.OUTFIT_SELECTED, now, selected), now)
                ellenMood = null
                ellenIdleBubble = null
                ellenSpeaking = true
                ellenSpeech = AssistantSpeechLines.outfit(selected)
                ellenSpeakToken++
            },
            onAlertLog = { feature = 0 },
            onAlertSuggestion = { feature = 1 }
        )
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            // ------------------------------------------------------------- header
            EllenToolHeader(
                icon = Icons.Outlined.SmartToy,
                title = "Asisten AI",
                subtitle = "Opsional \u00b7 bawaan mati",
                backDescription = "Kembali ke Pengaturan",
                onBack = onNavigateBack,
                trailing = { AssistantStatusChip(enabled = enabled, hasKey = hasKey) }
            )

            Spacer(Modifier.height(12.dp))

            notice?.let { n ->
                ToolBanner(
                    icon = if (n.kind == AssistantErrorKind.OFFLINE) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline,
                    title = n.title,
                    message = n.message,
                    accent = if (n.kind == null) AmberUi.AccentSoft else AmberUi.Danger,
                    onDismiss = { notice = null }
                )
                Spacer(Modifier.height(10.dp))
            }
            if (busy) {
                ToolBusy("Menunggu jawaban penyedia...")
                Spacer(Modifier.height(10.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            companionBlock()
                            Spacer(Modifier.height(12.dp))
                            enableBlock()
                            Spacer(Modifier.height(12.dp))
                            providerBlock()
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            privacyBlock()
                            Spacer(Modifier.height(12.dp))
                            featureBlock()
                            if (answer != null) {
                                Spacer(Modifier.height(12.dp))
                                answerBlock()
                            }
                        }
                    }
                } else {
                    companionBlock()
                    Spacer(Modifier.height(12.dp))
                    enableBlock()
                    Spacer(Modifier.height(12.dp))
                    providerBlock()
                    Spacer(Modifier.height(12.dp))
                    privacyBlock()
                    Spacer(Modifier.height(12.dp))
                    featureBlock()
                    if (answer != null) {
                        Spacer(Modifier.height(12.dp))
                        answerBlock()
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** Ringkasan kecil: mati, aktif (kunci belum ada), atau siap (kunci tersimpan). */
@Composable
private fun AssistantStatusChip(enabled: Boolean, hasKey: Boolean) {
    val (label, tone) = when {
        !enabled -> "Mati" to AmberUi.Silver
        !hasKey -> "Aktif" to AmberUi.Warning
        else -> "Siap" to AmberUi.SecondarySoft
    }
    EllenStatusChip(label = label, tone = tone)
}

/** Kartu saklar utama. Bawaan mati; tidak ada yang berjalan sebelum dinyalakan. */
@Composable
private fun EnableCard(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    AmberSectionLabel("Asisten")
    EllenEditorialPanel {
        SettingSwitchRow(
            title = "Aktifkan asisten AI",
            desc = if (enabled) {
                "Asisten siap. Tidak ada data yang dikirim kecuali saat kamu menekan Kirim."
            } else {
                "Bawaan mati. Tanpa asisten, tidak ada permintaan jaringan yang dibuat."
            },
            checked = enabled,
            onCheckedChange = onToggle
        )
    }
}

/** Penyedia, model, base URL, dan kunci API (disamarkan). */
@Composable
private fun ProviderCard(
    provider: AssistantProviderType,
    enabled: Boolean,
    baseUrl: String,
    model: String,
    savedKeyMask: String,
    keyChecked: Boolean,
    keyEditing: Boolean,
    keyDraft: String,
    keyBusy: Boolean,
    hasKey: Boolean,
    testResult: AssistantNotice?,
    busy: Boolean,
    onProviderChange: (AssistantProviderType) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onKeyDraftChange: (String) -> Unit,
    onStartKeyEdit: () -> Unit,
    onCancelKeyEdit: () -> Unit,
    onSaveKey: () -> Unit,
    onRemoveKey: () -> Unit,
    onTest: () -> Unit
) {
    AmberSectionLabel("Penyedia")
    EllenEditorialPanel {
        Column(modifier = Modifier.padding(vertical = 10.dp)) {
            Text(
                "Penyedia AI",
                color = AmberUi.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            // Bisa digeser: nama penyedia tidak terpotong di layar sempit.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistantProviderType.entries.forEach { p ->
                    SettingChip(text = p.label, selected = provider == p, onClick = { onProviderChange(p) })
                }
            }
            Spacer(Modifier.height(12.dp))
            if (provider == AssistantProviderType.OPENAI_COMPATIBLE) {
                Text("Base URL", color = AmberUi.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                AmberField(
                    value = baseUrl,
                    onValueChange = onBaseUrlChange,
                    placeholder = "https://api.openai.com/v1",
                    keyboardType = KeyboardType.Uri
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "HTTPS untuk server mana pun; HTTP hanya untuk server lokal 127.0.0.1/localhost.",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                "Nama model (kosong = bawaan)",
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            AmberField(
                value = model,
                onValueChange = onModelChange,
                placeholder = AssistantProviders.defaultModel(provider)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Kunci API",
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            when {
                !keyChecked -> ToolBusy("Membaca kunci tersimpan...")
                keyEditing || !hasKey -> {
                    AmberField(
                        value = keyDraft,
                        onValueChange = onKeyDraftChange,
                        placeholder = "Tempel kunci API di sini",
                        password = true,
                        icon = Icons.Outlined.Key
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        AssistantKey.hintFor(provider) + " Kunci disimpan terenkripsi dan tidak pernah ditampilkan utuh.",
                        color = AmberUi.TextDim,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AmberButton(
                            text = if (keyBusy) "Menyimpan..." else "Simpan kunci",
                            onClick = onSaveKey,
                            enabled = !keyBusy && keyDraft.isNotBlank(),
                            style = AmberButtonStyle.Primary,
                            modifier = Modifier.weight(1f)
                        )
                        if (hasKey) {
                            AmberButton(
                                text = "Batal",
                                onClick = onCancelKeyEdit,
                                enabled = !keyBusy,
                                style = AmberButtonStyle.Ghost,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(EditorialCutShape(corner = 14.dp, chamfer = 18.dp, cutCorner = 2))
                            .background(AmberUi.Surface)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = AmberUi.AccentSoft,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = savedKeyMask,
                            color = AmberUi.Text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        ToolIconButton(
                            icon = Icons.Outlined.Edit,
                            description = "Ganti kunci",
                            onClick = onStartKeyEdit
                        )
                        Spacer(Modifier.width(6.dp))
                        ToolIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            description = "Hapus kunci",
                            tint = AmberUi.Danger,
                            enabled = !keyBusy,
                            onClick = onRemoveKey
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            AmberButton(
                text = if (busy) "Menguji..." else "Uji sambungan",
                onClick = onTest,
                enabled = enabled && hasKey && !busy && !keyBusy,
                style = AmberButtonStyle.Ghost,
                icon = "chev_right",
                modifier = Modifier.fillMaxWidth()
            )
            testResult?.let { t ->
                Spacer(Modifier.height(8.dp))
                ToolBanner(
                    icon = if (t.kind == null) Icons.Outlined.CheckCircleOutline else Icons.Outlined.ErrorOutline,
                    title = t.title,
                    message = t.message,
                    accent = if (t.kind == null) AmberUi.AccentSoft else AmberUi.Danger,
                    onDismiss = null
                )
            }
        }
    }
}

/** Pernyataan privasi: hanya dikirim saat pengguna menekan Kirim. */
@Composable
private fun PrivacyCard() {
    AmberSectionLabel("Privasi")
    EllenEditorialPanel {
        Row(modifier = Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Outlined.PrivacyTip,
                contentDescription = null,
                tint = AmberUi.AccentSoft,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Kamu yang menentukan kapan data dikirim", color = AmberUi.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Teks hanya dikirim ke penyedia yang kamu pilih saat kamu menekan tombol Kirim. " +
                        "Tidak ada pengiriman otomatis. Sebelum dikirim, teks dibersihkan: token, email, " +
                        "path berkas, dan kunci API disamarkan. Kunci API disimpan terenkripsi di HP dan " +
                        "hanya dipakai sebagai header permintaan ke penyedia; ia tidak masuk ke log, " +
                        "Crash Analyzer, pesan galat, atau cadangan pengaturan.",
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

/** Tiga fitur saran (read-only): crash, performa, panduan. */
@Composable
private fun FeatureCard(
    feature: Int,
    onFeatureChange: (Int) -> Unit,
    enabled: Boolean,
    hasKey: Boolean,
    busy: Boolean,
    crashInput: String,
    onCrashChange: (String) -> Unit,
    onUseLastCrash: () -> Unit,
    onSendCrash: () -> Unit,
    perfSuggestions: List<PerfSuggestion>,
    deviceSummary: String,
    onSendPerformance: () -> Unit,
    guidanceInput: String,
    onGuidanceChange: (String) -> Unit,
    onSendGuidance: () -> Unit
) {
    AmberSectionLabel("Fitur")
    EllenEditorialPanel {
        Column(modifier = Modifier.padding(vertical = 10.dp)) {
            // Bisa digeser: tiga label fitur tetap utuh di layar sempit.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Jelaskan crash", "Saran performa", "Panduan").forEachIndexed { index, label ->
                    SettingChip(text = label, selected = feature == index, onClick = { onFeatureChange(index) })
                }
            }
            Spacer(Modifier.height(12.dp))
            if (!enabled || !hasKey) {
                Text(
                    text = if (!enabled) {
                        "Nyalakan asisten dan simpan kunci API untuk memakai fitur AI. Saran performa lokal tetap bisa dilihat."
                    } else {
                        "Simpan kunci API dulu untuk memakai fitur AI. Saran performa lokal tetap bisa dilihat."
                    },
                    color = AmberUi.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Spacer(Modifier.height(10.dp))
            }
            when (feature) {
                0 -> CrashFeature(
                    crashInput = crashInput,
                    onCrashChange = onCrashChange,
                    onUseLastCrash = onUseLastCrash,
                    onSend = onSendCrash,
                    sendEnabled = enabled && hasKey && !busy && crashInput.isNotBlank()
                )
                1 -> PerformanceFeature(
                    deviceSummary = deviceSummary,
                    suggestions = perfSuggestions,
                    onSend = onSendPerformance,
                    sendEnabled = enabled && hasKey && !busy && perfSuggestions.isNotEmpty()
                )
                else -> GuidanceFeature(
                    input = guidanceInput,
                    onInputChange = onGuidanceChange,
                    onSend = onSendGuidance,
                    sendEnabled = enabled && hasKey && !busy && guidanceInput.isNotBlank()
                )
            }
        }
    }
}

@Composable
private fun CrashFeature(
    crashInput: String,
    onCrashChange: (String) -> Unit,
    onUseLastCrash: () -> Unit,
    onSend: () -> Unit,
    sendEnabled: Boolean
) {
    Text("Log crash", color = AmberUi.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Text(
        "Tempel log di sini. Sebelum dikirim, log dibersihkan otomatis (token, email, path, kunci).",
        color = AmberUi.TextDim,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    )
    Spacer(Modifier.height(8.dp))
    AssistantTextBox(
        value = crashInput,
        onValueChange = onCrashChange,
        placeholder = "Tempel isi log crash atau tekan \"Pakai crash terakhir\"...",
        minHeight = 150.dp
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AmberButton(
            text = "Pakai crash terakhir",
            onClick = onUseLastCrash,
            style = AmberButtonStyle.Ghost,
            modifier = Modifier.weight(1f)
        )
        AmberButton(
            text = "Kirim",
            onClick = onSend,
            enabled = sendEnabled,
            icon = "chev_right",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PerformanceFeature(
    deviceSummary: String,
    suggestions: List<PerfSuggestion>,
    onSend: () -> Unit,
    sendEnabled: Boolean
) {
    Text("Perangkat ini", color = AmberUi.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    Text(deviceSummary, color = AmberUi.TextDim, fontSize = 12.sp, lineHeight = 17.sp)
    Spacer(Modifier.height(10.dp))
    if (suggestions.isEmpty()) {
        Text(
            "Pengaturan sekarang sudah sesuai untuk HP ini. Tidak ada yang perlu diubah.",
            color = AmberUi.AccentSoft,
            fontSize = 12.5.sp
        )
    } else {
        suggestions.forEach { s ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (s.topic) {
                        com.israadev.nuxlauncher.core.assistant.PerfTopic.RAM -> Icons.Outlined.Memory
                        com.israadev.nuxlauncher.core.assistant.PerfTopic.FPS -> Icons.Outlined.Speed
                        com.israadev.nuxlauncher.core.assistant.PerfTopic.MOD -> Icons.Outlined.AutoAwesome
                        else -> Icons.Outlined.CheckCircleOutline
                    },
                    contentDescription = null,
                    tint = AmberUi.AccentSoft,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(s.title, color = AmberUi.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(s.detail, color = AmberUi.TextDim, fontSize = 11.5.sp, lineHeight = 15.sp)
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    AmberButton(
        text = "Minta penjelasan AI",
        onClick = onSend,
        enabled = sendEnabled,
        style = AmberButtonStyle.Ghost,
        icon = "chev_right",
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun GuidanceFeature(
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    sendEnabled: Boolean
) {
    Text("Tanya cara memakai launcher", color = AmberUi.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    AssistantTextBox(
        value = input,
        onValueChange = onInputChange,
        placeholder = "Contoh: bagaimana cara memasang mod lewat file .jar?",
        minHeight = 90.dp
    )
    Spacer(Modifier.height(8.dp))
    AmberButton(
        text = "Kirim",
        onClick = onSend,
        enabled = sendEnabled,
        icon = "chev_right",
        modifier = Modifier.fillMaxWidth()
    )
}

/** Kotak teks multi-baris berkaca (AmberField hanya satu baris). */
@Composable
private fun AssistantTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    minHeight: androidx.compose.ui.unit.Dp
) {
    val shape = remember { EditorialCutShape(corner = 16.dp, chamfer = 20.dp, cutCorner = 1) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(shape)
            .background(AmberUi.Surface, shape)
            .then(
                if (AmberUi.outlineOn) {
                    Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), shape)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = AmberUi.TextDim, fontSize = 13.sp, lineHeight = 18.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(color = AmberUi.Text, fontSize = 13.sp, lineHeight = 18.sp),
            cursorBrush = SolidColor(AmberUi.AccentSoft),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Hasil AI: teks bisa dibaca utuh, disalin, atau ditutup. */
@Composable
private fun AnswerCard(answer: AssistantAnswer, onCopy: () -> Unit, onDismiss: () -> Unit) {
    EllenEditorialPanel {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = AmberUi.AccentSoft,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = answer.title,
                    color = AmberUi.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ToolIconButton(
                    icon = Icons.Outlined.ContentCopy,
                    description = "Salin jawaban",
                    onClick = onCopy
                )
                Spacer(Modifier.width(6.dp))
                ToolIconButton(
                    icon = Icons.Outlined.ErrorOutline,
                    description = "Tutup jawaban",
                    onClick = onDismiss
                )
            }
            Spacer(Modifier.height(8.dp))
            SelectionContainer {
                Text(text = answer.text, color = AmberUi.Text, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

/** Membaca log crash tersimpan (berkas penuh bila ada, selain itu potongan dari catatan crash). */
private fun readCrashText(info: com.israadev.nuxlauncher.core.crash.GameCrashInfo): String {
    val fromFile = try {
        val path = info.fullLogPath
        if (path.isNotBlank()) {
            val file = File(path)
            if (file.isFile) file.readText().takeLast(200_000) else ""
        } else {
            ""
        }
    } catch (_: Throwable) {
        ""
    }
    val base = fromFile.ifBlank { info.logSnippet }
    val header = buildString {
        appendLine("Instance: ${info.instanceName} (${info.mcVersion}, ${info.loader})")
        appendLine("Status keluar: ${CrashAdvisor.describeExit(info)}")
        val source = CrashAdvisor.sourceOf(info).name
        appendLine("Dugaan sumber: $source")
        if (!info.exitReason.isNullOrBlank()) appendLine("Android mencatat: ${info.exitReason}")
        if (info.installedMods.isNotEmpty()) appendLine("Mod: ${info.installedMods.joinToString(", ")}")
        appendLine()
        append(base)
    }
    return header
}

/** Pesan galat yang jelas per jenis, tanpa pernah memuat kunci API. */
private fun noticeFor(failure: AssistantResult.Failure): AssistantNotice {
    val title = when (failure.kind) {
        AssistantErrorKind.INVALID_KEY -> "Kunci API tidak valid"
        AssistantErrorKind.RATE_LIMIT -> "Batas permintaan"
        AssistantErrorKind.OFFLINE -> "Tidak ada koneksi"
        AssistantErrorKind.SERVER -> "Server bermasalah"
        AssistantErrorKind.BAD_RESPONSE -> "Jawaban tidak terbaca"
        AssistantErrorKind.NOT_CONFIGURED -> "Belum siap"
    }
    return AssistantNotice(title, failure.message, failure.kind)
}

/** Menyalin teks ke papan klip. */
private fun copyToClipboard(context: Context, text: String, label: String) {
    if (text.isBlank()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
}
