package com.anmol.echofy.together

import android.os.SystemClock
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

/**
 * Shared A8.2 online Listen Together bridge for Android.
 * Speaks the same `/api/together/` + Supabase Realtime Phoenix v1 contract as Web and Desktop.
 */
class SupabaseTogetherOnlineBridge(
    private val scope: CoroutineScope,
    private val onSessionState: (TogetherSessionState) -> Unit,
    private val onRemoteRoomState: (TogetherRoomState) -> Unit,
    private val onNotice: (String) -> Unit,
    private val provideLocalState: suspend () -> TogetherRoomState?,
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

    private val _selfRole = MutableStateFlow("none")
    val selfRole = _selfRole.asStateFlow()

    private var job: Job? = null
    private var heartbeatJob: Job? = null
    private var wsSession: WebSocketSession? = null

    private var activeBaseUrl: String = ""
    private var activeCode: String? = null
    private var hostToken: String? = null
    private var guestToken: String? = null
    private var participantId: String = ""
    private var lastAppliedSeq: Long = 0L
    private val msgRef = AtomicInteger(1)

    @Volatile
    private var lastSyncedTrackId: String? = null
    @Volatile
    private var lastSyncedPlaying: Boolean? = null
    @Volatile
    private var lastSyncedPositionMs: Long = 0L

    private data class SupabaseCfg(val url: String, val anonKey: String)

    private suspend fun fetchConfig(baseUrl: String): SupabaseCfg {
        val resp = client.get("${baseUrl.trimEnd('/')}/api/together/config")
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

    fun startHost(baseUrl: String, displayName: String, settings: TogetherRoomSettings) {
        stop(callLeaveApi = false)
        activeBaseUrl = baseUrl.trimEnd('/')
        job = scope.launch(Dispatchers.IO) {
            try {
                val cfg = fetchConfig(activeBaseUrl)
                val initial = provideLocalState()
                val initialTrack = initial?.queue?.getOrNull(initial.currentIndex)
                val reqBody = buildJsonObject {
                    put("hostName", displayName.ifBlank { "Android Host" })
                    initialTrack?.id?.let { put("trackId", it) }
                    initialTrack?.title?.let { put("trackTitle", it) }
                    if (initialTrack != null && initialTrack.artists.isNotEmpty()) {
                        put("trackArtist", initialTrack.artists.joinToString(", "))
                    }
                    initialTrack?.thumbnailUrl?.let { put("trackThumbnailUrl", it) }
                    put("isPlaying", initial?.isPlaying == true)
                    put("positionMs", initial?.positionMs ?: 0L)
                }

                val resp = client.post("$activeBaseUrl/api/together/create") {
                    contentType(ContentType.Application.Json)
                    setBody(reqBody.toString())
                }
                val parsed = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                if (resp.status.value !in 200..299) {
                    val err = parsed["error"]?.jsonPrimitive?.content ?: "HTTP ${resp.status.value}"
                    onSessionState(TogetherSessionState.Error(err, recoverable = true))
                    return@launch
                }

                val code = parsed["code"]?.jsonPrimitive?.content.orEmpty()
                val sessionObj = parsed["session"]?.jsonObject ?: buildJsonObject {}
                val seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 1L
                activeCode = code
                hostToken = parsed["hostToken"]?.jsonPrimitive?.content
                guestToken = null
                participantId = "host-$code"
                _selfRole.value = "host"
                lastAppliedSeq = seq
                lastSyncedTrackId = initialTrack?.id
                lastSyncedPlaying = initial?.isPlaying == true
                lastSyncedPositionMs = initial?.positionMs ?: 0L

                val mapped = mapSessionToRoomState(code, sessionObj, emptyList())
                onSessionState(
                    TogetherSessionState.HostingOnline(
                        sessionId = code,
                        code = code,
                        settings = settings,
                        roomState = mapped,
                    ),
                )
                runRealtimeLoop(cfg, code, displayName.ifBlank { "Android Host" }, "host", settings)
            } catch (t: Throwable) {
                onSessionState(TogetherSessionState.Error(t.message ?: "Host failed", recoverable = true))
            }
        }
    }

    fun joinRoom(baseUrl: String, code: String, displayName: String) {
        stop(callLeaveApi = false)
        val trimmed = code.trim()
        if (!Regex("^\\d{6}$").matches(trimmed)) {
            onSessionState(TogetherSessionState.Error("Enter a valid 6-digit code", recoverable = true))
            return
        }
        activeBaseUrl = baseUrl.trimEnd('/')
        onSessionState(TogetherSessionState.JoiningOnline(trimmed))
        job = scope.launch(Dispatchers.IO) {
            try {
                val cfg = fetchConfig(activeBaseUrl)
                val reqBody = buildJsonObject {
                    put("code", trimmed)
                    put("displayName", displayName.ifBlank { "Android Listener" })
                }
                val resp = client.post("$activeBaseUrl/api/together/join") {
                    contentType(ContentType.Application.Json)
                    setBody(reqBody.toString())
                }
                val parsed = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                if (resp.status.value !in 200..299) {
                    val err = parsed["error"]?.jsonPrimitive?.content ?: "Session not found (HTTP ${resp.status.value})"
                    onSessionState(TogetherSessionState.Error(err, recoverable = true))
                    return@launch
                }

                val sessionObj = parsed["session"]?.jsonObject ?: buildJsonObject {}
                val participants = parseParticipants(parsed["participants"]?.jsonArray)
                val seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 0L

                activeCode = trimmed
                hostToken = null
                guestToken = parsed["guestToken"]?.jsonPrimitive?.content
                participantId = parsed["participantId"]?.jsonPrimitive?.content.orEmpty()
                _selfRole.value = "listener"
                lastAppliedSeq = seq

                val mapped = mapSessionToRoomState(trimmed, sessionObj, participants)
                lastSyncedTrackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
                lastSyncedPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true
                lastSyncedPositionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L

                onSessionState(
                    TogetherSessionState.Joined(
                        role = TogetherRole.Guest,
                        sessionId = trimmed,
                        selfParticipantId = participantId,
                        roomState = mapped,
                    ),
                )
                if (!lastSyncedTrackId.isNullOrBlank()) {
                    onRemoteRoomState(mapped)
                }

                runRealtimeLoop(cfg, trimmed, displayName.ifBlank { "Android Listener" }, "listener", TogetherRoomSettings())
            } catch (t: Throwable) {
                onSessionState(TogetherSessionState.Error(t.message ?: "Join failed", recoverable = true))
            }
        }
    }

    fun setParticipantCoHost(targetParticipantId: String, grant: Boolean) {
        val code = activeCode ?: return
        val hToken = hostToken ?: return
        if (_selfRole.value != "host") return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = buildJsonObject {
                    put("code", code)
                    put("hostToken", hToken)
                    put("participantId", targetParticipantId)
                    put("role", if (grant) "co_host" else "listener")
                }
                val resp = client.post("$activeBaseUrl/api/together/permission") {
                    contentType(ContentType.Application.Json)
                    setBody(req.toString())
                }
                if (resp.status.value in 200..299) {
                    onNotice(if (grant) "Granted Co-Host playback control" else "Revoked Co-Host playback control")
                    fetchLatestState(code, TogetherRoomSettings())
                }
            }
        }
    }

    fun removeParticipant(targetParticipantId: String) {
        val code = activeCode ?: return
        val hToken = hostToken ?: return
        if (_selfRole.value != "host") return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = buildJsonObject {
                    put("code", code)
                    put("hostToken", hToken)
                    put("participantId", targetParticipantId)
                    put("action", "remove")
                }
                val resp = client.post("$activeBaseUrl/api/together/permission") {
                    contentType(ContentType.Application.Json)
                    setBody(req.toString())
                }
                if (resp.status.value in 200..299) {
                    fetchLatestState(code, TogetherRoomSettings())
                }
            }
        }
    }

    fun syncPlaybackFromControl(state: TogetherRoomState, action: String) {
        val code = activeCode ?: return
        if (_selfRole.value != "host" && _selfRole.value != "co_host") {
            onNotice("Playback control requires Host or Co-Host permission")
            return
        }
        scope.launch(Dispatchers.IO) {
            pushSync(code, state, action)
        }
    }

    fun endSession() {
        val code = activeCode ?: return
        val hToken = hostToken ?: return
        if (_selfRole.value != "host") return
        scope.launch(Dispatchers.IO) {
            runCatching {
                val req = buildJsonObject {
                    put("code", code)
                    put("hostToken", hToken)
                }
                client.post("$activeBaseUrl/api/together/end") {
                    contentType(ContentType.Application.Json)
                    setBody(req.toString())
                }
            }
            stop(callLeaveApi = false)
            onSessionState(TogetherSessionState.Idle)
        }
    }

    fun stop(callLeaveApi: Boolean = true) {
        val code = activeCode
        val gToken = guestToken
        val pId = participantId
        val roleSnapshot = _selfRole.value
        heartbeatJob?.cancel()
        heartbeatJob = null
        job?.cancel()
        job = null
        activeCode = null
        hostToken = null
        guestToken = null
        participantId = ""
        _selfRole.value = "none"
        lastAppliedSeq = 0L
        scope.launch(Dispatchers.IO) {
            runCatching { wsSession?.close(CloseReason(CloseReason.Codes.NORMAL, "Stopped")) }
            wsSession = null
            if (callLeaveApi && code != null && roleSnapshot != "host" && !gToken.isNullOrBlank() && pId.isNotBlank()) {
                runCatching {
                    val req = buildJsonObject {
                        put("code", code)
                        put("participantId", pId)
                        put("guestToken", gToken)
                    }
                    client.post("$activeBaseUrl/api/together/leave") {
                        contentType(ContentType.Application.Json)
                        setBody(req.toString())
                    }
                }
            }
        }
    }

    private suspend fun runRealtimeLoop(
        cfg: SupabaseCfg,
        code: String,
        displayName: String,
        initialRole: String,
        settings: TogetherRoomSettings,
    ) {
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
                    wsSession = this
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

                    val watcherJob = launch {
                        while (true) {
                            delay(700L)
                            if (_selfRole.value == "host" || _selfRole.value == "co_host") {
                                checkAndPushPlaybackChanges(code)
                            }
                        }
                    }

                    try {
                        for (frame in incoming) {
                            val text = (frame as? Frame.Text)?.readText() ?: continue
                            handleRealtimeMessage(code, text, settings)
                        }
                    } finally {
                        watcherJob.cancel()
                        heartbeatJob?.cancel()
                    }
                }
                if (activeCode != code) return
                attempt += 1
                delay((1500L * attempt).coerceAtMost(8000L))
                fetchLatestState(code, settings)
            } catch (t: Throwable) {
                if (activeCode != code) return
                attempt += 1
                if (attempt >= 6) {
                    onSessionState(TogetherSessionState.Error(t.message ?: "Disconnected", recoverable = true))
                    return
                }
                delay((1500L * attempt).coerceAtMost(8000L))
                runCatching { fetchLatestState(code, settings) }
            }
        }
    }

    private suspend fun checkAndPushPlaybackChanges(code: String) {
        val state = provideLocalState() ?: return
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
        pushSync(code, state, action)
    }

    private suspend fun pushSync(code: String, state: TogetherRoomState, action: String) {
        val track = state.queue.getOrNull(state.currentIndex)
        val req = buildJsonObject {
            put("code", code)
            if (_selfRole.value == "host") {
                hostToken?.let { put("hostToken", it) }
            } else {
                put("participantId", participantId)
                guestToken?.let { put("guestToken", it) }
            }
            track?.id?.let { put("trackId", it) }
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
            val resp = client.post("$activeBaseUrl/api/together/sync") {
                contentType(ContentType.Application.Json)
                setBody(req.toString())
            }
            if (resp.status.value in 200..299) {
                lastSyncedTrackId = track?.id
                lastSyncedPlaying = state.isPlaying
                lastSyncedPositionMs = state.positionMs
                val body = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                val newSeq = body["session"]?.jsonObject?.get("seq")?.jsonPrimitive?.longOrNull ?: lastAppliedSeq
                if (newSeq >= lastAppliedSeq) lastAppliedSeq = newSeq
            } else if (resp.status.value == 403 && _selfRole.value == "co_host") {
                _selfRole.value = "listener"
                onNotice("Co-Host playback control was revoked by host")
            }
        }
    }

    private suspend fun handleRealtimeMessage(code: String, text: String, settings: TogetherRoomSettings) {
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
                            val mapped = mapSessionToRoomState(code, sessionObj, emptyList())
                            if (_selfRole.value != "host" && actorId != participantId) {
                                lastSyncedTrackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
                                lastSyncedPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true
                                lastSyncedPositionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L
                                onRemoteRoomState(mapped)
                            }
                        }
                    }
                    "role_updated" -> {
                        val targetId = bPayload["participantId"]?.jsonPrimitive?.contentOrNull()
                        val nextRole = bPayload["role"]?.jsonPrimitive?.contentOrNull() ?: "listener"
                        if (_selfRole.value != "host" && targetId == participantId) {
                            _selfRole.value = if (nextRole == "co_host") "co_host" else "listener"
                            onNotice(
                                if (nextRole == "co_host") "Host granted you Co-Host playback control"
                                else "Host revoked your Co-Host playback control",
                            )
                        }
                        fetchLatestState(code, settings)
                    }
                    "participant_removed" -> {
                        val targetId = bPayload["participantId"]?.jsonPrimitive?.contentOrNull()
                        if (_selfRole.value != "host" && targetId == participantId) {
                            stop(callLeaveApi = false)
                            onSessionState(TogetherSessionState.Error("Removed from session by host", recoverable = true))
                        } else {
                            fetchLatestState(code, settings)
                        }
                    }
                    "session_ended" -> {
                        stop(callLeaveApi = false)
                        onSessionState(TogetherSessionState.Error("The host ended this session", recoverable = true))
                    }
                    "participant_joined", "participant_left" -> fetchLatestState(code, settings)
                }
            }
            "presence_diff" -> fetchLatestState(code, settings)
        }
    }

    private suspend fun fetchLatestState(code: String, settings: TogetherRoomSettings) {
        runCatching {
            val resp = client.get("$activeBaseUrl/api/together/state?code=$code")
            if (resp.status.value !in 200..299) return
            val body = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            val sessionObj = body["session"]?.jsonObject ?: return
            val participants = parseParticipants(body["participants"]?.jsonArray)
            val statusStr = sessionObj["status"]?.jsonPrimitive?.contentOrNull() ?: "active"
            if (statusStr != "active") {
                stop(callLeaveApi = false)
                onSessionState(TogetherSessionState.Error("The host ended this session", recoverable = true))
                return
            }
            if (_selfRole.value != "host" && participantId.isNotBlank()) {
                val me = participants.firstOrNull { it.id == participantId }
                if (me != null) _selfRole.value = if (me.isHost) "host" else if (me.name.endsWith("(Co-Host)")) "co_host" else _selfRole.value
            }
            val seq = sessionObj["seq"]?.jsonPrimitive?.longOrNull ?: 0L
            val isNewer = seq > lastAppliedSeq
            if (isNewer) lastAppliedSeq = seq
            val mapped = mapSessionToRoomState(code, sessionObj, participants)
            if (_selfRole.value == "host") {
                onSessionState(TogetherSessionState.HostingOnline(sessionId = code, code = code, settings = settings, roomState = mapped))
            } else {
                onSessionState(TogetherSessionState.Joined(role = TogetherRole.Guest, sessionId = code, selfParticipantId = participantId, roomState = mapped))
                if (isNewer) {
                    lastSyncedTrackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
                    lastSyncedPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true
                    lastSyncedPositionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L
                    onRemoteRoomState(mapped)
                }
            }
        }
    }

    private fun parseParticipants(arr: JsonArray?): List<TogetherParticipant> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val role = obj["role"]?.jsonPrimitive?.contentOrNull() ?: "listener"
            val name = obj["displayName"]?.jsonPrimitive?.contentOrNull() ?: "Listener"
            TogetherParticipant(
                id = obj["participantId"]?.jsonPrimitive?.contentOrNull() ?: return@mapNotNull null,
                name = if (role == "co_host") "$name (Co-Host)" else name,
                isHost = role == "host",
                isPending = false,
                isConnected = true,
            )
        }
    }

    private fun mapSessionToRoomState(
        code: String,
        sessionObj: JsonObject,
        participants: List<TogetherParticipant>,
    ): TogetherRoomState {
        val trackId = sessionObj["trackId"]?.jsonPrimitive?.contentOrNull()
        val trackTitle = sessionObj["trackTitle"]?.jsonPrimitive?.contentOrNull() ?: "Synced Track"
        val trackArtist = sessionObj["trackArtist"]?.jsonPrimitive?.contentOrNull().orEmpty()
        val thumb = sessionObj["trackThumbnailUrl"]?.jsonPrimitive?.contentOrNull()
        val queue = if (!trackId.isNullOrBlank()) {
            listOf(
                TogetherTrack(
                    id = trackId,
                    title = trackTitle,
                    artists = if (trackArtist.isBlank()) emptyList() else listOf(trackArtist),
                    durationSec = -1,
                    thumbnailUrl = thumb,
                ),
            )
        } else {
            emptyList()
        }
        return TogetherRoomState(
            sessionId = code,
            hostId = sessionObj["hostName"]?.jsonPrimitive?.contentOrNull() ?: "Host",
            participants = participants,
            settings = TogetherRoomSettings(),
            queue = queue,
            queueHash = trackId ?: "",
            currentIndex = 0,
            isPlaying = sessionObj["isPlaying"]?.jsonPrimitive?.booleanOrNull == true,
            positionMs = sessionObj["positionMs"]?.jsonPrimitive?.longOrNull ?: 0L,
            repeatMode = 0,
            shuffleEnabled = false,
            sentAtElapsedRealtimeMs = SystemClock.elapsedRealtime(),
        )
    }

    private fun JsonPrimitive?.contentOrNull(): String? =
        if (this == null || !isString) null else content
}
