package com.anmol.echofy.features.header

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.echofy.shared.theme.WinterTokens
import com.anmol.echofy.shared.ui.glass.GlassSurface
import kotlin.math.abs

/**
 * Top Home header: circular avatar (left), two-line greeting (center-left),
 * search button + notification bell with unread red dot (right).
 */
@Composable
fun ProfileHeader(
    user: CurrentUser,
    hasUnreadNotifications: Boolean,
    isFirstLaunch: Boolean,
    onAvatarClick: () -> Unit,
    onSearchClick: () -> Unit,
    onBellClick: () -> Unit,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = WinterTokens.Spacing.Gutter, vertical = WinterTokens.Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Sm),
    ) {
        AvatarCircle(
            name = user.displayName ?: "Guest",
            onClick = onAvatarClick,
        )

        GreetingText(
            user = user,
            isFirstLaunch = isFirstLaunch,
            onSignInClick = onSignInClick,
            modifier = Modifier.weight(1f),
        )

        IconButton(
            onClick = onSearchClick,
            modifier = Modifier.defaultMinSize(
                minWidth = WinterTokens.Sizes.MinTouchTarget,
                minHeight = WinterTokens.Sizes.MinTouchTarget,
            ),
        ) {
            Text("🔍", fontSize = 18.sp, color = WinterTokens.Colors.TextPrimary)
        }

        NotificationBell(
            hasUnread = hasUnreadNotifications,
            onClick = onBellClick,
        )
    }
}

@Composable
private fun AvatarCircle(
    name: String,
    onClick: () -> Unit,
) {
    // TODO(integrate): Render SafeImage(user.photoUrl) with FallbackArt initials fallback.
    val initials = name.trim().take(1).uppercase().ifEmpty { "S" }
    val palette = listOf(Color(0xFF1DB954), Color(0xFF0EA5E9), Color(0xFFF59E0B), Color(0xFF8B5CF6))
    val bg = palette[abs(name.hashCode()) % palette.size]

    Box(
        modifier = Modifier
            .defaultMinSize(WinterTokens.Sizes.MinTouchTarget, WinterTokens.Sizes.MinTouchTarget)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Open profile menu" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(WinterTokens.Sizes.Avatar)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(bg, bg.copy(alpha = 0.65f)))),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
fun GreetingText(
    user: CurrentUser,
    isFirstLaunch: Boolean,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (user.isGuest && !user.isSessionExpired) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Hello, there",
                    style = WinterTokens.Typography.Label,
                    color = WinterTokens.Colors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Sign in",
                    style = WinterTokens.Typography.Caption,
                    color = WinterTokens.Colors.IceHighlight,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onSignInClick),
                )
            }
        } else {
            val given = user.givenName ?: "Listener"
            Text(
                text = "Hello, $given,",
                style = WinterTokens.Typography.Label,
                color = WinterTokens.Colors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (isFirstLaunch) "Welcome" else "Welcome Back",
            style = WinterTokens.Typography.GreetingScript,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun NotificationBell(
    hasUnread: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .defaultMinSize(WinterTokens.Sizes.MinTouchTarget, WinterTokens.Sizes.MinTouchTarget)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = if (hasUnread) "Notifications, unread items" else "Notifications"
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("🔔", fontSize = 18.sp, color = WinterTokens.Colors.TextPrimary)
        if (hasUnread) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = (-10).dp, y = 10.dp)
                    .clip(CircleShape)
                    .background(WinterTokens.Colors.UnreadDot),
            )
        }
    }
}

@Composable
fun NotificationCenterSheet(
    items: List<InAppNotification>,
    onMarkAllRead: () -> Unit,
    onItemClick: (InAppNotification) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = WinterTokens.Radius.SheetPill, topEnd = WinterTokens.Radius.SheetPill),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WinterTokens.Spacing.Gutter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notifications", style = WinterTokens.Typography.CardTitleScript)
                if (items.any { !it.read }) {
                    TextButton(onClick = onMarkAllRead) {
                        Text("Mark all as read", color = WinterTokens.Colors.IceHighlight)
                    }
                }
            }

            if (items.isEmpty()) {
                Text(
                    "You're all caught up.",
                    style = WinterTokens.Typography.Label,
                    color = WinterTokens.Colors.TextSecondary,
                )
            } else {
                items.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (item.read) Color.Transparent else WinterTokens.Colors.GlassFillMuted)
                            .clickable { onItemClick(item) }
                            .padding(12.dp),
                    ) {
                        Text(item.title, style = WinterTokens.Typography.Label, fontWeight = FontWeight.SemiBold)
                        Text(item.body, style = WinterTokens.Typography.Caption)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSheet(
    user: CurrentUser,
    onOpenDevelopers: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLicenses: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = WinterTokens.Radius.SheetPill, topEnd = WinterTokens.Radius.SheetPill),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WinterTokens.Spacing.Gutter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = user.displayName ?: if (user.isGuest) "Guest Listener" else "Sangeet Listener",
                style = WinterTokens.Typography.CardTitleScript,
            )
            user.email?.let { Text(it, style = WinterTokens.Typography.Caption) }

            OutlinedButton(onClick = onOpenDevelopers, modifier = Modifier.fillMaxWidth()) { Text("Developers") }
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) { Text("Settings") }
            OutlinedButton(onClick = onOpenLicenses, modifier = Modifier.fillMaxWidth()) { Text("Open-source licenses") }

            if (user.isSignedIn) {
                Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
            } else {
                Button(onClick = onSignInWithGoogle, modifier = Modifier.fillMaxWidth()) { Text("Sign in with Google") }
            }
        }
    }
}
