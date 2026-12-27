package com.quranfirst.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val QuranFirstColors = lightColorScheme(
    primary = ForestGreen,
    onPrimary = SoftIvory,
    secondary = WarmGold,
    background = SoftIvory,
    surface = Color.White,
    onSurface = DeepGreen,
)

@Composable
fun QuranFirstTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = QuranFirstColors, content = content)
}
