package com.anmol.echofy.features.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anmol.echofy.features.home.CategoryChips
import com.anmol.echofy.features.home.Mix
import com.anmol.echofy.features.home.SectionEmptyCard
import com.anmol.echofy.shared.theme.WinterTokens

/**
 * Discover feed opened from "Discover ->" on Home with the chosen category pre-selected.
 *
 * // TODO(integrate): Swap LazyVerticalGrid with Roadmap 1 MediaGrid component.
 */
@Composable
fun DiscoverScreen(
    categories: List<String>,
    selectedCategory: String?,
    mixes: List<Mix>,
    onCategoryClick: (String) -> Unit,
    onMixClick: (Mix) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WinterTokens.Colors.BackgroundBrush)
            .padding(top = WinterTokens.Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Md),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WinterTokens.Spacing.Gutter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack) { Text("← Back", color = WinterTokens.Colors.IceHighlight) }
            Text("Discover", style = WinterTokens.Typography.GreetingScript)
            Text("", modifier = Modifier.padding(end = 48.dp))
        }

        CategoryChips(
            categories = categories,
            selectedCategory = selectedCategory,
            onCategoryClick = onCategoryClick,
        )

        val filtered = if (selectedCategory == null) mixes else mixes.filter { it.category == selectedCategory }
        if (filtered.isEmpty()) {
            SectionEmptyCard("No mixes in $selectedCategory yet.")
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(160.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = WinterTokens.Spacing.Gutter),
            ) {
                items(filtered, key = { it.id }) { mix ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(WinterTokens.Radius.RecentCard))
                            .background(WinterTokens.Colors.GlassFill)
                            .clickable { onMixClick(mix) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(mix.title, style = WinterTokens.Typography.CardTitleScript, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${mix.trackCount} Tracks", style = WinterTokens.Typography.Caption)
                    }
                }
            }
        }
    }
}
