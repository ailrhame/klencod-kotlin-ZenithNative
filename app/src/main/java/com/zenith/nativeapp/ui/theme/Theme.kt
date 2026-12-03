package com.zenith.nativeapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun ZenithTheme(themeName: String, accentName: String = "default", content: @Composable () -> Unit) {
    val palette = ZenithPalettes[themeName] ?: ZenithPalettes.getValue("night")
    val accent = AccentColors[accentName] ?: palette.primary
    val scheme = if (themeName == "day" || themeName == "sakura") lightColorScheme(
        primary = accent, secondary = palette.secondary, background = palette.bg,
        surface = palette.surface, onPrimary = Color.White, onBackground = palette.text,
        onSurface = palette.text, error = palette.danger
    ) else darkColorScheme(
        primary = accent, secondary = palette.secondary, background = palette.bg,
        surface = palette.surface, onPrimary = palette.userText, onBackground = palette.text,
        onSurface = palette.text, error = palette.danger
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
