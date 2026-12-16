package com.anmol.echofy.shared.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Roadmap 2.5 Winter Theme tokens measured at 390x844 logical viewport.
 * Complements [SangeetTokens] without altering Roadmap 1 screens until feature flags are enabled.
 *
 * // TODO(integrate): Bundle chosen OFL script + geometric sans + Noto Sans Devanagari fonts in res/font/.
 */
object WinterTokens {
    object Colors {
        val BgTop = Color(0xFF0A1418)
        val BgMid = Color(0xFF101E24)
        val BgBottom = Color(0xFF0B1216)

        val GlassFill = Color.White.copy(alpha = 0.10f)
        val GlassFillMuted = Color.White.copy(alpha = 0.06f)
        val GlassBorderStart = Color.White.copy(alpha = 0.40f)
        val GlassBorderEnd = Color.White.copy(alpha = 0.05f)

        val IceHighlight = Color(0xFFDDF8FF)
        val IceGlow = Color(0xFF7CE8FF).copy(alpha = 0.30f)
        val FrostTint = Color(0xFFE6FAFF)

        val AmberStart = Color(0xFFFFB300)
        val AmberEnd = Color(0xFFFF6F00)

        val TextPrimary = Color(0xFFF8FAFC)
        val TextSecondary = Color(0xFFA8B8C0)
        val TextMuted = Color(0xFF6B7C85)
        val UnreadDot = Color(0xFFFF3B30)

        val BackgroundBrush = Brush.verticalGradient(listOf(BgTop, BgMid, BgBottom))
        val AmberGradientBrush = Brush.horizontalGradient(listOf(AmberStart, AmberEnd))
    }

    object Spacing {
        val Xxs: Dp = 4.dp
        val Xs: Dp = 8.dp
        val Sm: Dp = 12.dp
        val Md: Dp = 16.dp
        val Gutter: Dp = 20.dp
        val Lg: Dp = 24.dp
        val Xl: Dp = 32.dp
    }

    object Radius {
        val RecentCard: Dp = 20.dp
        val HeroCard: Dp = 24.dp
        val SheetPill: Dp = 28.dp
        val Pill: Dp = 999.dp
    }

    object Sizes {
        val Avatar: Dp = 42.dp
        val MinTouchTarget: Dp = 48.dp
        val ChipHeight: Dp = 36.dp
        val MiniPlayerHeight: Dp = 68.dp
        val BottomNavHeight: Dp = 64.dp
        val HeroCardWidth: Dp = 220.dp
        val HeroCardHeight: Dp = 280.dp
        val RecentCardWidth: Dp = 140.dp
        val RecentCardHeight: Dp = 168.dp
        val CrystalPrimary: Dp = 68.dp
        val CrystalTransport: Dp = 48.dp
        val CrystalSmall: Dp = 38.dp
    }

    object Typography {
        // TODO(integrate): Replace Cursive/SansSerif placeholders with bundled OFL font families.
        val ScriptFamily: FontFamily = FontFamily.Cursive
        val SansFamily: FontFamily = FontFamily.SansSerif

        val GreetingScript = TextStyle(
            fontFamily = ScriptFamily,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            color = Colors.TextPrimary,
        )
        val CardTitleScript = TextStyle(
            fontFamily = ScriptFamily,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold,
            color = Colors.TextPrimary,
        )
        val SectionSmallCaps = TextStyle(
            fontFamily = SansFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.SemiBold,
            color = Colors.TextSecondary,
        )
        val Label = TextStyle(
            fontFamily = SansFamily,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium,
            color = Colors.TextPrimary,
        )
        val Caption = TextStyle(
            fontFamily = SansFamily,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Normal,
            color = Colors.TextSecondary,
        )
    }
}
