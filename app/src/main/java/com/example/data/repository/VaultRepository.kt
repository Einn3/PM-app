package com.example.data.repository

import android.util.Base64
import com.example.crypto.BitwardenCrypto
import com.example.crypto.SymmetricKeys
import com.example.data.local.AppPreferences
import com.example.data.local.CachedCipherEntity
import com.example.data.local.CachedFolderEntity
import com.example.data.local.MutationOperation
import com.example.data.local.PendingMutationEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StoredSecrets
import com.example.data.local.VaultDao
import com.example.data.model.AuthState
import com.example.data.model.AutoLockOption
import com.example.data.model.ClipboardTimeoutOption
import com.example.data.model.ServerSession
import com.example.data.model.ThemeMode
import com.example.data.model.VaultAttachment
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFolder
import com.example.data.model.VaultHealthReport
import com.example.network.CipherCreateRequest
import com.example.network.CipherDto
import com.example.network.FolderDto
import com.example.network.FolderRequest
import com.example.network.NetworkMonitor
import com.example.network.NodeWardenApi
import com.example.network.NodeWardenClientFactory
import com.example.network.PreloginRequest
import com.example.network.PreloginResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.UUID

sealed interface LoginOutcome {
    data object Success : LoginOutcome
    data class RequiresTwoFactor(val providers: List<Int>) : LoginOutcome
    data class Error(val message: String) : LoginOutcome
}

class VaultRepository(
    private val vaultDao: VaultDao,
    private val sessionPreferences: SessionPreferences,
    private val attachmentsDir: File? = null,
    private val networkMonitor: NetworkMonitor = NetworkMonitor(null)
) {
    companion object {
        const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024
        private const val MAX_DOWNLOAD_CIPHERTEXT_BYTES = (MAX_ATTACHMENT_BYTES + 4096) * 2L
        private const val MAX_ATTACHMENT_CACHE_BYTES = 48L * 1024L * 1024L
        private const val LOCAL_CIPHER_PREFIX = "local-"
        private const val LOCAL_FOLDER_PREFIX = "local-folder-"
    }

    private val cipherAdapter = NodeWardenClientFactory.moshi.adapter(CipherDto::class.java)
    private val cipherCreateAdapter = NodeWardenClientFactory.moshi.adapter(CipherCreateRequest::class.java)
    private val folderRequestAdapter = NodeWardenClientFactory.moshi.adapter(FolderRequest::class.java)

    private val keyLock = Any()
    private val credentialLock = Any()
    private val tokenMutex = Mutex()
    private val syncMutex = Mutex()

    private var vaultKeys: SymmetricKeys? = null
    private var accessToken: String = ""
    private var refreshToken: String = ""

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _ciphers = MutableStateFlow<List<VaultCipher>>(emptyList())
    val ciphers: StateFlow<List<VaultCipher>> = _ciphers.asStateFlow()

    private val _folders = MutableStateFlow<List<VaultFolder>>(emptyList())
    val folders: StateFlow<List<VaultFolder>> = _folders.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
    val pendingSyncCount: Flow<Int> = vaultDao.observePendingMutationsCount()
    val preferencesFlow: Flow<AppPreferences> = sessionPreferences.preferencesFlow

    private fun setVaultKeys(newKeys: SymmetricKeys?) {
        synchronized(keyLock) {
            vaultKeys?.wipe()
            vaultKeys = newKeys
        }
    }

    private fun snapshotVaultKeys(): SymmetricKeys? = synchronized(keyLock) {
        vaultKeys?.copy()
    }

    private fun readAccessToken(): String = synchronized(credentialLock) { accessToken }
    private fun readRefreshToken(): String = synchronized(credentialLock) { refreshToken }
    private fun setTokens(access: String, refresh: String) {
        synchronized(credentialLock) {
            accessToken = access
            refreshToken = refresh
        }
    }

    suspend fun initialize() = withContext(Dispatchers.IO) {
        val existingSession = sessionPreferences.loadSession()
        if (existingSession == null) {
            _authState.value = AuthState.Unauthenticated
        } else {
            _authState.value = AuthState.Locked(existingSession)
        }
    }

    suspend fun probePrelogin(serverUrl: String, email: String): Result<PreloginResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val api = NodeWardenClientFactory.create(serverUrl)
                val response = api.prelogin(PreloginRequest(email.trim().lowercase()))
                if (response.isSuccessful && response.body() != null) {
                    response.body()!!
                } else {
                    PreloginResponse(kdf = 0, kdfIterations = 600_000)
                }
            }
        }

    suspend fun connectAndUnlock(
        serverUrl: String,
        email: String,
        masterPassword: String,
        twoFactorCode: String? = null,
        twoFactorProvider: Int = 0
    ): LoginOutcome = withContext(Dispatchers.IO) {
        val normalizedUrl = NodeWardenClientFactory.normalizeAndValidateServerUrl(serverUrl)
            .getOrElse { return@withContext LoginOutcome.Error(it.message ?: "URL inválida") }

        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return@withContext LoginOutcome.Error("Introduce un correo electrónico válido.")
        }
        if (masterPassword.isEmpty()) {
            return@withContext LoginOutcome.Error("Introduce tu contraseña maestra.")
        }

        var masterKey: ByteArray? = null
        var stretched: SymmetricKeys? = null
        try {
            val api = NodeWardenClientFactory.create(normalizedUrl)
            val prelogin = runCatching {
                val resp = api.prelogin(PreloginRequest(cleanEmail))
                if (resp.isSuccessful) resp.body() else null
            }.getOrNull() ?: PreloginResponse(kdf = 0, kdfIterations = 600_000)

            val kdfType = prelogin.resolvedKdf
            val iterations = prelogin.resolvedIterations

            val (derivedMk, passwordHash) = withContext(Dispatchers.Default) {
                val mk = BitwardenCrypto.deriveMasterKey(masterPassword, cleanEmail, kdfType, iterations)
                val hash = BitwardenCrypto.deriveMasterPasswordHashBase64(mk, masterPassword)
                mk to hash
            }
            masterKey = derivedMk

            val deviceId = sessionPreferences.getOrCreateDeviceId()
            val fields = mutableMapOf(
                "grant_type" to "password",
                "username" to cleanEmail,
                "password" to passwordHash,
                "scope" to "api offline_access",
                "client_id" to "mobile",
                "deviceType" to "0",
                "deviceIdentifier" to deviceId,
                "deviceName" to "NodeWarden Android"
            )
            if (!twoFactorCode.isNullOrBlank()) {
                fields["twoFactorToken"] = twoFactorCode.trim()
                fields["twoFactorProvider"] = twoFactorProvider.toString()
                fields["twoFactorRemember"] = "1"
            }

            val authEmailHeader = Base64.encodeToString(
                cleanEmail.toByteArray(StandardCharsets.UTF_8),
                Base64.NO_WRAP
            )
            val tokenResp = api.login(fields, authEmailHeader)
            val body = tokenResp.body()

            if (!tokenResp.isSuccessful || body == null || body.accessToken.isBlank()) {
                val providers = body?.twoFactorProviders
                if (!providers.isNullOrEmpty()) {
                    return@withContext LoginOutcome.RequiresTwoFactor(providers)
                }
                val errorRaw = tokenResp.errorBody()?.string().orEmpty()
                if (errorRaw.contains("TwoFactorProviders", ignoreCase = true)) {
                    return@withContext LoginOutcome.RequiresTwoFactor(listOf(0))
                }
                val msg = body?.errorDescription
                    ?: body?.error
                    ?: "No se pudo autenticar con el Worker (HTTP ${tokenResp.code()}). Verifica correo, contraseña y URL."
                return@withContext LoginOutcome.Error(msg)
            }

            val stretchedKeys = BitwardenCrypto.stretchMasterKey(derivedMk)
            stretched = stretchedKeys
            derivedMk.fill(0)
            masterKey = null

            val newAccess = body.accessToken
            val newRefresh = body.refreshToken.orEmpty()
            setTokens(newAccess, newRefresh)

            val syncResp = api.sync("Bearer $newAccess")
            if (!syncResp.isSuccessful || syncResp.body() == null) {
                return@withContext LoginOutcome.Error("Autenticado, pero falló la sincronización inicial (HTTP ${syncResp.code()}).")
            }

            val syncBody = syncResp.body()!!
            val protectedKey = syncBody.profile?.resolvedKey ?: body.resolvedKey
            if (protectedKey.isNullOrBlank()) {
                return@withContext LoginOutcome.Error("El servidor no devolvió la clave simétrica protegida.")
            }

            val decryptedVaultKeys = BitwardenCrypto.decryptProtectedSymmetricKey(protectedKey, stretchedKeys)
            stretchedKeys.wipe()
            stretched = null

            setVaultKeys(decryptedVaultKeys)

            val now = System.currentTimeMillis()
            val session = ServerSession(
                serverUrl = normalizedUrl,
                email = cleanEmail,
                userId = syncBody.profile?.id.orEmpty(),
                kdfType = body.resolvedKdf.takeIf { it >= 0 } ?: kdfType,
                kdfIterations = body.resolvedIterations.takeIf { it > 0 } ?: iterations,
                isDemoMode = false,
                lastSyncEpochMs = now
            )

            sessionPreferences.saveSession(
                session = session,
                secrets = StoredSecrets(
                    accessToken = newAccess,
                    refreshToken = newRefresh,
                    protectedKey = protectedKey
                )
            )

            val keysSnapshot = decryptedVaultKeys.copy()
            try {
                persistAndDecryptSync(syncBody.ciphers, syncBody.folders, keysSnapshot)
            } finally {
                keysSnapshot.wipe()
            }
            _authState.value = AuthState.Unlocked(session)
            LoginOutcome.Success
        } catch (e: Exception) {
            LoginOutcome.Error(e.localizedMessage ?: "Error de conexión con tu Worker de Cloudflare.")
        } finally {
            masterKey?.fill(0)
            stretched?.wipe()
        }
    }

    suspend fun enterDemoMode(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val masterKey = withContext(Dispatchers.Default) {
                BitwardenCrypto.deriveMasterKey(
                    DemoVaultFixtures.DEMO_PASSWORD,
                    DemoVaultFixtures.DEMO_EMAIL,
                    0,
                    100_000
                )
            }
            val stretched = BitwardenCrypto.stretchMasterKey(masterKey)
            masterKey.fill(0)

            val (protectedKey, keys) = try {
                BitwardenCrypto.generateProtectedSymmetricKey(stretched)
            } finally {
                stretched.wipe()
            }

            setVaultKeys(keys)
            setTokens("demo-worker-token", "")

            val keysSnapshot = keys.copy()
            try {
                val sampleFolders = DemoVaultFixtures.sampleFolders()
                val sampleCiphers = DemoVaultFixtures.sampleCiphers()

                val folderDtos = sampleFolders.map {
                    FolderDto(id = it.id, name = BitwardenCrypto.encryptString(it.name, keysSnapshot))
                }
                val cipherDtos = sampleCiphers.map { cipher ->
                    VaultCryptoMapper.encryptCipherToDto(cipher, keysSnapshot)
                }

                val now = System.currentTimeMillis()
                val session = ServerSession(
                    serverUrl = DemoVaultFixtures.DEMO_SERVER,
                    email = DemoVaultFixtures.DEMO_EMAIL,
                    userId = "demo-user-01",
                    kdfType = 0,
                    kdfIterations = 100_000,
                    isDemoMode = true,
                    lastSyncEpochMs = now
                )

                sessionPreferences.saveSession(
                    session = session,
                    secrets = StoredSecrets(
                        accessToken = "demo-worker-token",
                        refreshToken = "",
                        protectedKey = protectedKey
                    )
                )

                vaultDao.clearPendingMutations()
                persistAndDecryptSync(cipherDtos, folderDtos, keysSnapshot)
                _authState.value = AuthState.Unlocked(session)
            } finally {
                keysSnapshot.wipe()
            }
        }
    }

    suspend fun unlockVault(masterPassword: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = sessionPreferences.loadSession()
            ?: return@withContext Result.failure(IllegalStateException("No hay sesión activa."))
        val secrets = sessionPreferences.loadSecrets()
            ?: return@withContext Result.failure(IllegalStateException("No se encontraron las claves guardadas."))

        if (masterPassword.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Introduce tu contraseña maestra."))
        }

        return@withContext try {
            val keys = withContext(Dispatchers.Default) {
                val mk = BitwardenCrypto.deriveMasterKey(
                    masterPassword = masterPassword,
                    email = session.email,
                    kdfType = session.kdfType,
                    iterations = session.kdfIterations
                )
                val stretched = BitwardenCrypto.stretchMasterKey(mk)
                mk.fill(0)
                try {
                    BitwardenCrypto.decryptProtectedSymmetricKey(secrets.protectedKey, stretched)
                } finally {
                    stretched.wipe()
                }
            }

            setVaultKeys(keys)
            setTokens(secrets.accessToken, secrets.refreshToken)

            val keysSnapshot = keys.copy()
            try {
                loadAndDecryptFromRoom(keysSnapshot)
            } finally {
                keysSnapshot.wipe()
            }
            _authState.value = AuthState.Unlocked(session)

            if (!session.isDemoMode && networkMonitor.isOnline.value) {
                runCatching { syncVault() }
            }
            Result.success(Unit)
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("Contraseña maestra incorrecta."))
        }
    }

    suspend fun unlockWithBiometrics(): Result<Unit> = withContext(Dispatchers.IO) {
        val session = sessionPreferences.loadSession()
            ?: return@withContext Result.failure(IllegalStateException("No hay sesión activa."))
        val secrets = sessionPreferences.loadSecrets()
            ?: return@withContext Result.failure(IllegalStateException("No se encontraron las claves guardadas."))
        val encoded = sessionPreferences.loadBiometricVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Desbloqueo biométrico no configurado."))

        val parts = encoded.split(":")
        if (parts.size != 2) {
            return@withContext Result.failure(IllegalStateException("Clave biométrica inválida."))
        }

        return@withContext runCatching {
            val enc = Base64.decode(parts[0], Base64.NO_WRAP)
            val mac = Base64.decode(parts[1], Base64.NO_WRAP)
            require(enc.size == 32 && mac.size == 32) { "Formato de clave inválido." }
            val keys = SymmetricKeys(enc, mac)

            setVaultKeys(keys)
            setTokens(secrets.accessToken, secrets.refreshToken)

            val keysSnapshot = keys.copy()
            try {
                loadAndDecryptFromRoom(keysSnapshot)
            } finally {
                keysSnapshot.wipe()
            }
            _authState.value = AuthState.Unlocked(session)

            if (!session.isDemoMode && networkMonitor.isOnline.value) {
                runCatching { syncVault() }
            }
        }
    }

    suspend fun setBiometricUnlockEnabled(enabled: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!enabled) {
                sessionPreferences.setBiometricUnlock(false, null)
            } else {
                val keys = snapshotVaultKeys() ?: throw IllegalStateException("Desbloquea tu bóveda primero.")
                try {
                    val encoded = Base64.encodeToString(keys.encKey, Base64.NO_WRAP) +
                        ":" + Base64.encodeToString(keys.macKey, Base64.NO_WRAP)
                    sessionPreferences.setBiometricUnlock(true, encoded)
                } finally {
                    keys.wipe()
                }
            }
        }
    }

    fun exportVaultJson(): String =
        VaultBackupManager.exportToJson(_ciphers.value, _folders.value)

    fun exportVaultCsv(): String =
        VaultBackupManager.exportToCsv(_ciphers.value, _folders.value)

    suspend fun importVaultBackup(rawText: String): Result<VaultImportSummary> = withContext(Dispatchers.IO) {
        if (_authState.value !is AuthState.Unlocked) {
            return@withContext Result.failure(IllegalStateException("Desbloquea tu bóveda antes de importar."))
        }
        val parsed = VaultBackupManager.parseBackup(rawText).getOrElse {
            return@withContext Result.failure(it)
        }

        return@withContext runCatching {
            val existingByName = _folders.value.associate { it.name.trim().lowercase() to it.id }.toMutableMap()
            val importIdToRealId = mutableMapOf<String, String>()
            var createdFolders = 0

            for (folder in parsed.folders) {
                val key = folder.name.trim().lowercase()
                val existingId = existingByName[key]
                if (existingId != null) {
                    importIdToRealId[folder.id] = existingId
                } else {
                    val created = createFolder(folder.name).getOrThrow()
                    existingByName[key] = created.id
                    importIdToRealId[folder.id] = created.id
                    createdFolders++
                }
            }

            var importedItems = 0
            for (item in parsed.items) {
                val resolvedFolderId = item.folderId?.let { oldId ->
                    importIdToRealId[oldId] ?: _folders.value.firstOrNull { it.id == oldId }?.id
                }
                val toSave = item.copy(folderId = resolvedFolderId)
                saveCipher(toSave, isNew = true).getOrThrow()
                importedItems++
            }
            VaultImportSummary(importedItems = importedItems, createdFolders = createdFolders)
        }
    }

    suspend fun flushPendingMutations(): Result<Int> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        if (session.isDemoMode) return@withContext Result.success(0)

        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))
        try {
            syncMutex.withLock {
                val api = NodeWardenClientFactory.create(session.serverUrl)
                runCatching { flushPendingMutationsInternal(api, session, keys) }
            }
        } finally {
            keys.wipe()
        }
    }

    suspend fun syncVault(): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        try {
            if (session.isDemoMode) {
                val now = System.currentTimeMillis()
                sessionPreferences.updateLastSync(now)
                _authState.value = AuthState.Unlocked(session.copy(lastSyncEpochMs = now))
                return@withContext Result.success(Unit)
            }

            if (!networkMonitor.isOnline.value) {
                return@withContext Result.failure(IOException("Sin conexión a internet."))
            }

            return@withContext syncMutex.withLock {
                runCatching {
                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    flushPendingMutationsInternal(api, session, keys)

                    val resp = executeWithAuth(api, session) { bearer -> api.sync(bearer) }
                    if (!resp.isSuccessful || resp.body() == null) {
                        throw IllegalStateException("Error al sincronizar con el Worker (HTTP ${resp.code()})")
                    }
                    val body = resp.body()!!
                    persistAndDecryptSync(body.ciphers, body.folders, keys)
                    val now = System.currentTimeMillis()
                    sessionPreferences.updateLastSync(now)
                    _authState.value = AuthState.Unlocked(session.copy(lastSyncEpochMs = now))
                }
            }
        } finally {
            keys.wipe()
        }
    }

    /**
     * Caller MUST hold [syncMutex]. Flushes queued offline mutations in FIFO order
     * and remaps any locally-generated IDs (`local-*` / `local-folder-*`) to server IDs.
     */
    private suspend fun flushPendingMutationsInternal(
        api: NodeWardenApi,
        session: ServerSession,
        keys: SymmetricKeys
    ): Int {
        val pending = vaultDao.getPendingMutations()
        if (pending.isEmpty()) return 0

        val folderIdRemap = mutableMapOf<String, String>()
        val cipherIdRemap = mutableMapOf<String, String>()
        var applied = 0

        for (mutation in pending) {
            val effectiveTargetId = cipherIdRemap[mutation.targetId]
                ?: folderIdRemap[mutation.targetId]
                ?: mutation.targetId

            try {
                when (mutation.operation) {
                    MutationOperation.CREATE_FOLDER -> {
                        val req = folderRequestAdapter.fromJson(mutation.payloadJson)
                            ?: throw IllegalStateException("Solicitud de carpeta corrupta")
                        val resp = executeWithAuth(api, session) { bearer -> api.createFolder(bearer, req) }
                        if (!resp.isSuccessful || resp.body() == null) {
                            throw HttpRetryException(resp.code(), "Error al crear carpeta (HTTP ${resp.code()})")
                        }
                        val created = resp.body()!!
                        folderIdRemap[mutation.targetId] = created.id
                        vaultDao.replaceLocalFolderWithSynced(
                            oldId = mutation.targetId,
                            syncedFolder = CachedFolderEntity(
                                id = created.id,
                                encryptedName = created.name ?: req.name
                            ),
                            completedMutationId = mutation.mutationId
                        )
                        remapPendingFolderReferencesInCache(mutation.targetId, created.id, keys)
                    }

                    MutationOperation.DELETE_FOLDER -> {
                        val resp = executeWithAuth(api, session) { bearer ->
                            api.deleteFolder(bearer, effectiveTargetId)
                        }
                        if (!resp.isSuccessful && resp.code() != 404) {
                            throw HttpRetryException(resp.code(), "Error al eliminar carpeta (HTTP ${resp.code()})")
                        }
                        vaultDao.deleteFolder(effectiveTargetId)
                        vaultDao.deletePendingMutation(mutation.mutationId)
                    }

                    MutationOperation.CREATE_CIPHER -> {
                        val rawReq = cipherCreateAdapter.fromJson(mutation.payloadJson)
                            ?: throw IllegalStateException("Solicitud de cifrado corrupta")
                        val remappedFolder = rawReq.folderId?.let { folderIdRemap[it] ?: it }
                        val req = if (remappedFolder != rawReq.folderId) {
                            rawReq.copy(folderId = remappedFolder)
                        } else {
                            rawReq
                        }

                        val resp = executeWithAuth(api, session) { bearer -> api.createCipher(bearer, req) }
                        if (!resp.isSuccessful || resp.body() == null) {
                            throw HttpRetryException(resp.code(), "Error al crear credencial (HTTP ${resp.code()})")
                        }
                        val createdDto = resp.body()!!
                        cipherIdRemap[mutation.targetId] = createdDto.id
                        renameAttachmentBlobs(mutation.targetId, createdDto.id)
                        vaultDao.replaceLocalCipherWithSynced(
                            oldId = mutation.targetId,
                            syncedCipher = dtoToEntity(createdDto),
                            completedMutationId = mutation.mutationId
                        )
                    }

                    MutationOperation.UPDATE_CIPHER -> {
                        val rawReq = cipherCreateAdapter.fromJson(mutation.payloadJson)
                            ?: throw IllegalStateException("Solicitud de actualización corrupta")
                        val remappedFolder = rawReq.folderId?.let { folderIdRemap[it] ?: it }
                        val req = if (remappedFolder != rawReq.folderId) {
                            rawReq.copy(folderId = remappedFolder)
                        } else {
                            rawReq
                        }

                        val resp = executeWithAuth(api, session) { bearer ->
                            api.updateCipher(bearer, effectiveTargetId, req)
                        }
                        when {
                            resp.code() == 404 -> {
                                vaultDao.deletePendingMutation(mutation.mutationId)
                            }
                            resp.isSuccessful && resp.body() != null -> {
                                vaultDao.upsertCipher(dtoToEntity(resp.body()!!))
                                vaultDao.deletePendingMutation(mutation.mutationId)
                            }
                            else -> {
                                throw HttpRetryException(resp.code(), "Error al actualizar credencial (HTTP ${resp.code()})")
                            }
                        }
                    }

                    MutationOperation.SOFT_DELETE_CIPHER -> {
                        val resp = executeWithAuth(api, session) { bearer ->
                            api.softDeleteCipher(bearer, effectiveTargetId)
                        }
                        if (!resp.isSuccessful && resp.code() != 404) {
                            throw HttpRetryException(resp.code(), "Error al mover a papelera (HTTP ${resp.code()})")
                        }
                        vaultDao.deletePendingMutation(mutation.mutationId)
                    }

                    MutationOperation.RESTORE_CIPHER -> {
                        val resp = executeWithAuth(api, session) { bearer ->
                            api.restoreCipher(bearer, effectiveTargetId)
                        }
                        when {
                            resp.code() == 404 -> vaultDao.deletePendingMutation(mutation.mutationId)
                            resp.isSuccessful -> {
                                resp.body()?.let { vaultDao.upsertCipher(dtoToEntity(it)) }
                                vaultDao.deletePendingMutation(mutation.mutationId)
                            }
                            else -> throw HttpRetryException(resp.code(), "Error al restaurar (HTTP ${resp.code()})")
                        }
                    }

                    MutationOperation.HARD_DELETE_CIPHER -> {
                        val resp = executeWithAuth(api, session) { bearer ->
                            api.hardDeleteCipher(bearer, effectiveTargetId)
                        }
                        if (!resp.isSuccessful && resp.code() != 404) {
                            throw HttpRetryException(resp.code(), "Error al eliminar definitivamente (HTTP ${resp.code()})")
                        }
                        deleteBlobsForCipher(effectiveTargetId)
                        vaultDao.deleteCipher(effectiveTargetId)
                        vaultDao.deletePendingMutation(mutation.mutationId)
                    }

                    else -> {
                        vaultDao.deletePendingMutation(mutation.mutationId)
                    }
                }
                applied++
            } catch (e: Exception) {
                vaultDao.upsertPendingMutation(
                    mutation.copy(
                        retryCount = mutation.retryCount + 1,
                        lastError = e.localizedMessage
                    )
                )
                throw e
            }
        }

        if (applied > 0) {
            loadAndDecryptFromRoom(keys)
        }
        return applied
    }

    private suspend fun remapPendingFolderReferencesInCache(
        oldFolderId: String,
        newFolderId: String,
        keys: SymmetricKeys
    ) {
        val allCached = vaultDao.getAllCiphers()
        val updatedEntities = mutableListOf<CachedCipherEntity>()
        for (entity in allCached) {
            if (entity.folderId == oldFolderId) {
                val dto = runCatching { cipherAdapter.fromJson(entity.encryptedPayloadJson) }.getOrNull()
                if (dto != null) {
                    val decrypted = VaultCryptoMapper.decryptCipherDto(dto, keys).copy(folderId = newFolderId)
                    updatedEntities += dtoToEntity(VaultCryptoMapper.encryptCipherToDto(decrypted, keys))
                }
            }
        }
        if (updatedEntities.isNotEmpty()) {
            vaultDao.upsertCiphers(updatedEntities)
        }
    }

    private suspend fun <T> executeWithAuth(
        api: NodeWardenApi,
        session: ServerSession,
        call: suspend (bearerToken: String) -> Response<T>
    ): Response<T> {
        val tokenBefore = readAccessToken()
        val firstResponse = call("Bearer $tokenBefore")
        if (firstResponse.code() != 401 || readRefreshToken().isBlank()) {
            return firstResponse
        }

        val refreshed = tokenMutex.withLock {
            val latestToken = readAccessToken()
            if (latestToken.isNotBlank() && latestToken != tokenBefore) {
                true
            } else {
                tryRefreshTokenLocked(api, session)
            }
        }

        return if (refreshed) {
            call("Bearer ${readAccessToken()}")
        } else {
            firstResponse
        }
    }

    private suspend fun tryRefreshTokenLocked(api: NodeWardenApi, session: ServerSession): Boolean {
        val currentRefresh = readRefreshToken()
        if (currentRefresh.isBlank()) return false

        val resp = runCatching {
            api.login(
                mapOf(
                    "grant_type" to "refresh_token",
                    "refresh_token" to currentRefresh
                )
            )
        }.getOrNull() ?: return false

        val body = resp.body() ?: return false
        if (!resp.isSuccessful || body.accessToken.isBlank()) return false

        val nextAccess = body.accessToken
        val nextRefresh = body.refreshToken?.takeIf { it.isNotBlank() } ?: currentRefresh
        setTokens(nextAccess, nextRefresh)

        val oldSecrets = sessionPreferences.loadSecrets()
        if (oldSecrets != null) {
            sessionPreferences.saveSession(
                session = session,
                secrets = oldSecrets.copy(
                    accessToken = nextAccess,
                    refreshToken = nextRefresh
                )
            )
        }
        return true
    }

    suspend fun saveCipher(cipher: VaultCipher, isNew: Boolean): Result<VaultCipher> =
        withContext(Dispatchers.IO) {
            val session = (_authState.value as? AuthState.Unlocked)?.session
                ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
            val keys = snapshotVaultKeys()
                ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

            try {
                return@withContext runCatching {
                    val nowIso = Instant.now().toString()
                    val request = VaultCryptoMapper.encryptCipherToRequest(cipher, keys)

                    if (session.isDemoMode) {
                        val savedDto = VaultCryptoMapper.encryptCipherToDto(
                            cipher.copy(
                                id = if (isNew) UUID.randomUUID().toString() else cipher.id,
                                revisionDate = nowIso,
                                creationDate = cipher.creationDate.ifBlank { nowIso }
                            ),
                            keys
                        )
                        vaultDao.upsertCipher(dtoToEntity(savedDto))
                        val decrypted = VaultCryptoMapper.decryptCipherDto(savedDto, keys)
                        updateInMemoryCipher(decrypted)
                        return@runCatching decrypted
                    }

                    val targetId = if (isNew) {
                        cipher.id.takeIf { it.startsWith(LOCAL_CIPHER_PREFIX) }
                            ?: "$LOCAL_CIPHER_PREFIX${UUID.randomUUID()}"
                    } else {
                        cipher.id
                    }

                    val shouldQueueOfflineOnly = !networkMonitor.isOnline.value ||
                        (!isNew && targetId.startsWith(LOCAL_CIPHER_PREFIX))

                    if (shouldQueueOfflineOnly) {
                        return@runCatching enqueueCipherMutationAndCache(
                            cipher = cipher.copy(
                                id = targetId,
                                revisionDate = nowIso,
                                creationDate = cipher.creationDate.ifBlank { nowIso }
                            ),
                            request = request,
                            isNew = isNew || targetId.startsWith(LOCAL_CIPHER_PREFIX),
                            keys = keys
                        )
                    }

                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    val remoteResult = runCatching {
                        val response = executeWithAuth(api, session) { bearer ->
                            if (isNew) {
                                api.createCipher(bearer, request)
                            } else {
                                api.updateCipher(bearer, cipher.id, request)
                            }
                        }
                        if (!response.isSuccessful || response.body() == null) {
                            throw HttpRetryException(
                                response.code(),
                                "No se pudo guardar en el Worker (HTTP ${response.code()})"
                            )
                        }
                        val body = response.body()!!
                        if (body.attachments == null && !isNew && cipher.attachments.isNotEmpty()) {
                            val existingDtos = VaultCryptoMapper.encryptCipherToDto(cipher, keys).attachments
                            body.copy(attachments = existingDtos)
                        } else {
                            body
                        }
                    }

                    val savedDto = remoteResult.getOrElse { err ->
                        if (isTransientFailure(err)) {
                            return@runCatching enqueueCipherMutationAndCache(
                                cipher = cipher.copy(
                                    id = targetId,
                                    revisionDate = nowIso,
                                    creationDate = cipher.creationDate.ifBlank { nowIso }
                                ),
                                request = request,
                                isNew = isNew,
                                keys = keys,
                                errorMessage = err.localizedMessage
                            )
                        }
                        throw err
                    }

                    vaultDao.upsertCipher(dtoToEntity(savedDto))
                    val decrypted = VaultCryptoMapper.decryptCipherDto(savedDto, keys)
                    updateInMemoryCipher(decrypted)
                    decrypted
                }
            } finally {
                keys.wipe()
            }
        }

    private suspend fun enqueueCipherMutationAndCache(
        cipher: VaultCipher,
        request: CipherCreateRequest,
        isNew: Boolean,
        keys: SymmetricKeys,
        errorMessage: String? = null
    ): VaultCipher {
        val dto = VaultCryptoMapper.encryptCipherToDto(cipher, keys)
        val entity = dtoToEntity(dto)
        val existingPending = vaultDao.getPendingMutationsForTarget(cipher.id)
        val existingCreate = existingPending.firstOrNull { it.operation == MutationOperation.CREATE_CIPHER }
        val existingUpdate = existingPending.firstOrNull { it.operation == MutationOperation.UPDATE_CIPHER }

        val payloadJson = cipherCreateAdapter.toJson(request)
        val mutation = when {
            existingCreate != null -> existingCreate.copy(
                payloadJson = payloadJson,
                lastError = errorMessage
            )
            isNew -> PendingMutationEntity(
                mutationId = UUID.randomUUID().toString(),
                operation = MutationOperation.CREATE_CIPHER,
                targetId = cipher.id,
                payloadJson = payloadJson,
                createdAtMs = System.currentTimeMillis(),
                lastError = errorMessage
            )
            existingUpdate != null -> existingUpdate.copy(
                payloadJson = payloadJson,
                lastError = errorMessage
            )
            else -> PendingMutationEntity(
                mutationId = UUID.randomUUID().toString(),
                operation = MutationOperation.UPDATE_CIPHER,
                targetId = cipher.id,
                payloadJson = payloadJson,
                createdAtMs = System.currentTimeMillis(),
                lastError = errorMessage
            )
        }

        vaultDao.upsertPendingAndCacheCipher(entity, mutation)
        val decrypted = VaultCryptoMapper.decryptCipherDto(dto, keys)
        updateInMemoryCipher(decrypted)
        return decrypted
    }

    suspend fun uploadAttachment(
        cipherId: String,
        fileName: String,
        plainBytes: ByteArray
    ): Result<VaultCipher> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        try {
            if (plainBytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("El archivo seleccionado está vacío."))
            }
            if (plainBytes.size > MAX_ATTACHMENT_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("El archivo supera el límite de 10 MB."))
            }

            return@withContext runCatching {
                val target = _ciphers.value.firstOrNull { it.id == cipherId }
                    ?: throw IllegalArgumentException("Elemento no encontrado")

                if (!session.isDemoMode) {
                    if (cipherId.startsWith(LOCAL_CIPHER_PREFIX) || !networkMonitor.isOnline.value) {
                        throw IllegalStateException("Conéctate y sincroniza este elemento antes de adjuntar archivos.")
                    }
                }

                val cleanName = NodeWardenClientFactory.sanitizeAttachmentFileName(fileName)
                val cipherKeys = BitwardenCrypto.resolveCipherKeys(target.cipherKeyBase64, keys)
                val (encAttachKey, attachKeys) = BitwardenCrypto.generateAttachmentKey(cipherKeys)
                val encFileName = BitwardenCrypto.encryptString(cleanName, cipherKeys)
                val encBytes = BitwardenCrypto.encryptAttachmentBytes(plainBytes, attachKeys)
                attachKeys.wipe()
                if (cipherKeys !== keys) cipherKeys.wipe()

                val updatedCipher: VaultCipher
                val savedDto: CipherDto

                if (session.isDemoMode) {
                    val attId = "att-${UUID.randomUUID()}"
                    writeAttachmentBlob(cipherId, attId, encBytes)
                    val newAtt = VaultAttachment(
                        id = attId,
                        fileName = cleanName,
                        sizeBytes = plainBytes.size.toLong(),
                        sizeName = VaultCryptoMapper.formatByteSize(plainBytes.size.toLong()),
                        url = null,
                        keyBase64 = encAttachKey
                    )
                    updatedCipher = target.copy(
                        attachments = target.attachments + newAtt,
                        revisionDate = Instant.now().toString()
                    )
                    savedDto = VaultCryptoMapper.encryptCipherToDto(updatedCipher, keys)
                } else {
                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    val dataBody = encBytes.toRequestBody("application/octet-stream".toMediaType())
                    val filePart = MultipartBody.Part.createFormData("data", encFileName, dataBody)
                    val keyBody = encAttachKey.toRequestBody("text/plain".toMediaType())

                    val resp = executeWithAuth(api, session) { bearer ->
                        api.uploadAttachment(bearer, cipherId, keyBody, filePart)
                    }
                    if (!resp.isSuccessful || resp.body() == null) {
                        throw IllegalStateException("No se pudo subir el archivo adjunto (HTTP ${resp.code()})")
                    }
                    savedDto = resp.body()!!
                    updatedCipher = VaultCryptoMapper.decryptCipherDto(savedDto, keys)
                    val addedAtt = updatedCipher.attachments.firstOrNull { it.keyBase64 == encAttachKey }
                        ?: updatedCipher.attachments.lastOrNull { created ->
                            target.attachments.none { it.id == created.id }
                        }
                    if (addedAtt != null) {
                        writeAttachmentBlob(cipherId, addedAtt.id, encBytes)
                    }
                }

                vaultDao.upsertCipher(dtoToEntity(savedDto))
                updateInMemoryCipher(updatedCipher)
                updatedCipher
            }
        } finally {
            keys.wipe()
        }
    }

    suspend fun downloadAttachmentBytes(
        cipherId: String,
        attachment: VaultAttachment
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        try {
            return@withContext runCatching {
                val target = _ciphers.value.firstOrNull { it.id == cipherId }
                val cipherKeys = BitwardenCrypto.resolveCipherKeys(target?.cipherKeyBase64, keys)
                val attachKeys = BitwardenCrypto.resolveAttachmentKeys(attachment.keyBase64, cipherKeys)
                try {
                    val cachedFile = attachmentBlobFile(cipherId, attachment.id)
                    if (cachedFile != null && cachedFile.exists()) {
                        cachedFile.setLastModified(System.currentTimeMillis())
                        val encBytes = readBoundedBytes(cachedFile.inputStream(), MAX_DOWNLOAD_CIPHERTEXT_BYTES)
                        return@runCatching BitwardenCrypto.decryptAttachmentBytes(encBytes, attachKeys)
                    }

                    if (session.isDemoMode) {
                        if (attachment.id == DemoVaultFixtures.DEMO_ATTACHMENT_ID) {
                            return@runCatching DemoVaultFixtures.DEMO_ATTACHMENT_CONTENT
                                .toByteArray(StandardCharsets.UTF_8)
                        }
                        throw IllegalStateException("El archivo cifrado no está disponible en caché local.")
                    }

                    if (!networkMonitor.isOnline.value) {
                        throw IllegalStateException("Sin conexión. Este adjunto aún no está en la caché local.")
                    }

                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    var rawUrl = attachment.url
                    var resolvedKey = attachment.keyBase64
                    if (rawUrl.isNullOrBlank()) {
                        val metaResp = executeWithAuth(api, session) { bearer ->
                            api.getAttachment(bearer, cipherId, attachment.id)
                        }
                        if (!metaResp.isSuccessful || metaResp.body() == null) {
                            throw IllegalStateException("No se pudo obtener la ruta del archivo (HTTP ${metaResp.code()})")
                        }
                        val dto = metaResp.body()!!
                        rawUrl = dto.url
                        if (!dto.key.isNullOrBlank()) resolvedKey = dto.key
                    }

                    val finalUrl = rawUrl?.trim()?.takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("El servidor no devolvió URL de descarga para el adjunto.")

                    val absoluteUrl = if (finalUrl.startsWith("http://", true) || finalUrl.startsWith("https://", true)) {
                        finalUrl
                    } else {
                        val base = session.serverUrl.trimEnd('/')
                        val suffix = if (finalUrl.startsWith("/")) finalUrl else "/$finalUrl"
                        "$base$suffix"
                    }

                    val sessionHost = runCatching { URI(session.serverUrl).host }.getOrNull()
                    val downloadHost = runCatching { URI(absoluteUrl).host }.getOrNull()
                    val isSameHost = sessionHost != null && sessionHost.equals(downloadHost, ignoreCase = true)

                    val dlResp = if (isSameHost) {
                        executeWithAuth(api, session) { bearer ->
                            api.downloadAttachmentRaw(absoluteUrl, bearer)
                        }
                    } else {
                        api.downloadAttachmentRaw(absoluteUrl, null)
                    }
                    if (!dlResp.isSuccessful || dlResp.body() == null) {
                        throw IllegalStateException("Error al descargar el archivo cifrado (HTTP ${dlResp.code()})")
                    }

                    val responseBody = dlResp.body()!!
                    val declaredLen = responseBody.contentLength()
                    if (declaredLen > MAX_DOWNLOAD_CIPHERTEXT_BYTES) {
                        responseBody.close()
                        throw IllegalStateException("El archivo supera el tamaño máximo permitido.")
                    }
                    val encBytes = responseBody.use { body ->
                        readBoundedBytes(body.byteStream(), MAX_DOWNLOAD_CIPHERTEXT_BYTES)
                    }
                    writeAttachmentBlob(cipherId, attachment.id, encBytes)

                    val finalAttachKeys = if (resolvedKey != attachment.keyBase64 && !resolvedKey.isNullOrBlank()) {
                        BitwardenCrypto.resolveAttachmentKeys(resolvedKey, cipherKeys)
                    } else {
                        attachKeys
                    }
                    try {
                        BitwardenCrypto.decryptAttachmentBytes(encBytes, finalAttachKeys)
                    } finally {
                        if (finalAttachKeys !== attachKeys && finalAttachKeys !== cipherKeys && finalAttachKeys !== keys) {
                            finalAttachKeys.wipe()
                        }
                    }
                } finally {
                    if (attachKeys !== cipherKeys && attachKeys !== keys) attachKeys.wipe()
                    if (cipherKeys !== keys) cipherKeys.wipe()
                }
            }
        } finally {
            keys.wipe()
        }
    }

    suspend fun deleteAttachment(
        cipherId: String,
        attachmentId: String
    ): Result<VaultCipher> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        try {
            return@withContext runCatching {
                val target = _ciphers.value.firstOrNull { it.id == cipherId }
                    ?: throw IllegalArgumentException("Elemento no encontrado")

                if (!session.isDemoMode) {
                    if (!networkMonitor.isOnline.value) {
                        throw IllegalStateException("Necesitas conexión para eliminar adjuntos del servidor.")
                    }
                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    val resp = executeWithAuth(api, session) { bearer ->
                        api.deleteAttachment(bearer, cipherId, attachmentId)
                    }
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Error al eliminar el adjunto (HTTP ${resp.code()})")
                    }
                }

                attachmentBlobFile(cipherId, attachmentId)?.delete()

                val updatedCipher = target.copy(
                    attachments = target.attachments.filterNot { it.id == attachmentId },
                    revisionDate = Instant.now().toString()
                )
                val dto = VaultCryptoMapper.encryptCipherToDto(updatedCipher, keys)
                vaultDao.upsertCipher(dtoToEntity(dto))
                _ciphers.value = _ciphers.value.map { if (it.id == cipherId) updatedCipher else it }
                updatedCipher
            }
        } finally {
            keys.wipe()
        }
    }

    suspend fun toggleFavorite(cipher: VaultCipher): Result<Unit> =
        saveCipher(cipher.copy(favorite = !cipher.favorite), isNew = false).map { }

    suspend fun softDeleteCipher(cipherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        try {
            return@withContext runCatching {
                val target = _ciphers.value.firstOrNull { it.id == cipherId }
                    ?: throw IllegalArgumentException("Elemento no encontrado")

                val nowIso = Instant.now().toString()
                val updated = target.copy(deletedDate = nowIso)
                val dto = VaultCryptoMapper.encryptCipherToDto(updated, keys)
                val entity = dtoToEntity(dto)

                if (session.isDemoMode) {
                    vaultDao.upsertCipher(entity)
                    _ciphers.value = _ciphers.value.map { if (it.id == cipherId) updated else it }
                    return@runCatching
                }

                val shouldQueueOffline = !networkMonitor.isOnline.value || cipherId.startsWith(LOCAL_CIPHER_PREFIX)
                val needsQueue = if (shouldQueueOffline) {
                    true
                } else {
                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    val remoteResult = runCatching {
                        val resp = executeWithAuth(api, session) { bearer ->
                            api.softDeleteCipher(bearer, cipherId)
                        }
                        if (!resp.isSuccessful) {
                            throw HttpRetryException(resp.code(), "Error al mover a papelera (HTTP ${resp.code()})")
                        }
                    }
                    remoteResult.exceptionOrNull()?.let { err ->
                        if (isTransientFailure(err)) true else throw err
                    } ?: false
                }

                if (needsQueue) {
                    val existing = vaultDao.getPendingMutationsForTarget(cipherId)
                    val pendingRestore = existing.firstOrNull { it.operation == MutationOperation.RESTORE_CIPHER }
                    if (pendingRestore != null) {
                        vaultDao.deletePendingMutation(pendingRestore.mutationId)
                        vaultDao.upsertCipher(entity)
                    } else {
                        val mutation = PendingMutationEntity(
                            mutationId = UUID.randomUUID().toString(),
                            operation = MutationOperation.SOFT_DELETE_CIPHER,
                            targetId = cipherId,
                            payloadJson = "{}",
                            createdAtMs = System.currentTimeMillis()
                        )
                        vaultDao.upsertPendingAndCacheCipher(entity, mutation)
                    }
                } else {
                    vaultDao.upsertCipher(entity)
                }
                _ciphers.value = _ciphers.value.map { if (it.id == cipherId) updated else it }
            }
        } finally {
            keys.wipe()
        }
    }

    suspend fun restoreCipher(cipherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        try {
            return@withContext runCatching {
                val target = _ciphers.value.firstOrNull { it.id == cipherId }
                    ?: throw IllegalArgumentException("Elemento no encontrado")

                val updated = target.copy(deletedDate = null)
                val dto = VaultCryptoMapper.encryptCipherToDto(updated, keys)
                val entity = dtoToEntity(dto)

                if (session.isDemoMode) {
                    vaultDao.upsertCipher(entity)
                    _ciphers.value = _ciphers.value.map { if (it.id == cipherId) updated else it }
                    return@runCatching
                }

                val shouldQueueOffline = !networkMonitor.isOnline.value || cipherId.startsWith(LOCAL_CIPHER_PREFIX)
                val needsQueue = if (shouldQueueOffline) {
                    true
                } else {
                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    val remoteResult = runCatching {
                        val resp = executeWithAuth(api, session) { bearer ->
                            api.restoreCipher(bearer, cipherId)
                        }
                        if (!resp.isSuccessful) {
                            throw HttpRetryException(resp.code(), "Error al restaurar (HTTP ${resp.code()})")
                        }
                    }
                    remoteResult.exceptionOrNull()?.let { err ->
                        if (isTransientFailure(err)) true else throw err
                    } ?: false
                }

                if (needsQueue) {
                    val existing = vaultDao.getPendingMutationsForTarget(cipherId)
                    val pendingSoftDelete = existing.firstOrNull { it.operation == MutationOperation.SOFT_DELETE_CIPHER }
                    if (pendingSoftDelete != null) {
                        // Coalesce: cancel the unpushed soft-delete instead of queuing restore
                        vaultDao.deletePendingMutation(pendingSoftDelete.mutationId)
                        vaultDao.upsertCipher(entity)
                    } else {
                        val mutation = PendingMutationEntity(
                            mutationId = UUID.randomUUID().toString(),
                            operation = MutationOperation.RESTORE_CIPHER,
                            targetId = cipherId,
                            payloadJson = "{}",
                            createdAtMs = System.currentTimeMillis()
                        )
                        vaultDao.upsertPendingAndCacheCipher(entity, mutation)
                    }
                } else {
                    vaultDao.upsertCipher(entity)
                }
                _ciphers.value = _ciphers.value.map { if (it.id == cipherId) updated else it }
            }
        } finally {
            keys.wipe()
        }
    }

    suspend fun hardDeleteCipher(cipherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))

        runCatching {
            if (session.isDemoMode) {
                deleteBlobsForCipher(cipherId)
                vaultDao.deleteCipher(cipherId)
                _ciphers.value = _ciphers.value.filterNot { it.id == cipherId }
                return@runCatching
            }

            val isLocalOnly = cipherId.startsWith(LOCAL_CIPHER_PREFIX) ||
                vaultDao.getPendingMutationsForTarget(cipherId).any {
                    it.operation == MutationOperation.CREATE_CIPHER
                }

            if (isLocalOnly) {
                // Never existed on the server: cancel all pending mutations cleanly without network traffic
                deleteBlobsForCipher(cipherId)
                vaultDao.upsertPendingAndDeleteCipher(cipherId, mutation = null)
                _ciphers.value = _ciphers.value.filterNot { it.id == cipherId }
                return@runCatching
            }

            val needsQueue = if (!networkMonitor.isOnline.value) {
                true
            } else {
                val api = NodeWardenClientFactory.create(session.serverUrl)
                val remoteResult = runCatching {
                    val resp = executeWithAuth(api, session) { bearer ->
                        api.hardDeleteCipher(bearer, cipherId)
                    }
                    if (!resp.isSuccessful && resp.code() != 404) {
                        throw HttpRetryException(
                            resp.code(),
                            "Error al eliminar definitivamente (HTTP ${resp.code()})"
                        )
                    }
                }
                remoteResult.exceptionOrNull()?.let { err ->
                    if (isTransientFailure(err)) true else throw err
                } ?: false
            }

            deleteBlobsForCipher(cipherId)
            if (needsQueue) {
                val mutation = PendingMutationEntity(
                    mutationId = UUID.randomUUID().toString(),
                    operation = MutationOperation.HARD_DELETE_CIPHER,
                    targetId = cipherId,
                    payloadJson = "{}",
                    createdAtMs = System.currentTimeMillis()
                )
                vaultDao.upsertPendingAndDeleteCipher(cipherId, mutation)
            } else {
                vaultDao.upsertPendingAndDeleteCipher(cipherId, mutation = null)
            }
            _ciphers.value = _ciphers.value.filterNot { it.id == cipherId }
        }
    }

    suspend fun createFolder(name: String): Result<VaultFolder> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = snapshotVaultKeys()
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        try {
            return@withContext runCatching {
                val cleanName = name.trim()
                require(cleanName.isNotEmpty()) { "El nombre de la carpeta no puede estar vacío." }
                val encName = BitwardenCrypto.encryptString(cleanName, keys)
                val req = FolderRequest(encName)

                if (session.isDemoMode) {
                    val folderId = "folder-${UUID.randomUUID()}"
                    vaultDao.upsertFolder(CachedFolderEntity(id = folderId, encryptedName = encName))
                    val created = VaultFolder(id = folderId, name = cleanName)
                    _folders.value = (_folders.value + created).sortedBy { it.name.lowercase() }
                    return@runCatching created
                }

                val folderId = if (!networkMonitor.isOnline.value) {
                    val localId = "$LOCAL_FOLDER_PREFIX${UUID.randomUUID()}"
                    vaultDao.upsertPendingMutation(
                        PendingMutationEntity(
                            mutationId = UUID.randomUUID().toString(),
                            operation = MutationOperation.CREATE_FOLDER,
                            targetId = localId,
                            payloadJson = folderRequestAdapter.toJson(req),
                            createdAtMs = System.currentTimeMillis()
                        )
                    )
                    localId
                } else {
                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    val remoteResult = runCatching {
                        val resp = executeWithAuth(api, session) { bearer ->
                            api.createFolder(bearer, req)
                        }
                        if (!resp.isSuccessful || resp.body() == null) {
                            throw HttpRetryException(resp.code(), "No se pudo crear la carpeta (HTTP ${resp.code()})")
                        }
                        resp.body()!!.id
                    }
                    remoteResult.getOrElse { err ->
                        if (isTransientFailure(err)) {
                            val localId = "$LOCAL_FOLDER_PREFIX${UUID.randomUUID()}"
                            vaultDao.upsertPendingMutation(
                                PendingMutationEntity(
                                    mutationId = UUID.randomUUID().toString(),
                                    operation = MutationOperation.CREATE_FOLDER,
                                    targetId = localId,
                                    payloadJson = folderRequestAdapter.toJson(req),
                                    createdAtMs = System.currentTimeMillis(),
                                    lastError = err.localizedMessage
                                )
                            )
                            localId
                        } else {
                            throw err
                        }
                    }
                }

                vaultDao.upsertFolder(CachedFolderEntity(id = folderId, encryptedName = encName))
                val created = VaultFolder(id = folderId, name = cleanName)
                _folders.value = (_folders.value + created).sortedBy { it.name.lowercase() }
                created
            }
        } finally {
            keys.wipe()
        }
    }

    suspend fun deleteFolder(folderId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))

        runCatching {
            if (!session.isDemoMode) {
                val isLocalOnly = folderId.startsWith(LOCAL_FOLDER_PREFIX) ||
                    vaultDao.getPendingMutationsForTarget(folderId).any {
                        it.operation == MutationOperation.CREATE_FOLDER
                    }

                if (isLocalOnly) {
                    vaultDao.deletePendingMutationsForTarget(folderId)
                } else {
                    val needsQueue = if (!networkMonitor.isOnline.value) {
                        true
                    } else {
                        val api = NodeWardenClientFactory.create(session.serverUrl)
                        val remoteResult = runCatching {
                            val resp = executeWithAuth(api, session) { bearer ->
                                api.deleteFolder(bearer, folderId)
                            }
                            if (!resp.isSuccessful && resp.code() != 404) {
                                throw HttpRetryException(
                                    resp.code(),
                                    "Error al eliminar carpeta (HTTP ${resp.code()})"
                                )
                            }
                        }
                        remoteResult.exceptionOrNull()?.let { err ->
                            if (isTransientFailure(err)) true else throw err
                        } ?: false
                    }
                    if (needsQueue) {
                        vaultDao.deletePendingMutationsForTarget(folderId)
                        vaultDao.upsertPendingMutation(
                            PendingMutationEntity(
                                mutationId = UUID.randomUUID().toString(),
                                operation = MutationOperation.DELETE_FOLDER,
                                targetId = folderId,
                                payloadJson = "{}",
                                createdAtMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
            vaultDao.deleteFolder(folderId)
            _folders.value = _folders.value.filterNot { it.id == folderId }
            _ciphers.value = _ciphers.value.map {
                if (it.folderId == folderId) it.copy(folderId = null) else it
            }
        }
    }

    fun lockVault() {
        setVaultKeys(null)
        _ciphers.value = emptyList()
        _folders.value = emptyList()
        val current = _authState.value
        val session = when (current) {
            is AuthState.Unlocked -> current.session
            is AuthState.Locked -> current.session
            else -> null
        }
        _authState.value = if (session != null) AuthState.Locked(session) else AuthState.Unauthenticated
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        setVaultKeys(null)
        setTokens("", "")
        _ciphers.value = emptyList()
        _folders.value = emptyList()
        vaultDao.clearAll()
        clearAllAttachmentBlobs()
        sessionPreferences.clearSession()
        _authState.value = AuthState.Unauthenticated
    }

    fun computeHealthReport(items: List<VaultCipher>): VaultHealthReport =
        VaultCryptoMapper.computeHealthReport(items)

    suspend fun setThemeMode(mode: ThemeMode) = sessionPreferences.setThemeMode(mode)
    suspend fun setDynamicColor(enabled: Boolean) = sessionPreferences.setDynamicColor(enabled)
    suspend fun setAutoLock(option: AutoLockOption) = sessionPreferences.setAutoLock(option)
    suspend fun setClipboardTimeout(option: ClipboardTimeoutOption) =
        sessionPreferences.setClipboardTimeout(option)
    suspend fun setShowFavicons(enabled: Boolean) = sessionPreferences.setShowFavicons(enabled)
    suspend fun setBlockScreenshots(enabled: Boolean) = sessionPreferences.setBlockScreenshots(enabled)

    private suspend fun persistAndDecryptSync(
        cipherDtos: List<CipherDto>,
        folderDtos: List<FolderDto>,
        keys: SymmetricKeys
    ) {
        val cipherEntities = cipherDtos.map { dtoToEntity(it) }
        val folderEntities = folderDtos.map { dto ->
            CachedFolderEntity(
                id = dto.id,
                encryptedName = dto.name.orEmpty()
            )
        }

        val existingCiphers = vaultDao.getAllCiphers().associateBy { it.id }
        val incomingCipherIds = cipherEntities.mapTo(HashSet(cipherEntities.size)) { it.id }
        val ciphersToUpsert = cipherEntities.filter { incoming ->
            existingCiphers[incoming.id] != incoming
        }
        val cipherIdsToDelete = existingCiphers.keys.filter { it !in incomingCipherIds }

        val existingFolders = vaultDao.getAllFolders().associateBy { it.id }
        val incomingFolderIds = folderEntities.mapTo(HashSet(folderEntities.size)) { it.id }
        val foldersToUpsert = folderEntities.filter { incoming ->
            existingFolders[incoming.id] != incoming
        }
        val folderIdsToDelete = existingFolders.keys.filter { it !in incomingFolderIds }

        if (ciphersToUpsert.isNotEmpty() || cipherIdsToDelete.isNotEmpty() ||
            foldersToUpsert.isNotEmpty() || folderIdsToDelete.isNotEmpty()
        ) {
            vaultDao.applyVaultDiff(
                ciphersToUpsert = ciphersToUpsert,
                cipherIdsToDelete = cipherIdsToDelete,
                foldersToUpsert = foldersToUpsert,
                folderIdsToDelete = folderIdsToDelete
            )
        }

        val decryptedFolders = folderDtos.map { dto ->
            VaultFolder(
                id = dto.id,
                name = BitwardenCrypto.decryptString(dto.name, keys).ifBlank { "Carpeta" }
            )
        }.sortedBy { it.name.lowercase() }

        val decryptedCiphers = cipherDtos.map { dto ->
            VaultCryptoMapper.decryptCipherDto(dto, keys)
        }.sortedBy { it.name.lowercase() }

        _folders.value = decryptedFolders
        _ciphers.value = decryptedCiphers
    }

    private suspend fun loadAndDecryptFromRoom(keys: SymmetricKeys) {
        val folderEntities = vaultDao.getAllFolders()
        val cipherEntities = vaultDao.getAllCiphers()

        _folders.value = folderEntities.map {
            VaultFolder(
                id = it.id,
                name = BitwardenCrypto.decryptString(it.encryptedName, keys).ifBlank { "Carpeta" }
            )
        }.sortedBy { it.name.lowercase() }

        _ciphers.value = cipherEntities.mapNotNull { entity ->
            runCatching {
                val dto = cipherAdapter.fromJson(entity.encryptedPayloadJson) ?: return@mapNotNull null
                VaultCryptoMapper.decryptCipherDto(dto, keys)
            }.getOrNull()
        }.sortedBy { it.name.lowercase() }
    }

    private fun dtoToEntity(dto: CipherDto): CachedCipherEntity = CachedCipherEntity(
        id = dto.id,
        type = dto.type,
        folderId = dto.folderId,
        favorite = dto.favorite,
        deletedDate = dto.deletedDate,
        revisionDate = dto.revisionDate ?: Instant.now().toString(),
        encryptedPayloadJson = cipherAdapter.toJson(dto)
    )

    private fun updateInMemoryCipher(updated: VaultCipher) {
        val next = _ciphers.value.filterNot { it.id == updated.id } + updated
        _ciphers.value = next.sortedBy { it.name.lowercase() }
    }

    private fun isTransientFailure(err: Throwable): Boolean = when (err) {
        is IOException -> true
        is HttpRetryException -> err.code == 408 || err.code == 429 || err.code in 500..599
        else -> false
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Long): ByteArray {
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream()
        var total = 0L
        stream.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) {
                    throw IllegalStateException("El archivo descargado supera el tamaño máximo permitido.")
                }
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    }

    private fun attachmentBlobFile(cipherId: String, attachmentId: String): File? {
        val dir = attachmentsDir ?: return null
        val safeCipher = cipherId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val safeAtt = attachmentId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(dir, "${safeCipher}_${safeAtt}.enc")
    }

    private fun writeAttachmentBlob(cipherId: String, attachmentId: String, encryptedBytes: ByteArray) {
        val file = attachmentBlobFile(cipherId, attachmentId) ?: return
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeBytes(encryptedBytes)
        if (!tmp.renameTo(file)) {
            file.writeBytes(encryptedBytes)
            tmp.delete()
        }
        file.setLastModified(System.currentTimeMillis())
        pruneAttachmentCacheIfNeeded()
    }

    private fun pruneAttachmentCacheIfNeeded() {
        val dir = attachmentsDir ?: return
        val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
        var totalSize = files.sumOf { it.length() }
        if (totalSize <= MAX_ATTACHMENT_CACHE_BYTES) return

        val orderedOldestFirst = files.sortedBy { it.lastModified() }
        for (f in orderedOldestFirst) {
            if (totalSize <= MAX_ATTACHMENT_CACHE_BYTES) break
            val len = f.length()
            if (f.delete()) {
                totalSize -= len
            }
        }
    }

    private fun renameAttachmentBlobs(oldCipherId: String, newCipherId: String) {
        val dir = attachmentsDir ?: return
        val oldPrefix = "${oldCipherId.replace(Regex("[^A-Za-z0-9._-]"), "_")}_"
        val newPrefix = "${newCipherId.replace(Regex("[^A-Za-z0-9._-]"), "_")}_"
        dir.listFiles()?.filter { it.name.startsWith(oldPrefix) }?.forEach { file ->
            val target = File(dir, newPrefix + file.name.removePrefix(oldPrefix))
            file.renameTo(target)
        }
    }

    private fun deleteBlobsForCipher(cipherId: String) {
        val dir = attachmentsDir ?: return
        val safeCipher = cipherId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        dir.listFiles()?.filter { it.name.startsWith("${safeCipher}_") }?.forEach { it.delete() }
    }

    private fun clearAllAttachmentBlobs() {
        attachmentsDir?.listFiles()?.forEach { it.delete() }
    }

    private class HttpRetryException(val code: Int, message: String) : IllegalStateException(message)
}
