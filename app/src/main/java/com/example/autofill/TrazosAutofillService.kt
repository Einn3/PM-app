package com.example.autofill

import android.app.PendingIntent
import android.app.assist.AssistStructure
import android.content.Intent
import android.os.Build
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveInfo
import android.service.autofill.SaveRequest
import android.view.View
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import com.example.NodeWardenApplication
import com.example.R
import com.example.data.model.AuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Servicio de autocompletado (Android 8+). Rellena usuario/contraseña desde
 * el vault desbloqueado y ofrece guardar logins nuevos.
 *
 * - Bóveda bloqueada: pide desbloquear (el sistema vuelve a llamar al
 *   rellenar tras el desbloqueo).
 * - Sin sesión: no hace nada (devuelve respuesta nula).
 */
@RequiresApi(Build.VERSION_CODES.O)
class TrazosAutofillService : AutofillService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repository get() = (applicationContext as NodeWardenApplication).vaultRepository

    override fun onFillRequest(request: FillRequest, cancellationSignal: CancellationSignal, callback: FillCallback) {
        serviceScope.launch {
            try {
                callback.onSuccess(buildFillResponse(request))
            } catch (e: Exception) {
                callback.onFailure(e.message)
            }
        }
    }

    private suspend fun buildFillResponse(request: FillRequest): FillResponse? {
        val form = AutofillParser.parse(request.fillContexts.lastOrNull()?.structure ?: return null)
            ?: return null
        val fieldIds = (form.usernameIds + form.passwordIds).toTypedArray()
        if (fieldIds.isEmpty()) return null

        repository.ensureInitialized()
        val authState = repository.authState.value
        if (authState !is AuthState.Unlocked) {
            if (authState !is AuthState.Locked) return null
            // Bóveda bloqueada: autenticación que abre la app para desbloquear.
            val authIntent = Intent(this, AutofillAuthActivity::class.java)
            val sender = PendingIntent.getActivity(
                this, 0, authIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ).intentSender
            return FillResponse.Builder()
                .setAuthentication(fieldIds, sender, datasetPresentation("Desbloquear Trazos"))
                .build()
        }

        val identifier = form.webDomain ?: form.packageName
        val matches = VaultMatcher.matchLogins(repository.ciphers.value, identifier)
        val builder = FillResponse.Builder()
        matches.take(10).forEach { cipher ->
            val login = cipher.login ?: return@forEach
            val presentation = datasetPresentation(
                "${login.username.ifBlank { cipher.name }} · ${cipher.primaryDomain ?: identifier}"
            )
            val dataset = Dataset.Builder(presentation).apply {
                form.usernameIds.forEach { id -> setValue(id, AutofillValue.forText(login.username)) }
                form.passwordIds.forEach { id -> setValue(id, AutofillValue.forText(login.password)) }
            }.build()
            builder.addDataset(dataset)
        }
        val saveInfo = SaveInfo.Builder(
            SaveInfo.SAVE_DATA_TYPE_USERNAME or SaveInfo.SAVE_DATA_TYPE_PASSWORD,
            fieldIds
        ).build()
        builder.setSaveInfo(saveInfo)
        return builder.build()
    }

    override fun onSaveRequest(request: SaveRequest, cancellationSignal: CancellationSignal, callback: SaveCallback) {
        serviceScope.launch {
            try {
                handleSaveRequest(request, callback)
            } catch (_: Exception) {
                runCatching { callback.onSuccess() }
            }
        }
    }

    private suspend fun handleSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val form = AutofillParser.parse(request.fillContexts.lastOrNull()?.structure)
        val username = form?.usernameValue?.toString().orEmpty()
        val password = form?.passwordValue?.toString().orEmpty()
        if (username.isBlank() && password.isBlank()) {
            callback.onSuccess()
            return
        }
        repository.ensureInitialized()
        if (repository.authState.value !is AuthState.Unlocked) {
            callback.onSuccess()
            return
        }
        val identifier = form?.webDomain ?: form?.packageName.orEmpty()
        val alreadySaved = VaultMatcher.matchLogins(repository.ciphers.value, identifier).any { cipher ->
            val login = cipher.login ?: return@any false
            login.username == username && login.password == password
        }
        if (alreadySaved) {
            callback.onSuccess()
            return
        }
        val saveIntent = Intent(this, AutofillSaveActivity::class.java).apply {
            putExtra(AutofillSaveActivity.EXTRA_USERNAME, username)
            putExtra(AutofillSaveActivity.EXTRA_PASSWORD, password)
            putExtra(AutofillSaveActivity.EXTRA_WEB_DOMAIN, form?.webDomain)
            putExtra(AutofillSaveActivity.EXTRA_PACKAGE_NAME, form?.packageName)
        }
        val sender = PendingIntent.getActivity(
            this, 1, saveIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ).intentSender
        callback.onSuccess(sender)
    }

    private fun datasetPresentation(text: String): RemoteViews =
        RemoteViews(packageName, R.layout.autofill_dataset).apply {
            setTextViewText(R.id.autofill_dataset_text, text)
        }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}

/** Resultado del recorrido de la estructura de autofill de otra app. */
data class ParsedAutofillForm(
    val packageName: String,
    val webDomain: String?,
    val usernameIds: List<AutofillId>,
    val passwordIds: List<AutofillId>,
    val usernameValue: CharSequence? = null,
    val passwordValue: CharSequence? = null
)

/** Recorre AssistStructure buscando campos de usuario/contraseña y el dominio web. */
object AutofillParser {
    fun parse(structure: AssistStructure?): ParsedAutofillForm? {
        if (structure == null) return null
        val packageName = structure.activityComponent.packageName
        var webDomain: String? = null
        val usernameIds = mutableListOf<AutofillId>()
        val passwordIds = mutableListOf<AutofillId>()
        var usernameValue: CharSequence? = null
        var passwordValue: CharSequence? = null

        fun visit(node: AssistStructure.ViewNode) {
            node.webDomain?.let { if (webDomain == null) webDomain = it }
            val hints = node.autofillHints?.map { it.lowercase() }.orEmpty()
            val id = node.autofillId
            if (id != null && hints.isNotEmpty()) {
                val value = node.autofillValue?.textValue
                when {
                    hints.any { it == View.AUTOFILL_HINT_PASSWORD } -> {
                        passwordIds += id
                        if (passwordValue == null) passwordValue = value
                    }
                    hints.any { it == View.AUTOFILL_HINT_USERNAME || it == View.AUTOFILL_HINT_EMAIL } -> {
                        usernameIds += id
                        if (usernameValue == null) usernameValue = value
                    }
                }
            }
            for (i in 0 until node.childCount) {
                node.getChildAt(i)?.let { visit(it) }
            }
        }

        for (i in 0 until structure.windowNodeCount) {
            structure.getWindowNodeAt(i)?.rootViewNode?.let { visit(it) }
        }
        return ParsedAutofillForm(
            packageName = packageName,
            webDomain = webDomain,
            usernameIds = usernameIds,
            passwordIds = passwordIds,
            usernameValue = usernameValue,
            passwordValue = passwordValue
        )
    }
}
