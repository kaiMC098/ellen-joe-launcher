package com.ellenjoe.launcher.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val USER_AGENT = "ellen-joe-launcher/0.1.0 (Android; Minecraft launcher)"

private fun httpGetText(urlStr: String, apiKey: String? = null): String {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", USER_AGENT)
        setRequestProperty("Accept", "application/json")
        // Phase 13: CurseForge dùng header x-api-key; key chỉ đi trong header,
        // không bao giờ nằm trong URL (để không lọt vào thông điệp lỗi/log).
        if (!apiKey.isNullOrBlank()) setRequestProperty("x-api-key", apiKey.trim())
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

/** Nguồn nội dung đang dùng ở màn Khám phá (Phase 13). */
enum class ContentSource { MODRINTH, CURSEFORGE, CURSEFORGE_MISSING_KEY }

/** Câu lỗi chung khi chọn CurseForge mà chưa lưu API key. Không chứa key. */
const val CURSEFORGE_MISSING_KEY_MESSAGE =
    "Chưa có CurseForge API key. Hãy nhập key (lấy tại console.curseforge.com) ở thẻ CurseForge phía trên rồi bấm Lưu key."

/**
 * Phase 13: quyết định nguồn bằng hàm thuần (không gọi mạng) — chọn
 * CurseForge mà key rỗng thì ra [ContentSource.CURSEFORGE_MISSING_KEY]
 * để controller rơi về danh sách mẫu thay vì gọi API không có key.
 * Nguồn lạ/rỗng/mặc định đều là Modrinth như trước Phase 13.
 */
fun contentSourceFor(source: String?, curseForgeApiKey: String?): ContentSource =
    when (source?.trim()?.lowercase()) {
        "curseforge", "cf" ->
            if (curseForgeApiKey.isNullOrBlank()) ContentSource.CURSEFORGE_MISSING_KEY
            else ContentSource.CURSEFORGE
        else -> ContentSource.MODRINTH
    }

fun shouldCallCurseForge(source: String?, curseForgeApiKey: String?): Boolean =
    contentSourceFor(source, curseForgeApiKey) == ContentSource.CURSEFORGE

object CurseForgeClient {

    /** Minecraft trên CurseForge (gameId chính thức, khớp Zalith gốc). */
    const val GAME_ID = 432
    private const val API_BASE = "https://api.curseforge.com/v1"

    data class ResolvedFile(val url: String, val fileName: String, val size: Long, val sha1: String = "")

    // classId Minecraft đã đối chiếu tài liệu CurseForge (classId khám phá
    // qua GET /v1/categories?gameId=432) và mã Zalith gốc
    // (CurseForgeClassID): đủ cả năm loại của Ellen, không loại nào phải
    // ánh xạ gần đúng.
    fun classIdFor(tab: ContentTab): Int = when (tab) {
        ContentTab.MOD -> 6        // mc-mods
        ContentTab.MODPACK -> 4471 // modpacks
        ContentTab.WORLD -> 17     // worlds (saves)
        ContentTab.RESPACK -> 12   // texture-packs
        ContentTab.SHADER -> 6552  // shaders
    }

    fun apiTypeForClassId(classId: Int, fallback: ContentTab? = null): String = when (classId) {
        6 -> "mod"
        4471 -> "modpack"
        17 -> ContentTab.WORLD.apiType
        12 -> "resourcepack"
        6552 -> "shader"
        else -> fallback?.apiType ?: "mod"
    }

    /** ModLoaderType của CurseForge: 1=Forge, 4=Fabric, 5=Quilt, 6=NeoForge (0=Any). */
    fun modLoaderNameFor(type: Int?): String? = when (type) {
        1 -> "Forge"
        2 -> "Cauldron"
        3 -> "LiteLoader"
        4 -> "Fabric"
        5 -> "Quilt"
        6 -> "NeoForge"
        else -> null // 0 (Any), null hoặc mã lạ = không lọc loader
    }

    fun modLoaderTypeFor(loader: String?): Int? = when (loader?.trim()?.lowercase()) {
        "forge" -> 1
        "fabric" -> 4
        "quilt" -> 5
        "neoforge", "neoforged" -> 6
        else -> null
    }

    /** SortField của CF (1=Featured, 2=Popularity, 3=LastUpdated, 6=TotalDownloads, 11=ReleasedDate). */
    fun sortFieldFor(sortIndex: String?): Int = when (sortIndex?.trim()?.lowercase()) {
        "downloads", "totaldownloads" -> 6
        "newest", "released", "releaseddate" -> 11
        "updated", "lastupdated" -> 3
        "follows", "popularity" -> 2
        else -> 1 // relevance/featured
    }

    fun curseForgeModId(item: ContentItem): Int =
        curseForgeModIdFromSlug(item.slug)
            ?: throw IllegalStateException("Mục CurseForge ${item.title} không có slug dạng cf:<id> nên không tải được")

    fun buildSearchUrl(tab: ContentTab, query: String, gameVersion: String, sortIndex: String = "relevance"): String {
        val params = StringBuilder("$API_BASE/mods/search?gameId=$GAME_ID")
            .append("&classId=").append(classIdFor(tab))
            .append("&index=0&pageSize=18")
            .append("&sortField=").append(sortFieldFor(sortIndex)).append("&sortOrder=desc")
        if (gameVersion.isNotBlank()) {
            params.append("&gameVersion=").append(URLEncoder.encode(gameVersion.trim(), "UTF-8"))
        }
        if (query.isNotBlank()) {
            params.append("&searchFilter=").append(URLEncoder.encode(query.trim(), "UTF-8"))
        }
        return params.toString()
    }

    fun buildFilesUrl(modId: Int, gameVersion: String, modLoaderType: Int?): String {
        val params = StringBuilder("$API_BASE/mods/$modId/files?index=0&pageSize=50")
        if (gameVersion.isNotBlank()) {
            params.append("&gameVersion=").append(URLEncoder.encode(gameVersion.trim(), "UTF-8"))
        }
        if (modLoaderType != null && modLoaderType != 0) {
            params.append("&modLoaderType=").append(modLoaderType)
        }
        return params.toString()
    }

    suspend fun search(
        tab: ContentTab,
        query: String,
        gameVersion: String,
        apiKey: String,
        sortIndex: String = "relevance"
    ): List<ContentItem> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw IllegalStateException(CURSEFORGE_MISSING_KEY_MESSAGE)
        parseSearchJson(httpGetText(buildSearchUrl(tab, query, gameVersion, sortIndex), apiKey), tab)
    }

    suspend fun resolveDownload(
        item: ContentItem,
        gameVersion: String,
        loader: String?,
        apiKey: String
    ): ResolvedFile = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw IllegalStateException(CURSEFORGE_MISSING_KEY_MESSAGE)
        // Resource pack/shader/world không có loader: chỉ mod/modpack mới lọc.
        val loaderType = if (item.apiType == "mod" || item.apiType == "modpack") {
            modLoaderTypeFor(loader)
        } else {
            null
        }
        val json = httpGetText(buildFilesUrl(curseForgeModId(item), gameVersion, loaderType), apiKey)
        parseFilesJson(json, gameVersion, loaderType, item.title)
    }

    /** Parse thuần JSON search của CF (nhận String, không mạng) để test JVM. */
    fun parseSearchJson(json: String, fallbackTab: ContentTab? = null): List<ContentItem> {
        val data = runCatching { cfDataArray(json) }.getOrDefault(JsonArray(emptyList()))
        val out = mutableListOf<ContentItem>()
        for (el in data) {
            val mod = el as? JsonObject ?: continue
            if (mod.boolOrNull("isAvailable") == false) continue
            val id = mod.longOrNullValue("id")
            if (id <= 0) continue
            val classId = mod.longOrNullValue("classId").toInt()
            out += ContentItem(
                slug = "cf:$id",
                title = mod.str("name").ifBlank { mod.str("slug") },
                description = mod.str("summary"),
                apiType = apiTypeForClassId(classId, fallbackTab),
                downloads = mod.longOrNullValue("downloadCount"),
                iconUrl = (mod["logo"] as? JsonObject)?.str("url")?.ifBlank { null },
                source = "CurseForge"
            )
        }
        return out
    }

    /**
     * Parse thuần danh sách file của CF và chọn file mới nhất khớp
     * gameVersion + modLoaderType (loader suy từ các chuỗi trong
     * `gameVersions`, nơi CF ghi cả tên loader như "Fabric"). File thiếu
     * downloadUrl (tác giả khoá tải ngoài qua API) báo lỗi tiếng Việt rõ.
     */
    fun parseFilesJson(
        json: String,
        gameVersion: String,
        modLoaderType: Int?,
        itemTitle: String = ""
    ): ResolvedFile {
        val wantedVersion = gameVersion.trim()
        val loaderName = modLoaderNameFor(modLoaderType)
        val data = runCatching { cfDataArray(json) }
            .getOrElse { throw IllegalStateException("Không đọc được danh sách file CurseForge của ${itemTitle.ifBlank { "mục này" }}") }
        val matches = data.mapNotNull { it as? JsonObject }
            .filter { it.boolOrNull("isAvailable") != false }
            .filter { wantedVersion.isBlank() || it.cfVersions().any { v -> v.equals(wantedVersion, true) } }
            .filter { loaderName == null || it.cfVersions().any { v -> v.equals(loaderName, true) } }
            .sortedByDescending { it.str("fileDate") }
        val chosen = matches.firstOrNull()
            ?: throw IllegalStateException(
                "Không tìm thấy bản ${wantedVersion.ifBlank { "mới nhất" }}" +
                    "${loaderName?.let { " cho $it" } ?: ""} của ${itemTitle.ifBlank { "mục này" }} trên CurseForge"
            )
        val url = chosen.str("downloadUrl")
        if (url.isBlank()) {
            throw IllegalStateException(
                "File ${chosen.str("fileName").ifBlank { chosen.str("displayName") }} của " +
                    "${itemTitle.ifBlank { "mục này" }} trên CurseForge không có downloadUrl " +
                    "(tác giả có thể đã khoá tải ngoài qua API) nên Ellen chưa tải trực tiếp được. " +
                    "Hãy mở trang CurseForge của mục này trên trình duyệt để tải thủ công."
            )
        }
        val sha1 = (chosen["hashes"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.firstOrNull { it.longOrNullValue("algo") == 1L }
            ?.str("value").orEmpty()
        return ResolvedFile(
            url = url,
            fileName = chosen.str("fileName").ifBlank {
                chosen.str("displayName").ifBlank { "curseforge-${chosen.longOrNullValue("modId")}.jar" }
            },
            size = chosen.longOrNullValue("fileLength").takeIf { it > 0 }
                ?: chosen.longOrNullValue("fileSizeOnDisk"),
            sha1 = sha1
        )
    }

    private fun cfDataArray(json: String): JsonArray {
        val root = Json.parseToJsonElement(json)
        return when (root) {
            is JsonArray -> root
            is JsonObject -> root["data"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull.orEmpty()

    private fun JsonObject.longOrNullValue(key: String): Long =
        (this[key] as? JsonPrimitive)?.longOrNull ?: 0L

    private fun JsonObject.boolOrNull(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    /** Chuỗi phiên bản của file: `gameVersions` cộng tên trong `sortableGameVersions`. */
    private fun JsonObject.cfVersions(): List<String> {
        val versions = mutableListOf<String>()
        (this["gameVersions"] as? JsonArray)?.forEach { el ->
            (el as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let(versions::add)
        }
        (this["sortableGameVersions"] as? JsonArray)?.forEach { el ->
            val obj = el as? JsonObject ?: return@forEach
            listOf(obj.str("gameVersion"), obj.str("gameVersionName")).forEach {
                if (it.isNotBlank()) versions.add(it)
            }
        }
        return versions
    }
}

/** Id số trong slug CurseForge dạng `cf:<modId>`; slug khác trả null. */
fun curseForgeModIdFromSlug(slug: String): Int? {
    val trimmed = slug.trim()
    if (!trimmed.startsWith("cf:")) return null
    return trimmed.substringAfter("cf:").toIntOrNull()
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
