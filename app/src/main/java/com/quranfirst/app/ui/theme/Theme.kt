package com.quranfirst.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Typography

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

private val QuranFirstTypography = Typography()

private val QuranFirstShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun QuranFirstTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = QuranFirstColors,
        shapes = QuranFirstShapes,
        typography = QuranFirstTypography,
        content = content,
    )
}
