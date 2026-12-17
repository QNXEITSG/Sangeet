package com.anmol.sangeet.web.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.browser.window

val LocalSangeet2026Tokens = staticCompositionLocalOf<Sangeet2026Tokens> {
    Sangeet2026Tokens(
        colors = Sangeet2026LightColors,
        typography = createSangeet2026Typography(androidx.compose.ui.text.font.FontFamily.SansSerif),
    )
}

/**
 * Local-only feature gate for the Sangeet 2026 foundation.
 *
 * Defaults to OFF for all normal users, production builds, and existing installations.
 * Enabled only in-memory when `?v2026=1` (or `?styleguide=1`) is explicitly supplied
 * in the URL query string. Never persisted and never inferred from OAuth/user state.
 */
data class Sangeet2026GateState(
    val v2026Enabled: Boolean,
    val styleGuideRequested: Boolean,
)

fun readSangeet2026GateFromUrl(): Sangeet2026GateState {
    val search = window.location.search.removePrefix("?")
    if (search.isBlank()) return Sangeet2026GateState(v2026Enabled = false, styleGuideRequested = false)
    val params = search.split("&").mapNotNull { pair ->
        val idx = pair.indexOf('=')
        if (idx > 0) pair.substring(0, idx) to pair.substring(idx + 1) else null
    }.toMap()
    val styleGuide = params["styleguide"] == "1"
    val v2026 = params["v2026"] == "1" || styleGuide
    return Sangeet2026GateState(
        v2026Enabled = v2026,
        styleGuideRequested = styleGuide,
    )
}

fun detectPrefersReducedMotion(): Boolean = runCatching {
    window.matchMedia("(prefers-reduced-motion: reduce)").matches
}.getOrDefault(false)

@Composable
fun Sangeet2026ThemeProvider(
    v2026Enabled: Boolean,
    content: @Composable () -> Unit,
) {
    val fontState = rememberSangeet2026Fonts(enabled = v2026Enabled)
    val reducedMotion = remember { detectPrefersReducedMotion() }
    val tokens = remember(fontState, reducedMotion) {
        Sangeet2026Tokens(
            colors = Sangeet2026LightColors,
            typography = createSangeet2026Typography(
                fontFamily = fontState.latinFamily,
                devanagariFamily = fontState.devanagariFamily,
            ),
            motion = SangeetMotionTokens(reducedMotion = reducedMotion),
            fontsLoaded = fontState.loaded,
        )
    }

    CompositionLocalProvider(LocalSangeet2026Tokens provides tokens) {
        content()
    }
}
