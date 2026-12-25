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
    /** Ekspresi aktif gửi tới WebView (Epsilon mặc định: Normal/Smile/...). */
    val mood: String = "Normal",
    /** Nama gerakan yang diminta, `idle` atau `idle2`. */
    val motion: String = "idle",
    val physicsEnabled: Boolean = true,
    val textureScale: Int = 2048,
    val paused: Boolean = true,
    /** Ekspresi yang dilaporkan WebView lewat `onMoodChanged`. */
    val activeExpression: String = ""
)

/**
 * Pemetaan murni giữa trạng thái trợ lý 2D và model Live2D.
 *
 * Mặc định: Epsilon (nhẹ, sạch) với expression/motion có sẵn trong runtime.
 * Ellen Joe (gói import cục bộ) vẫn hỗ trợ qua mapping riêng.
 */
object EllenLive2DMapping {
    const val MODEL_EPSILON = "epsilon"
    const val MODEL_IMPORTED = "imported"
    const val MODEL_STATIC = "static"

    val EPSILON_EXPRESSIONS: List<String> = listOf("Normal", "Smile", "Angry", "Sad", "Surprised", "Blushing", "f01", "f02")
    val ELLEN_EXPRESSIONS: List<String> = listOf("black", "red", "shock", "shou", "shuiyin", "tang")
    val EXPRESSIONS: List<String> = EPSILON_EXPRESSIONS
    const val MOTION_GROUP = "Idle"
    const val TEXTURE_SCALE_LOW = 1024
    const val TEXTURE_SCALE_BALANCED = 2048
    const val TEXTURE_SCALE_HIGH = 4096
    val TEXTURE_SCALES: List<Int> = listOf(TEXTURE_SCALE_LOW, TEXTURE_SCALE_BALANCED, TEXTURE_SCALE_HIGH)

    /** Mapping cho model Epsilon (mặc định). */
    fun expressionForEpsilon(state: AssistantState, mood: AssistantIdleMood?): String = when (state) {
        AssistantState.ALERT -> "Surprised"
        AssistantState.THINKING -> "f02"
        AssistantState.SPEAKING -> "Smile"
        AssistantState.READY -> "Smile"
        AssistantState.IDLE -> when (mood) {
            AssistantIdleMood.SLEEPY -> "Sad"
            AssistantIdleMood.BORED -> "Normal"
            AssistantIdleMood.SIPPING_DRINK -> "Blushing"
            AssistantIdleMood.PLAYING_TAIL -> "Smile"
            null -> "Normal"
        }
    }

    /** Motion cho Epsilon: idle/tap/flick/shake (tên được JS map sang group Cubism). */
    fun motionForEpsilon(state: AssistantState, mood: AssistantIdleMood?): String = when (state) {
        AssistantState.ALERT -> "shake"
        AssistantState.THINKING -> "flick"
        AssistantState.SPEAKING -> "tap"
        AssistantState.READY -> "idle"
        AssistantState.IDLE -> when (mood) {
            AssistantIdleMood.SLEEPY -> "idle"
            AssistantIdleMood.BORED -> "flickdown"
            AssistantIdleMood.SIPPING_DRINK -> "tap"
            AssistantIdleMood.PLAYING_TAIL -> "flickup"
            null -> "idle"
        }
    }

    /** Kept for Ellen Joe imported package compatibility. */
    fun expressionForEllen(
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

    /** Keadaan asisten + sub-emosi -> biểu cảm. Mặc định dùng Epsilon. */
    fun expressionFor(
        state: AssistantState,
        mood: AssistantIdleMood?,
        @Suppress("UNUSED_PARAMETER") outfit: EllenOutfit = EllenOutfit.MAID_DEFAULT,
        modelId: String = MODEL_EPSILON
    ): String = if (modelId == MODEL_IMPORTED) expressionForEllen(state, mood, outfit) else expressionForEpsilon(state, mood)

    /** Gerakan cho model hiện tại. */
    fun motionFor(state: AssistantState, mood: AssistantIdleMood?, modelId: String = MODEL_EPSILON): String =
        if (modelId == MODEL_IMPORTED) {
            if (state == AssistantState.IDLE && mood != null) "idle2" else "idle"
        } else {
            motionForEpsilon(state, mood)
        }"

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
