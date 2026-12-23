package com.israadev.nuxlauncher

import com.google.gson.JsonParser
import com.israadev.nuxlauncher.core.assistant.AssistantClient
import com.israadev.nuxlauncher.core.assistant.AssistantConfig
import com.israadev.nuxlauncher.core.assistant.AssistantErrorKind
import com.israadev.nuxlauncher.core.assistant.AssistantHttp
import com.israadev.nuxlauncher.core.assistant.AssistantHttpRequest
import com.israadev.nuxlauncher.core.assistant.AssistantHttpResponse
import com.israadev.nuxlauncher.core.assistant.AssistantPrompt
import com.israadev.nuxlauncher.core.assistant.AssistantProviderType
import com.israadev.nuxlauncher.core.assistant.AssistantResult
import com.israadev.nuxlauncher.core.assistant.AssistantUrl
import com.israadev.nuxlauncher.core.assistant.GeminiProvider
import com.israadev.nuxlauncher.core.assistant.OpenAiCompatibleProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Penyusunan permintaan dan pembacaan jawaban penyedia, memakai HTTP palsu: tidak ada jaringan
 * sungguhan di unit test.
 */
class AssistantProviderTest {

    private class FakeHttp(
        private val response: AssistantHttpResponse = AssistantHttpResponse(200, "{}"),
        private val error: Throwable? = null
    ) : AssistantHttp {
        val requests = mutableListOf<AssistantHttpRequest>()
        var lastTimeout = 0

        override suspend fun post(request: AssistantHttpRequest, timeoutSeconds: Int): AssistantHttpResponse {
            requests += request
            lastTimeout = timeoutSeconds
            error?.let { throw it }
            return response
        }
    }

    private val key = "AIzaSyA1234567890abcdefghijklmnop"
    private val prompt = AssistantPrompt(system = "Sistem singkat.", user = "Tolong jelaskan crash ini.")

    private fun geminiConfig() = AssistantConfig(provider = AssistantProviderType.GEMINI, model = "gemini-2.0-flash")

    // ---------------- Gemini ----------------

    @Test
    fun `gemini request puts the key in a header not in the url or body`() = runBlocking {
        val http = FakeHttp(
            AssistantHttpResponse(
                200,
                """{"candidates":[{"content":{"parts":[{"text":"Penyebabnya RAM."},{"text":" Tambah RAM."}]}}]}"""
            )
        )
        val result = AssistantClient(http).ask(geminiConfig(), key, prompt)

        assertTrue(result is AssistantResult.Success)
        assertEquals("Penyebabnya RAM. Tambah RAM.", (result as AssistantResult.Success).text)
        val req = http.requests.single()
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent", req.url)
        assertFalse(req.url.contains(key))
        assertFalse(req.body.contains(key))
        assertEquals(key, req.headers["x-goog-api-key"])
        val body = JsonParser.parseString(req.body).asJsonObject
        assertEquals("Sistem singkat.", body.getAsJsonObject("systemInstruction")
            .getAsJsonArray("parts")[0].asJsonObject.get("text").asString)
        assertEquals("Tolong jelaskan crash ini.", body.getAsJsonArray("contents")[0].asJsonObject
            .getAsJsonArray("parts")[0].asJsonObject.get("text").asString)
    }

    @Test
    fun `gemini 400 api key invalid maps to invalid key`() {
        val result = GeminiProvider.parse(
            AssistantHttpResponse(400, """{"error":{"code":400,"message":"API key not valid. Please pass a valid API key.","status":"INVALID_ARGUMENT"}}""")
        )
        assertTrue(result is AssistantResult.Failure)
        assertEquals(AssistantErrorKind.INVALID_KEY, (result as AssistantResult.Failure).kind)
        assertFalse(result.message.contains(key))
    }

    @Test
    fun `gemini 429 maps to rate limit`() {
        val result = GeminiProvider.parse(AssistantHttpResponse(429, """{"error":{"message":"quota"}}"""))
        assertEquals(AssistantErrorKind.RATE_LIMIT, (result as AssistantResult.Failure).kind)
    }

    @Test
    fun `gemini 500 maps to server`() {
        val result = GeminiProvider.parse(AssistantHttpResponse(500, "oops"))
        assertEquals(AssistantErrorKind.SERVER, (result as AssistantResult.Failure).kind)
    }

    @Test
    fun `gemini blocked prompt is a readable failure`() {
        val result = GeminiProvider.parse(
            AssistantHttpResponse(200, """{"promptFeedback":{"blockReason":"SAFETY"}}""")
        )
        assertTrue(result is AssistantResult.Failure)
        assertEquals(AssistantErrorKind.BAD_RESPONSE, (result as AssistantResult.Failure).kind)
        assertTrue(result.message.contains("SAFETY"))
    }

    // ---------------- OpenAI-compatible ----------------

    @Test
    fun `openai request uses base url model and bearer header`() = runBlocking {
        val http = FakeHttp(
            AssistantHttpResponse(200, """{"choices":[{"message":{"role":"assistant","content":"Coba kurangi mod."}}]}""")
        )
        val config = AssistantConfig(
            provider = AssistantProviderType.OPENAI_COMPATIBLE,
            baseUrl = "https://api.openai.com/v1/",
            model = "gpt-4o-mini"
        )
        val result = AssistantClient(http).ask(config, "sk-abcdefghijklmnopqrstuv", prompt)

        assertEquals("Coba kurangi mod.", (result as AssistantResult.Success).text)
        val req = http.requests.single()
        assertEquals("https://api.openai.com/v1/chat/completions", req.url)
        assertEquals("Bearer sk-abcdefghijklmnopqrstuv", req.headers["Authorization"])
        val body = JsonParser.parseString(req.body).asJsonObject
        assertEquals("gpt-4o-mini", body.get("model").asString)
        assertEquals("system", body.getAsJsonArray("messages")[0].asJsonObject.get("role").asString)
        assertEquals("user", body.getAsJsonArray("messages")[1].asJsonObject.get("role").asString)
    }

    @Test
    fun `openai full completions url is not doubled`() {
        val url = OpenAiCompatibleProvider.endpoint(
            AssistantConfig(
                provider = AssistantProviderType.OPENAI_COMPATIBLE,
                baseUrl = "https://server.example.com/v1/chat/completions",
                model = "local-model"
            )
        )
        assertEquals("https://server.example.com/v1/chat/completions", url)
    }

    @Test
    fun `openai array content is joined`() {
        val result = OpenAiCompatibleProvider.parse(
            AssistantHttpResponse(
                200,
                """{"choices":[{"message":{"content":[{"type":"text","text":"Halo "},{"type":"text","text":"Ellen"}]}}]}"""
            )
        )
        assertEquals("Halo Ellen", (result as AssistantResult.Success).text)
    }

    @Test
    fun `openai 401 maps to invalid key`() {
        val result = OpenAiCompatibleProvider.parse(
            AssistantHttpResponse(401, """{"error":{"message":"Incorrect API key provided","code":"invalid_api_key"}}""")
        )
        assertEquals(AssistantErrorKind.INVALID_KEY, (result as AssistantResult.Failure).kind)
    }

    @Test
    fun `openai 404 suggests checking model and base url`() {
        val result = OpenAiCompatibleProvider.parse(AssistantHttpResponse(404, """{"error":{"message":"model not found"}}"""))
        val failure = result as AssistantResult.Failure
        assertEquals(AssistantErrorKind.BAD_RESPONSE, failure.kind)
        assertTrue(failure.message.contains("model", ignoreCase = true))
    }

    // ---------------- Client: sanitasi, alamat, galat jaringan ----------------

    @Test
    fun `client sanitizes the prompt before sending`() = runBlocking {
        val http = FakeHttp(
            AssistantHttpResponse(200, """{"candidates":[{"content":{"parts":[{"text":"ok"}]}}]}""")
        )
        AssistantClient(http).ask(
            geminiConfig(),
            key,
            AssistantPrompt(system = "s", user = "email saya a@b.com, kunci $key")
        )
        val body = http.requests.single().body
        assertFalse(body.contains("a@b.com"))
        assertFalse(body.contains(key))
        assertTrue(body.contains("[email]"))
    }

    @Test
    fun `empty key fails without any http call`() = runBlocking {
        val http = FakeHttp()
        val result = AssistantClient(http).ask(geminiConfig(), "  ", prompt)
        assertEquals(AssistantErrorKind.NOT_CONFIGURED, (result as AssistantResult.Failure).kind)
        assertTrue(http.requests.isEmpty())
    }

    @Test
    fun `plain http is rejected for remote hosts but allowed for localhost`() = runBlocking {
        val remote = AssistantConfig(
            provider = AssistantProviderType.OPENAI_COMPATIBLE,
            baseUrl = "http://192.168.1.10:1234/v1",
            model = "m"
        )
        val httpRemote = FakeHttp()
        val rejected = AssistantClient(httpRemote).ask(remote, "sk-abcdefghijklmnop", prompt)
        assertEquals(AssistantErrorKind.NOT_CONFIGURED, (rejected as AssistantResult.Failure).kind)
        assertTrue(httpRemote.requests.isEmpty())

        val local = remote.copy(baseUrl = "http://127.0.0.1:1234/v1")
        val httpLocal = FakeHttp(AssistantHttpResponse(200, """{"choices":[{"message":{"content":"ok"}}]}"""))
        AssistantClient(httpLocal).ask(local, "sk-abcdefghijklmnop", prompt)
        assertEquals("http://127.0.0.1:1234/v1/chat/completions", httpLocal.requests.single().url)
    }

    @Test
    fun `missing scheme is normalized to https`() {
        assertEquals("https://api.example.com/v1", AssistantUrl.normalizeBase("api.example.com/v1"))
        assertTrue(AssistantUrl.isAllowed("https://api.example.com/v1"))
        assertFalse(AssistantUrl.isAllowed("http://api.example.com/v1"))
        assertFalse(AssistantUrl.isAllowed("ftp://api.example.com"))
        assertFalse(AssistantUrl.isAllowed("bukan url"))
    }

    @Test
    fun `network failure maps to offline`() = runBlocking {
        val http = FakeHttp(error = IOException("no network"))
        val result = AssistantClient(http).ask(geminiConfig(), key, prompt)
        val failure = result as AssistantResult.Failure
        assertEquals(AssistantErrorKind.OFFLINE, failure.kind)
        assertTrue(failure.message.contains("koneksi", ignoreCase = true))
    }

    @Test
    fun `provider error text never leaks the key`() = runBlocking {
        val http = FakeHttp(
            AssistantHttpResponse(400, """{"error":{"message":"bad request for key $key"}}""")
        )
        val result = AssistantClient(http).ask(geminiConfig(), key, prompt)
        val failure = result as AssistantResult.Failure
        assertFalse(failure.message.contains(key))
        assertTrue(failure.message.contains("***"))
    }

    @Test
    fun `timeout is passed to the http layer`() = runBlocking {
        val http = FakeHttp(AssistantHttpResponse(200, """{"candidates":[{"content":{"parts":[{"text":"ok"}]}}]}"""))
        AssistantClient(http).ask(geminiConfig(), key, prompt, timeoutSeconds = 20)
        assertEquals(20, http.lastTimeout)
    }
}
