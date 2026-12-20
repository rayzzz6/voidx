package com.voidx.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

data class DownloadTask(val url: String, val dest: File, val sha1: String? = null)

class DownloadException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Resumable downloader: keeps a ".part" file, resumes with HTTP Range, verifies SHA-1, retries with backoff. */
class FileDownloader(
    private val client: OkHttpClient = Http.client(),
    private val maxAttempts: Int = 4
) {
    suspend fun download(task: DownloadTask, onBytes: (delta: Long) -> Unit = {}) {
        if (task.dest.exists() && (task.sha1 == null || task.dest.sha1().equals(task.sha1, true))) return
        var lastError: Throwable? = null
        repeat(maxAttempts) { attempt ->
            try {
                withContext(Dispatchers.IO) { attemptOnce(task, onBytes) }
                return
            } catch (e: IOException) {
                lastError = e
                delay(500L * (attempt + 1) * (attempt + 1))
            }
        }
        throw DownloadException("Failed to download ${task.url}", lastError)
    }

    private fun attemptOnce(task: DownloadTask, onBytes: (Long) -> Unit) {
        task.dest.parentFile?.mkdirs()
        val part = File(task.dest.path + ".part")
        var offset = if (part.exists()) part.length() else 0L

        val builder = Request.Builder().url(task.url)
        if (offset > 0) builder.header("Range", "bytes=$offset-")
        client.newCall(builder.build()).execute().use { resp ->
            when {
                resp.code == 416 -> { part.delete(); throw IOException("Range rejected, restarting") }
                !resp.isSuccessful -> throw IOException("HTTP ${resp.code} for ${task.url}")
            }
            val resumed = resp.code == 206
            if (!resumed) { offset = 0; part.delete() }
            val body = resp.body ?: throw IOException("Empty body")
            RandomAccessFile(part, "rw").use { raf ->
                raf.seek(offset)
                body.byteStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        raf.write(buf, 0, n)
                        onBytes(n.toLong())
                    }
                }
            }
        }
        if (task.sha1 != null && !part.sha1().equals(task.sha1, true)) {
            part.delete()
            throw IOException("SHA-1 mismatch for ${task.url}")
        }
        if (task.dest.exists()) task.dest.delete()
        if (!part.renameTo(task.dest)) throw IOException("Could not move ${part.name} into place")
    }
}
