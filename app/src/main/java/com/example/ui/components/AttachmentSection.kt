package com.example.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PendingAttachment
import com.example.data.model.VaultAttachment
import com.example.data.repository.VaultRepository
import com.example.ui.theme.rememberHapticController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

@Composable
fun CipherAttachmentsSection(
    attachments: List<VaultAttachment>,
    isDeleted: Boolean,
    isBusy: Boolean,
    onUploadAttachment: (fileName: String, bytes: ByteArray) -> Unit,
    onDownloadAttachment: (VaultAttachment, onDecrypted: (ByteArray) -> Unit) -> Unit,
    onDeleteAttachment: (String) -> Unit,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHapticController()

    var pendingDownloadTarget by remember { mutableStateOf<VaultAttachment?>(null) }
    var pendingDownloadBytes by remember { mutableStateOf<ByteArray?>(null) }
    var confirmDeleteAttachment by remember { mutableStateOf<VaultAttachment?>(null) }

    val pickAttachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            readSafAttachment(context, uri)
                .onSuccess { picked ->
                    onUploadAttachment(picked.fileName, picked.bytes)
                }
                .onFailure { err ->
                    onFeedback(err.message ?: "No se pudo leer el archivo seleccionado")
                }
        }
    }

    val saveAttachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val bytes = pendingDownloadBytes
        pendingDownloadBytes = null
        pendingDownloadTarget = null
        if (uri == null || bytes == null) return@rememberLauncherForActivityResult
        scope.launch {
            writeSafAttachment(context, uri, bytes)
                .onSuccess {
                    haptics.confirm()
                    onFeedback("Archivo descifrado y guardado")
                }
                .onFailure { err ->
                    onFeedback(err.message ?: "No se pudo guardar el archivo")
                }
        }
    }

    if (confirmDeleteAttachment != null) {
        val target = confirmDeleteAttachment!!
        AlertDialog(
            onDismissRequest = { confirmDeleteAttachment = null },
            title = { Text("Eliminar archivo adjunto") },
            text = {
                Text("\"${target.fileName}\" se eliminará permanentemente de este elemento.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.heavy()
                        confirmDeleteAttachment = null
                        onDeleteAttachment(target.id)
                    }
                ) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tap()
                        confirmDeleteAttachment = null
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier.fillMaxWidth()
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
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (attachments.isEmpty()) "Archivos adjuntos"
                        else "Archivos adjuntos (${attachments.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            if (attachments.isEmpty()) {
                Text(
                    text = "Adjunta certificados, copias de seguridad o documentos cifrados (máx. 10 MB).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                attachments.forEachIndexed { idx, att ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attachment_row_${att.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = attachmentIconForName(att.fileName),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(9.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = att.fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = att.sizeName.ifBlank { formatReadableBytes(att.sizeBytes) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onDownloadAttachment(att) { decrypted ->
                                    pendingDownloadTarget = att
                                    pendingDownloadBytes = decrypted
                                    saveAttachmentLauncher.launch(att.fileName)
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("attachment_download_${att.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Descargar ${att.fileName}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!isDeleted) {
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    confirmDeleteAttachment = att
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("attachment_delete_${att.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Eliminar ${att.fileName}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            if (!isDeleted) {
                FilledTonalButton(
                    onClick = {
                        haptics.tap()
                        pickAttachmentLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = !isBusy,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_add_attachment_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (attachments.isEmpty()) "Adjuntar archivo cifrado" else "Subir otro archivo")
                }
            }
        }
    }
}

@Composable
fun EditorAttachmentsSection(
    existingAttachments: List<VaultAttachment>,
    pendingAttachments: List<PendingAttachment>,
    onAddPending: (PendingAttachment) -> Unit,
    onRemovePending: (Int) -> Unit,
    onDeleteExisting: ((String) -> Unit)? = null,
    onFeedback: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHapticController()

    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            readSafAttachment(context, uri)
                .onSuccess { picked ->
                    haptics.confirm()
                    onAddPending(picked)
                }
                .onFailure { err ->
                    onFeedback(err.message ?: "No se pudo adjuntar el archivo")
                }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AttachFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Archivos adjuntos", style = MaterialTheme.typography.titleSmall)
            }

            if (existingAttachments.isEmpty() && pendingAttachments.isEmpty()) {
                Text(
                    text = "Se cifran en tu dispositivo antes de guardarse (máx. 10 MB).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            existingAttachments.forEach { att ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = attachmentIconForName(att.fileName),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = att.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = att.sizeName.ifBlank { formatReadableBytes(att.sizeBytes) },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onDeleteExisting != null) {
                        IconButton(onClick = {
                            haptics.tap()
                            onDeleteExisting(att.id)
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Eliminar ${att.fileName}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            pendingAttachments.forEachIndexed { idx, pending ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = attachmentIconForName(pending.fileName),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pending.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatReadableBytes(pending.bytes.size.toLong())} · Pendiente de subir",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = {
                        haptics.tap()
                        onRemovePending(idx)
                    }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Quitar ${pending.fileName}")
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    haptics.tap()
                    pickLauncher.launch(arrayOf("*/*"))
                },
                shape = CircleShape,
                modifier = Modifier.testTag("editor_add_attachment_button")
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Adjuntar archivo")
            }
        }
    }
}

suspend fun readSafAttachment(context: Context, uri: Uri): Result<PendingAttachment> =
    withContext(Dispatchers.IO) {
        runCatching {
            var displayName = ""
            var reportedSize = -1L

            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx).orEmpty()
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }

            if (reportedSize > VaultRepository.MAX_ATTACHMENT_BYTES) {
                throw IllegalArgumentException("El archivo supera el límite de 10 MB.")
            }

            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(16 * 1024)
                val out = ByteArrayOutputStream(
                    reportedSize.takeIf { it in 1L..VaultRepository.MAX_ATTACHMENT_BYTES }?.toInt() ?: 32 * 1024
                )
                var total = 0
                while (true) {
                    val read = stream.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > VaultRepository.MAX_ATTACHMENT_BYTES) {
                        throw IllegalArgumentException("El archivo supera el límite de 10 MB.")
                    }
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")

            if (bytes.isEmpty()) {
                throw IllegalArgumentException("El archivo seleccionado está vacío.")
            }

            val cleanName = displayName.trim().ifBlank { "archivo_${System.currentTimeMillis()}.bin" }
            PendingAttachment(fileName = cleanName, bytes = bytes)
        }
    }

suspend fun writeSafAttachment(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> =
    withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("No se pudo abrir el destino para guardar el archivo.")
        }
    }

private fun attachmentIconForName(fileName: String): ImageVector {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
    return when (ext) {
        "pdf" -> Icons.Rounded.PictureAsPdf
        "png", "jpg", "jpeg", "webp", "gif", "heic" -> Icons.Rounded.Image
        "pem", "key", "pub", "crt", "cer", "p12", "pfx" -> Icons.Rounded.Key
        "zip", "tar", "gz", "7z", "rar" -> Icons.Rounded.FolderZip
        "txt", "md", "json", "csv", "log", "env", "conf", "yaml", "yml" -> Icons.Rounded.Description
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
}

private fun formatReadableBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
