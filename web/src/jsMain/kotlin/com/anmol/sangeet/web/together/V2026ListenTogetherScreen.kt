package com.anmol.sangeet.web.together

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.sangeet.web.theme.LocalSangeet2026Tokens
import kotlinx.browser.window

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V2026ListenTogetherScreen(
    state: TogetherUiState,
    userDisplayName: String,
    activeTrackTitle: String?,
    activeTrackArtist: String?,
    hasActiveTrack: Boolean,
    audioUnlockRequired: Boolean,
    usingEmbedFallback: Boolean = false,
    playbackErrorMessage: String?,
    bottomInsetDp: Int,
    onBack: () -> Unit,
    onCheckConfig: () -> Unit,
    onCreateSession: () -> Unit,
    onJoinSession: (String) -> Unit,
    onLeaveSession: () -> Unit,
    onEndSession: () -> Unit,
    onGrantCoHost: (String) -> Unit,
    onRevokeCoHost: (String) -> Unit,
    onRemoveParticipant: (String) -> Unit,
    onUnlockAudio: () -> Unit,
    onDismissEnded: () -> Unit,
    onClearError: () -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    var codeInput by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onCheckConfig()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = s.md, vertical = s.md),
            verticalArrangement = Arrangement.spacedBy(s.md),
        ) {
            // Coral pastel header banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.card))
                    .background(c.brand)
                    .padding(s.md),
                verticalArrangement = Arrangement.spacedBy(s.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(sh.pill))
                            .background(c.onBrand.copy(alpha = 0.2f))
                            .clickable(onClick = onBack)
                            .semantics { contentDescription = "Back from Listen Together" }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "← Back",
                            color = c.onBrand,
                            style = t.label,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    val badgeText = when (state.connectionState) {
                        TogetherConnectionState.Connected -> "LIVE"
                        TogetherConnectionState.Connecting -> "CONNECTING"
                        TogetherConnectionState.Reconnecting -> "RECONNECTING"
                        TogetherConnectionState.Ended -> "ENDED"
                        TogetherConnectionState.Error -> "OFFLINE"
                        TogetherConnectionState.Idle -> "READY"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(sh.pill))
                            .background(c.surface.copy(alpha = 0.92f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = badgeText,
                            color = c.textPrimary,
                            style = t.caption,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Text(
                    text = "Listen Together",
                    color = c.onBrand,
                    style = t.headline,
                )
                Text(
                    text = "Create a 6-digit room or join a friend to keep track selection, play/pause, and seek in sync.",
                    color = c.onBrand.copy(alpha = 0.92f),
                    style = t.body,
                )
            }

            if (state.backendConfigured == false) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(sh.card))
                        .background(c.chipPink)
                        .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                        .padding(s.md),
                    verticalArrangement = Arrangement.spacedBy(s.xxs),
                ) {
                    Text(
                        text = "Listen Together Backend Not Configured",
                        color = c.textPrimary,
                        style = t.title,
                    )
                    Text(
                        text = state.backendNotice ?: "Add SUPABASE_URL, SUPABASE_ANON_KEY, and SUPABASE_SERVICE_ROLE_KEY to enable live rooms.",
                        color = c.textSecondary,
                        style = t.body,
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(sh.controlSmall))
                        .background(c.chipPink)
                        .border(1.dp, c.error.copy(alpha = 0.45f), RoundedCornerShape(sh.controlSmall))
                        .padding(horizontal = s.md, vertical = s.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.errorMessage,
                        color = c.error,
                        style = t.body,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Dismiss",
                        color = c.textPrimary,
                        style = t.label,
                        modifier = Modifier
                            .clickable(onClick = onClearError)
                            .padding(start = s.sm),
                    )
                }
            }

            if (!state.statusBanner.isNullOrBlank() && state.errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(sh.controlSmall))
                        .background(c.chipLavender)
                        .padding(horizontal = s.md, vertical = s.sm),
                ) {
                    Text(
                        text = state.statusBanner,
                        color = c.textPrimary,
                        style = t.body,
                    )
                }
            }

            when {
                state.connectionState == TogetherConnectionState.Ended -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surface)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .padding(s.lg),
                        verticalArrangement = Arrangement.spacedBy(s.sm),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Session Ended", color = c.textPrimary, style = t.title)
                        Text(
                            "The host has closed this Listen Together room.",
                            color = c.textSecondary,
                            style = t.body,
                        )
                        Button(
                            onClick = onDismissEnded,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.brandAccessible,
                                contentColor = c.onBrandAccessible,
                            ),
                            shape = RoundedCornerShape(sh.pill),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Back to Listen Together", style = t.label)
                        }
                    }
                }

                state.role == TogetherRole.Host && state.session != null -> {
                    val session = state.session
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surface)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .padding(s.md),
                        verticalArrangement = Arrangement.spacedBy(s.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("HOSTING SESSION", color = c.textSecondary, style = t.caption)
                                Text(
                                    text = session.code.chunked(3).joinToString(" "),
                                    color = c.textPrimary,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 3.sp,
                                )
                            }
                            Button(
                                onClick = {
                                    window.navigator.clipboard.writeText(session.code)
                                    copiedFeedback = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.chipLavender,
                                    contentColor = c.textPrimary,
                                ),
                                shape = RoundedCornerShape(sh.pill),
                                modifier = Modifier.height(44.dp),
                            ) {
                                Text(if (copiedFeedback) "Copied!" else "Copy Code", style = t.label)
                            }
                        }

                        SyncedTrackCard(
                            title = session.trackTitle ?: activeTrackTitle,
                            artist = session.trackArtist ?: activeTrackArtist,
                            isPlaying = session.isPlaying,
                            positionMs = session.positionMs,
                            seq = session.seq,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(s.xs)) {
                            Text(
                                text = "Connected Participants (${maxOf(1, state.presenceCount, state.participants.size + 1)})",
                                color = c.textPrimary,
                                style = t.label,
                            )
                            ParticipantChip(name = "${session.hostName} (Host)", isHost = true, isCoHost = false)
                            state.participants.forEach { p ->
                                val isCoHost = p.role == "co_host"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(sh.controlSmall))
                                        .background(c.surfaceSubtle)
                                        .border(1.dp, c.outline, RoundedCornerShape(sh.controlSmall))
                                        .padding(horizontal = s.sm, vertical = s.xs),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(s.xs),
                                    ) {
                                        ParticipantChip(
                                            name = p.displayName,
                                            isHost = false,
                                            isCoHost = isCoHost,
                                        )
                                        if (isCoHost) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(sh.pill))
                                                    .background(c.chipPink)
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                Text(
                                                    text = "Co-Host",
                                                    color = c.brandAccessible,
                                                    style = t.caption,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(s.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Button(
                                            onClick = {
                                                if (isCoHost) onRevokeCoHost(p.participantId)
                                                else onGrantCoHost(p.participantId)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isCoHost) c.chipPink else c.chipLavender,
                                                contentColor = c.textPrimary,
                                            ),
                                            shape = RoundedCornerShape(sh.pill),
                                            modifier = Modifier.height(36.dp),
                                        ) {
                                            Text(
                                                text = if (isCoHost) "Revoke Control" else "Grant Playback Control",
                                                style = t.caption,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onRemoveParticipant(p.participantId) },
                                            shape = RoundedCornerShape(sh.pill),
                                            modifier = Modifier.height(36.dp),
                                        ) {
                                            Text("Remove", color = c.error, style = t.caption)
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onEndSession,
                            enabled = !state.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.error,
                                contentColor = c.onBrandAccessible,
                            ),
                            shape = RoundedCornerShape(sh.pill),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("End Session", style = t.label)
                        }
                    }
                }

                (state.role == TogetherRole.Listener || state.role == TogetherRole.CoHost) && state.session != null -> {
                    val session = state.session
                    val isCoHost = state.role == TogetherRole.CoHost
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surface)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .padding(s.md),
                        verticalArrangement = Arrangement.spacedBy(s.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = if (isCoHost) "CO-HOST WITH ${session.hostName.uppercase()}" else "LISTENING WITH ${session.hostName.uppercase()}",
                                    color = if (isCoHost) c.brandAccessible else c.textSecondary,
                                    style = t.caption,
                                    fontWeight = if (isCoHost) FontWeight.Bold else FontWeight.Normal,
                                )
                                Text(
                                    text = "Room ${session.code}",
                                    color = c.textPrimary,
                                    style = t.title,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(s.xs)) {
                                if (isCoHost) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(sh.pill))
                                            .background(c.chipPink)
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "Co-Host Approved",
                                            color = c.brandAccessible,
                                            style = t.caption,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(sh.pill))
                                        .background(c.chipLavender)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = "${maxOf(1, state.presenceCount, state.participants.size + 1)} in room",
                                        color = c.textPrimary,
                                        style = t.caption,
                                    )
                                }
                            }
                        }

                        SyncedTrackCard(
                            title = session.trackTitle,
                            artist = session.trackArtist,
                            isPlaying = session.isPlaying,
                            positionMs = session.positionMs,
                            seq = session.seq,
                        )

                        if (audioUnlockRequired || (usingEmbedFallback && !session.isPlaying) || (!playbackErrorMessage.isNullOrBlank() && session.isPlaying)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(sh.controlSmall))
                                    .background(c.chipPink)
                                    .border(1.dp, c.brandAccessible.copy(alpha = 0.4f), RoundedCornerShape(sh.controlSmall))
                                    .padding(s.sm),
                                verticalArrangement = Arrangement.spacedBy(s.xs),
                            ) {
                                Text(
                                    text = playbackErrorMessage ?: if (usingEmbedFallback) {
                                        "Tap the YouTube player below to start audio."
                                    } else {
                                        "Browser blocked automatic audio playback (Safari/mobile gesture policy)."
                                    },
                                    color = c.textPrimary,
                                    style = t.caption,
                                )
                                Button(
                                    onClick = onUnlockAudio,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.brandAccessible,
                                        contentColor = c.onBrandAccessible,
                                    ),
                                    shape = RoundedCornerShape(sh.pill),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .semantics { contentDescription = "Tap to Start Listening" },
                                ) {
                                    Text("Tap to Start Listening", style = t.label)
                                }
                            }
                        }

                        Text(
                            text = if (isCoHost) {
                                "Co-Host playback control is active. Play/pause, skip, seek, and track changes sync to everyone in the room."
                            } else {
                                "Playback is controlled by ${session.hostName} or approved Co-Hosts. Track changes, play/pause, and seeks sync automatically."
                            },
                            color = if (isCoHost) c.textPrimary else c.textSecondary,
                            style = t.caption,
                        )

                        OutlinedButton(
                            onClick = onLeaveSession,
                            shape = RoundedCornerShape(sh.pill),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Leave Session", color = c.textPrimary, style = t.label)
                        }
                    }
                }

                else -> {
                    // Entry state: Create or Join
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surface)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .padding(s.md),
                        verticalArrangement = Arrangement.spacedBy(s.sm),
                    ) {
                        Text("Host a Session", color = c.textPrimary, style = t.title)
                        Text(
                            text = if (hasActiveTrack && !activeTrackTitle.isNullOrBlank()) {
                                "Start a room as $userDisplayName with \"$activeTrackTitle\"."
                            } else {
                                "Start a room as $userDisplayName and pick any song to play together."
                            },
                            color = c.textSecondary,
                            style = t.body,
                        )
                        Button(
                            onClick = onCreateSession,
                            enabled = !state.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.brandAccessible,
                                contentColor = c.onBrandAccessible,
                            ),
                            shape = RoundedCornerShape(sh.pill),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .semantics { contentDescription = "Create Listen Together Session" },
                        ) {
                            Text(
                                text = if (state.isBusy) "Creating..." else "Create Session",
                                style = t.label,
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surface)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .padding(s.md),
                        verticalArrangement = Arrangement.spacedBy(s.sm),
                    ) {
                        Text("Join a Session", color = c.textPrimary, style = t.title)
                        Text(
                            text = "Enter the 6-digit code shared by your host.",
                            color = c.textSecondary,
                            style = t.body,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(sh.controlSmall))
                                .background(c.surfaceSubtle)
                                .border(1.dp, c.outline, RoundedCornerShape(sh.controlSmall))
                                .padding(horizontal = s.md),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            BasicTextField(
                                value = codeInput,
                                onValueChange = { raw ->
                                    codeInput = raw.filter { it.isDigit() }.take(6)
                                },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = c.textPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 4.sp,
                                ),
                                cursorBrush = SolidColor(c.brandAccessible),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "6-digit session code" },
                                decorationBox = { inner ->
                                    if (codeInput.isEmpty()) {
                                        Text(
                                            text = "000000",
                                            color = c.textSecondary.copy(alpha = 0.6f),
                                            fontSize = 20.sp,
                                            letterSpacing = 4.sp,
                                        )
                                    }
                                    inner()
                                },
                            )
                        }
                        Button(
                            onClick = { onJoinSession(codeInput) },
                            enabled = !state.isBusy && codeInput.length == 6,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.textPrimary,
                                contentColor = c.onBrandAccessible,
                            ),
                            shape = RoundedCornerShape(sh.pill),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .semantics { contentDescription = "Join Listen Together Session" },
                        ) {
                            Text(
                                text = if (state.isBusy) "Joining..." else "Join Session",
                                style = t.label,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(bottomInsetDp.dp))
        }
    }
}

@Composable
private fun SyncedTrackCard(
    title: String?,
    artist: String?,
    isPlaying: Boolean,
    positionMs: Long,
    seq: Long,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(sh.controlSmall))
            .background(c.surfaceSubtle)
            .border(1.dp, c.outline, RoundedCornerShape(sh.controlSmall))
            .padding(s.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(s.sm),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isPlaying) c.brand else c.chipLavender),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (isPlaying) "▶" else "❚❚",
                color = if (isPlaying) c.onBrand else c.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title ?: "Waiting for host to pick a song",
                color = c.textPrimary,
                style = t.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = artist ?: "No active track yet",
                color = c.textSecondary,
                style = t.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (isPlaying) "Playing" else "Paused",
                color = c.brandAccessible,
                style = t.caption,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${formatSeconds(positionMs / 1000)} • #$seq",
                color = c.textSecondary,
                style = t.caption,
            )
        }
    }
}

@Composable
private fun ParticipantChip(name: String, isHost: Boolean, isCoHost: Boolean = false) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    val t = tokens.typography
    val sh = tokens.shapes
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(sh.pill))
            .background(if (isHost || isCoHost) c.chipPink else c.chipLavender)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (isHost || isCoHost) c.brandAccessible else c.success),
        )
        Text(
            text = name,
            color = c.textPrimary,
            style = t.caption,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun formatSeconds(sec: Long): String {
    val clamped = maxOf(0L, sec)
    val m = clamped / 60
    val s = clamped % 60
    val sStr = if (s < 10) "0$s" else "$s"
    return "$m:$sStr"
}
