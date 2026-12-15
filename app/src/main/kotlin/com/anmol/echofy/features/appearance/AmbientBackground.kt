package com.anmol.echofy.features.appearance

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.anmol.echofy.services.theme.PaletteService
import com.anmol.echofy.services.theme.ThemedTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AmbientAnimationMode { ON, OFF, AUTO }

data class ThemeUiState(
    val dynamicColorsEnabled: Boolean = true,
    val ambientMode: AmbientAnimationMode = AmbientAnimationMode.AUTO,
    val intensity: Float = 0.7f,
    val tokens: ThemedTokens = PaletteService.DEFAULT_DARK,
    val transitionDurationMs: Int = 500,
    val isAppInBackground: Boolean = false,
    val isBatterySaverOn: Boolean = false,
    val isReduceMotionOn: Boolean = false,
    val isNowPlayingVisible: Boolean = false,
) {
    val shouldAnimateAmbient: Boolean
        get() = ambientMode != AmbientAnimationMode.OFF &&
            !isAppInBackground &&
            !isBatterySaverOn &&
            !isReduceMotionOn &&
            isNowPlayingVisible
}

/**
 * State holder for dynamic album-art theming and ambient loop lifecycle guards.
 *
 * // TODO(integrate): Bind to PlayerStore track changes, crossfade duration, and OS battery/motion observers.
 */
class ThemeStore(
    private val paletteService: PaletteService = PaletteService(),
) {
    private val _state = MutableStateFlow(ThemeUiState())
    val state: StateFlow<ThemeUiState> = _state.asStateFlow()

    suspend fun onTrackChanged(
        coverUrl: String?,
        fallbackTitle: String,
        isDarkMode: Boolean = true,
        activeCrossfadeMs: Long? = null,
    ) {
        if (!_state.value.dynamicColorsEnabled) {
            _state.update { it.copy(tokens = PaletteService.DEFAULT_DARK) }
            return
        }
        val duration = (activeCrossfadeMs?.toInt() ?: 500).coerceIn(400, 12_000)
        val tokens = paletteService.resolveTokens(coverUrl, fallbackTitle, isDarkMode)
        _state.update { it.copy(tokens = tokens, transitionDurationMs = duration) }
    }

    fun onVisibilityChanged(nowPlayingVisible: Boolean) {
        _state.update { it.copy(isNowPlayingVisible = nowPlayingVisible) }
    }

    fun onAppBackgroundChanged(inBackground: Boolean) {
        _state.update { it.copy(isAppInBackground = inBackground) }
    }

    fun onPowerOrMotionChanged(batterySaver: Boolean, reduceMotion: Boolean) {
        _state.update { it.copy(isBatterySaverOn = batterySaver, isReduceMotionOn = reduceMotion) }
    }
}

/**
 * Seamless drifting gradient background from album-art palette.
 * Automatically pauses when hidden, backgrounded, in battery saver, or reduce-motion mode.
 */
@Composable
fun AmbientBackground(
    state: ThemeUiState,
    modifier: Modifier = Modifier,
) {
    val startColor by animateColorAsState(
        targetValue = Color(state.tokens.bgGradientStartArgb),
        animationSpec = tween(durationMillis = state.transitionDurationMs),
        label = "ambientStart",
    )
    val endColor by animateColorAsState(
        targetValue = Color(state.tokens.bgGradientEndArgb),
        animationSpec = tween(durationMillis = state.transitionDurationMs),
        label = "ambientEnd",
    )
    val accentColor by animateColorAsState(
        targetValue = Color(state.tokens.accentArgb).copy(alpha = 0.25f * state.intensity),
        animationSpec = tween(durationMillis = state.transitionDurationMs),
        label = "ambientAccent",
    )

    val phase = if (state.shouldAnimateAmbient) {
        val transition = rememberInfiniteTransition(label = "ambientLoop")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ambientPhase",
        )
        p
    } else {
        0f
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = Brush.verticalGradient(listOf(startColor, endColor)))
            if (state.shouldAnimateAmbient) {
                val cx = size.width * (0.5f + 0.25f * cos(phase))
                val cy = size.height * (0.35f + 0.20f * sin(phase))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor, Color.Transparent),
                        center = Offset(cx, cy),
                        radius = size.minDimension * 0.75f,
                    ),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.75f,
                )
            }
        }
    }
}
