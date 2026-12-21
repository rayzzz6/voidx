/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.game.performance

import com.movtery.zalithlauncher.game.addons.modloader.ModLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Installs a set of well-known performance mods from the official Modrinth API into a mods folder.
 * Only mods that really publish a build for the given Minecraft version and loader are installed;
 * everything else is reported as unavailable. Downloads are verified against Modrinth's SHA-1.
 */
object PerformancePack {
    private const val API = "https://api.modrinth.com/v2"
    private const val USER_AGENT = "rayzzz6/voidx (github.com/rayzzz6/voidx)"

    data class Mod(val slug: String, val label: String)

    sealed interface Outcome {
        val label: String

        data class Installed(override val label: String, val fileName: String) : Outcome
        data class AlreadyPresent(override val label: String) : Outcome
        data class Unavailable(override val label: String) : Outcome
        data class Failed(override val label: String, val message: String) : Outcome
    }

    /** The mods to try for a loader, or null when the loader has no performance pack. */
    fun candidates(loader: ModLoader?): List<Mod>? = when (loader) {
        ModLoader.FABRIC, ModLoader.QUILT -> listOf(
            Mod("sodium", "Sodium"),
            Mod("lithium", "Lithium"),
            Mod("ferrite-core", "FerriteCore"),
            Mod("immediatelyfast", "ImmediatelyFast"),
            Mod("entityculling", "Entity Culling")
        )
        ModLoader.FORGE, ModLoader.NEOFORGE -> listOf(
            Mod("embeddium", "Embeddium"),
            Mod("ferrite-core", "FerriteCore"),
            Mod("immediatelyfast", "ImmediatelyFast"),
            Mod("entityculling", "Entity Culling")
        )
        else -> null
    }

    private fun loaderFilter(loader: ModLoader): List<String> = when (loader) {
        ModLoader.QUILT -> listOf("quilt", "fabric")
        ModLoader.FABRIC -> listOf("fabric")
        ModLoader.FORGE -> listOf("forge")
        ModLoader.NEOFORGE -> listOf("neoforge")
        else -> emptyList()
    }

    suspend fun install(
        minecraftVersion: String,
        loader: ModLoader,
        modsDir: File,
        client: OkHttpClient = OkHttpClient()
    ): List<Outcome> = withContext(Dispatchers.IO) {
        val mods = candidates(loader) ?: return@withContext emptyList()
        modsDir.mkdirs()
        val outcomes = mutableListOf<Outcome>()
        val seenProjects = mutableSetOf<String>()
        val queue = ArrayDeque(mods.map { it.slug to it.label })
        var depth = 0

        while (queue.isNotEmpty() && depth < 40) {
            depth++
            val (project, label) = queue.removeFirst()
            if (!seenProjects.add(project)) continue
            try {
                if (isPresent(modsDir, project)) {
                    outcomes += Outcome.AlreadyPresent(label); continue
                }
                val version = pickVersion(client, project, minecraftVersion, loader)
                if (version == null) {
                    outcomes += Outcome.Unavailable(label); continue
                }
                val file = primaryFile(version)
                val name = file.getString("filename")
                if (alreadyHasFile(modsDir, name)) {
                    outcomes += Outcome.AlreadyPresent(label); continue
                }
                download(client, file.getString("url"), File(modsDir, name), file.getJSONObject("hashes").getString("sha1"))
                outcomes += Outcome.Installed(label, name)

                val deps = version.optJSONArray("dependencies") ?: JSONArray()
                for (i in 0 until deps.length()) {
                    val dep = deps.getJSONObject(i)
                    if (dep.optString("dependency_type") == "required" && !dep.isNull("project_id")) {
                        queue.addLast(dep.getString("project_id") to "${label} dependency")
                    }
                }
            } catch (e: Exception) {
                outcomes += Outcome.Failed(label, e.message ?: e.javaClass.simpleName)
            }
        }
        outcomes
    }

    private fun normalize(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    private fun jars(dir: File): List<String> =
        dir.listFiles { f -> f.isFile && f.name.endsWith(".jar", true) }?.map { it.name } ?: emptyList()

    private fun isPresent(dir: File, slug: String): Boolean {
        val key = normalize(slug)
        return jars(dir).any { normalize(it).contains(key) }
    }

    /** Same project name before the version number, e.g. "fabric-api-0.100.0+1.21.jar" -> "fabricapi". */
    private fun projectKey(fileName: String): String {
        val base = Regex("^(.*?)[-_+ ]v?\\d").find(fileName)?.groupValues?.get(1) ?: fileName.removeSuffix(".jar")
        return normalize(base)
    }

    private fun alreadyHasFile(dir: File, fileName: String): Boolean {
        if (File(dir, fileName).exists()) return true
        val key = projectKey(fileName)
        return key.isNotEmpty() && jars(dir).any { projectKey(it) == key }
    }

    private fun pickVersion(client: OkHttpClient, project: String, mc: String, loader: ModLoader): JSONObject? {
        val loaders = JSONArray(loaderFilter(loader)).toString()
        val games = JSONArray(listOf(mc)).toString()
        val url = "$API/project/${enc(project)}/version?game_versions=${enc(games)}&loaders=${enc(loaders)}"
        val body = getText(client, url) ?: return null
        val arr = JSONArray(body)
        if (arr.length() == 0) return null
        val all = (0 until arr.length()).map { arr.getJSONObject(it) }
        return all.firstOrNull { it.optString("version_type") == "release" }
            ?: all.firstOrNull { it.optString("version_type") == "beta" }
            ?: all.first()
    }

    private fun primaryFile(version: JSONObject): JSONObject {
        val files = version.getJSONArray("files")
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (f.optBoolean("primary")) return f
        }
        return files.getJSONObject(0)
    }

    private fun download(client: OkHttpClient, url: String, dest: File, sha1: String) {
        val part = File(dest.path + ".part")
        client.newCall(Request.Builder().url(url).header("User-Agent", USER_AGENT).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            val body = r.body ?: throw IOException("Empty download")
            part.outputStream().use { out -> body.byteStream().use { it.copyTo(out) } }
        }
        val actual = MessageDigest.getInstance("SHA-1").digest(part.readBytes()).joinToString("") { "%02x".format(it) }
        if (!actual.equals(sha1, ignoreCase = true)) {
            part.delete()
            throw IOException("Hash mismatch, file discarded")
        }
        if (dest.exists()) dest.delete()
        if (!part.renameTo(dest)) throw IOException("Could not save ${dest.name}")
    }

    /** Returns null for HTTP 404. */
    private fun getText(client: OkHttpClient, url: String): String? {
        client.newCall(Request.Builder().url(url).header("User-Agent", USER_AGENT).build()).execute().use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw IOException("Modrinth returned HTTP ${r.code}")
            return r.body?.string() ?: throw IOException("Empty response")
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
