package com.anmol.echofy.features.voice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anmol.echofy.services.ai.VoiceState
import com.anmol.echofy.services.ai.VoiceUiState

/**
 * Push-to-talk mic button for TopBar; hidden when STT is unavailable on the platform.
 *
 * // TODO(integrate): Replace text label with Material Icons Mic / GraphicEq indicator.
 */
@Composable
fun MicButton(
    isSttAvailable: Boolean,
    isListening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!isSttAvailable) return
    IconButton(onClick = onClick, modifier = modifier) {
        Text(if (isListening) "REC" else "MIC", style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * AI Search & Voice bottom sheet skeleton with live transcript, "Interpreted as..." chip,
 * destructive confirmation, and permission-denied settings link.
 */
@Composable
fun AISearchSheet(
    voiceState: VoiceUiState,
    interpretedLabel: String?,
    onSubmitQuery: (String) -> Unit,
    onConfirmDestructive: () -> Unit,
    onCancel: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var textQuery by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("AI Search & Voice", style = MaterialTheme.typography.titleMedium)

        if (voiceState.state == VoiceState.LISTENING) {
            Text("Listening... ${voiceState.liveTranscript}", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }

        voiceState.errorMessage?.let { err ->
            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (voiceState.permissionPermanentlyDenied) {
                OutlinedButton(onClick = onOpenAppSettings) { Text("Open App Settings") }
            }
        }

        voiceState.pendingConfirmation?.let { pending ->
            Text("Confirm: ${pending.interpretedLabel}?", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onConfirmDestructive) { Text("Confirm") }
                OutlinedButton(onClick = onCancel) { Text("Cancel") }
            }
        }

        interpretedLabel?.let { label ->
            AssistChip(onClick = {}, label = { Text("Interpreted as: $label") })
        }

        OutlinedTextField(
            value = textQuery,
            onValueChange = { textQuery = it },
            label = { Text("Describe a mood, era, or song...") },
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = { onSubmitQuery(textQuery) },
            enabled = textQuery.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Search")
        }
    }
}
