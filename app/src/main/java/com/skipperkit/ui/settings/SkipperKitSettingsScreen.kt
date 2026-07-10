package com.skipperkit.ui.settings

import com.skipperkit.settings.AppFeature
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ════════════════════════════════════════════════════════════════════════
 *  SkipperKit — Settings screen
 *  Stateless composables driven by hoisted state + sample @Preview.
 *  Material 3 (Material You), dark-theme-first, light supported.
 *  Translated from the Claude Design handoff (SkipperKit Settings.html).
 * ════════════════════════════════════════════════════════════════════════ */

/* ════════════════════════════════════════════════════════════════════════
 *  Screen
 * ════════════════════════════════════════════════════════════════════════ */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkipperKitSettingsScreen(
    state: SettingsUiState,
    onMasterToggle: (Boolean) -> Unit,
    onAppEnabledToggle: (packageName: String, Boolean) -> Unit,
    onFeatureToggle: (packageName: String, feature: AppFeature, Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier,
    onApproveSuggestion: (String) -> Unit = {},
    onDismissSuggestion: (String) -> Unit = {},
    onDiscoveryToggle: (Boolean) -> Unit = {},
    onRemoveApp: (packageName: String) -> Unit = {},
    onAddApp: (packageName: String, displayName: String) -> Unit = { _, _ -> },
    onLoadInstalledApps: () -> Unit = {},
    onExportApp: (packageName: String) -> Unit = {},
    onImportApp: (json: String) -> Boolean = { false },
    onContributeApp: (packageName: String) -> Unit = {},
    contributeOffer: String? = null,
    onContributeOfferSend: () -> Unit = {},
    onContributeOfferDismiss: () -> Unit = {},
    onContributeAll: () -> Unit = {},
    onTeachApp: (packageName: String) -> Unit = {},
    onTeachCancel: () -> Unit = {},
    onTeachPick: (candidateKey: String) -> Unit = {},
    onCustomButtonToggle: (packageName: String, key: String, Boolean) -> Unit = { _, _, _ -> },
    onCustomButtonRemove: (packageName: String, key: String) -> Unit = { _, _ -> },
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "SkipperKit",
                        fontWeight = FontWeight.Medium,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item("status") {
                StatusCard(
                    service = state.service,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                )
            }

            item("master") {
                MasterSwitchCard(
                    checked = state.masterEnabled,
                    onCheckedChange = onMasterToggle,
                )
            }

            if (state.suggestions.isNotEmpty()) {
                item("suggestions-label") { SectionLabel("Suggestions") }
                items(state.suggestions, key = { "sug-${it.key}" }) { suggestion ->
                    SuggestionCard(
                        suggestion = suggestion,
                        onApprove = { onApproveSuggestion(suggestion.key) },
                        onDismiss = { onDismissSuggestion(suggestion.key) },
                    )
                }
            }

            if (contributeOffer != null) {
                item("contribute-offer") {
                    ContributeOfferCard(
                        appName = contributeOffer,
                        onSend = onContributeOfferSend,
                        onDismiss = onContributeOfferDismiss,
                    )
                }
            }

            item("section") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Apps")
                    Spacer(Modifier.weight(1f))
                    if (state.apps.any { it.contributable }) {
                        TextButton(onClick = onContributeAll) { Text("Contribute all") }
                    }
                }
            }

            items(state.apps, key = { it.packageName }) { app ->
                AppCard(
                    app = app,
                    masterEnabled = state.masterEnabled,
                    onAppEnabledToggle = onAppEnabledToggle,
                    onFeatureToggle = onFeatureToggle,
                    onRemoveApp = onRemoveApp,
                    onExportApp = onExportApp,
                    onContributeApp = onContributeApp,
                    onTeachApp = onTeachApp,
                    teachActive = app.packageName == state.teachArmedPackage,
                    teachCandidates = state.teachCandidates,
                    onTeachCancel = onTeachCancel,
                    onTeachPick = onTeachPick,
                    onCustomButtonToggle = onCustomButtonToggle,
                    onCustomButtonRemove = onCustomButtonRemove,
                )
            }

            item("add-app") {
                AddAppCard(
                    installed = state.installedApps,
                    onExpand = onLoadInstalledApps,
                    onPick = onAddApp,
                    onImport = onImportApp,
                )
            }

            item("general-label") { SectionLabel("General") }
            item("discovery-toggle") {
                ToggleRowCard(
                    title = "Suggest new skip buttons",
                    subtitle = "Notice skip buttons SkipperKit isn't configured for and offer to use them",
                    checked = state.discoverySuggestionsEnabled,
                    onCheckedChange = onDiscoveryToggle,
                )
            }
        }
    }
}

/* ── Generic single-toggle settings card ───────────────────────────────── */

@Composable
private fun ToggleRowCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = cs.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.width(16.dp))
            SkipperSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

/* ── Small uppercase section label. ────────────────────────────────────── */

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp),
    )
}

/* ── Discovery suggestion card ─────────────────────────────────────────── */

@Composable
private fun SuggestionCard(
    suggestion: SuggestionUi,
    onApprove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                "Found a \"${suggestion.label}\" button in ${suggestion.appName}",
                color = cs.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Not in your config yet. Start using it?",
                color = cs.onSurfaceVariant,
                fontSize = 12.5.sp,
            )
            Text(
                suggestion.detail,
                color = cs.onSurfaceVariant,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onApprove) { Text("Use it") }
                OutlinedButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
    }
}

@Composable
private fun ContributeOfferCard(appName: String, onSend: () -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                "Send this $appName button to the project?",
                color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium,
            )
            Text(
                "Everyone gets the fix after maintainer review. Sends only the button id/label, " +
                    "app version, and language — nothing about what you watch.",
                color = cs.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onSend) { Text("Send") }
                OutlinedButton(onClick = onDismiss) { Text("Not now") }
            }
        }
    }
}

/* ── Status card — the most prominent element. Three visual states. ─────── */

@Composable
private fun StatusCard(
    service: ServiceStatus,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val isOn = service.enabledInSystem && service.running
    if (!isOn) ServiceOffCard(onOpenAccessibilitySettings) else ServiceOnCard(service)
}

@Composable
private fun ServiceOffCard(onOpenAccessibilitySettings: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    ElevatedCard(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = cs.errorContainer),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusGlyph(
                    icon = Icons.Outlined.GppMaybe,
                    tint = cs.error,
                    container = Color.Black.copy(alpha = 0.22f),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        "SERVICE OFF",
                        color = cs.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        "Not running",
                        color = cs.onErrorContainer,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "SkipperKit needs the accessibility service to work. " +
                    "It can't be turned on automatically.",
                color = cs.onErrorContainer,
                fontSize = 15.sp,
                lineHeight = 21.sp,
            )

            Spacer(Modifier.height(18.dp))
            FilledTonalButton(
                onClick = onOpenAccessibilitySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cs.error,
                    contentColor = cs.errorContainer,
                ),
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Open Accessibility settings", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(16.dp))
            Row {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = cs.onErrorContainer.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Some phones require enabling Restricted settings first before the toggle becomes available.",
                    color = cs.onErrorContainer.copy(alpha = 0.85f),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun ServiceOnCard(service: ServiceStatus) {
    val sem = LocalSkipperSemanticColors.current
    ElevatedCard(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = sem.successContainer),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusGlyph(
                    icon = Icons.Outlined.GppGood,
                    tint = sem.success,
                    container = Color.Black.copy(alpha = 0.18f),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        "SERVICE ACTIVE",
                        color = sem.success,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        "Running & protected",
                        color = sem.onSuccessContainer,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            // Subtle health line — healthy vs. "no events" warning.
            val healthy = service.healthy
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (healthy) Color.Black.copy(alpha = 0.16f) else sem.warningContainer,
                        shape = RoundedCornerShape(16.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = if (healthy) Icons.Outlined.Bolt else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (healthy) sem.success else sem.warning,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (healthy) {
                        "Last activity: ${service.lastActivityText ?: "—"}"
                    } else {
                        "No events seen — open a supported app to test."
                    },
                    color = if (healthy) sem.onSuccessContainer else sem.onWarningContainer,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}

@Composable
private fun StatusGlyph(
    icon: ImageVector,
    tint: Color,
    container: Color,
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(container, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
    }
}

/* ── Master enable switch ──────────────────────────────────────────────── */

@Composable
private fun MasterSwitchCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val container = if (checked) cs.secondaryContainer else cs.surfaceContainerHigh
    val titleColor = if (checked) cs.onSecondaryContainer else cs.onSurface
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Enable SkipperKit", color = titleColor, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Master switch for every supported app",
                    color = cs.onSurfaceVariant,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.width(16.dp))
            SkipperSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun AddAppCard(
    installed: List<InstalledAppUi>,
    onExpand: () -> Unit,
    onPick: (String, String) -> Unit,
    onImport: (String) -> Boolean = { false },
) {
    val cs = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    var importOpen by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text("Add an app", color = cs.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(
                "Adding lets SkipperKit read this app's on-screen text to find skip buttons. " +
                    "It never captures video or sends anything off-device. Manage anytime.",
                color = cs.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = { open = true; onExpand() }) { Text("Choose an app") }
                TextButton(onClick = { importOpen = true }) { Text("Import shared") }
            }
            if (importOpen) {
                ImportAppDialog(
                    onImport = onImport,
                    onClose = { importOpen = false },
                )
            }
            if (open) {
                Spacer(Modifier.height(8.dp))
                installed.forEach { app ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(app.packageName, app.displayName); open = false }
                            .padding(vertical = 12.dp),
                    ) {
                        Text(app.displayName, color = cs.onSurface, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

/* ── Switch with M3 checkmark thumb ────────────────────────────────────── */

@Composable
internal fun SkipperSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else null,
    )
}

/* ════════════════════════════════════════════════════════════════════════
 *  Preview — service OFF + populated 3-app list
 * ════════════════════════════════════════════════════════════════════════ */

private val sampleApps = listOf(
    AppUiState(
        packageName = "com.netflix.mediaclient",
        displayName = "Netflix",
        enabled = true, skipIntro = true, skipRecap = true, autoNext = false,
    ),
    AppUiState(
        packageName = "com.amazon.avod.thirdpartyclient",
        displayName = "Prime Video",
        enabled = true, skipIntro = true, skipRecap = false, autoNext = false,
        autoNextSupported = false,
    ),
    AppUiState(
        packageName = "com.disney.disneyplus",
        displayName = "Disney+",
        enabled = false, skipIntro = true, skipRecap = true, autoNext = true,
    ),
)

@Preview(name = "Settings · Service OFF", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun SettingsScreenOffPreview() {
    SkipperKitTheme(darkTheme = true) {
        Surface {
            SkipperKitSettingsScreen(
                state = SettingsUiState(
                    masterEnabled = true,
                    service = ServiceStatus(
                        enabledInSystem = false,
                        running = false,
                        lastActivityText = null,
                        healthy = false,
                    ),
                    apps = sampleApps,
                ),
                onMasterToggle = {},
                onAppEnabledToggle = { _, _ -> },
                onFeatureToggle = { _, _, _ -> },
                onOpenAccessibilitySettings = {},
            )
        }
    }
}

@Preview(name = "Settings · Service ON (healthy)", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun SettingsScreenOnPreview() {
    SkipperKitTheme(darkTheme = true) {
        Surface {
            SkipperKitSettingsScreen(
                state = SettingsUiState(
                    masterEnabled = true,
                    service = ServiceStatus(
                        enabledInSystem = true,
                        running = true,
                        lastActivityText = "2 min ago",
                        healthy = true,
                    ),
                    apps = sampleApps,
                ),
                onMasterToggle = {},
                onAppEnabledToggle = { _, _ -> },
                onFeatureToggle = { _, _, _ -> },
                onOpenAccessibilitySettings = {},
            )
        }
    }
}

@Preview(name = "Settings · Light", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun SettingsScreenLightPreview() {
    SkipperKitTheme(darkTheme = false) {
        Surface {
            SkipperKitSettingsScreen(
                state = SettingsUiState(
                    masterEnabled = true,
                    service = ServiceStatus(
                        enabledInSystem = true,
                        running = true,
                        lastActivityText = null,
                        healthy = false,
                    ),
                    apps = sampleApps,
                ),
                onMasterToggle = {},
                onAppEnabledToggle = { _, _ -> },
                onFeatureToggle = { _, _, _ -> },
                onOpenAccessibilitySettings = {},
            )
        }
    }
}
