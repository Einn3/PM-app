package com.example.crypto

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.WifiData
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed interface ScannedQrPayload {
    data class Wifi(
        val ssid: String,
        val password: String,
        val securityType: String,
        val hidden: Boolean
    ) : ScannedQrPayload

    data class Totp(
        val secret: String,
        val label: String,
        val issuer: String
    ) : ScannedQrPayload

    data class RawText(val text: String) : ScannedQrPayload
}

object QrCodeHelper {

    fun generateQrBitmap(
        content: String,
        sizePx: Int = 640,
        darkColor: Int = Color.BLACK,
        lightColor: Int = Color.WHITE
    ): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                val offset = y * w
                for (x in 0 until w) {
                    pixels[offset + x] = if (matrix.get(x, y)) darkColor else lightColor
                }
            }
            Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565).apply {
                setPixels(pixels, 0, w, 0, 0, w, h)
            }
        }.getOrNull()
    }

    fun buildWifiQrPayload(wifi: WifiData): String {
        val sec = wifi.securityType.trim()
        val type = when {
            sec.contains("WEP", ignoreCase = true) -> "WEP"
            sec.contains("Sin", ignoreCase = true) ||
                sec.contains("Open", ignoreCase = true) ||
                sec.contains("Abierta", ignoreCase = true) ||
                wifi.password.isEmpty() -> "nopass"
            else -> "WPA"
        }
        val ssid = escapeWifiField(wifi.ssid)
        val pwd = escapeWifiField(wifi.password)
        val hiddenPart = if (wifi.hidden) "H:true;" else ""
        return if (type == "nopass") {
            "WIFI:T:nopass;S:$ssid;${hiddenPart};"
        } else {
            "WIFI:T:$type;S:$ssid;P:$pwd;${hiddenPart};"
        }
    }

    fun buildTotpQrPayload(accountName: String, secretOrUri: String): String {
        val trimmed = secretOrUri.trim()
        if (trimmed.startsWith("otpauth://", ignoreCase = true)) return trimmed
        val cleanSecret = trimmed.replace(" ", "").uppercase()
        val label = URLEncoder.encode(accountName.ifBlank { "NodeWarden" }, "UTF-8").replace("+", "%20")
        return "otpauth://totp/$label?secret=$cleanSecret&issuer=NodeWarden"
    }

    fun parseScannedQr(raw: String): ScannedQrPayload {
        val text = raw.trim()
        if (text.startsWith("WIFI:", ignoreCase = true)) {
            return parseWifiQr(text)
        }
        if (text.startsWith("otpauth://", ignoreCase = true)) {
            return parseOtpAuthQr(text) ?: ScannedQrPayload.RawText(text)
        }
        return ScannedQrPayload.RawText(text)
    }

    private fun parseWifiQr(raw: String): ScannedQrPayload.Wifi {
        val body = raw.substring(5)
        val tokens = splitUnescapedSemicolons(body)
        var type = "WPA2/WPA3"
        var ssid = ""
        var password = ""
        var hidden = false

        for (token in tokens) {
            val idx = token.indexOf(':')
            if (idx <= 0) continue
            val key = token.substring(0, idx).uppercase()
            val value = unescapeWifiField(token.substring(idx + 1))
            when (key) {
                "T" -> type = when (value.uppercase()) {
                    "WEP" -> "WEP"
                    "NOPASS" -> "Sin contraseña"
                    "SAE", "WPA3" -> "WPA3"
                    else -> "WPA2/WPA3"
                }
                "S" -> ssid = value
                "P" -> password = value
                "H" -> hidden = value.equals("true", ignoreCase = true)
            }
        }
        return ScannedQrPayload.Wifi(
            ssid = ssid,
            password = password,
            securityType = type,
            hidden = hidden
        )
    }

    private fun parseOtpAuthQr(raw: String): ScannedQrPayload.Totp? = runCatching {
        val uri = URI(raw)
        val pathLabel = uri.path.orEmpty().removePrefix("/")
        val decodedLabel = URLDecoder.decode(pathLabel, StandardCharsets.UTF_8.name())
        val params = uri.rawQuery.orEmpty()
            .split("&")
            .mapNotNull { pair ->
                val eq = pair.indexOf('=')
                if (eq <= 0) null
                else {
                    val k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8.name()).lowercase()
                    val v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8.name())
                    k to v
                }
            }
            .toMap()
        val secret = params["secret"].orEmpty().trim()
        if (secret.isBlank()) return@runCatching null
        val issuer = params["issuer"].orEmpty().trim()
        val cleanLabel = decodedLabel.substringAfter(":", decodedLabel).trim()
        ScannedQrPayload.Totp(
            secret = raw,
            label = cleanLabel,
            issuer = issuer
        )
    }.getOrNull()

    private fun escapeWifiField(input: String): String = buildString {
        input.forEach { ch ->
            if (ch == '\\' || ch == ';' || ch == ',' || ch == ':') append('\\')
            append(ch)
        }
    }

    private fun unescapeWifiField(input: String): String = buildString {
        var escaped = false
        for (ch in input) {
            if (escaped) {
                append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else {
                append(ch)
            }
        }
    }

    private fun splitUnescapedSemicolons(input: String): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in input) {
            if (escaped) {
                current.append(ch)
                escaped = false
            } else if (ch == '\\') {
                current.append(ch)
                escaped = true
            } else if (ch == ';') {
                if (current.isNotEmpty()) {
                    parts += current.toString()
                    current.clear()
                }
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) parts += current.toString()
        return parts
    }
}
