package com.example.autofill

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CreatePasswordResponse
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.GetPasswordOption
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.PasswordCredential
import androidx.credentials.PublicKeyCredential
import androidx.credentials.provider.PendingIntentHandler
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.NodeWardenApplication
import com.example.data.model.AuthState
import com.example.data.model.CipherType
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import kotlinx.coroutines.launch

/**
 * Actividad del flujo de Credential Manager (Android 14+).
 *
 * Directa, sin pantalla de confirmación: elegir la entrada en la hoja de
 * Credential Manager ya es el consentimiento del usuario, así que al abrir
 * se firma/rellena/guarda y se devuelve la respuesta con
 * [PendingIntentHandler.setCreateCredentialResponse] /
 * [PendingIntentHandler.setGetCredentialResponse]. Solo se muestra UI si
 * algo falla (error claro con botón para cerrar).
 *
 * Si la bóveda está bloqueada, se abre [MainActivity] para desbloquear y al
 * volver, ya desbloqueada, la acción se ejecuta directa sin segundo toque.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class CredentialFlowActivity : ComponentActivity() {

    companion object {
        const val ACTION_CREATE_PASSKEY = "com.example.autofill.CREATE_PASSKEY"
        const val ACTION_CREATE_PASSWORD = "com.example.autofill.CREATE_PASSWORD"
        const val ACTION_GET_PASSKEY = "com.example.autofill.GET_PASSKEY"
        const val ACTION_GET_PASSWORD = "com.example.autofill.GET_PASSWORD"
        const val EXTRA_CIPHER_ID = "cipher_id"
        const val EXTRA_CREDENTIAL_ID = "credential_id"
        private const val STATE_STARTED = "started"
    }

    private val repository get() = (application as NodeWardenApplication).vaultRepository

    private var errorMessage by mutableStateOf<String?>(null)
    private var started = false

    private val unlockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        lifecycleScope.launch {
            repository.ensureInitialized()
            if (repository.authState.value is AuthState.Unlocked) {
                execute()
            } else {
                finishWithResult(RESULT_CANCELED)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        started = savedInstanceState?.getBoolean(STATE_STARTED) == true
        setContent {
            MaterialTheme {
                Surface {
                    StatusScreen(error = errorMessage, onClose = { finishWithResult(RESULT_CANCELED) })
                }
            }
        }
        if (!started) {
            started = true
            lifecycleScope.launch {
                repository.ensureInitialized()
                if (repository.authState.value is AuthState.Unlocked) {
                    execute()
                } else {
                    unlockLauncher.launch(Intent(this@CredentialFlowActivity, MainActivity::class.java))
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_STARTED, started)
    }

    @Composable
    private fun StatusScreen(error: String?, onClose: () -> Unit) {
        Column(Modifier.padding(24.dp)) {
            if (error == null) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("Un momento…", style = MaterialTheme.typography.bodyMedium)
            } else {
                Text("Algo salió mal", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(error, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(24.dp))
                Button(onClick = onClose) { Text("Cerrar") }
            }
        }
    }

    private fun finishWithResult(code: Int) {
        setResult(code)
        finish()
    }

    /** Ejecuta la acción pedida sin pedir confirmación; error visible si falla. */
    private suspend fun execute() {
        try {
            when (intent.action ?: ACTION_GET_PASSWORD) {
                ACTION_CREATE_PASSKEY -> createPasskey(
                    PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent)
                        ?.callingRequest as? CreatePublicKeyCredentialRequest,
                    intent.getStringExtra(EXTRA_CIPHER_ID)
                )
                ACTION_CREATE_PASSWORD -> createPassword(
                    PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent)
                        ?.callingRequest as? CreatePasswordRequest
                )
                ACTION_GET_PASSKEY -> getPasskey(
                    PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)
                        ?.credentialOptions
                        ?.firstOrNull { it is GetPublicKeyCredentialOption } as? GetPublicKeyCredentialOption,
                    intent.getStringExtra(EXTRA_CIPHER_ID),
                    intent.getStringExtra(EXTRA_CREDENTIAL_ID)
                )
                else -> getPassword(
                    PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)
                        ?.credentialOptions
                        ?.firstOrNull { it is GetPasswordOption } as? GetPasswordOption,
                    intent.getStringExtra(EXTRA_CIPHER_ID)
                )
            }
        } catch (e: Exception) {
            errorMessage = e.message ?: "No se pudo completar la acción"
        }
    }

    /** Crear passkey y devolverla al sistema. */
    private suspend fun createPasskey(
        request: CreatePublicKeyCredentialRequest?,
        cipherId: String?
    ) {
        val json = request?.requestJson ?: run { finishWithResult(RESULT_CANCELED); return }
        val data = WebAuthnJson.parseCreateRequest(json)
            ?: run { finishWithResult(RESULT_CANCELED); return }
        val existingCipher = cipherId?.let { id -> repository.ciphers.value.firstOrNull { it.id == id } }
        val origin = request.origin ?: "https://${data.rpId}"
        val (responseJson, _) = PasskeyOperations.createPasskey(
            repository = repository,
            data = data,
            origin = origin,
            existingCipher = existingCipher
        ).getOrThrow()
        PendingIntentHandler.setCreateCredentialResponse(
            intent,
            CreatePublicKeyCredentialResponse(registrationResponseJson = responseJson)
        )
        finishWithResult(RESULT_OK)
    }

    /** Crear login con usuario/contraseña y devolverlo al sistema. */
    private suspend fun createPassword(request: CreatePasswordRequest?) {
        val username = request?.id ?: run { finishWithResult(RESULT_CANCELED); return }
        val password = request.password
        val cipher = VaultCipher(
            id = "",
            type = CipherType.LOGIN,
            name = username,
            login = LoginData(username = username, password = password)
        )
        repository.saveCipher(cipher, isNew = true).getOrThrow()
        PendingIntentHandler.setCreateCredentialResponse(
            intent,
            CreatePasswordResponse()
        )
        finishWithResult(RESULT_OK)
    }

    /** Firmar el reto con la passkey elegida y devolver la assertion. */
    private suspend fun getPasskey(
        option: GetPublicKeyCredentialOption?,
        cipherId: String?,
        credentialId: String?
    ) {
        val json = option?.requestJson ?: run { finishWithResult(RESULT_CANCELED); return }
        val data = WebAuthnJson.parseGetRequest(json)
            ?: run { finishWithResult(RESULT_CANCELED); return }
        val cipher = repository.ciphers.value.firstOrNull { it.id == cipherId }
            ?: run { finishWithResult(RESULT_CANCELED); return }
        val credential = cipher.login?.passkeys?.firstOrNull {
            VaultMatcher.normalizeCredentialId(it.credentialId) ==
                VaultMatcher.normalizeCredentialId(credentialId)
        }
            ?: run { finishWithResult(RESULT_CANCELED); return }
        val responseJson = PasskeyOperations.assertPasskey(
            repository = repository,
            data = data,
            origin = "https://${data.rpId}",
            cipher = cipher,
            credential = credential,
            clientDataHash = option.clientDataHash
        ).getOrThrow()
        PendingIntentHandler.setGetCredentialResponse(
            intent,
            androidx.credentials.GetCredentialResponse(PublicKeyCredential(authenticationResponseJson = responseJson))
        )
        finishWithResult(RESULT_OK)
    }

    /** Devolver usuario/contraseña del login elegido. */
    private suspend fun getPassword(option: GetPasswordOption?, cipherId: String?) {
        val cipher = repository.ciphers.value.firstOrNull { it.id == cipherId }
            ?: run { finishWithResult(RESULT_CANCELED); return }
        val login = cipher.login ?: run { finishWithResult(RESULT_CANCELED); return }
        val allowed = option?.allowedUserIds
        if (allowed != null && allowed.isNotEmpty() && login.username !in allowed) {
            finishWithResult(RESULT_CANCELED)
            return
        }
        PendingIntentHandler.setGetCredentialResponse(
            intent,
            androidx.credentials.GetCredentialResponse(PasswordCredential(login.username, login.password))
        )
        finishWithResult(RESULT_OK)
    }
}
