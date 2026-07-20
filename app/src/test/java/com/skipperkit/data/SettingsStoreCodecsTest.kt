package com.skipperkit.data

import com.skipperkit.config.CustomButton
import com.skipperkit.config.SkipTarget
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.settings.TaughtApp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsStoreCodecsTest {

    // ── customButtons ────────────────────────────────────────────────────────

    @Test fun `customButtons round-trip`() {
        val input = mapOf(
            "com.netflix.mediaclient" to listOf(
                CustomButton(key = "k", name = "n", viewIds = listOf("v"), labels = listOf("l"), enabled = true),
            ),
        )
        val parsed = SettingsStoreCodecs.parseCustomButtons(SettingsStoreCodecs.customButtonsToJson(input))
        assertEquals(input, parsed)
    }

    @Test fun `customButtons round-trip multiple apps and buttons`() {
        val input = mapOf(
            "com.netflix.mediaclient" to listOf(
                CustomButton(key = "skip_ads", name = "Skip Ads", viewIds = listOf("id/skipAd"), labels = listOf("Skip Ad"), enabled = true),
                CustomButton(key = "dismiss_rating", name = "Dismiss Rating", viewIds = emptyList(), labels = listOf("Rate"), enabled = false),
            ),
            "com.amazon.avod.thirdpartyclient" to listOf(
                CustomButton(key = "label:skip intro", name = "Skip Intro", viewIds = emptyList(), labels = listOf("Skip Intro"), enabled = true),
            ),
        )
        val parsed = SettingsStoreCodecs.parseCustomButtons(SettingsStoreCodecs.customButtonsToJson(input))
        assertEquals(input, parsed)
    }

    @Test fun `customButtons reads legacy unversioned format`() {
        val legacy = """{"com.netflix.mediaclient":[{"key":"k","name":"n","viewIds":["v"],"labels":["l"],"enabled":true}]}"""
        val parsed = SettingsStoreCodecs.parseCustomButtons(legacy)
        assertEquals(1, parsed["com.netflix.mediaclient"]?.size)
        assertEquals("k", parsed["com.netflix.mediaclient"]?.get(0)?.key)
    }

    @Test fun `customButtons writes version`() {
        val json = SettingsStoreCodecs.customButtonsToJson(emptyMap())
        assertEquals(1, JSONObject(json).optInt("version"))
    }

    @Test fun `customButtons corrupt input yields empty map`() {
        assertEquals(emptyMap<String, List<CustomButton>>(), SettingsStoreCodecs.parseCustomButtons("{not json"))
    }

    @Test fun `customButtons blank input yields empty map`() {
        assertEquals(emptyMap<String, List<CustomButton>>(), SettingsStoreCodecs.parseCustomButtons(""))
    }

    // ── entries ──────────────────────────────────────────────────────────────

    @Test fun `entries round-trip with viewId set`() {
        val input = listOf(
            DiscoveredEntry(
                packageName = "com.netflix.mediaclient",
                target = SkipTarget.SKIP_INTRO,
                viewId = "skipIntroButtonTestTag",
                label = null,
            ),
        )
        assertEquals(input, SettingsStoreCodecs.parseEntries(SettingsStoreCodecs.entriesToJson(input)))
    }

    @Test fun `entries round-trip with label set`() {
        val input = listOf(
            DiscoveredEntry(
                packageName = "com.amazon.avod.thirdpartyclient",
                target = SkipTarget.SKIP_RECAP,
                viewId = null,
                label = "Skip Recap",
            ),
        )
        assertEquals(input, SettingsStoreCodecs.parseEntries(SettingsStoreCodecs.entriesToJson(input)))
    }

    @Test fun `entries round-trip multiple targets`() {
        val input = listOf(
            DiscoveredEntry("com.netflix.mediaclient", SkipTarget.SKIP_INTRO, "skipIntroTag", null),
            DiscoveredEntry("com.netflix.mediaclient", SkipTarget.NEXT_EPISODE, null, "Next Episode"),
        )
        assertEquals(input, SettingsStoreCodecs.parseEntries(SettingsStoreCodecs.entriesToJson(input)))
    }

    @Test fun `entries reads legacy unversioned format`() {
        val legacy = """[{"packageName":"com.netflix.mediaclient","target":"SKIP_INTRO","viewId":"skipIntroButtonTestTag","label":null}]"""
        val parsed = SettingsStoreCodecs.parseEntries(legacy)
        assertEquals(listOf(DiscoveredEntry("com.netflix.mediaclient", SkipTarget.SKIP_INTRO, "skipIntroButtonTestTag", null)), parsed)
    }

    @Test fun `entries writes version`() {
        val json = SettingsStoreCodecs.entriesToJson(emptyList())
        assertEquals(1, JSONObject(json).optInt("version"))
    }

    @Test fun `entries corrupt input yields empty list`() {
        assertEquals(emptyList<DiscoveredEntry>(), SettingsStoreCodecs.parseEntries("{not json"))
    }

    @Test fun `entries blank input yields empty list`() {
        assertEquals(emptyList<DiscoveredEntry>(), SettingsStoreCodecs.parseEntries(""))
    }

    // ── keys ─────────────────────────────────────────────────────────────────

    @Test fun `keys round-trip`() {
        val input = setOf(
            "com.netflix.mediaclient|SKIP_INTRO|skipIntroButtonTestTag",
            "com.amazon.avod|SKIP_RECAP|label:skip recap",
        )
        assertEquals(input, SettingsStoreCodecs.parseKeys(SettingsStoreCodecs.keysToJson(input)))
    }

    @Test fun `keys round-trip empty set`() {
        assertEquals(emptySet<String>(), SettingsStoreCodecs.parseKeys(SettingsStoreCodecs.keysToJson(emptySet())))
    }

    @Test fun `keys reads legacy unversioned format`() {
        val legacy = """["com.netflix.mediaclient|SKIP_INTRO|skipIntroButtonTestTag"]"""
        val parsed = SettingsStoreCodecs.parseKeys(legacy)
        assertEquals(setOf("com.netflix.mediaclient|SKIP_INTRO|skipIntroButtonTestTag"), parsed)
    }

    @Test fun `keys writes version`() {
        val json = SettingsStoreCodecs.keysToJson(emptySet())
        assertEquals(1, JSONObject(json).optInt("version"))
    }

    @Test fun `keys corrupt input yields empty set`() {
        assertEquals(emptySet<String>(), SettingsStoreCodecs.parseKeys("{not json"))
    }

    // ── taughtApps ───────────────────────────────────────────────────────────

    @Test fun `taughtApps round-trip`() {
        val input = listOf(
            TaughtApp("com.netflix.mediaclient", "Netflix"),
            TaughtApp("com.amazon.avod.thirdpartyclient", "Prime Video"),
        )
        assertEquals(input, SettingsStoreCodecs.parseTaughtApps(SettingsStoreCodecs.taughtAppsToJson(input)))
    }

    @Test fun `taughtApps round-trip empty list`() {
        assertEquals(emptyList<TaughtApp>(), SettingsStoreCodecs.parseTaughtApps(SettingsStoreCodecs.taughtAppsToJson(emptyList())))
    }

    @Test fun `taughtApps reads legacy unversioned format`() {
        val legacy = """[{"packageName":"com.netflix.mediaclient","displayName":"Netflix"}]"""
        val parsed = SettingsStoreCodecs.parseTaughtApps(legacy)
        assertEquals(listOf(TaughtApp("com.netflix.mediaclient", "Netflix")), parsed)
    }

    @Test fun `taughtApps writes version`() {
        val json = SettingsStoreCodecs.taughtAppsToJson(emptyList())
        assertEquals(1, JSONObject(json).optInt("version"))
    }

    @Test fun `taughtApps corrupt input yields empty list`() {
        assertEquals(emptyList<TaughtApp>(), SettingsStoreCodecs.parseTaughtApps("{not json"))
    }

    @Test fun `taughtApps blank input yields empty list`() {
        assertEquals(emptyList<TaughtApp>(), SettingsStoreCodecs.parseTaughtApps(""))
    }
}
