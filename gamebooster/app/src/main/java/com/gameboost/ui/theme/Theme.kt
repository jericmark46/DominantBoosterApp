package com.gameboost.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val GameBoostColors = darkColorScheme(
    primary = Color(0xFFF2F2F4),
    onPrimary = Color(0xFF0B0B0D),
    primaryContainer = Color(0xFF26262B),
    onPrimaryContainer = Color(0xFFF7F7F8),
    secondary = Color(0xFFA1A1AA),
    onSecondary = Color(0xFF111113),
    background = Color(0xFF0A0A0C),
    onBackground = Color(0xFFEDEDEF),
    surface = Color(0xFF0F0F12),
    onSurface = Color(0xFFEDEDEF),
    surfaceVariant = Color(0xFF17171B),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF3F3F46),
    error = Color(0xFFFCA5A5),
    errorContainer = Color(0xFF4C1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
)

@Composable
fun GameBoostTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GameBoostColors, content = content)
}
