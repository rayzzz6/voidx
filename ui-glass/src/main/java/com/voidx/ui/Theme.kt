package com.voidx.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object VoidXColors {
    val Void = Color(0xFF000000)
    val Ink = Color(0xFF0B0B10)
    val Bone = Color(0xFFFFFFFF)
    val DefaultAccent = Color(0xFF7C5CFF)
}

@Composable
fun VoidXTheme(
    accent: Color = VoidXColors.DefaultAccent,
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val scheme = if (dark) darkColorScheme(
        primary = accent, onPrimary = Color.White,
        background = VoidXColors.Void, onBackground = VoidXColors.Bone,
        surface = VoidXColors.Ink, onSurface = VoidXColors.Bone
    ) else lightColorScheme(
        primary = accent, onPrimary = Color.White,
        background = Color(0xFFF4F4F8), onBackground = Color(0xFF111114),
        surface = Color.White, onSurface = Color(0xFF111114)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
