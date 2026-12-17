package com.anmol.sangeet.web.together

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.await
import kotlinx.coroutines.launch
import org.w3c.dom.WebSocket
import org.w3c.fetch.RequestInit
import kotlin.js.json

enum class TogetherRole {
    None,
    Host,
    CoHost,
    Listener,
}

enum class TogetherConnectionState {
    Idle,
    Connecting,
    Connected,
    Reconnecting,
    Ended,
    Error,
}

data class TogetherParticipant(
    val participantId: String,
    val displayName: String,
    val role: String,
)

data class TogetherSessionState(
    val code: String,
    val hostName: String,
    val status: String,
    val trackId: String?,
    val trackTitle: String?,
    val trackArtist: String?,
    val trackThumbnailUrl: String?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val seq: Long,
)

data class TogetherUiState(
    val role: TogetherRole = TogetherRole.None,
    val connectionState: TogetherConnectionState = TogetherConnectionState.Idle,
    val session: TogetherSessionState? = null,
    val participants: List<TogetherParticipant> = emptyList(),
    val presenceCount: Int = 0,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val backendConfigured: Boolean? = null,
    val backendNotice: String? = null,
    val isBusy: Boolean = false,
) {
    val canControlPlayback: Boolean
        get() = role == TogetherRole.Host || role == TogetherRole.CoHost
}

class V2026ListenTogetherClient(
    private val scope: CoroutineScope,
    private val onRemoteSync: (TogetherSessionState) -> Unit,
) {
    var uiState by mutableStateOf(TogetherUiState())
        private set

    private var supabaseUrl: String = ""
    private var supabaseAnonKey: String = ""
    private var hostToken: String? = null
    private var guestToken: String? = null
    private var participantId: String = ""
    private var lastAppliedSeq: Long = 0L

    private var ws: WebSocket? = null
    private var heartbeatTimerId: Int? = null
    private var reconnectTimerId: Int? = null
    private var reconnectAttempt: Int = 0
    private var msgRefCounter: Int = 1
    private var intentionalClose: Boolean = false

    fun checkConfig() {
        scope.launch {
            try {
                val res = window.fetch("/api/together/config").await()
                val text = res.text().await()
                val parsed = JSON.parse<dynamic>(text)
                val configured = parsed.configured == true
                if (configured) {
                    supabaseUrl = (parsed.supabaseUrl as? String).orEmpty()
                    supabaseAnonKey = (parsed.supabaseAnonKey as? String).orEmpty()
                    uiState = uiState.copy(backendConfigured = true, backendNotice = null)
                } else {
                    val reason = (parsed.reason as? String) ?: "Supabase credentials are not configured."
                    uiState = uiState.copy(backendConfigured = false, backendNotice = reason)
                }
            } catch (t: Throwable) {
                uiState = uiState.copy(
                    backendConfigured = false,
                    backendNotice = t.message ?: "Unable to reach /api/together/config",
                )
            }
        }
    }

    fun clearError() {
        uiState = uiState.copy(
            errorMessage = null,
            connectionState = if (uiState.session != null) uiState.connectionState else TogetherConnectionState.Idle,
        )
    }

    fun createSession(
        hostName: String,
        trackId: String?,
        trackTitle: String?,
        trackArtist: String?,
        trackThumbnailUrl: String?,
        isPlaying: Boolean,
        positionMs: Long,
    ) {
        if (uiState.isBusy) return
        scope.launch {
            uiState = uiState.copy(
                isBusy = true,
                errorMessage = null,
                statusBanner = null,
                connectionState = TogetherConnectionState.Connecting,
            )
            try {
                if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
                    val cfgRes = window.fetch("/api/together/config").await()
                    val cfgJson = JSON.parse<dynamic>(cfgRes.text().await())
                    if (cfgJson.configured == true) {
                        supabaseUrl = (cfgJson.supabaseUrl as? String).orEmpty()
                        supabaseAnonKey = (cfgJson.supabaseAnonKey as? String).orEmpty()
                    }
                }
                val body = JSON.stringify(
                    json(
                        "hostName" to hostName,
                        "trackId" to trackId,
                        "trackTitle" to trackTitle,
                        "trackArtist" to trackArtist,
                        "trackThumbnailUrl" to trackThumbnailUrl,
                        "isPlaying" to isPlaying,
                        "positionMs" to positionMs.toDouble(),
                    ),
                )
                val res = window.fetch(
                    "/api/together/create",
                    RequestInit(
                        method = "POST",
                        headers = json("Content-Type" to "application/json"),
                        body = body,
                    ),
                ).await()
                val text = res.text().await()
                val parsed = JSON.parse<dynamic>(text)
                if (!res.ok) {
                    val msg = (parsed.error as? String) ?: "Could not create session (HTTP ${res.status})."
                    uiState = uiState.copy(
                        isBusy = false,
                        connectionState = TogetherConnectionState.Error,
                        errorMessage = msg,
                    )
                    return@launch
                }

                val session = parseSession(parsed.session)
                hostToken = parsed.hostToken as? String
                guestToken = null
                participantId = "host-${session.code}"
                lastAppliedSeq = session.seq

                uiState = uiState.copy(
                    role = TogetherRole.Host,
                    connectionState = TogetherConnectionState.Connected,
                    session = session,
                    participants = emptyList(),
                    presenceCount = 1,
                    isBusy = false,
                    errorMessage = null,
                    statusBanner = "Session live. Share code ${session.code} with listeners.",
                    backendConfigured = true,
                )
                connectRealtime(session.code, hostName.ifBlank { "Host" }, "host")
            } catch (t: Throwable) {
                uiState = uiState.copy(
                    isBusy = false,
                    connectionState = TogetherConnectionState.Error,
                    errorMessage = t.message ?: "Failed to create session.",
                )
            }
        }
    }

    fun joinSession(rawCode: String, displayName: String) {
        if (uiState.isBusy) return
        val trimmed = rawCode.trim()
        if (!Regex("^\\d{6}$").matches(trimmed)) {
            uiState = uiState.copy(
                errorMessage = "Enter an exact 6-digit numeric session code.",
            )
            return
        }
        scope.launch {
            uiState = uiState.copy(
                isBusy = true,
                errorMessage = null,
                statusBanner = null,
                connectionState = TogetherConnectionState.Connecting,
            )
            try {
                if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
                    val cfgRes = window.fetch("/api/together/config").await()
                    val cfgJson = JSON.parse<dynamic>(cfgRes.text().await())
                    if (cfgJson.configured == true) {
                        supabaseUrl = (cfgJson.supabaseUrl as? String).orEmpty()
                        supabaseAnonKey = (cfgJson.supabaseAnonKey as? String).orEmpty()
                    }
                }
                val body = JSON.stringify(
                    json(
                        "code" to trimmed,
                        "displayName" to displayName.ifBlank { "Listener" },
                    ),
                )
                val res = window.fetch(
                    "/api/together/join",
                    RequestInit(
                        method = "POST",
                        headers = json("Content-Type" to "application/json"),
                        body = body,
                    ),
                ).await()
                val text = res.text().await()
                val parsed = JSON.parse<dynamic>(text)
                if (!res.ok) {
                    val msg = (parsed.error as? String) ?: "Could not join session (HTTP ${res.status})."
                    uiState = uiState.copy(
                        isBusy = false,
                        connectionState = TogetherConnectionState.Error,
                        errorMessage = msg,
                    )
                    return@launch
                }

                val session = parseSession(parsed.session)
                val participants = parseParticipants(parsed.participants)
                guestToken = parsed.guestToken as? String
                hostToken = null
                participantId = (parsed.participantId as? String).orEmpty()
                lastAppliedSeq = session.seq

                uiState = uiState.copy(
                    role = TogetherRole.Listener,
                    connectionState = TogetherConnectionState.Connected,
                    session = session,
                    participants = participants,
                    presenceCount = maxOf(1, participants.size + 1),
                    isBusy = false,
                    errorMessage = null,
                    statusBanner = "Joined ${session.hostName}'s session (${session.code}).",
                    backendConfigured = true,
                )
                connectRealtime(session.code, displayName.ifBlank { "Listener" }, "listener")
                if (!session.trackId.isNullOrBlank()) {
                    onRemoteSync(session)
                }
            } catch (t: Throwable) {
                uiState = uiState.copy(
                    isBusy = false,
                    connectionState = TogetherConnectionState.Error,
                    errorMessage = t.message ?: "Failed to join session.",
                )
            }
        }
    }

    fun syncPlayback(
        trackId: String?,
        trackTitle: String?,
        trackArtist: String?,
        trackThumbnailUrl: String?,
        isPlaying: Boolean,
        positionMs: Long,
        action: String = "sync",
    ) {
        val current = uiState.session ?: return
        if (!uiState.canControlPlayback || current.status != "active") return
        val hToken = hostToken
        val gToken = guestToken
        if (uiState.role == TogetherRole.Host && hToken.isNullOrBlank()) return
        if (uiState.role == TogetherRole.CoHost && (gToken.isNullOrBlank() || participantId.isBlank())) return

        scope.launch {
            try {
                val payload = json(
                    "code" to current.code,
                    "trackId" to trackId,
                    "trackTitle" to trackTitle,
                    "trackArtist" to trackArtist,
                    "trackThumbnailUrl" to trackThumbnailUrl,
                    "isPlaying" to isPlaying,
                    "positionMs" to positionMs.toDouble(),
                    "action" to action,
                )
                if (uiState.role == TogetherRole.Host) {
                    payload["hostToken"] = hToken
                } else {
                    payload["participantId"] = participantId
                    payload["guestToken"] = gToken
                }
                val res = window.fetch(
                    "/api/together/sync",
                    RequestInit(
                        method = "POST",
                        headers = json("Content-Type" to "application/json"),
                        body = JSON.stringify(payload),
                    ),
                ).await()
                val rawText = res.text().await()
                val parsed = JSON.parse<dynamic>(rawText)
                if (res.ok) {
                    val updated = parseSession(parsed.session)
                    if (updated.seq >= lastAppliedSeq) {
                        lastAppliedSeq = updated.seq
                        uiState = uiState.copy(session = updated)
                    }
                } else if (res.status.toInt() == 403 && uiState.role == TogetherRole.CoHost) {
                    val err = (parsed.error as? String) ?: "Playback control was revoked by the host."
                    uiState = uiState.copy(
                        role = TogetherRole.Listener,
                        errorMessage = err,
                        statusBanner = "Your Co-Host playback control was revoked.",
                    )
                }
            } catch (_: Throwable) {
                // Non-fatal: next sync or state fetch reconciles
            }
        }
    }

    fun setParticipantRole(targetParticipantId: String, nextRole: String) {
        val current = uiState.session ?: return
        val hToken = hostToken ?: return
        if (uiState.role != TogetherRole.Host || current.status != "active") return

        scope.launch {
            try {
                val res = window.fetch(
                    "/api/together/permission",
                    RequestInit(
                        method = "POST",
                        headers = json("Content-Type" to "application/json"),
                        body = JSON.stringify(
                            json(
                                "code" to current.code,
                                "hostToken" to hToken,
                                "participantId" to targetParticipantId,
                                "role" to nextRole,
                            ),
                        ),
                    ),
                ).await()
                val parsed = JSON.parse<dynamic>(res.text().await())
                if (res.ok) {
                    val updatedList = parseParticipants(parsed.participants)
                    uiState = uiState.copy(
                        participants = updatedList,
                        statusBanner = if (nextRole == "co_host") {
                            "Granted Co-Host playback control."
                        } else {
                            "Revoked Co-Host playback control."
                        },
                    )
                } else {
                    uiState = uiState.copy(errorMessage = (parsed.error as? String) ?: "Could not update permission.")
                }
            } catch (t: Throwable) {
                uiState = uiState.copy(errorMessage = t.message ?: "Failed to update permission.")
            }
        }
    }

    fun removeParticipant(targetParticipantId: String) {
        val current = uiState.session ?: return
        val hToken = hostToken ?: return
        if (uiState.role != TogetherRole.Host || current.status != "active") return

        scope.launch {
            try {
                val res = window.fetch(
                    "/api/together/permission",
                    RequestInit(
                        method = "POST",
                        headers = json("Content-Type" to "application/json"),
                        body = JSON.stringify(
                            json(
                                "code" to current.code,
                                "hostToken" to hToken,
                                "participantId" to targetParticipantId,
                                "action" to "remove",
                            ),
                        ),
                    ),
                ).await()
                val parsed = JSON.parse<dynamic>(res.text().await())
                if (res.ok) {
                    val updatedList = parseParticipants(parsed.participants)
                    uiState = uiState.copy(
                        participants = updatedList,
                        presenceCount = maxOf(1, updatedList.size + 1),
                        statusBanner = "Removed participant from session.",
                    )
                } else {
                    uiState = uiState.copy(errorMessage = (parsed.error as? String) ?: "Could not remove participant.")
                }
            } catch (t: Throwable) {
                uiState = uiState.copy(errorMessage = t.message ?: "Failed to remove participant.")
            }
        }
    }

    fun leaveSession() {
        val current = uiState.session
        val gToken = guestToken
        val pId = participantId
        closeRealtime(intentional = true)
        hostToken = null
        guestToken = null
        participantId = ""
        lastAppliedSeq = 0L
        uiState = TogetherUiState(
            backendConfigured = uiState.backendConfigured,
            backendNotice = uiState.backendNotice,
        )
        if (current != null && !gToken.isNullOrBlank() && pId.isNotBlank()) {
            scope.launch {
                try {
                    window.fetch(
                        "/api/together/leave",
                        RequestInit(
                            method = "POST",
                            headers = json("Content-Type" to "application/json"),
                            body = JSON.stringify(
                                json(
                                    "code" to current.code,
                                    "participantId" to pId,
                                    "guestToken" to gToken,
                                ),
                            ),
                        ),
                    ).await()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun endSession() {
        val current = uiState.session ?: return
        val hToken = hostToken ?: return
        closeRealtime(intentional = true)
        scope.launch {
            uiState = uiState.copy(isBusy = true)
            try {
                window.fetch(
                    "/api/together/end",
                    RequestInit(
                        method = "POST",
                        headers = json("Content-Type" to "application/json"),
                        body = JSON.stringify(
                            json(
                                "code" to current.code,
                                "hostToken" to hToken,
                            ),
                        ),
                    ),
                ).await()
            } catch (_: Throwable) {
            }
            hostToken = null
            guestToken = null
            participantId = ""
            lastAppliedSeq = 0L
            uiState = TogetherUiState(
                backendConfigured = uiState.backendConfigured,
                backendNotice = uiState.backendNotice,
                statusBanner = "Session ${current.code} ended.",
            )
        }
    }

    fun refreshStateNow() {
        val code = uiState.session?.code ?: return
        scope.launch {
            fetchLatestState(code, applyRemote = uiState.role != TogetherRole.Host)
        }
    }

    private suspend fun fetchLatestState(code: String, applyRemote: Boolean) {
        try {
            val res = window.fetch("/api/together/state?code=$code").await()
            if (!res.ok) return
            val parsed = JSON.parse<dynamic>(res.text().await())
            val session = parseSession(parsed.session)
            val participants = parseParticipants(parsed.participants)
            if (session.status != "active") {
                closeRealtime(intentional = true)
                uiState = uiState.copy(
                    connectionState = TogetherConnectionState.Ended,
                    session = session,
                    participants = participants,
                    statusBanner = "The host ended this session.",
                )
                return
            }
            var nextRole = uiState.role
            if (uiState.role != TogetherRole.Host && participantId.isNotBlank()) {
                val me = participants.firstOrNull { it.participantId == participantId }
                if (me != null) {
                    nextRole = if (me.role == "co_host") TogetherRole.CoHost else TogetherRole.Listener
                }
            }
            val isNewer = session.seq > lastAppliedSeq
            if (isNewer) lastAppliedSeq = session.seq
            uiState = uiState.copy(
                role = nextRole,
                session = session,
                participants = participants,
                presenceCount = maxOf(uiState.presenceCount, participants.size + 1),
            )
            if (applyRemote && isNewer) {
                onRemoteSync(session)
            }
        } catch (_: Throwable) {
        }
    }

    private fun connectRealtime(code: String, displayName: String, roleName: String) {
        if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) return
        closeRealtime(intentional = true)
        intentionalClose = false

        val wsBase = supabaseUrl
            .replace("https://", "wss://")
            .replace("http://", "ws://")
            .trimEnd('/')
        val wsUrl = "$wsBase/realtime/v1/websocket?apikey=$supabaseAnonKey&vsn=1.0.0"
        val topic = "realtime:together:$code"

        val socket = WebSocket(wsUrl)
        ws = socket

        socket.onopen = {
            reconnectAttempt = 0
            val joinPayload = json(
                "config" to json(
                    "broadcast" to json("self" to false),
                    "presence" to json("key" to participantId),
                ),
            )
            sendPhoenix(socket, topic, "phx_join", joinPayload)
            sendPhoenix(
                socket,
                topic,
                "presence",
                json(
                    "type" to "presence",
                    "event" to "track",
                    "payload" to json(
                        "participantId" to participantId,
                        "displayName" to displayName,
                        "role" to roleName,
                    ),
                ),
            )
            startHeartbeat(socket)
            uiState = uiState.copy(
                connectionState = TogetherConnectionState.Connected,
                errorMessage = null,
            )
        }

        socket.onmessage = { evt ->
            try {
                val msg = JSON.parse<dynamic>(evt.data.toString())
                val eventName = msg.event as? String
                val payload = msg.payload
                when (eventName) {
                    "broadcast" -> {
                        val bEvent = payload?.event as? String
                        val bPayload = payload?.payload
                        when (bEvent) {
                            "playback_sync" -> {
                                val updated = parseSession(bPayload?.session)
                                if (updated.seq > lastAppliedSeq) {
                                    lastAppliedSeq = updated.seq
                                    uiState = uiState.copy(session = updated)
                                    val actorId = bPayload?.actorId as? String
                                    if (uiState.role != TogetherRole.Host && actorId != participantId) {
                                        onRemoteSync(updated)
                                    }
                                }
                            }
                            "role_updated" -> {
                                val targetId = bPayload?.participantId as? String
                                val newRoleStr = (bPayload?.role as? String) ?: "listener"
                                val updatedList = parseParticipants(bPayload?.participants)
                                var nextRole = uiState.role
                                var nextBanner = uiState.statusBanner
                                if (uiState.role != TogetherRole.Host && targetId == participantId) {
                                    nextRole = if (newRoleStr == "co_host") TogetherRole.CoHost else TogetherRole.Listener
                                    nextBanner = if (newRoleStr == "co_host") {
                                        "Host granted you Co-Host playback control."
                                    } else {
                                        "Host revoked your Co-Host playback control."
                                    }
                                }
                                uiState = uiState.copy(
                                    role = nextRole,
                                    participants = if (updatedList.isNotEmpty()) updatedList else uiState.participants,
                                    statusBanner = nextBanner,
                                )
                            }
                            "participant_removed" -> {
                                val targetId = bPayload?.participantId as? String
                                if (uiState.role != TogetherRole.Host && targetId == participantId) {
                                    closeRealtime(intentional = true)
                                    hostToken = null
                                    guestToken = null
                                    participantId = ""
                                    lastAppliedSeq = 0L
                                    uiState = TogetherUiState(
                                        backendConfigured = uiState.backendConfigured,
                                        backendNotice = uiState.backendNotice,
                                        errorMessage = "You were removed from the session by the host.",
                                    )
                                } else {
                                    val updatedList = parseParticipants(bPayload?.participants)
                                    uiState = uiState.copy(
                                        participants = updatedList,
                                        presenceCount = maxOf(1, updatedList.size + 1),
                                    )
                                }
                            }
                            "session_ended" -> {
                                closeRealtime(intentional = true)
                                uiState = uiState.copy(
                                    connectionState = TogetherConnectionState.Ended,
                                    session = uiState.session?.copy(status = "ended", isPlaying = false),
                                    statusBanner = "The host ended this session.",
                                )
                            }
                            "participant_joined", "participant_left" -> {
                                refreshStateNow()
                            }
                        }
                    }
                    "presence_state", "presence_diff" -> {
                        if (eventName == "presence_state" && payload != null) {
                            val keys = js("Object").keys(payload) as Array<String>
                            if (keys.isNotEmpty()) {
                                uiState = uiState.copy(presenceCount = keys.size)
                            }
                        } else {
                            refreshStateNow()
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }

        socket.onclose = {
            stopHeartbeat()
            if (!intentionalClose && uiState.session?.status == "active") {
                uiState = uiState.copy(
                    connectionState = TogetherConnectionState.Reconnecting,
                    statusBanner = "Connection interrupted. Reconnecting...",
                )
                scheduleReconnect(code, displayName, roleName)
            }
        }
    }

    private fun scheduleReconnect(code: String, displayName: String, roleName: String) {
        reconnectTimerId?.let { window.clearTimeout(it) }
        reconnectAttempt += 1
        val delayMs = minOf(5000, 1500 * reconnectAttempt)
        reconnectTimerId = window.setTimeout({
            if (uiState.session?.status == "active" && !intentionalClose) {
                scope.launch {
                    fetchLatestState(code, applyRemote = uiState.role != TogetherRole.Host)
                }
                connectRealtime(code, displayName, roleName)
            }
        }, delayMs)
    }

    private fun sendPhoenix(socket: WebSocket, topic: String, event: String, payload: dynamic) {
        if (socket.readyState != WebSocket.OPEN) return
        val ref = (msgRefCounter++).toString()
        socket.send(
            JSON.stringify(
                json(
                    "topic" to topic,
                    "event" to event,
                    "payload" to payload,
                    "ref" to ref,
                ),
            ),
        )
    }

    private fun startHeartbeat(socket: WebSocket) {
        stopHeartbeat()
        heartbeatTimerId = window.setInterval({
            sendPhoenix(socket, "phoenix", "heartbeat", json())
        }, 25000)
    }

    private fun stopHeartbeat() {
        heartbeatTimerId?.let { window.clearInterval(it) }
        heartbeatTimerId = null
    }

    private fun closeRealtime(intentional: Boolean) {
        intentionalClose = intentional
        reconnectTimerId?.let { window.clearTimeout(it) }
        reconnectTimerId = null
        stopHeartbeat()
        try {
            ws?.close()
        } catch (_: Throwable) {
        }
        ws = null
    }

    private fun parseSession(raw: dynamic): TogetherSessionState {
        return TogetherSessionState(
            code = (raw.code as? String).orEmpty(),
            hostName = (raw.hostName as? String) ?: "Host",
            status = (raw.status as? String) ?: "active",
            trackId = raw.trackId as? String,
            trackTitle = raw.trackTitle as? String,
            trackArtist = raw.trackArtist as? String,
            trackThumbnailUrl = raw.trackThumbnailUrl as? String,
            isPlaying = raw.isPlaying == true,
            positionMs = ((raw.positionMs as? Number)?.toLong()) ?: 0L,
            seq = ((raw.seq as? Number)?.toLong()) ?: 0L,
        )
    }

    private fun parseParticipants(raw: dynamic): List<TogetherParticipant> {
        if (raw == null || js("Array.isArray(raw)") != true) return emptyList()
        val arr = raw as Array<dynamic>
        return arr.map { item ->
            TogetherParticipant(
                participantId = (item.participantId as? String).orEmpty(),
                displayName = (item.displayName as? String) ?: "Listener",
                role = (item.role as? String) ?: "listener",
            )
        }
    }
}
