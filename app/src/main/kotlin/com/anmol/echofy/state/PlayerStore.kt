package com.anmol.echofy.state

import com.anmol.echofy.services.audio.AudioEngine
import com.anmol.echofy.services.audio.AudioEngineEvent
import com.anmol.echofy.services.audio.LoadOptions
import com.anmol.echofy.services.audio.PlayerState
import com.anmol.echofy.services.audio.Track
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Single source of truth for player state in the State Layer.
 * UI reads/dispatches here; never touches platform audio or network directly.
 *
 * // TODO(integrate): Expose as Hilt @Singleton and bind to PlayerBar / NowPlaying in Phase 4.
 */
class PlayerStore(
    private val engine: AudioEngine,
) {
    val state: StateFlow<PlayerState> = engine.state
    val events: SharedFlow<AudioEngineEvent> = engine.events

    fun playTrack(track: Track, startMs: Long = 0L, autoplay: Boolean = true) {
        engine.load(track, LoadOptions(startMs = startMs, autoplay = autoplay))
    }

    fun togglePlayPause() {
        when (state.value.status) {
            com.anmol.echofy.services.audio.PlaybackStatus.PLAYING -> engine.pause()
            com.anmol.echofy.services.audio.PlaybackStatus.PAUSED,
            com.anmol.echofy.services.audio.PlaybackStatus.ENDED -> engine.play()
            else -> Unit
        }
    }

    fun seek(ms: Long) = engine.seek(ms)
    fun setVolume(volume: Float) = engine.setVolume(volume)
    fun setMuted(muted: Boolean) = engine.setMuted(muted)
}
