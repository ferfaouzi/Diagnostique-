package com.autoexpert.diagnostic.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.autoexpert.diagnostic.core.ThemeMode

object Palette {
    val Anthracite = Color(0xFF262B33)
    val AnthraciteDark = Color(0xFF15181D)
    val Blue = Color(0xFF2F6FB2)
    val BlueLight = Color(0xFF5B9BE0)
    val Ok = Color(0xFF2E8B57)
    val Warn = Color(0xFFE09A1B)
    val Danger = Color(0xFFC62828)
}

private val Light = lightColorScheme(
    primary = Color(0xFF1E5A9C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F5),
    onPrimaryContainer = Color(0xFF0B2A4A),
    secondary = Palette.Anthracite,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3E6EA),
    onSecondaryContainer = Palette.Anthracite,
    background = Color(0xFFF4F6F8),
    onBackground = Palette.Anthracite,
    surface = Color.White,
    onSurface = Palette.Anthracite,
    surfaceVariant = Color(0xFFE8EBEF),
    onSurfaceVariant = Color(0xFF4A515C),
    error = Palette.Danger,
    outline = Color(0xFFB7BEC8),
)

private val Dark = darkColorScheme(
    primary = Palette.BlueLight,
    onPrimary = Color(0xFF06213D),
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = Color(0xFFD6E4F5),
    secondary = Color(0xFFB9C1CC),
    onSecondary = Palette.AnthraciteDark,
    secondaryContainer = Color(0xFF2E343D),
    onSecondaryContainer = Color(0xFFE3E6EA),
    background = Palette.AnthraciteDark,
    onBackground = Color(0xFFE6E9ED),
    surface = Color(0xFF1E232A),
    onSurface = Color(0xFFE6E9ED),
    surfaceVariant = Color(0xFF2A3038),
    onSurfaceVariant = Color(0xFFB9C1CC),
    error = Color(0xFFEF5350),
    outline = Color(0xFF4A515C),
)

@Composable
fun AutoExpertTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Typography(), content = content)
}
