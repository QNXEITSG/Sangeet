package com.anmol.echofy.shared.errors

import com.anmol.echofy.state.UiToastStore
import kotlinx.coroutines.CoroutineExceptionHandler

/**
 * Installs process-wide uncaught exception and coroutine exception handlers
 * so background failures are captured by [ErrorReporter] instead of silently vanishing.
 *
 * // TODO(integrate): Install in App.onCreate() and replace SilentHandler in MusicService.kt.
 */
class GlobalErrorHandler(
    private val reporter: ErrorReporter,
    private val toastStore: UiToastStore? = null,
) {
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    val coroutineExceptionHandler: CoroutineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        reporter.capture(throwable, context = mapOf("source" to "coroutine"))
        val appError = (throwable as? AppError) ?: AppError.Unexpected(cause = throwable)
        toastStore?.showError(appError)
    }

    fun install() {
        val current = Thread.getDefaultUncaughtExceptionHandler()
        if (current === uncaughtHandler) return
        previousHandler = current
        Thread.setDefaultUncaughtExceptionHandler(uncaughtHandler)
    }

    private val uncaughtHandler = Thread.UncaughtExceptionHandler { thread, throwable ->
        reporter.capture(
            throwable,
            context = mapOf("source" to "uncaught", "thread" to thread.name),
        )
        previousHandler?.uncaughtException(thread, throwable)
    }
}
