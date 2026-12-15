package com.papershield.eyecare.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val WarmDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE8A864),
    onPrimary = Color(0xFF28190A),
    primaryContainer = Color(0xFF4A3118),
    onPrimaryContainer = Color(0xFFFFDFC0),
    secondary = Color(0xFF9AC4A6),
    onSecondary = Color(0xFF122619),
    background = Color(0xFF171411),
    onBackground = Color(0xFFF3ECE4),
    surface = Color(0xFF211D19),
    onSurface = Color(0xFFF3ECE4),
    surfaceVariant = Color(0xFF2D2721),
    onSurfaceVariant = Color(0xFFCBBFB2),
    outline = Color(0xFF4D4339)
)

@Composable
fun PaperShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WarmDarkColorScheme,
        content = content
    )
}
