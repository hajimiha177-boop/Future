package com.future.vpn.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val FutureDarkScheme = darkColorScheme(
    primary = CyanGlow,
    onPrimary = Obsidian,
    secondary = IndigoGlow,
    onSecondary = Obsidian,
    tertiary = CyanSoft,
    background = Obsidian,
    onBackground = TextPrimary,
    surface = Midnight,
    onSurface = TextPrimary,
    surfaceVariant = Panel,
    onSurfaceVariant = TextMuted,
    outline = Color(0xFF334155),
    error = Danger,
)

@Composable
fun FutureTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FutureDarkScheme,
        content = content,
    )
}
