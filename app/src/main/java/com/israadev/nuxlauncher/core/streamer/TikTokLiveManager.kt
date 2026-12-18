package com.israadev.nuxlauncher.core.streamer

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Sự kiện TikTok Live đã được làm sạch để hiển thị overlay (không chứa session/cookie). */
data class TikTokEvent(
    val id: Long = System.currentTimeMillis(),
    val type: String,
    val user: String = "",
    val message: String = ""
)

private const val MAX_EVENTS = 50
private const val MIN_BACKOFF_MS = 2_000L
private const val MAX_BACKOFF_MS = 30_000L

/**
 * Quản lý kết nối TikTok Live (JitPack: TikTokLiveJava Client).
 *
 * Dùng reflection để không làm gãy compile khi dependency chưa được resolve offline.
 * Khi dependency có mặt, gọi đúng API: TikTokLive.newClient(username).configure { setSessionId(...) }
 * và các event onComment/onGift/onRoomInfo/onJoin/onFollow/onError/onDisconnected.
 *
 * An toàn: không log sessionId, giới hạn 50 event, dừng khi overlay tắt/lowEndMode/vào game.
 */
object TikTokLiveManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _events = MutableStateFlow<List<TikTokEvent>>(emptyList())
    val events: StateFlow<List<TikTokEvent>> = _events.asStateFlow()

    private val _status = MutableStateFlow("idle")
    val status: StateFlow<String> = _status.asStateFlow()

    @Volatile
    private var client: Any? = null

    @Volatile
    private var connectJob: Job? = null

    @Volatile
    private var desiredUser: String = ""

    @Volatile
    private var desiredSessionId: String? = null

    @Volatile
    private var manuallyStopped: Boolean = true

    fun connect(user: String, sessionId: String?) {
        val cleanUser = user.trim().trimStart('@')
        val cleanSession = sessionId?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanUser.isEmpty()) {
            disconnect()
            return
        }
        desiredUser = cleanUser
        desiredSessionId = cleanSession
        manuallyStopped = false
        connectJob?.cancel()
        connectJob = scope.launch {
            var backoff = MIN_BACKOFF_MS
            while (!manuallyStopped) {
                val ok = runCatching { connectOnce(cleanUser, cleanSession) }.isSuccess
                if (manuallyStopped) break
                _status.value = "reconnecting"
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(MAX_BACKOFF_MS)
                if (ok) backoff = MIN_BACKOFF_MS
            }
        }
    }

    fun disconnect() {
        manuallyStopped = true
        connectJob?.cancel()
        connectJob = null
        val old = client
        client = null
        runCatching {
            old?.javaClass?.methods?.firstOrNull { it.name == "disconnect" && it.parameterCount == 0 }
                ?.invoke(old)
        }
        _status.value = "disconnected"
    }

    /** Dừng khi overlay tắt / low-end / vào game. */
    fun stopIfInactive(overlayEnabled: Boolean, lowEndMode: Boolean, inGame: Boolean) {
        if (!overlayEnabled || lowEndMode || inGame) {
            if (!manuallyStopped || client != null) disconnect()
        }
    }

    fun clearEvents() {
        _events.value = emptyList()
    }

    private fun push(event: TikTokEvent) {
        _events.value = (_events.value + event).takeLast(MAX_EVENTS)
    }

    private fun safeUser(raw: Any?): String {
        return runCatching {
            val u = raw ?: return ""
            val m = u.javaClass.methods.firstOrNull { it.name == "getUniqueId" && it.parameterCount == 0 }
                ?: u.javaClass.methods.firstOrNull { it.name == "getNickName" && it.parameterCount == 0 }
                ?: u.javaClass.methods.firstOrNull { it.name == "getProfileName" && it.parameterCount == 0 }
            (m?.invoke(u) as? String)?.trim().orEmpty()
        }.getOrDefault("")
    }

    private fun safeText(raw: Any?, fallback: String = ""): String {
        return runCatching { raw?.toString()?.trim().orEmpty().ifEmpty { fallback } }.getOrDefault(fallback)
    }

    private fun connectOnce(user: String, sessionId: String?) {
        runCatching {
            client?.javaClass?.methods?.firstOrNull { it.name == "disconnect" && it.parameterCount == 0 }
                ?.invoke(client)
        }
        _status.value = "connecting"

        val tikTokLiveClass = Class.forName("io.github.jwdeveloper.tiktok.TikTokLive")
        val newClient = tikTokLiveClass.methods.first { it.name == "newClient" && it.parameterCount == 1 }
        var built: Any = newClient.invoke(null, user) ?: error("TikTok client null")

        // configure { settings -> settings.setSessionId(...) }
        val configure = built.javaClass.methods.firstOrNull { it.name == "configure" && it.parameterCount == 1 }
        if (configure != null && !sessionId.isNullOrBlank()) {
            val paramType = configure.parameterTypes[0]
            val config = java.lang.reflect.Proxy.newProxyInstance(paramType.classLoader, arrayOf(paramType)) { _, method, args ->
                if (method.name == "accept" || method.name == "apply" || method.name == "onConfig") {
                    val settings = args?.firstOrNull()
                    if (settings != null) {
                        runCatching {
                            settings.javaClass.methods.firstOrNull { it.name == "setSessionId" && it.parameterCount == 1 }
                                ?.invoke(settings, sessionId)
                        }
                        // Không log sessionId.
                    }
                }
                null
            }
            built = configure.invoke(built, config) ?: built
        }

        client = built

        fun on(eventName: String, handler: (Any?) -> Unit) {
            runCatching {
                val m = built.javaClass.methods.firstOrNull { it.name == eventName && it.parameterCount == 1 } ?: return@runCatching
                val pType = m.parameterTypes[0]
                val proxy = java.lang.reflect.Proxy.newProxyInstance(pType.classLoader, arrayOf(pType)) { _, _, args ->
                    handler(args?.firstOrNull())
                    null
                }
                m.invoke(built, proxy)
            }
        }

        on("onConnected") {
            _status.value = "connected"
            push(TikTokEvent(type = "system", message = "Connected"))
        }
        on("onDisconnected") { _status.value = "disconnected" }
        on("onError") { event ->
            val err = runCatching {
                event?.javaClass?.methods?.firstOrNull { it.name == "getException" && it.parameterCount == 0 }?.invoke(event)
            }.getOrNull() as? Throwable
            val msg = redactSession(err?.message ?: "error")
            _status.value = "error"
            push(TikTokEvent(type = "error", message = msg.take(120)))
        }
        on("onComment") { event ->
            val u = safeUser(runCatching { event?.javaClass?.methods?.firstOrNull { it.name == "getUser" }?.invoke(event) }.getOrNull())
            val msg = safeText(runCatching { event?.javaClass?.methods?.firstOrNull { it.name == "getComment" }?.invoke(event) }.getOrNull())
            push(TikTokEvent(type = "comment", user = u, message = msg.take(120)))
        }
        on("onGift") { event ->
            val u = safeUser(runCatching { event?.javaClass?.methods?.firstOrNull { it.name == "getUser" }?.invoke(event) }.getOrNull())
            val giftObj = runCatching { event?.javaClass?.methods?.firstOrNull { it.name == "getGift" }?.invoke(event) }.getOrNull()
            val gift = safeText(runCatching { giftObj?.javaClass?.methods?.firstOrNull { it.name == "getName" }?.invoke(giftObj) }.getOrNull(), "gift")
            push(TikTokEvent(type = "gift", user = u, message = gift.take(80)))
        }
        on("onJoin") { event ->
            val u = safeUser(runCatching { event?.javaClass?.methods?.firstOrNull { it.name == "getUser" }?.invoke(event) }.getOrNull())
            if (u.isNotEmpty()) push(TikTokEvent(type = "join", user = u, message = "joined"))
        }
        on("onFollow") { event ->
            val u = safeUser(runCatching { event?.javaClass?.methods?.firstOrNull { it.name == "getUser" }?.invoke(event) }.getOrNull())
            if (u.isNotEmpty()) push(TikTokEvent(type = "follow", user = u, message = "followed"))
        }
        on("onRoomInfo") { _status.value = "live" }

        val connect = built.javaClass.methods.firstOrNull { it.name == "connect" && it.parameterCount == 0 }
            ?: built.javaClass.methods.firstOrNull { it.name == "connectAsync" && it.parameterCount == 0 }
        connect?.invoke(built)
    }
}
