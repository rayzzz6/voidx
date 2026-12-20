/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** VoidX brand palette: black, purple, light purple, white. */
internal val voidxDark = darkColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF2E1065),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFFC4B5FD),
    onSecondary = Color(0xFF1E0B4B),
    secondaryContainer = Color(0xFF3B2A6B),
    onSecondaryContainer = Color(0xFFE9E3FF),
    tertiary = Color(0xFFE9D5FF),
    onTertiary = Color(0xFF3B0764),
    tertiaryContainer = Color(0xFF581C87),
    onTertiaryContainer = Color(0xFFF3E8FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF12091F),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2A1F42),
    onSurfaceVariant = Color(0xFFB9AEDB),
    outline = Color(0xFF7C70A3),
    outlineVariant = Color(0xFF3A2E5A),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFEDE9FE),
    inverseOnSurface = Color(0xFF12091F),
    inversePrimary = Color(0xFF6D28D9),
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A1F42),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E0719),
    surfaceContainer = Color(0xFF150C24),
    surfaceContainerHigh = Color(0xFF1C1230),
    surfaceContainerHighest = Color(0xFF251A3D),
)

internal val voidxLight = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDD6FE),
    onSecondaryContainer = Color(0xFF2E1065),
    tertiary = Color(0xFF9333EA),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = Color(0xFF3B0764),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5F0FF),
    onBackground = Color(0xFF12091F),
    surface = Color(0xFFFAF7FF),
    onSurface = Color(0xFF12091F),
    surfaceVariant = Color(0xFFE7DFF7),
    onSurfaceVariant = Color(0xFF4B4066),
    outline = Color(0xFF7C70A3),
    outlineVariant = Color(0xFFCFC4E8),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF12091F),
    inverseOnSurface = Color(0xFFF5F0FF),
    inversePrimary = Color(0xFFC4B5FD),
    surfaceDim = Color(0xFFDDD5EE),
    surfaceBright = Color(0xFFFAF7FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F1FF),
    surfaceContainer = Color(0xFFF0EAFB),
    surfaceContainerHigh = Color(0xFFEAE3F7),
    surfaceContainerHighest = Color(0xFFE4DCF3),
)
