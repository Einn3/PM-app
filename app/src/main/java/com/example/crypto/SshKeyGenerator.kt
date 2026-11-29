package com.example.crypto

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.ECGenParameterSpec

enum class SshKeyAlgorithm(val label: String) {
    ECDSA_P256("ECDSA P-256"),
    RSA_2048("RSA 2048")
}

data class GeneratedSshKeyPair(
    val publicKey: String,
    val privateKey: String,
    val fingerprint: String
)

object SshKeyGenerator {
    private val secureRandom = SecureRandom()

    fun generateKeyPair(
        algorithm: SshKeyAlgorithm = SshKeyAlgorithm.ECDSA_P256,
        comment: String = "nodewarden@android"
    ): GeneratedSshKeyPair {
        val cleanComment = comment.trim().ifBlank { "nodewarden@android" }
        return when (algorithm) {
            SshKeyAlgorithm.ECDSA_P256 -> generateEcdsaP256(cleanComment)
            SshKeyAlgorithm.RSA_2048 -> generateRsa2048(cleanComment)
        }
    }

    private fun generateEcdsaP256(comment: String): GeneratedSshKeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val pair = kpg.generateKeyPair()
        val pub = pair.public as ECPublicKey
        val point = encodeUncompressedEcPoint(pub.w.affineX, pub.w.affineY, 32)

        val out = ByteArrayOutputStream()
        writeSshString(out, "ecdsa-sha2-nistp256".toByteArray(StandardCharsets.US_ASCII))
        writeSshString(out, "nistp256".toByteArray(StandardCharsets.US_ASCII))
        writeSshString(out, point)
        val blob = out.toByteArray()

        val pubLine = "ecdsa-sha2-nistp256 ${Base64.encodeToString(blob, Base64.NO_WRAP)} $comment"
        val privPem = wrapPem("PRIVATE KEY", pair.private.encoded)
        return GeneratedSshKeyPair(
            publicKey = pubLine,
            privateKey = privPem,
            fingerprint = fingerprintFromBlob(blob)
        )
    }

    private fun generateRsa2048(comment: String): GeneratedSshKeyPair {
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, secureRandom)
        val pair = kpg.generateKeyPair()
        val pub = pair.public as RSAPublicKey

        val out = ByteArrayOutputStream()
        writeSshString(out, "ssh-rsa".toByteArray(StandardCharsets.US_ASCII))
        writeSshMpint(out, pub.publicExponent)
        writeSshMpint(out, pub.modulus)
        val blob = out.toByteArray()

        val pubLine = "ssh-rsa ${Base64.encodeToString(blob, Base64.NO_WRAP)} $comment"
        val privPem = wrapPem("PRIVATE KEY", pair.private.encoded)
        return GeneratedSshKeyPair(
            publicKey = pubLine,
            privateKey = privPem,
            fingerprint = fingerprintFromBlob(blob)
        )
    }

    fun computeFingerprint(publicKey: String): String {
        val parts = publicKey.trim().split(Regex("\\s+"))
        if (parts.size < 2) return ""
        return runCatching {
            val blob = Base64.decode(parts[1], Base64.DEFAULT)
            if (blob.isEmpty()) "" else fingerprintFromBlob(blob)
        }.getOrDefault("")
    }

    fun detectAlgorithmLabel(publicKey: String): String {
        val trimmed = publicKey.trim()
        return when {
            trimmed.startsWith("ssh-ed25519") -> "Ed25519"
            trimmed.startsWith("ecdsa-sha2-nistp256") -> "ECDSA P-256"
            trimmed.startsWith("ecdsa-sha2-nistp384") -> "ECDSA P-384"
            trimmed.startsWith("ecdsa-sha2-nistp521") -> "ECDSA P-521"
            trimmed.startsWith("ssh-rsa") -> "RSA"
            trimmed.startsWith("sk-ssh-ed25519") -> "FIDO2 Ed25519"
            else -> "SSH"
        }
    }

    private fun fingerprintFromBlob(blob: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(blob)
        val b64 = Base64.encodeToString(digest, Base64.NO_WRAP).trimEnd('=')
        return "SHA256:$b64"
    }

    private fun encodeUncompressedEcPoint(x: BigInteger, y: BigInteger, coordLen: Int): ByteArray {
        val result = ByteArray(1 + coordLen * 2)
        result[0] = 0x04
        val xBytes = unsignedFixedLength(x, coordLen)
        val yBytes = unsignedFixedLength(y, coordLen)
        System.arraycopy(xBytes, 0, result, 1, coordLen)
        System.arraycopy(yBytes, 0, result, 1 + coordLen, coordLen)
        return result
    }

    private fun unsignedFixedLength(value: BigInteger, size: Int): ByteArray {
        val raw = value.toByteArray()
        val out = ByteArray(size)
        val srcPos = if (raw.size > size && raw[0].toInt() == 0) raw.size - size else 0
        val copyLen = minOf(size, raw.size - srcPos)
        val dstPos = size - copyLen
        System.arraycopy(raw, srcPos, out, dstPos, copyLen)
        return out
    }

    private fun writeSshString(out: ByteArrayOutputStream, bytes: ByteArray) {
        val len = bytes.size
        out.write((len ushr 24) and 0xFF)
        out.write((len ushr 16) and 0xFF)
        out.write((len ushr 8) and 0xFF)
        out.write(len and 0xFF)
        out.write(bytes)
    }

    private fun writeSshMpint(out: ByteArrayOutputStream, value: BigInteger) {
        if (value == BigInteger.ZERO) {
            writeSshString(out, ByteArray(0))
        } else {
            writeSshString(out, value.toByteArray())
        }
    }

    private fun wrapPem(type: String, der: ByteArray): String {
        val b64 = Base64.encodeToString(der, Base64.NO_WRAP)
        val lines = b64.chunked(64).joinToString("\n")
        return "-----BEGIN $type-----\n$lines\n-----END $type-----"
    }
}
