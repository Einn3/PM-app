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

    /** Dominio registrable ingenuo: últimas dos etiquetas (login.github.com -> github.com). */
    fun baseDomain(host: String): String? {
        val parts = host.trim().lowercase().split(".").filter { it.isNotEmpty() }
        if (parts.size < 2) return null
        return parts.takeLast(2).joinToString(".")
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
        return ciphers
            .filter { it.type == CipherType.LOGIN && !it.isDeleted && it.login != null }
            .flatMap { cipher ->
                cipher.login!!.passkeys.mapNotNull { passkey ->
                    val rp = passkey.rpId?.trim()?.lowercase().orEmpty()
                    if (rp != wanted) return@mapNotNull null
                    if (allowedCredentialIds != null) {
                        val id = passkey.credentialId.orEmpty()
                        if (id.isEmpty() || id !in allowedCredentialIds) return@mapNotNull null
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
