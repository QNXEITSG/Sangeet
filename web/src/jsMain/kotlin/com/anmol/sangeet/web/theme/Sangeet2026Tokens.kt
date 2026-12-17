package com.anmol.sangeet.web.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Sangeet 2026 semantic design tokens (light-pastel foundation).
 *
 * Colour sampling note:
 * Primary coral accent (#F87670) and pastel surface/chip values were sampled from
 * the supplied `ref_pastel_full.jpg` Home/Profile reference (coral Profile header,
 * soft white canvas, #F7F7F7 search pill, #FCE8E8 pink chip, #EEEAFB lavender chip,
 * and deep navy #16203B typography).
 */
@Immutable
data class SangeetColorTokens(
    val brand: Color,
    val onBrand: Color,
    val brandAccessible: Color,
    val onBrandAccessible: Color,
    val background: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val surfaceElevated: Color,
    val chipPink: Color,
    val chipLavender: Color,
    val chipMint: Color,
    val chipPeach: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val outline: Color,
    val outlineStrong: Color,
    val success: Color,
    val onSuccess: Color,
    val warning: Color,
    val onWarning: Color,
    val error: Color,
    val onError: Color,
    val selectedContainer: Color,
    val selectedContent: Color,
    val unselectedContainer: Color,
    val unselectedContent: Color,
)

@Immutable
data class SangeetTypographyTokens(
    val display: TextStyle,
    val headline: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val devanagariFamily: FontFamily = FontFamily.SansSerif,
)

@Immutable
data class SangeetSpacingTokens(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

@Immutable
data class SangeetShapeTokens(
    val controlSmall: Dp = 8.dp,
    val chip: Dp = 999.dp,
    val card: Dp = 20.dp,
    val cardHero: Dp = 24.dp,
    val sheet: Dp = 28.dp,
    val pill: Dp = 999.dp,
)

@Immutable
data class SangeetElevationTokens(
    val none: Dp = 0.dp,
    val subtle: Dp = 1.dp,
    val card: Dp = 2.dp,
    val floating: Dp = 6.dp,
    val sheet: Dp = 8.dp,
)

@Immutable
data class SangeetMotionTokens(
    val shortMs: Int = 150,
    val standardMs: Int = 250,
    val longMs: Int = 400,
    val standardEasingLabel: String = "FastOutSlowIn (0.4, 0.0, 0.2, 1.0)",
    val emphasizedEasingLabel: String = "EaseInOutCubic (0.65, 0.0, 0.35, 1.0)",
    val reducedMotion: Boolean = false,
) {
    fun effectiveDurationMs(rawMs: Int): Int = if (reducedMotion) 0 else rawMs
}

@Immutable
data class SangeetDockTokens(
    val miniPlayerHeight: Dp = 64.dp,
    val navPillHeight: Dp = 64.dp,
    val dockGap: Dp = 10.dp,
    val dockHorizontalMargin: Dp = 16.dp,
)

@Immutable
data class Sangeet2026Tokens(
    val colors: SangeetColorTokens,
    val typography: SangeetTypographyTokens,
    val spacing: SangeetSpacingTokens = SangeetSpacingTokens(),
    val shapes: SangeetShapeTokens = SangeetShapeTokens(),
    val elevation: SangeetElevationTokens = SangeetElevationTokens(),
    val motion: SangeetMotionTokens = SangeetMotionTokens(),
    val dock: SangeetDockTokens = SangeetDockTokens(),
    val fontsLoaded: Boolean = false,
)

val Sangeet2026LightColors = SangeetColorTokens(
    brand = Color(0xFFF87670),
    onBrand = Color(0xFF16203B),
    brandAccessible = Color(0xFFC83E3B),
    onBrandAccessible = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFF7F7F7),
    surfaceElevated = Color(0xFFFDFDFD),
    chipPink = Color(0xFFFCE8E8),
    chipLavender = Color(0xFFEEEAFB),
    chipMint = Color(0xFFE6F4EC),
    chipPeach = Color(0xFFFDE6D8),
    textPrimary = Color(0xFF16203B),
    textSecondary = Color(0xFF5E687D),
    textDisabled = Color(0xFF6B758A),
    outline = Color(0xFFE5E7EB),
    outlineStrong = Color(0xFFCBD5E1),
    success = Color(0xFF15803D),
    onSuccess = Color(0xFFFFFFFF),
    warning = Color(0xFFB45309),
    onWarning = Color(0xFFFFFFFF),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    selectedContainer = Color(0xFFFCE8E8),
    selectedContent = Color(0xFF16203B),
    unselectedContainer = Color(0xFFF7F7F7),
    unselectedContent = Color(0xFF5E687D),
)

fun createSangeet2026Typography(
    fontFamily: FontFamily,
    devanagariFamily: FontFamily = FontFamily.SansSerif,
): SangeetTypographyTokens = SangeetTypographyTokens(
    display = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.2).sp,
    ),
    headline = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
    ),
    title = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    body = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    label = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    caption = TextStyle(
        fontFamily = fontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
    devanagariFamily = devanagariFamily,
)

private fun srgbChannelToLinear(c: Float): Double {
    val d = c.toDouble()
    return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
}

fun relativeLuminance(color: Color): Double =
    0.2126 * srgbChannelToLinear(color.red) +
        0.7152 * srgbChannelToLinear(color.green) +
        0.0722 * srgbChannelToLinear(color.blue)

fun wcagContrastRatio(foreground: Color, background: Color): Double {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

fun Color.toHexString(): String {
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return "#" + listOf(r, g, b).joinToString("") { it.toString(16).uppercase().padStart(2, '0') }
}
