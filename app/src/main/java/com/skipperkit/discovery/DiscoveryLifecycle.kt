package com.skipperkit.discovery

internal sealed interface DiscoveryLifecycle {
    data class Pending(val entry: DiscoveredEntry) : DiscoveryLifecycle
    data class Approved(val entry: DiscoveredEntry) : DiscoveryLifecycle
    object Dismissed : DiscoveryLifecycle
}
