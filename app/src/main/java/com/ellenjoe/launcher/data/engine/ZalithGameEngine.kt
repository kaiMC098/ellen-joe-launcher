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
import com.ellenjoe.launcher.ui.GameActivity
import com.movtery.zalithlauncher.context.GlobalContext
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountType
import com.movtery.zalithlauncher.game.launch.LaunchConfig
import com.movtery.zalithlauncher.game.version.installed.SettingState
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.logging.Logger
import java.io.File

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
            val plan = ZalithMappings.buildPlan(request)
            val appContext = context.applicationContext
            ensureZalithInit(appContext)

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
                serverIp = plan.serverAddress ?: ""
                isolationType = SettingState.DISABLE
            }

            val account = Account(
                username = plan.accountName,
                profileId = plan.accountUuid,
                accessToken = "0",
                clientToken = "0",
                refreshToken = "0",
                accountType = AccountType.LOCAL.tag
            )

            // Loader được cài/điểm danh ở GameActivity (tiến trình :game, IO):
            // adapter đồng bộ này chỉ truyền yêu cầu kèm intent, không tải mạng.
            val intent = GameActivity.createIntent(
                appContext,
                LaunchConfig(version, account),
                loader = plan.loader,
                loaderVersion = plan.loaderVersion
            )
            appContext.startActivity(intent)
            Logger.info(TAG, "Launch requested: MC ${plan.version} (${plan.loader}" +
                "${plan.loaderVersion.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""}), " +
                "runtime=${plan.internalJavaRuntime}, renderer=${plan.rendererUuid}, ram=${plan.ramMb}MB, " +
                "account=${plan.accountName}")
            LaunchResult.Started
        } catch (e: Throwable) {
            Logger.error(TAG, "Failed to start Zalith engine", e)
            LaunchResult.Failed("Không mở được game: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /**
     * Khởi tạo nền tối thiểu của Zalith ở tiến trình chính (khớp
     * ZLApplication.onCreate của bản gốc ở mức cần cho adapter):
     * GlobalContext + PathManager + Logger. GameActivity tự khởi tạo
     * lại độc lập trong tiến trình :game.
     */
    private fun ensureZalithInit(appContext: Context) {
        try {
            @Suppress("UNUSED_EXPRESSION")
            GlobalContext
        } catch (_: IllegalStateException) {
            runCatching { GlobalContext = appContext }
        }
        runCatching { PathManager.refreshPaths(appContext) }
        runCatching { Logger.initialize(appContext) }
    }

    private companion object {
        const val TAG = "ZalithGameEngine"
    }
}
