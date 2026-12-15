package com.anmol.echofy.services.audio.limiter

import kotlin.math.abs
import kotlin.math.pow

/**
 * Post-EQ peak limiter (ceiling -1 dBFS) to prevent clipping when normalization or EQ boosts sum > 0 dBFS.
 * Graph order: deck -> mixer -> normalizer -> EQ -> Limiter.
 *
 * // TODO(integrate): Attach as the final AudioProcessor in ExoPlayer's DefaultAudioSink (Android).
 * // On Windows (JavaFX), MediaPlayer volume is capped <= 1.0 so positive boosts are not applied.
 */
class Limiter(
    ceilingDbfs: Float = -1f,
    private val releaseCoeff: Float = 0.9995f,
) {
    private val ceilingLinear: Float = 10f.pow(ceilingDbfs / 20f)
    private var envelopeGain: Float = 1f

    fun reset() {
        envelopeGain = 1f
    }

    fun processInPlace(samples: FloatArray) {
        for (i in samples.indices) {
            val peak = abs(samples[i])
            val desiredGain = if (peak > ceilingLinear && peak > 1e-7f) {
                ceilingLinear / peak
            } else {
                1f
            }
            envelopeGain = if (desiredGain < envelopeGain) {
                desiredGain // instant attack to prevent overshoot
            } else {
                (envelopeGain * releaseCoeff + desiredGain * (1f - releaseCoeff)).coerceAtMost(1f)
            }
            samples[i] = (samples[i] * envelopeGain).coerceIn(-ceilingLinear, ceilingLinear)
        }
    }
}
