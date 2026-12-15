package com.anmol.echofy.services.audio.eq

import kotlin.math.max
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

val EQ_BAND_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)

data class EqPreset(
    val id: String,
    val name: String,
    val bandGainsDb: List<Float>, // 10 bands, -12f..+12f
    val preampDb: Float = 0f,
    val bassBoost: Float = 0f,   // 0f..1f
    val virtualizer: Float = 0f, // 0f..1f
    val isBuiltIn: Boolean = false,
) {
    init {
        require(bandGainsDb.size == 10) { "EQ preset must have exactly 10 bands" }
    }

    companion object {
        val FLAT = EqPreset("flat", "Flat", List(10) { 0f }, isBuiltIn = true)

        val BUILT_INS: List<EqPreset> = listOf(
            FLAT,
            EqPreset("bass_boost", "Bass Boost", listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f), isBuiltIn = true),
            EqPreset("treble_boost", "Treble Boost", listOf(0f, 0f, 0f, 0f, 0f, 1f, 2f, 4f, 5f, 6f), isBuiltIn = true),
            EqPreset("vocal", "Vocal", listOf(-2f, -1f, 0f, 2f, 4f, 4f, 3f, 1f, 0f, -1f), isBuiltIn = true),
            EqPreset("rock", "Rock", listOf(4f, 3f, 1f, -1f, -1f, 1f, 3f, 4f, 4f, 3f), isBuiltIn = true),
            EqPreset("pop", "Pop", listOf(-1f, 1f, 3f, 3f, 1f, -1f, -1f, 1f, 2f, 2f), isBuiltIn = true),
            EqPreset("electronic", "Electronic", listOf(5f, 4f, 1f, 0f, -2f, 1f, 0f, 2f, 4f, 5f), isBuiltIn = true),
            EqPreset("acoustic", "Acoustic", listOf(3f, 2f, 1f, 0f, 1f, 1f, 2f, 3f, 2f, 1f), isBuiltIn = true),
            EqPreset("classical", "Classical", listOf(3f, 2f, 1f, 0f, 0f, 0f, -1f, 1f, 2f, 3f), isBuiltIn = true),
            EqPreset("late_night", "Late Night", listOf(-3f, -1f, 1f, 2f, 2f, 2f, 1f, 0f, -2f, -3f), isBuiltIn = true),
        )
    }
}

/**
 * Computes automatic preamp attenuation (<= 0 dB) to prevent clipping when positive band gains sum high.
 */
fun computeAutoPreampDb(bandGainsDb: List<Float>, headroomDb: Float = 1f): Float {
    val maxPositive = bandGainsDb.maxOrNull()?.coerceAtLeast(0f) ?: 0f
    val positiveSum = bandGainsDb.filter { it > 0f }.sum()
    val estimatedPeakBoost = max(maxPositive, positiveSum * 0.35f)
    return if (estimatedPeakBoost > headroomDb) {
        -(estimatedPeakBoost - headroomDb).coerceIn(0f, 12f)
    } else {
        0f
    }
}

interface EqChain {
    val isSupported: Boolean
    val supportsVirtualizer: Boolean
    fun apply(
        enabled: Boolean,
        bypass: Boolean,
        bandGainsDb: List<Float>,
        effectivePreampDb: Float,
        bassBoost: Float,
        virtualizer: Float,
    ): Result<Unit>
    fun release()
}

/**
 * Platform-agnostic EQ chain placeholder.
 * // TODO(integrate): Implement AndroidAudioEffectEqChain (DynamicsProcessing API 28+ / Equalizer API 26-27)
 * // and JavaFxEqChain (MediaPlayer.audioEqualizer) for Desktop.
 */
class NoOpEqChain(
    override val isSupported: Boolean = false,
    override val supportsVirtualizer: Boolean = false,
) : EqChain {
    override fun apply(
        enabled: Boolean,
        bypass: Boolean,
        bandGainsDb: List<Float>,
        effectivePreampDb: Float,
        bassBoost: Float,
        virtualizer: Float,
    ): Result<Unit> = Result.success(Unit)

    override fun release() = Unit
}

class EqPresetStore {
    private val _presets = MutableStateFlow(EqPreset.BUILT_INS)
    val presets: StateFlow<List<EqPreset>> = _presets.asStateFlow()

    fun saveUserPreset(preset: EqPreset) {
        val sanitized = preset.copy(
            bandGainsDb = preset.bandGainsDb.map { it.coerceIn(-12f, 12f) },
            isBuiltIn = false,
        )
        _presets.update { list -> list.filterNot { it.id == sanitized.id } + sanitized }
    }

    fun renameUserPreset(id: String, newName: String) {
        _presets.update { list ->
            list.map { if (it.id == id && !it.isBuiltIn) it.copy(name = newName) else it }
        }
    }

    fun deleteUserPreset(id: String) {
        _presets.update { list -> list.filterNot { it.id == id && !it.isBuiltIn } }
    }

    fun findOrFlat(id: String?): EqPreset =
        _presets.value.firstOrNull { it.id == id } ?: EqPreset.FLAT
}

enum class AudioOutputType {
    SPEAKER,
    WIRED_HEADSET,
    BLUETOOTH,
    OTHER,
}

data class OutputDeviceProfileKey(
    val type: AudioOutputType,
    val deviceName: String,
)

class OutputProfileManager {
    private val deviceToPresetId = LinkedHashMap<OutputDeviceProfileKey, String>()

    fun setProfile(device: OutputDeviceProfileKey, presetId: String) {
        deviceToPresetId[device] = presetId
    }

    fun getPresetIdForDevice(device: OutputDeviceProfileKey): String? = deviceToPresetId[device]
}

data class EqUiState(
    val enabled: Boolean = false,
    val bypass: Boolean = false,
    val supported: Boolean = true,
    val supportsVirtualizer: Boolean = true,
    val notice: String? = null,
    val activePresetId: String = EqPreset.FLAT.id,
    val bandGainsDb: List<Float> = EqPreset.FLAT.bandGainsDb,
    val manualPreampDb: Float = 0f,
    val autoPreampEnabled: Boolean = true,
    val appliedAutoPreampDb: Float = 0f,
    val bassBoost: Float = 0f,
    val virtualizer: Float = 0f,
    val activeOutput: OutputDeviceProfileKey = OutputDeviceProfileKey(AudioOutputType.SPEAKER, "Speaker"),
)

/**
 * Owns EQ state, auto-preamp calculation, preset switching, and per-output profile switching.
 *
 * // TODO(integrate): Persist under versioned PersistenceAdapter schema and wire Android AudioDeviceCallback.
 */
class EqService(
    private val chain: EqChain,
    private val presetStore: EqPresetStore = EqPresetStore(),
    private val profileManager: OutputProfileManager = OutputProfileManager(),
) {
    private val _state = MutableStateFlow(
        EqUiState(
            supported = chain.isSupported,
            supportsVirtualizer = chain.supportsVirtualizer,
            notice = if (!chain.isSupported) "Equalizer unavailable on this output device; playing flat." else null,
        ),
    )
    val state: StateFlow<EqUiState> = _state.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(enabled = enabled) }
        pushToChain()
    }

    fun setBypass(bypass: Boolean) {
        _state.update { it.copy(bypass = bypass) }
        pushToChain()
    }

    fun setBandGain(index: Int, gainDb: Float) {
        if (index !in 0..9) return
        _state.update { s ->
            val updated = s.bandGainsDb.toMutableList().also { it[index] = gainDb.coerceIn(-12f, 12f) }
            s.copy(bandGainsDb = updated, activePresetId = "custom")
        }
        pushToChain()
    }

    fun selectPreset(presetId: String) {
        val preset = presetStore.findOrFlat(presetId)
        _state.update {
            it.copy(
                activePresetId = preset.id,
                bandGainsDb = preset.bandGainsDb,
                manualPreampDb = preset.preampDb,
                bassBoost = preset.bassBoost,
                virtualizer = preset.virtualizer,
            )
        }
        profileManager.setProfile(_state.value.activeOutput, preset.id)
        pushToChain()
    }

    fun onOutputDeviceChanged(device: OutputDeviceProfileKey) {
        val mappedPreset = profileManager.getPresetIdForDevice(device) ?: EqPreset.FLAT.id
        _state.update { it.copy(activeOutput = device) }
        selectPreset(mappedPreset)
    }

    fun resetToFlat() = selectPreset(EqPreset.FLAT.id)

    private fun pushToChain() {
        val s = _state.value
        if (!chain.isSupported) return
        val autoPreamp = if (s.autoPreampEnabled) computeAutoPreampDb(s.bandGainsDb) else 0f
        val effectivePreamp = (s.manualPreampDb + autoPreamp).coerceIn(-12f, 12f)
        _state.update { it.copy(appliedAutoPreampDb = autoPreamp) }

        chain.apply(
            enabled = s.enabled,
            bypass = s.bypass,
            bandGainsDb = s.bandGainsDb,
            effectivePreampDb = effectivePreamp,
            bassBoost = s.bassBoost,
            virtualizer = if (chain.supportsVirtualizer) s.virtualizer else 0f,
        ).onFailure {
            _state.update {
                it.copy(
                    enabled = false,
                    notice = "Failed to initialize audio effects; playing flat.",
                )
            }
        }
    }
}
