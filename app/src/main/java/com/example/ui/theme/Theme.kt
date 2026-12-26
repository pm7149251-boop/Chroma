package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioColorScheme = darkColorScheme(
    primary = StudioAccent,
    onPrimary = StudioDesk,
    primaryContainer = StudioAccentSoft,
    onPrimaryContainer = StudioText,
    secondary = StudioTextMuted,
    onSecondary = StudioDesk,
    background = StudioDesk,
    onBackground = StudioText,
    surface = StudioSurfaceSolid,
    onSurface = StudioText,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = StudioTextMuted,
    outline = StudioBorder,
    error = StudioDanger,
    onError = StudioText,
)

@Composable
fun ChromaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        typography = Typography,
        content = content,
    )
}
