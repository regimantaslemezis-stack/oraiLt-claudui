package com.orailt.pro.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4FC3F7),
    onPrimary = Color(0xFF003548),
    primaryContainer = Color(0xFF004D67),
    onPrimaryContainer = Color(0xFFC5E7FF),
    secondary = Color(0xFFB0BEC5),
    onSecondary = Color(0xFF1C313A),
    background = Color(0xFF0D1B2A),
    onBackground = Color(0xFFE0E6ED),
    surface = Color(0xFF1B2838),
    onSurface = Color(0xFFE0E6ED),
    surfaceVariant = Color(0xFF243447),
    onSurfaceVariant = Color(0xFFB0BEC5),
    error = Color(0xFFEF9A9A),
    onError = Color(0xFF690005)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF00668A),
    onPrimary = Color.White,
    background = Color(0xFFF5F9FC),
    onBackground = Color(0xFF0D1B2A),
    surface = Color.White,
    onSurface = Color(0xFF0D1B2A)
)

@Composable
fun OraiLTProTheme(
    darkTheme: Boolean = true, // default dark as in the mockup
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
