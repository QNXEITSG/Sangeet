package com.anmol.echofy.services.audio

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * In-memory fake [PlatformAudioAdapter] for testing the [DefaultAudioEngine]
 * state machine and fallback policy without real ExoPlayer/JavaFX audio.
 */
class FakePlatformAudioAdapter : PlatformAudioAdapter {
    private val _events = MutableSharedFlow<PlatformAdapterEvent>(extraBufferCapacity = 32)
    override val events: SharedFlow<PlatformAdapterEvent> = _events.asSharedFlow()

    var lastPreparedUrl: String? = null
        private set
    var currentPositionMs: Long = 0L
        private set
    var currentVolume: Float = 1f
        private set
    var isPlaying: Boolean = false
        private set
    var isReleased: Boolean = false
        private set

    override fun prepare(url: String, startMs: Long, autoplay: Boolean) {
        lastPreparedUrl = url
        currentPositionMs = startMs
        _events.tryEmit(PlatformAdapterEvent.Buffering)
        _events.tryEmit(PlatformAdapterEvent.Ready)
        if (autoplay) {
            play()
        } else {
            pause()
        }
    }

    override fun play() {
        isPlaying = true
        _events.tryEmit(PlatformAdapterEvent.Playing)
    }

    override fun pause() {
        isPlaying = false
        _events.tryEmit(PlatformAdapterEvent.Paused)
    }

    override fun seekTo(ms: Long) {
        currentPositionMs = ms
        _events.tryEmit(PlatformAdapterEvent.Progress(ms, ms + 5_000L))
    }

    override fun setVolume(volume: Float) {
        currentVolume = volume
    }

    override fun stop() {
        isPlaying = false
    }

    override fun release() {
        isPlaying = false
        isReleased = true
    }

    fun emitError(throwable: Throwable?, httpCode: Int? = null) {
        isPlaying = false
        _events.tryEmit(PlatformAdapterEvent.Error(throwable, httpCode))
    }

    fun emitEnded() {
        isPlaying = false
        _events.tryEmit(PlatformAdapterEvent.Ended)
    }
}
