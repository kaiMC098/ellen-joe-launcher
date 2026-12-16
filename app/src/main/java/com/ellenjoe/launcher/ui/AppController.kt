package com.ellenjoe.launcher.ui

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.ContentItem
import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.DownloadEngine
import com.ellenjoe.launcher.data.DownloadTask
import com.ellenjoe.launcher.data.ModrinthClient
import com.ellenjoe.launcher.data.MojangClient
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.PlayerProfileStore
import com.ellenjoe.launcher.data.ServerItem
import com.ellenjoe.launcher.data.SettingsStore
import com.ellenjoe.launcher.data.engine.ZalithGameEngine
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.ellenjoe.launcher.data.engine.ensureZalithMainProcessInit
import com.ellenjoe.launcher.data.engine.toStoredMicrosoftSnapshot
import com.ellenjoe.launcher.data.decodePlayerProfiles
import com.ellenjoe.launcher.data.encodePlayerProfiles
import com.ellenjoe.launcher.data.formatBytes
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.database.AppDatabase
import com.movtery.zalithlauncher.game.account.AccountType
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.LoginError
import com.movtery.zalithlauncher.game.account.LoginFailureReason
import com.movtery.zalithlauncher.game.account.LoginStage
import com.movtery.zalithlauncher.game.account.microsoft.AsyncStatus
import com.movtery.zalithlauncher.game.account.microsoft.AuthType
import com.movtery.zalithlauncher.game.account.microsoft.fetchDeviceCodeResponse
import com.movtery.zalithlauncher.game.account.microsoft.getTokenResponse
import com.movtery.zalithlauncher.game.account.microsoft.microsoftAuthAsync
import com.movtery.zalithlauncher.game.account.toLoginError
import com.movtery.zalithlauncher.path.PathManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

/** Các bước của luồng đăng nhập Microsoft device-code ở màn Tài khoản (Phase 6). */
enum class MicrosoftLoginPhase {
    IDLE,
    FETCHING_CODE,
    WAITING_APPROVAL,
    AUTHENTICATING,
    SUCCESS,
    FAILED,
    CANCELLED
}

/**
 * Trạng thái đăng nhập Microsoft để AccountScreen hiển thị từng bước.
 * Chỉ chứa mã thiết bị (userCode) để người dùng nhập duyệt — không chứa
 * access/refresh token ở bất kỳ trường nào.
 */
data class MicrosoftLoginState(
    val phase: MicrosoftLoginPhase = MicrosoftLoginPhase.IDLE,
    val userCode: String = "",
    val verificationUrl: String = "",
    val expiresInSeconds: Int = 0,
    val message: String = "",
    val username: String = "",
    val profileId: String = ""
)

/** Ảnh chụp cấu hình máy thật để màn hình tự gợi ý RAM/renderer phù hợp. */
data class DeviceSnapshot(
    val model: String,
    val androidVersion: String,
    val abi: String,
    val totalRamText: String,
    val availRamText: String,
    val freeStorageText: String,
    val totalRamGB: Double
)

/**
 * Bộ điều khiển trung tâm của bản 0.2: giữ trạng thái cài đặt, danh sách tải và
 * điều phối mạng/file. Giai đoạn sau sẽ tách Repository/ViewModel khi engine game
 * (JRE + LWJGL) được tích hợp, nhưng giao diện không phải đổi.
 */
class AppController(private val context: Context) {

    /** Lõi game Zalith (GPL-3.0) nối qua interface này (xem docs/ZALITH_INTEGRATION.md mục 4.3). */
    val gameEngine: com.ellenjoe.launcher.data.engine.GameEngine =
        com.ellenjoe.launcher.data.engine.ZalithGameEngine(context)

    private val store = SettingsStore(context)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var settings by mutableStateOf(store.load())
        private set

    val downloads = mutableStateListOf<DownloadTask>()
    private val jobs = mutableMapOf<String, Job>()

    val servers = mutableStateListOf<ServerItem>()

    val profiles = mutableStateListOf<PlayerProfile>()
    var selectedProfileName by mutableStateOf("")
    val selectedProfile: PlayerProfile?
        get() = profiles.firstOrNull { it.name == selectedProfileName } ?: profiles.firstOrNull()

    var contentItems = mutableStateListOf<ContentItem>()
    var contentLoading by mutableStateOf(false)
    var contentError by mutableStateOf("")

    val logLines = mutableStateListOf<String>()

    // ---------- Đăng nhập Microsoft device-code (Phase 6) ----------
    var microsoftLoginState by mutableStateOf(MicrosoftLoginState())
        private set

    /** Hồ sơ Microsoft đã lưu trong Room của Zalith (null = chưa liên kết). */
    var microsoftAccount by mutableStateOf<ZalithMappings.StoredMicrosoftAccount?>(null)
        private set

    private var microsoftLoginJob: Job? = null

    init {
        AppFileManager.ensureAll(context)
        loadServers()
        loadProfiles()
        readLogTail()
        if (settings.microsoftClientId.isNotBlank()) {
            BuildKeys.OAUTH_CLIENT_ID = settings.microsoftClientId.trim()
        }
        loadStoredMicrosoftAccount()
        log("Ellen Joe Launcher 0.4.0 khởi động • Android ${Build.VERSION.RELEASE}")
        log("Renderer đã chọn: ${settings.renderer} • RAM ${settings.ramGB}GB • Phiên bản ${settings.selectedVersion}")
    }

    fun toast(msg: String) {
        // Toast bắt buộc hiện trên main thread; các tiến trình tải chạy ở Dispatchers.IO.
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            try {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            } catch (_: Exception) { }
        }
    }

    fun updateSettings(block: AppSettings.() -> Unit) {
        val copy = settings.copy(keyMap = LinkedHashMap(settings.keyMap))
        copy.block()
        settings = copy
        store.save(copy)
    }

    // ---------- Đăng nhập Microsoft bằng device-code (Phase 6) ----------

    /**
     * Đọc tài khoản Microsoft đã lưu trong Room của Zalith ở tiến trình
     * chính — chỉ cần đúng tập khởi tạo của ZLApplication gốc (GlobalContext
     * + PathManager + TLSSecurity + Logger + AccountsManager.initialize qua
     * ensureZalithMainProcessInit ở ZalithGameEngine), không cần ZLApplication đầy đủ.
     * Lỗi đọc chỉ ghi log tên lỗi, UI giữ trạng thái "chưa liên kết".
     */
    private fun loadStoredMicrosoftAccount() {
        scope.launch(Dispatchers.IO) {
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                val all = AppDatabase.getInstance(context.applicationContext)
                    .accountDao().getAllAccounts()
                microsoftAccount = ZalithMappings.pickStoredMicrosoftAccount(
                    all.filter { it.accountType == AccountType.MICROSOFT.tag }
                        .map { it.toStoredMicrosoftSnapshot() }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Chưa đọc được tài khoản Microsoft đã lưu: ${e.javaClass.simpleName}")
            }
        }
    }

    /**
     * Bắt đầu luồng đăng nhập Microsoft **device-code** của Zalith đã chép:
     * xin mã thiết bị -> người dùng nhập mã duyệt trên trang Microsoft ->
     * polling token đúng interval/expires của device code -> chuỗi
     * XBL/XSTS/Minecraft -> lưu hồ sơ vào Room. Chạy trên IO trong scope
     * của controller; huỷ bằng [cancelMicrosoftLogin] hoặc khi rời màn
     * Tài khoản (AccountScreen huỷ qua DisposableEffect).
     *
     * Client ID của người dùng (ô ở màn Tài khoản, lưu settings) được đặt
     * vào BuildKeys.OAUTH_CLIENT_ID (shim `var`) trước khi gọi authenticator
     * — không có client secret nào trong app.
     */
    fun startMicrosoftLogin(clientIdRaw: String) {
        val clientId = clientIdRaw.trim()
        updateSettings { microsoftClientId = clientId }
        if (clientId.isBlank()) {
            microsoftLoginState = MicrosoftLoginState(
                phase = MicrosoftLoginPhase.FAILED,
                message = "Chưa có Client ID nên chưa đăng nhập được. Hãy tạo app registration trên Azure " +
                    "(loại tài khoản Consumers, bật public client/device-code flows, KHÔNG cần client secret), " +
                    "rồi dán Client ID vào ô trên và bấm Đăng nhập lại."
            )
            log("Đăng nhập Microsoft: thiếu Client ID")
            return
        }
        microsoftLoginJob?.cancel()
        microsoftLoginJob = scope.launch(Dispatchers.IO) {
            var deviceCodeFetched = false
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                BuildKeys.OAUTH_CLIENT_ID = clientId
                microsoftLoginState = MicrosoftLoginState(
                    phase = MicrosoftLoginPhase.FETCHING_CODE,
                    message = "Đang xin mã thiết bị từ Microsoft…"
                )
                log("Bắt đầu đăng nhập Microsoft (device-code)")
                val deviceCode = fetchDeviceCodeResponse(coroutineContext)
                deviceCodeFetched = true
                microsoftLoginState = MicrosoftLoginState(
                    phase = MicrosoftLoginPhase.WAITING_APPROVAL,
                    userCode = deviceCode.userCode,
                    verificationUrl = deviceCode.verificationUrl,
                    expiresInSeconds = deviceCode.expiresIn,
                    message = "Nhập mã trên trang Microsoft để duyệt đăng nhập. " +
                        "Mã hết hạn sau khoảng ${deviceCode.expiresIn / 60} phút nếu chưa duyệt."
                )
                // Polling đúng interval/expires_in của device code nằm trong
                // getTokenResponse của Zalith; checkCancelled luôn false vì
                // người dùng ở lại trong app (huỷ qua job cancellation).
                val token = getTokenResponse(deviceCode, coroutineContext) { false }
                microsoftLoginState = MicrosoftLoginState(
                    phase = MicrosoftLoginPhase.AUTHENTICATING,
                    message = "Đã duyệt. Đang đổi token Xbox Live → XSTS → Minecraft…"
                )
                val account = microsoftAuthAsync(
                    AuthType.Access,
                    token.refreshToken,
                    token.accessToken
                ) { status ->
                    microsoftLoginState = MicrosoftLoginState(
                        phase = MicrosoftLoginPhase.AUTHENTICATING,
                        message = when (status) {
                            AsyncStatus.GETTING_ACCESS_TOKEN -> "Đang lấy access token Microsoft…"
                            AsyncStatus.GETTING_XBL_TOKEN -> "Đang xác thực với Xbox Live…"
                            AsyncStatus.GETTING_XSTS_TOKEN -> "Đang xác thực với Xbox Security Token (XSTS)…"
                            AsyncStatus.AUTHENTICATE_MINECRAFT -> "Đang đăng nhập Minecraft Services…"
                            AsyncStatus.VERIFY_GAME_OWNERSHIP -> "Đang kiểm tra quyền sở hữu Minecraft…"
                            AsyncStatus.GETTING_PLAYER_PROFILE -> "Đang lấy hồ sơ Minecraft (tên + UUID)…"
                        }
                    )
                }
                // Tải skin/cape về thư mục account của Zalith như luồng gốc;
                // hỏng ở bước trang trí này không được chặn đăng nhập.
                runCatching { account.downloadYggdrasil() }.onFailure {
                    if (it !is CancellationException) {
                        log("Chưa tải được skin Microsoft: ${it.javaClass.simpleName}")
                    }
                }
                val saved = persistMicrosoftAccount(account)
                AccountsManager.markSessionValidated(saved)
                microsoftAccount = saved.toStoredMicrosoftSnapshot()
                updateSettings { accountMode = "Microsoft" }
                microsoftLoginState = MicrosoftLoginState(
                    phase = MicrosoftLoginPhase.SUCCESS,
                    username = saved.username,
                    profileId = saved.profileId,
                    message = "Đã đăng nhập Microsoft: ${saved.username}"
                )
                log("Đăng nhập Microsoft thành công: ${saved.username}")
                toast("Đã đăng nhập Microsoft: ${saved.username}")
            } catch (e: CancellationException) {
                microsoftLoginState = MicrosoftLoginState(
                    phase = MicrosoftLoginPhase.CANCELLED,
                    message = "Đã huỷ đăng nhập Microsoft. Bấm Đăng nhập để thử lại."
                )
                log("Huỷ đăng nhập Microsoft")
                throw e
            } catch (e: Throwable) {
                val message = microsoftFailureMessage(e, deviceCodeFetched)
                microsoftLoginState = MicrosoftLoginState(
                    phase = MicrosoftLoginPhase.FAILED,
                    message = message
                )
                log("Đăng nhập Microsoft thất bại: ${e.javaClass.simpleName}")
                toast("Đăng nhập Microsoft thất bại, xem chi tiết ở màn Tài khoản")
            }
        }
    }

    /** Huỷ luồng đăng nhập đang chạy (polling dừng theo job cancellation). */
    fun cancelMicrosoftLogin() {
        val job = microsoftLoginJob ?: return
        if (!job.isActive) return
        job.cancel()
        if (microsoftLoginState.phase in listOf(
                MicrosoftLoginPhase.FETCHING_CODE,
                MicrosoftLoginPhase.WAITING_APPROVAL,
                MicrosoftLoginPhase.AUTHENTICATING
            )
        ) {
            microsoftLoginState = MicrosoftLoginState(
                phase = MicrosoftLoginPhase.CANCELLED,
                message = "Đã huỷ đăng nhập Microsoft. Bấm Đăng nhập để thử lại."
            )
        }
    }

    /**
     * Đăng xuất Microsoft: xoá hồ sơ Microsoft khỏi Room (kèm file
     * skin/cape đã tải) và chuyển game về chế độ Offline. Token không còn
     * ở đâu trong app sau khi xoá; muốn chơi bản quyền lại thì đăng nhập mới.
     */
    fun logoutMicrosoft() {
        microsoftLoginJob?.cancel()
        microsoftLoginJob = null
        scope.launch(Dispatchers.IO) {
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                val dao = AppDatabase.getInstance(context.applicationContext).accountDao()
                val targets = dao.getAllAccounts()
                    .filter { it.accountType == AccountType.MICROSOFT.tag }
                for (acc in targets) {
                    runCatching { dao.deleteAccount(acc) }
                    runCatching { File(PathManager.DIR_ACCOUNT_SKIN, "${acc.uniqueUUID}.png").delete() }
                    runCatching { File(PathManager.DIR_ACCOUNT_CAPE, "${acc.uniqueUUID}.png").delete() }
                }
                runCatching { AccountsManager.reloadAccounts() }
                if (targets.isNotEmpty()) {
                    log("Đã đăng xuất Microsoft (${targets.size} hồ sơ đã xoá)")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Đăng xuất Microsoft lỗi: ${e.javaClass.simpleName}")
            }
            microsoftAccount = null
            microsoftLoginState = MicrosoftLoginState(phase = MicrosoftLoginPhase.IDLE)
            updateSettings { accountMode = "Offline" }
            toast("Đã đăng xuất Microsoft, chuyển về chơi Offline")
        }
    }

    /**
     * Lưu Account Microsoft vào Room qua AccountsManager như Zalith gốc.
     * Chặn trùng hồ sơ theo profileId: nếu Room đã có tài khoản Microsoft
     * cùng profileId (uniqueUUID khác do danh sách trong RAM chưa kịp nạp
     * khi tạo account) thì tái dùng uniqueUUID cũ để không nhân đôi hồ sơ.
     */
    private suspend fun persistMicrosoftAccount(
        account: com.movtery.zalithlauncher.game.account.Account
    ): com.movtery.zalithlauncher.game.account.Account {
        val dao = AppDatabase.getInstance(context.applicationContext).accountDao()
        val existing = runCatching { dao.getAccountByProfileId(account.profileId) }.getOrNull()
        val toSave = if (
            existing != null &&
            existing.accountType == AccountType.MICROSOFT.tag &&
            existing.uniqueUUID != account.uniqueUUID
        ) {
            account.copy(uniqueUUID = existing.uniqueUUID)
        } else {
            account
        }
        runCatching { AccountsManager.suspendSaveAccount(toSave) }.onFailure {
            // Phòng thủ: nếu AccountsManager chưa nạp được thì ghi thẳng DAO.
            runCatching { dao.saveAccount(toSave) }
        }
        return toSave
    }

    /**
     * Dịch lỗi đăng nhập của Zalith thành câu dễ hiểu cho AccountScreen.
     * Chỉ dùng reason/stage/mã lỗi từ server (an toàn để hiển thị) — không
     * bao giờ đưa token hay nguyên văn exception vào UI/log Ellen.
     */
    private fun microsoftFailureMessage(th: Throwable, duringDeviceCodeWait: Boolean): String {
        val error = th.toLoginError()
        return when (error) {
            is LoginError.GameNotOwned ->
                "Tài khoản Microsoft này chưa sở hữu Minecraft Java (bản quyền). " +
                    "Hãy đăng nhập bằng tài khoản đã mua game, hoặc chơi Offline nếu chưa có."
            is LoginError.CredentialsExpired ->
                "Phiên đăng nhập Microsoft đã bị thu hồi/hết hạn và không tự làm mới được. " +
                    "Hãy đăng nhập lại bằng device-code."
            is LoginError.Network -> when (error.kind) {
                LoginError.Network.Kind.TIMEOUT -> if (duringDeviceCodeWait) {
                    "Mã thiết bị đã hết hạn hoặc chờ duyệt quá lâu mà chưa hoàn tất. " +
                        "Bấm Đăng nhập để xin mã mới rồi duyệt ngay trên trang Microsoft."
                } else {
                    "Kết nối tới máy chủ Microsoft/Minecraft quá chậm hoặc bị timeout. " +
                        "Kiểm tra mạng rồi thử lại."
                }
                LoginError.Network.Kind.HOST_NOT_FOUND ->
                    "Không phân giải được địa chỉ máy chủ đăng nhập (DNS/mạng). Kiểm tra kết nối rồi thử lại."
                LoginError.Network.Kind.CONNECTION_FAILED ->
                    "Không kết nối được tới máy chủ đăng nhập. Kiểm tra mạng/Wi-Fi rồi thử lại."
            }
            is LoginError.Api -> {
                val reasonText = when (error.reason) {
                    LoginFailureReason.MICROSOFT_AUTHORIZATION_DECLINED ->
                        "Bạn đã từ chối duyệt đăng nhập trên trang Microsoft. Hãy đăng nhập lại và bấm chấp nhận."
                    LoginFailureReason.MICROSOFT_DEVICE_CODE_EXPIRED ->
                        "Mã thiết bị đã hết hạn. Bấm Đăng nhập để xin mã mới rồi duyệt ngay."
                    LoginFailureReason.MICROSOFT_DEVICE_CODE_INVALID ->
                        "Mã thiết bị không hợp lệ/hết phiên. Bấm Đăng nhập để xin mã mới."
                    LoginFailureReason.MICROSOFT_CREDENTIALS_EXPIRED ->
                        "Phiên đăng nhập Microsoft đã hết hạn. Hãy đăng nhập lại."
                    LoginFailureReason.MINECRAFT_PROFILE_NOT_FOUND ->
                        "Tài khoản chưa có hồ sơ Minecraft (chưa tạo nhân vật). Hãy vào minecraft.net tạo hồ sơ rồi đăng nhập lại."
                    LoginFailureReason.XBOX_PROFILE_MISSING ->
                        "Tài khoản Xbox chưa có hồ sơ Xbox. Hãy hoàn thiện hồ sơ Xbox rồi đăng nhập lại."
                    LoginFailureReason.MINECRAFT_ACCOUNT_SUSPENDED ->
                        "Tài khoản Minecraft đang bị khoá/đình chỉ. Hãy xử lý trên trang tài khoản Mojang/Microsoft."
                    LoginFailureReason.RATE_LIMITED ->
                        "Microsoft đang giới hạn tần suất thử đăng nhập. Chờ vài phút rồi thử lại."
                    LoginFailureReason.XBOX_BANNED ->
                        "Tài khoản Xbox đang bị cấm dùng dịch vụ Xbox Live."
                    LoginFailureReason.XBOX_RESTRICTED ->
                        "Tài khoản Xbox đang bị hạn chế quyền đăng nhập Xbox Live."
                    LoginFailureReason.XBOX_TERMS_NOT_ACCEPTED ->
                        "Cần chấp nhận điều khoản Xbox trước khi đăng nhập Minecraft (xem trang Microsoft)."
                    LoginFailureReason.XBOX_REGION_UNAVAILABLE ->
                        "Dịch vụ Xbox Live không khả dụng ở khu vực của tài khoản."
                    LoginFailureReason.XBOX_ADULT_VERIFICATION_REQUIRED ->
                        "Tài khoản cần xác minh tuổi người lớn trên trang Microsoft trước khi chơi."
                    LoginFailureReason.XBOX_CHILD_ACCOUNT ->
                        "Tài khoản trẻ em cần tài khoản người lớn xác nhận trong gia đình Microsoft."
                    else ->
                        "Máy chủ đăng nhập từ chối ở bước ${microsoftStageText(error.stage)} " +
                            "(HTTP ${error.httpStatus}" +
                            (error.response.code?.takeIf { it.isNotBlank() }?.let { ", mã $it" } ?: "") +
                            "). Kiểm tra lại Client ID/quyền sở hữu game rồi thử lại."
                }
                reasonText
            }
            is LoginError.Local -> error.message.ifBlank {
                "Đăng nhập thất bại (lỗi cục bộ). Hãy thử lại."
            }
            is LoginError.Unexpected ->
                "Đã xảy ra lỗi không mong đợi khi đăng nhập Microsoft " +
                    "(bước ${microsoftStageText(error.stage)}). Hãy thử lại; nếu lặp lại, xem log Zalith."
        }
    }

    private fun microsoftStageText(stage: LoginStage): String = when (stage) {
        LoginStage.MICROSOFT_DEVICE_CODE -> "xin mã thiết bị"
        LoginStage.MICROSOFT_TOKEN -> "chờ duyệt/đổi token Microsoft"
        LoginStage.XBOX_LIVE -> "đăng nhập Xbox Live"
        LoginStage.XBOX_SECURITY_TOKEN -> "đổi token XSTS"
        LoginStage.MINECRAFT_LOGIN -> "đăng nhập Minecraft Services"
        LoginStage.MINECRAFT_ENTITLEMENTS -> "kiểm tra quyền sở hữu game"
        LoginStage.MINECRAFT_PROFILE -> "lấy hồ sơ Minecraft"
        else -> "đăng nhập"
    }

    // ---------- Hồ sơ chơi (Profiles) ----------
    // Encode/decode thuần nằm ở Models.kt (encodePlayerProfiles/decodePlayerProfiles,
    // test JVM được); JSON cũ thiếu loaderVersion đọc thành "" = mới nhất.
    private fun profilesPrefs() =
        context.getSharedPreferences(PlayerProfileStore.PREFS_NAME, Context.MODE_PRIVATE)

    private fun loadProfiles() {
        profiles.clear()
        val raw = profilesPrefs().getString(PlayerProfileStore.KEY_PROFILES_JSON, null)
        profiles.addAll(decodePlayerProfiles(raw))
        if (profiles.isEmpty()) {
            profiles.addAll(
                listOf(
                    PlayerProfile("Hồ sơ Ellen", "1.21.4", "fabric", 2f, "OpenGL ES", "ellen"),
                    PlayerProfile("Nhẹ FPS", "1.20.1", "fabric", 2f, "OpenGL ES", "grass"),
                    PlayerProfile("Sáng Tạo", "1.21.1", "fabric", 3f, "OpenGL ES", "diamond")
                )
            )
            saveProfiles()
        }
        selectedProfileName = profilesPrefs().getString(PlayerProfileStore.KEY_SELECTED_PROFILE, null)
            ?.takeIf { n -> profiles.any { it.name == n } }
            ?: profiles.first().name
    }

    private fun saveProfiles() {
        try {
            profilesPrefs().edit()
                .putString(PlayerProfileStore.KEY_PROFILES_JSON, encodePlayerProfiles(profiles))
                .putString(PlayerProfileStore.KEY_SELECTED_PROFILE, selectedProfileName)
                .apply()
        } catch (_: Exception) { }
    }

    fun selectProfile(profile: PlayerProfile) {
        selectedProfileName = profile.name
        saveProfiles()
        updateSettings {
            selectedVersion = profile.version
            javaRuntime = suggestedJavaRuntime(profile.version)
            ramGB = profile.ramGB
            renderer = profile.renderer
            wallpaperPreset = profile.wallpaperPreset
            hasCustomWallpaper = false
        }
        log("Chọn hồ sơ ${profile.name}: MC ${profile.version} • ${profile.loader}")
    }

    /**
     * [loaderVersion] (Phase 7): phiên bản loader ghim cho hồ sơ mới; để trống
     * (mặc định, giữ tương thích điểm gọi cũ) nghĩa là mỗi lần chơi lấy bản mới
     * nhất tương thích.
     */
    fun createProfile(
        name: String,
        version: String,
        loader: String,
        loaderVersion: String = ""
    ): PlayerProfile {
        val clean = name.trim().ifBlank { "Hồ sơ ${profiles.size + 1}" }
        val pinned = loaderVersion.trim()
        val profile = PlayerProfile(
            name = clean,
            version = version,
            loader = loader.lowercase(),
            ramGB = settings.ramGB,
            renderer = settings.renderer,
            wallpaperPreset = if (settings.hasCustomWallpaper) "ellen" else settings.wallpaperPreset,
            loaderVersion = pinned
        )
        val idx = profiles.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
        if (idx >= 0) profiles[idx] = profile else profiles.add(profile)
        saveProfiles()
        log("Đã tạo hồ sơ $clean (MC $version • $loader${pinned.takeIf { it.isNotEmpty() }?.let { " = $it" } ?: ""})")
        return profile
    }

    /**
     * Phase 9: lưu JVM args + server chơi nhanh sửa trong dialog "Chi tiết"
     * của một hồ sơ (VersionsScreen). Chỉ ghi hai trường này — các trường
     * còn lại (kể cả bản loader ghim Phase 7) giữ nguyên; lưu bền cùng JSON
     * hồ sơ qua [saveProfiles]. Log không ghi nội dung JVM args (có thể chứa
     * tham số nhạy cảm người dùng tự nhập), chỉ ghi đã đặt hay trống.
     */
    fun updateProfileDetail(profile: PlayerProfile, jvmArgs: String, serverAddress: String) {
        val idx = profiles.indexOfFirst { it.name == profile.name }
        if (idx < 0) return
        val updated = profiles[idx].copy(
            jvmArgs = jvmArgs.trim(),
            serverAddress = serverAddress.trim()
        )
        profiles[idx] = updated
        saveProfiles()
        log(
            "Đã lưu chi tiết hồ sơ ${updated.name}: JVM args " +
                (if (updated.jvmArgs.isBlank()) "trống" else "đã đặt") +
                " • server chơi nhanh ${updated.serverAddress.ifBlank { "(vào menu chính)" }}"
        )
    }

    fun deleteProfile(profile: PlayerProfile) {
        if (profiles.size <= 1) {
            toast("Cần giữ ít nhất một hồ sơ")
            return
        }
        val wasSelected = selectedProfileName == profile.name
        profiles.remove(profile)
        if (wasSelected) {
            selectedProfileName = profiles.first().name
        }
        saveProfiles()
        if (wasSelected) selectProfile(profiles.first())
        log("Đã xoá hồ sơ ${profile.name}")
    }

    fun saveCurrentIntoSelectedProfile() {
        val current = selectedProfile ?: return
        val updated = current.copy(
            version = settings.selectedVersion,
            ramGB = settings.ramGB,
            renderer = settings.renderer,
            wallpaperPreset = if (settings.hasCustomWallpaper) current.wallpaperPreset else settings.wallpaperPreset
        )
        val idx = profiles.indexOf(current)
        if (idx >= 0) profiles[idx] = updated
        saveProfiles()
        toast("Đã lưu cấu hình hiện tại vào ${updated.name}")
        log("Lưu cấu hình vào hồ sơ ${updated.name}")
    }

    // ---------- Thông tin máy & tự tối ưu ----------
    fun deviceSnapshot(): DeviceSnapshot {
        val am = context.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val stat = try { StatFs(context.filesDir.path) } catch (_: Exception) { null }
        return DeviceSnapshot(
            model = listOfNotNull(Build.MANUFACTURER, Build.MODEL).distinct().joinToString(" "),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            totalRamText = formatBytes(mi.totalMem),
            availRamText = formatBytes(mi.availMem),
            freeStorageText = formatBytes(stat?.availableBytes ?: 0L),
            totalRamGB = mi.totalMem / 1_073_741_824.0
        )
    }

    fun applyAutoOptimize() {
        val total = deviceSnapshot().totalRamGB
        updateSettings {
            when {
                total <= 4.0 -> {
                    ramGB = 2f; resolutionScale = 70; renderDistance = 6
                    renderer = "OpenGL ES"; fastGraphics = true; fpsLimit = "60 FPS"
                }
                total <= 8.0 -> {
                    ramGB = 3f; resolutionScale = 90; renderDistance = 10
                    renderer = "OpenGL ES"; fastGraphics = false; fpsLimit = "60 FPS"
                }
                else -> {
                    ramGB = 4f; resolutionScale = 100; renderDistance = 12
                    renderer = "Vulkan (Zink)"; fastGraphics = false; fpsLimit = "120 FPS"
                }
            }
            batterySaver = false
        }
        log("Tự tối ưu theo máy ${total.toInt()}GB RAM: RAM ${settings.ramGB}GB • ${settings.renderer}")
        toast("Đã áp cấu hình tối ưu cho máy ${formatRamText(total)}")
    }

    fun applyPerformancePreset(kind: String) {
        val total = deviceSnapshot().totalRamGB
        updateSettings {
            when (kind) {
                "battery" -> {
                    ramGB = 2f; resolutionScale = 60; renderDistance = 5
                    fpsLimit = "30 FPS"; fastGraphics = true
                    renderer = "OpenGL ES"; batterySaver = true
                }
                "performance" -> {
                    ramGB = if (total > 8) 6f else if (total > 4) 3.5f else 2f
                    resolutionScale = 100; renderDistance = if (total > 8) 14 else 10
                    fpsLimit = "120 FPS"; fastGraphics = false
                    renderer = if (total > 8) "Vulkan Native" else "OpenGL ES"
                    batterySaver = false
                }
                else -> { // balanced -> auto theo máy
                    batterySaver = false
                }
            }
        }
        if (kind == "balanced") applyAutoOptimize()
        log("Preset hiệu năng: $kind")
    }

    private fun formatRamText(gb: Double): String =
        if (gb % 1.0 == 0.0) "${gb.toInt()}GB" else String.format("%.1fGB", gb)

    /** Tập tên file đã chuẩn hoá trong một thư mục đích — gọi một lần cho cả một màn hình thay vì mỗi thẻ một lần. */
    fun downloadedFileNames(tab: ContentTab): Set<String> {
        fun norm(s: String) = s.lowercase().replace("_", "").replace("-", "").replace(" ", "").replace(".", "")
        val dir = AppFileManager.dir(context, tab.targetFolder)
        val files = dir.listFiles() ?: return emptySet()
        return files.filter { it.isFile && !it.name.endsWith(".part") }.map { norm(it.name) }.toSet()
    }

    /** Đã tải nội dung này chưa? Quét tên file thật trong thư mục đích (bỏ file .part). */
    fun isDownloaded(item: ContentItem, tab: ContentTab): Boolean {
        fun norm(s: String) = s.lowercase().replace("_", "").replace("-", "").replace(" ", "").replace(".", "")
        val slug = norm(item.slug)
        if (slug.isBlank()) return false
        val dir = AppFileManager.dir(context, tab.targetFolder)
        val files = dir.listFiles() ?: return false
        return files.any { f ->
            f.isFile && !f.name.endsWith(".part") && norm(f.name).contains(slug)
        }
    }

    // ---------- Log ----------
    private fun logFile() = File(AppFileManager.dir(context, "logs"), "app.log")

    fun log(msg: String) {
        val line = "[${java.text.SimpleDateFormat("HH:mm:ss").format(java.util.Date())}] $msg"
        try {
            logFile().appendText(line + "\n")
        } catch (_: Exception) { }
        logLines.add(line)
        if (logLines.size > 120) logLines.removeAt(0)
    }

    fun readLogTail() {
        try {
            val lines = logFile().readLines().takeLast(80)
            logLines.clear()
            logLines.addAll(lines)
        } catch (_: Exception) { }
    }

    // ---------- Nội dung Modrinth ----------
    private var searchSeq = 0

    fun searchContent(tab: ContentTab, query: String, gameVersion: String, sortIndex: String = "relevance") {
        // Mỗi lần tìm mới huỷ lần trước để kết quả không bao giờ lẫn giữa hai tab/bộ lọc.
        val seq = ++searchSeq
        contentLoading = true
        contentError = ""
        lastSearchJob?.cancel()
        lastSearchJob = scope.launch(Dispatchers.IO) {
            try {
                val result = ModrinthClient.search(tab, query, gameVersion, sortIndex)
                if (seq != searchSeq) return@launch
                contentItems.clear()
                if (result.isEmpty()) {
                    contentItems.addAll(fallbackItems(tab))
                    contentError = "Modrinth không có mục nào khớp đúng bộ lọc này. Đang hiển thị mục mẫu phổ biến để bạn tải thử."
                } else {
                    contentItems.addAll(result)
                }
                log("Tìm ${tab.label}: ${result.size} kết quả từ Modrinth")
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (seq == searchSeq) contentLoading = false
                throw e
            } catch (e: Exception) {
                if (seq != searchSeq) return@launch
                contentItems.clear()
                contentItems.addAll(fallbackItems(tab))
                contentError = "Chưa tải được từ Modrinth (${e.message ?: "lỗi mạng"}). Đang hiển thị mục mẫu ngoại tuyến."
                log("Lỗi tìm nội dung: ${e.message}")
            } finally {
                if (seq == searchSeq) contentLoading = false
            }
        }
    }

    private var lastSearchJob: Job? = null

    private fun fallbackItems(tab: ContentTab): List<ContentItem> = when (tab) {
        ContentTab.MOD -> listOf(
            ContentItem("sodium", "Sodium", "Tăng FPS rõ rệt cho Fabric", "mod", 48_000_000, source = "Mẫu ngoại tuyến"),
            ContentItem("iris", "Iris Shaders", "Chạy shader đẹp, bóng đổ", "mod", 31_000_000, source = "Mẫu ngoại tuyến"),
            ContentItem("appleskin", "AppleSkin", "Hiện độ no/đói chính xác", "mod", 19_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.MODPACK -> listOf(
            ContentItem("fabulously-optimized", "Fabulously Optimized", "Modpack tối ưu đồ hoạ nhẹ máy", "modpack", 12_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.WORLD -> listOf(
            ContentItem("terralith", "Terralith", "Datapack tạo thế giới mới lạ", "datapack", 9_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.RESPACK -> listOf(
            ContentItem("faithful-32x", "Faithful 32x", "Nét gốc rõ nét hơn", "resourcepack", 15_000_000, source = "Mẫu ngoại tuyến")
        )
        ContentTab.SHADER -> listOf(
            ContentItem("complementary-reimagined", "Complementary Reimagined", "Shader đẹp, dễ chạy", "shader", 18_000_000, source = "Mẫu ngoại tuyến")
        )
    }

    fun downloadContent(item: ContentItem, tab: ContentTab, gameVersion: String, loader: String) {
        scope.launch(Dispatchers.IO) {
            try {
                toast("Đang tìm bản ${gameVersion.ifBlank { "mới nhất" }} của ${item.title}…")
                val resolved = ModrinthClient.resolveDownload(item, gameVersion, loader)
                val destDir = AppFileManager.dir(context, tab.targetFolder)
                val dest = File(destDir, resolved.fileName)
                if (dest.exists() && dest.length() > 0) {
                    val t = DownloadTask(item.title, "Thư mục /${tab.targetFolder} • ${resolved.fileName}", dest.absolutePath)
                    t.progress = 1f; t.status = "Hoàn tất"
                    downloads.add(0, t)
                    toast("${item.title} đã có sẵn trong máy")
                    log("Đã có sẵn: ${dest.name}")
                    return@launch
                }
                val task = DownloadTask(item.title, "Thư mục /${tab.targetFolder} • ${resolved.fileName}", dest.absolutePath)
                downloads.add(0, task)
                startDownloadJob(task, resolved.url, dest) { file ->
                    verifyDownloadedFile(file, resolved.sha1, item.title)
                }
            } catch (e: Exception) {
                toast("Không tải được ${item.title}: ${e.message}")
                log("Lỗi tải ${item.title}: ${e.message}")
            }
        }
    }

    // ---------- Phiên bản Minecraft (Mojang) ----------
    fun versionJar(versionId: String): File {
        val dir = AppFileManager.dir(context, "versions")
        val sub = File(dir, versionId)
        if (!sub.exists()) sub.mkdirs()
        return File(sub, "$versionId.jar")
    }

    fun isVersionInstalled(versionId: String): Boolean {
        val f = versionJar(versionId)
        return f.exists() && f.length() > 0
    }

    fun downloadVersionJar(versionId: String) {
        if (downloads.any { it.name == "Minecraft $versionId" && it.status == "Đang tải" }) {
            toast("Đang tải Minecraft $versionId rồi")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                toast("Đang lấy link tải Minecraft $versionId từ Mojang…")
                val client = MojangClient.resolveClientJar(versionId)
                val dest = versionJar(versionId)
                // Lưu json mô tả phiên bản cho engine giai đoạn 2 dùng.
                try {
                    val jsonText = MojangClient.fetchText(client.versionJsonUrl)
                    File(dest.parentFile, "$versionId.json").writeText(jsonText)
                } catch (_: Exception) { }
                val task = DownloadTask("Minecraft $versionId", "Phiên bản game chính thức • ${com.ellenjoe.launcher.data.formatBytes(client.size)}", dest.absolutePath)
                downloads.add(0, task)
                startDownloadJob(task, client.url, dest) { file ->
                    verifyDownloadedFile(file, client.sha1, "Minecraft $versionId")
                }
            } catch (e: Exception) {
                toast("Không tải được bản $versionId: ${e.message}")
                log("Lỗi tải phiên bản $versionId: ${e.message}")
            }
        }
    }

    /** Kiểm tra SHA-1 sau tải bằng nhân Rust ejcore (hoặc Kotlin dự phòng). Sai hash thì xoá file hỏng. */
    private fun verifyDownloadedFile(file: File, expectedSha1: String, label: String) {
        if (expectedSha1.isBlank()) {
            log("Bỏ qua kiểm tra SHA-1 cho $label (nguồn không cấp hash)")
            return
        }
        val ok = com.ellenjoe.launcher.data.NativeCore.verifyFile(file, expectedSha1)
        log("Kiểm tra SHA-1 $label bằng ${com.ellenjoe.launcher.data.NativeCore.engineName()}: ${if (ok) "OK" else "KHÔNG KHỚP"}")
        if (!ok) {
            try { file.delete() } catch (_: Exception) { }
            throw IllegalStateException("File $label không đúng SHA-1, đã xoá file hỏng")
        }
    }

    private fun startDownloadJob(
        task: DownloadTask,
        url: String,
        dest: File,
        onSuccess: (suspend (File) -> Unit)? = null
    ) {
        jobs[task.name]?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            try {
                DownloadEngine.downloadFile(url, dest, task)
                onSuccess?.invoke(dest)
                log("Tải xong: ${dest.name} (${com.ellenjoe.launcher.data.formatBytes(dest.length())})")
                toast("${task.name}: tải xong")
            } catch (e: kotlinx.coroutines.CancellationException) {
                task.status = "Đã dừng"
                log("Đã dừng tải: ${task.name}")
                throw e
            } catch (e: Exception) {
                task.status = "Lỗi: ${e.message ?: "không rõ"}"
                log("Lỗi tải ${task.name}: ${e.message}")
                toast("${task.name}: lỗi tải")
            } finally {
                jobs.remove(task.name)
            }
        }
        jobs[task.name] = job
    }

    fun togglePause(task: DownloadTask) {
        if (task.progress >= 1f && jobs[task.name] == null) {
            val f = File(task.targetPath)
            toast(if (f.exists()) "File nằm tại: ${task.targetPath}" else "Không thấy file")
            return
        }
        if (task.status.startsWith("Lỗi") || task.status == "Đã dừng") {
            task.paused = false
            task.status = "Đang tải"
            val f = File(task.targetPath)
            // URL nguồn không còn trong task nên tải lại được lưu trong job cũ đã huỷ:
            // người dùng bấm Tải lại ở màn hình Nội dung/Phiên bản.
            toast("Bấm Tải lại ở màn hình Nội dung để tải tiếp từ chỗ dở dang")
            return
        }
        task.paused = !task.paused
        task.status = if (task.paused) "Đã tạm dừng" else "Đang tải"
    }

    // ---------- Máy chủ ----------
    private fun serversPrefs() = context.getSharedPreferences("ellen_joe_servers", Context.MODE_PRIVATE)

    private fun loadServers() {
        val raw = serversPrefs().getString("servers_json", null)
        servers.clear()
        if (raw.isNullOrBlank()) {
            servers.add(ServerItem("Hypixel (máy chủ công khai)", "mc.hypixel.net", 25565, "Nhiều phiên bản"))
            saveServers()
            return
        }
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                servers.add(ServerItem(o.optString("name"), o.optString("ip"), o.optInt("port", 25565), o.optString("version")))
            }
        } catch (_: Exception) { }
    }

    private fun saveServers() {
        try {
            val arr = JSONArray()
            for (s in servers) {
                arr.put(JSONObject().put("name", s.name).put("ip", s.ip).put("port", s.port).put("version", s.version))
            }
            serversPrefs().edit().putString("servers_json", arr.toString()).apply()
        } catch (_: Exception) { }
    }

    fun addServer(name: String, ip: String, port: Int, version: String) {
        servers.add(ServerItem(name.ifBlank { ip }, ip.trim(), port, version.ifBlank { "Bất kỳ" }))
        saveServers()
        log("Đã thêm máy chủ $ip:$port")
    }

    fun removeServer(server: ServerItem) {
        servers.remove(server)
        saveServers()
    }

    /** Đo thời gian bắt tay TCP tới cổng máy chủ (không phải ping trong game). */
    fun pingServer(server: ServerItem) {
        server.pingText = "Đang đo cổng ${server.port}…"
        scope.launch(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(server.ip, server.port), 2500)
                }
                server.pingText = "Cổng mở • phản hồi ${System.currentTimeMillis() - start}ms"
            } catch (e: Exception) {
                server.pingText = "Không kết nối được (${e.message ?: "timeout"})"
            }
        }
    }

    // ---------- File & hình nền ----------
    fun clearCache(): Long {
        val freed = AppFileManager.clearCache(context)
        log("Dọn cache, giải phóng ${com.ellenjoe.launcher.data.formatBytes(freed)}")
        return freed
    }

    fun backupConfig(): File? {
        val f = AppFileManager.backupConfig(context)
        if (f != null) log("Đã sao lưu cấu hình: ${f.name}")
        return f
    }

    fun customWallpaperFile(): File = File(AppFileManager.dir(context, "wallpaper"), "custom_wallpaper.img")

    fun saveCustomWallpaper(uri: Uri): Boolean {
        return try {
            val dest = customWallpaperFile()
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return false
            updateSettings {
                hasCustomWallpaper = true
                wallpaperPreset = "custom"
                customWallpaperStamp = System.currentTimeMillis()
            }
            log("Đã đặt ảnh tuỳ chọn làm hình nền")
            true
        } catch (_: Exception) { false }
    }
}
