package com.example.autofill

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.credentials.CreateCredentialRequest
import androidx.credentials.CreateCredentialResponse
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CreatePasswordResponse
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetPasswordRequest
import androidx.credentials.GetPublicKeyCredentialRequest
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.provider.BeginCreateCredentialRequest
import androidx.credentials.provider.BeginCreateCredentialResponse
import androidx.credentials.provider.BeginCreatePasswordCredentialRequest
import androidx.credentials.provider.BeginCreatePublicKeyCredentialRequest
import androidx.credentials.provider.BeginGetCredentialRequest
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.BeginGetPasswordOption
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.CredentialProviderService
import androidx.credentials.provider.PasswordCredentialEntry
import androidx.credentials.provider.ProviderClearCredentialStateRequest
import androidx.credentials.provider.PublicKeyCredentialEntry
import com.example.MainActivity
import com.example.NodeWardenApplication
import com.example.R
import com.example.data.model.AuthState
import com.example.data.model.CipherType
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Proveedor de credenciales de Trazos (Android 14+): sirve passkeys
 * (crear y usar) y contraseñas guardadas a través de Credential Manager.
 *
 * Flujo: la fase begin devuelve entradas; cada entrada abre
 * [CredentialFlowActivity], que confirma con el usuario y devuelve la
 * respuesta por PendingIntentHandler. La ruta directa (onCreate/onGet)
 * hace el trabajo en el servicio.
 *
 * Limitación conocida (v1): si la bóveda está bloqueada, las entradas
 * abren la app para desbloquear y hay que volver a invocar el diálogo
 * (no hay reanudación automática tras el desbloqueo).
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class TrazosCredentialProviderService : CredentialProviderService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository get() = (applicationContext as NodeWardenApplication).vaultRepository

    // ---- Fase begin: crear ----

    override fun onBeginCreateCredentialRequest(
        request: BeginCreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException>
    ) {
        serviceScope.launch {
            try {
                repository.ensureInitialized()
                val unlocked = repository.authState.value is AuthState.Unlocked
                val response = when (request) {
                    is BeginCreatePublicKeyCredentialRequest -> beginCreatePasskey(request, unlocked)
                    is BeginCreatePasswordCredentialRequest -> beginCreatePassword(unlocked)
                    else -> BeginCreateCredentialResponse()
                }
                callback.onResult(response)
            } catch (e: Exception) {
                callback.onError(CreateCredentialException(CreateCredentialException.TYPE_UNKNOWN, e.message))
            }
        }
    }

    private fun beginCreatePasskey(
        request: BeginCreatePublicKeyCredentialRequest,
        unlocked: Boolean
    ): BeginCreateCredentialResponse {
        val data = WebAuthnJson.parseCreateRequest(request.requestJson)
            ?: return BeginCreateCredentialResponse()
        if (!unlocked) return BeginCreateCredentialResponse(createEntries = listOf(unlockEntry(data.rpId)))
        val ciphers = repository.ciphers.value
        val matches = VaultMatcher.matchLogins(ciphers, data.rpId)
        val entries = if (matches.isEmpty()) {
            listOf(
                PublicKeyCredentialEntry(
                    accountName = data.userName.ifBlank { data.rpId },
                    displayName = "Guardar passkey nueva en ${data.rpName}",
                    pendingIntent = flowPendingIntent(
                        CredentialFlowActivity.ACTION_CREATE_PASSKEY,
                        cipherId = null,
                        credentialId = null
                    ),
                    icon = providerIcon()
                )
            )
        } else {
            matches.take(5).map { cipher ->
                PublicKeyCredentialEntry(
                    accountName = cipher.login?.username?.ifBlank { cipher.name } ?: cipher.name,
                    displayName = "Guardar passkey en ${cipher.name} (${data.rpName})",
                    pendingIntent = flowPendingIntent(
                        CredentialFlowActivity.ACTION_CREATE_PASSKEY,
                        cipherId = cipher.id,
                        credentialId = null
                    ),
                    icon = providerIcon()
                )
            }
        }
        return BeginCreateCredentialResponse(createEntries = entries)
    }

    private fun beginCreatePassword(unlocked: Boolean): BeginCreateCredentialResponse {
        if (!unlocked) return BeginCreateCredentialResponse(createEntries = listOf(unlockEntry("Trazos")))
        return BeginCreateCredentialResponse(
            createEntries = listOf(
                PasswordCredentialEntry(
                    accountName = "Guardar contraseña en Trazos",
                    displayName = "Guardar esta contraseña en tu bóveda",
                    pendingIntent = flowPendingIntent(
                        CredentialFlowActivity.ACTION_CREATE_PASSWORD,
                        cipherId = null,
                        credentialId = null
                    ),
                    icon = providerIcon()
                )
            )
        )
    }

    // ---- Fase begin: obtener ----

    override fun onBeginGetCredentialRequest(
        request: BeginGetCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginGetCredentialResponse, GetCredentialException>
    ) {
        serviceScope.launch {
            try {
                repository.ensureInitialized()
                val unlocked = repository.authState.value is AuthState.Unlocked
                val entries = mutableListOf<androidx.credentials.provider.CredentialEntry>()
                val ciphers = repository.ciphers.value
                if (!unlocked) {
                    entries += unlockEntry(request.callingAppInfo.packageName)
                } else {
                    for (option in request.credentialOptions) {
                        when (option) {
                            is BeginGetPublicKeyCredentialOption -> {
                                val data = WebAuthnJson.parseGetRequest(option.requestJson) ?: continue
                                val allowed = data.allowCredentialIds.toSet().takeIf { it.isNotEmpty() }
                                VaultMatcher.matchPasskeys(ciphers, data.rpId, allowed).take(5).forEach { match ->
                                    entries += PublicKeyCredentialEntry(
                                        accountName = match.passkey.userName?.ifBlank { match.cipher.name }
                                            ?: match.cipher.name,
                                        displayName = "${match.cipher.name} · ${match.passkey.rpId ?: data.rpId}",
                                        pendingIntent = flowPendingIntent(
                                            CredentialFlowActivity.ACTION_GET_PASSKEY,
                                            cipherId = match.cipher.id,
                                            credentialId = match.passkey.credentialId
                                        ),
                                        icon = providerIcon()
                                    )
                                }
                            }
                            is BeginGetPasswordOption -> {
                                VaultMatcher.matchLogins(ciphers, request.callingAppInfo.packageName)
                                    .take(5).forEach { cipher ->
                                        val login = cipher.login ?: return@forEach
                                        entries += PasswordCredentialEntry(
                                            accountName = login.username.ifBlank { cipher.name },
                                            displayName = cipher.name,
                                            pendingIntent = flowPendingIntent(
                                                CredentialFlowActivity.ACTION_GET_PASSWORD,
                                                cipherId = cipher.id,
                                                credentialId = null
                                            ),
                                            icon = providerIcon()
                                        )
                                    }
                            }
                        }
                    }
                }
                callback.onResult(BeginGetCredentialResponse(getEntries = entries))
            } catch (e: Exception) {
                callback.onError(GetCredentialException(GetCredentialException.TYPE_UNKNOWN, e.message))
            }
        }
    }

    // ---- Ruta directa: crear ----

    override fun onCreateCredentialRequest(
        request: CreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<CreateCredentialResponse, CreateCredentialException>
    ) {
        serviceScope.launch {
            try {
                repository.ensureInitialized()
                if (repository.authState.value !is AuthState.Unlocked) {
                    callback.onError(CreateCredentialException(CreateCredentialException.TYPE_UNKNOWN, "Bóveda bloqueada"))
                    return@launch
                }
                when (request) {
                    is CreatePublicKeyCredentialRequest -> {
                        val data = WebAuthnJson.parseCreateRequest(request.requestJson)
                            ?: error("Petición de passkey inválida")
                        val origin = request.origin ?: "https://${data.rpId}"
                        val existing = VaultMatcher.bestLoginForRpId(repository.ciphers.value, data.rpId)
                        val (responseJson, _) = PasskeyOperations.createPasskey(
                            repository, data, origin, existing
                        ).getOrThrow()
                        callback.onResult(CreatePublicKeyCredentialResponse(responseJson))
                    }
                    is CreatePasswordRequest -> {
                        repository.saveCipher(
                            VaultCipher(
                                id = "",
                                type = CipherType.LOGIN,
                                name = request.username.ifBlank { "Login guardado" },
                                login = LoginData(
                                    username = request.username,
                                    password = request.password
                                )
                            ),
                            isNew = true
                        ).getOrThrow()
                        callback.onResult(CreatePasswordResponse())
                    }
                    else -> callback.onError(
                        CreateCredentialException(CreateCredentialException.TYPE_UNKNOWN, "Tipo no soportado")
                    )
                }
            } catch (e: Exception) {
                callback.onError(CreateCredentialException(CreateCredentialException.TYPE_UNKNOWN, e.message))
            }
        }
    }

    // ---- Ruta directa: obtener ----

    override fun onGetCredentialRequest(
        request: GetCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<GetCredentialResponse, GetCredentialException>
    ) {
        serviceScope.launch {
            try {
                repository.ensureInitialized()
                if (repository.authState.value !is AuthState.Unlocked) {
                    callback.onError(GetCredentialException(GetCredentialException.TYPE_NO_CREDENTIAL, "Bóveda bloqueada"))
                    return@launch
                }
                when (request) {
                    is GetPublicKeyCredentialRequest -> {
                        val data = WebAuthnJson.parseGetRequest(request.requestJson)
                            ?: error("Petición de passkey inválida")
                        val origin = request.origin ?: "https://${data.rpId}"
                        val allowed = data.allowCredentialIds.toSet().takeIf { it.isNotEmpty() }
                        val match = VaultMatcher.matchPasskeys(repository.ciphers.value, data.rpId, allowed)
                            .firstOrNull()
                            ?: run {
                                callback.onError(GetCredentialException(GetCredentialException.TYPE_NO_CREDENTIAL, "Sin passkeys para ${data.rpId}"))
                                return@launch
                            }
                        val responseJson = PasskeyOperations.assertPasskey(
                            repository, data, origin, match.cipher, match.passkey
                        ).getOrThrow()
                        callback.onResult(GetCredentialResponse(PublicKeyCredential(responseJson)))
                    }
                    is GetPasswordRequest -> {
                        // La ruta directa no trae contexto de app/sitio para elegir
                        // un login: las contraseñas se sirven por el flujo de
                        // entries (onBeginGetCredentialRequest).
                        callback.onError(
                            GetCredentialException(
                                GetCredentialException.TYPE_NO_CREDENTIAL,
                                "Usa el diálogo de credenciales para elegir la contraseña"
                            )
                        )
                    }
                    else -> callback.onError(
                        GetCredentialException(GetCredentialException.TYPE_UNKNOWN, "Tipo no soportado")
                    )
                }
            } catch (e: Exception) {
                callback.onError(GetCredentialException(GetCredentialException.TYPE_UNKNOWN, e.message))
            }
        }
    }

    override fun onClearCredentialStateRequest(
        request: ProviderClearCredentialStateRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<androidx.credentials.provider.ClearCredentialStateResponse, androidx.credentials.exceptions.ClearCredentialException>
    ) {
        // Trazos no guarda estado de credenciales fuera del vault.
        callback.onResult(androidx.credentials.provider.ClearCredentialStateResponse())
    }

    // ---- Utilidades ----

    private fun providerIcon(): Icon = Icon.createWithResource(this, R.mipmap.ic_launcher)

    private fun unlockEntry(label: String): PublicKeyCredentialEntry =
        PublicKeyCredentialEntry(
            accountName = "Desbloquear Trazos",
            displayName = "Desbloquea tu bóveda para $label y vuelve a intentarlo",
            pendingIntent = PendingIntent.getActivity(
                this, 9001,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            ),
            icon = providerIcon()
        )

    private fun flowPendingIntent(action: String, cipherId: String?, credentialId: String?): PendingIntent {
        val intent = Intent(this, CredentialFlowActivity::class.java).apply {
            this.action = action
            putExtra(CredentialFlowActivity.EXTRA_CIPHER_ID, cipherId)
            putExtra(CredentialFlowActivity.EXTRA_CREDENTIAL_ID, credentialId)
        }
        val code = (action + (cipherId ?: "") + (credentialId ?: "")).hashCode()
        return PendingIntent.getActivity(
            this, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
