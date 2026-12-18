package com.anmol.sangeet.web.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.sangeet.web.SafeWebArt
import com.anmol.sangeet.web.theme.LocalSangeet2026Tokens
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLAnchorElement

private const val ANDROID_APK_DOWNLOAD_URL =
    "https://aw431nh1z39xogaf.public.blob.vercel-storage.com/Sangeet-Android.apk?download=1"
private const val WINDOWS_EXE_DOWNLOAD_URL =
    "https://aw431nh1z39xogaf.public.blob.vercel-storage.com/Sangeet-Windows.exe?download=1"

private fun triggerAppDownload(url: String, filename: String) {
    try {
        val anchor = document.createElement("a") as HTMLAnchorElement
        anchor.href = url
        anchor.download = filename
        anchor.rel = "noopener"
        anchor.style.display = "none"
        document.body?.appendChild(anchor)
        anchor.click()
        anchor.remove()
    } catch (_: Throwable) {
        window.open(url, "_blank")
    }
}

@Composable
fun V2026ProfileScreen(
    userName: String?,
    userEmail: String?,
    avatarUrl: String?,
    hasCustomAvatar: Boolean,
    isGuest: Boolean,
    authStatusMessage: String?,
    bitmapCache: MutableMap<String, ImageBitmap?>,
    bottomInsetDp: Int,
    onSignInGoogle: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onSignOut: () -> Unit,
    onUploadAvatar: () -> Unit,
    onResetAvatar: () -> Unit,
    onOpenDevelopers: () -> Unit,
    onOpenListenTogether: () -> Unit,
    onDismissAuthError: () -> Unit,
    onBackHome: () -> Unit,
) {
    val tokens = LocalSangeet2026Tokens.current
    val c = tokens.colors
    var showPlatformDialog by remember { mutableStateOf(false) }
    val t = tokens.typography
    val s = tokens.spacing
    val sh = tokens.shapes

    val isSignedIn = !userName.isNullOrBlank() || !userEmail.isNullOrBlank()
    val displayTitle = userName?.takeIf { it.isNotBlank() }
        ?: if (isGuest) "Guest Listener" else "Welcome to Sangeet"
    val displaySubtitle = userEmail?.takeIf { it.isNotBlank() }
        ?: if (isGuest) "Listening in Guest Mode" else "Sign in with Google to view your account details"
    val initial = (userName?.takeIf { it.isNotBlank() } ?: "S").take(1).uppercase()
    val statusBadge = when {
        isSignedIn -> "GOOGLE ACCOUNT"
        isGuest -> "GUEST MODE"
        else -> "SIGNED OUT"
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
            // Coral pastel profile header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.card))
                    .background(c.brand)
                    .padding(s.md),
                verticalArrangement = Arrangement.spacedBy(s.sm),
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
                            .clickable(onClick = onBackHome)
                            .semantics { contentDescription = "Back to Home" }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Back to Home",
                            color = c.onBrand,
                            style = t.label,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(sh.pill))
                            .background(c.surface.copy(alpha = 0.92f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = statusBadge,
                            color = c.textPrimary,
                            style = t.caption,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.md),
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .border(2.dp, c.onBrand.copy(alpha = 0.85f), CircleShape)
                            .background(c.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!avatarUrl.isNullOrBlank()) {
                            SafeWebArt(
                                title = initial,
                                thumbnailUrl = avatarUrl,
                                bitmapCache = bitmapCache,
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                        } else {
                            Text(
                                text = initial,
                                color = c.brandAccessible,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = displayTitle,
                            color = c.onBrand,
                            style = t.headline,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = displaySubtitle,
                            color = c.onBrand.copy(alpha = 0.92f),
                            style = t.body,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!authStatusMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(sh.controlSmall))
                        .background(c.chipPink)
                        .border(1.dp, c.error.copy(alpha = 0.4f), RoundedCornerShape(sh.controlSmall))
                        .padding(horizontal = s.md, vertical = s.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = authStatusMessage,
                        color = c.error,
                        style = t.body,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Dismiss",
                        color = c.textPrimary,
                        style = t.label,
                        modifier = Modifier
                            .clickable(onClick = onDismissAuthError)
                            .padding(start = s.sm),
                    )
                }
            }

            // Account Access card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.card))
                    .background(c.surface)
                    .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                    .padding(s.md),
                verticalArrangement = Arrangement.spacedBy(s.sm),
            ) {
                Text("Account", color = c.textPrimary, style = t.title)

                if (isSignedIn) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.controlSmall))
                            .background(c.surfaceSubtle)
                            .padding(s.sm),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = userName ?: "Google User",
                            color = c.textPrimary,
                            style = t.label,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                color = c.textSecondary,
                                style = t.caption,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(sh.pill),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .semantics { contentDescription = "Sign out" },
                    ) {
                        Text("Sign out", color = c.error, style = t.label, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = if (isGuest) {
                            "You are currently in Guest Mode. Sign in with Google anytime to link your name and profile picture."
                        } else {
                            "Sign in with your Google account or continue as a guest."
                        },
                        color = c.textSecondary,
                        style = t.body,
                    )
                    Button(
                        onClick = onSignInGoogle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.brandAccessible,
                            contentColor = c.onBrandAccessible,
                        ),
                        shape = RoundedCornerShape(sh.pill),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .semantics { contentDescription = "Sign in with Google" },
                    ) {
                        Text("Sign in with Google", style = t.label)
                    }
                    if (!isGuest) {
                        OutlinedButton(
                            onClick = onContinueAsGuest,
                            shape = RoundedCornerShape(sh.pill),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .semantics { contentDescription = "Continue as Guest" },
                        ) {
                            Text("Continue as Guest", color = c.textPrimary, style = t.label)
                        }
                    }
                }
            }

            // Profile Picture card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.card))
                    .background(c.surface)
                    .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                    .padding(s.md),
                verticalArrangement = Arrangement.spacedBy(s.sm),
            ) {
                Text("Profile Picture", color = c.textPrimary, style = t.title)
                Text(
                    text = if (avatarUrl.isNullOrBlank()) {
                        "No profile picture linked yet. Upload an image to personalize your Home header."
                    } else {
                        "Your profile picture is shown in the Home header and navigation pill."
                    },
                    color = c.textSecondary,
                    style = t.body,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.sm),
                ) {
                    Button(
                        onClick = onUploadAvatar,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.chipLavender,
                            contentColor = c.textPrimary,
                        ),
                        shape = RoundedCornerShape(sh.pill),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text(
                            text = if (avatarUrl.isNullOrBlank()) "Upload Picture" else "Change Picture",
                            style = t.label,
                        )
                    }
                    if (hasCustomAvatar) {
                        OutlinedButton(
                            onClick = onResetAvatar,
                            shape = RoundedCornerShape(sh.pill),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Reset", color = c.textPrimary, style = t.label)
                        }
                    }
                }
            }

            // Shortcuts card (Developers & Listen Together)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.card))
                    .background(c.surface)
                    .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                    .padding(s.md),
                verticalArrangement = Arrangement.spacedBy(s.sm),
            ) {
                Text("More", color = c.textPrimary, style = t.title)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.sm),
                ) {
                    OutlinedButton(
                        onClick = onOpenListenTogether,
                        shape = RoundedCornerShape(sh.pill),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Listen Together", color = c.textPrimary, style = t.label)
                    }
                    OutlinedButton(
                        onClick = onOpenDevelopers,
                        shape = RoundedCornerShape(sh.pill),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Developers", color = c.textPrimary, style = t.label)
                    }
                }
            }

            // Download Sangeet App card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(sh.card))
                    .background(c.surface)
                    .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                    .padding(s.md),
                verticalArrangement = Arrangement.spacedBy(s.sm),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(c.chipPeach),
                        contentAlignment = Alignment.Center,
                    ) {
                        DownloadIcon(
                            tint = c.brandAccessible,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text("Download Sangeet App", color = c.textPrimary, style = t.title)
                        Text(
                            "Install the native app on Android or Windows.",
                            color = c.textSecondary,
                            style = t.body,
                        )
                    }
                }
                Button(
                    onClick = { showPlatformDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.brandAccessible,
                        contentColor = c.onBrandAccessible,
                    ),
                    shape = RoundedCornerShape(sh.pill),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Download App", style = t.label)
                }
            }

            Spacer(modifier = Modifier.height(bottomInsetDp.dp))
        }
    }

    if (showPlatformDialog) {
        AlertDialog(
            onDismissRequest = { showPlatformDialog = false },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            shape = RoundedCornerShape(sh.card),
            title = {
                Text("Choose Your Platform", color = c.textPrimary, style = t.title)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(s.sm)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surfaceSubtle)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .clickable {
                                showPlatformDialog = false
                                triggerAppDownload(ANDROID_APK_DOWNLOAD_URL, "Sangeet-Android.apk")
                            }
                            .padding(s.md),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Android — Download APK", color = c.textPrimary, style = t.label)
                        Text(
                            "Install Sangeet directly on Android devices (ARM64 APK, ~48 MB).",
                            color = c.textSecondary,
                            style = t.body,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(sh.card))
                            .background(c.surfaceSubtle)
                            .border(1.dp, c.outline, RoundedCornerShape(sh.card))
                            .clickable {
                                showPlatformDialog = false
                                triggerAppDownload(WINDOWS_EXE_DOWNLOAD_URL, "Sangeet-Windows.exe")
                            }
                            .padding(s.md),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Windows — Download EXE", color = c.textPrimary, style = t.label)
                        Text(
                            "Desktop installer for Windows 10/11 64-bit (EXE, ~119 MB).",
                            color = c.textSecondary,
                            style = t.body,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlatformDialog = false }) {
                    Text("Close", color = c.textSecondary, style = t.label)
                }
            },
        )
    }
}

@Composable
private fun DownloadIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.11f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cx = size.width * 0.5f
        val topY = size.height * 0.16f
        val tipY = size.height * 0.64f
        val arrowWing = size.width * 0.22f

        // Vertical stem
        drawLine(
            color = tint,
            start = Offset(cx, topY),
            end = Offset(cx, tipY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        // Arrowhead
        drawLine(
            color = tint,
            start = Offset(cx - arrowWing, tipY - arrowWing),
            end = Offset(cx, tipY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(cx + arrowWing, tipY - arrowWing),
            end = Offset(cx, tipY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        // Tray
        val leftX = size.width * 0.18f
        val rightX = size.width * 0.82f
        val trayTopY = size.height * 0.68f
        val trayBottomY = size.height * 0.84f
        drawPath(
            path = androidx.compose.ui.graphics.Path().apply {
                moveTo(leftX, trayTopY)
                lineTo(leftX, trayBottomY)
                lineTo(rightX, trayBottomY)
                lineTo(rightX, trayTopY)
            },
            color = tint,
            style = stroke,
        )
    }
}
