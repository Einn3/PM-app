package com.example.crypto

import android.net.Uri
import java.nio.ByteBuffer
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

data class TotpSnapshot(
    val code: String,
    val formattedCode: String,
    val remainingSeconds: Int,
    val periodSeconds: Int,
    val progress: Float
)

object TotpGenerator {

    fun isValidSecret(rawSecretOrUri: String): Boolean {
        val trimmed = rawSecretOrUri.trim()
        if (trimmed.isEmpty()) return false
        val secret = if (trimmed.startsWith("otpauth://", ignoreCase = true)) {
            runCatching { Uri.parse(trimmed).getQueryParameter("secret") }.getOrNull() ?: return false
        } else {
            trimmed
        }
        return isValidBase32(secret)
    }

    fun generate(rawSecretOrUri: String, nowMs: Long = System.currentTimeMillis()): TotpSnapshot? {
        val trimmed = rawSecretOrUri.trim()
        if (trimmed.isEmpty()) return null

        var secret = trimmed
        var period = 30
        var digits = 6
        var algorithm = "HmacSHA1"

        if (trimmed.startsWith("otpauth://", ignoreCase = true)) {
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
            secret = parsed.getQueryParameter("secret") ?: return null
            period = parsed.getQueryParameter("period")?.toIntOrNull()?.coerceIn(10, 120) ?: 30
            digits = parsed.getQueryParameter("digits")?.toIntOrNull()?.coerceIn(6, 8) ?: 6
            algorithm = when (parsed.getQueryParameter("algorithm")?.uppercase(Locale.US)) {
                "SHA256" -> "HmacSHA256"
                "SHA512" -> "HmacSHA512"
                else -> "HmacSHA1"
            }
        }

        val keyBytes = decodeBase32(secret) ?: return null
        if (keyBytes.isEmpty()) return null

        val hash = try {
            val epochSeconds = nowMs / 1000L
            val counter = epochSeconds / period
            val msg = ByteBuffer.allocate(8).putLong(counter).array()
            val mac = Mac.getInstance(algorithm)
            mac.init(SecretKeySpec(keyBytes, algorithm))
            mac.doFinal(msg)
        } finally {
            keyBytes.fill(0)
        }

        val epochSeconds = nowMs / 1000L
        val elapsedInStep = (epochSeconds % period).toInt()
        val remaining = period - elapsedInStep
        val progress = remaining.toFloat() / period.toFloat()

        val offset = hash.last().toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val modulo = 10.0.pow(digits.toDouble()).toInt()
        val otp = (binary % modulo).toString().padStart(digits, '0')
        val formatted = if (otp.length == 6) "${otp.substring(0, 3)} ${otp.substring(3)}" else otp

        return TotpSnapshot(
            code = otp,
            formattedCode = formatted,
            remainingSeconds = remaining,
            periodSeconds = period,
            progress = progress.coerceIn(0f, 1f)
        )
    }

    private fun isValidBase32(input: String): Boolean {
        var count = 0
        for (ch in input) {
            when (ch) {
                '=', ' ', '-' -> Unit
                in 'A'..'Z', in 'a'..'z', in '2'..'7' -> count++
                else -> return false
            }
        }
        return count >= 2
    }

    private fun decodeBase32(input: String): ByteArray? {
        val clean = input.uppercase(Locale.US)
            .replace("=", "")
            .replace(" ", "")
            .replace("-", "")
        if (clean.isEmpty()) return null

        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val out = ArrayList<Byte>((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0

        for (ch in clean) {
            val valIdx = alphabet.indexOf(ch)
            if (valIdx < 0) return null
            buffer = (buffer shl 5) or valIdx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}
