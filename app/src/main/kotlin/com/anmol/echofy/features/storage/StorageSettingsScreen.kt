package com.anmol.echofy.features.storage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anmol.echofy.services.cache.StorageUsageSnapshot

/**
 * Settings -> Storage screen skeleton with unified usage breakdown and Clear Cache action.
 *
 * // TODO(integrate): Add cap selector (250 MB..5 GB) and PrefetchNetworkPolicy selector.
 */
@Composable
fun StorageSettingsScreen(
    usage: StorageUsageSnapshot,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Storage & Cache", style = MaterialTheme.typography.titleMedium)

        usage.warning?.let { warning ->
            Text(warning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        UsageRow("Audio cache", formatMb(usage.audioBytes) + " / " + formatMb(usage.audioCapBytes))
        UsageRow("Image cache", formatMb(usage.imageBytes))
        UsageRow("Metadata / API cache", formatMb(usage.apiBytes))
        UsageRow("Pinned offline", formatMb(usage.pinnedBytes))

        Button(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) {
            Text("Clear temporary caches")
        }
    }
}

@Composable
private fun UsageRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun formatMb(bytes: Long): String = "${"%.1f".format(bytes / (1024.0 * 1024.0))} MB"
