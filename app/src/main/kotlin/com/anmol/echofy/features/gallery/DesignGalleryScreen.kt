package com.anmol.echofy.features.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anmol.echofy.shared.theme.WinterTokens
import com.anmol.echofy.shared.ui.glass.BlurFallbackMode
import com.anmol.echofy.shared.ui.glass.CrystalButton
import com.anmol.echofy.shared.ui.glass.CrystalButtonSize
import com.anmol.echofy.shared.ui.glass.CrystalButtonVariant
import com.anmol.echofy.shared.ui.glass.GlassSurface
import com.anmol.echofy.shared.ui.glass.SnowLayer
import com.anmol.echofy.shared.ui.glass.SnowflakeCrystal
import com.anmol.echofy.shared.ui.glass.SnowflakeDetail

enum class GalleryComponentState {
    READY,
    LOADING,
    EMPTY,
    ERROR,
    LONG_TEXT_TRUNCATION,
}

/**
 * Hidden Design Gallery screen (Module U0) for isolated inspection of Winter tokens
 * and upcoming U1-U6 primitives across all states (ready, loading, empty, error, long text).
 *
 * // TODO(integrate): Register hidden debug route `/design-gallery` in Navigation Compose & Desktop.
 */
@Composable
fun DesignGalleryScreen(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WinterTokens.Colors.BackgroundBrush)
            .verticalScroll(rememberScrollState())
            .padding(WinterTokens.Spacing.Gutter),
        verticalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Lg),
    ) {
        Text("DESIGN GALLERY — WINTER TOKENS", style = WinterTokens.Typography.SectionSmallCaps)
        Text("Welcome Back", style = WinterTokens.Typography.GreetingScript)

        // Swatch row
        Row(horizontalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Sm)) {
            SwatchChip("Ice", WinterTokens.Colors.IceHighlight)
            SwatchChip("Amber", WinterTokens.Colors.AmberStart)
            SwatchChip("Glass", WinterTokens.Colors.GlassFill)
            SwatchChip("Alert", WinterTokens.Colors.UnreadDot)
        }

        // Module U1: CrystalButton & SnowflakeCrystal states (playing, paused, reduce-motion, fallback)
        var previewPlaying by remember { mutableStateOf(true) }
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            blurMode = BlurFallbackMode.FAKED_AMBIENT_BLUR,
        ) {
            Box(modifier = Modifier.fillMaxWidth().padding(WinterTokens.Spacing.Md)) {
                SnowLayer(enabled = true, reduceMotion = false, particleCount = 18)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("U1 CRYSTAL CONTROLS & FALLBACKS", style = WinterTokens.Typography.SectionSmallCaps)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CrystalButton(
                            onClick = { previewPlaying = !previewPlaying },
                            contentDescription = "Primary Crystal Play/Pause",
                            size = CrystalButtonSize.LG,
                            variant = CrystalButtonVariant.PRIMARY,
                            isPlaying = previewPlaying,
                            trackSeed = "chill_mix_01",
                        ) {
                            Text(if (previewPlaying) "❚❚" else "▶", color = Color.White)
                        }
                        CrystalButton(
                            onClick = {},
                            contentDescription = "Transport Active Toggle",
                            size = CrystalButtonSize.MD,
                            variant = CrystalButtonVariant.TRANSPORT,
                            isActiveToggle = true,
                        ) {
                            Text("⇄", color = Color.White)
                        }
                        CrystalButton(
                            onClick = {},
                            contentDescription = "Reduce Motion Static Crystal",
                            size = CrystalButtonSize.MD,
                            variant = CrystalButtonVariant.PRIMARY,
                            isPlaying = true,
                            reduceMotion = true,
                        ) {
                            Text("▶", color = Color.White)
                        }
                        SnowflakeCrystal(
                            detail = SnowflakeDetail.RICH,
                            trackSeed = "demo",
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }
            }
        }

        // State matrix preview
        GalleryComponentState.entries.forEach { state ->
            GalleryStateCard(state = state)
        }
    }
}

@Composable
private fun SwatchChip(label: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, WinterTokens.Colors.GlassBorderStart, CircleShape),
        )
        Text(label, style = WinterTokens.Typography.Caption)
    }
}

@Composable
private fun GalleryStateCard(state: GalleryComponentState) {
    val borderBrush = Brush.linearGradient(
        listOf(WinterTokens.Colors.GlassBorderStart, WinterTokens.Colors.GlassBorderEnd),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(WinterTokens.Radius.RecentCard))
            .background(WinterTokens.Colors.GlassFill)
            .border(1.dp, borderBrush, RoundedCornerShape(WinterTokens.Radius.RecentCard))
            .padding(WinterTokens.Spacing.Md),
        contentAlignment = Alignment.CenterStart,
    ) {
        when (state) {
            GalleryComponentState.READY -> {
                Column {
                    Text("Chill Mix", style = WinterTokens.Typography.CardTitleScript)
                    Text("52 Tracks • Ready", style = WinterTokens.Typography.Caption)
                }
            }
            GalleryComponentState.LOADING -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = WinterTokens.Colors.IceHighlight)
                    Text("Loading skeleton state…", style = WinterTokens.Typography.Label)
                }
            }
            GalleryComponentState.EMPTY -> {
                Text("Empty state: No items yet", style = WinterTokens.Typography.Label)
            }
            GalleryComponentState.ERROR -> {
                Text("Error state: Unable to load — Tap to retry", color = WinterTokens.Colors.UnreadDot, style = WinterTokens.Typography.Label)
            }
            GalleryComponentState.LONG_TEXT_TRUNCATION -> {
                Text(
                    text = "Long multilingual title truncation test — बहुत लंबा हिंदी और English शीर्षक जो ellipsis पर रुकना चाहिए",
                    style = WinterTokens.Typography.Label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
