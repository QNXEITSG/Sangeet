package com.anmol.echofy.features.developers

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anmol.echofy.config.CreditsData
import com.anmol.echofy.config.PersonCredits
import com.anmol.echofy.shared.theme.WinterTokens
import com.anmol.echofy.shared.ui.glass.GlassSurface

/**
 * Opens [url] in the external browser; on failure or offline, copies to clipboard and invokes [onToast].
 */
fun openExternalUrlWithFallback(
    context: Context,
    url: String,
    onToast: (String) -> Unit,
) {
    val opened = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.isSuccess

    if (!opened) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Sangeet Link", url))
        }
        onToast("Could not open browser — link copied: $url")
    }
}

/**
 * Route `/developers` screen reading exclusively from [CreditsData].
 *
 * // TODO(integrate): Register `/developers` route in Navigation Compose and Desktop sidebar.
 */
@Composable
fun DeveloperScreen(
    credits: CreditsData,
    appName: String,
    appVersion: String,
    repoUrl: String?,
    onOpenUrl: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenLicenses: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WinterTokens.Colors.BackgroundBrush)
            .verticalScroll(rememberScrollState())
            .padding(WinterTokens.Spacing.Gutter),
        verticalArrangement = Arrangement.spacedBy(WinterTokens.Spacing.Md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text("← Back", color = WinterTokens.Colors.IceHighlight) }
            Text("Developers", style = WinterTokens.Typography.GreetingScript)
        }

        DeveloperCard(person = credits.developer, onOpenUrl = onOpenUrl)
        credits.contributors.forEach { contributor ->
            DeveloperCard(person = contributor, onOpenUrl = onOpenUrl)
        }

        // Render contact email ONLY if configured in credits.json
        credits.contactEmail?.let { email ->
            Text("Contact: $email", style = WinterTokens.Typography.Label)
        }

        GlassSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(WinterTokens.Spacing.Md),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("$appName • v$appVersion", style = WinterTokens.Typography.Label, fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = onCheckForUpdates, modifier = Modifier.fillMaxWidth()) {
                    Text("Check for updates")
                }
                repoUrl?.let { url ->
                    OutlinedButton(onClick = { onOpenUrl(url) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Sangeet on GitHub")
                    }
                }
                OutlinedButton(onClick = onOpenLicenses, modifier = Modifier.fillMaxWidth()) {
                    Text("Open-source licenses")
                }
            }
        }

        Text(
            text = "Made with ♥ by ${credits.brand.name}",
            style = WinterTokens.Typography.Label,
            color = WinterTokens.Colors.TextSecondary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
fun DeveloperCard(
    person: PersonCredits,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WinterTokens.Spacing.Md),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // TODO(integrate): Load GitHub avatar via AssetPipeline/SafeImage for developer, initials fallback for others.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(WinterTokens.Colors.AmberGradientBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(person.name.take(1).uppercase(), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Column {
                    Text(person.name, style = WinterTokens.Typography.CardTitleScript.copy(fontSize = 20.sp))
                    Text(
                        text = person.role.uppercase(),
                        style = WinterTokens.Typography.SectionSmallCaps,
                        color = WinterTokens.Colors.IceHighlight,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                person.github?.let { gh ->
                    OutlinedButton(onClick = { onOpenUrl(gh.url) }) {
                        Text("GitHub (@${gh.handle})", fontSize = 12.sp)
                    }
                }
                person.instagram?.let { ig ->
                    OutlinedButton(onClick = { onOpenUrl(ig.url) }) {
                        Text("Instagram (@${ig.handle})", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

data class LicenseNotice(
    val libraryName: String,
    val licenseName: String,
    val copyrightNotice: String,
)

@Composable
fun LicensesScreen(
    notices: List<LicenseNotice>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(WinterTokens.Colors.BackgroundBrush)
            .verticalScroll(rememberScrollState())
            .padding(WinterTokens.Spacing.Gutter),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text("← Back", color = WinterTokens.Colors.IceHighlight) }
            Text("Open-source licenses", style = WinterTokens.Typography.CardTitleScript)
        }
        notices.forEach { item ->
            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${item.libraryName} (${item.licenseName})", style = WinterTokens.Typography.Label, fontWeight = FontWeight.SemiBold)
                    Text(item.copyrightNotice, style = WinterTokens.Typography.Caption)
                }
            }
        }
    }
}

/**
 * Compact Winter footer at the bottom of Home scroll; reads exclusively from [CreditsData].
 */
@Composable
fun HomeFooter(
    credits: CreditsData,
    appVersion: String,
    onOpenUrl: (String) -> Unit,
    onOpenDevelopers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = WinterTokens.Spacing.Gutter, vertical = WinterTokens.Spacing.Md),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(color = WinterTokens.Colors.GlassBorderEnd)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Made with", style = WinterTokens.Typography.Caption)
            Text("♥", color = WinterTokens.Colors.AmberStart, fontSize = 12.sp)
            Text("by ${credits.brand.name}", style = WinterTokens.Typography.Caption)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            credits.developer.github?.let { gh ->
                FooterLink("GitHub (${gh.handle})") { onOpenUrl(gh.url) }
            }
            credits.developer.instagram?.let { ig ->
                FooterLink("IG (@${ig.handle})") { onOpenUrl(ig.url) }
            }
            credits.contributors.firstOrNull()?.instagram?.let { ig ->
                FooterLink("IG (@${ig.handle})") { onOpenUrl(ig.url) }
            }
            FooterLink("Developers", onOpenDevelopers)
        }
        Text("v$appVersion", style = WinterTokens.Typography.Caption, color = WinterTokens.Colors.TextMuted)
    }
}

@Composable
private fun FooterLink(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = WinterTokens.Typography.Caption, color = WinterTokens.Colors.IceHighlight)
    }
}
