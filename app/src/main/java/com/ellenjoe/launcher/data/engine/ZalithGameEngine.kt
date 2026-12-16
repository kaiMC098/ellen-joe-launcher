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
 * (đăng nhập/đăng xuất) để hai nơi chọn cùng một tài khoản "mới nhất".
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
 * Adapter Ellen -> lõi Zalith: dựng Version/Account/LaunchConfig từ
 * [LaunchRequest] rồi mở GameActivity (tiến trình :game).
 *
 * GameHome dùng chính filesDir của Ellen để dùng lại cây
 * `versions/<id>/<id>.jar|json` hiện có (Zalith quy định
 * versions nằm dưới `<gameHome>/versions/`). VersionConfig được ghi đè
 * theo request (Java runtime nội bộ, UUID renderer, RAM MB, server,
 * tắt cách ly hồ sơ để thư mục game là filesDir).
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

            val gameHome = appContext.filesDir.absolutePath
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
                plan = plan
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
     * Dựng Account khởi chạy theo Phase 6: chế độ Microsoft + hồ sơ Room
     * còn hạn -> Account Microsoft dùng token thật (uniqueUUID giữ nguyên
     * để thư mục skin của Zalith khớp); hết hạn nhưng còn refresh token và
     * Client ID -> thử làm mới một lần (giới hạn 15 giây, đồng bộ vì
     * `launch()` là hợp đồng đồng bộ sẵn có) rồi mới quyết định; mọi
     * trường hợp còn lại -> LOCAL offline như trước, kèm log (không log
     * token: chỉ ghi tên tài khoản + loại lỗi).
     */
    private fun buildLaunchAccount(
        appContext: Context,
        accountMode: String,
        clientId: String,
        plan: LaunchPlan
    ): Account {
        val now = System.currentTimeMillis()
        val stored = if (ZalithMappings.isMicrosoftAccountMode(accountMode)) {
            loadStoredMicrosoftAccount(appContext)
        } else {
            null
        }
        val usable = ZalithMappings.usableMicrosoftAccount(accountMode, stored, now)
        val resolvedStored = usable ?: if (
            stored != null && clientId.isNotBlank() && stored.refreshToken.isUsableRefreshToken()
        ) {
            Logger.info(
                TAG,
                "Microsoft access token expired/expiring for ${stored.username}; " +
                    "trying refresh-token renewal before launch"
            )
            refreshStoredMicrosoftAccount(stored)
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

    /** Đọc tài khoản Microsoft đã lưu mới nhất từ Room (chạy IO, có timeout ngắn). */
    private fun loadStoredMicrosoftAccount(
        appContext: Context
    ): ZalithMappings.StoredMicrosoftAccount? = try {
        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(3_000) {
                val all = AppDatabase.getInstance(appContext).accountDao().getAllAccounts()
                ZalithMappings.pickStoredMicrosoftAccount(
                    all.filter { it.accountType == AccountType.MICROSOFT.tag }
                        .map { it.toStoredMicrosoftSnapshot() }
                )
            }
        }
    } catch (e: Throwable) {
        Logger.warning(
            TAG,
            "Could not read stored Microsoft account (${e.javaClass.simpleName}); offline fallback"
        )
        null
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
                runCatching { AccountsManager.suspendSaveAccount(refreshed) }
                    .onFailure {
                        Logger.warning(
                            TAG,
                            "Refreshed Microsoft token but Room save failed: ${it.javaClass.simpleName}"
                        )
                    }
                refreshed.toStoredMicrosoftSnapshot()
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
