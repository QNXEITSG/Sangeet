package com.anmol.echofy.services.audio

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class PlaybackErrorKind {
    NETWORK_OFFLINE,
    TIMEOUT,
    URL_EXPIRED,
    NOT_FOUND,
    GEO_OR_REGION_BLOCKED,
    DECODE_FAILED,
    UNSUPPORTED_FORMAT,
    RESOLVER_FAILED,
    UNKNOWN,
}

data class PlaybackError(
    val kind: PlaybackErrorKind,
    val message: String,
    val httpCode: Int? = null,
    val cause: Throwable? = null,
    val retryable: Boolean = kind in setOf(
        PlaybackErrorKind.NETWORK_OFFLINE,
        PlaybackErrorKind.TIMEOUT,
        PlaybackErrorKind.URL_EXPIRED,
    ),
)

/**
 * Maps platform/network/resolver exceptions into a deterministic [PlaybackError].
 *
 * // TODO(integrate): Map ExoPlayer PlaybackException.errorCode (ERROR_CODE_IO_*, ERROR_CODE_DECODING_*) here.
 */
object PlaybackErrorClassifier {
    fun classify(
        throwable: Throwable?,
        httpCode: Int? = null,
        isNetworkConnected: Boolean = true,
        fromResolver: Boolean = false,
    ): PlaybackError {
        if (!isNetworkConnected) {
            return PlaybackError(
                kind = PlaybackErrorKind.NETWORK_OFFLINE,
                message = "No internet connection",
                httpCode = httpCode,
                cause = throwable,
            )
        }

        when (httpCode) {
            403, 410 -> return PlaybackError(
                kind = PlaybackErrorKind.URL_EXPIRED,
                message = "Stream URL expired (HTTP $httpCode)",
                httpCode = httpCode,
                cause = throwable,
            )
            404 -> return PlaybackError(
                kind = PlaybackErrorKind.NOT_FOUND,
                message = "Stream not found (HTTP 404)",
                httpCode = httpCode,
                cause = throwable,
            )
        }

        val root = generateSequence(throwable) { it.cause }.lastOrNull()
        val msg = root?.message.orEmpty()

        return when {
            root is SocketTimeoutException -> PlaybackError(
                kind = PlaybackErrorKind.TIMEOUT,
                message = "Connection timed out",
                cause = throwable,
            )
            root is UnknownHostException -> PlaybackError(
                kind = PlaybackErrorKind.NETWORK_OFFLINE,
                message = "Network unreachable",
                cause = throwable,
            )
            msg.contains("403") || msg.contains("410") -> PlaybackError(
                kind = PlaybackErrorKind.URL_EXPIRED,
                message = "Stream URL expired",
                cause = throwable,
            )
            msg.contains("geo", ignoreCase = true) || msg.contains("region", ignoreCase = true) -> PlaybackError(
                kind = PlaybackErrorKind.GEO_OR_REGION_BLOCKED,
                message = "Track is unavailable in your region",
                cause = throwable,
            )
            msg.contains("decode", ignoreCase = true) -> PlaybackError(
                kind = PlaybackErrorKind.DECODE_FAILED,
                message = "Audio decode failed",
                cause = throwable,
            )
            msg.contains("format", ignoreCase = true) || msg.contains("mime", ignoreCase = true) -> PlaybackError(
                kind = PlaybackErrorKind.UNSUPPORTED_FORMAT,
                message = "Unsupported audio format",
                cause = throwable,
            )
            fromResolver -> PlaybackError(
                kind = PlaybackErrorKind.RESOLVER_FAILED,
                message = msg.ifBlank { "Could not resolve audio stream" },
                cause = throwable,
            )
            root is IOException -> PlaybackError(
                kind = PlaybackErrorKind.TIMEOUT,
                message = msg.ifBlank { "Network I/O error" },
                cause = throwable,
            )
            else -> PlaybackError(
                kind = PlaybackErrorKind.UNKNOWN,
                message = msg.ifBlank { "Unknown playback error" },
                cause = throwable,
            )
        }
    }
}
