package com.skipperkit.util

import kotlinx.coroutines.CancellationException

/**
 * Run [block] and return its result. If it throws a non-cancellation
 * throwable, invoke [onFailure] and return null. CancellationException
 * always propagates so cooperative cancellation works.
 */
suspend inline fun <T> catchNonCancelling(
    block: suspend () -> T,
    onFailure: (Throwable) -> Unit,
): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (t: Throwable) {
    onFailure(t)
    null
}
