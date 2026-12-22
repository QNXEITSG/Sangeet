package com.anmol.sangeet.web

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import com.anmol.sangeet.web.together.TogetherRole
import com.anmol.sangeet.web.together.TogetherSessionState
import com.anmol.sangeet.web.together.V2026ListenTogetherClient
import com.anmol.sangeet.web.together.V2026ListenTogetherScreen
import com.anmol.sangeet.web.profile.V2026ProfileScreen
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeViewport
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.browser.document
import kotlinx.browser.localStorage
import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.anmol.sangeet.web.home.Sangeet2026HomeScreen
import com.anmol.sangeet.web.nav.V2026BottomNavigation
import com.anmol.sangeet.web.nav.V2026NavDestination
import com.anmol.sangeet.web.player.V2026MiniPlayer
import com.anmol.sangeet.web.player.V2026NowPlayingScreen
import com.anmol.sangeet.web.theme.LocalSangeet2026Tokens
import com.anmol.sangeet.web.theme.Sangeet2026StyleGuideScreen
import com.anmol.sangeet.web.theme.Sangeet2026ThemeProvider
import com.anmol.sangeet.web.theme.WebActivePalette
import com.anmol.sangeet.web.theme.readSangeet2026GateFromUrl
import com.anmol.sangeet.web.theme.rememberLightPastelPalette
import com.anmol.sangeet.web.theme.sangeet2026MaterialColorScheme
import com.anmol.sangeet.web.theme.sangeet2026NavBarItemColors
import org.jetbrains.skia.Image as SkiaImage
import org.khronos.webgl.Int8Array
import org.w3c.dom.Audio
import org.w3c.dom.HTMLIFrameElement

// --- Winter Theme Tokens (matched to Reference Mockup + Winter Crystal) ---
private object WebWinter {
    val BgBrush = Brush.verticalGradient(listOf(Color(0xFF1B2329), Color(0xFF141B20), Color(0xFF0E1317)))
    val AmberBrush = Brush.horizontalGradient(listOf(Color(0xFFFFB300), Color(0xFFFF6F00)))
    val Amber = Color(0xFFFFB300)
    val IceHighlight = Color(0xFFDDF8FF)
    val GlassFill = Color(0xFF1E262C).copy(alpha = 0.85f)
    val GlassMuted = Color(0xFF232B30).copy(alpha = 0.78f)
    val BorderStart = Color.White.copy(alpha = 0.28f)
    val BorderEnd = Color.White.copy(alpha = 0.06f)
    val UnreadDot = Color(0xFFFF3B30)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF9AA7B0)
}

// --- Single Source of Truth for Credits (Roadmap 2.5 U6) ---
private object WebCredits {
    const val BRAND_NAME = "Vidya"
    const val DEV_NAME = "Anmol Srivastava"
    const val DEV_ROLE = "Developer"
    const val DEV_GITHUB_HANDLE = "QNXEITSG"
    const val DEV_GITHUB_URL = "https://github.com/QNXEITSG"
    const val DEV_REPO_URL = "https://github.com/QNXEITSG/Sangeet"
    const val DEV_IG_HANDLE = "this.is.rishav"
    const val DEV_IG_URL = "https://www.instagram.com/this.is.rishav"
    const val CONTRIB_NAME = "Sachin Vishwakarma"
    const val CONTRIB_ROLE = "Contributor"
    const val CONTRIB_IG_HANDLE = "pvt_sachin_vishwakarma"
    const val CONTRIB_IG_URL = "https://www.instagram.com/pvt_sachin_vishwakarma"
}

private enum class WebRoute(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Jam("Jam"),
    Developers("Developers"),
}

internal data class WebMediaItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
)

internal sealed interface WebFeedState {
    data object Loading : WebFeedState
    data class Loaded(val items: List<WebMediaItem>) : WebFeedState
    data class Empty(val message: String) : WebFeedState
    data class Error(val message: String) : WebFeedState
}

private data class StreamTarget(
    val directUrl: String?,
    val embedUrl: String?,
)

internal data class WebLyricLine(
    val startSec: Double,
    val text: String,
)

internal data class WebLyricsState(
    val lines: List<WebLyricLine> = emptyList(),
    val isSynced: Boolean = false,
    val isInstrumental: Boolean = false,
    val source: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

private fun parseLrcToWebLines(syncedLrc: String?, plainText: String?, source: String): WebLyricsState {
    if (!syncedLrc.isNullOrBlank()) {
        val regex = Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\](.*)$""")
        val parsed = syncedLrc.lines().mapNotNull { raw ->
            val m = regex.matchEntire(raw.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toDoubleOrNull() ?: 0.0
            val sec = m.groupValues[2].toDoubleOrNull() ?: 0.0
            val fracStr = m.groupValues[3]
            val frac = when (fracStr.length) {
                0 -> 0.0
                1 -> (fracStr.toDoubleOrNull() ?: 0.0) / 10.0
                2 -> (fracStr.toDoubleOrNull() ?: 0.0) / 100.0
                else -> (fracStr.take(3).toDoubleOrNull() ?: 0.0) / 1000.0
            }
            val text = m.groupValues[4].trim()
            if (text.isEmpty()) null else WebLyricLine(min * 60.0 + sec + frac, text)
        }
        if (parsed.isNotEmpty()) return WebLyricsState(parsed, isSynced = true, source = source)
    }
    if (!plainText.isNullOrBlank()) {
        val lines = plainText.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { WebLyricLine(0.0, it) }
        if (lines.isNotEmpty()) return WebLyricsState(lines, isSynced = false, source = source)
    }
    return WebLyricsState(emptyList(), isSynced = false, source = "none")
}

private suspend fun fetchLyricsFromApi(title: String, artist: String): WebLyricsState = runCatching {
    val resp = window.fetch("/api/lyrics?title=${encodeURIComponent(title)}&artist=${encodeURIComponent(artist)}").await()
    if (!resp.ok) return WebLyricsState(errorMessage = "Could not load lyrics (HTTP ${resp.status})")
    val parsed = JSON.parse<dynamic>(resp.text().await())
    val synced = parsed.syncedLyrics as? String
    val plain = parsed.plainLyrics as? String
    val instrumental = (parsed.instrumental as? Boolean) ?: false
    val source = (parsed.source as? String).orEmpty()
    if (instrumental && synced.isNullOrBlank() && plain.isNullOrBlank()) {
        WebLyricsState(emptyList(), isSynced = false, isInstrumental = true, source = source)
    } else {
        parseLrcToWebLines(synced, plain, source)
    }
}.getOrElse { WebLyricsState(errorMessage = "Could not load lyrics. Check your connection and retry.") }

private data class WebUser(
    val name: String,
    val email: String,
    val picture: String? = null,
)

private val HOME_MOOD_CHIPS = listOf(
    "Classic Hits" to "Classic",
    "90s Hits" to "90s",
    "Modern Pop Hits" to "Modern",
    "Indie Acoustic" to "Indie",
    "Chill Lo-Fi Beats" to "Chill",
    "Bollywood Romantic Hits" to "Bollywood",
)

private const val LIKED_STORAGE_KEY = "sangeet_web_liked_v1"
private const val RECENT_STORAGE_KEY = "sangeet_web_recent_v1"
private const val USER_STORAGE_KEY = "sangeet_web_user_v1"
private const val AVATAR_STORAGE_KEY = "sangeet_web_avatar_v1"
private const val GUEST_STORAGE_KEY = "sangeet_web_guest_v1"
private const val RATINGS_STORAGE_KEY = "sangeet_web_ratings_v1"
private const val GOOGLE_CLIENT_ID = "755182860612-cs4jtogjn1eu4tsqm882emhe2nh9s01m.apps.googleusercontent.com"

private fun pickAvatarImage(onLoaded: (String) -> Unit) {
    val input = document.createElement("input").asDynamic()
    input.type = "file"
    input.accept = "image/*"
    input.onchange = {
        val file = input.files?.item(0)
        if (file != null) {
            val reader = js("new FileReader()")
            reader.onload = {
                val dataUrl = reader.result as? String
                if (!dataUrl.isNullOrBlank()) {
                    onLoaded(dataUrl)
                }
            }
            reader.readAsDataURL(file)
        }
    }
    input.click()
}

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        SangeetWebApp()
    }
}

private external fun encodeURIComponent(str: String): String

private fun openExternalLink(url: String) {
    val opened = window.open(url, "_blank", "noopener,noreferrer")
    if (opened == null) {
        runCatching { window.navigator.clipboard.writeText(url) }
    }
}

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

private fun loadRatingsMap(): Map<String, Int> = runCatching {
    val raw = localStorage.getItem(RATINGS_STORAGE_KEY) ?: return emptyMap()
    val obj = JSON.parse<dynamic>(raw)
    val keys = js("Object.keys")(obj) as Array<String>
    keys.associateWith { k -> (obj[k] as? Number)?.toInt() ?: 0 }
}.getOrElse { emptyMap() }

private fun saveRatingsMap(map: Map<String, Int>) {
    runCatching {
        val obj: dynamic = js("({})")
        map.forEach { (k, v) -> obj[k] = v }
        localStorage.setItem(RATINGS_STORAGE_KEY, JSON.stringify(obj))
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
    if (!resp.ok) throw IllegalStateException("API error HTTP ${resp.status}")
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
    if (!resp.ok) throw IllegalStateException("Stream error HTTP ${resp.status}")
    val text = resp.text().await()
    val parsed = JSON.parse<dynamic>(text)
    val directUrl = (parsed.url as? String)?.takeIf { it.isNotBlank() }
    val embedUrl = (parsed.embedUrl as? String)?.takeIf { it.isNotBlank() }
    if (directUrl == null && embedUrl == null) throw IllegalStateException("No playable stream")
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

internal fun formatDuration(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0.0) return "0:00"
    val total = seconds.toInt()
    val m = total / 60
    val s = total % 60
    return "$m:${s.toString().padStart(2, '0')}"
}

private fun fallbackGradientFor(seed: String): List<Color> {
    val palettes = listOf(
        listOf(Color(0xFF0EA5E9), Color(0xFF0F172A)),
        listOf(Color(0xFF1DB954), Color(0xFF0B2919)),
        listOf(Color(0xFFF59E0B), Color(0xFF451A03)),
        listOf(Color(0xFF8B5CF6), Color(0xFF2E1065)),
        listOf(Color(0xFFEC4899), Color(0xFF4A1D3D)),
    )
    return palettes[abs(seed.hashCode()) % palettes.size]
}

@Composable
internal fun BellVectorIcon(color: Color = Color.White, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            cubicTo(w * 0.28f, h * 0.12f, w * 0.22f, h * 0.35f, w * 0.22f, h * 0.58f)
            lineTo(w * 0.14f, h * 0.74f)
            lineTo(w * 0.86f, h * 0.74f)
            lineTo(w * 0.78f, h * 0.58f)
            cubicTo(w * 0.78f, h * 0.35f, w * 0.72f, h * 0.12f, w * 0.5f, h * 0.12f)
            close()
        }
        drawPath(path, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        drawArc(color, 0f, 180f, false, topLeft = Offset(w * 0.38f, h * 0.76f), size = Size(w * 0.24f, h * 0.14f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
internal fun SearchVectorIcon(color: Color = Color.White, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(19.dp)) {
        val r = size.minDimension * 0.32f
        val c = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color, radius = r, center = c, style = Stroke(1.7.dp.toPx()))
        drawLine(color, start = Offset(c.x + r * 0.72f, c.y + r * 0.72f), end = Offset(size.width * 0.88f, size.height * 0.88f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
internal fun PlayVectorIcon(color: Color = Color.White, sizeDp: Dp = 14.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.50f)
            lineTo(w * 0.24f, h * 0.86f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
internal fun PauseVectorIcon(color: Color = Color.White, sizeDp: Dp = 14.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        val barW = w * 0.24f
        drawRoundRect(color, topLeft = Offset(w * 0.18f, h * 0.16f), size = Size(barW, h * 0.68f), cornerRadius = CornerRadius(2f, 2f))
        drawRoundRect(color, topLeft = Offset(w * 0.58f, h * 0.16f), size = Size(barW, h * 0.68f), cornerRadius = CornerRadius(2f, 2f))
    }
}

@Composable
internal fun PrevVectorIcon(color: Color = Color.White, sizeDp: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        drawRect(color, topLeft = Offset(w * 0.16f, h * 0.22f), size = Size(w * 0.12f, h * 0.56f))
        val path = Path().apply {
            moveTo(w * 0.82f, h * 0.20f)
            lineTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.82f, h * 0.80f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
internal fun NextVectorIcon(color: Color = Color.White, sizeDp: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.20f)
            lineTo(w * 0.66f, h * 0.50f)
            lineTo(w * 0.18f, h * 0.80f)
            close()
        }
        drawPath(path, color)
        drawRect(color, topLeft = Offset(w * 0.72f, h * 0.22f), size = Size(w * 0.12f, h * 0.56f))
    }
}

@Composable
internal fun HeartVectorIcon(filled: Boolean, color: Color, sizeDp: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.84f)
            cubicTo(w * 0.14f, h * 0.60f, w * 0.10f, h * 0.30f, w * 0.28f, h * 0.20f)
            cubicTo(w * 0.40f, h * 0.14f, w * 0.50f, h * 0.26f, w * 0.50f, h * 0.32f)
            cubicTo(w * 0.50f, h * 0.26f, w * 0.60f, h * 0.14f, w * 0.72f, h * 0.20f)
            cubicTo(w * 0.90f, h * 0.30f, w * 0.86f, h * 0.60f, w * 0.50f, h * 0.84f)
            close()
        }
        if (filled) drawPath(path, color) else drawPath(path, color, style = Stroke(1.8.dp.toPx()))
    }
}

@Composable
internal fun StarVectorIcon(filled: Boolean, color: Color, sizeDp: Dp = 15.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val cx = size.width / 2f; val cy = size.height / 2f
        val outer = size.minDimension * 0.46f
        val inner = outer * 0.42f
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val angle = (-PI / 2.0) + i * (PI / 5.0)
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (filled) drawPath(path, color) else drawPath(path, color, style = Stroke(1.3.dp.toPx()))
    }
}

@Composable
private fun BackChevronIcon(color: Color = Color.White, sizeDp: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w * 0.65f, h * 0.20f)
            lineTo(w * 0.32f, h * 0.50f)
            lineTo(w * 0.65f, h * 0.80f)
        }
        drawPath(p, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
internal fun DownChevronIcon(color: Color = Color.White, sizeDp: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w * 0.20f, h * 0.35f)
            lineTo(w * 0.50f, h * 0.65f)
            lineTo(w * 0.80f, h * 0.35f)
        }
        drawPath(p, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun EqBarsIcon(color: Color = Color.White, sizeDp: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        drawLine(color, Offset(w * 0.22f, h * 0.78f), Offset(w * 0.22f, h * 0.34f), 2.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.78f), Offset(w * 0.50f, h * 0.20f), 2.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(w * 0.78f, h * 0.78f), Offset(w * 0.78f, h * 0.44f), 2.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
internal fun VerifiedBadgeIcon(sizeDp: Dp = 13.dp) {
    val p = LocalWebPalette.current
    Canvas(modifier = Modifier.size(sizeDp)) {
        drawCircle(p.accent, radius = size.minDimension * 0.46f)
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.28f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.68f)
            lineTo(w * 0.74f, h * 0.34f)
        }
        drawPath(path, p.onAccent, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
internal fun ArrowRightIcon(color: Color = Color.White, sizeDp: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width; val h = size.height
        drawLine(color, Offset(w * 0.14f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), 1.8.dp.toPx(), StrokeCap.Round)
        val p = Path().apply {
            moveTo(w * 0.58f, h * 0.26f)
            lineTo(w * 0.84f, h * 0.50f)
            lineTo(w * 0.58f, h * 0.74f)
        }
        drawPath(p, color, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun WinterGlassBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalWebPalette.current
    val border = Brush.linearGradient(listOf(p.borderStart, p.borderEnd))
    Box(
        modifier = modifier
            .clip(shape)
            .background(p.surfaceFill)
            .border(1.dp, border, shape),
        content = content,
    )
}

@Composable
private fun WebCrystalButton(
    onClick: () -> Unit,
    size: Dp = 56.dp,
    isPlaying: Boolean = false,
    isPrimary: Boolean = true,
    trackSeed: String = "",
    icon: @Composable () -> Unit,
) {
    val rotation = if (isPrimary && isPlaying) {
        val transition = rememberInfiniteTransition(label = "webCrystal")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart),
            label = "webCrystalDeg",
        )
        deg
    } else {
        0f
    }

    val p = LocalWebPalette.current
    WinterGlassBox(
        modifier = Modifier
            .size(size)
            .clickable(onClick = onClick),
        shape = CircleShape,
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f).align(Alignment.Center)) {
            val r = this.size.minDimension * 0.45f
            val angleRad = (60.0 * PI / 180.0).toFloat()
            val dx = sin(angleRad)
            val dy = cos(angleRad)
            val arm = Path().apply {
                moveTo(0f, 0f)
                lineTo(0f, -r)
                val branchY = -r * 0.55f
                val branchLen = r * 0.28f
                moveTo(0f, branchY)
                lineTo(-branchLen * dx, branchY - branchLen * dy)
                moveTo(0f, branchY)
                lineTo(branchLen * dx, branchY - branchLen * dy)
            }
            for (i in 0 until 6) {
                rotate(rotation + i * 60f, pivot = center) {
                    val path = Path().apply { addPath(arm, center) }
                    drawPath(
                        path,
                        if (p.isLight) p.crystalStroke
                        else Color.White.copy(alpha = if (isPrimary) 0.50f else 0.30f),
                        style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }
        Box(modifier = Modifier.align(Alignment.Center)) { icon() }
    }
}

@Composable
internal fun SafeWebArt(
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

    val p = LocalWebPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(p.artFallbackGradient(title))),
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
            Text(title.take(1).uppercase(), color = p.artFallbackText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun legacyDarkPalette(): WebActivePalette = WebActivePalette(
    isLight = false,
    bgBrush = WebWinter.BgBrush,
    sidebarBg = Color(0xFF0C171C),
    bottomNavBg = Color(0xFF0C171C),
    accent = WebWinter.Amber,
    accentAccessible = WebWinter.Amber,
    onAccent = Color.Black,
    onAccentAccessible = Color.Black,
    accentBrush = WebWinter.AmberBrush,
    highlight = WebWinter.IceHighlight,
    surfaceFill = WebWinter.GlassFill,
    surfaceMuted = WebWinter.GlassMuted,
    borderStart = WebWinter.BorderStart,
    borderEnd = WebWinter.BorderEnd,
    unreadDot = WebWinter.UnreadDot,
    textPrimary = WebWinter.TextPrimary,
    textSecondary = WebWinter.TextSecondary,
    selectedNavBg = WebWinter.GlassFill,
    selectedNavText = WebWinter.IceHighlight,
    chipSelectedBg = Brush.horizontalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF6F00))),
    chipSelectedBorder = Color(0xFFFFE082),
    chipSelectedText = Color.White,
    chipUnselectedBg = Brush.horizontalGradient(listOf(WebWinter.GlassMuted, WebWinter.GlassMuted)),
    chipUnselectedText = WebWinter.TextSecondary,
    playCircleBg = Color.White,
    playCircleIcon = WebWinter.Amber,
    crystalStroke = Color.White.copy(alpha = 0.50f),
    waveformUnplayed = Color.White.copy(alpha = 0.25f),
    waveformPlayed = WebWinter.Amber,
    displayFontFamily = FontFamily.Cursive,
    devanagariFontFamily = FontFamily.Default,
    artFallbackGradient = ::fallbackGradientFor,
    artFallbackText = Color.White,
    nowPlayingBgBrush = { title -> Brush.verticalGradient(fallbackGradientFor(title) + Color(0xFF0A1418)) },
)

private val LocalWebPalette = staticCompositionLocalOf { legacyDarkPalette() }

@Composable
private fun SangeetWebApp() {
    val gate = remember { readSangeet2026GateFromUrl() }
    var showStyleGuide by remember { mutableStateOf(gate.v2026Enabled && gate.styleGuideRequested) }

    Sangeet2026ThemeProvider(v2026Enabled = gate.v2026Enabled) {
        if (gate.v2026Enabled && showStyleGuide) {
            Sangeet2026StyleGuideScreen(onClose = { showStyleGuide = false })
            return@Sangeet2026ThemeProvider
        }
        val tokens = LocalSangeet2026Tokens.current
        val activePalette = if (gate.v2026Enabled) rememberLightPastelPalette(tokens) else remember { legacyDarkPalette() }
        CompositionLocalProvider(LocalWebPalette provides activePalette) {
            SangeetLegacyWebApp(v2026Enabled = gate.v2026Enabled)
        }
    }
}

@Composable
private fun SangeetLegacyWebApp(v2026Enabled: Boolean) {
    val p = LocalWebPalette.current
    val tokens = LocalSangeet2026Tokens.current
    val colorScheme = if (v2026Enabled) {
        sangeet2026MaterialColorScheme(tokens)
    } else {
        darkColorScheme(
            primary = WebWinter.Amber,
            background = Color(0xFF0A1418),
            surface = Color(0xFF101E24),
            onBackground = WebWinter.TextPrimary,
            onSurface = WebWinter.TextPrimary,
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        val scope = rememberCoroutineScope()
        val audioPlayer = remember {
            Audio().apply {
                setAttribute("playsinline", "true")
                preload = "auto"
            }
        }
        var audioUnlockRequired by remember { mutableStateOf(false) }
        val bitmapCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
        val lyricsCache = remember { mutableStateMapOf<String, WebLyricsState>() }

        var currentRoute by remember { mutableStateOf(WebRoute.Home) }
        var selectedMoodQuery by remember { mutableStateOf(HOME_MOOD_CHIPS.first().first) }
        var searchQuery by remember { mutableStateOf("") }
        var showSearchBar by remember { mutableStateOf(false) }
        var refreshEpoch by remember { mutableIntStateOf(0) }
        var feedState by remember { mutableStateOf<WebFeedState>(WebFeedState.Loading) }

        var queue by remember { mutableStateOf<List<WebMediaItem>>(emptyList()) }
        var activeTrack by remember { mutableStateOf<WebMediaItem?>(null) }
        var currentEmbedUrl by remember { mutableStateOf<String?>(null) }
        var usingEmbedFallback by remember { mutableStateOf(false) }

        var isPlaying by remember { mutableStateOf(false) }
        var isResolvingAudio by remember { mutableStateOf(false) }
        var playbackError by remember { mutableStateOf<String?>(null) }
        var activePlayRequestId by remember { mutableIntStateOf(0) }
        var currentTimeSec by remember { mutableDoubleStateOf(0.0) }
        var durationSec by remember { mutableDoubleStateOf(0.0) }
        var volume by remember { mutableFloatStateOf(0.85f) }
        var isMiniPlayerOpen by remember { mutableStateOf(false) }
        var showLyricsInPlayer by remember { mutableStateOf(false) }
        var showAudioDrawerInPlayer by remember { mutableStateOf(false) }
        var lyricsState by remember { mutableStateOf(WebLyricsState()) }

        val eqFreqs = remember { listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz") }
        var eqEnabled by remember { mutableStateOf(false) }
        var eqPresetName by remember { mutableStateOf("Flat") }
        var eqBandsDb by remember { mutableStateOf(listOf(0f, 0f, 0f, 0f, 0f)) }

        var likedItems by remember { mutableStateOf(loadStoredItems(LIKED_STORAGE_KEY)) }
        var recentItems by remember { mutableStateOf(loadStoredItems(RECENT_STORAGE_KEY)) }
        var ratingsMap by remember { mutableStateOf(loadRatingsMap()) }
        var jamRoomCode by remember { mutableStateOf("") }
        var jamStatusText by remember { mutableStateOf("Not connected") }
        val applyRemoteSyncRef = remember { mutableStateOf<((TogetherSessionState) -> Unit)?>(null) }
        val togetherClient = remember(scope) {
            V2026ListenTogetherClient(scope) { remote ->
                applyRemoteSyncRef.value?.invoke(remote)
            }
        }

        var currentUser by remember { mutableStateOf(loadStoredUser()) }
        var customAvatarUrl by remember { mutableStateOf(localStorage.getItem(AVATAR_STORAGE_KEY)) }
        var showProfileDialog by remember { mutableStateOf(false) }
        var showHomeAvatarDialog by remember { mutableStateOf(false) }
        var isGuest by remember { mutableStateOf(localStorage.getItem(GUEST_STORAGE_KEY) == "true") }
        var authStatusMessage by remember { mutableStateOf<String?>(null) }
        var hasUnreadBell by remember { mutableStateOf(true) }
        var showNotifications by remember { mutableStateOf(false) }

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

        fun updateEmbedFrameLayout() {
            val iframe = document.getElementById("sangeet-embed-player") as? HTMLIFrameElement ?: return
            val inPrimaryPlayer = isMiniPlayerOpen || (currentRoute == WebRoute.Jam && !showProfileDialog)
            val isWide = window.innerWidth >= 768
            val styleText = when {
                inPrimaryPlayer && !isWide ->
                    "position:fixed;bottom:188px;left:50%;transform:translateX(-50%);width:min(320px,calc(100vw - 32px));height:180px;border:0;border-radius:16px;z-index:9999;box-shadow:0 12px 32px rgba(15,23,42,0.28);"
                inPrimaryPlayer && isWide ->
                    "position:fixed;bottom:112px;right:16px;width:280px;height:158px;border:0;border-radius:16px;z-index:9999;box-shadow:0 12px 32px rgba(15,23,42,0.28);"
                else ->
                    "position:fixed;bottom:184px;right:16px;width:200px;height:112px;border:0;border-radius:14px;z-index:9999;box-shadow:0 8px 24px rgba(0,0,0,0.45);"
            }
            iframe.setAttribute("style", styleText)
        }

        LaunchedEffect(usingEmbedFallback, isMiniPlayerOpen, currentRoute, showProfileDialog) {
            if (usingEmbedFallback) {
                updateEmbedFrameLayout()
            }
        }

        fun mountEmbedFrame(embedUrl: String) {
            clearEmbedFrame()
            var fullUrl = embedUrl
            if (!fullUrl.contains("playsinline=")) {
                fullUrl += (if (fullUrl.contains("?")) "&" else "?") + "playsinline=1"
            }
            if (!fullUrl.contains("rel=")) {
                fullUrl += "&rel=0"
            }
            fullUrl += "&origin=${encodeURIComponent(window.location.origin)}"
            val iframe = document.createElement("iframe") as HTMLIFrameElement
            iframe.id = "sangeet-embed-player"
            iframe.src = fullUrl
            iframe.setAttribute("allow", "autoplay; encrypted-media; picture-in-picture")
            iframe.setAttribute("playsinline", "true")
            iframe.onload = {
                iframe.contentWindow?.postMessage("""{"event":"listening","id":1}""", "*")
                iframe.contentWindow?.postMessage("""{"event":"command","func":"addEventListener","args":["onStateChange"]}""", "*")
                sendEmbedCommand("setVolume", "[${(volume * 100).toInt().coerceIn(0, 100)}]")
                Unit
            }
            document.body?.appendChild(iframe)
            usingEmbedFallback = true
            updateEmbedFrameLayout()
            isPlaying = false
            isResolvingAudio = true
            val requestId = activePlayRequestId
            scope.launch {
                delay(2000L)
                if (activePlayRequestId == requestId && usingEmbedFallback && !isPlaying) {
                    isResolvingAudio = false
                    audioUnlockRequired = true
                    playbackError = "Tap the YouTube player below to start audio."
                }
            }
        }

        fun applyVolume(newVol: Float) {
            val clamped = newVol.coerceIn(0f, 1f)
            volume = clamped
            audioPlayer.volume = clamped.toDouble()
            if (usingEmbedFallback) {
                sendEmbedCommand("setVolume", "[${(clamped * 100).toInt().coerceIn(0, 100)}]")
            }
        }

        fun seekToSec(targetSec: Double, broadcastToSession: Boolean = true) {
            val maxSec = if (durationSec > 0.0) durationSec else (targetSec + 600.0)
            val clamped = targetSec.coerceIn(0.0, maxSec)
            currentTimeSec = clamped
            if (usingEmbedFallback) {
                sendEmbedCommand("seekTo", "[$clamped,true]")
            } else {
                audioPlayer.currentTime = clamped
            }
            if (broadcastToSession && togetherClient.uiState.canControlPlayback) {
                togetherClient.syncPlayback(
                    trackId = activeTrack?.id,
                    trackTitle = activeTrack?.title,
                    trackArtist = activeTrack?.subtitle,
                    trackThumbnailUrl = activeTrack?.thumbnailUrl,
                    isPlaying = isPlaying,
                    positionMs = (clamped * 1000.0).toLong(),
                    action = "seek",
                )
            }
        }

        fun seekBySec(deltaSec: Double) = seekToSec(currentTimeSec + deltaSec)

        fun retryLyrics() {
            val item = activeTrack ?: return
            lyricsCache.remove(item.id)
            lyricsState = WebLyricsState(isLoading = true)
            scope.launch {
                val fetched = fetchLyricsFromApi(item.title, item.subtitle)
                if (fetched.errorMessage == null && (fetched.lines.isNotEmpty() || fetched.isInstrumental)) {
                    lyricsCache[item.id] = fetched
                }
                if (activeTrack?.id == item.id) {
                    lyricsState = fetched
                }
            }
        }

        fun playTrack(item: WebMediaItem, sourceList: List<WebMediaItem>? = null, broadcastToSession: Boolean = true) {
            if (sourceList != null && sourceList.isNotEmpty()) queue = sourceList
            activePlayRequestId += 1
            val requestId = activePlayRequestId
            activeTrack = item
            playbackError = null
            audioUnlockRequired = false
            isResolvingAudio = true
            isPlaying = false
            currentTimeSec = 0.0
            durationSec = 0.0
            currentEmbedUrl = "https://www.youtube.com/embed/${encodeURIComponent(item.id)}?autoplay=1&enablejsapi=1&playsinline=1&rel=0"
            audioPlayer.pause()
            clearEmbedFrame()

            val updatedRecent = (listOf(item) + recentItems.filterNot { it.id == item.id }).take(20)
            recentItems = updatedRecent
            saveStoredItems(RECENT_STORAGE_KEY, updatedRecent)

            // Fetch real synced/plain/instrumental lyrics with client-side memory cache
            val cachedLyrics = lyricsCache[item.id]
            if (cachedLyrics != null) {
                lyricsState = cachedLyrics
            } else {
                lyricsState = WebLyricsState(isLoading = true)
                scope.launch {
                    val fetched = fetchLyricsFromApi(item.title, item.subtitle)
                    if (fetched.errorMessage == null && (fetched.lines.isNotEmpty() || fetched.isInstrumental)) {
                        lyricsCache[item.id] = fetched
                    }
                    if (activeTrack?.id == item.id) {
                        lyricsState = fetched
                    }
                }
            }

            // Play synchronously via same-origin /api/audio proxy (preserves user-gesture unlock & avoids IP 403)
            if (broadcastToSession && togetherClient.uiState.canControlPlayback) {
                togetherClient.syncPlayback(
                    trackId = item.id,
                    trackTitle = item.title,
                    trackArtist = item.subtitle,
                    trackThumbnailUrl = item.thumbnailUrl,
                    isPlaying = false,
                    positionMs = 0L,
                    action = "track_change",
                )
            }
            val proxyAudioUrl = "/api/audio?id=${encodeURIComponent(item.id)}"
            audioPlayer.src = proxyAudioUrl
            audioPlayer.volume = volume.toDouble()
            audioPlayer.load()
            audioPlayer.play().then(
                onFulfilled = {
                    if (activePlayRequestId != requestId) return@then
                    audioUnlockRequired = false
                    playbackError = null
                    if (!audioPlayer.paused && audioPlayer.readyState >= 2) {
                        isResolvingAudio = false
                        isPlaying = true
                    }
                },
                onRejected = { err ->
                    if (activePlayRequestId != requestId) return@then
                    val errText = err?.toString().orEmpty()
                    if (errText.contains("NotAllowedError", ignoreCase = true) ||
                        errText.contains("user didn't interact", ignoreCase = true) ||
                        errText.contains("not allowed", ignoreCase = true)
                    ) {
                        isResolvingAudio = false
                        isPlaying = false
                        audioUnlockRequired = true
                        playbackError = "Tap to Start Listening"
                    } else {
                        // Fallback to /api/stream embedUrl if direct proxy playback was rejected
                        scope.launch {
                            fetchStreamTarget(item.id)
                                .onSuccess { target ->
                                    if (activePlayRequestId != requestId) return@onSuccess
                                    currentEmbedUrl = target.embedUrl
                                    if (target.embedUrl != null) {
                                        mountEmbedFrame(target.embedUrl)
                                    } else {
                                        isResolvingAudio = false
                                        isPlaying = false
                                        playbackError = "Tap Play to start"
                                    }
                                }
                                .onFailure {
                                    if (activePlayRequestId != requestId) return@onFailure
                                    isResolvingAudio = false
                                    isPlaying = false
                                    playbackError = "Tap Play to start"
                                }
                        }
                    }
                },
            )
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

        fun togglePlayPause(fallbackTrack: WebMediaItem) {
            if (isResolvingAudio && playbackError == null && !audioUnlockRequired) return
            if (usingEmbedFallback) {
                val nextPlaying = !isPlaying
                if (isPlaying) {
                    sendEmbedCommand("pauseVideo")
                    isPlaying = false
                    isResolvingAudio = false
                } else {
                    isResolvingAudio = true
                    playbackError = null
                    sendEmbedCommand("playVideo")
                }
                if (togetherClient.uiState.canControlPlayback) {
                    togetherClient.syncPlayback(
                        trackId = activeTrack?.id ?: fallbackTrack.id,
                        trackTitle = activeTrack?.title ?: fallbackTrack.title,
                        trackArtist = activeTrack?.subtitle ?: fallbackTrack.subtitle,
                        trackThumbnailUrl = activeTrack?.thumbnailUrl ?: fallbackTrack.thumbnailUrl,
                        isPlaying = nextPlaying,
                        positionMs = (currentTimeSec * 1000.0).toLong(),
                        action = if (nextPlaying) "play" else "pause",
                    )
                }
            } else if (isPlaying) {
                audioPlayer.pause()
                isPlaying = false
                isResolvingAudio = false
                if (togetherClient.uiState.canControlPlayback) {
                    togetherClient.syncPlayback(
                        trackId = activeTrack?.id ?: fallbackTrack.id,
                        trackTitle = activeTrack?.title ?: fallbackTrack.title,
                        trackArtist = activeTrack?.subtitle ?: fallbackTrack.subtitle,
                        trackThumbnailUrl = activeTrack?.thumbnailUrl ?: fallbackTrack.thumbnailUrl,
                        isPlaying = false,
                        positionMs = (currentTimeSec * 1000.0).toLong(),
                        action = "pause",
                    )
                }
            } else if (audioPlayer.src.isNotBlank()) {
                val requestId = activePlayRequestId
                isResolvingAudio = true
                playbackError = null
                audioPlayer.play().then(
                    onFulfilled = {
                        if (activePlayRequestId != requestId) return@then
                        audioUnlockRequired = false
                        playbackError = null
                        if (!audioPlayer.paused && audioPlayer.readyState >= 2) {
                            isResolvingAudio = false
                            isPlaying = true
                        }
                        if (togetherClient.uiState.canControlPlayback) {
                            togetherClient.syncPlayback(
                                trackId = activeTrack?.id ?: fallbackTrack.id,
                                trackTitle = activeTrack?.title ?: fallbackTrack.title,
                                trackArtist = activeTrack?.subtitle ?: fallbackTrack.subtitle,
                                trackThumbnailUrl = activeTrack?.thumbnailUrl ?: fallbackTrack.thumbnailUrl,
                                isPlaying = true,
                                positionMs = (currentTimeSec * 1000.0).toLong(),
                                action = "play",
                            )
                        }
                    },
                    onRejected = { err ->
                        if (activePlayRequestId != requestId) return@then
                        val errText = err?.toString().orEmpty()
                        isResolvingAudio = false
                        isPlaying = false
                        if (errText.contains("NotAllowedError", ignoreCase = true) ||
                            errText.contains("user didn't interact", ignoreCase = true) ||
                            errText.contains("not allowed", ignoreCase = true)
                        ) {
                            audioUnlockRequired = true
                            playbackError = "Tap to Start Listening"
                        } else {
                            playbackError = errText.ifBlank { "Playback failed" }
                        }
                    },
                )
            } else {
                playTrack(fallbackTrack)
            }
        }

        applyRemoteSyncRef.value = { remote ->
            val remoteTrackId = remote.trackId
            if (!remoteTrackId.isNullOrBlank() && activeTrack?.id != remoteTrackId) {
                val syncedItem = WebMediaItem(
                    id = remoteTrackId,
                    title = remote.trackTitle ?: "Synced Track",
                    subtitle = remote.trackArtist ?: "Listen Together",
                    thumbnailUrl = remote.trackThumbnailUrl,
                )
                playTrack(syncedItem, broadcastToSession = false)
            }
            val targetSec = remote.positionMs.toDouble() / 1000.0
            if (kotlin.math.abs(currentTimeSec - targetSec) > 2.5) {
                seekToSec(targetSec, broadcastToSession = false)
            }
            if (remote.isPlaying && !isPlaying && activeTrack != null && !isResolvingAudio) {
                if (usingEmbedFallback) {
                    sendEmbedCommand("playVideo")
                    isPlaying = true
                } else if (audioPlayer.src.isNotBlank()) {
                    audioPlayer.play().then(
                        onFulfilled = {
                            isPlaying = true
                            audioUnlockRequired = false
                            playbackError = null
                        },
                        onRejected = { err ->
                            val errText = err?.toString().orEmpty()
                            isPlaying = false
                            if (errText.contains("NotAllowedError", ignoreCase = true) || errText.contains("user didn't interact", ignoreCase = true)) {
                                audioUnlockRequired = true
                                playbackError = "Tap to Start Listening"
                            } else {
                                playbackError = errText.ifBlank { "Playback blocked" }
                            }
                        },
                    )
                }
            } else if (!remote.isPlaying && isPlaying) {
                if (usingEmbedFallback) sendEmbedCommand("pauseVideo") else audioPlayer.pause()
                isPlaying = false
            }
        }

        DisposableEffect(audioPlayer) {
            fun handleEmbedPlayerState(stateCode: Int) {
                when (stateCode) {
                    1 -> {
                        val wasPlaying = isPlaying
                        isResolvingAudio = false
                        isPlaying = true
                        audioUnlockRequired = false
                        playbackError = null
                        if (!wasPlaying && togetherClient.uiState.canControlPlayback && activeTrack != null) {
                            togetherClient.syncPlayback(
                                trackId = activeTrack?.id,
                                trackTitle = activeTrack?.title,
                                trackArtist = activeTrack?.subtitle,
                                trackThumbnailUrl = activeTrack?.thumbnailUrl,
                                isPlaying = true,
                                positionMs = (currentTimeSec * 1000.0).toLong(),
                                action = "play",
                            )
                        }
                    }
                    2 -> {
                        isResolvingAudio = false
                        isPlaying = false
                    }
                    3 -> {
                        isResolvingAudio = true
                    }
                    0 -> {
                        isResolvingAudio = false
                        isPlaying = false
                        skipRelative(+1)
                    }
                    -1 -> {
                        isResolvingAudio = false
                        isPlaying = false
                    }
                }
            }
            val msgListener: (org.w3c.dom.events.Event) -> Unit = { ev ->
                runCatching {
                    val data = ev.asDynamic().data
                    val json: dynamic = if (data is String) JSON.parse<dynamic>(data) else data
                    if (json != null && usingEmbedFallback) {
                        if (json.event == "infoDelivery" && json.info != null) {
                            val info = json.info
                            val ct = info.currentTime as? Double
                            val dur = info.duration as? Double
                            val st = (info.playerState as? Number)?.toInt()
                            if (ct != null && ct.isFinite()) currentTimeSec = ct
                            if (dur != null && dur.isFinite() && dur > 0.0) durationSec = dur
                            if (st != null) handleEmbedPlayerState(st)
                        } else if (json.event == "onStateChange") {
                            val st = (json.info as? Number)?.toInt()
                            if (st != null) handleEmbedPlayerState(st)
                        }
                    }
                }
            }
            window.addEventListener("message", msgListener)
            audioPlayer.ontimeupdate = {
                currentTimeSec = audioPlayer.currentTime
                if (audioPlayer.duration.isFinite() && audioPlayer.duration > 0.0) durationSec = audioPlayer.duration
                if (!usingEmbedFallback && !audioPlayer.paused && audioPlayer.currentTime > 0.0) {
                    isResolvingAudio = false
                    isPlaying = true
                    audioUnlockRequired = false
                    playbackError = null
                }
                Unit
            }
            audioPlayer.onloadedmetadata = {
                if (audioPlayer.duration.isFinite() && audioPlayer.duration > 0.0) durationSec = audioPlayer.duration
                Unit
            }
            audioPlayer.ondurationchange = {
                if (audioPlayer.duration.isFinite() && audioPlayer.duration > 0.0) durationSec = audioPlayer.duration
                Unit
            }
            audioPlayer.oncanplay = {
                if (audioPlayer.duration.isFinite() && audioPlayer.duration > 0.0) durationSec = audioPlayer.duration
                isResolvingAudio = false
                Unit
            }
            audioPlayer.onplaying = {
                val wasPlaying = isPlaying
                isResolvingAudio = false
                isPlaying = true
                audioUnlockRequired = false
                playbackError = null
                if (!wasPlaying && togetherClient.uiState.canControlPlayback && activeTrack != null) {
                    togetherClient.syncPlayback(
                        trackId = activeTrack?.id,
                        trackTitle = activeTrack?.title,
                        trackArtist = activeTrack?.subtitle,
                        trackThumbnailUrl = activeTrack?.thumbnailUrl,
                        isPlaying = true,
                        positionMs = (currentTimeSec * 1000.0).toLong(),
                        action = "play",
                    )
                }
                Unit
            }
            audioPlayer.onpause = {
                if (!usingEmbedFallback) {
                    isPlaying = false
                }
                Unit
            }
            audioPlayer.onwaiting = {
                if (!usingEmbedFallback && activeTrack != null) {
                    isResolvingAudio = true
                }
                Unit
            }
            audioPlayer.onstalled = {
                if (!usingEmbedFallback && activeTrack != null && !isPlaying) {
                    isResolvingAudio = true
                }
                Unit
            }
            audioPlayer.onended = {
                isResolvingAudio = false
                isPlaying = false
                skipRelative(+1)
                Unit
            }
            audioPlayer.onerror = { _, _, _, _, _ ->
                isPlaying = false
                val errCode = audioPlayer.error?.code?.toInt()
                val fallback = currentEmbedUrl
                if (fallback != null && !usingEmbedFallback) {
                    mountEmbedFrame(fallback)
                } else {
                    isResolvingAudio = false
                    playbackError = when (errCode) {
                        2 -> "Network error loading audio"
                        3 -> "Audio decode error"
                        4 -> "Audio stream unavailable"
                        else -> "Stream unavailable"
                    }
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
            val effectiveQuery = if (trimmed.isNotEmpty()) { delay(300L); trimmed } else selectedMoodQuery
            feedState = WebFeedState.Loading
            fetchTracksFromApi(effectiveQuery)
                .onSuccess { items ->
                    feedState = if (items.isEmpty()) {
                        WebFeedState.Empty(if (trimmed.isEmpty()) "No mixes available" else "No results for \"$trimmed\"")
                    } else {
                        WebFeedState.Loaded(items)
                    }
                }
                .onFailure { err ->
                    feedState = WebFeedState.Error(err.message ?: "Failed to load tracks")
                }
        }

        Surface(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(p.bgBrush),
            ) {
                val isCompact = maxWidth < 680.dp

                val shellBottomInset = when {
                    !v2026Enabled -> 0.dp
                    activeTrack != null -> 164.dp
                    else -> 88.dp
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = shellBottomInset),
                ) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (!isCompact && !v2026Enabled) {
                            Column(
                                modifier = Modifier
                                    .width(220.dp)
                                    .fillMaxHeight()
                                    .background(p.sidebarBg)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Sangeet",
                                    color = p.textPrimary,
                                    fontFamily = p.displayFontFamily,
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                WebRoute.entries.forEach { route ->
                                    val selected = route == currentRoute
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) p.selectedNavBg else Color.Transparent)
                                            .clickable { currentRoute = route }
                                            .padding(horizontal = 12.dp),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Text(
                                            text = route.label,
                                            color = if (selected) p.selectedNavText else p.textSecondary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.sp,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                WinterGlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val user = currentUser
                                        if (user != null) {
                                            Text(user.name, color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(user.email, color = p.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            OutlinedButton(
                                                onClick = { currentUser = null; localStorage.removeItem(USER_STORAGE_KEY) },
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { Text("Sign out", fontSize = 12.sp) }
                                        } else {
                                            Text(if (isGuest) "Guest Mode" else "Sign in", color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            authStatusMessage?.let { Text(it, color = p.unreadDot, fontSize = 11.sp) }
                                            Button(
                                                onClick = { startGoogleOAuth() },
                                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) { Text("Google Sign-In", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                                            if (!isGuest) {
                                                OutlinedButton(
                                                    onClick = { isGuest = true; localStorage.setItem(GUEST_STORAGE_KEY, "true") },
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) { Text("Continue as Guest", fontSize = 12.sp) }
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
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            val useA4HomeHeader = v2026Enabled && (currentRoute == WebRoute.Home || showProfileDialog)
                            if (!useA4HomeHeader) {
                                // Module U2: Winter ProfileHeader + Search + Bell
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                val user = currentUser
                                val activeAvatarUrl = customAvatarUrl ?: user?.picture
                                val initials = (user?.name ?: "G").take(1).uppercase()
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable { showProfileDialog = true },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, p.borderStart, CircleShape)
                                            .background(p.accentBrush),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (activeAvatarUrl != null) {
                                            SafeWebArt(
                                                title = initials,
                                                thumbnailUrl = activeAvatarUrl,
                                                bitmapCache = bitmapCache,
                                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                            )
                                        } else {
                                            Text(initials, color = p.onAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        }
                                    }
                                    if (activeAvatarUrl == null) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .align(Alignment.BottomEnd)
                                                .clip(CircleShape)
                                                .background(p.accent)
                                                .border(1.dp, p.onAccent, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("+", color = p.onAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    val given = user?.name?.substringBefore(" ")
                                    Text(
                                        text = if (given != null) "Hello, $given," else "Hello, there",
                                        color = p.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "Welcome Back",
                                        color = p.textPrimary,
                                        fontFamily = p.displayFontFamily,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                    )
                                }

                                if (isCompact && user == null) {
                                    OutlinedButton(onClick = { startGoogleOAuth() }) {
                                        Text("Sign in", fontSize = 11.sp)
                                    }
                                }

                                TextButton(onClick = { showSearchBar = !showSearchBar; currentRoute = WebRoute.Search }) {
                                    SearchVectorIcon(color = p.highlight)
                                }

                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(44.dp, 44.dp)
                                        .clip(CircleShape)
                                        .background(p.surfaceMuted)
                                        .clickable {
                                            showNotifications = !showNotifications
                                            hasUnreadBell = false
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BellVectorIcon(color = p.textPrimary)
                                    if (hasUnreadBell) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .align(Alignment.TopEnd)
                                                .offset(x = (-10).dp, y = 10.dp)
                                                .clip(CircleShape)
                                                .background(p.unreadDot),
                                        )
                                    }
                                }
                            }
                            }

                            if (showProfileDialog && !v2026Enabled) {
                                val activeAvatar = customAvatarUrl ?: currentUser?.picture
                                WinterGlassBox(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (activeAvatar == null) "Upload Profile Picture" else "Profile & Picture",
                                                color = p.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            TextButton(onClick = { showProfileDialog = false }) {
                                                Text("Close", color = p.highlight, fontSize = 12.sp)
                                            }
                                        }
                                        if (activeAvatar == null) {
                                            Text(
                                                "No profile picture linked yet. Upload one to display on your Home header.",
                                                color = p.textSecondary,
                                                fontSize = 12.sp,
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    pickAvatarImage { dataUrl ->
                                                        customAvatarUrl = dataUrl
                                                        localStorage.setItem(AVATAR_STORAGE_KEY, dataUrl)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                            ) {
                                                Text(if (activeAvatar == null) "Upload Picture" else "Change Profile Picture", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (customAvatarUrl != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        customAvatarUrl = null
                                                        localStorage.removeItem(AVATAR_STORAGE_KEY)
                                                    },
                                                ) {
                                                    Text("Reset", fontSize = 12.sp)
                                                }
                                            }
                                            OutlinedButton(onClick = { showProfileDialog = false; currentRoute = WebRoute.Developers }) {
                                                Text("Developers", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            if (showNotifications) {
                                WinterGlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Notifications", color = p.highlight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                        Text("Winter Theme UI & Embed Player controls are live.", color = p.textSecondary, fontSize = 12.sp)
                                    }
                                }
                            }

                            if (!useA4HomeHeader && (!isCompact || showSearchBar || currentRoute == WebRoute.Search)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (p.isLight) p.surfaceMuted else p.surfaceFill)
                                        .border(1.dp, p.borderEnd, RoundedCornerShape(999.dp))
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
                                            textStyle = TextStyle(color = p.textPrimary, fontSize = 14.sp),
                                            cursorBrush = SolidColor(p.accentAccessible),
                                            modifier = Modifier.fillMaxWidth(),
                                            decorationBox = { inner ->
                                                if (searchQuery.isEmpty()) {
                                                    Text("Search songs, artists, albums...", color = p.textSecondary, fontSize = 14.sp)
                                                }
                                                inner()
                                            },
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        Text(
                                            text = "Clear",
                                            color = p.highlight,
                                            fontSize = 12.sp,
                                            modifier = Modifier.clickable {
                                                searchQuery = ""
                                                if (currentRoute == WebRoute.Search) currentRoute = WebRoute.Home
                                            },
                                        )
                                    }
                                }
                            }

                            if (v2026Enabled && showProfileDialog) {
                                val bottomInset = if (activeTrack != null) 180 else 104
                                V2026ProfileScreen(
                                    userName = currentUser?.name,
                                    userEmail = currentUser?.email,
                                    avatarUrl = customAvatarUrl ?: currentUser?.picture,
                                    isGuest = isGuest,
                                    authStatusMessage = authStatusMessage,
                                    bitmapCache = bitmapCache,
                                    bottomInsetDp = bottomInset,
                                    onSignInGoogle = { startGoogleOAuth() },
                                    onContinueAsGuest = {
                                        isGuest = true
                                        localStorage.setItem(GUEST_STORAGE_KEY, "true")
                                    },
                                    onSignOut = {
                                        currentUser = null
                                        localStorage.removeItem(USER_STORAGE_KEY)
                                        isGuest = false
                                        localStorage.removeItem(GUEST_STORAGE_KEY)
                                    },
                                    onOpenDevelopers = {
                                        showProfileDialog = false
                                        currentRoute = WebRoute.Developers
                                    },
                                    onOpenListenTogether = {
                                        showProfileDialog = false
                                        currentRoute = WebRoute.Jam
                                    },
                                    onDismissAuthError = { authStatusMessage = null },
                                    onBackHome = {
                                        showProfileDialog = false
                                        currentRoute = WebRoute.Home
                                    },
                                )
                            } else when (currentRoute) {
                                WebRoute.Home -> {
                                    if (v2026Enabled) {
                                        Sangeet2026HomeScreen(
                                            isCompact = isCompact,
                                            userName = currentUser?.name,
                                            avatarUrl = customAvatarUrl ?: currentUser?.picture,
                                            hasUnreadBell = hasUnreadBell,
                                            searchQuery = searchQuery,
                                            feedState = feedState,
                                            moodChips = HOME_MOOD_CHIPS,
                                            selectedMoodQuery = selectedMoodQuery,
                                            recentItems = recentItems,
                                            bitmapCache = bitmapCache,
                                            onAvatarClick = { showHomeAvatarDialog = true },
                                            onListenTogetherClick = { currentRoute = WebRoute.Jam },
                                            onBellClick = {
                                                showNotifications = !showNotifications
                                                hasUnreadBell = false
                                            },
                                            onSearchQueryChange = {
                                                searchQuery = it
                                                if (it.isNotBlank()) currentRoute = WebRoute.Search
                                            },
                                            onClearSearch = { searchQuery = "" },
                                            onRetryFeed = { refreshEpoch += 1 },
                                            onOpenSearch = { currentRoute = WebRoute.Search },
                                            onSelectMood = { selectedMoodQuery = it },
                                            onPlayTrack = { item, list -> playTrack(item, list) },
                                            footerContent = {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    HorizontalDivider(color = p.borderEnd)
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text("Made with", color = p.textSecondary, fontSize = 12.sp)
                                                        HeartVectorIcon(filled = true, color = p.accentAccessible, sizeDp = 12.dp)
                                                        Text("by ${WebCredits.BRAND_NAME}", color = p.textSecondary, fontSize = 12.sp)
                                                    }
                                                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                                        Text("GitHub (${WebCredits.DEV_GITHUB_HANDLE})", color = p.highlight, fontSize = 12.sp, modifier = Modifier.clickable { openExternalLink(WebCredits.DEV_GITHUB_URL) })
                                                        Text("IG (@${WebCredits.DEV_IG_HANDLE})", color = p.highlight, fontSize = 12.sp, modifier = Modifier.clickable { openExternalLink(WebCredits.DEV_IG_URL) })
                                                        Text("Developers", color = p.accentAccessible, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { currentRoute = WebRoute.Developers })
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (showHomeAvatarDialog) {
                                            val tokens = com.anmol.sangeet.web.theme.LocalSangeet2026Tokens.current
                                            val tc = tokens.colors
                                            val tt = tokens.typography
                                            val ts = tokens.spacing
                                            val tsh = tokens.shapes
                                            val activeAvatarUrl = customAvatarUrl ?: currentUser?.picture
                                            val displayInitial = (currentUser?.name?.trim()?.take(1) ?: "S").uppercase()
                                            AlertDialog(
                                                onDismissRequest = { showHomeAvatarDialog = false },
                                                containerColor = tc.surface,
                                                titleContentColor = tc.textPrimary,
                                                textContentColor = tc.textSecondary,
                                                shape = RoundedCornerShape(tsh.card),
                                                title = {
                                                    Text("Profile Picture", color = tc.textPrimary, style = tt.title)
                                                },
                                                text = {
                                                    Column(verticalArrangement = Arrangement.spacedBy(ts.sm)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(ts.sm),
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(52.dp)
                                                                    .clip(RoundedCornerShape(14.dp))
                                                                    .background(tc.surfaceSubtle)
                                                                    .border(1.dp, tc.outline, RoundedCornerShape(14.dp)),
                                                                contentAlignment = Alignment.Center,
                                                            ) {
                                                                if (activeAvatarUrl != null) {
                                                                    SafeWebArt(
                                                                        title = displayInitial,
                                                                        thumbnailUrl = activeAvatarUrl,
                                                                        bitmapCache = bitmapCache,
                                                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
                                                                    )
                                                                } else {
                                                                    Text(displayInitial, color = tc.textPrimary, style = tt.title)
                                                                }
                                                            }
                                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(
                                                                    text = currentUser?.name ?: if (isGuest) "Guest Listener" else "Sangeet Listener",
                                                                    color = tc.textPrimary,
                                                                    style = tt.label,
                                                                )
                                                                Text(
                                                                    text = if (activeAvatarUrl != null) "Tap below to update your photo." else "Upload an image for your Home header.",
                                                                    color = tc.textSecondary,
                                                                    style = tt.caption,
                                                                )
                                                            }
                                                        }
                                                        Button(
                                                            onClick = {
                                                                showHomeAvatarDialog = false
                                                                pickAvatarImage { dataUrl ->
                                                                    customAvatarUrl = dataUrl
                                                                    localStorage.setItem(AVATAR_STORAGE_KEY, dataUrl)
                                                                }
                                                            },
                                                            colors = ButtonDefaults.buttonColors(
                                                                containerColor = tc.brandAccessible,
                                                                contentColor = tc.onBrandAccessible,
                                                            ),
                                                            shape = RoundedCornerShape(tsh.pill),
                                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                                        ) {
                                                            Text("Change your profile picture", style = tt.label)
                                                        }
                                                        if (customAvatarUrl != null) {
                                                            OutlinedButton(
                                                                onClick = {
                                                                    customAvatarUrl = null
                                                                    localStorage.removeItem(AVATAR_STORAGE_KEY)
                                                                    showHomeAvatarDialog = false
                                                                },
                                                                shape = RoundedCornerShape(tsh.pill),
                                                                modifier = Modifier.fillMaxWidth().height(44.dp),
                                                            ) {
                                                                Text("Reset to Default", color = tc.textPrimary, style = tt.label)
                                                            }
                                                        }
                                                        OutlinedButton(
                                                            onClick = {
                                                                showHomeAvatarDialog = false
                                                                showProfileDialog = true
                                                            },
                                                            shape = RoundedCornerShape(tsh.pill),
                                                            modifier = Modifier.fillMaxWidth().height(44.dp),
                                                        ) {
                                                            Text("Open Profile", color = tc.textPrimary, style = tt.label)
                                                        }
                                                    }
                                                },
                                                confirmButton = {
                                                    TextButton(onClick = { showHomeAvatarDialog = false }) {
                                                        Text("Close", color = tc.textSecondary, style = tt.label)
                                                    }
                                                },
                                            )
                                        }
                                    } else {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(18.dp),
                                    ) {
                                        when (val st = feedState) {
                                            is WebFeedState.Loading -> Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(color = p.highlight)
                                            }
                                            is WebFeedState.Empty -> Text(st.message, color = p.textSecondary)
                                            is WebFeedState.Error -> Column {
                                                Text(st.message, color = p.unreadDot)
                                                Button(onClick = { refreshEpoch += 1 }) { Text("Retry") }
                                            }
                                            is WebFeedState.Loaded -> {
                                                val heroItem = st.items.firstOrNull()
                                                val restItems = st.items.drop(1).take(9)
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                                    verticalAlignment = Alignment.Bottom,
                                                ) {
                                                    if (heroItem != null) {
                                                        Box(
                                                            modifier = Modifier
                                                                .width(178.dp)
                                                                .height(226.dp)
                                                                .clip(RoundedCornerShape(24.dp))
                                                                .background(p.surfaceFill)
                                                                .clickable { playTrack(heroItem, st.items) },
                                                        ) {
                                                            SafeWebArt(heroItem.title, heroItem.thumbnailUrl, bitmapCache, Modifier.fillMaxSize())
                                                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
                                                            Column(modifier = Modifier.align(Alignment.BottomStart).padding(14.dp).padding(end = 40.dp)) {
                                                                Text(heroItem.title, color = Color.White, fontFamily = p.displayFontFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                Text(heroItem.subtitle, color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                            }
                                                            Box(
                                                                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(36.dp).clip(CircleShape).background(Color.White),
                                                                contentAlignment = Alignment.Center,
                                                            ) { PlayVectorIcon(color = p.accentAccessible, sizeDp = 14.dp) }
                                                        }
                                                    }

                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.clickable { currentRoute = WebRoute.Search }.padding(start = 6.dp, bottom = 2.dp),
                                                        ) {
                                                            Text("Discover", color = p.textPrimary, fontFamily = p.displayFontFamily, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                                            ArrowRightIcon(color = p.textPrimary, sizeDp = 18.dp)
                                                        }
                                                        LazyRow(
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                            contentPadding = PaddingValues(end = 12.dp),
                                                        ) {
                                                            items(restItems, key = { it.id }) { item ->
                                                                Box(
                                                                    modifier = Modifier
                                                                        .width(138.dp)
                                                                        .height(166.dp)
                                                                        .clip(RoundedCornerShape(22.dp))
                                                                        .background(p.surfaceFill)
                                                                        .clickable { playTrack(item, st.items) },
                                                                ) {
                                                                    SafeWebArt(item.title, item.thumbnailUrl, bitmapCache, Modifier.fillMaxSize())
                                                                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))))
                                                                    Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp).padding(end = 34.dp)) {
                                                                        Text(item.title, color = Color.White, fontFamily = p.displayFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                        Text(item.subtitle, color = Color.White.copy(alpha = 0.82f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                    }
                                                                    Box(
                                                                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).size(30.dp).clip(CircleShape).background(Color.White),
                                                                        contentAlignment = Alignment.Center,
                                                                    ) { PlayVectorIcon(color = p.accentAccessible, sizeDp = 12.dp) }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Text("CATEGORIES", color = p.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            HOME_MOOD_CHIPS.forEach { (queryVal, label) ->
                                                val selected = selectedMoodQuery == queryVal
                                                val chipBg = if (selected) p.chipSelectedBg else p.chipUnselectedBg
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(chipBg)
                                                        .border(
                                                            width = 1.dp,
                                                            color = if (selected) p.chipSelectedBorder else p.borderEnd,
                                                            shape = RoundedCornerShape(999.dp),
                                                        )
                                                        .clickable { selectedMoodQuery = queryVal }
                                                        .padding(horizontal = 20.dp, vertical = 9.dp),
                                                ) {
                                                    Text(
                                                        text = label,
                                                        color = if (selected) p.chipSelectedText else p.chipUnselectedText,
                                                        fontFamily = p.displayFontFamily,
                                                        fontSize = 15.sp,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    )
                                                }
                                            }
                                        }

                                        Text("RECENTLY PLAYED", color = p.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.3.sp)
                                        if (recentItems.isEmpty()) {
                                            Text("Tap any mix above to start listening.", color = p.textSecondary, fontSize = 13.sp)
                                        } else {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                items(recentItems, key = { it.id }) { item ->
                                                    Box(
                                                        modifier = Modifier
                                                            .width(148.dp)
                                                            .height(106.dp)
                                                            .clip(RoundedCornerShape(20.dp))
                                                            .background(p.surfaceFill)
                                                            .clickable { playTrack(item, recentItems) },
                                                    ) {
                                                        SafeWebArt(item.title, item.thumbnailUrl, bitmapCache, Modifier.fillMaxSize())
                                                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f))))
                                                        Box(
                                                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(28.dp).clip(CircleShape).background(Color.White),
                                                            contentAlignment = Alignment.Center,
                                                        ) { PlayVectorIcon(color = p.accentAccessible, sizeDp = 11.dp) }
                                                        Text(
                                                            text = item.title,
                                                            color = Color.White,
                                                            fontFamily = p.displayFontFamily,
                                                            fontSize = 15.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Module U6: HomeFooter
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            HorizontalDivider(color = p.borderEnd)
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text("Made with", color = p.textSecondary, fontSize = 12.sp)
                                                HeartVectorIcon(filled = true, color = p.accentAccessible, sizeDp = 12.dp)
                                                Text("by ${WebCredits.BRAND_NAME}", color = p.textSecondary, fontSize = 12.sp)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                                Text("GitHub (${WebCredits.DEV_GITHUB_HANDLE})", color = p.highlight, fontSize = 12.sp, modifier = Modifier.clickable { openExternalLink(WebCredits.DEV_GITHUB_URL) })
                                                Text("IG (@${WebCredits.DEV_IG_HANDLE})", color = p.highlight, fontSize = 12.sp, modifier = Modifier.clickable { openExternalLink(WebCredits.DEV_IG_URL) })
                                                Text("Developers", color = p.accentAccessible, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { currentRoute = WebRoute.Developers })
                                            }
                                        }
                                    }
                                    }
                                }

                                WebRoute.Search -> {
                                    Text(
                                        text = if (searchQuery.isNotBlank()) "Results for \"$searchQuery\"" else "Discover",
                                        color = p.textPrimary,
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
                                    Text("Liked & Recently Played", color = p.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                    val libraryItems = (likedItems + recentItems).distinctBy { it.id }
                                    val libState = if (libraryItems.isEmpty()) WebFeedState.Empty("Play or like songs to build your Library.") else WebFeedState.Loaded(libraryItems)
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
                                    if (v2026Enabled) {
                                        val bottomInset = if (activeTrack != null) 180 else 104
                                        V2026ListenTogetherScreen(
                                            state = togetherClient.uiState,
                                            userDisplayName = currentUser?.name ?: "Host",
                                            activeTrackTitle = activeTrack?.title,
                                            activeTrackArtist = activeTrack?.subtitle,
                                            hasActiveTrack = activeTrack != null,
                                            audioUnlockRequired = audioUnlockRequired,
                                            usingEmbedFallback = usingEmbedFallback,
                                            playbackErrorMessage = playbackError,
                                            bottomInsetDp = bottomInset + (if (usingEmbedFallback) 210 else 0),
                                            onBack = { currentRoute = WebRoute.Home },
                                            onCheckConfig = { togetherClient.checkConfig() },
                                            onCreateSession = {
                                                togetherClient.createSession(
                                                    hostName = currentUser?.name ?: "Host",
                                                    trackId = activeTrack?.id,
                                                    trackTitle = activeTrack?.title,
                                                    trackArtist = activeTrack?.subtitle,
                                                    trackThumbnailUrl = activeTrack?.thumbnailUrl,
                                                    isPlaying = isPlaying,
                                                    positionMs = (currentTimeSec * 1000.0).toLong(),
                                                )
                                            },
                                            onJoinSession = { code ->
                                                togetherClient.joinSession(
                                                    rawCode = code,
                                                    displayName = currentUser?.name ?: "Listener",
                                                )
                                            },
                                            onLeaveSession = { togetherClient.leaveSession() },
                                            onEndSession = { togetherClient.endSession() },
                                            onGrantCoHost = { pid -> togetherClient.setParticipantRole(pid, "co_host") },
                                            onRevokeCoHost = { pid -> togetherClient.setParticipantRole(pid, "listener") },
                                            onRemoveParticipant = { pid -> togetherClient.removeParticipant(pid) },
                                            onUnlockAudio = {
                                                val track = activeTrack
                                                if (usingEmbedFallback) {
                                                    isResolvingAudio = true
                                                    playbackError = null
                                                    sendEmbedCommand("playVideo")
                                                    togetherClient.refreshStateNow()
                                                } else if (audioPlayer.src.isNotBlank()) {
                                                    val requestId = activePlayRequestId
                                                    isResolvingAudio = true
                                                    audioPlayer.play().then(
                                                        onFulfilled = {
                                                            if (activePlayRequestId != requestId) return@then
                                                            audioUnlockRequired = false
                                                            playbackError = null
                                                            if (!audioPlayer.paused && audioPlayer.readyState >= 2) {
                                                                isResolvingAudio = false
                                                                isPlaying = true
                                                            }
                                                            togetherClient.refreshStateNow()
                                                        },
                                                        onRejected = { err ->
                                                            if (activePlayRequestId != requestId) return@then
                                                            isResolvingAudio = false
                                                            isPlaying = false
                                                            playbackError = err?.toString() ?: "Audio unlock failed"
                                                        },
                                                    )
                                                } else if (track != null) {
                                                    playTrack(track, broadcastToSession = false)
                                                }
                                            },
                                            onDismissEnded = { togetherClient.leaveSession() },
                                            onClearError = { togetherClient.clearError() },
                                        )
                                    } else {
                                        Column(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("Jam Together", color = p.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                            Text("Join a Sangeet Jam room from Android or Windows Desktop.", color = p.textSecondary, fontSize = 14.sp)
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (p.isLight) p.surfaceMuted else p.surfaceFill)
                                                    .border(1.dp, p.borderEnd, RoundedCornerShape(12.dp))
                                                    .padding(14.dp),
                                            ) {
                                                BasicTextField(
                                                    value = jamRoomCode,
                                                    onValueChange = { jamRoomCode = it.uppercase().take(12) },
                                                    singleLine = true,
                                                    textStyle = TextStyle(color = p.textPrimary, fontSize = 15.sp),
                                                    cursorBrush = SolidColor(p.accentAccessible),
                                                    modifier = Modifier.fillMaxWidth(),
                                                    decorationBox = { inner ->
                                                        if (jamRoomCode.isEmpty()) Text("Enter Jam Room Code", color = p.textSecondary)
                                                        inner()
                                                    },
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Button(
                                                    onClick = {
                                                        jamStatusText = if (jamRoomCode.isBlank()) "Enter a valid room code first." else "Ready for room $jamRoomCode — start playback on host."
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = p.accentAccessible, contentColor = p.onAccentAccessible),
                                                ) { Text("Join Room") }
                                                OutlinedButton(onClick = { jamRoomCode = ""; jamStatusText = "Not connected" }) { Text("Leave") }
                                            }
                                            Text(jamStatusText, color = p.highlight, fontSize = 13.sp)
                                        }
                                    }
                                }

                                WebRoute.Developers -> {
                                    Column(
                                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Text("Developers", color = p.textPrimary, fontFamily = p.displayFontFamily, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                        WebDeveloperCard(
                                            name = WebCredits.DEV_NAME,
                                            role = WebCredits.DEV_ROLE,
                                            githubHandle = WebCredits.DEV_GITHUB_HANDLE,
                                            githubUrl = WebCredits.DEV_GITHUB_URL,
                                            igHandle = WebCredits.DEV_IG_HANDLE,
                                            igUrl = WebCredits.DEV_IG_URL,
                                        )
                                        WebDeveloperCard(
                                            name = WebCredits.CONTRIB_NAME,
                                            role = WebCredits.CONTRIB_ROLE,
                                            githubHandle = null,
                                            githubUrl = null,
                                            igHandle = WebCredits.CONTRIB_IG_HANDLE,
                                            igUrl = WebCredits.CONTRIB_IG_URL,
                                        )
                                        OutlinedButton(onClick = { openExternalLink(WebCredits.DEV_REPO_URL) }) {
                                            Text("Sangeet Repository on GitHub")
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Made with", color = p.textSecondary, fontSize = 13.sp)
                                            HeartVectorIcon(filled = true, color = p.accentAccessible, sizeDp = 13.dp)
                                            Text("by ${WebCredits.BRAND_NAME}", color = p.textSecondary, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Module U4: Docked Pill-Shaped MiniPlayer on Homepage (Gate OFF only)
                    if (!v2026Enabled) {
                        activeTrack?.let { track ->
                        WinterGlassBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .clickable { isMiniPlayerOpen = true },
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SafeWebArt(track.title, track.thumbnailUrl, bitmapCache, Modifier.size(48.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, color = p.textPrimary, fontFamily = p.displayFontFamily, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(playbackError ?: track.subtitle, color = if (playbackError != null) p.unreadDot else p.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(p.playCircleBg)
                                        .clickable { togglePlayPause(track) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isResolvingAudio) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = p.playCircleIcon, strokeWidth = 2.dp)
                                    } else if (isPlaying) {
                                        PauseVectorIcon(color = p.playCircleIcon, sizeDp = 15.dp)
                                    } else {
                                        PlayVectorIcon(color = p.playCircleIcon, sizeDp = 15.dp)
                                    }
                                }
                            }
                        }
                        }
                    }

                    if (isCompact && !v2026Enabled) {
                        NavigationBar(containerColor = p.bottomNavBg) {
                            listOf(WebRoute.Home, WebRoute.Search, WebRoute.Library, WebRoute.Developers).forEach { route ->
                                NavigationBarItem(
                                    selected = route == currentRoute,
                                    onClick = { currentRoute = route },
                                    icon = { Text(route.label.take(1), color = if (route == currentRoute) p.selectedNavText else p.textSecondary) },
                                    label = { Text(route.label, fontSize = 10.sp) },
                                    colors = NavigationBarItemDefaults.colors(),
                                )
                            }
                        }
                    }
                }

                val miniTrack = activeTrack
                if (v2026Enabled && isMiniPlayerOpen && miniTrack != null) {
                    val isLiked = likedItems.any { it.id == miniTrack.id }
                    val trackRating = ratingsMap[miniTrack.id] ?: 0
                    V2026NowPlayingScreen(
                        track = miniTrack,
                        isCompact = isCompact,
                        isLiked = isLiked,
                        trackRating = trackRating,
                        isPlaying = isPlaying,
                        isResolvingAudio = isResolvingAudio,
                        usingEmbedFallback = usingEmbedFallback,
                        playbackError = playbackError,
                        currentTimeSec = currentTimeSec,
                        durationSec = durationSec,
                        showLyrics = showLyricsInPlayer,
                        lyricsState = lyricsState,
                        bitmapCache = bitmapCache,
                        bottomDockInset = shellBottomInset,
                        onCollapse = { isMiniPlayerOpen = false },
                        onToggleLike = {
                            val updated = if (isLiked) likedItems.filterNot { it.id == miniTrack.id } else listOf(miniTrack) + likedItems
                            likedItems = updated
                            saveStoredItems(LIKED_STORAGE_KEY, updated)
                        },
                        onRate = { star ->
                            val updated = ratingsMap.toMutableMap().also { it[miniTrack.id] = star }
                            ratingsMap = updated
                            saveRatingsMap(updated)
                        },
                        onPrevious = { skipRelative(-1) },
                        onTogglePlayPause = { togglePlayPause(miniTrack) },
                        onNext = { skipRelative(+1) },
                        onSeekToSec = { target -> seekToSec(target) },
                        onToggleLyrics = { showLyricsInPlayer = !showLyricsInPlayer },
                        onRetryLyrics = { retryLyrics() },
                    )
                }

                if (v2026Enabled) {
                    val activePillDest = when {
                        showProfileDialog -> V2026NavDestination.Profile
                        currentRoute == WebRoute.Home -> V2026NavDestination.Home
                        currentRoute == WebRoute.Search -> V2026NavDestination.Search
                        currentRoute == WebRoute.Library -> V2026NavDestination.Library
                        else -> null
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                horizontal = tokens.dock.dockHorizontalMargin,
                                vertical = tokens.dock.dockGap,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(tokens.dock.dockGap),
                    ) {
                        activeTrack?.let { track ->
                            V2026MiniPlayer(
                                track = track,
                                isPlaying = isPlaying,
                                isResolvingAudio = isResolvingAudio,
                                playbackError = playbackError,
                                currentTimeSec = currentTimeSec,
                                durationSec = durationSec,
                                bitmapCache = bitmapCache,
                                onOpenNowPlaying = { isMiniPlayerOpen = true },
                                onTogglePlayPause = { togglePlayPause(track) },
                            )
                        }
                        V2026BottomNavigation(
                            activeDestination = activePillDest,
                            profileAvatarUrl = customAvatarUrl ?: currentUser?.picture,
                            profileInitial = (currentUser?.name ?: "S").take(1).uppercase(),
                            bitmapCache = bitmapCache,
                            onSelect = { dest ->
                                isMiniPlayerOpen = false
                                when (dest) {
                                    V2026NavDestination.Home -> {
                                        showProfileDialog = false
                                        if (currentRoute != WebRoute.Home) currentRoute = WebRoute.Home
                                    }
                                    V2026NavDestination.Search -> {
                                        showProfileDialog = false
                                        if (currentRoute != WebRoute.Search) currentRoute = WebRoute.Search
                                    }
                                    V2026NavDestination.Library -> {
                                        showProfileDialog = false
                                        if (currentRoute != WebRoute.Library) currentRoute = WebRoute.Library
                                    }
                                    V2026NavDestination.Profile -> {
                                        showProfileDialog = !showProfileDialog
                                    }
                                }
                            },
                        )
                    }
                }

                // Expanded Now Playing (Legacy Winter Crystal when Gate OFF)
                if (!v2026Enabled && isMiniPlayerOpen && miniTrack != null) {
                    val isLiked = likedItems.any { it.id == miniTrack.id }
                    val trackRating = ratingsMap[miniTrack.id] ?: 0
                    val bars = remember(miniTrack.id) {
                        val rng = Random(abs(miniTrack.id.hashCode()))
                        List(44) { 0.22f + rng.nextFloat() * 0.78f }
                    }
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
                            .background(p.nowPlayingBgBrush(miniTrack.title))
                            .padding(20.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { isMiniPlayerOpen = false }) { BackChevronIcon(color = p.textPrimary, sizeDp = 18.dp) }
                            Text("PLAYING", color = p.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.6.sp)
                            TextButton(onClick = { showLyricsInPlayer = !showLyricsInPlayer }) {
                                Text(if (showLyricsInPlayer) "Art" else "Lyrics", color = p.highlight, fontSize = 12.sp)
                            }
                        }

                        if (!showLyricsInPlayer) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                SafeWebArt(miniTrack.title, miniTrack.thumbnailUrl, bitmapCache, Modifier.size(260.dp))
                            }
                        } else {
                            WinterGlassBox(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().height(260.dp)) {
                                if (lyricsState.isLoading) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = p.highlight)
                                    }
                                } else if (lyricsState.isInstrumental) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Instrumental track — enjoy the music", color = p.highlight, fontSize = 14.sp)
                                    }
                                } else if (!lyricsState.errorMessage.isNullOrBlank()) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(lyricsState.errorMessage!!, color = p.unreadDot, fontSize = 14.sp)
                                            OutlinedButton(onClick = { retryLyrics() }) { Text("Retry", fontSize = 12.sp) }
                                        }
                                    }
                                } else if (lyricsState.lines.isEmpty()) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("Lyrics not available for this track", color = p.textSecondary, fontSize = 14.sp)
                                    }
                                } else {
                                    val activeLyricIdx = if (lyricsState.isSynced) {
                                        lyricsState.lines.indexOfLast { it.startSec <= currentTimeSec }
                                    } else -1
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        lyricsState.lines.forEachIndexed { idx, line ->
                                            val isCur = idx == activeLyricIdx
                                            Text(
                                                text = line.text,
                                                color = when {
                                                    !lyricsState.isSynced -> p.textPrimary.copy(alpha = 0.88f)
                                                    isCur -> p.textPrimary
                                                    idx < activeLyricIdx -> p.textSecondary.copy(alpha = 0.45f)
                                                    else -> p.textSecondary.copy(alpha = 0.72f)
                                                },
                                                fontFamily = p.devanagariFontFamily,
                                                fontSize = if (isCur) 18.sp else 15.sp,
                                                fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                                                modifier = if (lyricsState.isSynced) Modifier.clickable { seekToSec(line.startSec) } else Modifier,
                                            )
                                        }
                                        if (lyricsState.source.isNotBlank() && lyricsState.source != "none") {
                                            Text("Lyrics: ${lyricsState.source}", color = p.textSecondary.copy(alpha = 0.65f), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(miniTrack.title, color = p.textPrimary, fontFamily = p.displayFontFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(miniTrack.subtitle, color = p.textSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    VerifiedBadgeIcon(sizeDp = 13.dp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    for (s in 1..5) {
                                        Box(
                                            modifier = Modifier.clickable {
                                                val updated = ratingsMap.toMutableMap().also { it[miniTrack.id] = s }
                                                ratingsMap = updated
                                                saveRatingsMap(updated)
                                            },
                                        ) {
                                            StarVectorIcon(
                                                filled = s <= trackRating,
                                                color = if (s <= trackRating) p.accentAccessible else p.textSecondary,
                                                sizeDp = 15.dp,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (trackRating > 0) "$trackRating/5" else "Tap to rate",
                                    color = p.textSecondary,
                                    fontFamily = p.displayFontFamily,
                                    fontSize = 13.sp,
                                )
                            }
                            TextButton(
                                onClick = {
                                    val updated = if (isLiked) likedItems.filterNot { it.id == miniTrack.id } else listOf(miniTrack) + likedItems
                                    likedItems = updated
                                    saveStoredItems(LIKED_STORAGE_KEY, updated)
                                },
                                modifier = Modifier.align(Alignment.BottomEnd),
                            ) {
                                HeartVectorIcon(
                                    filled = isLiked,
                                    color = if (isLiked) p.accentAccessible else p.textPrimary,
                                    sizeDp = 22.dp,
                                )
                            }
                        }

                        // Waveform Scrubber with inline timestamps (1:54 [waveform] 3:35)
                        val frac = if (durationSec > 0.0) (currentTimeSec / durationSec).toFloat().coerceIn(0f, 1f) else 0f
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(formatDuration(currentTimeSec), color = p.textSecondary, fontSize = 11.sp)
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .pointerInput(durationSec) {
                                        detectTapGestures { off ->
                                            val targetFrac = (off.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                                            val target = if (durationSec > 0.0) targetFrac * durationSec else targetFrac * 180.0
                                            seekToSec(target)
                                        }
                                    },
                            ) {
                                val bw = size.width / (bars.size * 1.6f)
                                val gap = bw * 0.6f
                                bars.forEachIndexed { idx, amp ->
                                    val x = idx * (bw + gap)
                                    val h = size.height * amp
                                    val y = (size.height - h) / 2f
                                    val played = (idx.toFloat() / bars.size.toFloat()) <= frac
                                    drawRoundRect(
                                        color = if (played) p.waveformPlayed else p.waveformUnplayed,
                                        topLeft = Offset(x, y),
                                        size = Size(bw, h),
                                        cornerRadius = CornerRadius(bw / 2f, bw / 2f),
                                    )
                                }
                            }
                            Text(if (durationSec > 0.0) formatDuration(durationSec) else "--:--", color = p.textSecondary, fontSize = 11.sp)
                        }

                        // Crystal Transport Controls (clean reference row)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { showLyricsInPlayer = !showLyricsInPlayer }) {
                                Text(if (showLyricsInPlayer) "Art" else "Lyrics", color = p.textSecondary, fontSize = 12.sp)
                            }
                            TextButton(onClick = { skipRelative(-1) }) { PrevVectorIcon(color = p.textPrimary, sizeDp = 20.dp) }
                            WebCrystalButton(
                                onClick = { togglePlayPause(miniTrack) },
                                size = 68.dp,
                                isPlaying = isPlaying,
                                trackSeed = miniTrack.id,
                            ) {
                                if (isResolvingAudio) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = p.textPrimary, strokeWidth = 2.dp)
                                } else if (isPlaying) {
                                    PauseVectorIcon(color = p.textPrimary, sizeDp = 22.dp)
                                } else {
                                    PlayVectorIcon(color = p.textPrimary, sizeDp = 22.dp)
                                }
                            }
                            TextButton(onClick = { skipRelative(+1) }) { NextVectorIcon(color = p.textPrimary, sizeDp = 20.dp) }
                            TextButton(onClick = { showAudioDrawerInPlayer = !showAudioDrawerInPlayer }) {
                                EqBarsIcon(color = if (showAudioDrawerInPlayer) p.accentAccessible else p.textSecondary, sizeDp = 20.dp)
                            }
                        }

                        if (showAudioDrawerInPlayer) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                OutlinedButton(onClick = { seekBySec(-10.0) }) { Text("-10s") }
                                OutlinedButton(onClick = { seekBySec(+10.0) }) { Text("+10s") }
                            }

                            // Volume
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("Volume", color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = volume,
                                    onValueChange = { applyVolume(it) },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(thumbColor = p.highlight, activeTrackColor = p.accentAccessible),
                                    modifier = Modifier.weight(1f),
                                )
                                Text("${(volume * 100).toInt()}%", color = p.textSecondary, fontSize = 12.sp)
                            }

                            // Equalizer (only shown when user toggles EQ button)
                            WinterGlassBox(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Equalizer ($eqPresetName)", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        OutlinedButton(onClick = { eqEnabled = !eqEnabled }) { Text(if (eqEnabled) "EQ: ON" else "EQ: OFF") }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        eqPresets.forEach { (name, gains) ->
                                            FilterChip(
                                                selected = eqPresetName == name,
                                                onClick = { eqPresetName = name; eqBandsDb = gains; eqEnabled = true },
                                                label = { Text(name, fontSize = 11.sp) },
                                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = p.accentAccessible, selectedLabelColor = p.onAccentAccessible),
                                            )
                                        }
                                    }
                                    eqBandsDb.forEachIndexed { idx, gain ->
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Text(eqFreqs[idx], color = p.textSecondary, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                                            Slider(
                                                value = gain,
                                                onValueChange = { v -> eqPresetName = "Custom"; eqBandsDb = eqBandsDb.toMutableList().also { it[idx] = v } },
                                                valueRange = -12f..12f,
                                                enabled = eqEnabled,
                                                colors = SliderDefaults.colors(thumbColor = p.accentAccessible, activeTrackColor = p.accentAccessible),
                                                modifier = Modifier.weight(1f).height(26.dp),
                                            )
                                            Text("${gain.toInt()} dB", color = p.textPrimary, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isMiniPlayerOpen = false }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            DownChevronIcon(color = p.textSecondary, sizeDp = 20.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebDeveloperCard(
    name: String,
    role: String,
    githubHandle: String?,
    githubUrl: String?,
    igHandle: String?,
    igUrl: String?,
) {
    val p = LocalWebPalette.current
    WinterGlassBox(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(p.accentBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name.take(1).uppercase(), color = p.onAccent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Column {
                    Text(name, color = p.textPrimary, fontFamily = p.displayFontFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(role.uppercase(), color = p.highlight, fontSize = 11.sp, letterSpacing = 1.2.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (githubHandle != null && githubUrl != null) {
                    OutlinedButton(onClick = { openExternalLink(githubUrl) }) { Text("GitHub (@$githubHandle)", fontSize = 12.sp) }
                }
                if (igHandle != null && igUrl != null) {
                    OutlinedButton(onClick = { openExternalLink(igUrl) }) { Text("Instagram (@$igHandle)", fontSize = 12.sp) }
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
    val p = LocalWebPalette.current
    when (feedState) {
        is WebFeedState.Loading -> Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = p.highlight)
        }
        is WebFeedState.Empty -> Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(feedState.message, color = p.textSecondary)
        }
        is WebFeedState.Error -> Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(feedState.message, color = p.unreadDot)
            Button(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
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
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isActive) p.selectedNavBg else p.surfaceMuted)
                            .border(1.dp, if (isActive) p.chipSelectedBorder else p.borderEnd, RoundedCornerShape(16.dp))
                            .clickable { onTrackClick(item, feedState.items) }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SafeWebArt(item.title, item.thumbnailUrl, bitmapCache, Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(item.title, color = if (isActive) p.accentAccessible else p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.subtitle, color = p.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
