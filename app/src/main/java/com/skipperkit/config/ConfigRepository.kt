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

    private var remoteOverride: List<AppConfig> = emptyList()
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
        if (remote.isEmpty()) return
        remoteOverride = remote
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
        val base = overlayRemote(DefaultConfigs.ALL, remoteOverride, taughtPackages)
        val withTaught = base + taughtPackages
            .filter { pkg -> base.none { it.packageName == pkg } }
            .map { stubConfig(it) }
        val withDiscovered = applyDiscovered(withTaught, discovered)
        _configs.value = withDiscovered.map { config ->
            // Bundled curated buttons come from DefaultConfigs, never from the
            // (possibly remote-overlaid) config — a remote config can NOT
            // inject custom buttons; only bundled data and the user's own
            // taught/override buttons ever reach the effective config.
            val bundled = DefaultConfigs.forPackage(config.packageName)?.customButtons ?: emptyList()
            config.copy(
                customButtons = mergeCustomButtons(bundled, customButtons[config.packageName] ?: emptyList()),
            )
        }
    }

    /**
     * Bundled curated buttons ⊕ the user's buttons: a user entry overrides the
     * curated one with the same key (e.g. flipping enabled); taught extras
     * append after the curated set.
     */
    internal fun mergeCustomButtons(bundled: List<CustomButton>, user: List<CustomButton>): List<CustomButton> {
        if (bundled.isEmpty()) return user
        return (bundled.associateBy { it.key } + user.associateBy { it.key }).values.toList()
    }

    /** Test hook: drop any applied remote override (applyRemote ignores empty input by design). */
    @Synchronized
    internal fun clearRemoteForTest() {
        remoteOverride = emptyList()
        recompute()
    }

    private fun stubConfig(packageName: String): AppConfig = AppConfig(
        packageName = packageName,
        locale = "en",
        matchers = emptyMap(),
        enabled = true,
        autoNextEnabled = false,
    )

    /**
     * Remote entries may override the bundled apps, and additionally apply to
     * packages the user has explicitly taught (that's how community-contributed
     * configs reach taught apps). Entries for any other package are dropped —
     * they were always inert (never in the event filter), and a compromised
     * config host must not be able to pre-stage configs for apps the user
     * never chose to automate.
     */
    private fun overlayRemote(
        bundled: List<AppConfig>,
        remote: List<AppConfig>,
        taught: List<String>,
    ): List<AppConfig> {
        if (remote.isEmpty()) return bundled
        val remoteByPkg = remote.associateBy { it.packageName }
        val ordered = bundled.map { remoteByPkg[it.packageName] ?: it }
        val taughtExtras = remote.filter { r ->
            r.packageName in taught && bundled.none { it.packageName == r.packageName }
        }
        return ordered + taughtExtras
    }

    private fun applyDiscovered(base: List<AppConfig>, entries: List<DiscoveredEntry>): List<AppConfig> {
        if (entries.isEmpty()) return base
        val byPkg = entries.groupBy { it.packageName }
        return base.map { config ->
            val forPkg = byPkg[config.packageName] ?: return@map config
            var c = config
            for (e in forPkg) {
                // Custom buttons are managed separately via CustomButtonsRepository.
                // NEXT_EPISODE entries are end-of-episode cards only (vetted by the
                // engine) and stay gated at runtime by the per-app auto-next toggle.
                if (e.target == SkipTarget.CUSTOM) continue
                c = c.copy(
                    matchers = c.matchers + (e.target to c.spec(e.target).appending(e.viewId, e.label)),
                )
            }
            c
        }
    }
}
