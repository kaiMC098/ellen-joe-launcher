package com.israadev.nuxlauncher.core.assistant2d

/**
 * Keadaan UI Live2D Ellen Joe yang dibagikan antara WebView, panel Compose, dan pengujian.
 * Semua nilai berupa tipe murni (tanpa Android) supaya aturan pemetaan bisa diuji di JVM.
 */
enum class EllenLive2DStatus { LOADING, READY, ERROR }

data class EllenAiUiState(
    val status: EllenLive2DStatus = EllenLive2DStatus.LOADING,
    val usingFallback: Boolean = false,
    val fallbackReason: String? = null,
    /** Ekspresi aktif yang dikirim ke WebView, mis. `tang`, `shock`, `red`. */
    val mood: String = "black",
    /** Nama gerakan yang diminta, `idle` atau `idle2`. */
    val motion: String = "idle",
    val physicsEnabled: Boolean = true,
    val textureScale: Int = 2048,
    val paused: Boolean = true,
    /** Ekspresi yang dilaporkan WebView lewat `onMoodChanged`. */
    val activeExpression: String = ""
)

/**
 * Pemetaan murni antara keadaan asisten 2D dan model Live2D Ellen Joe.
 *
 * Berkas ekspresi yang dibundel: `black`, `red`, `shock`, `shou`, `shuiyin`, `tang`.
 * Berkas gerakan: `motions/idle.motion3.json` dan `motions/idle2.motion3.json`
 * (keduanya berada di grup Cubism `Idle`).
 */
object EllenLive2DMapping {
    val EXPRESSIONS: List<String> = listOf("black", "red", "shock", "shou", "shuiyin", "tang")
    const val MOTION_GROUP = "Idle"
    const val TEXTURE_SCALE_LOW = 1024
    const val TEXTURE_SCALE_BALANCED = 2048
    const val TEXTURE_SCALE_HIGH = 4096
    val TEXTURE_SCALES: List<Int> = listOf(TEXTURE_SCALE_LOW, TEXTURE_SCALE_BALANCED, TEXTURE_SCALE_HIGH)

    /** Keadaan asisten + sub-emosi menganggur -> nama berkas ekspresi. */
    fun expressionFor(
        state: AssistantState,
        mood: AssistantIdleMood?,
        @Suppress("UNUSED_PARAMETER") outfit: EllenOutfit = EllenOutfit.MAID_DEFAULT
    ): String = when (state) {
        AssistantState.ALERT -> "shock"
        AssistantState.THINKING -> "shou"
        AssistantState.SPEAKING -> "tang"
        AssistantState.READY -> "red"
        AssistantState.IDLE -> when (mood) {
            AssistantIdleMood.SLEEPY -> "shuiyin"
            AssistantIdleMood.BORED -> "shou"
            AssistantIdleMood.SIPPING_DRINK -> "tang"
            AssistantIdleMood.PLAYING_TAIL -> "red"
            null -> "black"
        }
    }

    /** Gerakan yang diputar: idle kedua dipakai saat sub-emosi menganggur aktif. */
    fun motionFor(state: AssistantState, mood: AssistantIdleMood?): String =
        if (state == AssistantState.IDLE && mood != null) "idle2" else "idle"

    /** Skala tekstur bawaan: 1024 untuk perangkat RAM rendah/mode hemat, 2048 untuk lainnya. */
    fun defaultTextureScale(lowRamDevice: Boolean, lowEndMode: Boolean): Int =
        if (lowRamDevice || lowEndMode) TEXTURE_SCALE_LOW else TEXTURE_SCALE_BALANCED

    /** Hanya 1024, 2048, atau 4096 yang diterima; nilai lain turun ke tier didukung terdekat (minimal 1024). */
    fun normalizeTextureScale(value: Int): Int = when {
        value >= TEXTURE_SCALE_HIGH -> TEXTURE_SCALE_HIGH
        value >= TEXTURE_SCALE_BALANCED -> TEXTURE_SCALE_BALANCED
        else -> TEXTURE_SCALE_LOW
    }

    /** Indeks gerakan Cubism di grup `Idle` untuk nama `idle`/`idle2`. */
    fun motionIndex(motionName: String?): Int =
        if (motionName?.trim()?.equals("idle2", ignoreCase = true) == true) 1 else 0

    // Disamakan dengan konstanta ComponentCallbacks2 (Android) supaya bisa diuji di JVM.
    const val TRIM_MEMORY_RUNNING_LOW = 10
    const val TRIM_MEMORY_RUNNING_CRITICAL = 15
    const val TRIM_MEMORY_COMPLETE = 80

    /**
     * Apakah level `onTrimMemory` harus memicu fallback gambar aman.
     *
     * Hanya tekanan memori nyata saat proses masih dipakai (RUNNING_LOW / RUNNING_CRITICAL) atau
     * saat proses dibuang (COMPLETE). UI_HIDDEN (20) dan BACKGROUND (40) sengaja tidak dihitung:
     * keduanya dikirim setiap kali pengguna menekan Home, bukan tanda RAM habis, jadi tidak boleh
     * mematikan Live2D secara permanen.
     */
    fun shouldFallbackOnTrimMemory(level: Int): Boolean =
        level == TRIM_MEMORY_RUNNING_LOW ||
            level == TRIM_MEMORY_RUNNING_CRITICAL ||
            level == TRIM_MEMORY_COMPLETE
}
