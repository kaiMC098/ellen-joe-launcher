package com.israadev.nuxlauncher.core.crash

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.network.HttpClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Optional Anthropic Claude API client for analyzing crash logs when a user supplies a key.
 */
object AnthropicApi {

    private val MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private const val MODEL = "claude-3-5-sonnet-20240620"
    private const val ANTHROPIC_VERSION = "2023-06-01"

    suspend fun analyzeCrash(
        apiKey: String,
        crashLog: String,
        timeoutSeconds: Int = 30
    ): String? = withContext(Dispatchers.IO) {
        if (apiKey.isEmpty() || !apiKey.startsWith("sk-ant-")) {
            return@withContext null
        }

        val client = HttpClients.base.newBuilder()
            .callTimeout(timeoutSeconds.toLong().coerceAtLeast(10L), TimeUnit.SECONDS)
            .build()

        val prompt = buildString {
            append("Tôi là người chơi Minecraft Java Edition trên Android. Game bị văng (crash). ")
            append("Hãy phân tích nguyên nhân dễ hiểu cho người mới, từng bước sửa lỗi và mod nào cần xóa nếu có xung đột.\n\n")
            append("Log lỗi:\n")
            append(crashLog.takeLast(12_000))
        }

        val payload = JsonObject().apply {
            addProperty("model", MODEL)
            addProperty("max_tokens", 1000)
            addProperty("temperature", 0.4)
            add("messages", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("role", "user")
                    addProperty("content", prompt)
                })
            })
        }

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .post(payload.toString().toRequestBody(MEDIA_TYPE))
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", ANTHROPIC_VERSION)
            .addHeader("content-type", "application/json")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val responseBody = response.body?.string() ?: return@withContext null
                extractClaudeResponse(responseBody)
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun extractClaudeResponse(responseBody: String): String? {
        return try {
            val parsed = JsonParser.parseString(responseBody)
            if (!parsed.isJsonObject) return null
            val obj = parsed.asJsonObject
            val content = obj.get("content")
            if (content != null && content.isJsonArray && content.asJsonArray.size() > 0) {
                val first = content.asJsonArray.get(0)
                if (first.isJsonObject) {
                    val textEl = first.asJsonObject.get("text")
                    if (textEl != null && textEl.isJsonPrimitive) {
                        return textEl.asString
                    }
                }
            }
            obj.get("text")?.takeIf { it.isJsonPrimitive }?.asString
        } catch (_: Exception) {
            null
        }
    }
}
