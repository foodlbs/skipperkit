package com.skipperkit.config

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConfigGateTest {

    private val bytes = """{"version":3,"apps":[]}""".toByteArray(Charsets.UTF_8)
    private val good: (ByteArray, String) -> Boolean = { _, _ -> true }
    private val bad: (ByteArray, String) -> Boolean = { _, _ -> false }

    @Test fun `rejects a missing signature (unsigned or pre-signing cache)`() {
        assertFalse(RemoteConfigGate.accepts(bytes, signatureB64 = null, version = 3, versionFloor = 0, verify = good))
    }

    @Test fun `rejects an invalid signature`() {
        assertFalse(RemoteConfigGate.accepts(bytes, "sig", version = 3, versionFloor = 0, verify = bad))
    }

    @Test fun `accepts a valid signature at or above the version floor`() {
        assertTrue(RemoteConfigGate.accepts(bytes, "sig", version = 3, versionFloor = 3, verify = good))
        assertTrue(RemoteConfigGate.accepts(bytes, "sig", version = 5, versionFloor = 3, verify = good))
    }

    @Test fun `rejects a validly-signed but older config (rollback)`() {
        assertFalse(RemoteConfigGate.accepts(bytes, "sig", version = 2, versionFloor = 3, verify = good))
    }

    @Test fun `first-ever config passes the default floor of zero`() {
        assertTrue(RemoteConfigGate.accepts(bytes, "sig", version = 0, versionFloor = 0, verify = good))
        assertTrue(RemoteConfigGate.accepts(bytes, "sig", version = 1, versionFloor = 0, verify = good))
    }

    @Test fun `signature is checked before version (invalid old config fails closed)`() {
        assertFalse(RemoteConfigGate.accepts(bytes, "sig", version = 9, versionFloor = 0, verify = bad))
    }
}
