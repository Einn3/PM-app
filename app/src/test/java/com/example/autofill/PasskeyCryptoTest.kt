package com.example.autofill

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec

// Robolectric es obligatorio: PasskeyCrypto usa android.util.Base64.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PasskeyCryptoTest {

    @Test
    fun base64UrlRoundTrip() {
        val bytes = byteArrayOf(0, 1, 2, 127, -1, -128, 55)
        val encoded = PasskeyCrypto.base64UrlEncode(bytes)
        assertTrue(!encoded.contains('+') && !encoded.contains('/') && !encoded.contains('='))
        assertTrue(PasskeyCrypto.base64UrlDecode(encoded).contentEquals(bytes))
    }

    @Test
    fun sha256KnownVector() {
        val digest = PasskeyCrypto.sha256("abc".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex)
    }

    @Test
    fun generatedKeyPairSignsAndVerifies() {
        val pair = PasskeyCrypto.generateP256KeyPair()
        assertEquals(32, pair.publicX.size)
        assertEquals(32, pair.publicY.size)
        val privateKey = PasskeyCrypto.privateKeyFromPkcs8B64(pair.privateKeyPkcs8B64)
        val data = "authData||hash".toByteArray(Charsets.UTF_8)
        val signature = PasskeyCrypto.sign(privateKey, data)
        // Verificar con la clave pública reconstruida (x, y).
        val point = java.security.spec.ECPoint(
            java.math.BigInteger(1, pair.publicX),
            java.math.BigInteger(1, pair.publicY)
        )
        val params = (privateKey as java.security.interfaces.ECPrivateKey).params
        val pub = KeyFactory.getInstance("EC").generatePublic(
            java.security.spec.ECPublicKeySpec(point, params)
        ) as ECPublicKey
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(pub)
        verifier.update(data)
        assertTrue(verifier.verify(signature))
    }

    /**
     * PKCS#8 estilo migrado (Proton→Bitwarden): ECPrivateKey SEC1 con
     * [0] parámetros OID prime256v1 y [1] clave pública, envuelto a mano.
     * Conscrypt lo rechaza al parsear; el respaldo debe extraer el escalar,
     * firmar y verificar ES256.
     */
    @Test
    fun migratedStylePkcs8ParsesAndSigns() {
        val pair = PasskeyCrypto.generateP256KeyPair()
        val original = PasskeyCrypto.privateKeyFromPkcs8B64(pair.privateKeyPkcs8B64)
            as java.security.interfaces.ECPrivateKey
        val scalar = original.s.toByteArray().let {
            if (it.size > 32) it.copyOfRange(it.size - 32, it.size)
            else ByteArray(32 - it.size) + it
        }
        fun tlv(tag: Int, content: ByteArray): ByteArray {
            val length = if (content.size < 128) {
                byteArrayOf(content.size.toByte())
            } else {
                byteArrayOf(0x81.toByte(), content.size.toByte())
            }
            return byteArrayOf(tag.toByte()) + length + content
        }
        val oidEcPublicKey = byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x02, 0x01)
        val oidP256 = byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0xCE.toByte(), 0x3D, 0x03, 0x01, 0x07)
        val publicPoint = byteArrayOf(0x04) + pair.publicX + pair.publicY
        val sec1 = tlv(
            0x30,
            tlv(0x02, byteArrayOf(1)) +
                tlv(0x04, scalar) +
                tlv(0xA0, tlv(0x06, oidP256)) +
                tlv(0xA1, tlv(0x03, byteArrayOf(0) + publicPoint))
        )
        val migratedPkcs8 = tlv(
            0x30,
            tlv(0x02, byteArrayOf(0)) +
                tlv(0x30, tlv(0x06, oidEcPublicKey) + tlv(0x06, oidP256)) +
                tlv(0x04, sec1)
        )
        assertEquals(150, migratedPkcs8.size)

        // Ruta completa y respaldo directo (la JVM puede aceptar el PKCS#8
        // sin pasar por el respaldo; Conscrypt en Android no).
        val viaPublicApi = PasskeyCrypto.privateKeyFromPkcs8B64(
            PasskeyCrypto.base64UrlEncode(migratedPkcs8)
        )
        val viaFallback = PasskeyCrypto.privateKeyFromDerFallback(migratedPkcs8)
        val data = "authData||hash".toByteArray(Charsets.UTF_8)
        val point = java.security.spec.ECPoint(
            java.math.BigInteger(1, pair.publicX),
            java.math.BigInteger(1, pair.publicY)
        )
        val pub = KeyFactory.getInstance("EC").generatePublic(
            java.security.spec.ECPublicKeySpec(point, original.params)
        )
        for (key in listOf(viaPublicApi, viaFallback)) {
            val signature = PasskeyCrypto.sign(key, data)
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(pub)
            verifier.update(data)
            assertTrue(verifier.verify(signature))
        }
    }

    @Test
    fun garbageKeyValueFailsWithClearMessage() {
        val error = runCatching {
            PasskeyCrypto.privateKeyFromPkcs8B64(
                PasskeyCrypto.base64UrlEncode(byteArrayOf(1, 2, 3, 4))
            )
        }.exceptionOrNull()
        assertNotNull(error)
        assertEquals("No se pudo leer la clave privada de la passkey", error!!.message)
    }

    @Test
    fun attestationObjectHasNoneFormatAndValidAuthData() {
        val credentialId = PasskeyCrypto.randomBytes(16)
        val pair = PasskeyCrypto.generateP256KeyPair()
        val attestation = PasskeyCrypto.buildAttestationObject("example.com", credentialId, pair.publicX, pair.publicY)
        // Mapa CBOR de 3 entradas, primera clave 1 -> texto "none".
        assertEquals(0xA3.toByte(), attestation[0])
        assertEquals(0x01.toByte(), attestation[1])
        assertEquals(0x64.toByte(), attestation[2])
        assertEquals("none", String(attestation, 3, 4, Charsets.UTF_8))
        // El rpIdHash es SHA-256("example.com") y debe aparecer en el authData.
        val rpIdHash = PasskeyCrypto.sha256("example.com".toByteArray(Charsets.UTF_8))
        val hex = attestation.joinToString("") { "%02x".format(it) }
        assertTrue(hex.contains(rpIdHash.joinToString("") { "%02x".format(it) }))
    }

    @Test
    fun clientDataJsonHasTypeChallengeAndOrigin() {
        val json = PasskeyCrypto.buildClientDataJson(
            "webauthn.create", "abc123", "https://example.com"
        )
        val parsed = JSONObject(json)
        assertEquals("webauthn.create", parsed.getString("type"))
        assertEquals("abc123", parsed.getString("challenge"))
        assertEquals("https://example.com", parsed.getString("origin"))
    }

    @Test
    fun authenticatorDataLayout() {
        val authData = PasskeyCrypto.buildAuthenticatorData("example.com", 0x41, 3)
        assertEquals(37, authData.size) // 32 hash + 1 flags + 4 contador
        assertEquals(0x41.toByte(), authData[32])
        assertEquals(3.toByte(), authData[36])
    }
}
