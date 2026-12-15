package com.anmol.echofy.services.audio.deck

import com.anmol.echofy.services.audio.LoadOptions
import com.anmol.echofy.services.audio.PlaybackError
import com.anmol.echofy.services.audio.StreamQuality
import com.anmol.echofy.services.audio.Track
import com.anmol.echofy.services.audio.planner.PlaybackTransitionPrefs
import com.anmol.echofy.services.audio.planner.TransitionCause
import com.anmol.echofy.services.audio.planner.TransitionKind
import com.anmol.echofy.services.audio.planner.TransitionPlan
import com.anmol.echofy.services.audio.planner.TransitionPlanner
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

sealed interface DeckManagerEvent {
    data class ActiveDeckEvent(val event: DeckEvent) : DeckManagerEvent
    data class PreloadStarted(val track: Track, val deckId: DeckId) : DeckManagerEvent
    data class PreloadReady(val track: Track, val deckId: DeckId) : DeckManagerEvent
    data class PreloadFailed(val track: Track, val error: PlaybackError) : DeckManagerEvent
    data class TransitionExecuted(val plan: TransitionPlan, val fallbackToHardCut: Boolean) : DeckManagerEvent
}

/**
 * Coordinates [deckA] and [deckB]:
 * - Active deck plays; idle deck preloads next queue item at threshold.
 * - Swaps roles on transition and resets old deck.
 * - Falls back to hard cut if preload is late, failed, or OS backgrounding restricts dual decks.
 */
class DeckManager(
    private val deckA: Deck,
    private val deckB: Deck,
    private val planner: TransitionPlanner,
    private val scope: CoroutineScope,
    private val onRequestNextTrack: () -> Track?,
    private var prefs: PlaybackTransitionPrefs = PlaybackTransitionPrefs(),
) {
    private val _events = MutableSharedFlow<DeckManagerEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<DeckManagerEvent> = _events.asSharedFlow()

    var activeDeck: Deck = deckA
        private set
    var idleDeck: Deck = deckB
        private set

    private var preloadedTrackId: String? = null
    private var preloadJob: Job? = null
    private var isTransitioning: Boolean = false
    private var allowIdlePreloadInBackground: Boolean = true

    init {
        scope.launch { deckA.events.collect { handleDeckEvent(deckA, it) } }
        scope.launch { deckB.events.collect { handleDeckEvent(deckB, it) } }
    }

    fun updatePrefs(newPrefs: PlaybackTransitionPrefs) {
        prefs = newPrefs
    }

    suspend fun loadActive(track: Track, opts: LoadOptions, quality: StreamQuality = StreamQuality.AUTO): Result<Unit> {
        cancelTransitionAndPreload()
        return activeDeck.load(track, opts.startMs, opts.autoplay, quality)
    }

    fun playActive() = activeDeck.play()

    fun pauseAll() {
        activeDeck.pause()
        if (isTransitioning) idleDeck.pause()
    }

    fun seekActive(ms: Long) {
        if (isTransitioning) {
            // Section 3 rule: seek during transition cancels transition and drops idle preload
            cancelTransitionAndPreload()
            activeDeck.setGain(1f)
        }
        activeDeck.seek(ms)
    }

    fun setActiveGain(gain: Float) {
        activeDeck.setGain(gain)
    }

    fun onQueueChanged() {
        val next = onRequestNextTrack()
        if (next == null || next.id != preloadedTrackId) {
            invalidateIdlePreload()
        }
    }

    fun onAppBackground(osAllowsDualDecks: Boolean) {
        allowIdlePreloadInBackground = osAllowsDualDecks
        if (!osAllowsDualDecks) {
            invalidateIdlePreload()
        }
    }

    fun onAppForeground() {
        allowIdlePreloadInBackground = true
    }

    fun onAudioFocusLoss() {
        pauseAll()
    }

    /**
     * Evaluates whether [activeDeck] reached the prefetch threshold:
     * min(15_000 ms, 30% of durationMs).
     */
    private fun maybeSchedulePreload(positionMs: Long) {
        if (!prefs.twoDeckEnabled || !allowIdlePreloadInBackground) return
        val current = activeDeck.currentTrack ?: return
        val duration = current.durationMs ?: return
        if (duration <= 0L) return

        val thresholdMs = min(15_000L, (duration * 0.30).toLong())
        val remainingMs = duration - positionMs
        if (remainingMs > thresholdMs) return

        val next = onRequestNextTrack() ?: return
        if (preloadedTrackId == next.id || preloadJob?.isActive == true) return

        preloadedTrackId = next.id
        preloadJob = scope.launch {
            _events.tryEmit(DeckManagerEvent.PreloadStarted(next, idleDeck.id))
            val result = idleDeck.load(next, startMs = 0L, autoplay = false)
            result.onSuccess {
                _events.tryEmit(DeckManagerEvent.PreloadReady(next, idleDeck.id))
            }.onFailure {
                // Late/failed preload must never stall playback: reset idle deck for hard cut fallback
                preloadedTrackId = null
                idleDeck.reset()
            }
        }
    }

    /**
     * Executes transition to [nextTrack] when active track ends or user skips.
     * Falls back to hard cut if idle deck is not READY.
     */
    suspend fun transitionToNext(
        nextTrack: Track,
        cause: TransitionCause,
        isAlbumContinuous: Boolean = false,
    ) {
        val current = activeDeck.currentTrack
        val plan = if (current != null) {
            planner.plan(current, nextTrack, prefs, cause, isAlbumContinuous)
        } else {
            TransitionPlan(TransitionKind.HARD_CUT, startAtMs = 0L, durationMs = 0L)
        }

        val idleReady = idleDeck.currentTrack?.id == nextTrack.id &&
            idleDeck.state.value == DeckState.READY

        if (!prefs.twoDeckEnabled || !idleReady || plan.kind == TransitionKind.HARD_CUT) {
            // Hard-cut fallback: never stall waiting for a preload
            val fallback = prefs.twoDeckEnabled && !idleReady && plan.kind != TransitionKind.HARD_CUT
            swapDecks()
            activeDeck.setGain(1f)
            activeDeck.load(nextTrack, startMs = 0L, autoplay = true)
            _events.tryEmit(DeckManagerEvent.TransitionExecuted(plan.copy(kind = TransitionKind.HARD_CUT), fallback))
            return
        }

        isTransitioning = true
        // TODO(integrate): Module 2 (GaplessScheduler) & Module 3 (CrossfadeMixer) hook into this transition window.
        idleDeck.setGain(1f)
        idleDeck.play()
        swapDecks()
        isTransitioning = false
        _events.tryEmit(DeckManagerEvent.TransitionExecuted(plan, fallbackToHardCut = false))
    }

    private fun swapDecks() {
        val previousActive = activeDeck
        activeDeck = idleDeck
        idleDeck = previousActive
        idleDeck.reset()
        preloadedTrackId = null
    }

    private fun cancelTransitionAndPreload() {
        isTransitioning = false
        invalidateIdlePreload()
    }

    private fun invalidateIdlePreload() {
        preloadJob?.cancel()
        preloadJob = null
        preloadedTrackId = null
        if (idleDeck.state.value != DeckState.EMPTY) {
            idleDeck.reset()
        }
    }

    private fun handleDeckEvent(source: Deck, event: DeckEvent) {
        if (source.id == activeDeck.id) {
            if (event is DeckEvent.Progress) {
                maybeSchedulePreload(event.positionMs)
            }
            _events.tryEmit(DeckManagerEvent.ActiveDeckEvent(event))
        } else if (event is DeckEvent.Error && event.track != null) {
            _events.tryEmit(DeckManagerEvent.PreloadFailed(event.track, event.error))
            preloadedTrackId = null
            idleDeck.reset()
        }
    }

    fun dispose() {
        preloadJob?.cancel()
        deckA.dispose()
        deckB.dispose()
    }
}
