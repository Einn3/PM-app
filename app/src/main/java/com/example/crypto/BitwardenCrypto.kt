package com.example.crypto

import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class SymmetricKeys(
    val encKey: ByteArray,
    val macKey: ByteArray
) {
    fun copy(): SymmetricKeys = SymmetricKeys(encKey.copyOf(), macKey.copyOf())

    fun wipe() {
        encKey.fill(0)
        macKey.fill(0)
    }
}

object BitwardenCrypto {
    private val secureRandom = SecureRandom()

    fun deriveMasterKey(
        masterPassword: String,
        email: String,
        kdfType: Int = 0,
        iterations: Int = 600_000
    ): ByteArray {
        if (kdfType != 0) {
            throw IllegalArgumentException("Este cliente soporta PBKDF2-SHA256 (KDF 0). Tu cuenta usa KDF $kdfType.")
        }
        val salt = email.trim().lowercase().toByteArray(StandardCharsets.UTF_8)
        val safeIterations = iterations.coerceIn(100_000, 2_000_000)
        val spec = PBEKeySpec(masterPassword.toCharArray(), salt, safeIterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun deriveMasterPasswordHashBase64(
        masterKey: ByteArray,
        masterPassword: String
    ): String {
        val passwordBytes = masterPassword.toByteArray(StandardCharsets.UTF_8)
        // RFC 2898 PBKDF2-HMAC-SHA256 directly on raw masterKey bytes
        val derived = pbkdf2HmacSha256(masterKey, passwordBytes, 1, 32)
        return try {
            Base64.encodeToString(derived, Base64.NO_WRAP)
        } finally {
            derived.fill(0)
            passwordBytes.fill(0)
        }
    }

    private fun pbkdf2HmacSha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        keyLengthBytes: Int
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        val hashLen = 32
        val blockCount = (keyLengthBytes + hashLen - 1) / hashLen
        val result = ByteArray(blockCount * hashLen)
        val intBlock = ByteArray(4)

        for (block in 1..blockCount) {
            intBlock[0] = (block ushr 24).toByte()
            intBlock[1] = (block ushr 16).toByte()
            intBlock[2] = (block ushr 8).toByte()
            intBlock[3] = block.toByte()

            mac.reset()
            mac.update(salt)
            mac.update(intBlock)
            var u = mac.doFinal()
            val t = u.copyOf()

            for (i in 2..iterations) {
                mac.reset()
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, result, (block - 1) * hashLen, hashLen)
        }
        return result.copyOf(keyLengthBytes)
    }

    fun stretchMasterKey(masterKey: ByteArray): SymmetricKeys {
        val encKey = hkdfExpand(masterKey, "enc".toByteArray(StandardCharsets.UTF_8), 32)
        val macKey = hkdfExpand(masterKey, "mac".toByteArray(StandardCharsets.UTF_8), 32)
        return SymmetricKeys(encKey, macKey)
    }

    private fun hkdfExpand(prk: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val result = ByteArray(length)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1
        while (offset < length) {
            mac.reset()
            mac.update(t)
            mac.update(info)
            mac.update(counter.toByte())
            t = mac.doFinal()
            val copyLen = minOf(t.size, length - offset)
            System.arraycopy(t, 0, result, offset, copyLen)
            offset += copyLen
            counter++
        }
        return result
    }

    fun decryptProtectedSymmetricKey(
        protectedKeyCipherString: String,
        stretchedMasterKey: SymmetricKeys
    ): SymmetricKeys {
        val rawBytes = decryptToBytes(protectedKeyCipherString, stretchedMasterKey)
        return try {
            require(rawBytes.size == 64) { "La clave simétrica descifrada tiene un tamaño inesperado (${rawBytes.size} bytes)." }
            SymmetricKeys(
                encKey = rawBytes.copyOfRange(0, 32),
                macKey = rawBytes.copyOfRange(32, 64)
            )
        } finally {
            rawBytes.fill(0)
        }
    }

    fun generateProtectedSymmetricKey(stretchedMasterKey: SymmetricKeys): Pair<String, SymmetricKeys> {
        val raw = ByteArray(64)
        secureRandom.nextBytes(raw)
        val keys = SymmetricKeys(raw.copyOfRange(0, 32), raw.copyOfRange(32, 64))
        val encrypted = encryptBytes(raw, stretchedMasterKey)
        raw.fill(0)
        return encrypted to keys
    }

    fun decryptString(cipherString: String?, keys: SymmetricKeys): String {
        if (cipherString.isNullOrBlank()) return ""
        return try {
            val bytes = decryptToBytes(cipherString, keys)
            String(bytes, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun encryptString(plaintext: String, keys: SymmetricKeys): String {
        return encryptBytes(plaintext.toByteArray(StandardCharsets.UTF_8), keys)
    }

    fun encryptStringOrNull(plaintext: String?, keys: SymmetricKeys): String? {
        if (plaintext.isNullOrBlank()) return null
        return encryptString(plaintext, keys)
    }

    fun decryptToBytes(cipherString: String, keys: SymmetricKeys): ByteArray {
        val dotIndex = cipherString.indexOf('.')
        require(dotIndex > 0) { "Formato CipherString inválido" }
        val encType = cipherString.substring(0, dotIndex).toIntOrNull()
            ?: throw IllegalArgumentException("Tipo de cifrado inválido")
        val payload = cipherString.substring(dotIndex + 1)
        val parts = payload.split("|")

        return when (encType) {
            0 -> {
                require(parts.size >= 2) { "CipherString tipo 0 incompleto" }
                val iv = Base64.decode(parts[0], Base64.DEFAULT)
                val ct = Base64.decode(parts[1], Base64.DEFAULT)
                aesCbcDecrypt(ct, keys.encKey, iv)
            }
            2 -> {
                require(parts.size >= 3) { "CipherString tipo 2 incompleto" }
                val iv = Base64.decode(parts[0], Base64.DEFAULT)
                val ct = Base64.decode(parts[1], Base64.DEFAULT)
                val macBytes = Base64.decode(parts[2], Base64.DEFAULT)

                val hmac = Mac.getInstance("HmacSHA256")
                hmac.init(SecretKeySpec(keys.macKey, "HmacSHA256"))
                hmac.update(iv)
                hmac.update(ct)
                val expectedMac = hmac.doFinal()
                if (!MessageDigest.isEqual(expectedMac, macBytes)) {
                    throw SecurityException("Error de verificación MAC al descifrar elemento")
                }
                aesCbcDecrypt(ct, keys.encKey, iv)
            }
            else -> throw IllegalArgumentException("Tipo de cifrado Bitwarden no soportado: $encType")
        }
    }

    fun encryptBytes(plaintext: ByteArray, keys: SymmetricKeys): String {
        val iv = ByteArray(16)
        secureRandom.nextBytes(iv)

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keys.encKey, "AES"), IvParameterSpec(iv))
        val ct = cipher.doFinal(plaintext)

        val hmac = Mac.getInstance("HmacSHA256")
        hmac.init(SecretKeySpec(keys.macKey, "HmacSHA256"))
        hmac.update(iv)
        hmac.update(ct)
        val macBytes = hmac.doFinal()

        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ct, Base64.NO_WRAP)
        val macB64 = Base64.encodeToString(macBytes, Base64.NO_WRAP)
        return "2.$ivB64|$ctB64|$macB64"
    }

    private fun aesCbcDecrypt(ct: ByteArray, encKey: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(encKey, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(ct)
    }

    fun resolveCipherKeys(encryptedCipherKey: String?, vaultKeys: SymmetricKeys): SymmetricKeys {
        if (encryptedCipherKey.isNullOrBlank()) return vaultKeys
        return try {
            val raw = decryptToBytes(encryptedCipherKey, vaultKeys)
            try {
                if (raw.size == 64) {
                    SymmetricKeys(raw.copyOfRange(0, 32), raw.copyOfRange(32, 64))
                } else {
                    vaultKeys
                }
            } finally {
                raw.fill(0)
            }
        } catch (_: Exception) {
            vaultKeys
        }
    }

    fun generateAttachmentKey(cipherKeys: SymmetricKeys): Pair<String, SymmetricKeys> {
        val raw = ByteArray(64)
        secureRandom.nextBytes(raw)
        val keys = SymmetricKeys(raw.copyOfRange(0, 32), raw.copyOfRange(32, 64))
        val encryptedKey = encryptBytes(raw, cipherKeys)
        raw.fill(0)
        return encryptedKey to keys
    }

    fun resolveAttachmentKeys(encryptedAttachmentKey: String?, cipherKeys: SymmetricKeys): SymmetricKeys {
        if (encryptedAttachmentKey.isNullOrBlank()) return cipherKeys
        return try {
            val raw = decryptToBytes(encryptedAttachmentKey, cipherKeys)
            try {
                if (raw.size == 64) {
                    SymmetricKeys(raw.copyOfRange(0, 32), raw.copyOfRange(32, 64))
                } else {
                    cipherKeys
                }
            } finally {
                raw.fill(0)
            }
        } catch (_: Exception) {
            cipherKeys
        }
    }

    /**
     * Bitwarden binary attachment format (EncType 2 = AesCbc256_HmacSha256_B64):
     * [0x02 (1 byte)] [IV (16 bytes)] [HMAC-SHA256(IV || ciphertext) (32 bytes)] [ciphertext]
     */
    fun encryptAttachmentBytes(plaintext: ByteArray, attachmentKeys: SymmetricKeys): ByteArray {
        val iv = ByteArray(16)
        secureRandom.nextBytes(iv)

        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(attachmentKeys.encKey, "AES"), IvParameterSpec(iv))
        val ct = cipher.doFinal(plaintext)

        val hmac = Mac.getInstance("HmacSHA256")
        hmac.init(SecretKeySpec(attachmentKeys.macKey, "HmacSHA256"))
        hmac.update(iv)
        hmac.update(ct)
        val macBytes = hmac.doFinal()

        return ByteArray(1 + 16 + 32 + ct.size).apply {
            this[0] = 2.toByte()
            System.arraycopy(iv, 0, this, 1, 16)
            System.arraycopy(macBytes, 0, this, 17, 32)
            System.arraycopy(ct, 0, this, 49, ct.size)
        }
    }

    fun decryptAttachmentBytes(encryptedPayload: ByteArray, attachmentKeys: SymmetricKeys): ByteArray {
        require(encryptedPayload.size > 49) { "Archivo adjunto cifrado inválido o vacío" }
        val encType = encryptedPayload[0].toInt() and 0xFF
        require(encType == 2) { "Tipo de cifrado de adjunto no soportado: $encType" }

        val iv = encryptedPayload.copyOfRange(1, 17)
        val macBytes = encryptedPayload.copyOfRange(17, 49)
        val ct = encryptedPayload.copyOfRange(49, encryptedPayload.size)

        val hmac = Mac.getInstance("HmacSHA256")
        hmac.init(SecretKeySpec(attachmentKeys.macKey, "HmacSHA256"))
        hmac.update(iv)
        hmac.update(ct)
        val expectedMac = hmac.doFinal()
        if (!MessageDigest.isEqual(expectedMac, macBytes)) {
            throw SecurityException("Error de verificación MAC al descifrar archivo adjunto")
        }
        return aesCbcDecrypt(ct, attachmentKeys.encKey, iv)
    }
}
