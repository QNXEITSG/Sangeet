package com.anmol.echofy.features.lyrics

import com.anmol.echofy.services.audio.Track
import com.anmol.echofy.services.cache.ApiCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LyricWord(
    val startMs: Long,
    val text: String,
)

data class LyricLine(
    val startMs: Long,
    val endMs: Long? = null,
    val text: String,
    val words: List<LyricWord> = emptyList(),
)

enum class LyricsKind {
    SYNCED,
    PLAIN,
    NONE,
}

data class Lyrics(
    val kind: LyricsKind,
    val lines: List<LyricLine>,
    val language: String? = null,
    val source: String = "mock",
) {
    companion object {
        val EMPTY = Lyrics(kind = LyricsKind.NONE, lines = emptyList(), source = "none")
    }
}

/**
 * Parses standard LRC (`[mm:ss.xx] text`) and enhanced word-level LRC (`<mm:ss.xx> word`).
 * Malformed LRC falls back to [LyricsKind.PLAIN].
 */
object LrcParser {
    private val lineRegex = Regex("""^\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?](.*)$""")
    private val wordRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>\s*([^<]*)""")

    fun parse(raw: String, source: String = "lrc"): Lyrics {
        val trimmedLines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (trimmedLines.isEmpty()) return Lyrics.EMPTY

        val synced = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()

        for (line in trimmedLines) {
            val match = lineRegex.matchEntire(line)
            if (match != null) {
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val fracMs = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val startMs = (min * 60_000L) + (sec * 1_000L) + fracMs
                val body = match.groupValues[4].trim()

                val words = wordRegex.findAll(body).map { wm ->
                    val wMin = wm.groupValues[1].toLongOrNull() ?: 0L
                    val wSec = wm.groupValues[2].toLongOrNull() ?: 0L
                    val wFracRaw = wm.groupValues[3]
                    val wFracMs = when (wFracRaw.length) {
                        0 -> 0L
                        1 -> (wFracRaw.toLongOrNull() ?: 0L) * 100L
                        2 -> (wFracRaw.toLongOrNull() ?: 0L) * 10L
                        else -> wFracRaw.take(3).toLongOrNull() ?: 0L
                    }
                    LyricWord(
                        startMs = (wMin * 60_000L) + (wSec * 1_000L) + wFracMs,
                        text = wm.groupValues[4].trim(),
                    )
                }.filter { it.text.isNotEmpty() }.toList()

                val cleanText = if (words.isNotEmpty()) {
                    words.joinToString(" ") { it.text }
                } else {
                    body
                }

                synced.add(LyricLine(startMs = startMs, text = cleanText, words = words))
            } else if (!line.startsWith("[")) {
                plain.add(LyricLine(startMs = 0L, text = line))
            }
        }

        if (synced.isNotEmpty()) {
            val sorted = synced.sortedBy { it.startMs }.mapIndexed { idx, item ->
                val nextStart = synced.getOrNull(idx + 1)?.startMs
                item.copy(endMs = nextStart)
            }
            return Lyrics(kind = LyricsKind.SYNCED, lines = sorted, source = source)
        }

        return if (plain.isNotEmpty()) {
            Lyrics(kind = LyricsKind.PLAIN, lines = plain, source = source)
        } else {
            Lyrics.EMPTY
        }
    }

    /**
     * Binary search for the active lyric line index at [positionMs]. Returns -1 before first line.
     */
    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= positionMs) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }
}

interface LyricsProvider {
    val name: String
    suspend fun fetchLyrics(track: Track): Result<Lyrics>
}

/**
 * Development mock provider returning sample synced + word-level LRC.
 * // TODO(integrate): Replace with licensed proxy LyricsProvider (never embed vendor keys in client).
 */
class MockLyricsProvider : LyricsProvider {
    override val name: String = "Sangeet Mock Lyrics"

    override suspend fun fetchLyrics(track: Track): Result<Lyrics> {
        val sampleLrc = """
            [00:01.00] <00:01.00> Winter <00:01.50> breeze <00:02.00> across <00:02.60> the <00:03.00> glass
            [00:05.00] Soft <00:05.50> snow <00:06.10> falling <00:06.80> slow
            [00:13.00] Every <00:13.50> note <00:14.00> stays <00:14.60> crystal <00:15.20> clear
            [00:18.50] Sangeet <00:19.00> playing <00:19.60> through <00:20.10> the <00:20.60> night
        """.trimIndent()
        return Result.success(LrcParser.parse(sampleLrc, source = name))
    }
}

class LyricsService(
    private val provider: LyricsProvider = MockLyricsProvider(),
    private val cache: ApiCache = ApiCache(),
) {
    suspend fun get(track: Track, isOnline: Boolean): Lyrics {
        val result = cache.getOrRevalidate(
            key = "lyrics_${track.id}",
            ttlMs = ApiCache.TTL_METADATA_MS,
            fetch = {
                if (!isOnline) {
                    Result.failure(IllegalStateException("Lyrics not available offline"))
                } else {
                    try {
                        provider.fetchLyrics(track)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        // Retry once on transient provider error
                        runCatching { provider.fetchLyrics(track).getOrThrow() }
                    }
                }
            },
        )
        return result.getOrNull() ?: Lyrics.EMPTY
    }
}

data class LyricsUiState(
    val trackId: String? = null,
    val lyrics: Lyrics = Lyrics.EMPTY,
    val activeLineIndex: Int = -1,
    val timingOffsetMs: Long = 0L,
    val romanizeEnabled: Boolean = false,
    val notice: String? = null,
    val isLoading: Boolean = false,
)

class LyricsStore(
    private val lyricsService: LyricsService = LyricsService(),
) {
    private val _state = MutableStateFlow(LyricsUiState())
    val state: StateFlow<LyricsUiState> = _state.asStateFlow()

    suspend fun onTrackChanged(track: Track?, isOnline: Boolean) {
        if (track == null) {
            _state.value = LyricsUiState()
            return
        }
        _state.update { it.copy(trackId = track.id, isLoading = true, activeLineIndex = -1, notice = null) }
        val loaded = lyricsService.get(track, isOnline)
        _state.update {
            it.copy(
                trackId = track.id,
                lyrics = loaded,
                activeLineIndex = -1,
                isLoading = false,
                notice = if (loaded.kind == LyricsKind.NONE && !isOnline) "Lyrics not available offline" else null,
            )
        }
    }

    fun onPositionTick(positionMs: Long, isPlaying: Boolean) {
        val s = _state.value
        if (!isPlaying || s.lyrics.kind != LyricsKind.SYNCED) return
        val adjusted = (positionMs + s.timingOffsetMs).coerceAtLeast(0L)
        val idx = LrcParser.findActiveLineIndex(s.lyrics.lines, adjusted)
        if (idx != s.activeLineIndex) {
            _state.update { it.copy(activeLineIndex = idx) }
        }
    }

    fun onSeek(positionMs: Long) {
        val s = _state.value
        if (s.lyrics.kind != LyricsKind.SYNCED) return
        val adjusted = (positionMs + s.timingOffsetMs).coerceAtLeast(0L)
        val idx = LrcParser.findActiveLineIndex(s.lyrics.lines, adjusted)
        _state.update { it.copy(activeLineIndex = idx) }
    }

    fun nudgeOffset(deltaMs: Long) {
        _state.update { it.copy(timingOffsetMs = (it.timingOffsetMs + deltaMs).coerceIn(-5_000L, 5_000L)) }
    }

    fun toggleRomanize() {
        _state.update { it.copy(romanizeEnabled = !it.romanizeEnabled) }
    }
}
