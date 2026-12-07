package com.example.autofill

import android.util.Base64
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec

/**
 * Criptografía WebAuthn (passkeys) para el proveedor de credenciales.
 *
 * Formato de guardado (interno de Trazos, coherente con el worker, que es
 * opaco): la clave privada se guarda en [Fido2CredentialDto.keyValue] como
 * PKCS#8 DER en base64url; el resto de campos siguen el formato Bitwarden
 * (keyType "2" = EC2, keyAlgorithm "-7" = ES256, keyCurve "1" = P-256).
 * La atestación es siempre fmt "none": el servidor confía en la clave
 * pública del authData, sin certificados de fabricante.
 */
object PasskeyCrypto {

    private val secureRandom = SecureRandom()

    fun base64UrlEncode(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    fun base64UrlDecode(value: String): ByteArray =
        Base64.decode(value, Base64.URL_SAFE or Base64.NO_PADDING)

    fun sha256(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { secureRandom.nextBytes(it) }

    fun randomCredentialId(): String = base64UrlEncode(randomBytes(16))

    data class GeneratedKeyPair(
        /** Clave privada PKCS#8 DER en base64url, lista para guardar en el vault. */
        val privateKeyPkcs8B64: String,
        val publicX: ByteArray,
        val publicY: ByteArray
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is GeneratedKeyPair) return false
            return privateKeyPkcs8B64 == other.privateKeyPkcs8B64 &&
                publicX.contentEquals(other.publicX) &&
                publicY.contentEquals(other.publicY)
        }

        override fun hashCode(): Int {
            var result = privateKeyPkcs8B64.hashCode()
            result = 31 * result + publicX.contentHashCode()
            result = 31 * result + publicY.contentHashCode()
            return result
        }
    }

    fun generateP256KeyPair(): GeneratedKeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val pair = kpg.generateKeyPair()
        val pub = pair.public as ECPublicKey
        return GeneratedKeyPair(
            privateKeyPkcs8B64 = base64UrlEncode(pair.private.encoded),
            publicX = fixedBytes(pub.w.affineX, 32),
            publicY = fixedBytes(pub.w.affineY, 32)
        )
    }

    fun privateKeyFromPkcs8B64(pkcs8B64: String): PrivateKey {
        val spec = PKCS8EncodedKeySpec(base64UrlDecode(pkcs8B64))
        return KeyFactory.getInstance("EC").generatePrivate(spec)
    }

    private fun fixedBytes(value: BigInteger, size: Int): ByteArray {
        val raw = value.toByteArray()
        // BigInteger puede añadir un byte 0x00 de signo; recorta o rellena a [size].
        val stripped = if (raw.size > size && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size) else raw
        if (stripped.size == size) return stripped
        val out = ByteArray(size)
        stripped.copyInto(out, size - stripped.size)
        return out
    }

    fun buildClientDataJson(type: String, challengeB64: String, origin: String): String {
        // challenge y origin no llevan caracteres que exijan escape JSON.
        return "{\"type\":\"$type\",\"challenge\":\"$challengeB64\",\"origin\":\"$origin\"}"
    }

    /**
     * authData: rpIdHash (32) || flags (1) || signCount (4, big-endian) ||
     * attestedCredentialData (solo si [attested] no es null).
     * Flags: UP 0x01, UV 0x04, AT 0x40.
     */
    fun buildAuthenticatorData(
        rpId: String,
        flags: Int,
        counter: Int,
        attested: ByteArray? = null
    ): ByteArray {
        val rpIdHash = sha256(rpId.toByteArray(Charsets.UTF_8))
        val out = rpIdHash +
            byteArrayOf(flags.toByte()) +
            byteArrayOf(
                (counter ushr 24).toByte(),
                (counter ushr 16).toByte(),
                (counter ushr 8).toByte(),
                counter.toByte()
            )
        return if (attested != null) out + attested else out
    }

    /** Clave pública COSE (ES256): {1: 2, 3: -7, -1: 1, -2: x, -3: y}. */
    fun cosePublicKey(x: ByteArray, y: ByteArray): ByteArray {
        val out = mutableListOf<Byte>()
        out += Cbor.mapHeader(5)
        out += Cbor.int(1); out += Cbor.int(2)
        out += Cbor.int(3); out += Cbor.int(-7)
        out += Cbor.int(-1); out += Cbor.int(1)
        out += Cbor.int(-2); out += Cbor.bytes(x)
        out += Cbor.int(-3); out += Cbor.bytes(y)
        return out.toByteArray()
    }

    /** attestationObject fmt "none": {1: "none", 2: authData, 3: {}}. */
    fun buildAttestationObject(
        rpId: String,
        credentialId: ByteArray,
        x: ByteArray,
        y: ByteArray
    ): ByteArray {
        val attested = ByteArray(16) + // AAGUID: 16 bytes a cero (autenticador sin modelo declarado)
            byteArrayOf(
                (credentialId.size ushr 8).toByte(),
                credentialId.size.toByte()
            ) +
            credentialId +
            cosePublicKey(x, y)
        val authData = buildAuthenticatorData(rpId, 0x41, 0, attested)
        val out = mutableListOf<Byte>()
        out += Cbor.mapHeader(3)
        out += Cbor.int(1); out += Cbor.text("none")
        out += Cbor.int(2); out += Cbor.bytes(authData)
        out += Cbor.int(3); out += Cbor.mapHeader(0)
        return out.toByteArray()
    }

    /** Firma ECDSA-SHA256 en DER (el formato que espera WebAuthn). */
    fun sign(privateKey: PrivateKey, data: ByteArray): ByteArray {
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(privateKey)
        sig.update(data)
        return sig.sign()
    }

    /** Codificador CBOR mínimo (solo lo que necesita WebAuthn). */
    object Cbor {
        private fun header(major: Int, value: Long): ByteArray {
            val mt = major shl 5
            return when {
                value < 24 -> byteArrayOf((mt or value.toInt()).toByte())
                value < 256 -> byteArrayOf((mt or 24).toByte(), value.toByte())
                value < 65536 -> byteArrayOf(
                    (mt or 25).toByte(),
                    (value ushr 8).toByte(),
                    value.toByte()
                )
                else -> byteArrayOf(
                    (mt or 26).toByte(),
                    (value ushr 24).toByte(),
                    (value ushr 16).toByte(),
                    (value ushr 8).toByte(),
                    value.toByte()
                )
            }
        }

        fun int(value: Long): ByteArray =
            if (value >= 0) header(0, value) else header(1, -1 - value)

        fun bytes(data: ByteArray): ByteArray = header(2, data.size.toLong()) + data

        fun text(value: String): ByteArray {
            val raw = value.toByteArray(Charsets.UTF_8)
            return header(3, raw.size.toLong()) + raw
        }

        fun mapHeader(entries: Int): ByteArray = header(5, entries.toLong())

        fun arrayHeader(items: Int): ByteArray = header(4, items.toLong())
    }
}
