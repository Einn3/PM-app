package com.example.autofill

import android.util.Base64
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.AlgorithmParameters
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPrivateKeySpec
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
        val der = base64UrlDecode(pkcs8B64)
        return try {
            KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(der))
        } catch (e: Exception) {
            // Las passkeys migradas (p. ej. de Proton) traen un PKCS#8 armado a
            // mano cuyo ECPrivateKey SEC1 incluye [0] parámetros y [1] clave
            // pública; el parser de Conscrypt lo rechaza ("parsing private
            // key"). Se extrae el escalar d y se construye la clave P-256.
            try {
                privateKeyFromDerFallback(der)
            } catch (fallbackError: Exception) {
                throw IllegalStateException(
                    "No se pudo leer la clave privada de la passkey",
                    fallbackError
                )
            }
        }
    }

    /**
     * Respaldo de parseo: localiza el escalar privado dentro de un PKCS#8
     * (OCTET STRING que envuelve un ECPrivateKey SEC1) o de un SEC1 suelto,
     * con un lector DER mínimo que valida etiquetas y longitudes.
     */
    internal fun privateKeyFromDerFallback(der: ByteArray): PrivateKey {
        val scalar = extractEcScalar(der)
            ?: throw IllegalArgumentException("DER sin escalar EC reconocible")
        val d = BigInteger(1, scalar)
        val params = p256Params()
        require(d > BigInteger.ZERO && d < params.order) { "Escalar EC fuera de rango" }
        return KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(d, params))
    }

    private fun p256Params(): ECParameterSpec {
        val parameters = AlgorithmParameters.getInstance("EC")
        parameters.init(ECGenParameterSpec("secp256r1"))
        return parameters.getParameterSpec(ECParameterSpec::class.java)
    }

    /** Un TLV DER: etiqueta, contenido y offset siguiente. */
    private class DerNode(val tag: Int, val content: ByteArray, val next: Int)

    private fun readDer(bytes: ByteArray, offset: Int): DerNode? {
        if (offset + 2 > bytes.size) return null
        val tag = bytes[offset].toInt() and 0xFF
        var pos = offset + 1
        val firstLength = bytes[pos++].toInt() and 0xFF
        val length: Int = if (firstLength < 0x80) {
            firstLength
        } else {
            val lengthBytes = firstLength and 0x7F
            if (lengthBytes == 0 || lengthBytes > 2 || pos + lengthBytes > bytes.size) return null
            var value = 0
            repeat(lengthBytes) { value = (value shl 8) or (bytes[pos++].toInt() and 0xFF) }
            value
        }
        if (length < 0 || pos + length > bytes.size) return null
        return DerNode(tag, bytes.copyOfRange(pos, pos + length), pos + length)
    }

    private fun derChildren(content: ByteArray): List<DerNode>? {
        val children = mutableListOf<DerNode>()
        var pos = 0
        while (pos < content.size) {
            val node = readDer(content, pos) ?: return null
            children += node
            pos = node.next
        }
        return children
    }

    /** Escalar d de un ECPrivateKey SEC1: SEQ { INTEGER 1, OCTET STRING d, ... }. */
    private fun scalarFromSec1(content: ByteArray): ByteArray? {
        val children = derChildren(content) ?: return null
        if (children.size < 2) return null
        val version = children[0]
        if (version.tag != 0x02 || version.content.isEmpty() ||
            version.content.any { it != 0.toByte() && it != 1.toByte() }
        ) return null
        val privateOctets = children[1]
        if (privateOctets.tag != 0x04) return null
        val scalar = privateOctets.content
        return scalar.takeIf { it.isNotEmpty() && it.size <= 32 }
    }

    private fun extractEcScalar(der: ByteArray): ByteArray? {
        val outer = readDer(der, 0) ?: return null
        if (outer.tag != 0x30 || outer.next != der.size) return null
        // SEC1 suelto.
        scalarFromSec1(outer.content)?.let { return it }
        // PKCS#8: SEQ { INTEGER, SEQ algoritmo, OCTET STRING(SEC1), ... }.
        val children = derChildren(outer.content) ?: return null
        for (child in children) {
            if (child.tag != 0x04) continue
            val inner = readDer(child.content, 0) ?: continue
            if (inner.tag == 0x30 && inner.next == child.content.size) {
                scalarFromSec1(inner.content)?.let { return it }
            }
        }
        return null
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
    fun cosePublicKey(x: ByteArray, y: ByteArray): ByteArray =
        Cbor.mapHeader(5) +
            Cbor.int(1) + Cbor.int(2) +
            Cbor.int(3) + Cbor.int(-7) +
            Cbor.int(-1) + Cbor.int(1) +
            Cbor.int(-2) + Cbor.bytes(x) +
            Cbor.int(-3) + Cbor.bytes(y)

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
        return Cbor.mapHeader(3) +
            Cbor.int(1) + Cbor.text("none") +
            Cbor.int(2) + Cbor.bytes(authData) +
            Cbor.int(3) + Cbor.mapHeader(0)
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
