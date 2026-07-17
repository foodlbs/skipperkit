package com.skipperkit.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SafeHandlerTest {
    @Test fun tryPost_returnsTrueAndCallsBlock_whenAlive() {
        var invoked = 0
        val posted = mutableListOf<Runnable>()
        val subject = SafeHandler(
            isAlive = { true },
            handler = { r -> posted.add(r); true },
            onDeadPost = { fail("should not report dead") },
        )
        val ok = subject.tryPost("t") { invoked++ }
        assertTrue(ok)
        assertEquals(1, posted.size)
        posted.single().run()
        assertEquals(1, invoked)
    }

    @Test fun tryPost_returnsFalseAndReports_whenDead() {
        val deadReports = mutableListOf<String>()
        var invoked = 0
        val subject = SafeHandler(
            isAlive = { false },
            handler = { fail("should not post"); false },
            onDeadPost = { deadReports.add(it) },
        )
        val ok = subject.tryPost("worker-tag") { invoked++ }
        assertFalse(ok)
        assertEquals(0, invoked)
        assertEquals(listOf("worker-tag"), deadReports)
    }

    @Test fun tryPost_returnsFalseAndReports_whenHandlerRefuses() {
        val deadReports = mutableListOf<String>()
        val subject = SafeHandler(
            isAlive = { true },
            handler = { false },   // handler.post returned false
            onDeadPost = { deadReports.add(it) },
        )
        val ok = subject.tryPost("worker-tag") { fail("block should not run") }
        assertFalse(ok)
        assertEquals(listOf("worker-tag"), deadReports)
    }
}
