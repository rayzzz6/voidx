/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.setting

import android.content.Context
import com.movtery.zalithlauncher.path.PathManager
import java.io.File

object VoidXDefaults {
    /**
     * On the very first run, installs the bundled purple glow background so the frosted-glass cards
     * have something to blur. If the user later removes or replaces it, it is never put back.
     */
    fun installDefaultBackground(context: Context) {
        runCatching {
            val background = PathManager.FILE_LAUNCHER_BACKGROUND
            val parent = background.parentFile ?: return
            val marker = File(parent, ".voidx_default_background")
            if (marker.exists()) return
            if (!background.exists()) {
                parent.mkdirs()
                context.assets.open("voidx/default_background.jpg").use { input ->
                    background.outputStream().use { output -> input.copyTo(output) }
                }
            }
            marker.writeText("1")
        }
    }

    /**
     * Installs the bundled Bedrock-style control layouts once, so they show up in the controls list.
     */
    fun installBedrockLayouts(context: Context) {
        runCatching {
            val dir = PathManager.DIR_CONTROL_LAYOUTS
            val marker = File(dir.parentFile ?: return, ".voidx_bedrock_layouts")
            if (marker.exists()) return
            dir.mkdirs()
            listOf("bedrock_classic", "bedrock_buttons").forEach { name ->
                context.assets.open("voidx/layouts/$name.json").use { input ->
                    File(dir, "voidx_$name.json").outputStream().use { output -> input.copyTo(output) }
                }
            }
            marker.writeText("1")
        }
    }
}
