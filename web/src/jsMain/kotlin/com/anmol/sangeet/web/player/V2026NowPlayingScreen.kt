package com.anmol.sangeet.web.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.sangeet.web.DownChevronIcon
import com.anmol.sangeet.web.HeartVectorIcon
import com.anmol.sangeet.web.NextVectorIcon
import com.anmol.sangeet.web.PauseVectorIcon
import com.anmol.sangeet.web.PlayVectorIcon
import com.anmol.sangeet.web.PrevVectorIcon
import com.anmol.sangeet.web.SafeWebArt
import com.anmol.sangeet.web.StarVectorIcon
import com.anmol.sangeet.web.VerifiedBadgeIcon
import com.anmol.sangeet.web.WebLyricsState
import com.anmol.sangeet.web.WebMediaItem
import com.anmol.sangeet.web.formatDuration
import com.anmol.sangeet.web.theme.LocalSangeet2026Tokens
import kotlin.math.abs
import kotlin.random.Random

@Composable
internal fun V2026NowPlayingScreen(
    track: WebMediaItem,
    isCompact: Boolean,
    isLiked: Boolean,
    trackRating: Int,
    isPlaying: Boolean,
    isResolvingAudio: Boolean,
    usingEmbedFallback: Boolean = false,
    playbackError: String? = null,
    currentTimeSec: Double,
    durationSec: Double,
    showLyrics: Boolean,
    lyricsState: WebLyricsState,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    bottomDockInset: Dp,
    onCollapse: () -> Unit,
    onToggleLike: () -> Unit,
    onRate: (Int) -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekToSec: (Double) -> Unit,
    onToggleLyrics: () -> Unit,
    onRetryLyrics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val s = tokens.spacing

    val loadedBitmap = track.thumbnailUrl?.let { bitmapCache[it] }
    val extractedTint = remember(track.id, loadedBitmap) { extractRestrainedArtTint(loadedBitmap) }
    val topHaloColor = remember(extractedTint, c) {
        lerp(c.background, extractedTint ?: c.chipPink, 0.22f)
    }
    val canvasBrush = remember(topHaloColor, c) {
        Brush.verticalGradient(listOf(topHaloColor, c.background, c.surfaceSubtle))
    }

    val bars = remember(track.id) {
        val rng = Random(abs(track.id.hashCode()))
        List(44) { 0.22f + rng.nextFloat() * 0.78f }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBrush)
            .padding(bottom = bottomDockInset),
        contentAlignment = Alignment.TopCenter,
    ) {
        val compactHeight = maxHeight < 700.dp
        val artworkSize = when {
            compactHeight -> 208.dp
            isCompact -> 236.dp
            else -> 264.dp
        }
        val sectionGap = if (compactHeight) s.sm else s.md

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = s.lg, vertical = if (compactHeight) s.sm else s.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(sectionGap),
        ) {
            V2026NowPlayingTopBar(onCollapse = onCollapse)

            V2026ArtworkHero(
                track = track,
                artworkSize = artworkSize,
                bitmapCache = bitmapCache,
            )

            V2026TrackMetadata(
                track = track,
                isLiked = isLiked,
                trackRating = trackRating,
                onToggleLike = onToggleLike,
                onRate = onRate,
            )

            V2026PlaybackTimeline(
                bars = bars,
                currentTimeSec = currentTimeSec,
                durationSec = durationSec,
                onSeekToSec = onSeekToSec,
            )

            if (!playbackError.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tokens.shapes.pill))
                        .background(c.chipPeach)
                        .border(1.dp, c.outline, RoundedCornerShape(tokens.shapes.pill))
                        .clickable(onClick = onTogglePlayPause)
                        .padding(horizontal = s.md, vertical = s.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = playbackError,
                        style = tokens.typography.caption,
                        color = c.textPrimary,
                    )
                }
            }

            V2026TransportControls(
                trackTitle = track.title,
                isPlaying = isPlaying,
                isResolvingAudio = isResolvingAudio,
                showLyrics = showLyrics,
                onPrevious = onPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onNext = onNext,
                onToggleLyrics = onToggleLyrics,
            )

            V2026LyricsSection(
                visible = showLyrics,
                lyricsState = lyricsState,
                currentTimeSec = currentTimeSec,
                onSeekToSec = onSeekToSec,
                onRetryLyrics = onRetryLyrics,
            )

            Spacer(modifier = Modifier.height(if (usingEmbedFallback) 216.dp else s.sm))
        }
    }
}

@Composable
private fun V2026NowPlayingTopBar(onCollapse: () -> Unit) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(c.surface.copy(alpha = 0.85f))
                .border(
                    width = if (focused) 1.5.dp else 1.dp,
                    color = if (focused) c.brandAccessible else c.outline,
                    shape = CircleShape,
                )
                .onFocusChanged { focused = it.isFocused }
                .focusable()
                .clickable(onClick = onCollapse)
                .semantics {
                    role = Role.Button
                    contentDescription = "Collapse Now Playing"
                },
            contentAlignment = Alignment.Center,
        ) {
            DownChevronIcon(color = c.textPrimary, sizeDp = 18.dp)
        }

        Text(
            text = "NOW PLAYING",
            style = t.label.copy(letterSpacing = 1.4.sp),
            color = c.textSecondary,
        )

        Spacer(modifier = Modifier.size(44.dp))
    }
}

@Composable
private fun V2026ArtworkHero(
    track: WebMediaItem,
    artworkSize: Dp,
    bitmapCache: MutableMap<String, ImageBitmap?>,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val sh = tokens.shapes

    val heroShape = RoundedCornerShape(sh.cardHero)
    Box(
        modifier = Modifier
            .size(artworkSize)
            .shadow(tokens.elevation.card, heroShape)
            .clip(heroShape)
            .background(c.chipPink)
            .border(1.dp, c.outline, heroShape),
        contentAlignment = Alignment.Center,
    ) {
        SafeWebArt(
            title = track.title,
            thumbnailUrl = track.thumbnailUrl,
            bitmapCache = bitmapCache,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun V2026TrackMetadata(
    track: WebMediaItem,
    isLiked: Boolean,
    trackRating: Int,
    onToggleLike: () -> Unit,
    onRate: (Int) -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    var likeFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.sm),
        ) {
            Spacer(modifier = Modifier.size(44.dp))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(s.xxs),
            ) {
                Text(
                    text = track.title,
                    style = t.headline,
                    color = c.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = track.subtitle.ifBlank { "YouTube Music" },
                        style = t.body,
                        color = c.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    VerifiedBadgeIcon(sizeDp = 13.dp)
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (isLiked) c.chipPink else c.surface)
                    .border(
                        width = if (likeFocused) 1.5.dp else 1.dp,
                        color = if (likeFocused) c.brandAccessible else c.outline,
                        shape = CircleShape,
                    )
                    .onFocusChanged { likeFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onToggleLike)
                    .semantics {
                        role = Role.Button
                        selected = isLiked
                        contentDescription = if (isLiked) "Remove ${track.title} from liked" else "Like ${track.title}"
                    },
                contentAlignment = Alignment.Center,
            ) {
                HeartVectorIcon(
                    filled = isLiked,
                    color = if (isLiked) c.brandAccessible else c.textPrimary,
                    sizeDp = 20.dp,
                )
            }
        }

        // Existing 5-star rating row
        Row(
            horizontalArrangement = Arrangement.spacedBy(s.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (star in 1..5) {
                val active = star <= trackRating
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { onRate(star) }
                        .semantics {
                            role = Role.Button
                            selected = active
                            contentDescription = "Rate $star out of 5 stars"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    StarVectorIcon(
                        filled = active,
                        color = if (active) c.brandAccessible else c.outlineStrong,
                        sizeDp = 16.dp,
                    )
                }
            }
            Text(
                text = if (trackRating > 0) "$trackRating/5" else "Tap to rate",
                style = t.caption,
                color = c.textSecondary,
                modifier = Modifier.padding(start = s.xxs),
            )
        }
    }
}

@Composable
private fun V2026PlaybackTimeline(
    bars: List<Float>,
    currentTimeSec: Double,
    durationSec: Double,
    onSeekToSec: (Double) -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing

    val safeCurrent = if (currentTimeSec.isFinite() && currentTimeSec >= 0.0) currentTimeSec else 0.0
    val safeDuration = if (durationSec.isFinite() && durationSec > 0.0) durationSec else 0.0
    val frac = if (safeDuration > 0.0) (safeCurrent / safeDuration).toFloat().coerceIn(0f, 1f) else 0f

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.sm),
    ) {
        Text(
            text = formatDuration(safeCurrent),
            style = t.caption,
            color = c.textSecondary,
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .pointerInput(safeDuration) {
                    detectTapGestures { off ->
                        if (safeDuration > 0.0) {
                            val targetFrac = (off.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            onSeekToSec(targetFrac * safeDuration)
                        }
                    }
                }
                .semantics {
                    contentDescription = "Playback timeline ${formatDuration(safeCurrent)} of ${if (safeDuration > 0.0) formatDuration(safeDuration) else "unknown duration"}"
                },
        ) {
            val bw = size.width / (bars.size * 1.6f)
            val gap = bw * 0.6f
            bars.forEachIndexed { idx, amp ->
                val x = idx * (bw + gap)
                val h = size.height * amp
                val y = (size.height - h) / 2f
                val played = safeDuration > 0.0 && (idx.toFloat() / bars.size.toFloat()) <= frac
                drawRoundRect(
                    color = if (played) c.brandAccessible else c.outlineStrong,
                    topLeft = Offset(x, y),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(bw / 2f, bw / 2f),
                )
            }
        }
        Text(
            text = if (safeDuration > 0.0) formatDuration(safeDuration) else "--:--",
            style = t.caption,
            color = c.textSecondary,
        )
    }
}

@Composable
private fun V2026TransportControls(
    trackTitle: String,
    isPlaying: Boolean,
    isResolvingAudio: Boolean,
    showLyrics: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleLyrics: () -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    var prevFocused by remember { mutableStateOf(false) }
    var playFocused by remember { mutableStateOf(false) }
    var nextFocused by remember { mutableStateOf(false) }
    var lyricsFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(c.surfaceSubtle)
                    .border(
                        width = if (prevFocused) 1.5.dp else 1.dp,
                        color = if (prevFocused) c.brandAccessible else c.outline,
                        shape = CircleShape,
                    )
                    .onFocusChanged { prevFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onPrevious)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Previous track"
                    },
                contentAlignment = Alignment.Center,
            ) {
                PrevVectorIcon(color = c.textPrimary, sizeDp = 20.dp)
            }

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .shadow(tokens.elevation.floating, CircleShape)
                    .clip(CircleShape)
                    .background(c.brandAccessible)
                    .then(
                        if (playFocused) Modifier.border(2.dp, c.textPrimary, CircleShape) else Modifier,
                    )
                    .onFocusChanged { playFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onTogglePlayPause)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isPlaying) "Pause $trackTitle" else "Play $trackTitle"
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isResolvingAudio) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = c.onBrandAccessible,
                        strokeWidth = 2.dp,
                    )
                } else if (isPlaying) {
                    PauseVectorIcon(color = c.onBrandAccessible, sizeDp = 22.dp)
                } else {
                    PlayVectorIcon(color = c.onBrandAccessible, sizeDp = 22.dp)
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(c.surfaceSubtle)
                    .border(
                        width = if (nextFocused) 1.5.dp else 1.dp,
                        color = if (nextFocused) c.brandAccessible else c.outline,
                        shape = CircleShape,
                    )
                    .onFocusChanged { nextFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onNext)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Next track"
                    },
                contentAlignment = Alignment.Center,
            ) {
                NextVectorIcon(color = c.textPrimary, sizeDp = 20.dp)
            }
        }

        // Single clear Lyrics entry
        Box(
            modifier = Modifier
                .height(44.dp)
                .clip(RoundedCornerShape(sh.pill))
                .background(if (showLyrics) c.chipPink else c.surface)
                .border(
                    width = if (lyricsFocused || showLyrics) 1.5.dp else 1.dp,
                    color = if (lyricsFocused || showLyrics) c.brandAccessible else c.outline,
                    shape = RoundedCornerShape(sh.pill),
                )
                .onFocusChanged { lyricsFocused = it.isFocused }
                .focusable()
                .clickable(onClick = onToggleLyrics)
                .padding(horizontal = s.lg)
                .semantics {
                    role = Role.Button
                    selected = showLyrics
                    contentDescription = if (showLyrics) "Hide lyrics" else "Show lyrics"
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (showLyrics) "Hide Lyrics" else "Lyrics",
                style = t.label,
                color = if (showLyrics) c.selectedContent else c.textPrimary,
            )
        }
    }
}

@Composable
private fun V2026LyricsSection(
    visible: Boolean,
    lyricsState: WebLyricsState,
    currentTimeSec: Double,
    onSeekToSec: (Double) -> Unit,
    onRetryLyrics: () -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes
    val animMs = tokens.motion.effectiveDurationMs(tokens.motion.standardMs)

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(tween(animMs)) + fadeIn(tween(animMs)),
        exit = shrinkVertically(tween(animMs)) + fadeOut(tween(animMs)),
    ) {
        val cardShape = RoundedCornerShape(sh.card)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(c.surface)
                .border(1.dp, c.outline, cardShape)
                .padding(s.md),
            verticalArrangement = Arrangement.spacedBy(s.sm),
        ) {
            when {
                lyricsState.isLoading -> Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = c.brandAccessible)
                }

                lyricsState.isInstrumental -> Text(
                    text = "Instrumental track — enjoy the music",
                    style = t.body,
                    color = c.brandAccessible,
                )

                !lyricsState.errorMessage.isNullOrBlank() -> Column(
                    verticalArrangement = Arrangement.spacedBy(s.xs),
                ) {
                    Text(
                        text = lyricsState.errorMessage,
                        style = t.body,
                        color = c.error,
                    )
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(sh.pill))
                            .background(c.brandAccessible)
                            .clickable(onClick = onRetryLyrics)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Retry Lyrics", style = t.label, color = c.onBrandAccessible)
                    }
                }

                lyricsState.lines.isEmpty() -> Column(
                    verticalArrangement = Arrangement.spacedBy(s.xs),
                ) {
                    Text(
                        text = "Lyrics not available for this track",
                        style = t.body,
                        color = c.textSecondary,
                    )
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(sh.pill))
                            .background(c.chipLavender)
                            .clickable(onClick = onRetryLyrics)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Retry", style = t.caption, color = c.textPrimary)
                    }
                }

                else -> {
                    val activeLyricIdx = if (lyricsState.isSynced) {
                        lyricsState.lines.indexOfLast { it.startSec <= currentTimeSec }
                    } else -1
                    lyricsState.lines.forEachIndexed { idx, line ->
                        val isCur = idx == activeLyricIdx
                        Text(
                            text = line.text,
                            style = (if (isCur) t.title else t.body).copy(
                                fontFamily = t.devanagariFamily,
                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = when {
                                !lyricsState.isSynced -> c.textPrimary
                                isCur -> c.textPrimary
                                idx < activeLyricIdx -> c.textSecondary.copy(alpha = 0.65f)
                                else -> c.textSecondary
                            },
                            modifier = if (lyricsState.isSynced) {
                                Modifier.clickable { onSeekToSec(line.startSec) }
                            } else {
                                Modifier
                            },
                        )
                    }
                    if (lyricsState.source.isNotBlank() && lyricsState.source != "none") {
                        Text(
                            text = "Lyrics: ${lyricsState.source}",
                            style = t.caption,
                            color = c.textSecondary,
                        )
                    }
                }
            }
        }
    }
}
