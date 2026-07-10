package com.skipperkit.ui.settings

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
