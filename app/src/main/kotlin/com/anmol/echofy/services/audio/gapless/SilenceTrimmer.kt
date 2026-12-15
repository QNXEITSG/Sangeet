package com.anmol.echofy.services.audio.gapless

import kotlin.math.log10

enum class GaplessTrimPath {
    /** Container/codec metadata (e.g., iTunSMPB, LAME header, Opus PreSkip). */
    METADATA,
    /** Best-effort PCM silence scan (-60 dBFS threshold, max 300 ms). */
    MEASURED_SILENCE,
    /** No trim available; near-gapless via dual-deck preload only. */
    NONE,
}

data class TrimWindow(
    val leadingTrimMs: Long = 0L,
    val trailingTrimMs: Long = 0L,
    val path: GaplessTrimPath = GaplessTrimPath.NONE,
)

data class CodecGaplessMetadata(
    val encoderDelaySamples: Int = 0,
    val encoderPaddingSamples: Int = 0,
    val sampleRateHz: Int = 48_000,
)

/**
 * Resolves leading/trailing silence trim windows using:
 * 1) Codec/container metadata (iTunSMPB / LAME / Opus PreSkip)
 * 2) Best-effort measured digital silence (-60 dBFS, capped at 300 ms)
 * 3) NONE fallback
 */
class SilenceTrimmer(
    private val silenceThresholdDbfs: Float = -60f,
    private val maxMeasuredTrimMs: Long = 300L,
) {

    fun resolveFromMetadata(metadata: CodecGaplessMetadata?): TrimWindow {
        if (metadata == null || metadata.sampleRateHz <= 0) {
            return TrimWindow(path = GaplessTrimPath.NONE)
        }
        val leadMs = (metadata.encoderDelaySamples.coerceAtLeast(0) * 1_000L) / metadata.sampleRateHz
        val trailMs = (metadata.encoderPaddingSamples.coerceAtLeast(0) * 1_000L) / metadata.sampleRateHz
        return if (leadMs > 0L || trailMs > 0L) {
            TrimWindow(leadingTrimMs = leadMs, trailingTrimMs = trailMs, path = GaplessTrimPath.METADATA)
        } else {
            TrimWindow(path = GaplessTrimPath.NONE)
        }
    }

    /**
     * Scans normalized PCM samples (`-1f..1f`) from the start or end of a decoded buffer
     * to estimate leading/trailing silence below [silenceThresholdDbfs], capped at [maxMeasuredTrimMs].
     *
     * // TODO(integrate): Feed initial decoded PCM buffer from ExoPlayer AudioProcessor when metadata is absent.
     */
    fun measureLeadingSilenceMs(
        pcmMonoSamples: FloatArray,
        sampleRateHz: Int,
    ): TrimWindow {
        if (pcmMonoSamples.isEmpty() || sampleRateHz <= 0) {
            return TrimWindow(path = GaplessTrimPath.NONE)
        }
        val maxSamples = ((maxMeasuredTrimMs * sampleRateHz) / 1_000L)
            .toInt()
            .coerceAtMost(pcmMonoSamples.size)

        var silentSamples = 0
        for (i in 0 until maxSamples) {
            val absSample = kotlin.math.abs(pcmMonoSamples[i])
            val dbfs = if (absSample <= 1e-7f) -140f else 20f * log10(absSample)
            if (dbfs <= silenceThresholdDbfs) {
                silentSamples++
            } else {
                break
            }
        }
        val trimMs = (silentSamples * 1_000L) / sampleRateHz
        return if (trimMs > 0L) {
            TrimWindow(leadingTrimMs = trimMs, path = GaplessTrimPath.MEASURED_SILENCE)
        } else {
            TrimWindow(path = GaplessTrimPath.NONE)
        }
    }
}
