package com.example.data.repository

import com.example.crypto.BitwardenCrypto
import com.example.crypto.PasswordGenerator
import com.example.crypto.SymmetricKeys
import com.example.data.model.ApiCredentialData
import com.example.data.model.CardData
import com.example.data.model.CipherType
import com.example.data.model.CipherUri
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
import com.example.data.model.SshKeyData
import com.example.data.model.VaultAttachment
import com.example.data.model.VaultCipher
import com.example.data.model.VaultHealthReport
import com.example.data.model.WifiData
import com.example.network.CipherAttachmentDto
import com.example.network.CipherCardDto
import com.example.network.CipherCreateRequest
import com.example.network.CipherDto
import com.example.network.CipherFieldDto
import com.example.network.CipherIdentityDto
import com.example.network.CipherLoginDto
import com.example.network.CipherNoteDto
import com.example.network.CipherSshKeyDto
import com.example.network.CipherUriDto
import com.example.network.Fido2CredentialDto
import com.example.network.NodeWardenClientFactory
import java.util.Locale

internal object VaultCryptoMapper {

    fun decryptCipherDto(dto: CipherDto, vaultKeys: SymmetricKeys): VaultCipher {
        val keys = BitwardenCrypto.resolveCipherKeys(dto.key, vaultKeys)
        try {

            val login = dto.login?.let { l ->
                LoginData(
                    username = BitwardenCrypto.decryptString(l.username, keys),
                    password = BitwardenCrypto.decryptString(l.password, keys),
                    totp = BitwardenCrypto.decryptString(l.totp, keys),
                    uris = l.uris.orEmpty().mapNotNull { u ->
                        val decrypted = BitwardenCrypto.decryptString(u.uri, keys)
                        if (decrypted.isBlank()) null else CipherUri(decrypted, u.match)
                    },
                    // Las passkeys se descifran como el resto de campos: en
                    // memoria van en claro y al guardar se vuelven a cifrar.
                    // creationDate NO se descifra: el worker la guarda en claro (ISO).
                    passkeys = l.fido2Credentials.orEmpty().map { decryptFido2Credential(it, keys) }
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
                    country = BitwardenCrypto.decryptString(i.country, keys),
                    address2 = BitwardenCrypto.decryptString(i.address2, keys),
                    address3 = BitwardenCrypto.decryptString(i.address3, keys),
                    state = BitwardenCrypto.decryptString(i.state, keys),
                    ssn = BitwardenCrypto.decryptString(i.ssn, keys),
                    passportNumber = BitwardenCrypto.decryptString(i.passportNumber, keys),
                    licenseNumber = BitwardenCrypto.decryptString(i.licenseNumber, keys)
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
            // Wire types 6-8 are native Bitwarden types (bank account, driver's license, passport).
            // They collide with this app's extended type codes, so never read them as Wi-Fi/API/DB.
            val rawType = if (dto.type in 6..8 && metaMap["_nw_type"].isNullOrBlank()) {
                CipherType.SECURE_NOTE
            } else {
                CipherType.fromCode(dto.type)
            }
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

            val attachments = dto.attachments.orEmpty().map { att ->
                val attKeys = BitwardenCrypto.resolveAttachmentKeys(att.key, keys)
                val decRaw = BitwardenCrypto.decryptString(att.fileName, keys)
                    .ifBlank { BitwardenCrypto.decryptString(att.fileName, attKeys) }
                if (attKeys !== keys && attKeys !== vaultKeys) attKeys.wipe()
                val safeName = NodeWardenClientFactory.sanitizeAttachmentFileName(decRaw)
                val bytes = att.size?.toLongOrNull() ?: 0L
                val sizeLabel = att.sizeName?.takeIf { it.isNotBlank() } ?: formatByteSize(bytes)
                VaultAttachment(
                    id = att.id,
                    fileName = safeName,
                    sizeBytes = bytes,
                    sizeName = sizeLabel,
                    url = att.url,
                    keyBase64 = att.key
                )
            }

            val decryptedName = BitwardenCrypto.decryptString(dto.name, keys)
                .ifBlank { BitwardenCrypto.decryptString(dto.name, vaultKeys) }
                .ifBlank { "Sin título" }
            val decryptedNotes = BitwardenCrypto.decryptString(dto.notes, keys)

            return VaultCipher(
                id = dto.id,
                type = resolvedType,
                folderId = dto.folderId,
                name = decryptedName,
                notes = decryptedNotes,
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
                attachments = attachments,
                cipherKeyBase64 = dto.key,
                passwordHistory = dto.passwordHistory.orEmpty()
            )
        } finally {
            if (keys !== vaultKeys) keys.wipe()
        }
    }

    fun encryptCipherToRequest(cipher: VaultCipher, vaultKeys: SymmetricKeys): CipherCreateRequest {
        val keys = BitwardenCrypto.resolveCipherKeys(cipher.cipherKeyBase64, vaultKeys)
        try {
            val wireTypeCode = if (cipher.type.isExtendedNoteType) CipherType.SECURE_NOTE.code else cipher.type.code
            val combinedFields = buildExtendedMetadataFields(cipher) +
                cipher.fields.filter { !it.name.startsWith("_nw_") && (it.name.isNotBlank() || it.value.isNotBlank()) }

            return CipherCreateRequest(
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
                        },
                        fido2Credentials = l.passkeys.takeIf { it.isNotEmpty() }?.map { encryptFido2Credential(it, keys) }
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
                        country = BitwardenCrypto.encryptStringOrNull(i.country, keys),
                        address2 = BitwardenCrypto.encryptStringOrNull(i.address2, keys),
                        address3 = BitwardenCrypto.encryptStringOrNull(i.address3, keys),
                        state = BitwardenCrypto.encryptStringOrNull(i.state, keys),
                        ssn = BitwardenCrypto.encryptStringOrNull(i.ssn, keys),
                        passportNumber = BitwardenCrypto.encryptStringOrNull(i.passportNumber, keys),
                        licenseNumber = BitwardenCrypto.encryptStringOrNull(i.licenseNumber, keys)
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
                }.takeIf { it.isNotEmpty() },
                passwordHistory = cipher.passwordHistory.takeIf { it.isNotEmpty() }
            )
        } finally {
            if (keys !== vaultKeys) keys.wipe()
        }
    }

    fun encryptCipherToDto(cipher: VaultCipher, keys: SymmetricKeys): CipherDto {
        val req = encryptCipherToRequest(cipher, keys)
        val cipherKeys = BitwardenCrypto.resolveCipherKeys(cipher.cipherKeyBase64, keys)
        val attachmentDtos = try {
            cipher.attachments.map { att ->
                CipherAttachmentDto(
                    id = att.id,
                    url = att.url,
                    fileName = BitwardenCrypto.encryptString(att.fileName, cipherKeys),
                    key = att.keyBase64,
                    size = att.sizeBytes.toString(),
                    sizeName = att.sizeName.ifBlank { formatByteSize(att.sizeBytes) }
                )
            }.takeIf { it.isNotEmpty() }
        } finally {
            if (cipherKeys !== keys) cipherKeys.wipe()
        }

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
            fields = req.fields,
            attachments = attachmentDtos,
            passwordHistory = req.passwordHistory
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

    // decryptString devuelve "" para null o en blanco; en las passkeys los
    // campos son nullables y hay que preservar el null (si no, un round-trip
    // convierte null en "" y la passkey ya no es igual a la original).
    private fun decryptStringOrNull(cipherString: String?, keys: SymmetricKeys): String? =
        if (cipherString.isNullOrBlank()) null
        else BitwardenCrypto.decryptString(cipherString, keys).ifBlank { null }

    private fun decryptFido2Credential(
        dto: Fido2CredentialDto,
        keys: SymmetricKeys
    ) = Fido2CredentialDto(
        credentialId = decryptStringOrNull(dto.credentialId, keys),
        keyType = decryptStringOrNull(dto.keyType, keys),
        keyAlgorithm = decryptStringOrNull(dto.keyAlgorithm, keys),
        keyCurve = decryptStringOrNull(dto.keyCurve, keys),
        keyValue = decryptStringOrNull(dto.keyValue, keys),
        rpId = decryptStringOrNull(dto.rpId, keys),
        rpName = decryptStringOrNull(dto.rpName, keys),
        counter = decryptStringOrNull(dto.counter, keys),
        userHandle = decryptStringOrNull(dto.userHandle, keys),
        userName = decryptStringOrNull(dto.userName, keys),
        userDisplayName = decryptStringOrNull(dto.userDisplayName, keys),
        discoverable = decryptStringOrNull(dto.discoverable, keys),
        creationDate = dto.creationDate
    )

    private fun encryptFido2Credential(
        dto: Fido2CredentialDto,
        keys: SymmetricKeys
    ) = Fido2CredentialDto(
        credentialId = BitwardenCrypto.encryptStringOrNull(dto.credentialId, keys),
        keyType = BitwardenCrypto.encryptStringOrNull(dto.keyType, keys),
        keyAlgorithm = BitwardenCrypto.encryptStringOrNull(dto.keyAlgorithm, keys),
        keyCurve = BitwardenCrypto.encryptStringOrNull(dto.keyCurve, keys),
        keyValue = BitwardenCrypto.encryptStringOrNull(dto.keyValue, keys),
        rpId = BitwardenCrypto.encryptStringOrNull(dto.rpId, keys),
        rpName = BitwardenCrypto.encryptStringOrNull(dto.rpName, keys),
        counter = BitwardenCrypto.encryptStringOrNull(dto.counter, keys),
        userHandle = BitwardenCrypto.encryptStringOrNull(dto.userHandle, keys),
        userName = BitwardenCrypto.encryptStringOrNull(dto.userName, keys),
        userDisplayName = BitwardenCrypto.encryptStringOrNull(dto.userDisplayName, keys),
        discoverable = BitwardenCrypto.encryptStringOrNull(dto.discoverable, keys),
        creationDate = dto.creationDate
    )

    fun computeHealthReport(items: List<VaultCipher>): VaultHealthReport {
        val activeItems = items.filter { !it.isDeleted }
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

    fun formatByteSize(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
