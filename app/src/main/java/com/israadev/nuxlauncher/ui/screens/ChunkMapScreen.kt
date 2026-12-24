package com.israadev.nuxlauncher.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import com.israadev.nuxlauncher.ui.i18n.Text
import com.israadev.nuxlauncher.ui.i18n.Tr
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.israadev.nuxlauncher.core.contenttools.ChunkCleanup
import com.israadev.nuxlauncher.core.contenttools.WorldLevelInfo
import com.israadev.nuxlauncher.core.contenttools.WorldSeedReader
import com.israadev.nuxlauncher.core.instance.InstanceManager
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.ui.components.AmberButton
import com.israadev.nuxlauncher.ui.components.AmberButtonStyle
import com.israadev.nuxlauncher.ui.components.AmberField
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.NuxColors
import com.israadev.nuxlauncher.ui.theme.NuxGradients
import com.israadev.nuxlauncher.ui.theme.NuxType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val CHUNKBASE_HOST = "www.chunkbase.com"
private const val CHUNKBASE_URL = "https://www.chunkbase.com/apps/seed-map"

/** Chỉ cho phép tải trang ChunkBase; mọi liên kết khác bị chặn để không mở web tùy tiện trong launcher. */
private fun isAllowedChunkBase(uri: Uri?): Boolean =
    uri != null && uri.scheme == "https" && uri.host.equals(CHUNKBASE_HOST, ignoreCase = true)

private fun openExternal(context: Context, url: String) {
    val uri = Uri.parse(url)
    if (!isAllowedChunkBase(uri)) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}

/**
 * Xem nhanh bản đồ chunk: đọc seed thật từ `level.dat` của world đang chọn (bộ đọc NBT nhẹ),
 * rồi tuỳ chọn mở ChunkBase trong WebView cô lập hoặc trình duyệt hệ thống.
 * Không tải mạng, không khởi tạo WebView cho tới khi người dùng bấm "Mở ChunkBase" (opt-in).
 */
@Composable
internal fun ChunkMapTool(instance: Instance, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val savesDir = remember(instance.id, instance.dirName) {
        File(InstanceManager.getInstanceGameDir(context, instance), "saves")
    }
    var worlds by remember { mutableStateOf<List<File>>(emptyList()) }
    var selectedWorld by remember { mutableStateOf<File?>(null) }
    var info by remember { mutableStateOf<WorldLevelInfo?>(null) }
    var manualSeed by remember { mutableStateOf("") }
    var webOpen by remember { mutableStateOf(false) }
    var webUrl by remember { mutableStateOf(CHUNKBASE_URL) }

    LaunchedEffect(savesDir) {
        val loaded = withContext(Dispatchers.IO) { ChunkCleanup.listWorlds(savesDir) }
        worlds = loaded
        selectedWorld = loaded.firstOrNull()
    }
    LaunchedEffect(selectedWorld) {
        val world = selectedWorld
        info = if (world == null) {
            null
        } else {
            withContext(Dispatchers.IO) { WorldSeedReader.read(File(world, "level.dat")) }
        }
    }

    fun targetUrl(): String {
        val seed = info?.seed ?: manualSeed.trim().toLongOrNull()
        return if (seed != null) "https://$CHUNKBASE_HOST/apps/seed-map#seed=$seed" else CHUNKBASE_URL
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ToolSectionHeader(
            icon = Icons.Outlined.Map,
            title = "Bản đồ Chunk",
            subtitle = "Đọc seed thật từ world, mở ChunkBase khi bạn chọn"
        )

        if (worlds.isNotEmpty()) {
            ToolSectionHeader(icon = Icons.Outlined.Public, title = "World")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                worlds.forEach { world ->
                    val selected = selectedWorld?.absolutePath == world.absolutePath
                    ToolChoiceChip(
                        text = world.name,
                        selected = selected,
                        onClick = { selectedWorld = world }
                    )
                }
            }
        }

        val level = info
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ToolPanelShape)
                .background(NuxColors.SurfaceLow, ToolPanelShape)
                .drawBehind {
                    drawRect(NuxGradients.SheenSoft)
                    toolSpine(heightFraction = 0.65f)
                }
                .then(
                    if (AmberUi.outlineOn) {
                        Modifier.border(1.dp, NuxGradients.edge(AmberUi.Outline), ToolPanelShape)
                    } else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Thông tin seed",
                    color = AmberUi.Text,
                    style = NuxType.BodyStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (level == null) {
                    Text(
                        text = if (worlds.isEmpty()) {
                            "Chưa có world trong instance này. Tạo world trong game rồi mở lại."
                        } else {
                            "Không đọc được level.dat của world này. Bạn có thể nhập seed thủ công bên dưới."
                        },
                        color = AmberUi.TextDim,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                } else {
                    SeedLine("Tên world", level.levelName ?: selectedWorld?.name ?: "—")
                    SeedLine("Seed", level.seed?.toString() ?: "—")
                    SeedLine(
                        "Điểm sinh",
                        if (level.spawnX != null && level.spawnY != null && level.spawnZ != null) {
                            "${level.spawnX}, ${level.spawnY}, ${level.spawnZ}"
                        } else "—"
                    )
                    if (level.dataVersion != null) SeedLine("Data version", level.dataVersion.toString())
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Seed nhập tay (tuỳ chọn)",
                    color = AmberUi.TextDim,
                    style = NuxType.Caption
                )
                AmberField(
                    value = manualSeed,
                    onValueChange = { manualSeed = it.filter { c -> c.isDigit() || c == '-' }.take(20) },
                    placeholder = info?.seed?.toString() ?: "Ví dụ: -424242424242"
                )
                Text(
                    text = "Chỉ mở mạng khi bạn bấm nút bên dưới. ChunkBase là trang bên thứ ba; seed số được gửi trong liên kết, không gửi tên world hay dữ liệu cá nhân.",
                    color = AmberUi.TextDim,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AmberButton(
                        text = "Mở ChunkBase (WebView)",
                        onClick = {
                            webUrl = targetUrl()
                            webOpen = true
                        },
                        modifier = Modifier.weight(1f),
                        style = AmberButtonStyle.Primary
                    )
                    AmberButton(
                        text = "Trình duyệt",
                        icon = "↗",
                        onClick = { openExternal(context, targetUrl()) },
                        modifier = Modifier.weight(1f),
                        style = AmberButtonStyle.Ghost
                    )
                }
            }
        }

        if (webOpen) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .clip(ToolPanelShape)
                    .background(NuxColors.Ink, ToolPanelShape)
                    .border(1.dp, NuxGradients.edge(AmberUi.Outline), ToolPanelShape)
            ) {
                ChunkBaseWebView(
                    url = webUrl,
                    onClose = { webOpen = false },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun SeedLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = AmberUi.TextDim,
            fontSize = 12.sp,
            modifier = Modifier.width(90.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = AmberUi.Text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/** WebView chỉ tồn tại khi [ChunkMapTool] đang mở và chỉ cho phép miền ChunkBase. */
@Composable
private fun ChunkBaseWebView(
    url: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }
    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx.applicationContext).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    settings.databaseEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    settings.setSupportZoom(true)
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                            !isAllowedChunkBase(request.url)
                    }
                    loadUrl(url)
                }.also { webView = it }
            },
            update = { view ->
                if (view.url != url) view.loadUrl(url)
            }
        )
        // Nút đóng nằm đè lên góc WebView để người dùng luôn thoát được mà không phụ thuộc trang web.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(34.dp)
                .clip(ToolChipShape)
                .background(NuxColors.Ink.copy(alpha = 0.88f), ToolChipShape),
            contentAlignment = Alignment.Center
        ) {
            ToolIconButton(
                icon = Icons.Outlined.Close,
                description = "Đóng bản đồ",
                onClick = onClose
            )
        }
    }
}
