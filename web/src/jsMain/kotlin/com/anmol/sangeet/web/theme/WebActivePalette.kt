package com.anmol.sangeet.web.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

@Immutable
data class WebActivePalette(
    val isLight: Boolean,
    val bgBrush: Brush,
    val sidebarBg: Color,
    val bottomNavBg: Color,
    val accent: Color,
    val accentAccessible: Color,
    val onAccent: Color,
    val onAccentAccessible: Color,
    val accentBrush: Brush,
    val highlight: Color,
    val surfaceFill: Color,
    val surfaceMuted: Color,
    val borderStart: Color,
    val borderEnd: Color,
    val unreadDot: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val selectedNavBg: Color,
    val selectedNavText: Color,
    val chipSelectedBg: Brush,
    val chipSelectedBorder: Color,
    val chipSelectedText: Color,
    val chipUnselectedBg: Brush,
    val chipUnselectedText: Color,
    val playCircleBg: Color,
    val playCircleIcon: Color,
    val crystalStroke: Color,
    val waveformUnplayed: Color,
    val waveformPlayed: Color,
    val displayFontFamily: FontFamily,
    val devanagariFontFamily: FontFamily,
    val artFallbackGradient: (String) -> List<Color>,
    val artFallbackText: Color,
    val nowPlayingBgBrush: (String) -> Brush,
)

@Composable
fun rememberLightPastelPalette(tokens: Sangeet2026Tokens): WebActivePalette {
    val c = tokens.colors
    val t = tokens.typography
    return remember(tokens) {
        WebActivePalette(
            isLight = true,
            bgBrush = Brush.verticalGradient(listOf(c.background, c.surfaceSubtle, c.background)),
            sidebarBg = c.surfaceSubtle,
            bottomNavBg = c.surfaceElevated,
            accent = c.brand,
            accentAccessible = c.brandAccessible,
            onAccent = c.onBrand,
            onAccentAccessible = c.onBrandAccessible,
            accentBrush = Brush.horizontalGradient(listOf(c.brand, c.brand)),
            highlight = c.brandAccessible,
            surfaceFill = c.surface,
            surfaceMuted = c.surfaceSubtle,
            borderStart = c.outlineStrong,
            borderEnd = c.outline,
            unreadDot = c.error,
            textPrimary = c.textPrimary,
            textSecondary = c.textSecondary,
            selectedNavBg = c.selectedContainer,
            selectedNavText = c.selectedContent,
            chipSelectedBg = Brush.horizontalGradient(listOf(c.chipPink, c.chipPink)),
            chipSelectedBorder = c.brand,
            chipSelectedText = c.selectedContent,
            chipUnselectedBg = Brush.horizontalGradient(listOf(c.chipLavender, c.chipLavender)),
            chipUnselectedText = c.textPrimary,
            playCircleBg = c.brandAccessible,
            playCircleIcon = c.onBrandAccessible,
            crystalStroke = c.brandAccessible.copy(alpha = 0.42f),
            waveformUnplayed = c.outlineStrong,
            waveformPlayed = c.brand,
            displayFontFamily = t.display.fontFamily ?: FontFamily.SansSerif,
            devanagariFontFamily = t.devanagariFamily,
            artFallbackGradient = { listOf(c.chipPink, c.chipLavender) },
            artFallbackText = c.textPrimary,
            nowPlayingBgBrush = { Brush.verticalGradient(listOf(c.chipPink, c.chipLavender, c.background)) },
        )
    }
}

fun sangeet2026MaterialColorScheme(tokens: Sangeet2026Tokens): ColorScheme {
    val c = tokens.colors
    return lightColorScheme(
        primary = c.brandAccessible,
        onPrimary = c.onBrandAccessible,
        primaryContainer = c.selectedContainer,
        onPrimaryContainer = c.selectedContent,
        secondary = c.brand,
        onSecondary = c.onBrand,
        background = c.background,
        onBackground = c.textPrimary,
        surface = c.surface,
        onSurface = c.textPrimary,
        surfaceVariant = c.surfaceSubtle,
        onSurfaceVariant = c.textSecondary,
        outline = c.outline,
        error = c.error,
        onError = c.onError,
    )
}

@Composable
fun sangeet2026NavBarItemColors(tokens: Sangeet2026Tokens): NavigationBarItemColors {
    val c = tokens.colors
    return NavigationBarItemDefaults.colors(
        selectedIconColor = c.selectedContent,
        selectedTextColor = c.selectedContent,
        indicatorColor = c.selectedContainer,
        unselectedIconColor = c.textSecondary,
        unselectedTextColor = c.textSecondary,
    )
}
