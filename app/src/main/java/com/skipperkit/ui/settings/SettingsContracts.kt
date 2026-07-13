package com.skipperkit.ui.settings

import com.skipperkit.settings.AppFeature

/* ── Data contract ─────────────────────────────────────────────────────── */

data class ServiceStatus(
    val enabledInSystem: Boolean,   // toggled on in Accessibility settings
    val running: Boolean,           // service currently bound
    val lastActivityText: String?,  // e.g. "2 min ago", null if never
    val healthy: Boolean,           // events seen recently
)

data class CustomButtonUi(val key: String, val name: String, val enabled: Boolean, val isCurated: Boolean = false)

data class AppUiState(
    val packageName: String,
    val displayName: String,        // "Netflix", "Prime Video", "Disney+"
    val enabled: Boolean,
    val skipIntro: Boolean,
    val skipRecap: Boolean,
    val autoNext: Boolean,
    val autoNextSupported: Boolean = true, // false where the app exposes no usable next id (Prime)
    val skipIntroSupported: Boolean = true,
    val skipRecapSupported: Boolean = true,
    val removable: Boolean = false, // true for user-added apps
    val contributable: Boolean = false,
    val customButtons: List<CustomButtonUi> = emptyList(),
)

/** An installable app shown in the "add an app" picker. */
data class InstalledAppUi(val packageName: String, val displayName: String)

/** A skip button SkipperKit discovered that isn't configured yet, awaiting approval. */
data class SuggestionUi(
    val key: String,
    val appName: String,
    val label: String,   // "Skip Intro"
    val detail: String,  // what was matched, e.g. a view-id or visible text
)

data class TeachCandidateUi(val key: String, val viewId: String?, val text: String?)

/** What the user says a taught button is. Skip kinds join the discovery pool. */
enum class TeachKind { SKIP_INTRO, SKIP_RECAP, OTHER }

data class SettingsUiState(
    val masterEnabled: Boolean,
    val service: ServiceStatus,
    val apps: List<AppUiState>,
    val suggestions: List<SuggestionUi> = emptyList(),
    val discoverySuggestionsEnabled: Boolean = true,
    val installedApps: List<InstalledAppUi> = emptyList(),
    val teachArmedPackage: String? = null,
    val teachCandidates: List<TeachCandidateUi> = emptyList(),
)

/* ── Callback contracts ────────────────────────────────────────────────────
 * Grouped so the screen and app card take a handful of value objects instead
 * of ~20 loose lambda parameters. Every callback defaults to a no-op so
 * previews and partial call sites stay terse.
 */

/** Per-app actions an [AppCard] invokes; every one receives the app's packageName. */
data class AppCardCallbacks(
    val onEnabledToggle: (packageName: String, Boolean) -> Unit = { _, _ -> },
    val onFeatureToggle: (packageName: String, AppFeature, Boolean) -> Unit = { _, _, _ -> },
    val onRemove: (packageName: String) -> Unit = {},
    val onExport: (packageName: String) -> Unit = {},
    val onContribute: (packageName: String) -> Unit = {},
    val onTeach: (packageName: String) -> Unit = {},
    val onCustomButtonToggle: (packageName: String, key: String, Boolean) -> Unit = { _, _, _ -> },
    val onCustomButtonRemove: (packageName: String, key: String) -> Unit = { _, _ -> },
)

/**
 * Screen-level actions not owned by a specific app card. Includes the teach
 * SESSION callbacks (cancel/pick): they act on the single armed-teach state the
 * screen holds, not on any one app, even though the card renders their controls.
 */
data class SettingsScreenCallbacks(
    val onMasterToggle: (Boolean) -> Unit = {},
    val onOpenAccessibilitySettings: () -> Unit = {},
    val onDiscoveryToggle: (Boolean) -> Unit = {},
    val onApproveSuggestion: (key: String) -> Unit = {},
    val onDismissSuggestion: (key: String) -> Unit = {},
    val onAddApp: (packageName: String, displayName: String) -> Unit = { _, _ -> },
    val onLoadInstalledApps: () -> Unit = {},
    val onImportApp: (json: String) -> Boolean = { false },
    val onContributeAll: () -> Unit = {},
    val onContributeOfferSend: () -> Unit = {},
    val onContributeOfferDismiss: () -> Unit = {},
    val onTeachCancel: () -> Unit = {},
    val onTeachPick: (candidateKey: String) -> Unit = {},
)
