package com.skipperkit.service

import android.util.Log
import com.skipperkit.discovery.DiscoveryCandidate
import com.skipperkit.discovery.DiscoveryEngine
import com.skipperkit.discovery.HeuristicNextEpisodeClassifier
import com.skipperkit.discovery.NextEpisodeClassifier
import com.skipperkit.matching.NodeView

/**
 * Owns the discovery throttle and raw engine call.
 *
 * Returns null when throttled — caller should return immediately.
 * A discover() failure is logged here and yields emptyList (caller returns on isEmpty).
 * All gating flags, diagnostic logging, and propose logic stay in the service.
 */
internal class DiscoveryCoordinator(
    private val clock: () -> Long,
    private val classifier: NextEpisodeClassifier = HeuristicNextEpisodeClassifier,
) {
    private var lastRunUptimeMs = 0L

    /**
     * Returns null when throttled (caller skips).
     * Otherwise returns the candidates list (possibly empty on engine failure).
     */
    fun maybeDiscover(root: NodeView): List<DiscoveryCandidate>? {
        val now = clock()
        if (now - lastRunUptimeMs < THROTTLE_MS) return null
        lastRunUptimeMs = now
        return try {
            DiscoveryEngine.discover(root, classifier)
        } catch (t: Throwable) {
            Log.w(TAG, "Discovery aborted", t)
            emptyList()
        }
    }

    companion object {
        const val THROTTLE_MS = 5000L
        private const val TAG = "SkipperKitDiscovery"
    }
}
