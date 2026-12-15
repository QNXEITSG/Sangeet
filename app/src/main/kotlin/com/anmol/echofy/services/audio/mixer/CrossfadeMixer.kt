package com.anmol.echofy.services.audio.mixer

import com.anmol.echofy.services.audio.deck.Deck
import com.anmol.echofy.services.audio.gapless.AudioClock
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CrossfadeCurve {
    EQUAL_POWER,
    LINEAR,
}

data class CrossfadeSettings(
    val enabled: Boolean = false,
    val durationMs: Long = 5_000L, // clamped 0..12_000
    val curve: CrossfadeCurve = CrossfadeCurve.EQUAL_POWER,
    val fadeOnManualSkip: Boolean = true,
)

data class CrossfadeGains(
    val outgoing: Float,
    val incoming: Float,
)

object CrossfadeCurves {
    /**
     * Computes normalized [0f..1f] crossfade gains for progress [t] in `0f..1f`.
     */
    fun compute(t: Float, curve: CrossfadeCurve): CrossfadeGains {
        val clamped = t.coerceIn(0f, 1f)
        return when (curve) {
            CrossfadeCurve.EQUAL_POWER -> {
                val angle = clamped * (PI / 2.0)
                CrossfadeGains(
                    outgoing = cos(angle).toFloat().coerceIn(0f, 1f),
                    incoming = sin(angle).toFloat().coerceIn(0f, 1f),
                )
            }
            CrossfadeCurve.LINEAR -> CrossfadeGains(
                outgoing = (1f - clamped).coerceIn(0f, 1f),
                incoming = clamped,
            )
        }
    }
}

sealed interface CrossfadeState {
    data object Idle : CrossfadeState
    data class Active(
        val startNano: Long,
        val durationMs: Long,
        val curve: CrossfadeCurve,
        val outgoingNormGain: Float,
        val incomingNormGain: Float,
        val isDipFallback: Boolean = false,
    ) : CrossfadeState
}

/**
 * Drives dual-deck gain ramps on the [AudioClock] (never coarse wall-clock timers).
 * Applies per-deck normalizer gain BEFORE mixing (Section 3 rule).
 * Supports degrade-to-dip fallback when dual simultaneous players are unavailable.
 *
 * // TODO(integrate): Hook step(audioClock) into DeckManager's audio-clock tick during transitions,
 * // and expose dip-mode label in Settings -> Playback when dualDecksSupported == false.
 */
class CrossfadeMixer(
    private val dualDecksSupported: Boolean = true,
) {
    private val _state = MutableStateFlow<CrossfadeState>(CrossfadeState.Idle)
    val state: StateFlow<CrossfadeState> = _state.asStateFlow()

    fun startCrossfade(
        outgoingDeck: Deck,
        incomingDeck: Deck,
        durationMs: Long,
        curve: CrossfadeCurve,
        outgoingNormGain: Float = 1f,
        incomingNormGain: Float = 1f,
        audioClock: AudioClock,
    ) {
        val clampedDuration = durationMs.coerceIn(0L, 12_000L)
        if (clampedDuration == 0L) {
            outgoingDeck.setGain(0f)
            incomingDeck.setGain(incomingNormGain.coerceIn(0f, 1f))
            _state.value = CrossfadeState.Idle
            return
        }

        if (!dualDecksSupported) {
            // Degrade-to-dip fallback: fade out active deck, then switch & fade in
            _state.value = CrossfadeState.Active(
                startNano = audioClock.nanoTime(),
                durationMs = clampedDuration.coerceAtMost(1_500L),
                curve = curve,
                outgoingNormGain = outgoingNormGain,
                incomingNormGain = incomingNormGain,
                isDipFallback = true,
            )
            return
        }

        incomingDeck.setGain(0f)
        incomingDeck.play()
        _state.value = CrossfadeState.Active(
            startNano = audioClock.nanoTime(),
            durationMs = clampedDuration,
            curve = curve,
            outgoingNormGain = outgoingNormGain,
            incomingNormGain = incomingNormGain,
            isDipFallback = false,
        )
    }

    /**
     * Advances the active ramp using [audioClock]. Returns `true` when the transition is complete.
     */
    fun step(
        outgoingDeck: Deck,
        incomingDeck: Deck,
        audioClock: AudioClock,
    ): Boolean {
        val active = _state.value as? CrossfadeState.Active ?: return true
        val elapsedMs = ((audioClock.nanoTime() - active.startNano) / 1_000_000L).coerceAtLeast(0L)
        val t = (elapsedMs.toFloat() / active.durationMs.toFloat()).coerceIn(0f, 1f)

        if (active.isDipFallback) {
            if (t < 0.5f) {
                val outGain = (1f - (t * 2f)).coerceIn(0f, 1f) * active.outgoingNormGain
                outgoingDeck.setGain(outGain)
            } else {
                outgoingDeck.pause()
                outgoingDeck.setGain(0f)
                val inGain = (((t - 0.5f) * 2f)).coerceIn(0f, 1f) * active.incomingNormGain
                incomingDeck.setGain(inGain)
                incomingDeck.play()
            }
        } else {
            val gains = CrossfadeCurves.compute(t, active.curve)
            outgoingDeck.setGain((gains.outgoing * active.outgoingNormGain).coerceIn(0f, 1f))
            incomingDeck.setGain((gains.incoming * active.incomingNormGain).coerceIn(0f, 1f))
        }

        if (t >= 1f) {
            outgoingDeck.setGain(0f)
            incomingDeck.setGain(active.incomingNormGain.coerceIn(0f, 1f))
            _state.value = CrossfadeState.Idle
            return true
        }
        return false
    }

    /**
     * Cancels an active crossfade on seek or manual interruption, snapping [activeDeck] to full normalizer gain
     * and silencing [idleDeck] so exactly one deck remains audible.
     */
    fun cancelAndSnap(
        activeDeck: Deck,
        idleDeck: Deck,
        activeNormGain: Float = 1f,
    ) {
        _state.value = CrossfadeState.Idle
        idleDeck.pause()
        idleDeck.setGain(0f)
        idleDeck.reset()
        activeDeck.setGain(activeNormGain.coerceIn(0f, 1f))
    }
}
