package com.anmol.echofy.services.diagnostics

import com.anmol.echofy.services.ai.IntentParseTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class FeatureFlags(
    val twoDeck: Boolean = false,
    val gapless: Boolean = true,
    val crossfade: Boolean = false,
    val normalization: Boolean = false,
    val equalizer: Boolean = false,
    val localCache: Boolean = false,
    val dynamicTheme: Boolean = true,
    val smartRecommendations: Boolean = true,
    val aiSearch: Boolean = false,
    val voiceCommands: Boolean = false,
    val safeModeActive: Boolean = false,
) {
    companion object {
        val SAFE_MODE = FeatureFlags(
            twoDeck = false,
            gapless = false,
            crossfade = false,
            normalization = false,
            equalizer = false,
            localCache = false,
            dynamicTheme = false,
            smartRecommendations = false,
            aiSearch = false,
            voiceCommands = false,
            safeModeActive = true,
        )
    }
}

/**
 * Manages R2 feature flags with local overrides, optional remote defaults, and crash-loop Safe Mode.
 * If startup crashes twice consecutively (`consecutiveStartupCrashes >= 2`), all R2 features are disabled.
 *
 * // TODO(integrate): Persist crash counter and local overrides in DataStore / DesktopStore.
 */
class FeatureFlagStore(
    private var consecutiveStartupCrashes: Int = 0,
) {
    private val _flags = MutableStateFlow(resolveInitial())
    val flags: StateFlow<FeatureFlags> = _flags.asStateFlow()

    private fun resolveInitial(): FeatureFlags =
        if (consecutiveStartupCrashes >= 2) FeatureFlags.SAFE_MODE else FeatureFlags()

    fun markStartupComplete() {
        consecutiveStartupCrashes = 0
    }

    fun recordStartupCrash(): FeatureFlags {
        consecutiveStartupCrashes++
        val next = resolveInitial()
        _flags.value = next
        return next
    }

    fun overrideFlags(transform: (FeatureFlags) -> FeatureFlags) {
        if (_flags.value.safeModeActive) return
        _flags.update(transform)
    }

    fun exitSafeMode() {
        consecutiveStartupCrashes = 0
        _flags.value = FeatureFlags()
    }
}

data class DiagnosticsSnapshot(
    val transitionGapMsSamples: List<Long> = emptyList(),
    val preloadAttempts: Int = 0,
    val preloadHits: Int = 0,
    val cacheLookups: Int = 0,
    val cacheHits: Int = 0,
    val recTracksPlayed: Int = 0,
    val recTracksSkippedEarly: Int = 0,
    val sttLatenciesMs: List<Long> = emptyList(),
    val intentTierCounts: Map<IntentParseTier, Int> = emptyMap(),
) {
    val preloadHitRate: Float
        get() = if (preloadAttempts == 0) 0f else preloadHits.toFloat() / preloadAttempts
    val cacheHitRate: Float
        get() = if (cacheLookups == 0) 0f else cacheHits.toFloat() / cacheLookups
    val recSkipRate: Float
        get() = if (recTracksPlayed == 0) 0f else recTracksSkippedEarly.toFloat() / recTracksPlayed
}

/**
 * Local-only R2 diagnostics collector (exportable for debugging; no remote logging without opt-in).
 */
class DiagnosticsCollector {
    private val _snapshot = MutableStateFlow(DiagnosticsSnapshot())
    val snapshot: StateFlow<DiagnosticsSnapshot> = _snapshot.asStateFlow()

    fun recordTransitionGap(gapMs: Long) {
        _snapshot.update { it.copy(transitionGapMsSamples = (it.transitionGapMsSamples + gapMs).takeLast(50)) }
    }

    fun recordPreload(hit: Boolean) {
        _snapshot.update {
            it.copy(
                preloadAttempts = it.preloadAttempts + 1,
                preloadHits = it.preloadHits + if (hit) 1 else 0,
            )
        }
    }

    fun recordCacheLookup(hit: Boolean) {
        _snapshot.update {
            it.copy(
                cacheLookups = it.cacheLookups + 1,
                cacheHits = it.cacheHits + if (hit) 1 else 0,
            )
        }
    }

    fun recordRecommendationOutcome(skippedEarly: Boolean) {
        _snapshot.update {
            it.copy(
                recTracksPlayed = it.recTracksPlayed + 1,
                recTracksSkippedEarly = it.recTracksSkippedEarly + if (skippedEarly) 1 else 0,
            )
        }
    }

    fun recordVoiceIntent(sttLatencyMs: Long?, tier: IntentParseTier) {
        _snapshot.update { s ->
            val updatedTiers = s.intentTierCounts.toMutableMap()
            updatedTiers[tier] = (updatedTiers[tier] ?: 0) + 1
            s.copy(
                sttLatenciesMs = if (sttLatencyMs != null) (s.sttLatenciesMs + sttLatencyMs).takeLast(50) else s.sttLatenciesMs,
                intentTierCounts = updatedTiers,
            )
        }
    }

    fun exportSummaryText(): String {
        val s = _snapshot.value
        val avgGap = if (s.transitionGapMsSamples.isEmpty()) 0.0 else s.transitionGapMsSamples.average()
        return buildString {
            appendLine("=== Sangeet R2 Local Diagnostics ===")
            appendLine("Avg transition gap: ${"%.1f".format(avgGap)} ms (${s.transitionGapMsSamples.size} samples)")
            appendLine("Preload hit rate: ${"%.1f".format(s.preloadHitRate * 100)}% (${s.preloadHits}/${s.preloadAttempts})")
            appendLine("Cache hit rate: ${"%.1f".format(s.cacheHitRate * 100)}% (${s.cacheHits}/${s.cacheLookups})")
            appendLine("Rec early-skip rate: ${"%.1f".format(s.recSkipRate * 100)}% (${s.recTracksSkippedEarly}/${s.recTracksPlayed})")
            appendLine("Intent tiers: ${s.intentTierCounts}")
        }
    }
}
