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
    val showFavicons: Boolean = true
)

class SessionPreferences(private val context: Context) {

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

        // UI / Security prefs
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val AUTO_LOCK_MIN = intPreferencesKey("auto_lock_min")
        val CLIPBOARD_SEC = intPreferencesKey("clipboard_sec")
        val SHOW_FAVICONS = booleanPreferencesKey("show_favicons")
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
            showFavicons = prefs[Keys.SHOW_FAVICONS] ?: true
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
            prefs[Keys.ENC_ACCESS_TOKEN] = KeystoreCrypto.encrypt(secrets.accessToken)
            prefs[Keys.ENC_REFRESH_TOKEN] = KeystoreCrypto.encrypt(secrets.refreshToken)
            prefs[Keys.ENC_PROTECTED_KEY] = KeystoreCrypto.encrypt(secrets.protectedKey)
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
            accessToken = KeystoreCrypto.decrypt(prefs[Keys.ENC_ACCESS_TOKEN].orEmpty()),
            refreshToken = KeystoreCrypto.decrypt(prefs[Keys.ENC_REFRESH_TOKEN].orEmpty()),
            protectedKey = KeystoreCrypto.decrypt(encProtectedKey)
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
}
