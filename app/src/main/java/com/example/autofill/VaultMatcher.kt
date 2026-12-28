package com.example.autofill

import com.example.data.model.CipherType
import com.example.data.model.VaultCipher
import com.example.data.model.extractHost
import com.example.network.Fido2CredentialDto

/**
 * Lógica pura de matching entre lo que pide otra app (dominio web o paquete
 * Android) y los logins/passkeys del vault. Sin dependencias de Android:
 * se prueba con JUnit plano.
 *
 * Reglas de match de logins (de mayor a menor prioridad):
 * - URI `androidapp://<paquete>` igual al paquete que pide: 100
 * - host de la URI igual al identificador pedido: 100
 * - URI guardada igual al paquete (el usuario guardó el paquete como URI): 90
 * - mismo dominio base (p. ej. login.github.com ~ github.com): 70
 * - subdominio de uno u otro lado: 60
 */
object VaultMatcher {

    data class ScoredLogin(val cipher: VaultCipher, val score: Int)

    fun matchLogins(
        ciphers: List<VaultCipher>,
        identifier: String
    ): List<VaultCipher> {
        val wanted = identifier.trim().lowercase()
        if (wanted.isEmpty()) return emptyList()
        return ciphers
            .filter { it.type == CipherType.LOGIN && !it.isDeleted && it.login != null }
            .mapNotNull { cipher ->
                val best = cipher.login!!.uris
                    .map { scoreUri(it.uri, wanted) }
                    .maxOrNull() ?: 0
                if (best > 0) ScoredLogin(cipher, best) else null
            }
            .sortedWith(compareByDescending<ScoredLogin> { it.score }.thenBy { it.cipher.name })
            .map { it.cipher }
    }

    fun scoreUri(rawUri: String, wanted: String): Int {
        val uri = rawUri.trim().lowercase()
        if (uri.isEmpty()) return 0
        if (uri.startsWith("androidapp://")) {
            val appId = uri.removePrefix("androidapp://").substringBefore("/").trim()
            return if (appId.isNotEmpty() && appId == wanted) 100 else 0
        }
        val host = extractHost(uri)?.lowercase()
        if (host == null) {
            // La URI guardada no es una URL (p. ej. un paquete guardado tal cual).
            return if (uri == wanted) 90 else 0
        }
        if (host == wanted) return 100
        val hostBase = baseDomain(host)
        val wantedBase = baseDomain(wanted)
        if (hostBase != null && hostBase == wantedBase) return 70
        if (host.endsWith(".$wanted") || wanted.endsWith(".$host")) return 60
        return 0
    }

    /**
     * Sufijos públicos de dos etiquetas frecuentes: con ellos el dominio
     * registrable son tres etiquetas (www.mercadolibre.com.mx ->
     * mercadolibre.com.mx, no com.mx).
     */
    private val twoLabelSuffixes = setOf(
        "com.mx", "com.br", "com.ar", "com.co", "com.pe", "com.ve", "com.ec",
        "com.gt", "com.uy", "com.py", "com.bo", "com.do", "com.cu", "com.pa",
        "co.uk", "org.uk", "ac.uk", "gov.uk", "co.jp", "co.kr", "co.in",
        "com.au", "net.au", "org.au", "com.cn", "com.tw", "com.hk", "com.sg",
        "co.nz", "co.za", "com.tr", "com.pl", "com.ru", "com.ua", "com.vn",
        "com.ph", "com.my", "com.id", "com.pk", "com.bd", "com.ng", "com.eg",
        "com.sa", "com.ae", "co.il", "com.kw", "com.qa"
    )

    /** Dominio registrable: últimas dos etiquetas (login.github.com -> github.com),
     *  tres si el sufijo público es de dos (mercadolibre.com.mx). */
    fun baseDomain(host: String): String? {
        val parts = host.trim().lowercase().split(".").filter { it.isNotEmpty() }
        if (parts.size < 2) return null
        val lastTwo = parts.takeLast(2).joinToString(".")
        return if (lastTwo in twoLabelSuffixes && parts.size >= 3) {
            parts.takeLast(3).joinToString(".")
        } else {
            lastTwo
        }
    }

    /**
     * credentialId listo para WebAuthn: Bitwarden lo almacena con prefijo
     * "b64." (p. ej. passkeys migradas de Proton), pero allowCredentials y
     * la respuesta id/rawId usan el base64url crudo, sin prefijo.
     */
    fun normalizeCredentialId(credentialId: String?): String =
        credentialId?.trim()?.removePrefix("b64.").orEmpty()

    /**
     * ¿La passkey guardada con [storedRpId] sirve para una petición con
     * [wantedRpId]? Igualdad exacta, o uno es subdominio del otro dentro
     * del mismo dominio registrable (www.dropbox.com ~ dropbox.com,
     * accounts.google.com ~ google.com). Subdominios hermanos no cuentan.
     */
    fun rpIdMatches(storedRpId: String, wantedRpId: String): Boolean {
        val stored = storedRpId.trim().lowercase()
        val wanted = wantedRpId.trim().lowercase()
        if (stored.isEmpty() || wanted.isEmpty()) return false
        if (stored == wanted) return true
        val subdomain = stored.endsWith(".$wanted") || wanted.endsWith(".$stored")
        if (!subdomain) return false
        val storedBase = baseDomain(stored)
        return storedBase != null && storedBase == baseDomain(wanted)
    }

    data class PasskeyMatch(val cipher: VaultCipher, val passkey: Fido2CredentialDto)

    /**
     * Passkeys de un rpId. Si [allowedCredentialIds] no es null, solo las
     * credenciales de esa lista (allowCredentials de la petición WebAuthn).
     */
    fun matchPasskeys(
        ciphers: List<VaultCipher>,
        rpId: String,
        allowedCredentialIds: Set<String>? = null
    ): List<PasskeyMatch> {
        val wanted = rpId.trim().lowercase()
        if (wanted.isEmpty()) return emptyList()
        val allowed = allowedCredentialIds?.map { normalizeCredentialId(it) }?.toSet()
        return ciphers
            .filter { it.type == CipherType.LOGIN && !it.isDeleted && it.login != null }
            .flatMap { cipher ->
                cipher.login!!.passkeys.mapNotNull { passkey ->
                    val rp = passkey.rpId?.trim()?.lowercase().orEmpty()
                    if (!rpIdMatches(rp, wanted)) return@mapNotNull null
                    if (allowed != null) {
                        val id = normalizeCredentialId(passkey.credentialId)
                        if (id.isEmpty() || id !in allowed) return@mapNotNull null
                    }
                    PasskeyMatch(cipher, passkey)
                }
            }
            .sortedBy { it.cipher.name }
    }

    /** Mejor login para crear una passkey de [rpId] (para la lista de entradas). */
    fun bestLoginForRpId(ciphers: List<VaultCipher>, rpId: String): VaultCipher? =
        matchLogins(ciphers, rpId).firstOrNull()
}
