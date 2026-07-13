package com.skipperkit.config

/**
 * The single decision point for whether a remote config — freshly fetched OR
 * read from the on-disk cache — may be applied. Enforces the signing invariant
 * at *every* startup, not only on live fetch:
 *
 *  1. a signature must be present (an unsigned cache from a pre-signing install,
 *     or a fetch with no `.sig`, is rejected),
 *  2. the signature must verify against the bundled public key, and
 *  3. the config's version must not be older than the last one applied
 *     (rollback/replay of an old but validly-signed config is rejected).
 *
 * Pure and unit-testable; the verifier is injected so tests need no real crypto.
 */
object RemoteConfigGate {

    fun accepts(
        payload: ByteArray,
        signatureB64: String?,
        version: Int,
        versionFloor: Int,
        verify: (ByteArray, String) -> Boolean = ConfigSignature::verify,
    ): Boolean {
        if (signatureB64 == null) return false
        if (!verify(payload, signatureB64)) return false
        if (version < versionFloor) return false
        return true
    }
}
