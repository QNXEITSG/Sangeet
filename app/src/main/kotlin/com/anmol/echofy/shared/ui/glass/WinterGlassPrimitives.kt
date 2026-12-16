package com.anmol.echofy.shared.ui.glass

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anmol.echofy.shared.theme.WinterTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

enum class BlurFallbackMode {
    REAL_BLUR,
    FAKED_AMBIENT_BLUR,
    STATIC_TRANSLUCENT,
}

/**
 * Frosted translucent container with 1 dp edge-light gradient border, top inner highlight,
 * soft cyan outer glow, and graceful blur fallbacks (Real -> Faked -> Static translucent + frost).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(WinterTokens.Radius.HeroCard),
    accentTint: Color? = null,
    blurMode: BlurFallbackMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        BlurFallbackMode.REAL_BLUR
    } else {
        BlurFallbackMode.FAKED_AMBIENT_BLUR
    },
    showFrostTexture: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val fillBase = if (accentTint != null) {
        lerp(WinterTokens.Colors.GlassFill, accentTint.copy(alpha = 0.14f), 0.10f)
    } else {
        WinterTokens.Colors.GlassFill
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(WinterTokens.Colors.GlassBorderStart, WinterTokens.Colors.GlassBorderEnd),
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBase)
            .border(1.dp, borderBrush, shape),
    ) {
        // Fallback / backdrop layer
        when (blurMode) {
            BlurFallbackMode.REAL_BLUR -> {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(WinterTokens.Colors.IceGlow.copy(alpha = 0.08f))
                        .blur(16.dp),
                )
            }
            BlurFallbackMode.FAKED_AMBIENT_BLUR -> {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    WinterTokens.Colors.IceGlow.copy(alpha = 0.14f),
                                    WinterTokens.Colors.BgMid.copy(alpha = 0.35f),
                                ),
                            ),
                        ),
                )
            }
            BlurFallbackMode.STATIC_TRANSLUCENT -> Unit
        }

        if (showFrostTexture) {
            FrostTexture(modifier = Modifier.matchParentSize())
        }

        // Subtle top-edge inner highlight
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.10f),
                        0.15f to Color.Transparent,
                    ),
                ),
        )

        content()
    }
}

/**
 * Procedural frost noise overlay (6-10% opacity) radially masked so frost is denser at edges.
 */
@Composable
fun FrostTexture(
    modifier: Modifier = Modifier,
    seed: Int = 42,
) {
    val points = remember(seed) {
        val rng = Random(seed)
        List(90) {
            Triple(rng.nextFloat(), rng.nextFloat(), 0.06f + rng.nextFloat() * 0.04f)
        }
    }
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxDist = (size.minDimension / 2f).coerceAtLeast(1f)
        points.forEach { (nx, ny, alpha) ->
            val pos = Offset(nx * size.width, ny * size.height)
            val distRatio = ((pos - center).getDistance() / maxDist).coerceIn(0f, 1f)
            val edgeWeightedAlpha = alpha * (0.35f + 0.65f * distRatio)
            drawCircle(
                color = WinterTokens.Colors.FrostTint.copy(alpha = edgeWeightedAlpha),
                radius = 1.4.dp.toPx(),
                center = pos,
            )
        }
    }
}

enum class SnowflakeDetail {
    SIMPLE,
    RICH,
}

/**
 * Builds one procedural snowflake arm and rotates it 6x at 60-degree intervals.
 * Branch positions: ~30%, 55%, 78% along stem; optional deterministic [trackSeed] variation.
 */
fun buildSnowflakeArmPath(
    radiusPx: Float,
    detail: SnowflakeDetail,
    trackSeed: String? = null,
): Path {
    val jitter = if (trackSeed != null) {
        ((abs(trackSeed.hashCode()) % 15) - 7) / 100f
    } else {
        0f
    }
    return Path().apply {
        // Main stem from center to tip
        moveTo(0f, 0f)
        lineTo(0f, -radiusPx)

        val branchSpecs = when (detail) {
            SnowflakeDetail.SIMPLE -> listOf(0.55f to 0.28f)
            SnowflakeDetail.RICH -> listOf(
                (0.30f + jitter * 0.3f) to 0.34f,
                (0.55f + jitter * 0.2f) to 0.26f,
                (0.78f - jitter * 0.2f) to 0.18f,
            )
        }
        val angleRad = (60.0 * PI / 180.0).toFloat()
        val dx = sin(angleRad)
        val dy = cos(angleRad)

        branchSpecs.forEach { (posFrac, lenFrac) ->
            val y = -radiusPx * posFrac
            val bLen = radiusPx * lenFrac
            moveTo(0f, y)
            lineTo(-bLen * dx, y - bLen * dy)
            moveTo(0f, y)
            lineTo(bLen * dx, y - bLen * dy)
        }

        if (detail == SnowflakeDetail.RICH) {
            val forkY = -radiusPx * 0.90f
            val forkLen = radiusPx * 0.11f
            moveTo(0f, forkY)
            lineTo(-forkLen * dx, forkY - forkLen * dy)
            moveTo(0f, forkY)
            lineTo(forkLen * dx, forkY - forkLen * dy)
        }
    }
}

@Composable
fun SnowflakeCrystal(
    detail: SnowflakeDetail,
    modifier: Modifier = Modifier,
    trackSeed: String? = null,
    rotationDeg: Float = 0f,
    alpha: Float = 0.68f,
) {
    Canvas(modifier = modifier) {
        val radius = (size.minDimension * 0.45f).coerceAtLeast(1f)
        val armPath = buildSnowflakeArmPath(radius, detail, trackSeed)
        val strokeWidth = if (detail == SnowflakeDetail.RICH) 1.4.dp.toPx() else 1.1.dp.toPx()

        for (i in 0 until 6) {
            rotate(degrees = rotationDeg + i * 60f, pivot = center) {
                // Embossed 1px dark bevel copy
                drawArmTranslated(armPath, center + Offset(1f, 1f), Color.Black.copy(alpha = 0.35f), strokeWidth)
                // Primary ice-white stroke
                drawArmTranslated(armPath, center, Color.White.copy(alpha = alpha), strokeWidth)
            }
        }
    }
}

private fun DrawScope.drawArmTranslated(
    armPath: Path,
    origin: Offset,
    color: Color,
    strokeWidth: Float,
) {
    val translated = Path().apply {
        addPath(armPath, origin)
    }
    drawPath(
        path = translated,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
    )
}

enum class CrystalButtonSize(val dp: Dp) {
    SM(WinterTokens.Sizes.CrystalSmall),
    MD(WinterTokens.Sizes.CrystalTransport),
    LG(WinterTokens.Sizes.CrystalPrimary),
}

enum class CrystalButtonVariant {
    PRIMARY,
    TRANSPORT,
}

/**
 * Frosted ice-crystal button:
 * Glass disc -> Frost texture -> Snowflake (60-70% size) -> 100% white icon.
 * PRIMARY rotates slowly (~60 s/turn) ONLY while playing and when reduceMotion/pause/batterySaver are off.
 */
@Composable
fun CrystalButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: CrystalButtonSize = CrystalButtonSize.MD,
    variant: CrystalButtonVariant = CrystalButtonVariant.TRANSPORT,
    isPlaying: Boolean = false,
    isActiveToggle: Boolean = false,
    reduceMotion: Boolean = false,
    isAppBackgrounded: Boolean = false,
    isBatterySaverOn: Boolean = false,
    trackSeed: String? = null,
    accentTint: Color? = null,
    blurMode: BlurFallbackMode = BlurFallbackMode.FAKED_AMBIENT_BLUR,
    icon: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "crystalPressScale",
    )

    val animateCrystal = variant == CrystalButtonVariant.PRIMARY &&
        isPlaying &&
        !reduceMotion &&
        !isAppBackgrounded &&
        !isBatterySaverOn

    val rotationDeg = if (animateCrystal) {
        val transition = rememberInfiniteTransition(label = "crystalSpin")
        val deg by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "crystalSpinDeg",
        )
        deg
    } else {
        0f
    }

    val edgeBrush = if (isActiveToggle) {
        Brush.linearGradient(listOf(WinterTokens.Colors.IceHighlight, Color(0xFF7CE8FF)))
    } else {
        Brush.linearGradient(listOf(WinterTokens.Colors.GlassBorderStart, WinterTokens.Colors.GlassBorderEnd))
    }

    Box(
        modifier = modifier
            .defaultMinSize(
                minWidth = WinterTokens.Sizes.MinTouchTarget,
                minHeight = WinterTokens.Sizes.MinTouchTarget,
            )
            .scale(scale)
            .semantics { this.contentDescription = contentDescription }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier
                .size(size.dp)
                .border(if (isActiveToggle) 1.5.dp else 1.dp, edgeBrush, CircleShape),
            shape = CircleShape,
            accentTint = accentTint,
            blurMode = blurMode,
        ) {
            SnowflakeCrystal(
                detail = if (variant == CrystalButtonVariant.PRIMARY) SnowflakeDetail.RICH else SnowflakeDetail.SIMPLE,
                trackSeed = trackSeed,
                rotationDeg = rotationDeg,
                alpha = if (variant == CrystalButtonVariant.PRIMARY) 0.50f else 0.35f,
                modifier = Modifier
                    .size(size.dp * 0.68f)
                    .align(Alignment.Center),
            )

            // 100% white icon layer on top
            Box(modifier = Modifier.align(Alignment.Center)) {
                icon()
            }

            if (isActiveToggle) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .align(Alignment.BottomCenter)
                        .offset(y = (-4).dp)
                        .clip(CircleShape)
                        .background(WinterTokens.Colors.IceHighlight),
                )
            }
        }
    }
}

/**
 * Optional falling-snow ambient particle layer (max 40 particles, 30 fps cap, off on reduce-motion/low-end).
 */
@Composable
fun SnowLayer(
    enabled: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    particleCount: Int = 32,
) {
    if (!enabled || reduceMotion) return
    val clampedCount = particleCount.coerceIn(1, 40)
    val particles = remember(clampedCount) {
        val rng = Random(2026)
        List(clampedCount) {
            Triple(rng.nextFloat(), rng.nextFloat(), 0.004f + rng.nextFloat() * 0.008f)
        }
    }
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(enabled, reduceMotion) {
        while (true) {
            delay(33L) // ~30 fps cap
            tick++
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = tick
        particles.forEachIndexed { idx, (startX, startY, speed) ->
            val y = ((startY + t * speed) % 1f) * size.height
            val drift = sin((t * 0.04f + idx).toDouble()).toFloat() * 8f
            val x = (startX * size.width + drift).coerceIn(0f, size.width)
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = 1.8.dp.toPx(),
                center = Offset(x, y),
            )
        }
    }
}
