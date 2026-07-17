package com.skipperkit.config

import com.skipperkit.discovery.DiscoveredEntry

/**
 * Pure merge of the four config sources into the effective per-app configs.
 * State is passed in; nothing is captured from a repository.
 */
object ConfigMerge {

    fun merge(
        bundled: List<AppConfig>,
        remote: RemoteState,
        discovered: List<DiscoveredEntry>,
        taughtPackages: List<String>,
        customButtons: Map<String, List<CustomButton>>,
    ): List<AppConfig> {
        val base = when (remote) {
            is RemoteState.NotFetched -> bundled
            is RemoteState.Fetched -> overlayRemote(bundled, remote.configs, taughtPackages)
        }
        val withTaught = base + taughtPackages
            .filter { pkg -> base.none { it.packageName == pkg } }
            .map { stubConfig(it) }
        val withDiscovered = applyDiscovered(withTaught, discovered)
        return withDiscovered.map { config ->
            // Bundled curated buttons come from DefaultConfigs, never from the
            // (possibly remote-overlaid) config — a remote config can NOT
            // inject custom buttons; only bundled data and the user's own
            // taught/override buttons ever reach the effective config.
            val bundledButtons = DefaultConfigs.forPackage(config.packageName)?.customButtons ?: emptyList()
            config.copy(
                customButtons = mergeCustomButtons(bundledButtons, customButtons[config.packageName] ?: emptyList()),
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
