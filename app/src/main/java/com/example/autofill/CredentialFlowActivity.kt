package com.example.autofill

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.MainActivity
import com.example.NodeWardenApplication
import com.example.data.model.AuthState
import com.example.data.model.CipherType
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import kotlinx.coroutines.launch

/**
 * Actividad de confirmación del flujo de Credential Manager (Android 14+).
 *
 * La fase begin del proveedor ya devolvió entradas; cada entrada abre esta
 * actividad con la acción correspondiente y el id del cipher. Aquí se
 * recupera la petición del proveedor con PendingIntentHandler, se muestra el
 * diálogo de confirmación y se devuelve la respuesta con
 * [PendingIntentHandler.setCreateCredentialResponse] /
 * [PendingIntentHandler.setGetCredentialResponse].
 *
 * Si la bóveda está bloqueada, se abre [MainActivity] para desbloquear y se
 * cancela el flujo (el usuario vuelve a invocar el diálogo).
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
    }

    private val repository get() = (application as NodeWardenApplication).vaultRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val action = intent.action ?: ACTION_GET_PASSWORD
        val cipherId = intent.getStringExtra(EXTRA_CIPHER_ID)
        val credentialId = intent.getStringExtra(EXTRA_CREDENTIAL_ID)
        val createRequest = PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent)?.callingRequest
        val getOptions = PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)?.credentialOptions
        val getPasskeyOption = getOptions?.firstOrNull { it is GetPublicKeyCredentialOption } as? GetPublicKeyCredentialOption
        val getPasswordOption = getOptions?.firstOrNull { it is GetPasswordOption } as? GetPasswordOption

        val (title, subtitle) = when (action) {
            ACTION_CREATE_PASSKEY -> {
                val data = (createRequest as? CreatePublicKeyCredentialRequest)
                    ?.let { WebAuthnJson.parseCreateRequest(it.requestJson) }
                val rp = data?.rpName ?: data?.rpId ?: "este sitio"
                "Crear passkey" to "Guardar una passkey para ${data?.userName ?: ""} en $rp"
            }
            ACTION_CREATE_PASSWORD -> {
                val username = (createRequest as? CreatePasswordRequest)?.id ?: ""
                "Guardar contraseña" to "Guardar la contraseña de $username en Trazos"
            }
            ACTION_GET_PASSKEY -> {
                val data = getPasskeyOption?.let { WebAuthnJson.parseGetRequest(it.requestJson) }
                "Usar passkey" to "Iniciar sesión en ${data?.rpId ?: "este sitio"} con tu passkey"
            }
            else -> {
                val cipher = repository.ciphers.value.firstOrNull { it.id == cipherId }
                "Usar contraseña" to "Rellenar la contraseña de ${cipher?.name ?: "tu cuenta"}"
            }
        }

        setContent {
            MaterialTheme {
                Surface {
                    ConfirmScreen(
                        title = title,
                        subtitle = subtitle,
                        onConfirm = {
                            when (action) {
                                ACTION_CREATE_PASSKEY -> createPasskey(
                                    createRequest as? CreatePublicKeyCredentialRequest, cipherId
                                )
                                ACTION_CREATE_PASSWORD -> createPassword(
                                    createRequest as? CreatePasswordRequest
                                )
                                ACTION_GET_PASSKEY -> getPasskey(getPasskeyOption, cipherId, credentialId)
                                else -> getPassword(getPasswordOption, cipherId)
                            }
                        },
                        onCancel = { finishWithResult(RESULT_CANCELED) }
                    )
                }
            }
        }
    }

    @Composable
    private fun ConfirmScreen(
        title: String,
        subtitle: String,
        onConfirm: suspend () -> Unit,
        onCancel: () -> Unit
    ) {
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        val scope = rememberCoroutineScope()
        Column(Modifier.padding(24.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        if (busy) return@Button
                        busy = true
                        scope.launch {
                            try { onConfirm() } catch (e: Exception) {
                                error = e.message ?: "Error"
                                busy = false
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                ) { Text(if (busy) "…" else "Confirmar") }
            }
        }
    }

    private fun finishWithResult(code: Int) {
        setResult(code)
        finish()
    }

    private fun ensureUnlockedOrOpenApp(): Boolean {
        if (repository.authState.value is AuthState.Unlocked) return true
        startActivity(Intent(this, MainActivity::class.java))
        return false
    }

    /** Crear passkey y devolverla al sistema. */
    private suspend fun createPasskey(
        request: CreatePublicKeyCredentialRequest?,
        cipherId: String?
    ) {
        val json = request?.requestJson ?: run { finishWithResult(RESULT_CANCELED); return }
        val data = WebAuthnJson.parseCreateRequest(json)
            ?: run { finishWithResult(RESULT_CANCELED); return }
        if (!ensureUnlockedOrOpenApp()) { finishWithResult(RESULT_CANCELED); return }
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
        if (!ensureUnlockedOrOpenApp()) { finishWithResult(RESULT_CANCELED); return }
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
        if (!ensureUnlockedOrOpenApp()) { finishWithResult(RESULT_CANCELED); return }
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
        if (!ensureUnlockedOrOpenApp()) { finishWithResult(RESULT_CANCELED); return }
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
