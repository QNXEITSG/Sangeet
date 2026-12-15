package com.anmol.echofy.services.audio

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Concrete [PlatformAudioAdapter] backed by AndroidX Media3 [ExoPlayer].
 * Only [AudioEngine] should interact with this adapter.
 */
class ExoPlayerAudioAdapter(
    private val player: ExoPlayer,
    private val scope: CoroutineScope,
    private val progressIntervalMs: Long = 250L,
) : PlatformAudioAdapter {

    private val _events = MutableSharedFlow<PlatformAdapterEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<PlatformAdapterEvent> = _events.asSharedFlow()

    private var progressJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> _events.tryEmit(PlatformAdapterEvent.Buffering)
                Player.STATE_READY -> {
                    _events.tryEmit(PlatformAdapterEvent.Ready)
                    if (player.isPlaying) {
                        _events.tryEmit(PlatformAdapterEvent.Playing)
                    } else {
                        _events.tryEmit(PlatformAdapterEvent.Paused)
                    }
                }
                Player.STATE_ENDED -> {
                    stopProgressTicker()
                    _events.tryEmit(PlatformAdapterEvent.Ended)
                }
                Player.STATE_IDLE -> Unit
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startProgressTicker()
                _events.tryEmit(PlatformAdapterEvent.Playing)
            } else {
                stopProgressTicker()
                if (player.playbackState == Player.STATE_READY) {
                    _events.tryEmit(PlatformAdapterEvent.Paused)
                }
            }
        }

        @OptIn(UnstableApi::class)
        override fun onPlayerError(error: PlaybackException) {
            stopProgressTicker()
            val httpCode = findHttpResponseCode(error)
            _events.tryEmit(PlatformAdapterEvent.Error(error, httpCode))
        }
    }

    init {
        scope.launch(Dispatchers.Main.immediate) {
            player.addListener(listener)
        }
    }

    override fun prepare(url: String, startMs: Long, autoplay: Boolean) {
        scope.launch(Dispatchers.Main.immediate) {
            val item = MediaItem.fromUri(url)
            player.setMediaItem(item, startMs.coerceAtLeast(0L))
            player.prepare()
            player.playWhenReady = autoplay
        }
    }

    override fun play() {
        scope.launch(Dispatchers.Main.immediate) {
            player.play()
        }
    }

    override fun pause() {
        scope.launch(Dispatchers.Main.immediate) {
            player.pause()
        }
    }

    override fun seekTo(ms: Long) {
        scope.launch(Dispatchers.Main.immediate) {
            player.seekTo(ms.coerceAtLeast(0L))
        }
    }

    override fun setVolume(volume: Float) {
        scope.launch(Dispatchers.Main.immediate) {
            player.volume = volume.coerceIn(0f, 1f)
        }
    }

    override fun stop() {
        stopProgressTicker()
        scope.launch(Dispatchers.Main.immediate) {
            player.stop()
        }
    }

    override fun release() {
        stopProgressTicker()
        scope.launch(Dispatchers.Main.immediate) {
            player.removeListener(listener)
        }
    }

    private fun startProgressTicker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                _events.tryEmit(
                    PlatformAdapterEvent.Progress(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
                    ),
                )
                delay(progressIntervalMs)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    @OptIn(UnstableApi::class)
    private fun findHttpResponseCode(error: PlaybackException): Int? {
        var cause: Throwable? = error
        while (cause != null) {
            if (cause is HttpDataSource.InvalidResponseCodeException) {
                return cause.responseCode
            }
            cause = cause.cause
        }
        return null
    }
}
