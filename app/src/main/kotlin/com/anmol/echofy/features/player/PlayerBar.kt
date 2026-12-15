package com.anmol.echofy.features.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow

data class PlayerBarActions(
    val onTogglePlayPause: () -> Unit,
    val onPrevious: () -> Unit,
    val onNext: () -> Unit,
    val onSeek: (Long) -> Unit,
    val onSeekRelative: (Long) -> Unit,
    val onVolumeChange: (Float) -> Unit,
    val onToggleMute: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onExpandNowPlaying: () -> Unit,
    val onRetry: () -> Unit,
)

/**
 * Persistent bottom PlayerBar driven by selector-based [StateFlow] slices.
 * States:
 * - IDLE / no track: hidden
 * - LOADING / BUFFERING: spinner on play button
 * - ERROR: inline message + Retry button
 *
 * Keyboard shortcuts: Space (play/pause), Left/Right (±5s seek), M (mute).
 *
 * // TODO(integrate): Replace cover placeholder with Phase 3 SafeImage and wire into AppShell playerBar slot.
 */
@Composable
fun PlayerBar(
    snapshotState: StateFlow<PlayerUiSnapshot>,
    actions: PlayerBarActions,
    isDesktop: Boolean,
    modifier: Modifier = Modifier,
) {
    val meta by remember(snapshotState) {
        PlayerSelectors.selectMeta(snapshotState)
    }.collectAsState(initial = TrackMetaSlice())

    val controls by remember(snapshotState) {
        PlayerSelectors.selectControls(snapshotState)
    }.collectAsState(initial = PlaybackControlSlice())

    val volume by remember(snapshotState) {
        PlayerSelectors.selectVolume(snapshotState)
    }.collectAsState(initial = VolumeSlice())

    if (meta.trackId == null && controls.status == PlayerUiStatus.IDLE) {
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
            .background(Color(0xFF181818))
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Spacebar -> {
                        actions.onTogglePlayPause()
                        true
                    }
                    Key.DirectionLeft -> {
                        actions.onSeekRelative(-5_000L)
                        true
                    }
                    Key.DirectionRight -> {
                        actions.onSeekRelative(5_000L)
                        true
                    }
                    Key.M -> {
                        actions.onToggleMute()
                        true
                    }
                    else -> false
                }
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (controls.status == PlayerUiStatus.ERROR && controls.errorMessage != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF3B1D1D), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = controls.errorMessage.orEmpty(),
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = actions.onRetry) {
                    Text("Retry", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Track Info (tapping opens NowPlaying)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = actions.onExpandNowPlaying)
                    .semantics { contentDescription = "Open Now Playing for ${meta.title}" },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF282828)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meta.title.ifBlank { "Loading..." },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = meta.subtitle,
                        color = Color(0xFFB3B3B3),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Transport Controls
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = actions.onPrevious,
                    modifier = Modifier.semantics { contentDescription = "Previous track" },
                ) {
                    Text("⏮", color = Color.White, fontSize = 16.sp)
                }

                IconButton(
                    onClick = actions.onTogglePlayPause,
                    modifier = Modifier.semantics {
                        contentDescription = if (controls.isPlaying) "Pause" else "Play"
                    },
                ) {
                    if (controls.isLoadingOrBuffering) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color(0xFF1DB954),
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Text(
                            text = if (controls.isPlaying) "⏸" else "▶",
                            color = Color.White,
                            fontSize = 18.sp,
                        )
                    }
                }

                IconButton(
                    onClick = actions.onNext,
                    modifier = Modifier.semantics { contentDescription = "Next track" },
                ) {
                    Text("⏭", color = Color.White, fontSize = 16.sp)
                }
            }

            if (isDesktop) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = actions.onToggleMute,
                        modifier = Modifier.semantics { contentDescription = if (volume.muted) "Unmute" else "Mute" },
                    ) {
                        Text(if (volume.muted) "🔇" else "🔊", fontSize = 14.sp)
                    }
                    Slider(
                        value = if (volume.muted) 0f else volume.volume,
                        onValueChange = actions.onVolumeChange,
                        modifier = Modifier
                            .width(96.dp)
                            .semantics { contentDescription = "Volume slider" },
                    )
                }
            }

            IconButton(
                onClick = actions.onOpenQueue,
                modifier = Modifier.semantics { contentDescription = "Open Queue" },
            ) {
                Text("☰", color = Color.White, fontSize = 16.sp)
            }
        }

        SeekBar(
            snapshotState = snapshotState,
            onSeek = actions.onSeek,
            showTimestamps = isDesktop,
        )
    }
}
