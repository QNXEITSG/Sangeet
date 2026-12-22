package com.anmol.sangeet.desktop

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@Serializable
data class JamTrack(
    val id: String,
    val title: String,
    val artists: List<String> = emptyList(),
    val durationSec: Int = -1,
    val thumbnailUrl: String? = null,
)

@Serializable
data class JamParticipant(
    val id: String,
    val name: String,
    val role: String = "listener",
    val isHost: Boolean = false,
    val isCoHost: Boolean = false,
    val isPending: Boolean = false,
    val isConnected: Boolean = true,
)

@Serializable
data class JamRoomSettings(
    val allowGuestsToAddTracks: Boolean = true,
    val allowGuestsToControlPlayback: Boolean = false,
    val requireHostApprovalToJoin: Boolean = false,
)

@Serializable
data class JamRoomState(
    val sessionId: String,
    val hostId: String,
    val participants: List<JamParticipant> = emptyList(),
    val settings: JamRoomSettings = JamRoomSettings(),
    val queue: List<JamTrack> = emptyList(),
    val queueHash: String = "",
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val repeatMode: Int = 0,
    val shuffleEnabled: Boolean = false,
    val sentAtElapsedRealtimeMs: Long = 0L,
    val seq: Long = 0L,
)

sealed class DesktopJamStatus {
    data object Idle : DesktopJamStatus()
    data class Connecting(val label: String) : DesktopJamStatus()
    data class Hosting(
        val code: String,
        val participants: List<JamParticipant>,
        val seq: Long = 1L,
        val trackTitle: String? = null,
        val isPlaying: Boolean = false,
    ) : DesktopJamStatus()

    data class Joined(
        val code: String,
        val participants: List<JamParticipant>,
        val roomState: JamRoomState?,
        val role: String = "listener",
        val hostName: String = "Host",
        val seq: Long = 0L,
    ) : DesktopJamStatus()

    data class Ended(val code: String, val message: String) : DesktopJamStatus()
    data class Error(val message: String) : DesktopJamStatus()
}

class DesktopJamManager(
    private val scope: CoroutineScope,
    private val onRemoteState: (JamRoomState) -> Unit,
    private val provideHostState: () -> JamRoomState?,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val client = HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(30, TimeUnit.SECONDS)
                readTimeout(45, TimeUnit.SECONDS)
                writeTimeout(20, TimeUnit.SECONDS)
                pingInterval(25, TimeUnit.SECONDS)
                retryOnConnectionFailure(true)
            }
        }
        install(WebSockets) { pingIntervalMillis = 25_000 }
    }

    private val _status = MutableStateFlow<DesktopJamStatus>(DesktopJamStatus.Idle)
    val status = _status.asStateFlow()

    var baseUrl: String =
        System.getProperty("sangeet.together.baseUrl")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: System.getenv("SANGEET_TOGETHER_BASE_URL")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
            ?: "http://127.0.0.1:3000"

    private var job: Job? = null
    private var heartbeatJob: Job? = null
    private var activeSession: WebSocketSession? = null

    private var activeCode: String? = null
    private var hostToken: String? = null
    private var guestToken: String? = null
    private var participantId: String = ""
    private var selfRole: String = "none" // "host" | "co_host" | "listener" | "none"
    private var lastAppliedSeq: Long = 0L
    private val msgRef = AtomicInteger(1)

    @Volatile
    private var lastSyncedTrackId: String? = null
    @Volatile
    private var lastSyncedPlaying: Boolean? = null
    @Volatile
    private var lastSyncedPositionMs: Long = 0L

    private fun normalizedBase(): String = baseUrl.trim().trimEnd('/')

    private data class SupabaseCfg(val url: String, val anonKey: String)

    private suspend fun fetchConfig(): SupabaseCfg {
        val resp = client.get("${normalizedBase()}/api/together/config")
        val body = json.parseToJsonElement(resp.bodyAsText()).jsonObject
        val configured = body["configured"]?.jsonPrimitive?.booleanOrNull == true
        if (!configured) {
            val reason = body["reason"]?.jsonPrimitive?.content ?: "Listen Together backend is not configured."
            throw IllegalStateException(reason)
        }
        return SupabaseCfg(
            url = body["supabaseUrl"]?.jsonPrimitive?.content.orEmpty(),
            anonKey = body["supabaseAnonKey"]?.jsonPrimitive?.content.orEmpty(),
        )
    }

    fun hostOnline(displayName: String) {
        leave()
        _status.value = DesktopJamStatus.Connecting("Creating Listen Together room...")
        job = scope.launch(Dispatchers.IO) {
            try {
                val cfg = fetchConfig()
                val initial = provideHostState()
                val initialTrack = initial?.queue?.getOrNull(initial.currentIndex)
                val reqBody = buildJsonObject {
                    put("hostName", displayName.ifBlank { "Desktop Host" })
                    initialTrack?.id?.let { put("trackId", it) }
                    initialTrack?.title?.let { put("trackTitle", it) }
                    if (initialTrack != null && initialTrack.artists.isNotEmpty()) {
                        put("trackArtist", initialTrack.artists.joinToString(", "))
                    }
                    initialTrack?.thumbnailUrl?.let { put("trackThumbnailUrl", it) }
                    put("isPlaying", initial?.isPlaying == true)
                    put("positionMs", initial?.positionMs ?: 0L)
                }

                val resp = client.post("${normalizedBase()}/api/together/create") {
                    contentType(ContentType.Application.Json)
                    setBody(reqBody.toString())
                }
                val parsed = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                if (resp.status.value !in 200..299) {
                    val err = parsed["error"]?.jsonPrimitive?.content ?: "HTTP ${resp.status.value}"
                    _status.value = DesktopJamStatus.Error(err)
                    return@launch
                }

                val code = parsed["code"]?.jsonPrimitive?.content.orEmpty()
                val sessionObj = parsed["session"]?.jsonObject ?: buildJsonObject {}
                val seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 1L
                activeCode = code
                hostToken = parsed["hostToken"]?.jsonPrimitive?.content
                guestToken = null
                participantId = "host-$code"
                selfRole = "host"
                lastAppliedSeq = seq
                lastSyncedTrackId = initialTrack?.id
                lastSyncedPlaying = initial?.isPlaying == true
                lastSyncedPositionMs = initial?.positionMs ?: 0L

                _status.value = DesktopJamStatus.Hosting(
                    code = code,
                    participants = emptyList(),
                    seq = seq,
                    trackTitle = initialTrack?.title,
                    isPlaying = initial?.isPlaying == true,
                )

                runRealtimeLoop(cfg, code, displayName.ifBlank { "Desktop Host" }, "host")
            } catch (t: Throwable) {
                _status.value = DesktopJamStatus.Error("Host failed: ${t.message ?: "Network error"}")
            }
        }
    }

    fun joinOnline(code: String, displayName: String) {
        leave()
        val trimmed = code.trim()
        if (!Regex("^\\d{6}$").matches(trimmed)) {
            _status.value = DesktopJamStatus.Error("Enter a valid 6-digit Listen Together code")
            return
        }
        _status.value = DesktopJamStatus.Connecting("Joining room $trimmed...")
        job = scope.launch(Dispatchers.IO) {
            try {
                val cfg = fetchConfig()
                val reqBody = buildJsonObject {
                    put("code", trimmed)
                    put("displayName", displayName.ifBlank { "Desktop Listener" })
                }
                val resp = client.post("${normalizedBase()}/api/together/join") {
                    contentType(ContentType.Application.Json)
                    setBody(reqBody.toString())
                }
                val parsed = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                if (resp.status.value !in 200..299) {
                    val err = parsed["error"]?.jsonPrimitive?.content ?: "Session not found (HTTP ${resp.status.value})"
                    _status.value = DesktopJamStatus.Error(err)
                    return@launch
                }

                val sessionObj = parsed["session"]?.jsonObject ?: buildJsonObject {}
                val participants = parseParticipants(parsed["participants"]?.jsonArray)
                val seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 0L
                val hostName = sessionObj["hostName"]?.jsonPrimitive?.content ?: "Host"

                activeCode = trimmed
                hostToken = null
                guestToken = parsed["guestToken"]?.jsonPrimitive?.content
                participantId = parsed["participantId"]?.jsonPrimitive?.content.orEmpty()
                selfRole = "listener"
                lastAppliedSeq = seq

                val mappedState = mapSessionToRoomState(trimmed, sessionObj, participants)
                lastSyncedTrackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
                lastSyncedPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true
                lastSyncedPositionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L

                _status.value = DesktopJamStatus.Joined(
                    code = trimmed,
                    participants = participants,
                    roomState = mappedState,
                    role = "listener",
                    hostName = hostName,
                    seq = seq,
                )
                if (!lastSyncedTrackId.isNullOrBlank()) {
                    onRemoteState(mappedState)
                }

                runRealtimeLoop(cfg, trimmed, displayName.ifBlank { "Desktop Listener" }, "listener")
            } catch (t: Throwable) {
                _status.value = DesktopJamStatus.Error("Join failed: ${t.message ?: "Network error"}")
            }
        }
    }

    fun setParticipantRole(targetParticipantId: String, nextRole: String) {
        val code = activeCode ?: return
        val hToken = hostToken ?: return
        if (selfRole != "host") return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = buildJsonObject {
                    put("code", code)
                    put("hostToken", hToken)
                    put("participantId", targetParticipantId)
                    put("role", nextRole)
                }
                val resp = client.post("${normalizedBase()}/api/together/permission") {
                    contentType(ContentType.Application.Json)
                    setBody(req.toString())
                }
                val body = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                if (resp.status.value in 200..299) {
                    val participants = parseParticipants(body["participants"]?.jsonArray)
                    val cur = _status.value as? DesktopJamStatus.Hosting
                    if (cur != null) {
                        _status.value = cur.copy(participants = participants)
                    }
                }
            }
        }
    }

    fun removeParticipant(targetParticipantId: String) {
        val code = activeCode ?: return
        val hToken = hostToken ?: return
        if (selfRole != "host") return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = buildJsonObject {
                    put("code", code)
                    put("hostToken", hToken)
                    put("participantId", targetParticipantId)
                    put("action", "remove")
                }
                val resp = client.post("${normalizedBase()}/api/together/permission") {
                    contentType(ContentType.Application.Json)
                    setBody(req.toString())
                }
                val body = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                if (resp.status.value in 200..299) {
                    val participants = parseParticipants(body["participants"]?.jsonArray)
                    val cur = _status.value as? DesktopJamStatus.Hosting
                    if (cur != null) {
                        _status.value = cur.copy(participants = participants)
                    }
                }
            }
        }
    }

    fun endSession() {
        val code = activeCode ?: return
        val hToken = hostToken ?: return
        if (selfRole != "host") return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = buildJsonObject {
                    put("code", code)
                    put("hostToken", hToken)
                }
                client.post("${normalizedBase()}/api/together/end") {
                    contentType(ContentType.Application.Json)
                    setBody(req.toString())
                }
            }
            leaveInternal(callLeaveApi = false)
            _status.value = DesktopJamStatus.Ended(code, "Session $code ended.")
        }
    }

    fun leave() {
        leaveInternal(callLeaveApi = true)
    }

    private fun leaveInternal(callLeaveApi: Boolean) {
        val code = activeCode
        val gToken = guestToken
        val pId = participantId
        val roleSnapshot = selfRole
        heartbeatJob?.cancel()
        heartbeatJob = null
        job?.cancel()
        job = null
        activeCode = null
        hostToken = null
        guestToken = null
        participantId = ""
        selfRole = "none"
        lastAppliedSeq = 0L
        scope.launch(Dispatchers.IO) {
            runCatching { activeSession?.close(CloseReason(CloseReason.Codes.NORMAL, "Left")) }
            activeSession = null
            if (callLeaveApi && code != null && roleSnapshot != "host" && !gToken.isNullOrBlank() && pId.isNotBlank()) {
                runCatching {
                    val req = buildJsonObject {
                        put("code", code)
                        put("participantId", pId)
                        put("guestToken", gToken)
                    }
                    client.post("${normalizedBase()}/api/together/leave") {
                        contentType(ContentType.Application.Json)
                        setBody(req.toString())
                    }
                }
            }
        }
        _status.value = DesktopJamStatus.Idle
    }

    private suspend fun runRealtimeLoop(cfg: SupabaseCfg, code: String, displayName: String, initialRole: String) {
        val wsBase = cfg.url
            .replace("https://", "wss://")
            .replace("http://", "ws://")
            .trimEnd('/')
        val wsUrl = "$wsBase/realtime/v1/websocket?apikey=${cfg.anonKey}&vsn=1.0.0"
        val topic = "realtime:together:$code"
        var attempt = 0

        while (activeCode == code && attempt < 6) {
            try {
                client.webSocket(urlString = wsUrl) {
                    activeSession = this
                    attempt = 0

                    val joinMsg = buildJsonObject {
                        put("topic", topic)
                        put("event", "phx_join")
                        put("ref", msgRef.getAndIncrement().toString())
                        put(
                            "payload",
                            buildJsonObject {
                                put(
                                    "config",
                                    buildJsonObject {
                                        put("broadcast", buildJsonObject { put("self", false) })
                                        put("presence", buildJsonObject { put("key", participantId) })
                                    },
                                )
                            },
                        )
                    }
                    send(joinMsg.toString())

                    val presenceMsg = buildJsonObject {
                        put("topic", topic)
                        put("event", "presence")
                        put("ref", msgRef.getAndIncrement().toString())
                        put(
                            "payload",
                            buildJsonObject {
                                put("type", "presence")
                                put("event", "track")
                                put(
                                    "payload",
                                    buildJsonObject {
                                        put("participantId", participantId)
                                        put("displayName", displayName)
                                        put("role", initialRole)
                                    },
                                )
                            },
                        )
                    }
                    send(presenceMsg.toString())

                    heartbeatJob?.cancel()
                    heartbeatJob = launch {
                        while (true) {
                            delay(25_000L)
                            val hb = buildJsonObject {
                                put("topic", "phoenix")
                                put("event", "heartbeat")
                                put("ref", msgRef.getAndIncrement().toString())
                                put("payload", buildJsonObject {})
                            }
                            runCatching { send(hb.toString()) }
                        }
                    }

                    val syncWatcherJob = launch {
                        while (true) {
                            delay(650L)
                            if (selfRole == "host" || selfRole == "co_host") {
                                checkAndPushPlaybackChanges(code)
                            }
                        }
                    }

                    try {
                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            handleRealtimeMessage(code, text)
                        }
                    } finally {
                        syncWatcherJob.cancel()
                        heartbeatJob?.cancel()
                    }
                }
                if (activeCode != code) return
                attempt += 1
                _status.value = DesktopJamStatus.Connecting("Reconnecting ($attempt/6)...")
                delay((1500L * attempt).coerceAtMost(8000L))
                fetchLatestState(code)
            } catch (t: Throwable) {
                if (activeCode != code) return
                attempt += 1
                if (attempt >= 6) {
                    _status.value = DesktopJamStatus.Error("Disconnected: ${t.message ?: "Network error"}")
                    return
                }
                _status.value = DesktopJamStatus.Connecting("Reconnecting ($attempt/6)...")
                delay((1500L * attempt).coerceAtMost(8000L))
                runCatching { fetchLatestState(code) }
            }
        }
    }

    private suspend fun checkAndPushPlaybackChanges(code: String) {
        val state = provideHostState() ?: return
        val track = state.queue.getOrNull(state.currentIndex)
        val trackId = track?.id
        val trackChanged = trackId != null && trackId != lastSyncedTrackId
        val playChanged = state.isPlaying != lastSyncedPlaying
        val seeked = kotlin.math.abs(state.positionMs - lastSyncedPositionMs) > 3000L && !playChanged && !trackChanged

        if (!trackChanged && !playChanged && !seeked) {
            lastSyncedPositionMs = state.positionMs
            return
        }

        val action = when {
            trackChanged -> "track_change"
            playChanged -> if (state.isPlaying) "play" else "pause"
            else -> "seek"
        }

        val req = buildJsonObject {
            put("code", code)
            if (selfRole == "host") {
                hostToken?.let { put("hostToken", it) }
            } else {
                put("participantId", participantId)
                guestToken?.let { put("guestToken", it) }
            }
            trackId?.let { put("trackId", it) }
            track?.title?.let { put("trackTitle", it) }
            if (track != null && track.artists.isNotEmpty()) {
                put("trackArtist", track.artists.joinToString(", "))
            }
            track?.thumbnailUrl?.let { put("trackThumbnailUrl", it) }
            put("isPlaying", state.isPlaying)
            put("positionMs", state.positionMs)
            put("action", action)
        }

        runCatching {
            val resp = client.post("${normalizedBase()}/api/together/sync") {
                contentType(ContentType.Application.Json)
                setBody(req.toString())
            }
            val body = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            if (resp.status.value in 200..299) {
                lastSyncedTrackId = trackId
                lastSyncedPlaying = state.isPlaying
                lastSyncedPositionMs = state.positionMs
                val sess = body["session"]?.jsonObject
                val newSeq = sess?.get("seq")?.jsonPrimitive?.longOrNull ?: lastAppliedSeq
                if (newSeq >= lastAppliedSeq) {
                    lastAppliedSeq = newSeq
                    when (val cur = _status.value) {
                        is DesktopJamStatus.Hosting -> _status.value = cur.copy(
                            seq = newSeq,
                            trackTitle = track?.title ?: cur.trackTitle,
                            isPlaying = state.isPlaying,
                        )
                        is DesktopJamStatus.Joined -> _status.value = cur.copy(seq = newSeq)
                        else -> Unit
                    }
                }
            } else if (resp.status.value == 403 && selfRole == "co_host") {
                selfRole = "listener"
                val cur = _status.value as? DesktopJamStatus.Joined
                if (cur != null) _status.value = cur.copy(role = "listener")
            }
        }
    }

    private suspend fun handleRealtimeMessage(code: String, text: String) {
        val msg = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        val eventName = msg["event"]?.jsonPrimitive?.contentOrNull() ?: return
        val payload = msg["payload"]?.jsonObject ?: return

        when (eventName) {
            "broadcast" -> {
                val bEvent = payload["event"]?.jsonPrimitive?.contentOrNull() ?: return
                val bPayload = payload["payload"]?.jsonObject ?: return
                when (bEvent) {
                    "playback_sync" -> {
                        val sessionObj = bPayload["session"]?.jsonObject ?: return
                        val seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 0L
                        val actorId = bPayload["actorId"]?.jsonPrimitive?.contentOrNull()
                        if (seq > lastAppliedSeq) {
                            lastAppliedSeq = seq
                            val participants = when (val cur = _status.value) {
                                is DesktopJamStatus.Hosting -> cur.participants
                                is DesktopJamStatus.Joined -> cur.participants
                                else -> emptyList()
                            }
                            val mapped = mapSessionToRoomState(code, sessionObj, participants)
                            if (selfRole != "host" && actorId != participantId) {
                                lastSyncedTrackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
                                lastSyncedPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true
                                lastSyncedPositionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L
                                onRemoteState(mapped)
                            }
                            when (val cur = _status.value) {
                                is DesktopJamStatus.Hosting -> _status.value = cur.copy(
                                    seq = seq,
                                    trackTitle = sessionObj["trackTitle"]?.jsonPrimitive?.contentOrNull(),
                                    isPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true,
                                )
                                is DesktopJamStatus.Joined -> _status.value = cur.copy(
                                    roomState = mapped,
                                    seq = seq,
                                )
                                else -> Unit
                            }
                        }
                    }
                    "role_updated" -> {
                        val targetId = bPayload["participantId"]?.jsonPrimitive?.contentOrNull()
                        val nextRole = bPayload["role"]?.jsonPrimitive?.contentOrNull() ?: "listener"
                        val participants = parseParticipants(bPayload["participants"]?.jsonArray)
                        if (selfRole != "host" && targetId == participantId) {
                            selfRole = if (nextRole == "co_host") "co_host" else "listener"
                        }
                        when (val cur = _status.value) {
                            is DesktopJamStatus.Hosting -> _status.value = cur.copy(participants = participants)
                            is DesktopJamStatus.Joined -> _status.value = cur.copy(
                                participants = participants,
                                role = if (targetId == participantId) selfRole else cur.role,
                            )
                            else -> Unit
                        }
                    }
                    "participant_removed" -> {
                        val targetId = bPayload["participantId"]?.jsonPrimitive?.contentOrNull()
                        if (selfRole != "host" && targetId == participantId) {
                            leaveInternal(callLeaveApi = false)
                            _status.value = DesktopJamStatus.Error("You were removed from the session by the host.")
                        } else {
                            val participants = parseParticipants(bPayload["participants"]?.jsonArray)
                            when (val cur = _status.value) {
                                is DesktopJamStatus.Hosting -> _status.value = cur.copy(participants = participants)
                                is DesktopJamStatus.Joined -> _status.value = cur.copy(participants = participants)
                                else -> Unit
                            }
                        }
                    }
                    "session_ended" -> {
                        leaveInternal(callLeaveApi = false)
                        _status.value = DesktopJamStatus.Ended(code, "The host ended this session.")
                    }
                    "participant_joined", "participant_left" -> {
                        fetchLatestState(code)
                    }
                }
            }
            "presence_diff" -> {
                fetchLatestState(code)
            }
        }
    }

    private suspend fun fetchLatestState(code: String) {
        runCatching {
            val resp = client.get("${normalizedBase()}/api/together/state?code=$code")
            if (resp.status.value !in 200..299) return
            val body = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            val sessionObj = body["session"]?.jsonObject ?: return
            val participants = parseParticipants(body["participants"]?.jsonArray)
            val statusStr = sessionObj["status"]?.jsonPrimitive?.contentOrNull() ?: "active"
            if (statusStr != "active") {
                leaveInternal(callLeaveApi = false)
                _status.value = DesktopJamStatus.Ended(code, "The host ended this session.")
                return
            }
            if (selfRole != "host" && participantId.isNotBlank()) {
                val me = participants.firstOrNull { it.id == participantId }
                if (me != null) selfRole = me.role
            }
            val seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 0L
            val isNewer = seq > lastAppliedSeq
            if (isNewer) lastAppliedSeq = seq
            val mapped = mapSessionToRoomState(code, sessionObj, participants)
            if (isNewer && selfRole != "host") {
                lastSyncedTrackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
                lastSyncedPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true
                lastSyncedPositionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L
                onRemoteState(mapped)
            }
            when (val cur = _status.value) {
                is DesktopJamStatus.Hosting -> _status.value = cur.copy(
                    participants = participants,
                    seq = maxOf(cur.seq, seq),
                )
                is DesktopJamStatus.Joined -> _status.value = cur.copy(
                    participants = participants,
                    roomState = mapped,
                    role = selfRole,
                    seq = maxOf(cur.seq, seq),
                )
                else -> Unit
            }
        }
    }

    private fun parseParticipants(arr: JsonArray?): List<JamParticipant> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val role = obj["role"]?.jsonPrimitive?.contentOrNull() ?: "listener"
            JamParticipant(
                id = obj["participantId"]?.jsonPrimitive?.contentOrNull() ?: return@mapNotNull null,
                name = obj["displayName"]?.jsonPrimitive?.contentOrNull() ?: "Listener",
                role = role,
                isHost = role == "host",
                isCoHost = role == "co_host",
            )
        }
    }

    private fun mapSessionToRoomState(
        code: String,
        sessionObj: JsonObject,
        participants: List<JamParticipant>,
    ): JamRoomState {
        val trackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
        val trackTitle = sessionObj["trackTitle"]?.jsonPrimitive?.contentOrNull() ?: "Synced Track"
        val trackArtist = sessionObj["trackArtist"]?.jsonPrimitive?.contentOrNull().orEmpty()
        val thumb = sessionObj["trackThumbnailUrl"]?.jsonPrimitive?.contentOrNull()
        val queue = if (!trackId.isNullOrBlank()) {
            listOf(
                JamTrack(
                    id = trackId,
                    title = trackTitle,
                    artists = if (trackArtist.isBlank()) emptyList() else listOf(trackArtist),
                    thumbnailUrl = thumb,
                ),
            )
        } else {
            emptyList()
        }
        return JamRoomState(
            sessionId = code,
            hostId = sessionObj["hostName"]?.jsonPrimitive?.contentOrNull() ?: "Host",
            participants = participants,
            queue = queue,
            queueHash = trackId ?: "",
            currentIndex = 0,
            isPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true,
            positionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L,
            seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 0L,
        )
    }

    private fun JsonPrimitive?.contentOrNull(): String? =
        if (this == null || !isString) null else content
}
