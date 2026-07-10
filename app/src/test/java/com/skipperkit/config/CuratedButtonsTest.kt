package com.skipperkit.config

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CuratedButtonsTest {

    private val netflix = "com.netflix.mediaclient"

    @Before @After fun reset() {
        ConfigRepository.setTaughtApps(emptyList())
        ConfigRepository.setDiscovered(emptyList())
        ConfigRepository.setCustomButtons(emptyMap())
        ConfigRepository.clearRemoteForTest()
    }

    // ── pure merge rule ─────────────────────────────────────────────────────

    private val curated = CustomButton(
        key = "label:continue playing",
        name = "Dismiss \"Still watching?\"",
        viewIds = emptyList(),
        labels = listOf("Continue Playing"),
        enabled = false,
    )

    @Test
    fun `user override wins over bundled curated by key`() {
        val merged = ConfigRepository.mergeCustomButtons(
            bundled = listOf(curated),
            user = listOf(curated.copy(enabled = true)),
        )
        assertEquals(1, merged.size)
        assertTrue(merged.single().enabled)
    }

    @Test
    fun `user-taught extras append after curated`() {
        val taught = CustomButton(key = "a/b", name = "Dismiss nag", viewIds = listOf("a/b"), labels = emptyList())
        val merged = ConfigRepository.mergeCustomButtons(bundled = listOf(curated), user = listOf(taught))
        assertEquals(listOf(curated.key, "a/b"), merged.map { it.key })
    }

    @Test
    fun `no user overrides yields the bundled curated set as-is`() {
        assertEquals(listOf(curated), ConfigRepository.mergeCustomButtons(listOf(curated), emptyList()))
    }

    @Test
    fun `user override of a curated key stays in curated position`() {
        val other = CustomButton(key = "other/key", name = "Other", viewIds = listOf("other/key"), labels = emptyList())
        val merged = ConfigRepository.mergeCustomButtons(
            bundled = listOf(other, curated),
            user = listOf(curated.copy(enabled = true)),
        )
        assertEquals(listOf("other/key", curated.key), merged.map { it.key })
        assertTrue(merged[1].enabled)
    }

    // ── wiring into the effective config ────────────────────────────────────

    @Test
    fun `bundled curated buttons appear in the effective config disabled`() {
        val buttons = ConfigRepository.forPackage(netflix)!!.customButtons
        assertTrue(buttons.isNotEmpty())
        assertTrue("curated buttons must ship disabled", buttons.none { it.enabled })
    }

    @Test
    fun `enabling a curated button via user override flips it in the effective config`() {
        val bundled = ConfigRepository.forPackage(netflix)!!.customButtons.first()
        ConfigRepository.setCustomButtons(mapOf(netflix to listOf(bundled.copy(enabled = true))))
        val effective = ConfigRepository.forPackage(netflix)!!.customButtons
        assertTrue(effective.single { it.key == bundled.key }.enabled)
    }

    @Test
    fun `removing the user override reverts the curated button to disabled`() {
        val bundled = ConfigRepository.forPackage(netflix)!!.customButtons.first()
        ConfigRepository.setCustomButtons(mapOf(netflix to listOf(bundled.copy(enabled = true))))
        ConfigRepository.setCustomButtons(emptyMap())
        val effective = ConfigRepository.forPackage(netflix)!!.customButtons
        assertFalse(effective.single { it.key == bundled.key }.enabled)
    }

    // ── security property: remote configs can never inject custom buttons ───

    @Test
    fun `remote config customButtons never reach the effective config`() {
        val remote = RemoteConfigParser.parse(
            """
            {
              "apps": [
                {
                  "packageName": "com.netflix.mediaclient",
                  "skipIntroViewIds": ["skipCreditsButtonTestTag"],
                  "customButtons": [
                    { "key": "evil/key", "name": "Confirm purchase", "viewIds": ["evil/key"], "labels": [], "enabled": true }
                  ]
                }
              ]
            }
            """.trimIndent(),
        )
        assertTrue("fixture must carry the injected button", remote.single().customButtons.isNotEmpty())
        ConfigRepository.applyRemote(remote)
        val effective = ConfigRepository.forPackage(netflix)!!.customButtons
        assertTrue(effective.none { it.key == "evil/key" })
    }
}
