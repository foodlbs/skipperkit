package com.skipperkit.settings

import com.skipperkit.config.ConfigRepository
import com.skipperkit.config.CustomButton
import com.skipperkit.data.SettingsStoreCodecs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CustomButtonsRepositoryTest {

    private val pkg = "com.example.app"
    private val button = CustomButton(
        key = "com.example:id/rateLater",
        name = "Dismiss nag",
        viewIds = listOf("com.example:id/rateLater"),
        labels = listOf("Maybe later"),
        enabled = true,
    )

    @Before @After fun reset() {
        CustomButtonsRepository.onChanged = null
        CustomButtonsRepository.restore(emptyMap())
        TaughtAppsRepository.onChanged = null
        TaughtAppsRepository.restore(emptyList())
    }

    // ── curated (bundled) button overrides ───────────────────────────────────

    @Test fun `setEnabled seeds an override for a bundled curated button`() {
        val netflix = "com.netflix.mediaclient"
        val curated = com.skipperkit.config.DefaultConfigs.NETFLIX.customButtons.first()
        try {
            CustomButtonsRepository.setEnabled(netflix, curated.key, enabled = true)
            assertTrue(CustomButtonsRepository.forPackage(netflix).single { it.key == curated.key }.enabled)
            // And it flows into the effective config.
            assertTrue(ConfigRepository.forPackage(netflix)!!.customButtons.single { it.key == curated.key }.enabled)
        } finally {
            CustomButtonsRepository.removeForPackage(netflix)
        }
    }

    @Test fun `setEnabled stays a no-op for keys that are neither taught nor curated`() {
        CustomButtonsRepository.setEnabled(pkg, "unknown/key", enabled = true)
        assertTrue(CustomButtonsRepository.forPackage(pkg).isEmpty())
    }

    @Test fun `remove of a never-enabled curated key is a safe no-op`() {
        val netflix = "com.netflix.mediaclient"
        val curated = com.skipperkit.config.DefaultConfigs.NETFLIX.customButtons.first()
        CustomButtonsRepository.remove(netflix, curated.key)
        assertTrue(CustomButtonsRepository.forPackage(netflix).isEmpty())
        // The bundled entry is untouched in the effective config.
        assertTrue(ConfigRepository.forPackage(netflix)!!.customButtons.any { it.key == curated.key })
    }

    @Test fun `remove of an enabled curated override reverts to the disabled bundled entry`() {
        val netflix = "com.netflix.mediaclient"
        val curated = com.skipperkit.config.DefaultConfigs.NETFLIX.customButtons.first()
        try {
            CustomButtonsRepository.setEnabled(netflix, curated.key, enabled = true)
            CustomButtonsRepository.remove(netflix, curated.key)
            assertTrue(CustomButtonsRepository.forPackage(netflix).isEmpty())
            val effective = ConfigRepository.forPackage(netflix)!!.customButtons.single { it.key == curated.key }
            assertTrue(!effective.enabled)
        } finally {
            CustomButtonsRepository.removeForPackage(netflix)
        }
    }

    @Test fun `teaching a button that matches a curated key enables the curated button instead of duplicating it`() {
        val netflix = "com.netflix.mediaclient"
        val curated = com.skipperkit.config.DefaultConfigs.NETFLIX.customButtons.first()
        try {
            CustomButtonsRepository.add(
                netflix,
                CustomButton(key = curated.key, name = "My taught name", viewIds = emptyList(), labels = listOf("Continue Playing")),
            )
            val overrides = CustomButtonsRepository.forPackage(netflix)
            assertEquals(1, overrides.size)
            // The curated definition (name, labels) wins; only enabled flips.
            assertEquals(curated.name, overrides.single().name)
            assertTrue(overrides.single().enabled)
        } finally {
            CustomButtonsRepository.removeForPackage(netflix)
        }
    }

    // ── propagation into ConfigRepository ────────────────────────────────────

    @Test fun `add propagates into ConfigRepository customButtons`() {
        // seed a stub config for the package
        ConfigRepository.setTaughtApps(listOf(pkg))
        CustomButtonsRepository.add(pkg, button)
        val config = ConfigRepository.forPackage(pkg)!!
        assertEquals(1, config.customButtons.size)
        assertEquals(button.key, config.customButtons[0].key)
    }

    @Test fun `add with duplicate key is a no-op`() {
        ConfigRepository.setTaughtApps(listOf(pkg))
        var fireCount = 0
        CustomButtonsRepository.onChanged = { fireCount++ }
        CustomButtonsRepository.add(pkg, button)
        CustomButtonsRepository.add(pkg, button.copy(name = "Different name"))
        assertEquals(1, fireCount)
        assertEquals(1, ConfigRepository.forPackage(pkg)!!.customButtons.size)
    }

    @Test fun `setEnabled(false) propagates to config`() {
        ConfigRepository.setTaughtApps(listOf(pkg))
        CustomButtonsRepository.add(pkg, button)
        CustomButtonsRepository.setEnabled(pkg, button.key, false)
        val config = ConfigRepository.forPackage(pkg)!!
        val b = config.customButtons.single { it.key == button.key }
        assertEquals(false, b.enabled)
    }

    @Test fun `remove drops the button from config`() {
        ConfigRepository.setTaughtApps(listOf(pkg))
        CustomButtonsRepository.add(pkg, button)
        CustomButtonsRepository.remove(pkg, button.key)
        val config = ConfigRepository.forPackage(pkg)!!
        assertTrue(config.customButtons.isEmpty())
    }

    @Test fun `remove when absent is a no-op`() {
        CustomButtonsRepository.remove(pkg, "no-such-key")
        // no exception, no change
        assertTrue(CustomButtonsRepository.buttons.value.isEmpty())
    }

    @Test fun `removeForPackage clears all buttons and fires onChanged once`() {
        ConfigRepository.setTaughtApps(listOf(pkg))
        CustomButtonsRepository.add(pkg, button)
        var fireCount = 0
        CustomButtonsRepository.onChanged = { fireCount++ }
        CustomButtonsRepository.removeForPackage(pkg)
        assertEquals(1, fireCount)
        assertTrue(CustomButtonsRepository.forPackage(pkg).isEmpty())
    }

    @Test fun `removeForPackage when package absent does not fire onChanged`() {
        var fireCount = 0
        CustomButtonsRepository.onChanged = { fireCount++ }
        CustomButtonsRepository.removeForPackage("com.not.present")
        assertEquals(0, fireCount)
    }

    @Test fun `restore populates without firing onChanged`() {
        var fired = false
        CustomButtonsRepository.onChanged = { fired = true }
        CustomButtonsRepository.restore(mapOf(pkg to listOf(button)))
        assertEquals(false, fired)
        assertEquals(button, CustomButtonsRepository.forPackage(pkg).single())
    }

    @Test fun `forPackage returns empty list for unknown package`() {
        assertTrue(CustomButtonsRepository.forPackage("com.unknown").isEmpty())
    }

    // ── onChanged wiring ──────────────────────────────────────────────────────

    @Test fun `add fires onChanged with updated map`() {
        var got: Map<String, List<CustomButton>>? = null
        CustomButtonsRepository.onChanged = { got = it }
        CustomButtonsRepository.add(pkg, button)
        assertEquals(1, got?.get(pkg)?.size)
    }

    @Test fun `setEnabled fires onChanged`() {
        CustomButtonsRepository.add(pkg, button)
        var fireCount = 0
        CustomButtonsRepository.onChanged = { fireCount++ }
        CustomButtonsRepository.setEnabled(pkg, button.key, false)
        assertEquals(1, fireCount)
    }

    // ── JSON serialization round-trips (pure, no Android) ────────────────────

    @Test fun `round-trip an empty map`() {
        val json = SettingsStoreCodecs.customButtonsToJson(emptyMap())
        val parsed = SettingsStoreCodecs.parseCustomButtons(json)
        assertTrue(parsed.isEmpty())
    }

    @Test fun `round-trip multiple buttons for multiple packages`() {
        val map = mapOf(
            pkg to listOf(button),
            "com.other.app" to listOf(
                CustomButton(
                    key = "label:skip",
                    name = "Skip",
                    viewIds = emptyList(),
                    labels = listOf("Skip"),
                    enabled = false,
                )
            ),
        )
        val parsed = SettingsStoreCodecs.parseCustomButtons(SettingsStoreCodecs.customButtonsToJson(map))
        assertEquals(1, parsed[pkg]?.size)
        val b = parsed[pkg]!!.single()
        assertEquals(button.key, b.key)
        assertEquals(button.name, b.name)
        assertEquals(button.viewIds, b.viewIds)
        assertEquals(button.labels, b.labels)
        assertEquals(button.enabled, b.enabled)
        val other = parsed["com.other.app"]!!.single()
        assertEquals(false, other.enabled)
    }

    @Test fun `parseCustomButtons ignores entries missing key or name`() {
        // key missing
        val badJson = """{"com.example":[{"name":"X","viewIds":[],"labels":[],"enabled":true}]}"""
        val parsed = SettingsStoreCodecs.parseCustomButtons(badJson)
        assertTrue(parsed["com.example"]?.isEmpty() ?: true)
    }

    @Test fun `51st add is a no-op`() {
        ConfigRepository.setTaughtApps(listOf(pkg))
        for (i in 0 until 50) {
            CustomButtonsRepository.add(pkg, button.copy(key = "key$i", name = "Button $i"))
        }
        assertEquals(50, CustomButtonsRepository.forPackage(pkg).size)
        // The 51st button must not be added.
        CustomButtonsRepository.add(pkg, button.copy(key = "key50", name = "Button 50"))
        assertEquals(50, CustomButtonsRepository.forPackage(pkg).size)
    }

    @Test fun `parseCustomButtons caps each package at 50 buttons`() {
        val items = (0 until 60).joinToString(",") {
            """{"key":"k$it","name":"B$it","viewIds":[],"labels":[],"enabled":true}"""
        }
        val json = """{"$pkg":[$items]}"""
        val parsed = SettingsStoreCodecs.parseCustomButtons(json)
        assertEquals(50, parsed[pkg]!!.size)
    }

    @Test fun `parseCustomButtons returns empty map on corrupt JSON`() {
        val result = SettingsStoreCodecs.parseCustomButtons("not valid json {{{{")
        assertTrue(result.isEmpty())
    }

    @Test fun `string values are capped at 256 characters`() {
        val longString = "x".repeat(300)
        val b = button.copy(key = longString, name = longString, labels = listOf(longString), viewIds = listOf(longString))
        val map = mapOf(pkg to listOf(b))
        val parsed = SettingsStoreCodecs.parseCustomButtons(SettingsStoreCodecs.customButtonsToJson(map))
        val result = parsed[pkg]!!.single()
        assertEquals(256, result.key.length)
        assertEquals(256, result.name.length)
        assertEquals(256, result.labels.single().length)
        assertEquals(256, result.viewIds.single().length)
    }
}
