package com.anmol.echofy.services.audio.deck

import com.anmol.echofy.services.audio.PlatformAdapterEvent
import com.anmol.echofy.services.audio.PlatformAudioAdapter
import com.anmol.echofy.services.audio.PlaybackError
import com.anmol.echofy.services.audio.PlaybackErrorClassifier
import com.anmol.echofy.services.audio.StreamQuality
import com.anmol.echofy.services.audio.StreamResolver
import com.anmol.echofy.services.audio.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class DeckId { A, B }

enum class DeckState {
    EMPTY,
    LOADING,
    READY,
    PLAYING,
    PAUSED,
    ENDED,
    ERROR,
}

sealed interface DeckEvent {
    data class StateChanged(val deckId: DeckId, val state: DeckState, val track: Track?) : DeckEvent
    data class Progress(val deckId: DeckId, val positionMs: Long, val bufferedMs: Long) : DeckEvent
    data class Ended(val deckId: DeckId, val track: Track?) : DeckEvent
    data class Error(val deckId: DeckId, val track: Track?, val error: PlaybackError) : DeckEvent
}

/**
 * Single playback deck (A or B). Owned exclusively by [DeckManager].
 */
interface Deck {
    val id: DeckId
    val state: StateFlow<DeckState>
    val events: SharedFlow<DeckEvent>
    val currentTrack: Track?

    /** Preloads [track] at [startMs] without starting playback unless [autoplay] is true. */
    suspend fun load(
        track: Track,
        startMs: Long = 0L,
        autoplay: Boolean = false,
        quality: StreamQuality = StreamQuality.AUTO,
    ): Result<Unit>

    fun play()
    fun pause()
    fun seek(ms: Long)
    fun setGain(gain: Float)
    fun positionMs(): Long
    fun durationMs(): Long
    fun reset()
    fun dispose()
}

/**
 * Production [Deck] backed by a [PlatformAudioAdapter] and [StreamResolver].
 * // TODO(integrate): Provide two independent ExoPlayerAudioAdapter / JavaFxAudioAdapter instances via DI.
 */
class AdapterDeck(
    override val id: DeckId,
    private val adapter: PlatformAudioAdapter,
    private val resolver: StreamResolver,
    private val scope: CoroutineScope,
    private val isNetworkConnected: () -> Boolean = { true },
) : Deck {

    private val _state = MutableStateFlow(DeckState.EMPTY)
    override val state: StateFlow<DeckState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<DeckEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<DeckEvent> = _events.asSharedFlow()

    override var currentTrack: Track? = null
        private set

    private var positionMsValue: Long = 0L
    private var bufferedMsValue: Long = 0L
    private var loadJob: Job? = null

    private val collectJob: Job = scope.launch {
        adapter.events.collect { event -> handleAdapterEvent(event) }
    }

    override suspend fun load(
        track: Track,
        startMs: Long,
        autoplay: Boolean,
        quality: StreamQuality,
    ): Result<Unit> {
        loadJob?.cancel()
        currentTrack = track
        positionMsValue = startMs.coerceAtLeast(0L)
        updateState(DeckState.LOADING)

        return try {
            val resolved = resolver.resolve(track, quality).getOrElse { throwable ->
                val error = PlaybackErrorClassifier.classify(
                    throwable = throwable,
                    isNetworkConnected = isNetworkConnected(),
                    fromResolver = true,
                )
                updateState(DeckState.ERROR)
                _events.tryEmit(DeckEvent.Error(id, track, error))
                return Result.failure(throwable)
            }
            adapter.prepare(resolved.url, startMs.coerceAtLeast(0L), autoplay)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val error = PlaybackErrorClassifier.classify(throwable = t, isNetworkConnected = isNetworkConnected(), fromResolver = false)
            updateState(DeckState.ERROR)
            _events.tryEmit(DeckEvent.Error(id, track, error))
            Result.failure(t)
        }
    }

    override fun play() = adapter.play()

    override fun pause() = adapter.pause()

    override fun seek(ms: Long) {
        positionMsValue = ms.coerceAtLeast(0L)
        adapter.seekTo(positionMsValue)
    }

    override fun setGain(gain: Float) {
        adapter.setVolume(gain.coerceIn(0f, 1f))
    }

    override fun positionMs(): Long = positionMsValue

    override fun durationMs(): Long = currentTrack?.durationMs ?: 0L

    override fun reset() {
        loadJob?.cancel()
        adapter.stop()
        currentTrack = null
        positionMsValue = 0L
        bufferedMsValue = 0L
        updateState(DeckState.EMPTY)
    }

    override fun dispose() {
        loadJob?.cancel()
        collectJob.cancel()
        adapter.release()
    }

    private fun handleAdapterEvent(event: PlatformAdapterEvent) {
        when (event) {
            PlatformAdapterEvent.Buffering -> {
                if (_state.value != DeckState.LOADING) updateState(DeckState.LOADING)
            }
            PlatformAdapterEvent.Ready -> updateState(DeckState.READY)
            PlatformAdapterEvent.Playing -> updateState(DeckState.PLAYING)
            PlatformAdapterEvent.Paused -> updateState(DeckState.PAUSED)
            is PlatformAdapterEvent.Progress -> {
                positionMsValue = event.positionMs
                bufferedMsValue = event.bufferedMs
                _events.tryEmit(DeckEvent.Progress(id, event.positionMs, event.bufferedMs))
            }
            PlatformAdapterEvent.Ended -> {
                updateState(DeckState.ENDED)
                _events.tryEmit(DeckEvent.Ended(id, currentTrack))
            }
            is PlatformAdapterEvent.Error -> {
                val classified = PlaybackErrorClassifier.classify(
                    throwable = event.throwable,
                    httpCode = event.httpCode,
                    isNetworkConnected = isNetworkConnected(),
                    fromResolver = false,
                )
                updateState(DeckState.ERROR)
                _events.tryEmit(DeckEvent.Error(id, currentTrack, classified))
            }
        }
    }

    private fun updateState(newState: DeckState) {
        _state.value = newState
        _events.tryEmit(DeckEvent.StateChanged(id, newState, currentTrack))
    }
}

/**
 * Deterministic in-memory [Deck] for unit testing [DeckManager] and transition fallbacks.
 */
class FakeDeck(
    override val id: DeckId,
    var failNextLoad: Boolean = false,
    var loadDelayMs: Long = 0L,
) : Deck {

    private val _state = MutableStateFlow(DeckState.EMPTY)
    override val state: StateFlow<DeckState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<DeckEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<DeckEvent> = _events.asSharedFlow()

    override var currentTrack: Track? = null
        private set

    var gain: Float = 1f
        private set
    private var position: Long = 0L

    override suspend fun load(
        track: Track,
        startMs: Long,
        autoplay: Boolean,
        quality: StreamQuality,
    ): Result<Unit> {
        currentTrack = track
        position = startMs.coerceAtLeast(0L)
        _state.value = DeckState.LOADING
        _events.tryEmit(DeckEvent.StateChanged(id, DeckState.LOADING, track))

        if (loadDelayMs > 0L) kotlinx.coroutines.delay(loadDelayMs)

        if (failNextLoad) {
            failNextLoad = false
            val err = PlaybackError(kind = com.anmol.echofy.services.audio.PlaybackErrorKind.DECODE_FAILED, message = "FakeDeck simulated load failure for ${track.id}")
            _state.value = DeckState.ERROR
            _events.tryEmit(DeckEvent.StateChanged(id, DeckState.ERROR, track))
            _events.tryEmit(DeckEvent.Error(id, track, err))
            return Result.failure(IllegalStateException("FakeDeck simulated load failure"))
        }

        val targetState = if (autoplay) DeckState.PLAYING else DeckState.READY
        _state.value = targetState
        _events.tryEmit(DeckEvent.StateChanged(id, targetState, track))
        return Result.success(Unit)
    }

    override fun play() {
        _state.value = DeckState.PLAYING
        _events.tryEmit(DeckEvent.StateChanged(id, DeckState.PLAYING, currentTrack))
    }

    override fun pause() {
        _state.value = DeckState.PAUSED
        _events.tryEmit(DeckEvent.StateChanged(id, DeckState.PAUSED, currentTrack))
    }

    override fun seek(ms: Long) {
        position = ms.coerceAtLeast(0L)
    }

    override fun setGain(gain: Float) {
        this.gain = gain.coerceIn(0f, 1f)
    }

    override fun positionMs(): Long = position

    override fun durationMs(): Long = currentTrack?.durationMs ?: 0L

    fun advanceTo(ms: Long) {
        position = ms
        _events.tryEmit(DeckEvent.Progress(id, ms, ms))
    }

    fun emitEnded() {
        _state.value = DeckState.ENDED
        _events.tryEmit(DeckEvent.Ended(id, currentTrack))
    }

    override fun reset() {
        currentTrack = null
        position = 0L
        gain = 1f
        _state.value = DeckState.EMPTY
    }

    override fun dispose() = reset()
}
