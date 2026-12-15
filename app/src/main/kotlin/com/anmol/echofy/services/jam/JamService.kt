package com.anmol.echofy.services.jam

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Canonical Jam sync payload.
 * Syncs ONLY track identity + position + UTC epoch timestamp (never stream URLs,
 * and never device-uptime elapsedRealtime so Android & Desktop clocks stay compatible).
 */
data class JamStateMessage(
    val sessionId: String,
    val trackId: String,
    val positionMs: Long,
    val isPlaying: Boolean,
    val hostTimestampUtcMs: Long = System.currentTimeMillis(),
)

sealed interface JamConnectionState {
    data object Idle : JamConnectionState
    data class Hosting(val sessionId: String, val code: String) : JamConnectionState
    data class Joined(val sessionId: String) : JamConnectionState
    data class Reconnecting(val sessionId: String, val attempt: Int, val message: String = "Reconnecting...") : JamConnectionState
    data class Error(val message: String, val recoverable: Boolean = true) : JamConnectionState
}

interface JamRealtimeChannel {
    suspend fun connectHost(sessionId: String, onMessage: suspend (JamStateMessage) -> Unit)
    suspend fun connectGuest(sessionId: String, onState: suspend (JamStateMessage) -> Unit)
    suspend fun sendHostState(state: JamStateMessage)
    suspend fun disconnect()
}

/**
 * Unified Jam coordinator fixing the Phase 0 Jam bugs:
 * 1. Host & guest both use exponential-backoff auto-reconnect ("Reconnecting..." instead of silent freeze).
 * 2. Listeners apply {trackId, positionMs, isPlaying, hostTimestampUtcMs} via AudioEngine.syncTo()
 *    and resolve streams locally via StreamResolver.
 *
 * // TODO(integrate): Adapt TogetherOnlineHost / TogetherClient (Android) and DesktopJamManager (Windows).
 */
class JamService(
    private val channel: JamRealtimeChannel,
    private val scope: CoroutineScope,
    private val onApplyRemoteState: suspend (JamStateMessage) -> Unit,
) {
    private val _state = MutableStateFlow<JamConnectionState>(JamConnectionState.Idle)
    val state: StateFlow<JamConnectionState> = _state.asStateFlow()

    private var connectionJob: Job? = null

    fun startHosting(sessionId: String, code: String) {
        connectionJob?.cancel()
        connectionJob = scope.launch {
            var attempt = 0
            while (true) {
                _state.value = if (attempt == 0) {
                    JamConnectionState.Hosting(sessionId, code)
                } else {
                    JamConnectionState.Reconnecting(sessionId, attempt, "Reconnecting host ($attempt)...")
                }

                val result = runCatching {
                    channel.connectHost(sessionId) { /* handle guest control requests */ }
                }
                if (result.isSuccess) {
                    attempt = 0
                    break
                }

                attempt += 1
                if (attempt > MAX_RECONNECT_ATTEMPTS) {
                    _state.value = JamConnectionState.Error("Host connection lost. Tap to retry.")
                    break
                }
                val backoffMs = (1_000L * (1L shl (attempt - 1))).coerceAtMost(15_000L)
                _state.value = JamConnectionState.Reconnecting(sessionId, attempt)
                delay(backoffMs)
            }
        }
    }

    fun joinSession(sessionId: String) {
        connectionJob?.cancel()
        connectionJob = scope.launch {
            var attempt = 0
            while (true) {
                _state.value = if (attempt == 0) {
                    JamConnectionState.Joined(sessionId)
                } else {
                    JamConnectionState.Reconnecting(sessionId, attempt)
                }

                val result = runCatching {
                    channel.connectGuest(sessionId) { remote ->
                        _state.value = JamConnectionState.Joined(sessionId)
                        onApplyRemoteState(remote)
                    }
                }
                if (result.isSuccess) break

                attempt += 1
                if (attempt > MAX_RECONNECT_ATTEMPTS) {
                    _state.value = JamConnectionState.Error("Disconnected from Jam.")
                    break
                }
                val backoffMs = (1_000L * (1L shl (attempt - 1))).coerceAtMost(15_000L)
                _state.value = JamConnectionState.Reconnecting(sessionId, attempt)
                delay(backoffMs)
            }
        }
    }

    suspend fun publishHostState(state: JamStateMessage) {
        runCatching { channel.sendHostState(state) }
    }

    suspend fun leave() {
        connectionJob?.cancel()
        connectionJob = null
        runCatching { channel.disconnect() }
        _state.value = JamConnectionState.Idle
    }

    companion object {
        private const val MAX_RECONNECT_ATTEMPTS = 5
    }
}
