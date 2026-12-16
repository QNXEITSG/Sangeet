package com.anmol.echofy.features.lyrics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.echofy.shared.theme.WinterTokens
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * Spotify-style animated LyricsView:
 * - Current line bold white + slight scale; past ~40% alpha; upcoming ~55% fading with distance
 * - Tap synced line to seek; manual scroll pauses auto-follow with "Sync" pill
 * - Top/bottom fade masks; respects reduceMotion
 */
@Composable
fun LyricsView(
    state: LyricsUiState,
    reduceMotion: Boolean,
    onLineTapSeekMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var autoFollowPaused by remember { mutableStateOf(false) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            autoFollowPaused = true
        } else if (autoFollowPaused) {
            delay(3_500L)
            autoFollowPaused = false
        }
    }

    LaunchedEffect(state.activeLineIndex, autoFollowPaused) {
        val idx = state.activeLineIndex
        if (!autoFollowPaused && idx >= 0 && state.lyrics.kind == LyricsKind.SYNCED) {
            if (reduceMotion) {
                listState.scrollToItem(idx)
            } else {
                listState.animateScrollToItem(idx)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.isLoading -> {
                CircularProgressIndicator(
                    color = WinterTokens.Colors.IceHighlight,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            state.lyrics.kind == LyricsKind.NONE -> {
                Text(
                    text = state.notice ?: "Lyrics not available",
                    style = WinterTokens.Typography.Label,
                    color = WinterTokens.Colors.TextSecondary,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 48.dp, horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(state.lyrics.lines) { index, line ->
                        val isSynced = state.lyrics.kind == LyricsKind.SYNCED
                        val isCurrent = isSynced && index == state.activeLineIndex
                        val targetAlpha = when {
                            !isSynced -> 0.85f
                            isCurrent -> 1.0f
                            index < state.activeLineIndex -> 0.40f
                            else -> (0.55f - (abs(index - state.activeLineIndex) * 0.06f)).coerceAtLeast(0.25f)
                        }
                        val alpha by animateFloatAsState(
                            targetValue = targetAlpha,
                            animationSpec = tween(if (reduceMotion) 0 else 300),
                            label = "lyricAlpha",
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isCurrent && !reduceMotion) 1.04f else 1.0f,
                            animationSpec = tween(if (reduceMotion) 0 else 300),
                            label = "lyricScale",
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .scale(scale)
                                .alpha(alpha)
                                .clickable(enabled = isSynced) { onLineTapSeekMs(line.startMs) },
                        ) {
                            Text(
                                text = line.text.ifEmpty { "• • •" },
                                color = Color.White,
                                fontSize = if (isCurrent) 22.sp else 19.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 28.sp,
                            )
                        }
                    }

                    item {
                        Text(
                            text = "Source: ${state.lyrics.source}",
                            style = WinterTokens.Typography.Caption,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }

                // Top & bottom fade masks
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(WinterTokens.Colors.BgTop.copy(alpha = 0.85f), Color.Transparent),
                            ),
                        )
                        .padding(vertical = 14.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, WinterTokens.Colors.BgBottom.copy(alpha = 0.85f)),
                            ),
                        )
                        .padding(vertical = 14.dp),
                )

                if (autoFollowPaused && state.lyrics.kind == LyricsKind.SYNCED) {
                    Button(
                        onClick = { autoFollowPaused = false },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp),
                    ) {
                        Text("Sync")
                    }
                }
            }
        }
    }
}
