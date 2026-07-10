package com.skipperkit.config

/**
 * Bundled English defaults, in two tiers:
 *
 *  - **Verified** (Netflix, Prime, Disney+): view-ids captured from a real device
 *    dump with the debug Node Inspector, with text labels as fallback.
 *  - **Label-only** (the rest): no device dump yet, so they match only on the
 *    visible button text. Functional but less robust — view-id verification from
 *    the community is wanted (see CONTRIBUTING). Auto-next is deliberately left
 *    unconfigured for these: without a verified id we can't distinguish an
 *    end-of-episode card from an always-present control-bar button.
 */
object DefaultConfigs {

    val NETFLIX = AppConfig(
        packageName = "com.netflix.mediaclient",
        locale = "en",
        matchers = mapOf(
            // skipCreditsButtonTestTag is the single clickable skip button for
            // Intro / Recap / Credits; verified on device.
            SkipTarget.SKIP_INTRO to MatchSpec(
                viewIds = listOf("skipCreditsButtonTestTag"),
                labels = listOf("Skip Intro", "SKIP INTRO"),
            ),
            SkipTarget.SKIP_RECAP to MatchSpec(
                viewIds = listOf("skipCreditsButtonTestTag"),
                labels = listOf("Skip Recap", "SKIP RECAP"),
            ),
            // Capital-N tag is the end-of-episode card, not the always-present
            // control-bar "Next Ep." (nextEpisodeButtonTestTag). Auto-next off by
            // default until the end-card is verified.
            SkipTarget.NEXT_EPISODE to MatchSpec(
                viewIds = listOf("NextEpisodeButtonTestTag"),
                labels = listOf("Next Episode"),
            ),
        ),
        enabled = true,
        autoNextEnabled = false,
        // Curated dismissal, label-only inference (not device-verified — same
        // discipline as the label-only tier: a wrong label silently never
        // matches). Ships DISABLED; the user opts in per button.
        customButtons = listOf(
            CustomButton(
                key = "label:continue playing",
                name = "Dismiss “Still watching?”",
                viewIds = emptyList(),
                labels = listOf("Continue Playing", "Yes, I'm still watching"),
                enabled = false,
            ),
        ),
    )

    val PRIME = AppConfig(
        packageName = "com.amazon.avod.thirdpartyclient",
        locale = "en",
        matchers = mapOf(
            // Verified on device: the skip button is a Prime "contextualButton" with
            // a stable full test_tag, wrapping a "Skip Intro" text child.
            // A sibling contextualButton_go_ad_free_Button exists — we deliberately
            // match only the skip_* tags so we never tap the ad upsell.
            SkipTarget.SKIP_INTRO to MatchSpec(
                viewIds = listOf(
                    "test_tag:contextualButton_Overlay:contextualButton_Panel:contextualButton_skip_intro_Button",
                ),
                labels = listOf("Skip Intro"),
            ),
            // Recap tag inferred from the skip_intro pattern (recap not captured);
            // the "Skip Recap" text fallback covers it regardless.
            SkipTarget.SKIP_RECAP to MatchSpec(
                viewIds = listOf(
                    "test_tag:contextualButton_Overlay:contextualButton_Panel:contextualButton_skip_recap_Button",
                ),
                labels = listOf("Skip Recap"),
            ),
            // Prime's "Next up" card's clickable container has no view-id and no
            // static label — only the dynamic child text "Next up: <title>". Prefix
            // matching targets that text node; the ancestor walk then clicks the card
            // container. Auto-next stays OFF by default but is now supported.
            SkipTarget.NEXT_EPISODE to MatchSpec(
                labelPrefixes = listOf("Next up:"),
            ),
        ),
        enabled = true,
        autoNextEnabled = false,
    )

    // Verified on device: Disney+ uses native Android view-ids (not Compose
    // testTags), and the clickable node itself carries both the id and the text
    // (no ancestor walk needed). Skip Intro clicked 1x, Skip Recap clicked 2x.
    val DISNEY = AppConfig(
        packageName = "com.disney.disneyplus",
        locale = "en",
        matchers = mapOf(
            SkipTarget.SKIP_INTRO to MatchSpec(
                viewIds = listOf("com.disney.disneyplus:id/skipIntro"),
                labels = listOf("Skip Intro"),
            ),
            SkipTarget.SKIP_RECAP to MatchSpec(
                viewIds = listOf("com.disney.disneyplus:id/skipRecap"),
                labels = listOf("Skip Recap"),
            ),
            // upNextLiteButton is the end-of-episode card's "NEXT EPISODE" button
            // (verified, stable id) — NOT the always-present control-bar
            // id/nextButton "PLAY NEXT". So Disney+ auto-next is genuinely supported
            // via view-id (off by default, but functional when enabled).
            SkipTarget.NEXT_EPISODE to MatchSpec(
                viewIds = listOf("com.disney.disneyplus:id/upNextLiteButton"),
                labels = listOf("Next Episode"),
            ),
        ),
        enabled = true,
        autoNextEnabled = false,
    )

    // ── Label-only tier (unverified — view-id capture wanted) ──────────────
    //
    // Provenance: package names were verified to exist via their Play Store
    // listings (2026-06-09), NOT from a `pm list packages` run on a device with
    // the app installed. Label strings are English-language inference from the
    // verified tier's naming ("Skip Intro"/"Skip Recap"), not captured dumps —
    // a wrong label means the entry silently never matches. Device-verified
    // corrections welcome (see CONTRIBUTING).

    val CRUNCHYROLL = labelOnly(
        packageName = "com.crunchyroll.crunchyroid",
        skipIntroLabels = listOf("Skip Intro", "Skip Opening"),
    )

    val HBO_MAX = labelOnly(packageName = "com.wbd.stream")

    val HULU = labelOnly(packageName = "com.hulu.plus")

    val PARAMOUNT_PLUS = labelOnly(packageName = "com.cbs.app")

    val PEACOCK = labelOnly(packageName = "com.peacocktv.peacockandroid")

    // Apple ships ONE package for phones, tablets, and TV; the "androidtv"
    // substring is Apple's own naming, not the Android TV platform (which
    // stays out of scope). Confirmed via Apple's Feb 2025 Android announcement
    // and the Play listing.
    val APPLE_TV = labelOnly(packageName = "com.apple.atve.androidtv.appletv")

    val ALL: List<AppConfig> = listOf(
        NETFLIX, PRIME, DISNEY,
        CRUNCHYROLL, HBO_MAX, HULU, PARAMOUNT_PLUS, PEACOCK, APPLE_TV,
    )

    private fun labelOnly(
        packageName: String,
        skipIntroLabels: List<String> = listOf("Skip Intro"),
        skipRecapLabels: List<String> = listOf("Skip Recap"),
    ): AppConfig = AppConfig(
        packageName = packageName,
        locale = "en",
        matchers = mapOf(
            SkipTarget.SKIP_INTRO to MatchSpec(labels = skipIntroLabels),
            SkipTarget.SKIP_RECAP to MatchSpec(labels = skipRecapLabels),
        ),
        enabled = true,
        autoNextEnabled = false,
    )

    fun forPackage(packageName: String): AppConfig? =
        ALL.firstOrNull { it.packageName == packageName }

    /**
     * Human names for the bundled apps — the single place they live. Kept out
     * of [AppConfig] deliberately: the remote overlay replaces whole configs,
     * and a displayName field would silently vanish with every remote update.
     */
    private val DISPLAY_NAMES = mapOf(
        "com.netflix.mediaclient" to "Netflix",
        "com.amazon.avod.thirdpartyclient" to "Prime Video",
        "com.disney.disneyplus" to "Disney+",
        "com.crunchyroll.crunchyroid" to "Crunchyroll",
        "com.wbd.stream" to "HBO Max",
        "com.hulu.plus" to "Hulu",
        "com.cbs.app" to "Paramount+",
        "com.peacocktv.peacockandroid" to "Peacock",
        "com.apple.atve.androidtv.appletv" to "Apple TV",
    )

    /** Display name for a bundled package; the package name itself otherwise. */
    fun displayName(packageName: String): String =
        DISPLAY_NAMES[packageName] ?: packageName
}
