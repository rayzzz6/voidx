package com.voidx.game

import com.voidx.net.Http
import com.voidx.net.sha1
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

class VersionRepository(
    private val root: File,
    private val client: OkHttpClient = Http.client()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val manifestUrl = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

    suspend fun manifest(): VersionManifest {
        val cache = File(root, "version_manifest_v2.json")
        val text = try {
            fetch(manifestUrl).also { cache.parentFile?.mkdirs(); cache.writeText(it) }
        } catch (e: IOException) {
            if (cache.exists()) cache.readText() else throw e
        }
        return json.decodeFromString(text)
    }

    suspend fun meta(entry: VersionEntry): VersionMeta {
        val file = File(root, "versions/${entry.id}/${entry.id}.json")
        val cached = file.exists() && (entry.sha1 == null || file.sha1().equals(entry.sha1, true))
        val text = if (cached) file.readText() else fetch(entry.url).also {
            file.parentFile?.mkdirs(); file.writeText(it)
        }
        return json.decodeFromString(text)
    }

    private suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} for $url")
            r.body?.string() ?: throw IOException("Empty body for $url")
        }
    }
}
