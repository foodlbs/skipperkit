package com.skipperkit.service

import com.skipperkit.config.SkipTarget
import com.skipperkit.matching.FakeNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DiscoveryCoordinatorTest {

    /** A minimal tree DiscoveryEngine recognises: single clickable "Skip Intro" node. */
    private fun skipIntroTree() =
        FakeNode(children = listOf(FakeNode(text = "Skip Intro", isClickable = true)))

    @Test
    fun `first call runs discovery and returns candidates`() {
        // Start at 5000ms so the very first call clears the threshold (5000 - 0 >= 5000).
        var time = 5000L
        val coordinator = DiscoveryCoordinator(clock = { time })
        val result = coordinator.maybeDiscover(skipIntroTree())
        assertNotNull(result)
        assertEquals(1, result!!.size)
        assertEquals(SkipTarget.SKIP_INTRO, result.first().target)
    }

    @Test
    fun `second call within 5000ms returns null (throttled)`() {
        var time = 5000L
        val coordinator = DiscoveryCoordinator(clock = { time })
        coordinator.maybeDiscover(skipIntroTree()) // first call at t=5000; lastRunUptimeMs=5000
        time = 9000L // elapsed = 4000ms < 5000ms → throttled
        val result = coordinator.maybeDiscover(skipIntroTree())
        assertNull(result)
    }

    @Test
    fun `call after 5000ms runs again and returns candidates`() {
        var time = 5000L
        val coordinator = DiscoveryCoordinator(clock = { time })
        coordinator.maybeDiscover(skipIntroTree()) // first call at t=5000; lastRunUptimeMs=5000
        time = 10001L // elapsed = 5001ms > 5000ms → runs
        val result = coordinator.maybeDiscover(skipIntroTree())
        assertNotNull(result)
        assertEquals(1, result!!.size)
    }
}
