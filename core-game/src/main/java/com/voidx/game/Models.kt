package com.voidx.game

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class VersionManifest(val latest: Latest, val versions: List<VersionEntry>) {
    @Serializable data class Latest(val release: String, val snapshot: String)
}

@Serializable
data class VersionEntry(
    val id: String,
    val type: String, // release, snapshot, old_beta, old_alpha
    val url: String,
    val sha1: String? = null,
    val releaseTime: String? = null
)

@Serializable
data class VersionMeta(
    val id: String,
    val mainClass: String? = null,
    val javaVersion: JavaVersion? = null,
    val downloads: Downloads? = null,
    val assetIndex: AssetIndexRef? = null,
    val libraries: List<Library> = emptyList()
) {
    @Serializable data class JavaVersion(val component: String? = null, val majorVersion: Int)
    @Serializable data class Downloads(val client: FileRef? = null)
    @Serializable data class FileRef(val url: String, val sha1: String? = null, val size: Long = 0, val path: String? = null)
    @Serializable data class AssetIndexRef(val id: String, val url: String, val sha1: String? = null, val size: Long = 0)
    @Serializable data class Library(
        val name: String,
        val downloads: LibDownloads? = null,
        val rules: List<Rule> = emptyList()
    )
    @Serializable data class LibDownloads(val artifact: FileRef? = null)
    @Serializable data class Rule(val action: String, val os: Os? = null)
    @Serializable data class Os(val name: String? = null)
}

@Serializable
data class AssetIndex(val objects: Map<String, AssetObject>) {
    @Serializable data class AssetObject(val hash: String, val size: Long = 0)
}
