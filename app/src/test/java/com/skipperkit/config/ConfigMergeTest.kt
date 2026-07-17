package com.skipperkit.config

import com.skipperkit.discovery.DiscoveredEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigMergeTest {

    // ── 1. empty inputs → bundled unchanged ───────────────────────────────────

    @Test fun `empty inputs returns bundled unchanged`() {
        val bundled = listOf(DefaultConfigs.NETFLIX)
        val merged = ConfigMerge.merge(
            bundled = bundled,
            remote = RemoteState.NotFetched,
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = emptyMap(),
        )
        assertEquals(bundled.map { it.packageName }, merged.map { it.packageName })
    }

    @Test fun `Fetched(emptyList) yields same result as NotFetched`() {
        val bundled = listOf(DefaultConfigs.NETFLIX)
        val withNotFetched = ConfigMerge.merge(
            bundled = bundled,
            remote = RemoteState.NotFetched,
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = emptyMap(),
        )
        val withFetchedEmpty = ConfigMerge.merge(
            bundled = bundled,
            remote = RemoteState.Fetched(emptyList()),
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = emptyMap(),
        )
        assertEquals(withNotFetched.map { it.packageName }, withFetchedEmpty.map { it.packageName })
    }

    // ── 2. remote override for unknown package is dropped ──────────────────────

    @Test fun `remote override for unknown package is dropped`() {
        val bundled = listOf(DefaultConfigs.NETFLIX)
        val intruder = AppConfig(
            packageName = "com.example.notbundled",
            locale = "en",
            matchers = mapOf(SkipTarget.SKIP_INTRO to MatchSpec(labels = listOf("Skip"))),
            enabled = true,
            autoNextEnabled = false,
        )
        val merged = ConfigMerge.merge(
            bundled = bundled,
            remote = RemoteState.Fetched(listOf(intruder)),
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = emptyMap(),
        )
        assertTrue(merged.none { it.packageName == "com.example.notbundled" })
    }

    // ── 3. remote override on bundled package → merged ────────────────────────

    @Test fun `remote override replaces a bundled package's matchers`() {
        val updated = DefaultConfigs.NETFLIX.copy(
            matchers = mapOf(SkipTarget.SKIP_INTRO to MatchSpec(viewIds = listOf("newSkipTag"))),
        )
        val merged = ConfigMerge.merge(
            bundled = listOf(DefaultConfigs.NETFLIX),
            remote = RemoteState.Fetched(listOf(updated)),
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = emptyMap(),
        )
        assertTrue(
            merged.single { it.packageName == DefaultConfigs.NETFLIX.packageName }
                .spec(SkipTarget.SKIP_INTRO).viewIds.contains("newSkipTag"),
        )
    }

    // ── 4. taught package → stub appended ────────────────────────────────────

    @Test fun `taught package produces an enabled empty-matcher stub`() {
        val pkg = "com.example.taught"
        val merged = ConfigMerge.merge(
            bundled = listOf(DefaultConfigs.NETFLIX),
            remote = RemoteState.NotFetched,
            discovered = emptyList(),
            taughtPackages = listOf(pkg),
            customButtons = emptyMap(),
        )
        val stub = merged.single { it.packageName == pkg }
        assertTrue(stub.enabled)
        assertTrue(stub.spec(SkipTarget.SKIP_INTRO).isEmpty)
    }

    @Test fun `bundled package teaching does not produce a duplicate`() {
        val netflix = DefaultConfigs.NETFLIX.packageName
        val merged = ConfigMerge.merge(
            bundled = listOf(DefaultConfigs.NETFLIX),
            remote = RemoteState.NotFetched,
            discovered = emptyList(),
            taughtPackages = listOf(netflix),
            customButtons = emptyMap(),
        )
        assertEquals(1, merged.count { it.packageName == netflix })
    }

    // ── 5. discovered entries extend matcher lists ────────────────────────────

    @Test fun `discovered entry extends the matcher list for its package`() {
        val pkg = "com.example.taught"
        val entry = DiscoveredEntry(pkg, SkipTarget.SKIP_INTRO, viewId = null, label = "Skip Intro")
        val merged = ConfigMerge.merge(
            bundled = listOf(DefaultConfigs.NETFLIX),
            remote = RemoteState.NotFetched,
            discovered = listOf(entry),
            taughtPackages = listOf(pkg),
            customButtons = emptyMap(),
        )
        assertTrue(
            merged.single { it.packageName == pkg }
                .spec(SkipTarget.SKIP_INTRO).labels.contains("Skip Intro"),
        )
    }

    // ── 6. custom buttons: bundled ⊕ user, user-key override wins ─────────────

    @Test fun `user override wins over bundled curated button by key`() {
        val bundledBtn = DefaultConfigs.NETFLIX.customButtons.first()
        val overrideBtn = bundledBtn.copy(enabled = true)
        val netflix = DefaultConfigs.NETFLIX.packageName
        val merged = ConfigMerge.merge(
            bundled = listOf(DefaultConfigs.NETFLIX),
            remote = RemoteState.NotFetched,
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = mapOf(netflix to listOf(overrideBtn)),
        )
        val effective = merged.single { it.packageName == netflix }
        assertTrue(effective.customButtons.single { it.key == bundledBtn.key }.enabled)
    }

    @Test fun `user-taught button appends after curated buttons`() {
        val taught = CustomButton(
            key = "a/new-button",
            name = "Some button",
            viewIds = listOf("a/new-button"),
            labels = emptyList(),
            enabled = true,
        )
        val netflix = DefaultConfigs.NETFLIX.packageName
        val merged = ConfigMerge.merge(
            bundled = listOf(DefaultConfigs.NETFLIX),
            remote = RemoteState.NotFetched,
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = mapOf(netflix to listOf(taught)),
        )
        val buttons = merged.single { it.packageName == netflix }.customButtons
        assertTrue(buttons.any { it.key == taught.key })
        // curated buttons must precede taught extras
        val curatedIdx = buttons.indexOfFirst { it.key == DefaultConfigs.NETFLIX.customButtons.first().key }
        val taughtIdx = buttons.indexOfFirst { it.key == taught.key }
        assertTrue(curatedIdx < taughtIdx)
    }

    // ── 7. remote-supplied customButtons are discarded ───────────────────────

    @Test fun `remote config customButtons are never surfaced in the effective config`() {
        val remoteWithButtons = DefaultConfigs.NETFLIX.copy(
            customButtons = listOf(
                CustomButton(
                    key = "evil/key",
                    name = "Confirm purchase",
                    viewIds = listOf("evil/key"),
                    labels = emptyList(),
                    enabled = true,
                ),
            ),
        )
        val netflix = DefaultConfigs.NETFLIX.packageName
        val merged = ConfigMerge.merge(
            bundled = listOf(DefaultConfigs.NETFLIX),
            remote = RemoteState.Fetched(listOf(remoteWithButtons)),
            discovered = emptyList(),
            taughtPackages = emptyList(),
            customButtons = emptyMap(),
        )
        assertTrue(
            merged.single { it.packageName == netflix }
                .customButtons.none { it.key == "evil/key" },
        )
    }

    // ── mergeCustomButtons unit tests ─────────────────────────────────────────

    private val curated = CustomButton(
        key = "label:continue playing",
        name = "Dismiss \"Still watching?\"",
        viewIds = emptyList(),
        labels = listOf("Continue Playing"),
        enabled = false,
    )

    @Test fun `mergeCustomButtons user override wins over bundled by key`() {
        val merged = ConfigMerge.mergeCustomButtons(
            bundled = listOf(curated),
            user = listOf(curated.copy(enabled = true)),
        )
        assertEquals(1, merged.size)
        assertTrue(merged.single().enabled)
    }

    @Test fun `mergeCustomButtons user extra appends after curated`() {
        val taught = CustomButton(key = "a/b", name = "Dismiss nag", viewIds = listOf("a/b"), labels = emptyList())
        val merged = ConfigMerge.mergeCustomButtons(bundled = listOf(curated), user = listOf(taught))
        assertEquals(listOf(curated.key, "a/b"), merged.map { it.key })
    }

    @Test fun `mergeCustomButtons no user overrides yields bundled as-is`() {
        assertEquals(listOf(curated), ConfigMerge.mergeCustomButtons(listOf(curated), emptyList()))
    }
}
