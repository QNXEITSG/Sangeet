package com.anmol.echofy.services.audio

import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Injectable platform audio driver (ExoPlayer on Android, JavaFX MediaPlayer on Windows).
 * Only [AudioEngine] may touch this interface.
 */
interface PlatformAudioAdapter {
    val events: SharedFlow<PlatformAdapterEvent>
    fun prepare(url: String, startMs: Long, autoplay: Boolean)
    fun play()
    fun pause()
    fun seekTo(ms: Long)
    fun setVolume(volume: Float)
    fun stop()
    fun release()
}

sealed interface PlatformAdapterEvent {
    data object Buffering : PlatformAdapterEvent
    data object Ready : PlatformAdapterEvent
    data object Playing : PlatformAdapterEvent
    data object Paused : PlatformAdapterEvent
    data class Progress(val positionMs: Long, val bufferedMs: Long) : PlatformAdapterEvent
    data object Ended : PlatformAdapterEvent
    data class Error(val throwable: Throwable?, val httpCode: Int? = null) : PlatformAdapterEvent
}

interface AudioEngine {
    val state: StateFlow<PlayerState>
    val events: SharedFlow<AudioEngineEvent>

    fun load(track: Track, opts: LoadOptions = LoadOptions())
    fun play()
    fun pause()
    fun seek(ms: Long)
    fun setVolume(volume: Float)
    fun setMuted(muted: Boolean)

    // Jam compatibility: syncs track identity + position via local StreamResolver
    fun syncTo(payload: JamSyncPayload, resolveTrack: (trackId: String) -> Track?)

    // Lifecycle hooks
    fun onAppBackground()
    fun onAppForeground()
    fun onAudioFocusLoss(transient: Boolean)
    fun onHeadphonesUnplugged()
    fun onNetworkChange(connected: Boolean)
    fun dispose()
}

/**
 * Single-owner audio state machine:
 * idle -> resolving -> loading -> buffering <-> playing <-> paused -> ended
 * error -> retrying -> loading | error -> skipped
 *
 * // TODO(integrate): Bind ExoPlayerAdapter (Android) and JavaFxAdapter (Desktop) in MusicService / DesktopAudioPlayer.
 */
class DefaultAudioEngine(
    private val adapter: PlatformAudioAdapter,
    private val resolver: StreamResolver,
    private val retryPolicy: RetryPolicy = DefaultRetryPolicy(),
    private val scope: CoroutineScope,
    private val onRequestNextTrack: (() -> Track?)? = null,
) : AudioEngine {

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<AudioEngineEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<AudioEngineEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var retryJob: Job? = null
    private var isNetworkConnected: Boolean = true
    private var waitingForNetwork: Boolean = false
    private var resumeAfterFocusGain: Boolean = false
    private var lastLoadOptions: LoadOptions = LoadOptions()
    private var hasRetriedUrlExpired: Boolean = false
    private var hasTriedAlternateQuality: Boolean = false

    private val adapterCollectJob: Job = scope.launch {
        adapter.events.collect { event -> handleAdapterEvent(event) }
    }

    override fun load(track: Track, opts: LoadOptions) {
        loadJob?.cancel()
        retryJob?.cancel()
        waitingForNetwork = false
        hasRetriedUrlExpired = false
        hasTriedAlternateQuality = false
        lastLoadOptions = opts

        loadJob = scope.launch {
            resolveAndPrepare(track, opts, qualityHint = StreamQuality.AUTO, attempt = 0)
        }
    }

    private suspend fun resolveAndPrepare(
        track: Track,
        opts: LoadOptions,
        qualityHint: StreamQuality,
        attempt: Int,
    ) {
        transitionStatus(
            status = PlaybackStatus.RESOLVING,
            track = track,
            positionMs = opts.startMs,
            error = null,
            attempt = attempt,
        )

        val result = resolver.resolve(track, qualityHint)
        result.onSuccess { stream ->
            transitionStatus(status = PlaybackStatus.LOADING)
            adapter.prepare(stream.url, opts.startMs, opts.autoplay)
        }.onFailure { err ->
            if (err is CancellationException) throw err
            val playbackError = PlaybackErrorClassifier.classify(
                throwable = err,
                isNetworkConnected = isNetworkConnected,
                fromResolver = true,
            )
            handlePlaybackError(playbackError)
        }
    }

    override fun play() {
        if (_state.value.track == null) return
        adapter.play()
    }

    override fun pause() {
        adapter.pause()
        transitionStatus(status = PlaybackStatus.PAUSED)
    }

    override fun seek(ms: Long) {
        val clamped = ms.coerceAtLeast(0L)
        adapter.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    override fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        if (!_state.value.muted) {
            adapter.setVolume(clamped)
        }
    }

    override fun setMuted(muted: Boolean) {
        _state.update { it.copy(muted = muted) }
        adapter.setVolume(if (muted) 0f else _state.value.volume)
    }

    override fun syncTo(payload: JamSyncPayload, resolveTrack: (trackId: String) -> Track?) {
        val current = _state.value
        val targetPos = payload.positionMs.coerceAtLeast(0L)

        if (current.track?.id != payload.trackId) {
            val track = resolveTrack(payload.trackId) ?: return
            load(track, LoadOptions(startMs = targetPos, autoplay = payload.isPlaying))
            return
        }

        if (payload.isPlaying && current.status == PlaybackStatus.PAUSED) {
            play()
        } else if (!payload.isPlaying && current.status == PlaybackStatus.PLAYING) {
            pause()
        }

        val driftMs = abs(current.positionMs - targetPos)
        if (driftMs > JAM_DRIFT_TOLERANCE_MS) {
            seek(targetPos)
        }
    }

    override fun onAppBackground() {
        // TODO(integrate): Ensure Android MediaSession foreground notification / Windows SMTC stays active.
    }

    override fun onAppForeground() {
        // TODO(integrate): Re-sync UI position from adapter if needed.
    }

    override fun onAudioFocusLoss(transient: Boolean) {
        val wasPlaying = _state.value.status == PlaybackStatus.PLAYING
        if (wasPlaying) {
            resumeAfterFocusGain = transient
            pause()
        }
    }

    override fun onHeadphonesUnplugged() {
        if (_state.value.status == PlaybackStatus.PLAYING) {
            pause()
        }
    }

    override fun onNetworkChange(connected: Boolean) {
        isNetworkConnected = connected
        val track = _state.value.track
        if (connected && waitingForNetwork && track != null) {
            waitingForNetwork = false
            val resumePos = _state.value.positionMs
            loadJob?.cancel()
            loadJob = scope.launch {
                resolveAndPrepare(
                    track = track,
                    opts = lastLoadOptions.copy(startMs = resumePos),
                    qualityHint = StreamQuality.AUTO,
                    attempt = 0,
                )
            }
        }
    }

    override fun dispose() {
        loadJob?.cancel()
        retryJob?.cancel()
        adapterCollectJob.cancel()
        adapter.release()
        // TODO(integrate): Flush last position + track ID (never stream URL) to PersistenceAdapter.
    }

    private fun handleAdapterEvent(event: PlatformAdapterEvent) {
        when (event) {
            PlatformAdapterEvent.Buffering -> transitionStatus(PlaybackStatus.BUFFERING)
            PlatformAdapterEvent.Ready -> {
                _state.update { it.copy(consecutiveFailures = 0, error = null) }
            }
            PlatformAdapterEvent.Playing -> {
                _state.update { it.copy(consecutiveFailures = 0, error = null) }
                transitionStatus(PlaybackStatus.PLAYING)
            }
            PlatformAdapterEvent.Paused -> transitionStatus(PlaybackStatus.PAUSED)
            is PlatformAdapterEvent.Progress -> {
                _state.update { it.copy(positionMs = event.positionMs, bufferedMs = event.bufferedMs) }
                _events.tryEmit(AudioEngineEvent.Progress(event.positionMs, event.bufferedMs))
            }
            PlatformAdapterEvent.Ended -> {
                transitionStatus(PlaybackStatus.ENDED)
                _state.value.track?.let { _events.tryEmit(AudioEngineEvent.TrackEnded(it)) }
            }
            is PlatformAdapterEvent.Error -> {
                val classified = PlaybackErrorClassifier.classify(
                    throwable = event.throwable,
                    httpCode = event.httpCode,
                    isNetworkConnected = isNetworkConnected,
                    fromResolver = false,
                )
                handlePlaybackError(classified)
            }
        }
    }

    private fun handlePlaybackError(error: PlaybackError) {
        val current = _state.value
        val track = current.track ?: return
        transitionStatus(status = PlaybackStatus.ERROR, error = error)

        val action = retryPolicy.decide(
            error = error,
            context = RetryContext(
                attempt = current.attempt,
                hasRetriedUrlExpired = hasRetriedUrlExpired,
                hasTriedAlternateQuality = hasTriedAlternateQuality,
                consecutiveFailures = current.consecutiveFailures,
                isNetworkConnected = isNetworkConnected,
            ),
        )

        when (action) {
            FallbackAction.ReResolveAndResume -> {
                hasRetriedUrlExpired = true
                resolver.invalidate(track.id)
                retryJob?.cancel()
                retryJob = scope.launch {
                    transitionStatus(status = PlaybackStatus.RETRYING, attempt = current.attempt + 1)
                    resolveAndPrepare(
                        track = track,
                        opts = lastLoadOptions.copy(startMs = current.positionMs),
                        qualityHint = StreamQuality.AUTO,
                        attempt = current.attempt + 1,
                    )
                }
            }
            is FallbackAction.BackoffRetry -> {
                retryJob?.cancel()
                retryJob = scope.launch {
                    transitionStatus(status = PlaybackStatus.RETRYING, attempt = current.attempt + 1)
                    delay(action.delayMs)
                    resolveAndPrepare(
                        track = track,
                        opts = lastLoadOptions.copy(startMs = current.positionMs),
                        qualityHint = StreamQuality.AUTO,
                        attempt = current.attempt + 1,
                    )
                }
            }
            FallbackAction.WaitForConnectivity -> {
                waitingForNetwork = true
                pause()
                _events.tryEmit(AudioEngineEvent.ErrorOccurred(error, persistentBanner = false))
            }
            FallbackAction.TryAlternateQuality -> {
                hasTriedAlternateQuality = true
                resolver.invalidate(track.id)
                retryJob?.cancel()
                retryJob = scope.launch {
                    transitionStatus(status = PlaybackStatus.RETRYING, attempt = current.attempt + 1)
                    resolveAndPrepare(
                        track = track,
                        opts = lastLoadOptions.copy(startMs = current.positionMs),
                        qualityHint = StreamQuality.LOW,
                        attempt = current.attempt + 1,
                    )
                }
            }
            is FallbackAction.SkipTrack -> {
                _state.update {
                    it.copy(
                        status = PlaybackStatus.SKIPPED,
                        unplayableTrackIds = it.unplayableTrackIds + track.id,
                        consecutiveFailures = it.consecutiveFailures + 1,
                    )
                }
                _events.tryEmit(AudioEngineEvent.ToastMessage(action.reason))
                _events.tryEmit(AudioEngineEvent.TrackSkipped(track, error))
                val next = onRequestNextTrack?.invoke()
                if (next != null) {
                    load(next, LoadOptions(startMs = 0L, autoplay = true))
                }
            }
            is FallbackAction.StopWithBanner -> {
                _state.update {
                    it.copy(
                        status = PlaybackStatus.ERROR,
                        unplayableTrackIds = it.unplayableTrackIds + track.id,
                        consecutiveFailures = it.consecutiveFailures + 1,
                        error = error,
                    )
                }
                adapter.stop()
                _events.tryEmit(AudioEngineEvent.ErrorOccurred(error, persistentBanner = true))
                _events.tryEmit(AudioEngineEvent.ToastMessage(action.message))
            }
        }
    }

    private fun transitionStatus(
        status: PlaybackStatus,
        track: Track? = _state.value.track,
        positionMs: Long = _state.value.positionMs,
        error: PlaybackError? = _state.value.error,
        attempt: Int = _state.value.attempt,
    ) {
        _state.update {
            it.copy(
                status = status,
                track = track,
                positionMs = positionMs,
                error = error,
                attempt = attempt,
            )
        }
        _events.tryEmit(AudioEngineEvent.StateChanged(_state.value))
    }

    companion object {
        const val JAM_DRIFT_TOLERANCE_MS: Long = 1_500L
    }
}
