package com.anmol.echofy.features.home

import com.anmol.echofy.services.audio.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class Mix(
    val id: String,
    val title: String,
    val trackCount: Int,
    val coverUrl: String? = null,
    val category: String? = null,
)

enum class HomeFeedStatus {
    LOADING,
    READY,
    ERROR,
    OFFLINE,
}

data class HomeState(
    val mixes: List<Mix> = emptyList(),
    val categories: List<String> = DEFAULT_CATEGORIES,
    val selectedCategory: String? = null,
    val recentlyPlayed: List<Track> = emptyList(),
    val status: HomeFeedStatus = HomeFeedStatus.LOADING,
    val lastUpdatedEpochMs: Long? = null,
    val errorMessage: String? = null,
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf("Classic", "90s", "Modern", "Indie", "Chill", "Workout")
    }
}

/**
 * State holder for the Winter Home screen.
 *
 * // TODO(integrate): Plug in RecommendationService (R2 M8), ApiCache (R2 M6), and local playback history.
 */
class HomeStore {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    suspend fun loadHome(
        mixesAdapter: suspend (category: String?) -> Result<List<Mix>>,
        recentAdapter: suspend () -> List<Track>,
        isOnline: Boolean,
    ) {
        _state.update { it.copy(status = HomeFeedStatus.LOADING, errorMessage = null) }
        val recent = recentAdapter().distinctBy { it.id }.take(20)
        val mixesResult = mixesAdapter(_state.value.selectedCategory)

        mixesResult.onSuccess { mixes ->
            _state.update {
                it.copy(
                    mixes = mixes,
                    recentlyPlayed = recent,
                    status = if (isOnline) HomeFeedStatus.READY else HomeFeedStatus.OFFLINE,
                    lastUpdatedEpochMs = System.currentTimeMillis(),
                )
            }
        }.onFailure { err ->
            _state.update { current ->
                current.copy(
                    recentlyPlayed = recent,
                    status = if (current.mixes.isNotEmpty() || !isOnline) HomeFeedStatus.OFFLINE else HomeFeedStatus.ERROR,
                    errorMessage = err.message ?: "Failed to load mixes",
                )
            }
        }
    }

    fun selectCategory(category: String) {
        _state.update { s ->
            val next = if (s.selectedCategory == category) null else category
            s.copy(selectedCategory = next)
        }
    }

    fun recordTrackStarted(track: Track) {
        _state.update { s ->
            val updated = (listOf(track) + s.recentlyPlayed.filterNot { it.id == track.id }).take(20)
            s.copy(recentlyPlayed = updated)
        }
    }
}
