package com.example.autofill

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.example.MainActivity

/**
 * Puente del dataset "Buscar en Trazos": abre la app con el buscador de la
 * bóveda prellenado y al volver cancela el autofill (el usuario copia o
 * consulta a mano). Sin UI propia.
 */
class AutofillSearchActivity : ComponentActivity() {

    private val searchLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        setResult(Activity.RESULT_CANCELED)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val intent = Intent(this, MainActivity::class.java).apply {
                putExtra(
                    MainActivity.EXTRA_SEARCH_QUERY,
                    intent.getStringExtra(EXTRA_QUERY).orEmpty()
                )
            }
            searchLauncher.launch(intent)
        }
    }

    companion object {
        const val EXTRA_QUERY = "com.example.autofill.extra.QUERY"
    }
}
