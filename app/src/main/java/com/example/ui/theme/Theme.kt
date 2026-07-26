package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkVsCodeColorScheme = darkColorScheme(
    primary = VsCodeCyanAccent,
    onPrimary = Color.Black,
    primaryContainer = VsCodeBluePrimary,
    onPrimaryContainer = Color.White,
    secondary = VsCodePurpleAI,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF312E81),
    tertiary = DiffGreenText,
    background = VsCodeBackground,
    onBackground = TextPrimary,
    surface = VsCodeEditorBackground,
    onSurface = TextPrimary,
    surfaceVariant = VsCodeSidebarBackground,
    onSurfaceVariant = TextSecondary,
    outline = BorderColor,
    outlineVariant = Color(0xFF1E293B)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Default to VS Code Dark Mode
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkVsCodeColorScheme,
        typography = Typography,
        content = content
    )
}
