package com.anmol.echofy.services.taste

import com.anmol.echofy.services.audio.Track
import com.anmol.echofy.services.cache.ApiCache
import kotlin.math.exp
import kotlin.math.ln
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface PlaybackSignal {
    val track: Track
    val timestampMs: Long
    val hourOfDay: Int

    data class PlayStart(override val track: Track, override val timestampMs: Long, override val hourOfDay: Int) : PlaybackSignal
    data class Completed(override val track: Track, val completionRatio: Float, override val timestampMs: Long, override val hourOfDay: Int) : PlaybackSignal
    data class Skipped(override val track: Track, val positionMs: Long, override val timestampMs: Long, override val hourOfDay: Int) : PlaybackSignal
    data class Replayed(override val track: Track, override val timestampMs: Long, override val hourOfDay: Int) : PlaybackSignal
    data class Liked(override val track: Track, val liked: Boolean, override val timestampMs: Long, override val hourOfDay: Int) : PlaybackSignal
    data class NotInterestedTrack(override val track: Track, override val timestampMs: Long, override val hourOfDay: Int) : PlaybackSignal
    data class BlockArtist(override val track: Track, val artistName: String, override val timestampMs: Long, override val hourOfDay: Int) : PlaybackSignal
}

/**
 * Logs playback & explicit feedback signals locally (privacy-by-default).
 */
class PlaybackEventsLogger(
    private val tasteEngine: TasteEngine,
    private val isHistoryPaused: () -> Boolean = { false },
) {
    fun log(signal: PlaybackSignal) {
        if (isHistoryPaused() && signal !is PlaybackSignal.NotInterestedTrack && signal !is PlaybackSignal.BlockArtist) {
            return
        }
        tasteEngine.ingest(signal)
    }
}

data class TasteProfileSnapshot(
    val artistAffinities: Map<String, Float> = emptyMap(),
    val trackAffinities: Map<String, Float> = emptyMap(),
    val blockedTrackIds: Set<String> = emptySet(),
    val blockedArtists: Set<String> = emptySet(),
    val recentTrackIds: List<String> = emptyList(),
)

/**
 * On-device local-first taste profile with 60-day exponential decay.
 *
 * // TODO(integrate): Persist TasteProfileSnapshot to Room/DataStore (never sync unless user opts in).
 */
class TasteEngine(
    private val halfLifeDays: Double = 60.0,
) {
    private val artistScores = LinkedHashMap<String, Pair<Float, Long>>()
    private val trackScores = LinkedHashMap<String, Pair<Float, Long>>()
    private val blockedTracks = LinkedHashSet<String>()
    private val blockedArtists = LinkedHashSet<String>()
    private val recentTracks = ArrayDeque<String>(50)

    private val _snapshot = MutableStateFlow(TasteProfileSnapshot())
    val snapshot: StateFlow<TasteProfileSnapshot> = _snapshot.asStateFlow()

    fun ingest(signal: PlaybackSignal) {
        val now = signal.timestampMs
        when (signal) {
            is PlaybackSignal.PlayStart -> {
                recordRecent(signal.track.id)
                addWeight(signal.track, weight = 0.2f, nowMs = now)
            }
            is PlaybackSignal.Completed -> {
                val w = if (signal.completionRatio >= 0.80f) 2.5f else 0.5f
                addWeight(signal.track, weight = w, nowMs = now)
            }
            is PlaybackSignal.Skipped -> {
                val w = if (signal.positionMs <= 10_000L) -2.0f else -0.4f
                addWeight(signal.track, weight = w, nowMs = now)
            }
            is PlaybackSignal.Replayed -> addWeight(signal.track, weight = 2.0f, nowMs = now)
            is PlaybackSignal.Liked -> addWeight(signal.track, weight = if (signal.liked) 3.0f else -1.5f, nowMs = now)
            is PlaybackSignal.NotInterestedTrack -> {
                blockedTracks.add(signal.track.id)
                addWeight(signal.track, weight = -5.0f, nowMs = now)
            }
            is PlaybackSignal.BlockArtist -> {
                blockedArtists.add(signal.artistName.lowercase())
            }
        }
        publishSnapshot(now)
    }

    fun seedOnboardingArtists(artists: List<String>) {
        val now = System.currentTimeMillis()
        artists.forEach { artist ->
            val current = artistScores[artist]?.first ?: 0f
            artistScores[artist] = (current + 3.0f) to now
        }
        publishSnapshot(now)
    }

    fun reset() {
        artistScores.clear()
        trackScores.clear()
        blockedTracks.clear()
        blockedArtists.clear()
        recentTracks.clear()
        _snapshot.value = TasteProfileSnapshot()
    }

    fun isColdStart(): Boolean = artistScores.isEmpty() && trackScores.isEmpty()

    private fun addWeight(track: Track, weight: Float, nowMs: Long) {
        val prevTrack = decayedScore(trackScores[track.id], nowMs)
        trackScores[track.id] = (prevTrack + weight) to nowMs
        track.artists.forEach { artist ->
            val prevArtist = decayedScore(artistScores[artist], nowMs)
            artistScores[artist] = (prevArtist + weight) to nowMs
        }
    }

    private fun decayedScore(entry: Pair<Float, Long>?, nowMs: Long): Float {
        if (entry == null) return 0f
        val ageDays = ((nowMs - entry.second).coerceAtLeast(0L)) / (1000.0 * 60.0 * 60.0 * 24.0)
        val lambda = ln(2.0) / halfLifeDays
        return (entry.first * exp(-lambda * ageDays)).toFloat()
    }

    private fun recordRecent(trackId: String) {
        if (recentTracks.size >= 50) recentTracks.removeFirst()
        recentTracks.addLast(trackId)
    }

    private fun publishSnapshot(nowMs: Long) {
        _snapshot.value = TasteProfileSnapshot(
            artistAffinities = artistScores.mapValues { decayedScore(it.value, nowMs) },
            trackAffinities = trackScores.mapValues { decayedScore(it.value, nowMs) },
            blockedTrackIds = blockedTracks.toSet(),
            blockedArtists = blockedArtists.toSet(),
            recentTrackIds = recentTracks.toList(),
        )
    }
}

data class HomeShelf(
    val id: String,
    val title: String,
    val reason: String,
    val items: List<Track>,
    val isStaleFromCache: Boolean = false,
)

/**
 * Generates, ranks, and diversity-reranks recommendations with ApiCache stale fallback.
 *
 * // TODO(integrate): Connect candidateFetcher to :innertube radio/related endpoints and HomeViewModel.
 */
class RecommendationService(
    private val tasteEngine: TasteEngine,
    private val apiCache: ApiCache,
) {
    suspend fun getHomeShelves(
        isJamActive: Boolean,
        candidateFetcher: suspend () -> Result<List<Track>>,
        localLibraryFallback: () -> List<Track>,
    ): List<HomeShelf> {
        val profile = tasteEngine.snapshot.value
        val result = apiCache.getOrRevalidate(
            key = "home_recs_v1",
            ttlMs = ApiCache.TTL_RECS_MS,
            fetch = candidateFetcher,
        )

        val candidates = result.getOrNull().orEmpty().ifEmpty { localLibraryFallback() }
        val ranked = rankAndDiversify(candidates, profile, maxConsecutiveSameArtist = 1)
        val isStale = result.isFailure && candidates.isNotEmpty()

        val seedArtist = profile.artistAffinities.maxByOrNull { it.value }?.key
        val madeForYouReason = if (seedArtist != null) "Because you played $seedArtist" else "Trending & Quick Picks"

        return listOf(
            HomeShelf(
                id = "made_for_you",
                title = "Made for you",
                reason = madeForYouReason,
                items = ranked.take(15),
                isStaleFromCache = isStale,
            ),
            HomeShelf(
                id = "quick_picks",
                title = "Quick picks",
                reason = if (isJamActive) "Jam active (Autoplay paused)" else "Matched to your taste",
                items = ranked.drop(15).take(15).ifEmpty { ranked.take(10) },
                isStaleFromCache = isStale,
            ),
        )
    }

    fun rankAndDiversify(
        candidates: List<Track>,
        profile: TasteProfileSnapshot,
        maxConsecutiveSameArtist: Int = 1,
    ): List<Track> {
        val filtered = candidates.filter { track ->
            track.id !in profile.blockedTrackIds &&
                track.artists.none { it.lowercase() in profile.blockedArtists }
        }

        val scored = filtered.sortedByDescending { track ->
            val artistAffinity = track.artists.maxOfOrNull { profile.artistAffinities[it] ?: 0f } ?: 0f
            val trackAffinity = profile.trackAffinities[track.id] ?: 0f
            val repeatPenalty = if (track.id in profile.recentTrackIds) 3.0f else 0f
            val novelty = if (trackAffinity == 0f) 0.5f else 0f
            (1.2f * artistAffinity) + trackAffinity + novelty - repeatPenalty
        }

        // Diversity re-ranker: cap consecutive same-artist items
        val result = ArrayList<Track>(scored.size)
        val remaining = scored.toMutableList()
        var lastArtist: String? = null
        var streak = 0

        while (remaining.isNotEmpty()) {
            val pickIdx = remaining.indexOfFirst { t ->
                val primary = t.artists.firstOrNull()?.lowercase()
                primary == null || primary != lastArtist || streak < maxConsecutiveSameArtist
            }.let { if (it >= 0) it else 0 }

            val picked = remaining.removeAt(pickIdx)
            val primary = picked.artists.firstOrNull()?.lowercase()
            if (primary != null && primary == lastArtist) streak++ else {
                lastArtist = primary
                streak = 1
            }
            result.add(picked)
        }
        return result
    }
}
