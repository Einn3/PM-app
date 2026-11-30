package com.example.data.repository

import com.example.data.model.ApiCredentialData
import com.example.data.model.CardData
import com.example.data.model.CipherType
import com.example.data.model.CipherUri
import com.example.data.model.CryptoWalletData
import com.example.data.model.CustomField
import com.example.data.model.DatabaseData
import com.example.data.model.DocumentData
import com.example.data.model.IdentityData
import com.example.data.model.LicenseData
import com.example.data.model.LoginData
import com.example.data.model.SshKeyData
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFolder
import com.example.data.model.WifiData
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ParsedVaultBackup(
    val folders: List<VaultFolder>,
    val items: List<VaultCipher>
)

data class VaultImportSummary(
    val importedItems: Int,
    val createdFolders: Int
)

object VaultBackupManager {

    fun exportToJson(
        ciphers: List<VaultCipher>,
        folders: List<VaultFolder>
    ): String {
        val active = ciphers.filter { !it.isDeleted }
        val root = JSONObject()
        root.put("encrypted", false)

        val folderArray = JSONArray()
        folders.forEach { folder ->
            folderArray.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                }
            )
        }
        root.put("folders", folderArray)

        val itemsArray = JSONArray()
        active.forEach { cipher ->
            val obj = JSONObject()
            val wireType = if (cipher.type.isExtendedNoteType) CipherType.SECURE_NOTE.code else cipher.type.code
            obj.put("id", cipher.id)
            obj.put("type", wireType)
            if (!cipher.folderId.isNullOrBlank()) obj.put("folderId", cipher.folderId)
            obj.put("name", cipher.name)
            if (cipher.notes.isNotBlank()) obj.put("notes", cipher.notes)
            obj.put("favorite", cipher.favorite)
            obj.put("reprompt", cipher.reprompt)

            when (cipher.type) {
                CipherType.LOGIN -> cipher.login?.let { l ->
                    obj.put(
                        "login",
                        JSONObject().apply {
                            put("username", l.username)
                            put("password", l.password)
                            if (l.totp.isNotBlank()) put("totp", l.totp)
                            val uriArr = JSONArray()
                            l.uris.filter { it.uri.isNotBlank() }.forEach { u ->
                                uriArr.put(JSONObject().apply { put("uri", u.uri) })
                            }
                            put("uris", uriArr)
                        }
                    )
                }
                CipherType.CARD -> cipher.card?.let { c ->
                    obj.put(
                        "card",
                        JSONObject().apply {
                            put("cardholderName", c.cardholderName)
                            put("brand", c.brand)
                            put("number", c.number)
                            put("expMonth", c.expMonth)
                            put("expYear", c.expYear)
                            put("code", c.code)
                        }
                    )
                }
                CipherType.IDENTITY -> cipher.identity?.let { i ->
                    obj.put(
                        "identity",
                        JSONObject().apply {
                            put("title", i.title)
                            put("firstName", i.firstName)
                            put("middleName", i.middleName)
                            put("lastName", i.lastName)
                            put("username", i.username)
                            put("company", i.company)
                            put("email", i.email)
                            put("phone", i.phone)
                            put("address1", i.address1)
                            put("city", i.city)
                            put("postalCode", i.postalCode)
                            put("country", i.country)
                        }
                    )
                }
                CipherType.SSH_KEY -> cipher.sshKey?.let { s ->
                    obj.put(
                        "sshKey",
                        JSONObject().apply {
                            put("privateKey", s.privateKey)
                            put("publicKey", s.publicKey)
                            put("keyFingerprint", s.keyFingerprint)
                        }
                    )
                }
                CipherType.SECURE_NOTE -> obj.put("secureNote", JSONObject().put("type", 0))
                else -> obj.put("secureNote", JSONObject().put("type", 0))
            }

            val allFields = extendedFieldsFor(cipher) + cipher.fields
            if (allFields.isNotEmpty()) {
                val fieldsArr = JSONArray()
                allFields.forEach { f ->
                    fieldsArr.put(
                        JSONObject().apply {
                            put("name", f.name)
                            put("value", f.value)
                            put("type", f.type)
                        }
                    )
                }
                obj.put("fields", fieldsArr)
            }
            itemsArray.put(obj)
        }
        root.put("items", itemsArray)
        return root.toString(2)
    }

    fun exportToCsv(
        ciphers: List<VaultCipher>,
        folders: List<VaultFolder>
    ): String {
        val folderNames = folders.associate { it.id to it.name }
        val active = ciphers.filter { !it.isDeleted }
        val sb = StringBuilder()
        sb.appendLine("folder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp")

        active.forEach { cipher ->
            val folderName = cipher.folderId?.let { folderNames[it] }.orEmpty()
            val favoriteFlag = if (cipher.favorite) "1" else ""
            val csvType = if (cipher.type == CipherType.LOGIN) "login" else "note"
            val combinedFields = (extendedFieldsFor(cipher) + extraCsvSummaryFields(cipher) + cipher.fields)
                .filter { it.name.isNotBlank() || it.value.isNotBlank() }
                .joinToString("\n") { "${it.name}: ${it.value}" }

            val uris = cipher.login?.uris?.joinToString(",") { it.uri }.orEmpty()
            val username = cipher.login?.username.orEmpty()
            val password = cipher.login?.password.orEmpty()
            val totp = cipher.login?.totp.orEmpty()

            val row = listOf(
                folderName,
                favoriteFlag,
                csvType,
                cipher.name,
                cipher.notes,
                combinedFields,
                cipher.reprompt.toString(),
                uris,
                username,
                password,
                totp
            ).joinToString(",") { csvEscape(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun parseBackup(rawText: String): Result<ParsedVaultBackup> = runCatching {
        val trimmed = rawText.trim().removePrefix("\uFEFF")
        require(trimmed.isNotEmpty()) { "El archivo está vacío." }
        if (trimmed.startsWith("{")) {
            parseJsonBackup(trimmed)
        } else {
            parseCsvBackup(trimmed)
        }
    }

    private fun parseJsonBackup(jsonText: String): ParsedVaultBackup {
        val root = JSONObject(jsonText)
        if (root.optBoolean("encrypted", false)) {
            throw IllegalArgumentException("Las exportaciones cifradas requieren primero descifrarse a JSON plano.")
        }

        val folders = mutableListOf<VaultFolder>()
        val foldersArr = root.optJSONArray("folders") ?: JSONArray()
        for (i in 0 until foldersArr.length()) {
            val f = foldersArr.optJSONObject(i) ?: continue
            val name = f.optString("name").trim()
            if (name.isNotEmpty()) {
                folders += VaultFolder(
                    id = f.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = name
                )
            }
        }

        val items = mutableListOf<VaultCipher>()
        val itemsArr = root.optJSONArray("items") ?: JSONArray()
        for (i in 0 until itemsArr.length()) {
            val obj = itemsArr.optJSONObject(i) ?: continue
            val rawType = CipherType.fromCode(obj.optInt("type", CipherType.LOGIN.code))

            val parsedFields = mutableListOf<CustomField>()
            val fieldsArr = obj.optJSONArray("fields") ?: JSONArray()
            for (j in 0 until fieldsArr.length()) {
                val f = fieldsArr.optJSONObject(j) ?: continue
                parsedFields += CustomField(
                    name = f.optString("name"),
                    value = f.optString("value"),
                    type = f.optInt("type", 0)
                )
            }

            val metaMap = parsedFields.filter { it.name.startsWith("_nw_") }.associate { it.name to it.value }
            val resolvedType = if (rawType == CipherType.SECURE_NOTE) {
                CipherType.fromNameOrNull(metaMap["_nw_type"])?.takeIf { it.isExtendedNoteType } ?: rawType
            } else {
                rawType
            }
            val userFields = parsedFields.filterNot { it.name.startsWith("_nw_") }

            val loginObj = obj.optJSONObject("login")
            val login = if (resolvedType == CipherType.LOGIN && loginObj != null) {
                val urisArr = loginObj.optJSONArray("uris") ?: JSONArray()
                val uris = (0 until urisArr.length()).mapNotNull { idx ->
                    val u = urisArr.optJSONObject(idx)?.optString("uri").orEmpty().trim()
                    if (u.isEmpty()) null else CipherUri(u)
                }
                LoginData(
                    username = loginObj.optString("username"),
                    password = loginObj.optString("password"),
                    totp = loginObj.optString("totp"),
                    uris = uris
                )
            } else null

            val cardObj = obj.optJSONObject("card")
            val card = if (resolvedType == CipherType.CARD && cardObj != null) {
                CardData(
                    cardholderName = cardObj.optString("cardholderName"),
                    brand = cardObj.optString("brand"),
                    number = cardObj.optString("number"),
                    expMonth = cardObj.optString("expMonth"),
                    expYear = cardObj.optString("expYear"),
                    code = cardObj.optString("code")
                )
            } else null

            val idObj = obj.optJSONObject("identity")
            val identity = if (resolvedType == CipherType.IDENTITY && idObj != null) {
                IdentityData(
                    title = idObj.optString("title"),
                    firstName = idObj.optString("firstName"),
                    middleName = idObj.optString("middleName"),
                    lastName = idObj.optString("lastName"),
                    username = idObj.optString("username"),
                    company = idObj.optString("company"),
                    email = idObj.optString("email"),
                    phone = idObj.optString("phone"),
                    address1 = idObj.optString("address1"),
                    city = idObj.optString("city"),
                    postalCode = idObj.optString("postalCode"),
                    country = idObj.optString("country")
                )
            } else null

            val sshObj = obj.optJSONObject("sshKey")
            val sshKey = if (resolvedType == CipherType.SSH_KEY && sshObj != null) {
                SshKeyData(
                    privateKey = sshObj.optString("privateKey"),
                    publicKey = sshObj.optString("publicKey"),
                    keyFingerprint = sshObj.optString("keyFingerprint")
                )
            } else null

            items += reconstructExtendedCipher(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                resolvedType = resolvedType,
                folderId = obj.optString("folderId").takeIf { it.isNotBlank() && it != "null" },
                name = obj.optString("name").ifBlank { "Sin título" },
                notes = obj.optString("notes"),
                favorite = obj.optBoolean("favorite", false),
                reprompt = obj.optInt("reprompt", 0),
                login = login,
                card = card,
                identity = identity,
                sshKey = sshKey,
                metaMap = metaMap,
                userFields = userFields
            )
        }
        return ParsedVaultBackup(folders = folders, items = items)
    }

    private fun parseCsvBackup(csvText: String): ParsedVaultBackup {
        val rows = parseCsvRows(csvText)
        require(rows.size >= 2) { "El archivo CSV no contiene registros." }

        val headers = rows.first().map { it.trim().lowercase() }
        fun col(row: List<String>, name: String): String {
            val idx = headers.indexOf(name)
            return if (idx in row.indices) row[idx] else ""
        }

        val folderMap = linkedMapOf<String, VaultFolder>()
        val items = mutableListOf<VaultCipher>()

        for (r in 1 until rows.size) {
            val row = rows[r]
            if (row.all { it.isBlank() }) continue

            val folderName = col(row, "folder").trim()
            val folderId = if (folderName.isNotEmpty()) {
                folderMap.getOrPut(folderName.lowercase()) {
                    VaultFolder(id = "import-folder-${UUID.randomUUID()}", name = folderName)
                }.id
            } else null

            val favRaw = col(row, "favorite").trim().lowercase()
            val favorite = favRaw == "1" || favRaw == "true" || favRaw == "yes"
            val typeStr = col(row, "type").trim().lowercase()
            val name = col(row, "name").ifBlank { "Elemento importado" }
            val notes = col(row, "notes")
            val rawFields = col(row, "fields")

            val parsedFields = rawFields.lines().mapNotNull { line ->
                val colon = line.indexOf(':')
                if (colon <= 0) null
                else CustomField(
                    name = line.substring(0, colon).trim(),
                    value = line.substring(colon + 1).trim(),
                    type = 0
                )
            }
            val metaMap = parsedFields.filter { it.name.startsWith("_nw_") }.associate { it.name to it.value }
            val userFields = parsedFields.filterNot { it.name.startsWith("_nw_") }

            val resolvedType = when {
                typeStr == "note" -> CipherType.fromNameOrNull(metaMap["_nw_type"])?.takeIf { it.isExtendedNoteType }
                    ?: CipherType.SECURE_NOTE
                typeStr == "card" -> CipherType.CARD
                typeStr == "identity" -> CipherType.IDENTITY
                else -> CipherType.LOGIN
            }

            val login = if (resolvedType == CipherType.LOGIN) {
                val uris = col(row, "login_uri")
                    .split(",", "\n")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { CipherUri(it) }
                LoginData(
                    username = col(row, "login_username").ifBlank { col(row, "username") },
                    password = col(row, "login_password").ifBlank { col(row, "password") },
                    totp = col(row, "login_totp"),
                    uris = uris
                )
            } else null

            items += reconstructExtendedCipher(
                id = UUID.randomUUID().toString(),
                resolvedType = resolvedType,
                folderId = folderId,
                name = name,
                notes = notes,
                favorite = favorite,
                reprompt = col(row, "reprompt").toIntOrNull() ?: 0,
                login = login,
                card = null,
                identity = null,
                sshKey = null,
                metaMap = metaMap,
                userFields = userFields
            )
        }
        return ParsedVaultBackup(folders = folderMap.values.toList(), items = items)
    }

    private fun reconstructExtendedCipher(
        id: String,
        resolvedType: CipherType,
        folderId: String?,
        name: String,
        notes: String,
        favorite: Boolean,
        reprompt: Int,
        login: LoginData?,
        card: CardData?,
        identity: IdentityData?,
        sshKey: SshKeyData?,
        metaMap: Map<String, String>,
        userFields: List<CustomField>
    ): VaultCipher = VaultCipher(
        id = id,
        type = resolvedType,
        folderId = folderId,
        name = name,
        notes = notes,
        favorite = favorite,
        reprompt = reprompt,
        login = login,
        card = card,
        identity = identity,
        sshKey = sshKey,
        wifi = if (resolvedType == CipherType.WIFI) {
            WifiData(
                ssid = metaMap["_nw_wifi_ssid"].orEmpty(),
                password = metaMap["_nw_wifi_password"].orEmpty(),
                securityType = metaMap["_nw_wifi_security"].orEmpty().ifBlank { "WPA2/WPA3" },
                hidden = metaMap["_nw_wifi_hidden"] == "true"
            )
        } else null,
        apiCredential = if (resolvedType == CipherType.API_KEY) {
            ApiCredentialData(
                provider = metaMap["_nw_api_provider"].orEmpty(),
                apiKey = metaMap["_nw_api_key"].orEmpty(),
                apiSecret = metaMap["_nw_api_secret"].orEmpty(),
                endpoint = metaMap["_nw_api_endpoint"].orEmpty(),
                environment = metaMap["_nw_api_env"].orEmpty().ifBlank { "Producción" }
            )
        } else null,
        database = if (resolvedType == CipherType.DATABASE) {
            DatabaseData(
                engine = metaMap["_nw_db_engine"].orEmpty().ifBlank { "PostgreSQL" },
                host = metaMap["_nw_db_host"].orEmpty(),
                port = metaMap["_nw_db_port"].orEmpty(),
                databaseName = metaMap["_nw_db_name"].orEmpty(),
                username = metaMap["_nw_db_user"].orEmpty(),
                password = metaMap["_nw_db_password"].orEmpty()
            )
        } else null,
        license = if (resolvedType == CipherType.SOFTWARE_LICENSE) {
            LicenseData(
                licenseKey = metaMap["_nw_lic_key"].orEmpty(),
                registeredTo = metaMap["_nw_lic_to"].orEmpty(),
                version = metaMap["_nw_lic_version"].orEmpty(),
                expiresOn = metaMap["_nw_lic_expires"].orEmpty(),
                website = metaMap["_nw_lic_url"].orEmpty()
            )
        } else null,
        cryptoWallet = if (resolvedType == CipherType.CRYPTO_WALLET) {
            CryptoWalletData(
                network = metaMap["_nw_crypto_net"].orEmpty(),
                seedPhrase = metaMap["_nw_crypto_seed"].orEmpty(),
                walletAddress = metaMap["_nw_crypto_addr"].orEmpty(),
                privateKeyOrPin = metaMap["_nw_crypto_priv"].orEmpty()
            )
        } else null,
        document = if (resolvedType == CipherType.DOCUMENT) {
            DocumentData(
                documentType = metaMap["_nw_doc_type"].orEmpty().ifBlank { "Pasaporte" },
                documentNumber = metaMap["_nw_doc_num"].orEmpty(),
                issuingCountry = metaMap["_nw_doc_country"].orEmpty(),
                issueDate = metaMap["_nw_doc_issue"].orEmpty(),
                expiryDate = metaMap["_nw_doc_expiry"].orEmpty()
            )
        } else null,
        fields = userFields
    )

    private fun extendedFieldsFor(cipher: VaultCipher): List<CustomField> {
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

    private fun extraCsvSummaryFields(cipher: VaultCipher): List<CustomField> = when (cipher.type) {
        CipherType.SSH_KEY -> cipher.sshKey?.let {
            listOf(
                CustomField("SSH Public Key", it.publicKey, 0),
                CustomField("SSH Fingerprint", it.keyFingerprint, 0)
            )
        }.orEmpty()
        CipherType.CARD -> cipher.card?.let {
            listOf(
                CustomField("Cardholder", it.cardholderName, 0),
                CustomField("Number", it.number, 1),
                CustomField("Expiry", "${it.expMonth}/${it.expYear}", 0)
            )
        }.orEmpty()
        else -> emptyList()
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun parseCsvRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentCell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        currentCell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    currentCell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow += currentCell.toString()
                        currentCell.clear()
                    }
                    '\r' -> {
                        if (i + 1 < input.length && input[i + 1] == '\n') i++
                        currentRow += currentCell.toString()
                        currentCell.clear()
                        rows += currentRow.toList()
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow += currentCell.toString()
                        currentCell.clear()
                        rows += currentRow.toList()
                        currentRow.clear()
                    }
                    else -> currentCell.append(ch)
                }
            }
            i++
        }
        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += currentCell.toString()
            rows += currentRow.toList()
        }
        return rows
    }
}
