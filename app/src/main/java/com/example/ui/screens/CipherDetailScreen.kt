package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.crypto.PasswordGenerator
import com.example.crypto.QrCodeHelper
import com.example.crypto.SshKeyGenerator
import com.example.crypto.TotpGenerator
import com.example.data.model.ActivityLogEntry
import com.example.data.model.CipherType
import com.example.data.model.VaultAttachment
import com.example.data.model.VaultCipher
import com.example.ui.components.AnimatedCopyIconButton
import com.example.ui.components.CipherAvatar
import com.example.ui.components.CipherAttachmentsSection
import com.example.ui.components.ColorCodedPasswordText
import com.example.ui.components.ExpressiveSplitButton
import com.example.ui.components.PasswordStrengthMeter
import com.example.ui.components.QrDisplayModalSheet
import com.example.ui.components.SplitMenuAction
import com.example.ui.components.TotpLiveCard
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.rememberHapticController
import com.example.ui.theme.staggeredEntrance
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CipherDetailScreen(
    cipher: VaultCipher,
    folderName: String?,
    serverUrl: String,
    showFavicons: Boolean,
    isDemoMode: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSoftDelete: () -> Unit,
    onRestore: () -> Unit,
    onHardDelete: () -> Unit,
    onCopy: (label: String, value: String, sensitive: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isAttachmentBusy: Boolean = false,
    onUploadAttachment: (fileName: String, bytes: ByteArray) -> Unit = { _, _ -> },
    onDownloadAttachment: (VaultAttachment, onDecrypted: (ByteArray) -> Unit) -> Unit = { _, _ -> },
    onDeleteAttachment: (String) -> Unit = {},
    onAttachmentFeedback: (String) -> Unit = {},
    activityLogs: List<ActivityLogEntry> = emptyList(),
    onViewAllActivity: (() -> Unit)? = null
) {
    val haptics = rememberHapticController()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TooltipBox(
                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                tooltip = { PlainTooltip { Text("Volver") } },
                state = rememberTooltipState()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = CircleShape
                ) {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onBack()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                }
            }

            Text(
                text = "Detalle",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }

        CipherDetailContent(
            cipher = cipher,
            folderName = folderName,
            serverUrl = serverUrl,
            showFavicons = showFavicons,
            isDemoMode = isDemoMode,
            onEdit = onEdit,
            onToggleFavorite = onToggleFavorite,
            onSoftDelete = onSoftDelete,
            onRestore = onRestore,
            onHardDelete = onHardDelete,
            onCopy = onCopy,
            modifier = Modifier.weight(1f),
            isAttachmentBusy = isAttachmentBusy,
            onUploadAttachment = onUploadAttachment,
            onDownloadAttachment = onDownloadAttachment,
            onDeleteAttachment = onDeleteAttachment,
            onAttachmentFeedback = onAttachmentFeedback,
            activityLogs = activityLogs,
            onViewAllActivity = onViewAllActivity
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CipherDetailContent(
    cipher: VaultCipher,
    folderName: String?,
    serverUrl: String,
    showFavicons: Boolean,
    isDemoMode: Boolean,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSoftDelete: () -> Unit,
    onRestore: () -> Unit,
    onHardDelete: () -> Unit,
    onCopy: (label: String, value: String, sensitive: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isAttachmentBusy: Boolean = false,
    onUploadAttachment: (fileName: String, bytes: ByteArray) -> Unit = { _, _ -> },
    onDownloadAttachment: (VaultAttachment, onDecrypted: (ByteArray) -> Unit) -> Unit = { _, _ -> },
    onDeleteAttachment: (String) -> Unit = {},
    onAttachmentFeedback: (String) -> Unit = {},
    activityLogs: List<ActivityLogEntry> = emptyList(),
    onViewAllActivity: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val haptics = rememberHapticController()
    val scrollState = rememberScrollState()
    var passwordRevealed by remember(cipher.id) { mutableStateOf(false) }
    var cardRevealed by remember(cipher.id) { mutableStateOf(false) }
    var confirmDeleteDialog by remember { mutableStateOf(false) }
    var qrModalData by remember { mutableStateOf<Triple<String, String, String>?>(null) } // title, subtitle, payload

    if (qrModalData != null) {
        val (qrTitle, qrSubtitle, qrPayload) = qrModalData!!
        QrDisplayModalSheet(
            title = qrTitle,
            subtitle = qrSubtitle,
            payload = qrPayload,
            copyLabel = "Copiar datos",
            onCopyPayload = { onCopy(qrTitle, qrPayload, false) },
            onDismiss = { qrModalData = null }
        )
    }

    val starScale by animateFloatAsState(
        targetValue = if (cipher.favorite) 1.16f else 1f,
        animationSpec = ExpressiveMotion.bouncySpring(),
        label = "detailStarScale"
    )

    val quickCopy = remember(cipher) {
        when (cipher.type) {
            CipherType.LOGIN -> {
                val pwd = cipher.login?.password.orEmpty()
                val usr = cipher.login?.username.orEmpty()
                when {
                    pwd.isNotBlank() -> Triple("Contraseña", pwd, true)
                    usr.isNotBlank() -> Triple("Usuario", usr, false)
                    else -> null
                }
            }
            CipherType.CARD -> cipher.card?.number?.takeIf { it.isNotBlank() }?.let { Triple("Número de tarjeta", it, true) }
            CipherType.SECURE_NOTE -> cipher.notes.takeIf { it.isNotBlank() }?.let { Triple("Notas", it, true) }
            CipherType.IDENTITY -> cipher.identity?.email?.takeIf { it.isNotBlank() }?.let { Triple("Correo", it, false) }
            CipherType.SSH_KEY -> cipher.sshKey?.publicKey?.takeIf { it.isNotBlank() }?.let { Triple("Clave pública SSH", it, false) }
                ?: cipher.sshKey?.privateKey?.takeIf { it.isNotBlank() }?.let { Triple("Clave privada SSH", it, true) }
            CipherType.WIFI -> cipher.wifi?.password?.takeIf { it.isNotBlank() }?.let { Triple("Contraseña Wi-Fi", it, true) }
                ?: cipher.wifi?.ssid?.takeIf { it.isNotBlank() }?.let { Triple("Red Wi-Fi", it, false) }
            CipherType.API_KEY -> cipher.apiCredential?.apiKey?.takeIf { it.isNotBlank() }?.let { Triple("API Key", it, true) }
            CipherType.DATABASE -> cipher.database?.password?.takeIf { it.isNotBlank() }?.let { Triple("Contraseña DB", it, true) }
                ?: cipher.database?.host?.takeIf { it.isNotBlank() }?.let { Triple("Host", it, false) }
            CipherType.SOFTWARE_LICENSE -> cipher.license?.licenseKey?.takeIf { it.isNotBlank() }?.let { Triple("Licencia", it, true) }
            CipherType.CRYPTO_WALLET -> cipher.cryptoWallet?.walletAddress?.takeIf { it.isNotBlank() }?.let { Triple("Dirección", it, false) }
                ?: cipher.cryptoWallet?.seedPhrase?.takeIf { it.isNotBlank() }?.let { Triple("Frase semilla", it, true) }
            CipherType.DOCUMENT -> cipher.document?.documentNumber?.takeIf { it.isNotBlank() }?.let { Triple("Documento", it, true) }
        }
    }

    if (confirmDeleteDialog) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDialog = false },
            title = {
                Text(if (cipher.isDeleted) "Eliminar para siempre" else "Mover a la papelera")
            },
            text = {
                Text(
                    if (cipher.isDeleted) {
                        "\"${cipher.name}\" desaparecerá definitivamente de tu nube."
                    } else {
                        "\"${cipher.name}\" se guardará en la papelera por si quieres recuperarlo después."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.heavy()
                        confirmDeleteDialog = false
                        if (cipher.isDeleted) onHardDelete() else onSoftDelete()
                    }
                ) {
                    Text(
                        text = if (cipher.isDeleted) "Eliminar" else "Mover",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptics.tap()
                    confirmDeleteDialog = false
                }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 104.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CipherAvatar(
                        cipher = cipher,
                        serverUrl = serverUrl,
                        showFavicons = showFavicons,
                        isDemoMode = isDemoMode,
                        size = 64.dp
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cipher.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = cipher.type.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (!folderName.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = CircleShape
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = folderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.LOGIN && cipher.login != null) {
                    val login = cipher.login

                    if (login.password.isNotBlank() || login.username.isNotBlank()) {
                        val splitActions = buildList {
                            if (login.username.isNotBlank()) {
                                add(
                                    SplitMenuAction(
                                        label = "Copiar usuario",
                                        icon = Icons.Rounded.AlternateEmail,
                                        onClick = { onCopy("Usuario", login.username, false) }
                                    )
                                )
                            }
                            if (login.totp.isNotBlank()) {
                                add(
                                    SplitMenuAction(
                                        label = "Copiar código 2FA",
                                        icon = Icons.Rounded.Timer,
                                        onClick = {
                                            TotpGenerator.generate(login.totp)?.code?.let { code ->
                                                onCopy("Código 2FA", code, true)
                                            }
                                        }
                                    )
                                )
                            }
                            login.uris.firstOrNull { it.uri.isNotBlank() }?.let { firstUri ->
                                add(
                                    SplitMenuAction(
                                        label = "Abrir sitio web",
                                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                        onClick = {
                                            val url = if (firstUri.uri.startsWith("http://", true) || firstUri.uri.startsWith("https://", true)) {
                                                firstUri.uri
                                            } else "https://${firstUri.uri}"
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                        }
                                    )
                                )
                            }
                        }

                        if (splitActions.isNotEmpty() && login.password.isNotBlank()) {
                            ExpressiveSplitButton(
                                primaryLabel = "Copiar contraseña",
                                primaryIcon = Icons.Rounded.Key,
                                onPrimaryClick = { onCopy("Contraseña", login.password, true) },
                                menuActions = splitActions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .staggeredEntrance(1)
                            )
                        }
                    }

                    if (login.totp.isNotBlank()) {
                        TotpLiveCard(
                            totpSecret = login.totp,
                            onCopyCode = { code -> onCopy("Código temporal", code, true) },
                            modifier = Modifier.staggeredEntrance(2)
                        )
                        FilledTonalButton(
                            onClick = {
                                haptics.tap()
                                val payload = QrCodeHelper.buildTotpQrPayload(cipher.name, login.totp)
                                qrModalData = Triple(
                                    "QR de verificación 2FA",
                                    "Escanea este código con otro autenticador para respaldar tu 2FA.",
                                    payload
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredEntrance(2)
                                .testTag("detail_totp_qr_button")
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mostrar código QR 2FA")
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(3)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            if (login.username.isNotBlank()) {
                                CopyFieldRow(
                                    label = "Usuario o correo",
                                    value = login.username,
                                    onCopy = { onCopy("Usuario", login.username, false) },
                                    testTag = "detail_copy_username"
                                )
                            }

                            if (login.username.isNotBlank() && login.password.isNotBlank()) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }

                            if (login.password.isNotBlank()) {
                                val analysis = remember(login.password) { PasswordGenerator.analyze(login.password) }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Contraseña",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            ColorCodedPasswordText(
                                                password = login.password,
                                                revealed = passwordRevealed
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                haptics.tap()
                                                passwordRevealed = !passwordRevealed
                                            },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("detail_toggle_password")
                                        ) {
                                            Icon(
                                                imageVector = if (passwordRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (passwordRevealed) "Ocultar" else "Mostrar"
                                            )
                                        }
                                        AnimatedCopyIconButton(
                                            onCopy = { onCopy("Contraseña", login.password, true) },
                                            contentDescription = "Copiar contraseña",
                                            modifier = Modifier.testTag("detail_copy_password")
                                        )
                                    }
                                    PasswordStrengthMeter(analysis = analysis)
                                }
                            }
                        }
                    }

                    if (login.uris.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(26.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredEntrance(4)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Sitios web",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                login.uris.forEachIndexed { idx, item ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.uri,
                                            style = MonoCodeStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        AnimatedCopyIconButton(
                                            onCopy = { onCopy("Enlace", item.uri, false) },
                                            contentDescription = "Copiar enlace",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val launchableUrl = if (item.uri.startsWith("http://", true) || item.uri.startsWith("https://", true)) {
                                            item.uri
                                        } else {
                                            "https://${item.uri}"
                                        }
                                        IconButton(
                                            onClick = {
                                                haptics.tap()
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(launchableUrl)))
                                                }
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Abrir sitio", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (login.passkeys.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(26.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredEntrance(5)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Passkeys",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                login.passkeys.forEachIndexed { idx, passkey ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.Key,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = passkey.rpName?.ifBlank { passkey.rpId }
                                                    ?: passkey.rpId ?: "Passkey",
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val userLabel = passkey.userName?.takeIf { it.isNotBlank() }
                                            if (userLabel != null) {
                                                Text(
                                                    text = userLabel,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            val created = passkey.creationDate?.take(10)?.takeIf { it.isNotBlank() }
                                            if (created != null) {
                                                Text(
                                                    text = "Creada: $created",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.CARD && cipher.card != null) {
                    val card = cipher.card
                    val formattedNumber = remember(card.number, cardRevealed) {
                        val digits = card.number.filter { it.isDigit() }
                        if (cardRevealed) {
                            digits.chunked(4).joinToString(" ").ifBlank { card.number }
                        } else {
                            val last4 = digits.takeLast(4)
                            if (last4.isNotEmpty()) "•••• •••• •••• $last4" else "•••• •••• ••••"
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF4338CA), Color(0xFF6366F1), Color(0xFFE05236))
                                )
                            )
                            .padding(22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = Color.White.copy(alpha = 0.9f))
                                    Text(
                                        text = card.brand.ifBlank { "Tarjeta" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptics.tap()
                                        cardRevealed = !cardRevealed
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (cardRevealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Mostrar tarjeta",
                                        tint = Color.White
                                    )
                                }
                            }

                            AnimatedContent(
                                targetState = formattedNumber,
                                transitionSpec = { M3Transitions.sharedAxisYTransform(forward = cardRevealed) },
                                label = "cardNumberReveal"
                            ) { num ->
                                Text(
                                    text = num,
                                    style = MonoCodeStyle.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
                                    color = Color.White,
                                    modifier = Modifier.clickable {
                                        haptics.confirm()
                                        onCopy("Número de tarjeta", card.number, true)
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("TITULAR", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                                    Text(
                                        text = card.cardholderName.ifBlank { "—" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Column {
                                    Text("CADUCA", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                                    Text(
                                        text = "${card.expMonth.ifBlank { "--" }}/${card.expYear.takeLast(2).ifBlank { "--" }}",
                                        style = MonoCodeStyle,
                                        color = Color.White
                                    )
                                }
                                Column(
                                    modifier = Modifier.clickable {
                                        haptics.confirm()
                                        onCopy("CVV", card.code, true)
                                    }
                                ) {
                                    Text("CVV", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                                    AnimatedContent(
                                        targetState = if (cardRevealed) card.code.ifBlank { "—" } else "•••",
                                        transitionSpec = { M3Transitions.simpleFadeTransform() },
                                        label = "cvvReveal"
                                    ) { cvv ->
                                        Text(
                                            text = cvv,
                                            style = MonoCodeStyle,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.IDENTITY && cipher.identity != null) {
                    val id = cipher.identity
                    val rows = listOfNotNull(
                        id.fullName.takeIf { it.isNotBlank() }?.let { "Nombre completo" to it },
                        id.username.takeIf { it.isNotBlank() }?.let { "Usuario" to it },
                        id.company.takeIf { it.isNotBlank() }?.let { "Trabajo / Empresa" to it },
                        id.email.takeIf { it.isNotBlank() }?.let { "Correo" to it },
                        id.phone.takeIf { it.isNotBlank() }?.let { "Teléfono" to it },
                        id.address1.takeIf { it.isNotBlank() }?.let { "Dirección" to it },
                        listOf(id.city, id.postalCode, id.country).filter { it.isNotBlank() }
                            .joinToString(", ").takeIf { it.isNotBlank() }?.let { "Ciudad y país" to it }
                    )
                    if (rows.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(26.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .staggeredEntrance(1)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                rows.forEachIndexed { index, (label, value) ->
                                    if (index > 0) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant
                                        )
                                    }
                                    CopyFieldRow(
                                        label = label,
                                        value = value,
                                        onCopy = { onCopy(label, value, false) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.SSH_KEY && cipher.sshKey != null) {
                    val ssh = cipher.sshKey
                    val algo = remember(ssh.publicKey) { SshKeyGenerator.detectAlgorithmLabel(ssh.publicKey) }
                    val computedFp = remember(ssh.publicKey, ssh.keyFingerprint) {
                        ssh.keyFingerprint.ifBlank { SshKeyGenerator.computeFingerprint(ssh.publicKey) }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Par de claves SSH", style = MaterialTheme.typography.titleMedium)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = algo,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (computedFp.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Huella digital (Fingerprint)",
                                    value = computedFp,
                                    onCopy = { onCopy("Huella SSH", computedFp, false) }
                                )
                            }

                            if (ssh.publicKey.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Clave pública",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(onClick = {
                                                haptics.tap()
                                                qrModalData = Triple(
                                                    "Clave pública SSH",
                                                    cipher.name,
                                                    ssh.publicKey
                                                )
                                            }) {
                                                Icon(Icons.Rounded.QrCode2, contentDescription = "Mostrar QR de clave pública")
                                            }
                                            AnimatedCopyIconButton(
                                                onCopy = { onCopy("Clave pública SSH", ssh.publicKey, false) },
                                                contentDescription = "Copiar clave pública"
                                            )
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = ssh.publicKey,
                                            style = MonoCodeStyle,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }

                            if (ssh.privateKey.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                var privShown by remember(cipher.id) { mutableStateOf(false) }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Clave privada",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = {
                                            haptics.tap()
                                            privShown = !privShown
                                        }) {
                                            Icon(
                                                imageVector = if (privShown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (privShown) "Ocultar" else "Mostrar"
                                            )
                                        }
                                        AnimatedCopyIconButton(
                                            onCopy = { onCopy("Clave privada SSH", ssh.privateKey, true) },
                                            contentDescription = "Copiar clave privada"
                                        )
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (privShown) ssh.privateKey else "••••••••••••••••••••••••••••••••",
                                            style = MonoCodeStyle,
                                            maxLines = if (privShown) 8 else 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.WIFI && cipher.wifi != null) {
                    val wifi = cipher.wifi
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Red Wi-Fi", style = MaterialTheme.typography.titleMedium)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (wifi.hidden) {
                                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                                            Text(
                                                text = "Oculta",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                                        Text(
                                            text = wifi.securityType.ifBlank { "WPA2/WPA3" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            if (wifi.ssid.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Nombre de red (SSID)",
                                    value = wifi.ssid,
                                    onCopy = { onCopy("SSID", wifi.ssid, false) }
                                )
                            }

                            if (wifi.password.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                var wifiPwdShown by remember(cipher.id) { mutableStateOf(false) }
                                val analysis = remember(wifi.password) { PasswordGenerator.analyze(wifi.password) }
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Contraseña Wi-Fi",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.weight(1f)) {
                                            ColorCodedPasswordText(password = wifi.password, revealed = wifiPwdShown)
                                        }
                                        IconButton(onClick = {
                                            haptics.tap()
                                            wifiPwdShown = !wifiPwdShown
                                        }) {
                                            Icon(
                                                imageVector = if (wifiPwdShown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (wifiPwdShown) "Ocultar" else "Mostrar"
                                            )
                                        }
                                        AnimatedCopyIconButton(
                                            onCopy = { onCopy("Contraseña Wi-Fi", wifi.password, true) },
                                            contentDescription = "Copiar contraseña Wi-Fi"
                                        )
                                    }
                                    PasswordStrengthMeter(analysis = analysis)
                                }
                            }

                            if (wifi.ssid.isNotBlank()) {
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        qrModalData = Triple(
                                            "QR de red Wi-Fi",
                                            "Escanea desde otro móvil para conectarte a ${wifi.ssid}",
                                            QrCodeHelper.buildWifiQrPayload(wifi)
                                        )
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("detail_wifi_qr_button")
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Compartir Wi-Fi con código QR")
                                }
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.API_KEY && cipher.apiCredential != null) {
                    val api = cipher.apiCredential
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = api.provider.ifBlank { "Credencial API" },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                                    Text(
                                        text = api.environment.ifBlank { "Producción" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (api.apiKey.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                RevealSecretRow(
                                    label = "API Key / Token",
                                    value = api.apiKey,
                                    onCopy = { onCopy("API Key", api.apiKey, true) }
                                )
                            }
                            if (api.apiSecret.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                RevealSecretRow(
                                    label = "API Secret",
                                    value = api.apiSecret,
                                    onCopy = { onCopy("API Secret", api.apiSecret, true) }
                                )
                            }
                            if (api.endpoint.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Endpoint",
                                    value = api.endpoint,
                                    onCopy = { onCopy("Endpoint", api.endpoint, false) }
                                )
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.DATABASE && cipher.database != null) {
                    val db = cipher.database
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Base de datos", style = MaterialTheme.typography.titleMedium)
                                }
                                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                                    Text(
                                        text = db.engine.ifBlank { "DB" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            val hostPort = listOf(db.host, db.port).filter { it.isNotBlank() }.joinToString(":")
                            if (hostPort.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Host y puerto",
                                    value = hostPort,
                                    onCopy = { onCopy("Host", hostPort, false) }
                                )
                            }
                            if (db.databaseName.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Esquema / Base",
                                    value = db.databaseName,
                                    onCopy = { onCopy("Base de datos", db.databaseName, false) }
                                )
                            }
                            if (db.username.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Usuario",
                                    value = db.username,
                                    onCopy = { onCopy("Usuario DB", db.username, false) }
                                )
                            }
                            if (db.password.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                RevealSecretRow(
                                    label = "Contraseña",
                                    value = db.password,
                                    onCopy = { onCopy("Contraseña DB", db.password, true) }
                                )
                                PasswordStrengthMeter(analysis = remember(db.password) { PasswordGenerator.analyze(db.password) })
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.SOFTWARE_LICENSE && cipher.license != null) {
                    val lic = cipher.license
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Licencia de software", style = MaterialTheme.typography.titleMedium)
                            }
                            if (lic.licenseKey.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                RevealSecretRow(
                                    label = "Clave de licencia",
                                    value = lic.licenseKey,
                                    onCopy = { onCopy("Licencia", lic.licenseKey, true) },
                                    defaultRevealed = true
                                )
                            }
                            if (lic.registeredTo.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Registrada a",
                                    value = lic.registeredTo,
                                    onCopy = { onCopy("Titular", lic.registeredTo, false) }
                                )
                            }
                            if (lic.version.isNotBlank() || lic.expiresOn.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val meta = listOfNotNull(
                                    lic.version.takeIf { it.isNotBlank() }?.let { "Versión $it" },
                                    lic.expiresOn.takeIf { it.isNotBlank() }?.let { "Vigencia: $it" }
                                ).joinToString(" · ")
                                CopyFieldRow(
                                    label = "Detalles",
                                    value = meta,
                                    onCopy = { onCopy("Detalles", meta, false) }
                                )
                            }
                            if (lic.website.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Sitio web",
                                    value = lic.website,
                                    onCopy = { onCopy("Enlace", lic.website, false) }
                                )
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.CRYPTO_WALLET && cipher.cryptoWallet != null) {
                    val wallet = cipher.cryptoWallet
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Wallet / Cripto", style = MaterialTheme.typography.titleMedium)
                                }
                                if (wallet.network.isNotBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                                        Text(
                                            text = wallet.network,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            if (wallet.walletAddress.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Dirección pública",
                                    value = wallet.walletAddress,
                                    onCopy = { onCopy("Dirección", wallet.walletAddress, false) }
                                )
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        qrModalData = Triple(
                                            "Dirección pública",
                                            wallet.network.ifBlank { cipher.name },
                                            wallet.walletAddress
                                        )
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Mostrar QR de dirección")
                                }
                            }
                            if (wallet.seedPhrase.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                RevealSecretRow(
                                    label = "Frase semilla (Seed phrase)",
                                    value = wallet.seedPhrase,
                                    onCopy = { onCopy("Frase semilla", wallet.seedPhrase, true) }
                                )
                            }
                            if (wallet.privateKeyOrPin.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                RevealSecretRow(
                                    label = "Clave privada / PIN",
                                    value = wallet.privateKeyOrPin,
                                    onCopy = { onCopy("Clave / PIN", wallet.privateKeyOrPin, true) }
                                )
                            }
                        }
                    }
                }

                if (cipher.type == CipherType.DOCUMENT && cipher.document != null) {
                    val doc = cipher.document
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Article, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(doc.documentType.ifBlank { "Documento" }, style = MaterialTheme.typography.titleMedium)
                                }
                                if (doc.issuingCountry.isNotBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = CircleShape) {
                                        Text(
                                            text = doc.issuingCountry,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            if (doc.documentNumber.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                RevealSecretRow(
                                    label = "Número de documento",
                                    value = doc.documentNumber,
                                    onCopy = { onCopy("Número de documento", doc.documentNumber, true) }
                                )
                            }
                            if (doc.issueDate.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Fecha de emisión",
                                    value = doc.issueDate,
                                    onCopy = { onCopy("Emisión", doc.issueDate, false) }
                                )
                            }
                            if (doc.expiryDate.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                CopyFieldRow(
                                    label = "Fecha de vencimiento",
                                    value = doc.expiryDate,
                                    onCopy = { onCopy("Vencimiento", doc.expiryDate, false) }
                                )
                            }
                        }
                    }
                }

                if (cipher.fields.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(5)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Datos extra",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            cipher.fields.forEachIndexed { idx, field ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                var fieldShown by remember(field.name, idx) { mutableStateOf(field.type != 1) }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = field.name.ifBlank { "Dato" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        AnimatedContent(
                                            targetState = if (fieldShown) field.value else "••••••••••••",
                                            transitionSpec = { M3Transitions.simpleFadeTransform() },
                                            label = "fieldReveal_$idx"
                                        ) { textVal ->
                                            Text(
                                                text = textVal,
                                                style = if (field.type == 1) MonoCodeStyle else MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                    }
                                    if (field.type == 1) {
                                        IconButton(
                                            onClick = {
                                                haptics.tap()
                                                fieldShown = !fieldShown
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (fieldShown) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = "Mostrar dato"
                                            )
                                        }
                                    }
                                    AnimatedCopyIconButton(
                                        onCopy = { onCopy(field.name, field.value, field.type == 1) },
                                        contentDescription = "Copiar dato"
                                    )
                                }
                            }
                        }
                    }
                }

                if (cipher.notes.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(6)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Notas",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AnimatedCopyIconButton(
                                    onCopy = { onCopy("Notas", cipher.notes, true) },
                                    contentDescription = "Copiar notas",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = cipher.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                CipherAttachmentsSection(
                    attachments = cipher.attachments,
                    isDeleted = cipher.isDeleted,
                    isBusy = isAttachmentBusy,
                    onUploadAttachment = onUploadAttachment,
                    onDownloadAttachment = onDownloadAttachment,
                    onDeleteAttachment = onDeleteAttachment,
                    onFeedback = onAttachmentFeedback,
                    modifier = Modifier.staggeredEntrance(7)
                )

                if (activityLogs.isNotEmpty()) {
                    CipherRecentActivitySection(
                        logs = activityLogs.take(5),
                        onViewAllActivity = onViewAllActivity,
                        modifier = Modifier.staggeredEntrance(8)
                    )
                }
            }
        }

        // Material 3 Expressive Floating Pill Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = CircleShape,
            shadowElevation = 10.dp,
            tonalElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text(if (cipher.favorite) "Quitar favorito" else "Favorito") } },
                    state = rememberTooltipState()
                ) {
                    IconButton(
                        onClick = {
                            haptics.confirm()
                            onToggleFavorite()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("detail_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (cipher.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "Favorito",
                            tint = if (cipher.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.graphicsLayer {
                                scaleX = starScale
                                scaleY = starScale
                            }
                        )
                    }
                }

                if (quickCopy != null) {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onCopy(quickCopy.first, quickCopy.second, quickCopy.third)
                        },
                        shape = CircleShape,
                        modifier = Modifier.testTag("detail_toolbar_copy_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copiar")
                    }
                }

                if (!cipher.isDeleted) {
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                        tooltip = { PlainTooltip { Text("Editar") } },
                        state = rememberTooltipState()
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                haptics.tap()
                                onEdit()
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Editar")
                        }
                    }
                } else {
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                        tooltip = { PlainTooltip { Text("Restaurar") } },
                        state = rememberTooltipState()
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                haptics.confirm()
                                onRestore()
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("restore_cipher_button")
                        ) {
                            Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restaurar")
                        }
                    }
                }

                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text(if (cipher.isDeleted) "Borrar para siempre" else "Mover a papelera") } },
                    state = rememberTooltipState()
                ) {
                    IconButton(
                        onClick = {
                            haptics.heavy()
                            confirmDeleteDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_cipher_button")
                    ) {
                        Icon(
                            imageVector = if (cipher.isDeleted) Icons.Rounded.DeleteForever else Icons.Rounded.Delete,
                            contentDescription = if (cipher.isDeleted) "Borrar para siempre" else "Mover a papelera",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyFieldRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
    testTag: String? = null
) {
    val haptics = rememberHapticController()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.confirm()
                onCopy()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        AnimatedCopyIconButton(
            onCopy = onCopy,
            contentDescription = "Copiar $label",
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun RevealSecretRow(
    label: String,
    value: String,
    onCopy: () -> Unit,
    defaultRevealed: Boolean = false
) {
    val haptics = rememberHapticController()
    var revealed by remember(value) { mutableStateOf(defaultRevealed) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.confirm()
                onCopy()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            AnimatedContent(
                targetState = if (revealed) value else "••••••••••••",
                transitionSpec = { M3Transitions.simpleFadeTransform() },
                label = "secretReveal_$label"
            ) { textVal ->
                Text(
                    text = textVal,
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (revealed) 6 else 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = {
                haptics.tap()
                revealed = !revealed
            }
        ) {
            Icon(
                imageVector = if (revealed) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = if (revealed) "Ocultar $label" else "Mostrar $label"
            )
        }
        AnimatedCopyIconButton(
            onCopy = onCopy,
            contentDescription = "Copiar $label",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CipherRecentActivitySection(
    logs: List<ActivityLogEntry>,
    onViewAllActivity: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("detail_recent_activity_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Historial reciente",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (onViewAllActivity != null) {
                    TextButton(
                        onClick = {
                            haptics.tap()
                            onViewAllActivity()
                        },
                        modifier = Modifier.testTag("detail_view_all_activity_button")
                    ) {
                        Text("Ver todo")
                    }
                }
            }

            logs.forEachIndexed { idx, entry ->
                if (idx > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val visual = activityVisualFor(entry)
                val timestampLabel = remember(entry.timestampMs) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(entry.timestampMs))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = visual.containerColor,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = visual.icon,
                                contentDescription = null,
                                tint = visual.iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (entry.isOfflineQueued) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "En cola offline",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
