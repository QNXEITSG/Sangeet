package com.anmol.echofy.features.header

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class NotificationType {
    UPDATE_AVAILABLE,
    JAM_INVITE,
    SYSTEM,
}

data class InAppNotification(
    val id: String,
    val type: NotificationType,
    val title: String,
    val body: String,
    val createdAtEpochMs: Long,
    val read: Boolean = false,
    val actionRoute: String? = null,
)

/**
 * In-app-only notification store (updates, Jam invites, system messages).
 *
 * // TODO(integrate): Persist via PersistenceAdapter and feed from Updater / JamService.
 */
class NotificationStore {
    private val _items = MutableStateFlow<List<InAppNotification>>(emptyList())
    val items: StateFlow<List<InAppNotification>> = _items.asStateFlow()

    fun push(notification: InAppNotification) {
        _items.update { list ->
            listOf(notification) + list.filterNot { it.id == notification.id }
        }
    }

    fun markRead(id: String) {
        _items.update { list -> list.map { if (it.id == id) it.copy(read = true) else it } }
    }

    fun markAllAsRead() {
        _items.update { list -> list.map { it.copy(read = true) } }
    }

    fun hasUnread(): Boolean = _items.value.any { !it.read }
}
