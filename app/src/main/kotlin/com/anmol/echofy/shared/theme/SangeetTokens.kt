package com.anmol.echofy.shared.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single source of truth for Sangeet visual design tokens
 * (colors, spacing, radii, elevation, typography scale, and responsive breakpoints).
 *
 * // TODO(integrate): Map into MaterialTheme colorScheme/typography in ui/theme/Theme.kt.
 */
object SangeetTokens {
    object Colors {
        val Background = Color(0xFF121212)
        val Surface = Color(0xFF181818)
        val SurfaceElevated = Color(0xFF242424)
        val SurfaceHighlight = Color(0xFF2A2A2A)
        val BorderSubtle = Color(0xFF2E2E2E)

        val TextPrimary = Color(0xFFFFFFFF)
        val TextSecondary = Color(0xFFB3B3B3)
        val TextMuted = Color(0xFF727272)

        val AccentPrimary = Color(0xFF1DB954)
        val Error = Color(0xFFEF4444)
        val Warning = Color(0xFFF59E0B)
        val SkeletonBase = Color(0xFF282828)
    }

    object Spacing {
        val Xxs: Dp = 4.dp
        val Xs: Dp = 8.dp
        val Sm: Dp = 12.dp
        val Md: Dp = 16.dp
        val Lg: Dp = 24.dp
        val Xl: Dp = 32.dp
    }

    object Radius {
        val Sm: Dp = 4.dp
        val Md: Dp = 8.dp
        val Lg: Dp = 12.dp
        val Pill: Dp = 999.dp
    }

    object Elevation {
        val None: Dp = 0.dp
        val Card: Dp = 2.dp
        val PlayerBar: Dp = 8.dp
        val Overlay: Dp = 16.dp
    }

    object Breakpoints {
        val CompactMaxWidth: Dp = 600.dp
        val ExpandedMinWidth: Dp = 1024.dp
        val SidebarWidth: Dp = 220.dp
        val PlayerBarHeight: Dp = 72.dp
        val TopBarHeight: Dp = 64.dp
    }

    object Typography {
        val DisplayTitle = TextStyle(
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            color = Colors.TextPrimary,
        )
        val SectionTitle = TextStyle(
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = Colors.TextPrimary,
        )
        val CardTitle = TextStyle(
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = Colors.TextPrimary,
        )
        val CardSubtitle = TextStyle(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Normal,
            color = Colors.TextSecondary,
        )
        val Caption = TextStyle(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = Colors.TextMuted,
        )
    }
}
