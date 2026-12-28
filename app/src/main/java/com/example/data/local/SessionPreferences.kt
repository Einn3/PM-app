package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.crypto.KeystoreCrypto
import com.example.data.model.AutoLockOption
import com.example.data.model.ClipboardTimeoutOption
import com.example.data.model.ServerSession
import com.example.data.model.ThemeMode
import com.example.data.model.VaultSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "nodewarden_prefs")

data class StoredSecrets(
    val accessToken: String,
    val refreshToken: String,
    val protectedKey: String
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val autoLock: AutoLockOption = AutoLockOption.FIVE_MINUTES,
    val clipboardTimeout: ClipboardTimeoutOption = ClipboardTimeoutOption.THIRTY_SECONDS,
    val showFavicons: Boolean = true,
    val blockScreenshots: Boolean = false,
    val biometricEnabled: Boolean = false,
    val vaultSortOrder: VaultSortOrder = VaultSortOrder.RECENT
)

interface SecretProtector {
    fun encrypt(plaintext: String): String
    fun decrypt(payload: String): String
}

private object KeystoreSecretProtector : SecretProtector {
    override fun encrypt(plaintext: String): String = KeystoreCrypto.encrypt(plaintext)
    override fun decrypt(payload: String): String = KeystoreCrypto.decrypt(payload)
}

class SessionPreferences(
    private val context: Context,
    private val secretProtector: SecretProtector = KeystoreSecretProtector
) {

    private object Keys {
        val SERVER_URL = stringPreferencesKey("server_url")
        val EMAIL = stringPreferencesKey("email")
        val USER_ID = stringPreferencesKey("user_id")
        val KDF_TYPE = intPreferencesKey("kdf_type")
        val KDF_ITERATIONS = intPreferencesKey("kdf_iterations")
        val IS_DEMO = booleanPreferencesKey("is_demo")
        val LAST_SYNC = longPreferencesKey("last_sync")
        val DEVICE_ID = stringPreferencesKey("device_id")

        // Encrypted via AndroidKeyStore AES-GCM
        val ENC_ACCESS_TOKEN = stringPreferencesKey("enc_access_token")
        val ENC_REFRESH_TOKEN = stringPreferencesKey("enc_refresh_token")
        val ENC_PROTECTED_KEY = stringPreferencesKey("enc_protected_key")
        val ENC_BIOMETRIC_VAULT_KEY = stringPreferencesKey("enc_biometric_vault_key")

        // UI / Security prefs
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AUTO_LOCK_MIN = intPreferencesKey("auto_lock_min")
        val CLIPBOARD_SEC = intPreferencesKey("clipboard_sec")
        val SHOW_FAVICONS = booleanPreferencesKey("show_favicons")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val VAULT_SORT_ORDER = stringPreferencesKey("vault_sort_order")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            autoLock = AutoLockOption.entries.firstOrNull {
                it.minutes == (prefs[Keys.AUTO_LOCK_MIN] ?: AutoLockOption.FIVE_MINUTES.minutes)
            } ?: AutoLockOption.FIVE_MINUTES,
            clipboardTimeout = ClipboardTimeoutOption.entries.firstOrNull {
                it.seconds == (prefs[Keys.CLIPBOARD_SEC] ?: ClipboardTimeoutOption.THIRTY_SECONDS.seconds)
            } ?: ClipboardTimeoutOption.THIRTY_SECONDS,
            showFavicons = prefs[Keys.SHOW_FAVICONS] ?: true,
            blockScreenshots = prefs[Keys.BLOCK_SCREENSHOTS] ?: false,
            biometricEnabled = (prefs[Keys.BIOMETRIC_ENABLED] ?: false) &&
                !prefs[Keys.ENC_BIOMETRIC_VAULT_KEY].isNullOrBlank(),
            vaultSortOrder = runCatching {
                VaultSortOrder.valueOf(prefs[Keys.VAULT_SORT_ORDER] ?: VaultSortOrder.RECENT.name)
            }.getOrDefault(VaultSortOrder.RECENT)
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.dataStore.data.first()
        val existing = prefs[Keys.DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        context.dataStore.edit { it[Keys.DEVICE_ID] = created }
        return created
    }

    suspend fun saveSession(session: ServerSession, secrets: StoredSecrets) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = session.serverUrl
            prefs[Keys.EMAIL] = session.email
            prefs[Keys.USER_ID] = session.userId
            prefs[Keys.KDF_TYPE] = session.kdfType
            prefs[Keys.KDF_ITERATIONS] = session.kdfIterations
            prefs[Keys.IS_DEMO] = session.isDemoMode
            prefs[Keys.LAST_SYNC] = session.lastSyncEpochMs
            prefs[Keys.ENC_ACCESS_TOKEN] = secretProtector.encrypt(secrets.accessToken)
            prefs[Keys.ENC_REFRESH_TOKEN] = secretProtector.encrypt(secrets.refreshToken)
            prefs[Keys.ENC_PROTECTED_KEY] = secretProtector.encrypt(secrets.protectedKey)
        }
    }

    suspend fun updateLastSync(epochMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC] = epochMs }
    }

    suspend fun loadSession(): ServerSession? {
        val prefs = context.dataStore.data.first()
        val url = prefs[Keys.SERVER_URL] ?: return null
        val email = prefs[Keys.EMAIL] ?: return null
        return ServerSession(
            serverUrl = url,
            email = email,
            userId = prefs[Keys.USER_ID].orEmpty(),
            kdfType = prefs[Keys.KDF_TYPE] ?: 0,
            kdfIterations = prefs[Keys.KDF_ITERATIONS] ?: 600_000,
            isDemoMode = prefs[Keys.IS_DEMO] ?: false,
            lastSyncEpochMs = prefs[Keys.LAST_SYNC] ?: 0L
        )
    }

    suspend fun loadSecrets(): StoredSecrets? {
        val prefs = context.dataStore.data.first()
        val encProtectedKey = prefs[Keys.ENC_PROTECTED_KEY] ?: return null
        return StoredSecrets(
            accessToken = secretProtector.decrypt(prefs[Keys.ENC_ACCESS_TOKEN].orEmpty()),
            refreshToken = secretProtector.decrypt(prefs[Keys.ENC_REFRESH_TOKEN].orEmpty()),
            protectedKey = secretProtector.decrypt(encProtectedKey)
        )
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.SERVER_URL)
            prefs.remove(Keys.EMAIL)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.KDF_TYPE)
            prefs.remove(Keys.KDF_ITERATIONS)
            prefs.remove(Keys.IS_DEMO)
            prefs.remove(Keys.LAST_SYNC)
            prefs.remove(Keys.ENC_ACCESS_TOKEN)
            prefs.remove(Keys.ENC_REFRESH_TOKEN)
            prefs.remove(Keys.ENC_PROTECTED_KEY)
            prefs.remove(Keys.ENC_BIOMETRIC_VAULT_KEY)
            prefs[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAutoLock(option: AutoLockOption) {
        context.dataStore.edit { it[Keys.AUTO_LOCK_MIN] = option.minutes }
    }

    suspend fun setClipboardTimeout(option: ClipboardTimeoutOption) {
        context.dataStore.edit { it[Keys.CLIPBOARD_SEC] = option.seconds }
    }

    suspend fun setShowFavicons(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_FAVICONS] = enabled }
    }

    suspend fun setBlockScreenshots(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_SCREENSHOTS] = enabled }
    }

    suspend fun setVaultSortOrder(order: VaultSortOrder) {
        context.dataStore.edit { it[Keys.VAULT_SORT_ORDER] = order.name }
    }

    suspend fun setBiometricUnlock(enabled: Boolean, encodedVaultKeys: String? = null) {
        context.dataStore.edit { prefs ->
            if (enabled && !encodedVaultKeys.isNullOrBlank()) {
                prefs[Keys.ENC_BIOMETRIC_VAULT_KEY] = secretProtector.encrypt(encodedVaultKeys)
                prefs[Keys.BIOMETRIC_ENABLED] = true
            } else {
                prefs.remove(Keys.ENC_BIOMETRIC_VAULT_KEY)
                prefs[Keys.BIOMETRIC_ENABLED] = false
            }
        }
    }

    suspend fun loadBiometricVaultKeys(): String? {
        val prefs = context.dataStore.data.first()
        if (prefs[Keys.BIOMETRIC_ENABLED] != true) return null
        val enc = prefs[Keys.ENC_BIOMETRIC_VAULT_KEY] ?: return null
        return secretProtector.decrypt(enc).takeIf { it.isNotBlank() }
    }
}
