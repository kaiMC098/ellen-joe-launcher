package com.israadev.nuxlauncher.core.assistant2d

import kotlin.random.Random
import kotlin.math.roundToInt

/**
 * Model murni asisten 2D Ellen Joe: tanpa Android dan tanpa Compose, jadi bisa diuji di JVM.
 *
 * Modul ini sengaja ringan: tidak ada mesin 3D, tidak ada WebView, dan tidak ada model AI.
 * Yang digambar hanya lapisan sprite (PNG/WebP atau placeholder vektor) plus partikel Kanvas.
 */

/** Emosi utama yang bisa ditampilkan asisten. */
enum class AssistantState(val id: String) {
    IDLE("idle"),
    READY("ready"),
    THINKING("thinking"),
    SPEAKING("speaking"),
    ALERT("alert");

    companion object {
        fun fromId(id: String?): AssistantState =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: IDLE
    }
}

/**
 * Sub-emosi saat asisten menganggur. Dipilih acak setelah [AssistantIdleController.DEFAULT_IDLE_DELAY_MS]
 * tanpa interaksi, lalu berganti pelan-pelan selama diam terus.
 */
enum class AssistantIdleMood(val id: String) {
    SLEEPY("sleepy"),
    BORED("bored"),
    SIPPING_DRINK("sipping_drink"),
    PLAYING_TAIL("playing_tail");

    companion object {
        fun fromId(id: String?): AssistantIdleMood? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

/**
 * Emosi yang benar-benar digambar. [AssistantState] adalah emosi utama; sub-emosi menganggur
 * hanya menimpa IDLE/READY supaya percakapan tidak pernah tertutup oleh "mengantuk".
 */
enum class AssistantEmotion(val id: String) {
    IDLE("idle"),
    READY("ready"),
    THINKING("thinking"),
    SPEAKING("speaking"),
    ALERT("alert"),
    SLEEPY("sleepy"),
    BORED("bored"),
    SIPPING_DRINK("sipping_drink"),
    PLAYING_TAIL("playing_tail");

    companion object {
        fun of(state: AssistantState, mood: AssistantIdleMood? = null): AssistantEmotion {
            if (state != AssistantState.IDLE && state != AssistantState.READY) {
                return when (state) {
                    AssistantState.THINKING -> THINKING
                    AssistantState.SPEAKING -> SPEAKING
                    AssistantState.ALERT -> ALERT
                    // Sudah disaring di atas: IDLE/READY tidak pernah sampai ke sini.
                    AssistantState.IDLE, AssistantState.READY -> IDLE
                }
            }
            val moodEmotion = mood?.let { entries.firstOrNull { e -> e.id == it.id } }
            if (moodEmotion != null) return moodEmotion
            return if (state == AssistantState.READY) READY else IDLE
        }
    }
}

/**
 * Seragam Ellen yang tersedia. [accentArgb] adalah warna aksen kaca/partikel; disimpan sebagai
 * ARGB mentah supaya model tetap bebas dari Compose.
 *
 * [CUSTOM_PACK] memakai gambar pengguna dari `filesDir/assistant_2d/custom_pack/`.
 */
enum class EllenOutfit(
    val id: String,
    val label: String,
    val accentArgb: Long,
    val isCustom: Boolean = false
) {
    MAID_DEFAULT("maid_default", "Hầu gái", 0xFFE11D48),
    SCHOOL_CASUAL("school_casual", "Học đường", 0xFFF472B6),
    SHARK_NIGHT("shark_night", "Cá mập đêm", 0xFFA78BFA),
    CUSTOM_PACK("custom_pack", "Gói tùy chỉnh", 0xFFFDA4AF, isCustom = true);

    companion object {
        val Default: EllenOutfit = MAID_DEFAULT

        /** Nilai tak dikenal (berkas lama/rusak) kembali ke seragam bawaan, bukan crash. */
        fun fromId(id: String?): EllenOutfit =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: Default
    }
}

/** Gaya partikel latar. Digambar di [AssistantVfxLayer] dengan Kanvas biasa. */
enum class AssistantVfxStyle {
    /** Maid: kelopak merah pelan dan garis tipis. */
    PETALS,

    /** Học đường: bokeh ấm và hạt bụi/lá rơi chéo. */
    BOKEH_POLLEN,

    /** Cá mập đêm: bong bóng mờ và ánh sáng nhẹ (dịu hơn). */
    BUBBLES_SPARKLE,

    /** Gói tùy chỉnh: ánh lấp lánh san hô đơn giản. */
    CUSTOM_SPARKLE
}

/**
 * Resep efek per seragam. Semua nilai kecil dan relatif: satu lapisan Kanvas, tanpa tekstur
 * tambahan, supaya tidak berebut CPU/GPU dengan JVM Minecraft.
 */
data class OutfitVfxConfig(
    val style: AssistantVfxStyle,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val particleCount: Int,
    val speed: Float,
    val glowAlpha: Float,
    val dimmed: Boolean = false
) {
    companion object {
        fun of(outfit: EllenOutfit): OutfitVfxConfig = when (outfit) {
            EllenOutfit.MAID_DEFAULT -> OutfitVfxConfig(
                style = AssistantVfxStyle.PETALS,
                primaryArgb = 0xFFE11D48,
                secondaryArgb = 0xFFFDA4AF,
                particleCount = 14,
                speed = 0.35f,
                glowAlpha = 0.20f
            )
            EllenOutfit.SCHOOL_CASUAL -> OutfitVfxConfig(
                style = AssistantVfxStyle.BOKEH_POLLEN,
                primaryArgb = 0xFFF472B6,
                secondaryArgb = 0xFFFFD7A8,
                particleCount = 12,
                speed = 0.50f,
                glowAlpha = 0.16f
            )
            EllenOutfit.SHARK_NIGHT -> OutfitVfxConfig(
                style = AssistantVfxStyle.BUBBLES_SPARKLE,
                primaryArgb = 0xFFA78BFA,
                secondaryArgb = 0xFFCBD5E1,
                particleCount = 9,
                speed = 0.22f,
                glowAlpha = 0.12f,
                dimmed = true
            )
            EllenOutfit.CUSTOM_PACK -> OutfitVfxConfig(
                style = AssistantVfxStyle.CUSTOM_SPARKLE,
                primaryArgb = 0xFFFDA4AF,
                secondaryArgb = 0xFFE11D48,
                particleCount = 10,
                speed = 0.30f,
                glowAlpha = 0.14f
            )
        }
    }
}

/**
 * Kebijakan VFX yang murni dan mudah diuji.
 *
 * - Preset kaca OFF → VFX mati (permukaan tembus pandang biasa tidak punya lapisan efek).
 * - Animasi UI dimatikan → VFX mati (menghormati pengaturan hemat).
 * - Hemat baterai → kerapatan dikurangi, bukan dimatikan, supaya Ellen tetap hidup.
 */
object AssistantVfxPolicy {
    const val POWER_SAVER_DENSITY = 0.35f

    fun enabled(glassLevelOff: Boolean, animationsOn: Boolean): Boolean =
        !glassLevelOff && animationsOn

    fun densityScale(powerSaver: Boolean): Float =
        if (powerSaver) POWER_SAVER_DENSITY else 1f

    fun particleCount(baseCount: Int, densityScale: Float): Int =
        (baseCount * densityScale.coerceIn(0f, 1f)).roundToInt().coerceAtLeast(0)
}

/** Aksi pengguna/komponen yang mengatur ulang timer menganggur. */
enum class AssistantActionKind {
    TAP,
    HEADPAT,
    OUTFIT_SELECTED,
    SPEECH_STARTED,
    SPEECH_FINISHED,
    ALERT_ACKNOWLEDGED
}

/** Satu aksi dengan waktu kejadian (ms, dari `SystemClock.elapsedRealtime`). */
data class AssistantAction(
    val kind: AssistantActionKind,
    val atMs: Long,
    val outfit: EllenOutfit? = null
)

/**
 * Kalimat pendek untuk gelembung kaca. Sumbernya bahasa Indonesia (bahasa sumber aplikasi),
 * lalu diterjemahkan oleh lapisan i18n yang sudah ada saat digambar.
 */
object AssistantSpeechLines {
    fun greeting(random: Random = Random.Default): String = pick(
        listOf(
            "Halo. Aku Ellen. Mau cek performa atau baca log?",
            "Sedang apa? Aku bisa bantu ringkas log dan saran cepat.",
            "Aku di sini. Ketuk aku kalau butuh sesuatu."
        ),
        random
    )

    fun idle(mood: AssistantIdleMood, random: Random = Random.Default): String = when (mood) {
        AssistantIdleMood.SLEEPY -> pick(
            listOf("Zzz... bangunkan aku kalau perlu.", "Sedikit istirahat dulu, ya..."),
            random
        )
        AssistantIdleMood.BORED -> pick(
            listOf("Hmm... ada yang bisa kubantu?", "Bos, jangan diam saja. Aku bosan."),
            random
        )
        AssistantIdleMood.SIPPING_DRINK -> pick(
            listOf("Teh dulu. Sebentar.", "Seruput... mau satu gelas juga?"),
            random
        )
        AssistantIdleMood.PLAYING_TAIL -> pick(
            listOf("Ekor hiu tidak suka disentuh...", "Lihat ekorku. Bukan mainan, tahu."),
            random
        )
    }

    fun outfit(outfit: EllenOutfit): String = when (outfit) {
        EllenOutfit.MAID_DEFAULT -> "Seragam maid. Rapi, kan?"
        EllenOutfit.SCHOOL_CASUAL -> "Seragam sekolah. Lebih santai."
        EllenOutfit.SHARK_NIGHT -> "Mode hiu malam. Gelap dan tenang."
        EllenOutfit.CUSTOM_PACK -> "Paket gambarmu sendiri. Keren."
    }

    fun alert(): String = "Kunci API belum diisi. Buka asisten untuk mengaturnya."

    private fun pick(lines: List<String>, random: Random): String =
        lines[random.nextInt(lines.size)]
}
