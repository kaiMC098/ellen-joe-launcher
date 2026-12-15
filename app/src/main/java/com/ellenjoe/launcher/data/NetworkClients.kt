package com.ellenjoe.launcher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val USER_AGENT = "ellen-joe-launcher/0.1.0 (Android; Minecraft launcher)"

private fun httpGetText(urlStr: String): String {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", USER_AGENT)
        setRequestProperty("Accept", "application/json")
    }
    try {
        val code = conn.responseCode
        val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw IllegalStateException("HTTP $code: $urlStr")
        return text
    } finally {
        conn.disconnect()
    }
}

object ModrinthClient {

    suspend fun search(tab: ContentTab, query: String, gameVersion: String, sortIndex: String = "relevance"): List<ContentItem> =
        withContext(Dispatchers.IO) {
            val facets = JSONArray()
            facets.put(JSONArray().put("project_type:${tab.apiType}"))
            if (gameVersion.isNotBlank()) facets.put(JSONArray().put("versions:$gameVersion"))
            val params = StringBuilder("https://api.modrinth.com/v2/search?limit=18&index=").append(sortIndex)
            if (query.isNotBlank()) params.append("&query=").append(URLEncoder.encode(query, "UTF-8"))
            params.append("&facets=").append(URLEncoder.encode(facets.toString(), "UTF-8"))

            val root = JSONObject(httpGetText(params.toString()))
            val hits = root.optJSONArray("hits") ?: JSONArray()
            val out = mutableListOf<ContentItem>()
            for (i in 0 until hits.length()) {
                val h = hits.optJSONObject(i) ?: continue
                out += ContentItem(
                    slug = h.optString("slug"),
                    title = h.optString("title"),
                    description = h.optString("description"),
                    apiType = h.optString("project_type", tab.apiType),
                    downloads = h.optLong("downloads", 0),
                    iconUrl = h.optString("icon_url").ifBlank { null }
                )
            }
            out
        }

    data class ResolvedFile(val url: String, val fileName: String, val size: Long, val sha1: String = "")

    suspend fun resolveDownload(
        item: ContentItem,
        gameVersion: String,
        loader: String?
    ): ResolvedFile = withContext(Dispatchers.IO) {
        val params = StringBuilder("https://api.modrinth.com/v2/project/${item.slug}/version?")
        if (gameVersion.isNotBlank()) {
            params.append("game_versions=").append(URLEncoder.encode(JSONArray().put(gameVersion).toString(), "UTF-8"))
        }
        if (!loader.isNullOrBlank() && item.apiType == "mod") {
            if (params.contains("?game_versions")) params.append("&")
            params.append("loaders=").append(URLEncoder.encode(JSONArray().put(loader.lowercase()).toString(), "UTF-8"))
        }
        val arr = JSONArray(httpGetText(params.toString()))
        if (arr.length() == 0) {
            throw IllegalStateException("Không tìm thấy bản ${gameVersion.ifBlank { "mới nhất" }}${loader?.let { " cho $it" } ?: ""} của ${item.title}")
        }
        val primary = arr.optJSONObject(0)
        val files = primary?.optJSONArray("files") ?: JSONArray()
        var chosen: JSONObject? = null
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            if (f.optBoolean("primary", false)) { chosen = f; break }
            if (chosen == null) chosen = f
        }
        val f = chosen ?: throw IllegalStateException("Bản tải của ${item.title} không có file đính kèm")
        ResolvedFile(
            url = f.optString("url"),
            fileName = f.optString("filename", "${item.slug}.jar"),
            size = f.optLong("size", 0),
            sha1 = f.optJSONObject("hashes")?.optString("sha1") ?: ""
        )
    }
}

object MojangClient {

    data class ClientJar(val url: String, val size: Long, val sha1: String, val versionJsonUrl: String)

    /** Lấy link tải file client.jar chính thức của một phiên bản Minecraft Java. */
    suspend fun resolveClientJar(versionId: String): ClientJar = withContext(Dispatchers.IO) {
        val manifest = JSONObject(httpGetText("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
        val versions = manifest.optJSONArray("versions") ?: JSONArray()
        var versionUrl: String? = null
        for (i in 0 until versions.length()) {
            val v = versions.optJSONObject(i) ?: continue
            if (v.optString("id") == versionId) { versionUrl = v.optString("url"); break }
        }
        val url = versionUrl ?: throw IllegalStateException("Không thấy phiên bản $versionId trên máy chủ Mojang")
        val detail = JSONObject(httpGetText(url))
        val client = detail.optJSONObject("downloads")?.optJSONObject("client")
            ?: throw IllegalStateException("Phiên bản $versionId không có file client")
        ClientJar(
            url = client.optString("url"),
            size = client.optLong("size", 0),
            sha1 = client.optString("sha1"),
            versionJsonUrl = url
        )
    }

    suspend fun fetchText(url: String): String = withContext(Dispatchers.IO) { httpGetText(url) }
}

object DownloadEngine {

    /**
     * Tải file xuống [dest] qua file tạm .part, hỗ trợ chạy lại (Range) và tạm dừng
     * bằng cách [isPaused] trả true (vòng lặp chờ, không tốn mạng).
     */
    suspend fun downloadFile(
        url: String,
        dest: File,
        task: DownloadTask,
        resume: Boolean = true
    ) = withContext(Dispatchers.IO) {
        dest.parentFile?.mkdirs()
        val part = File(dest.parentFile, dest.name + ".part")
        var existing = if (resume && part.exists()) part.length() else 0L
        if (!resume) { part.delete(); existing = 0L }

        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", USER_AGENT)
            instanceFollowRedirects = true
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }
        try {
            val code = conn.responseCode
            if (code == 416) { // Đã tải đủ phần còn thiếu theo Range cũ -> coi như xong phần.
                part.renameTo(dest); task.progress = 1f; task.status = "Hoàn tất"; return@withContext
            }
            if (code !in 200..299) throw IllegalStateException("HTTP $code khi tải ${dest.name}")
            val append = code == 206 && existing > 0
            if (!append) existing = 0L
            val total = conn.contentLengthLong.let { if (it > 0) it + existing else -1L }
            task.status = "Đang tải"
            conn.inputStream.use { input ->
                java.io.FileOutputStream(part, append).use { output ->
                    val buf = ByteArray(64 * 1024)
                    var downloaded = existing
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        while (task.paused) {
                            task.status = "Đã tạm dừng"
                            delay(250)
                            currentCoroutineContext().ensureActive()
                        }
                        task.status = "Đang tải"
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        if (total > 0) task.progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    }
                }
            }
            if (dest.exists()) dest.delete()
            if (!part.renameTo(dest)) throw IllegalStateException("Không lưu được file ${dest.name}")
            task.progress = 1f
            task.status = "Hoàn tất"
        } finally {
            conn.disconnect()
        }
    }
}
