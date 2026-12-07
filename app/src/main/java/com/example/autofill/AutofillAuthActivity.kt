package com.example.autofill

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.NodeWardenApplication
import com.example.data.model.AuthState
import kotlinx.coroutines.launch

/**
 * Puente para el desbloqueo del autocompletado: abre MainActivity para
 * desbloquear y devuelve RESULT_OK si la bóveda quedó desbloqueada, para
 * que el sistema vuelva a pedir el rellenado. Sin UI propia.
 */
class AutofillAuthActivity : ComponentActivity() {

    private val unlockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        lifecycleScope.launch {
            val repository = (application as NodeWardenApplication).vaultRepository
            repository.ensureInitialized()
            val unlocked = repository.authState.value is AuthState.Unlocked
            setResult(if (unlocked) Activity.RESULT_OK else Activity.RESULT_CANCELED)
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            unlockLauncher.launch(Intent(this, MainActivity::class.java))
        }
    }
}
