package com.anmol.echofy.services.assets

import androidx.compose.ui.graphics.ImageBitmap
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Error taxonomy for asset loading and caching.
 */
sealed class AssetError(
    open val message: String,
    open val cause: Throwable? = null,
) {
    data class InvalidUrl(val url: String?) : AssetError("Invalid or non-HTTP(S) image URL: $url")
    data class Timeout(val url: String, override val cause: Throwable? = null) : AssetError("Image request timed out: $url", cause)
    data class HttpError(val url: String, val code: Int) : AssetError("HTTP $code for image: $url")
    data class NetworkFailure(val url: String, override val cause: Throwable? = null) : AssetError("Network failure for image: $url", cause)
    data class DecodeFailure(val url: String, override val cause: Throwable? = null) : AssetError("Failed to decode image: $url", cause)
    data object Cancelled : AssetError("Image request cancelled")
    data class Unknown(override val message: String, override val cause: Throwable? = null) : AssetError(message, cause)
}

data class ImageCacheKey(
    val url: String,
    val widthPx: Int,
    val heightPx: Int,
) {
    fun toDiskFileName(): String {
        val raw = "$url#${widthPx}x$heightPx"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

interface ImageCache {
    fun getMemory(key: ImageCacheKey): ImageBitmap?
    fun putMemory(key: ImageCacheKey, bitmap: ImageBitmap)
    suspend fun getDisk(key: ImageCacheKey): ByteArray?
    suspend fun putDisk(key: ImageCacheKey, bytes: ByteArray)
    fun clearMemory()
    suspend fun evictDiskLru(targetBytes: Long)
}

/**
 * Thread-safe LRU in-memory cache bounded by approximate pixel byte size.
 */
class MemoryImageCache(
    private val maxBytes: Int = 32 * 1024 * 1024, // 32 MiB default
) {
    private val lock = Any()
    private var currentBytes = 0
    private val map = object : LinkedHashMap<ImageCacheKey, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ImageCacheKey, ImageBitmap>?): Boolean {
            if (currentBytes <= maxBytes || eldest == null) return false
            currentBytes -= estimateBytes(eldest.value)
            return true
        }
    }

    fun get(key: ImageCacheKey): ImageBitmap? = synchronized(lock) { map[key] }

    fun put(key: ImageCacheKey, bitmap: ImageBitmap) {
        val size = estimateBytes(bitmap)
        if (size > maxBytes) return
        synchronized(lock) {
            map.put(key, bitmap)?.let { old -> currentBytes -= estimateBytes(old) }
            currentBytes += size
        }
    }

    fun clear() {
        synchronized(lock) {
            map.clear()
            currentBytes = 0
        }
    }

    private fun estimateBytes(bitmap: ImageBitmap): Int =
        (bitmap.width * bitmap.height * 4).coerceAtLeast(1)
}

/**
 * Size-bounded LRU disk cache for encoded image bytes.
 *
 * // TODO(integrate): Share or coordinate cache directory with Coil 3's DiskCache if desired.
 */
class DiskImageCache(
    private val cacheDir: File,
    private val maxBytes: Long = 128L * 1024L * 1024L, // 128 MiB default
) {
    private val mutex = Mutex()

    suspend fun get(key: ImageCacheKey): ByteArray? = mutex.withLock {
        val file = File(cacheDir, key.toDiskFileName())
        if (!file.exists() || !file.isFile) return@withLock null
        return@withLock runCatching {
            file.setLastModified(System.currentTimeMillis())
            file.readBytes()
        }.getOrNull()
    }

    suspend fun put(key: ImageCacheKey, bytes: ByteArray) = mutex.withLock {
        if (bytes.isEmpty()) return@withLock
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val file = File(cacheDir, key.toDiskFileName())
        runCatching {
            file.writeBytes(bytes)
            evictIfNeededLocked(maxBytes)
        }
    }

    suspend fun evictTo(targetBytes: Long) = mutex.withLock {
        evictIfNeededLocked(targetBytes.coerceAtLeast(0L))
    }

    private fun evictIfNeededLocked(limitBytes: Long) {
        val files = cacheDir.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= limitBytes) return

        val oldestFirst = files.sortedBy { it.lastModified() }
        for (file in oldestFirst) {
            if (total <= limitBytes) break
            val len = file.length()
            if (file.delete()) {
                total -= len
            }
        }
    }
}

class CompositeImageCache(
    private val memory: MemoryImageCache = MemoryImageCache(),
    private val disk: DiskImageCache,
) : ImageCache {
    override fun getMemory(key: ImageCacheKey): ImageBitmap? = memory.get(key)
    override fun putMemory(key: ImageCacheKey, bitmap: ImageBitmap) = memory.put(key, bitmap)
    override suspend fun getDisk(key: ImageCacheKey): ByteArray? = disk.get(key)
    override suspend fun putDisk(key: ImageCacheKey, bytes: ByteArray) {
        disk.put(key, bytes)
    }
    override fun clearMemory() = memory.clear()
    override suspend fun evictDiskLru(targetBytes: Long) = disk.evictTo(targetBytes)
}
