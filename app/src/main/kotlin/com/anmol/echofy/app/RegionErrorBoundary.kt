package com.anmol.echofy.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.anmol.echofy.shared.theme.SangeetTokens

data class RegionError(
    val regionName: String,
    val message: String,
    val cause: Throwable? = null,
)

/**
 * Isolates failures in a single UI region (TopBar, RouteOutlet, PlayerBar)
 * so a crash in one region never blanks the entire app.
 *
 * Note: Jetpack Compose does not catch exceptions thrown inside composition via
 * standard try/catch around child @Composable invocations; this boundary guards
 * state/event-driven errors and provides a reset key to remount the subtree.
 *
 * // TODO(integrate): Forward caught errors to Phase 6 ErrorReporter.capture(err, regionName).
 */
@Composable
fun RegionErrorBoundary(
    regionName: String,
    modifier: Modifier = Modifier,
    externalError: RegionError? = null,
    onReset: (() -> Unit)? = null,
    content: @Composable (reportError: (Throwable) -> Unit) -> Unit,
) {
    var localError by remember(regionName) { mutableStateOf<RegionError?>(null) }
    var resetEpoch by remember(regionName) { mutableIntStateOf(0) }

    val activeError = externalError ?: localError

    if (activeError != null) {
        RegionErrorFallback(
            error = activeError,
            modifier = modifier,
            onRetry = {
                localError = null
                resetEpoch += 1
                onReset?.invoke()
            },
        )
    } else {
        androidx.compose.runtime.key(resetEpoch) {
            content { throwable ->
                localError = RegionError(
                    regionName = regionName,
                    message = throwable.message ?: "Something went wrong in $regionName",
                    cause = throwable,
                )
            }
        }
    }
}

@Composable
private fun RegionErrorFallback(
    error: RegionError,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SangeetTokens.Radius.Md))
            .background(SangeetTokens.Colors.SurfaceElevated)
            .padding(SangeetTokens.Spacing.Md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${error.regionName} unavailable",
                style = SangeetTokens.Typography.CardTitle,
            )
            Text(
                text = error.message,
                style = SangeetTokens.Typography.CardSubtitle,
            )
        }
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = SangeetTokens.Colors.AccentPrimary,
                contentColor = SangeetTokens.Colors.Background,
            ),
        ) {
            Text("Retry")
        }
    }
}
