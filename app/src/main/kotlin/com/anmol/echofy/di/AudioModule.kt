package com.anmol.echofy.di

import androidx.media3.exoplayer.ExoPlayer
import com.anmol.echofy.services.audio.AndroidYouTubeStreamResolver
import com.anmol.echofy.services.audio.AudioEngine
import com.anmol.echofy.services.audio.DefaultAudioEngine
import com.anmol.echofy.services.audio.DefaultRetryPolicy
import com.anmol.echofy.services.audio.ExoPlayerAudioAdapter
import com.anmol.echofy.services.audio.RetryPolicy
import com.anmol.echofy.services.audio.StreamResolver
import com.anmol.echofy.services.audio.Track
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

/**
 * Factory used by [com.anmol.echofy.playback.MusicService] to bind its service-owned
 * [ExoPlayer] into a [DefaultAudioEngine] without creating duplicate player instances.
 */
@Singleton
class AudioEngineFactory @Inject constructor(
    private val resolver: StreamResolver,
    private val retryPolicy: RetryPolicy,
) {
    fun create(
        player: ExoPlayer,
        scope: CoroutineScope,
        onRequestNextTrack: (() -> Track?)? = null,
    ): AudioEngine {
        val adapter = ExoPlayerAudioAdapter(player = player, scope = scope)
        return DefaultAudioEngine(
            adapter = adapter,
            resolver = resolver,
            retryPolicy = retryPolicy,
            scope = scope,
            onRequestNextTrack = onRequestNextTrack,
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AudioBindingsModule {
    @Binds
    @Singleton
    abstract fun bindStreamResolver(impl: AndroidYouTubeStreamResolver): StreamResolver
}

@Module
@InstallIn(SingletonComponent::class)
object AudioProvidesModule {
    @Provides
    @Singleton
    fun provideRetryPolicy(): RetryPolicy = DefaultRetryPolicy()
}
