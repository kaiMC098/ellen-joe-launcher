package com.ellenjoe.launcher.ui

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ellenjoe.launcher.data.AppFileManager
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.CURSEFORGE_MISSING_KEY_MESSAGE
import com.ellenjoe.launcher.data.ContentItem
import com.ellenjoe.launcher.data.ContentSource
import com.ellenjoe.launcher.data.ContentTab
import com.ellenjoe.launcher.data.CurseForgeClient
import com.ellenjoe.launcher.data.DownloadEngine
import com.ellenjoe.launcher.data.DownloadTask
import com.ellenjoe.launcher.data.InstalledVersionItem
import com.ellenjoe.launcher.data.ModrinthClient
import com.ellenjoe.launcher.data.MojangClient
import com.ellenjoe.launcher.data.contentSourceFor
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.PlayerProfileStore
import com.ellenjoe.launcher.data.ServerItem
import com.ellenjoe.launcher.data.SettingsStore
import com.ellenjoe.launcher.data.engine.ZalithGameEngine
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.ellenjoe.launcher.data.engine.ensureZalithMainProcessInit
import com.ellenjoe.launcher.data.engine.toStoredAccountSnapshot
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
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.account.wardrobe.isSlimModel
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

/**
 * Một dòng trong danh sách "Tài khoản của bạn" (Phase 10): chỉ chứa dữ
 * liệu hiển thị — **không chứa access/refresh token**. Token của các tài
 * khoản đã lưu chỉ nằm trong Room và trong cache snapshot nội bộ của
 * controller ở RAM (để tính lại [microsoftAccount]), không đưa ra UI list.
 */
data class StoredAccountListItem(
    val uniqueUUID: String = "",
    val username: String = "",
    val profileId: String = "",
    val accountTypeTag: String = "",
    val expiresAt: Long = 0L,
    /** Token Microsoft còn dùng thẳng được tại thời điểm nạp danh sách. */
    val tokenUsableAtLoad: Boolean = false,
    val hasSkinFile: Boolean = false,
    /** Đường dẫn file skin `<DIR_ACCOUNT_SKIN>/<uniqueUUID>.png` (rỗng nếu chưa khởi tạo đường dẫn). */
    val skinFilePath: String = "",
    /** Thời điểm sửa file skin (ms) để UI nhận biết file vừa được thay bằng ảnh mới cùng đường dẫn. */
    val skinFileModifiedAt: Long = 0L,
    val skinModelTypeName: String = "NONE"
) {
    val isMicrosoft: Boolean
        get() = accountTypeTag.equals(ZalithMappings.ACCOUNT_TYPE_MICROSOFT, ignoreCase = true)

    val isLocal: Boolean
        get() = accountTypeTag.equals(ZalithMappings.ACCOUNT_TYPE_LOCAL, ignoreCase = true)
}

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

    // ---------- Phase 12: đổi tên/nhân bản phiên bản + zip hồ sơ ----------

    /** Tăng mỗi khi danh sách thư mục phiên bản trên máy thay đổi do thao tác chạy nền (nhân bản/nhập zip) để UI tính lại. */
    var installedVersionRefreshTick by mutableIntStateOf(0)
        private set

    /** Id phiên bản đang được nhân bản trên IO (null = rảnh) để UI khoá nút Nhân bản trùng lúc. */
    var copyingInstalledVersionId by mutableStateOf<String?>(null)
        private set

    /** GameHome của phiên bản đang nhân bản (Phase 15) để UI không tô trạng thái lên bản trùng tên ở gameHome khác. */
    var copyingInstalledVersionGameHome by mutableStateOf<File?>(null)
        private set

    /** Đang xuất/nhập zip hồ sơ trên IO hay không (chặn bấm chồng thao tác). */
    var profileZipBusy by mutableStateOf(false)
        private set

    /** Kết quả thao tác zip hồ sơ gần nhất để VersionsScreen hiện rõ ngay dưới mục Hồ sơ. */
    var profileZipMessage by mutableStateOf("")
        private set

    // ---------- Đăng nhập Microsoft device-code (Phase 6) ----------
    var microsoftLoginState by mutableStateOf(MicrosoftLoginState())
        private set

    /** Hồ sơ Microsoft đã lưu trong Room của Zalith (null = chưa liên kết). */
    var microsoftAccount by mutableStateOf<ZalithMappings.StoredMicrosoftAccount?>(null)
        private set

    // ---------- Danh sách nhiều tài khoản (Phase 10) ----------

    /** Mọi tài khoản trong Room (Microsoft + Local, nếu có) để màn Tài khoản liệt kê. */
    val storedAccounts = mutableStateListOf<StoredAccountListItem>()

    /** Đã nạp danh sách tài khoản ít nhất một lần chưa (để UI phân biệt "đang tải" với "chưa có"). */
    var storedAccountsLoaded by mutableStateOf(false)
        private set

    /** Thông báo nhẹ sau khi nhập skin offline (lỗi/ok) để AccountScreen hiện ngay dưới thẻ Offline. */
    var skinImportMessage by mutableStateOf("")
        private set

    /**
     * Cache snapshot đầy đủ (kể cả token) của lần nạp gần nhất, chỉ ở RAM
     * nội bộ để tính lại [microsoftAccount] khi chuyển người dùng — không
     * bao giờ đưa danh sách này ra UI (UI chỉ thấy [storedAccounts]).
     */
    private var storedAccountSnapshots: List<ZalithMappings.StoredAccountSnapshot> = emptyList()

    private var microsoftLoginJob: Job? = null

    init {
        AppFileManager.ensureAll(context)
        loadServers()
        loadProfiles()
        readLogTail()
        if (settings.microsoftClientId.isNotBlank()) {
            BuildKeys.OAUTH_CLIENT_ID = settings.microsoftClientId.trim()
        }
        loadStoredAccounts()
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
     * Đọc mọi tài khoản đã lưu trong Room của Zalith ở tiến trình chính —
     * chỉ cần đúng tập khởi tạo của ZLApplication gốc (GlobalContext +
     * PathManager + TLSSecurity + Logger + AccountsManager.initialize qua
     * ensureZalithMainProcessInit ở ZalithGameEngine), không cần
     * ZLApplication đầy đủ. Phase 10: nạp cả Microsoft lẫn Local vào
     * [storedAccounts] (không token) đồng thời tính lại [microsoftAccount]
     * theo người dùng đã chọn trong settings (`microsoftProfileId`), không
     * còn luôn lấy mới nhất. Lỗi đọc chỉ ghi log tên lỗi, UI giữ trạng
     * thái "chưa liên kết/chưa có tài khoản".
     */
    private fun loadStoredAccounts() {
        scope.launch(Dispatchers.IO) {
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                val (snapshots, items) = readStoredAccounts()
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    applyStoredAccounts(snapshots, items)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Chưa đọc được danh sách tài khoản đã lưu: ${e.javaClass.simpleName}")
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    storedAccountsLoaded = true
                }
            }
        }
    }

    /** Nạp lại danh sách tài khoản từ Room (AccountScreen gọi khi vào màn để thấy skin/token mới nhất). */
    fun refreshStoredAccounts() = loadStoredAccounts()

    /**
     * Đọc Room một lần (IO) thành cặp snapshot đầy đủ + dòng hiển thị không
     * token. Thứ tự hiển thị: Microsoft trước, Local sau; trong Microsoft
     * hạn token mới nhất trước, rồi theo tên. Cần ensureZalithMainProcessInit
     * trước (để PathManager có DIR_ACCOUNT_SKIN cho việc kiểm tra file skin).
     */
    private suspend fun readStoredAccounts(): Pair<
        List<ZalithMappings.StoredAccountSnapshot>,
        List<StoredAccountListItem>
    > {
        val dao = AppDatabase.getInstance(context.applicationContext).accountDao()
        val snapshots = dao.getAllAccounts().map { it.toStoredAccountSnapshot() }
        val now = System.currentTimeMillis()
        val items = snapshots.map { snap ->
            val skinFile = runCatching {
                File(PathManager.DIR_ACCOUNT_SKIN, "${snap.uniqueUUID}.png")
            }.getOrNull()
            StoredAccountListItem(
                uniqueUUID = snap.uniqueUUID,
                username = snap.username,
                profileId = snap.profileId,
                accountTypeTag = snap.accountTypeTag,
                expiresAt = snap.expiresAt,
                tokenUsableAtLoad = snap.isMicrosoft &&
                    ZalithMappings.usableMicrosoftAccount(
                        ZalithMappings.ACCOUNT_TYPE_MICROSOFT,
                        ZalithMappings.snapshotToStoredMicrosoftAccount(snap),
                        now
                    ) != null,
                hasSkinFile = skinFile?.let { it.exists() && it.length() > 0L } ?: false,
                skinFilePath = skinFile?.absolutePath.orEmpty(),
                skinFileModifiedAt = skinFile?.takeIf { it.exists() }?.lastModified() ?: 0L,
                skinModelTypeName = snap.skinModelTypeName
            )
        }.sortedWith(
            compareBy<StoredAccountListItem> {
                when {
                    it.isMicrosoft -> 0
                    it.isLocal -> 1
                    else -> 2
                }
            }.thenByDescending { it.expiresAt }
                .thenBy { it.username.lowercase() }
        )
        return snapshots to items
    }

    /** Áp kết quả nạp Room lên state Compose (gọi trên Main). */
    private fun applyStoredAccounts(
        snapshots: List<ZalithMappings.StoredAccountSnapshot>,
        items: List<StoredAccountListItem>
    ) {
        storedAccountSnapshots = snapshots
        storedAccounts.clear()
        storedAccounts.addAll(items)
        storedAccountsLoaded = true
        // Microsoft hiệu lực cho header/card cũ: người dùng đã chọn còn hạn
        // thắng, không có thì mới nhất còn hạn, hết hạn hết thì ứng viên
        // refresh (để màn Tài khoản còn hiện hồ sơ đã chọn).
        val now = System.currentTimeMillis()
        val desired = settings.microsoftProfileId
        val effective = ZalithMappings.pickPreferredMicrosoftAccount(snapshots, desired, now)
            ?: ZalithMappings.pickMicrosoftRefreshCandidate(snapshots, desired)
        microsoftAccount = effective?.let { ZalithMappings.snapshotToStoredMicrosoftAccount(it) }
    }

    /**
     * Chuyển sang dùng một tài khoản đã lưu theo `uniqueUUID`: Microsoft thì
     * đặt `accountMode="Microsoft"` + `microsoftProfileId` của nó (hồ sơ
     * Microsoft khác vẫn nguyên trong Room); Local thì đặt
     * `accountMode="Offline"` + `offlineName`/`localUniqueUUID` của nó.
     * Không xoá tài khoản nào cả — chỉ đổi người đang dùng.
     */
    fun activateStoredAccount(uniqueUUID: String) {
        val item = storedAccounts.firstOrNull { it.uniqueUUID == uniqueUUID } ?: return
        when {
            item.isMicrosoft -> {
                updateSettings {
                    accountMode = "Microsoft"
                    microsoftProfileId = ZalithMappings.normalizeProfileId(item.profileId)
                }
                val now = System.currentTimeMillis()
                val effective = ZalithMappings.pickPreferredMicrosoftAccount(
                    storedAccountSnapshots, settings.microsoftProfileId, now
                ) ?: ZalithMappings.pickMicrosoftRefreshCandidate(
                    storedAccountSnapshots, settings.microsoftProfileId
                )
                microsoftAccount = effective?.let { ZalithMappings.snapshotToStoredMicrosoftAccount(it) }
                toast("Đã chuyển sang tài khoản Microsoft: ${item.username}")
                log("Chuyển sang dùng Microsoft: ${item.username}")
            }
            item.isLocal -> {
                updateSettings {
                    accountMode = "Offline"
                    offlineName = item.username
                    localUniqueUUID = item.uniqueUUID
                }
                toast("Đã chuyển sang tài khoản offline: ${item.username}")
                log("Chuyển sang dùng Local: ${item.username}")
            }
            else -> {
                toast("Loại tài khoản này chưa chuyển sang dùng được trong app")
            }
        }
    }

    /**
     * Chuyển về offline mặc định theo `offlineName` hiện tại mà không xoá
     * hồ sơ Microsoft nào (chỉ đổi người đang dùng). `microsoftProfileId`
     * được giữ nguyên để lần sau bấm Chuyển sang dùng Microsoft đó là quay
     * lại đúng người đã chọn trước đây.
     */
    fun activateOfflineDefault() {
        updateSettings {
            accountMode = "Offline"
            localUniqueUUID = ""
        }
        toast("Đã chuyển về offline mặc định: ${settings.offlineName} (hồ sơ Microsoft vẫn được lưu)")
        log("Chuyển về offline mặc định: ${settings.offlineName}")
    }

    /**
     * Dùng tên offline vừa nhập ở màn Tài khoản (nút cũ "Lưu & dùng tên
     * này"): đặt chế độ Offline và gắn `localUniqueUUID` của tài khoản
     * Local trùng tên nếu có (trống nếu chưa lưu thành tài khoản) để engine
     * không dùng nhầm Local của tên cũ. Trả về tên đã chuẩn hoá để UI hiện lại.
     */
    fun useOfflineName(rawName: String): String {
        val name = ZalithMappings.sanitizeAccountName(rawName)
        val localUUID = storedAccounts.firstOrNull {
            it.isLocal && it.username.equals(name, ignoreCase = true)
        }?.uniqueUUID.orEmpty()
        updateSettings {
            offlineName = name
            accountMode = "Offline"
            localUniqueUUID = localUUID
        }
        return name
    }

    /**
     * Tạo/cập nhật một tài khoản LOCAL trong Room từ tên offline hiện tại
     * (nút "Lưu tên offline thành tài khoản"): đã có Local trùng tên thì
     * cập nhật hàng đó và giữ nguyên `uniqueUUID` (file skin đã lưu theo
     * uniqueUUID nên không mất), chưa có thì tạo mới. `profileId` giữ UUID
     * offline chuẩn `OfflinePlayer:<tên>` mà Ellen đã dùng để chơi offline
     * từ Phase 2 cho hồ sơ mới — hàng Local cũ (nếu có từ nơi khác) giữ
     * nguyên profileId của nó. Sau khi lưu thì đặt nó làm tài khoản đang dùng.
     */
    fun saveOfflineNameAsLocalAccount(rawName: String) {
        val name = ZalithMappings.sanitizeAccountName(rawName)
        scope.launch(Dispatchers.IO) {
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                val account = ensureLocalAccountForName(name)
                updateSettings {
                    offlineName = name
                    accountMode = "Offline"
                    localUniqueUUID = account.uniqueUUID
                }
                val (snapshots, items) = readStoredAccounts()
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    applyStoredAccounts(snapshots, items)
                }
                toast("Đã lưu tài khoản offline: $name")
                log("Đã lưu tài khoản Local: $name")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Lưu tài khoản offline lỗi: ${e.javaClass.simpleName}")
                toast("Chưa lưu được tài khoản offline, hãy thử lại")
            }
        }
    }

    /**
     * Tạo (nếu chưa có) hoặc lấy tài khoản Local cho [name] đã chuẩn hoá.
     * Gọi trên IO sau ensureZalithMainProcessInit; tự lưu Room qua
     * AccountsManager như luồng Microsoft, lỗi thì ghi thẳng DAO.
     */
    private suspend fun ensureLocalAccountForName(
        name: String
    ): com.movtery.zalithlauncher.game.account.Account {
        val dao = AppDatabase.getInstance(context.applicationContext).accountDao()
        val all = dao.getAllAccounts()
        val existing = all.firstOrNull {
            it.accountType == AccountType.LOCAL.tag && it.username.equals(name, ignoreCase = true)
        } ?: all.firstOrNull {
            it.accountType == AccountType.LOCAL.tag &&
                ZalithMappings.profileIdsMatch(it.profileId, ZalithMappings.offlineUuid(name))
        }
        val account = if (existing != null) {
            existing.copy(
                username = name,
                profileId = existing.profileId.trim().ifBlank { ZalithMappings.offlineUuid(name) },
                accessToken = "0",
                clientToken = "0",
                refreshToken = "0",
                expiresAt = 0L,
                accountType = AccountType.LOCAL.tag
            )
        } else {
            com.movtery.zalithlauncher.game.account.Account(
                username = name,
                profileId = ZalithMappings.offlineUuid(name),
                accountType = AccountType.LOCAL.tag
            )
        }
        runCatching { AccountsManager.suspendSaveAccount(account) }.onFailure {
            runCatching { dao.saveAccount(account) }
        }
        return account
    }

    /**
     * Nhập ảnh skin PNG từ thiết bị (SAF, uri do màn Tài khoản chọn) cho
     * tài khoản offline theo tên hiện tại: sao chép vào thư mục skin của
     * app tại đúng vị trí Zalith quy định
     * (`<DIR_ACCOUNT_SKIN>/<uniqueUUID>.png` của tài khoản Local) và đặt
     * tài khoản đó làm đang dùng. Giới hạn: file > 2MB bị từ chối khi chép,
     * ảnh không đọc được hoặc không đúng 64x64/64x32 (chuẩn
     * `LocalSkinUtils.validateSkinFile`) bị báo lỗi nhẹ qua
     * [skinImportMessage] chứ không ghi đè skin cũ. Kiểu tay
     * (slim/classic) suy bằng `File.isSlimModel()` đã chép rồi lưu vào
     * `skinModelType` để OfflineYggdrasilServer trả metadata đúng khi chơi.
     */
    fun importOfflineSkin(uri: Uri) {
        val targetName = ZalithMappings.sanitizeAccountName(settings.offlineName)
        scope.launch(Dispatchers.IO) {
            var tempFile: File? = null
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                tempFile = File(context.cacheDir, "offline_skin_import_${System.currentTimeMillis()}.png")
                var totalBytes = 0L
                var tooLarge = false
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Không mở được file ảnh đã chọn")
                input.use { ins ->
                    tempFile.outputStream().use { out ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val n = ins.read(buffer)
                            if (n <= 0) break
                            totalBytes += n
                            if (totalBytes > ZalithMappings.MAX_SKIN_FILE_BYTES) {
                                tooLarge = true
                                break
                            }
                            out.write(buffer, 0, n)
                        }
                    }
                }
                if (tooLarge) {
                    setSkinImportMessage("File ảnh quá lớn (hơn 2MB) nên chưa dùng làm skin được. Hãy chọn file PNG skin Minecraft nhẹ hơn.")
                    return@launch
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
                val problem = ZalithMappings.skinImageProblem(totalBytes, bounds.outWidth, bounds.outHeight)
                if (problem != null) {
                    setSkinImportMessage(
                        when (problem) {
                            ZalithMappings.SkinImageProblem.TOO_LARGE ->
                                "File ảnh quá lớn (hơn 2MB) nên chưa dùng làm skin được."
                            ZalithMappings.SkinImageProblem.UNREADABLE ->
                                "Không đọc được ảnh đã chọn. Hãy chọn một file PNG skin Minecraft hợp lệ."
                            ZalithMappings.SkinImageProblem.UNSUPPORTED_SIZE ->
                                "Ảnh không đúng chuẩn skin Minecraft (64x64 hoặc 64x32) nên chưa dùng được."
                        }
                    )
                    return@launch
                }
                val slim = runCatching { tempFile.isSlimModel() }.getOrDefault(false)
                val modelType = if (slim) SkinModelType.ALEX else SkinModelType.STEVE
                val account = ensureLocalAccountForName(targetName)
                val destination = account.getSkinFile()
                destination.parentFile?.mkdirs()
                tempFile.copyTo(destination, overwrite = true)
                val updated = account.copy(skinModelType = modelType)
                runCatching { AccountsManager.suspendSaveAccount(updated) }.onFailure {
                    runCatching {
                        AppDatabase.getInstance(context.applicationContext)
                            .accountDao().saveAccount(updated)
                    }
                }
                updateSettings {
                    offlineName = targetName
                    accountMode = "Offline"
                    localUniqueUUID = updated.uniqueUUID
                }
                val (snapshots, items) = readStoredAccounts()
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    applyStoredAccounts(snapshots, items)
                }
                setSkinImportMessage("Đã lưu skin offline cho $targetName. Khi chơi bằng đúng tài khoản này, game sẽ nạp skin qua máy chủ Yggdrasil offline của launcher.")
                toast("Đã lưu skin offline: $targetName")
                log("Đã lưu skin offline cho $targetName (${if (slim) "tay thon" else "tay thường"})")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setSkinImportMessage("Chưa nhập được skin (lỗi ${e.javaClass.simpleName}). Hãy chọn lại file PNG skin Minecraft.")
                log("Nhập skin offline lỗi: ${e.javaClass.simpleName}")
            } finally {
                runCatching { tempFile?.delete() }
            }
        }
    }

    private suspend fun setSkinImportMessage(message: String) {
        kotlinx.coroutines.withContext(Dispatchers.Main) {
            skinImportMessage = message
        }
    }

    /**
     * Xoá một tài khoản đã lưu theo `uniqueUUID`: xoá hàng Room (token đi
     * theo hàng) + file skin/cape của chính account đó. Nếu đó là tài khoản
     * đang dùng thì rơi về offline mặc định theo `offlineName` hiện có (vẫn
     * chơi offline tạm như trước nếu không còn Local trùng tên). Xoá một
     * hồ sơ Microsoft không làm mất các hồ sơ Microsoft khác.
     */
    fun deleteStoredAccount(uniqueUUID: String) {
        val before = settings
        val wasMicrosoftBefore = ZalithMappings.isMicrosoftAccountMode(before.accountMode)
        scope.launch(Dispatchers.IO) {
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                val deleted = deleteStoredAccountRow(uniqueUUID)
                if (deleted == null) {
                    log("Xoá tài khoản: không còn thấy tài khoản trong Room")
                    val (snapshots, items) = readStoredAccounts()
                    kotlinx.coroutines.withContext(Dispatchers.Main) {
                        applyStoredAccounts(snapshots, items)
                    }
                    return@launch
                }
                val wasActiveMicrosoft = wasMicrosoftBefore &&
                    deleted.accountType == AccountType.MICROSOFT.tag &&
                    (ZalithMappings.profileIdsMatch(deleted.profileId, before.microsoftProfileId) ||
                        (before.microsoftProfileId.isBlank() &&
                            microsoftAccount?.profileId?.let {
                                ZalithMappings.profileIdsMatch(it, deleted.profileId)
                            } == true))
                // Dọn tham chiếu settings trỏ tới tài khoản vừa xoá; đang
                // dùng Microsoft bị xoá -> offline mặc định (giữ offlineName).
                updateSettings {
                    if (deleted.accountType == AccountType.MICROSOFT.tag &&
                        ZalithMappings.profileIdsMatch(deleted.profileId, microsoftProfileId)
                    ) {
                        microsoftProfileId = ""
                    }
                    if (deleted.accountType == AccountType.LOCAL.tag &&
                        localUniqueUUID == deleted.uniqueUUID
                    ) {
                        localUniqueUUID = ""
                    }
                    if (wasActiveMicrosoft) {
                        accountMode = "Offline"
                    }
                }
                val (snapshots, items) = readStoredAccounts()
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    applyStoredAccounts(snapshots, items)
                }
                log("Đã xoá tài khoản ${deleted.username} khỏi Room kèm file skin/cape")
                toast(
                    "Đã xoá tài khoản ${deleted.username}" +
                        if (wasActiveMicrosoft) ", đã chuyển về offline mặc định" else ""
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Xoá tài khoản lỗi: ${e.javaClass.simpleName}")
                toast("Chưa xoá được tài khoản, hãy thử lại")
            }
        }
    }

    /**
     * Xoá một hàng tài khoản khỏi Room + file skin/cape của nó (IO, đã
     * ensure nền trước). Trả về account đã xoá hoặc null nếu không còn
     * trong Room. AccountsManager.deleteAccount gốc chỉ xoá riêng file skin
     * và chạy fire-and-forget trong scope riêng của nó nên đường này xoá
     * trực tiếp qua DAO + tự xoá cả cape rồi nạp lại danh sách sau đó.
     */
    private suspend fun deleteStoredAccountRow(
        uniqueUUID: String
    ): com.movtery.zalithlauncher.game.account.Account? {
        val dao = AppDatabase.getInstance(context.applicationContext).accountDao()
        val account = dao.getAccount(uniqueUUID)
            ?: dao.getAllAccounts().firstOrNull { it.uniqueUUID == uniqueUUID }
            ?: return null
        runCatching { dao.deleteAccount(account) }
        runCatching { account.getSkinFile().delete() }
        runCatching { account.getCapeFile().delete() }
        runCatching { AccountsManager.reloadAccounts() }
        return account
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
                // Đăng nhập lại cùng hồ sơ: persist có thể tái dùng uniqueUUID
                // cũ trong khi downloadYggdrasil ở trên đã ghi file theo
                // uniqueUUID của account vừa tạo — chép skin/cape sang đúng
                // uniqueUUID đã lưu để preview Phase 10 thấy đúng file.
                if (saved.uniqueUUID != account.uniqueUUID) {
                    runCatching {
                        account.getSkinFile().takeIf { it.exists() }
                            ?.copyTo(saved.getSkinFile(), overwrite = true)
                        account.getCapeFile().takeIf { it.exists() }
                            ?.copyTo(saved.getCapeFile(), overwrite = true)
                    }
                }
                AccountsManager.markSessionValidated(saved)
                microsoftAccount = saved.toStoredMicrosoftSnapshot()
                // Phase 10: hồ sơ vừa đăng nhập thành người đang dùng — lưu
                // profileId bền trong settings để engine chọn đúng người này
                // kể cả khi sau đó đăng nhập thêm hồ sơ Microsoft khác.
                updateSettings {
                    accountMode = "Microsoft"
                    microsoftProfileId = ZalithMappings.normalizeProfileId(saved.profileId)
                }
                loadStoredAccounts()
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
     * Đăng xuất Microsoft (Phase 10): xoá **hồ sơ Microsoft đang dùng**
     * (người đã chọn trong settings, không có/không còn hạn thì ứng viên
     * hiệu lực hiện tại) khỏi Room kèm file skin/cape của chính hồ sơ đó,
     * rồi chuyển game về chế độ Offline. Các hồ sơ Microsoft khác vẫn được
     * giữ trong danh sách — muốn xoá từng hồ sơ thì dùng nút Xoá ở thẻ của
     * nó. Muốn chỉ chuyển sang chơi offline mà giữ nguyên hồ sơ thì dùng
     * "Chuyển về offline" chứ không phải đăng xuất. Token của hồ sơ đã xoá
     * không còn ở đâu trong app; muốn chơi bản quyền lại bằng hồ sơ đó thì
     * đăng nhập mới.
     */
    fun logoutMicrosoft() {
        microsoftLoginJob?.cancel()
        microsoftLoginJob = null
        val desiredBefore = settings.microsoftProfileId
        scope.launch(Dispatchers.IO) {
            var targetProfileId = ""
            var removedUsername = ""
            try {
                ensureZalithMainProcessInit(context.applicationContext)
                val dao = AppDatabase.getInstance(context.applicationContext).accountDao()
                val snapshots = dao.getAllAccounts().map { it.toStoredAccountSnapshot() }
                val now = System.currentTimeMillis()
                val target = ZalithMappings.pickPreferredMicrosoftAccount(snapshots, desiredBefore, now)
                    ?: ZalithMappings.pickMicrosoftRefreshCandidate(snapshots, desiredBefore)
                if (target != null) {
                    targetProfileId = target.profileId
                    val deleted = deleteStoredAccountRow(target.uniqueUUID)
                    if (deleted != null) {
                        removedUsername = deleted.username
                        log("Đã đăng xuất Microsoft: ${deleted.username} (đã xoá khỏi Room + file skin/cape)")
                    }
                } else {
                    log("Đăng xuất Microsoft: không có hồ sơ Microsoft nào để xoá")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Đăng xuất Microsoft lỗi: ${e.javaClass.simpleName}")
            }
            updateSettings {
                accountMode = "Offline"
                if (targetProfileId.isNotBlank() &&
                    ZalithMappings.profileIdsMatch(targetProfileId, microsoftProfileId)
                ) {
                    microsoftProfileId = ""
                }
            }
            microsoftLoginState = MicrosoftLoginState(phase = MicrosoftLoginPhase.IDLE)
            // Nạp lại danh sách (microsoftAccount tự tính lại theo hồ sơ còn lại, nếu có).
            try {
                val (snapshots, items) = readStoredAccounts()
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    applyStoredAccounts(snapshots, items)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Nạp lại danh sách tài khoản sau đăng xuất lỗi: ${e.javaClass.simpleName}")
            }
            toast(
                if (removedUsername.isNotBlank()) {
                    "Đã đăng xuất Microsoft ($removedUsername), chuyển về chơi Offline"
                } else {
                    "Đã chuyển về chơi Offline"
                }
            )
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
     *
     * [isolated] (Phase 14): cách ly thư mục game theo hồ sơ mới; mặc định
     * tắt để hồ sơ mới dùng thư mục gốc như mọi hồ sơ cũ.
     */
    fun createProfile(
        name: String,
        version: String,
        loader: String,
        loaderVersion: String = "",
        isolated: Boolean = false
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
            loaderVersion = pinned,
            isolated = isolated
        )
        val idx = profiles.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
        if (idx >= 0) profiles[idx] = profile else profiles.add(profile)
        saveProfiles()
        log(
            "Đã tạo hồ sơ $clean (MC $version • $loader" +
                "${pinned.takeIf { it.isNotEmpty() }?.let { " = $it" } ?: ""}" +
                "${if (isolated) " • cách ly thư mục game" else ""})"
        )
        return profile
    }

    /**
     * Phase 9: lưu JVM args + server chơi nhanh sửa trong dialog "Chi tiết"
     * của một hồ sơ (VersionsScreen). Chỉ ghi hai trường này — các trường
     * còn lại (kể cả bản loader ghim Phase 7) giữ nguyên; lưu bền cùng JSON
     * hồ sơ qua [saveProfiles]. Log không ghi nội dung JVM args (có thể chứa
     * tham số nhạy cảm người dùng tự nhập), chỉ ghi đã đặt hay trống.
     *
     * Phase 14: thêm cờ [isolated] (mặc định giữ nguyên giá trị hiện tại của
     * hồ sơ để điểm gọi cũ không vỡ). Bật/tắt cờ chỉ đổi thư mục game từ
     * lần chơi/tải tiếp theo; thư mục instance đã có trên đĩa được giữ
     * nguyên, không xoá hay di chuyển dữ liệu nào.
     */
    fun updateProfileDetail(
        profile: PlayerProfile,
        jvmArgs: String,
        serverAddress: String,
        isolated: Boolean = profile.isolated
    ) {
        val idx = profiles.indexOfFirst { it.name == profile.name }
        if (idx < 0) return
        val updated = profiles[idx].copy(
            jvmArgs = jvmArgs.trim(),
            serverAddress = serverAddress.trim(),
            isolated = isolated
        )
        profiles[idx] = updated
        saveProfiles()
        log(
            "Đã lưu chi tiết hồ sơ ${updated.name}: JVM args " +
                (if (updated.jvmArgs.isBlank()) "trống" else "đã đặt") +
                " • server chơi nhanh ${updated.serverAddress.ifBlank { "(vào menu chính)" }}" +
                " • cách ly thư mục game ${if (updated.isolated) "bật" else "tắt"}"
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

    // ---------- Phase 14: thư mục game theo hồ sơ ----------

    /** Thư mục game của một hồ sơ cụ thể (hàm thuần ở [ZalithMappings]). */
    fun gameHomeForProfile(profile: PlayerProfile): File =
        ZalithMappings.resolveGameHome(context.filesDir, profile)

    /**
     * Thư mục game của hồ sơ đang chọn: isolated -> `instances/<tên>/`,
     * còn lại nguyên filesDir như trước. Các điểm gọi cũ không tham số
     * ([versionJar], [isVersionInstalled], [downloadVersionJar]) đi qua
     * hàm này nên tự đúng theo hồ sơ đang chọn; overload nhận `File`
     * gameHome chụp giá trị tại lúc gọi cho điểm gọi cần rõ ràng tường minh.
     */
    fun selectedGameHome(): File =
        selectedProfile?.let { gameHomeForProfile(it) } ?: context.filesDir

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

    fun searchContent(
        tab: ContentTab,
        query: String,
        gameVersion: String,
        sortIndex: String = "relevance",
        source: String = "modrinth"
    ) {
        // Mỗi lần tìm mới huỷ lần trước để kết quả không bao giờ lẫn giữa hai tab/bộ lọc.
        val seq = ++searchSeq
        contentLoading = true
        contentError = ""
        lastSearchJob?.cancel()
        lastSearchJob = scope.launch(Dispatchers.IO) {
            // Phase 13: nguồn quyết định bằng hàm thuần; thiếu key CurseForge
            // thì không gọi mạng mà rơi về danh sách mẫu như đường lỗi mạng.
            val decidedSource = contentSourceFor(source, settings.curseForgeApiKey)
            val sourceLabel = if (decidedSource == ContentSource.MODRINTH) "Modrinth" else "CurseForge"
            try {
                if (decidedSource == ContentSource.CURSEFORGE_MISSING_KEY) {
                    if (seq != searchSeq) return@launch
                    contentItems.clear()
                    contentItems.addAll(fallbackItems(tab))
                    contentError = "$CURSEFORGE_MISSING_KEY_MESSAGE Đang hiển thị mục mẫu ngoại tuyến."
                    log("Tìm ${tab.label}: chưa có CurseForge API key nên không gọi CurseForge")
                    return@launch
                }
                val result = if (decidedSource == ContentSource.CURSEFORGE) {
                    CurseForgeClient.search(tab, query, gameVersion, settings.curseForgeApiKey, sortIndex)
                } else {
                    ModrinthClient.search(tab, query, gameVersion, sortIndex)
                }
                if (seq != searchSeq) return@launch
                contentItems.clear()
                if (result.isEmpty()) {
                    contentItems.addAll(fallbackItems(tab))
                    contentError = "$sourceLabel không có mục nào khớp đúng bộ lọc này. Đang hiển thị mục mẫu phổ biến để bạn tải thử."
                } else {
                    contentItems.addAll(result)
                }
                log("Tìm ${tab.label}: ${result.size} kết quả từ $sourceLabel")
            } catch (e: kotlinx.coroutines.CancellationException) {
                if (seq == searchSeq) contentLoading = false
                throw e
            } catch (e: Exception) {
                if (seq != searchSeq) return@launch
                contentItems.clear()
                contentItems.addAll(fallbackItems(tab))
                contentError = "Chưa tải được từ $sourceLabel (${e.message ?: "lỗi mạng"}). Đang hiển thị mục mẫu ngoại tuyến."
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
                // Phase 13: phân nhánh theo source của item; Modrinth giữ nguyên.
                // Cả hai đường đều trả url/fileName/sha1 để phần tải + kiểm
                // SHA-1 phía dưới dùng chung không đổi (CF có hash SHA-1 khi
                // API trả hashes algo=1, thiếu thì verify bỏ qua như Modrinth).
                val isCurseForge = item.source.equals("CurseForge", ignoreCase = true) ||
                    item.slug.startsWith("cf:")
                val resolvedUrl: String
                val resolvedFileName: String
                val resolvedSha1: String
                if (isCurseForge) {
                    val resolved = CurseForgeClient.resolveDownload(
                        item, gameVersion, loader, settings.curseForgeApiKey
                    )
                    resolvedUrl = resolved.url
                    resolvedFileName = resolved.fileName
                    resolvedSha1 = resolved.sha1
                } else {
                    val resolved = ModrinthClient.resolveDownload(item, gameVersion, loader)
                    resolvedUrl = resolved.url
                    resolvedFileName = resolved.fileName
                    resolvedSha1 = resolved.sha1
                }
                val destDir = AppFileManager.dir(context, tab.targetFolder)
                val dest = File(destDir, resolvedFileName)
                if (dest.exists() && dest.length() > 0) {
                    val t = DownloadTask(item.title, "Thư mục /${tab.targetFolder} • $resolvedFileName", dest.absolutePath)
                    t.progress = 1f; t.status = "Hoàn tất"
                    downloads.add(0, t)
                    toast("${item.title} đã có sẵn trong máy")
                    log("Đã có sẵn: ${dest.name}")
                    return@launch
                }
                val task = DownloadTask(item.title, "Thư mục /${tab.targetFolder} • $resolvedFileName", dest.absolutePath)
                downloads.add(0, task)
                startDownloadJob(task, resolvedUrl, dest) { file ->
                    verifyDownloadedFile(file, resolvedSha1, item.title)
                }
            } catch (e: Exception) {
                toast("Không tải được ${item.title}: ${e.message}")
                log("Lỗi tải ${item.title}: ${e.message}")
            }
        }
    }

    // ---------- Phiên bản Minecraft (Mojang) ----------
    /**
     * Phase 14: bản không tham số gameHome dùng thư mục game của hồ sơ đang
     * chọn ([selectedGameHome]) — hồ sơ không isolated cho kết quả đúng như
     * trước (`filesDir/versions/<id>/`), hồ sơ isolated cho
     * `instances/<tên>/versions/<id>/`. Làm vậy mọi điểm gọi cũ (HomeScreen,
     * VersionsScreen) không vỡ mà tự theo hồ sơ hiện tại.
     */
    fun versionJar(versionId: String): File = versionJar(versionId, selectedGameHome())

    /** File jar của một phiên bản trong [gameHome] cho trước (tạo thư mục `<gameHome>/versions/<id>/` khi dùng). */
    fun versionJar(versionId: String, gameHome: File): File {
        val dir = File(gameHome, "versions")
        val sub = File(dir, versionId)
        if (!sub.exists()) sub.mkdirs()
        return File(sub, "$versionId.jar")
    }

    fun isVersionInstalled(versionId: String): Boolean =
        isVersionInstalled(versionId, selectedGameHome())

    /** Kiểm tra jar đã có trong [gameHome] cho trước; chỉ đọc, không tạo thư mục. */
    fun isVersionInstalled(versionId: String, gameHome: File): Boolean {
        val f = File(File(File(gameHome, "versions"), versionId), "$versionId.jar")
        return f.exists() && f.length() > 0
    }

    // ---------- Phase 11: phiên bản đã cài trên máy ----------

    // ---------- Phase 15: phiên bản đã cài trên máy theo từng gameHome ----------
    //
    // Danh sách cho UI gồm thư mục gốc `filesDir/versions/` và
    // `versions/` của từng instance cách ly suy từ ĐÚNG các hồ sơ đang
    // bật cờ `isolated` hiện có (qua `ZalithMappings.resolveGameHome` ở
    // [gameHomeForProfile]). Hai hồ sơ isolated chuẩn hoá về cùng một
    // tên thư mục instance ([ZalithMappings.sanitizeInstanceDirName]
    // trong resolveGameHome) dùng chung một instance vật lý nên chỉ
    // liệt kê một lần, lấy tên hồ sơ đầu tiên làm nhãn. Thư mục
    // instance không có hồ sơ isolated nào trỏ vào (đã xoá hồ sơ/tắt cờ)
    // không hiện ở đây dù còn nằm trên đĩa — xem giới hạn Phase 15.

    private fun canonicalPathOf(file: File): String =
        runCatching { file.canonicalFile.path }.getOrElse { file.absolutePath }

    private fun isRootGameHome(gameHome: File): Boolean =
        canonicalPathOf(gameHome) == canonicalPathOf(context.filesDir)

    /** Các hồ sơ mà [ZalithMappings.resolveGameHome] cho đúng [gameHome] này (so canonical). */
    private fun profilesForGameHome(gameHome: File): List<PlayerProfile> {
        val target = canonicalPathOf(gameHome)
        return profiles.filter { canonicalPathOf(gameHomeForProfile(it)) == target }
    }

    /** Nhãn nguồn ngắn trong toast/log: “thư mục chung” ở gốc, “instance <tên hồ sơ đầu tiên>” trong instance của nó. */
    private fun gameHomeSourceLabel(gameHome: File): String {
        if (isRootGameHome(gameHome)) return "thư mục chung"
        val profileName = profilesForGameHome(gameHome).firstOrNull()?.name?.trim()?.takeIf { it.isNotEmpty() }
        val dirName = AppFileManager.defaultInstanceNameForGameHome(gameHome) ?: gameHome.name
        return "instance ${profileName ?: dirName}"
    }

    /** [gameHome] có phải thư mục game của hồ sơ đang chọn không (để UI chỉ hiện “Dùng bản này” cho đúng nguồn). */
    fun isSelectedGameHome(gameHome: File): Boolean =
        canonicalPathOf(gameHome) == canonicalPathOf(selectedGameHome())

    /**
     * Tập version đang dùng/được ghim RIÊNG cho [gameHome] (Phase 15):
     * chỉ hồ sơ trỏ vào đúng gameHome này mới chặn — hồ sơ isolated chỉ
     * chặn bản trong instance của nó, hồ sơ thường chỉ chặn bản ở thư
     * mục gốc. Riêng thư mục gốc còn tính `settings.selectedVersion`
     * khi hồ sơ đang chọn dùng gốc (hoặc chưa có hồ sơ nào) như Phase
     * 11/12, vì đó là bản toàn cục cũ. Tập này truyền xuống hàm thuần
     * làm lớp chặn thứ hai.
     */
    private fun inUseVersionIdsForGameHome(gameHome: File): Set<String> {
        val result = mutableSetOf<String>()
        for (profile in profilesForGameHome(gameHome)) {
            profile.version.trim().takeIf { it.isNotEmpty() }?.let { result.add(it) }
            result.addAll(loaderDirNamesPinnedBy(profile))
        }
        if (isRootGameHome(gameHome)) {
            val selected = selectedProfile
            if (selected == null || !selected.isolated) {
                settings.selectedVersion.trim().takeIf { it.isNotEmpty() }?.let { result.add(it) }
            }
        }
        return result
    }

    /**
     * Thư mục phiên bản thật trong `filesDir/versions/` và trong
     * `versions/` của từng instance cách ly (hàm thuần ở
     * [AppFileManager.listInstalledVersionsInGameHomes]): mỗi mục gắn
     * đúng gameHome nguồn, instance mang nhãn tên hồ sơ isolated (đầu
     * tiên trỏ vào instance đó), thư mục gốc nhãn null. Thứ tự: gốc
     * trước, rồi instance theo thứ tự hồ sơ; trong từng gameHome theo
     * tên phiên bản. Không tạo thư mục instance khi liệt kê.
     */
    fun listInstalledVersions(): List<InstalledVersionItem> {
        // Giữ hành vi cũ: thư mục gốc luôn được đảm bảo tồn tại khi mở màn.
        AppFileManager.dir(context, "versions")
        val labelsByCanonicalHome = linkedMapOf<String, Pair<File, String?>>()
        fun putSource(gameHome: File, instanceName: String?) {
            val key = canonicalPathOf(gameHome)
            if (key !in labelsByCanonicalHome) labelsByCanonicalHome[key] = gameHome to instanceName
        }
        putSource(context.filesDir, null)
        for (profile in profiles) {
            if (!profile.isolated) continue
            putSource(gameHomeForProfile(profile), profile.name.trim().takeIf { it.isNotEmpty() })
        }
        val sources = labelsByCanonicalHome.values.toList()
        return AppFileManager.listInstalledVersionsInGameHomes(
            gameHomes = sources.map { it.first },
            instanceNameForGameHome = { gameHome ->
                sources.firstOrNull { canonicalPathOf(it.first) == canonicalPathOf(gameHome) }?.second
            }
        )
    }

    /**
     * Tên thư mục loader mà [profile] đang ghim (Phase 7), theo đúng
     * quy ước Phase 4/5 (`ZalithMappings.loaderVersionDirName`): hồ sơ
     * chưa ghim (`loaderVersion` trống = mới nhất) thì không ghim thư
     * mục cụ thể nào. Kèm ứng viên dạng Forge `<mc>-<build>` đã chuẩn
     * hoá (`forge-47.2.0`) và dạng `<mc>-<loaderVer>` tổng quát (vd
     * NeoForge legacy `1.20.1-47.1.99` -> `neoforge-47.1.99`).
     */
    private fun loaderDirNamesPinnedBy(profile: PlayerProfile): Set<String> {
        val pin = profile.loaderVersion.trim()
        if (pin.isEmpty()) return emptySet()
        val candidates = mutableSetOf<String>()
        ZalithMappings.loaderVersionDirName(profile.loader, pin, profile.version)?.let { candidates.add(it) }
        ZalithMappings.normalizeForgePinnedVersion(profile.version, pin).first
            .takeIf { it.isNotBlank() && it != pin }?.let { normalized ->
                ZalithMappings.loaderVersionDirName(profile.loader, normalized, profile.version)
                    ?.let { candidates.add(it) }
            }
        val mcPrefix = "${profile.version.trim()}-"
        if (profile.version.isNotBlank() && pin.startsWith(mcPrefix)) {
            ZalithMappings.loaderVersionDirName(profile.loader, pin.removePrefix(mcPrefix), profile.version)
                ?.let { candidates.add(it) }
        }
        return candidates
    }

    /**
     * Tên hồ sơ đang ghim loader đúng bằng thư mục [versionId] TRONG
     * [gameHome] (Phase 15), hoặc null nếu không hồ sơ nào trỏ vào
     * gameHome đó ghim nó (thư mục loader cũ không còn được ghim thì
     * xoá được). Bản trùng tên ở gameHome khác không bị hồ sơ này chặn.
     * Chỉ đọc danh sách hồ sơ hiện có.
     */
    fun installedVersionPinningProfile(versionId: String, gameHome: File): String? {
        val id = versionId.trim()
        if (id.isEmpty()) return null
        return profilesForGameHome(gameHome)
            .firstOrNull { id in loaderDirNamesPinnedBy(it) }?.name
    }

    /** Như trên nhưng mặc định thư mục gốc — giữ chữ ký Phase 11/12 cho điểm gọi cũ. */
    fun installedVersionPinningProfile(versionId: String): String? =
        installedVersionPinningProfile(versionId, context.filesDir)

    /**
     * Tên hồ sơ đang dùng bản vanilla [versionId] trong [gameHome]
     * (`profile.version` trùng tên và hồ sơ trỏ vào đúng gameHome đó),
     * hoặc null. Dùng cho chip “Đang dùng” và câu chặn xoá/đổi tên
     * riêng theo từng instance (Phase 15).
     */
    fun installedVersionUsingProfile(versionId: String, gameHome: File): String? {
        val id = versionId.trim()
        if (id.isEmpty()) return null
        return profilesForGameHome(gameHome)
            .firstOrNull { it.version.trim() == id }?.name
    }

    /**
     * Mục [item] có đang là bản dùng của gameHome của nó không: hồ sơ
     * nào trỏ vào gameHome đó đang dùng đúng versionId này, hoặc (chỉ
     * thư mục gốc) `settings.selectedVersion` trùng khi hồ sơ đang
     * chọn dùng thư mục gốc/chưa có hồ sơ — đúng như Phase 11/12 cho
     * bản ở gốc, bản trùng tên trong instance của hồ sơ khác không bị
     * đánh dấu oan.
     */
    fun isInstalledVersionCurrent(item: InstalledVersionItem): Boolean {
        if (installedVersionUsingProfile(item.versionId, item.gameHome) != null) return true
        if (!isRootGameHome(item.gameHome)) return false
        val selected = selectedProfile
        if (selected != null && selected.isolated) return false
        return settings.selectedVersion.trim() == item.versionId.trim()
    }

    /**
     * Xoá thư mục phiên bản đã cài qua [AppFileManager] (chỉ thư mục
     * con trực tiếp trong `<gameHome>/versions/` của bản đó), ghi log
     * và toast dung lượng đã giải phóng; trả dung lượng đó hoặc null
     * khi bị chặn/thất bại. Chặn ở cả tầng controller (phòng khi UI đi
     * đường khác) theo tập đang dùng RIÊNG của gameHome đó (Phase 15,
     * xem [inUseVersionIdsForGameHome]): bản đang dùng của hồ sơ trỏ
     * vào gameHome này và loader hồ sơ đó ghim. Thư mục loader cũ không
     * còn hồ sơ nào trong gameHome đó ghim thì xoá được. Không đụng
     * libraries/assets dùng chung ngoài `versions/`.
     */
    /** Xoá bản ở thư mục gốc — chữ ký Phase 11/12 cũ, nay là trường hợp riêng của bản theo mục bên dưới. */
    fun deleteInstalledVersion(versionId: String): Long? =
        deleteInstalledVersion(versionId, context.filesDir)

    /** Xoá đúng mục đã chọn trên UI (đúng gameHome của mục đó, Phase 15). */
    fun deleteInstalledVersion(item: InstalledVersionItem): Long? =
        deleteInstalledVersion(item.versionId, item.gameHome)

    fun deleteInstalledVersion(versionId: String, gameHome: File): Long? {
        val id = versionId.trim()
        if (id.isEmpty()) {
            toast("Tên phiên bản trống nên chưa xoá được")
            log("Chặn xoá thư mục phiên bản: tên trống")
            return null
        }
        val sourceLabel = gameHomeSourceLabel(gameHome)
        val blockedIds = inUseVersionIdsForGameHome(gameHome)
        val usingProfile = installedVersionUsingProfile(id, gameHome)
            ?: if (isRootGameHome(gameHome) && id in blockedIds) {
                // Chặn bởi settings.selectedVersion toàn cục (hồ sơ đang
                // chọn dùng thư mục gốc hoặc chưa có hồ sơ) như Phase 11.
                selectedProfile?.name
            } else {
                null
            }
        if (id in blockedIds && usingProfile != null) {
            toast("Không xoá được $id: hồ sơ $usingProfile đang dùng bản này trong $sourceLabel. Hãy chọn bản khác cho hồ sơ đó trước.")
            log("Chặn xoá phiên bản đang dùng: $id ($sourceLabel, hồ sơ $usingProfile)")
            return null
        }
        val pinningProfile = installedVersionPinningProfile(id, gameHome)
        if (pinningProfile != null) {
            toast("Không xoá được $id: hồ sơ $pinningProfile đang ghim loader này trong $sourceLabel. Hãy bỏ ghim ở hồ sơ đó trước.")
            log("Chặn xoá loader đang được ghim: $id (hồ sơ $pinningProfile, $sourceLabel)")
            return null
        }
        if (id in blockedIds) {
            toast("Không xoá được $id: bản này đang được giữ trong $sourceLabel. Hãy chọn bản khác trước.")
            log("Chặn xoá phiên bản đang được giữ: $id ($sourceLabel)")
            return null
        }
        val versionsDir = if (isRootGameHome(gameHome)) {
            AppFileManager.dir(context, "versions")
        } else {
            File(gameHome, "versions")
        }
        val freed = AppFileManager.deleteInstalledVersionDir(versionsDir, id, blockedIds)
        if (freed == null) {
            toast("Chưa xoá được thư mục phiên bản $id trong $sourceLabel")
            log("Xoá thư mục phiên bản $id thất bại ($sourceLabel, không nằm trực tiếp trong versions/ hoặc đã bị chặn)")
            return null
        }
        log("Đã xoá thư mục phiên bản $id ($sourceLabel), giải phóng ${formatBytes(freed)}")
        toast("Đã xoá $id ($sourceLabel), giải phóng ${formatBytes(freed)}")
        return freed
    }

    // ---------- Phase 12: đổi tên / nhân bản phiên bản đã cài ----------

    /**
     * Đổi tên thư mục phiên bản đã cài qua [AppFileManager] (rename thư
     * mục + file `<id>.jar`/`<id>.json` bên trong, đích đã tồn tại thì
     * chặn không ghi đè) trong `<gameHome>/versions/` của bản đó.
     * Chặn trước ở controller theo tập đang dùng RIÊNG của gameHome đó
     * (Phase 15): bản đang dùng của hồ sơ trỏ vào gameHome này và
     * loader hồ sơ đó ghim — kèm thông báo rõ theo từng trường hợp;
     * tập chặn này cũng truyền xuống hàm thuần làm lớp thứ hai. Chỉ
     * khi đổi tên bản ở THƯ MỤC GỐC thành công mới cập nhật như Phase
     * 12: mọi hồ sơ đang dùng bản VANILLA này được trỏ sang tên mới, và
     * `settings.selectedVersion` nếu trùng (phòng thủ). Đổi tên bản
     * trong INSTANCE chỉ rename thư mục + file con, KHÔNG sửa hồ sơ
     * hay settings nào (Phase 15). Trả true khi đã đổi xong.
     */
    /** Đổi tên bản ở thư mục gốc — chữ ký Phase 12 cũ. */
    fun renameInstalledVersion(oldId: String, newIdRaw: String): Boolean =
        renameInstalledVersion(oldId, context.filesDir, newIdRaw)

    /** Đổi tên đúng mục đã chọn trên UI (đúng gameHome của mục đó, Phase 15). */
    fun renameInstalledVersion(item: InstalledVersionItem, newIdRaw: String): Boolean =
        renameInstalledVersion(item.versionId, item.gameHome, newIdRaw)

    fun renameInstalledVersion(oldId: String, gameHome: File, newIdRaw: String): Boolean {
        val old = oldId.trim()
        val new = newIdRaw.trim()
        if (old.isEmpty()) {
            toast("Tên phiên bản cũ trống nên chưa đổi tên được")
            log("Chặn đổi tên phiên bản: tên cũ trống")
            return false
        }
        val newError = AppFileManager.installedVersionIdError(new)
        if (newError != null) {
            toast("Chưa đổi tên được: $newError")
            log("Chặn đổi tên phiên bản $old: $newError")
            return false
        }
        if (old == new) {
            toast("Tên mới trùng tên cũ nên không có gì để đổi")
            log("Chặn đổi tên phiên bản $old: tên mới trùng tên cũ")
            return false
        }
        val sourceLabel = gameHomeSourceLabel(gameHome)
        val isRoot = isRootGameHome(gameHome)
        val blockedIds = inUseVersionIdsForGameHome(gameHome)
        val usingProfile = installedVersionUsingProfile(old, gameHome)
            ?: if (isRoot && old in blockedIds) selectedProfile?.name else null
        if (old in blockedIds && usingProfile != null) {
            toast("Không đổi tên được $old: hồ sơ $usingProfile đang dùng bản này trong $sourceLabel. Hãy chọn bản khác cho hồ sơ đó trước.")
            log("Chặn đổi tên phiên bản đang dùng: $old ($sourceLabel, hồ sơ $usingProfile)")
            return false
        }
        val pinningProfile = installedVersionPinningProfile(old, gameHome)
        if (pinningProfile != null) {
            toast("Không đổi tên được $old: hồ sơ $pinningProfile đang ghim loader này trong $sourceLabel. Hãy bỏ ghim ở hồ sơ đó trước.")
            log("Chặn đổi tên loader đang được ghim: $old (hồ sơ $pinningProfile, $sourceLabel)")
            return false
        }
        if (old in blockedIds) {
            toast("Không đổi tên được $old: bản này đang được giữ trong $sourceLabel. Hãy chọn bản khác trước.")
            log("Chặn đổi tên phiên bản đang được giữ: $old ($sourceLabel)")
            return false
        }
        val versionsDir = if (isRoot) {
            AppFileManager.dir(context, "versions")
        } else {
            File(gameHome, "versions")
        }
        val ok = AppFileManager.renameInstalledVersion(versionsDir, old, new, blockedIds)
        if (!ok) {
            toast("Chưa đổi tên được thư mục phiên bản $old trong $sourceLabel (tên đích đã tồn tại trong thư mục đó hoặc thư mục không nằm trực tiếp trong versions/)")
            log("Đổi tên phiên bản $old -> $new thất bại ($sourceLabel, đích đã tồn tại/bị chặn)")
            return false
        }
        // Phase 15: chỉ bản ở thư mục gốc mới trỏ lại hồ sơ/settings như
        // Phase 12; bản trong instance chỉ rename thư mục, không sửa
        // hồ sơ nào (kể cả hồ sơ sở hữu instance đó).
        var updatedProfiles = 0
        if (isRoot) {
            for (idx in profiles.indices) {
                if (profiles[idx].version.trim() == old) {
                    profiles[idx] = profiles[idx].copy(version = new)
                    updatedProfiles++
                }
            }
            if (updatedProfiles > 0) saveProfiles()
            if (settings.selectedVersion.trim() == old) {
                updateSettings {
                    selectedVersion = new
                    javaRuntime = suggestedJavaRuntime(new)
                }
            }
        }
        installedVersionRefreshTick++
        log(
            "Đã đổi tên phiên bản $old -> $new ($sourceLabel)" +
                if (updatedProfiles > 0) {
                    " (đã trỏ $updatedProfiles hồ sơ sang bản mới)"
                } else if (!isRoot) {
                    " (chỉ đổi thư mục trong instance, không sửa hồ sơ)"
                } else {
                    ""
                }
        )
        toast("Đã đổi tên phiên bản $old thành $new ($sourceLabel)")
        return true
    }

    /**
     * Nhân bản thư mục phiên bản [srcId] thành [newIdRaw] trong đúng
     * `<gameHome>/versions/` của nguồn (Phase 15: đích chỉ cần chưa
     * tồn tại trong thư mục đó, tên trùng ở gameHome khác không chặn)
     * trên scope IO sẵn có của controller (không progress bar; nút
     * Nhân bản khoá tạm qua [copyingInstalledVersionId] để khỏi bấm
     * chồng). Chặn ở cả controller lẫn hàm thuần khi tên xấu/trùng tên
     * cũ/đích đã tồn tại trong thư mục đó; file `.part` bị bỏ qua, file
     * `<srcId>.jar`/`.json` được chép thành `<newId>.*`. Xong thì tăng
     * [installedVersionRefreshTick] để VersionsScreen tính lại danh sách.
     */
    /** Nhân bản bản ở thư mục gốc — chữ ký Phase 12 cũ. */
    fun copyInstalledVersion(srcId: String, newIdRaw: String) =
        copyInstalledVersion(srcId, context.filesDir, newIdRaw)

    /** Nhân bản đúng mục đã chọn trên UI (đúng gameHome của mục đó, Phase 15). */
    fun copyInstalledVersion(item: InstalledVersionItem, newIdRaw: String) =
        copyInstalledVersion(item.versionId, item.gameHome, newIdRaw)

    fun copyInstalledVersion(srcId: String, gameHome: File, newIdRaw: String) {
        val src = srcId.trim()
        val new = newIdRaw.trim()
        if (copyingInstalledVersionId != null) {
            toast("Đang nhân bản $copyingInstalledVersionId rồi, hãy chờ xong đã")
            return
        }
        val newError = AppFileManager.installedVersionIdError(new)
        if (newError != null) {
            toast("Chưa nhân bản được: $newError")
            log("Chặn nhân bản phiên bản $src: $newError")
            return
        }
        if (src == new) {
            toast("Tên đích trùng tên nguồn nên chưa nhân bản được")
            log("Chặn nhân bản phiên bản $src: nguồn = đích")
            return
        }
        val sourceLabel = gameHomeSourceLabel(gameHome)
        val versionsDir = if (isRootGameHome(gameHome)) {
            AppFileManager.dir(context, "versions")
        } else {
            File(gameHome, "versions")
        }
        if (File(versionsDir, new).exists()) {
            toast("Đã có thư mục phiên bản $new trong $sourceLabel nên chưa nhân bản được")
            log("Chặn nhân bản phiên bản $src -> $new: đích đã tồn tại ($sourceLabel)")
            return
        }
        copyingInstalledVersionId = src
        copyingInstalledVersionGameHome = gameHome
        scope.launch(Dispatchers.IO) {
            val copied = AppFileManager.copyInstalledVersion(versionsDir, src, new)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                copyingInstalledVersionId = null
                copyingInstalledVersionGameHome = null
                if (copied < 0L) {
                    toast("Chưa nhân bản được phiên bản $src trong $sourceLabel (nguồn không có thật hoặc đích đã tồn tại trong thư mục đó)")
                    log("Nhân bản phiên bản $src -> $new thất bại ($sourceLabel)")
                } else {
                    installedVersionRefreshTick++
                    toast("Đã nhân bản $src thành $new ($sourceLabel, ${formatBytes(copied)})")
                    log("Đã nhân bản phiên bản $src -> $new ($sourceLabel), chép ${formatBytes(copied)}")
                }
            }
        }
    }

    // ---------- Phase 12: xuất/nhập hồ sơ zip v1 ----------

    /**
     * Xuất [profile] ra file zip người dùng chọn bằng SAF
     * (`CreateDocument "application/zip"`, uri do VersionsScreen truyền
     * vào) trên IO: xem `AppFileManager.exportProfileZip`. Gồm
     * `profile.json` + README + `version/` (thư mục
     * `versions/<profile.version>` nếu có trên máy lúc xuất);
     * mods/resourcepacks/shaders dùng chung không nằm trong zip.
     */
    fun exportProfileZipTo(profile: PlayerProfile, uri: Uri) {
        if (profileZipBusy) {
            toast("Đang xuất/nhập zip hồ sơ rồi, hãy chờ xong đã")
            return
        }
        profileZipBusy = true
        profileZipMessage = "Đang xuất hồ sơ ${profile.name} thành zip…"
        scope.launch(Dispatchers.IO) {
            try {
                val versionsDir = AppFileManager.dir(context, "versions")
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Không mở được file đích đã chọn")
                val written = output.use { AppFileManager.exportProfileZip(profile, versionsDir, it) }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    profileZipBusy = false
                    profileZipMessage =
                        "Đã xuất hồ sơ ${profile.name} (${formatBytes(written)}). " +
                            "Mods/resourcepacks/shaders dùng chung không nằm trong zip."
                    toast("Đã xuất zip hồ sơ ${profile.name}")
                    log("Đã xuất zip hồ sơ ${profile.name}: ${formatBytes(written)}")
                }
            } catch (e: CancellationException) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    profileZipBusy = false
                    profileZipMessage = "Đã huỷ xuất zip hồ sơ ${profile.name}."
                }
                throw e
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    profileZipBusy = false
                    profileZipMessage =
                        "Chưa xuất được zip hồ sơ ${profile.name} (lỗi ${e.javaClass.simpleName}). Hãy chọn lại file đích."
                    toast("Chưa xuất được zip hồ sơ ${profile.name}")
                    log("Xuất zip hồ sơ ${profile.name} lỗi: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    /**
     * Nhập hồ sơ từ zip v1 người dùng chọn bằng SAF
     * (`OpenDocument`, uri do VersionsScreen truyền vào) trên IO: xem
     * `AppFileManager.importProfileZip` (chặn zip-slip/entry lạ/quá
     * giới hạn, thư mục phiên bản đích đã tồn tại thì từ chối không
     * ghi đè). Nhập xong nếu trùng tên hồ sơ hiện có (không phân biệt
     * hoa thường) thì báo rõ, giữ nguyên hồ sơ cũ và dọn thư mục
     * phiên bản vừa giải nén nếu thư mục đó chưa có trước lần nhập;
     * ngược lại thêm hồ sơ vào danh sách và lưu bền.
     */
    fun importProfileZipFrom(uri: Uri) {
        if (profileZipBusy) {
            toast("Đang xuất/nhập zip hồ sơ rồi, hãy chờ xong đã")
            return
        }
        profileZipBusy = true
        profileZipMessage = "Đang nhập hồ sơ từ zip…"
        scope.launch(Dispatchers.IO) {
            try {
                val versionsDir = AppFileManager.dir(context, "versions")
                val versionIdsBefore = versionsDir.listFiles()
                    ?.filter { it.isDirectory }?.map { it.name }?.toSet().orEmpty()
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Không mở được file đã chọn")
                val imported = input.use { AppFileManager.importProfileZip(it, versionsDir) }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    profileZipBusy = false
                    if (imported == null) {
                        profileZipMessage =
                            "Chưa nhập được hồ sơ: zip không đúng định dạng ellen-profile v1, " +
                                "có entry lạ/đường dẫn nguy hiểm, quá giới hạn, hoặc thư mục phiên bản đích đã tồn tại."
                        toast("Nhập hồ sơ thất bại, hãy kiểm tra lại file zip")
                        log("Nhập hồ sơ từ zip thất bại (định dạng/entry/giới hạn/thư mục đích đã có)")
                        return@withContext
                    }
                    if (profiles.any { it.name.equals(imported.name.trim(), ignoreCase = true) }) {
                        val extractedId = imported.version.trim()
                        if (extractedId !in versionIdsBefore) {
                            AppFileManager.deleteInstalledVersionDir(versionsDir, extractedId, emptySet())
                        }
                        profileZipMessage =
                            "Đã có hồ sơ “${imported.name}” nên chưa nhập bản này — hồ sơ cũ giữ nguyên, không bị ghi đè."
                        toast("Đã có hồ sơ ${imported.name} nên chưa nhập được")
                        log("Chặn nhập hồ sơ trùng tên: ${imported.name} (giữ hồ sơ cũ)")
                        installedVersionRefreshTick++
                        return@withContext
                    }
                    profiles.add(imported)
                    saveProfiles()
                    installedVersionRefreshTick++
                    profileZipMessage =
                        "Đã nhập hồ sơ ${imported.name} (MC ${imported.version} • ${imported.loader.uppercase()})."
                    toast("Đã nhập hồ sơ ${imported.name}")
                    log(
                        "Đã nhập hồ sơ ${imported.name} từ zip " +
                            "(MC ${imported.version} • ${imported.loader}" +
                            imported.loaderVersion.trim().takeIf { it.isNotEmpty() }?.let { " = $it" }.orEmpty() +
                            ")"
                    )
                }
            } catch (e: CancellationException) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    profileZipBusy = false
                    profileZipMessage = "Đã huỷ nhập hồ sơ từ zip."
                }
                throw e
            } catch (e: Exception) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    profileZipBusy = false
                    profileZipMessage =
                        "Chưa nhập được hồ sơ (lỗi ${e.javaClass.simpleName}). Hãy chọn lại file zip ellen-profile."
                    toast("Nhập hồ sơ thất bại, hãy kiểm tra lại file zip")
                    log("Nhập hồ sơ từ zip lỗi: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    /**
     * Tải bản game vào thư mục game của hồ sơ đang chọn tại lúc bấm (Phase
     * 14): giá trị được chụp ngay khi gọi nên đổi hồ sơ giữa chừng không
     * làm file đang tải lạc sang thư mục của hồ sơ khác.
     */
    fun downloadVersionJar(versionId: String) =
        downloadVersionJar(versionId, selectedGameHome())

    /** Tải jar + json của [versionId] vào `<gameHome>/versions/<id>/` cho trước. */
    fun downloadVersionJar(versionId: String, gameHome: File) {
        if (downloads.any { it.name == "Minecraft $versionId" && it.status == "Đang tải" }) {
            toast("Đang tải Minecraft $versionId rồi")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                toast("Đang lấy link tải Minecraft $versionId từ Mojang…")
                val client = MojangClient.resolveClientJar(versionId)
                val dest = versionJar(versionId, gameHome)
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
