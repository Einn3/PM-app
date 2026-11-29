package com.example

import com.example.crypto.BitwardenCrypto
import com.example.crypto.PasswordGenerator
import com.example.crypto.TotpGenerator
import com.example.data.model.PasswordStrength
import com.example.network.NodeWardenClientFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NodeWardenCryptoTest {

    @Test
    fun `bitwarden key derivation and cipherstring round trip`() {
        val masterKey = BitwardenCrypto.deriveMasterKey(
            masterPassword = "correct-horse-battery-staple",
            email = "user@nodewarden.workers.dev",
            kdfType = 0,
            iterations = 100_000
        )
        assertEquals(32, masterKey.size)

        val stretched = BitwardenCrypto.stretchMasterKey(masterKey)
        val (protectedKey, vaultKeys) = BitwardenCrypto.generateProtectedSymmetricKey(stretched)
        val unwrapped = BitwardenCrypto.decryptProtectedSymmetricKey(protectedKey, stretched)

        val secret = "Cf!WorkerVault#2026"
        val cipherString = BitwardenCrypto.encryptString(secret, vaultKeys)
        assertTrue(cipherString.startsWith("2."))
        val decrypted = BitwardenCrypto.decryptString(cipherString, unwrapped)
        assertEquals(secret, decrypted)

        masterKey.fill(0)
        stretched.wipe()
        vaultKeys.wipe()
        unwrapped.wipe()
    }

    @Test
    fun `totp generator computes RFC 6238 6-digit code`() {
        // Base32("12345678901234567890") = GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ at t=59s -> 287082
        val snap = TotpGenerator.generate("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", nowMs = 59_000L)
        assertNotNull(snap)
        assertEquals("287082", snap?.code)
        assertEquals(1, snap?.remainingSeconds)
    }

    @Test
    fun `server url validation enforces https for remote workers`() {
        val ok = NodeWardenClientFactory.normalizeAndValidateServerUrl("nodewarden.example.workers.dev/")
        assertTrue(ok.isSuccess)
        assertEquals("https://nodewarden.example.workers.dev", ok.getOrNull())

        val insecure = NodeWardenClientFactory.normalizeAndValidateServerUrl("http://nodewarden.example.workers.dev")
        assertTrue(insecure.isFailure)
    }

    @Test
    fun `password generator creates strong password`() {
        val pwd = PasswordGenerator.generatePassword(length = 24)
        assertEquals(24, pwd.length)
        val analysis = PasswordGenerator.analyze(pwd)
        assertEquals(PasswordStrength.STRONG, analysis.strength)
    }

    @Test
    fun `ssh key generator creates valid ecdsa and rsa keys with matching sha256 fingerprint`() {
        val ecdsa = com.example.crypto.SshKeyGenerator.generateKeyPair(
            algorithm = com.example.crypto.SshKeyAlgorithm.ECDSA_P256,
            comment = "test@nodewarden"
        )
        assertTrue(ecdsa.publicKey.startsWith("ecdsa-sha2-nistp256 "))
        assertTrue(ecdsa.publicKey.endsWith("test@nodewarden"))
        assertTrue(ecdsa.privateKey.contains("BEGIN PRIVATE KEY"))
        assertTrue(ecdsa.fingerprint.startsWith("SHA256:"))
        assertEquals(ecdsa.fingerprint, com.example.crypto.SshKeyGenerator.computeFingerprint(ecdsa.publicKey))
        assertEquals("ECDSA P-256", com.example.crypto.SshKeyGenerator.detectAlgorithmLabel(ecdsa.publicKey))

        val rsa = com.example.crypto.SshKeyGenerator.generateKeyPair(
            algorithm = com.example.crypto.SshKeyAlgorithm.RSA_2048,
            comment = "rsa@nodewarden"
        )
        assertTrue(rsa.publicKey.startsWith("ssh-rsa "))
        assertTrue(rsa.publicKey.endsWith("rsa@nodewarden"))
        assertTrue(rsa.privateKey.contains("BEGIN PRIVATE KEY"))
        assertTrue(rsa.fingerprint.startsWith("SHA256:"))
        assertEquals(rsa.fingerprint, com.example.crypto.SshKeyGenerator.computeFingerprint(rsa.publicKey))
        assertEquals("RSA", com.example.crypto.SshKeyGenerator.detectAlgorithmLabel(rsa.publicKey))
    }
}

