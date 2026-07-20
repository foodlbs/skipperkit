package com.skipperkit.config

import com.skipperkit.discovery.DiscoveredEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the active *base* configs, composed as **bundled ⊕ remote ⊕ discovered**:
 * the verified [DefaultConfigs], overlaid by a remote/cached config (Phase 6), then
 * overlaid by user-approved discovered identifiers (self-healing). User feature
 * toggles are applied on top of this by
 * [com.skipperkit.settings.SettingsRepository].
 */
object ConfigRepository {

    private var remoteState: RemoteState = RemoteState.NotFetched
    private var discovered: List<DiscoveredEntry> = emptyList()
    private var taughtPackages: List<String> = emptyList()
    private var customButtons: Map<String, List<CustomButton>> = emptyMap()

    private val _configs = MutableStateFlow(DefaultConfigs.ALL)
    val configs: StateFlow<List<AppConfig>> = _configs.asStateFlow()

    fun forPackage(packageName: String): AppConfig? =
        _configs.value.firstOrNull { it.packageName == packageName }

    /** Overlay a remote/cached config; empty input is ignored (a failed fetch can't blank configs). */
    @Synchronized
    fun applyRemote(remote: List<AppConfig>) {
        // Guard kept intentionally: an empty (but validly-signed) remote response must not
        // replace a prior non-empty override with bundled — a failed/empty fetch never blanks
        // existing config.
        if (remote.isEmpty()) return
        remoteState = RemoteState.Fetched(remote)
        recompute()
    }

    /** Replace the set of user-approved discovered identifiers. */
    @Synchronized
    fun setDiscovered(entries: List<DiscoveredEntry>) {
        discovered = entries
        recompute()
    }

    /** Replace the set of user-added (taught) app packages. Each becomes an empty
     *  config stub that discovery then populates. */
    @Synchronized
    fun setTaughtApps(packageNames: List<String>) {
        taughtPackages = packageNames
        recompute()
    }

    /** Replace the per-package user-taught custom buttons. */
    @Synchronized
    fun setCustomButtons(buttons: Map<String, List<CustomButton>>) {
        customButtons = buttons
        recompute()
    }

    private fun recompute() {
        _configs.value = ConfigMerge.merge(
            bundled = DefaultConfigs.ALL,
            remote = remoteState,
            discovered = discovered,
            taughtPackages = taughtPackages,
            customButtons = customButtons,
        )
    }

    /** Test hook: reset remote state to NotFetched, reverting to bundled configs. */
    @Synchronized
    internal fun clearRemoteForTest() {
        remoteState = RemoteState.NotFetched
        recompute()
    }
}
