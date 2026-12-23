package com.israadev.nuxlauncher.core.assistant2d

import kotlin.random.Random

/**
 * Mesin keadaan "menganggur" Ellen: murni, tanpa Android, dengan waktu dan acak yang disuntikkan
 * supaya bisa diuji.
 *
 * Aturan:
 * - Setelah [DEFAULT_IDLE_DELAY_MS] (15 detik) tanpa interaksi, satu sub-emosi dipilih acak.
 * - Selama tetap diam, sub-emosi berganti tiap [DEFAULT_ROTATE_MS] (tidak pernah sama dua kali
 *   berturut-turut) dan gelembung bicaranya ikut berganti.
 * - Sentuhan, ketikan, jawaban, atau aksi apa pun mengatur ulang timer dan menghapus gelembung.
 * - Saat asisten sedang sibuk (THINKING/SPEAKING/ALERT), sub-emosi tidak dipakai.
 */
class AssistantIdleController(
    startMs: Long = 0L,
    private val idleDelayMs: Long = DEFAULT_IDLE_DELAY_MS,
    private val rotateDelayMs: Long = DEFAULT_ROTATE_MS,
    private val random: Random = Random.Default
) {
    companion object {
        const val DEFAULT_IDLE_DELAY_MS = 15_000L
        const val DEFAULT_ROTATE_MS = 11_000L
    }

    private var lastInteractionMs: Long = startMs
    private var moodSinceMs: Long = startMs
    private var state: AssistantState = AssistantState.IDLE
    private var wasBusy: Boolean = false

    /** Sub-emosi yang sedang tampil, atau null bila belum 15 detik / baru berinteraksi. */
    var mood: AssistantIdleMood? = null
        private set

    /** Kalimat gelembung untuk [mood] saat ini. */
    var bubble: String? = null
        private set

    /** Waktu interaksi terakhir (ms). */
    fun lastInteractionMs(): Long = lastInteractionMs

    /** Lama diam sejak interaksi terakhir. */
    fun idleElapsedMs(nowMs: Long): Long = (nowMs - lastInteractionMs).coerceAtLeast(0L)

    /** Aksi pengguna: selalu mengatur ulang timer dan menghapus gelembung. */
    fun onAction(action: AssistantAction, nowMs: Long) {
        lastInteractionMs = nowMs
        mood = null
        bubble = null
    }

    /**
     * Keadaan asisten berubah. Saat masuk keadaan sibuk sub-emosi dihapus; saat kembali
     * menganggur timer mulai dari sekarang, bukan dari sebelum bicara.
     */
    fun onState(state: AssistantState, nowMs: Long) {
        val busy = state != AssistantState.IDLE && state != AssistantState.READY
        if (busy) {
            mood = null
            bubble = null
        } else if (wasBusy) {
            lastInteractionMs = nowMs
            mood = null
            bubble = null
        }
        wasBusy = busy
        this.state = state
    }

    /**
     * Dipanggil berkala (mis. tiap 500 ms) selama panel terlihat dan aplikasi di depan.
     * Mengembalikan sub-emosi yang tampil, atau null bila belum waktunya / sedang sibuk.
     */
    fun tick(nowMs: Long): AssistantIdleMood? {
        if (state != AssistantState.IDLE && state != AssistantState.READY) return null
        if (idleElapsedMs(nowMs) < idleDelayMs) return null

        val current = mood
        if (current == null || nowMs - moodSinceMs >= rotateDelayMs) {
            val next = pickDifferent(current)
            mood = next
            moodSinceMs = nowMs
            bubble = AssistantSpeechLines.idle(next, random)
        }
        return mood
    }

    private fun pickDifferent(current: AssistantIdleMood?): AssistantIdleMood {
        val all = AssistantIdleMood.entries
        val candidates = if (current == null) all else all.filter { it != current }
        val pool = candidates.ifEmpty { all }
        return pool[random.nextInt(pool.size)]
    }
}
