package com.israadev.nuxlauncher.core.mods

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.israadev.nuxlauncher.BuildConfig
import com.israadev.nuxlauncher.core.models.Instance
import com.israadev.nuxlauncher.core.models.ModrinthProject
import com.israadev.nuxlauncher.core.models.ModrinthSearchResponse
import com.israadev.nuxlauncher.core.models.ModrinthVersion
import com.israadev.nuxlauncher.core.settings.SettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder

/**
 * Klien CurseForge (https://api.curseforge.com/v1). Hasilnya dipetakan oleh [CurseForgeMapper] ke
 * model yang sama dengan Modrinth.
 *
 * Kunci API: kunci milik pengguna disimpan terenkripsi lewat [com.israadev.nuxlauncher.core.security.SecretStore]
 * (kunci enkripsinya dijaga Android Keystore) dan dipakai lebih dulu; bila kosong dipakai kunci yang
 * dipasang saat build (BuildConfig.CURSEFORGE_API_KEY, dari Secrets). Kunci hanya dikirim ke
 * api.curseforge.com lewat header x-api-key, tidak pernah ke server unduhan, dan tidak pernah dicatat
 * atau dimasukkan ke pesan galat.
 *
 * Mod yang penulisnya menutup unduhan lewat API (downloadUrl kosong) sengaja tidak dipaksa diunduh:
 * pilihan penulis dihormati dan pengguna diberi tahu.
 */
object CurseForgeApi {
    private const val BASE = "https://api.curseforge.com/v1"

    /** Batas CurseForge: satu halaman maksimal 50 item, dan index + pageSize tidak boleh lewat 10.000. */
    private const val MAX_PAGE_SIZE = 50
    private const val MAX_RESULT_WINDOW = 10_000

    /** Jumlah id per permintaan massal (POST /mods/files dan /mods). */
    private const val BULK_CHUNK = 100

    /** Kunci API belum diisi atau ditolak server; layar menawarkan mengisi ulang kunci. */
    class KeyException(message: String) : Exception(message)

    /**
     * Membersihkan kunci yang ditempel: spasi, baris baru, tanda kutip, dan karakter tak terlihat
     * ikut terbawa saat menyalin kunci dari halaman CurseForge, dan membuat server menolaknya.
     */
    fun sanitizeKey(raw: String): String =
        raw.filterNot {
            it.isWhitespace() || it == '"' || it == '\'' || it == '\\' ||
                it == '\u200B' || it == '\u200C' || it == '\u200D' || it == '\uFEFF'
        }

    /** Kunci aktif: yang tersimpan terenkripsi, lalu sisa data lama, lalu kunci bawaan build. */
    fun apiKey(): String {
        val stored = sanitizeKey(com.israadev.nuxlauncher.core.security.SecretStore.curseForgeKey())
        if (stored.isNotEmpty()) return stored
        // Data dari versi lama yang belum sempat dipindahkan ke SecretStore.
        val legacy = sanitizeKey(SettingsManager.settings.value.curseForgeApiKey)
        if (legacy.isNotEmpty()) return legacy
        return sanitizeKey(BuildConfig.CURSEFORGE_API_KEY)
    }

    fun isConfigured(): Boolean = apiKey().isNotEmpty()

    /**
     * Menguji [candidate] ke server CurseForge tanpa menyimpannya. Sukses = kunci diterima.
     * 401/403 = kunci salah; galat jaringan dikembalikan apa adanya supaya layar bisa menawarkan ulang.
     */
    suspend fun validateKey(candidate: String): Result<Unit> = withContext(Dispatchers.IO) {
        val key = sanitizeKey(candidate)
        if (key.isEmpty()) return@withContext Result.failure(KeyException("Kunci API kosong."))
        try {
            val request = Request.Builder()
                .url("$BASE/games?index=0&pageSize=1")
                .header("Accept", "application/json")
                .header("x-api-key", key)
                .header("User-Agent", NuxModManager.USER_AGENT)
                .build()
            NuxModManager.httpClient.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> Result.success(Unit)
                    response.code == 401 || response.code == 403 ->
                        Result.failure(KeyException("Kunci API ditolak CurseForge (kode ${response.code})."))
                    response.code == 429 ->
                        Result.failure(Exception("CurseForge membatasi permintaan. Coba lagi nanti."))
                    else -> Result.failure(Exception("CurseForge API error: kode ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Permintaan dasar
    // ------------------------------------------------------------------

    private fun query(vararg params: Pair<String, String?>): String {
        val sb = StringBuilder()
        for ((name, value) in params) {
            if (value.isNullOrEmpty()) continue
            sb.append(if (sb.isEmpty()) '?' else '&')
            sb.append(name).append('=').append(URLEncoder.encode(value, "UTF-8"))
        }
        return sb.toString()
    }

    private fun authed(url: String): Request.Builder {
        val key = apiKey()
        if (key.isEmpty()) throw KeyException("Kunci API CurseForge belum diisi.")
        return Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("x-api-key", key)
            .header("User-Agent", NuxModManager.USER_AGENT)
    }

    private fun httpError(code: Int): Exception = when (code) {
        401, 403 -> KeyException("Kunci API CurseForge ditolak (kode $code). Periksa kuncinya lalu isi ulang.")
        404 -> Exception("Data tidak ditemukan di CurseForge (kode 404). Mungkin sudah dihapus.")
        429 -> Exception("CurseForge membatasi permintaan (kode 429). Tunggu sebentar lalu coba lagi.")
        in 500..599 -> Exception("Server CurseForge sedang bermasalah (kode $code). Coba lagi nanti.")
        else -> Exception("CurseForge API error: kode $code")
    }

    /** Jumlah percobaan untuk galat server (5xx) dan galat jaringan. */
    private const val MAX_ATTEMPTS = 3

    /** Jeda sebelum percobaan berikutnya; percobaan ke-3 tidak diulang lagi. */
    private val RETRY_DELAYS_MS = longArrayOf(300, 600, 1200)

    /**
     * Menjalankan [request] dengan percobaan ulang. Galat server (5xx) dan [IOException] (jaringan
     * putus, timeout) diulang dengan jeda bertambah; kode 4xx tidak diulang karena tidak akan berubah
     * (kunci salah, tidak ditemukan, atau dibatasi). Timeout mengikuti klien bersama di
     * [NuxModManager.httpClient]: 15 detik menyambung, 30 detik membaca.
     */
    private fun execute(request: Request): JsonObject {
        var attempt = 0
        while (true) {
            attempt++
            try {
                NuxModManager.httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string() ?: throw Exception("Respons kosong dari CurseForge")
                        val parsed = JsonParser.parseString(body)
                        if (!parsed.isJsonObject) throw Exception("Respons CurseForge tidak dikenali")
                        return parsed.asJsonObject
                    }
                    // 5xx diulang; 4xx (kunci ditolak, 404, 429, ...) langsung dilaporkan.
                    if (response.code !in 500..599 || attempt >= MAX_ATTEMPTS) throw httpError(response.code)
                }
            } catch (e: IOException) {
                if (attempt >= MAX_ATTEMPTS) throw e
            }
            // Backoff eksponensial: 300 ms setelah percobaan 1, 600 ms setelah percobaan 2.
            Thread.sleep(RETRY_DELAYS_MS[(attempt - 1).coerceAtMost(RETRY_DELAYS_MS.lastIndex)])
        }
    }

    private fun gameVersionOf(instance: Instance?, filterByGameVersion: Boolean): String? =
        if (filterByGameVersion && instance != null && instance.mcVersion.isNotBlank()) instance.mcVersion else null

    // ------------------------------------------------------------------
    // Cari, detail, versi
    // ------------------------------------------------------------------

    suspend fun search(
        queryText: String,
        itemType: String,
        instance: Instance?,
        filterByGameVersion: Boolean,
        page: Int,
        limit: Int,
        sortIndex: String,
        filterByLoader: Boolean
    ): Result<ModrinthSearchResponse> = withContext(Dispatchers.IO) {
        try {
            val size = limit.coerceIn(1, MAX_PAGE_SIZE)
            val offset = (page - 1).coerceAtLeast(0) * size
            if (offset + size > MAX_RESULT_WINDOW) {
                return@withContext Result.failure(Exception("CurseForge hanya menampilkan $MAX_RESULT_WINDOW hasil pertama. Persempit pencarian."))
            }
            val gameVersion = gameVersionOf(instance, filterByGameVersion)
            // CurseForge hanya menyaring loader bila versi Minecraft ikut dikirim
            val loaderType = if (gameVersion != null && filterByLoader && itemType == "mods") {
                CurseForgeMapper.loaderTypeFor(NuxModManager.effectiveLoader(instance))
            } else {
                0
            }

            val url = BASE + "/mods/search" + query(
                "gameId" to CurseForgeMapper.GAME_ID.toString(),
                "classId" to CurseForgeMapper.classIdFor(itemType).toString(),
                "searchFilter" to queryText.trim().takeIf { it.isNotEmpty() },
                "gameVersion" to gameVersion,
                "modLoaderType" to loaderType.takeIf { it != 0 }?.toString(),
                "sortField" to CurseForgeMapper.sortFieldFor(sortIndex).toString(),
                "sortOrder" to "desc",
                "index" to offset.toString(),
                "pageSize" to size.toString()
            )
            val root = execute(authed(url).build())
            val hits = CurseForgeMapper.dataObjects(root).mapNotNull { CurseForgeMapper.toSearchHit(it, itemType) }
            val total = CurseForgeMapper.totalCountOf(root).coerceIn(0, MAX_RESULT_WINDOW)
            Result.success(ModrinthSearchResponse(hits = hits, offset = offset, limit = size, totalHits = total))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun projectDetails(prefixedId: String): Result<ModrinthProject> = withContext(Dispatchers.IO) {
        try {
            val id = CurseForgeMapper.modIdOf(prefixedId)
                ?: return@withContext Result.failure(Exception("Id CurseForge tidak valid"))
            val root = execute(authed("$BASE/mods/$id").build())
            val mod = CurseForgeMapper.dataObject(root)
            val project = if (mod != null) CurseForgeMapper.toProject(mod) else null
            if (project == null) {
                Result.failure(Exception("Detail CurseForge kosong"))
            } else {
                Result.success(project)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * File yang cocok dengan instance dan bisa diunduh lewat launcher, rilis stabil lebih dulu lalu yang
     * terbaru. Gagal dengan pesan jelas bila semua file ditutup unduhannya oleh penulis.
     */
    suspend fun compatibleVersions(
        prefixedId: String,
        instance: Instance?,
        itemType: String,
        filterByGameVersion: Boolean
    ): Result<List<ModrinthVersion>> = withContext(Dispatchers.IO) {
        try {
            val id = CurseForgeMapper.modIdOf(prefixedId)
                ?: return@withContext Result.failure(Exception("Id CurseForge tidak valid"))
            val gameVersion = gameVersionOf(instance, filterByGameVersion)
            val wantedLoader = if (instance != null && itemType == "mods") NuxModManager.effectiveLoader(instance) else null
            val loaderType = if (gameVersion != null && wantedLoader != null) CurseForgeMapper.loaderTypeFor(wantedLoader) else 0

            val url = "$BASE/mods/$id/files" + query(
                "gameVersion" to gameVersion,
                "modLoaderType" to loaderType.takeIf { it != 0 }?.toString(),
                "index" to "0",
                "pageSize" to MAX_PAGE_SIZE.toString()
            )
            val root = execute(authed(url).build())
            val raw = CurseForgeMapper.dataObjects(root)
            val usable = CurseForgeMapper.orderedFiles(raw)
                .mapNotNull { CurseForgeMapper.toVersion(it) }
                .filter { CurseForgeMapper.loaderMatches(it.loaders, wantedLoader) }

            if (usable.isEmpty() && raw.isNotEmpty() && raw.all { CurseForgeMapper.downloadUrlOf(it) == null }) {
                Result.failure(Exception(CurseForgeMapper.BLOCKED_NOTE))
            } else {
                Result.success(usable)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ------------------------------------------------------------------
    // Modpack: cari alamat unduhan banyak file sekaligus (blocking, panggil dari thread IO)
    // ------------------------------------------------------------------

    private fun idsBody(field: String, ids: List<Long>): okhttp3.RequestBody {
        val arr = JsonArray()
        for (id in ids) arr.add(id)
        val obj = JsonObject()
        obj.add(field, arr)
        return obj.toString().toRequestBody("application/json".toMediaType())
    }

    /** Alamat unduhan, nama, dan sidik jari tiap file (kunci = id file). File yang tidak dikenal CurseForge tidak ada di hasil. */
    fun resolveFiles(fileIds: List<Long>): Map<Long, CurseForgeMapper.ResolvedFile> {
        val out = HashMap<Long, CurseForgeMapper.ResolvedFile>()
        for (chunk in fileIds.distinct().chunked(BULK_CHUNK)) {
            val request = authed("$BASE/mods/files")
                .post(idsBody("fileIds", chunk))
                .build()
            val root = execute(request)
            for (f in CurseForgeMapper.dataObjects(root)) {
                CurseForgeMapper.toResolvedFile(f)?.let { out[it.fileId] = it }
            }
        }
        return out
    }

    /** classId tiap proyek (kunci = id proyek). Hanya pelengkap: bila gagal, hasilnya kosong. */
    fun classIdsOf(modIds: List<Long>): Map<Long, Int> {
        val out = HashMap<Long, Int>()
        for (chunk in modIds.distinct().chunked(BULK_CHUNK)) {
            try {
                val request = authed("$BASE/mods")
                    .post(idsBody("modIds", chunk))
                    .build()
                val root = execute(request)
                for (m in CurseForgeMapper.dataObjects(root)) {
                    CurseForgeMapper.classIdOfMod(m)?.let { out[it.first] = it.second }
                }
            } catch (e: Exception) {
                if (e is KeyException) throw e
            }
        }
        return out
    }
}
