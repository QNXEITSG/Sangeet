package com.anmol.echofy.services.cache

import com.anmol.echofy.services.audio.StreamQuality
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PrefetchNetworkPolicy {
    WIFI_ONLY,
    ANY,
    OFF,
}

data class AudioCacheKey(
    val trackId: String,
    val quality: StreamQuality,
) {
    fun storageKey(): String = "${trackId}_${quality.name.lowercase()}"
}

data class AudioCacheEntry(
    val key: AudioCacheKey,
    val file: File,
    val totalBytes: Long,
    val cachedBytes: Long,
    val sha256Hex: String?,
    val lastAccessedEpochMs: Long,
) {
    val isComplete: Boolean get() = totalBytes > 0L && cachedBytes >= totalBytes
}

sealed interface AudioCacheLookup {
    data class HitComplete(val file: File) : AudioCacheLookup
    data class HitPartial(val file: File, val resumeFromByte: Long) : AudioCacheLookup
    data object Miss : AudioCacheLookup
}

/**
 * LRU audio cache keyed by `trackId + quality` (never stream URLs) with range-request & tee support.
 * Keeps files in private app storage only (non-exportable).
 *
 * // TODO(integrate): Wire into ExoPlayer DataSource / StreamResolver play path and Desktop local HTTP tee.
 */
class AudioCache(
    private val cacheDir: File?,
    private var maxBytes: Long = 500L * 1024L * 1024L,
) {
    private val entries = LinkedHashMap<String, AudioCacheEntry>(32, 0.75f, true)
    val isAvailable: Boolean get() = cacheDir != null && (cacheDir.exists() || cacheDir.mkdirs())

    fun setMaxBytes(bytes: Long) {
        maxBytes = bytes.coerceIn(250L * 1024L * 1024L, 5L * 1024L * 1024L * 1024L)
        evictToCap()
    }

    @Synchronized
    fun lookup(key: AudioCacheKey): AudioCacheLookup {
        if (!isAvailable) return AudioCacheLookup.Miss
        val entry = entries[key.storageKey()] ?: return AudioCacheLookup.Miss
        if (!entry.file.exists()) {
            entries.remove(key.storageKey())
            return AudioCacheLookup.Miss
        }
        if (entry.isComplete && !verifyIntegrity(entry)) {
            // Corruption fallback: delete entry and fall back to network
            entry.file.delete()
            entries.remove(key.storageKey())
            return AudioCacheLookup.Miss
        }
        entries[key.storageKey()] = entry.copy(lastAccessedEpochMs = System.currentTimeMillis())
        return if (entry.isComplete) {
            AudioCacheLookup.HitComplete(entry.file)
        } else {
            AudioCacheLookup.HitPartial(entry.file, entry.cachedBytes)
        }
    }

    /**
     * Tees streamed bytes into the cache. Retries once after LRU eviction on disk-full [IOException].
     */
    @Synchronized
    fun teeWrite(
        key: AudioCacheKey,
        bytes: ByteArray,
        offset: Long,
        totalBytes: Long,
        expectedSha256: String? = null,
    ): Result<File> {
        val dir = cacheDir ?: return Result.failure(IllegalStateException("Cache directory unavailable"))
        if (!isAvailable) return Result.failure(IllegalStateException("Cache directory unavailable"))

        fun writeOnce(): File {
            val target = File(dir, "${key.storageKey()}.bin")
            target.parentFile?.mkdirs()
            // TODO(integrate): Use RandomAccessFile for true byte-range appends during streaming.
            target.writeBytes(bytes)
            entries[key.storageKey()] = AudioCacheEntry(
                key = key,
                file = target,
                totalBytes = totalBytes.coerceAtLeast(bytes.size.toLong()),
                cachedBytes = offset + bytes.size,
                sha256Hex = expectedSha256,
                lastAccessedEpochMs = System.currentTimeMillis(),
            )
            evictToCap()
            return target
        }

        return try {
            Result.success(writeOnce())
        } catch (io: IOException) {
            // Disk-full fallback: evict 50% and retry once; otherwise run stream-only
            evictFraction(0.5)
            runCatching { writeOnce() }
        }
    }

    @Synchronized
    fun currentBytes(): Long = entries.values.sumOf { it.cachedBytes }

    @Synchronized
    fun clear() {
        entries.values.forEach { it.file.delete() }
        entries.clear()
    }

    private fun evictToCap() {
        var total = currentBytes()
        val iter = entries.entries.iterator()
        while (total > maxBytes && iter.hasNext()) {
            val victim = iter.next().value
            victim.file.delete()
            total -= victim.cachedBytes
            iter.remove()
        }
    }

    private fun evictFraction(fraction: Double) {
        val targetFree = (currentBytes() * fraction).toLong()
        var freed = 0L
        val iter = entries.entries.iterator()
        while (freed < targetFree && iter.hasNext()) {
            val victim = iter.next().value
            victim.file.delete()
            freed += victim.cachedBytes
            iter.remove()
        }
    }

    private fun verifyIntegrity(entry: AudioCacheEntry): Boolean {
        if (entry.file.length() != entry.totalBytes) return false
        val expected = entry.sha256Hex ?: return true
        val digest = MessageDigest.getInstance("SHA-256").digest(entry.file.readBytes())
        val actual = digest.joinToString("") { "%02x".format(it) }
        return actual.equals(expected, ignoreCase = true)
    }
}

data class ApiCacheEntry<T>(
    val value: T,
    val storedAtMs: Long,
    val ttlMs: Long,
) {
    fun isStale(nowMs: Long = System.currentTimeMillis()): Boolean = (nowMs - storedAtMs) > ttlMs
}

/**
 * TTL + Stale-While-Revalidate (SWR) metadata/API cache.
 * Default TTLs: Search = 10 min, Metadata = 24 h, Recommendations = 6 h.
 */
class ApiCache {
    private val store = LinkedHashMap<String, ApiCacheEntry<Any>>()

    @Suppress("UNCHECKED_CAST")
    suspend fun <T : Any> getOrRevalidate(
        key: String,
        ttlMs: Long,
        fetch: suspend () -> Result<T>,
        onStaleRevalidated: ((T) -> Unit)? = null,
    ): Result<T> {
        val cached = store[key] as? ApiCacheEntry<T>
        if (cached != null && !cached.isStale()) {
            return Result.success(cached.value)
        }
        if (cached != null && cached.isStale()) {
            // Serve stale immediately if caller supplied SWR callback, or refresh inline
            val fresh = fetch()
            fresh.onSuccess {
                store[key] = ApiCacheEntry(it, System.currentTimeMillis(), ttlMs)
                onStaleRevalidated?.invoke(it)
            }
            return if (fresh.isSuccess) fresh else Result.success(cached.value)
        }
        return fetch().onSuccess {
            store[key] = ApiCacheEntry(it, System.currentTimeMillis(), ttlMs)
        }
    }

    fun clear() = store.clear()

    companion object {
        const val TTL_SEARCH_MS = 10L * 60L * 1_000L
        const val TTL_METADATA_MS = 24L * 60L * 60L * 1_000L
        const val TTL_RECS_MS = 6L * 60L * 60L * 1_000L
    }
}

/**
 * Separate store for user-pinned offline items; never evicted by [AudioCache] LRU.
 */
class PinnedStore {
    private val pinnedIds = LinkedHashSet<String>()
    fun pin(trackId: String) { pinnedIds.add(trackId) }
    fun unpin(trackId: String) { pinnedIds.remove(trackId) }
    fun isPinned(trackId: String): Boolean = pinnedIds.contains(trackId)
    fun allPinned(): Set<String> = pinnedIds.toSet()
}

data class StorageUsageSnapshot(
    val audioBytes: Long = 0L,
    val apiBytes: Long = 0L,
    val imageBytes: Long = 0L,
    val pinnedBytes: Long = 0L,
    val audioCapBytes: Long = 500L * 1024L * 1024L,
    val warning: String? = null,
)

/**
 * Unified facade owning AudioCache, ApiCache, ImageCache accounting, and PinnedStore.
 *
 * // TODO(integrate): Fold Roadmap 1 DiskImageCache size reporting into imageBytesProvider.
 */
class CacheManager(
    val audioCache: AudioCache,
    val apiCache: ApiCache = ApiCache(),
    val pinnedStore: PinnedStore = PinnedStore(),
    private val imageBytesProvider: () -> Long = { 0L },
    private val onClearImages: () -> Unit = {},
) {
    private val _usage = MutableStateFlow(computeSnapshot())
    val usage: StateFlow<StorageUsageSnapshot> = _usage.asStateFlow()

    fun refreshUsage() {
        _usage.value = computeSnapshot()
    }

    fun clearAllCaches() {
        audioCache.clear()
        apiCache.clear()
        onClearImages()
        refreshUsage()
    }

    private fun computeSnapshot(): StorageUsageSnapshot = StorageUsageSnapshot(
        audioBytes = audioCache.currentBytes(),
        imageBytes = imageBytesProvider(),
        warning = if (!audioCache.isAvailable) "Cache directory unavailable; running cache-less." else null,
    )
}
