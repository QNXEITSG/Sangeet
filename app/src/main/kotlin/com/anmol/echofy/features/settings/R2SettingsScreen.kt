package com.anmol.echofy.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anmol.echofy.services.diagnostics.FeatureFlags

enum class R2SettingsSection {
    PLAYBACK,
    EQUALIZER,
    APPEARANCE,
    STORAGE,
    VOICE_AI,
    PRIVACY,
}

/**
 * Roadmap 2 Settings hub skeleton covering Playback, Equalizer, Appearance, Storage, Voice & AI, Privacy,
 * plus Safe Mode banner and local diagnostics export.
 *
 * // TODO(integrate): Wire into Navigation Compose routes and PlaybackPrefsStore + SyncService.
 */
@Composable
fun R2SettingsHubScreen(
    flags: FeatureFlags,
    onOpenSection: (R2SettingsSection) -> Unit,
    onToggleGapless: (Boolean) -> Unit,
    onExportDiagnostics: () -> Unit,
    onExitSafeMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Audio & Intelligence Settings", style = MaterialTheme.typography.titleLarge)

        if (flags.safeModeActive) {
            Text(
                "Safe Mode active after repeated startup crashes. Advanced audio/AI features are paused.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onExitSafeMode) { Text("Re-enable Features") }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Gapless playback", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = flags.gapless, onCheckedChange = onToggleGapless, enabled = !flags.safeModeActive)
        }

        R2SettingsSection.entries.forEach { section ->
            OutlinedButton(
                onClick = { onOpenSection(section) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(section.name.replace("_", " "))
            }
        }

        Button(onClick = onExportDiagnostics, modifier = Modifier.fillMaxWidth()) {
            Text("Export Local Diagnostics")
        }
    }
}
