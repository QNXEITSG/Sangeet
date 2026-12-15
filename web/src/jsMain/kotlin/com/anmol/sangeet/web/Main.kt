package com.anmol.sangeet.web

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeViewport
import kotlin.math.abs
import kotlinx.browser.document
import kotlinx.browser.localStorage
import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image as SkiaImage
import org.khronos.webgl.Int8Array
import org.w3c.dom.Audio
import org.w3c.dom.HTMLIFrameElement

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

private data class StreamTarget(
    val directUrl: String?,
    val embedUrl: String?,
)

private val HOME_MOOD_CHIPS = listOf(
    "Top Global Hits" to "Top Hits",
    "Bollywood Romantic Hits" to "Bollywood",
    "Chill Lo-Fi Beats" to "Lo-Fi",
    "Workout Motivation Music" to "Workout",
    "Indie Acoustic" to "Indie",
    "90s Hindi Classics" to "90s Classics",
)

private const val LIKED_STORAGE_KEY = "sangeet_web_liked_v1"
private const val RECENT_STORAGE_KEY = "sangeet_web_recent_v1"
private const val USER_STORAGE_KEY = "sangeet_web_user_v1"
private const val GUEST_STORAGE_KEY = "sangeet_web_guest_v1"
private const val GOOGLE_CLIENT_ID = "755182860612-cs4jtogjn1eu4tsqm882emhe2nh9s01m.apps.googleusercontent.com"

private data class WebUser(
    val name: String,
    val email: String,
    val picture: String? = null,
)

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        SangeetWebApp()
    }
}

private external fun encodeURIComponent(str: String): String

private fun loadStoredItems(key: String): List<WebMediaItem> = runCatching {
    val raw = localStorage.getItem(key) ?: return emptyList()
    val arr = JSON.parse<Array<dynamic>>(raw)
    arr.mapNotNull { item ->
        val id = item.id as? String ?: return@mapNotNull null
        val title = item.title as? String ?: return@mapNotNull null
        val subtitle = (item.subtitle as? String).orEmpty().ifBlank { "YouTube Music" }
        val thumb = item.thumbnailUrl as? String
        WebMediaItem(id, title, subtitle, thumb)
    }
}.getOrElse { emptyList() }

private fun saveStoredItems(key: String, items: List<WebMediaItem>) {
    runCatching {
        val jsArray = items.map { item ->
            val obj: dynamic = js("({})")
            obj.id = item.id
            obj.title = item.title
            obj.subtitle = item.subtitle
            obj.thumbnailUrl = item.thumbnailUrl
            obj
        }.toTypedArray()
        localStorage.setItem(key, JSON.stringify(jsArray))
    }
}

private fun loadStoredUser(): WebUser? = runCatching {
    val raw = localStorage.getItem(USER_STORAGE_KEY) ?: return null
    val parsed = JSON.parse<dynamic>(raw)
    val email = (parsed.email as? String)?.takeIf { it.isNotBlank() } ?: return null
    val name = (parsed.name as? String)?.takeIf { it.isNotBlank() } ?: email
    val picture = parsed.picture as? String
    WebUser(name = name, email = email, picture = picture)
}.getOrNull()

private fun saveStoredUser(user: WebUser) {
    runCatching {
        val obj: dynamic = js("({})")
        obj.name = user.name
        obj.email = user.email
        obj.picture = user.picture
        localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(obj))
    }
}

private suspend fun fetchGoogleUserInfo(accessToken: String): WebUser? = runCatching {
    val headers = js("({})")
    headers.Authorization = "Bearer $accessToken"
    val init = js("({})")
    init.headers = headers
    val resp = window.fetch("https://www.googleapis.com/oauth2/v3/userinfo", init.unsafeCast<org.w3c.fetch.RequestInit>()).await()
    if (!resp.ok) return null
    val parsed = JSON.parse<dynamic>(resp.text().await())
    val email = (parsed.email as? String)?.takeIf { it.isNotBlank() } ?: return null
    val name = (parsed.name as? String)?.takeIf { it.isNotBlank() } ?: email
    val picture = parsed.picture as? String
    WebUser(name = name, email = email, picture = picture)
}.getOrNull()

private fun startGoogleOAuth() {
    val redirectUri = "${window.location.origin}/api/auth/callback"
    val authUrl = buildString {
        append("https://accounts.google.com/o/oauth2/v2/auth")
        append("?client_id=").append(encodeURIComponent(GOOGLE_CLIENT_ID))
        append("&redirect_uri=").append(encodeURIComponent(redirectUri))
        append("&response_type=token")
        append("&scope=").append(encodeURIComponent("openid email profile"))
        append("&prompt=select_account")
    }
    window.location.href = authUrl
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

private suspend fun fetchStreamTarget(videoId: String): Result<StreamTarget> = runCatching {
    val encoded = encodeURIComponent(videoId.trim())
    val resp = window.fetch("/api/stream?id=$encoded").await()
    if (!resp.ok) {
        throw IllegalStateException("Stream error HTTP ${resp.status}")
    }
    val text = resp.text().await()
    val parsed = JSON.parse<dynamic>(text)
    val directUrl = (parsed.url as? String)?.takeIf { it.isNotBlank() }
    val embedUrl = (parsed.embedUrl as? String)?.takeIf { it.isNotBlank() }
    if (directUrl == null && embedUrl == null) {
        throw IllegalStateException("No playable stream")
    }
    StreamTarget(directUrl = directUrl, embedUrl = embedUrl)
}

private suspend fun fetchBitmap(url: String): ImageBitmap? = runCatching {
    val resp = window.fetch(url).await()
    if (!resp.ok) return null
    val buffer = resp.arrayBuffer().await()
    val int8 = Int8Array(buffer)
    val bytes = ByteArray(int8.length) { idx -> int8.asDynamic()[idx] as Byte }
    SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
}.getOrNull()

private fun formatDuration(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0.0) return "0:00"
    val total = seconds.toInt()
    val m = total / 60
    val s = total % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

private fun fallbackGradientFor(seed: String): List<Color> {
    val palettes = listOf(
        listOf(Color(0xFF1DB954), Color(0xFF123524)),
        listOf(Color(0xFF3B82F6), Color(0xFF1E293B)),
        listOf(Color(0xFFEC4899), Color(0xFF4A1D3D)),
        listOf(Color(0xFFF59E0B), Color(0xFF451A03)),
        listOf(Color(0xFF8B5CF6), Color(0xFF2E1065)),
    )
    return palettes[abs(seed.hashCode()) % palettes.size]
}

@Composable
private fun SafeWebArt(
    title: String,
    thumbnailUrl: String?,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(thumbnailUrl) { mutableStateOf(thumbnailUrl?.let { bitmapCache[it] }) }

    LaunchedEffect(thumbnailUrl) {
        if (thumbnailUrl != null && !bitmapCache.containsKey(thumbnailUrl)) {
            val loaded = fetchBitmap(thumbnailUrl)
            bitmapCache[thumbnailUrl] = loaded
            bitmap = loaded
        } else if (thumbnailUrl != null) {
            bitmap = bitmapCache[thumbnailUrl]
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(fallbackGradientFor(title))),
        contentAlignment = Alignment.Center,
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = title.take(1).uppercase(),
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
        }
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
        val scope = rememberCoroutineScope()
        val audioPlayer = remember { Audio() }
        val bitmapCache = remember { mutableStateMapOf<String, ImageBitmap?>() }

        var currentRoute by remember { mutableStateOf(WebRoute.Home) }
        var selectedMoodQuery by remember { mutableStateOf(HOME_MOOD_CHIPS.first().first) }
        var searchQuery by remember { mutableStateOf("") }
        var refreshEpoch by remember { mutableIntStateOf(0) }
        var feedState by remember { mutableStateOf<WebFeedState>(WebFeedState.Loading) }

        var queue by remember { mutableStateOf<List<WebMediaItem>>(emptyList()) }
        var activeTrack by remember { mutableStateOf<WebMediaItem?>(null) }
        var currentEmbedUrl by remember { mutableStateOf<String?>(null) }
        var usingEmbedFallback by remember { mutableStateOf(false) }

        var isPlaying by remember { mutableStateOf(false) }
        var isResolvingAudio by remember { mutableStateOf(false) }
        var playbackError by remember { mutableStateOf<String?>(null) }
        var currentTimeSec by remember { mutableDoubleStateOf(0.0) }
        var durationSec by remember { mutableDoubleStateOf(0.0) }
        var volume by remember { mutableFloatStateOf(0.85f) }
        var isMiniPlayerOpen by remember { mutableStateOf(false) }

        val eqFreqs = remember { listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz") }
        var eqEnabled by remember { mutableStateOf(false) }
        var eqPresetName by remember { mutableStateOf("Flat") }
        var eqBandsDb by remember { mutableStateOf(listOf(0f, 0f, 0f, 0f, 0f)) }

        var likedItems by remember { mutableStateOf(loadStoredItems(LIKED_STORAGE_KEY)) }
        var recentItems by remember { mutableStateOf(loadStoredItems(RECENT_STORAGE_KEY)) }
        var jamRoomCode by remember { mutableStateOf("") }
        var jamStatusText by remember { mutableStateOf("Not connected") }

        var currentUser by remember { mutableStateOf(loadStoredUser()) }
        var isGuest by remember { mutableStateOf(localStorage.getItem(GUEST_STORAGE_KEY) == "true") }
        var authStatusMessage by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            val hash = window.location.hash
            if (hash.contains("access_token=")) {
                val params = hash.removePrefix("#").split("&").associate { pair ->
                    val idx = pair.indexOf('=')
                    if (idx > 0) pair.substring(0, idx) to pair.substring(idx + 1) else pair to ""
                }
                val token = params["access_token"]
                window.history.replaceState(null, "", "/")
                if (!token.isNullOrBlank()) {
                    val user = fetchGoogleUserInfo(token)
                    if (user != null) {
                        currentUser = user
                        isGuest = false
                        localStorage.removeItem(GUEST_STORAGE_KEY)
                        saveStoredUser(user)
                        authStatusMessage = null
                    } else {
                        authStatusMessage = "Could not load Google profile"
                    }
                }
            } else if (window.location.search.contains("auth_error=")) {
                authStatusMessage = "Google sign-in cancelled or failed"
                window.history.replaceState(null, "", "/")
            }
        }

        fun clearEmbedFrame() {
            document.getElementById("sangeet-embed-player")?.remove()
            usingEmbedFallback = false
        }

        fun sendEmbedCommand(func: String, argsJson: String = "[]") {
            val iframe = document.getElementById("sangeet-embed-player") as? HTMLIFrameElement ?: return
            iframe.contentWindow?.postMessage("""{"event":"command","func":"$func","args":$argsJson}""", "*")
        }

        fun mountEmbedFrame(embedUrl: String) {
            clearEmbedFrame()
            val sep = if (embedUrl.contains("?")) "&" else "?"
            val fullUrl = "${embedUrl}${sep}origin=${encodeURIComponent(window.location.origin)}"
            val iframe = document.createElement("iframe") as HTMLIFrameElement
            iframe.id = "sangeet-embed-player"
            iframe.src = fullUrl
            iframe.setAttribute("allow", "autoplay; encrypted-media")
            iframe.setAttribute(
                "style",
                "position:fixed;bottom:96px;right:16px;width:240px;height:135px;border:0;border-radius:12px;z-index:9999;box-shadow:0 8px 24px rgba(0,0,0,0.6);",
            )
            iframe.onload = {
                iframe.contentWindow?.postMessage("""{"event":"listening","id":1}""", "*")
                sendEmbedCommand("setVolume", "[${(volume * 100).toInt().coerceIn(0, 100)}]")
                Unit
            }
            document.body?.appendChild(iframe)
            usingEmbedFallback = true
        }

        fun applyVolume(newVol: Float) {
            val clamped = newVol.coerceIn(0f, 1f)
            volume = clamped
            audioPlayer.volume = clamped.toDouble()
            if (usingEmbedFallback) {
                sendEmbedCommand("setVolume", "[${(clamped * 100).toInt().coerceIn(0, 100)}]")
            }
        }

        fun seekToSec(targetSec: Double) {
            val maxSec = if (durationSec > 0.0) durationSec else (targetSec + 600.0)
            val clamped = targetSec.coerceIn(0.0, maxSec)
            currentTimeSec = clamped
            if (usingEmbedFallback) {
                sendEmbedCommand("seekTo", "[$clamped,true]")
            } else {
                audioPlayer.currentTime = clamped
            }
        }

        fun seekBySec(deltaSec: Double) {
            seekToSec(currentTimeSec + deltaSec)
        }

        fun playTrack(item: WebMediaItem, sourceList: List<WebMediaItem>? = null) {
            if (sourceList != null && sourceList.isNotEmpty()) {
                queue = sourceList
            }
            activeTrack = item
            playbackError = null
            isResolvingAudio = true
            isPlaying = false
            currentTimeSec = 0.0
            durationSec = 0.0
            currentEmbedUrl = null
            audioPlayer.pause()
            audioPlayer.removeAttribute("src")
            clearEmbedFrame()

            val updatedRecent = (listOf(item) + recentItems.filterNot { it.id == item.id }).take(30)
            recentItems = updatedRecent
            saveStoredItems(RECENT_STORAGE_KEY, updatedRecent)

            scope.launch {
                fetchStreamTarget(item.id)
                    .onSuccess { target ->
                        currentEmbedUrl = target.embedUrl
                        val direct = target.directUrl
                        if (direct != null) {
                            audioPlayer.src = direct
                            audioPlayer.volume = volume.toDouble()
                            audioPlayer.play().then(
                                onFulfilled = {
                                    isResolvingAudio = false
                                    isPlaying = true
                                },
                                onRejected = {
                                    if (target.embedUrl != null) {
                                        mountEmbedFrame(target.embedUrl)
                                        isResolvingAudio = false
                                        isPlaying = true
                                    } else {
                                        isResolvingAudio = false
                                        isPlaying = false
                                        playbackError = "Browser blocked autoplay; tap Play"
                                    }
                                },
                            )
                        } else if (target.embedUrl != null) {
                            mountEmbedFrame(target.embedUrl)
                            isResolvingAudio = false
                            isPlaying = true
                        }
                    }
                    .onFailure { err ->
                        isResolvingAudio = false
                        isPlaying = false
                        playbackError = err.message ?: "Could not play track"
                    }
            }
        }

        fun skipRelative(delta: Int) {
            val current = activeTrack ?: return
            if (queue.isEmpty()) return
            val idx = queue.indexOfFirst { it.id == current.id }
            if (idx < 0) return
            val nextIdx = (idx + delta).let {
                when {
                    it >= queue.size -> 0
                    it < 0 -> queue.size - 1
                    else -> it
                }
            }
            playTrack(queue[nextIdx])
        }

        DisposableEffect(audioPlayer) {
            val msgListener: (org.w3c.dom.events.Event) -> Unit = { ev ->
                runCatching {
                    val data = ev.asDynamic().data
                    val json: dynamic = if (data is String) JSON.parse<dynamic>(data) else data
                    if (json != null && json.event == "infoDelivery" && json.info != null) {
                        val info = json.info
                        val ct = info.currentTime as? Double
                        val dur = info.duration as? Double
                        if (ct != null && ct.isFinite()) currentTimeSec = ct
                        if (dur != null && dur.isFinite() && dur > 0.0) durationSec = dur
                    }
                }
            }
            window.addEventListener("message", msgListener)
            audioPlayer.ontimeupdate = {
                currentTimeSec = audioPlayer.currentTime
                if (audioPlayer.duration.isFinite() && audioPlayer.duration > 0.0) {
                    durationSec = audioPlayer.duration
                }
                Unit
            }
            audioPlayer.onloadedmetadata = {
                if (audioPlayer.duration.isFinite() && audioPlayer.duration > 0.0) {
                    durationSec = audioPlayer.duration
                }
                Unit
            }
            audioPlayer.onended = {
                isPlaying = false
                skipRelative(+1)
                Unit
            }
            audioPlayer.onerror = { _, _, _, _, _ ->
                val fallback = currentEmbedUrl
                if (fallback != null && !usingEmbedFallback) {
                    mountEmbedFrame(fallback)
                    isResolvingAudio = false
                    isPlaying = true
                } else {
                    isResolvingAudio = false
                    isPlaying = false
                    playbackError = "Stream unavailable"
                }
                Unit
            }
            onDispose {
                window.removeEventListener("message", msgListener)
                audioPlayer.pause()
                clearEmbedFrame()
            }
        }

        LaunchedEffect(searchQuery, selectedMoodQuery, refreshEpoch) {
            val trimmed = searchQuery.trim()
            val effectiveQuery = if (trimmed.isNotEmpty()) {
                delay(300L)
                trimmed
            } else {
                selectedMoodQuery
            }
            feedState = WebFeedState.Loading
            fetchTracksFromApi(effectiveQuery)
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

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF121212),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isCompact = maxWidth < 640.dp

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

                                Spacer(modifier = Modifier.weight(1f))

                                // Account / Google Auth + Guest Mode card
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF222222))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val user = currentUser
                                    if (user != null) {
                                        Text(
                                            text = user.name,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = user.email,
                                            color = Color(0xFFB3B3B3),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                currentUser = null
                                                localStorage.removeItem(USER_STORAGE_KEY)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Sign out", fontSize = 12.sp)
                                        }
                                    } else {
                                        Text(
                                            text = if (isGuest) "Guest Mode" else "Sign in to Sangeet",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        authStatusMessage?.let { msg ->
                                            Text(msg, color = Color(0xFFFCA5A5), fontSize = 11.sp)
                                        }
                                        Button(
                                            onClick = { startGoogleOAuth() },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF1DB954),
                                                contentColor = Color.Black,
                                            ),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Google Sign-In", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (!isGuest) {
                                            OutlinedButton(
                                                onClick = {
                                                    isGuest = true
                                                    localStorage.setItem(GUEST_STORAGE_KEY, "true")
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text("Continue as Guest", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (isCompact) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Sangeet", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    val user = currentUser
                                    if (user != null) {
                                        TextButton(
                                            onClick = {
                                                currentUser = null
                                                localStorage.removeItem(USER_STORAGE_KEY)
                                            },
                                        ) {
                                            Text("${user.name.substringBefore(" ")} • Sign out", color = Color(0xFF1DB954), fontSize = 12.sp)
                                        }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (!isGuest) {
                                                OutlinedButton(
                                                    onClick = {
                                                        isGuest = true
                                                        localStorage.setItem(GUEST_STORAGE_KEY, "true")
                                                    },
                                                ) {
                                                    Text("Guest", fontSize = 11.sp)
                                                }
                                            }
                                            Button(
                                                onClick = { startGoogleOAuth() },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF1DB954),
                                                    contentColor = Color.Black,
                                                ),
                                            ) {
                                                Text("Google", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }

                            // Persistent TopBar SearchBox with clear button
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF242424))
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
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
                                if (searchQuery.isNotEmpty()) {
                                    Text(
                                        text = "Clear",
                                        color = Color(0xFFB3B3B3),
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .clickable {
                                                searchQuery = ""
                                                if (currentRoute == WebRoute.Search) currentRoute = WebRoute.Home
                                            }
                                            .padding(start = 8.dp),
                                    )
                                }
                            }

                            when (currentRoute) {
                                WebRoute.Home, WebRoute.Search -> {
                                    if (currentRoute == WebRoute.Home && searchQuery.isBlank()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            HOME_MOOD_CHIPS.forEach { (queryValue, label) ->
                                                val selected = selectedMoodQuery == queryValue
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { selectedMoodQuery = queryValue },
                                                    label = { Text(label) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = Color(0xFF1DB954),
                                                        selectedLabelColor = Color.Black,
                                                    ),
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = if (currentRoute == WebRoute.Search && searchQuery.isNotBlank()) {
                                            "Results for \"$searchQuery\""
                                        } else {
                                            "Made For You"
                                        },
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                    )

                                    TrackGridSection(
                                        feedState = feedState,
                                        isCompact = isCompact,
                                        activeTrackId = activeTrack?.id,
                                        bitmapCache = bitmapCache,
                                        onRetry = { refreshEpoch += 1 },
                                        onTrackClick = { item, allItems -> playTrack(item, allItems) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                WebRoute.Library -> {
                                    Text(
                                        text = "Liked & Recently Played",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val libraryItems = (likedItems + recentItems).distinctBy { it.id }
                                    val libState = if (libraryItems.isEmpty()) {
                                        WebFeedState.Empty("Play or like songs to build your Library.")
                                    } else {
                                        WebFeedState.Loaded(libraryItems)
                                    }
                                    TrackGridSection(
                                        feedState = libState,
                                        isCompact = isCompact,
                                        activeTrackId = activeTrack?.id,
                                        bitmapCache = bitmapCache,
                                        onRetry = {},
                                        onTrackClick = { item, allItems -> playTrack(item, allItems) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                WebRoute.Jam -> {
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(
                                            text = "Jam Together",
                                            color = Color.White,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Join a Sangeet Jam room from Android or Windows Desktop, or enter a room code below.",
                                            color = Color(0xFFB3B3B3),
                                            fontSize = 14.sp,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF242424))
                                                .padding(14.dp),
                                        ) {
                                            BasicTextField(
                                                value = jamRoomCode,
                                                onValueChange = { jamRoomCode = it.uppercase().take(12) },
                                                singleLine = true,
                                                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                                                cursorBrush = SolidColor(Color(0xFF1DB954)),
                                                modifier = Modifier.fillMaxWidth(),
                                                decorationBox = { inner ->
                                                    if (jamRoomCode.isEmpty()) {
                                                        Text("Enter Jam Room Code (e.g. SANGEET-42)", color = Color(0xFF8E8E8E))
                                                    }
                                                    inner()
                                                },
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = {
                                                    jamStatusText = if (jamRoomCode.isBlank()) {
                                                        "Enter a valid room code first."
                                                    } else {
                                                        "Ready for room $jamRoomCode — start playback on host to sync."
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF1DB954),
                                                    contentColor = Color.Black,
                                                ),
                                            ) {
                                                Text("Join Room")
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    jamRoomCode = ""
                                                    jamStatusText = "Not connected"
                                                },
                                            ) {
                                                Text("Leave")
                                            }
                                        }
                                        Text(jamStatusText, color = Color(0xFF1DB954), fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Persistent PlayerBar with Seek, Prev/Next, Like, Volume
                    activeTrack?.let { track ->
                        val isLiked = likedItems.any { it.id == track.id }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF181818))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            if (durationSec > 0.0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(formatDuration(currentTimeSec), color = Color(0xFFB3B3B3), fontSize = 11.sp)
                                    Slider(
                                        value = currentTimeSec.toFloat().coerceIn(0f, durationSec.toFloat()),
                                        onValueChange = { pos -> seekToSec(pos.toDouble()) },
                                        valueRange = 0f..durationSec.toFloat().coerceAtLeast(1f),
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color(0xFF1DB954),
                                            activeTrackColor = Color(0xFF1DB954),
                                        ),
                                        modifier = Modifier.weight(1f).height(24.dp),
                                    )
                                    Text(formatDuration(durationSec), color = Color(0xFFB3B3B3), fontSize = 11.sp)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { isMiniPlayerOpen = true },
                                ) {
                                    SafeWebArt(
                                        title = track.title,
                                        thumbnailUrl = track.thumbnailUrl,
                                        bitmapCache = bitmapCache,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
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
                                    TextButton(
                                        onClick = {
                                            val updated = if (isLiked) {
                                                likedItems.filterNot { it.id == track.id }
                                            } else {
                                                listOf(track) + likedItems
                                            }
                                            likedItems = updated
                                            saveStoredItems(LIKED_STORAGE_KEY, updated)
                                        },
                                    ) {
                                        Text(
                                            text = if (isLiked) "♥" else "♡",
                                            color = if (isLiked) Color(0xFF1DB954) else Color(0xFFB3B3B3),
                                            fontSize = 18.sp,
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (!isCompact) {
                                        TextButton(onClick = { skipRelative(-1) }) { Text("Prev", color = Color.White, fontSize = 12.sp) }
                                        TextButton(onClick = { seekBySec(-10.0) }) { Text("-10s", color = Color(0xFFB3B3B3), fontSize = 12.sp) }
                                    }
                                    Button(
                                        onClick = {
                                            if (isResolvingAudio) return@Button
                                            if (usingEmbedFallback) {
                                                if (isPlaying) {
                                                    sendEmbedCommand("pauseVideo")
                                                    isPlaying = false
                                                } else {
                                                    sendEmbedCommand("playVideo")
                                                    isPlaying = true
                                                }
                                            } else if (isPlaying) {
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
                                    if (!isCompact) {
                                        TextButton(onClick = { seekBySec(+10.0) }) { Text("+10s", color = Color(0xFFB3B3B3), fontSize = 12.sp) }
                                    }
                                    TextButton(onClick = { skipRelative(+1) }) { Text("Next", color = Color.White, fontSize = 12.sp) }
                                    TextButton(onClick = { isMiniPlayerOpen = true }) { Text("Mini", color = Color(0xFF1DB954), fontSize = 12.sp) }
                                    if (!isCompact) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Slider(
                                            value = volume,
                                            onValueChange = { applyVolume(it) },
                                            valueRange = 0f..1f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color(0xFF1DB954),
                                            ),
                                            modifier = Modifier.width(84.dp),
                                        )
                                    }
                                }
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

                // Expanded Mini Player / Now Playing with Seek, +/-10s, Prev/Next, Volume & Equalizer
                val miniTrack = activeTrack
                if (isMiniPlayerOpen && miniTrack != null) {
                    val isLiked = likedItems.any { it.id == miniTrack.id }
                    val eqPresets = mapOf(
                        "Flat" to listOf(0f, 0f, 0f, 0f, 0f),
                        "Bass Boost" to listOf(6f, 4f, 0f, 0f, 0f),
                        "Vocal" to listOf(-2f, 1f, 4f, 3f, 0f),
                        "Rock" to listOf(4f, 2f, -1f, 3f, 4f),
                        "Pop" to listOf(-1f, 2f, 3f, 1f, 2f),
                        "Electronic" to listOf(5f, 3f, -1f, 2f, 4f),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(fallbackGradientFor(miniTrack.title) + Color(0xFF121212)))
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Now Playing (Mini Player)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = { isMiniPlayerOpen = false }) {
                                Text("Minimize")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SafeWebArt(
                                title = miniTrack.title,
                                thumbnailUrl = miniTrack.thumbnailUrl,
                                bitmapCache = bitmapCache,
                                modifier = Modifier.size(96.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(miniTrack.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(miniTrack.subtitle, color = Color(0xFFD4D4D8), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                TextButton(
                                    onClick = {
                                        val updated = if (isLiked) likedItems.filterNot { it.id == miniTrack.id } else listOf(miniTrack) + likedItems
                                        likedItems = updated
                                        saveStoredItems(LIKED_STORAGE_KEY, updated)
                                    },
                                ) {
                                    Text(if (isLiked) "♥ Liked" else "♡ Like", color = if (isLiked) Color(0xFF1DB954) else Color.White)
                                }
                            }
                        }

                        // Seek bar
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Slider(
                                value = currentTimeSec.toFloat().coerceIn(0f, durationSec.toFloat().coerceAtLeast(1f)),
                                onValueChange = { seekToSec(it.toDouble()) },
                                valueRange = 0f..durationSec.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(thumbColor = Color(0xFF1DB954), activeTrackColor = Color(0xFF1DB954)),
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatDuration(currentTimeSec), color = Color(0xFFD4D4D8), fontSize = 12.sp)
                                Text(if (durationSec > 0) formatDuration(durationSec) else "--:--", color = Color(0xFFD4D4D8), fontSize = 12.sp)
                            }
                        }

                        // Transport: Prev, -10s, Play/Pause, +10s, Next
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(onClick = { skipRelative(-1) }) { Text("Prev") }
                            OutlinedButton(onClick = { seekBySec(-10.0) }) { Text("-10s") }
                            Button(
                                onClick = {
                                    if (isResolvingAudio) return@Button
                                    if (usingEmbedFallback) {
                                        if (isPlaying) { sendEmbedCommand("pauseVideo"); isPlaying = false }
                                        else { sendEmbedCommand("playVideo"); isPlaying = true }
                                    } else if (isPlaying) {
                                        audioPlayer.pause(); isPlaying = false
                                    } else if (audioPlayer.src.isNotBlank()) {
                                        audioPlayer.play(); isPlaying = true
                                    } else {
                                        playTrack(miniTrack)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1DB954), contentColor = Color.Black),
                            ) {
                                Text(if (isResolvingAudio) "Loading..." else if (isPlaying) "Pause" else "Play")
                            }
                            OutlinedButton(onClick = { seekBySec(+10.0) }) { Text("+10s") }
                            OutlinedButton(onClick = { skipRelative(+1) }) { Text("Next") }
                        }

                        // Volume
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Volume", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Slider(
                                value = volume,
                                onValueChange = { applyVolume(it) },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF1DB954)),
                                modifier = Modifier.weight(1f),
                            )
                            Text("${(volume * 100).toInt()}%", color = Color(0xFFD4D4D8), fontSize = 12.sp)
                        }

                        // Equalizer
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF181818).copy(alpha = 0.92f))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Equalizer ($eqPresetName)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                OutlinedButton(onClick = { eqEnabled = !eqEnabled }) {
                                    Text(if (eqEnabled) "EQ: ON" else "EQ: OFF")
                                }
                            }
                            if (usingEmbedFallback) {
                                Text(
                                    "Playing via YouTube Embed fallback — browser restricts DSP EQ on cross-origin embeds; volume & seek work.",
                                    color = Color(0xFFB3B3B3),
                                    fontSize = 11.sp,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                eqPresets.forEach { (name, gains) ->
                                    FilterChip(
                                        selected = eqPresetName == name,
                                        onClick = {
                                            eqPresetName = name
                                            eqBandsDb = gains
                                            eqEnabled = true
                                        },
                                        label = { Text(name, fontSize = 11.sp) },
                                    )
                                }
                            }
                            eqBandsDb.forEachIndexed { idx, gain ->
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Text(eqFreqs[idx], color = Color(0xFFB3B3B3), fontSize = 11.sp, modifier = Modifier.width(56.dp))
                                    Slider(
                                        value = gain,
                                        onValueChange = { v ->
                                            eqPresetName = "Custom"
                                            eqBandsDb = eqBandsDb.toMutableList().also { it[idx] = v }
                                        },
                                        valueRange = -12f..12f,
                                        enabled = eqEnabled,
                                        colors = SliderDefaults.colors(thumbColor = Color(0xFF1DB954), activeTrackColor = Color(0xFF1DB954)),
                                        modifier = Modifier.weight(1f).height(26.dp),
                                    )
                                    Text("${gain.toInt()} dB", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackGridSection(
    feedState: WebFeedState,
    isCompact: Boolean,
    activeTrackId: String?,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    onRetry: () -> Unit,
    onTrackClick: (WebMediaItem, List<WebMediaItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (feedState) {
        is WebFeedState.Loading -> {
            Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF1DB954))
            }
        }
        is WebFeedState.Empty -> {
            Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(feedState.message, color = Color(0xFFB3B3B3))
            }
        }
        is WebFeedState.Error -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(feedState.message, color = Color(0xFFFCA5A5))
                Button(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) {
                    Text("Retry")
                }
            }
        }
        is WebFeedState.Loaded -> {
            LazyVerticalGrid(
                columns = if (isCompact) GridCells.Fixed(2) else GridCells.Adaptive(164.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = modifier,
            ) {
                items(feedState.items, key = { it.id }) { item ->
                    val isActive = item.id == activeTrackId
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isActive) Color(0xFF262626) else Color(0xFF181818))
                            .clickable { onTrackClick(item, feedState.items) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafeWebArt(
                            title = item.title,
                            thumbnailUrl = item.thumbnailUrl,
                            bitmapCache = bitmapCache,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        )
                        Text(
                            text = item.title,
                            color = if (isActive) Color(0xFF1DB954) else Color.White,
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
