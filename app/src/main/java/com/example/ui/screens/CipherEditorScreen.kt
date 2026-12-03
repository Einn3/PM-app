package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.crypto.PasswordGenerator
import com.example.crypto.QrCodeHelper
import com.example.crypto.ScannedQrPayload
import com.example.crypto.SshKeyAlgorithm
import com.example.crypto.SshKeyGenerator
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
import com.example.data.model.PendingAttachment
import com.example.data.model.SshKeyData
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFolder
import com.example.data.model.WifiData
import com.example.ui.components.EditorAttachmentsSection
import com.example.ui.components.PasswordStrengthMeter
import com.example.ui.components.QrScannerDialog
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.rememberHapticController

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CipherEditorScreen(
    existing: VaultCipher?,
    folders: List<VaultFolder>,
    onCancel: () -> Unit,
    onSave: (VaultCipher, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    prefill: VaultCipher? = null,
    onSaveWithAttachments: ((VaultCipher, Boolean, List<PendingAttachment>) -> Unit)? = null,
    onDeleteExistingAttachment: ((String) -> Unit)? = null,
    onAttachmentFeedback: (String) -> Unit = {}
) {
    val isNew = existing == null
    val seed = existing ?: prefill
    var type by remember { mutableStateOf(seed?.type ?: CipherType.LOGIN) }
    var name by remember { mutableStateOf(seed?.name.orEmpty()) }
    var folderId by remember { mutableStateOf(seed?.folderId) }
    var favorite by remember { mutableStateOf(seed?.favorite ?: false) }
    var notes by remember { mutableStateOf(seed?.notes.orEmpty()) }

    var username by remember { mutableStateOf(seed?.login?.username.orEmpty()) }
    var password by remember { mutableStateOf(seed?.login?.password.orEmpty()) }
    var totp by remember { mutableStateOf(seed?.login?.totp.orEmpty()) }
    var showPassword by remember { mutableStateOf(false) }
    val uris = remember {
        mutableStateListOf<String>().apply {
            val initial = seed?.login?.uris?.map { it.uri }.orEmpty()
            if (initial.isEmpty()) add("") else addAll(initial)
        }
    }

    var cardholder by remember { mutableStateOf(seed?.card?.cardholderName.orEmpty()) }
    var cardBrand by remember { mutableStateOf(seed?.card?.brand.orEmpty()) }
    var cardNumber by remember { mutableStateOf(seed?.card?.number.orEmpty()) }
    var expMonth by remember { mutableStateOf(seed?.card?.expMonth.orEmpty()) }
    var expYear by remember { mutableStateOf(seed?.card?.expYear.orEmpty()) }
    var cardCvv by remember { mutableStateOf(seed?.card?.code.orEmpty()) }

    var idFirstName by remember { mutableStateOf(seed?.identity?.firstName.orEmpty()) }
    var idLastName by remember { mutableStateOf(seed?.identity?.lastName.orEmpty()) }
    var idEmail by remember { mutableStateOf(seed?.identity?.email.orEmpty()) }
    var idPhone by remember { mutableStateOf(seed?.identity?.phone.orEmpty()) }
    var idCompany by remember { mutableStateOf(seed?.identity?.company.orEmpty()) }
    var idAddress by remember { mutableStateOf(seed?.identity?.address1.orEmpty()) }
    var idCity by remember { mutableStateOf(seed?.identity?.city.orEmpty()) }

    // SSH Key state
    var sshPublicKey by remember { mutableStateOf(seed?.sshKey?.publicKey.orEmpty()) }
    var sshPrivateKey by remember { mutableStateOf(seed?.sshKey?.privateKey.orEmpty()) }
    var sshFingerprint by remember { mutableStateOf(seed?.sshKey?.keyFingerprint.orEmpty()) }
    var showSshPrivate by remember { mutableStateOf(false) }
    var sshAlgorithm by remember { mutableStateOf(SshKeyAlgorithm.ECDSA_P256) }

    // Wi-Fi state
    var wifiSsid by remember { mutableStateOf(seed?.wifi?.ssid.orEmpty()) }
    var wifiPassword by remember { mutableStateOf(seed?.wifi?.password.orEmpty()) }
    var wifiSecurity by remember { mutableStateOf(seed?.wifi?.securityType?.ifBlank { "WPA2/WPA3" } ?: "WPA2/WPA3") }
    var wifiHidden by remember { mutableStateOf(seed?.wifi?.hidden ?: false) }
    var showWifiPassword by remember { mutableStateOf(false) }

    // API Key state
    var apiProvider by remember { mutableStateOf(seed?.apiCredential?.provider.orEmpty()) }
    var apiKey by remember { mutableStateOf(seed?.apiCredential?.apiKey.orEmpty()) }
    var apiSecret by remember { mutableStateOf(seed?.apiCredential?.apiSecret.orEmpty()) }
    var apiEndpoint by remember { mutableStateOf(seed?.apiCredential?.endpoint.orEmpty()) }
    var apiEnv by remember { mutableStateOf(seed?.apiCredential?.environment?.ifBlank { "Producción" } ?: "Producción") }
    var showApiKey by remember { mutableStateOf(false) }

    // Database state
    var dbEngine by remember { mutableStateOf(seed?.database?.engine?.ifBlank { "PostgreSQL" } ?: "PostgreSQL") }
    var dbHost by remember { mutableStateOf(seed?.database?.host.orEmpty()) }
    var dbPort by remember { mutableStateOf(seed?.database?.port.orEmpty()) }
    var dbName by remember { mutableStateOf(seed?.database?.databaseName.orEmpty()) }
    var dbUser by remember { mutableStateOf(seed?.database?.username.orEmpty()) }
    var dbPassword by remember { mutableStateOf(seed?.database?.password.orEmpty()) }
    var showDbPassword by remember { mutableStateOf(false) }

    // Software License state
    var licKey by remember { mutableStateOf(seed?.license?.licenseKey.orEmpty()) }
    var licRegisteredTo by remember { mutableStateOf(seed?.license?.registeredTo.orEmpty()) }
    var licVersion by remember { mutableStateOf(seed?.license?.version.orEmpty()) }
    var licExpires by remember { mutableStateOf(seed?.license?.expiresOn.orEmpty()) }
    var licWebsite by remember { mutableStateOf(seed?.license?.website.orEmpty()) }

    // Crypto Wallet state
    var cryptoNetwork by remember { mutableStateOf(seed?.cryptoWallet?.network.orEmpty()) }
    var cryptoAddress by remember { mutableStateOf(seed?.cryptoWallet?.walletAddress.orEmpty()) }
    var cryptoSeed by remember { mutableStateOf(seed?.cryptoWallet?.seedPhrase.orEmpty()) }
    var cryptoPrivOrPin by remember { mutableStateOf(seed?.cryptoWallet?.privateKeyOrPin.orEmpty()) }
    var showCryptoSecrets by remember { mutableStateOf(false) }

    // Document state
    var docType by remember { mutableStateOf(seed?.document?.documentType?.ifBlank { "Pasaporte" } ?: "Pasaporte") }
    var docNumber by remember { mutableStateOf(seed?.document?.documentNumber.orEmpty()) }
    var docCountry by remember { mutableStateOf(seed?.document?.issuingCountry.orEmpty()) }
    var docIssue by remember { mutableStateOf(seed?.document?.issueDate.orEmpty()) }
    var docExpiry by remember { mutableStateOf(seed?.document?.expiryDate.orEmpty()) }

    val customFields = remember {
        mutableStateListOf<CustomField>().apply {
            addAll(seed?.fields.orEmpty())
        }
    }
    val pendingAttachments = remember { mutableStateListOf<PendingAttachment>() }

    var folderDropdownExpanded by remember { mutableStateOf(false) }
    var qrScanTarget by remember { mutableStateOf<String?>(null) }
    val scrollState = rememberScrollState()
    val haptics = rememberHapticController()

    if (qrScanTarget != null) {
        val target = qrScanTarget!!
        QrScannerDialog(
            title = if (target == "WIFI") "Escanear QR de Wi-Fi" else "Escanear QR 2FA",
            hint = if (target == "WIFI") {
                "Escanea el QR de tu router o teléfono para rellenar la red automáticamente."
            } else {
                "Escanea el QR otpauth:// de tu servicio para añadir el código temporal."
            },
            onScanned = { raw ->
                when (val parsed = QrCodeHelper.parseScannedQr(raw)) {
                    is ScannedQrPayload.Wifi -> {
                        wifiSsid = parsed.ssid
                        wifiPassword = parsed.password
                        wifiSecurity = parsed.securityType
                        wifiHidden = parsed.hidden
                        if (name.isBlank()) name = parsed.ssid
                    }
                    is ScannedQrPayload.Totp -> {
                        totp = parsed.secret
                        if (name.isBlank()) {
                            name = parsed.issuer.ifBlank { parsed.label }
                        }
                    }
                    is ScannedQrPayload.RawText -> {
                        if (target == "TOTP") totp = parsed.text
                        else if (wifiSsid.isBlank()) wifiSsid = parsed.text
                    }
                }
                qrScanTarget = null
            },
            onDismiss = { qrScanTarget = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        haptics.tap()
                        onCancel()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("editor_cancel_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cancelar")
                }
                Text(
                    text = if (isNew) "Nuevo elemento" else "Editar datos",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Button(
                onClick = {
                    haptics.confirm()
                    val resolvedFingerprint = if (type == CipherType.SSH_KEY) {
                        sshFingerprint.trim().ifBlank { SshKeyGenerator.computeFingerprint(sshPublicKey) }
                    } else ""
                    val result = VaultCipher(
                        id = existing?.id.orEmpty(),
                        type = type,
                        folderId = folderId,
                        name = name.trim().ifBlank { "Sin título" },
                        notes = notes,
                        favorite = favorite,
                        reprompt = existing?.reprompt ?: 0,
                        deletedDate = existing?.deletedDate,
                        revisionDate = existing?.revisionDate.orEmpty(),
                        creationDate = existing?.creationDate.orEmpty(),
                        cipherKeyBase64 = existing?.cipherKeyBase64,
                        passwordHistory = existing?.passwordHistory.orEmpty(),
                        login = if (type == CipherType.LOGIN) {
                            (existing?.login ?: LoginData()).copy(
                                username = username.trim(),
                                password = password,
                                totp = totp.trim(),
                                uris = uris.filter { it.isNotBlank() }.map { CipherUri(it.trim()) }
                            )
                        } else null,
                        card = if (type == CipherType.CARD) {
                            CardData(
                                cardholderName = cardholder.trim(),
                                brand = cardBrand.trim(),
                                number = cardNumber.trim(),
                                expMonth = expMonth.trim(),
                                expYear = expYear.trim(),
                                code = cardCvv.trim()
                            )
                        } else null,
                        identity = if (type == CipherType.IDENTITY) {
                            (existing?.identity ?: IdentityData()).copy(
                                firstName = idFirstName.trim(),
                                lastName = idLastName.trim(),
                                email = idEmail.trim(),
                                phone = idPhone.trim(),
                                company = idCompany.trim(),
                                address1 = idAddress.trim(),
                                city = idCity.trim()
                            )
                        } else null,
                        sshKey = if (type == CipherType.SSH_KEY) {
                            SshKeyData(
                                privateKey = sshPrivateKey.trim(),
                                publicKey = sshPublicKey.trim(),
                                keyFingerprint = resolvedFingerprint
                            )
                        } else null,
                        wifi = if (type == CipherType.WIFI) {
                            WifiData(
                                ssid = wifiSsid.trim(),
                                password = wifiPassword,
                                securityType = wifiSecurity.trim().ifBlank { "WPA2/WPA3" },
                                hidden = wifiHidden
                            )
                        } else null,
                        apiCredential = if (type == CipherType.API_KEY) {
                            ApiCredentialData(
                                provider = apiProvider.trim(),
                                apiKey = apiKey.trim(),
                                apiSecret = apiSecret.trim(),
                                endpoint = apiEndpoint.trim(),
                                environment = apiEnv.trim().ifBlank { "Producción" }
                            )
                        } else null,
                        database = if (type == CipherType.DATABASE) {
                            DatabaseData(
                                engine = dbEngine.trim().ifBlank { "PostgreSQL" },
                                host = dbHost.trim(),
                                port = dbPort.trim(),
                                databaseName = dbName.trim(),
                                username = dbUser.trim(),
                                password = dbPassword
                            )
                        } else null,
                        license = if (type == CipherType.SOFTWARE_LICENSE) {
                            LicenseData(
                                licenseKey = licKey.trim(),
                                registeredTo = licRegisteredTo.trim(),
                                version = licVersion.trim(),
                                expiresOn = licExpires.trim(),
                                website = licWebsite.trim()
                            )
                        } else null,
                        cryptoWallet = if (type == CipherType.CRYPTO_WALLET) {
                            CryptoWalletData(
                                network = cryptoNetwork.trim(),
                                seedPhrase = cryptoSeed.trim(),
                                walletAddress = cryptoAddress.trim(),
                                privateKeyOrPin = cryptoPrivOrPin.trim()
                            )
                        } else null,
                        document = if (type == CipherType.DOCUMENT) {
                            DocumentData(
                                documentType = docType.trim().ifBlank { "Pasaporte" },
                                documentNumber = docNumber.trim(),
                                issuingCountry = docCountry.trim(),
                                issueDate = docIssue.trim(),
                                expiryDate = docExpiry.trim()
                            )
                        } else null,
                        fields = customFields.toList(),
                        attachments = existing?.attachments.orEmpty()
                    )
                    if (onSaveWithAttachments != null) {
                        onSaveWithAttachments(result, isNew, pendingAttachments.toList())
                    } else {
                        onSave(result, isNew)
                    }
                },
                enabled = name.isNotBlank(),
                shape = CircleShape,
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar")
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isNew) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CipherType.entries.forEach { option ->
                            val optionIcon = when (option) {
                                CipherType.LOGIN -> Icons.Rounded.Key
                                CipherType.SECURE_NOTE -> Icons.Rounded.Description
                                CipherType.CARD -> Icons.Rounded.CreditCard
                                CipherType.IDENTITY -> Icons.Rounded.Badge
                                CipherType.SSH_KEY -> Icons.Rounded.Terminal
                                CipherType.WIFI -> Icons.Rounded.Wifi
                                CipherType.API_KEY -> Icons.Rounded.Code
                                CipherType.DATABASE -> Icons.Rounded.Storage
                                CipherType.SOFTWARE_LICENSE -> Icons.Rounded.WorkspacePremium
                                CipherType.CRYPTO_WALLET -> Icons.Rounded.AccountBalanceWallet
                                CipherType.DOCUMENT -> Icons.Rounded.Article
                            }
                            FilterChip(
                                selected = type == option,
                                onClick = {
                                    haptics.tap()
                                    type = option
                                },
                                leadingIcon = {
                                    Icon(optionIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                shape = CircleShape,
                                label = {
                                    Text(
                                        text = option.label,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.testTag("editor_type_${option.name.lowercase()}")
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nombre *") },
                            placeholder = {
                                Text(
                                    when (type) {
                                        CipherType.SSH_KEY -> "Ej. GitHub, Servidor VPS…"
                                        CipherType.WIFI -> "Ej. Wi-Fi Casa, Oficina…"
                                        CipherType.API_KEY -> "Ej. Cloudflare, OpenAI, Stripe…"
                                        CipherType.DATABASE -> "Ej. PostgreSQL Producción…"
                                        CipherType.SOFTWARE_LICENSE -> "Ej. JetBrains, Affinity…"
                                        CipherType.CRYPTO_WALLET -> "Ej. Ledger, MetaMask…"
                                        CipherType.DOCUMENT -> "Ej. Pasaporte, DNI…"
                                        else -> "Ej. Spotify, Gmail, Tarjeta…"
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_name_input")
                        )

                        ExposedDropdownMenuBox(
                            expanded = folderDropdownExpanded,
                            onExpandedChange = {
                                haptics.tap()
                                folderDropdownExpanded = !folderDropdownExpanded
                            }
                        ) {
                            val currentFolderName = folders.firstOrNull { it.id == folderId }?.name ?: "Sin carpeta"
                            OutlinedTextField(
                                value = currentFolderName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Carpeta") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = folderDropdownExpanded) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = folderDropdownExpanded,
                                onDismissRequest = { folderDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Sin carpeta") },
                                    onClick = {
                                        haptics.tap()
                                        folderId = null
                                        folderDropdownExpanded = false
                                    }
                                )
                                folders.forEach { folder ->
                                    DropdownMenuItem(
                                        text = { Text(folder.name) },
                                        onClick = {
                                            haptics.tap()
                                            folderId = folder.id
                                            folderDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Añadir a favoritos", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = favorite,
                                onCheckedChange = {
                                    haptics.tap()
                                    favorite = it
                                }
                            )
                        }
                    }
                }

                // Shared Axis X transition between CipherType sections!
                AnimatedContent(
                    targetState = type,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        M3Transitions.sharedAxisXTransform(forward = forward)
                    },
                    label = "editorTypeAxis"
                ) { activeType ->
                    when (activeType) {
                        CipherType.LOGIN -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = username,
                                        onValueChange = { username = it },
                                        label = { Text("Usuario o correo") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editor_username_input")
                                    )

                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = { Text("Contraseña") },
                                        singleLine = true,
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            Row {
                                                IconButton(onClick = {
                                                    haptics.confirm()
                                                    password = PasswordGenerator.generatePassword(length = 22)
                                                    showPassword = true
                                                }) {
                                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Sugerir contraseña")
                                                }
                                                IconButton(onClick = {
                                                    haptics.tap()
                                                    showPassword = !showPassword
                                                }) {
                                                    Icon(
                                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = "Mostrar contraseña"
                                                    )
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editor_password_input")
                                    )

                                    if (password.isNotEmpty()) {
                                        PasswordStrengthMeter(analysis = PasswordGenerator.analyze(password))
                                    }

                                    OutlinedTextField(
                                        value = totp,
                                        onValueChange = { totp = it },
                                        label = { Text("Código 2FA (opcional)") },
                                        placeholder = { Text("JBSWY3DPEHPK3PXP") },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    haptics.tap()
                                                    qrScanTarget = "TOTP"
                                                },
                                                modifier = Modifier.testTag("editor_scan_totp_qr_button")
                                            ) {
                                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = "Escanear QR 2FA")
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Text("Sitios web", style = MaterialTheme.typography.labelMedium)
                                    uris.forEachIndexed { idx, uriValue ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = uriValue,
                                                onValueChange = { uris[idx] = it },
                                                label = { Text("Enlace ${idx + 1}") },
                                                placeholder = { Text("https://...") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (uris.size > 1) {
                                                IconButton(onClick = {
                                                    haptics.tap()
                                                    uris.removeAt(idx)
                                                }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar")
                                                }
                                            }
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            haptics.tap()
                                            uris.add("")
                                        },
                                        shape = CircleShape
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Añadir enlace")
                                    }
                                }
                            }
                        }

                        CipherType.CARD -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = cardholder,
                                        onValueChange = { cardholder = it },
                                        label = { Text("Titular") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = cardBrand,
                                        onValueChange = { cardBrand = it },
                                        label = { Text("Marca (Visa, Mastercard…)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = cardNumber,
                                        onValueChange = { cardNumber = it },
                                        label = { Text("Número") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = expMonth,
                                            onValueChange = { expMonth = it },
                                            label = { Text("Mes") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = expYear,
                                            onValueChange = { expYear = it },
                                            label = { Text("Año") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = cardCvv,
                                            onValueChange = { cardCvv = it },
                                            label = { Text("CVV") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        CipherType.IDENTITY -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = idFirstName,
                                            onValueChange = { idFirstName = it },
                                            label = { Text("Nombre") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = idLastName,
                                            onValueChange = { idLastName = it },
                                            label = { Text("Apellidos") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = idEmail,
                                        onValueChange = { idEmail = it },
                                        label = { Text("Correo electrónico") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = idPhone,
                                        onValueChange = { idPhone = it },
                                        label = { Text("Teléfono") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = idCompany,
                                        onValueChange = { idCompany = it },
                                        label = { Text("Empresa") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = idAddress,
                                        onValueChange = { idAddress = it },
                                        label = { Text("Dirección") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = idCity,
                                        onValueChange = { idCity = it },
                                        label = { Text("Ciudad") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        CipherType.SSH_KEY -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Generar par de claves SSH", style = MaterialTheme.typography.titleSmall)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        SshKeyAlgorithm.entries.forEach { algo ->
                                            FilterChip(
                                                selected = sshAlgorithm == algo,
                                                onClick = {
                                                    haptics.tap()
                                                    sshAlgorithm = algo
                                                },
                                                label = { Text(algo.label, maxLines = 1, softWrap = false) },
                                                shape = CircleShape
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                haptics.confirm()
                                                val comment = name.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "-")
                                                    .ifBlank { "trazos@android" }
                                                val pair = SshKeyGenerator.generateKeyPair(sshAlgorithm, comment)
                                                sshPublicKey = pair.publicKey
                                                sshPrivateKey = pair.privateKey
                                                sshFingerprint = pair.fingerprint
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.testTag("editor_generate_ssh_button")
                                        ) {
                                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Generar par")
                                        }
                                    }

                                    OutlinedTextField(
                                        value = sshPublicKey,
                                        onValueChange = { next ->
                                            sshPublicKey = next
                                            val computed = SshKeyGenerator.computeFingerprint(next)
                                            if (computed.isNotBlank()) sshFingerprint = computed
                                        },
                                        label = { Text("Clave pública (ssh-ed25519 / ecdsa / rsa)") },
                                        textStyle = MonoCodeStyle,
                                        minLines = 2,
                                        maxLines = 5,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editor_ssh_public_input")
                                    )

                                    OutlinedTextField(
                                        value = sshPrivateKey,
                                        onValueChange = { sshPrivateKey = it },
                                        label = { Text("Clave privada (PEM / OpenSSH)") },
                                        textStyle = MonoCodeStyle,
                                        visualTransformation = if (showSshPrivate) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                haptics.tap()
                                                showSshPrivate = !showSshPrivate
                                            }) {
                                                Icon(
                                                    imageVector = if (showSshPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "Mostrar clave privada"
                                                )
                                            }
                                        },
                                        minLines = 2,
                                        maxLines = 7,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editor_ssh_private_input")
                                    )

                                    OutlinedTextField(
                                        value = sshFingerprint,
                                        onValueChange = { sshFingerprint = it },
                                        label = { Text("Huella digital (SHA256:...)") },
                                        textStyle = MonoCodeStyle,
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        CipherType.WIFI -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.tap()
                                            qrScanTarget = "WIFI"
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editor_scan_wifi_qr_button")
                                    ) {
                                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Escanear QR de red Wi-Fi")
                                    }
                                    OutlinedTextField(
                                        value = wifiSsid,
                                        onValueChange = { wifiSsid = it },
                                        label = { Text("Nombre de red (SSID)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = wifiPassword,
                                        onValueChange = { wifiPassword = it },
                                        label = { Text("Contraseña Wi-Fi") },
                                        singleLine = true,
                                        visualTransformation = if (showWifiPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            Row {
                                                IconButton(onClick = {
                                                    haptics.confirm()
                                                    wifiPassword = PasswordGenerator.generatePassword(length = 20)
                                                    showWifiPassword = true
                                                }) {
                                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Sugerir contraseña")
                                                }
                                                IconButton(onClick = {
                                                    haptics.tap()
                                                    showWifiPassword = !showWifiPassword
                                                }) {
                                                    Icon(
                                                        imageVector = if (showWifiPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = "Mostrar contraseña"
                                                    )
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (wifiPassword.isNotEmpty()) {
                                        PasswordStrengthMeter(analysis = PasswordGenerator.analyze(wifiPassword))
                                    }
                                    Text("Seguridad", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("WPA3", "WPA2/WPA3", "WEP", "Abierta").forEach { sec ->
                                            FilterChip(
                                                selected = wifiSecurity == sec,
                                                onClick = {
                                                    haptics.tap()
                                                    wifiSecurity = sec
                                                },
                                                label = { Text(sec, maxLines = 1, softWrap = false) },
                                                shape = CircleShape
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Red oculta", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = wifiHidden,
                                            onCheckedChange = {
                                                haptics.tap()
                                                wifiHidden = it
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        CipherType.API_KEY -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = apiProvider,
                                        onValueChange = { apiProvider = it },
                                        label = { Text("Proveedor / Servicio") },
                                        placeholder = { Text("Cloudflare, GitHub, Stripe…") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text("Entorno", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("Producción", "Pruebas", "Local").forEach { env ->
                                            FilterChip(
                                                selected = apiEnv == env,
                                                onClick = {
                                                    haptics.tap()
                                                    apiEnv = env
                                                },
                                                label = { Text(env, maxLines = 1, softWrap = false) },
                                                shape = CircleShape
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = apiKey,
                                        onValueChange = { apiKey = it },
                                        label = { Text("API Key / Token") },
                                        textStyle = MonoCodeStyle,
                                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                haptics.tap()
                                                showApiKey = !showApiKey
                                            }) {
                                                Icon(
                                                    imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "Mostrar"
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = apiSecret,
                                        onValueChange = { apiSecret = it },
                                        label = { Text("API Secret (opcional)") },
                                        textStyle = MonoCodeStyle,
                                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = apiEndpoint,
                                        onValueChange = { apiEndpoint = it },
                                        label = { Text("URL / Endpoint") },
                                        placeholder = { Text("https://api.ejemplo.com/v1") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        CipherType.DATABASE -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Motor", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("PostgreSQL", "MySQL", "MongoDB", "Redis", "SQLite").forEach { eng ->
                                            FilterChip(
                                                selected = dbEngine == eng,
                                                onClick = {
                                                    haptics.tap()
                                                    dbEngine = eng
                                                },
                                                label = { Text(eng, maxLines = 1, softWrap = false) },
                                                shape = CircleShape
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = dbHost,
                                            onValueChange = { dbHost = it },
                                            label = { Text("Host") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(0.68f)
                                        )
                                        OutlinedTextField(
                                            value = dbPort,
                                            onValueChange = { dbPort = it },
                                            label = { Text("Puerto") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(0.32f)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = dbName,
                                        onValueChange = { dbName = it },
                                        label = { Text("Nombre de la base") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = dbUser,
                                        onValueChange = { dbUser = it },
                                        label = { Text("Usuario") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = dbPassword,
                                        onValueChange = { dbPassword = it },
                                        label = { Text("Contraseña") },
                                        singleLine = true,
                                        visualTransformation = if (showDbPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            Row {
                                                IconButton(onClick = {
                                                    haptics.confirm()
                                                    dbPassword = PasswordGenerator.generatePassword(length = 24)
                                                    showDbPassword = true
                                                }) {
                                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Sugerir contraseña")
                                                }
                                                IconButton(onClick = {
                                                    haptics.tap()
                                                    showDbPassword = !showDbPassword
                                                }) {
                                                    Icon(
                                                        imageVector = if (showDbPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = "Mostrar contraseña"
                                                    )
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (dbPassword.isNotEmpty()) {
                                        PasswordStrengthMeter(analysis = PasswordGenerator.analyze(dbPassword))
                                    }
                                }
                            }
                        }

                        CipherType.SOFTWARE_LICENSE -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = licKey,
                                        onValueChange = { licKey = it },
                                        label = { Text("Clave de licencia / Serial") },
                                        textStyle = MonoCodeStyle,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = licRegisteredTo,
                                        onValueChange = { licRegisteredTo = it },
                                        label = { Text("Registrada a (correo o nombre)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = licVersion,
                                            onValueChange = { licVersion = it },
                                            label = { Text("Versión") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = licExpires,
                                            onValueChange = { licExpires = it },
                                            label = { Text("Vigencia") },
                                            placeholder = { Text("Vitalicia / 2027") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    OutlinedTextField(
                                        value = licWebsite,
                                        onValueChange = { licWebsite = it },
                                        label = { Text("Sitio web o descarga") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        CipherType.CRYPTO_WALLET -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    OutlinedTextField(
                                        value = cryptoNetwork,
                                        onValueChange = { cryptoNetwork = it },
                                        label = { Text("Red / Moneda") },
                                        placeholder = { Text("Bitcoin, Ethereum, Solana…") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = cryptoAddress,
                                        onValueChange = { cryptoAddress = it },
                                        label = { Text("Dirección pública") },
                                        textStyle = MonoCodeStyle,
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = cryptoSeed,
                                        onValueChange = { cryptoSeed = it },
                                        label = { Text("Frase semilla (12/24 palabras)") },
                                        visualTransformation = if (showCryptoSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                haptics.tap()
                                                showCryptoSecrets = !showCryptoSecrets
                                            }) {
                                                Icon(
                                                    imageVector = if (showCryptoSecrets) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "Mostrar secretos"
                                                )
                                            }
                                        },
                                        minLines = 2,
                                        maxLines = 4,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = cryptoPrivOrPin,
                                        onValueChange = { cryptoPrivOrPin = it },
                                        label = { Text("Clave privada o PIN") },
                                        visualTransformation = if (showCryptoSecrets) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        CipherType.DOCUMENT -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("Tipo de documento", style = MaterialTheme.typography.labelMedium)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("Pasaporte", "DNI / ID", "Licencia", "Otro").forEach { kind ->
                                            FilterChip(
                                                selected = docType == kind,
                                                onClick = {
                                                    haptics.tap()
                                                    docType = kind
                                                },
                                                label = { Text(kind, maxLines = 1, softWrap = false) },
                                                shape = CircleShape
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = docNumber,
                                        onValueChange = { docNumber = it },
                                        label = { Text("Número / Folio") },
                                        textStyle = MonoCodeStyle,
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = docCountry,
                                        onValueChange = { docCountry = it },
                                        label = { Text("País o entidad emisora") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = docIssue,
                                            onValueChange = { docIssue = it },
                                            label = { Text("Emisión") },
                                            placeholder = { Text("DD/MM/AAAA") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = docExpiry,
                                            onValueChange = { docExpiry = it },
                                            label = { Text("Vencimiento") },
                                            placeholder = { Text("DD/MM/AAAA") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        CipherType.SECURE_NOTE -> Spacer(modifier = Modifier.height(0.dp))
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notas") },
                            minLines = 3,
                            maxLines = 8,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Datos extra", style = MaterialTheme.typography.titleSmall)
                        customFields.forEachIndexed { idx, field ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = field.name,
                                    onValueChange = { customFields[idx] = field.copy(name = it) },
                                    label = { Text("Nombre") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(0.45f)
                                )
                                OutlinedTextField(
                                    value = field.value,
                                    onValueChange = { customFields[idx] = field.copy(value = it) },
                                    label = { Text("Valor") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(0.55f)
                                )
                                IconButton(onClick = {
                                    haptics.tap()
                                    customFields.removeAt(idx)
                                }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar dato")
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                haptics.tap()
                                customFields.add(CustomField("", "", 0))
                            },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Añadir dato")
                        }
                    }
                }

                EditorAttachmentsSection(
                    existingAttachments = existing?.attachments.orEmpty(),
                    pendingAttachments = pendingAttachments,
                    onAddPending = { pendingAttachments.add(it) },
                    onRemovePending = { idx ->
                        if (idx in pendingAttachments.indices) pendingAttachments.removeAt(idx)
                    },
                    onDeleteExisting = onDeleteExistingAttachment,
                    onFeedback = onAttachmentFeedback
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
