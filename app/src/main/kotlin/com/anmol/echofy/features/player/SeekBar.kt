package com.anmol.echofy.features.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Progress scrubber subscribing solely to [ProgressSlice] (~4 updates/sec)
 * with an underlying buffered-position track indicator.
 */
@Composable
fun SeekBar(
    progressFlow: Flow<ProgressSlice>,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showTimestamps: Boolean = true,
) {
    val progress by progressFlow.collectAsState(initial = ProgressSlice())
    SeekBarContent(
        progress = progress,
        onSeek = onSeek,
        modifier = modifier,
        showTimestamps = showTimestamps,
    )
}

@Composable
fun SeekBar(
    snapshotState: StateFlow<PlayerUiSnapshot>,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showTimestamps: Boolean = true,
) {
    val throttledFlow = remember(snapshotState) {
        PlayerSelectors.selectProgressThrottled(snapshotState)
    }
    SeekBar(
        progressFlow = throttledFlow,
        onSeek = onSeek,
        modifier = modifier,
        showTimestamps = showTimestamps,
    )
}

@Composable
private fun SeekBarContent(
    progress: ProgressSlice,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showTimestamps: Boolean = true,
) {
    val duration = progress.durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val playedFraction = if (isDragging) {
        dragFraction
    } else {
        (progress.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }
    val bufferedFraction = (progress.bufferedMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            // Buffered track underlay
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
            ) {
                drawRoundRect(
                    color = Color(0xFF3E3E3E),
                    size = size,
                    cornerRadius = CornerRadius(4f, 4f),
                )
                drawRoundRect(
                    color = Color(0xFF727272),
                    topLeft = Offset.Zero,
                    size = Size(width = size.width * bufferedFraction, height = size.height),
                    cornerRadius = CornerRadius(4f, 4f),
                )
            }

            Slider(
                value = playedFraction,
                onValueChange = { value ->
                    isDragging = true
                    dragFraction = value
                },
                onValueChangeFinished = {
                    val targetMs = (dragFraction * duration).toLong()
                    isDragging = false
                    onSeek(targetMs)
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color(0xFF1DB954),
                    inactiveTrackColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Playback position slider" },
            )
        }

        if (showTimestamps) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val displayMs = if (isDragging) (dragFraction * duration).toLong() else progress.positionMs
                Text(
                    text = formatTimeMs(displayMs),
                    color = Color(0xFFB3B3B3),
                    fontSize = 11.sp,
                )
                Text(
                    text = formatTimeMs(progress.durationMs),
                    color = Color(0xFFB3B3B3),
                    fontSize = 11.sp,
                )
            }
        }
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
