package com.calcar.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colores = darkColorScheme(
    primary = Color(0xFF9D86FF),
    onPrimary = Color(0xFF1B1530),
    secondary = Color(0xFFFFB84D),
    surface = Color(0xFF1B1530),
    onSurface = Color(0xFFF1ECFF),
    surfaceVariant = Color(0xFF2D2548),
    onSurfaceVariant = Color(0xFFCFC6EE),
)

@Composable
fun CalcarTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colores, content = content)
}
