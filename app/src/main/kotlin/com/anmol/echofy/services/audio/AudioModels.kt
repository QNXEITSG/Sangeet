package com.anmol.echofy.services.audio

enum class PlaybackStatus {
    IDLE,
    RESOLVING,
    LOADING,
    BUFFERING,
    PLAYING,
    PAUSED,
    ENDED,
    RETRYING,
    SKIPPED,
    ERROR,
}

enum class RepeatMode { OFF, ALL, ONE }

enum class StreamQuality { AUTO, HIGH, LOW }

data class Track(
    val id: String,
    val title: String,
    val artists: List<String>,
    val durationMs: Long? = null,
    val coverUrl: String? = null,
    val source: String = "youtube",
)

data class ResolvedStream(
    val trackId: String,
    val url: String,
    val mimeType: String? = null,
    val bitrateKbps: Int? = null,
    val quality: StreamQuality = StreamQuality.AUTO,
    val expiresAtEpochMs: Long? = null,
)

data class LoadOptions(
    val startMs: Long = 0L,
    val autoplay: Boolean = true,
)

data class JamSyncPayload(
    val trackId: String,
    val positionMs: Long,
    val isPlaying: Boolean,
    val hostTimestampMs: Long,
)

data class PlayerState(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val track: Track? = null,
    val positionMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val error: PlaybackError? = null,
    val attempt: Int = 0,
    val unplayableTrackIds: Set<String> = emptySet(),
    val consecutiveFailures: Int = 0,
)

data class QueueState(
    val items: List<Track> = emptyList(),
    val index: Int = -1,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.OFF,
    val history: List<String> = emptyList(),
) {
    val currentTrack: Track?
        get() = items.getOrNull(index)
}

sealed interface AudioEngineEvent {
    data class StateChanged(val state: PlayerState) : AudioEngineEvent
    data class Progress(val positionMs: Long, val bufferedMs: Long) : AudioEngineEvent
    data class TrackEnded(val track: Track) : AudioEngineEvent
    data class TrackSkipped(val track: Track, val error: PlaybackError) : AudioEngineEvent
    data class ErrorOccurred(val error: PlaybackError, val persistentBanner: Boolean = false) : AudioEngineEvent
    data class ToastMessage(val message: String) : AudioEngineEvent
}
