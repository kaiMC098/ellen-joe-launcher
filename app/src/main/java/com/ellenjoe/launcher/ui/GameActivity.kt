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

package com.ellenjoe.launcher.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.view.MotionEvent
import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.SettingsStore
import com.ellenjoe.launcher.data.engine.ForgeLikeCandidate
import com.ellenjoe.launcher.data.engine.ZalithMappings
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import com.ellenjoe.launcher.ui.theme.EllenJoeTheme
import com.google.gson.JsonParser
import com.jakewharton.processphoenix.ProcessPhoenix
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.movtery.zalithlauncher.bridge.LoggerBridge
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.components.Components
import com.movtery.zalithlauncher.components.InstallableItem
import com.movtery.zalithlauncher.components.UnpackComponentsTask
import com.movtery.zalithlauncher.components.jre.Jre
import com.movtery.zalithlauncher.components.jre.UnpackJnaTask
import com.movtery.zalithlauncher.components.jre.UnpackJreTask
import com.movtery.zalithlauncher.context.GlobalContext
import com.movtery.zalithlauncher.context.refreshContext
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.coroutine.TaskFlowExecutor
import com.movtery.zalithlauncher.coroutine.TaskLogOutput
import com.movtery.zalithlauncher.coroutine.addTask
import com.movtery.zalithlauncher.coroutine.buildPhase
import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.FabricLikeVersion
import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.fabric.FabricVersion
import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.fabric.FabricVersions
import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.quilt.QuiltVersion
import com.movtery.zalithlauncher.game.addons.modloader.fabriclike.quilt.QuiltVersions
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.ForgeLikeVersion
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.forge.ForgeVersion
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.forge.ForgeVersions
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.neoforge.NeoForgeVersion
import com.movtery.zalithlauncher.game.addons.modloader.forgelike.neoforge.NeoForgeVersions
import com.movtery.zalithlauncher.game.download.game.GameDownloadInfo
import com.movtery.zalithlauncher.game.download.game.fabric.getFabricLikeCompleterTask
import com.movtery.zalithlauncher.game.download.game.fabric.getFabricLikeDownloadTask
import com.movtery.zalithlauncher.game.download.game.forge.getForgeLikeAnalyseTask
import com.movtery.zalithlauncher.game.download.game.forge.getForgeLikeDownloadTask
import com.movtery.zalithlauncher.game.download.game.forge.getForgeLikeInstallTask
import com.movtery.zalithlauncher.game.download.game.forge.isNeoForge
import com.movtery.zalithlauncher.game.download.game.forge.targetTempForgeLikeInstaller
import com.movtery.zalithlauncher.game.download.game.mergeGameJson
import com.movtery.zalithlauncher.game.input.EfficientAndroidLWJGLKeycode
import com.movtery.zalithlauncher.game.input.LWJGLCharSender
import com.movtery.zalithlauncher.game.launch.GameLauncher
import com.movtery.zalithlauncher.game.launch.GameService
import com.movtery.zalithlauncher.game.launch.LaunchConfig
import com.movtery.zalithlauncher.game.launch.MCOptions
import com.movtery.zalithlauncher.game.launch.handler.AbstractHandler
import com.movtery.zalithlauncher.game.launch.handler.HandlerType
import com.movtery.zalithlauncher.game.launch.loadLanguage
import com.movtery.zalithlauncher.game.plugin.PluginLoader
import com.movtery.zalithlauncher.game.plugin.driver.DriverPluginManager
import com.movtery.zalithlauncher.game.renderer.Renderers
import com.movtery.zalithlauncher.game.renderer.config.ConfigScalar
import com.movtery.zalithlauncher.game.renderer.config.GlobalRendererConfigStore
import com.movtery.zalithlauncher.game.sdl.SdlBridge
import com.movtery.zalithlauncher.setting.GameSettings
import com.movtery.zalithlauncher.setting.RendererSettings
import com.movtery.zalithlauncher.game.version.download.BaseMinecraftDownloader
import com.movtery.zalithlauncher.game.version.download.DownloadMode
import com.movtery.zalithlauncher.game.version.download.MinecraftDownloader
import com.movtery.zalithlauncher.game.version.installed.GraphicsApi
import com.movtery.zalithlauncher.game.version.installed.SettingState
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionConfig
import com.movtery.zalithlauncher.game.version.installed.VersionInfoParser
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.game.version.installed.utils.isLowerVer
import com.movtery.zalithlauncher.notification.NotificationManager
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.screens.content.elements.QuickPlay
import com.movtery.zalithlauncher.ui.toAndroidString
import com.movtery.zalithlauncher.ui.control.input.TextInputMode
import com.movtery.zalithlauncher.utils.getDisplayFriendlyRes
import com.movtery.zalithlauncher.utils.getParcelableSafely
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.TLSSecurity
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Màn hình chơi game của Ellen (tiến trình `:game`), viết mới theo mẫu
 * VMActivity của Zalith (xem docs/ZALITH_INTEGRATION.md mục 4.6) — không
 * chép VMActivity nguyên văn và không kéo theo Camera/ControlManager/Terracotta.
 *
 * Luồng: khởi tạo nền (GlobalContext/PathManager/Logger) → giải nén
 * component + JRE cần thiết → đồng bộ mod/resourcepack/shader về instance
 * và cài loader Fabric/Quilt nếu hồ sơ yêu cầu → tải/kiểm tra
 * libraries+assets (MinecraftDownloader VERIFY_AND_REPAIR) → dựng GameLauncher +
 * EllenGameHandler → khi TextureView sẵn sàng:
 * ZLBridge.setupBridgeWindow(surface) → MCOptions.setup →
 * GameLauncher.launch(renderSize) chặn tới khi game thoát.
 * Thoát game (mã 0) thì ProcessPhoenix khởi động lại app ở tiến trình chính.
 */
class GameActivity : ComponentActivity(), TextureView.SurfaceTextureListener {

    companion object {
        const val EXTRA_RUN_GAME = "BUNDLE_RUN_GAME"
        const val EXTRA_CONFIG = "INTENT_GAME_CONFIG"
        const val EXTRA_LOADER = "ELLEN_LOADER"
        const val EXTRA_LOADER_VERSION = "ELLEN_LOADER_VERSION"
        // Phase 7: cài đặt overlay cảm ứng (Cài đặt → Điều khiển) do
        // ZalithGameEngine truyền sang từ LaunchRequest/SettingsStore, để
        // tránh đọc SharedPreferences đa tiến trình ở :game.
        const val EXTRA_CTL_SIZE = "ELLEN_CTL_SIZE"
        const val EXTRA_CTL_OPACITY = "ELLEN_CTL_OPACITY"
        const val EXTRA_JOY_SIDE = "ELLEN_JOY_SIDE"
        const val EXTRA_SHOW_JOYSTICK = "ELLEN_SHOW_JOYSTICK"
        const val EXTRA_SHOW_CTL_BUTTONS = "ELLEN_SHOW_CTL_BUTTONS"
        // Phase 8: offset cụm kéo-thả + sensitivity/gamepad do ZalithGameEngine
        // truyền từ cài đặt đã lưu. Thiếu extra thì KHÔNG đọc SettingsStore:
        // offset về 0, sensitivity về 5, deadzone về 12, rung về bật
        // (đường chính luôn được ZalithGameEngine điền đầy đủ).
        const val EXTRA_JOY_OFFSET_X = "ELLEN_JOY_OFFSET_X"
        const val EXTRA_JOY_OFFSET_Y = "ELLEN_JOY_OFFSET_Y"
        const val EXTRA_BTN_OFFSET_X = "ELLEN_BTN_OFFSET_X"
        const val EXTRA_BTN_OFFSET_Y = "ELLEN_BTN_OFFSET_Y"
        const val EXTRA_TOUCH_SENSITIVITY = "ELLEN_TOUCH_SENSITIVITY"
        const val EXTRA_PAD_DEADZONE = "ELLEN_PAD_DEADZONE"
        const val EXTRA_PAD_VIBRATION = "ELLEN_PAD_VIBRATION"
        // Phase 9: JVM args + server chơi nhanh theo hồ sơ và driver đồ hoạ
        // chi tiết do ZalithGameEngine truyền từ hồ sơ/cài đặt đã lưu. Thiếu
        // extra thì giữ nguyên VersionConfig đã parcel sang (đường vanilla)
        // và shim về mặc định thuần — không đọc hồ sơ/SettingsStore ở :game.
        const val EXTRA_JVM_ARGS = "ELLEN_JVM_ARGS"
        const val EXTRA_SERVER_ADDRESS = "ELLEN_SERVER_ADDRESS"
        const val EXTRA_VULKAN_DRIVER = "ELLEN_VULKAN_DRIVER"
        const val EXTRA_ZINK_PREFER_SYSTEM_DRIVER = "ELLEN_ZINK_PREFER_SYSTEM_DRIVER"
        const val EXTRA_SFPEW_PLUGIN_LAYER = "ELLEN_SFPEW_PLUGIN_LAYER"
        const val EXTRA_SFPEW_RELAXED_CONTEXT = "ELLEN_SFPEW_RELAXED_CONTEXT"

        /**
         * [loader]/[loaderVersion] rỗng (mặc định, vd đường `RunGameShim` cũ)
         * nghĩa là khởi chạy đúng phiên bản trong [config] như trước Phase 4.
         * Các extra `ctl*` null (mặc định) nghĩa là điểm gọi không truyền —
         * overlay khi đó rơi về cấu hình đọc từ SettingsStore như trước Phase 7.
         */
        fun createIntent(
            context: Context,
            config: LaunchConfig,
            loader: String = "",
            loaderVersion: String = "",
            ctlSize: Int? = null,
            ctlOpacity: Int? = null,
            joySide: String? = null,
            showJoystick: Boolean? = null,
            showCtlButtons: Boolean? = null,
            joyOffsetX: Float? = null,
            joyOffsetY: Float? = null,
            btnOffsetX: Float? = null,
            btnOffsetY: Float? = null,
            touchSensitivity: Int? = null,
            padDeadzone: Int? = null,
            padVibration: Boolean? = null,
            jvmArgs: String? = null,
            serverAddress: String? = null,
            vulkanDriver: String? = null,
            zinkPreferSystemDriver: Boolean? = null,
            sfpewPluginLayer: Boolean? = null,
            sfpewRelaxedContext: Boolean? = null
        ): Intent {
            return Intent(context, GameActivity::class.java).apply {
                putExtra(EXTRA_RUN_GAME, true)
                putExtra(EXTRA_CONFIG, config)
                putExtra(EXTRA_LOADER, loader)
                putExtra(EXTRA_LOADER_VERSION, loaderVersion)
                ctlSize?.let { putExtra(EXTRA_CTL_SIZE, it) }
                ctlOpacity?.let { putExtra(EXTRA_CTL_OPACITY, it) }
                joySide?.let { putExtra(EXTRA_JOY_SIDE, it) }
                showJoystick?.let { putExtra(EXTRA_SHOW_JOYSTICK, it) }
                showCtlButtons?.let { putExtra(EXTRA_SHOW_CTL_BUTTONS, it) }
                joyOffsetX?.let { putExtra(EXTRA_JOY_OFFSET_X, it) }
                joyOffsetY?.let { putExtra(EXTRA_JOY_OFFSET_Y, it) }
                btnOffsetX?.let { putExtra(EXTRA_BTN_OFFSET_X, it) }
                btnOffsetY?.let { putExtra(EXTRA_BTN_OFFSET_Y, it) }
                touchSensitivity?.let { putExtra(EXTRA_TOUCH_SENSITIVITY, it) }
                padDeadzone?.let { putExtra(EXTRA_PAD_DEADZONE, it) }
                padVibration?.let { putExtra(EXTRA_PAD_VIBRATION, it) }
                jvmArgs?.let { putExtra(EXTRA_JVM_ARGS, it) }
                serverAddress?.let { putExtra(EXTRA_SERVER_ADDRESS, it) }
                vulkanDriver?.let { putExtra(EXTRA_VULKAN_DRIVER, it) }
                zinkPreferSystemDriver?.let { putExtra(EXTRA_ZINK_PREFER_SYSTEM_DRIVER, it) }
                sfpewPluginLayer?.let { putExtra(EXTRA_SFPEW_PLUGIN_LAYER, it) }
                sfpewRelaxedContext?.let { putExtra(EXTRA_SFPEW_RELAXED_CONTEXT, it) }
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }
    }

    private var config: LaunchConfig? = null
    private var launcher: GameLauncher? = null
    private var handler: EllenGameHandler? = null
    private var textureView: TextureView? = null

    @Volatile private var prepared = false
    @Volatile private var running = false
    private val exitHandled = AtomicBoolean(false)

    private var availableSurfaceTexture: SurfaceTexture? = null
    private var screenSize = IntSize.Zero
    private var renderSize: IntSize? = null

    private var appSettings: AppSettings = AppSettings()

    private val statusText = mutableStateOf<String?>("Đang khởi tạo lõi game…")
    private val showStatus = mutableStateOf(true)
    private val chatOpen = mutableStateOf(false)
    private val exitDialogCode = mutableStateOf<Int?>(null)
    private val fatalErrorText = mutableStateOf<String?>(null)

    // Yêu cầu loader Phase 4 từ ZalithGameEngine (rỗng = vanilla như Phase 2/3).
    private var requestedLoader: String = ""
    private var requestedLoaderVersion: String = ""

    // Phase 7: overlay cảm ứng đọc từ intent extras (ZalithGameEngine truyền
    // từ LaunchRequest/cài đặt đã lưu); thiếu extra thì giữ giá trị
    // SettingsStore đã nạp ở onCreate. Giá trị khởi tạo trùng mặc định AppSettings.
    private var requestedCtlSize: Int = 58
    private var requestedCtlOpacity: Int = 100
    private var requestedJoySide: String = "left"
    private var requestedShowJoystick: Boolean = true
    private var requestedShowCtlButtons: Boolean = true

    // Phase 8: offset cụm + sensitivity/gamepad từ intent extras (thiếu
    // extra -> 0 / 5 / 12 / true, không đọc SettingsStore ở :game).
    private var requestedJoyOffsetX: Float = 0f
    private var requestedJoyOffsetY: Float = 0f
    private var requestedBtnOffsetX: Float = 0f
    private var requestedBtnOffsetY: Float = 0f
    private var requestedTouchSensitivity: Int = 5
    private var requestedPadDeadzone: Int = 12
    private var requestedPadVibration: Boolean = true

    // Phase 9: JVM args/server/driver từ intent extras. Thiếu extra -> mặc
    // định thuần của shim Zalith (rỗng/null/"default turnip"/false), không
    // đọc hồ sơ hay SettingsStore ở tiến trình :game.
    private var requestedJvmArgs: String = ""
    private var requestedServerAddress: String? = null
    private var requestedVulkanDriver: String = ZalithMappings.VULKAN_DRIVER_DEFAULT_TURNIP
    private var requestedZinkPreferSystemDriver: Boolean = false
    private var requestedSfpewPluginLayer: Boolean = false
    private var requestedSfpewRelaxedContext: Boolean = false
    private var hasSfpewPluginLayerExtra: Boolean = false

    // Phase 7: tiến độ tải/cài thật của Task Zalith đang chạy (-1 = không xác định).
    private val downloadProgress = mutableFloatStateOf(-1f)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Khởi tạo nền của lõi Zalith trong tiến trình :game (thay
        // ZLApplication.onCreate của bản gốc): GlobalContext + đường dẫn
        // (PathManager) + logger + TLS. Phải xong TRƯỚC mọi chạm tới
        // PathManager/LibPath/GamePathManager của engine.
        runCatching { GlobalContext = applicationContext }
        runCatching { refreshContext(applicationContext) }
        runCatching { TLSSecurity.install() }
        runCatching { Logger.initialize(applicationContext) }
        // Kênh thông báo phải có trước khi GameService gọi startForeground
        // (bản gốc tạo ở MainActivity; Ellen chưa từng tạo).
        runCatching { NotificationManager.initManager(applicationContext) }
        runCatching { startService(Intent(this, GameService::class.java)) }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        runCatching {
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }

        appSettings = runCatching { SettingsStore(applicationContext).load() }
            .getOrDefault(AppSettings())

        config = runCatching {
            intent.extras?.getParcelableSafely(EXTRA_CONFIG, LaunchConfig::class.java)
        }.getOrNull()
        requestedLoader = intent.getStringExtra(EXTRA_LOADER).orEmpty()
        requestedLoaderVersion = intent.getStringExtra(EXTRA_LOADER_VERSION).orEmpty()
        // Phase 7: overlay theo cài đặt đã lưu qua intent; thiếu extra (đường
        // gọi cũ không truyền) thì dùng giá trị SettingsStore vừa nạp ở trên.
        requestedCtlSize = if (intent.hasExtra(EXTRA_CTL_SIZE)) {
            intent.getIntExtra(EXTRA_CTL_SIZE, appSettings.ctlSize)
        } else {
            appSettings.ctlSize
        }
        requestedCtlOpacity = if (intent.hasExtra(EXTRA_CTL_OPACITY)) {
            intent.getIntExtra(EXTRA_CTL_OPACITY, appSettings.ctlOpacity)
        } else {
            appSettings.ctlOpacity
        }
        requestedJoySide = intent.getStringExtra(EXTRA_JOY_SIDE) ?: appSettings.joySide
        requestedShowJoystick = if (intent.hasExtra(EXTRA_SHOW_JOYSTICK)) {
            intent.getBooleanExtra(EXTRA_SHOW_JOYSTICK, appSettings.showJoystick)
        } else {
            appSettings.showJoystick
        }
        requestedShowCtlButtons = if (intent.hasExtra(EXTRA_SHOW_CTL_BUTTONS)) {
            intent.getBooleanExtra(EXTRA_SHOW_CTL_BUTTONS, appSettings.showCtlButtons)
        } else {
            appSettings.showCtlButtons
        }
        // Phase 8: thiếu extra thì về mặc định thuần (0 / 5 / 12 / true) —
        // cố ý KHÔNG rơi về SettingsStore như nhóm Phase 7 ở trên, vì các
        // giá trị này trước đây chính là phần còn đọc đa tiến trình ở :game.
        requestedJoyOffsetX = ZalithMappings.normalizeCtlOffset(
            if (intent.hasExtra(EXTRA_JOY_OFFSET_X)) {
                intent.getFloatExtra(EXTRA_JOY_OFFSET_X, 0f)
            } else null
        )
        requestedJoyOffsetY = ZalithMappings.normalizeCtlOffset(
            if (intent.hasExtra(EXTRA_JOY_OFFSET_Y)) {
                intent.getFloatExtra(EXTRA_JOY_OFFSET_Y, 0f)
            } else null
        )
        requestedBtnOffsetX = ZalithMappings.normalizeCtlOffset(
            if (intent.hasExtra(EXTRA_BTN_OFFSET_X)) {
                intent.getFloatExtra(EXTRA_BTN_OFFSET_X, 0f)
            } else null
        )
        requestedBtnOffsetY = ZalithMappings.normalizeCtlOffset(
            if (intent.hasExtra(EXTRA_BTN_OFFSET_Y)) {
                intent.getFloatExtra(EXTRA_BTN_OFFSET_Y, 0f)
            } else null
        )
        requestedTouchSensitivity = ZalithMappings.normalizeTouchSensitivity(
            if (intent.hasExtra(EXTRA_TOUCH_SENSITIVITY)) {
                intent.getIntExtra(EXTRA_TOUCH_SENSITIVITY, 5)
            } else null
        )
        requestedPadDeadzone = ZalithMappings.normalizePadDeadzone(
            if (intent.hasExtra(EXTRA_PAD_DEADZONE)) {
                intent.getIntExtra(EXTRA_PAD_DEADZONE, 12)
            } else null
        )
        requestedPadVibration = if (intent.hasExtra(EXTRA_PAD_VIBRATION)) {
            intent.getBooleanExtra(EXTRA_PAD_VIBRATION, true)
        } else {
            true
        }
        // Phase 9: nhận JVM args/server/driver từ extras (engine đã phân giải
        // theo hồ sơ + cài đặt ở tiến trình chính). Driver luôn chuẩn hoá về
        // id Zalith hợp lệ; server rỗng -> null = vào menu chính.
        requestedJvmArgs = intent.getStringExtra(EXTRA_JVM_ARGS)?.trim().orEmpty()
        requestedServerAddress = intent.getStringExtra(EXTRA_SERVER_ADDRESS)
            ?.trim()?.takeIf { it.isNotEmpty() }
        requestedVulkanDriver = ZalithMappings.normalizeVulkanDriver(
            intent.getStringExtra(EXTRA_VULKAN_DRIVER)
        )
        requestedZinkPreferSystemDriver = if (intent.hasExtra(EXTRA_ZINK_PREFER_SYSTEM_DRIVER)) {
            intent.getBooleanExtra(EXTRA_ZINK_PREFER_SYSTEM_DRIVER, false)
        } else {
            false
        }
        hasSfpewPluginLayerExtra = intent.hasExtra(EXTRA_SFPEW_PLUGIN_LAYER)
        requestedSfpewPluginLayer = if (hasSfpewPluginLayerExtra) {
            intent.getBooleanExtra(EXTRA_SFPEW_PLUGIN_LAYER, false)
        } else {
            false
        }
        requestedSfpewRelaxedContext = if (intent.hasExtra(EXTRA_SFPEW_RELAXED_CONTEXT)) {
            intent.getBooleanExtra(EXTRA_SFPEW_RELAXED_CONTEXT, false)
        } else {
            false
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    when {
                        chatOpen.value -> chatOpen.value = false
                        running -> {
                            // BACK = ESC trong game (mở menu tạm dừng)
                            sendGlfwKey(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), true)
                            sendGlfwKey(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), false)
                        }
                        else -> finish()
                    }
                }
            }
        )

        setContent {
            EllenJoeTheme(accent = appSettings.accent) {
                GameRoot()
            }
        }

        if (config == null) {
            statusText.value = "Thiếu thông tin phiên bản/tài khoản để khởi chạy game."
            return
        }
        lifecycleScope.launch { prepare() }
    }

    // ------------------------------------------------------------------ UI

    @Composable
    private fun GameRoot() {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        isOpaque = true
                        surfaceTextureListener = this@GameActivity
                    }.also { textureView = it }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (showStatus.value) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Phase 7: task có tiến độ xác định thì thanh ngang theo
                        // phần trăm thật; không xác định giữ vòng xoay như cũ.
                        val progress = downloadProgress.value
                        if (progress >= 0f) {
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = Color(0xFFFF8FAB),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 48.dp)
                            )
                        } else {
                            CircularProgressIndicator(color = Color(0xFFFF8FAB))
                        }
                        Text(
                            text = statusText.value ?: "Đang tải…",
                            color = Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 12.dp, start = 24.dp, end = 24.dp)
                        )
                        Text(
                            text = "Ellen Joe Launcher • vào game lần đầu có thể mất vài phút",
                            color = Color(0xFFC9A0B4),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            if (running) {
                TouchOverlay()
            }

            exitDialogCode.value?.let { code ->
                val logFile = launcher?.getLogFile()
                val logTail = remember(code) {
                    runCatching {
                        if (logFile != null && logFile.exists()) {
                            logFile.readLines().takeLast(25).joinToString("\n")
                        } else ""
                    }.getOrDefault("")
                }
                AlertDialog(
                    onDismissRequest = { /* bắt buộc chọn nút bên dưới */ },
                    title = { Text("Game đã dừng (mã $code)") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Nhật ký: ${logFile?.absolutePath ?: "(không rõ)"}\n" +
                                    "Thoát game sẽ khởi động lại tiến trình app (cơ chế lõi JVM-nhúng).",
                                fontSize = 12.sp
                            )
                            if (logTail.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 160.dp)
                                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(8.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        logTail,
                                        fontSize = 10.sp,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        color = Color(0xFFFFD6DF)
                                    )
                                }
                            }
                        }
                    },
                    dismissButton = if (logTail.isNotBlank()) {
                        {
                            TextButton(onClick = {
                                val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("latest_game.log", logTail))
                            }) { Text("Sao chép log") }
                        }
                    } else null,
                    confirmButton = {
                        TextButton(onClick = { rebirthApp() }) { Text("Về màn hình chính") }
                    }
                )
            }

            // Lỗi cài loader / loader chưa hỗ trợ: hiện rõ nguyên nhân thay vì
            // lặng lẽ chạy vanilla (Phase 4). Game chưa khởi chạy ở nhánh này.
            fatalErrorText.value?.let { message ->
                AlertDialog(
                    onDismissRequest = { /* bắt buộc chọn nút bên dưới */ },
                    title = { Text("Không khởi chạy được với loader đã chọn") },
                    text = {
                        Text(
                            message +
                                "\n\nGame chưa được khởi chạy. Bấm nút dưới để về " +
                                "màn hình chính, đổi loader trong hồ sơ rồi thử lại."
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { rebirthApp() }) { Text("Về màn hình chính") }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            fatalErrorText.value = null
                            finish()
                        }) { Text("Đóng") }
                    }
                )
            }
        }
    }

    /**
     * Overlay điều khiển cảm ứng tối giản tự vẽ (không dùng ControlManager của Zalith).
     * Phase 7: kích thước/độ đậm/phía joystick/ẩn-hiện đọc từ intent extras do
     * ZalithGameEngine truyền (giá trị đã lưu ở tiến trình chính), không đọc
     * lại SettingsStore ở :game — xem `requestedCtl*` trong onCreate.
     * Phase 8: offset cụm kéo-thả (`requestedJoyOffset*`/`requestedBtnOffset*`)
     * áp tại đây theo kích thước màn hình thật, và sensitivity từ extras
     * nhân hệ số kéo-nhìn-quanh + ngưỡng joystick trong EllenJoystick.
     */
    @Composable
    private fun androidx.compose.foundation.layout.BoxScope.TouchOverlay() {
        val btnAlpha = (requestedCtlOpacity.coerceIn(10, 100) / 100f * 0.9f + 0.1f)
        val btnSize = with(LocalDensity.current) { requestedCtlSize.dp }

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Phase 8: pixel dịch chuyển cụm = offset chuẩn hoá × nửa màn hình
        // thật, đã kẹp bằng hàm thuần ZalithMappings.clampCtlOffset để hộp
        // cụm (gồm lề neo 18dp) không ra khỏi màn hình. Kích thước hộp cụm:
        // joystick 118dp + lề; hàng nút 5 nút (mỗi nút ctlSize + lề ngang
        // 4dp hai phía) + lề. Neo mặc định vẫn là góc dưới theo joySide.
        val pxPerDp = LocalDensity.current.density
        val containerWpx = with(LocalDensity.current) { maxWidth.toPx() }
        val containerHpx = with(LocalDensity.current) { maxHeight.toPx() }
        val joyClusterPx = 154f * pxPerDp
        val btnClusterWPx = (5f * (requestedCtlSize.toFloat() + 8f) + 36f) * pxPerDp
        val btnClusterHPx = (requestedCtlSize.toFloat() + 36f) * pxPerDp
        val joyRightAnchored = requestedJoySide == "right"
        val joyClamped = ZalithMappings.clampCtlOffset(
            requestedJoyOffsetX, requestedJoyOffsetY,
            containerWpx, containerHpx, joyClusterPx, joyClusterPx,
            if (joyRightAnchored) (containerWpx - joyClusterPx).coerceAtLeast(0f) else 0f,
            (containerHpx - joyClusterPx).coerceAtLeast(0f)
        )
        val (joyDxPx, joyDyPx) = ZalithMappings.ctlOffsetPx(
            joyClamped.first, joyClamped.second, containerWpx, containerHpx
        )
        val btnClamped = ZalithMappings.clampCtlOffset(
            requestedBtnOffsetX, requestedBtnOffsetY,
            containerWpx, containerHpx, btnClusterWPx, btnClusterHPx,
            if (!joyRightAnchored) (containerWpx - btnClusterWPx).coerceAtLeast(0f) else 0f,
            (containerHpx - btnClusterHPx).coerceAtLeast(0f)
        )
        val (btnDxPx, btnDyPx) = ZalithMappings.ctlOffsetPx(
            btnClamped.first, btnClamped.second, containerWpx, containerHpx
        )

        // Lớp nhìn quanh/chạm toàn màn hình (nằm dưới joystick/nút).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInputLook()
        )

        // Nút thoát nhanh ở góc trên-phải.
        Button(
            onClick = { rebirthApp() },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .alpha(btnAlpha)
        ) { Text("✕ Thoát", fontSize = 12.sp) }

        if (requestedShowJoystick) {
            val joyAlign = if (requestedJoySide == "right") Alignment.BottomEnd else Alignment.BottomStart
            Box(
                modifier = Modifier
                    .align(joyAlign)
                    .offset { IntOffset(joyDxPx.toInt(), joyDyPx.toInt()) }
                    .padding(18.dp)
            ) {
                EllenJoystick(btnAlpha)
            }
        }

        if (requestedShowCtlButtons) {
            val btnAlign = if (requestedJoySide == "right") Alignment.BottomStart else Alignment.BottomEnd
            Box(
                modifier = Modifier
                    .align(btnAlign)
                    .offset { IntOffset(btnDxPx.toInt(), btnDyPx.toInt()) }
                    .padding(18.dp)
            ) {
                Row {
                    HoldButton("Đập", btnSize, btnAlpha, onPress = { pressed ->
                        runCatching {
                            CallbackBridge.sendMouseButton(
                                LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT.toInt(), pressed
                            )
                        }
                    })
                    HoldButton("Đặt", btnSize, btnAlpha, onPress = { pressed ->
                        runCatching {
                            CallbackBridge.sendMouseButton(
                                LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT.toInt(), pressed
                            )
                        }
                    })
                    HoldButton("Nhảy", btnSize, btnAlpha, onPress = { pressed ->
                        sendGlfwKey(LwjglGlfwKeycode.GLFW_KEY_SPACE.toInt(), pressed)
                    })
                    TapButton("Túi đồ", btnSize, btnAlpha) {
                        sendGlfwKey(LwjglGlfwKeycode.GLFW_KEY_E.toInt(), true)
                        sendGlfwKey(LwjglGlfwKeycode.GLFW_KEY_E.toInt(), false)
                    }
                    TapButton("Chat", btnSize, btnAlpha) {
                        sendGlfwKey(LwjglGlfwKeycode.GLFW_KEY_T.toInt(), true)
                        sendGlfwKey(LwjglGlfwKeycode.GLFW_KEY_T.toInt(), false)
                        chatOpen.value = true
                    }
                }
            }
        }

        if (chatOpen.value) {
            var text by remember { mutableStateOf("") }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (text.isEmpty()) {
                            Text("Gõ chat/lệnh rồi bấm Gửi…", color = Color(0xFF9B8A92), fontSize = 14.sp)
                        }
                        inner()
                    }
                )
                TextButton(onClick = {
                    if (text.isNotEmpty()) {
                        runCatching {
                            text.forEach { ch -> if (ch != '\n') LWJGLCharSender.sendChar(ch) }
                            LWJGLCharSender.sendEnter()
                        }
                    }
                    text = ""
                    chatOpen.value = false
                }) { Text("Gửi", color = Color(0xFFFF8FAB)) }
                TextButton(onClick = { chatOpen.value = false }) { Text("Đóng", color = Color.White) }
            }
        }
      } // BoxWithConstraints Phase 8 (đo màn hình thật để áp offset cụm)
    }

    @Composable
    private fun HoldButton(
        label: String,
        size: androidx.compose.ui.unit.Dp,
        alpha: Float,
        onPress: (Boolean) -> Unit
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(size)
                .alpha(alpha)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                .pointerInputHold(onPress)
        ) {
            Text(label, color = Color.White, fontSize = 12.sp)
        }
    }

    @Composable
    private fun TapButton(
        label: String,
        size: androidx.compose.ui.unit.Dp,
        alpha: Float,
        onTap: () -> Unit
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(horizontal = 4.dp)
                .size(size)
                .alpha(alpha)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                .pointerInputTap(onTap)
        ) {
            Text(label, color = Color.White, fontSize = 12.sp)
        }
    }

    /** Joystick ảo → WASD qua CallbackBridge (chỉ gửi phím khi trạng thái đổi). */
    @Composable
    private fun EllenJoystick(alpha: Float) {
        var dx by remember { mutableFloatStateOf(0f) }
        var dy by remember { mutableFloatStateOf(0f) }
        val pressed = remember { mutableStateMapOf<String, Boolean>() }

        fun applyKeys(nx: Float, ny: Float) {
            // Phase 8: ngưỡng theo touchSensitivity từ extras — mặc định 5
            // cho đúng 0.35 như trước; nhạy 1 -> 0.51, nhạy 10 -> 0.15
            // (công thức thuần ZalithMappings.joystickWasdThreshold).
            val t = ZalithMappings.joystickWasdThreshold(requestedTouchSensitivity)
            val want = mapOf(
                "W" to (ny < -t),
                "S" to (ny > t),
                "A" to (nx < -t),
                "D" to (nx > t)
            )
            for ((k, v) in want) {
                if ((pressed[k] == true) != v) {
                    pressed[k] = v
                    sendGlfwKey(keyForLetter(k), v)
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(118.dp)
                .alpha(alpha)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                .pointerInputJoystick(
                    onMove = { nx, ny -> dx = nx; dy = ny; applyKeys(nx, ny) },
                    onEnd = { dx = 0f; dy = 0f; applyKeys(0f, 0f) }
                )
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .offset(x = (dx * 30).dp, y = (dy * 30).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
                    .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape)
            )
        }
    }

    // ------------------------------------------------------------- chuẩn bị

    private fun setStatus(text: String?) {
        statusText.value = text
        if (text != null) showStatus.value = true
    }

    /**
     * Phase 9: áp JVM args/server/driver từ intent extras lên shim setting
     * của Zalith trong tiến trình `:game` và lên `VersionConfig` của phiên
     * bản hiệu lực, ngay trước khi dựng `GameLauncher`/`initRendererConfig`.
     *
     * - Shim `GameSettings.jvmArgs`/`RendererSettings.*` là in-memory trong
     *   tiến trình này nên phải đặt từ extras (cùng mẫu Phase 7/8 cho ctl);
     *   đọc lại hồ sơ/settings đa tiến trình ở đây không bền.
     * - `GameLauncher` đọc `version.getJvmArgs()` (VersionConfig) trước shim,
     *   SFPEW/Zink đọc qua `VersionConfig` dạng FOLLOW_GLOBAL -> shim, driver
     *   qua `Version.getDriver()` — đặt cả VersionConfig để bản loader (đối
     *   tượng mới, không được chép các SettingState SFPEW/Zink bởi
     *   `copyVersionConfig`) cũng nhận đúng giá trị. Chỉ áp lên VersionConfig
     *   khi extra thật sự có mặt để không đè giá trị đã parcel sang ở đường cũ.
     * - MobileGlues mang công tắc `sfpewLayer` riêng trong
     *   `GlobalRendererConfigStore` (mặc định bật) và thắng setting toàn cục
     *   trong `isSfpewEnabledFor`; ghi cùng giá trị vào store đó để công tắc
     *   của Ellen có tác dụng thật với ANGLE. Lỗi store chỉ ghi log.
     * - Quick-play: gắn `Version.quickPlaySingle` + `serverIp` (LaunchConfig
     *   không có trường quick-play riêng) để `LaunchArgs` phát
     *   `--quickPlayMultiplayer`/`--server` như bản gốc.
     */
    private fun applyPhase9LaunchSettings(effectiveVersion: Version) {
        GameSettings.jvmArgs.save(requestedJvmArgs)
        RendererSettings.vulkanDriver.save(requestedVulkanDriver)
        RendererSettings.zinkPreferSystemDriver.save(requestedZinkPreferSystemDriver)
        RendererSettings.sfpewPluginLayer.save(requestedSfpewPluginLayer)
        RendererSettings.sfpewRelaxedContext.save(requestedSfpewRelaxedContext)

        effectiveVersion.getVersionConfig().apply {
            if (intent.hasExtra(EXTRA_JVM_ARGS)) {
                jvmArgs = requestedJvmArgs
            }
            if (intent.hasExtra(EXTRA_SERVER_ADDRESS)) {
                serverIp = requestedServerAddress ?: ""
            }
            if (intent.hasExtra(EXTRA_VULKAN_DRIVER)) {
                driver = requestedVulkanDriver
            }
            if (intent.hasExtra(EXTRA_ZINK_PREFER_SYSTEM_DRIVER)) {
                zinkPreferSystemDriver = if (requestedZinkPreferSystemDriver) {
                    SettingState.ENABLE
                } else {
                    SettingState.DISABLE
                }
            }
            if (hasSfpewPluginLayerExtra) {
                sfpewPluginLayer = if (requestedSfpewPluginLayer) {
                    SettingState.ENABLE
                } else {
                    SettingState.DISABLE
                }
            }
            if (intent.hasExtra(EXTRA_SFPEW_RELAXED_CONTEXT)) {
                sfpewRelaxedContext = if (requestedSfpewRelaxedContext) {
                    SettingState.ENABLE
                } else {
                    SettingState.DISABLE
                }
            }
        }
        if (intent.hasExtra(EXTRA_SERVER_ADDRESS)) {
            effectiveVersion.quickPlaySingle =
                requestedServerAddress?.let { QuickPlay.Server(it) }
        }
        if (hasSfpewPluginLayerExtra) {
            runCatching {
                GlobalRendererConfigStore.putValue(
                    ZalithMappings.RENDERER_MOBILE_GLUES,
                    "sfpewLayer",
                    ConfigScalar.BooleanValue(requestedSfpewPluginLayer)
                )
            }.onFailure { e ->
                Logger.warning(
                    "GameActivity",
                    "Could not apply SFPEW layer switch to MobileGlues renderer config " +
                        "(${e.javaClass.simpleName}); keeping its own default",
                    e
                )
            }
        }
        Logger.info(
            "GameActivity",
            "Phase 9 launch settings applied: driver=$requestedVulkanDriver, " +
                "jvmArgsCustom=${requestedJvmArgs.isNotBlank()}, " +
                "quickPlay=${requestedServerAddress != null}, " +
                "zinkPreferSystemDriver=$requestedZinkPreferSystemDriver, " +
                "sfpewPluginLayer=$requestedSfpewPluginLayer, " +
                "sfpewRelaxedContext=$requestedSfpewRelaxedContext"
        )
    }

    private suspend fun prepare() {
        val cfg = config ?: return
        try {
            setStatus("Đang giải nén thành phần lõi (LWJGL/JRE/JNA)…")
            withContext(Dispatchers.IO) {
                Renderers.init()
                // VMActivity gốc gọi PluginLoader.loadAllPlugins ngay sau
                // Renderers.init(): không nạp thì DriverPluginManager.getDriver()
                // truy cập driverList[0] trên danh sách rỗng và game chết trước
                // khi JVM khởi động. Lỗi nạp plugin không được chặn khởi chạy.
                runCatching { PluginLoader.loadAllPlugins(this@GameActivity, false) }
                    .onFailure { e ->
                        Logger.warning("GameActivity", "Plugin load failed, using built-in driver", e)
                        runCatching { DriverPluginManager.initDriver(this@GameActivity) }
                    }

                for (component in Components.entries) {
                    val task = UnpackComponentsTask(this@GameActivity, component)
                    if (task.checkState() != InstallableItem.State.FINISHED) {
                        task.run()
                        check(task.checkState() == InstallableItem.State.FINISHED) {
                            "Component ${component.component} chưa đạt kiểm tra SHA-1 sau giải nén"
                        }
                    }
                }

                val jre = resolveJre(cfg.version)
                val jreTask = UnpackJreTask(this@GameActivity, jre)
                // Trước đây kiểm tra hỏng thì bỏ qua lặng lẽ và game chết khó hiểu ở JVM.
                if (jreTask.isCheckFailed()) {
                    throw IllegalStateException("Thiếu JRE ${jre.jreName} cho kiến trúc máy trong APK")
                }
                if (jreTask.checkState() != InstallableItem.State.FINISHED) {
                    jreTask.run()
                    check(jreTask.checkState() == InstallableItem.State.FINISHED) {
                        "JRE ${jre.jreName} chưa đạt kiểm tra sau giải nén"
                    }
                }

                // JNA natives đóng gói sẵn (SplashActivity gốc): thiếu thì
                // MinecraftDownloader phải tải AAR từ Maven lúc chạy game.
                val jnaTask = UnpackJnaTask(this@GameActivity)
                if (jnaTask.checkState() != InstallableItem.State.FINISHED) {
                    jnaTask.run()
                    check(jnaTask.checkState() == InstallableItem.State.FINISHED) {
                        "JNA natives chưa đạt kiểm tra SHA-1 sau giải nén"
                    }
                }
            }

            // Phase 4: đồng bộ nội dung Ellen đã tải (mods/resourcepacks/
            // shaderpacks) về thư mục instance trước khi launch. Phase 14:
            // instance là thư mục đã cách ly khi hồ sơ isolated (nguồn vẫn là
            // filesDir) — không isolated thì nguồn=đích nên không chép gì.
            // Lỗi chép từng file chỉ ghi log (nội dung là cộng thêm), không
            // chặn khởi chạy.
            setStatus("Đang đồng bộ mod/resourcepack/shader vào thư mục instance…")
            withContext(Dispatchers.IO) {
                syncInstanceContent(cfg.version.getGameDir())
            }

            // Phase 4/5: cài loader Fabric/Quilt/Forge/NeoForge (nếu hồ sơ yêu
            // cầu) và đổi sang phiên bản của loader. Thất bại thì
            // LoaderInstallException bay ra nhánh catch riêng bên dưới —
            // tuyệt đối không lặng lẽ chạy vanilla.
            setStatus("Đang kiểm tra loader…")
            val effectiveVersion = resolveEffectiveVersion(cfg.version)
            val effectiveConfig = if (effectiveVersion === cfg.version) {
                cfg
            } else {
                LaunchConfig(effectiveVersion, cfg.account)
            }

            setStatus("Đang kiểm tra/tải thư viện & assets của game…")
            downloadGameFiles(effectiveVersion)

            // Phase 9: đặt shim GameSettings/RendererSettings + VersionConfig
            // của bản hiệu lực từ extras TRƯỚC initRendererConfig/launch.
            applyPhase9LaunchSettings(effectiveVersion)

            setStatus("Đang khởi tạo renderer…")
            val gameLauncher = GameLauncher(
                activity = this,
                config = effectiveConfig,
                onExit = { code, isSignal -> onLauncherExit(code, isSignal) },
                openPath = { /* MVP: chưa có trình duyệt thư mục trong game */ }
            )
            launcher = gameLauncher
            gameLauncher.initRendererConfig()

            val gameHandler = EllenGameHandler(
                activity = this,
                config = effectiveConfig,
                gameLauncher = gameLauncher
            ) { code -> onLauncherExit(code, false) }
            gameHandler.onGraphicOutputAction = {
                showStatus.value = false
            }
            handler = gameHandler

            // CallbackBridge lần đầu chạm sẽ nạp libpojavexec + tạo buffer
            // tay cầm: làm ở thread nền như VMActivity gốc, không làm trên main.
            withContext(Dispatchers.IO) {
                runCatching {
                    CallbackBridge.setGraphicOutputListener { gameHandler.onGraphicOutput() }
                }
            }
            withContext(Dispatchers.Main) {
                // LoggerBridge khởi tạo trên main thread (mẫu VMActivity).
                runCatching { LoggerBridge.start(gameLauncher.getLogFile().absolutePath) }
            }

            prepared = true
            setStatus("Sẵn sàng — đang mở game…")
            tryStartGame()
        } catch (e: CancellationException) {
            throw e
        } catch (e: LoaderInstallException) {
            // Cài loader thất bại / loader chưa hỗ trợ: hiện lỗi rõ trên OSD
            // (statusText) + dialog riêng, không rơi xuống hộp thoại mã -1 chung.
            Logger.error("GameActivity", "Loader install failed", e)
            val message = e.message ?: "Không cài được loader đã chọn."
            setStatus(message)
            runOnUiThread { fatalErrorText.value = message }
        } catch (e: Throwable) {
            Logger.error("GameActivity", "Prepare failed", e)
            setStatus("Lỗi chuẩn bị game: ${e.message ?: e.javaClass.simpleName}")
            if (exitHandled.compareAndSet(false, true)) {
                runOnUiThread { exitDialogCode.value = -1 }
            }
        }
    }

    /** JRE nội bộ cần giải nén: ưu tiên cấu hình của phiên bản, không thì theo gợi ý của Ellen. */
    private fun resolveJre(version: Version): Jre {
        val name = version.getJavaRuntime().ifBlank {
            suggestedJavaRuntime(
                version.getVersionInfo()?.minecraftVersion ?: version.getVersionName()
            )
        }
        return when (name) {
            Jre.JRE_17.jreName, "Java 17" -> Jre.JRE_17
            Jre.JRE_21.jreName, "Java 21" -> Jre.JRE_21
            Jre.JRE_25.jreName, "Java 25" -> Jre.JRE_21 // assets JRE-25 chưa chép (docs 5.2)
            else -> Jre.JRE_8
        }
    }

    /**
     * Chạy một Zalith [Task] đơn lẻ qua [TaskFlowExecutor] — cùng mẫu mà
     * `downloadGameFiles` đã dùng từ Phase 2 (task ném lỗi thì executor bắt ở
     * `onError` rồi hàm này ném lại cho người gọi xử lý).
     *
     * Phase 7: thu thập tiến độ thật mà mã đã chép tự phát lên `Task`
     * (`progress` -1..1, `message`, `rateBytesPerSec` — xem `MinecraftDownloader`/
     * `TaskBatch.runBatchDownloads`/`GameLibDownloader`) và hiện lên OSD qua
     * [ZalithMappings.formatDownloadProgress] + thanh tiến độ xác định khi có.
     * Task nào không tự cập nhật gì (vd tải JSON loader Fabric/Quilt) thì OSD
     * giữ nguyên dòng trạng thái theo tiêu đề bước — không bịa số.
     */
    private suspend fun runZalithTask(task: Task, title: String) {
        val executor = TaskFlowExecutor(lifecycleScope)
        executor.addPhase(buildPhase {
            addTask(title = androidText(title), task = task)
        })

        var failure: Throwable? = null
        try {
            coroutineScope {
                val collector = launch {
                    combine(task.progress, task.message, task.rateBytesPerSec) { progress, message, speed ->
                        Triple(
                            progress,
                            message?.let {
                                runCatching { it.toAndroidString(this@GameActivity) }.getOrNull()
                            },
                            speed
                        )
                    }.collect { (progress, message, speed) ->
                        downloadProgress.value = progress
                        setStatus(
                            ZalithMappings.formatDownloadProgress(title, progress, message, speed)
                        )
                    }
                }
                try {
                    executor.executePhases(onError = { failure = it })
                } finally {
                    collector.cancel()
                }
            }
        } finally {
            downloadProgress.value = -1f
        }
        failure?.let { throw it }
    }

    /** Tải/kiểm tra libraries+assets+client bằng downloader của Zalith (chế độ VERIFY_AND_REPAIR). */
    private suspend fun downloadGameFiles(version: Version) {
        val task = MinecraftDownloader(
            context = this,
            version = version.getVersionInfo()?.minecraftVersion ?: version.getVersionName(),
            customName = version.getVersionName(),
            gameHome = version.getGameHome(),
            mode = DownloadMode.VERIFY_AND_REPAIR,
            jnaManifestProvider = {
                VersionInfoParser(version).setInheriting(skipIfNotExists = true).build()
            },
            onError = { message -> setStatus("Tải file game: $message") }
        ).getDownloadTask()

        runZalithTask(task, "Kiểm tra/tải file game")
    }

    // ------------------------------------------------- Phase 4: đồng bộ nội dung

    /**
     * Chép các file Ellen đã tải thật (`filesDir/mods|resourcepacks|shaderpacks`)
     * về thư mục instance ([instanceDir]) theo kế hoạch thuần
     * [ZalithMappings.planInstanceContentSync]: chỉ chép file còn thiếu hoặc
     * khác kích thước, bỏ qua `.part` và file đã tắt `.disabled` (Phase 9).
     *
     * Phase 14: không isolated thì [instanceDir] (gameDir của Version) chính
     * là filesDir nên nguồn và đích trùng nhau, kế hoạch rỗng như trước —
     * bất biến này được bảo vệ bởi kiểm tra cùng đường dẫn trong hàm thuần.
     * Hồ sơ isolated thì [instanceDir] là `instances/<tên>/` khác nguồn nên
     * đúng kế hoạch này chép mod/pack/shader từ thư mục gốc vào instance
     * trước khi chơi (chép, không di chuyển; bản gốc giữ nguyên). Lỗi chép
     * từng file chỉ ghi log cảnh báo và đi tiếp (nội dung là phần cộng thêm).
     * Gọi trên Dispatchers.IO.
     */
    private fun syncInstanceContent(instanceDir: File) {
        val sourceRoot = applicationContext.filesDir
        val plan = ZalithMappings.planInstanceContentSync(sourceRoot, instanceDir)
        if (plan.isEmpty()) {
            Logger.info(
                "GameActivity",
                "Content sync: nothing to copy (source=$sourceRoot, instance=$instanceDir)"
            )
            return
        }
        for (entry in plan) {
            try {
                entry.target.parentFile?.mkdirs()
                if (entry.source.isDirectory) {
                    entry.source.copyRecursively(entry.target, overwrite = true)
                } else {
                    entry.source.copyTo(entry.target, overwrite = true)
                }
                Logger.info("GameActivity", "Synced content ${entry.source.name} -> ${entry.target.absolutePath}")
            } catch (e: Throwable) {
                Logger.warning("GameActivity", "Failed to sync content ${entry.source.absolutePath}", e)
            }
        }
    }

    // ------------------------------------------------------- Phase 4: loader

    /**
     * Chọn phiên bản hiệu lực để launch theo loader hồ sơ yêu cầu:
     * vanilla/trống giữ nguyên [vanilla]; fabric/quilt/forge/neoforge cài
     * (hoặc dùng lại bản đã cài) rồi trả [Version] của loader; loader lạ
     * ném [LoaderInstallException] với thông báo rõ — không bao giờ lặng lẽ
     * rơi xuống vanilla khi hồ sơ ghi loader.
     */
    private suspend fun resolveEffectiveVersion(vanilla: Version): Version {
        val loader = requestedLoader.trim().lowercase()
        if (loader.isEmpty() || loader == "vanilla") return vanilla

        val mcVersion = vanilla.getVersionInfo()?.minecraftVersion ?: vanilla.getVersionName()
        return when (loader) {
            "fabric", "quilt" -> installFabricLike(loader, mcVersion, vanilla)
            "forge", "neoforge" -> installForgeLike(loader, mcVersion, vanilla)
            else -> throw LoaderInstallException(
                "Loader '$loader' trong hồ sơ chưa được hỗ trợ ở bản này " +
                    "(chỉ hỗ trợ fabric/quilt/forge/neoforge/vanilla). Game chưa được " +
                    "khởi chạy. Hãy đổi loader trong hồ sơ rồi thử lại."
            )
        }
    }

    /**
     * Cài (hoặc dùng lại) loader fabric/quilt cho đúng MC version, theo đúng
     * chuỗi bước của `GameInstaller` gốc ở mức tối thiểu:
     * 1) tải profile JSON của loader (`getFabricLikeDownloadTask`) vào thư mục
     *    `versions/<loader-id>/`,
     * 2) completer tải libraries của loader vào `<gameHome>/libraries`
     *    (`getFabricLikeCompleterTask`),
     * 3) `mergeGameJson` gộp profile loader với JSON vanilla thành
     *    `<loader-id>.json` độc lập (kế thừa nội dung vanilla, kèm client jar)
     *    — đúng trạng thái cuối của `GameInstaller` gốc thay vì giữ
     *    `inheritsFrom` lúc chạy (xem docs Phase 4),
     * 4) nạp lại bằng `VersionsManager.loadVersion` và chép cấu hình phiên bản
     *    (Java runtime/RAM/renderer/server/cách ly) từ bản vanilla sang.
     * Bước tải file game đầy đủ (assets + verify) vẫn do [downloadGameFiles]
     * chạy tiếp với phiên bản loader này. Mọi thất bại đều ném
     * [LoaderInstallException] để hiện dialog rõ ràng.
     */
    private suspend fun installFabricLike(loader: String, mcVersion: String, vanilla: Version): Version {
        val gameHome = vanilla.getGameHome()
        val versionsHome = File(vanilla.getVersionsFolder())

        val resolvedVersion = requestedLoaderVersion.trim().ifBlank {
            fetchLatestLoaderVersion(loader, mcVersion)
        } ?: fallbackInstalledLoaderVersion(loader, mcVersion, versionsHome)
            ?: throw LoaderInstallException(
                "Không lấy được danh sách loader $loader mới nhất cho Minecraft $mcVersion " +
                    "(cần mạng để hỏi máy chủ Fabric/Quilt) và máy chưa có loader $loader nào " +
                    "đã cài cho bản game này. Hãy kiểm tra kết nối mạng rồi bấm Chơi lại. " +
                    "Game chưa được khởi chạy như vanilla."
            )

        val loaderId = ZalithMappings.loaderVersionDirName(loader, resolvedVersion, mcVersion)
            ?: throw LoaderInstallException("Loader không hợp lệ: $loader $resolvedVersion")
        val loaderDir = File(versionsHome, loaderId)
        val loaderJson = File(loaderDir, "$loaderId.json")
        val fabricLikeVersion: FabricLikeVersion = if (loader == "fabric") {
            FabricVersion(inherit = mcVersion, version = resolvedVersion, stable = true)
        } else {
            QuiltVersion(inherit = mcVersion, version = resolvedVersion)
        }

        if (!isMergedLoaderJson(loaderJson, loader, resolvedVersion)) {
            try {
                if (!isLoaderProfileJson(loaderJson, mcVersion)) {
                    setStatus("Đang tải loader $loader $resolvedVersion cho Minecraft $mcVersion…")
                    runZalithTask(
                        getFabricLikeDownloadTask(fabricLikeVersion, loaderJson),
                        "Tải loader $loader $resolvedVersion"
                    )
                }
                if (!loaderJson.isFile || loaderJson.length() == 0L) {
                    throw IllegalStateException("file JSON của loader trống hoặc thiếu sau khi tải")
                }
                setStatus("Đang bổ sung thư viện của loader $loader $resolvedVersion…")
                runZalithTask(
                    getFabricLikeCompleterTask(
                        downloader = BaseMinecraftDownloader(gameHome),
                        tempMinecraftDir = File(gameHome),
                        tempVersionJson = loaderJson
                    ),
                    "Bổ sung thư viện loader $loader"
                )
                withContext(Dispatchers.IO) {
                    mergeGameJson(
                        info = GameDownloadInfo(
                            gameVersion = mcVersion,
                            customVersionName = loaderId,
                            fabric = fabricLikeVersion as? FabricVersion,
                            quilt = fabricLikeVersion as? QuiltVersion
                        ),
                        outputFolder = loaderDir,
                        clientFolder = vanilla.getVersionPath(),
                        fabricFolder = fabricLikeVersion.takeIf { loader == "fabric" }?.let { loaderDir },
                        quiltFolder = fabricLikeVersion.takeIf { loader == "quilt" }?.let { loaderDir }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LoaderInstallException) {
                throw e
            } catch (e: Throwable) {
                throw LoaderInstallException(
                    "Không cài được loader $loader $resolvedVersion cho Minecraft $mcVersion: " +
                        "${e.message ?: e.javaClass.simpleName}. Hãy kiểm tra kết nối mạng rồi " +
                        "bấm Chơi lại. Game chưa được khởi chạy như vanilla.",
                    e
                )
            }
        } else {
            Logger.info("GameActivity", "Loader $loaderId already installed (merged), reusing it")
        }

        val loaderVersion = VersionsManager.loadVersion(gameHome, loaderId)
            ?: throw LoaderInstallException(
                "Đã cài loader $loader $resolvedVersion nhưng engine không đọc được phiên bản " +
                    "$loaderId. Game chưa được khởi chạy; hãy thử lại hoặc đổi loader trong hồ sơ."
            )
        copyVersionConfig(from = vanilla.getVersionConfig(), to = loaderVersion.getVersionConfig())
        Logger.info("GameActivity", "Loader ready: $loaderId (from Minecraft $mcVersion)")
        return loaderVersion
    }

    /**
     * Bản loader mới nhất tương thích từ API của Zalith/Fabric đã chép
     * (`FabricVersions`/`QuiltVersions`). Trả null khi API không gọi được
     * (mạng/máy chủ) để người gọi rơi xuống bản loader đã cài sẵn trên máy —
     * có ghi log rõ ràng chứ không đoán phiên bản. Cài đặt nguồn tải mặc định
     * AUTO trong shim nên ngoài Trung Quốc đại lục luôn đi đường chính thức.
     */
    private suspend fun fetchLatestLoaderVersion(loader: String, mcVersion: String): String? {
        return try {
            if (loader == "fabric") {
                val list = FabricVersions.fetchFabricLoaderList(mcVersion) ?: return null
                ZalithMappings.pickLatestFabricVersion(list.map { it.version to it.stable })
            } else {
                val list = QuiltVersions.fetchQuiltLoaderList(mcVersion) ?: return null
                // Không dùng QuiltVersion.stable: bản chép đặt stable = contains("beta").
                ZalithMappings.pickLatestQuiltVersion(list.map { it.version })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Logger.warning(
                "GameActivity",
                "Failed to fetch latest $loader loader list for $mcVersion; " +
                    "falling back to an already installed loader if present",
                e
            )
            null
        }
    }

    /**
     * Dự phòng khi không gọi được API lấy bản mới nhất: tìm thư mục loader đã
     * cài cho đúng MC version (`fabric-loader-*-<mc>` / `quilt-loader-*-<mc>`
     * kèm JSON) và trả lại số phiên bản của thư mục mới nhất theo thời gian
     * sửa JSON. Không có thư mục nào hợp lệ thì trả null (người gọi báo lỗi rõ).
     */
    private fun fallbackInstalledLoaderVersion(
        loader: String,
        mcVersion: String,
        versionsHome: File
    ): String? {
        val prefix = if (loader == "fabric") "fabric-loader-" else "quilt-loader-"
        val suffix = "-$mcVersion"
        val candidates = versionsHome.listFiles()?.filter { dir ->
            dir.isDirectory &&
                dir.name.startsWith(prefix) &&
                dir.name.endsWith(suffix) &&
                File(dir, "${dir.name}.json").isFile
        } ?: return null
        val best = candidates.maxWithOrNull(
            compareBy<File> { File(it, "${it.name}.json").lastModified() }.thenBy { it.name }
        ) ?: return null
        val version = best.name.removePrefix(prefix).removeSuffix(suffix)
        Logger.warning(
            "GameActivity",
            "Latest $loader list unavailable; using already installed loader ${best.name}"
        )
        return version.takeIf { it.isNotBlank() }
    }

    /** JSON profile loader vừa tải: còn `inheritsFrom` trỏ đúng bản vanilla. */
    private fun isLoaderProfileJson(file: File, mcVersion: String): Boolean = runCatching {
        file.isFile && file.length() > 0L &&
            JsonParser.parseString(file.readText()).asJsonObject
                .get("inheritsFrom")?.asString == mcVersion
    }.getOrDefault(false)

    /**
     * JSON loader đã merge xong (trạng thái cài hoàn chỉnh của các lần trước):
     * `id` đúng loader-id, không còn `inheritsFrom`, và libraries chứa đúng
     * artifact loader với đúng phiên bản. Đạt điều kiện này thì các lần chơi
     * sau dùng lại tại chỗ, không cần mạng.
     */
    private fun isMergedLoaderJson(
        file: File,
        loader: String,
        loaderVersion: String
    ): Boolean = runCatching {
        if (!file.isFile || file.length() == 0L) return@runCatching false
        val json = JsonParser.parseString(file.readText()).asJsonObject
        if (json.get("id")?.asString != file.parentFile?.name) return@runCatching false
        if (json.has("inheritsFrom")) return@runCatching false
        val marker = if (loader == "fabric") {
            "net.fabricmc:fabric-loader:$loaderVersion"
        } else {
            "org.quiltmc:quilt-loader:$loaderVersion"
        }
        val libraries = json.getAsJsonArray("libraries") ?: return@runCatching false
        libraries.any { element ->
            (element as? com.google.gson.JsonObject)
                ?.get("name")?.asString?.startsWith(marker) == true
        }
    }.getOrDefault(false)

    // ------------------------------------------- Phase 5: Forge/NeoForge

    /**
     * Cài (hoặc dùng lại) loader forge/neoforge theo đúng chuỗi bước của
     * `GameInstaller.createForgeLikeTask` gốc, với thích ứng thư mục như
     * Phase 4: installer+thư viện nằm thẳng trong gameHome thật thay vì thư
     * mục tạm `.minecraft`, còn thư mục tạm tải (`tempGameDir`) giữ nguyên
     * vị trí của bản gốc (`PathManager.DIR_CACHE_GAME_DOWNLOADER`):
     * 1) tải installer jar bằng `getForgeLikeDownloadTask`,
     * 2) bản mới (NeoForge mọi đời + Forge từ 1.13): phân tích installer
     *    (`getForgeLikeAnalyseTask`) — bung thư viện đóng trong installer,
     *    tải libraries còn thiếu và Mojang mappings vào `<gameHome>/libraries`,
     * 3) chạy installer (`getForgeLikeInstallTask`): bản mới chạy các
     *    processor bằng JVM tiến trình con `:jvm` qua `JvmService`
     *    (chuỗi JRE 8 -> 17 -> 21, kiểm SHA-1 đầu ra như bản gốc); bản cũ
     *    (Forge trước 1.13) bung trực tiếp, không cần JVM,
     * 4) `mergeGameJson` gộp JSON của loader với vanilla thành
     *    `<loader-id>.json` độc lập kèm client jar như bản gốc (thư mục
     *    vanilla chỉ đọc, không sửa).
     * Tên thư mục loader theo quy ước thật của Zalith: forge -> `forge-<ver>`,
     * neoforge -> `neoforge-<ver>` (đối chiếu `GameInstaller.createPathConfig`).
     * Mọi thất bại đều ném [LoaderInstallException] để hiện OSD + dialog rõ.
     */
    private suspend fun installForgeLike(loader: String, mcVersion: String, vanilla: Version): Version {
        val gameHome = vanilla.getGameHome()
        val versionsHome = File(vanilla.getVersionsFolder())

        val forgeLikeVersion = resolveForgeLikeVersionObject(loader, mcVersion, versionsHome)
            ?: throw LoaderInstallException(
                "Không lấy được danh sách installer $loader cho Minecraft $mcVersion " +
                    "(cần mạng để hỏi máy chủ Forge/NeoForge) và máy chưa có bản $loader " +
                    "đã cài+merge xong cho bản game này. Hãy kiểm tra kết nối mạng rồi " +
                    "bấm Chơi lại. Game chưa được khởi chạy như vanilla."
            )
        val versionName = forgeLikeVersion.versionName
        val loaderId = ZalithMappings.loaderVersionDirName(loader, versionName, mcVersion)
            ?: throw LoaderInstallException("Loader không hợp lệ: $loader $versionName")
        val loaderDir = File(versionsHome, loaderId)
        val loaderJson = File(loaderDir, "$loaderId.json")

        if (!isMergedForgeLikeJson(loaderJson, loader, mcVersion)) {
            try {
                val tempGameDir = PathManager.DIR_CACHE_GAME_DOWNLOADER
                val tempInstaller = targetTempForgeLikeInstaller(tempGameDir)
                tempInstaller.parentFile?.mkdirs()
                loaderDir.mkdirs()
                val processedInherit = ZalithMappings.processedForgeInherit(
                    forgeLikeVersion.isNeoForge, forgeLikeVersion.inherit, versionName
                )
                val isNew = forgeLikeVersion is NeoForgeVersion || !forgeLikeVersion.isLegacy
                val downloader = BaseMinecraftDownloader(gameHome)

                setStatus("Đang tải installer $loader $versionName cho Minecraft $mcVersion…")
                runZalithTask(
                    getForgeLikeDownloadTask(tempInstaller, forgeLikeVersion),
                    "Tải installer $loader $versionName"
                )
                if (!tempInstaller.isFile || tempInstaller.length() == 0L) {
                    throw IllegalStateException("file installer trống hoặc thiếu sau khi tải")
                }

                if (isNew) {
                    setStatus("Đang phân tích installer $loader $versionName (thư viện + Mojang mappings)…")
                    runZalithTask(
                        getForgeLikeAnalyseTask(
                            downloader = downloader,
                            targetTempInstaller = tempInstaller,
                            removeFromDownload =
                                "${forgeLikeVersion.loaderName.lowercase()}-$processedInherit-$versionName",
                            tempMinecraftFolder = File(gameHome),
                            sourceInherit = mcVersion,
                            processedInherit = processedInherit
                        ),
                        "Phân tích installer $loader $versionName"
                    )
                    // Processor chạy ở tiến trình :jvm với chuỗi thử JRE 8 -> 17 -> 21
                    // (runJvmRetryRuntimes trong Install.ForgeLike) nên cả ba JRE
                    // phải đã giải nén sẵn trước khi chạy installer.
                    setStatus("Đang giải nén Java runtime cho bộ cài $loader…")
                    withContext(Dispatchers.IO) { ensureInstallerRuntimes() }
                }

                setStatus(
                    "Đang cài $loader $versionName" +
                        if (isNew) " (chạy processor bằng JVM tiến trình con, có thể mất vài phút)…" else "…"
                )
                runZalithTask(
                    getForgeLikeInstallTask(
                        isNew = isNew,
                        downloader = downloader,
                        loaderName = forgeLikeVersion.loaderName,
                        tempFolderName = loaderId,
                        tempInstaller = tempInstaller,
                        tempGameFolder = tempGameDir,
                        tempMinecraftDir = File(gameHome),
                        inherit = processedInherit,
                        // Holder chỉ để bản gốc hứng log của JVM :jvm; Ellen chưa hiển thị
                        // log processor trên UI nên không có điểm nào đọc nó.
                        logOutputHolder = MutableStateFlow<TaskLogOutput?>(null)
                    ),
                    "Cài đặt $loader $versionName"
                )
                if (!loaderJson.isFile || loaderJson.length() == 0L) {
                    throw IllegalStateException("thiếu JSON của loader sau khi chạy installer")
                }

                setStatus("Đang gộp loader $loader $versionName với Minecraft $mcVersion…")
                withContext(Dispatchers.IO) {
                    mergeGameJson(
                        info = GameDownloadInfo(
                            gameVersion = mcVersion,
                            customVersionName = loaderId,
                            forge = forgeLikeVersion as? ForgeVersion,
                            neoforge = forgeLikeVersion as? NeoForgeVersion
                        ),
                        outputFolder = loaderDir,
                        clientFolder = vanilla.getVersionPath(),
                        forgeFolder = loaderDir.takeIf { loader == "forge" },
                        neoForgeFolder = loaderDir.takeIf { loader == "neoforge" }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: LoaderInstallException) {
                throw e
            } catch (e: Throwable) {
                throw LoaderInstallException(
                    "Không cài được loader $loader $versionName cho Minecraft $mcVersion: " +
                        "${e.message ?: e.javaClass.simpleName}. Hãy kiểm tra kết nối mạng " +
                        "(tải installer/thư viện) rồi bấm Chơi lại. Game chưa được khởi " +
                        "chạy như vanilla.",
                    e
                )
            }
        } else {
            Logger.info("GameActivity", "Loader $loaderId already installed (merged), reusing it")
        }

        val loaderVersion = VersionsManager.loadVersion(gameHome, loaderId)
            ?: throw LoaderInstallException(
                "Đã cài loader $loader $versionName nhưng engine không đọc được phiên bản " +
                    "$loaderId. Game chưa được khởi chạy; hãy thử lại hoặc đổi loader trong hồ sơ."
            )
        copyVersionConfig(from = vanilla.getVersionConfig(), to = loaderVersion.getVersionConfig())
        Logger.info("GameActivity", "Loader ready: $loaderId (from Minecraft $mcVersion)")
        return loaderVersion
    }

    /**
     * Đối tượng loader cần cài cho đúng MC version:
     * (a) bản ghim từ hồ sơ / bản mới nhất tương thích từ API Zalith đã chép
     * (`ForgeVersions.fetchForgeList` / `NeoForgeVersions.fetchNeoForgeList`,
     * đã lọc đúng MC và sắp giảm dần theo số build ở phía API),
     * (b) khi API không gọi được/không có bản phù hợp: bản ghim tự dựng đối
     * tượng (category installer/fileVersion = versionName với Forge;
     * rawVersion suy theo quy tắc NeoForge) hoặc thư mục đã cài+merge sẵn
     * trên máy. Không bịa phiên bản: không có nguồn nào ở trên thì trả null
     * để người gọi báo lỗi rõ.
     */
    private suspend fun resolveForgeLikeVersionObject(
        loader: String,
        mcVersion: String,
        versionsHome: File
    ): ForgeLikeVersion? {
        val pinned = requestedLoaderVersion.trim()
        val apiList = fetchForgeLikeList(loader, mcVersion)
        if (apiList != null) {
            val candidates = apiList.map { obj ->
                ForgeLikeCandidate(
                    versionName = obj.versionName,
                    category = (obj as? ForgeVersion)?.category,
                    recommended = (obj as? ForgeVersion)?.isRecommended == true,
                    beta = (obj as? NeoForgeVersion)?.isBeta == true
                )
            }
            val pickedName = pinned.takeIf { it.isNotEmpty() }
                ?: if (loader == "forge") {
                    ZalithMappings.pickLatestForgeInstallerVersion(candidates)
                } else {
                    ZalithMappings.pickLatestNeoForgeInstallerVersion(candidates)
                }
            if (!pickedName.isNullOrBlank()) {
                val matched = apiList.firstOrNull { obj ->
                    obj.versionName == pickedName ||
                        (loader == "neoforge" && pickedName == "$mcVersion-${obj.versionName}")
                }
                if (matched != null && matched.inherit == mcVersion) return matched
                Logger.warning(
                    "GameActivity",
                    "Installer $loader $pickedName from list does not match Minecraft " +
                        "$mcVersion; falling back to pinned/installed loader if present"
                )
            }
        }

        val fallbackName = pinned.takeIf { it.isNotBlank() }
            ?: fallbackInstalledForgeLikeVersion(loader, mcVersion, versionsHome)
            ?: return null
        val manual = manualForgeLikeVersion(loader, mcVersion, fallbackName) ?: return null
        if (manual.inherit != mcVersion) {
            Logger.warning(
                "GameActivity",
                "Loader $loader $fallbackName targets Minecraft ${manual.inherit}, " +
                    "not $mcVersion; refusing to install it"
            )
            return null
        }
        return manual
    }

    /** Dựng đối tượng loader từ tên phiên bản (đường dự phòng khi API không gọi được). */
    private fun manualForgeLikeVersion(loader: String, mcVersion: String, name: String): ForgeLikeVersion? =
        when (loader) {
            "forge" -> {
                val (versionName, inherit) = ZalithMappings.normalizeForgePinnedVersion(mcVersion, name)
                if (versionName.isBlank()) null else ForgeVersion(
                    versionName = versionName,
                    branch = null,
                    inherit = inherit,
                    releaseTime = "",
                    hash = null,
                    isRecommended = false,
                    category = "installer",
                    fileVersion = versionName
                )
            }
            "neoforge" -> {
                val (rawVersion, isLegacyForge) = ZalithMappings.neoForgeRawVersion(mcVersion, name)
                if (rawVersion.isBlank()) null else NeoForgeVersion(rawVersion, isLegacyForge)
            }
            else -> null
        }

    /**
     * Danh sách installer từ API Zalith đã chép. Trả null khi API không gọi
     * được (mạng/máy chủ) để người gọi rơi xuống bản đã cài — có ghi log rõ.
     */
    private suspend fun fetchForgeLikeList(loader: String, mcVersion: String): List<ForgeLikeVersion>? {
        return try {
            if (loader == "forge") {
                ForgeVersions.fetchForgeList(mcVersion)
            } else {
                NeoForgeVersions.fetchNeoForgeList(gameVersion = mcVersion)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Logger.warning(
                "GameActivity",
                "Failed to fetch $loader installer list for $mcVersion; falling back to " +
                    "pinned/installed loader if present",
                e
            )
            null
        }
    }

    /**
     * Dự phòng khi không gọi được API: tìm thư mục loader đã cài+merge xong
     * cho đúng MC version (`forge-<ver>` / `neoforge-<ver>` kèm JSON đạt
     * [ZalithMappings.isMergedForgeLikeVersion]) và trả lại số phiên bản của
     * thư mục mới nhất theo thời gian sửa JSON.
     */
    private fun fallbackInstalledForgeLikeVersion(
        loader: String,
        mcVersion: String,
        versionsHome: File
    ): String? {
        val prefix = if (loader == "forge") "forge-" else "neoforge-"
        val candidates = versionsHome.listFiles()?.filter { dir ->
            dir.isDirectory &&
                dir.name.startsWith(prefix) &&
                ZalithMappings.forgeLikeDirNameVersion(loader, dir.name) != null &&
                isMergedForgeLikeJson(File(dir, "${dir.name}.json"), loader, mcVersion)
        } ?: return null
        val best = candidates.maxWithOrNull(
            compareBy<File> { File(it, "${it.name}.json").lastModified() }.thenBy { it.name }
        ) ?: return null
        val version = ZalithMappings.forgeLikeDirNameVersion(loader, best.name)
        Logger.warning(
            "GameActivity",
            "Latest $loader list unavailable; using already installed loader ${best.name}"
        )
        return version
    }

    /**
     * JSON loader forge/neoforge đã merge của các lần trước: phần trường
     * được trích ở đây rồi giao cho hàm thuần
     * [ZalithMappings.isMergedForgeLikeVersion] phán quyết.
     */
    private fun isMergedForgeLikeJson(file: File, loader: String, mcVersion: String): Boolean = runCatching {
        if (!file.isFile || file.length() == 0L) return@runCatching false
        val json = JsonParser.parseString(file.readText()).asJsonObject
        val launchForMc = json.getAsJsonObject("launchFor")
            ?.getAsJsonArray("infos")
            ?.firstOrNull {
                (it as? com.google.gson.JsonObject)?.get("name")?.asString == "Minecraft"
            }
            ?.asJsonObject?.get("version")?.asString
        val libraries = json.getAsJsonArray("libraries")?.mapNotNull { element ->
            (element as? com.google.gson.JsonObject)?.get("name")?.asString
        } ?: emptyList()
        ZalithMappings.isMergedForgeLikeVersion(
            loader = loader,
            mcVersion = mcVersion,
            expectedId = file.parentFile?.name ?: "",
            jsonId = json.get("id")?.asString,
            inheritsFrom = json.get("inheritsFrom")?.asString,
            launchForMinecraftVersion = launchForMc,
            libraryNames = libraries
        )
    }.getOrDefault(false)

    /**
     * Giải nén cả ba JRE mà chuỗi thử của processor dùng (8 -> 17 -> 21).
     * Gọi trên Dispatchers.IO; JRE của game đã được giải nén ở đầu prepare().
     */
    private suspend fun ensureInstallerRuntimes() {
        for (jre in listOf(Jre.JRE_8, Jre.JRE_17, Jre.JRE_21)) {
            val task = UnpackJreTask(this@GameActivity, jre)
            if (task.isCheckFailed()) {
                throw IllegalStateException("Thiếu JRE ${jre.jreName} cho kiến trúc máy trong APK")
            }
            if (task.checkState() != InstallableItem.State.FINISHED) {
                task.run()
                check(task.checkState() == InstallableItem.State.FINISHED) {
                    "JRE ${jre.jreName} chưa đạt kiểm tra sau giải nén"
                }
            }
        }
    }

    /** Chép cấu hình launch của bản vanilla sang bản loader (bản loader vừa load chưa có các giá trị Ellen đặt). */
    private fun copyVersionConfig(from: VersionConfig, to: VersionConfig) {
        to.javaRuntime = from.javaRuntime
        to.renderer = from.renderer
        to.ramAllocation = from.ramAllocation
        to.serverIp = from.serverIp
        to.isolationType = from.isolationType
        to.skipGameIntegrityCheck = from.skipGameIntegrityCheck
        to.jvmArgs = from.jvmArgs
        to.gameArgs = from.gameArgs
        to.driver = from.driver
        to.graphicsApi = from.graphicsApi
        to.customPath = from.customPath
        to.customInfo = from.customInfo
        to.control = from.control
    }

    private fun computeRenderSize(screen: IntSize): IntSize {
        if (screen.width <= 0 || screen.height <= 0) return IntSize.Zero
        val scale = appSettings.resolutionScale.coerceIn(10, 100) / 100f
        return IntSize(
            width = getDisplayFriendlyRes(screen.width, scale),
            height = getDisplayFriendlyRes(screen.height, scale)
        )
    }

    private fun tryStartGame() {
        if (running || !prepared) return
        val surfaceTexture = availableSurfaceTexture ?: return
        if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) return
        val currentHandler = handler ?: return
        val size = computeRenderSize(screenSize)
        if (size.width <= 0 || size.height <= 0) return

        renderSize = size
        runCatching { textureView?.surfaceTexture?.setDefaultBufferSize(size.width, size.height) }
        running = true
        val surface = Surface(surfaceTexture)
        lifecycleScope.launch(Dispatchers.Default) {
            try {
                currentHandler.execute(surface, size, lifecycleScope)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // Lỗi ở setupBridgeWindow/MCOptions (vd native chưa nạp) phải
                // hiện hộp thoại thoát thay vì treo màn hình đen không lối ra.
                Logger.error("GameActivity", "Game handler execute failed", e)
                onLauncherExit(-1, false)
            }
        }
    }

    private fun onLauncherExit(code: Int, isSignal: Boolean) {
        running = false
        if (!exitHandled.compareAndSet(false, true)) return
        runCatching { stopService(Intent(this, GameService::class.java)) }
        runOnUiThread {
            if (code == 0) {
                rebirthApp()
            } else {
                exitDialogCode.value = code
            }
        }
    }

    private fun rebirthApp() {
        runCatching { stopService(Intent(this, GameService::class.java)) }
        runCatching { ProcessPhoenix.triggerRebirth(this) }
        finish()
    }

    // ---------------------------------------------------------------- input

    private fun sendGlfwKey(glfwKeyCode: Int, pressed: Boolean) {
        runCatching {
            CallbackBridge.sendKeyPress(glfwKeyCode, CallbackBridge.getCurrentMods(), pressed)
        }
    }

    private fun keyForLetter(letter: String): Int = when (letter) {
        "W" -> LwjglGlfwKeycode.GLFW_KEY_W.toInt()
        "A" -> LwjglGlfwKeycode.GLFW_KEY_A.toInt()
        "S" -> LwjglGlfwKeycode.GLFW_KEY_S.toInt()
        else -> LwjglGlfwKeycode.GLFW_KEY_D.toInt()
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val currentHandler = handler
        if (!running || currentHandler == null) return super.dispatchKeyEvent(event)
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        ) {
            return super.dispatchKeyEvent(event)
        }
        val isPressed = event.action == KeyEvent.ACTION_DOWN
        val source = event.source
        if (event.keyCode == KeyEvent.KEYCODE_BACK &&
            (source and InputDevice.SOURCE_MOUSE_RELATIVE == InputDevice.SOURCE_MOUSE_RELATIVE ||
                source and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE)
        ) {
            // Chuột vật lý: BACK = nút phải (mẫu VMActivity).
            currentHandler.sendMouseRight(isPressed)
            return true
        }
        return try {
            if (currentHandler.shouldIgnoreKeyEvent(event)) {
                super.dispatchKeyEvent(event)
            } else {
                true
            }
        } catch (_: Throwable) {
            super.dispatchKeyEvent(event)
        }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (!running) return super.dispatchGenericMotionEvent(event)
        val source = event.source
        return try {
            when {
                source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK -> {
                    handleGamepadAxes(event)
                    true
                }
                source and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE -> {
                    CallbackBridge.sendCursorPos(event.x, event.y)
                    true
                }
                else -> super.dispatchGenericMotionEvent(event)
            }
        } catch (_: Throwable) {
            super.dispatchGenericMotionEvent(event)
        }
    }

    private val gamepadPressed = mutableSetOf<Int>()

    private fun handleGamepadAxes(event: MotionEvent) {
        // Phase 8: deadzone từ intent extras do ZalithGameEngine truyền từ
        // cài đặt đã lưu, thay cho việc đọc SettingsStore ở tiến trình :game.
        // requestedPadVibration cũng đã truyền qua extras nhưng handler này
        // chưa từng có đường rung tay cầm để áp (xem docs Phase 8).
        val deadzone = (ZalithMappings.normalizePadDeadzone(requestedPadDeadzone) / 100f).coerceAtLeast(0.12f)
        fun axis(code: Int): Float {
            val v = event.getAxisValue(code)
            return if (kotlin.math.abs(v) < deadzone) 0f else v
        }
        fun setKey(glfw: Int, down: Boolean) {
            val was = gamepadPressed.contains(glfw)
            if (down && !was) { gamepadPressed.add(glfw); sendGlfwKey(glfw, true) }
            if (!down && was) { gamepadPressed.remove(glfw); sendGlfwKey(glfw, false) }
        }
        val lx = axis(MotionEvent.AXIS_X)
        val ly = axis(MotionEvent.AXIS_Y)
        setKey(LwjglGlfwKeycode.GLFW_KEY_W.toInt(), ly < -0.4f)
        setKey(LwjglGlfwKeycode.GLFW_KEY_S.toInt(), ly > 0.4f)
        setKey(LwjglGlfwKeycode.GLFW_KEY_A.toInt(), lx < -0.4f)
        setKey(LwjglGlfwKeycode.GLFW_KEY_D.toInt(), lx > 0.4f)

        val rx = axis(MotionEvent.AXIS_RX)
        val ry = axis(MotionEvent.AXIS_RY)
        if (rx != 0f || ry != 0f) {
            CallbackBridge.sendCursorDelta(rx * 14f, ry * 14f)
        }
    }

    // --------------------------------------------------------------- vòng đời

    override fun onResume() {
        super.onResume()
        handler?.onResume()
        tryStartGame()
    }

    override fun onPause() {
        if (prepared && handler != null) {
            runCatching { CallbackBridge.resetInputState() }
        }
        handler?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        handler?.onDestroy()
        runCatching { SdlBridge.reset() }
        runCatching { stopService(Intent(this, GameService::class.java)) }
        super.onDestroy()
    }

    // ------------------------------------------------------- SurfaceTexture

    override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
        availableSurfaceTexture = surfaceTexture
        screenSize = IntSize(width, height)
        val nativeSurface = Surface(surfaceTexture)
        // Đường SDL (LWJGL 3.4.1) — lỗi ở đây không được chặn đường GLFW.
        runCatching {
            SdlBridge.prepareSurface(
                this, nativeSurface, textureView?.parent as? ViewGroup, surfaceTexture
            )
        }
        handler?.mIsSurfaceDestroyed = false
        if (running) {
            // Surface dựng lại sau khi game đã chạy: gắn lại cửa sổ bridge.
            runCatching { ZLBridge.setupBridgeWindow(nativeSurface) }
            renderSize?.let { size ->
                runCatching { CallbackBridge.sendUpdateWindowSize(size.width, size.height) }
            }
        } else {
            tryStartGame()
        }
    }

    override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
        screenSize = IntSize(width, height)
        val currentHandler = handler ?: return
        if (currentHandler.mIsSurfaceDestroyed || !running) return
        val size = computeRenderSize(screenSize)
        if (size.width <= 0 || size.height <= 0) return
        renderSize = size
        runCatching { surfaceTexture.setDefaultBufferSize(size.width, size.height) }
        runCatching { CallbackBridge.sendUpdateWindowSize(size.width, size.height) }
    }

    override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
        if (availableSurfaceTexture === surfaceTexture) availableSurfaceTexture = null
        handler?.mIsSurfaceDestroyed = true
        return true
    }

    override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit

    // --------------------------------------------------- cử chỉ cảm ứng phụ

    private fun Modifier.pointerInputLook(): Modifier = this.then(
        Modifier.pointerInputTouchLook()
    )

    private fun Modifier.pointerInputTouchLook(): Modifier {
        val activityRef = this@GameActivity
        return pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val downEvent = awaitPointerEvent()
                    if (downEvent.type != PointerEventType.Press) continue
                    val down = downEvent.changes.firstOrNull { it.pressed } ?: continue
                    down.consume()
                    var lastPos = down.position
                    val downPos = down.position
                    val downTime = down.uptimeMillis
                    var moved = false
                    var longHeld = false
                    var finished = false
                    while (!finished) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (event.type == PointerEventType.Release || !change.pressed) {
                            if (longHeld) {
                                activityRef.sendMouseButtonTouch(
                                    LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT.toInt(), false
                                )
                            } else if (!moved && change.uptimeMillis - downTime < 300L) {
                                activityRef.tapAtGameCoords(change.position)
                            }
                            finished = true
                            break
                        }
                        val delta = change.position - lastPos
                        if (!moved && (change.position - downPos).getDistance() > 14f) {
                            moved = true
                        }
                        if (moved) {
                            // Phase 8: hệ số nhìn-quanh từ touchSensitivity
                            // qua intent extras (thiếu extra -> nhạy 5 ->
                            // hệ số 1.8 như công thức cũ 0.7 + 5×0.22).
                            val factor = ZalithMappings.touchLookFactor(activityRef.requestedTouchSensitivity)
                            activityRef.sendCursorDeltaTouch(delta.x * factor, delta.y * factor)
                        } else if (!longHeld && change.uptimeMillis - downTime > 450L) {
                            longHeld = true
                            activityRef.sendMouseButtonTouch(
                                LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT.toInt(), true
                            )
                        }
                        lastPos = change.position
                        change.consume()
                    }
                }
            }
        }
    }

    private fun Modifier.pointerInputHold(onPress: (Boolean) -> Unit): Modifier =
        pointerInput(onPress) {
            awaitPointerEventScope {
                while (true) {
                    val downEvent = awaitPointerEvent()
                    if (downEvent.type != PointerEventType.Press) continue
                    val down = downEvent.changes.firstOrNull { it.pressed } ?: continue
                    down.consume()
                    onPress(true)
                    var up = false
                    while (!up) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (event.type == PointerEventType.Release || !change.pressed) {
                            up = true
                        }
                        change.consume()
                    }
                    onPress(false)
                }
            }
        }

    private fun Modifier.pointerInputTap(onTap: () -> Unit): Modifier =
        pointerInput(onTap) {
            awaitPointerEventScope {
                while (true) {
                    val downEvent = awaitPointerEvent()
                    if (downEvent.type != PointerEventType.Press) continue
                    val down = downEvent.changes.firstOrNull { it.pressed } ?: continue
                    down.consume()
                    var up = false
                    while (!up) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (event.type == PointerEventType.Release || !change.pressed) up = true
                        change.consume()
                    }
                    onTap()
                }
            }
        }

    private fun Modifier.pointerInputJoystick(
        onMove: (Float, Float) -> Unit,
        onEnd: () -> Unit
    ): Modifier = pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val downEvent = awaitPointerEvent()
                if (downEvent.type != PointerEventType.Press) continue
                val down = downEvent.changes.firstOrNull { it.pressed } ?: continue
                down.consume()
                var active = true
                while (active) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (event.type == PointerEventType.Release || !change.pressed) {
                        active = false
                    } else {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val nx = ((change.position.x - cx) / cx).coerceIn(-1f, 1f)
                        val ny = ((change.position.y - cy) / cy).coerceIn(-1f, 1f)
                        onMove(nx, ny)
                    }
                    change.consume()
                }
                onEnd()
            }
        }
    }

    private fun sendMouseButtonTouch(button: Int, pressed: Boolean) {
        runCatching { CallbackBridge.sendMouseButton(button, pressed) }
    }

    private fun sendCursorDeltaTouch(dx: Float, dy: Float) {
        runCatching { CallbackBridge.sendCursorDelta(dx, dy) }
    }

    private fun tapAtGameCoords(position: Offset) {
        val rs = renderSize ?: screenSize
        if (rs.width <= 0 || screenSize.width <= 0) return
        val gx = position.x * rs.width / screenSize.width
        val gy = position.y * rs.height / screenSize.height
        runCatching {
            CallbackBridge.putMouseEventWithCoords(
                LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT.toInt(), gx, gy
            )
        }
    }
}

/**
 * Lỗi cài/không hỗ trợ loader (Phase 4): thông điệp đã viết sẵn để hiện trên
 * OSD + dialog riêng của GameActivity. Ném ra là dừng khởi chạy — không có
 * đường rơi xuống vanilla khi hồ sơ ghi loader.
 */
private class LoaderInstallException(
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * Handler tối giản cho GameActivity của Ellen, theo mẫu GameHandler của
 * Zalith nhưng không kéo UI GameScreen/ControlManager/Terracotta:
 * gắn surface qua ZLBridge, ghi MCOptions, rồi chạy GameLauncher.launch().
 */
private class EllenGameHandler(
    private val activity: Activity,
    config: LaunchConfig,
    gameLauncher: GameLauncher,
    onExit: (code: Int) -> Unit
) : AbstractHandler(
    type = HandlerType.GAME,
    errorViewModel = ErrorViewModel(),
    eventViewModel = EventViewModel(),
    launcher = gameLauncher,
    onExit = onExit
) {
    private val version: Version = config.version

    var onGraphicOutputAction: (() -> Unit)? = null
    private var graphicShown = false

    override suspend fun execute(
        surface: Surface,
        screenSize: IntSize,
        scope: kotlinx.coroutines.CoroutineScope
    ) {
        ZLBridge.setupBridgeWindow(surface)

        MCOptions.setup(activity, version)
        val mcVersion = version.getVersionInfo()?.minecraftVersion ?: version.getVersionName()
        MCOptions.apply {
            set("fullscreen", "false")
            set("touchscreen", "false")
            if (mcVersion.isLowerVer("1.13")) {
                set("key_key.fullscreen", "0")
                set("key_key.streamStartStop", "0")
                set("key_key.streamPauseUnpause", "0")
            }
            set("overrideWidth", screenSize.width.toString())
            set("overrideHeight", screenSize.height.toString())

            val graphicsApi = version.getGraphicsApi()
            val graphicsOption = "preferredGraphicsBackend"
            when (graphicsApi) {
                GraphicsApi.DEFAULT, GraphicsApi.DEFAULT_OPENGL -> {
                    if (!containsKey(graphicsOption)) {
                        set(graphicsOption, graphicsApi.option)
                    }
                }
                else -> set(graphicsOption, graphicsApi.option)
            }

            loadLanguage(mcVersion)
            save()
        }

        // Tự chạy launch (thay AbstractHandler.execute) để bắt lỗi khởi
        // chạy JVM và báo về màn hình thay vì để tiến trình :game crash.
        scope.launch(Dispatchers.Default) {
            val code = try {
                launcher.launch(screenSize)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Logger.error("EllenGameHandler", "Game launch failed", e)
                -1
            }
            onExit(code)
        }
    }

    override fun onPause() = Unit

    override fun onResume() = Unit

    override fun onDestroy() = Unit

    override fun onGraphicOutput() {
        if (!graphicShown) {
            graphicShown = true
            onGraphicOutputAction?.invoke()
        }
    }

    override fun shouldIgnoreKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && (event.flags and KeyEvent.FLAG_CANCELED) != 0) {
            return false
        }
        // Đã gắn OnBackPressedDispatcher ở GameActivity (gửi ESC), không chuyển tiếp BACK.
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return true

        if ((event.flags and KeyEvent.FLAG_SOFT_KEYBOARD) == KeyEvent.FLAG_SOFT_KEYBOARD) {
            if (event.keyCode == KeyEvent.KEYCODE_ENTER) {
                LWJGLCharSender.sendEnter()
                return false
            }
            if (event.unicodeChar != 0) return true
        }

        EfficientAndroidLWJGLKeycode.getIndexByKey(event.keyCode).takeIf { it >= 0 }?.let { index ->
            EfficientAndroidLWJGLKeycode.execKey(event, index)
            return false
        }

        return when (event.keyCode) {
            KeyEvent.KEYCODE_UNKNOWN, KeyEvent.ACTION_MULTIPLE, KeyEvent.ACTION_UP -> false
            KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_UP -> true
            else -> (event.flags and KeyEvent.FLAG_FALLBACK) != KeyEvent.FLAG_FALLBACK
        }
    }

    override fun sendMouseRight(isPressed: Boolean) {
        runCatching {
            CallbackBridge.sendMouseButton(
                LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_RIGHT.toInt(), isPressed
            )
        }
    }

    @Composable
    override fun ComposableLayout(textInputMode: TextInputMode) {
        // Overlay điều khiển do GameActivity tự vẽ; layout của handler không dùng.
    }
}
