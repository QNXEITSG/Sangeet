package com.anmol.sangeet.web.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anmol.sangeet.web.PauseVectorIcon
import com.anmol.sangeet.web.PlayVectorIcon
import com.anmol.sangeet.web.SafeWebArt
import com.anmol.sangeet.web.WebMediaItem
import com.anmol.sangeet.web.theme.LocalSangeet2026Tokens
import com.anmol.sangeet.web.theme.wcagContrastRatio

internal fun extractRestrainedArtTint(bitmap: ImageBitmap?): Color? {
    if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return null
    return runCatching {
        val map = bitmap.toPixelMap()
        val steps = 8
        var sumR = 0f
        var sumG = 0f
        var sumB = 0f
        var count = 0
        for (ix in 0 until steps) {
            val x = ((ix + 0.5f) / steps * map.width).toInt().coerceIn(0, map.width - 1)
            for (iy in 0 until steps) {
                val y = ((iy + 0.5f) / steps * map.height).toInt().coerceIn(0, map.height - 1)
                val px = map[x, y]
                if (px.alpha > 0.4f) {
                    sumR += px.red
                    sumG += px.green
                    sumB += px.blue
                    count++
                }
            }
        }
        if (count == 0) null else Color(sumR / count, sumG / count, sumB / count, 1f)
    }.getOrNull()
}

@Composable
internal fun V2026MiniPlayer(
    track: WebMediaItem,
    isPlaying: Boolean,
    isResolvingAudio: Boolean,
    playbackError: String?,
    currentTimeSec: Double,
    durationSec: Double,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes
    val animMs = tokens.motion.effectiveDurationMs(tokens.motion.standardMs)

    val loadedBitmap = track.thumbnailUrl?.let { bitmapCache[it] }
    val extractedColor = remember(track.id, loadedBitmap) {
        extractRestrainedArtTint(loadedBitmap)
    }
    val targetSurface = remember(extractedColor, c) {
        if (extractedColor != null) {
            lerp(c.surface, extractedColor, 0.10f)
        } else {
            lerp(c.surface, c.chipPink, 0.45f)
        }
    }
    val surfaceBg by animateColorAsState(
        targetValue = targetSurface,
        animationSpec = tween(durationMillis = animMs),
        label = "miniPlayerTint",
    )

    val secondaryColor = remember(surfaceBg, c) {
        if (wcagContrastRatio(c.textSecondary, surfaceBg) >= 4.5) {
            c.textSecondary
        } else {
            c.textPrimary.copy(alpha = 0.85f)
        }
    }

    val progressFraction = if (durationSec > 0.0) {
        (currentTimeSec / durationSec).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    val barShape = RoundedCornerShape(sh.card)
    var bodyFocused by remember { mutableStateOf(false) }
    var btnFocused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .widthIn(min = 312.dp, max = 432.dp)
            .fillMaxWidth()
            .height(tokens.dock.miniPlayerHeight)
            .shadow(tokens.elevation.floating, barShape)
            .clip(barShape)
            .background(surfaceBg)
            .border(
                width = if (bodyFocused) 1.5.dp else 1.dp,
                color = if (bodyFocused) c.brandAccessible else c.outline,
                shape = barShape,
            )
            .onFocusChanged { bodyFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onOpenNowPlaying)
            .semantics {
                role = Role.Button
                contentDescription = "Now playing ${track.title} by ${track.subtitle}. Tap to open player."
            },
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = s.sm, vertical = s.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.sm),
        ) {
            SafeWebArt(
                title = track.title,
                thumbnailUrl = track.thumbnailUrl,
                bitmapCache = bitmapCache,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = track.title,
                    style = t.body.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = playbackError ?: track.subtitle.ifBlank { "YouTube Music" },
                    style = t.caption,
                    color = if (playbackError != null) c.error else secondaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.brandAccessible)
                    .then(
                        if (btnFocused) {
                            Modifier.border(2.dp, c.textPrimary, CircleShape)
                        } else {
                            Modifier
                        },
                    )
                    .onFocusChanged { btnFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onTogglePlayPause)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isPlaying) "Pause ${track.title}" else "Play ${track.title}"
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isResolvingAudio) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = c.onBrandAccessible,
                        strokeWidth = 2.dp,
                    )
                } else if (isPlaying) {
                    PauseVectorIcon(color = c.onBrandAccessible, sizeDp = 15.dp)
                } else {
                    PlayVectorIcon(color = c.onBrandAccessible, sizeDp = 15.dp)
                }
            }
        }

        // Thin passive progress line along lower edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(c.outline.copy(alpha = 0.65f)),
        ) {
            if (progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .background(c.brandAccessible),
                )
            }
        }
    }
}
