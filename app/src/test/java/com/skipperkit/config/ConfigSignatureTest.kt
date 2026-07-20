package com.skipperkit.config

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigSignatureTest {

    private val payload = """{"version":1,"apps":[]}""".toByteArray(Charsets.UTF_8)

    private fun keyPair(): KeyPair =
        KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()

    private fun sign(payload: ByteArray, pair: KeyPair): String {
        val sig = Signature.getInstance("SHA256withECDSA").apply {
            initSign(pair.private)
            update(payload)
        }
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    private fun publicKeyB64(pair: KeyPair): String =
        Base64.getEncoder().encodeToString(pair.public.encoded)

    @Test
    fun `accepts a valid signature`() {
        val pair = keyPair()
        assertTrue(ConfigSignature.verify(payload, sign(payload, pair), publicKeyB64(pair)))
    }

    @Test
    fun `accepts a 76-char-wrapped signature as CLI base64 produces`() {
        // openssl/coreutils base64 wraps at 76 chars with newlines; the
        // decoder must tolerate that (this is how published .sig files look
        // if signed without -A).
        val pair = keyPair()
        val raw = Signature.getInstance("SHA256withECDSA").apply {
            initSign(pair.private)
            update(payload)
        }.sign()
        val wrapped = Base64.getMimeEncoder(76, "\n".toByteArray()).encodeToString(raw)
        assertTrue(wrapped.contains("\n"))
        assertTrue(ConfigSignature.verify(payload, wrapped, publicKeyB64(pair)))
    }

    @Test
    fun `rejects a tampered payload`() {
        val pair = keyPair()
        val sig = sign(payload, pair)
        val tampered = """{"version":1,"apps":[{"packageName":"evil"}]}""".toByteArray(Charsets.UTF_8)
        assertFalse(ConfigSignature.verify(tampered, sig, publicKeyB64(pair)))
    }

    @Test
    fun `rejects a signature from a different key`() {
        val signer = keyPair()
        val other = keyPair()
        assertFalse(ConfigSignature.verify(payload, sign(payload, signer), publicKeyB64(other)))
    }

    @Test
    fun `rejects garbage signatures without throwing`() {
        val pair = keyPair()
        assertFalse(ConfigSignature.verify(payload, "not base64!!", publicKeyB64(pair)))
        assertFalse(ConfigSignature.verify(payload, "", publicKeyB64(pair)))
        assertFalse(
            ConfigSignature.verify(
                payload,
                Base64.getEncoder().encodeToString(ByteArray(70)),
                publicKeyB64(pair),
            ),
        )
    }

    @Test
    fun `rejects a malformed public key without throwing`() {
        val pair = keyPair()
        assertFalse(ConfigSignature.verify(payload, sign(payload, pair), "bm90IGEga2V5"))
        assertFalse(ConfigSignature.verify(payload, sign(payload, pair), "!!!"))
    }

    @Test
    fun `bundled public key is well-formed`() {
        // The constant must parse as an EC public key even before any remote
        // fetch happens; a bad key would otherwise silently disable all
        // remote updates.
        assertTrue(ConfigSignature.isWellFormedPublicKey(ConfigSignature.PUBLIC_KEY_B64))
    }

    @Test
    fun verify_returnsFalseForGarbageBase64_withoutThrowing() {
        val result = ConfigSignature.verify(
            payload = "hello".toByteArray(),
            signatureB64 = "!!! not base64 !!!",
            publicKeyB64 = ConfigSignature.PUBLIC_KEY_B64,
        )
        assertFalse(result)
    }
}
