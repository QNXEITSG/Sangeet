package com.anmol.echofy.shared.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Shared Roadmap 2.5 motion tokens and global Reduce-Motion handler.
 */
object WinterMotion {
    const val MICRO_MS = 120
    const val STANDARD_MS = 300
    const val EMPHASIZED_MS = 500

    val StandardEasing: Easing = FastOutSlowInEasing
    val EmphasizedEasing: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    fun <T> standardSpec(reduceMotion: Boolean) =
        tween<T>(durationMillis = if (reduceMotion) 0 else STANDARD_MS, easing = StandardEasing)

    fun <T> microSpec(reduceMotion: Boolean) =
        tween<T>(durationMillis = if (reduceMotion) 0 else MICRO_MS, easing = StandardEasing)

    fun <T> emphasizedSpec(reduceMotion: Boolean) =
        tween<T>(durationMillis = if (reduceMotion) 0 else EMPHASIZED_MS, easing = EmphasizedEasing)

    fun isSystemReduceMotionEnabled(context: Context): Boolean = runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale == 0f
    }.getOrDefault(false)
}

val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * Provides global reduce-motion state (combining OS animator scale, battery saver, and user toggle)
 * to all Winter UI primitives (`CrystalButton`, `SnowLayer`, `LyricsView`, `NowPlayingSheet`).
 *
 * // TODO(integrate): Wrap AppShell root in ProvideReduceMotion using OS + PowerManager + Settings observers.
 */
@Composable
fun ProvideReduceMotion(
    reduceMotion: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalReduceMotion provides reduceMotion, content = content)
}
