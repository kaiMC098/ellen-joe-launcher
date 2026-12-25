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
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberField
import com.israadev.nuxlauncher.ui.components.SettingChip
import com.israadev.nuxlauncher.ui.components.SettingSwitchRow
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxGradients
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

    LaunchedEffect(selectedTab) {
        feature = when (selectedTab) { 1 -> 0; 0 -> 2; else -> feature }
    }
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
    // Tab UI: 0=Trò chuyện, 1=Log crash, 2=Cài đặt AI
    var selectedTab by rememberSaveable(sessionKey) {
        mutableIntStateOf(
            when (initialFeature.coerceIn(0, 2)) {
                0 -> 1 // crash guidance entry
                2 -> 0 // guidance/chat entry
                else -> 0
            }
        )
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
            notice = AssistantNotice("Kunci API belum ada", "Lưu khóa API milikmu di kartu penyedia.", AssistantErrorKind.NOT_CONFIGURED)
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
            notice = AssistantNotice("Log còn trống", "Dán nội dung log crash hoặc bấm \"Dùng bản crash gần nhất\".", AssistantErrorKind.NOT_CONFIGURED)
            return
        }
        startRequest("Giải thích crash", AssistantPrompts.explainCrash(crashInput, deviceLine))
    }

    fun sendPerformance() {
        if (perfSuggestions.isEmpty()) {
            notice = AssistantNotice("Chưa có gợi ý", "Thiết bị này đã dùng các giá trị được khuyến nghị.", null)
            return
        }
        startRequest("Gợi ý hiệu năng", AssistantPrompts.tunePerformance(specs, perfSuggestions))
    }

    fun sendGuidance() {
        val question = guidanceInput.trim()
        if (question.isEmpty()) {
            notice = AssistantNotice("Câu hỏi còn trống", "Hãy nhập câu hỏi trước.", AssistantErrorKind.NOT_CONFIGURED)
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
                            "Chưa có crash đã lưu",
                            "Không tìm thấy crash gần nhất. Hãy tự dán log.",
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
                subtitle = "Tùy chọn · mặc định tắt",
                backDescription = "Quay lại",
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
                ToolBusy("Đang chờ phản hồi từ nhà cung cấp...")
                Spacer(Modifier.height(10.dp))
            }

            // Tabs: Trò chuyện | Log crash | Cài đặt AI
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Trò chuyện", "Log crash", "Cài đặt AI").forEachIndexed { index, label ->
                    SettingChip(
                        text = label,
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            feature = when (index) { 1 -> 0; 0 -> 2; else -> feature }
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                when (selectedTab) {
                    2 -> {
                        // Cài đặt AI (gọn, không chồng lấn)
                        enableBlock()
                        Spacer(Modifier.height(12.dp))
                        providerBlock()
                        Spacer(Modifier.height(12.dp))
                        privacyBlock()
                    }
                    1 -> {
                        // Log crash
                        featureBlock()
                        if (answer != null) {
                            Spacer(Modifier.height(12.dp))
                            answerBlock()
                        }
                    }
                    else -> {
                        // Trò chuyện / hướng dẫn nhanh
                        EllenEditorialPanel {
                            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                                Text("Chat với Ellen AI", color = AmberUi.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Hỏi nhanh về cài đặt, mod, lỗi hoặc tối ưu. Trợ lý chỉ trả lời khi bạn bấm Gửi.",
                                    color = AmberUi.TextDim, fontSize = 12.sp, lineHeight = 17.sp
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Vì sao game crash?", "Tối ưu FPS cho máy yếu", "Mod nào gây xung đột?").forEach { s ->
                                        SettingChip(text = s, selected = guidanceInput == s, onClick = { guidanceInput = s })
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        featureBlock()
                        if (answer != null) {
                            Spacer(Modifier.height(12.dp))
                            answerBlock()
                        }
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
    AmberSectionLabel("Trợ lý")
    EllenEditorialPanel {
        SettingSwitchRow(
            title = "Bật trợ lý AI",
            desc = if (enabled) {
                "Trợ lý đã sẵn sàng. Không có dữ liệu nào được gửi trừ khi bạn bấm Gửi."
            } else {
                "Mặc định tắt. Khi chưa bật, không có yêu cầu mạng nào được tạo."
            },
            checked = enabled,
            onCheckedChange = onToggle
        )
    }
}

/** Nhà cung cấp, model, base URL và khóa API (được ẩn). */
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
    AmberSectionLabel("Nhà cung cấp")
    EllenEditorialPanel {
        Column(modifier = Modifier.padding(vertical = 10.dp)) {
            Text(
                "Nhà cung cấp AI",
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
                    "HTTPS cho máy chủ bất kỳ; HTTP chỉ dùng cho máy chủ cục bộ 127.0.0.1/localhost.",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Spacer(Modifier.height(12.dp))
            }
            Text(
                "Tên model (để trống = mặc định)",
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
                "Khóa API",
                color = AmberUi.TextDim,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            when {
                !keyChecked -> ToolBusy("Đang đọc khóa đã lưu...")
                keyEditing || !hasKey -> {
                    AmberField(
                        value = keyDraft,
                        onValueChange = onKeyDraftChange,
                        placeholder = "Dán khóa API vào đây",
                        password = true,
                        icon = Icons.Outlined.Key
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        AssistantKey.hintFor(provider) + " Khóa được lưu mã hóa và không bao giờ hiển thị đầy đủ.",
                        color = AmberUi.TextDim,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AmberButton(
                            text = if (keyBusy) "Đang lưu..." else "Lưu khóa",
                            onClick = onSaveKey,
                            enabled = !keyBusy && keyDraft.isNotBlank(),
                            style = AmberButtonStyle.Primary,
                            modifier = Modifier.weight(1f)
                        )
                        if (hasKey) {
                            AmberButton(
                                text = "Hủy",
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
                            description = "Đổi khóa",
                            onClick = onStartKeyEdit
                        )
                        Spacer(Modifier.width(6.dp))
                        ToolIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            description = "Xóa khóa",
                            tint = AmberUi.Danger,
                            enabled = !keyBusy,
                            onClick = onRemoveKey
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            AmberButton(
                text = if (busy) "Đang kiểm tra..." else "Kiểm tra kết nối",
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

/** Quyền riêng tư: chỉ gửi khi người dùng bấm Gửi. */
@Composable
private fun PrivacyCard() {
    AmberSectionLabel("Quyền riêng tư")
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
                Text("Bạn quyết định khi nào dữ liệu được gửi", color = AmberUi.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Văn bản chỉ được gửi đến nhà cung cấp bạn chọn khi bạn bấm Gửi. " +
                        "Không có gửi tự động. Trước khi gửi, văn bản được làm sạch: token, email, " +
                        "đường dẫn tệp và khóa API sẽ được che. Khóa API được lưu mã hóa trên máy và " +
                        "chỉ dùng làm header gửi đến nhà cung cấp; không vào log, " +
                        "Crash Analyzer, thông báo lỗi hay bản sao lưu cài đặt.",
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
    AmberSectionLabel("Tính năng")
    EllenEditorialPanel {
        Column(modifier = Modifier.padding(vertical = 10.dp)) {
            // Bisa digeser: tiga label fitur tetap utuh di layar sempit.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Giải thích crash", "Gợi ý hiệu năng", "Hướng dẫn").forEachIndexed { index, label ->
                    SettingChip(text = label, selected = feature == index, onClick = { onFeatureChange(index) })
                }
            }
            Spacer(Modifier.height(12.dp))
            if (!enabled || !hasKey) {
                Text(
                    text = if (!enabled) {
                        "Bật trợ lý và lưu khóa API để dùng tính năng AI. Gợi ý hiệu năng cục bộ vẫn xem được."
                    } else {
                        "Hãy lưu khóa API trước để dùng tính năng AI. Gợi ý hiệu năng cục bộ vẫn xem được."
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
        "Dán log vào đây. Trước khi gửi, log sẽ tự được làm sạch (token, email, đường dẫn, khóa).",
        color = AmberUi.TextDim,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    )
    Spacer(Modifier.height(8.dp))
    AssistantTextBox(
        value = crashInput,
        onValueChange = onCrashChange,
        placeholder = "Dán nội dung log crash hoặc bấm \"Dùng bản crash gần nhất\"...",
        minHeight = 150.dp
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AmberButton(
            text = "Dùng crash gần nhất",
            onClick = onUseLastCrash,
            style = AmberButtonStyle.Ghost,
            modifier = Modifier.weight(1f)
        )
        AmberButton(
            text = "Gửi",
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
        text = "Gửi",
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
        AssistantErrorKind.INVALID_KEY -> "Khóa API không hợp lệ"
        AssistantErrorKind.RATE_LIMIT -> "Bị giới hạn yêu cầu"
        AssistantErrorKind.OFFLINE -> "Không có kết nối"
        AssistantErrorKind.SERVER -> "Máy chủ gặp sự cố"
        AssistantErrorKind.BAD_RESPONSE -> "Không đọc được phản hồi"
        AssistantErrorKind.NOT_CONFIGURED -> "Chưa sẵn sàng"
    }
    return AssistantNotice(title, failure.message, failure.kind)
}

/** Menyalin teks ke papan klip. */
private fun copyToClipboard(context: Context, text: String, label: String) {
    if (text.isBlank()) return
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Đã sao chép", Toast.LENGTH_SHORT).show()
}
