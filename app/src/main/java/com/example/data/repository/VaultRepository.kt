package com.example.data.repository

import android.util.Base64
import com.example.crypto.BitwardenCrypto
import com.example.crypto.PasswordGenerator
import com.example.crypto.SymmetricKeys
import com.example.data.local.AppPreferences
import com.example.data.local.CachedCipherEntity
import com.example.data.local.CachedFolderEntity
import com.example.data.local.SessionPreferences
import com.example.data.local.StoredSecrets
import com.example.data.local.VaultDao
import com.example.data.model.ApiCredentialData
import com.example.data.model.AuthState
import com.example.data.model.AutoLockOption
import com.example.data.model.CardData
import com.example.data.model.CipherType
import com.example.data.model.CipherUri
import com.example.data.model.ClipboardTimeoutOption
import com.example.data.model.CryptoWalletData
import com.example.data.model.CustomField
import com.example.data.model.DatabaseData
import com.example.data.model.DocumentData
import com.example.data.model.HealthIssue
import com.example.data.model.HealthIssueType
import com.example.data.model.IdentityData
import com.example.data.model.LicenseData
import com.example.data.model.LoginData
import com.example.data.model.PasswordStrength
import com.example.data.model.ServerSession
import com.example.data.model.SshKeyData
import com.example.data.model.ThemeMode
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFolder
import com.example.data.model.VaultHealthReport
import com.example.data.model.WifiData
import com.example.network.CipherCardDto
import com.example.network.CipherCreateRequest
import com.example.network.CipherDto
import com.example.network.CipherFieldDto
import com.example.network.CipherIdentityDto
import com.example.network.CipherLoginDto
import com.example.network.CipherNoteDto
import com.example.network.CipherSshKeyDto
import com.example.network.CipherUriDto
import com.example.network.FolderDto
import com.example.network.FolderRequest
import com.example.network.NodeWardenApi
import com.example.network.NodeWardenClientFactory
import com.example.network.PreloginRequest
import com.example.network.PreloginResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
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
    private val sessionPreferences: SessionPreferences
) {
    private val cipherAdapter = NodeWardenClientFactory.moshi.adapter(CipherDto::class.java)

    private var vaultKeys: SymmetricKeys? = null
    private var accessToken: String = ""
    private var refreshToken: String = ""

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _ciphers = MutableStateFlow<List<VaultCipher>>(emptyList())
    val ciphers: StateFlow<List<VaultCipher>> = _ciphers.asStateFlow()

    private val _folders = MutableStateFlow<List<VaultFolder>>(emptyList())
    val folders: StateFlow<List<VaultFolder>> = _folders.asStateFlow()

    val preferencesFlow: Flow<AppPreferences> = sessionPreferences.preferencesFlow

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

        try {
            val api = NodeWardenClientFactory.create(normalizedUrl)
            val prelogin = runCatching {
                val resp = api.prelogin(PreloginRequest(cleanEmail))
                if (resp.isSuccessful) resp.body() else null
            }.getOrNull() ?: PreloginResponse(kdf = 0, kdfIterations = 600_000)

            val kdfType = prelogin.resolvedKdf
            val iterations = prelogin.resolvedIterations

            val (masterKey, passwordHash) = withContext(Dispatchers.Default) {
                val mk = BitwardenCrypto.deriveMasterKey(masterPassword, cleanEmail, kdfType, iterations)
                val hash = BitwardenCrypto.deriveMasterPasswordHashBase64(mk, masterPassword)
                mk to hash
            }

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
                    masterKey.fill(0)
                    return@withContext LoginOutcome.RequiresTwoFactor(providers)
                }
                val errorRaw = tokenResp.errorBody()?.string().orEmpty()
                if (errorRaw.contains("TwoFactorProviders", ignoreCase = true)) {
                    masterKey.fill(0)
                    return@withContext LoginOutcome.RequiresTwoFactor(listOf(0))
                }
                masterKey.fill(0)
                val msg = body?.errorDescription
                    ?: body?.error
                    ?: "No se pudo autenticar con el Worker (HTTP ${tokenResp.code()}). Verifica correo, contraseña y URL."
                return@withContext LoginOutcome.Error(msg)
            }

            val stretched = BitwardenCrypto.stretchMasterKey(masterKey)
            masterKey.fill(0)

            accessToken = body.accessToken
            refreshToken = body.refreshToken.orEmpty()

            val syncResp = api.sync("Bearer $accessToken")
            if (!syncResp.isSuccessful || syncResp.body() == null) {
                stretched.wipe()
                return@withContext LoginOutcome.Error("Autenticado, pero falló la sincronización inicial (HTTP ${syncResp.code()}).")
            }

            val syncBody = syncResp.body()!!
            val protectedKey = syncBody.profile?.resolvedKey ?: body.resolvedKey
            if (protectedKey.isNullOrBlank()) {
                stretched.wipe()
                return@withContext LoginOutcome.Error("El servidor no devolvió la clave simétrica protegida.")
            }

            val decryptedVaultKeys = try {
                BitwardenCrypto.decryptProtectedSymmetricKey(protectedKey, stretched)
            } finally {
                stretched.wipe()
            }

            vaultKeys?.wipe()
            vaultKeys = decryptedVaultKeys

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
                    accessToken = accessToken,
                    refreshToken = refreshToken,
                    protectedKey = protectedKey
                )
            )

            persistAndDecryptSync(syncBody.ciphers, syncBody.folders, decryptedVaultKeys)
            _authState.value = AuthState.Unlocked(session)
            LoginOutcome.Success
        } catch (e: Exception) {
            LoginOutcome.Error(e.localizedMessage ?: "Error de conexión con tu Worker de Cloudflare.")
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

            val (protectedKey, keys) = BitwardenCrypto.generateProtectedSymmetricKey(stretched)
            stretched.wipe()

            vaultKeys?.wipe()
            vaultKeys = keys
            accessToken = "demo-worker-token"
            refreshToken = ""

            val sampleFolders = DemoVaultFixtures.sampleFolders()
            val sampleCiphers = DemoVaultFixtures.sampleCiphers()

            val folderDtos = sampleFolders.map {
                FolderDto(id = it.id, name = BitwardenCrypto.encryptString(it.name, keys))
            }
            val cipherDtos = sampleCiphers.map { cipher ->
                encryptCipherToDto(cipher, keys)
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
                    accessToken = accessToken,
                    refreshToken = "",
                    protectedKey = protectedKey
                )
            )

            persistAndDecryptSync(cipherDtos, folderDtos, keys)
            _authState.value = AuthState.Unlocked(session)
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

            vaultKeys?.wipe()
            vaultKeys = keys
            accessToken = secrets.accessToken
            refreshToken = secrets.refreshToken

            loadAndDecryptFromRoom(keys)
            _authState.value = AuthState.Unlocked(session)

            if (!session.isDemoMode) {
                runCatching { syncVault() }
            }
            Result.success(Unit)
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("Contraseña maestra incorrecta."))
        }
    }

    suspend fun syncVault(): Result<Unit> = withContext(Dispatchers.IO) {
        val currentState = _authState.value
        val session = (currentState as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = vaultKeys
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        if (session.isDemoMode) {
            val now = System.currentTimeMillis()
            sessionPreferences.updateLastSync(now)
            _authState.value = AuthState.Unlocked(session.copy(lastSyncEpochMs = now))
            return@withContext Result.success(Unit)
        }

        return@withContext runCatching {
            val api = NodeWardenClientFactory.create(session.serverUrl)
            var resp = api.sync("Bearer $accessToken")
            if (resp.code() == 401 && refreshToken.isNotBlank()) {
                if (tryRefreshToken(api, session)) {
                    resp = api.sync("Bearer $accessToken")
                }
            }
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

    private suspend fun tryRefreshToken(api: NodeWardenApi, session: ServerSession): Boolean {
        val resp = runCatching {
            api.login(
                mapOf(
                    "grant_type" to "refresh_token",
                    "refresh_token" to refreshToken
                )
            )
        }.getOrNull() ?: return false

        val body = resp.body() ?: return false
        if (!resp.isSuccessful || body.accessToken.isBlank()) return false

        accessToken = body.accessToken
        if (!body.refreshToken.isNullOrBlank()) {
            refreshToken = body.refreshToken
        }
        val oldSecrets = sessionPreferences.loadSecrets()
        if (oldSecrets != null) {
            sessionPreferences.saveSession(
                session = session,
                secrets = oldSecrets.copy(
                    accessToken = accessToken,
                    refreshToken = refreshToken
                )
            )
        }
        return true
    }

    suspend fun saveCipher(cipher: VaultCipher, isNew: Boolean): Result<VaultCipher> =
        withContext(Dispatchers.IO) {
            val session = (_authState.value as? AuthState.Unlocked)?.session
                ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
            val keys = vaultKeys
                ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

            return@withContext runCatching {
                val request = encryptCipherToRequest(cipher, keys)
                val savedDto = if (session.isDemoMode) {
                    encryptCipherToDto(
                        cipher.copy(
                            id = if (isNew) UUID.randomUUID().toString() else cipher.id,
                            revisionDate = Instant.now().toString(),
                            creationDate = cipher.creationDate.ifBlank { Instant.now().toString() }
                        ),
                        keys
                    )
                } else {
                    val api = NodeWardenClientFactory.create(session.serverUrl)
                    val response = if (isNew) {
                        api.createCipher("Bearer $accessToken", request)
                    } else {
                        api.updateCipher("Bearer $accessToken", cipher.id, request)
                    }
                    if (!response.isSuccessful || response.body() == null) {
                        throw IllegalStateException("No se pudo guardar en el Worker (HTTP ${response.code()})")
                    }
                    response.body()!!
                }

                val entity = CachedCipherEntity(
                    id = savedDto.id,
                    type = savedDto.type,
                    folderId = savedDto.folderId,
                    favorite = savedDto.favorite,
                    deletedDate = savedDto.deletedDate,
                    revisionDate = savedDto.revisionDate ?: Instant.now().toString(),
                    encryptedPayloadJson = cipherAdapter.toJson(savedDto)
                )
                vaultDao.upsertCipher(entity)
                val decrypted = decryptCipherDto(savedDto, keys)
                val updatedList = _ciphers.value.filterNot { it.id == decrypted.id } + decrypted
                _ciphers.value = updatedList.sortedBy { it.name.lowercase() }
                decrypted
            }
        }

    suspend fun toggleFavorite(cipher: VaultCipher): Result<Unit> =
        saveCipher(cipher.copy(favorite = !cipher.favorite), isNew = false).map { }

    suspend fun softDeleteCipher(cipherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = vaultKeys
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        runCatching {
            val target = _ciphers.value.firstOrNull { it.id == cipherId }
                ?: throw IllegalArgumentException("Elemento no encontrado")

            if (!session.isDemoMode) {
                val api = NodeWardenClientFactory.create(session.serverUrl)
                val resp = api.softDeleteCipher("Bearer $accessToken", cipherId)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Error al mover a papelera (HTTP ${resp.code()})")
                }
            }

            val updated = target.copy(deletedDate = Instant.now().toString())
            val dto = encryptCipherToDto(updated, keys)
            vaultDao.upsertCipher(
                CachedCipherEntity(
                    id = dto.id,
                    type = dto.type,
                    folderId = dto.folderId,
                    favorite = dto.favorite,
                    deletedDate = dto.deletedDate,
                    revisionDate = dto.revisionDate.orEmpty(),
                    encryptedPayloadJson = cipherAdapter.toJson(dto)
                )
            )
            _ciphers.value = _ciphers.value.map { if (it.id == cipherId) updated else it }
        }
    }

    suspend fun restoreCipher(cipherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = vaultKeys
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        runCatching {
            val target = _ciphers.value.firstOrNull { it.id == cipherId }
                ?: throw IllegalArgumentException("Elemento no encontrado")

            if (!session.isDemoMode) {
                val api = NodeWardenClientFactory.create(session.serverUrl)
                val resp = api.restoreCipher("Bearer $accessToken", cipherId)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Error al restaurar (HTTP ${resp.code()})")
                }
            }

            val updated = target.copy(deletedDate = null)
            val dto = encryptCipherToDto(updated, keys)
            vaultDao.upsertCipher(
                CachedCipherEntity(
                    id = dto.id,
                    type = dto.type,
                    folderId = dto.folderId,
                    favorite = dto.favorite,
                    deletedDate = null,
                    revisionDate = dto.revisionDate.orEmpty(),
                    encryptedPayloadJson = cipherAdapter.toJson(dto)
                )
            )
            _ciphers.value = _ciphers.value.map { if (it.id == cipherId) updated else it }
        }
    }

    suspend fun hardDeleteCipher(cipherId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))

        runCatching {
            if (!session.isDemoMode) {
                val api = NodeWardenClientFactory.create(session.serverUrl)
                val resp = api.hardDeleteCipher("Bearer $accessToken", cipherId)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Error al eliminar definitivamente (HTTP ${resp.code()})")
                }
            }
            vaultDao.deleteCipher(cipherId)
            _ciphers.value = _ciphers.value.filterNot { it.id == cipherId }
        }
    }

    suspend fun createFolder(name: String): Result<VaultFolder> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))
        val keys = vaultKeys
            ?: return@withContext Result.failure(IllegalStateException("Claves no disponibles"))

        runCatching {
            val cleanName = name.trim()
            require(cleanName.isNotEmpty()) { "El nombre de la carpeta no puede estar vacío." }
            val encName = BitwardenCrypto.encryptString(cleanName, keys)
            val folderId = if (session.isDemoMode) {
                "folder-${UUID.randomUUID()}"
            } else {
                val api = NodeWardenClientFactory.create(session.serverUrl)
                val resp = api.createFolder("Bearer $accessToken", FolderRequest(encName))
                if (!resp.isSuccessful || resp.body() == null) {
                    throw IllegalStateException("No se pudo crear la carpeta (HTTP ${resp.code()})")
                }
                resp.body()!!.id
            }

            vaultDao.upsertFolders(listOf(CachedFolderEntity(id = folderId, encryptedName = encName)))
            val created = VaultFolder(id = folderId, name = cleanName)
            _folders.value = (_folders.value + created).sortedBy { it.name.lowercase() }
            created
        }
    }

    suspend fun deleteFolder(folderId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val session = (_authState.value as? AuthState.Unlocked)?.session
            ?: return@withContext Result.failure(IllegalStateException("Bóveda bloqueada"))

        runCatching {
            if (!session.isDemoMode) {
                val api = NodeWardenClientFactory.create(session.serverUrl)
                val resp = api.deleteFolder("Bearer $accessToken", folderId)
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Error al eliminar carpeta (HTTP ${resp.code()})")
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
        vaultKeys?.wipe()
        vaultKeys = null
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
        vaultKeys?.wipe()
        vaultKeys = null
        accessToken = ""
        refreshToken = ""
        _ciphers.value = emptyList()
        _folders.value = emptyList()
        vaultDao.clearAll()
        sessionPreferences.clearSession()
        _authState.value = AuthState.Unauthenticated
    }

    fun computeHealthReport(items: List<VaultCipher>): VaultHealthReport {
        val activeItems = items.filter { !it.isDeleted }
        val logins = activeItems.filter { it.type == CipherType.LOGIN }
        val passwordBearingItems = activeItems.filter {
            it.type == CipherType.LOGIN || it.type == CipherType.WIFI || it.type == CipherType.DATABASE
        }
        if (passwordBearingItems.isEmpty()) {
            return VaultHealthReport(score = 100, totalLogins = 0)
        }

        fun passwordOf(item: VaultCipher): String = when (item.type) {
            CipherType.LOGIN -> item.login?.password.orEmpty()
            CipherType.WIFI -> item.wifi?.password.orEmpty()
            CipherType.DATABASE -> item.database?.password.orEmpty()
            else -> ""
        }

        val issues = mutableListOf<HealthIssue>()
        val passwordFrequency = passwordBearingItems
            .mapNotNull { passwordOf(it).takeIf(String::isNotEmpty) }
            .groupingBy { it }
            .eachCount()

        var weak = 0
        var reused = 0
        var missingTotp = 0
        var insecureUrl = 0

        for (item in passwordBearingItems) {
            val pwd = passwordOf(item)
            if (pwd.isNotEmpty()) {
                val analysis = PasswordGenerator.analyze(pwd)
                if (analysis.strength == PasswordStrength.WEAK) {
                    weak++
                    issues += HealthIssue(item, HealthIssueType.WEAK_PASSWORD)
                }
                if ((passwordFrequency[pwd] ?: 0) > 1) {
                    reused++
                    issues += HealthIssue(item, HealthIssueType.REUSED_PASSWORD)
                }
            }
            if (item.type == CipherType.LOGIN) {
                val login = item.login
                if (login != null) {
                    if (login.totp.isBlank()) {
                        missingTotp++
                        issues += HealthIssue(item, HealthIssueType.MISSING_TOTP)
                    }
                    if (login.uris.any { it.uri.trim().startsWith("http://", ignoreCase = true) }) {
                        insecureUrl++
                        issues += HealthIssue(item, HealthIssueType.INSECURE_HTTP)
                    }
                }
            }
        }

        val penalty = (weak * 16) + (reused * 14) + (insecureUrl * 10) + (missingTotp * 3)
        val normalizedPenalty = (penalty * 100) / (passwordBearingItems.size * 40).coerceAtLeast(1)
        val score = (100 - normalizedPenalty).coerceIn(12, 100)

        return VaultHealthReport(
            score = score,
            totalLogins = passwordBearingItems.size,
            weakCount = weak,
            reusedCount = reused,
            missingTotpCount = missingTotp,
            insecureUrlCount = insecureUrl,
            issues = issues
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = sessionPreferences.setThemeMode(mode)
    suspend fun setDynamicColor(enabled: Boolean) = sessionPreferences.setDynamicColor(enabled)
    suspend fun setAutoLock(option: AutoLockOption) = sessionPreferences.setAutoLock(option)
    suspend fun setClipboardTimeout(option: ClipboardTimeoutOption) =
        sessionPreferences.setClipboardTimeout(option)
    suspend fun setShowFavicons(enabled: Boolean) = sessionPreferences.setShowFavicons(enabled)

    private suspend fun persistAndDecryptSync(
        cipherDtos: List<CipherDto>,
        folderDtos: List<FolderDto>,
        keys: SymmetricKeys
    ) {
        val cipherEntities = cipherDtos.map { dto ->
            CachedCipherEntity(
                id = dto.id,
                type = dto.type,
                folderId = dto.folderId,
                favorite = dto.favorite,
                deletedDate = dto.deletedDate,
                revisionDate = dto.revisionDate.orEmpty(),
                encryptedPayloadJson = cipherAdapter.toJson(dto)
            )
        }
        val folderEntities = folderDtos.map { dto ->
            CachedFolderEntity(
                id = dto.id,
                encryptedName = dto.name.orEmpty()
            )
        }
        vaultDao.replaceVault(cipherEntities, folderEntities)

        val decryptedFolders = folderDtos.map { dto ->
            VaultFolder(
                id = dto.id,
                name = BitwardenCrypto.decryptString(dto.name, keys).ifBlank { "Carpeta" }
            )
        }.sortedBy { it.name.lowercase() }

        val decryptedCiphers = cipherDtos.map { dto ->
            decryptCipherDto(dto, keys)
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
                decryptCipherDto(dto, keys)
            }.getOrNull()
        }.sortedBy { it.name.lowercase() }
    }

    private fun decryptCipherDto(dto: CipherDto, vaultKeys: SymmetricKeys): VaultCipher {
        val keys = BitwardenCrypto.resolveCipherKeys(dto.key, vaultKeys)
        val rawType = CipherType.fromCode(dto.type)

        val login = dto.login?.let { l ->
            LoginData(
                username = BitwardenCrypto.decryptString(l.username, keys),
                password = BitwardenCrypto.decryptString(l.password, keys),
                totp = BitwardenCrypto.decryptString(l.totp, keys),
                uris = l.uris.orEmpty().mapNotNull { u ->
                    val decrypted = BitwardenCrypto.decryptString(u.uri, keys)
                    if (decrypted.isBlank()) null else CipherUri(decrypted, u.match)
                }
            )
        }

        val card = dto.card?.let { c ->
            CardData(
                cardholderName = BitwardenCrypto.decryptString(c.cardholderName, keys),
                brand = BitwardenCrypto.decryptString(c.brand, keys),
                number = BitwardenCrypto.decryptString(c.number, keys),
                expMonth = BitwardenCrypto.decryptString(c.expMonth, keys),
                expYear = BitwardenCrypto.decryptString(c.expYear, keys),
                code = BitwardenCrypto.decryptString(c.code, keys)
            )
        }

        val identity = dto.identity?.let { i ->
            IdentityData(
                title = BitwardenCrypto.decryptString(i.title, keys),
                firstName = BitwardenCrypto.decryptString(i.firstName, keys),
                middleName = BitwardenCrypto.decryptString(i.middleName, keys),
                lastName = BitwardenCrypto.decryptString(i.lastName, keys),
                username = BitwardenCrypto.decryptString(i.username, keys),
                company = BitwardenCrypto.decryptString(i.company, keys),
                email = BitwardenCrypto.decryptString(i.email, keys),
                phone = BitwardenCrypto.decryptString(i.phone, keys),
                address1 = BitwardenCrypto.decryptString(i.address1, keys),
                city = BitwardenCrypto.decryptString(i.city, keys),
                postalCode = BitwardenCrypto.decryptString(i.postalCode, keys),
                country = BitwardenCrypto.decryptString(i.country, keys)
            )
        }

        val sshKey = dto.sshKey?.let { s ->
            SshKeyData(
                privateKey = BitwardenCrypto.decryptString(s.privateKey, keys),
                publicKey = BitwardenCrypto.decryptString(s.publicKey, keys),
                keyFingerprint = BitwardenCrypto.decryptString(s.keyFingerprint, keys)
            )
        }

        val allFields = dto.fields.orEmpty().map { f ->
            CustomField(
                name = BitwardenCrypto.decryptString(f.name, keys),
                value = BitwardenCrypto.decryptString(f.value, keys),
                type = f.type
            )
        }
        val metaMap = allFields.filter { it.name.startsWith("_nw_") }.associate { it.name to it.value }
        val resolvedType = if (rawType == CipherType.SECURE_NOTE) {
            CipherType.fromNameOrNull(metaMap["_nw_type"])?.takeIf { it.isExtendedNoteType } ?: rawType
        } else {
            rawType
        }
        val userFields = allFields.filterNot { it.name.startsWith("_nw_") }

        val wifi = if (resolvedType == CipherType.WIFI) {
            WifiData(
                ssid = metaMap["_nw_wifi_ssid"].orEmpty(),
                password = metaMap["_nw_wifi_password"].orEmpty(),
                securityType = metaMap["_nw_wifi_security"].orEmpty().ifBlank { "WPA2/WPA3" },
                hidden = metaMap["_nw_wifi_hidden"] == "true"
            )
        } else null

        val apiCredential = if (resolvedType == CipherType.API_KEY) {
            ApiCredentialData(
                provider = metaMap["_nw_api_provider"].orEmpty(),
                apiKey = metaMap["_nw_api_key"].orEmpty(),
                apiSecret = metaMap["_nw_api_secret"].orEmpty(),
                endpoint = metaMap["_nw_api_endpoint"].orEmpty(),
                environment = metaMap["_nw_api_env"].orEmpty().ifBlank { "Producción" }
            )
        } else null

        val database = if (resolvedType == CipherType.DATABASE) {
            DatabaseData(
                engine = metaMap["_nw_db_engine"].orEmpty().ifBlank { "PostgreSQL" },
                host = metaMap["_nw_db_host"].orEmpty(),
                port = metaMap["_nw_db_port"].orEmpty(),
                databaseName = metaMap["_nw_db_name"].orEmpty(),
                username = metaMap["_nw_db_user"].orEmpty(),
                password = metaMap["_nw_db_password"].orEmpty()
            )
        } else null

        val license = if (resolvedType == CipherType.SOFTWARE_LICENSE) {
            LicenseData(
                licenseKey = metaMap["_nw_lic_key"].orEmpty(),
                registeredTo = metaMap["_nw_lic_to"].orEmpty(),
                version = metaMap["_nw_lic_version"].orEmpty(),
                expiresOn = metaMap["_nw_lic_expires"].orEmpty(),
                website = metaMap["_nw_lic_url"].orEmpty()
            )
        } else null

        val cryptoWallet = if (resolvedType == CipherType.CRYPTO_WALLET) {
            CryptoWalletData(
                network = metaMap["_nw_crypto_net"].orEmpty(),
                seedPhrase = metaMap["_nw_crypto_seed"].orEmpty(),
                walletAddress = metaMap["_nw_crypto_addr"].orEmpty(),
                privateKeyOrPin = metaMap["_nw_crypto_priv"].orEmpty()
            )
        } else null

        val document = if (resolvedType == CipherType.DOCUMENT) {
            DocumentData(
                documentType = metaMap["_nw_doc_type"].orEmpty().ifBlank { "Pasaporte" },
                documentNumber = metaMap["_nw_doc_num"].orEmpty(),
                issuingCountry = metaMap["_nw_doc_country"].orEmpty(),
                issueDate = metaMap["_nw_doc_issue"].orEmpty(),
                expiryDate = metaMap["_nw_doc_expiry"].orEmpty()
            )
        } else null

        if (keys !== vaultKeys) keys.wipe()

        return VaultCipher(
            id = dto.id,
            type = resolvedType,
            folderId = dto.folderId,
            name = BitwardenCrypto.decryptString(dto.name, vaultKeys).ifBlank {
                // Retry with cipher key if name used cipher key
                dto.name?.let { BitwardenCrypto.decryptString(it, BitwardenCrypto.resolveCipherKeys(dto.key, vaultKeys)) }
                    ?.ifBlank { "Sin título" } ?: "Sin título"
            },
            notes = BitwardenCrypto.decryptString(
                dto.notes,
                BitwardenCrypto.resolveCipherKeys(dto.key, vaultKeys)
            ),
            favorite = dto.favorite,
            reprompt = dto.reprompt,
            deletedDate = dto.deletedDate,
            revisionDate = dto.revisionDate.orEmpty(),
            creationDate = dto.creationDate.orEmpty(),
            login = login,
            card = card,
            identity = identity,
            sshKey = sshKey,
            wifi = wifi,
            apiCredential = apiCredential,
            database = database,
            license = license,
            cryptoWallet = cryptoWallet,
            document = document,
            fields = userFields,
            cipherKeyBase64 = dto.key
        )
    }

    private fun buildExtendedMetadataFields(cipher: VaultCipher): List<CustomField> {
        if (!cipher.type.isExtendedNoteType) return emptyList()
        val list = mutableListOf(CustomField("_nw_type", cipher.type.name, 0))
        when (cipher.type) {
            CipherType.WIFI -> cipher.wifi?.let {
                list += CustomField("_nw_wifi_ssid", it.ssid, 0)
                list += CustomField("_nw_wifi_password", it.password, 1)
                list += CustomField("_nw_wifi_security", it.securityType, 0)
                list += CustomField("_nw_wifi_hidden", it.hidden.toString(), 0)
            }
            CipherType.API_KEY -> cipher.apiCredential?.let {
                list += CustomField("_nw_api_provider", it.provider, 0)
                list += CustomField("_nw_api_key", it.apiKey, 1)
                list += CustomField("_nw_api_secret", it.apiSecret, 1)
                list += CustomField("_nw_api_endpoint", it.endpoint, 0)
                list += CustomField("_nw_api_env", it.environment, 0)
            }
            CipherType.DATABASE -> cipher.database?.let {
                list += CustomField("_nw_db_engine", it.engine, 0)
                list += CustomField("_nw_db_host", it.host, 0)
                list += CustomField("_nw_db_port", it.port, 0)
                list += CustomField("_nw_db_name", it.databaseName, 0)
                list += CustomField("_nw_db_user", it.username, 0)
                list += CustomField("_nw_db_password", it.password, 1)
            }
            CipherType.SOFTWARE_LICENSE -> cipher.license?.let {
                list += CustomField("_nw_lic_key", it.licenseKey, 1)
                list += CustomField("_nw_lic_to", it.registeredTo, 0)
                list += CustomField("_nw_lic_version", it.version, 0)
                list += CustomField("_nw_lic_expires", it.expiresOn, 0)
                list += CustomField("_nw_lic_url", it.website, 0)
            }
            CipherType.CRYPTO_WALLET -> cipher.cryptoWallet?.let {
                list += CustomField("_nw_crypto_net", it.network, 0)
                list += CustomField("_nw_crypto_seed", it.seedPhrase, 1)
                list += CustomField("_nw_crypto_addr", it.walletAddress, 0)
                list += CustomField("_nw_crypto_priv", it.privateKeyOrPin, 1)
            }
            CipherType.DOCUMENT -> cipher.document?.let {
                list += CustomField("_nw_doc_type", it.documentType, 0)
                list += CustomField("_nw_doc_num", it.documentNumber, 1)
                list += CustomField("_nw_doc_country", it.issuingCountry, 0)
                list += CustomField("_nw_doc_issue", it.issueDate, 0)
                list += CustomField("_nw_doc_expiry", it.expiryDate, 0)
            }
            else -> Unit
        }
        return list
    }

    private fun encryptCipherToRequest(cipher: VaultCipher, vaultKeys: SymmetricKeys): CipherCreateRequest {
        val keys = BitwardenCrypto.resolveCipherKeys(cipher.cipherKeyBase64, vaultKeys)
        val wireTypeCode = if (cipher.type.isExtendedNoteType) CipherType.SECURE_NOTE.code else cipher.type.code
        val combinedFields = buildExtendedMetadataFields(cipher) +
            cipher.fields.filter { !it.name.startsWith("_nw_") && (it.name.isNotBlank() || it.value.isNotBlank()) }

        val req = CipherCreateRequest(
            type = wireTypeCode,
            folderId = cipher.folderId,
            name = BitwardenCrypto.encryptString(cipher.name.ifBlank { "Sin título" }, keys),
            notes = BitwardenCrypto.encryptStringOrNull(cipher.notes, keys),
            favorite = cipher.favorite,
            reprompt = cipher.reprompt,
            key = cipher.cipherKeyBase64,
            login = if (cipher.type == CipherType.LOGIN) {
                val l = cipher.login ?: LoginData()
                CipherLoginDto(
                    username = BitwardenCrypto.encryptStringOrNull(l.username, keys),
                    password = BitwardenCrypto.encryptStringOrNull(l.password, keys),
                    totp = BitwardenCrypto.encryptStringOrNull(l.totp, keys),
                    uris = l.uris.filter { it.uri.isNotBlank() }.map {
                        CipherUriDto(
                            uri = BitwardenCrypto.encryptString(it.uri.trim(), keys),
                            match = it.match
                        )
                    }
                )
            } else null,
            card = if (cipher.type == CipherType.CARD) {
                val c = cipher.card ?: CardData()
                CipherCardDto(
                    cardholderName = BitwardenCrypto.encryptStringOrNull(c.cardholderName, keys),
                    brand = BitwardenCrypto.encryptStringOrNull(c.brand, keys),
                    number = BitwardenCrypto.encryptStringOrNull(c.number, keys),
                    expMonth = BitwardenCrypto.encryptStringOrNull(c.expMonth, keys),
                    expYear = BitwardenCrypto.encryptStringOrNull(c.expYear, keys),
                    code = BitwardenCrypto.encryptStringOrNull(c.code, keys)
                )
            } else null,
            identity = if (cipher.type == CipherType.IDENTITY) {
                val i = cipher.identity ?: IdentityData()
                CipherIdentityDto(
                    title = BitwardenCrypto.encryptStringOrNull(i.title, keys),
                    firstName = BitwardenCrypto.encryptStringOrNull(i.firstName, keys),
                    middleName = BitwardenCrypto.encryptStringOrNull(i.middleName, keys),
                    lastName = BitwardenCrypto.encryptStringOrNull(i.lastName, keys),
                    username = BitwardenCrypto.encryptStringOrNull(i.username, keys),
                    company = BitwardenCrypto.encryptStringOrNull(i.company, keys),
                    email = BitwardenCrypto.encryptStringOrNull(i.email, keys),
                    phone = BitwardenCrypto.encryptStringOrNull(i.phone, keys),
                    address1 = BitwardenCrypto.encryptStringOrNull(i.address1, keys),
                    city = BitwardenCrypto.encryptStringOrNull(i.city, keys),
                    postalCode = BitwardenCrypto.encryptStringOrNull(i.postalCode, keys),
                    country = BitwardenCrypto.encryptStringOrNull(i.country, keys)
                )
            } else null,
            secureNote = if (cipher.type == CipherType.SECURE_NOTE || cipher.type.isExtendedNoteType) {
                CipherNoteDto(0)
            } else null,
            sshKey = if (cipher.type == CipherType.SSH_KEY) {
                val s = cipher.sshKey ?: SshKeyData()
                CipherSshKeyDto(
                    privateKey = BitwardenCrypto.encryptStringOrNull(s.privateKey, keys),
                    publicKey = BitwardenCrypto.encryptStringOrNull(s.publicKey, keys),
                    keyFingerprint = BitwardenCrypto.encryptStringOrNull(s.keyFingerprint, keys)
                )
            } else null,
            fields = combinedFields.map {
                CipherFieldDto(
                    name = BitwardenCrypto.encryptStringOrNull(it.name, keys),
                    value = BitwardenCrypto.encryptStringOrNull(it.value, keys),
                    type = it.type
                )
            }.takeIf { it.isNotEmpty() }
        )
        if (keys !== vaultKeys) keys.wipe()
        return req
    }

    private fun encryptCipherToDto(cipher: VaultCipher, keys: SymmetricKeys): CipherDto {
        val req = encryptCipherToRequest(cipher, keys)
        return CipherDto(
            id = cipher.id,
            type = req.type,
            folderId = req.folderId,
            name = req.name,
            notes = req.notes,
            favorite = req.favorite,
            reprompt = req.reprompt,
            deletedDate = cipher.deletedDate,
            revisionDate = cipher.revisionDate,
            creationDate = cipher.creationDate,
            key = req.key,
            login = req.login,
            card = req.card,
            identity = req.identity,
            secureNote = req.secureNote,
            sshKey = req.sshKey,
            fields = req.fields
        )
    }
}
