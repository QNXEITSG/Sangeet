package com.anmol.echofy.services.audio

import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves a [Track] ID to a playable [ResolvedStream] at play time.
 * Stream URLs are ephemeral and MUST NEVER be persisted to disk.
 */
interface StreamResolver {
    suspend fun resolve(
        track: Track,
        qualityHint: StreamQuality = StreamQuality.AUTO,
    ): Result<ResolvedStream>

    fun invalidate(trackId: String)
}

/**
 * Skeleton YouTube/Innertube resolver with short-lived in-memory cache
 * (cleared on invalidate) and quality fallback support.
 *
 * // TODO(integrate): Wire YTPlayerUtils.playerResponseForPlayback (Android) and NewPipe/Innertube (Desktop).
 */
class YouTubeStreamResolver(
    private val fetcher: suspend (track: Track, qualityHint: StreamQuality) -> ResolvedStream,
) : StreamResolver {

    private val memoryCache = ConcurrentHashMap<String, ResolvedStream>()

    override suspend fun resolve(
        track: Track,
        qualityHint: StreamQuality,
    ): Result<ResolvedStream> = runCatching {
        val cached = memoryCache[track.id]
        val now = System.currentTimeMillis()
        if (cached != null && qualityHint == cached.quality && (cached.expiresAtEpochMs == null || cached.expiresAtEpochMs > now)) {
            return@runCatching cached
        }

        val resolved = fetcher(track, qualityHint)
        memoryCache[track.id] = resolved
        resolved
    }

    override fun invalidate(trackId: String) {
        memoryCache.remove(trackId)
    }
}
