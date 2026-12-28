package com.example.autofill

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.credentials.exceptions.CreateCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.provider.AuthenticationAction
import androidx.credentials.provider.BeginCreateCredentialRequest
import androidx.credentials.provider.BeginCreateCredentialResponse
import androidx.credentials.provider.BeginCreatePasswordCredentialRequest
import androidx.credentials.provider.BeginCreatePublicKeyCredentialRequest
import androidx.credentials.provider.BeginGetCredentialRequest
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.CreateEntry
import androidx.credentials.provider.CredentialProviderService
import androidx.credentials.provider.ProviderClearCredentialStateRequest
import com.example.MainActivity
import com.example.NodeWardenApplication
import com.example.data.model.AuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Proveedor de credenciales de Trazos (Android 14+): sirve passkeys
 * (crear y usar) y contraseñas guardadas a través de Credential Manager.
 *
 * Solo existe la fase begin: aquí se devuelven entradas y cada entrada abre
 * [CredentialFlowActivity], que ejecuta directo (elegir la entrada ya es
 * el consentimiento) y devuelve la
 * respuesta por PendingIntentHandler. No hay ruta directa onCreate/onGet en
 * la API del proveedor.
 *
 * Bóveda bloqueada: en get se devuelve una AuthenticationAction que abre
 * [CredentialUnlockActivity] (al desbloquear, reconstruye las entradas y
 * las devuelve por setBeginGetCredentialResponse). En create no existe ese
 * mecanismo, así que la entrada abre la app para desbloquear y hay que
 * volver a invocar el diálogo.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class TrazosCredentialProviderService : CredentialProviderService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository get() = (applicationContext as NodeWardenApplication).vaultRepository

    override fun onBeginCreateCredentialRequest(
        request: BeginCreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, androidx.credentials.exceptions.CreateCredentialException>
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
                callback.onError(CreateCredentialUnknownException(e.message))
            }
        }
    }

    private fun beginCreatePasskey(
        request: BeginCreatePublicKeyCredentialRequest,
        unlocked: Boolean
    ): BeginCreateCredentialResponse {
        val data = WebAuthnJson.parseCreateRequest(request.requestJson)
            ?: return BeginCreateCredentialResponse()
        if (!unlocked) {
            return BeginCreateCredentialResponse(
                createEntries = listOf(
                    CreateEntry(
                        accountName = "Desbloquear Trazos",
                        pendingIntent = mainActivityPendingIntent(9001),
                        description = "Desbloquea tu bóveda para guardar la passkey y vuelve a intentarlo"
                    )
                )
            )
        }
        val matches = VaultMatcher.matchLogins(repository.ciphers.value, data.rpId)
        val entries = if (matches.isEmpty()) {
            listOf(
                CreateEntry(
                    accountName = data.userName.ifBlank { data.rpId },
                    pendingIntent = CredentialEntries.flowPendingIntent(
                        this,
                        CredentialFlowActivity.ACTION_CREATE_PASSKEY,
                        cipherId = null,
                        credentialId = null
                    ),
                    description = "Guardar passkey nueva en ${data.rpName}"
                )
            )
        } else {
            matches.take(5).map { cipher ->
                CreateEntry(
                    accountName = cipher.login?.username?.ifBlank { cipher.name } ?: cipher.name,
                    pendingIntent = CredentialEntries.flowPendingIntent(
                        this,
                        CredentialFlowActivity.ACTION_CREATE_PASSKEY,
                        cipherId = cipher.id,
                        credentialId = null
                    ),
                    description = "Guardar passkey en ${cipher.name} (${data.rpName})"
                )
            }
        }
        return BeginCreateCredentialResponse(createEntries = entries)
    }

    private fun beginCreatePassword(unlocked: Boolean): BeginCreateCredentialResponse {
        if (!unlocked) {
            return BeginCreateCredentialResponse(
                createEntries = listOf(
                    CreateEntry(
                        accountName = "Desbloquear Trazos",
                        pendingIntent = mainActivityPendingIntent(9001),
                        description = "Desbloquea tu bóveda para guardar la contraseña y vuelve a intentarlo"
                    )
                )
            )
        }
        return BeginCreateCredentialResponse(
            createEntries = listOf(
                CreateEntry(
                    accountName = "Guardar contraseña en Trazos",
                    pendingIntent = CredentialEntries.flowPendingIntent(
                        this,
                        CredentialFlowActivity.ACTION_CREATE_PASSWORD,
                        cipherId = null,
                        credentialId = null
                    ),
                    description = "Guardar esta contraseña cifrada en tu bóveda"
                )
            )
        )
    }

    override fun onBeginGetCredentialRequest(
        request: BeginGetCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginGetCredentialResponse, androidx.credentials.exceptions.GetCredentialException>
    ) {
        serviceScope.launch {
            try {
                repository.ensureInitialized()
                val unlocked = repository.authState.value is AuthState.Unlocked
                if (!unlocked) {
                    callback.onResult(
                        BeginGetCredentialResponse(
                            authenticationActions = listOf(
                                AuthenticationAction(
                                    title = "Desbloquear Trazos",
                                    pendingIntent = PendingIntent.getActivity(
                                        this@TrazosCredentialProviderService, 9002,
                                        Intent(
                                            this@TrazosCredentialProviderService,
                                            CredentialUnlockActivity::class.java
                                        ),
                                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                                    )
                                )
                            )
                        )
                    )
                    return@launch
                }
                val entries = CredentialEntries.buildGetEntries(
                    context = this@TrazosCredentialProviderService,
                    repository = repository,
                    options = request.beginGetCredentialOptions,
                    callingPackage = request.callingAppInfo?.packageName
                )
                callback.onResult(BeginGetCredentialResponse(credentialEntries = entries))
            } catch (e: Exception) {
                callback.onError(GetCredentialUnknownException(e.message))
            }
        }
    }

    override fun onClearCredentialStateRequest(
        request: ProviderClearCredentialStateRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<Void?, androidx.credentials.exceptions.ClearCredentialException>
    ) {
        // Trazos no guarda estado de credenciales fuera del vault.
        callback.onResult(null)
    }

    private fun mainActivityPendingIntent(requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            this, requestCode,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
