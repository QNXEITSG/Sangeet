package com.anmol.sangeet.web.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private data class SwatchSpec(val name: String, val color: Color)
private data class ContrastPair(val label: String, val fg: Color, val bg: Color, val sampleText: String)

private fun formatRatio(ratio: Double): String {
    val scaled = (ratio * 100.0).roundToInt()
    val whole = scaled / 100
    val frac = (scaled % 100).toString().padStart(2, '0')
    return "$whole.$frac:1"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Sangeet2026StyleGuideScreen(
    onClose: () -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes
    val el = tokens.elevation
    val m = tokens.motion

    val swatches = listOf(
        SwatchSpec("brand", c.brand),
        SwatchSpec("onBrand", c.onBrand),
        SwatchSpec("brandAccessible", c.brandAccessible),
        SwatchSpec("onBrandAccessible", c.onBrandAccessible),
        SwatchSpec("background", c.background),
        SwatchSpec("surface", c.surface),
        SwatchSpec("surfaceSubtle", c.surfaceSubtle),
        SwatchSpec("surfaceElevated", c.surfaceElevated),
        SwatchSpec("chipPink", c.chipPink),
        SwatchSpec("chipLavender", c.chipLavender),
        SwatchSpec("chipMint", c.chipMint),
        SwatchSpec("chipPeach", c.chipPeach),
        SwatchSpec("textPrimary", c.textPrimary),
        SwatchSpec("textSecondary", c.textSecondary),
        SwatchSpec("textDisabled", c.textDisabled),
        SwatchSpec("outline", c.outline),
        SwatchSpec("outlineStrong", c.outlineStrong),
        SwatchSpec("success", c.success),
        SwatchSpec("warning", c.warning),
        SwatchSpec("error", c.error),
        SwatchSpec("selectedContainer", c.selectedContainer),
        SwatchSpec("unselectedContainer", c.unselectedContainer),
    )

    val contrastPairs = listOf(
        ContrastPair("textPrimary / background", c.textPrimary, c.background, "Sangeet 2026 Heading"),
        ContrastPair("textSecondary / background", c.textSecondary, c.background, "Artist • Album Metadata"),
        ContrastPair("textDisabled / background", c.textDisabled, c.background, "Disabled / Placeholder"),
        ContrastPair("textPrimary / surfaceSubtle", c.textPrimary, c.surfaceSubtle, "Search songs, artists..."),
        ContrastPair("onBrand / brand", c.onBrand, c.brand, "Dark Navy on Coral"),
        ContrastPair("onBrandAccessible / brandAccessible", c.onBrandAccessible, c.brandAccessible, "White on Deep Coral"),
        ContrastPair("selectedContent / chipPink", c.selectedContent, c.chipPink, "Classic • 90s • Indie"),
        ContrastPair("textPrimary / chipLavender", c.textPrimary, c.chipLavender, "Chill • Bollywood"),
        ContrastPair("onError / error", c.onError, c.error, "Playback error banner"),
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = c.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(s.lg),
            verticalArrangement = Arrangement.spacedBy(s.xl),
        ) {
            // Header + Preview Indicator
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.cardHero))
                    .background(c.brand)
                    .padding(s.lg),
                verticalArrangement = Arrangement.spacedBy(s.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "SANGEET 2026 • STYLE GUIDE (v2026 PREVIEW ENABLED)",
                        style = t.label,
                        color = c.onBrand,
                    )
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.onBrand,
                            contentColor = c.background,
                        ),
                        shape = RoundedCornerShape(sh.pill),
                    ) {
                        Text("Exit Preview", style = t.label, color = c.background)
                    }
                }
                Text(
                    text = "Light-Pastel Foundation & Semantic Tokens",
                    style = t.display,
                    color = c.onBrand,
                )
                Text(
                    text = "Fonts: ${if (tokens.fontsLoaded) "Quicksand (500/600/700) + Noto Sans Devanagari (OFL)" else "System Sans Fallback"} • Reduced Motion: ${m.reducedMotion}",
                    style = t.body,
                    color = c.onBrand,
                )
            }

            // Colour Swatches
            SectionBlock(title = "1. Colour Tokens", tokens = tokens) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(s.sm),
                    verticalArrangement = Arrangement.spacedBy(s.sm),
                ) {
                    swatches.forEach { sw ->
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .clip(RoundedCornerShape(sh.card))
                                .background(c.surfaceSubtle)
                                .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                                .padding(s.xs),
                            verticalArrangement = Arrangement.spacedBy(s.xxs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(sh.controlSmall))
                                    .background(sw.color)
                                    .border(1.dp, c.outline, RoundedCornerShape(sh.controlSmall)),
                            )
                            Text(sw.name, style = t.label, color = c.textPrimary)
                            Text(sw.color.toHexString(), style = t.caption, color = c.textSecondary)
                        }
                    }
                }
            }

            // WCAG Contrast Report
            SectionBlock(title = "2. Contrast Verification (WCAG AA)", tokens = tokens) {
                Column(verticalArrangement = Arrangement.spacedBy(s.xs)) {
                    contrastPairs.forEach { pair ->
                        val ratio = wcagContrastRatio(pair.fg, pair.bg)
                        val aaPass = ratio >= 4.5
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(sh.controlSmall))
                                .background(pair.bg)
                                .border(1.dp, c.outline, RoundedCornerShape(sh.controlSmall))
                                .padding(horizontal = s.sm, vertical = s.xs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pair.label, style = t.label, color = pair.fg)
                                Text(pair.sampleText, style = t.caption, color = pair.fg)
                            }
                            Text(
                                text = "${formatRatio(ratio)} • ${if (aaPass) "AA PASS" else "AA LARGE"}",
                                style = t.label,
                                color = pair.fg,
                            )
                        }
                    }
                }
            }

            // Typography & Devanagari Specimens
            SectionBlock(title = "3. Typography & Devanagari Specimens", tokens = tokens) {
                val roles = listOf(
                    "display (28sp / 34sp Bold)" to t.display,
                    "headline (22sp / 28sp Bold)" to t.headline,
                    "title (18sp / 24sp SemiBold)" to t.title,
                    "body (14sp / 20sp Medium)" to t.body,
                    "label (12sp / 16sp SemiBold)" to t.label,
                    "caption (11sp / 14sp Medium)" to t.caption,
                )
                Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
                    roles.forEach { (roleName, style) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(sh.controlSmall))
                                .background(c.surfaceSubtle)
                                .padding(s.sm),
                            verticalArrangement = Arrangement.spacedBy(s.xxs),
                        ) {
                            Text(roleName, style = t.caption, color = c.textSecondary)
                            Text("Sangeet Pastel Audio • 0123456789 (!?&)", style = style, color = c.textPrimary)
                            Text("हिन्दी संगीत — शाम सुहानी, राग यमन", style = style.copy(fontFamily = t.devanagariFamily), color = c.textPrimary)
                        }
                    }
                }
            }

            // Spacing & Shape Samples
            SectionBlock(title = "4. Spacing & Shape Radii", tokens = tokens) {
                val spacings = listOf(
                    "xxs" to s.xxs,
                    "xs" to s.xs,
                    "sm" to s.sm,
                    "md" to s.md,
                    "lg" to s.lg,
                    "xl" to s.xl,
                    "xxl" to s.xxl,
                )
                Column(verticalArrangement = Arrangement.spacedBy(s.xs)) {
                    spacings.forEach { (label, dpVal) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(s.sm)) {
                            Text("$label (${dpVal.value.toInt()}dp)", style = t.caption, color = c.textSecondary, modifier = Modifier.width(84.dp))
                            Box(
                                modifier = Modifier
                                    .height(12.dp)
                                    .width(dpVal * 3)
                                    .clip(RoundedCornerShape(sh.pill))
                                    .background(c.brand),
                            )
                        }
                    }
                    Spacer(Modifier.height(s.xs))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(s.sm), verticalArrangement = Arrangement.spacedBy(s.sm)) {
                        listOf(
                            "controlSmall (${sh.controlSmall.value.toInt()}dp)" to sh.controlSmall,
                            "card (${sh.card.value.toInt()}dp)" to sh.card,
                            "cardHero (${sh.cardHero.value.toInt()}dp)" to sh.cardHero,
                            "sheet (${sh.sheet.value.toInt()}dp)" to sh.sheet,
                            "chip/pill (${sh.pill.value.toInt()}dp)" to sh.pill,
                        ).forEach { (label, radius) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(radius))
                                    .background(c.chipPink)
                                    .border(1.dp, c.outline, RoundedCornerShape(radius))
                                    .padding(horizontal = s.md, vertical = s.xs),
                            ) {
                                Text(label, style = t.caption, color = c.textPrimary)
                            }
                        }
                    }
                }
            }

            // Elevation, Motion & Dock Dimensions
            SectionBlock(title = "5. Elevation, Motion & Dock Tokens", tokens = tokens) {
                Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(s.sm), verticalArrangement = Arrangement.spacedBy(s.sm)) {
                        listOf(
                            "none (${el.none.value.toInt()}dp)" to el.none,
                            "subtle (${el.subtle.value.toInt()}dp)" to el.subtle,
                            "card (${el.card.value.toInt()}dp)" to el.card,
                            "floating (${el.floating.value.toInt()}dp)" to el.floating,
                            "sheet (${el.sheet.value.toInt()}dp)" to el.sheet,
                        ).forEach { (label, elev) ->
                            Box(
                                modifier = Modifier
                                    .shadow(elev, RoundedCornerShape(sh.card))
                                    .clip(RoundedCornerShape(sh.card))
                                    .background(c.surfaceElevated)
                                    .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                                    .padding(horizontal = s.md, vertical = s.sm),
                            ) {
                                Text(label, style = t.caption, color = c.textPrimary)
                            }
                        }
                    }
                    Text(
                        text = "Motion: short=${m.shortMs}ms (eff ${m.effectiveDurationMs(m.shortMs)}ms), standard=${m.standardMs}ms (eff ${m.effectiveDurationMs(m.standardMs)}ms), long=${m.longMs}ms • ${m.standardEasingLabel}",
                        style = t.caption,
                        color = c.textSecondary,
                    )
                    Text(
                        text = "Dock dims (for B1/B2): miniPlayer=${tokens.dock.miniPlayerHeight.value.toInt()}dp, navPill=${tokens.dock.navPillHeight.value.toInt()}dp, gap=${tokens.dock.dockGap.value.toInt()}dp, margin=${tokens.dock.dockHorizontalMargin.value.toInt()}dp",
                        style = t.caption,
                        color = c.textSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionBlock(
    title: String,
    tokens: Sangeet2026Tokens,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        Text(title, style = tokens.typography.title, color = tokens.colors.textPrimary)
        HorizontalDivider(color = tokens.colors.outline)
        content()
    }
}
