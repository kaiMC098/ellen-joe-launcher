package com.israadev.nuxlauncher.core.assistant2d

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Satu-satunya sumber kebenaran untuk keadaan Live2D Ellen Joe.
 *
 * Jembatan JavaScript (`@JavascriptInterface`) hanya memanggil empat callback:
 * [onModelReady], [onModelError], [onMoodChanged], [onMemoryWarning]. Perintah ke WebView
 * ([setMood], [playMotion], [setPhysicsEnabled], [setTextureScale], [setPaused]) disimpan di
 * [state] lalu didorong oleh composable saat WebView siap.
 */
class EllenLive2DController(
    initialScale: Int = EllenLive2DMapping.TEXTURE_SCALE_BALANCED
) {
    private val _state = MutableStateFlow(
        EllenAiUiState(textureScale = EllenLive2DMapping.normalizeTextureScale(initialScale))
    )
    val state: StateFlow<EllenAiUiState> = _state.asStateFlow()

    val uiState: EllenAiUiState get() = _state.value

    fun setMood(expName: String) {
        val clean = expName.trim()
        if (clean.isEmpty()) return
        val allowed = EllenLive2DMapping.EPSILON_EXPRESSIONS + EllenLive2DMapping.ELLEN_EXPRESSIONS
        val resolved = allowed.firstOrNull { it.equals(clean, ignoreCase = true) } ?: return
        _state.update { if (it.mood == resolved) it else it.copy(mood = resolved) }
    }

    fun playMotion(motionName: String) {
        val clean = motionName.trim().ifEmpty { "idle" }
        _state.update { if (it.motion == clean) it else it.copy(motion = clean) }
    }

    fun setPhysicsEnabled(enabled: Boolean) {
        _state.update { if (it.physicsEnabled == enabled) it else it.copy(physicsEnabled = enabled) }
    }

    fun setTextureScale(scale: Int) {
        val normalized = EllenLive2DMapping.normalizeTextureScale(scale)
        _state.update {
            if (it.textureScale == normalized && !it.usingFallback) it
            else it.copy(textureScale = normalized)
        }
    }

    fun setPaused(paused: Boolean) {
        _state.update { if (it.paused == paused) it else it.copy(paused = paused) }
    }

    // --- Callback dari JavaScript (empat metode @JavascriptInterface) ------------------------

    fun onModelReady() {
        _state.update {
            it.copy(status = EllenLive2DStatus.READY, usingFallback = false, fallbackReason = null)
        }
    }

    fun onModelError(message: String?) {
        fallback("error:" + (message?.take(160)?.ifBlank { "unknown" } ?: "unknown"))
    }

    fun onMoodChanged(name: String) {
        _state.update { it.copy(activeExpression = name.trim().take(32)) }
    }

    fun onMemoryWarning() {
        fallback("low_memory")
    }

    /** Pindah ke gambar cadangan (mode aman) tanpa crash; dipanggil juga oleh onTrimMemory. */
    fun fallback(reason: String) {
        _state.update {
            it.copy(
                status = EllenLive2DStatus.ERROR,
                usingFallback = true,
                fallbackReason = reason,
                paused = true
            )
        }
    }

    /** Kesempatan mencoba ulang setelah pengguna menekan tombol coba lagi. */
    fun retry() {
        _state.update {
            it.copy(
                status = EllenLive2DStatus.LOADING,
                usingFallback = false,
                fallbackReason = null,
                paused = false
            )
        }
    }
}
