package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.network.Fido2CredentialDto
import com.example.network.PasswordHistoryDto

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro")
}

enum class AutoLockOption(val minutes: Int, val label: String) {
    ONE_MINUTE(1, "1 minuto"),
    FIVE_MINUTES(5, "5 minutos"),
    FIFTEEN_MINUTES(15, "15 minutos"),
    NEVER(-1, "Nunca")
}

enum class ClipboardTimeoutOption(val seconds: Int, val label: String) {
    FIFTEEN_SECONDS(15, "15 segundos"),
    THIRTY_SECONDS(30, "30 segundos"),
    SIXTY_SECONDS(60, "60 segundos"),
    NEVER(-1, "No limpiar")
}

enum class CipherType(val code: Int, val label: String) {
    LOGIN(1, "Cuenta"),
    SECURE_NOTE(2, "Nota"),
    CARD(3, "Tarjeta"),
    IDENTITY(4, "Datos"),
    SSH_KEY(5, "Clave SSH"),
    WIFI(6, "Wi-Fi"),
    API_KEY(7, "API / Token"),
    DATABASE(8, "Base de datos"),
    SOFTWARE_LICENSE(9, "Licencia"),
    CRYPTO_WALLET(10, "Cripto"),
    DOCUMENT(11, "Documento");

    val isExtendedNoteType: Boolean get() = code >= 6

    companion object {
        fun fromCode(code: Int): CipherType = entries.firstOrNull { it.code == code } ?: LOGIN
        fun fromNameOrNull(name: String?): CipherType? =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) }
    }
}

enum class VaultFilter(val label: String) {
    ALL("Todo"),
    FAVORITES("Favoritos"),
    LOGINS("Cuentas"),
    SSH_KEYS("SSH"),
    WIFI("Wi-Fi"),
    API_KEYS("APIs"),
    CARDS("Tarjetas"),
    DATABASES("Bases"),
    LICENSES("Licencias"),
    CRYPTO("Cripto"),
    DOCUMENTS("Documentos"),
    NOTES("Notas"),
    IDENTITIES("Datos"),
    TRASH("Papelera")
}

enum class VaultSortOrder(val label: String) {
    RECENT("Recientes"),
    NAME("Nombre A-Z"),
    FAVORITES("Favoritos primero")
}

enum class PasswordStrength(val label: String, val score: Int) {
    WEAK("Débil", 1),
    FAIR("Aceptable", 2),
    GOOD("Buena", 3),
    STRONG("Fuerte", 4)
}

@Immutable
data class CipherUri(
    val uri: String,
    val match: Int? = null
)

@Immutable
data class CustomField(
    val name: String,
    val value: String,
    val type: Int = 0 // 0 = Text, 1 = Hidden, 2 = Boolean
)

@Immutable
data class LoginData(
    val username: String = "",
    val password: String = "",
    val totp: String = "",
    val uris: List<CipherUri> = emptyList(),
    /** Passkeys del login, en claro en memoria (se descifran al leer el
     *  vault y se cifran al guardar, como el usuario y la contraseña). */
    val passkeys: List<Fido2CredentialDto> = emptyList()
)

@Immutable
data class CardData(
    val cardholderName: String = "",
    val brand: String = "",
    val number: String = "",
    val expMonth: String = "",
    val expYear: String = "",
    val code: String = ""
)

@Immutable
data class IdentityData(
    val title: String = "",
    val firstName: String = "",
    val middleName: String = "",
    val lastName: String = "",
    val username: String = "",
    val company: String = "",
    val email: String = "",
    val phone: String = "",
    val address1: String = "",
    val city: String = "",
    val postalCode: String = "",
    val country: String = "",
    val address2: String = "",
    val address3: String = "",
    val state: String = "",
    val ssn: String = "",
    val passportNumber: String = "",
    val licenseNumber: String = ""
) {
    val fullName: String
        get() = listOf(title, firstName, middleName, lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
}

@Immutable
data class SshKeyData(
    val privateKey: String = "",
    val publicKey: String = "",
    val keyFingerprint: String = ""
)

@Immutable
data class WifiData(
    val ssid: String = "",
    val password: String = "",
    val securityType: String = "WPA2/WPA3",
    val hidden: Boolean = false
)

@Immutable
data class ApiCredentialData(
    val provider: String = "",
    val apiKey: String = "",
    val apiSecret: String = "",
    val endpoint: String = "",
    val environment: String = "Producción"
)

@Immutable
data class DatabaseData(
    val engine: String = "PostgreSQL",
    val host: String = "",
    val port: String = "",
    val databaseName: String = "",
    val username: String = "",
    val password: String = ""
)

@Immutable
data class LicenseData(
    val licenseKey: String = "",
    val registeredTo: String = "",
    val version: String = "",
    val expiresOn: String = "",
    val website: String = ""
)

@Immutable
data class CryptoWalletData(
    val network: String = "",
    val seedPhrase: String = "",
    val walletAddress: String = "",
    val privateKeyOrPin: String = ""
)

@Immutable
data class DocumentData(
    val documentType: String = "Pasaporte",
    val documentNumber: String = "",
    val issuingCountry: String = "",
    val issueDate: String = "",
    val expiryDate: String = ""
)

@Immutable
data class VaultAttachment(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val sizeName: String = "",
    val url: String? = null,
    val keyBase64: String? = null
)

@Immutable
data class PendingAttachment(
    val fileName: String,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingAttachment) return false
        return fileName == other.fileName && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * fileName.hashCode() + bytes.contentHashCode()
}

@Immutable
data class VaultCipher(
    val id: String,
    val type: CipherType,
    val folderId: String? = null,
    val name: String,
    val notes: String = "",
    val favorite: Boolean = false,
    val reprompt: Int = 0,
    val deletedDate: String? = null,
    val revisionDate: String = "",
    val creationDate: String = "",
    val login: LoginData? = null,
    val card: CardData? = null,
    val identity: IdentityData? = null,
    val sshKey: SshKeyData? = null,
    val wifi: WifiData? = null,
    val apiCredential: ApiCredentialData? = null,
    val database: DatabaseData? = null,
    val license: LicenseData? = null,
    val cryptoWallet: CryptoWalletData? = null,
    val document: DocumentData? = null,
    val fields: List<CustomField> = emptyList(),
    val attachments: List<VaultAttachment> = emptyList(),
    val cipherKeyBase64: String? = null,
    /** Previous passwords (still encrypted); kept untouched so saving never deletes them. */
    val passwordHistory: List<PasswordHistoryDto> = emptyList()
) {
    val isDeleted: Boolean get() = !deletedDate.isNullOrBlank()

    val primarySubtitle: String
        get() = when (type) {
            CipherType.LOGIN -> login?.username?.ifBlank { primaryDomain ?: "Sin usuario" } ?: "Sin usuario"
            CipherType.CARD -> {
                val last4 = card?.number?.filter { it.isDigit() }?.takeLast(4).orEmpty()
                val brand = card?.brand?.ifBlank { "Tarjeta" } ?: "Tarjeta"
                if (last4.isNotEmpty()) "$brand •••• $last4" else brand
            }
            CipherType.SECURE_NOTE -> notes.lineSequence().firstOrNull()?.take(52)?.ifBlank { "Nota cifrada" } ?: "Nota cifrada"
            CipherType.IDENTITY -> identity?.fullName?.ifBlank { identity.email.ifBlank { "Identidad" } } ?: "Identidad"
            CipherType.SSH_KEY -> sshKey?.keyFingerprint?.ifBlank {
                sshKey.publicKey.trim().split(Regex("\\s+")).firstOrNull()?.ifBlank { "Clave SSH" } ?: "Clave SSH"
            } ?: "Clave SSH"
            CipherType.WIFI -> {
                val ssid = wifi?.ssid?.ifBlank { "Red Wi-Fi" } ?: "Red Wi-Fi"
                val sec = wifi?.securityType?.takeIf { it.isNotBlank() }
                if (sec != null) "$ssid · $sec" else ssid
            }
            CipherType.API_KEY -> {
                val provider = apiCredential?.provider?.ifBlank { "API" } ?: "API"
                val env = apiCredential?.environment?.takeIf { it.isNotBlank() }
                if (env != null) "$provider · $env" else provider
            }
            CipherType.DATABASE -> {
                val engine = database?.engine?.ifBlank { "DB" } ?: "DB"
                val host = database?.host?.takeIf { it.isNotBlank() }
                val db = database?.databaseName?.takeIf { it.isNotBlank() }
                listOfNotNull(engine, host, db).joinToString(" · ")
            }
            CipherType.SOFTWARE_LICENSE -> {
                val reg = license?.registeredTo?.ifBlank { license.version.ifBlank { "Licencia" } } ?: "Licencia"
                val exp = license?.expiresOn?.takeIf { it.isNotBlank() }
                if (exp != null) "$reg · $exp" else reg
            }
            CipherType.CRYPTO_WALLET -> {
                val net = cryptoWallet?.network?.ifBlank { "Wallet" } ?: "Wallet"
                val addr = cryptoWallet?.walletAddress.orEmpty()
                if (addr.length > 10) "$net · ${addr.take(6)}…${addr.takeLast(4)}" else net
            }
            CipherType.DOCUMENT -> {
                val docType = document?.documentType?.ifBlank { "Documento" } ?: "Documento"
                val last4 = document?.documentNumber?.takeLast(4).orEmpty()
                if (last4.isNotEmpty()) "$docType · ••••$last4" else docType
            }
        }

    val primaryDomain: String?
        get() {
            val rawUri = when (type) {
                CipherType.LOGIN -> login?.uris?.firstOrNull { it.uri.isNotBlank() }?.uri
                else -> null
            } ?: return null
            return extractHost(rawUri)
        }
}

@Immutable
data class VaultFolder(
    val id: String,
    val name: String
)

@Immutable
data class ServerSession(
    val serverUrl: String,
    val email: String,
    val userId: String = "",
    val kdfType: Int = 0,
    val kdfIterations: Int = 600_000,
    val isDemoMode: Boolean = false,
    val lastSyncEpochMs: Long = 0L
)

@Immutable
sealed interface AuthState {
    data object Loading : AuthState
    data object Unauthenticated : AuthState
    data class Locked(val session: ServerSession) : AuthState
    data class Unlocked(val session: ServerSession) : AuthState
}

enum class HealthIssueType(val label: String, val description: String) {
    WEAK_PASSWORD("Contraseña débil", "Entropía insuficiente; fácil de vulnerar por fuerza bruta."),
    REUSED_PASSWORD("Contraseña reutilizada", "Usar la misma clave en varios sitios multiplica el riesgo."),
    MISSING_TOTP("Sin verificación 2FA", "Este acceso no tiene un código TOTP configurado."),
    INSECURE_HTTP("URL sin cifrado HTTPS", "La dirección utiliza HTTP en lugar de HTTPS.")
}

@Immutable
data class HealthIssue(
    val cipher: VaultCipher,
    val type: HealthIssueType
)

@Immutable
data class VaultHealthReport(
    val score: Int = 100,
    val totalLogins: Int = 0,
    val weakCount: Int = 0,
    val reusedCount: Int = 0,
    val missingTotpCount: Int = 0,
    val insecureUrlCount: Int = 0,
    val issues: List<HealthIssue> = emptyList()
)

fun extractHost(rawUri: String): String? {
    val trimmed = rawUri.trim()
    if (trimmed.isEmpty()) return null
    val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
    return runCatching {
        val host = java.net.URI(candidate).host
        host?.removePrefix("www.")?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

enum class ActivityLogFilter(val label: String) {
    ALL("Todo"),
    CREDENTIALS("Credenciales"),
    AUTH("Accesos"),
    SYNC("Sincronización")
}

@Immutable
data class ActivityLogEntry(
    val id: String,
    val category: String,
    val action: String,
    val title: String,
    val detail: String,
    val cipherId: String? = null,
    val cipherName: String? = null,
    val isSuccess: Boolean = true,
    val isOfflineQueued: Boolean = false,
    val timestampMs: Long
)
