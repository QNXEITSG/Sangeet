package com.anmol.echofy.features.home

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.echofy.services.audio.Track
import com.anmol.echofy.shared.theme.WinterTokens

/**
 * Winter Home screen layout (Module U3):
 * Header slot -> MixesCarousel + Discover -> CategoryChips -> RecentlyPlayedCarousel -> HomeFooter.
 *
 * // TODO(integrate): Wrap each section in RegionErrorBoundary and wire flags.newHome.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    headerContent: @Composable () -> Unit,
    footerContent: @Composable () -> Unit,
    onMixClick: (Mix) -> Unit,
    onMixPlay: (Mix) -> Unit,
    onDiscoverClick: (selectedCategory: String?) -> Unit,
    onCategoryClick: (String) -> Unit,
    onRecentTrackClick: (Track) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WinterTokens.Colors.BackgroundBrush)
            .verticalScroll(rememberScrollState())
            .padding(bottom = WinterTokens.Sizes.MiniPlayerHeight + WinterTokens.Sizes.BottomNavHeight + 24.dp),
        verticalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Lg),
    ) {
        headerContent()

        if (state.status == HomeFeedStatus.OFFLINE) {
            Text(
                text = "OFFLINE • SHOWING CACHED",
                style = WinterTokens.Typography.Caption,
                color = WinterTokens.Colors.AmberStart,
                modifier = Modifier.padding(horizontal = WinterTokens.Spacing.Gutter),
            )
        }

        // Mixes hero carousel + Discover link
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WinterTokens.Spacing.Gutter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("RECOMMENDED MIXES", style = WinterTokens.Typography.SectionSmallCaps)
            TextButton(onClick = { onDiscoverClick(state.selectedCategory) }) {
                Text("Discover →", color = WinterTokens.Colors.IceHighlight, style = WinterTokens.Typography.Label)
            }
        }

        Crossfade(targetState = state.status, label = "mixesStatus") { status ->
            when (status) {
                HomeFeedStatus.LOADING -> SectionSkeletonRow(height = WinterTokens.Sizes.HeroCardHeight)
                HomeFeedStatus.ERROR -> SectionErrorCard(state.errorMessage ?: "Unable to load mixes", onRetry)
                HomeFeedStatus.READY, HomeFeedStatus.OFFLINE -> {
                    if (state.mixes.isEmpty()) {
                        SectionEmptyCard("No mixes found for this category.")
                    } else {
                        MixesCarousel(mixes = state.mixes, onMixClick = onMixClick, onMixPlay = onMixPlay)
                    }
                }
            }
        }

        // Categories
        Column(verticalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Sm)) {
            Text(
                text = "CATEGORIES",
                style = WinterTokens.Typography.SectionSmallCaps,
                modifier = Modifier.padding(horizontal = WinterTokens.Spacing.Gutter),
            )
            CategoryChips(
                categories = state.categories,
                selectedCategory = state.selectedCategory,
                onCategoryClick = onCategoryClick,
            )
        }

        // Recently Played
        Column(verticalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Sm)) {
            Text(
                text = "RECENTLY PLAYED",
                style = WinterTokens.Typography.SectionSmallCaps,
                modifier = Modifier.padding(horizontal = WinterTokens.Spacing.Gutter),
            )
            if (state.recentlyPlayed.isEmpty()) {
                SectionEmptyCard("Play a track to see your recent history.")
            } else {
                RecentlyPlayedCarousel(tracks = state.recentlyPlayed, onTrackClick = onRecentTrackClick)
            }
        }

        footerContent()
    }
}

@Composable
fun MixesCarousel(
    mixes: List<Mix>,
    onMixClick: (Mix) -> Unit,
    onMixPlay: (Mix) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
        contentPadding = PaddingValues(horizontal = WinterTokens.Spacing.Gutter),
        horizontalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Md),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(mixes, key = { it.id }) { mix ->
            Box(
                modifier = Modifier
                    .width(WinterTokens.Sizes.HeroCardWidth)
                    .height(WinterTokens.Sizes.HeroCardHeight)
                    .clip(RoundedCornerShape(WinterTokens.Radius.HeroCard))
                    .background(WinterTokens.Colors.GlassFill)
                    .clickable { onMixClick(mix) },
            ) {
                // Dark bottom scrim for text legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.78f),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(WinterTokens.Spacing.Md),
                ) {
                    Text(mix.title, style = WinterTokens.Typography.CardTitleScript, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${mix.trackCount} Tracks", style = WinterTokens.Typography.Caption)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(WinterTokens.Spacing.Md)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { onMixPlay(mix) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("▶", color = Color.Black, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun CategoryChips(
    categories: List<String>,
    selectedCategory: String?,
    onCategoryClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = WinterTokens.Spacing.Gutter),
        horizontalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Xs),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(categories, key = { it }) { cat ->
            val selected = cat == selectedCategory
            val bgModifier = if (selected) {
                Modifier.background(WinterTokens.Colors.AmberGradientBrush)
            } else {
                Modifier.background(WinterTokens.Colors.GlassFillMuted)
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = WinterTokens.Sizes.ChipHeight)
                    .clip(RoundedCornerShape(WinterTokens.Radius.Pill))
                    .then(bgModifier)
                    .clickable { onCategoryClick(cat) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cat,
                    style = WinterTokens.Typography.Label,
                    color = if (selected) Color.Black else WinterTokens.Colors.TextPrimary,
                )
            }
        }
    }
}

@Composable
fun RecentlyPlayedCarousel(
    tracks: List<Track>,
    onTrackClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = WinterTokens.Spacing.Gutter),
        horizontalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Sm),
        modifier = modifier.fillMaxWidth(),
    ) {
        items(tracks, key = { it.id }) { track ->
            Box(
                modifier = Modifier
                    .width(WinterTokens.Sizes.RecentCardWidth)
                    .height(WinterTokens.Sizes.RecentCardHeight)
                    .clip(RoundedCornerShape(WinterTokens.Radius.RecentCard))
                    .background(WinterTokens.Colors.GlassFill)
                    .clickable { onTrackClick(track) },
            ) {
                Text(
                    text = track.title,
                    style = WinterTokens.Typography.Label,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, end = 44.dp, bottom = 10.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("▶", color = Color.Black, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun SectionSkeletonRow(height: androidx.compose.ui.unit.Dp) {
    Row(
        modifier = Modifier.padding(horizontal = WinterTokens.Spacing.Gutter),
        horizontalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Md),
    ) {
        repeat(2) {
            Box(
                modifier = Modifier
                    .width(WinterTokens.Sizes.HeroCardWidth)
                    .height(height)
                    .clip(RoundedCornerShape(WinterTokens.Radius.HeroCard))
                    .background(WinterTokens.Colors.GlassFillMuted),
            )
        }
    }
}

@Composable
fun SectionEmptyCard(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = WinterTokens.Spacing.Gutter)
            .clip(RoundedCornerShape(WinterTokens.Radius.RecentCard))
            .background(WinterTokens.Colors.GlassFillMuted)
            .padding(WinterTokens.Spacing.Md),
    ) {
        Text(message, style = WinterTokens.Typography.Label, color = WinterTokens.Colors.TextSecondary)
    }
}

@Composable
fun SectionErrorCard(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = WinterTokens.Spacing.Gutter)
            .clip(RoundedCornerShape(WinterTokens.Radius.RecentCard))
            .background(WinterTokens.Colors.GlassFillMuted)
            .padding(WinterTokens.Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(message, style = WinterTokens.Typography.Label, color = WinterTokens.Colors.UnreadDot)
        Button(onClick = onRetry) { Text("Retry") }
    }
}
