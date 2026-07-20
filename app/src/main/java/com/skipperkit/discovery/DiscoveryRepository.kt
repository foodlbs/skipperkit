package com.skipperkit.discovery

import com.skipperkit.config.ConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds discovery state: entries awaiting the user's decision ([pending]), entries
 * the user approved ([approved], merged into [ConfigRepository] so the deterministic
 * engine acts on them), and entries the user dismissed (suppressed forever).
 *
 * The service only ever [propose]s; it never auto-applies. Approval is the
 * confirm-once gate. Persistence is handled by the caller (SkipperApp) via the
 * snapshot/restore hooks.
 */
object DiscoveryRepository {

    private val stateByKey = LinkedHashMap<String, DiscoveryLifecycle>()
    private val _pending = MutableStateFlow<List<DiscoveredEntry>>(emptyList())
    val pending: StateFlow<List<DiscoveredEntry>> = _pending.asStateFlow()

    /** Listener invoked whenever the approved set changes, so it can be persisted. */
    var onApprovedChanged: ((List<DiscoveredEntry>) -> Unit)? = null
    var onDismissedChanged: ((Set<String>) -> Unit)? = null

    private fun recomputePending() {
        _pending.value = stateByKey.values
            .filterIsInstance<DiscoveryLifecycle.Pending>()
            .map { it.entry }
    }

    private fun approvedEntries(): List<DiscoveredEntry> =
        stateByKey.values.filterIsInstance<DiscoveryLifecycle.Approved>().map { it.entry }

    private fun dismissedKeys(): Set<String> =
        stateByKey.filterValues { it is DiscoveryLifecycle.Dismissed }.keys.toSet()

    /**
     * A newly observed candidate. Ignored if already approved, dismissed, or
     * pending. Next-episode candidates reach here only after the DiscoveryEngine
     * has vetted them as end-of-episode cards (never the control-bar button).
     */
    @Synchronized
    fun propose(entry: DiscoveredEntry) {
        if (stateByKey.containsKey(entry.key)) return
        stateByKey[entry.key] = DiscoveryLifecycle.Pending(entry)
        recomputePending()
    }

    @Synchronized
    fun approve(key: String) {
        val curr = stateByKey[key] as? DiscoveryLifecycle.Pending ?: return
        stateByKey[key] = DiscoveryLifecycle.Approved(curr.entry)
        recomputePending()
        ConfigRepository.setDiscovered(approvedEntries())
        onApprovedChanged?.invoke(approvedEntries())
    }

    @Synchronized
    fun dismiss(key: String) {
        if (stateByKey[key] !is DiscoveryLifecycle.Dismissed) {
            stateByKey[key] = DiscoveryLifecycle.Dismissed
            recomputePending()
            onDismissedChanged?.invoke(dismissedKeys())
        }
    }

    @Synchronized
    fun approvedForPackage(packageName: String): List<DiscoveredEntry> =
        stateByKey.values
            .filterIsInstance<DiscoveryLifecycle.Approved>()
            .filter { it.entry.packageName == packageName }
            .map { it.entry }

    /**
     * Merge externally shared entries straight into the approved set (the import
     * path — the user's explicit import action is the consent). Dedupes by key.
     */
    @Synchronized
    fun addApproved(entries: List<DiscoveredEntry>) {
        var changed = false
        entries.forEach { e ->
            if (stateByKey[e.key] !is DiscoveryLifecycle.Approved) {
                stateByKey[e.key] = DiscoveryLifecycle.Approved(e)
                changed = true
            }
        }
        if (!changed) return
        recomputePending()
        ConfigRepository.setDiscovered(approvedEntries())
        onApprovedChanged?.invoke(approvedEntries())
    }

    @Synchronized
    fun removeForPackage(packageName: String) {
        var approvedRemoved = false
        var dismissedRemoved = false
        val toRemove = mutableListOf<String>()
        for ((key, state) in stateByKey) {
            when (state) {
                is DiscoveryLifecycle.Pending ->
                    if (state.entry.packageName == packageName) toRemove += key
                is DiscoveryLifecycle.Approved ->
                    if (state.entry.packageName == packageName) { approvedRemoved = true; toRemove += key }
                is DiscoveryLifecycle.Dismissed ->
                    if (key.startsWith("$packageName|")) { dismissedRemoved = true; toRemove += key }
            }
        }
        toRemove.forEach { stateByKey.remove(it) }
        recomputePending()
        if (approvedRemoved) {
            ConfigRepository.setDiscovered(approvedEntries())
            onApprovedChanged?.invoke(approvedEntries())
        }
        if (dismissedRemoved) onDismissedChanged?.invoke(dismissedKeys())
    }

    /** Re-hydrate persisted decisions on startup (before wiring listeners). */
    @Synchronized
    fun restore(approved: List<DiscoveredEntry>, dismissed: Set<String>) {
        stateByKey.clear()
        approved.forEach { stateByKey[it.key] = DiscoveryLifecycle.Approved(it) }
        dismissed.forEach { stateByKey[it] = DiscoveryLifecycle.Dismissed }
        recomputePending()
        ConfigRepository.setDiscovered(approvedEntries())
    }
}
