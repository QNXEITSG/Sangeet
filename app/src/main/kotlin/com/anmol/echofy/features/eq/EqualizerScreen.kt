package com.anmol.echofy.features.eq

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anmol.echofy.services.audio.eq.EQ_BAND_FREQUENCIES_HZ
import com.anmol.echofy.services.audio.eq.EqUiState

/**
 * Equalizer UI skeleton: 10-band sliders, auto-preamp indicator, A/B bypass, and unsupported-device notice.
 *
 * // TODO(integrate): Add smooth frequency-response Canvas curve, vertical sliders, and preset picker sheet.
 */
@Composable
fun EqualizerScreen(
    state: EqUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleBypass: (Boolean) -> Unit,
    onBandChanged: (Int, Float) -> Unit,
    onResetFlat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Equalizer (${state.activeOutput.deviceName})", style = MaterialTheme.typography.titleMedium)
            Switch(checked = state.enabled, onCheckedChange = onToggleEnabled, enabled = state.supported)
        }

        state.notice?.let { notice ->
            Text(notice, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OutlinedButton(onClick = { onToggleBypass(!state.bypass) }, enabled = state.enabled) {
                Text(if (state.bypass) "Bypass: ON (A/B)" else "Bypass: OFF (A/B)")
            }
            Button(onClick = onResetFlat) {
                Text("Reset Flat")
            }
        }

        if (state.appliedAutoPreampDb < 0f) {
            Text(
                text = "Auto-preamp active: ${"%.1f".format(state.appliedAutoPreampDb)} dB (prevents clipping)",
                style = MaterialTheme.typography.labelMedium,
            )
        }

        state.bandGainsDb.forEachIndexed { index, gain ->
            val hz = EQ_BAND_FREQUENCIES_HZ[index]
            val label = if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz"
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, modifier = Modifier.weight(0.22f), style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = gain,
                    onValueChange = { onBandChanged(index, it) },
                    valueRange = -12f..12f,
                    enabled = state.enabled && !state.bypass && state.supported,
                    modifier = Modifier.weight(0.63f),
                )
                Text("${"%.1f".format(gain)} dB", modifier = Modifier.weight(0.15f), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
