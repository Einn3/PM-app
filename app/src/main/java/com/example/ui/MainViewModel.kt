package com.example.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.crypto.PasswordAnalysis
import com.example.crypto.PasswordGenerator
import com.example.data.local.AppPreferences
import com.example.data.local.SessionPreferences
import com.example.data.local.VaultDatabase
import com.example.data.model.AuthState
import com.example.data.model.AutoLockOption
import com.example.data.model.ClipboardTimeoutOption
import com.example.data.model.ThemeMode
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFilter
import com.example.data.model.VaultFolder
import com.example.data.model.VaultHealthReport
import com.example.data.repository.LoginOutcome
import com.example.data.repository.VaultRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val trashCount: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VaultRepository(
        vaultDao = VaultDatabase.getInstance(application).vaultDao(),
        sessionPreferences = SessionPreferences(application)
    )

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

    val vaultState: StateFlow<VaultUiState> = combine(
        repository.ciphers,
        repository.folders,
        _searchQuery,
        _selectedFilter,
        _selectedFolderId,
        _selectedCipherId,
        _isSyncing
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allCiphers = values[0] as List<VaultCipher>
        @Suppress("UNCHECKED_CAST")
        val folders = values[1] as List<VaultFolder>
        val query = values[2] as String
        val filter = values[3] as VaultFilter
        val folderId = values[4] as String?
        val selectedId = values[5] as String?
        val syncing = values[6] as Boolean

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

        val q = query.trim().lowercase()
        val searched = if (q.isEmpty()) {
            folderFiltered
        } else {
            folderFiltered.filter { item ->
                item.name.lowercase().contains(q) ||
                    item.type.label.lowercase().contains(q) ||
                    item.primarySubtitle.lowercase().contains(q) ||
                    (item.primaryDomain?.lowercase()?.contains(q) == true) ||
                    (item.sshKey?.keyFingerprint?.lowercase()?.contains(q) == true) ||
                    (item.wifi?.ssid?.lowercase()?.contains(q) == true) ||
                    (item.apiCredential?.provider?.lowercase()?.contains(q) == true) ||
                    (item.database?.host?.lowercase()?.contains(q) == true) ||
                    (item.cryptoWallet?.network?.lowercase()?.contains(q) == true) ||
                    (item.document?.documentNumber?.lowercase()?.contains(q) == true) ||
                    item.notes.lowercase().contains(q)
            }
        }.sortedWith(compareByDescending<VaultCipher> { it.favorite }.thenBy { it.name.lowercase() })

        VaultUiState(
            ciphers = allCiphers,
            filteredCiphers = searched,
            folders = folders,
            searchQuery = query,
            selectedFilter = filter,
            selectedFolderId = folderId,
            selectedCipherId = selectedId,
            isSyncing = syncing,
            totalActiveCount = active.size,
            trashCount = trash.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VaultUiState()
    )

    val healthReport: StateFlow<VaultHealthReport> = repository.ciphers
        .map { repository.computeHealthReport(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = VaultHealthReport()
        )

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
        lastBackgroundTimestampMs = System.currentTimeMillis()
    }

    fun onAppResumed() {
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
            repository.syncVault().onSuccess {
                _snackbarMessages.tryEmit("Bóveda actualizada desde Cloudflare Worker")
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

    fun saveCipher(cipher: VaultCipher, isNew: Boolean, onSaved: (VaultCipher) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCipher(cipher, isNew).onSuccess { saved ->
                _selectedCipherId.value = saved.id
                _snackbarMessages.tryEmit(if (isNew) "Credencial guardada y cifrada" else "Cambios guardados")
                onSaved(saved)
            }.onFailure { err ->
                _snackbarMessages.tryEmit(err.message ?: "Error al guardar credencial")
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
}
