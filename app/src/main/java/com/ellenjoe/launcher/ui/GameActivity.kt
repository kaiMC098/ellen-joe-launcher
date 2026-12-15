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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.ellenjoe.launcher.data.AppSettings
import com.ellenjoe.launcher.data.SettingsStore
import com.ellenjoe.launcher.data.suggestedJavaRuntime
import com.ellenjoe.launcher.ui.theme.EllenJoeTheme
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
import com.movtery.zalithlauncher.coroutine.TaskFlowExecutor
import com.movtery.zalithlauncher.coroutine.addTask
import com.movtery.zalithlauncher.coroutine.buildPhase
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
import com.movtery.zalithlauncher.game.sdl.SdlBridge
import com.movtery.zalithlauncher.game.version.download.DownloadMode
import com.movtery.zalithlauncher.game.version.download.MinecraftDownloader
import com.movtery.zalithlauncher.game.version.installed.GraphicsApi
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionInfoParser
import com.movtery.zalithlauncher.game.version.installed.utils.isLowerVer
import com.movtery.zalithlauncher.notification.NotificationManager
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.control.input.TextInputMode
import com.movtery.zalithlauncher.utils.getDisplayFriendlyRes
import com.movtery.zalithlauncher.utils.getParcelableSafely
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.network.TLSSecurity
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.EventViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lwjgl.glfw.CallbackBridge
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Màn hình chơi game của Ellen (tiến trình `:game`), viết mới theo mẫu
 * VMActivity của Zalith (xem docs/ZALITH_INTEGRATION.md mục 4.6) — không
 * chép VMActivity nguyên văn và không kéo theo Camera/ControlManager/Terracotta.
 *
 * Luồng: khởi tạo nền (GlobalContext/PathManager/Logger) → giải nén
 * component + JRE cần thiết → tải/kiểm tra libraries+assets
 * (MinecraftDownloader VERIFY_AND_REPAIR) → dựng GameLauncher +
 * EllenGameHandler → khi TextureView sẵn sàng:
 * ZLBridge.setupBridgeWindow(surface) → MCOptions.setup →
 * GameLauncher.launch(renderSize) chặn tới khi game thoát.
 * Thoát game (mã 0) thì ProcessPhoenix khởi động lại app ở tiến trình chính.
 */
class GameActivity : ComponentActivity(), TextureView.SurfaceTextureListener {

    companion object {
        const val EXTRA_RUN_GAME = "BUNDLE_RUN_GAME"
        const val EXTRA_CONFIG = "INTENT_GAME_CONFIG"

        fun createIntent(context: Context, config: LaunchConfig): Intent {
            return Intent(context, GameActivity::class.java).apply {
                putExtra(EXTRA_RUN_GAME, true)
                putExtra(EXTRA_CONFIG, config)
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
                        CircularProgressIndicator(color = Color(0xFFFF8FAB))
                        Text(
                            text = statusText.value ?: "Đang tải…",
                            color = Color.White,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 12.dp)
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
                AlertDialog(
                    onDismissRequest = { /* bắt buộc chọn nút bên dưới */ },
                    title = { Text("Game đã dừng (mã $code)") },
                    text = {
                        Text(
                            "Xem nhật ký chi tiết tại:\n" +
                                (launcher?.getLogFile()?.absolutePath ?: "(không rõ)") +
                                "\n\nBấm nút dưới để khởi động lại app. Đây là cơ chế " +
                                "đã biết của lõi JVM-nhúng: thoát game = khởi động lại tiến trình app."
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { rebirthApp() }) { Text("Về màn hình chính") }
                    }
                )
            }
        }
    }

    /** Overlay điều khiển cảm ứng tối giản tự vẽ (không dùng ControlManager của Zalith). */
    @Composable
    private fun androidx.compose.foundation.layout.BoxScope.TouchOverlay() {
        val btnAlpha = (appSettings.ctlOpacity.coerceIn(10, 100) / 100f * 0.9f + 0.1f)
        val btnSize = with(LocalDensity.current) { appSettings.ctlSize.dp }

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

        if (appSettings.showJoystick) {
            val joyAlign = if (appSettings.joySide == "right") Alignment.BottomEnd else Alignment.BottomStart
            Box(
                modifier = Modifier
                    .align(joyAlign)
                    .padding(18.dp)
            ) {
                EllenJoystick(btnAlpha)
            }
        }

        if (appSettings.showCtlButtons) {
            val btnAlign = if (appSettings.joySide == "right") Alignment.BottomStart else Alignment.BottomEnd
            Box(
                modifier = Modifier
                    .align(btnAlign)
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
            val t = 0.35f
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

            setStatus("Đang kiểm tra/tải thư viện & assets của game…")
            downloadGameFiles(cfg.version)

            setStatus("Đang khởi tạo renderer…")
            val gameLauncher = GameLauncher(
                activity = this,
                config = cfg,
                onExit = { code, isSignal -> onLauncherExit(code, isSignal) },
                openPath = { /* MVP: chưa có trình duyệt thư mục trong game */ }
            )
            launcher = gameLauncher
            gameLauncher.initRendererConfig()

            val gameHandler = EllenGameHandler(
                activity = this,
                config = cfg,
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

    /** Tải/kiểm tra libraries+assets+client bằng downloader của Zalith (chế độ VERIFY_AND_REPAIR). */
    private suspend fun downloadGameFiles(version: Version) {
        val executor = TaskFlowExecutor(lifecycleScope)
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

        executor.addPhase(buildPhase {
            addTask(title = androidText("Kiểm tra/tải file game"), task = task)
        })

        var failure: Throwable? = null
        executor.executePhases(onError = { failure = it })
        failure?.let { throw it }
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
        val deadzone = (appSettings.padDeadzone.coerceIn(0, 90) / 100f).coerceAtLeast(0.12f)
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
                            val factor = 0.7f + activityRef.appSettings.touchSensitivity.coerceIn(1, 10) * 0.22f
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
