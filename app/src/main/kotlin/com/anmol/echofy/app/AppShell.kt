package com.anmol.echofy.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anmol.echofy.shared.theme.SangeetTokens

enum class ShellRoute(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Jam("Jam"),
    Settings("Settings"),
}

data class ShellLifecycleHooks(
    val onShellMount: () -> Unit = {},
    val onRouteChange: (ShellRoute) -> Unit = {},
    val onResize: (width: Dp, isCompact: Boolean) -> Unit = { _, _ -> },
)

/**
 * Spotify-inspired responsive AppShell:
 * - Compact (< 600dp): Bottom NavigationBar
 * - Tablet / Desktop (>= 600dp): Persistent left Sidebar
 * - Persistent TopBar slot (never unmounts on navigation)
 * - Route outlet + persistent PlayerBar slot, each wrapped in [RegionErrorBoundary]
 *
 * // TODO(integrate): Wire NavHostController, saved route restoration, and existing PlayerBar/MiniPlayer.
 */
@Composable
fun AppShell(
    currentRoute: ShellRoute,
    onSelectRoute: (ShellRoute) -> Unit,
    topBar: @Composable (onError: (Throwable) -> Unit) -> Unit,
    playerBar: @Composable (onError: (Throwable) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    lifecycleHooks: ShellLifecycleHooks = ShellLifecycleHooks(),
    routes: List<ShellRoute> = ShellRoute.entries,
    routeOutlet: @Composable (route: ShellRoute, onError: (Throwable) -> Unit) -> Unit,
) {
    LaunchedEffect(Unit) {
        lifecycleHooks.onShellMount()
    }

    LaunchedEffect(currentRoute) {
        lifecycleHooks.onRouteChange(currentRoute)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(SangeetTokens.Colors.Background),
    ) {
        val isCompact = maxWidth < SangeetTokens.Breakpoints.CompactMaxWidth

        LaunchedEffect(maxWidth, isCompact) {
            lifecycleHooks.onResize(maxWidth, isCompact)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (!isCompact) {
                    DesktopSidebar(
                        routes = routes,
                        currentRoute = currentRoute,
                        onSelectRoute = onSelectRoute,
                    )
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    RegionErrorBoundary(
                        regionName = "TopBar",
                        modifier = Modifier.padding(
                            horizontal = SangeetTokens.Spacing.Md,
                            vertical = SangeetTokens.Spacing.Xs,
                        ),
                    ) { reportError ->
                        topBar(reportError)
                    }

                    RegionErrorBoundary(
                        regionName = "RouteOutlet",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(SangeetTokens.Spacing.Md),
                    ) { reportError ->
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            routeOutlet(currentRoute, reportError)
                        }
                    }
                }
            }

            RegionErrorBoundary(
                regionName = "PlayerBar",
                modifier = Modifier.padding(horizontal = SangeetTokens.Spacing.Xs),
            ) { reportError ->
                playerBar(reportError)
            }

            if (isCompact) {
                NavigationBar(containerColor = SangeetTokens.Colors.Surface) {
                    routes.forEach { route ->
                        NavigationBarItem(
                            selected = route == currentRoute,
                            onClick = { onSelectRoute(route) },
                            icon = {
                                // TODO(integrate): Map ShellRoute to R.drawable / vector icons.
                                Text(route.label.take(1), style = SangeetTokens.Typography.CardTitle)
                            },
                            label = { Text(route.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopSidebar(
    routes: List<ShellRoute>,
    currentRoute: ShellRoute,
    onSelectRoute: (ShellRoute) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(SangeetTokens.Breakpoints.SidebarWidth)
            .fillMaxHeight()
            .background(SangeetTokens.Colors.Surface)
            .padding(SangeetTokens.Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(SangeetTokens.Spacing.Xs),
    ) {
        Text(
            text = "Sangeet",
            style = SangeetTokens.Typography.DisplayTitle,
            modifier = Modifier.padding(bottom = SangeetTokens.Spacing.Md),
        )
        routes.forEach { route ->
            val selected = route == currentRoute
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(SangeetTokens.Radius.Md))
                    .background(
                        if (selected) SangeetTokens.Colors.SurfaceHighlight
                        else SangeetTokens.Colors.Surface,
                    )
                    .clickable { onSelectRoute(route) }
                    .padding(horizontal = SangeetTokens.Spacing.Sm),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = route.label,
                    style = SangeetTokens.Typography.CardTitle,
                    color = if (selected) SangeetTokens.Colors.TextPrimary else SangeetTokens.Colors.TextSecondary,
                )
            }
        }
    }
}
