package com.anmol.echofy.services.audio

import android.content.Context
import android.net.ConnectivityManager
import com.anmol.echofy.constants.AudioQuality
import com.anmol.echofy.utils.YTPlayerUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Concrete Android [StreamResolver] backed by [YTPlayerUtils.playerResponseForPlayback].
 * Resolves stream URLs at play time and NEVER persists URLs to disk.
 */
@Singleton
class AndroidYouTubeStreamResolver @Inject constructor(
    @ApplicationContext private val context: Context,
) : StreamResolver {

    private val memoryCache = ConcurrentHashMap<String, ResolvedStream>()

    override suspend fun resolve(
        track: Track,
        qualityHint: StreamQuality,
    ): Result<ResolvedStream> {
        val now = System.currentTimeMillis()
        memoryCache[track.id]?.let { cached ->
            if (cached.quality == qualityHint && (cached.expiresAtEpochMs == null || cached.expiresAtEpochMs > now)) {
                return Result.success(cached)
            }
        }

        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val audioQuality = when (qualityHint) {
            StreamQuality.HIGH -> AudioQuality.HIGHEST
            StreamQuality.LOW -> AudioQuality.LOW
            StreamQuality.AUTO -> AudioQuality.AUTO
        }

        return YTPlayerUtils.playerResponseForPlayback(
            videoId = track.id,
            audioQuality = audioQuality,
            connectivityManager = connectivityManager,
        ).map { data ->
            val ttlMs = ((data.streamExpiresInSeconds - 60).coerceAtLeast(30)) * 1_000L
            ResolvedStream(
                trackId = track.id,
                url = data.streamUrl,
                mimeType = data.format.mimeType,
                bitrateKbps = data.format.bitrate?.div(1000),
                quality = qualityHint,
                expiresAtEpochMs = System.currentTimeMillis() + ttlMs,
            ).also { resolved ->
                memoryCache[track.id] = resolved
            }
        }
    }

    override fun invalidate(trackId: String) {
        memoryCache.remove(trackId)
    }
}
