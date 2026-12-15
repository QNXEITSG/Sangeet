package com.anmol.echofy.services.audio.planner

import com.anmol.echofy.services.audio.Track

enum class TransitionKind {
    GAPLESS,
    CROSSFADE,
    HARD_CUT,
}

enum class TransitionCause {
    AUTO,
    MANUAL_SKIP,
    SEEK,
}

data class TransitionPlan(
    val kind: TransitionKind,
    val startAtMs: Long,
    val durationMs: Long,
)

data class PlaybackTransitionPrefs(
    val twoDeckEnabled: Boolean = false,
    val gaplessEnabled: Boolean = true,
    val crossfadeEnabled: Boolean = false,
    val crossfadeDurationMs: Long = 5_000L,
    val fadeOnManualSkip: Boolean = true,
    val manualSkipFadeMs: Long = 250L,
    val jamSyncGraceActive: Boolean = false,
)

interface TransitionPlanner {
    fun plan(
        current: Track,
        next: Track?,
        prefs: PlaybackTransitionPrefs,
        cause: TransitionCause,
        isAlbumContinuous: Boolean = false,
    ): TransitionPlan
}

/**
 * Pure planner enforcing Roadmap 2 Section 3 interaction rules:
 * - Feature flag off or no next track -> HARD_CUT
 * - Seek -> HARD_CUT (cancels any active transition)
 * - Manual skip -> short fade (200-400 ms) if enabled, never full crossfade
 * - Album-continuous -> GAPLESS wins over CROSSFADE
 * - Crossfade skipped if current track < 2 * crossfadeDuration or Jam sync grace active
 */
class DefaultTransitionPlanner : TransitionPlanner {

    override fun plan(
        current: Track,
        next: Track?,
        prefs: PlaybackTransitionPrefs,
        cause: TransitionCause,
        isAlbumContinuous: Boolean,
    ): TransitionPlan {
        val currentDuration = current.durationMs ?: 0L
        if (!prefs.twoDeckEnabled || next == null) {
            return TransitionPlan(TransitionKind.HARD_CUT, startAtMs = currentDuration, durationMs = 0L)
        }

        if (cause == TransitionCause.SEEK) {
            return TransitionPlan(TransitionKind.HARD_CUT, startAtMs = 0L, durationMs = 0L)
        }

        if (cause == TransitionCause.MANUAL_SKIP) {
            val fadeMs = if (prefs.fadeOnManualSkip) prefs.manualSkipFadeMs.coerceIn(200L, 400L) else 0L
            return TransitionPlan(
                kind = if (fadeMs > 0L) TransitionKind.CROSSFADE else TransitionKind.HARD_CUT,
                startAtMs = 0L,
                durationMs = fadeMs,
            )
        }

        // AUTO transition at track end: Gapless wins for album-continuous pairs
        if (prefs.gaplessEnabled && isAlbumContinuous) {
            return TransitionPlan(
                kind = TransitionKind.GAPLESS,
                startAtMs = currentDuration,
                durationMs = 0L,
            )
        }

        val crossfadeMs = prefs.crossfadeDurationMs.coerceIn(0L, 12_000L)
        val canCrossfade = prefs.crossfadeEnabled &&
            !prefs.jamSyncGraceActive &&
            crossfadeMs > 0L &&
            currentDuration >= 2L * crossfadeMs

        if (canCrossfade) {
            return TransitionPlan(
                kind = TransitionKind.CROSSFADE,
                startAtMs = (currentDuration - crossfadeMs).coerceAtLeast(0L),
                durationMs = crossfadeMs,
            )
        }

        if (prefs.gaplessEnabled) {
            return TransitionPlan(
                kind = TransitionKind.GAPLESS,
                startAtMs = currentDuration,
                durationMs = 0L,
            )
        }

        return TransitionPlan(
            kind = TransitionKind.HARD_CUT,
            startAtMs = currentDuration,
            durationMs = 0L,
        )
    }
}
