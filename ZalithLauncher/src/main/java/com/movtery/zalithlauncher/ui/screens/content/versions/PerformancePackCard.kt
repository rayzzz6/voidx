/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.ui.screens.content.versions

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.performance.PerformancePack
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCardColumn
import kotlinx.coroutines.launch
import java.io.File

/** One-tap "Install performance pack" for the selected version (Fabric, Quilt, Forge, NeoForge). */
@Composable
fun PerformancePackCard(version: Version, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var lines by remember { mutableStateOf<List<String>>(emptyList()) }

    SettingsCardColumn(modifier = modifier) {
        SettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Top,
            title = stringResource(R.string.voidx_pack_title),
            summary = stringResource(R.string.voidx_pack_summary),
            onClick = {
                if (!running) {
                    val info = version.getVersionInfo()
                    val loader = info?.primaryLoader?.loader
                    if (info == null || loader == null || PerformancePack.candidates(loader) == null) {
                        lines = listOf(context.getString(R.string.voidx_pack_needs_loader))
                    } else {
                        running = true
                        lines = listOf(context.getString(R.string.voidx_pack_running))
                        scope.launch {
                            lines = try {
                                PerformancePack.install(
                                    minecraftVersion = info.minecraftVersion,
                                    loader = loader,
                                    modsDir = File(version.getGameDir(), "mods")
                                ).map { o ->
                                    when (o) {
                                        is PerformancePack.Outcome.Installed ->
                                            context.getString(R.string.voidx_pack_installed, o.label)
                                        is PerformancePack.Outcome.AlreadyPresent ->
                                            context.getString(R.string.voidx_pack_present, o.label)
                                        is PerformancePack.Outcome.Unavailable ->
                                            context.getString(R.string.voidx_pack_unavailable, o.label)
                                        is PerformancePack.Outcome.Failed ->
                                            context.getString(R.string.voidx_pack_failed, o.label, o.message)
                                    }
                                }
                            } catch (e: Exception) {
                                listOf(context.getString(R.string.voidx_pack_failed, "Modrinth", e.message ?: "error"))
                            }
                            running = false
                        }
                    }
                }
            }
        )
        SettingsCard(
            modifier = Modifier.fillMaxWidth(),
            position = CardPosition.Bottom
        ) {
            Text(
                modifier = Modifier.padding(all = 16.dp),
                text = if (lines.isEmpty()) stringResource(R.string.voidx_pack_hint) else lines.joinToString("\n"),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
