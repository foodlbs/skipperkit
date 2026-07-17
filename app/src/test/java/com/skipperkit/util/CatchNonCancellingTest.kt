package com.skipperkit.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class CatchNonCancellingTest {
    @Test fun returnsResult_onSuccess() = runBlocking {
        val logged = mutableListOf<Throwable>()
        val result = catchNonCancelling({ 42 }, onFailure = { logged.add(it) })
        assertEquals(42, result)
        assertEquals(0, logged.size)
    }

    @Test fun returnsNullAndCallsOnFailure_onOrdinaryException() = runBlocking {
        val logged = mutableListOf<Throwable>()
        val result = catchNonCancelling<Int>({ throw IllegalStateException("boom") }, onFailure = { logged.add(it) })
        assertNull(result)
        assertEquals(1, logged.size)
        assertEquals("boom", logged.single().message)
    }

    @Test(expected = CancellationException::class)
    fun reThrowsCancellation() = runBlocking {
        catchNonCancelling<Int>({ throw CancellationException("cancelled") }, onFailure = { fail("must not log cancellation") })
        Unit
    }
}
