package com.anmol.echofy.features.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anmol.echofy.shared.theme.SangeetTokens

enum class MediaKind { TRACK, ALBUM, ARTIST, PLAYLIST, PODCAST }

data class MediaCardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String?,
    val kind: MediaKind,
)

sealed interface MediaGridState<out T> {
    data object Loading : MediaGridState<Nothing>
    data class Empty(val message: String = "Nothing here yet") : MediaGridState<Nothing>
    data class Error(val message: String) : MediaGridState<Nothing>
    data class Content<T>(val items: List<T>) : MediaGridState<T>
}

@Composable
fun MediaCard(
    item: MediaCardItem,
    onClick: (MediaCardItem) -> Unit,
    modifier: Modifier = Modifier,
    coverContent: @Composable (MediaCardItem) -> Unit = {
        // TODO(integrate): Replace placeholder with Phase 3 SafeImage(url = it.coverUrl, title = it.title).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(SangeetTokens.Radius.Md))
                .background(SangeetTokens.Colors.SkeletonBase),
        )
    },
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(SangeetTokens.Radius.Md))
            .background(SangeetTokens.Colors.Surface)
            .clickable { onClick(item) }
            .padding(SangeetTokens.Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Xs),
    ) {
        coverContent(item)
        Text(
            text = item.title,
            style = SangeetTokens.Typography.CardTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.subtitle,
            style = SangeetTokens.Typography.CardSubtitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun MediaCardSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(SangeetTokens.Radius.Md))
            .background(SangeetTokens.Colors.Surface)
            .padding(SangeetTokens.Spacing.Sm),
        verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(SangeetTokens.Radius.Md))
                .background(SangeetTokens.Colors.SkeletonBase),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(14.dp)
                .clip(RoundedCornerShape(SangeetTokens.Radius.Sm))
                .background(SangeetTokens.Colors.SkeletonBase),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.5f)
                .height(12.dp)
                .clip(RoundedCornerShape(SangeetTokens.Radius.Sm))
                .background(SangeetTokens.Colors.SkeletonBase),
        )
    }
}

/**
 * Responsive grid with breakpoints:
 * - <= 600dp: 2 columns
 * - 600..1024dp: adaptive 160dp (~3-5 columns)
 * - >= 1024dp: adaptive 160dp (~5-8 columns)
 */
@Composable
fun MediaGrid(
    state: MediaGridState<MediaCardItem>,
    onItemClick: (MediaCardItem) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    skeletonCount: Int = 8,
) {
    when (state) {
        is MediaGridState.Loading -> {
            ResponsiveGridContainer(modifier = modifier) { columns ->
                LazyVerticalGrid(
                    columns = columns,
                    contentPadding = PaddingValues(SangeetTokens.Spacing.Xs),
                    horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm),
                ) {
                    items(skeletonCount) { MediaCardSkeleton() }
                }
            }
        }
        is MediaGridState.Empty -> {
            Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(state.message, style = SangeetTokens.Typography.CardSubtitle)
            }
        }
        is MediaGridState.Error -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Xs),
            ) {
                Text(state.message, style = SangeetTokens.Typography.CardSubtitle)
                Button(onClick = onRetry) { Text("Retry") }
            }
        }
        is MediaGridState.Content -> {
            ResponsiveGridContainer(modifier = modifier) { columns ->
                LazyVerticalGrid(
                    columns = columns,
                    contentPadding = PaddingValues(SangeetTokens.Spacing.Xs),
                    horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm),
                    verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm),
                ) {
                    items(state.items, key = { "${it.kind}_${it.id}" }) { item ->
                        MediaCard(item = item, onClick = onItemClick)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResponsiveGridContainer(
    modifier: Modifier = Modifier,
    content: @Composable (GridCells) -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        val columns = if (maxWidth <= SangeetTokens.Breakpoints.CompactMaxWidth) {
            GridCells.Fixed(2)
        } else {
            GridCells.Adaptive(minSize = 160.dp)
        }
        content(columns)
    }
}

/**
 * Horizontal shelf for Home sections and YouTube-Music-style recommendations.
 */
@Composable
fun Shelf(
    title: String,
    state: MediaGridState<MediaCardItem>,
    onItemClick: (MediaCardItem) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, style = SangeetTokens.Typography.SectionTitle)
            if (onSeeAll != null) {
                TextButton(onClick = onSeeAll) {
                    Text("See all", color = SangeetTokens.Colors.TextSecondary)
                }
            }
        }

        when (state) {
            is MediaGridState.Loading -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm)) {
                    items(5) { MediaCardSkeleton(modifier = Modifier.width(160.dp)) }
                }
            }
            is MediaGridState.Empty -> {
                Text(state.message, style = SangeetTokens.Typography.CardSubtitle)
            }
            is MediaGridState.Error -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(state.message, style = SangeetTokens.Typography.CardSubtitle)
                    TextButton(onClick = onRetry) { Text("Retry") }
                }
            }
            is MediaGridState.Content -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Sm)) {
                    items(state.items, key = { "${it.kind}_${it.id}" }) { item ->
                        MediaCard(
                            item = item,
                            onClick = onItemClick,
                            modifier = Modifier.width(160.dp),
                        )
                    }
                }
            }
        }
    }
}
