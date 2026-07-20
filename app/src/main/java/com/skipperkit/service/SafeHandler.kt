package com.skipperkit.service

/**
 * Guards Handler.post against a dead HandlerThread.
 *
 * Handler.post silently returns false if its Looper has died, and the
 * calling site cannot tell the difference between "posted" and "silently
 * dropped forever". SafeHandler makes both cases explicit: return false
 * AND invoke onDeadPost with the calling site's tag so a monitor can log
 * or restart the worker.
 */
class SafeHandler(
    private val isAlive: () -> Boolean,
    private val handler: (Runnable) -> Boolean,
    private val onDeadPost: (String) -> Unit,
) {
    fun tryPost(tag: String, block: () -> Unit): Boolean {
        if (!isAlive()) {
            onDeadPost(tag)
            return false
        }
        val posted = handler(Runnable { block() })
        if (!posted) onDeadPost(tag)
        return posted
    }
}
