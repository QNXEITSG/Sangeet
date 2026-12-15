package com.anmol.echofy.services.assets

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request

enum class AssetPriority { LOW, NORMAL, HIGH }

enum class AssetSource { MEMORY, DISK, NETWORK }

data class AssetRequest(
    val url: String?,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val priority: AssetPriority = AssetPriority.NORMAL,
    val fallbackUrl: String? = null,
)

sealed interface AssetResult {
    data class Success(val bitmap: ImageBitmap, val source: AssetSource) : AssetResult
    data class Failure(val error: AssetError) : AssetResult
}

interface AssetPipeline {
    suspend fun load(request: AssetRequest): AssetResult
    fun prefetch(requests: List<AssetRequest>)
    fun cancel(request: AssetRequest)
    fun onLowMemory()
    suspend fun onCacheQuotaExceeded(targetBytes: Long)
    fun dispose()
}

/**
 * Unified image loading pipeline with URL hygiene, request deduplication,
 * concurrency cap, memory+disk caching, retry/timeout, and low-res 404 fallback.
 *
 * // TODO(integrate): Provide as a Hilt @Singleton in AppModule / NetworkModule using app OkHttpClient.
 */
class DefaultAssetPipeline(
    private val cache: ImageCache,
    private val httpClient: OkHttpClient,
    private val scope: CoroutineScope,
    maxConcurrentLoads: Int = 6,
    private val requestTimeoutMs: Long = 8_000L,
    private val maxRetries: Int = 2,
) : AssetPipeline {

    private val semaphore = Semaphore(permits = maxConcurrentLoads.coerceAtLeast(1))
    private val inFlight = ConcurrentHashMap<ImageCacheKey, Deferred<AssetResult>>()

    override suspend fun load(request: AssetRequest): AssetResult {
        val cleanUrl = sanitizeHttpUrl(request.url)
            ?: return AssetResult.Failure(AssetError.InvalidUrl(request.url))

        val key = ImageCacheKey(cleanUrl, request.widthPx, request.heightPx)

        // 1. Memory cache
        cache.getMemory(key)?.let { cached ->
            return AssetResult.Success(cached, AssetSource.MEMORY)
        }

        // 2. Deduplicate in-flight requests
        val deferred = inFlight.computeIfAbsent(key) {
            scope.async(Dispatchers.IO) {
                try {
                    fetchAndDecode(key, cleanUrl, request)
                } finally {
                    inFlight.remove(key)
                }
            }
        }

        return try {
            deferred.await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AssetResult.Failure(AssetError.Unknown(t.message ?: "Unexpected asset error", t))
        }
    }

    override fun prefetch(requests: List<AssetRequest>) {
        requests.forEach { req ->
            val cleanUrl = sanitizeHttpUrl(req.url) ?: return@forEach
            val key = ImageCacheKey(cleanUrl, req.widthPx, req.heightPx)
            if (cache.getMemory(key) != null || inFlight.containsKey(key)) return@forEach
            inFlight.computeIfAbsent(key) {
                scope.async(Dispatchers.IO) {
                    try {
                        fetchAndDecode(key, cleanUrl, req.copy(priority = AssetPriority.LOW))
                    } finally {
                        inFlight.remove(key)
                    }
                }
            }
        }
    }

    override fun cancel(request: AssetRequest) {
        val cleanUrl = sanitizeHttpUrl(request.url) ?: return
        val key = ImageCacheKey(cleanUrl, request.widthPx, request.heightPx)
        inFlight.remove(key)?.cancel()
    }

    override fun onLowMemory() {
        cache.clearMemory()
    }

    override suspend fun onCacheQuotaExceeded(targetBytes: Long) {
        cache.evictDiskLru(targetBytes)
    }

    override fun dispose() {
        inFlight.values.forEach { it.cancel() }
        inFlight.clear()
        cache.clearMemory()
    }

    private suspend fun fetchAndDecode(
        key: ImageCacheKey,
        cleanUrl: String,
        request: AssetRequest,
    ): AssetResult = withContext(Dispatchers.IO) {
        // Disk cache check
        cache.getDisk(key)?.let { bytes ->
            decodeBitmap(cleanUrl, bytes)?.let { bmp ->
                cache.putMemory(key, bmp)
                return@withContext AssetResult.Success(bmp, AssetSource.DISK)
            }
        }

        // Network fetch with concurrency cap + retries
        semaphore.withPermit {
            val candidates = buildCandidateUrls(cleanUrl, request.fallbackUrl)
            var lastError: AssetError = AssetError.Unknown("No candidates")

            for (candidate in candidates) {
                val attemptResult = fetchWithRetries(candidate)
                when (attemptResult) {
                    is FetchOutcome.Bytes -> {
                        val bmp = decodeBitmap(candidate, attemptResult.data)
                        if (bmp != null) {
                            cache.putDisk(key, attemptResult.data)
                            cache.putMemory(key, bmp)
                            return@withContext AssetResult.Success(bmp, AssetSource.NETWORK)
                        } else {
                            lastError = AssetError.DecodeFailure(candidate)
                        }
                    }
                    is FetchOutcome.Error -> {
                        lastError = attemptResult.error
                        // Try lower-res/fallback URL only on 404 or decode failure
                        if (lastError !is AssetError.HttpError || lastError.code != 404) {
                            break
                        }
                    }
                }
            }
            AssetResult.Failure(lastError)
        }
    }

    private sealed interface FetchOutcome {
        data class Bytes(val data: ByteArray) : FetchOutcome
        data class Error(val error: AssetError) : FetchOutcome
    }

    private suspend fun fetchWithRetries(url: String): FetchOutcome {
        var attempt = 0
        var lastError: AssetError = AssetError.Unknown("Unattempted")
        while (attempt <= maxRetries) {
            try {
                val bytes = withTimeout(requestTimeoutMs) {
                    val req = Request.Builder().url(url).get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            return@withTimeout FetchOutcome.Error(AssetError.HttpError(url, resp.code))
                        }
                        val body = resp.body?.bytes()
                            ?: return@withTimeout FetchOutcome.Error(AssetError.DecodeFailure(url))
                        FetchOutcome.Bytes(body)
                    }
                }
                if (bytes is FetchOutcome.Bytes) return bytes
                lastError = (bytes as FetchOutcome.Error).error
                if (lastError is AssetError.HttpError && lastError.code in 400..499) {
                    return FetchOutcome.Error(lastError) // Do not retry 4xx
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ste: SocketTimeoutException) {
                lastError = AssetError.Timeout(url, ste)
            } catch (ioe: IOException) {
                lastError = AssetError.NetworkFailure(url, ioe)
            } catch (t: Throwable) {
                lastError = AssetError.Unknown(t.message ?: "Fetch failed", t)
            }

            attempt++
            if (attempt <= maxRetries) {
                delay(250L * (1 shl (attempt - 1)))
            }
        }
        return FetchOutcome.Error(lastError)
    }

    private fun decodeBitmap(url: String, bytes: ByteArray): ImageBitmap? =
        runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()

    private fun sanitizeHttpUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed
        } else {
            null
        }
    }

    private fun buildCandidateUrls(primary: String, explicitFallback: String?): List<String> =
        buildList {
            add(primary)
            sanitizeHttpUrl(explicitFallback)?.let { if (it != primary) add(it) }
            val downscaled = when {
                primary.contains("/maxresdefault.") -> primary.replace("/maxresdefault.", "/hqdefault.")
                primary.contains("/sddefault.") -> primary.replace("/sddefault.", "/hqdefault.")
                primary.contains("=w1200-h1200") -> primary.replace("=w1200-h1200", "=w544-h544")
                else -> null
            }
            if (downscaled != null && downscaled !in this) {
                add(downscaled)
            }
        }
}
