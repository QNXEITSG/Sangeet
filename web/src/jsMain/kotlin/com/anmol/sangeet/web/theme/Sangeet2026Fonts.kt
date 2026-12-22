package com.anmol.sangeet.web.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import kotlinx.browser.window
import kotlinx.coroutines.await
import org.khronos.webgl.Int8Array

private suspend fun fetchLocalFontBytes(path: String): ByteArray? = runCatching {
    val resp = window.fetch(path).await()
    if (!resp.ok) return@runCatching null
    val buf = resp.arrayBuffer().await()
    val int8 = Int8Array(buf)
    ByteArray(int8.length) { idx -> int8.asDynamic()[idx] as Byte }
}.getOrNull()

data class Sangeet2026FontLoadState(
    val latinFamily: FontFamily = FontFamily.SansSerif,
    val devanagariFamily: FontFamily = FontFamily.SansSerif,
    val loaded: Boolean = false,
)

/**
 * Loads locally bundled OFL font files from `web/src/jsMain/resources/fonts/`
 * (no remote font fetching) and builds separate Compose [FontFamily] instances
 * for Quicksand (weights 500/600/700) and Noto Sans Devanagari (weights 400-700),
 * because Skiko selects a single typeface per weight within one FontFamily.
 */
@Composable
fun rememberSangeet2026Fonts(enabled: Boolean): Sangeet2026FontLoadState {
    var state by remember { mutableStateOf(Sangeet2026FontLoadState()) }

    LaunchedEffect(enabled) {
        if (!enabled || state.loaded) return@LaunchedEffect
        val quicksandBytes = fetchLocalFontBytes("/fonts/Quicksand-Variable.ttf")
        val devanagariBytes = fetchLocalFontBytes("/fonts/NotoSansDevanagari-Variable.ttf")

        val latinFonts = if (quicksandBytes != null) {
            listOf(
                SkikoFont("Quicksand-Medium", quicksandBytes, FontWeight.Medium),
                SkikoFont("Quicksand-SemiBold", quicksandBytes, FontWeight.SemiBold),
                SkikoFont("Quicksand-Bold", quicksandBytes, FontWeight.Bold),
            )
        } else emptyList()

        val devanagariFonts = if (devanagariBytes != null) {
            listOf(
                SkikoFont("NotoSansDevanagari-Regular", devanagariBytes, FontWeight.Normal),
                SkikoFont("NotoSansDevanagari-Medium", devanagariBytes, FontWeight.Medium),
                SkikoFont("NotoSansDevanagari-SemiBold", devanagariBytes, FontWeight.SemiBold),
                SkikoFont("NotoSansDevanagari-Bold", devanagariBytes, FontWeight.Bold),
            )
        } else emptyList()

        if (latinFonts.isNotEmpty() || devanagariFonts.isNotEmpty()) {
            state = Sangeet2026FontLoadState(
                latinFamily = if (latinFonts.isNotEmpty()) FontFamily(latinFonts) else FontFamily.SansSerif,
                devanagariFamily = if (devanagariFonts.isNotEmpty()) FontFamily(devanagariFonts) else FontFamily.SansSerif,
                loaded = true,
            )
        }
    }

    return state
}
