package com.quicklauncher.oxygen.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OxygenRed = Color(0xFFEB0028)

private val DarkColors = darkColorScheme(
    primary = OxygenRed,
    background = Color(0xFF0E1117),
    surface = Color(0xFF171C26),
    onPrimary = Color.White,
    onBackground = Color(0xFFF5F7FB),
    onSurface = Color(0xFFF5F7FB)
)

private val LightColors = lightColorScheme(
    primary = OxygenRed,
    background = Color(0xFFF4F6FA),
    surface = Color.White,
    onPrimary = Color.White,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A)
)

@Composable
fun QuickLauncherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
