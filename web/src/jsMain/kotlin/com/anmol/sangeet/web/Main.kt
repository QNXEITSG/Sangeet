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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.w3c.dom.Audio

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
    val thumbnailUrl: String? = null,
)

private sealed interface WebFeedState {
    data object Loading : WebFeedState
    data class Loaded(val items: List<WebMediaItem>) : WebFeedState
    data class Empty(val message: String) : WebFeedState
    data class Error(val message: String) : WebFeedState
}

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        SangeetWebApp()
    }
}

private suspend fun fetchTracksFromApi(query: String): Result<List<WebMediaItem>> = runCatching {
    val encoded = encodeURIComponent(query.trim())
    val resp = window.fetch("/api/search?q=$encoded").await()
    if (!resp.ok) {
        throw IllegalStateException("API error HTTP ${resp.status}")
    }
    val text = resp.text().await()
    val parsed = JSON.parse<dynamic>(text)
    val rawItems = parsed.items as? Array<dynamic> ?: emptyArray()
    rawItems.mapNotNull { item ->
        val id = item.id as? String ?: return@mapNotNull null
        val title = item.title as? String ?: return@mapNotNull null
        val subtitle = (item.subtitle as? String).orEmpty().ifBlank { "YouTube Music" }
        val thumb = item.thumbnailUrl as? String
        WebMediaItem(id = id, title = title, subtitle = subtitle, thumbnailUrl = thumb)
    }
}

private sealed interface StreamTarget {
    data class DirectAudio(val url: String) : StreamTarget
    data class EmbedPlayer(val embedUrl: String) : StreamTarget
}

private suspend fun fetchStreamTarget(videoId: String): Result<StreamTarget> = runCatching {
    val encoded = encodeURIComponent(videoId.trim())
    val resp = window.fetch("/api/stream?id=$encoded").await()
    if (!resp.ok) {
        throw IllegalStateException("Stream error HTTP ${resp.status}")
    }
    val text = resp.text().await()
    val parsed = JSON.parse<dynamic>(text)
    val directUrl = (parsed.url as? String)?.takeIf { it.isNotBlank() }
    if (directUrl != null) {
        return@runCatching StreamTarget.DirectAudio(directUrl)
    }
    val embedUrl = (parsed.embedUrl as? String)?.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("No playable stream")
    StreamTarget.EmbedPlayer(embedUrl)
}

private external fun encodeURIComponent(str: String): String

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
        val scope = rememberCoroutineScope()
        val audioPlayer = remember { Audio() }

        var currentRoute by remember { mutableStateOf(WebRoute.Home) }
        var searchQuery by remember { mutableStateOf("") }
        var refreshEpoch by remember { mutableIntStateOf(0) }
        var feedState by remember { mutableStateOf<WebFeedState>(WebFeedState.Loading) }

        var activeTrack by remember { mutableStateOf<WebMediaItem?>(null) }
        var isPlaying by remember { mutableStateOf(false) }
        var isResolvingAudio by remember { mutableStateOf(false) }
        var playbackError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(searchQuery, refreshEpoch) {
            val trimmed = searchQuery.trim()
            if (trimmed.isNotEmpty()) {
                delay(300L)
            }
            feedState = WebFeedState.Loading
            fetchTracksFromApi(trimmed)
                .onSuccess { items ->
                    feedState = if (items.isEmpty()) {
                        WebFeedState.Empty(
                            if (trimmed.isEmpty()) "No recommendations available"
                            else "No results for \"$trimmed\"",
                        )
                    } else {
                        WebFeedState.Loaded(items)
                    }
                }
                .onFailure { err ->
                    feedState = WebFeedState.Error(err.message ?: "Failed to load tracks")
                }
        }

        fun clearEmbedFrame() {
            document.getElementById("sangeet-embed-player")?.remove()
        }

        fun mountEmbedFrame(embedUrl: String) {
            clearEmbedFrame()
            val iframe = document.createElement("iframe")
            iframe.id = "sangeet-embed-player"
            iframe.setAttribute("src", embedUrl)
            iframe.setAttribute("allow", "autoplay; encrypted-media")
            iframe.setAttribute(
                "style",
                "position:fixed;bottom:84px;right:16px;width:280px;height:158px;border:0;border-radius:12px;z-index:9999;box-shadow:0 8px 24px rgba(0,0,0,0.6);",
            )
            document.body?.appendChild(iframe)
        }

        fun playTrack(item: WebMediaItem) {
            activeTrack = item
            playbackError = null
            isResolvingAudio = true
            isPlaying = false
            audioPlayer.pause()
            clearEmbedFrame()
            scope.launch {
                fetchStreamTarget(item.id)
                    .onSuccess { target ->
                        when (target) {
                            is StreamTarget.DirectAudio -> {
                                audioPlayer.src = target.url
                                audioPlayer.play()
                            }
                            is StreamTarget.EmbedPlayer -> {
                                mountEmbedFrame(target.embedUrl)
                            }
                        }
                        isResolvingAudio = false
                        isPlaying = true
                    }
                    .onFailure { err ->
                        isResolvingAudio = false
                        isPlaying = false
                        playbackError = err.message ?: "Could not play track"
                    }
            }
        }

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

                            when (val state = feedState) {
                                is WebFeedState.Loading -> {
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(color = Color(0xFF1DB954))
                                    }
                                }
                                is WebFeedState.Empty -> {
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(state.message, color = Color(0xFFB3B3B3))
                                    }
                                }
                                is WebFeedState.Error -> {
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(state.message, color = Color(0xFFFCA5A5))
                                        Button(
                                            onClick = { refreshEpoch += 1 },
                                            modifier = Modifier.padding(top = 12.dp),
                                        ) {
                                            Text("Retry")
                                        }
                                    }
                                }
                                is WebFeedState.Loaded -> {
                                    LazyVerticalGrid(
                                        columns = if (isCompact) GridCells.Fixed(2) else GridCells.Adaptive(160.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        items(state.items, key = { it.id }) { item ->
                                            Column(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFF181818))
                                                    .clickable { playTrack(item) }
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
                                                        text = item.title.take(1).uppercase(),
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
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF1DB954)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(track.title.take(1).uppercase(), color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text(
                                        text = track.title,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = playbackError ?: track.subtitle,
                                        color = if (playbackError != null) Color(0xFFFCA5A5) else Color(0xFFB3B3B3),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (isResolvingAudio) return@Button
                                    if (isPlaying) {
                                        audioPlayer.pause()
                                        isPlaying = false
                                    } else if (audioPlayer.src.isNotBlank()) {
                                        audioPlayer.play()
                                        isPlaying = true
                                    } else {
                                        playTrack(track)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1DB954),
                                    contentColor = Color.Black,
                                ),
                            ) {
                                Text(
                                    when {
                                        isResolvingAudio -> "Loading..."
                                        isPlaying -> "Pause"
                                        else -> "Play"
                                    },
                                )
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
