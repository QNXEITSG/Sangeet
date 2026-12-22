package com.anmol.sangeet.web.nav

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anmol.sangeet.web.SafeWebArt
import com.anmol.sangeet.web.SearchVectorIcon
import com.anmol.sangeet.web.theme.LocalSangeet2026Tokens

internal enum class V2026NavDestination(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Profile("Profile"),
}

@Composable
internal fun V2026BottomNavigation(
    activeDestination: V2026NavDestination?,
    profileAvatarUrl: String?,
    profileInitial: String,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    onSelect: (V2026NavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes
    val animMs = tokens.motion.effectiveDurationMs(tokens.motion.shortMs)

    val pillShape = RoundedCornerShape(sh.pill)
    val glassFill = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.88f),
            c.surfaceSubtle.copy(alpha = 0.78f),
        ),
    )
    val glassBorder = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = 0.92f),
            c.outlineStrong.copy(alpha = 0.55f),
        ),
    )

    Row(
        modifier = modifier
            .widthIn(min = 312.dp, max = 432.dp)
            .fillMaxWidth()
            .height(tokens.dock.navPillHeight)
            .shadow(tokens.elevation.floating, pillShape)
            .clip(pillShape)
            .background(glassFill)
            .border(1.dp, glassBorder, pillShape)
            .padding(horizontal = s.xs, vertical = s.xxs),
        horizontalArrangement = Arrangement.spacedBy(s.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        V2026NavDestination.entries.forEach { dest ->
            val isSelected = dest == activeDestination
            var isFocused by remember { mutableStateOf(false) }

            val capsuleBg by animateColorAsState(
                targetValue = if (isSelected) c.chipPink else Color.Transparent,
                animationSpec = tween(durationMillis = animMs),
                label = "navCapsuleBg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) c.selectedContent else c.textSecondary,
                animationSpec = tween(durationMillis = animMs),
                label = "navContentColor",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
                    .clip(pillShape)
                    .background(capsuleBg)
                    .then(
                        if (isFocused) {
                            Modifier.border(1.5.dp, c.brandAccessible, pillShape)
                        } else if (isSelected) {
                            Modifier.border(1.dp, c.brand.copy(alpha = 0.45f), pillShape)
                        } else {
                            Modifier
                        },
                    )
                    .onFocusChanged { isFocused = it.isFocused }
                    .focusable()
                    .clickable { onSelect(dest) }
                    .padding(vertical = 6.dp, horizontal = 4.dp)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                        contentDescription = dest.label
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when (dest) {
                    V2026NavDestination.Home -> HomeVectorIcon(color = contentColor, sizeDp = 19.dp)
                    V2026NavDestination.Search -> SearchVectorIcon(color = contentColor, modifier = Modifier.size(19.dp))
                    V2026NavDestination.Library -> LibraryVectorIcon(color = contentColor, sizeDp = 19.dp)
                    V2026NavDestination.Profile -> {
                        if (!profileAvatarUrl.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .size(21.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) c.brandAccessible else c.outlineStrong,
                                        shape = CircleShape,
                                    ),
                            ) {
                                SafeWebArt(
                                    title = profileInitial,
                                    thumbnailUrl = profileAvatarUrl,
                                    bitmapCache = bitmapCache,
                                    modifier = Modifier.size(21.dp).clip(CircleShape),
                                )
                            }
                        } else {
                            ProfileVectorIcon(color = contentColor, sizeDp = 19.dp)
                        }
                    }
                }
                Text(
                    text = dest.label,
                    style = t.caption.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HomeVectorIcon(color: Color, sizeDp: Dp = 19.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.14f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.46f)
            moveTo(w * 0.24f, h * 0.42f)
            lineTo(w * 0.24f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.84f)
            lineTo(w * 0.76f, h * 0.42f)
        }
        drawPath(p, color = color, style = stroke)
    }
}

@Composable
private fun LibraryVectorIcon(color: Color, sizeDp: Dp = 19.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(w * 0.22f, h * 0.20f), Offset(w * 0.22f, h * 0.82f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.46f, h * 0.20f), Offset(w * 0.46f, h * 0.82f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.64f, h * 0.24f),
            size = Size(w * 0.20f, h * 0.58f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = stroke,
        )
    }
}

@Composable
private fun ProfileVectorIcon(color: Color, sizeDp: Dp = 19.dp) {
    Canvas(modifier = Modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(
            color = color,
            radius = w * 0.17f,
            center = Offset(w * 0.50f, h * 0.32f),
            style = stroke,
        )
        val arc = Path().apply {
            moveTo(w * 0.20f, h * 0.84f)
            cubicTo(w * 0.22f, h * 0.60f, w * 0.78f, h * 0.60f, w * 0.80f, h * 0.84f)
        }
        drawPath(arc, color = color, style = stroke)
    }
}
