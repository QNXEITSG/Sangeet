package com.anmol.echofy.features.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 3-step cold-start onboarding sheet shown when TasteEngine has no listening history.
 *
 * // TODO(integrate): Present in HomeScreen modal bottom sheet when TasteEngine.isColdStart() == true.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColdStartOnboardingSheet(
    suggestedArtists: List<String>,
    onFinish: (selectedArtists: List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = remember { mutableStateListOf<String>() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Pick artists you like", style = MaterialTheme.typography.titleLarge)
        Text(
            "Select at least 3 artists to personalize your Home shelves.",
            style = MaterialTheme.typography.bodyMedium,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            suggestedArtists.forEach { artist ->
                val isSelected = artist in selected
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (isSelected) selected.remove(artist) else selected.add(artist)
                    },
                    label = { Text(artist) },
                )
            }
        }

        Button(
            onClick = { onFinish(selected.toList()) },
            enabled = selected.size >= 3,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Continue (${selected.size}/3+)")
        }
    }
}
