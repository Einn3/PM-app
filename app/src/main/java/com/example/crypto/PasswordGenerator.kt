package com.example.crypto

import com.example.data.model.PasswordStrength
import java.security.SecureRandom
import kotlin.math.log2

data class PasswordAnalysis(
    val entropyBits: Double,
    val strength: PasswordStrength,
    val crackTimeLabel: String
)

object PasswordGenerator {
    private val random = SecureRandom()

    private const val UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWER = "abcdefghijklmnopqrstuvwxyz"
    private const val DIGITS = "0123456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{};:,.?"

    private const val UPPER_NO_AMBIGUOUS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER_NO_AMBIGUOUS = "abcdefghijkmnopqrstuvwxyz"
    private const val DIGITS_NO_AMBIGUOUS = "23456789"

    private val wordlist = listOf(
        "atlas", "bruma", "cobalto", "duna", "eclipse", "faro", "glaciar", "halcon",
        "isla", "jade", "krypton", "lumen", "marea", "nube", "obsidian", "prisma",
        "cuarzo", "roble", "selva", "titan", "umbral", "vector", "xenon", "yunque",
        "zafiro", "aurora", "boveda", "cifra", "delta", "enigma", "forja", "gema",
        "horus", "ion", "junco", "karma", "lince", "matriz", "nodo", "omega",
        "pulso", "quasar", "radar", "sigma", "trama", "urano", "verso", "zenit",
        "acero", "balsa", "cauce", "draco", "esfera", "flujo", "grava", "hielo",
        "impar", "jarra", "kelvin", "lago", "monte", "nexo", "orbe", "puerto",
        "rayo", "sendero", "torre", "vuelo", "amber", "beacon", "cipher", "vault"
    )

    fun generatePassword(
        length: Int = 20,
        includeUpper: Boolean = true,
        includeLower: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true,
        avoidAmbiguous: Boolean = true
    ): String {
        val pools = mutableListOf<String>()
        if (includeUpper) pools += if (avoidAmbiguous) UPPER_NO_AMBIGUOUS else UPPER
        if (includeLower) pools += if (avoidAmbiguous) LOWER_NO_AMBIGUOUS else LOWER
        if (includeDigits) pools += if (avoidAmbiguous) DIGITS_NO_AMBIGUOUS else DIGITS
        if (includeSymbols) pools += SYMBOLS

        if (pools.isEmpty()) pools += LOWER

        val safeLength = length.coerceIn(6, 64)
        val chars = CharArray(safeLength)
        val combined = pools.joinToString("")

        // Guarantee at least one character from each selected pool
        val requiredCount = minOf(pools.size, safeLength)
        for (i in 0 until requiredCount) {
            val pool = pools[i]
            chars[i] = pool[random.nextInt(pool.length)]
        }
        for (i in requiredCount until safeLength) {
            chars[i] = combined[random.nextInt(combined.length)]
        }

        // Fisher-Yates shuffle
        for (i in chars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return String(chars)
    }

    fun generatePassphrase(
        wordCount: Int = 5,
        separator: String = "-",
        capitalize: Boolean = true,
        includeNumber: Boolean = true
    ): String {
        val count = wordCount.coerceIn(3, 12)
        val chosen = (0 until count).map {
            val raw = wordlist[random.nextInt(wordlist.size)]
            if (capitalize) raw.replaceFirstChar { it.uppercaseChar() } else raw
        }.toMutableList()

        if (includeNumber) {
            val idx = random.nextInt(chosen.size)
            chosen[idx] = "${chosen[idx]}${random.nextInt(10)}"
        }
        return chosen.joinToString(separator)
    }

    fun analyze(password: String): PasswordAnalysis {
        if (password.isEmpty()) {
            return PasswordAnalysis(0.0, PasswordStrength.WEAK, "Instantáneo")
        }
        var pool = 0
        if (password.any { it.isLowerCase() }) pool += 26
        if (password.any { it.isUpperCase() }) pool += 26
        if (password.any { it.isDigit() }) pool += 10
        if (password.any { !it.isLetterOrDigit() }) pool += 32

        val uniqueChars = password.toSet().size
        val effectiveLength = password.length * (0.4 + 0.6 * (uniqueChars.toDouble() / password.length))
        val entropy = if (pool > 0) effectiveLength * log2(pool.toDouble()) else 0.0

        val strength = when {
            entropy < 42.0 || password.length < 8 -> PasswordStrength.WEAK
            entropy < 62.0 -> PasswordStrength.FAIR
            entropy < 84.0 -> PasswordStrength.GOOD
            else -> PasswordStrength.STRONG
        }

        val crackLabel = when {
            entropy < 35.0 -> "Segundos"
            entropy < 50.0 -> "Horas / días"
            entropy < 68.0 -> "Años"
            entropy < 90.0 -> "Siglos"
            else -> "Milenios"
        }

        return PasswordAnalysis(entropy, strength, crackLabel)
    }
}
