package com.skipperkit.config

/** The three button kinds SkipperKit acts on, plus user-taught custom buttons. */
enum class SkipTarget {
    SKIP_INTRO,
    SKIP_RECAP,
    NEXT_EPISODE,
    /** A user-taught named button (teach mode). */
    CUSTOM,
}

/** One resolved set of identifiers to search for, derived from [AppConfig]. */
data class Matcher(
    val target: SkipTarget,
    val viewIds: List<String>,
    val labels: List<String>,
    val labelPrefixes: List<String> = emptyList(),
    val customName: String? = null,
)

/**
 * How to find one target: view-ids (preferred, locale-independent), exact
 * labels (case-insensitive fallback), and label prefixes for dynamic text
 * (e.g. Prime's "Next up: <title>"). Empty lists never match.
 */
data class MatchSpec(
    val viewIds: List<String> = emptyList(),
    val labels: List<String> = emptyList(),
    val labelPrefixes: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = viewIds.isEmpty() && labels.isEmpty() && labelPrefixes.isEmpty()

    /**
     * Append a discovered view-id/label, deduplicating; nulls are ignored.
     * [labelPrefixes] are static config — discovery only ever adds ids and labels.
     */
    fun appending(viewId: String?, label: String?): MatchSpec = copy(
        viewIds = viewIds.appendIfPresent(viewId),
        labels = labels.appendIfPresent(label),
    )

    private fun List<String>.appendIfPresent(value: String?): List<String> =
        if (value.isNullOrEmpty() || contains(value)) this else this + value
}

/**
 * Per-app, data-driven configuration. All identifiers live here, never in the
 * matching logic. Each target's identifiers are one [MatchSpec] entry in
 * [matchers] — adding a new button kind is a new map entry, not new fields.
 */
data class AppConfig(
    val packageName: String,
    val locale: String,
    val matchers: Map<SkipTarget, MatchSpec> = emptyMap(),
    val enabled: Boolean,
    val autoNextEnabled: Boolean,
    val customButtons: List<CustomButton> = emptyList(),
) {

    /** Wire-shaped constructor mirroring the config JSON schema field names. */
    constructor(
        packageName: String,
        locale: String,
        skipIntroViewIds: List<String>,
        skipIntroLabels: List<String>,
        skipRecapViewIds: List<String>,
        skipRecapLabels: List<String>,
        nextEpisodeViewIds: List<String>,
        nextEpisodeLabels: List<String>,
        enabled: Boolean,
        autoNextEnabled: Boolean,
        skipIntroLabelPrefixes: List<String> = emptyList(),
        skipRecapLabelPrefixes: List<String> = emptyList(),
        nextEpisodeLabelPrefixes: List<String> = emptyList(),
        customButtons: List<CustomButton> = emptyList(),
    ) : this(
        packageName = packageName,
        locale = locale,
        matchers = mapOf(
            SkipTarget.SKIP_INTRO to MatchSpec(skipIntroViewIds, skipIntroLabels, skipIntroLabelPrefixes),
            SkipTarget.SKIP_RECAP to MatchSpec(skipRecapViewIds, skipRecapLabels, skipRecapLabelPrefixes),
            SkipTarget.NEXT_EPISODE to MatchSpec(nextEpisodeViewIds, nextEpisodeLabels, nextEpisodeLabelPrefixes),
        ),
        enabled = enabled,
        autoNextEnabled = autoNextEnabled,
        customButtons = customButtons,
    )

    fun spec(target: SkipTarget): MatchSpec = matchers[target] ?: EMPTY_SPEC

    /** Whether this config has any identifier for [target]. */
    fun supports(target: SkipTarget): Boolean = !spec(target).isEmpty

    // Derived views of [matchers] under the wire-format field names.
    val skipIntroViewIds: List<String> get() = spec(SkipTarget.SKIP_INTRO).viewIds
    val skipIntroLabels: List<String> get() = spec(SkipTarget.SKIP_INTRO).labels
    val skipIntroLabelPrefixes: List<String> get() = spec(SkipTarget.SKIP_INTRO).labelPrefixes
    val skipRecapViewIds: List<String> get() = spec(SkipTarget.SKIP_RECAP).viewIds
    val skipRecapLabels: List<String> get() = spec(SkipTarget.SKIP_RECAP).labels
    val skipRecapLabelPrefixes: List<String> get() = spec(SkipTarget.SKIP_RECAP).labelPrefixes
    val nextEpisodeViewIds: List<String> get() = spec(SkipTarget.NEXT_EPISODE).viewIds
    val nextEpisodeLabels: List<String> get() = spec(SkipTarget.NEXT_EPISODE).labels
    val nextEpisodeLabelPrefixes: List<String> get() = spec(SkipTarget.NEXT_EPISODE).labelPrefixes

    /**
     * Search order: skip buttons first, then next-episode (only when auto-next
     * is enabled), then user-taught customs. Skip Intro and Skip Recap may share
     * a view-id on some apps (e.g. Netflix's skipCreditsButtonTestTag) — that's
     * fine, the first hit wins and we just click the skip button.
     */
    fun activeMatchers(): List<Matcher> = buildList {
        addSpec(SkipTarget.SKIP_INTRO)
        addSpec(SkipTarget.SKIP_RECAP)
        if (autoNextEnabled) addSpec(SkipTarget.NEXT_EPISODE)
        customButtons.filter { it.enabled }.forEach { b ->
            add(Matcher(SkipTarget.CUSTOM, b.viewIds, b.labels, customName = b.name))
        }
    }

    private fun MutableList<Matcher>.addSpec(target: SkipTarget) {
        val s = matchers[target]?.takeIf { !it.isEmpty } ?: return
        add(Matcher(target, s.viewIds, s.labels, s.labelPrefixes))
    }

    private companion object {
        val EMPTY_SPEC = MatchSpec()
    }
}
