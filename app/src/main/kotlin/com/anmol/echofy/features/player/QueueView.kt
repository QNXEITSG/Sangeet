package com.anmol.echofy.features.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

data class QueueItemUi(
    val id: String,
    val title: String,
    val subtitle: String,
)

/**
 * Queue list showing current + upcoming tracks with jump, remove, reorder, and Play Next.
 *
 * // TODO(integrate): Bind to Phase 2 QueueStore.state and wire sh.calvin.reorderable for drag-reorder.
 */
@Composable
fun QueueView(
    items: List<QueueItemUi>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onPlayNext: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF181818))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Queue (${items.size})",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )

        if (items.isEmpty()) {
            Text(
                text = "Your queue is empty",
                color = Color(0xFFB3B3B3),
                fontSize = 13.sp,
            )
            return
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(items, key = { idx, item -> "${idx}_${item.id}" }) { index, item ->
                val isCurrent = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isCurrent) Color(0xFF282828) else Color(0xFF1E1E1E))
                        .clickable { onSelectIndex(index) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = if (isCurrent) Color(0xFF1DB954) else Color.White,
                            fontSize = 14.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = item.subtitle,
                            color = Color(0xFFB3B3B3),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (index > 0) {
                        IconButton(
                            onClick = { onMove(index, index - 1) },
                            modifier = Modifier.semantics { contentDescription = "Move ${item.title} up" },
                        ) {
                            Text("↑", color = Color(0xFFB3B3B3))
                        }
                    }
                    if (!isCurrent) {
                        IconButton(
                            onClick = { onPlayNext(index) },
                            modifier = Modifier.semantics { contentDescription = "Play ${item.title} next" },
                        ) {
                            Text("⤴", color = Color(0xFFB3B3B3))
                        }
                    }
                    IconButton(
                        onClick = { onRemoveAt(index) },
                        modifier = Modifier.semantics { contentDescription = "Remove ${item.title} from queue" },
                    ) {
                        Text("✕", color = Color(0xFFB3B3B3))
                    }
                }
            }
        }
    }
}
