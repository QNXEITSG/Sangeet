package com.anmol.echofy.di

import android.content.Context
import com.anmol.echofy.services.assets.AssetPipeline
import com.anmol.echofy.services.assets.CompositeImageCache
import com.anmol.echofy.services.assets.DefaultAssetPipeline
import com.anmol.echofy.services.assets.DiskImageCache
import com.anmol.echofy.services.assets.ImageCache
import com.anmol.echofy.services.assets.MemoryImageCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
object AssetsModule {

    @Provides
    @Singleton
    fun provideImageCache(
        @ApplicationContext context: Context,
    ): ImageCache {
        val diskDir = File(context.cacheDir, "sangeet_image_cache")
        return CompositeImageCache(
            memory = MemoryImageCache(maxBytes = 32 * 1024 * 1024),
            disk = DiskImageCache(cacheDir = diskDir, maxBytes = 128L * 1024L * 1024L),
        )
    }

    @Provides
    @Singleton
    fun provideAssetPipeline(
        imageCache: ImageCache,
    ): AssetPipeline {
        val client = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return DefaultAssetPipeline(
            cache = imageCache,
            httpClient = client,
            scope = scope,
        )
    }
}
