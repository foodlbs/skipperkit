package com.skipperkit.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.util.Log
import com.skipperkit.matching.Point

/**
 * Adapts a matched Point to a synthesized single-tap gesture. Extracted
 * from SkipAccessibilityService so the service is one class shorter and
 * this can be individually swapped in tests (via a fake service subclass).
 */
internal class GestureDispatcher(private val service: AccessibilityService) {
    fun tap(point: Point, durationMs: Long = TAP_DURATION_MS) {
        val path = Path().apply { moveTo(point.x.toFloat(), point.y.toFloat()) }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val submitted = service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    Log.w(TAG, "Gesture cancelled at ($point)")
                }
            },
            null,
        )
        if (!submitted) Log.w(TAG, "dispatchGesture refused at ($point)")
    }

    companion object {
        private const val TAG = "GestureDispatcher"
        const val TAP_DURATION_MS = 50L
    }
}
