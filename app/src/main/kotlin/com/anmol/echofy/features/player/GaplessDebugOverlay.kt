package com.anmol.echofy.features.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.anmol.echofy.services.audio.gapless.GaplessTransitionTelemetry

/**
 * Debug-only overlay displaying measured inter-track gap, trim path, and GAPLESS_MISSED count.
 *
 * // TODO(integrate): Render inside NowPlaying / PlayerBar when debugTelemetryEnabled flag is on.
 */
@Composable
fun GaplessDebugOverlay(
    telemetry: GaplessTransitionTelemetry?,
    missedCount: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = if (telemetry == null) {
                "Gapless: awaiting transition (missed=$missedCount)"
            } else if (telemetry.missed) {
                "GAPLESS_MISSED (${telemetry.reason ?: "late preload"}) | missed=$missedCount"
            } else {
                "Gapless: ${telemetry.measuredGapMs} ms | path=${telemetry.trimPath} | missed=$missedCount"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (telemetry?.missed == true) Color(0xFFFF8A80) else Color(0xFFB9F6CA),
        )
    }
}
