package com.anmol.echofy.ui.component.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val FallbackPalettes: List<Pair<Color, Color>> = listOf(
    Color(0xFF1DB954) to Color(0xFF123524),
    Color(0xFF5352ED) to Color(0xFF1E1B4B),
    Color(0xFFE11D48) to Color(0xFF4C0519),
    Color(0xFFF59E0B) to Color(0xFF451A03),
    Color(0xFF06B6D4) to Color(0xFF083344),
    Color(0xFF8B5CF6) to Color(0xFF2E1065),
    Color(0xFFEC4899) to Color(0xFF500724),
    Color(0xFF10B981) to Color(0xFF022C22),
)

/**
 * Deterministic FNV-1a hash-to-gradient mapper so the same title
 * always produces the same fallback artwork without flickering.
 */
fun hashToGradient(title: String): Pair<Color, Color> {
    val normalized = title.trim().lowercase()
    if (normalized.isEmpty()) return FallbackPalettes.first()
    var hash = 0x811c9dc5.toInt()
    for (ch in normalized) {
        hash = hash xor ch.code
        hash *= 0x01000193
    }
    val idx = (hash and Int.MAX_VALUE) % FallbackPalettes.size
    return FallbackPalettes[idx]
}

@Composable
fun FallbackArt(
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    val (startColor, endColor) = remember(title) { hashToGradient(title) }
    val initial = remember(title) {
        title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(colors = listOf(startColor, endColor))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial?.toString() ?: "♪",
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
