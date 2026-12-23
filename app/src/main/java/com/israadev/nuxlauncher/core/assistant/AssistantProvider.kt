package com.israadev.nuxlauncher.core.assistant

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Satu penyedia AI asisten. Semua metode murni (tanpa jaringan): menyusun permintaan dan membaca
 * jawaban. Pengiriman HTTP dilakukan [AssistantClient], jadi penyedia mudah diuji dengan HTTP palsu.
 */
interface AssistantProvider {
    val type: AssistantProviderType

    /** Model bawaan bila pengguna belum mengisi nama model. */
    fun defaultModel(): String

    /** Alamat lengkap yang dipanggil, atau null bila alamat dasarnya tidak valid. */
    fun endpoint(config: AssistantConfig): String?

    /** Header permintaan, termasuk kunci API. Kunci tidak pernah masuk ke URL. */
    fun headers(apiKey: String): Map<String, String>

    /** Isi JSON permintaan. Prompt sudah dibersihkan pemanggil. */
    fun buildBody(config: AssistantConfig, prompt: AssistantPrompt): String

    /** Membaca jawaban (atau galat) menjadi [AssistantResult]. */
    fun parse(response: AssistantHttpResponse): AssistantResult
}

/** Daftar penyedia yang tersedia di build ini. */
object AssistantProviders {
    val all: List<AssistantProvider> = listOf(GeminiProvider, OpenAiCompatibleProvider)

    fun forType(type: AssistantProviderType): AssistantProvider =
        all.firstOrNull { it.type == type } ?: GeminiProvider

    fun defaultModel(type: AssistantProviderType): String = forType(type).defaultModel()
}

// =============================================================================
// Bantuan bersama: batas panjang dan pemetaan kode HTTP.
// =============================================================================

internal object AssistantWire {
    const val MAX_DETAIL = 160
    const val MAX_OUTPUT_TOKENS = 1400
    const val TEMPERATURE = 0.4

    /** Pesan galat penyedia dipotong dan dibersihkan dari baris baru; dipakai hanya sebagai detail. */
    fun detail(message: String?): String? {
        val clean = message?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (clean.isEmpty()) return null
        return if (clean.length <= MAX_DETAIL) clean else clean.take(MAX_DETAIL) + "..."
    }

    fun errorObject(body: String): JsonObject? = try {
        val root = JsonParser.parseString(body)
        if (root.isJsonObject) root.asJsonObject.getAsJsonObject("error") else null
    } catch (_: Throwable) {
        null
    }

    fun errorText(body: String): String? = try {
        errorObject(body)?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
    } catch (_: Throwable) {
        null
    }

    fun errorStatus(body: String): String? = try {
        errorObject(body)?.get("status")?.takeIf { it.isJsonPrimitive }?.asString
    } catch (_: Throwable) {
        null
    }

    /**
     * Memetakan kode HTTP ke jenis galat yang dikenal layar. [message] hanya dipakai untuk membedakan
     * 400 "kunci tidak valid" (Gemini mengembalikan 400, bukan 401) dan tidak pernah ditampilkan utuh.
     */
    fun failure(status: Int, body: String, providerLabel: String): AssistantResult.Failure {
        val message = errorText(body)
        val statusWord = errorStatus(body)
        val hints = ((message ?: "") + " " + (statusWord ?: "")).lowercase()
        val invalidKey = hints.contains("api key") || hints.contains("api_key") ||
            hints.contains("unauthenticated") || hints.contains("permission_denied")
        return when {
            status == 401 || status == 403 || (status == 400 && invalidKey) -> AssistantResult.Failure(
                AssistantErrorKind.INVALID_KEY,
                "Kunci API ditolak $providerLabel. Periksa kuncinya atau buat kunci baru di situs penyedia."
            )
            status == 429 -> AssistantResult.Failure(
                AssistantErrorKind.RATE_LIMIT,
                "Batas permintaan tercapai (rate limit). Tunggu sebentar lalu coba lagi."
            )
            status >= 500 -> AssistantResult.Failure(
                AssistantErrorKind.SERVER,
                "Server $providerLabel sedang bermasalah. Coba lagi nanti."
            )
            status == 404 -> AssistantResult.Failure(
                AssistantErrorKind.BAD_RESPONSE,
                "Model atau alamat API tidak ditemukan. Periksa nama model dan base URL."
            )
            else -> {
                val detail = detail(message ?: statusWord)
                AssistantResult.Failure(
                    AssistantErrorKind.BAD_RESPONSE,
                    "Permintaan ditolak $providerLabel (HTTP $status)" +
                        (if (detail != null) ": $detail" else ".")
                )
            }
        }
    }
}

// =============================================================================
// Google Gemini (generateContent)
// =============================================================================

/**
 * Gemini memakai header `x-goog-api-key`, BUKAN parameter ?key= di URL: kunci tidak ikut tercatat
 * di log server/proxy atau riwayat URL.
 */
object GeminiProvider : AssistantProvider {
    override val type = AssistantProviderType.GEMINI

    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/models"

    override fun defaultModel(): String = "gemini-2.0-flash"

    override fun endpoint(config: AssistantConfig): String? {
        val model = config.model.trim().ifEmpty { defaultModel() }
        // Nama model boleh ditulis "models/xxx" atau "xxx".
        val clean = model.removePrefix("models/").trim()
        if (clean.isEmpty() || clean.any { it.isWhitespace() || it == '/' }) return null
        return "$BASE/$clean:generateContent"
    }

    override fun headers(apiKey: String): Map<String, String> = mapOf(
        "Content-Type" to "application/json",
        "x-goog-api-key" to apiKey
    )

    override fun buildBody(config: AssistantConfig, prompt: AssistantPrompt): String {
        val root = JsonObject()
        if (prompt.system.isNotBlank()) {
            root.add("systemInstruction", JsonObject().apply {
                add("parts", JsonArray().apply {
                    add(JsonObject().apply { addProperty("text", prompt.system) })
                })
            })
        }
        root.add("contents", JsonArray().apply {
            add(JsonObject().apply {
                addProperty("role", "user")
                add("parts", JsonArray().apply {
                    add(JsonObject().apply { addProperty("text", prompt.user) })
                })
            })
        })
        root.add("generationConfig", JsonObject().apply {
            addProperty("temperature", AssistantWire.TEMPERATURE)
            addProperty("maxOutputTokens", AssistantWire.MAX_OUTPUT_TOKENS)
        })
        return root.toString()
    }

    override fun parse(response: AssistantHttpResponse): AssistantResult {
        if (response.statusCode !in 200..299) {
            return AssistantWire.failure(response.statusCode, response.body, "Gemini")
        }
        return try {
            val root = JsonParser.parseString(response.body).asJsonObject
            val candidates = root.getAsJsonArray("candidates")
            val text = candidates?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("content")
                ?.getAsJsonArray("parts")
                ?.joinToString("") { part ->
                    part.asJsonObject.get("text")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                }
                .orEmpty()
            if (text.isNotBlank()) {
                AssistantResult.Success(text.trim())
            } else {
                val block = root.getAsJsonObject("promptFeedback")
                    ?.get("blockReason")?.takeIf { it.isJsonPrimitive }?.asString
                AssistantResult.Failure(
                    AssistantErrorKind.BAD_RESPONSE,
                    if (block != null) {
                        "Permintaan diblokir oleh penyedia ($block). Coba ubah isi pertanyaan atau log-nya."
                    } else {
                        "Jawaban kosong dari penyedia. Coba lagi."
                    }
                )
            }
        } catch (_: Throwable) {
            AssistantResult.Failure(AssistantErrorKind.BAD_RESPONSE, "Jawaban penyedia tidak bisa dibaca.")
        }
    }
}

// =============================================================================
// Endpoint kompatibel OpenAI (chat/completions)
// =============================================================================

/**
 * Endpoint yang kompatibel dengan OpenAI: OpenAI sendiri, atau server lain (termasuk server lokal)
 * yang memakai bentuk permintaan yang sama. Base URL diisi pengguna, mis. https://api.openai.com/v1.
 */
object OpenAiCompatibleProvider : AssistantProvider {
    override val type = AssistantProviderType.OPENAI_COMPATIBLE

    const val DEFAULT_BASE_URL = "https://api.openai.com/v1"

    override fun defaultModel(): String = "gpt-4o-mini"

    override fun endpoint(config: AssistantConfig): String? {
        val base = AssistantUrl.normalizeBase(config.baseUrl.ifBlank { DEFAULT_BASE_URL })
        if (!AssistantUrl.isAllowed(base)) return null
        val trimmed = base.trimEnd('/')
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    override fun headers(apiKey: String): Map<String, String> = mapOf(
        "Content-Type" to "application/json",
        "Authorization" to "Bearer $apiKey"
    )

    override fun buildBody(config: AssistantConfig, prompt: AssistantPrompt): String {
        val model = config.model.trim().ifEmpty { defaultModel() }
        val root = JsonObject()
        root.addProperty("model", model)
        root.add("messages", JsonArray().apply {
            if (prompt.system.isNotBlank()) {
                add(JsonObject().apply {
                    addProperty("role", "system")
                    addProperty("content", prompt.system)
                })
            }
            add(JsonObject().apply {
                addProperty("role", "user")
                addProperty("content", prompt.user)
            })
        })
        root.addProperty("temperature", AssistantWire.TEMPERATURE)
        root.addProperty("max_tokens", AssistantWire.MAX_OUTPUT_TOKENS)
        return root.toString()
    }

    override fun parse(response: AssistantHttpResponse): AssistantResult {
        if (response.statusCode !in 200..299) {
            return AssistantWire.failure(response.statusCode, response.body, "penyedia")
        }
        return try {
            val root = JsonParser.parseString(response.body).asJsonObject
            val message = root.getAsJsonArray("choices")?.firstOrNull()?.asJsonObject
                ?.getAsJsonObject("message")
            val text = when (val content = message?.get("content")) {
                null -> ""
                else -> if (content.isJsonArray) {
                    // Sebagian endpoint mengirim potongan: [{"type":"text","text":"..."}]
                    content.asJsonArray.joinToString("") { item ->
                        item.asJsonObject.get("text")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()
                    }
                } else if (content.isJsonPrimitive) {
                    content.asString
                } else {
                    ""
                }
            }
            if (text.isNotBlank()) {
                AssistantResult.Success(text.trim())
            } else {
                val reason = message?.get("refusal")?.takeIf { it.isJsonPrimitive }?.asString
                AssistantResult.Failure(
                    AssistantErrorKind.BAD_RESPONSE,
                    if (!reason.isNullOrBlank()) "Permintaan ditolak penyedia: $reason"
                    else "Jawaban kosong dari penyedia. Coba lagi."
                )
            }
        } catch (_: Throwable) {
            AssistantResult.Failure(AssistantErrorKind.BAD_RESPONSE, "Jawaban penyedia tidak bisa dibaca.")
        }
    }
}
