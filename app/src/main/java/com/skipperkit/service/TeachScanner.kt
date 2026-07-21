package com.skipperkit.service

import com.skipperkit.matching.NodeView
import com.skipperkit.matching.TreeSearch

/**
 * Throttled sweep collecting clickable candidates for the teach flow.
 * Called from the service worker thread. State (last-sweep timestamp)
 * is intentionally local so the service class does not carry it.
 */
internal class TeachScanner(private val clock: () -> Long) {
    private var lastSweepUptimeMs = 0L

    /**
     * [packageName] is not read: the throttle is global (one sweep at a time
     * across all apps), matching the single timestamp this replaced. It stays
     * in the signature for call-site readability and so a future per-package
     * throttle needs no call-site changes.
     */
    fun maybeCollect(packageName: String, root: NodeView, onCandidate: (NodeView) -> Unit) {
        val now = clock()
        if (now - lastSweepUptimeMs < THROTTLE_MS) return
        lastSweepUptimeMs = now
        TreeSearch.forEach(root) { node ->
            if (node.isClickable && (!node.viewId.isNullOrBlank() || !node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank())) {
                onCandidate(node)
            }
        }
    }

    companion object {
        const val THROTTLE_MS = 1000L
    }
}
