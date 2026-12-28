package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.PasswordAnalysis
import com.example.crypto.PasswordGenerator
import com.example.NodeWardenApplication
import com.example.data.local.AppPreferences
import com.example.data.model.ActivityLogEntry
import com.example.data.model.AuthState
import com.example.data.model.AutoLockOption
import com.example.data.model.ClipboardTimeoutOption
import com.example.data.model.PendingAttachment
import com.example.data.model.ThemeMode
import com.example.data.model.VaultAttachment
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFilter
import com.example.data.model.VaultFolder
import com.example.data.model.VaultSortOrder
import com.example.data.model.VaultHealthReport
import com.example.data.repository.LoginOutcome
import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class ConnectUiState(
    val serverUrl: String = "https://",
    val email: String = "",
    val masterPassword: String = "",
    val twoFactorCode: String = "",
    val requiresTwoFactor: Boolean = false,
    val twoFactorProviders: List<Int> = emptyList(),
    val detectedKdfLabel: String? = null,
    val isConnecting: Boolean = false,
    val errorMessage: String? = null
)

@Immutable
data class GeneratorUiState(
    val isPassphrase: Boolean = false,
    val length: Int = 20,
    val includeUpper: Boolean = true,
    val includeLower: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true,
    val avoidAmbiguous: Boolean = true,
    val wordCount: Int = 5,
    val separator: String = "-",
    val capitalize: Boolean = true,
    val includeNumberInPhrase: Boolean = true,
    val generated: String = PasswordGenerator.generatePassword(),
    val analysis: PasswordAnalysis = PasswordGenerator.analyze(""),
    val history: List<String> = emptyList()
)

@Immutable
data class VaultUiState(
    val ciphers: List<VaultCipher> = emptyList(),
    val filteredCiphers: List<VaultCipher> = emptyList(),
    val folders: List<VaultFolder> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: VaultFilter = VaultFilter.ALL,
    val selectedFolderId: String? = null,
    val selectedCipherId: String? = null,
    val isSyncing: Boolean = false,
    val totalActiveCount: Int = 0,
    val trashCount: Int = 0,
    val isOnline: Boolean = true,
    val pendingSyncCount: Int = 0,
    val sortOrder: VaultSortOrder = VaultSortOrder.RECENT
)

/**
 * Par (query inmediata, query debounced) para la búsqueda de la bóveda.
 * La inmediata es la que ve el campo de texto; la debounced (110 ms,
 * 0 ms si está en blanco para limpiar al instante) es la que filtra.
 */
@OptIn(FlowPreview::class)
internal fun immediateAndDebouncedQuery(source: Flow<String>): Flow<Pair<String, String>> =
    combine(
        source,
        source.debounce { query -> if (query.isBlank()) 0L else 110L }
    ) { immediate, debounced -> immediate to debounced }

/**
 * Orden de la lista: ultimo modificado/creado primero (revisionDate
 * descendente, fallback a creationDate), nombre como desempate. Sin
 * favoritos primero: para eso esta el filtro Favoritos.
 */
internal val vaultCipherRecencyComparator: Comparator<VaultCipher> =
    compareByDescending<VaultCipher> { cipher ->
        parseVaultInstant(cipher.revisionDate)
            ?: parseVaultInstant(cipher.creationDate)
            ?: Instant.MIN
    }.thenBy { it.name.lowercase() }

internal fun vaultCipherComparator(order: VaultSortOrder): Comparator<VaultCipher> =
    when (order) {
        VaultSortOrder.RECENT -> vaultCipherRecencyComparator
        VaultSortOrder.NAME ->
            compareBy<VaultCipher> { it.name.lowercase() }
                .then(vaultCipherRecencyComparator)
        VaultSortOrder.FAVORITES ->
            compareByDescending<VaultCipher> { it.favorite }
                .thenBy { it.name.lowercase() }
    }

private fun parseVaultInstant(raw: String): Instant? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    return runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    // El repositorio vive en la Application: lo comparten la UI y los
    // servicios de autocompletado/passkeys (que corren sin Activity).
    private val repository = (application as NodeWardenApplication).vaultRepository

    val authState: StateFlow<AuthState> = repository.authState

    val preferences: StateFlow<AppPreferences> = repository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppPreferences()
    )

    private val _connectState = MutableStateFlow(ConnectUiState())
    val connectState: StateFlow<ConnectUiState> = _connectState.asStateFlow()

    private val _unlockError = MutableStateFlow<String?>(null)
    val unlockError: StateFlow<String?> = _unlockError.asStateFlow()

    private val _isUnlocking = MutableStateFlow(false)
    val isUnlocking: StateFlow<Boolean> = _isUnlocking.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _selectedFilter = MutableStateFlow(VaultFilter.ALL)
    private val _selectedFolderId = MutableStateFlow<String?>(null)
    private val _selectedCipherId = MutableStateFlow<String?>(null)
    private val _isSyncing = MutableStateFlow(false)
    private val _isAttachmentBusy = MutableStateFlow(false)
    val isAttachmentBusy: StateFlow<Boolean> = _isAttachmentBusy.asStateFlow()
    private val _isForeground = MutableStateFlow(true)
    private val _editorPrefill = MutableStateFlow<VaultCipher?>(null)
    val editorPrefill: StateFlow<VaultCipher?> = _editorPrefill.asStateFlow()

    // La query inmediata alimenta el campo de texto (controlado): si solo
    // llegara la debounced, el InputField revertiría cada carácter tecleado
    // hasta que pasara el debounce y la lupa no buscaría. El filtrado sí
    // usa la debounced.
    private val searchQueries = immediateAndDebouncedQuery(_searchQuery)

    val vaultState: StateFlow<VaultUiState> = combine(
        repository.ciphers,
        repository.folders,
        searchQueries,
        _selectedFilter,
        _selectedFolderId,
        _selectedCipherId,
        _isSyncing,
        repository.isOnline,
        repository.pendingSyncCount,
        repository.preferencesFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allCiphers = values[0] as List<VaultCipher>
        @Suppress("UNCHECKED_CAST")
        val folders = values[1] as List<VaultFolder>
        @Suppress("UNCHECKED_CAST")
        val (immediateQuery, query) = values[2] as Pair<String, String>
        val filter = values[3] as VaultFilter
        val folderId = values[4] as String?
        val selectedId = values[5] as String?
        val syncing = values[6] as Boolean
        val online = values[7] as Boolean
        val pendingCount = values[8] as Int
        val sortOrder = (values[9] as AppPreferences).vaultSortOrder

        val active = allCiphers.filter { !it.isDeleted }
        val trash = allCiphers.filter { it.isDeleted }

        val baseList = when (filter) {
            VaultFilter.TRASH -> trash
            VaultFilter.ALL -> active
            VaultFilter.FAVORITES -> active.filter { it.favorite }
            VaultFilter.LOGINS -> active.filter { it.type == com.example.data.model.CipherType.LOGIN }
            VaultFilter.SSH_KEYS -> active.filter { it.type == com.example.data.model.CipherType.SSH_KEY }
            VaultFilter.WIFI -> active.filter { it.type == com.example.data.model.CipherType.WIFI }
            VaultFilter.API_KEYS -> active.filter { it.type == com.example.data.model.CipherType.API_KEY }
            VaultFilter.CARDS -> active.filter { it.type == com.example.data.model.CipherType.CARD }
            VaultFilter.DATABASES -> active.filter { it.type == com.example.data.model.CipherType.DATABASE }
            VaultFilter.LICENSES -> active.filter { it.type == com.example.data.model.CipherType.SOFTWARE_LICENSE }
            VaultFilter.CRYPTO -> active.filter { it.type == com.example.data.model.CipherType.CRYPTO_WALLET }
            VaultFilter.DOCUMENTS -> active.filter { it.type == com.example.data.model.CipherType.DOCUMENT }
            VaultFilter.NOTES -> active.filter { it.type == com.example.data.model.CipherType.SECURE_NOTE }
            VaultFilter.IDENTITIES -> active.filter { it.type == com.example.data.model.CipherType.IDENTITY }
        }

        val folderFiltered = if (folderId != null && filter != VaultFilter.TRASH) {
            baseList.filter { it.folderId == folderId }
        } else {
            baseList
        }

        val q = query.trim()
        val searched = if (q.isEmpty()) {
            folderFiltered
        } else {
            folderFiltered.filter { item ->
                item.name.contains(q, ignoreCase = true) ||
                    item.type.label.contains(q, ignoreCase = true) ||
                    item.primarySubtitle.contains(q, ignoreCase = true) ||
                    (item.primaryDomain?.contains(q, ignoreCase = true) == true) ||
                    (item.sshKey?.keyFingerprint?.contains(q, ignoreCase = true) == true) ||
                    (item.wifi?.ssid?.contains(q, ignoreCase = true) == true) ||
                    (item.apiCredential?.provider?.contains(q, ignoreCase = true) == true) ||
                    (item.database?.host?.contains(q, ignoreCase = true) == true) ||
                    (item.cryptoWallet?.network?.contains(q, ignoreCase = true) == true) ||
                    (item.document?.documentNumber?.contains(q, ignoreCase = true) == true) ||
                    item.notes.contains(q, ignoreCase = true)
            }
        }.sortedWith(vaultCipherComparator(sortOrder))

        VaultUiState(
            ciphers = allCiphers,
            filteredCiphers = searched,
            folders = folders,
            searchQuery = immediateQuery,
            selectedFilter = filter,
            selectedFolderId = folderId,
            selectedCipherId = selectedId,
            isSyncing = syncing,
            totalActiveCount = active.size,
            trashCount = trash.size,
            isOnline = online,
            pendingSyncCount = pendingCount,
            sortOrder = sortOrder
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = VaultUiState()
        )

    val healthReport: StateFlow<VaultHealthReport> = repository.ciphers
        .map { repository.computeHealthReport(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = VaultHealthReport()
        )

    val activityLogs: StateFlow<List<ActivityLogEntry>> = repository.activityLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun observeCipherActivity(cipherId: String): Flow<List<ActivityLogEntry>> =
        repository.observeCipherActivity(cipherId)

    fun clearActivityLogs() {
        viewModelScope.launch {
            repository.clearActivityLogs()
            _snackbarMessages.tryEmit("Registro de actividad limpiado")
        }
    }

    fun logBackupExport(format: String) {
        viewModelScope.launch {
            repository.logBackupExport(format)
        }
    }

    private val _generatorState = MutableStateFlow(
        GeneratorUiState().let { initial ->
            initial.copy(analysis = PasswordGenerator.analyze(initial.generated))
        }
    )
    val generatorState: StateFlow<GeneratorUiState> = _generatorState.asStateFlow()

    private val _clipboardSecondsLeft = MutableStateFlow(0)
    val clipboardSecondsLeft: StateFlow<Int> = _clipboardSecondsLeft.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    private var clipboardJob: Job? = null
    private var lastBackgroundTimestampMs: Long = 0L

    init {
        viewModelScope.launch {
            repository.initialize()
        }
        viewModelScope.launch {
            var wasOffline = !repository.isOnline.value
            var consecutiveFailures = 0

            combine(
                repository.isOnline,
                _isForeground,
                repository.authState,
                repository.pendingSyncCount
            ) { online, foreground, auth, pending ->
                AutoSyncSignal(online, foreground, auth, pending)
            }.collectLatest { signal ->
                if (!signal.online) {
                    wasOffline = true
                    consecutiveFailures = 0
                    return@collectLatest
                }

                val reconnected = wasOffline
                val unlockedRemote = signal.auth is AuthState.Unlocked && !signal.auth.session.isDemoMode
                if (signal.foreground && unlockedRemote && (signal.pending > 0 || reconnected)) {
                    val backoffMs = if (signal.pending > 0 && consecutiveFailures > 0) {
                        (1500L shl consecutiveFailures.coerceAtMost(4))
                    } else {
                        900L
                    }
                    delay(backoffMs)

                    if (!_isSyncing.value && repository.isOnline.value && _isForeground.value) {
                        _isSyncing.value = true
                        wasOffline = false
                        repository.syncVault()
                            .onSuccess { summary ->
                                consecutiveFailures = 0
                                when {
                                    summary.conflictsResolved > 0 -> {
                                        _snackbarMessages.tryEmit(
                                            "Sincronizado · ${summary.conflictsResolved} conflicto(s) resuelto(s) conservando copia"
                                        )
                                    }
                                    summary.pushedCount > 0 -> {
                                        _snackbarMessages.tryEmit(
                                            "Cambios pendientes sincronizados (${summary.pushedCount})"
                                        )
                                    }
                                }
                            }
                            .onFailure {
                                consecutiveFailures++
                            }
                        _isSyncing.value = false
                    }
                } else if (unlockedRemote) {
                    wasOffline = false
                }
            }
        }
    }

    private data class AutoSyncSignal(
        val online: Boolean,
        val foreground: Boolean,
        val auth: AuthState,
        val pending: Int
    )

    override fun onCleared() {
        // El repositorio y el monitor de red viven en la Application
        // (los usan también los servicios de autocompletado/passkeys).
        super.onCleared()
    }

    fun updateServerUrl(url: String) {
        _connectState.update { it.copy(serverUrl = url, errorMessage = null, detectedKdfLabel = null) }
    }

    fun updateEmail(email: String) {
        _connectState.update { it.copy(email = email, errorMessage = null) }
    }

    fun updateMasterPassword(password: String) {
        _connectState.update { it.copy(masterPassword = password, errorMessage = null) }
    }

    fun updateTwoFactorCode(code: String) {
        _connectState.update { it.copy(twoFactorCode = code, errorMessage = null) }
    }

    fun probeWorker() {
        val state = _connectState.value
        if (state.serverUrl.isBlank() || state.email.isBlank()) return
        viewModelScope.launch {
            repository.probePrelogin(state.serverUrl, state.email).onSuccess { resp ->
                val kdfName = if (resp.resolvedKdf == 0) "PBKDF2-SHA256" else "Argon2id"
                _connectState.update {
                    it.copy(detectedKdfLabel = "Worker conectado · $kdfName (${resp.resolvedIterations} iter.)")
                }
            }.onFailure { err ->
                _connectState.update {
                    it.copy(errorMessage = err.message ?: "No se pudo verificar el Worker.")
                }
            }
        }
    }

    fun connectAndLogin() {
        val state = _connectState.value
        if (state.isConnecting) return
        viewModelScope.launch {
            _connectState.update { it.copy(isConnecting = true, errorMessage = null) }
            when (
                val outcome = repository.connectAndUnlock(
                    serverUrl = state.serverUrl,
                    email = state.email,
                    masterPassword = state.masterPassword,
                    twoFactorCode = state.twoFactorCode.takeIf { state.requiresTwoFactor },
                    twoFactorProvider = state.twoFactorProviders.firstOrNull() ?: 0
                )
            ) {
                is LoginOutcome.Success -> {
                    _connectState.update {
                        it.copy(isConnecting = false, masterPassword = "", twoFactorCode = "", requiresTwoFactor = false)
                    }
                    _snackbarMessages.tryEmit("Bóveda sincronizada desde tu Worker")
                }
                is LoginOutcome.RequiresTwoFactor -> {
                    _connectState.update {
                        it.copy(
                            isConnecting = false,
                            requiresTwoFactor = true,
                            twoFactorProviders = outcome.providers,
                            errorMessage = null
                        )
                    }
                }
                is LoginOutcome.Error -> {
                    _connectState.update {
                        it.copy(isConnecting = false, errorMessage = outcome.message)
                    }
                }
            }
        }
    }

    fun enterDemoMode() {
        viewModelScope.launch {
            _connectState.update { it.copy(isConnecting = true, errorMessage = null) }
            repository.enterDemoMode().onSuccess {
                _connectState.update { it.copy(isConnecting = false, masterPassword = "") }
                _snackbarMessages.tryEmit("Modo vista previa activado (clave maestra demo: \"demo\")")
            }.onFailure { err ->
                _connectState.update {
                    it.copy(isConnecting = false, errorMessage = err.message ?: "Error al iniciar modo demo")
                }
            }
        }
    }

    fun unlockVault(password: String) {
        if (_isUnlocking.value) return
        viewModelScope.launch {
            _isUnlocking.value = true
            _unlockError.value = null
            repository.unlockVault(password).onSuccess {
                _isUnlocking.value = false
            }.onFailure { err ->
                _isUnlocking.value = false
                _unlockError.value = err.message ?: "Contraseña incorrecta"
            }
        }
    }

    fun unlockWithBiometrics() {
        if (_isUnlocking.value) return
        viewModelScope.launch {
            _isUnlocking.value = true
            _unlockError.value = null
            repository.unlockWithBiometrics().onSuccess {
                _isUnlocking.value = false
            }.onFailure { err ->
                _isUnlocking.value = false
                _unlockError.value = err.message ?: "No se pudo desbloquear con biometría"
            }
        }
    }

    fun lockVault() {
        _selectedCipherId.value = null
        repository.lockVault()
    }

    fun signOut() {
        viewModelScope.launch {
            _selectedCipherId.value = null
            repository.signOut()
            _connectState.value = ConnectUiState()
        }
    }

    fun onAppPaused() {
        _isForeground.value = false
        lastBackgroundTimestampMs = System.currentTimeMillis()
    }

    fun onAppResumed() {
        _isForeground.value = true
        if (lastBackgroundTimestampMs == 0L) return
        val timeoutMin = preferences.value.autoLock.minutes
        if (timeoutMin > 0 && authState.value is AuthState.Unlocked) {
            val elapsedMs = System.currentTimeMillis() - lastBackgroundTimestampMs
            if (elapsedMs >= timeoutMin * 60_000L) {
                lockVault()
            }
        }
        lastBackgroundTimestampMs = 0L
    }

    fun syncVault() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            repository.syncVault().onSuccess { summary ->
                val msg = when {
                    summary.conflictsResolved > 0 ->
                        "Bóveda sincronizada · ${summary.conflictsResolved} conflicto(s) guardado(s) como copia"
                    summary.pushedCount > 0 ->
                        "Bóveda sincronizada (${summary.pushedCount} cambio(s) subidos)"
                    else ->
                        "Bóveda actualizada desde Cloudflare Worker"
                }
                _snackbarMessages.tryEmit(msg)
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "No se pudo sincronizar")
            }
            _isSyncing.value = false
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: VaultFilter) {
        _selectedFilter.value = filter
        if (filter == VaultFilter.TRASH) {
            _selectedFolderId.value = null
        }
    }

    fun setFolderFilter(folderId: String?) {
        _selectedFolderId.value = folderId
    }

    fun selectCipher(cipherId: String?) {
        _selectedCipherId.value = cipherId
    }

    fun getCipherById(cipherId: String?): VaultCipher? {
        if (cipherId == null) return null
        return vaultState.value.ciphers.firstOrNull { it.id == cipherId }
    }

    fun setEditorPrefill(cipher: VaultCipher?) {
        _editorPrefill.value = cipher
    }

    fun clearEditorPrefill() {
        _editorPrefill.value = null
    }

    fun saveCipher(
        cipher: VaultCipher,
        isNew: Boolean,
        pendingAttachments: List<PendingAttachment> = emptyList(),
        onSaved: (VaultCipher) -> Unit = {}
    ) {
        viewModelScope.launch {
            if (pendingAttachments.isNotEmpty()) _isAttachmentBusy.value = true
            try {
                repository.saveCipher(cipher, isNew).onSuccess { saved ->
                    var current = saved
                    var failedAttachments = 0
                    for (att in pendingAttachments) {
                        repository.uploadAttachment(current.id, att.fileName, att.bytes)
                            .onSuccess { updated -> current = updated }
                            .onFailure { failedAttachments++ }
                    }
                    _selectedCipherId.value = current.id
                    val savedOffline = !repository.isOnline.value || current.id.startsWith("local-")
                    val msg = when {
                        savedOffline && pendingAttachments.isEmpty() ->
                            "Guardado sin conexión · se sincronizará al volver"
                        pendingAttachments.isEmpty() ->
                            if (isNew) "Credencial guardada y cifrada" else "Cambios guardados"
                        failedAttachments == 0 ->
                            "Guardado con ${pendingAttachments.size} ${if (pendingAttachments.size == 1) "adjunto cifrado" else "adjuntos cifrados"}"
                        else ->
                            "Guardado, pero $failedAttachments adjunto(s) no se pudieron subir"
                    }
                    _snackbarMessages.tryEmit(msg)
                    onSaved(current)
                }.onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Error al guardar credencial")
                }
            } finally {
                _isAttachmentBusy.value = false
            }
        }
    }

    fun uploadAttachment(cipherId: String, fileName: String, bytes: ByteArray) {
        if (_isAttachmentBusy.value) return
        viewModelScope.launch {
            _isAttachmentBusy.value = true
            try {
                repository.uploadAttachment(cipherId, fileName, bytes).onSuccess {
                    _snackbarMessages.tryEmit("Archivo \"$fileName\" cifrado y adjuntado")
                }.onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "No se pudo adjuntar el archivo")
                }
            } finally {
                _isAttachmentBusy.value = false
            }
        }
    }

    fun downloadAttachment(
        cipherId: String,
        attachment: VaultAttachment,
        onDecrypted: (ByteArray) -> Unit
    ) {
        if (_isAttachmentBusy.value) return
        viewModelScope.launch {
            _isAttachmentBusy.value = true
            try {
                repository.downloadAttachmentBytes(cipherId, attachment).onSuccess { bytes ->
                    onDecrypted(bytes)
                }.onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "No se pudo descargar el adjunto")
                }
            } finally {
                _isAttachmentBusy.value = false
            }
        }
    }

    fun deleteAttachment(cipherId: String, attachmentId: String) {
        if (_isAttachmentBusy.value) return
        viewModelScope.launch {
            _isAttachmentBusy.value = true
            try {
                repository.deleteAttachment(cipherId, attachmentId).onSuccess {
                    _snackbarMessages.tryEmit("Archivo adjunto eliminado")
                }.onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "No se pudo eliminar el adjunto")
                }
            } finally {
                _isAttachmentBusy.value = false
            }
        }
    }

    fun toggleFavorite(cipher: VaultCipher) {
        viewModelScope.launch {
            repository.toggleFavorite(cipher).onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "No se pudo actualizar favorito")
            }
        }
    }

    fun softDeleteCipher(cipherId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.softDeleteCipher(cipherId).onSuccess {
                if (_selectedCipherId.value == cipherId) _selectedCipherId.value = null
                _snackbarMessages.tryEmit("Movido a la papelera")
                onDone()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Error al eliminar")
            }
        }
    }

    fun restoreCipher(cipherId: String) {
        viewModelScope.launch {
            repository.restoreCipher(cipherId).onSuccess {
                _snackbarMessages.tryEmit("Credencial restaurada")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Error al restaurar")
            }
        }
    }

    fun hardDeleteCipher(cipherId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.hardDeleteCipher(cipherId).onSuccess {
                if (_selectedCipherId.value == cipherId) _selectedCipherId.value = null
                _snackbarMessages.tryEmit("Eliminado permanentemente")
                onDone()
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Error al eliminar")
            }
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            repository.createFolder(name).onSuccess {
                _snackbarMessages.tryEmit("Carpeta \"${it.name}\" creada")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Error al crear carpeta")
            }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteFolder(folderId).onSuccess {
                if (_selectedFolderId.value == folderId) _selectedFolderId.value = null
                _snackbarMessages.tryEmit("Carpeta eliminada")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Error al eliminar carpeta")
            }
        }
    }

    fun copySensitive(label: String, value: String, sensitive: Boolean = true) {
        if (value.isEmpty()) return
        val clipboard = getApplication<Application>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, value).apply {
            if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        clipboard.setPrimaryClip(clip)

        val timeout = preferences.value.clipboardTimeout.seconds
        clipboardJob?.cancel()
        if (sensitive && timeout > 0) {
            _snackbarMessages.tryEmit("$label copiado · se limpiará en ${timeout}s")
            clipboardJob = viewModelScope.launch {
                for (sec in timeout downTo 1) {
                    _clipboardSecondsLeft.value = sec
                    delay(1000L)
                }
                _clipboardSecondsLeft.value = 0
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    clipboard.clearPrimaryClip()
                } else {
                    clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        } else {
            _clipboardSecondsLeft.value = 0
            _snackbarMessages.tryEmit("$label copiado al portapapeles")
        }
    }

    fun clearClipboardNow() {
        clipboardJob?.cancel()
        _clipboardSecondsLeft.value = 0
        val clipboard = getApplication<Application>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
        _snackbarMessages.tryEmit("Portapapeles limpiado")
    }

    // Password Generator controls
    fun updateGenerator(transform: (GeneratorUiState) -> GeneratorUiState) {
        _generatorState.update { current ->
            val updated = transform(current)
            regenerateWithState(updated, addToHistory = false)
        }
    }

    fun regeneratePassword() {
        _generatorState.update { current ->
            regenerateWithState(current, addToHistory = true)
        }
    }

    private fun regenerateWithState(state: GeneratorUiState, addToHistory: Boolean): GeneratorUiState {
        val next = if (state.isPassphrase) {
            PasswordGenerator.generatePassphrase(
                wordCount = state.wordCount,
                separator = state.separator,
                capitalize = state.capitalize,
                includeNumber = state.includeNumberInPhrase
            )
        } else {
            PasswordGenerator.generatePassword(
                length = state.length,
                includeUpper = state.includeUpper,
                includeLower = state.includeLower,
                includeDigits = state.includeDigits,
                includeSymbols = state.includeSymbols,
                avoidAmbiguous = state.avoidAmbiguous
            )
        }
        val history = if (addToHistory && state.generated.isNotEmpty()) {
            (listOf(state.generated) + state.history).distinct().take(8)
        } else {
            state.history
        }
        return state.copy(
            generated = next,
            analysis = PasswordGenerator.analyze(next),
            history = history
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setVaultSortOrder(order: VaultSortOrder) {
        viewModelScope.launch { repository.setVaultSortOrder(order) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicColor(enabled) }
    }

    fun setAutoLock(option: AutoLockOption) {
        viewModelScope.launch { repository.setAutoLock(option) }
    }

    fun setClipboardTimeout(option: ClipboardTimeoutOption) {
        viewModelScope.launch { repository.setClipboardTimeout(option) }
    }

    fun setShowFavicons(enabled: Boolean) {
        viewModelScope.launch { repository.setShowFavicons(enabled) }
    }

    fun setBlockScreenshots(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBlockScreenshots(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Capturas de pantalla bloqueadas" else "Capturas de pantalla permitidas"
            )
        }
    }

    fun setBiometricUnlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBiometricUnlockEnabled(enabled).onSuccess {
                _snackbarMessages.tryEmit(
                    if (enabled) "Desbloqueo biométrico activado" else "Desbloqueo biométrico desactivado"
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "No se pudo configurar la biometría")
            }
        }
    }

    fun buildExportJson(): String = repository.exportVaultJson()

    fun buildExportCsv(): String = repository.exportVaultCsv()

    fun notifyMessage(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    fun importBackup(rawText: String) {
        viewModelScope.launch {
            repository.importVaultBackup(rawText).onSuccess { summary ->
                val foldersPart = if (summary.createdFolders > 0) {
                    " y ${summary.createdFolders} carpetas"
                } else ""
                _snackbarMessages.tryEmit("Importados ${summary.importedItems} elementos$foldersPart")
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "No se pudo importar el respaldo")
            }
        }
    }
}
