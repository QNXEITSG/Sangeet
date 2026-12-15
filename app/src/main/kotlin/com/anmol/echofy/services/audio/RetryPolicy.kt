package com.anmol.echofy.services.audio

sealed interface FallbackAction {
    data object ReResolveAndResume : FallbackAction
    data class BackoffRetry(val delayMs: Long) : FallbackAction
    data object WaitForConnectivity : FallbackAction
    data object TryAlternateQuality : FallbackAction
    data class SkipTrack(val reason: String) : FallbackAction
    data class StopWithBanner(val message: String) : FallbackAction
}

data class RetryContext(
    val attempt: Int,
    val hasRetriedUrlExpired: Boolean,
    val hasTriedAlternateQuality: Boolean,
    val consecutiveFailures: Int,
    val isNetworkConnected: Boolean,
)

interface RetryPolicy {
    fun decide(error: PlaybackError, context: RetryContext): FallbackAction
}

/**
 * Default fallback policy:
 * 1. URL_EXPIRED -> invalidate, re-resolve once, resume at last position.
 * 2. TIMEOUT / NETWORK_* -> exponential backoff (1s, 2s, 4s), max 3 attempts; if offline, wait for connectivity.
 * 3. NOT_FOUND / DECODE_FAILED / UNSUPPORTED_FORMAT -> try alternate quality once.
 * 4. Still failing -> mark unplayable, toast, auto-skip.
 * 5. >= 3 consecutive track failures -> stop and show persistent banner.
 */
class DefaultRetryPolicy(
    private val maxNetworkAttempts: Int = 3,
    private val maxConsecutiveTrackFailures: Int = 3,
    private val baseBackoffMs: Long = 1_000L,
) : RetryPolicy {

    override fun decide(error: PlaybackError, context: RetryContext): FallbackAction {
        if (!context.isNetworkConnected || error.kind == PlaybackErrorKind.NETWORK_OFFLINE) {
            return FallbackAction.WaitForConnectivity
        }

        when (error.kind) {
            PlaybackErrorKind.URL_EXPIRED -> {
                if (!context.hasRetriedUrlExpired) {
                    return FallbackAction.ReResolveAndResume
                }
            }
            PlaybackErrorKind.TIMEOUT -> {
                if (context.attempt < maxNetworkAttempts) {
                    val delayMs = baseBackoffMs * (1L shl context.attempt) // 1s, 2s, 4s
                    return FallbackAction.BackoffRetry(delayMs)
                }
            }
            PlaybackErrorKind.NOT_FOUND,
            PlaybackErrorKind.DECODE_FAILED,
            PlaybackErrorKind.UNSUPPORTED_FORMAT -> {
                if (!context.hasTriedAlternateQuality) {
                    return FallbackAction.TryAlternateQuality
                }
            }
            PlaybackErrorKind.GEO_OR_REGION_BLOCKED,
            PlaybackErrorKind.RESOLVER_FAILED,
            PlaybackErrorKind.UNKNOWN,
            PlaybackErrorKind.NETWORK_OFFLINE -> Unit
        }

        val nextConsecutive = context.consecutiveFailures + 1
        return if (nextConsecutive >= maxConsecutiveTrackFailures) {
            FallbackAction.StopWithBanner(
                "Playback stopped after $nextConsecutive failed tracks. Check your connection and retry.",
            )
        } else {
            FallbackAction.SkipTrack("Couldn't play this song (${error.kind}). Skipping...")
        }
    }
}
