package com.anmol.echofy.shared.errors

enum class AppErrorKind {
    NETWORK,
    AUTH,
    PLAYBACK,
    PERSISTENCE,
    SYNC,
    JAM,
    ASSET,
    UNEXPECTED,
}

/**
 * Base error hierarchy for Sangeet.
 * Replaces silent catch blocks with structured, user-safe, actionable errors.
 */
sealed class AppError(
    val kind: AppErrorKind,
    val userMessage: String,
    val retryable: Boolean,
    override val cause: Throwable? = null,
    val context: Map<String, String> = emptyMap(),
) : Exception(userMessage, cause) {

    class Network(
        userMessage: String = "Network error. Check your connection.",
        retryable: Boolean = true,
        cause: Throwable? = null,
        context: Map<String, String> = emptyMap(),
    ) : AppError(AppErrorKind.NETWORK, userMessage, retryable, cause, context)

    class Auth(
        userMessage: String = "Session expired. Please sign in again.",
        retryable: Boolean = false,
        cause: Throwable? = null,
        context: Map<String, String> = emptyMap(),
    ) : AppError(AppErrorKind.AUTH, userMessage, retryable, cause, context)

    class Playback(
        userMessage: String = "Couldn't play this song.",
        retryable: Boolean = true,
        cause: Throwable? = null,
        context: Map<String, String> = emptyMap(),
    ) : AppError(AppErrorKind.PLAYBACK, userMessage, retryable, cause, context)

    class Persistence(
        userMessage: String = "Could not save local data.",
        retryable: Boolean = false,
        cause: Throwable? = null,
        context: Map<String, String> = emptyMap(),
    ) : AppError(AppErrorKind.PERSISTENCE, userMessage, retryable, cause, context)

    class Sync(
        userMessage: String = "Sync delayed. Changes saved locally.",
        retryable: Boolean = true,
        cause: Throwable? = null,
        context: Map<String, String> = emptyMap(),
    ) : AppError(AppErrorKind.SYNC, userMessage, retryable, cause, context)

    class Jam(
        userMessage: String = "Jam connection interrupted. Reconnecting...",
        retryable: Boolean = true,
        cause: Throwable? = null,
        context: Map<String, String> = emptyMap(),
    ) : AppError(AppErrorKind.JAM, userMessage, retryable, cause, context)

    class Unexpected(
        userMessage: String = "Something went wrong.",
        retryable: Boolean = false,
        cause: Throwable? = null,
        context: Map<String, String> = emptyMap(),
    ) : AppError(AppErrorKind.UNEXPECTED, userMessage, retryable, cause, context)
}
