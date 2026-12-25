package com.israadev.nuxlauncher.core.assistant

/**
 * Asisten AI opsional (Fase 5). Model AI TIDAK ikut di APK: launcher hanya berbicara dengan API
 * awan milik pengguna (Gemini atau endpoint yang kompatibel dengan OpenAI) memakai kunci API
 * pengguna sendiri. Bawaannya MATI; tidak ada permintaan yang dikirim tanpa tekanan tombol Kirim.
 */

/** Nhà cung cấp được hỗ trợ. [id] disimpan di [com.israadev.nuxlauncher.core.models.LauncherSettings.assistantProvider]. */
enum class AssistantProviderType(val id: String, val label: String) {
    GEMINI("gemini", "Google Gemini"),
    OPENAI_COMPATIBLE("openai", "OpenAI-compatible");

    companion object {
        /** Nilai tak dikenal (berkas pengaturan lama/rusak) kembali ke Gemini, bukan crash. */
        fun fromId(id: String?): AssistantProviderType =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: GEMINI
    }
}

/** Pilihan non-rahasia asisten. Kunci API TIDAK pernah ada di sini (disimpan di SecretStore). */
data class AssistantConfig(
    val provider: AssistantProviderType = AssistantProviderType.GEMINI,
    val baseUrl: String = "",
    val model: String = ""
)

/** Jenis kegagalan yang dikenal layar asisten, supaya pesannya jelas dan seragam. */
enum class AssistantErrorKind {
    /** Belum diaktifkan, kunci kosong, model/alamat belum diisi, atau alamat tidak diizinkan. */
    NOT_CONFIGURED,

    /** Kunci ditolak penyedia (401/403, atau 400 "API key not valid" milik Gemini). */
    INVALID_KEY,

    /** Kuota/permintaan terlalu sering (429). */
    RATE_LIMIT,

    /** Tidak ada koneksi, atau server tidak bisa dihubungi. */
    OFFLINE,

    /** Server penyedia bermasalah (5xx) atau menjawab dengan galat lain. */
    SERVER,

    /** Jawaban tidak bisa dibaca / model tidak ditemukan / permintaan ditolak. */
    BAD_RESPONSE
}

/** Hasil satu permintaan asisten. Pesan galat tidak pernah memuat kunci API. */
sealed interface AssistantResult {
    data class Success(val text: String) : AssistantResult
    data class Failure(val kind: AssistantErrorKind, val message: String) : AssistantResult
}

/** Pertanyaan yang dikirim: instruksi sistem singkat + isi dari pengguna. */
data class AssistantPrompt(val system: String, val user: String)
