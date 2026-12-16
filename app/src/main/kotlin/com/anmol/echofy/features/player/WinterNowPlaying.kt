package com.anmol.echofy.features.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.echofy.services.audio.PlaybackStatus
import com.anmol.echofy.services.audio.PlayerState
import com.anmol.echofy.services.audio.Track
import com.anmol.echofy.shared.theme.WinterTokens
import com.anmol.echofy.shared.ui.glass.CrystalButton
import com.anmol.echofy.shared.ui.glass.CrystalButtonSize
import com.anmol.echofy.shared.ui.glass.CrystalButtonVariant
import com.anmol.echofy.shared.ui.glass.GlassSurface
import com.anmol.echofy.shared.ui.glass.SnowLayer
import kotlin.math.abs
import kotlin.random.Random

enum class NowPlayingLayoutMode {
    /** State A: Large art, no lyrics (default when no lyrics exist). */
    ART_FOCUSED,
    /** State B: Medium art (180-220 dp) + 3-5 line lyrics viewport. */
    SPLIT_LYRICS,
    /** State C: Art collapsed to 48 dp beside title/artist; lyrics fill center. */
    LYRICS_FULL,
}

/**
 * Docked Winter glass MiniPlayer pill above bottom navigation.
 * Hidden when [playerState.track] is null.
 *
 * // TODO(integrate): Add SharedTransitionLayout sharedElement modifier on artwork between MiniPlayer and NowPlayingSheet.
 */
@Composable
fun WinterMiniPlayer(
    playerState: PlayerState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playerState.track ?: return
    val duration = (track.durationMs ?: 0L).coerceAtLeast(1L)
    val progress = (playerState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .height(WinterTokens.Sizes.MiniPlayerHeight)
            .clickable(onClick = onExpand),
        shape = RoundedCornerShape(WinterTokens.Radius.SheetPill),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // TODO(integrate): Replace with SafeImage(track.coverUrl) + FallbackArt
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(WinterTokens.Colors.AmberGradientBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(track.title.take(1).uppercase(), color = Color.Black, fontWeight = FontWeight.Bold)
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = WinterTokens.Typography.CardTitleScript.copy(fontSize = 16.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = track.artists.joinToString(", ").ifEmpty { "Unknown artist" },
                        style = WinterTokens.Typography.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                CrystalButton(
                    onClick = onTogglePlayPause,
                    contentDescription = if (playerState.status == PlaybackStatus.PLAYING) "Pause" else "Play",
                    size = CrystalButtonSize.SM,
                    variant = CrystalButtonVariant.PRIMARY,
                    isPlaying = playerState.status == PlaybackStatus.PLAYING,
                    trackSeed = track.id,
                ) {
                    Text(
                        text = if (playerState.status == PlaybackStatus.PLAYING) "❚❚" else "▶",
                        color = Color.White,
                        fontSize = 12.sp,
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = WinterTokens.Colors.AmberStart,
                trackColor = Color.White.copy(alpha = 0.15f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        }
    }
}

/**
 * Expanded full-screen NowPlayingSheet with 3 animated layout states (A/B/C),
 * frosted CrystalButton transport, WaveformScrubber, RatingStars, and Lyrics slot.
 */
@Composable
fun NowPlayingSheet(
    playerState: PlayerState,
    layoutMode: NowPlayingLayoutMode,
    isLiked: Boolean,
    rating: Int,
    shuffleEnabled: Boolean,
    reduceMotion: Boolean,
    accentColor: Color = WinterTokens.Colors.AmberStart,
    lyricsSlot: @Composable () -> Unit,
    onCollapse: () -> Unit,
    onCycleLayoutMode: () -> Unit,
    onToggleLike: () -> Unit,
    onRate: (Int) -> Unit,
    onSeekMs: (Long) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onRetryError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playerState.track ?: return
    val durationMs = (track.durationMs ?: 0L).coerceAtLeast(1L)

    val artSize by animateDpAsState(
        targetValue = when (layoutMode) {
            NowPlayingLayoutMode.ART_FOCUSED -> 280.dp
            NowPlayingLayoutMode.SPLIT_LYRICS -> 184.dp
            NowPlayingLayoutMode.LYRICS_FULL -> 48.dp
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "nowPlayingArtSize",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WinterTokens.Colors.BackgroundBrush),
    ) {
        // Ambient blurred layer behind glass controls + optional snow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.25f), Color.Transparent),
                    ),
                ),
        )
        SnowLayer(enabled = !reduceMotion, reduceMotion = reduceMotion, particleCount = 24)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = WinterTokens.Spacing.Gutter, vertical = WinterTokens.Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Sm),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCollapse) {
                    Text("⌄", color = Color.White, fontSize = 20.sp)
                }
                Text("PLAYING", style = WinterTokens.Typography.SectionSmallCaps)
                IconButton(onClick = onCycleLayoutMode) {
                    Text("☰", color = WinterTokens.Colors.IceHighlight, fontSize = 16.sp)
                }
            }

            // Adaptive Art + TrackInfo + Lyrics region
            AnimatedContent(
                targetState = layoutMode,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "nowPlayingLayout",
            ) { mode ->
                if (mode == NowPlayingLayoutMode.LYRICS_FULL) {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(artSize)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(WinterTokens.Colors.AmberGradientBrush),
                            )
                            TrackInfo(
                                track = track,
                                isLiked = isLiked,
                                rating = rating,
                                compact = true,
                                onToggleLike = onToggleLike,
                                onRate = onRate,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            lyricsSlot()
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(artSize)
                                .clip(RoundedCornerShape(WinterTokens.Radius.HeroCard))
                                .background(WinterTokens.Colors.GlassFill),
                            contentAlignment = Alignment.Center,
                        ) {
                            // TODO(integrate): SafeImage(track.coverUrl) with FallbackArt
                            Text(track.title.take(1).uppercase(), style = WinterTokens.Typography.GreetingScript)
                        }

                        TrackInfo(
                            track = track,
                            isLiked = isLiked,
                            rating = rating,
                            compact = false,
                            onToggleLike = onToggleLike,
                            onRate = onRate,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (mode == NowPlayingLayoutMode.SPLIT_LYRICS) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                lyricsSlot()
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            playerState.error?.let {
                Text(
                    text = "Playback error — Tap to retry",
                    color = WinterTokens.Colors.UnreadDot,
                    style = WinterTokens.Typography.Caption,
                    modifier = Modifier.clickable(onClick = onRetryError),
                )
            }

            // Fixed bottom scrubber + transport controls
            WaveformScrubber(
                trackId = track.id,
                positionMs = playerState.positionMs,
                durationMs = durationMs,
                accentColor = accentColor,
                onSeekMs = onSeekMs,
            )

            TransportControls(
                isPlaying = playerState.status == PlaybackStatus.PLAYING,
                isBuffering = playerState.status == PlaybackStatus.BUFFERING || playerState.status == PlaybackStatus.LOADING,
                shuffleEnabled = shuffleEnabled,
                reduceMotion = reduceMotion,
                trackSeed = track.id,
                accentTint = accentColor,
                onMinimize = onCollapse,
                onPrevious = onPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onNext = onNext,
                onToggleShuffle = onToggleShuffle,
            )
        }
    }
}

@Composable
fun TrackInfo(
    track: Track,
    isLiked: Boolean,
    rating: Int,
    compact: Boolean,
    onToggleLike: () -> Unit,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = if (compact) WinterTokens.Typography.CardTitleScript.copy(fontSize = 18.sp) else WinterTokens.Typography.CardTitleScript,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${track.artists.joinToString(", ").ifEmpty { "Unknown" }} ✓",
                style = WinterTokens.Typography.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                RatingStars(rating = rating, onRate = onRate)
            }
        }
        IconButton(onClick = onToggleLike) {
            Text(
                text = if (isLiked) "♥" else "♡",
                color = if (isLiked) WinterTokens.Colors.AmberStart else WinterTokens.Colors.TextPrimary,
                fontSize = 20.sp,
            )
        }
    }
}

@Composable
fun RatingStars(
    rating: Int,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (star in 1..5) {
            Text(
                text = if (star <= rating) "★" else "☆",
                color = if (star <= rating) WinterTokens.Colors.AmberStart else WinterTokens.Colors.TextMuted,
                fontSize = 14.sp,
                modifier = Modifier
                    .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                    .clickable { onRate(star) },
            )
        }
    }
}

/**
 * Waveform-style scrubber.
 * Note: Uses a deterministic pseudo-waveform seeded by [trackId] when real audio peak data is unavailable;
 * // TODO(integrate): Replace with real peak envelope from R2 AudioCache/LoudnessMeter when cached.
 */
@Composable
fun WaveformScrubber(
    trackId: String,
    positionMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeekMs: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bars = remember(trackId) {
        val rng = Random(abs(trackId.hashCode()))
        List(44) { 0.22f + rng.nextFloat() * 0.78f }
    }
    val progress = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        onSeekMs((frac * durationMs).toLong())
                    }
                },
        ) {
            val barWidth = size.width / (bars.size * 1.6f)
            val gap = barWidth * 0.6f
            bars.forEachIndexed { index, amp ->
                val x = index * (barWidth + gap)
                val barHeight = size.height * amp
                val y = (size.height - barHeight) / 2f
                val isPlayed = (index.toFloat() / bars.size.toFloat()) <= progress
                drawRoundRect(
                    color = if (isPlayed) accentColor else Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(positionMs), style = WinterTokens.Typography.Caption)
            Text(formatMs(durationMs), style = WinterTokens.Typography.Caption)
        }
    }
}

@Composable
fun TransportControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffleEnabled: Boolean,
    reduceMotion: Boolean,
    trackSeed: String,
    accentTint: Color,
    onMinimize: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CrystalButton(onClick = onMinimize, contentDescription = "Minimize player", size = CrystalButtonSize.SM) {
            Text("⌄", color = Color.White)
        }
        CrystalButton(onClick = onPrevious, contentDescription = "Previous track", size = CrystalButtonSize.MD) {
            Text("⏮", color = Color.White)
        }
        CrystalButton(
            onClick = onTogglePlayPause,
            contentDescription = if (isPlaying) "Pause" else "Play",
            size = CrystalButtonSize.LG,
            variant = CrystalButtonVariant.PRIMARY,
            isPlaying = isPlaying,
            reduceMotion = reduceMotion,
            trackSeed = trackSeed,
            accentTint = accentTint,
        ) {
            if (isBuffering) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text(if (isPlaying) "❚❚" else "▶", color = Color.White, fontSize = 20.sp)
            }
        }
        CrystalButton(onClick = onNext, contentDescription = "Next track", size = CrystalButtonSize.MD) {
            Text("⏭", color = Color.White)
        }
        CrystalButton(
            onClick = onToggleShuffle,
            contentDescription = "Toggle shuffle",
            size = CrystalButtonSize.SM,
            isActiveToggle = shuffleEnabled,
        ) {
            Text("⇄", color = Color.White)
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1_000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}
