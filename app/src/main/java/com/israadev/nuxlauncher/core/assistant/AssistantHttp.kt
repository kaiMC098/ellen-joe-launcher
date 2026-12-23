package com.israadev.nuxlauncher.core.assistant

import com.israadev.nuxlauncher.core.network.HttpClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** Satu permintaan POST JSON ke penyedia asisten. [headers] memuat kunci API; isinya tidak pernah dicatat. */
data class AssistantHttpRequest(
    val url: String,
    val headers: Map<String, String>,
    val body: String
)

/** Jawaban mentah penyedia: kode HTTP dan isi JSON. */
data class AssistantHttpResponse(val statusCode: Int, val body: String)

/**
 * Pengiriman HTTP yang bisa diganti. Versi sungguhan memakai OkHttp; pengujian memakai implementasi
 * palsu, jadi tidak ada jaringan sungguhan di unit test.
 */
interface AssistantHttp {
    suspend fun post(request: AssistantHttpRequest, timeoutSeconds: Int = 45): AssistantHttpResponse
}

/** Implementasi OkHttp: klien dasar launcher (ConnectionPool dibagi), batas waktu per panggilan. */
class OkHttpAssistantHttp(private val client: OkHttpClient = HttpClients.base) : AssistantHttp {

    override suspend fun post(request: AssistantHttpRequest, timeoutSeconds: Int): AssistantHttpResponse =
        withContext(Dispatchers.IO) {
            val media = "application/json; charset=utf-8".toMediaType()
            val builder = Request.Builder()
                .url(request.url)
                .post(request.body.toRequestBody(media))
            request.headers.forEach { (name, value) -> builder.addHeader(name, value) }
            val callClient = client.newBuilder()
                .callTimeout(timeoutSeconds.coerceAtLeast(10).toLong(), TimeUnit.SECONDS)
                .build()
            callClient.newCall(builder.build()).execute().use { response ->
                AssistantHttpResponse(response.code, response.body.string())
            }
        }
}
