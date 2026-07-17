package com.skipperkit.service

import android.os.SystemClock
import android.os.Trace
import android.util.Log
import java.util.concurrent.atomic.AtomicInteger

/**
 * Compile-out-in-release instrumentation for the accessibility hot path.
 * Every call site is guarded by BuildConfig.PERF_INSTRUMENTATION; when
 * false the entire object is DCE'd.
 *
 * Reads by grabbing 'adb logcat -s SkipperKitPerf' during playback.
 */
internal object InstrumentationCounters {
    const val TAG = "SkipperKitPerf"

    val workerQueueDepth: AtomicInteger = AtomicInteger(0)
    @Volatile var events: Long = 0L
    @Volatile var lastEventUptimeMs: Long = 0L

    /** Called on every accessibility event that passes the package filter. */
    fun recordEvent() {
        events++
        val now = SystemClock.uptimeMillis()
        val prev = lastEventUptimeMs
        lastEventUptimeMs = now
        if (events % 100L == 0L) {
            Log.i(TAG, "events=$events lastGap=${if (prev == 0L) -1 else (now - prev)}ms")
        }
    }

    inline fun tracePass(section: String, block: () -> Unit) {
        Trace.beginSection(section)
        try { block() } finally { Trace.endSection() }
    }

    fun enqueued() { workerQueueDepth.incrementAndGet() }

    fun dequeued() {
        val depth = workerQueueDepth.decrementAndGet()
        if (depth > 5) Log.w(TAG, "workerQueueDepth peak=$depth after dequeue")
    }
}
