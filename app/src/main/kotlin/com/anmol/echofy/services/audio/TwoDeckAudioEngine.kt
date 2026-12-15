package com.anmol.echofy.services.audio

import com.anmol.echofy.services.audio.deck.DeckEvent
import com.anmol.echofy.services.audio.deck.DeckManager
import com.anmol.echofy.services.audio.deck.DeckManagerEvent
import com.anmol.echofy.services.audio.deck.DeckState
import com.anmol.echofy.services.audio.planner.PlaybackTransitionPrefs
import com.anmol.echofy.services.audio.planner.TransitionCause
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Two-deck [AudioEngine] implementation preserving the exact Roadmap 1 public API.
 * When [PlaybackTransitionPrefs.twoDeckEnabled] is false, behaves identically to single-deck hard cut.
 *
 * // TODO(integrate): Bind via AudioModule when flags.twoDeck is enabled; keep DefaultAudioEngine as fallback.
 */
class TwoDeckAudioEngine(
    private val deckManager: DeckManager,
    private val scope: CoroutineScope,
    private val onRequestNextTrack: (() -> Track?)? = null,
) : AudioEngine {

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<AudioEngineEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<AudioEngineEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null

    init {
        scope.launch {
            deckManager.events.collect { event ->
                when (event) {
                    is DeckManagerEvent.ActiveDeckEvent -> handleActiveDeckEvent(event.event)
                    is DeckManagerEvent.PreloadFailed -> {
                        // Logged silently; playback continues uninterrupted and falls back to hard cut.
                    }
                    is DeckManagerEvent.PreloadStarted,
                    is DeckManagerEvent.PreloadReady,
                    is DeckManagerEvent.TransitionExecuted,
                    -> Unit
                }
            }
        }
    }

    override fun load(track: Track, opts: LoadOptions) {
        loadJob?.cancel()
        loadJob = scope.launch {
            _state.update {
                it.copy(
                    status = PlaybackStatus.RESOLVING,
                    track = track,
                    positionMs = opts.startMs,
                    error = null,
                )
            }
            deckManager.loadActive(track, opts)
        }
    }

    override fun play() = deckManager.playActive()

    override fun pause() = deckManager.pauseAll()

    override fun seek(ms: Long) {
        deckManager.seekActive(ms)
        _state.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
    }

    override fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        if (!_state.value.muted) deckManager.setActiveGain(clamped)
    }

    override fun setMuted(muted: Boolean) {
        _state.update { it.copy(muted = muted) }
        deckManager.setActiveGain(if (muted) 0f else _state.value.volume)
    }

    override fun syncTo(payload: JamSyncPayload, resolveTrack: (trackId: String) -> Track?) {
        // TODO(integrate): Enforce 3s crossfade-suppression grace window after Jam sync correction (Section 3 rule).
        val current = _state.value.track
        if (current == null || current.id != payload.trackId) {
            val resolved = resolveTrack(payload.trackId) ?: return
            load(resolved, LoadOptions(startMs = payload.positionMs, autoplay = payload.isPlaying))
        } else {
            seek(payload.positionMs)
            if (payload.isPlaying) play() else pause()
        }
    }

    override fun onAppBackground() {
        deckManager.onAppBackground(osAllowsDualDecks = true)
    }

    override fun onAppForeground() {
        deckManager.onAppForeground()
    }

    override fun onAudioFocusLoss(transient: Boolean) {
        deckManager.onAudioFocusLoss()
    }

    override fun onHeadphonesUnplugged() {
        pause()
    }

    override fun onNetworkChange(connected: Boolean) {
        // TODO(integrate): Wire Roadmap 1 RetryPolicy / waitingForNetwork resume logic here.
    }

    override fun dispose() {
        loadJob?.cancel()
        deckManager.dispose()
    }

    private fun handleActiveDeckEvent(event: DeckEvent) {
        when (event) {
            is DeckEvent.StateChanged -> {
                val mappedStatus = when (event.state) {
                    DeckState.EMPTY -> PlaybackStatus.IDLE
                    DeckState.LOADING -> PlaybackStatus.LOADING
                    DeckState.READY -> PlaybackStatus.PAUSED
                    DeckState.PLAYING -> PlaybackStatus.PLAYING
                    DeckState.PAUSED -> PlaybackStatus.PAUSED
                    DeckState.ENDED -> PlaybackStatus.ENDED
                    DeckState.ERROR -> PlaybackStatus.ERROR
                }
                _state.update { it.copy(status = mappedStatus, track = event.track) }
                _events.tryEmit(AudioEngineEvent.StateChanged(_state.value))
            }
            is DeckEvent.Progress -> {
                _state.update { it.copy(positionMs = event.positionMs, bufferedMs = event.bufferedMs) }
                _events.tryEmit(AudioEngineEvent.Progress(event.positionMs, event.bufferedMs))
            }
            is DeckEvent.Ended -> {
                val finished = event.track ?: return
                _events.tryEmit(AudioEngineEvent.TrackEnded(finished))
                val next = onRequestNextTrack?.invoke()
                if (next != null) {
                    scope.launch {
                        deckManager.transitionToNext(next, cause = TransitionCause.AUTO)
                    }
                }
            }
            is DeckEvent.Error -> {
                // TODO(integrate): Delegate to Roadmap 1 RetryPolicy before surfacing persistent error.
                _state.update { it.copy(status = PlaybackStatus.ERROR, error = event.error) }
                _events.tryEmit(AudioEngineEvent.ErrorOccurred(event.error))
            }
        }
    }
}
