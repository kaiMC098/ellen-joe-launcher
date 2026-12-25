package com.israadev.nuxlauncher.ui.assistant2d

import android.annotation.SuppressLint
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.os.Build
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.webkit.WebViewAssetLoader
import com.israadev.nuxlauncher.BuildConfig
import com.israadev.nuxlauncher.core.assistant2d.EllenLive2DController
import com.israadev.nuxlauncher.core.assistant2d.EllenLive2DMapping
import com.israadev.nuxlauncher.ui.i18n.Tr
import com.israadev.nuxlauncher.ui.theme.AmberUi
import com.israadev.nuxlauncher.ui.theme.EllenColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream

private const val TAG = "EllenLive2D"
private const val ASSET_HOST = "appassets.androidplatform.net"
private const val ASSET_PREFIX = "/assets/live2d/"
private const val ENTRY_URL = "https://$ASSET_HOST/assets/live2d/index.html"
private const val BRIDGE_NAME = "AndroidLive2D"

/**
 * Host WebView untuk model Live2D Ellen Joe.
 *
 * Keamanan:
 * - Hanya aset lokal di bawah `/assets/live2d/` yang dilayani lewat [WebViewAssetLoader];
 *   request lain dijawab 403, tidak ada akses `file://`, `content://`, atau jaringan luar.
 * - Hanya empat metode `@JavascriptInterface` yang diekspos lewat [Live2DBridge].
 *
 * Umur pakai:
 * - [LifecycleEventObserver] menjeda ticker saat ON_PAUSE/ON_STOP dan melanjutkannya saat ON_RESUME.
 * - [ComponentCallbacks2] menangkap `onTrimMemory`/`onLowMemory` lalu memicu fallback gambar aman.
 * - Saat keluar dari komposisi, JS `dispose()` dipanggil, WebView dimuat ke `about:blank`,
 *   antarmuka JS dilepas, lalu `destroy()` agar konteks WebGL dan RAM tidak bocor.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EllenLive2DHost(
    controller: EllenLive2DController,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ui by controller.state.collectAsState()
    if (ui.usingFallback) return

    val lifecycleOwner = LocalLifecycleOwner.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var pageReady by remember { mutableStateOf(false) }
    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    // onTrimMemory / onLowMemory: lepaskan WebGL dan pindah ke gambar cadangan.
    DisposableEffect(Unit) {
        val app = context.applicationContext
        val callbacks = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                if (EllenLive2DMapping.shouldFallbackOnTrimMemory(level)) {
                    controller.onMemoryWarning()
                }
            }

            override fun onLowMemory() {
                controller.onMemoryWarning()
            }

            override fun onConfigurationChanged(newConfig: Configuration) = Unit
        }
        app.registerComponentCallbacks(callbacks)
        onDispose {
            app.unregisterComponentCallbacks(callbacks)
            webView?.let { releaseWebView(it) }
            webView = null
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    resumed = true
                    webView?.onResume()
                    webView?.resumeTimers()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    resumed = false
                    webView?.onPause()
                }
                Lifecycle.Event.ON_STOP -> {
                    resumed = false
                    webView?.pauseTimers()
                    controller.setPaused(true)
                }
                Lifecycle.Event.ON_DESTROY -> controller.setPaused(true)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(active, resumed) {
        controller.setPaused(!(active && resumed))
    }

    // Perintah Kotlin -> JS didorong setelah halaman selesai dimuat dan tiap keadaan berubah.
    LaunchedEffect(pageReady, webView, ui.textureScale) {
        val view = webView ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        evaluate(view, "window.EllenLive2D&&window.EllenLive2D.setTextureScale(${ui.textureScale})")
    }
    LaunchedEffect(pageReady, webView, ui.mood) {
        val view = webView ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        evaluate(view, "window.EllenLive2D&&window.EllenLive2D.setMood(${JSONObject.quote(ui.mood)})")
    }
    LaunchedEffect(pageReady, webView, ui.motion) {
        val view = webView ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        evaluate(view, "window.EllenLive2D&&window.EllenLive2D.playMotion(${JSONObject.quote(ui.motion)})")
    }
    LaunchedEffect(pageReady, webView, ui.physicsEnabled) {
        val view = webView ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        evaluate(view, "window.EllenLive2D&&window.EllenLive2D.setPhysicsEnabled(${ui.physicsEnabled})")
    }
    LaunchedEffect(pageReady, webView, ui.paused) {
        val view = webView ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        evaluate(view, "window.EllenLive2D&&window.EllenLive2D.setPaused(${ui.paused})")
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            PassiveWebView(ctx).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                overScrollMode = View.OVER_SCROLL_NEVER
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    javaScriptCanOpenWindowsAutomatically = false
                    mediaPlaybackRequiresUserGesture = true
                    databaseEnabled = false
                    builtInZoomControls = false
                    displayZoomControls = false
                    setSupportZoom(false)
                    mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    safeBrowsingEnabled = true
                }
                val localLive2dRoot = java.io.File(ctx.filesDir, "live2d_imports").apply { mkdirs() }
                val assetLoader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx.applicationContext))
                    .addPathHandler("/live2d-local/", WebViewAssetLoader.InternalStoragePathHandler(ctx.applicationContext, localLive2dRoot))
                    .build()
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val uri = request?.url ?: return blockedResponse()
                        val allowed = uri.scheme == "https" &&
                            uri.host == ASSET_HOST &&
                            (uri.path ?: "").startsWith(ASSET_PREFIX)
                        if (!allowed) return blockedResponse()
                        return assetLoader.shouldInterceptRequest(uri) ?: blockedResponse()
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean = true

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url?.startsWith(ENTRY_URL) == true) pageReady = true
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        // Renderer WebView mati (OOM/GPU crash): jangan biarkan aplikasi ikut crash.
                        controller.onModelError("renderer_gone")
                        return true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                        if (BuildConfig.DEBUG) {
                            Log.d(TAG, message?.message().orEmpty())
                        }
                        return true
                    }
                }
                addJavascriptInterface(Live2DBridge(controller), BRIDGE_NAME)
                webView = this
                loadUrl("$ENTRY_URL?tier=${ui.textureScale}")
            }
        },
        update = { view ->
            // Perubahan state ditangani oleh LaunchedEffect di atas.
            if (webView !== view) webView = view
        }
    )
}

/** WebView pasif: sentuhan diteruskan ke induk Compose supaya panel tetap bisa digulir. */
private class PassiveWebView(context: Context) : WebView(context) {
    override fun onTouchEvent(event: MotionEvent?): Boolean = false
    override fun dispatchTouchEvent(event: MotionEvent?): Boolean = false
}

/** Jembatan minimal JavaScript -> Kotlin. Empat metode saja, semuanya menerima String/Unit. */
private class Live2DBridge(private val controller: EllenLive2DController) {
    @JavascriptInterface
    fun onModelReady() {
        controller.onModelReady()
    }

    @JavascriptInterface
    fun onModelError(message: String?) {
        controller.onModelError(message)
    }

    @JavascriptInterface
    fun onMoodChanged(name: String?) {
        controller.onMoodChanged(name.orEmpty())
    }

    @JavascriptInterface
    fun onMemoryWarning() {
        controller.onMemoryWarning()
    }
}

private fun blockedResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "utf-8",
    403,
    "Forbidden",
    mutableMapOf("Cache-Control" to "no-store"),
    ByteArrayInputStream(ByteArray(0))
)

private fun evaluate(view: WebView, script: String, onDone: (() -> Unit)? = null) {
    try {
        view.evaluateJavascript(script) { onDone?.invoke() }
    } catch (_: Throwable) {
        // WebView sudah dilepas.
        onDone?.invoke()
    }
}

/**
 * Lepas WebView dengan urutan aman: jalankan `EllenLive2D.dispose()` (destroy model, ticker, dan
 * konteks WebGL), lalu di callback-nya hentikan muatan, lepas antarmuka JS, arahkan ke
 * `about:blank`, baru `destroy()`.
 */
private fun releaseWebView(view: WebView) {
    var done = false
    fun finish() {
        if (done) return
        done = true
        try {
            view.stopLoading()
        } catch (_: Throwable) {
        }
        try {
            view.removeJavascriptInterface(BRIDGE_NAME)
        } catch (_: Throwable) {
        }
        try {
            view.webChromeClient = null
        } catch (_: Throwable) {
        }
        try {
            view.loadUrl("about:blank")
        } catch (_: Throwable) {
        }
        try {
            view.destroy()
        } catch (_: Throwable) {
        }
    }
    try {
        view.evaluateJavascript("window.EllenLive2D&&window.EllenLive2D.dispose()") { finish() }
    } catch (_: Throwable) {
        finish()
    }
}

/**
 * Fallback aman ke `assets/live2d/fallback.png` (gambar `鲨鱼妹.png` dari paket)
 * saat WebGL/WebView gagal, berkas hilang, atau sistem memanggil onTrimMemory.
 */
@Composable
fun EllenLive2DFallback(
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null) {
        value = withContext(Dispatchers.IO) {
            try {
                context.assets.open("live2d/ellen_joe/fallback.png").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } catch (_: Throwable) {
                null
            }
        }
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "Ellen Joe",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        val shape = remember { RoundedCornerShape(12.dp) }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(shape)
                .background(EllenColors.Charcoal.copy(alpha = 0.88f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MaterialText(
                text = Tr.t("Gagal memuat Live2D. Beralih ke gambar cadangan (mode aman)."),
                color = AmberUi.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(AmberUi.AccentSoft.copy(alpha = 0.22f))
                        .clickable { onRetry() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    MaterialText(
                        text = Tr.t("Coba lagi"),
                        color = AmberUi.Text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
