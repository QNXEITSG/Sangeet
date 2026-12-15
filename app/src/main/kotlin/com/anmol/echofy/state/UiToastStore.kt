package com.anmol.echofy.state

import com.anmol.echofy.shared.errors.AppError
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class UiToast(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val isError: Boolean = false,
)

/**
 * Deduplicates identical toast/error messages within [dedupeWindowMs]
 * so transient bursts (e.g., multiple failing queue items) do not spam the user.
 *
 * // TODO(integrate): Render active toasts in AppShell SnackbarHost.
 */
class UiToastStore(
    private val dedupeWindowMs: Long = 5_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val _toasts = MutableStateFlow<List<UiToast>>(emptyList())
    val toasts: StateFlow<List<UiToast>> = _toasts.asStateFlow()

    private val recentKeys = ConcurrentHashMap<String, Long>()

    fun showError(
        error: AppError,
        actionLabel: String? = if (error.retryable) "Retry" else null,
        onAction: (() -> Unit)? = null,
    ) {
        showMessage(
            message = error.userMessage,
            dedupeKey = "${error.kind}:${error.userMessage}",
            actionLabel = actionLabel,
            onAction = onAction,
            isError = true,
        )
    }

    fun showMessage(
        message: String,
        dedupeKey: String = message,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null,
        isError: Boolean = false,
    ) {
        val now = clockMs()
        val lastShown = recentKeys[dedupeKey]
        if (lastShown != null && (now - lastShown) < dedupeWindowMs) {
            return
        }
        recentKeys[dedupeKey] = now
        val toast = UiToast(
            message = message,
            actionLabel = actionLabel,
            onAction = onAction,
            isError = isError,
        )
        _toasts.update { (it + toast).takeLast(3) }
    }

    fun dismiss(id: String) {
        _toasts.update { list -> list.filterNot { it.id == id } }
    }

    fun clear() {
        _toasts.value = emptyList()
    }
}
