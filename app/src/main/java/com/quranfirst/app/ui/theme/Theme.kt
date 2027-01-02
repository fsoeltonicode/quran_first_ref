package com.quranfirst.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val QuranFirstColors = lightColorScheme(
    primary = AppIndigo,
    onPrimary = Color.White,
    primaryContainer = AppLavender,
    onPrimaryContainer = AppInk,
    secondary = AppViolet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0ECFF),
    onSecondaryContainer = AppInk,
    tertiary = AppCyan,
    onTertiary = AppInk,
    tertiaryContainer = Color(0xFFE4F5FA),
    onTertiaryContainer = AppInk,
    error = AppError,
    onError = Color.White,
    background = AppCanvas,
    onBackground = AppInk,
    surface = AppSurface,
    onSurface = AppInk,
    surfaceVariant = Color(0xFFF0F2F8),
    onSurfaceVariant = AppMuted,
    outline = AppBorder,
    outlineVariant = Color(0xFFEDF0F6),
    scrim = Color(0x660E1730),
)

@Composable
fun QuranFirstTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QuranFirstColors,
        content = content,
    )
}
