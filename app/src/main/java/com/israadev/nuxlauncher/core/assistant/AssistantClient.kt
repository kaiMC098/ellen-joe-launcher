package com.israadev.nuxlauncher.core.assistant

import com.israadev.nuxlauncher.core.security.AssistantKeyVault
import java.io.IOException
import java.net.URI

/**
 * Aturan alamat API asisten. HTTPS selalu boleh. HTTP polos hanya untuk server lokal di HP ini
 * (127.0.0.1 / localhost), sama dengan pengecualian di network_security_config: kunci API tidak boleh
 * melintasi jaringan tanpa enkripsi.
 */
object AssistantUrl {

    /** Menambahkan https:// bila pengguna mengetik alamat tanpa skema. Kosong tetap kosong. */
    fun normalizeBase(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.contains("://")) trimmed else "https://$trimmed"
    }

    fun isAllowed(url: String): Boolean {
        val uri = try {
            URI(url)
        } catch (_: Throwable) {
            return false
        }
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return when (scheme) {
            "https" -> true
            "http" -> host == "localhost" || host == "127.0.0.1"
            else -> false
        }
    }
}

/**
 * Menyambungkan penyedia dengan HTTP. Satu-satunya tempat yang memegang kunci API saat permintaan
 * berjalan: kunci masuk ke header lewat penyedia, dan setiap pesan galat dibersihkan lagi dari kunci.
 */
class AssistantClient(
    private val http: AssistantHttp,
    private val providers: List<AssistantProvider> = AssistantProviders.all
) {

    suspend fun ask(
        config: AssistantConfig,
        apiKey: String,
        prompt: AssistantPrompt,
        timeoutSeconds: Int = 45
    ): AssistantResult {
        val provider = providers.firstOrNull { it.type == config.provider }
            ?: return AssistantResult.Failure(
                AssistantErrorKind.NOT_CONFIGURED,
                "Penyedia asisten tidak dikenal."
            )
        val key = AssistantKey.sanitize(apiKey)
        if (key.isEmpty()) {
            return AssistantResult.Failure(
                AssistantErrorKind.NOT_CONFIGURED,
                "Kunci API belum diisi. Simpan kuncimu dulu di kartu penyedia."
            )
        }
        val normalized = config.copy(
            model = config.model.trim().ifEmpty { provider.defaultModel() },
            baseUrl = config.baseUrl.trim()
        )
        val endpoint = provider.endpoint(normalized)
            ?: return AssistantResult.Failure(
                AssistantErrorKind.NOT_CONFIGURED,
                "Alamat atau nama model tidak valid. Periksa base URL dan model."
            )
        if (!AssistantUrl.isAllowed(endpoint)) {
            return AssistantResult.Failure(
                AssistantErrorKind.NOT_CONFIGURED,
                "Alamat API harus HTTPS. HTTP hanya diizinkan untuk server lokal (127.0.0.1/localhost)."
            )
        }

        // Teks dibersihkan tepat sebelum dikirim (pengguna dan sistem), termasuk bila kuncinya sendiri
        // ikut tertempel di suatu tempat.
        val safePrompt = AssistantPrompt(
            system = AssistantSanitizer.sanitize(prompt.system, key),
            user = AssistantSanitizer.sanitize(prompt.user, key)
        )
        val request = AssistantHttpRequest(
            url = endpoint,
            headers = provider.headers(key),
            body = provider.buildBody(normalized, safePrompt)
        )

        val response = try {
            http.post(request, timeoutSeconds)
        } catch (_: IOException) {
            return offline()
        } catch (_: Throwable) {
            return AssistantResult.Failure(
                AssistantErrorKind.SERVER,
                "Permintaan gagal dikirim. Coba lagi."
            )
        }
        return scrub(provider.parse(response), key)
    }

    /** Jaring pengaman terakhir: tidak ada kunci yang boleh muncul di pesan yang dilihat pengguna. */
    private fun scrub(result: AssistantResult, key: String): AssistantResult =
        if (result is AssistantResult.Failure && key.isNotEmpty()) {
            result.copy(message = result.message.replace(key, "***"))
        } else {
            result
        }

    private fun offline(): AssistantResult.Failure = AssistantResult.Failure(
        AssistantErrorKind.OFFLINE,
        "Tidak ada koneksi internet, atau server tidak bisa dihubungi. Periksa jaringan lalu coba lagi."
    )
}

/**
 * Pintu masuk layar asisten: membaca kunci dari [AssistantKeyVault] (Android Keystore lewat
 * SecretStore) dan mengirim lewat klien OkHttp. Parameter bisa diganti di pengujian.
 */
object AssistantService {

    private val defaultClient: AssistantClient by lazy { AssistantClient(OkHttpAssistantHttp()) }

    suspend fun ask(
        config: AssistantConfig,
        prompt: AssistantPrompt,
        client: AssistantClient = defaultClient,
        keyStore: AssistantKeyStore = AssistantKeyVault
    ): AssistantResult {
        val key = keyStore.read()
        return client.ask(config, key, prompt)
    }

    /**
     * Uji sambungan: permintaan sekecil mungkin ("balas OK") dengan kunci dan model yang tersimpan.
     * Hasilnya memakai pemetaan galat yang sama dengan fitur lain.
     */
    suspend fun testConnection(
        config: AssistantConfig,
        client: AssistantClient = defaultClient,
        keyStore: AssistantKeyStore = AssistantKeyVault
    ): AssistantResult = ask(
        config = config,
        prompt = AssistantPrompt(
            system = "You are a connection test. Answer with one word.",
            user = "Reply with exactly: OK"
        ),
        client = client,
        keyStore = keyStore
    )
}
