package com.example.autofill

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.PendingIntentHandler
import com.example.MainActivity
import com.example.NodeWardenApplication
import com.example.data.model.AuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Actividad que abre Credential Manager cuando la bóveda está bloqueada
 * (flujo de AuthenticationAction en la fase begin-get).
 *
 * Recupera la petición original con
 * [PendingIntentHandler.retrieveBeginGetCredentialRequest], abre la app
 * para desbloquear y, si el desbloqueo tuvo éxito, reconstruye las entradas
 * y las devuelve con [PendingIntentHandler.setBeginGetCredentialResponse].
 * Si la bóveda sigue bloqueada, cancela el flujo.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class CredentialUnlockActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val repository get() = (application as NodeWardenApplication).vaultRepository

    private val unlockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { finishAfterUnlock() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.authState.value is AuthState.Unlocked) {
            finishAfterUnlock()
        } else {
            unlockLauncher.launch(Intent(this, MainActivity::class.java))
        }
    }

    private fun finishAfterUnlock() {
        scope.launch {
            try {
                val beginRequest = PendingIntentHandler.retrieveBeginGetCredentialRequest(intent)
                if (repository.authState.value !is AuthState.Unlocked || beginRequest == null) {
                    setResult(RESULT_CANCELED)
                    finish()
                    return@launch
                }
                val entries = CredentialEntries.buildGetEntries(
                    context = this@CredentialUnlockActivity,
                    repository = repository,
                    options = beginRequest.beginGetCredentialOptions,
                    callingPackage = beginRequest.callingAppInfo?.packageName
                )
                PendingIntentHandler.setBeginGetCredentialResponse(
                    intent,
                    BeginGetCredentialResponse(credentialEntries = entries)
                )
                setResult(RESULT_OK)
            } catch (e: Exception) {
                setResult(RESULT_CANCELED)
            } finally {
                finish()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
