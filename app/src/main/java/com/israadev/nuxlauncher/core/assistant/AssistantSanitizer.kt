package com.israadev.nuxlauncher.core.assistant

import com.israadev.nuxlauncher.core.crash.LogRedactor

/**
 * Pembersih teks sebelum dikirim ke penyedia AI asisten. Dua lapis:
 *
 * 1. [LogRedactor] yang sudah dipakai Crash Analyzer: token sesi, kata sandi, header Authorization,
 *    Bearer, dan JWT disamarkan.
 * 2. Aturan tambahan di sini: kunci API yang berbentuk khas (AIza..., sk-...), email, alamat server
 *    ber-kredensial, dan path absolut (Android/Linux/Windows/home) yang biasanya memuat nama pengguna
 *    atau nama instance.
 *
 * Hasilnya juga dipotong ke [MAX_CHARS] (awal dan akhir dipertahankan) supaya tidak mengirim berkas
 * log raksasa. Fungsi ini murni Kotlin dan hanya dipanggil saat pengguna menekan Kirim.
 */
object AssistantSanitizer {

    /** Batas teks yang dikirim dalam satu permintaan. */
    const val MAX_CHARS = 12_000
    private const val HEAD_CHARS = 3_000

    private val URL_CREDENTIALS = Regex("""(https?://)[^/\s@]+@""", RegexOption.IGNORE_CASE)
    private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

    // Path absolut yang umum di log Android/Java: /data/user/0/..., /storage/emulated/0/..., /home/nama/...
    // Satu segmen awal yang dikenal lalu sisa path tanpa spasi. Ditulis tanpa pengulangan bersarang supaya
    // tidak ada backtracking berlebihan pada log panjang.
    private val UNIX_PATH = Regex(
        """(?<![\w])/(?:data|storage|sdcard|mnt|system|proc|dev|home|Users|tmp|var|opt|usr|private|product|apex|vendor|etc)[^\s"'<>:,;)\]]*""",
        RegexOption.IGNORE_CASE
    )
    private val WINDOWS_PATH = Regex("""\b[A-Za-z]:\\[^\s"'<>|]*""")
    private val HOME_PATH = Regex("""~(?=/)[^\s"'<>]*""")

    // Bentuk kunci API yang lazim. Ini jaring pengaman bila barisnya tidak memuat kata "token"/"secret",
    // sehingga pemeriksaan cepat LogRedactor melewatinya.
    private val API_KEY = Regex(
        """(?i)\b(?:AIza[0-9A-Za-z_-]{20,}|sk-ant-[0-9A-Za-z_-]{16,}|sk-[0-9A-Za-z_-]{16,}|hf_[0-9A-Za-z]{16,}|ghp_[0-9A-Za-z]{16,}|xox[bap]-[0-9A-Za-z-]{10,})"""
    )

    /**
     * Membersihkan [text]. [secret] (mis. kunci API yang sedang dipakai) dibuang lebih dulu secara
     * persis, jadi kunci tidak pernah ikut terkirim walaupun pengguna menempelkannya ke log.
     */
    fun sanitize(text: String, secret: String = ""): String {
        if (text.isBlank()) return ""
        var out = text
        if (secret.isNotBlank()) out = out.replace(secret, "***")
        out = LogRedactor.redact(out)
        out = URL_CREDENTIALS.replace(out) { it.groupValues[1] }
        out = API_KEY.replace(out, "***")
        out = EMAIL.replace(out, "[email]")
        out = UNIX_PATH.replace(out, "[path]")
        out = WINDOWS_PATH.replace(out, "[path]")
        out = HOME_PATH.replace(out, "[path]")
        return trim(out)
    }

    /** Potong ke [max] karakter dengan menyimpan awal dan akhir teks (bagian paling berguna di log). */
    fun trim(text: String, max: Int = MAX_CHARS): String {
        if (max <= 0) return ""
        if (text.length <= max) return text
        val marker = "\n\n[...]\n\n"
        if (max <= marker.length) return text.take(max)
        val head = text.substring(0, minOf(HEAD_CHARS, max - marker.length))
        val tailLen = max - head.length - marker.length
        val tail = text.substring(text.length - tailLen)
        return head + marker + tail
    }
}
