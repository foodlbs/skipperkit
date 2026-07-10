package com.skipperkit.config

import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RemoteOverlayTest {

    @Before @After fun reset() {
        ConfigRepository.setTaughtApps(emptyList())
        ConfigRepository.setDiscovered(emptyList())
        ConfigRepository.setCustomButtons(emptyMap())
        ConfigRepository.clearRemoteForTest()
    }

    @Test
    fun `remote config can override a bundled app`() {
        val remote = DefaultConfigs.NETFLIX.copy(
            matchers = mapOf(SkipTarget.SKIP_INTRO to MatchSpec(viewIds = listOf("newSkipTag"))),
        )
        ConfigRepository.applyRemote(listOf(remote))
        assertTrue(
            ConfigRepository.forPackage("com.netflix.mediaclient")!!
                .spec(SkipTarget.SKIP_INTRO).viewIds.contains("newSkipTag"),
        )
    }

    @Test
    fun `remote config cannot add configs for non-bundled packages`() {
        val extra = AppConfig(
            packageName = "com.example.notbundled",
            locale = "en",
            matchers = mapOf(SkipTarget.SKIP_INTRO to MatchSpec(labels = listOf("OK"))),
            enabled = true,
            autoNextEnabled = false,
        )
        ConfigRepository.applyRemote(listOf(DefaultConfigs.NETFLIX, extra))
        assertNull(ConfigRepository.forPackage("com.example.notbundled"))
    }

    @Test
    fun `remote extras apply to packages the user explicitly taught`() {
        // Owner decision 2026-07-10: this is the community-contribution loop —
        // configs merged upstream for a taught app must reach its users.
        val taught = "com.example.taughtapp"
        ConfigRepository.setTaughtApps(listOf(taught))
        val community = AppConfig(
            packageName = taught,
            locale = "en",
            matchers = mapOf(SkipTarget.SKIP_INTRO to MatchSpec(labels = listOf("Skip Intro"))),
            enabled = true,
            autoNextEnabled = false,
        )
        ConfigRepository.applyRemote(listOf(DefaultConfigs.NETFLIX, community))
        assertTrue(
            ConfigRepository.forPackage(taught)!!.spec(SkipTarget.SKIP_INTRO).labels.contains("Skip Intro"),
        )
    }

    @Test
    fun `remote extras for a taught app vanish when the app is removed`() {
        val taught = "com.example.taughtapp"
        ConfigRepository.setTaughtApps(listOf(taught))
        val community = AppConfig(
            packageName = taught,
            locale = "en",
            matchers = mapOf(SkipTarget.SKIP_INTRO to MatchSpec(labels = listOf("Skip Intro"))),
            enabled = true,
            autoNextEnabled = false,
        )
        ConfigRepository.applyRemote(listOf(DefaultConfigs.NETFLIX, community))
        ConfigRepository.setTaughtApps(emptyList())
        assertNull(ConfigRepository.forPackage(taught))
    }
}
