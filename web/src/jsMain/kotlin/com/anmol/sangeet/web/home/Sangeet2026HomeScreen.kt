package com.anmol.sangeet.web.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.sangeet.web.ArrowRightIcon
import com.anmol.sangeet.web.BellVectorIcon
import com.anmol.sangeet.web.PlayVectorIcon
import com.anmol.sangeet.web.SafeWebArt
import com.anmol.sangeet.web.SearchVectorIcon
import com.anmol.sangeet.web.WebFeedState
import com.anmol.sangeet.web.WebMediaItem
import com.anmol.sangeet.web.theme.LocalSangeet2026Tokens

@Composable
internal fun Sangeet2026HomeScreen(
    isCompact: Boolean,
    userName: String?,
    avatarUrl: String?,
    hasUnreadBell: Boolean,
    searchQuery: String,
    feedState: WebFeedState,
    moodChips: List<Pair<String, String>>,
    selectedMoodQuery: String,
    recentItems: List<WebMediaItem>,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    onAvatarClick: () -> Unit,
    onListenTogetherClick: () -> Unit,
    onBellClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onRetryFeed: () -> Unit,
    onOpenSearch: () -> Unit,
    onSelectMood: (String) -> Unit,
    onPlayTrack: (WebMediaItem, List<WebMediaItem>) -> Unit,
    footerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val s = tokens.spacing

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = s.lg),
            verticalArrangement = Arrangement.spacedBy(s.lg),
        ) {
            // 1. Coral Profile Header + Overlapping Search Pill
            Box(modifier = Modifier.fillMaxWidth()) {
                HomeProfileHeader(
                    isCompact = isCompact,
                    userName = userName,
                    avatarUrl = avatarUrl,
                    hasUnreadBell = hasUnreadBell,
                    bitmapCache = bitmapCache,
                    onAvatarClick = onAvatarClick,
                    onListenTogetherClick = onListenTogetherClick,
                    onBellClick = onBellClick,
                    modifier = Modifier.padding(bottom = s.xl),
                )
                HomeSearchPill(
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    onClearSearch = onClearSearch,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = s.md),
                )
            }

            // 2. Discover Carousel (artwork + title & subtitle below)
            DiscoverCarousel(
                feedState = feedState,
                bitmapCache = bitmapCache,
                onRetry = onRetryFeed,
                onSeeAll = onOpenSearch,
                onPlayTrack = onPlayTrack,
            )

            // 3. Select Category Chips
            CategoryChips(
                moodChips = moodChips,
                selectedMoodQuery = selectedMoodQuery,
                onSelectMood = onSelectMood,
            )

            // 4. Recently Played (vertical history-style list)
            RecentlyPlayedList(
                recentItems = recentItems,
                bitmapCache = bitmapCache,
                onPlayTrack = onPlayTrack,
            )

            // 5. Existing Home Footer
            footerContent()
        }
    }
}

@Composable
private fun HomeProfileHeader(
    isCompact: Boolean,
    userName: String?,
    avatarUrl: String?,
    hasUnreadBell: Boolean,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    onAvatarClick: () -> Unit,
    onListenTogetherClick: () -> Unit,
    onBellClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    val given = userName?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() }
    val initials = (userName?.trim()?.take(1) ?: "S").uppercase()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(sh.cardHero))
            .background(c.brand)
            .padding(
                start = s.md,
                end = s.md,
                top = s.md,
                bottom = s.xxl,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.sm),
        ) {
            // Left: Rounded-square profile avatar + greeting
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surface)
                    .border(1.5.dp, c.onBrand.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onAvatarClick)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Open profile picture settings"
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (avatarUrl != null) {
                    SafeWebArt(
                        title = initials,
                        thumbnailUrl = avatarUrl,
                        bitmapCache = bitmapCache,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
                    )
                } else {
                    Text(
                        text = initials,
                        style = t.title,
                        color = c.textPrimary,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (given != null) "Hello, $given" else "Hello, there",
                    style = t.caption,
                    color = c.onBrand,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Welcome Back",
                    style = if (isCompact) t.title else t.headline,
                    color = c.onBrand,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Right: Listen Together pill + Notification bell
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(sh.pill))
                    .background(c.surface)
                    .clickable(onClick = onListenTogetherClick)
                    .padding(horizontal = if (isCompact) s.sm else s.md, vertical = s.xs)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Listen Together"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Listen Together",
                    style = t.label,
                    color = c.textPrimary,
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(c.surface.copy(alpha = 0.88f))
                    .clickable(onClick = onBellClick)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Notifications"
                    },
                contentAlignment = Alignment.Center,
            ) {
                BellVectorIcon(color = c.onBrand)
                if (hasUnreadBell) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (-10).dp, y = 10.dp)
                            .clip(CircleShape)
                            .background(c.error),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSearchPill(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(tokens.elevation.card, RoundedCornerShape(sh.pill))
            .clip(RoundedCornerShape(sh.pill))
            .background(c.surfaceSubtle)
            .border(1.dp, c.outline, RoundedCornerShape(sh.pill))
            .padding(horizontal = s.md, vertical = s.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.xs),
    ) {
        SearchVectorIcon(color = c.textSecondary)
        Box(modifier = Modifier.weight(1f)) {
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                textStyle = t.body.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.brandAccessible),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Search songs, artists, albums" },
                decorationBox = { inner ->
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search songs, artists, albums...",
                            style = t.body,
                            color = c.textSecondary,
                        )
                    }
                    inner()
                },
            )
        }
        if (searchQuery.isNotEmpty()) {
            Text(
                text = "Clear",
                style = t.label,
                color = c.brandAccessible,
                modifier = Modifier.clickable(onClick = onClearSearch),
            )
        }
    }
}

@Composable
private fun DiscoverCarousel(
    feedState: WebFeedState,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    onRetry: () -> Unit,
    onSeeAll: () -> Unit,
    onPlayTrack: (WebMediaItem, List<WebMediaItem>) -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = s.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Discover", style = t.headline, color = c.textPrimary)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(sh.pill))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = s.xs, vertical = s.xxs)
                    .semantics {
                        role = Role.Button
                        contentDescription = "See all Discover tracks"
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(s.xxs),
            ) {
                Text("See all", style = t.label, color = c.brandAccessible)
                ArrowRightIcon(color = c.brandAccessible, sizeDp = 15.dp)
            }
        }

        when (feedState) {
            is WebFeedState.Loading -> Box(
                modifier = Modifier.fillMaxWidth().height(180.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = c.brandAccessible)
            }

            is WebFeedState.Empty -> Text(
                text = feedState.message,
                style = t.body,
                color = c.textSecondary,
            )

            is WebFeedState.Error -> Column(verticalArrangement = Arrangement.spacedBy(s.xs)) {
                Text(feedState.message, style = t.body, color = c.error)
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.brandAccessible,
                        contentColor = c.onBrandAccessible,
                    ),
                ) {
                    Text("Retry", style = t.label)
                }
            }

            is WebFeedState.Loaded -> {
                val itemsList = feedState.items.take(12)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(s.sm),
                    contentPadding = PaddingValues(horizontal = s.xxs),
                ) {
                    items(itemsList, key = { it.id }) { item ->
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clip(RoundedCornerShape(sh.card))
                                .clickable { onPlayTrack(item, feedState.items) }
                                .padding(bottom = s.xxs),
                            verticalArrangement = Arrangement.spacedBy(s.xs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .clip(RoundedCornerShape(sh.card))
                                    .background(c.chipPink)
                                    .border(1.dp, c.outline, RoundedCornerShape(sh.card)),
                            ) {
                                SafeWebArt(
                                    title = item.title,
                                    thumbnailUrl = item.thumbnailUrl,
                                    bitmapCache = bitmapCache,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(s.xs)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(c.surface.copy(alpha = 0.94f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    PlayVectorIcon(color = c.brandAccessible, sizeDp = 12.dp)
                                }
                            }
                            Text(
                                text = item.title,
                                style = t.body.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.subtitle.ifBlank { "YouTube Music" },
                                style = t.caption,
                                color = c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChips(
    moodChips: List<Pair<String, String>>,
    selectedMoodQuery: String,
    onSelectMood: (String) -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
        Text("Select Category", style = t.title, color = c.textPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(s.xs),
        ) {
            moodChips.forEach { (queryVal, label) ->
                val selected = selectedMoodQuery == queryVal
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(RoundedCornerShape(sh.chip))
                        .background(if (selected) c.chipPink else c.chipLavender)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) c.brandAccessible else c.outline,
                            shape = RoundedCornerShape(sh.chip),
                        )
                        .clickable { onSelectMood(queryVal) }
                        .padding(horizontal = s.md, vertical = s.xs)
                        .semantics {
                            role = Role.Tab
                            contentDescription = "$label category${if (selected) ", selected" else ""}"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = t.label.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
                        color = if (selected) c.selectedContent else c.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentlyPlayedList(
    recentItems: List<WebMediaItem>,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    onPlayTrack: (WebMediaItem, List<WebMediaItem>) -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
        Text("Recently Played", style = t.title, color = c.textPrimary)
        if (recentItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.card))
                    .background(c.surfaceSubtle)
                    .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                    .padding(s.md),
            ) {
                Text(
                    text = "Tap any mix above to start listening.",
                    style = t.body,
                    color = c.textSecondary,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(s.xs)) {
                recentItems.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surface)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .clickable { onPlayTrack(item, recentItems) }
                            .padding(s.sm)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Play ${item.title}"
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(s.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.chipPeach),
                        ) {
                            SafeWebArt(
                                title = item.title,
                                thumbnailUrl = item.thumbnailUrl,
                                bitmapCache = bitmapCache,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = t.body.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.subtitle.isNotBlank()) {
                                Text(
                                    text = item.subtitle,
                                    style = t.caption,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c.surfaceSubtle),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlayVectorIcon(color = c.brandAccessible, sizeDp = 12.dp)
                        }
                    }
                    if (idx < recentItems.lastIndex) {
                        HorizontalDivider(color = c.outline.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}
