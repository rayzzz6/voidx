package com.voidx.game

import com.voidx.net.DownloadTask
import com.voidx.net.FileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.atomic.AtomicLong

data class InstallProgress(val doneBytes: Long, val totalBytes: Long, val stage: String)

/** Downloads the client jar, libraries and assets for one version straight from Mojang's servers. */
class GameInstaller(
    private val root: File,
    private val downloader: FileDownloader = FileDownloader(),
    private val parallelism: Int = 6
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Libraries are only filtered for the "linux" rule set, which is what Android launchers emulate. */
    fun applicableLibraries(meta: VersionMeta): List<VersionMeta.FileRef> =
        meta.libraries.filter { lib ->
            lib.rules.isEmpty() || lib.rules.fold(false) { allowed, rule ->
                val matches = rule.os?.name == null || rule.os.name == "linux"
                if (matches) rule.action == "allow" else allowed
            }
        }.mapNotNull { it.downloads?.artifact }

    suspend fun install(meta: VersionMeta, onProgress: (InstallProgress) -> Unit) {
        val assetIndexRef = meta.assetIndex ?: error("Version ${meta.id} has no asset index")
        val client = meta.downloads?.client ?: error("Version ${meta.id} has no client download")

        val indexFile = File(root, "assets/indexes/${assetIndexRef.id}.json")
        downloader.download(DownloadTask(assetIndexRef.url, indexFile, assetIndexRef.sha1))
        val index: AssetIndex = json.decodeFromString(withContext(Dispatchers.IO) { indexFile.readText() })

        val tasks = buildList {
            add(DownloadTask(client.url, File(root, "versions/${meta.id}/${meta.id}.jar"), client.sha1) to client.size)
            applicableLibraries(meta).forEach { ref ->
                val path = ref.path ?: return@forEach
                add(DownloadTask(ref.url, File(root, "libraries/$path"), ref.sha1) to ref.size)
            }
            index.objects.values.distinctBy { it.hash }.forEach { obj ->
                val prefix = obj.hash.substring(0, 2)
                add(
                    DownloadTask(
                        "https://resources.download.minecraft.net/$prefix/${obj.hash}",
                        File(root, "assets/objects/$prefix/${obj.hash}"),
                        obj.hash
                    ) to obj.size
                )
            }
        }

        val total = tasks.sumOf { it.second }
        val done = AtomicLong(0)
        val gate = Semaphore(parallelism)
        coroutineScope {
            tasks.map { (task, _) ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        downloader.download(task) { delta ->
                            onProgress(InstallProgress(done.addAndGet(delta), total, task.dest.name))
                        }
                    }
                }
            }.awaitAll()
        }
        onProgress(InstallProgress(total, total, "done"))
    }
}
