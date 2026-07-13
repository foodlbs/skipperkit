package com.skipperkit

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.skipperkit.config.ConfigRepository
import com.skipperkit.config.DefaultConfigs
import com.skipperkit.config.SkipTarget
import com.skipperkit.data.SettingsStore
import com.skipperkit.discovery.DiscoveryRepository
import com.skipperkit.service.InstalledAppsProvider
import com.skipperkit.service.ServiceRuntime
import com.skipperkit.service.SkipAccessibilityService
import com.skipperkit.config.CustomButton
import com.skipperkit.settings.CustomButtonsRepository
import com.skipperkit.settings.SettingsRepository
import com.skipperkit.settings.TaughtApp
import com.skipperkit.settings.TaughtAppPort
import com.skipperkit.settings.TaughtAppsRepository
import com.skipperkit.teach.TeachModeRepository
import com.skipperkit.ui.settings.AppCardCallbacks
import com.skipperkit.ui.settings.ContributionConsentDialog
import com.skipperkit.ui.settings.InstalledAppUi
import com.skipperkit.ui.settings.SettingsScreenCallbacks
import com.skipperkit.ui.settings.ServiceStatus
import com.skipperkit.ui.settings.SettingsUiState
import com.skipperkit.ui.settings.SettingsStateMapper
import com.skipperkit.ui.settings.SkipperKitSettingsScreen
import com.skipperkit.ui.settings.SkipperKitTheme
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.ui.settings.TeachCandidateUi
import com.skipperkit.ui.settings.TeachKind
import com.skipperkit.ui.settings.TeachNameDialog

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SkipperKitTheme {
                SettingsRoute(
                    onOpenAccessibilitySettings = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingsRoute(onOpenAccessibilitySettings: () -> Unit) {
    val context = LocalContext.current

    val userSettings by SettingsRepository.settings.collectAsState()
    val baseConfigs by ConfigRepository.configs.collectAsState()
    val running by ServiceRuntime.running.collectAsState()
    val lastActivityMs by ServiceRuntime.lastActivityMs.collectAsState()
    val pendingSuggestions by DiscoveryRepository.pending.collectAsState()
    val taughtApps by TaughtAppsRepository.taughtApps.collectAsState()
    val teachArmed by TeachModeRepository.armedPackage.collectAsState()
    val teachCandidates by TeachModeRepository.candidates.collectAsState()
    val customButtonsMap by CustomButtonsRepository.buttons.collectAsState()
    var installed by remember { mutableStateOf(emptyList<InstalledAppUi>()) }
    val provider = remember { InstalledAppsProvider(context) }
    val pickerScope = rememberCoroutineScope()
    val settingsStore = remember { SettingsStore(context) }
    var teachPickKey by remember { mutableStateOf<String?>(null) }
    val contribution = remember { SettingsContribution(context, pickerScope, settingsStore) }

    // Whether the service is enabled in system Accessibility settings can change
    // while we're backgrounded (the user toggles it there), so refresh on RESUME.
    var enabledInSystem by remember { mutableStateOf(isServiceEnabledInSystem(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabledInSystem = isServiceEnabledInSystem(context)
                TeachModeRepository.expireIfStale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val now = System.currentTimeMillis()
    val healthy = running && lastActivityMs != null && now - lastActivityMs!! < HEALTHY_WINDOW_MS

    val taughtNames = taughtApps.associate { it.packageName to it.displayName }

    val apps = SettingsStateMapper.appUiStates(
        baseConfigs = baseConfigs,
        userSettings = userSettings,
        taughtNames = taughtNames,
        contributable = contribution::isContributable,
    )

    val suggestions = SettingsStateMapper.suggestionUis(pendingSuggestions)

    val state = SettingsUiState(
        masterEnabled = userSettings.masterEnabled,
        service = ServiceStatus(
            enabledInSystem = enabledInSystem,
            running = running,
            lastActivityText = lastActivityMs?.let { relativeTime(now - it) },
            healthy = healthy,
        ),
        apps = apps,
        suggestions = suggestions,
        discoverySuggestionsEnabled = userSettings.discoverySuggestions,
        installedApps = installed,
        teachArmedPackage = teachArmed,
        teachCandidates = teachCandidates.map { TeachCandidateUi(it.key, it.viewId, it.text) },
    )

    SkipperKitSettingsScreen(
        state = state,
        contributeOffer = contribution.offerPkg?.let { taughtNames[it] ?: DefaultConfigs.displayName(it) },
        screenCallbacks = SettingsScreenCallbacks(
            onMasterToggle = SettingsRepository::setMaster,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onDiscoveryToggle = SettingsRepository::setDiscoverySuggestions,
            onApproveSuggestion = { key ->
                val pkg = DiscoveryRepository.pending.value.firstOrNull { it.key == key }?.packageName
                DiscoveryRepository.approve(key)
                contribution.offerFor(pkg)
            },
            onDismissSuggestion = DiscoveryRepository::dismiss,
            onAddApp = { pkg, name -> TaughtAppsRepository.add(TaughtApp(pkg, name)) },
            onLoadInstalledApps = {
                val taken = baseConfigs.map { it.packageName }.toSet() + context.packageName
                pickerScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        provider.launchableApps(exclude = taken).map { InstalledAppUi(it.packageName, it.displayName) }
                    }
                    installed = result
                }
            },
            onImportApp = { json ->
                val shared = TaughtAppPort.parse(json)
                if (shared != null) {
                    // Built-ins must not become "taught": that would render them
                    // removable, and removing would wipe their toggles and config.
                    if (DefaultConfigs.forPackage(shared.app.packageName) == null) {
                        TaughtAppsRepository.add(shared.app)
                    }
                    DiscoveryRepository.addApproved(shared.entries)
                    shared.customButtons.forEach { CustomButtonsRepository.add(shared.app.packageName, it) }
                }
                shared != null
            },
            onContributeAll = { contribution.contributeAll(baseConfigs.map { it.packageName }) },
            onContributeOfferSend = contribution::sendOffer,
            onContributeOfferDismiss = contribution::dismissOffer,
            onTeachCancel = { TeachModeRepository.disarm() },
            onTeachPick = { key -> teachPickKey = key },
        ),
        appCallbacks = AppCardCallbacks(
            onEnabledToggle = SettingsRepository::setAppEnabled,
            onFeatureToggle = SettingsRepository::setFeature,
            onRemove = TaughtAppsRepository::remove,
            onExport = { pkg ->
                val app = taughtApps.firstOrNull { it.packageName == pkg } ?: TaughtApp(pkg, DefaultConfigs.displayName(pkg))
                val json = TaughtAppPort.export(app, DiscoveryRepository.approvedForPackage(pkg), customButtonsMap[pkg] ?: emptyList())
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "SkipperKit config: ${app.displayName}")
                    putExtra(Intent.EXTRA_TEXT, json)
                }
                context.startActivity(Intent.createChooser(send, "Share ${app.displayName} config"))
            },
            onContribute = contribution::contribute,
            onTeach = { pkg -> TeachModeRepository.arm(pkg) },
            onCustomButtonToggle = CustomButtonsRepository::setEnabled,
            onCustomButtonRemove = CustomButtonsRepository::remove,
        ),
    )

    contribution.consentPayloads?.let { payloads ->
        ContributionConsentDialog(
            payload = payloads.joinToString("\n\n"),
            onConfirm = contribution::confirmConsent,
            onDismiss = contribution::dismissConsent,
        )
    }

    teachPickKey?.let { key ->
        val candidate = teachCandidates.firstOrNull { it.key == key }
        val armedPkg = teachArmed
        if (candidate == null || armedPkg == null) {
            Toast.makeText(context, "Teach session expired — tap Teach to try again", Toast.LENGTH_SHORT).show()
            teachPickKey = null
        } else {
            TeachNameDialog(
                candidate = TeachCandidateUi(candidate.key, candidate.viewId, candidate.text),
                onConfirm = { kind, name ->
                    when (kind) {
                        TeachKind.OTHER -> CustomButtonsRepository.add(
                            armedPkg,
                            CustomButton(
                                key = candidate.key,
                                name = name,
                                viewIds = listOfNotNull(candidate.viewId),
                                labels = if (candidate.viewId == null) listOfNotNull(candidate.text) else emptyList(),
                            ),
                        )
                        else -> {
                            val target = if (kind == TeachKind.SKIP_INTRO) SkipTarget.SKIP_INTRO else SkipTarget.SKIP_RECAP
                            DiscoveryRepository.addApproved(
                                listOf(
                                    DiscoveredEntry(
                                        packageName = armedPkg,
                                        target = target,
                                        viewId = candidate.viewId,
                                        label = if (candidate.viewId == null) candidate.text else null,
                                    ),
                                ),
                            )
                            // Taught a shareable skip button — offer to send it upstream.
                            contribution.offerFor(armedPkg)
                        }
                    }
                    TeachModeRepository.disarm()
                    teachPickKey = null
                },
                onDismiss = { teachPickKey = null },
            )
        }
    }
}

private const val HEALTHY_WINDOW_MS = 5 * 60 * 1000L

private fun relativeTime(ageMs: Long): String = when {
    ageMs < 60_000 -> "just now"
    ageMs < 3_600_000 -> "${ageMs / 60_000} min ago"
    else -> "${ageMs / 3_600_000} hr ago"
}

private fun isServiceEnabledInSystem(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val component = ComponentName(context, SkipAccessibilityService::class.java).flattenToString()
    return enabled.split(':').any { it.equals(component, ignoreCase = true) }
}
