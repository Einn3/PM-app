package com.example.autofill

import com.example.data.model.CipherType
import com.example.data.model.CipherUri
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import com.example.data.repository.VaultRepository
import com.example.network.Fido2CredentialDto
import java.time.Instant

/**
 * Operaciones WebAuthn compartidas entre el servicio (ruta directa) y la
 * Activity del flujo directo (ruta por entries). No tocan UI ni intents.
 */
object PasskeyOperations {

    /**
     * Crea una passkey (par de claves P-256 + attestation fmt "none") y la
     * guarda en [existingCipher] o en un login nuevo para [data]. Devuelve
     * el JSON de registro y el cipher guardado.
     */
    suspend fun createPasskey(
        repository: VaultRepository,
        data: CreatePasskeyRequestData,
        origin: String,
        existingCipher: VaultCipher?
    ): Result<Pair<String, VaultCipher>> = runCatching {
        val keys = PasskeyCrypto.generateP256KeyPair()
        val credentialIdBytes = PasskeyCrypto.randomBytes(16)
        val credentialIdB64 = PasskeyCrypto.base64UrlEncode(credentialIdBytes)

        val clientDataJson = PasskeyCrypto.buildClientDataJson(
            type = "webauthn.create",
            challengeB64 = data.challengeB64,
            origin = origin
        )
        val attestationObject = PasskeyCrypto.buildAttestationObject(
            rpId = data.rpId,
            credentialId = credentialIdBytes,
            x = keys.publicX,
            y = keys.publicY
        )
        val responseJson = WebAuthnJson.buildCreateResponseJson(
            credentialIdB64 = credentialIdB64,
            clientDataJsonB64 = PasskeyCrypto.base64UrlEncode(clientDataJson.toByteArray(Charsets.UTF_8)),
            attestationObjectB64 = PasskeyCrypto.base64UrlEncode(attestationObject)
        )

        val credential = Fido2CredentialDto(
            credentialId = credentialIdB64,
            keyType = "2",
            keyAlgorithm = "-7",
            keyCurve = "1",
            keyValue = keys.privateKeyPkcs8B64,
            rpId = data.rpId,
            rpName = data.rpName,
            counter = "0",
            userHandle = data.userIdB64,
            userName = data.userName,
            userDisplayName = data.userDisplayName,
            discoverable = "true",
            creationDate = Instant.now().toString()
        )

        val target = existingCipher?.takeIf { it.type == CipherType.LOGIN && it.login != null }
        val toSave = if (target != null) {
            val login = target.login!!
            target.copy(login = login.copy(passkeys = login.passkeys + credential))
        } else {
            VaultCipher(
                id = "",
                type = CipherType.LOGIN,
                name = data.rpName.ifBlank { data.rpId },
                login = LoginData(
                    username = data.userName,
                    uris = listOf(CipherUri("https://${data.rpId}")),
                    passkeys = listOf(credential)
                )
            )
        }
        val saved = repository.saveCipher(toSave, target == null).getOrThrow()
        responseJson to saved
    }

    /**
     * Firma una aserción con la passkey guardada y sube su contador.
     * Devuelve el JSON de autenticación.
     *
     * Si [clientDataHash] viene dado (el cliente ya construyó su propio
     * clientDataJSON), se firma sobre ese hash; el clientDataJSON de la
     * respuesta se reconstruye igual que siempre (best-effort).
     */
    suspend fun assertPasskey(
        repository: VaultRepository,
        data: GetPasskeyRequestData,
        origin: String,
        cipher: VaultCipher,
        credential: Fido2CredentialDto,
        clientDataHash: ByteArray? = null
    ): Result<String> = runCatching {
        val keyValue = credential.keyValue
            ?: error("La passkey no tiene clave privada guardada")
        val privateKey = PasskeyCrypto.privateKeyFromPkcs8B64(keyValue)
        val counter = (credential.counter?.toIntOrNull() ?: 0) + 1

        val clientDataJson = PasskeyCrypto.buildClientDataJson(
            type = "webauthn.get",
            challengeB64 = data.challengeB64,
            origin = origin
        )
        val hashToSign = clientDataHash
            ?: PasskeyCrypto.sha256(clientDataJson.toByteArray(Charsets.UTF_8))
        val authenticatorData = PasskeyCrypto.buildAuthenticatorData(
            rpId = data.rpId,
            flags = 0x05, // UP | UV: la bóveda está desbloqueada
            counter = counter
        )
        val signature = PasskeyCrypto.sign(privateKey, authenticatorData + hashToSign)
        val responseJson = WebAuthnJson.buildGetResponseJson(
            // Sin el prefijo "b64." de almacenamiento Bitwarden: id/rawId
            // de la respuesta WebAuthn van en base64url crudo.
            credentialIdB64 = VaultMatcher.normalizeCredentialId(credential.credentialId),
            clientDataJsonB64 = PasskeyCrypto.base64UrlEncode(clientDataJson.toByteArray(Charsets.UTF_8)),
            authenticatorDataB64 = PasskeyCrypto.base64UrlEncode(authenticatorData),
            signatureB64 = PasskeyCrypto.base64UrlEncode(signature),
            userHandleB64 = credential.userHandle
        )

        // Subir el contador (best-effort: si falla el guardado, la firma ya es válida).
        val login = cipher.login
        if (login != null) {
            val updated = login.passkeys.map {
                val same = VaultMatcher.normalizeCredentialId(it.credentialId) ==
                    VaultMatcher.normalizeCredentialId(credential.credentialId)
                if (same) it.copy(counter = counter.toString()) else it
            }
            runCatching {
                repository.saveCipher(cipher.copy(login = login.copy(passkeys = updated)), isNew = false)
            }
        }
        responseJson
    }
}
