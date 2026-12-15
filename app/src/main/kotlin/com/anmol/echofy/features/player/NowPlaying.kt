package com.anmol.echofy.features.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow

/**
 * Full-screen (compact < 600dp) or side-panel (desktop >= 600dp) NowPlaying view.
 *
 * // TODO(integrate):
 * // 1. Replace cover placeholder with Phase 3 SafeImage(url = meta.coverUrl, title = meta.title).
 * // 2. Wire LyricsScreen into the lyrics slot.
 * // 3. Wire Jam entry point to Together/Jam sheet.
 */
@Composable
fun NowPlaying(
    snapshotState: StateFlow<PlayerUiSnapshot>,
    queueItems: List<QueueItemUi>,
    currentQueueIndex: Int,
    shuffleEnabled: Boolean,
    repeatMode: RepeatUiMode,
    actions: PlayerBarActions,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onRemoveQueueAt: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onPlayNextInQueue: (Int) -> Unit,
    onOpenJam: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    lyricsSlot: @Composable () -> Unit = {
        Text("Lyrics (coming soon)", color = Color(0xFF727272), fontSize = 13.sp)
    },
) {
    val meta by remember(snapshotState) {
        PlayerSelectors.selectMeta(snapshotState)
    }.collectAsState(initial = TrackMetaSlice())

    val controls by remember(snapshotState) {
        PlayerSelectors.selectControls(snapshotState)
    }.collectAsState(initial = PlaybackControlSlice())

    var showQueue by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .padding(16.dp),
    ) {
        val isCompact = maxWidth < 600.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onClose) {
                    Text("Close", color = Color(0xFFB3B3B3))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onOpenJam) {
                        Text("Jam", color = Color(0xFF1DB954))
                    }
                    TextButton(onClick = { showQueue = !showQueue }) {
                        Text(if (showQueue) "Player" else "Queue", color = Color.White)
                    }
                }
            }

            if (isCompact && showQueue) {
                QueueView(
                    items = queueItems,
                    currentIndex = currentQueueIndex,
                    onSelectIndex = onSelectQueueIndex,
                    onRemoveAt = onRemoveQueueAt,
                    onMove = onMoveQueueItem,
                    onPlayNext = onPlayNextInQueue,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Large Cover Slot
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (isCompact) 0.85f else 0.7f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF282828)),
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = meta.title.ifBlank { "No track selected" },
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = meta.subtitle,
                                color = Color(0xFFB3B3B3),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        SeekBar(
                            snapshotState = snapshotState,
                            onSeek = actions.onSeek,
                            showTimestamps = true,
                        )

                        // Transport + Shuffle + Repeat
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = onToggleShuffle,
                                modifier = Modifier.semantics { contentDescription = "Toggle shuffle" },
                            ) {
                                Text(
                                    text = "🔀",
                                    color = if (shuffleEnabled) Color(0xFF1DB954) else Color(0xFFB3B3B3),
                                )
                            }
                            IconButton(
                                onClick = actions.onPrevious,
                                modifier = Modifier.semantics { contentDescription = "Previous track" },
                            ) {
                                Text("⏮", color = Color.White, fontSize = 22.sp)
                            }
                            IconButton(
                                onClick = actions.onTogglePlayPause,
                                modifier = Modifier
                                    .size(56.dp)
                                    .semantics { contentDescription = if (controls.isPlaying) "Pause" else "Play" },
                            ) {
                                if (controls.isLoadingOrBuffering) {
                                    CircularProgressIndicator(
                                        color = Color(0xFF1DB954),
                                        modifier = Modifier.size(28.dp),
                                    )
                                } else {
                                    Text(
                                        text = if (controls.isPlaying) "⏸" else "▶",
                                        color = Color.White,
                                        fontSize = 26.sp,
                                    )
                                }
                            }
                            IconButton(
                                onClick = actions.onNext,
                                modifier = Modifier.semantics { contentDescription = "Next track" },
                            ) {
                                Text("⏭", color = Color.White, fontSize = 22.sp)
                            }
                            IconButton(
                                onClick = onCycleRepeat,
                                modifier = Modifier.semantics { contentDescription = "Cycle repeat mode" },
                            ) {
                                Text(
                                    text = if (repeatMode == RepeatUiMode.ONE) "🔂" else "🔁",
                                    color = if (repeatMode != RepeatUiMode.OFF) Color(0xFF1DB954) else Color(0xFFB3B3B3),
                                )
                            }
                        }

                        lyricsSlot()
                    }

                    if (!isCompact && showQueue) {
                        QueueView(
                            items = queueItems,
                            currentIndex = currentQueueIndex,
                            onSelectIndex = onSelectQueueIndex,
                            onRemoveAt = onRemoveQueueAt,
                            onMove = onMoveQueueItem,
                            onPlayNext = onPlayNextInQueue,
                            modifier = Modifier.width(320.dp).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}
