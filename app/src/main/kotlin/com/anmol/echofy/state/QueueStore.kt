package com.anmol.echofy.state

import com.anmol.echofy.services.audio.AudioEngine
import com.anmol.echofy.services.audio.LoadOptions
import com.anmol.echofy.services.audio.QueueState
import com.anmol.echofy.services.audio.RepeatMode
import com.anmol.echofy.services.audio.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Single source of truth for playback queue, shuffle, repeat, and history.
 *
 * // TODO(integrate): Persist queue (track IDs only, never stream URLs) via PersistenceAdapter in Phase 5.
 */
class QueueStore(
    private val engine: AudioEngine,
) {
    private val _state = MutableStateFlow(QueueState())
    val state: StateFlow<QueueState> = _state.asStateFlow()

    fun setQueue(tracks: List<Track>, startIndex: Int = 0, autoplay: Boolean = true) {
        if (tracks.isEmpty()) {
            _state.value = QueueState()
            return
        }
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        _state.update {
            it.copy(
                items = tracks,
                index = safeIdx,
                history = (it.history + tracks[safeIdx].id).takeLast(100),
            )
        }
        engine.load(tracks[safeIdx], LoadOptions(startMs = 0L, autoplay = autoplay))
    }

    fun next(): Track? {
        val current = _state.value
        if (current.items.isEmpty()) return null
        val nextIdx = when {
            current.repeat == RepeatMode.ONE -> current.index
            current.shuffle && current.items.size > 1 -> {
                val candidates = current.items.indices.filter { it != current.index }
                candidates.random()
            }
            current.index + 1 < current.items.size -> current.index + 1
            current.repeat == RepeatMode.ALL -> 0
            else -> return null
        }
        _state.update {
            it.copy(
                index = nextIdx,
                history = (it.history + current.items[nextIdx].id).takeLast(100),
            )
        }
        val nextTrack = current.items[nextIdx]
        engine.load(nextTrack, LoadOptions(startMs = 0L, autoplay = true))
        return nextTrack
    }

    fun previous(): Track? {
        val current = _state.value
        if (current.items.isEmpty()) return null
        val prevIdx = when {
            current.index - 1 >= 0 -> current.index - 1
            current.repeat == RepeatMode.ALL -> current.items.lastIndex
            else -> 0
        }
        _state.update { it.copy(index = prevIdx) }
        val prevTrack = current.items[prevIdx]
        engine.load(prevTrack, LoadOptions(startMs = 0L, autoplay = true))
        return prevTrack
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
    }

    fun cycleRepeat() {
        _state.update {
            val next = when (it.repeat) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeat = next)
        }
    }

    fun playNext(track: Track) {
        _state.update { current ->
            val mutable = current.items.toMutableList()
            val insertAt = (current.index + 1).coerceIn(0, mutable.size)
            mutable.add(insertAt, track)
            current.copy(items = mutable)
        }
    }

    fun removeAt(index: Int) {
        _state.update { current ->
            if (index !in current.items.indices) return@update current
            val mutable = current.items.toMutableList().apply { removeAt(index) }
            val newIndex = when {
                mutable.isEmpty() -> -1
                index < current.index -> current.index - 1
                current.index >= mutable.size -> mutable.lastIndex
                else -> current.index
            }
            current.copy(items = mutable, index = newIndex)
        }
    }
}
