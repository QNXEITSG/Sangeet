package com.anmol.echofy.services.sync

import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SyncStatus { IDLE, SYNCING, OFFLINE, ERROR }

data class SyncRecord(
    val id: String,
    val entityType: String,
    val fields: Map<String, String?>,
    val updatedAtEpochMs: Long,
    val deviceId: String,
    val deletedAtEpochMs: Long? = null,
)

data class OutboxMutation(
    val mutationId: String = UUID.randomUUID().toString(),
    val record: SyncRecord,
    val attempts: Int = 0,
)

interface SyncTransport {
    suspend fun push(mutations: List<OutboxMutation>): Result<Unit>
    suspend fun pull(sinceEpochMs: Long): Result<List<SyncRecord>>
}

interface OutboxStore {
    suspend fun enqueue(mutation: OutboxMutation)
    suspend fun pending(): List<OutboxMutation>
    suspend fun markAcked(mutationIds: List<String>)
    suspend fun incrementAttempt(mutationId: String)
    suspend fun clear()
}

/**
 * Per-field Last-Write-Wins (LWW) conflict resolver with tombstone support for deletes.
 */
object LwwConflictResolver {
    fun resolve(local: SyncRecord, remote: SyncRecord): SyncRecord {
        val latestDeleted = listOfNotNull(local.deletedAtEpochMs, remote.deletedAtEpochMs).maxOrNull()
        val winnerIsRemote = when {
            remote.updatedAtEpochMs != local.updatedAtEpochMs -> remote.updatedAtEpochMs > local.updatedAtEpochMs
            else -> remote.deviceId >= local.deviceId
        }
        val mergedFields = if (winnerIsRemote) {
            local.fields + remote.fields
        } else {
            remote.fields + local.fields
        }
        return SyncRecord(
            id = local.id,
            entityType = local.entityType,
            fields = mergedFields,
            updatedAtEpochMs = maxOf(local.updatedAtEpochMs, remote.updatedAtEpochMs),
            deviceId = if (winnerIsRemote) remote.deviceId else local.deviceId,
            deletedAtEpochMs = latestDeleted,
        )
    }
}

/**
 * Offline-first synchronization service:
 * - Optimistic local write -> persistent outbox -> debounced flush when online
 * - Exponential backoff on transient failures
 * - Pulls on login, foreground, and periodic timer
 *
 * // TODO(integrate): Back OutboxStore with Room entity so queued edits survive app kills.
 */
class SyncService(
    private val outbox: OutboxStore,
    private val transport: SyncTransport,
    private val scope: CoroutineScope,
    private val onApplyRemote: suspend (List<SyncRecord>) -> Unit = {},
) {
    private val _status = MutableStateFlow(SyncStatus.IDLE)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private var isOnline: Boolean = true
    private var lastPulledEpochMs: Long = 0L
    private var flushJob: Job? = null
    private var periodicJob: Job? = null

    fun startPeriodicSync(intervalMs: Long = 5 * 60_000L) {
        periodicJob?.cancel()
        periodicJob = scope.launch {
            while (true) {
                delay(intervalMs)
                if (isOnline) syncNow()
            }
        }
    }

    suspend fun enqueueLocalChange(record: SyncRecord) {
        outbox.enqueue(OutboxMutation(record = record))
        scheduleFlush(debouncedMs = 500L)
    }

    fun onOnline() {
        isOnline = true
        scheduleFlush(debouncedMs = 0L)
    }

    fun onOffline() {
        isOnline = false
        flushJob?.cancel()
        _status.value = SyncStatus.OFFLINE
    }

    fun onAppBackground() {
        if (isOnline) scheduleFlush(debouncedMs = 0L)
    }

    suspend fun onLogout() {
        flushJob?.cancel()
        periodicJob?.cancel()
        outbox.clear()
        lastPulledEpochMs = 0L
        _status.value = SyncStatus.IDLE
    }

    suspend fun syncNow() {
        if (!isOnline) {
            _status.value = SyncStatus.OFFLINE
            return
        }
        _status.value = SyncStatus.SYNCING

        val pending = outbox.pending()
        if (pending.isNotEmpty()) {
            val pushRes = transport.push(pending)
            if (pushRes.isSuccess) {
                outbox.markAcked(pending.map { it.mutationId })
            } else {
                pending.forEach { outbox.incrementAttempt(it.mutationId) }
                _status.value = SyncStatus.ERROR
                return
            }
        }

        transport.pull(lastPulledEpochMs)
            .onSuccess { remoteRecords ->
                if (remoteRecords.isNotEmpty()) {
                    onApplyRemote(remoteRecords)
                    lastPulledEpochMs = remoteRecords.maxOf { it.updatedAtEpochMs }
                }
                _status.value = SyncStatus.IDLE
            }
            .onFailure {
                _status.value = SyncStatus.ERROR
            }
    }

    private fun scheduleFlush(debouncedMs: Long) {
        flushJob?.cancel()
        flushJob = scope.launch {
            if (debouncedMs > 0L) delay(debouncedMs)
            var attempt = 0
            while (isOnline) {
                syncNow()
                if (_status.value != SyncStatus.ERROR) break
                val backoffMs = (1_000L * (1L shl attempt.coerceAtMost(5)))
                attempt += 1
                delay(backoffMs)
            }
        }
    }
}
