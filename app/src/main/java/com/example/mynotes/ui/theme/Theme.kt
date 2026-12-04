package com.example.mynotes.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColorScheme = darkColorScheme(
    primary = AccentYellow,
    onPrimary = Color.Black,
    background = BackgroundDark,
    onBackground = AccentYellow,
    surface = SurfaceMenu,
    onSurface = AccentYellow,
    error = AccentRed
)

@Composable
fun MyNotesTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppColorScheme,
        typography = Typography,
        content = content
    )
}