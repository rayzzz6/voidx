/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.game.servers

import com.movtery.zalithlauncher.setting.LauncherSettings
import java.io.File

/** Puts the VoidX community server first in the in-game multiplayer list (can be turned off in settings). */
object VoidXFeaturedServer {
    const val IP = "centricxmc.gta.how"
    const val NAME = "CentricXMC Network"

    fun apply(gameDir: File) {
        if (!LauncherSettings.voidxFeaturedServer.getValue()) return
        ServersDat.ensureFirst(gameDir, IP, NAME)
    }
}
