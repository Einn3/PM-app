package com.example.autofill

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.repository.VaultRepository
import androidx.credentials.provider.BeginGetCredentialOption
import androidx.credentials.provider.BeginGetPasswordOption
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.CredentialEntry
import androidx.credentials.provider.PasswordCredentialEntry
import androidx.credentials.provider.PublicKeyCredentialEntry

/**
 * Construcción de las entradas de la fase begin-get, compartida entre el
 * servicio ([TrazosCredentialProviderService]) y la actividad de desbloqueo
 * ([CredentialUnlockActivity], que reconstruye las entradas tras desbloquear).
 */
object CredentialEntries {

    fun buildGetEntries(
        context: Context,
        repository: VaultRepository,
        options: List<BeginGetCredentialOption>,
        callingPackage: String?
    ): List<CredentialEntry> {
        val entries = mutableListOf<CredentialEntry>()
        val ciphers = repository.ciphers.value
        for (option in options) {
            when (option) {
                is BeginGetPublicKeyCredentialOption -> {
                    val data = WebAuthnJson.parseGetRequest(option.requestJson) ?: continue
                    val allowed = data.allowCredentialIds.toSet().takeIf { it.isNotEmpty() }
                    VaultMatcher.matchPasskeys(ciphers, data.rpId, allowed).take(5).forEach { match ->
                        entries += PublicKeyCredentialEntry(
                            context = context,
                            username = (match.passkey.userName?.ifBlank { match.cipher.name }
                                ?: match.cipher.name).ifBlank { "Trazos" },
                            pendingIntent = flowPendingIntent(
                                context,
                                CredentialFlowActivity.ACTION_GET_PASSKEY,
                                cipherId = match.cipher.id,
                                credentialId = VaultMatcher.normalizeCredentialId(match.passkey.credentialId)
                            ),
                            beginGetPublicKeyCredentialOption = option,
                            displayName = "${match.cipher.name} · ${match.passkey.rpId ?: data.rpId}"
                        )
                    }
                }
                is BeginGetPasswordOption -> {
                    val packageName = callingPackage ?: continue
                    VaultMatcher.matchLogins(ciphers, packageName).take(5).forEach { cipher ->
                        val login = cipher.login ?: return@forEach
                        entries += PasswordCredentialEntry(
                            context = context,
                            username = login.username.ifBlank { cipher.name }.ifBlank { "Trazos" },
                            pendingIntent = flowPendingIntent(
                                context,
                                CredentialFlowActivity.ACTION_GET_PASSWORD,
                                cipherId = cipher.id,
                                credentialId = null
                            ),
                            beginGetPasswordOption = option,
                            displayName = cipher.name
                        )
                    }
                }
            }
        }
        return entries
    }

    fun flowPendingIntent(
        context: Context,
        action: String,
        cipherId: String?,
        credentialId: String?
    ): PendingIntent {
        val intent = Intent(context, CredentialFlowActivity::class.java).apply {
            this.action = action
            putExtra(CredentialFlowActivity.EXTRA_CIPHER_ID, cipherId)
            putExtra(CredentialFlowActivity.EXTRA_CREDENTIAL_ID, credentialId)
        }
        val code = (action + (cipherId ?: "") + (credentialId ?: "")).hashCode()
        return PendingIntent.getActivity(
            context, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }
}
