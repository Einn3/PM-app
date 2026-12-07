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
import androidx.lifecycle.lifecycleScope
import com.example.NodeWardenApplication
import com.example.data.model.AuthState
import com.example.data.model.CipherType
import com.example.data.model.CipherUri
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import com.example.ui.theme.NodeWardenTheme
import kotlinx.coroutines.launch

/**
 * Confirmación de guardado del autocompletado: muestra el login detectado
 * en otra app y, si el usuario acepta, lo guarda como login nuevo en el vault.
 */
class AutofillSaveActivity : ComponentActivity() {

    companion object {
        const val EXTRA_USERNAME = "username"
        const val EXTRA_PASSWORD = "password"
        const val EXTRA_WEB_DOMAIN = "web_domain"
        const val EXTRA_PACKAGE_NAME = "package_name"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val username = intent.getStringExtra(EXTRA_USERNAME).orEmpty()
        val password = intent.getStringExtra(EXTRA_PASSWORD).orEmpty()
        val webDomain = intent.getStringExtra(EXTRA_WEB_DOMAIN)
        val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val siteLabel = webDomain ?: packageName.ifBlank { "esta app" }
        val uri = if (webDomain != null) "https://$webDomain" else "androidapp://$packageName"

        setContent {
            NodeWardenTheme {
                var saving by remember { mutableStateOf(false) }
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text(
                            text = "¿Guardar este login en Trazos?",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Sitio: $siteLabel",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (username.isNotBlank()) {
                            Text(
                                text = "Usuario: $username",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            text = "La contraseña se guardará cifrada en tu bóveda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                                enabled = !saving,
                                onClick = {
                                    saving = true
                                    lifecycleScope.launch {
                                        val repository =
                                            (application as NodeWardenApplication).vaultRepository
                                        repository.ensureInitialized()
                                        if (repository.authState.value is AuthState.Unlocked) {
                                            repository.saveCipher(
                                                VaultCipher(
                                                    id = "",
                                                    type = CipherType.LOGIN,
                                                    name = siteLabel,
                                                    login = LoginData(
                                                        username = username,
                                                        password = password,
                                                        uris = listOf(CipherUri(uri))
                                                    )
                                                ),
                                                isNew = true
                                            )
                                        }
                                        setResult(Activity.RESULT_OK)
                                        finish()
                                    }
                                },
                                shape = RoundedCornerShape(24.dp)
                            ) { Text(if (saving) "Guardando…" else "Guardar") }
                        }
                    }
                }
            }
        }
    }
}
