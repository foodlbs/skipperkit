package com.skipperkit.ui.settings

import com.skipperkit.config.AppConfig
import com.skipperkit.config.DefaultConfigs
import com.skipperkit.config.SkipTarget
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.settings.UserSettings

/**
 * Pure mapping from domain state to the screen's UI models. No singletons, no
 * Android types — everything arrives as parameters so the mapping is
 * unit-testable and SettingsRoute stays a thin wiring layer.
 */
internal object SettingsStateMapper {

    fun appUiStates(
        baseConfigs: List<AppConfig>,
        userSettings: UserSettings,
        taughtNames: Map<String, String>,
        contributable: (String) -> Boolean,
    ): List<AppUiState> = baseConfigs.map { base ->
        val toggles = userSettings.apps[base.packageName]
        AppUiState(
            packageName = base.packageName,
            displayName = taughtNames[base.packageName] ?: DefaultConfigs.displayName(base.packageName),
            enabled = toggles?.enabled ?: base.enabled,
            skipIntro = toggles?.skipIntro ?: true,
            skipRecap = toggles?.skipRecap ?: true,
            autoNext = toggles?.autoNext ?: base.autoNextEnabled,
            autoNextSupported = base.supports(SkipTarget.NEXT_EPISODE),
            skipIntroSupported = base.supports(SkipTarget.SKIP_INTRO),
            skipRecapSupported = base.supports(SkipTarget.SKIP_RECAP),
            removable = base.packageName in taughtNames,
            contributable = contributable(base.packageName),
            // Merged view: bundled curated buttons (disabled until opted in)
            // plus the user's taught buttons and overrides.
            customButtons = run {
                val curatedKeys = DefaultConfigs.forPackage(base.packageName)
                    ?.customButtons?.map { it.key }?.toSet() ?: emptySet()
                base.customButtons.map {
                    CustomButtonUi(it.key, it.name, it.enabled, isCurated = it.key in curatedKeys)
                }
            },
        )
    }

    fun suggestionUis(pending: List<DiscoveredEntry>): List<SuggestionUi> = pending.map { e ->
        SuggestionUi(
            key = e.key,
            appName = DefaultConfigs.displayName(e.packageName),
            label = e.displayLabel,
            detail = e.viewId ?: e.label.orEmpty(),
        )
    }
}
