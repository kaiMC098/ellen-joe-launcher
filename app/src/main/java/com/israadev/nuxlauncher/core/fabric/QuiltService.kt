package com.israadev.nuxlauncher.core.fabric

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.israadev.nuxlauncher.core.network.NuxDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Loader Quilt (meta.quiltmc.org). Dùng để liệt kê phiên bản loader cho CreateInstanceScreen. */
object QuiltService {
    private const val META_URL = "https://meta.quiltmc.org/v3/versions/loader"
    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .dns(NuxDns)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private data class LoaderItem(val loader: LoaderVersion?)
    private data class LoaderVersion(val version: String = "")

    suspend fun getLoaderVersions(gameVersion: String): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url("$META_URL/$gameVersion").build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext Result.failure(IOException("HTTP ${response.code}"))
            val json = response.body?.string() ?: return@withContext Result.failure(IOException("Empty body"))
            val type = object : TypeToken<List<LoaderItem>>() {}.type
            val items: List<LoaderItem> = gson.fromJson(json, type)
            val versions = items.mapNotNull { it.loader?.version?.takeIf { v -> v.isNotBlank() } }
            if (versions.isEmpty()) Result.failure(IOException("Không có bản Quilt cho $gameVersion"))
            else Result.success(versions)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
