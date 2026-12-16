/*
 * Ellen Joe Launcher — Phase 2 integration (see docs/ZALITH_INTEGRATION.md).
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License for more details.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.ellenjoe.launcher.data.engine

import android.content.Context
import com.ellenjoe.launcher.data.PlayerProfile
import com.ellenjoe.launcher.data.PlayerProfileStore
import com.ellenjoe.launcher.data.SettingsStore
import com.ellenjoe.launcher.data.decodePlayerProfiles
import com.ellenjoe.launcher.ui.GameActivity
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.context.GlobalContext
import com.movtery.zalithlauncher.database.AppDatabase
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountType
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.microsoft.AuthType
import com.movtery.zalithlauncher.game.account.microsoft.microsoftAuthAsync
import com.movtery.zalithlauncher.game.account.wardrobe.SkinModelType
import com.movtery.zalithlauncher.game.launch.LaunchConfig
import com.movtery.zalithlauncher.game.version.installed.SettingState
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.ui.screens.content.elements.QuickPlay
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.TLSSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

/**
 * Khởi tạo nền tối thiểu của Zalith ở tiến trình chính (khớp
 * ZLApplication.onCreate của bản gốc ở mức cần cho adapter + đăng nhập):
 * GlobalContext + PathManager + TLSSecurity + Logger +
 * AccountsManager/Room (Phase 6). GameActivity tự khởi tạo lại độc lập
 * trong tiến trình :game. Mọi bước tự chạy lại an toàn (idempotent).
 */
internal fun ensureZalithMainProcessInit(appContext: Context) {
    try {
        @Suppress("UNUSED_EXPRESSION")
        GlobalContext
    } catch (_: IllegalStateException) {
        runCatching { GlobalContext = appContext }
    }
    runCatching { PathManager.refreshPaths(appContext) }
    runCatching { TLSSecurity.install() }
    runCatching { Logger.initialize(appContext) }
    runCatching { AccountsManager.initialize(appContext) }
}

/**
 * Chụp nhanh một Account Microsoft trong Room thành bản thuần cho
 * [ZalithMappings]. Dùng chung bởi engine (tiến trình chính) và AppController
 * (đăng nhập/đăng xuất/danh sách tài khoản Phase 10).
 */
internal fun Account.toStoredMicrosoftSnapshot(): ZalithMappings.StoredMicrosoftAccount =
    ZalithMappings.StoredMicrosoftAccount(
        uniqueUUID = uniqueUUID,
        username = username,
        profileId = profileId,
        accessToken = accessToken,
        expiresAt = expiresAt,
        clientToken = clientToken,
        refreshToken = refreshToken,
        xUid = xUid,
        skinModelTypeName = skinModelType.name
    )

/**
 * Phase 10: chụp một Account bất kỳ trong Room thành snapshot chung (kèm
 * tag loại thật) để hàm chọn thuần phân biệt Microsoft/Local. Dùng chung
 * bởi engine (chọn account khởi chạy) và AppController (danh sách tài khoản).
 */
internal fun Account.toStoredAccountSnapshot(): ZalithMappings.StoredAccountSnapshot =
    ZalithMappings.StoredAccountSnapshot(
        uniqueUUID = uniqueUUID,
        username = username,
        profileId = profileId,
        accountTypeTag = accountType.orEmpty(),
        expiresAt = expiresAt,
        accessToken = accessToken,
        clientToken = clientToken,
        refreshToken = refreshToken,
        xUid = xUid,
        skinModelTypeName = skinModelType.name
    )

/**
 * Adapter Ellen -> lõi Zalith: dựng Version/Account/LaunchConfig từ
 * [LaunchRequest] rồi mở GameActivity (tiến trình :game).
 *
 * GameHome mặc định dùng chính filesDir của Ellen để dùng lại cây
 * `versions/<id>/<id>.jar|json` hiện có (Zalith quy định
 * versions nằm dưới `<gameHome>/versions/`). Phase 14: hồ sơ đang chọn
 * isolated thì gameHome là `filesDir/instances/<tên đã chuẩn hoá>/` qua
 * [ZalithMappings.resolveGameHome] (tạo sẵn versions/mods/saves/
 * resourcepacks/shaderpacks trong instance trước khi nạp version), hồ sơ
 * không isolated giữ nguyên filesDir. VersionConfig được ghi đè theo
 * request (Java runtime nội bộ, UUID renderer, RAM MB, server, tắt cách
 * ly theo thư mục phiên bản của Zalith để thư mục game là gameHome đã
 * phân giải — cách ly Phase 14 nằm ở mức gameHome).
 */
class ZalithGameEngine(private val context: Context) : GameEngine {

    override val name: String = "Zalith (GPL-3.0)"

    override fun launch(request: LaunchRequest): LaunchResult {
        return try {
            val appContext = context.applicationContext
            ensureZalithMainProcessInit(appContext)

            // Cài đặt đã lưu đọc một lần ở tiến trình chính (Phase 6 đã làm vậy
            // cho tài khoản): Phase 7 dùng tiếp để điền các trường overlay cảm
            // ứng còn null trong request và tra bản loader ghim của hồ sơ khi
            // request để trống — HomeScreen giữ nguyên không sửa.
            val appSettings = runCatching { SettingsStore(appContext).load() }.getOrNull()
            // Phase 7/9: hồ sơ được chọn (theo profileName của request) tra một
            // lần ở tiến trình chính để phân giải bản loader ghim, JVM args và
            // server chơi nhanh của hồ sơ khi request để trống — HomeScreen
            // giữ nguyên không sửa (nó truyền serverAddress = null như cũ).
            val profile = loadProfileForRequest(appContext, request)
            val effectiveRequest = request.copy(
                loaderVersion = ZalithMappings.resolvePinnedLoaderVersion(
                    requestedLoaderVersion = request.loaderVersion,
                    profileLoaderVersion = profile?.loaderVersion,
                    requestLoader = request.loader,
                    profileLoader = profile?.loader
                ),
                jvmArgs = ZalithMappings.resolveProfileJvmArgs(
                    requestedJvmArgs = request.jvmArgs,
                    profileJvmArgs = profile?.jvmArgs
                ),
                serverAddress = ZalithMappings.resolveProfileServerAddress(
                    requested = request.serverAddress,
                    profileServerAddress = profile?.serverAddress
                ),
                ctlSize = request.ctlSize ?: appSettings?.ctlSize,
                ctlOpacity = request.ctlOpacity ?: appSettings?.ctlOpacity,
                joySide = request.joySide ?: appSettings?.joySide,
                showJoystick = request.showJoystick ?: appSettings?.showJoystick,
                showCtlButtons = request.showCtlButtons ?: appSettings?.showCtlButtons,
                // Phase 8: offset cụm + sensitivity/gamepad cũng điền từ
                // cài đặt đã lưu khi tầng gọi để null, để GameActivity ở
                // tiến trình :game không phải đọc lại SettingsStore.
                joyOffsetX = request.joyOffsetX ?: appSettings?.joyOffsetX,
                joyOffsetY = request.joyOffsetY ?: appSettings?.joyOffsetY,
                btnOffsetX = request.btnOffsetX ?: appSettings?.btnOffsetX,
                btnOffsetY = request.btnOffsetY ?: appSettings?.btnOffsetY,
                touchSensitivity = request.touchSensitivity ?: appSettings?.touchSensitivity,
                padDeadzone = request.padDeadzone ?: appSettings?.padDeadzone,
                padVibration = request.padVibration ?: appSettings?.padVibration,
                // Phase 9: driver đồ hoạ chi tiết điền từ cài đặt đã lưu khi
                // tầng gọi để null (cùng mẫu Phase 7/8 cho ctl/offset).
                vulkanDriver = request.vulkanDriver ?: appSettings?.vulkanDriver,
                zinkPreferSystemDriver = request.zinkPreferSystemDriver
                    ?: appSettings?.zinkPreferSystemDriver,
                sfpewPluginLayer = request.sfpewPluginLayer ?: appSettings?.sfpewPluginLayer,
                sfpewRelaxedContext = request.sfpewRelaxedContext ?: appSettings?.sfpewRelaxedContext
            )
            val plan = ZalithMappings.buildPlan(effectiveRequest)

            // Phase 14: gameHome theo hồ sơ đang chọn (tra theo profileName
            // ở trên). Không isolated/không tìm thấy hồ sơ -> filesDir như
            // trước; isolated -> instances/<tên đã chuẩn hoá>/ và tạo sẵn
            // các thư mục con chuẩn trong instance trước khi nạp version
            // (instance trống thì loadVersion báo chưa có bản game và
            // AppController.downloadVersionJar tải vào đúng instance này).
            // Không tự di chuyển hay khoá dữ liệu ở thư mục gốc.
            val gameHomeFile = profile?.let {
                ZalithMappings.resolveGameHome(appContext.filesDir, it)
            } ?: appContext.filesDir
            if (profile?.isolated == true) {
                for (subDir in listOf("versions", "mods", "saves", "resourcepacks", "shaderpacks")) {
                    File(gameHomeFile, subDir).mkdirs()
                }
            }

            val gameHome = gameHomeFile.absolutePath
            val version = VersionsManager.loadVersion(gameHome, plan.version)
                ?: return LaunchResult.Failed(
                    "Chưa có bản game ${plan.version} trong máy. Hãy bấm “Tải bản này” trước rồi thử lại."
                )

            val jar = version.getClientJar()
            val json = File(version.getVersionPath(), "${plan.version}.json")
            if (!jar.exists() || jar.length() == 0L) {
                return LaunchResult.Failed("Thiếu file game ${jar.name}. Hãy tải lại bản ${plan.version}.")
            }
            if (!json.exists()) {
                return LaunchResult.Failed(
                    "Thiếu file mô tả ${plan.version}.json. Hãy tải lại bản ${plan.version} để engine đọc được thư viện."
                )
            }

            version.getVersionConfig().apply {
                javaRuntime = plan.internalJavaRuntime
                renderer = plan.rendererUuid
                ramAllocation = plan.ramMb
                // Phase 9: đúng các trường VersionConfig mà Zalith đọc lúc
                // launch — GameLauncher lấy jvmArgs của version trước
                // GameSettings.jvmArgs toàn cục; driver qua Version.getDriver();
                // ba SettingState dưới đây có FOLLOW_GLOBAL -> shim
                // RendererSettings ở tiến trình :game (GameActivity đặt từ
                // extras), đặt ENABLE/DISABLE ở đây để đường vanilla không
                // phụ thuộc shim. Bản loader được GameActivity áp lại từ
                // extras lên VersionConfig của nó trước launch.
                jvmArgs = plan.jvmArgs
                serverIp = plan.serverAddress ?: ""
                driver = plan.vulkanDriver
                sfpewPluginLayer = if (plan.sfpewPluginLayer) {
                    SettingState.ENABLE
                } else {
                    SettingState.DISABLE
                }
                sfpewRelaxedContext = if (plan.sfpewRelaxedContext) {
                    SettingState.ENABLE
                } else {
                    SettingState.DISABLE
                }
                zinkPreferSystemDriver = if (plan.zinkPreferSystemDriver) {
                    SettingState.ENABLE
                } else {
                    SettingState.DISABLE
                }
                // Phase 14: tắt cách ly *theo thư mục phiên bản* của Zalith
                // (getGameDir() sẽ thành versions/<id>/) để thư mục game là
                // gameHome đã phân giải ở trên — instance Phase 14 khi bật.
                isolationType = SettingState.DISABLE
            }
            // Phase 9 quick-play đúng đường Zalith: LaunchConfig không có
            // trường quick-play riêng (chỉ version+account); Server được gắn
            // vào Version.quickPlaySingle (Parcelize) và VersionConfig.serverIp
            // ở trên. LaunchArgs ưu tiên quickPlaySingle, trống mới dùng
            // serverIp — cả hai đều dẫn tới --quickPlayMultiplayer hoặc
            // --server/--port tuỳ cờ của bản game. Server rỗng -> null như cũ.
            version.quickPlaySingle = plan.serverAddress?.let { QuickPlay.Server(it) }

            // Phase 6 wiring: accountMode/Client ID đọc trực tiếp từ
            // SettingsStore (HomeScreen chỉ truyền offlineName trong
            // LaunchRequest như cũ — không sửa HomeScreen). Chế độ Microsoft
            // + hồ sơ đã lưu còn hạn thì dựng Account kiểu Microsoft với
            // token thật để GameLauncher dùng ${auth_access_token} chơi
            // online; thiếu/hết hạn (kể cả thử refresh thất bại) thì rơi về
            // LOCAL offline đúng như trước Phase 6.
            // (appSettings đã đọc ở đầu launch() cho cả Phase 7.)
            val clientId = appSettings?.microsoftClientId?.trim().orEmpty()
            if (clientId.isNotEmpty()) {
                BuildKeys.OAUTH_CLIENT_ID = clientId
            }
            val account = buildLaunchAccount(
                appContext = appContext,
                accountMode = appSettings?.accountMode.orEmpty(),
                clientId = clientId,
                plan = plan,
                // Phase 10: người dùng chọn tài khoản nào trong danh sách thì
                // engine dùng đúng người đó (profileId Microsoft mong muốn +
                // uniqueUUID Local đang dùng), thay vì luôn lấy mới nhất.
                desiredMicrosoftProfileId = appSettings?.microsoftProfileId.orEmpty(),
                desiredLocalUniqueUUID = appSettings?.localUniqueUUID.orEmpty()
            )

            // Loader được cài/điểm danh ở GameActivity (tiến trình :game, IO):
            // adapter đồng bộ này chỉ truyền yêu cầu kèm intent, không tải mạng.
            val intent = GameActivity.createIntent(
                appContext,
                LaunchConfig(version, account),
                loader = plan.loader,
                loaderVersion = plan.loaderVersion,
                ctlSize = plan.ctlSize,
                ctlOpacity = plan.ctlOpacity,
                joySide = plan.joySide,
                showJoystick = plan.showJoystick,
                showCtlButtons = plan.showCtlButtons,
                joyOffsetX = plan.joyOffsetX,
                joyOffsetY = plan.joyOffsetY,
                btnOffsetX = plan.btnOffsetX,
                btnOffsetY = plan.btnOffsetY,
                touchSensitivity = plan.touchSensitivity,
                padDeadzone = plan.padDeadzone,
                padVibration = plan.padVibration,
                // Phase 9: JVM args/server/driver xuống GameActivity qua
                // intent extras như ctl Phase 7/8 (shim ở :game là in-memory,
                // đọc lại SettingsStore đa tiến trình không bền).
                jvmArgs = plan.jvmArgs,
                serverAddress = plan.serverAddress,
                vulkanDriver = plan.vulkanDriver,
                zinkPreferSystemDriver = plan.zinkPreferSystemDriver,
                sfpewPluginLayer = plan.sfpewPluginLayer,
                sfpewRelaxedContext = plan.sfpewRelaxedContext
            )
            appContext.startActivity(intent)
            Logger.info(TAG, "Launch requested: MC ${plan.version} (${plan.loader}" +
                "${plan.loaderVersion.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""}), " +
                "runtime=${plan.internalJavaRuntime}, renderer=${plan.rendererUuid}, ram=${plan.ramMb}MB, " +
                "driver=${plan.vulkanDriver}, jvmArgsCustom=${plan.jvmArgs.isNotBlank()}, " +
                "quickPlay=${plan.serverAddress != null}, " +
                "account=${account.username} type=${account.accountType}")
            LaunchResult.Started
        } catch (e: Throwable) {
            Logger.error(TAG, "Failed to start Zalith engine", e)
            LaunchResult.Failed("Không mở được game: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /**
     * Phase 7/9: tra hồ sơ đã lưu (`PlayerProfileStore`) theo `profileName`
     * của request — đúng hồ sơ HomeScreen đang chọn — để phân giải bản
     * loader ghim (Phase 7), JVM args và server chơi nhanh của hồ sơ
     * (Phase 9) ở tiến trình chính bằng các hàm thuần của
     * [ZalithMappings]. Không có hồ sơ/lỗi đọc thì trả null để tầng trên
     * giữ nguyên giá trị của request (loader mới nhất / không JVM args
     * tuỳ chỉnh / vào menu chính như trước), chỉ ghi log tên lỗi.
     */
    private fun loadProfileForRequest(appContext: Context, request: LaunchRequest): PlayerProfile? {
        val profileName = request.profileName.trim()
        if (profileName.isEmpty()) return null
        return runCatching {
            val prefs = appContext.getSharedPreferences(
                PlayerProfileStore.PREFS_NAME, Context.MODE_PRIVATE
            )
            val profiles = decodePlayerProfiles(
                prefs.getString(PlayerProfileStore.KEY_PROFILES_JSON, null)
            )
            profiles.firstOrNull { it.name == profileName }
        }.onFailure {
            Logger.warning(
                TAG,
                "Could not load profile $profileName for launch resolution " +
                    "(${it.javaClass.simpleName}); falling back to request values"
            )
        }.getOrNull()
    }

    /**
     * Dựng Account khởi chạy theo Phase 6 + Phase 10: chế độ Microsoft +
     * hồ sơ Room còn hạn -> Account Microsoft dùng token thật (uniqueUUID
     * giữ nguyên để thư mục skin của Zalith khớp); hết hạn nhưng còn refresh
     * token và Client ID -> thử làm mới một lần (giới hạn 15 giây, đồng bộ vì
     * `launch()` là hợp đồng đồng bộ sẵn có) rồi mới quyết định; mọi trường
     * hợp còn lại -> LOCAL offline như trước, kèm log (không log token: chỉ
     * ghi tên tài khoản + loại lỗi).
     *
     * Phase 10 thay bước "lấy Microsoft mới nhất" bằng hàm thuần
     * [ZalithMappings.pickPreferredMicrosoftAccount] với profileId người dùng
     * đã chọn trong settings: đúng người đó còn hạn thì thắng, không khớp thì
     * Microsoft mới nhất còn hạn, tất cả hết hạn thì null rồi đi đường refresh
     * cũ với ứng viên [ZalithMappings.pickMicrosoftRefreshCandidate] (đúng
     * người đã chọn trước, kể cả hết hạn). Ở nhánh LOCAL, nếu Room có tài
     * khoản Local đang dùng khớp `uniqueUUID`/tên offline thì dùng lại chính
     * account đó (uniqueUUID ổn định để `Account.getSkinFile()` khớp file skin
     * đã lưu cho OfflineYggdrasilServer); không có thì giữ nguyên account
     * offline tạm của các phase trước.
     */
    private fun buildLaunchAccount(
        appContext: Context,
        accountMode: String,
        clientId: String,
        plan: LaunchPlan,
        desiredMicrosoftProfileId: String = "",
        desiredLocalUniqueUUID: String = ""
    ): Account {
        val now = System.currentTimeMillis()
        val snapshots = loadStoredAccountSnapshots(appContext)
        // Phase 10: người thắng dùng thẳng được (hoặc null nếu tất cả hết hạn).
        val preferred = ZalithMappings.pickPreferredMicrosoftAccount(
            snapshots, desiredMicrosoftProfileId, now
        )
        val stored = preferred?.let { ZalithMappings.snapshotToStoredMicrosoftAccount(it) }
        val usable = ZalithMappings.usableMicrosoftAccount(accountMode, stored, now)
        // Không có người dùng thẳng được: chỉ khi đó mới thử refresh đúng
        // ứng viên Phase 6 (người đã chọn hết hạn trước, rồi mới nhất).
        // Chế độ Offline không bao giờ đi đường refresh này (như Phase 6:
        // stored chỉ nạp ở chế độ Microsoft) — tránh một lần gọi mạng thừa
        // trước khi chơi offline bằng token Microsoft đã hết hạn.
        val refreshCandidate = if (
            usable == null && ZalithMappings.isMicrosoftAccountMode(accountMode)
        ) {
            ZalithMappings.pickMicrosoftRefreshCandidate(snapshots, desiredMicrosoftProfileId)
                ?.let { ZalithMappings.snapshotToStoredMicrosoftAccount(it) }
        } else {
            null
        }
        val resolvedStored = usable ?: if (
            refreshCandidate != null && clientId.isNotBlank() &&
            refreshCandidate.refreshToken.isUsableRefreshToken()
        ) {
            Logger.info(
                TAG,
                "Microsoft access token expired/expiring for ${refreshCandidate.username}; " +
                    "trying refresh-token renewal before launch"
            )
            refreshStoredMicrosoftAccount(refreshCandidate)
        } else {
            null
        }
        val resolved = ZalithMappings.resolveLaunchAccount(
            accountMode = accountMode,
            stored = resolvedStored,
            nowMillis = System.currentTimeMillis(),
            offlineName = plan.accountName,
            offlineUuid = plan.accountUuid
        )
        if (ZalithMappings.isMicrosoftAccountMode(accountMode) && !resolved.isMicrosoft) {
            Logger.warning(
                TAG,
                "Microsoft mode but no usable stored account " +
                    "(stored=${stored != null}, renewed=${resolvedStored != null}); " +
                    "falling back to offline LOCAL ${plan.accountName}. " +
                    "Log in again on the Account screen if this persists."
            )
        }
        return if (resolved.isMicrosoft) {
            Account(
                uniqueUUID = resolvedStored?.uniqueUUID?.takeIf { it.isNotBlank() }
                    ?: UUID.randomUUID().toString().lowercase(),
                username = resolved.username,
                profileId = resolved.profileId,
                accessToken = resolved.accessToken,
                expiresAt = resolved.expiresAt,
                clientToken = resolved.clientToken,
                refreshToken = resolved.refreshToken,
                xUid = resolved.xUid,
                accountType = AccountType.MICROSOFT.tag,
                skinModelType = parseSkinModelType(resolvedStored?.skinModelTypeName)
            )
        } else {
            // Phase 10: dùng lại Local đã lưu đang dùng nếu có — uniqueUUID
            // ổn định là điều kiện để LaunchArgs tìm thấy file skin
            // (<DIR_ACCOUNT_SKIN>/<uniqueUUID>.png) và nạp OfflineYggdrasil.
            val local = ZalithMappings.pickActiveLocalAccount(
                snapshots, desiredLocalUniqueUUID, plan.accountName
            )
            if (local != null) {
                val localName = ZalithMappings.sanitizeAccountName(local.username)
                Account(
                    uniqueUUID = local.uniqueUUID.takeIf { it.isNotBlank() }
                        ?: UUID.randomUUID().toString().lowercase(),
                    username = localName,
                    profileId = local.profileId.trim()
                        .ifBlank { ZalithMappings.offlineUuid(localName) },
                    accessToken = "0",
                    clientToken = "0",
                    refreshToken = "0",
                    accountType = AccountType.LOCAL.tag,
                    skinModelType = parseSkinModelType(local.skinModelTypeName)
                )
            } else {
                Account(
                    username = plan.accountName,
                    profileId = plan.accountUuid,
                    accessToken = "0",
                    clientToken = "0",
                    refreshToken = "0",
                    accountType = AccountType.LOCAL.tag
                )
            }
        }
    }

    /** Đọc mọi tài khoản đã lưu trong Room thành snapshot (chạy IO, timeout ngắn). */
    private fun loadStoredAccountSnapshots(
        appContext: Context
    ): List<ZalithMappings.StoredAccountSnapshot> = try {
        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(3_000) {
                AppDatabase.getInstance(appContext).accountDao().getAllAccounts()
                    .map { it.toStoredAccountSnapshot() }
            } ?: emptyList()
        }
    } catch (e: Throwable) {
        Logger.warning(
            TAG,
            "Could not read stored accounts (${e.javaClass.simpleName}); offline fallback"
        )
        emptyList()
    }

    /**
     * Làm mới access token bằng refresh token qua đúng chuỗi Zalith đã chép
     * (Microsoft -> XBL -> XSTS -> Minecraft -> hồ sơ) rồi lưu lại Room.
     * Chỉ gọi khi token cũ đã hết hạn/sắp hết; thất bại thì trả null để
     * tầng trên rơi về LOCAL, không xoá hồ sơ đã lưu.
     */
    private fun refreshStoredMicrosoftAccount(
        stored: ZalithMappings.StoredMicrosoftAccount
    ): ZalithMappings.StoredMicrosoftAccount? = try {
        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(15_000) {
                val refreshed = microsoftAuthAsync(
                    AuthType.Refresh,
                    stored.refreshToken,
                    stored.accessToken
                ) { _ -> }
                // Phase 10: chuỗi token giữ nguyên, nhưng nếu hồ sơ trả về
                // đúng profileId đã refresh thì giữ uniqueUUID của hàng đã
                // lưu — tránh nhân đôi hàng trùng profileId mỗi lần refresh
                // và giữ liên kết file skin/cape theo uniqueUUID. Authenticator
                // chỉ tái dùng uniqueUUID khi AccountsManager trong RAM đã
                // nạp account đó, điều kiện này không đảm bảo ở tiến trình chính.
                val toSave = if (
                    stored.uniqueUUID.isNotBlank() &&
                    ZalithMappings.profileIdsMatch(refreshed.profileId, stored.profileId)
                ) {
                    refreshed.copy(uniqueUUID = stored.uniqueUUID)
                } else {
                    refreshed
                }
                runCatching { AccountsManager.suspendSaveAccount(toSave) }
                    .onFailure {
                        Logger.warning(
                            TAG,
                            "Refreshed Microsoft token but Room save failed: ${it.javaClass.simpleName}"
                        )
                    }
                toSave.toStoredMicrosoftSnapshot()
            }
        }
    } catch (e: Throwable) {
        Logger.warning(
            TAG,
            "Microsoft token refresh before launch failed (${e.javaClass.simpleName}); offline fallback"
        )
        null
    }

    private fun String.isUsableRefreshToken(): Boolean =
        isNotBlank() && !equals("0") && !equals("None", ignoreCase = true) &&
            !equals("NULL", ignoreCase = true)

    private fun parseSkinModelType(name: String?): SkinModelType =
        runCatching { SkinModelType.valueOf(name.orEmpty().uppercase()) }
            .getOrDefault(SkinModelType.NONE)

    private companion object {
        const val TAG = "ZalithGameEngine"
    }
}
