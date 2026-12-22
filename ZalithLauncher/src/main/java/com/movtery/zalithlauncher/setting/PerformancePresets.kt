/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.setting

import android.content.Context
import com.movtery.zalithlauncher.game.performance.OptionsTuner
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.setting.enums.ResolutionRule
import com.movtery.zalithlauncher.utils.platform.getMaxMemoryForSettings

/**
 * One-tap performance presets. They only change launcher-wide settings that already exist
 * (heap size, JVM flags, render resolution, sustained performance mode). Results depend on
 * the device, so presets are described as estimates and never promise a frame rate.
 */
enum class PerformancePreset(
    val resolutionPercent: Int,
    val sustainedPerformance: Boolean,
    private val ramFraction: Double,
    private val ramFloorMb: Int,
    private val ramCapMb: Int,
    val jvmArgs: String
) {
    POTATO(70, true, 0.45, 768, 1536, "-XX:+UseSerialGC"),
    BALANCED(85, true, 0.55, 1024, 3072, ""),
    QUALITY(100, false, 0.65, 1536, 4096, "");

    /** Heap size in MB for a device whose usable game RAM is [maxMb]. */
    fun heapMb(maxMb: Int): Int =
        (maxMb * ramFraction).toInt()
            .coerceIn(ramFloorMb.coerceAtMost(maxMb), ramCapMb.coerceAtMost(maxMb))
            .coerceAtLeast(256)
}

object PerformancePresets {
    /** Applies [preset] and returns the heap size (MB) that was chosen. */
    fun apply(context: Context, preset: PerformancePreset): Int {
        val heap = preset.heapMb(getMaxMemoryForSettings(context))
        GameSettings.ramAllocation.save(heap)
        GameSettings.jvmArgs.save(preset.jvmArgs)
        RendererSettings.resolutionRule.save(ResolutionRule.PERCENTAGE)
        RendererSettings.resolutionRatio.save(preset.resolutionPercent)
        RendererSettings.sustainedPerformance.save(preset.sustainedPerformance)
        VersionsManager.currentVersion.value?.let { OptionsTuner.apply(it.getGameDir(), preset) }
        return heap
    }
}
