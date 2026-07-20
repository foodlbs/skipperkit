package com.skipperkit.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.skipperkit.config.CustomButton
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.settings.AppToggles
import com.skipperkit.settings.TaughtApp
import com.skipperkit.settings.UserSettings
import kotlinx.coroutines.flow.first

/**
 * Preferences DataStore persistence (Phase 6): user toggles, the cached remote
 * config JSON, and the remote config URL. User toggles survive process death;
 * remote config is cached so the app works offline after the first successful
 * fetch.
 */
class SettingsStore(private val context: Context) {

    suspend fun loadUserSettings(defaults: UserSettings): UserSettings {
        val prefs = context.dataStore.data.first()
        val master = prefs[MASTER_ENABLED] ?: defaults.masterEnabled
        val discoverySuggestions = prefs[DISCOVERY_SUGGESTIONS] ?: defaults.discoverySuggestions
        val apps = defaults.apps.mapValues { (pkg, d) ->
            AppToggles(
                enabled = prefs[appKey(pkg, "enabled")] ?: d.enabled,
                skipIntro = prefs[appKey(pkg, "skipIntro")] ?: d.skipIntro,
                skipRecap = prefs[appKey(pkg, "skipRecap")] ?: d.skipRecap,
                autoNext = prefs[appKey(pkg, "autoNext")] ?: d.autoNext,
            )
        }
        return UserSettings(masterEnabled = master, apps = apps, discoverySuggestions = discoverySuggestions)
    }

    suspend fun saveUserSettings(settings: UserSettings) {
        context.dataStore.edit { prefs ->
            prefs[MASTER_ENABLED] = settings.masterEnabled
            prefs[DISCOVERY_SUGGESTIONS] = settings.discoverySuggestions
            settings.apps.forEach { (pkg, t) ->
                prefs[appKey(pkg, "enabled")] = t.enabled
                prefs[appKey(pkg, "skipIntro")] = t.skipIntro
                prefs[appKey(pkg, "skipRecap")] = t.skipRecap
                prefs[appKey(pkg, "autoNext")] = t.autoNext
            }
        }
    }

    suspend fun cachedRemoteConfigJson(): String? =
        context.dataStore.data.first()[REMOTE_CONFIG_JSON]

    /** Detached signature stored with the cached config; null for pre-signing caches. */
    suspend fun cachedRemoteConfigSig(): String? =
        context.dataStore.data.first()[REMOTE_CONFIG_SIG]

    /** Version of the last applied config; the floor a fresh config must meet. */
    suspend fun remoteConfigVersion(): Int =
        context.dataStore.data.first()[REMOTE_CONFIG_VERSION] ?: 0

    /**
     * Cache a verified config atomically with its signature and version, so the
     * three can never drift apart (a torn write must not leave JSON without its
     * sig, which the gate would then reject on next startup).
     */
    suspend fun saveRemoteConfig(json: String, sig: String, version: Int) {
        context.dataStore.edit {
            it[REMOTE_CONFIG_JSON] = json
            it[REMOTE_CONFIG_SIG] = sig
            it[REMOTE_CONFIG_VERSION] = version
        }
    }

    suspend fun contributionConsent(): Boolean =
        context.dataStore.data.first()[CONTRIBUTION_CONSENT] ?: false

    suspend fun saveContributionConsent(granted: Boolean) {
        context.dataStore.edit { it[CONTRIBUTION_CONSENT] = granted }
    }

    suspend fun loadDiscovered(): Pair<List<DiscoveredEntry>, Set<String>> {
        val prefs = context.dataStore.data.first()
        val approved = prefs[DISCOVERY_APPROVED]?.let(SettingsStoreCodecs::parseEntries) ?: emptyList()
        val dismissed = prefs[DISCOVERY_DISMISSED]?.let(SettingsStoreCodecs::parseKeys) ?: emptySet()
        return approved to dismissed
    }

    suspend fun saveApprovedDiscovered(entries: List<DiscoveredEntry>) {
        context.dataStore.edit { it[DISCOVERY_APPROVED] = SettingsStoreCodecs.entriesToJson(entries) }
    }

    suspend fun saveDismissedDiscovered(keys: Set<String>) {
        context.dataStore.edit { it[DISCOVERY_DISMISSED] = SettingsStoreCodecs.keysToJson(keys) }
    }

    suspend fun loadTaughtApps(): List<TaughtApp> {
        val json = context.dataStore.data.first()[TAUGHT_APPS] ?: return emptyList()
        return SettingsStoreCodecs.parseTaughtApps(json)
    }

    suspend fun saveTaughtApps(apps: List<TaughtApp>) {
        context.dataStore.edit { it[TAUGHT_APPS] = SettingsStoreCodecs.taughtAppsToJson(apps) }
    }

    suspend fun loadCustomButtons(): Map<String, List<CustomButton>> {
        val json = context.dataStore.data.first()[CUSTOM_BUTTONS] ?: return emptyMap()
        return SettingsStoreCodecs.parseCustomButtons(json)
    }

    suspend fun saveCustomButtons(map: Map<String, List<CustomButton>>) {
        context.dataStore.edit { it[CUSTOM_BUTTONS] = SettingsStoreCodecs.customButtonsToJson(map) }
    }

    companion object {
        /**
         * Default endpoint, served from the SkipperKit project's config repo.
         * Forks should point this at their own trusted HTTPS host. If the fetch
         * fails the app falls back to cached → bundled config.
         */
        const val DEFAULT_REMOTE_CONFIG_URL =
            "https://raw.githubusercontent.com/foodlbs/skipperkit-config/main/config.json"

        /** One-tap contribution endpoint (Supabase edge function). */
        const val CONTRIBUTION_URL =
            "https://jaxzkldvifgmqnoahvom.supabase.co/functions/v1/submit-config"

        private val Context.dataStore by preferencesDataStore(name = "skipperkit_settings")

        private val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        private val DISCOVERY_SUGGESTIONS = booleanPreferencesKey("discovery_suggestions")
        private val REMOTE_CONFIG_JSON = stringPreferencesKey("remote_config_json")
        private val REMOTE_CONFIG_SIG = stringPreferencesKey("remote_config_sig")
        private val REMOTE_CONFIG_VERSION = intPreferencesKey("remote_config_version")
        private val DISCOVERY_APPROVED = stringPreferencesKey("discovery_approved")
        private val DISCOVERY_DISMISSED = stringPreferencesKey("discovery_dismissed")
        private val TAUGHT_APPS = stringPreferencesKey("taught_apps")
        private val CUSTOM_BUTTONS = stringPreferencesKey("custom_buttons")
        private val CONTRIBUTION_CONSENT = booleanPreferencesKey("contribution_consent")

        private fun appKey(packageName: String, feature: String) =
            booleanPreferencesKey("app__${packageName}__$feature")
    }
}
