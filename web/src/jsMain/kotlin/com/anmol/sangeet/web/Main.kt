package com.anmol.sangeet.web

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeViewport
import kotlinx.browser.document

private enum class WebRoute(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Jam("Jam"),
}

private data class WebMediaItem(
    val id: String,
    val title: String,
    val subtitle: String,
)

private val WebDemoItems = listOf(
    WebMediaItem("1", "Midnight Raga", "Sangeet Picks"),
    WebMediaItem("2", "Lo-Fi Monsoon", "Chill Beats"),
    WebMediaItem("3", "Acoustic Sessions", "Unplugged"),
    WebMediaItem("4", "Synthwave Drive", "Night Mix"),
    WebMediaItem("5", "Classical Fusion", "Instrumental"),
    WebMediaItem("6", "Indie Discoveries", "Fresh Finds"),
)

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        SangeetWebApp()
    }
}

@Composable
private fun SangeetWebApp() {
    val colorScheme = darkColorScheme(
        primary = Color(0xFF1DB954),
        background = Color(0xFF121212),
        surface = Color(0xFF181818),
        onBackground = Color.White,
        onSurface = Color.White,
    )

    MaterialTheme(colorScheme = colorScheme) {
        var currentRoute by remember { mutableStateOf(WebRoute.Home) }
        var searchQuery by remember { mutableStateOf("") }
        var activeTrack by remember { mutableStateOf<WebMediaItem?>(WebDemoItems.first()) }
        var isPlaying by remember { mutableStateOf(false) }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF121212),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompact = maxWidth < 600.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (!isCompact) {
                            Column(
                                modifier = Modifier
                                    .width(220.dp)
                                    .fillMaxHeight()
                                    .background(Color(0xFF181818))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Sangeet",
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                                WebRoute.entries.forEach { route ->
                                    val selected = route == currentRoute
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selected) Color(0xFF2A2A2A) else Color.Transparent)
                                            .clickable { currentRoute = route }
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = route.label,
                                            color = if (selected) Color.White else Color(0xFFB3B3B3),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            // Persistent TopBar SearchBox
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF242424))
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        if (it.isNotBlank()) currentRoute = WebRoute.Search
                                    },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                                    cursorBrush = SolidColor(Color(0xFF1DB954)),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search songs, artists, albums...",
                                                color = Color(0xFFB3B3B3),
                                                fontSize = 14.sp,
                                            )
                                        }
                                        inner()
                                    },
                                )
                            }

                            val filtered = remember(searchQuery) {
                                val q = searchQuery.trim().lowercase()
                                if (q.isEmpty()) WebDemoItems
                                else WebDemoItems.filter {
                                    it.title.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
                                }
                            }

                            Text(
                                text = when (currentRoute) {
                                    WebRoute.Home -> "Made For You"
                                    WebRoute.Search -> "Search Results"
                                    WebRoute.Library -> "Your Library"
                                    WebRoute.Jam -> "Jam Session"
                                },
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )

                            LazyVerticalGrid(
                                columns = if (isCompact) GridCells.Fixed(2) else GridCells.Adaptive(160.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                items(filtered, key = { it.id }) { item ->
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF181818))
                                            .clickable {
                                                activeTrack = item
                                                isPlaying = true
                                            }
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(0xFF1DB954), Color(0xFF123524)),
                                                    ),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = item.title.take(1),
                                                color = Color.White,
                                                fontSize = 28.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text(
                                            text = item.title,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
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
                                }
                            }
                        }
                    }

                    // Persistent PlayerBar
                    activeTrack?.let { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF181818))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF1DB954)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(track.title.take(1), color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(track.subtitle, color = Color(0xFFB3B3B3), fontSize = 12.sp)
                                }
                            }

                            Button(
                                onClick = { isPlaying = !isPlaying },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1DB954),
                                    contentColor = Color.Black,
                                ),
                            ) {
                                Text(if (isPlaying) "Pause" else "Play")
                            }
                        }
                    }

                    if (isCompact) {
                        NavigationBar(containerColor = Color(0xFF181818)) {
                            WebRoute.entries.forEach { route ->
                                NavigationBarItem(
                                    selected = route == currentRoute,
                                    onClick = { currentRoute = route },
                                    icon = { Text(route.label.take(1), color = Color.White) },
                                    label = { Text(route.label) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
