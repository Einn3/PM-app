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

    @Test
    fun `qr helper builds and parses wifi and totp qr payloads and generates bitmap`() {
        val wifiPayload = com.example.crypto.QrCodeHelper.buildWifiQrPayload(
            com.example.data.model.WifiData(
                ssid = "Casa;Fibra",
                password = "Clave:Segura\\2026",
                securityType = "WPA2/WPA3",
                hidden = true
            )
        )
        val parsedWifi = com.example.crypto.QrCodeHelper.parseScannedQr(wifiPayload)
            as com.example.crypto.ScannedQrPayload.Wifi
        assertEquals("Casa;Fibra", parsedWifi.ssid)
        assertEquals("Clave:Segura\\2026", parsedWifi.password)
        assertTrue(parsedWifi.hidden)

        val otpUri = "otpauth://totp/GitHub:dev@example.com?secret=JBSWY3DPEHPK3PXP&issuer=GitHub"
        val parsedTotp = com.example.crypto.QrCodeHelper.parseScannedQr(otpUri)
            as com.example.crypto.ScannedQrPayload.Totp
        assertEquals("GitHub", parsedTotp.issuer)
        assertEquals(otpUri, parsedTotp.secret)

        val bmp = com.example.crypto.QrCodeHelper.generateQrBitmap(wifiPayload, sizePx = 128)
        assertNotNull(bmp)
        assertEquals(128, bmp?.width)
        assertEquals(128, bmp?.height)
    }

    @Test
    fun `vault backup manager round-trips all cipher types via json and csv`() {
        val folders = com.example.data.repository.DemoVaultFixtures.sampleFolders()
        val ciphers = com.example.data.repository.DemoVaultFixtures.sampleCiphers()

        val json = com.example.data.repository.VaultBackupManager.exportToJson(ciphers, folders)
        val parsedJson = com.example.data.repository.VaultBackupManager.parseBackup(json).getOrThrow()
        assertEquals(folders.size, parsedJson.folders.size)
        assertEquals(ciphers.size, parsedJson.items.size)
        assertTrue(parsedJson.items.any { it.type == com.example.data.model.CipherType.SSH_KEY })
        assertTrue(parsedJson.items.any { it.type == com.example.data.model.CipherType.WIFI })
        assertTrue(parsedJson.items.any { it.type == com.example.data.model.CipherType.CRYPTO_WALLET })

        val csv = com.example.data.repository.VaultBackupManager.exportToCsv(ciphers, folders)
        val parsedCsv = com.example.data.repository.VaultBackupManager.parseBackup(csv).getOrThrow()
        assertEquals(ciphers.size, parsedCsv.items.size)
        assertTrue(parsedCsv.items.any { it.type == com.example.data.model.CipherType.WIFI })
    }

    @Test
    fun `bitwarden binary attachment round-trip and MAC tamper detection`() {
        val masterKey = BitwardenCrypto.deriveMasterKey("demo-pass", "user@example.com", 0, 100_000)
        val stretched = BitwardenCrypto.stretchMasterKey(masterKey)
        val (_, vaultKeys) = BitwardenCrypto.generateProtectedSymmetricKey(stretched)

        val (encAttachKey, attachKeys) = BitwardenCrypto.generateAttachmentKey(vaultKeys)
        val resolvedKeys = BitwardenCrypto.resolveAttachmentKeys(encAttachKey, vaultKeys)

        val plainBytes = "Clave privada y certificado de respaldo\n\u0000\u0001\u0002".toByteArray()
        val encrypted = BitwardenCrypto.encryptAttachmentBytes(plainBytes, attachKeys)
        assertEquals(2.toByte(), encrypted[0])

        val decrypted = BitwardenCrypto.decryptAttachmentBytes(encrypted, resolvedKeys)
        assertTrue(plainBytes.contentEquals(decrypted))

        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex] = (tampered.last().toInt() xor 0xFF).toByte()
        var failedOnTamper = false
        try {
            BitwardenCrypto.decryptAttachmentBytes(tampered, resolvedKeys)
        } catch (_: SecurityException) {
            failedOnTamper = true
        }
        assertTrue("Tampered MAC must throw SecurityException", failedOnTamper)

        masterKey.fill(0)
        stretched.wipe()
        vaultKeys.wipe()
        attachKeys.wipe()
        resolvedKeys.wipe()
    }

    @Test
    fun `server url validation rejects embedded credentials and link-local metadata hosts`() {
        assertTrue(NodeWardenClientFactory.normalizeAndValidateServerUrl("https://user:pass@vault.example.com").isFailure)
        assertTrue(NodeWardenClientFactory.normalizeAndValidateServerUrl("https://169.254.169.254/latest").isFailure)
        assertTrue(NodeWardenClientFactory.normalizeAndValidateServerUrl("https://metadata.google.internal").isFailure)
        assertTrue(NodeWardenClientFactory.normalizeAndValidateServerUrl("http://localhost:8787").isSuccess)
    }

    @Test
    fun `sanitizeAttachmentFileName strips path traversal and control characters`() {
        assertEquals("secret.pdf", NodeWardenClientFactory.sanitizeAttachmentFileName("../../etc/secret.pdf"))
        assertEquals("key.pem", NodeWardenClientFactory.sanitizeAttachmentFileName("C:\\Users\\admin\\key\u0000.pem"))
        assertEquals("archivo.bin", NodeWardenClientFactory.sanitizeAttachmentFileName("   "))
    }

    @Test
    fun `symmetric keys copy isolates wipe calls between snapshots`() {
        val original = com.example.crypto.SymmetricKeys(
            encKey = ByteArray(32) { 7 },
            macKey = ByteArray(32) { 9 }
        )
        val snapshot = original.copy()
        snapshot.wipe()

        assertTrue(snapshot.encKey.all { it == 0.toByte() })
        assertTrue(snapshot.macKey.all { it == 0.toByte() })
        assertTrue(original.encKey.all { it == 7.toByte() })
        assertTrue(original.macKey.all { it == 9.toByte() })
        original.wipe()
    }

    @Test
    fun `totp isValidSecret validates base32 and otpauth uris and qr uses RGB_565`() {
        assertTrue(TotpGenerator.isValidSecret("JBSWY3DPEHPK3PXP"))
        assertTrue(TotpGenerator.isValidSecret("jbsw-y3dp ehp k3pxp"))
        assertTrue(TotpGenerator.isValidSecret("otpauth://totp/GitHub?secret=JBSWY3DPEHPK3PXP&issuer=GitHub"))
        org.junit.Assert.assertFalse(TotpGenerator.isValidSecret(""))
        org.junit.Assert.assertFalse(TotpGenerator.isValidSecret("A"))
        org.junit.Assert.assertFalse(TotpGenerator.isValidSecret("invalid!1890"))
        org.junit.Assert.assertFalse(TotpGenerator.isValidSecret("otpauth://totp/GitHub?issuer=GitHub"))

        val bmp = com.example.crypto.QrCodeHelper.generateQrBitmap("nodewarden", sizePx = 128)
        assertNotNull(bmp)
        assertEquals(android.graphics.Bitmap.Config.RGB_565, bmp?.config)
    }
}


