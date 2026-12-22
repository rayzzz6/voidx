/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.game.performance

import com.movtery.zalithlauncher.setting.PerformancePreset
import java.io.File

/** Writes lighter (or heavier) in-game options for a performance preset into a version's options.txt. */
object OptionsTuner {
    private fun valuesFor(preset: PerformancePreset): Map<String, String> = when (preset) {
        PerformancePreset.POTATO -> mapOf(
            "renderDistance" to "6", "simulationDistance" to "5", "graphicsMode" to "0",
            "particles" to "2", "entityShadows" to "false", "ao" to "false",
            "biomeBlendRadius" to "0", "mipmapLevels" to "0", "entityDistanceScaling" to "0.5"
        )
        PerformancePreset.BALANCED -> mapOf(
            "renderDistance" to "8", "simulationDistance" to "6", "graphicsMode" to "1",
            "particles" to "1", "entityShadows" to "true", "ao" to "true",
            "biomeBlendRadius" to "1", "mipmapLevels" to "2", "entityDistanceScaling" to "0.75"
        )
        PerformancePreset.QUALITY -> mapOf(
            "renderDistance" to "12", "simulationDistance" to "8", "graphicsMode" to "1",
            "particles" to "0", "entityShadows" to "true", "ao" to "true",
            "biomeBlendRadius" to "2", "mipmapLevels" to "4", "entityDistanceScaling" to "1.0"
        )
    }

    /** Returns true when options.txt was written. Unknown keys are ignored by the game. */
    fun apply(gameDir: File, preset: PerformancePreset): Boolean = runCatching {
        val file = File(gameDir, "options.txt")
        val lines = if (file.isFile) file.readLines().toMutableList() else mutableListOf()
        for ((key, value) in valuesFor(preset)) {
            val line = "$key:$value"
            val index = lines.indexOfFirst { it.startsWith("$key:") }
            if (index >= 0) lines[index] = line else lines.add(line)
        }
        gameDir.mkdirs()
        file.writeText(lines.joinToString("\n") + "\n")
        true
    }.getOrDefault(false)
}
