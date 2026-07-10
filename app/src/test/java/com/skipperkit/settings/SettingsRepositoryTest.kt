package com.skipperkit.settings

import com.skipperkit.config.SkipTarget
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRepositoryTest {

    private val netflix = "com.netflix.mediaclient"

    @After
    fun reset() {
        // Restore defaults so tests don't leak state through the singleton.
        SettingsRepository.setMaster(true)
        SettingsRepository.setDiscoverySuggestions(true)
        SettingsRepository.setAppEnabled(netflix, true)
        SettingsRepository.setFeature(netflix, AppFeature.SKIP_INTRO, true)
        SettingsRepository.setFeature(netflix, AppFeature.SKIP_RECAP, true)
        SettingsRepository.setFeature(netflix, AppFeature.AUTO_NEXT, false)
    }

    @Test
    fun `discovery suggestions default on and can be toggled`() {
        assertTrue(SettingsRepository.discoverySuggestionsEnabled())
        SettingsRepository.setDiscoverySuggestions(false)
        assertFalse(SettingsRepository.discoverySuggestionsEnabled())
    }

    @Test
    fun `defaults enable skip features for netflix`() {
        val config = SettingsRepository.configFor(netflix)!!
        assertTrue(config.enabled)
        assertTrue(config.spec(SkipTarget.SKIP_INTRO).viewIds.isNotEmpty())
        assertTrue(config.spec(SkipTarget.SKIP_RECAP).viewIds.isNotEmpty())
    }

    @Test
    fun `master off disables the config`() {
        SettingsRepository.setMaster(false)
        assertFalse(SettingsRepository.configFor(netflix)!!.enabled)
    }

    @Test
    fun `disabling skip intro empties its matchers`() {
        SettingsRepository.setFeature(netflix, AppFeature.SKIP_INTRO, false)
        val config = SettingsRepository.configFor(netflix)!!
        assertTrue(config.spec(SkipTarget.SKIP_INTRO).isEmpty)
        // Skip recap is untouched.
        assertTrue(config.spec(SkipTarget.SKIP_RECAP).viewIds.isNotEmpty())
    }

    @Test
    fun `auto next toggle flows into config`() {
        SettingsRepository.setFeature(netflix, AppFeature.AUTO_NEXT, true)
        assertTrue(SettingsRepository.configFor(netflix)!!.autoNextEnabled)
    }

    @Test
    fun `unknown package returns null`() {
        assertEquals(null, SettingsRepository.configFor("com.unknown.app"))
    }
}
