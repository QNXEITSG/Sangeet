package com.anmol.echofy.services.ai

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class VoiceState {
    IDLE,
    PERMISSION_REQUEST,
    LISTENING,
    TRANSCRIBING,
    PARSING,
    CONFIRMING_DESTRUCTIVE,
    EXECUTING,
    DONE,
    ERROR,
}

data class VoiceUiState(
    val state: VoiceState = VoiceState.IDLE,
    val isSttAvailable: Boolean = true,
    val liveTranscript: String = "",
    val rmsLevel: Float = 0f,
    val languageTag: String = "en-IN",
    val pendingConfirmation: ParsedIntentResult? = null,
    val errorMessage: String? = null,
    val permissionPermanentlyDenied: Boolean = false,
)

/**
 * Push-to-talk voice command state machine with 8 s silence timeout, audio ducking, and destructive confirmation.
 *
 * // TODO(integrate): Bind Android SpeechRecognizer + AudioManager ducking and AudioEngine/QueueStore dispatchers.
 */
class VoiceService(
    private val intentParser: IntentParser,
    private val scope: CoroutineScope,
    private val isOnline: () -> Boolean = { true },
    private val onDuckAudio: (ducked: Boolean) -> Unit = {},
) {
    private val _state = MutableStateFlow(VoiceUiState())
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var silenceTimeoutJob: Job? = null

    fun startListening(hasMicPermission: Boolean) {
        if (!_state.value.isSttAvailable) {
            _state.update { it.copy(state = VoiceState.ERROR, errorMessage = "Voice recognition unavailable on this device.") }
            return
        }
        if (!hasMicPermission) {
            _state.update { it.copy(state = VoiceState.PERMISSION_REQUEST, errorMessage = null) }
            return
        }
        onDuckAudio(true)
        _state.update {
            it.copy(
                state = VoiceState.LISTENING,
                liveTranscript = "",
                errorMessage = null,
                pendingConfirmation = null,
            )
        }
        armSilenceTimeout()
    }

    fun onPermissionDenied(permanentlyDenied: Boolean) {
        _state.update {
            it.copy(
                state = VoiceState.ERROR,
                permissionPermanentlyDenied = permanentlyDenied,
                errorMessage = if (permanentlyDenied) {
                    "Microphone permission denied. Open Settings to enable."
                } else {
                    "Microphone permission is required for voice commands."
                },
            )
        }
    }

    fun onPartialTranscript(text: String, rms: Float) {
        armSilenceTimeout()
        _state.update { it.copy(liveTranscript = text, rmsLevel = rms) }
    }

    fun onFinalTranscript(
        text: String,
        onExecuteIntent: suspend (ParsedIntentResult) -> Unit,
    ) {
        silenceTimeoutJob?.cancel()
        scope.launch {
            _state.update { it.copy(state = VoiceState.PARSING, liveTranscript = text) }
            val parsed = intentParser.parse(text, isOnline = isOnline())

            val isDestructive = parsed.intent is Intent.Queue && parsed.intent.action == QueueAction.CLEAR
            if (isDestructive) {
                onDuckAudio(false)
                _state.update { it.copy(state = VoiceState.CONFIRMING_DESTRUCTIVE, pendingConfirmation = parsed) }
                return@launch
            }

            _state.update { it.copy(state = VoiceState.EXECUTING) }
            onExecuteIntent(parsed)
            onDuckAudio(false)
            _state.update { it.copy(state = VoiceState.DONE) }
        }
    }

    fun cancel() {
        silenceTimeoutJob?.cancel()
        onDuckAudio(false)
        _state.update { it.copy(state = VoiceState.IDLE, pendingConfirmation = null, rmsLevel = 0f) }
    }

    private fun armSilenceTimeout() {
        silenceTimeoutJob?.cancel()
        silenceTimeoutJob = scope.launch {
            delay(8_000L)
            onDuckAudio(false)
            _state.update {
                it.copy(
                    state = VoiceState.ERROR,
                    errorMessage = "Timed out after 8 s of silence.",
                    rmsLevel = 0f,
                )
            }
        }
    }
}
