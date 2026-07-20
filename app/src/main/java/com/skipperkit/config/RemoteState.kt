package com.skipperkit.config

/**
 * Distinguishes "no remote fetch attempted yet" from "fetch returned an
 * empty list". Both previously collapsed to `remoteOverride: List<AppConfig>
 * = emptyList()`, forcing two redundant empty-guards.
 */
sealed interface RemoteState {
    object NotFetched : RemoteState
    data class Fetched(val configs: List<AppConfig>) : RemoteState
}
