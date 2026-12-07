package com.example.autofill

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CreatePasswordResponse
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetPasswordRequest
import androidx.credentials.GetPublicKeyCredentialRequest
import androidx.credentials.PasswordCredential
import androidx.credentials.PublicKeyCredential
import androidx.credentials.provider.PendingIntentHandler
import androidx.lifecycle.lifecycleScope
import com.example.NodeWardenApplication
import com.example.data.model.AuthState
import com.example.data.model.CipherType
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import com.example.ui.theme.NodeWardenTheme
import kotlinx.coroutines.launch

/**
 * Confirmación del proveedor de credenciales: la fase begin del servicio
 * abre esta Activity con una entrada; aquí se muestra qué se va a crear
 * o usar y, al confirmar, se devuelve la respuesta por PendingIntentHandler.
 */
class CredentialFlowActivity : ComponentActivity() {

    companion object {
        const val ACTION_CREATE_PASSKEY = "com.example.autofill.CREATE_PASSKEY"
        const val ACTION_CREATE_PASSWORD = "com.example.autofill.CREATE_PASSWORD"
        const val ACTION_GET_PASSKEY = "com.example.autofill.GET_PASSKEY"
        const val ACTION_GET_PASSWORD = "com.example.autofill.GET_PASSWORD"
        const val EXTRA_CIPHER_ID = "cipher_id"
        const val EXTRA_CREDENTIAL_ID = "credential_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent.action
        val cipherId = intent.getStringExtra(EXTRA_CIPHER_ID)
        val credentialId = intent.getStringExtra(EXTRA_CREDENTIAL_ID)
        val repository = (application as NodeWardenApplication).vaultRepository

        val createRequest = PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent)
        val getRequest = PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)

        // Textos de la confirmación según la acción.
        val (title, subtitle) = when (action) {
            ACTION_CREATE_PASSKEY -> {
                val data = (createRequest?.request as? CreatePublicKeyCredentialRequest)
                    ?.let { WebAuthnJson.parseCreateRequest(it.requestJson) }
                "Crear passkey" to "Se creará una passkey para ${data?.rpName ?: data?.rpId ?: "este sitio"} y se guardará cifrada en tu bóveda."
            }
            ACTION_CREATE_PASSWORD -> "Guardar contraseña" to
                "Se guardará esta contraseña cifrada en tu bóveda."
            ACTION_GET_PASSKEY -> {
                val cipher = repository.ciphers.value.firstOrNull { it.id == cipherId }
                "Usar passkey" to "Iniciar sesión con la passkey de ${cipher?.name ?: "Trazos"}."
            }
            ACTION_GET_PASSWORD -> {
                val cipher = repository.ciphers.value.firstOrNull { it.id == cipherId }
                "Rellenar contraseña" to "Usar la contraseña de ${cipher?.name ?: "Trazos"}."
            }
            else -> "Trazos" to "Confirmar esta operación."
        }

        setContent {
            NodeWardenTheme {
                var working by remember { mutableStateOf(false) }
                var error by remember { mutableStateOf<String?>(null) }
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(text = title, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium)
                        if (error != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = error!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = {
                                setResult(Activity.RESULT_CANCELED)
                                finish()
                            }) { Text("Cancelar") }
                            Button(
                                enabled = !working,
                                onClick = {
                                    working = true
                                    lifecycleScope.launch {
                                        runCatching {
                                            when (action) {
                                                ACTION_CREATE_PASSKEY -> confirmCreatePasskey(
                                                    createRequest?.request as? CreatePublicKeyCredentialRequest,
                                                    cipherId
                                                )
                                                ACTION_CREATE_PASSWORD -> confirmCreatePassword(
                                                    createRequest?.request as? CreatePasswordRequest
                                                )
                                                ACTION_GET_PASSKEY -> confirmGetPasskey(
                                                    getRequest?.request as? GetPublicKeyCredentialRequest,
                                                    cipherId,
                                                    credentialId
                                                )
                                                ACTION_GET_PASSWORD -> confirmGetPassword(
                                                    getRequest?.request as? GetPasswordRequest,
                                                    cipherId
                                                )
                                                else -> error("Acción desconocida")
                                            }
                                        }.onSuccess {
                                            setResult(Activity.RESULT_OK)
                                            finish()
                                        }.onFailure { err ->
                                            working = false
                                            error = err.message ?: "No se pudo completar la operación"
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(24.dp)
                            ) { Text(if (working) "Procesando…" else "Confirmar") }
                        }
                    }
                }
            }
        }
    }

    private suspend fun confirmCreatePasskey(
        request: CreatePublicKeyCredentialRequest?,
        cipherId: String?
    ) {
        requireNotNull(request) { "Petición de passkey no disponible" }
        val repository = (application as NodeWardenApplication).vaultRepository
        repository.ensureInitialized()
        if (repository.authState.value !is AuthState.Unlocked) error("Bóveda bloqueada")
        val data = WebAuthnJson.parseCreateRequest(request.requestJson)
            ?: error("Petición de passkey inválida")
        val origin = request.origin ?: "https://${data.rpId}"
        val existing = repository.ciphers.value.firstOrNull { it.id == cipherId }
        val (responseJson, _) = PasskeyOperations.createPasskey(repository, data, origin, existing)
            .getOrThrow()
        PendingIntentHandler.setCreateCredentialResponse(
            intent,
            CreatePublicKeyCredentialResponse(responseJson)
        )
    }

    private suspend fun confirmCreatePassword(request: CreatePasswordRequest?) {
        requireNotNull(request) { "Petición de contraseña no disponible" }
        val repository = (application as NodeWardenApplication).vaultRepository
        repository.ensureInitialized()
        if (repository.authState.value !is AuthState.Unlocked) error("Bóveda bloqueada")
        repository.saveCipher(
            VaultCipher(
                id = "",
                type = CipherType.LOGIN,
                name = request.username.ifBlank { "Login guardado" },
                login = LoginData(username = request.username, password = request.password)
            ),
            isNew = true
        ).getOrThrow()
        PendingIntentHandler.setCreateCredentialResponse(intent, CreatePasswordResponse())
    }

    private suspend fun confirmGetPasskey(
        request: GetPublicKeyCredentialRequest?,
        cipherId: String?,
        credentialId: String?
    ) {
        requireNotNull(request) { "Petición de passkey no disponible" }
        val repository = (application as NodeWardenApplication).vaultRepository
        repository.ensureInitialized()
        if (repository.authState.value !is AuthState.Unlocked) error("Bóveda bloqueada")
        val data = WebAuthnJson.parseGetRequest(request.requestJson)
            ?: error("Petición de passkey inválida")
        val origin = request.origin ?: "https://${data.rpId}"
        val cipher = repository.ciphers.value.firstOrNull { it.id == cipherId }
            ?: error("Login no encontrado")
        val credential = cipher.login?.passkeys?.firstOrNull { it.credentialId == credentialId }
            ?: error("Passkey no encontrada")
        if ((credential.rpId ?: "") != data.rpId) error("La passkey no es de este sitio")
        val responseJson = PasskeyOperations.assertPasskey(repository, data, origin, cipher, credential)
            .getOrThrow()
        val providerRequest = PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)
            ?: error("Petición no disponible")
        PendingIntentHandler.setGetCredentialResponse(
            intent,
            GetCredentialResponse(PublicKeyCredential(responseJson)),
            providerRequest
        )
    }

    private suspend fun confirmGetPassword(
        request: GetPasswordRequest?,
        cipherId: String?
    ) {
        requireNotNull(request) { "Petición de contraseña no disponible" }
        val repository = (application as NodeWardenApplication).vaultRepository
        repository.ensureInitialized()
        if (repository.authState.value !is AuthState.Unlocked) error("Bóveda bloqueada")
        val cipher = repository.ciphers.value.firstOrNull { it.id == cipherId }
            ?: error("Login no encontrado")
        val login = cipher.login ?: error("Login sin credenciales")
        val providerRequest = PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)
            ?: error("Petición no disponible")
        PendingIntentHandler.setGetCredentialResponse(
            intent,
            GetCredentialResponse(PasswordCredential(login.username, login.password)),
            providerRequest
        )
    }
}
