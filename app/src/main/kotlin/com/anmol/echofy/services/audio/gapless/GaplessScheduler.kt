package com.anmol.echofy.services.audio.gapless

import com.anmol.echofy.services.audio.Track
import com.anmol.echofy.services.audio.deck.Deck
import com.anmol.echofy.services.audio.deck.DeckState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Audio-clock abstraction so boundary detection does not rely on coarse wall-clock timers.
 * On Android: backed by AudioTrack/ExoPlayer playback position & sample timestamp.
 * On Desktop: backed by JavaFX MediaPlayer currentTime.
 */
interface AudioClock {
    fun currentPositionMs(): Long
    fun nanoTime(): Long
}

data class GaplessTransitionTelemetry(
    val fromTrackId: String,
    val toTrackId: String,
    val measuredGapMs: Long,
    val trimPath: GaplessTrimPath,
    val missed: Boolean,
    val reason: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

sealed interface GaplessBoundaryDecision {
    data object NotYet : GaplessBoundaryDecision
    data class TriggerSwitch(val startOffsetMs: Long, val trimWindow: TrimWindow) : GaplessBoundaryDecision
    data class FallbackHardCut(val reason: String) : GaplessBoundaryDecision
}

/**
 * Schedules and executes gapless handoff between [activeDeck] and [idleDeck]
 * using the audio clock at `effectiveEndMs - lookaheadMs`.
 *
 * // TODO(integrate): Invoke onAudioClockTick() from AudioEngine's high-frequency audio-clock loop
 * // during the final 500 ms of a track, and call recordTransitionResult() when DeckB emits Playing.
 */
class GaplessScheduler(
    private val silenceTrimmer: SilenceTrimmer = SilenceTrimmer(),
    private val lookaheadMs: Long = 35L,
) {
    private val _lastTelemetry = MutableStateFlow<GaplessTransitionTelemetry?>(null)
    val lastTelemetry: StateFlow<GaplessTransitionTelemetry?> = _lastTelemetry.asStateFlow()

    private val _missedCount = MutableStateFlow(0)
    val missedCount: StateFlow<Int> = _missedCount.asStateFlow()

    private var switchTriggeredForTrackId: String? = null
    private var boundaryTriggeredNano: Long? = null

    fun resetForTrack() {
        switchTriggeredForTrackId = null
        boundaryTriggeredNano = null
    }

    /**
     * Evaluates boundary condition using [audioClock].
     * - If `durationMs` is unknown (<= 0), returns [GaplessBoundaryDecision.NotYet] and relies on EOS fallback.
     * - If at boundary and [idleDeck] is not READY, returns [GaplessBoundaryDecision.FallbackHardCut] (`GAPLESS_MISSED`).
     */
    fun evaluateBoundary(
        activeTrack: Track,
        activeTrim: TrimWindow,
        nextTrack: Track?,
        nextMetadata: CodecGaplessMetadata?,
        idleDeck: Deck,
        audioClock: AudioClock,
    ): GaplessBoundaryDecision {
        if (nextTrack == null) return GaplessBoundaryDecision.NotYet
        if (switchTriggeredForTrackId == activeTrack.id) return GaplessBoundaryDecision.NotYet

        val rawDurationMs = activeTrack.durationMs ?: 0L
        if (rawDurationMs <= 0L) {
            // Duration unknown -> let EOS event trigger transition
            return GaplessBoundaryDecision.NotYet
        }

        val effectiveEndMs = (rawDurationMs - activeTrim.trailingTrimMs).coerceAtLeast(0L)
        val triggerAtMs = (effectiveEndMs - lookaheadMs).coerceAtLeast(0L)
        val posMs = audioClock.currentPositionMs()

        if (posMs < triggerAtMs) {
            return GaplessBoundaryDecision.NotYet
        }

        switchTriggeredForTrackId = activeTrack.id
        boundaryTriggeredNano = audioClock.nanoTime()

        val idleReady = idleDeck.currentTrack?.id == nextTrack.id &&
            idleDeck.state.value == DeckState.READY

        if (!idleReady) {
            val reason = "GAPLESS_MISSED: idleDeck state=${idleDeck.state.value}, track=${idleDeck.currentTrack?.id}"
            _missedCount.value += 1
            _lastTelemetry.value = GaplessTransitionTelemetry(
                fromTrackId = activeTrack.id,
                toTrackId = nextTrack.id,
                measuredGapMs = -1L,
                trimPath = GaplessTrimPath.NONE,
                missed = true,
                reason = reason,
            )
            return GaplessBoundaryDecision.FallbackHardCut(reason)
        }

        val nextTrim = silenceTrimmer.resolveFromMetadata(nextMetadata)
        return GaplessBoundaryDecision.TriggerSwitch(
            startOffsetMs = nextTrim.leadingTrimMs,
            trimWindow = nextTrim,
        )
    }

    /**
     * Called when the incoming deck emits first audible frame / `PLAYING` state.
     */
    fun recordFirstAudio(
        fromTrackId: String,
        toTrackId: String,
        trimPath: GaplessTrimPath,
        clock: AudioClock,
    ) {
        val startNano = boundaryTriggeredNano ?: return
        val gapMs = ((clock.nanoTime() - startNano) / 1_000_000L).coerceAtLeast(0L)
        boundaryTriggeredNano = null
        _lastTelemetry.value = GaplessTransitionTelemetry(
            fromTrackId = fromTrackId,
            toTrackId = toTrackId,
            measuredGapMs = gapMs,
            trimPath = trimPath,
            missed = false,
        )
    }
}
