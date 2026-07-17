package com.skipperkit.config

import android.util.Log
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Detached-signature verification for the remote config: ECDSA P-256 over the
 * exact config bytes, signature fetched from `<configUrl>.sig` as base64 DER.
 *
 * This makes the maintainer's signing key the trust anchor for remote config —
 * a compromised config host, CDN, or TLS interception can no longer produce a
 * payload the app will accept. The private key is handled like the release
 * keystore: local file / CI secret, never committed (see SECURITY.md).
 *
 * Forks must replace [PUBLIC_KEY_B64] with their own key, the same way they
 * replace `SettingsStore.DEFAULT_REMOTE_CONFIG_URL`.
 *
 * P-256/SHA256withECDSA rather than Ed25519: Ed25519 only enters Android's
 * JCA at API 33, and minSdk is 24.
 */
@OptIn(ExperimentalEncodingApi::class)
object ConfigSignature {

    private const val TAG = "ConfigSignature"

    /** X.509 SubjectPublicKeyInfo, base64 — the skipperkit-config signing key. */
    const val PUBLIC_KEY_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEYET9iacjaZkB6PtvWWmN9/lmLMZYIabOSKY94P/QG966J37dRzsn/R5ZZbWbSanmszOSnZ0+9M5yD5UEmmv3Vg=="

    /** True when [signatureB64] is a valid signature of [payload] by [publicKeyB64]. Never throws. */
    fun verify(
        payload: ByteArray,
        signatureB64: String,
        publicKeyB64: String = PUBLIC_KEY_B64,
    ): Boolean = try {
        // CLI base64 wraps at 76 chars; Kotlin's decoder is strict RFC 4648,
        // so strip ALL whitespace, not just the ends.
        val key = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(Base64.decode(publicKeyB64.filterNot(Char::isWhitespace))))
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(key)
            update(payload)
            verify(Base64.decode(signatureB64.filterNot(Char::isWhitespace)))
        }
    } catch (t: GeneralSecurityException) {
        Log.e(TAG, "Signature verification failed", t)
        false
    } catch (t: IllegalArgumentException) {
        Log.e(TAG, "Malformed signature or key encoding", t)
        false
    }

    /** Sanity check used by tests to pin that the bundled constant parses. */
    internal fun isWellFormedPublicKey(publicKeyB64: String): Boolean = try {
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.decode(publicKeyB64.filterNot(Char::isWhitespace))))
        true
    } catch (t: Throwable) {
        false
    }
}
