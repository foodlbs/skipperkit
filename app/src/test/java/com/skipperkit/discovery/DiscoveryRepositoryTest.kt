package com.skipperkit.discovery

import com.skipperkit.config.ConfigRepository
import com.skipperkit.config.SkipTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DiscoveryRepositoryTest {

    private val netflix = "com.netflix.mediaclient"

    @Before
    fun reset() {
        DiscoveryRepository.pending.value.forEach { DiscoveryRepository.dismiss(it.key) }
        DiscoveryRepository.restore(emptyList(), emptySet())
        DiscoveryRepository.onApprovedChanged = null
        DiscoveryRepository.onDismissedChanged = null
        ConfigRepository.setDiscovered(emptyList())
        ConfigRepository.setTaughtApps(emptyList())
    }

    private fun introByViewId(id: String) =
        DiscoveredEntry(netflix, SkipTarget.SKIP_INTRO, viewId = id, label = null)

    @Test
    fun `propose adds a pending suggestion`() {
        DiscoveryRepository.propose(introByViewId("a/b"))
        assertEquals(1, DiscoveryRepository.pending.value.size)
    }

    @Test
    fun `propose is idempotent on the same key`() {
        DiscoveryRepository.propose(introByViewId("a/b"))
        DiscoveryRepository.propose(introByViewId("a/b"))
        assertEquals(1, DiscoveryRepository.pending.value.size)
    }

    @Test
    fun `next-episode entry is accepted (the engine vets it upstream)`() {
        DiscoveryRepository.propose(
            DiscoveredEntry(netflix, SkipTarget.NEXT_EPISODE, viewId = "com.x:id/upNextLiteButton", label = null),
        )
        assertEquals(1, DiscoveryRepository.pending.value.size)
    }

    @Test
    fun `approving a next-episode entry merges into the config`() {
        val entry = DiscoveredEntry(netflix, SkipTarget.NEXT_EPISODE, viewId = null, label = "Next Episode")
        DiscoveryRepository.propose(entry)
        DiscoveryRepository.approve(entry.key)
        assertTrue(ConfigRepository.forPackage(netflix)!!.spec(SkipTarget.NEXT_EPISODE).labels.contains("Next Episode"))
    }

    @Test
    fun `approve promotes into the config and clears pending`() {
        var persisted: List<DiscoveredEntry>? = null
        DiscoveryRepository.onApprovedChanged = { persisted = it }
        val entry = introByViewId("com.netflix.mediaclient:id/newSkip")
        DiscoveryRepository.propose(entry)

        DiscoveryRepository.approve(entry.key)

        assertTrue(DiscoveryRepository.pending.value.isEmpty())
        assertTrue(
            ConfigRepository.forPackage(netflix)!!.spec(SkipTarget.SKIP_INTRO).viewIds
                .contains("com.netflix.mediaclient:id/newSkip"),
        )
        assertEquals(1, persisted?.size)
    }

    @Test
    fun `dismiss removes pending and suppresses re-proposal`() {
        val entry = introByViewId("a/b")
        DiscoveryRepository.propose(entry)
        DiscoveryRepository.dismiss(entry.key)
        assertTrue(DiscoveryRepository.pending.value.isEmpty())

        DiscoveryRepository.propose(entry) // same key again
        assertTrue(DiscoveryRepository.pending.value.isEmpty())
    }

    @Test
    fun `restore re-applies approved entries to the config`() {
        DiscoveryRepository.restore(
            approved = listOf(
                DiscoveredEntry(netflix, SkipTarget.SKIP_RECAP, viewId = null, label = "Skip the recap"),
            ),
            dismissed = emptySet(),
        )
        assertTrue(ConfigRepository.forPackage(netflix)!!.spec(SkipTarget.SKIP_RECAP).labels.contains("Skip the recap"))
    }

    @Test
    fun `approved entry is not re-proposed`() {
        val entry = introByViewId("a/b")
        DiscoveryRepository.propose(entry)
        DiscoveryRepository.approve(entry.key)
        DiscoveryRepository.propose(entry)
        assertFalse(DiscoveryRepository.pending.value.any { it.key == entry.key })
    }

    @Test
    fun `addApproved merges imported entries into the config and persists`() {
        var persisted: List<DiscoveredEntry>? = null
        DiscoveryRepository.onApprovedChanged = { persisted = it }
        val pkg = "com.example.player"
        ConfigRepository.setTaughtApps(listOf(pkg))
        val entry = DiscoveredEntry(pkg, SkipTarget.SKIP_INTRO, viewId = "$pkg:id/skip", label = null)

        DiscoveryRepository.addApproved(listOf(entry))

        assertEquals(listOf(entry), DiscoveryRepository.approvedForPackage(pkg))
        assertTrue(ConfigRepository.forPackage(pkg)!!.spec(SkipTarget.SKIP_INTRO).viewIds.contains("$pkg:id/skip"))
        assertEquals(1, persisted?.size)
    }

    @Test
    fun `addApproved on a pending key promotes it to approved and clears it from pending`() {
        val entry = introByViewId("a/b")
        DiscoveryRepository.propose(entry)
        assertEquals(1, DiscoveryRepository.pending.value.size)

        DiscoveryRepository.addApproved(listOf(entry))

        assertEquals(listOf(entry), DiscoveryRepository.approvedForPackage(netflix))
        assertTrue(DiscoveryRepository.pending.value.isEmpty())
    }

    @Test
    fun `addApproved on a dismissed key promotes it to approved`() {
        val entry = introByViewId("a/b")
        DiscoveryRepository.dismiss(entry.key)

        DiscoveryRepository.addApproved(listOf(entry))

        assertEquals(listOf(entry), DiscoveryRepository.approvedForPackage(netflix))
        assertTrue(DiscoveryRepository.pending.value.isEmpty())
    }

    @Test
    fun `addApproved is idempotent and does not re-notify for known keys`() {
        val entry = introByViewId("a/b")
        DiscoveryRepository.addApproved(listOf(entry))
        var notified = false
        DiscoveryRepository.onApprovedChanged = { notified = true }

        DiscoveryRepository.addApproved(listOf(entry))

        assertEquals(1, DiscoveryRepository.approvedForPackage(netflix).size)
        assertFalse(notified)
    }

    @Test
    fun `removeForPackage clears pending, approved, and dismissed for that package`() {
        val hbo = "com.hbo.hbonow"
        val intro = DiscoveredEntry(hbo, SkipTarget.SKIP_INTRO, viewId = "a/b", label = null)
        val recap = DiscoveredEntry(hbo, SkipTarget.SKIP_RECAP, viewId = "c/d", label = null)
        DiscoveryRepository.propose(intro)
        DiscoveryRepository.approve(intro.key)   // intro now approved
        DiscoveryRepository.propose(recap)
        DiscoveryRepository.dismiss(recap.key)   // recap now dismissed

        DiscoveryRepository.removeForPackage(hbo)

        // Both the approved and the dismissed entries are forgotten, so both can be
        // proposed again (neither is suppressed).
        DiscoveryRepository.propose(intro)
        DiscoveryRepository.propose(recap)
        assertEquals(2, DiscoveryRepository.pending.value.size)
    }
}
