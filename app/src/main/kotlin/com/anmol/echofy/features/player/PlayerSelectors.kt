package com.anmol.echofy.features.player

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample

enum class PlayerUiStatus {
    IDLE,
    LOADING,
    BUFFERING,
    PLAYING,
    PAUSED,
    ENDED,
    ERROR,
}

enum class RepeatUiMode { OFF, ALL, ONE }

data class TrackMetaSlice(
    val trackId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val coverUrl: String? = null,
    val durationMs: Long = 0L,
)

data class PlaybackControlSlice(
    val status: PlayerUiStatus = PlayerUiStatus.IDLE,
    val errorMessage: String? = null,
    val retryable: Boolean = false,
) {
    val isLoadingOrBuffering: Boolean
        get() = status == PlayerUiStatus.LOADING || status == PlayerUiStatus.BUFFERING
    val isPlaying: Boolean
        get() = status == PlayerUiStatus.PLAYING
}

data class ProgressSlice(
    val positionMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val durationMs: Long = 0L,
)

data class VolumeSlice(
    val volume: Float = 1f,
    val muted: Boolean = false,
)

data class PlayerUiSnapshot(
    val meta: TrackMetaSlice = TrackMetaSlice(),
    val controls: PlaybackControlSlice = PlaybackControlSlice(),
    val progress: ProgressSlice = ProgressSlice(),
    val volume: VolumeSlice = VolumeSlice(),
)

/**
 * Selector-based subscriptions so progress ticks (~4/sec) only recompose [SeekBar],
 * while track metadata, transport controls, and volume recompose independently.
 *
 * // TODO(integrate): Map directly from Phase 2 PlayerStore.state StateFlow.
 */
object PlayerSelectors {
    fun selectMeta(state: StateFlow<PlayerUiSnapshot>): Flow<TrackMetaSlice> =
        state.map { it.meta }.distinctUntilChanged()

    fun selectControls(state: StateFlow<PlayerUiSnapshot>): Flow<PlaybackControlSlice> =
        state.map { it.controls }.distinctUntilChanged()

    @OptIn(FlowPreview::class)
    fun selectProgressThrottled(
        state: StateFlow<PlayerUiSnapshot>,
        intervalMs: Long = 250L, // ~4 updates/sec
    ): Flow<ProgressSlice> =
        state.map { it.progress }
            .sample(intervalMs)
            .distinctUntilChanged()

    fun selectVolume(state: StateFlow<PlayerUiSnapshot>): Flow<VolumeSlice> =
        state.map { it.volume }.distinctUntilChanged()
}
