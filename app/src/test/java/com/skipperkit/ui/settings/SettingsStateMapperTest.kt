package com.skipperkit.ui.settings

import com.skipperkit.config.AppConfig
import com.skipperkit.config.CustomButton
import com.skipperkit.config.DefaultConfigs
import com.skipperkit.config.MatchSpec
import com.skipperkit.config.SkipTarget
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.settings.AppToggles
import com.skipperkit.settings.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStateMapperTest {

    private val netflix = DefaultConfigs.NETFLIX
    private val settings = UserSettings(
        masterEnabled = true,
        apps = mapOf(
            netflix.packageName to AppToggles(enabled = true, skipIntro = true, skipRecap = false, autoNext = true),
        ),
    )

    @Test
    fun `maps toggles and support flags from config and settings`() {
        val ui = SettingsStateMapper.appUiStates(
            baseConfigs = listOf(netflix),
            userSettings = settings,
            taughtNames = emptyMap(),
            contributable = { false },
        ).single()
        assertEquals("Netflix", ui.displayName)
        assertTrue(ui.enabled)
        assertTrue(ui.skipIntro)
        assertFalse(ui.skipRecap)
        assertTrue(ui.autoNext)
        assertTrue(ui.autoNextSupported)
        assertFalse(ui.removable)
    }

    @Test
    fun `taught apps use their taught name and are removable`() {
        val taught = AppConfig("com.example.app", "en", matchers = emptyMap(), enabled = true, autoNextEnabled = false)
        val ui = SettingsStateMapper.appUiStates(
            baseConfigs = listOf(taught),
            userSettings = UserSettings(masterEnabled = true, apps = emptyMap()),
            taughtNames = mapOf("com.example.app" to "My App"),
            contributable = { true },
        ).single()
        assertEquals("My App", ui.displayName)
        assertTrue(ui.removable)
        assertTrue(ui.contributable)
        assertFalse(ui.skipIntroSupported)
    }

    @Test
    fun `custom buttons carry the curated flag only for bundled keys`() {
        val curatedKey = DefaultConfigs.NETFLIX.customButtons.first().key
        val config = netflix.copy(
            customButtons = netflix.customButtons + CustomButton(
                key = "user/key", name = "Mine", viewIds = listOf("user/key"), labels = emptyList(),
            ),
        )
        val ui = SettingsStateMapper.appUiStates(
            baseConfigs = listOf(config),
            userSettings = settings,
            taughtNames = emptyMap(),
            contributable = { false },
        ).single()
        assertTrue(ui.customButtons.single { it.key == curatedKey }.isCurated)
        assertFalse(ui.customButtons.single { it.key == "user/key" }.isCurated)
    }

    @Test
    fun `bundled apps are never removable`() {
        val ui = SettingsStateMapper.appUiStates(
            baseConfigs = listOf(netflix),
            userSettings = settings,
            taughtNames = emptyMap(),
            contributable = { false },
        ).single()
        assertFalse(ui.removable)
    }

    @Test
    fun `missing toggles fall back to config defaults`() {
        val ui = SettingsStateMapper.appUiStates(
            baseConfigs = listOf(netflix),
            userSettings = UserSettings(masterEnabled = true, apps = emptyMap()),
            taughtNames = emptyMap(),
            contributable = { false },
        ).single()
        assertTrue(ui.enabled)          // config default
        assertFalse(ui.autoNext)        // netflix ships autoNextEnabled = false
    }

    @Test
    fun `suggestions map key name label and detail`() {
        val e = DiscoveredEntry(netflix.packageName, SkipTarget.SKIP_INTRO, viewId = "a/skip", label = null)
        val s = SettingsStateMapper.suggestionUis(listOf(e)).single()
        assertEquals(e.key, s.key)
        assertEquals("Netflix", s.appName)
        assertEquals("Skip Intro", s.label)
        assertEquals("a/skip", s.detail)
    }
}
