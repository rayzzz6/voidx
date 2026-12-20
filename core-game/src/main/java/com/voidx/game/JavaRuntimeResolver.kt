package com.voidx.game

import java.io.File

/**
 * Decides which Java major version a Minecraft version needs and where it is expected on disk.
 * Installing the runtime archives themselves happens in Phase 3, because Android needs bionic-built
 * JREs (the ones the upstream launcher ships), not Mojang's desktop runtimes.
 */
class JavaRuntimeResolver(private val runtimesDir: File) {
    fun requiredMajor(meta: VersionMeta): Int = meta.javaVersion?.majorVersion ?: 8

    fun runtimeDir(major: Int): File = File(runtimesDir, "jre$major")

    fun isInstalled(major: Int): Boolean = File(runtimeDir(major), "bin/java").exists()
}
