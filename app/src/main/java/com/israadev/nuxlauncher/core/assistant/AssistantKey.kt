package com.israadev.nuxlauncher.core.assistant

/**
 * Aturan kecil untuk kunci API asisten: membersihkan karakter tak terlihat yang ikut saat menempel,
 * dan menyamarkannya untuk ditampilkan. Murni Kotlin supaya bisa diuji di JVM.
 *
 * Kunci asli hanya boleh berada di [com.israadev.nuxlauncher.core.security.SecretStore] dan di
 * header permintaan HTTP. Fungsi di sini tidak pernah mencatat atau mengembalikan kunci utuh untuk UI.
 */
object AssistantKey {

    /** Placeholder penyamaran. */
    const val MASK = "\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022"

    /**
     * Membuang spasi, tanda kutip, dan karakter tak terlihat (zero-width/BOM) yang sering terbawa
     * saat kunci ditempel dari halaman web atau pesan.
     */
    fun sanitize(raw: String): String = raw.filterNot { c ->
        c.isWhitespace() || c == '"' || c == '\'' || c == '\u200B' || c == '\uFEFF' || c == '\u00A0'
    }

    /**
     * Bentuk tampilan kunci: selalu [MASK], ditambah 4 karakter terakhir HANYA bila kuncinya cukup
     * panjang (>= 12 karakter). Kunci pendek disamarkan seluruhnya supaya tidak bocor sebagian besar.
     */
    fun mask(key: String): String {
        val clean = sanitize(key)
        if (clean.isEmpty()) return ""
        if (clean.length < 12) return MASK
        return MASK + clean.takeLast(4)
    }

    /** Petunjuk bentuk kunci per penyedia (bukan pemeriksaan keras: bentuk kunci bisa berubah). */
    fun hintFor(provider: AssistantProviderType): String = when (provider) {
        AssistantProviderType.GEMINI -> "Thường bắt đầu bằng AIza..."
        AssistantProviderType.OPENAI_COMPATIBLE -> "Thường bắt đầu bằng sk-... (hoặc khóa máy chủ cục bộ của bạn)"
    }
}

/**
 * Tempat menyimpan satu kunci API asisten. Implementasi sungguhan memakai Android Keystore lewat
 * SecretStore; versi memori hanya untuk pengujian alur simpan/baca/hapus.
 */
interface AssistantKeyStore {
    fun read(): String
    /** True bila tersimpan; false bila Keystore gagal (kunci tidak tersimpan). */
    fun write(value: String): Boolean
    fun remove()
}
