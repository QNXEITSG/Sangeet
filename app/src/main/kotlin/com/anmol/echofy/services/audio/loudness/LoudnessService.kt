package com.anmol.echofy.services.audio.loudness

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

enum class NormalizationTarget(val targetLufs: Float?) {
    OFF(null),
    QUIET(-19f),
    NORMAL(-14f),
    LOUD(-11f),
}

enum class LoudnessSource {
    METADATA,
    MEASURED,
    DEFAULT,
}

data class LoudnessInfo(
    val trackId: String,
    val lufs: Float? = null,
    val gainDb: Float = 0f,
    val source: LoudnessSource = LoudnessSource.DEFAULT,
    val measuredAtEpochMs: Long? = null,
)

interface LoudnessCache {
    suspend fun get(trackId: String): LoudnessInfo?
    suspend fun put(info: LoudnessInfo)
}

/**
 * In-memory [LoudnessCache] placeholder.
 * // TODO(integrate): Back with Room/DataStore PersistenceAdapter (keyed by trackId, never stream URL).
 */
class InMemoryLoudnessCache : LoudnessCache {
    private val map = LinkedHashMap<String, LoudnessInfo>()
    override suspend fun get(trackId: String): LoudnessInfo? = map[trackId]
    override suspend fun put(info: LoudnessInfo) {
        map[info.trackId] = info
    }
}

/**
 * Resolves per-track normalization gain in priority order:
 * 1) Stream/file metadata (e.g. YouTube loudnessDb / ReplayGain)
 * 2) Persisted [LoudnessCache] measurement
 * 3) On-the-fly [LoudnessMeter] estimate
 * 4) Default 0 dB
 */
class LoudnessService(
    private val cache: LoudnessCache,
    private val minGainDb: Float = -12f,
    private val maxGainDb: Float = 6f,
) {
    suspend fun resolve(
        trackId: String,
        target: NormalizationTarget,
        metadataLufs: Float? = null,
    ): LoudnessInfo {
        val targetLufs = target.targetLufs
            ?: return LoudnessInfo(trackId, lufs = null, gainDb = 0f, source = LoudnessSource.DEFAULT)

        val cached = cache.get(trackId)
        if (metadataLufs != null && cached?.lufs != null && abs(metadataLufs - cached.lufs) > 6f) {
            // Contradiction > 6 dB -> trust measurement and log
            // TODO(integrate): Log contradiction via ErrorReporter / diagnostics.
            return cached.copy(gainDb = computeGainDb(cached.lufs, targetLufs))
        }

        if (metadataLufs != null) {
            return LoudnessInfo(
                trackId = trackId,
                lufs = metadataLufs,
                gainDb = computeGainDb(metadataLufs, targetLufs),
                source = LoudnessSource.METADATA,
            )
        }

        if (cached?.lufs != null) {
            return cached.copy(gainDb = computeGainDb(cached.lufs, targetLufs))
        }

        return LoudnessInfo(trackId, lufs = null, gainDb = 0f, source = LoudnessSource.DEFAULT)
    }

    suspend fun recordMeasurement(
        trackId: String,
        measuredLufs: Float,
        target: NormalizationTarget,
    ): LoudnessInfo {
        val targetLufs = target.targetLufs ?: -14f
        val info = LoudnessInfo(
            trackId = trackId,
            lufs = measuredLufs,
            gainDb = computeGainDb(measuredLufs, targetLufs),
            source = LoudnessSource.MEASURED,
            measuredAtEpochMs = System.currentTimeMillis(),
        )
        cache.put(info)
        return info
    }

    fun computeGainDb(trackLufs: Float, targetLufs: Float): Float =
        (targetLufs - trackLufs).coerceIn(minGainDb, maxGainDb)

    companion object {
        fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)
    }
}

/**
 * Approximate K-weighted + gated RMS loudness meter for on-the-fly LUFS estimation.
 * // TODO(integrate): Feed decoded PCM chunks from ExoPlayer AudioProcessor; refine after N seconds.
 */
class LoudnessMeter(
    private val gateThresholdLufs: Float = -70f,
) {
    private var prevSample: Float = 0f
    private var sumSq: Double = 0.0
    private var gatedSamples: Long = 0L

    fun reset() {
        prevSample = 0f
        sumSq = 0.0
        gatedSamples = 0L
    }

    fun processBlock(monoSamples: FloatArray): Float? {
        if (monoSamples.isEmpty()) return null
        // Simple 1st-order high-shelf pre-emphasis approximating K-weighting (+4 dB HF boost)
        var blockSumSq = 0.0
        for (s in monoSamples) {
            val emphasized = s - 0.65f * prevSample
            prevSample = s
            blockSumSq += (emphasized * emphasized).toDouble()
        }
        val blockRms = kotlin.math.sqrt(blockSumSq / monoSamples.size).toFloat().coerceAtLeast(1e-7f)
        val blockLufs = -0.691f + 20f * log10(blockRms)
        if (blockLufs > gateThresholdLufs) {
            sumSq += blockSumSq
            gatedSamples += monoSamples.size
        }
        if (gatedSamples == 0L) return null
        val integratedRms = kotlin.math.sqrt(sumSq / gatedSamples).toFloat().coerceAtLeast(1e-7f)
        return (-0.691f + 20f * log10(integratedRms)).coerceIn(-70f, 0f)
    }
}

/**
 * Pre-EQ gain stage with ~100 ms smooth ramp to prevent clicks at track start.
 */
class NormalizerNode(
    private val sampleRateHz: Int = 48_000,
    private val rampMs: Long = 100L,
) {
    private var currentLinearGain: Float = 1f
    private var targetLinearGain: Float = 1f
    private var rampStep: Float = 0f
    private var remainingRampSamples: Int = 0

    fun setGainDb(gainDb: Float) {
        val clampedDb = gainDb.coerceIn(-12f, 6f)
        targetLinearGain = LoudnessService.dbToLinear(clampedDb)
        val totalSamples = ((rampMs * sampleRateHz) / 1_000L).toInt().coerceAtLeast(1)
        remainingRampSamples = totalSamples
        rampStep = (targetLinearGain - currentLinearGain) / totalSamples
    }

    fun processInPlace(samples: FloatArray) {
        for (i in samples.indices) {
            if (remainingRampSamples > 0) {
                currentLinearGain += rampStep
                remainingRampSamples--
                if (remainingRampSamples == 0) currentLinearGain = targetLinearGain
            }
            samples[i] = samples[i] * currentLinearGain
        }
    }
}
