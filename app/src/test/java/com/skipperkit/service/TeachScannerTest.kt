package com.skipperkit.service

import com.skipperkit.matching.FakeNode
import org.junit.Assert.assertEquals
import org.junit.Test

class TeachScannerTest {
    @Test fun firstSweepInvokesCallback_forEveryClickableNode() {
        var time = 1000L
        val scanner = TeachScanner(clock = { time })
        val root = FakeNode(
            children = listOf(
                FakeNode(text = "one", isClickable = true),
                FakeNode(text = "not clickable"),
                FakeNode(text = "two", isClickable = true),
            ),
        )
        val hits = mutableListOf<String?>()
        scanner.maybeCollect("com.example.app", root, onCandidate = { hits.add(it.text) })
        assertEquals(listOf("one", "two"), hits)
    }

    @Test fun clickableNodeWithNoIdTextOrDesc_isFilteredOut() {
        var time = 1000L
        val scanner = TeachScanner(clock = { time })
        val root = FakeNode(
            children = listOf(
                FakeNode(isClickable = true), // clickable but blank: must be skipped
                FakeNode(text = "   ", isClickable = true), // blank-after-trim: must be skipped
                FakeNode(viewId = "id/keeper", isClickable = true),
            ),
        )
        val hits = mutableListOf<String?>()
        scanner.maybeCollect("com.example.app", root, onCandidate = { hits.add(it.viewId) })
        assertEquals(listOf("id/keeper"), hits)
    }

    @Test fun subsequentSweepWithin1000ms_isThrottled() {
        var time = 1000L
        val scanner = TeachScanner(clock = { time })
        val root = FakeNode(children = listOf(FakeNode(text = "x", isClickable = true)))
        scanner.maybeCollect("com.example.app", root) {}
        val hits = mutableListOf<String?>()
        time = 1500L
        scanner.maybeCollect("com.example.app", root, onCandidate = { hits.add(it.text) })
        assertEquals(0, hits.size)
    }

    @Test fun subsequentSweepAfter1000ms_runsAgain() {
        var time = 1000L
        val scanner = TeachScanner(clock = { time })
        val root = FakeNode(children = listOf(FakeNode(text = "x", isClickable = true)))
        scanner.maybeCollect("com.example.app", root) {}
        val hits = mutableListOf<String?>()
        time = 2001L
        scanner.maybeCollect("com.example.app", root, onCandidate = { hits.add(it.text) })
        assertEquals(1, hits.size)
    }
}
