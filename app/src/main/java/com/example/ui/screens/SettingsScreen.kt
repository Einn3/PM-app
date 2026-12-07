package com.example.ui.screens

import android.os.Build
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.crypto.BiometricHelper
import com.example.data.local.AppPreferences
import com.example.data.model.AutoLockOption
import com.example.data.model.ClipboardTimeoutOption
import com.example.data.model.ServerSession
import com.example.data.model.ThemeMode
import com.example.data.model.VaultFolder
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalBottomNavInset
import com.example.ui.theme.ScallopShape
import com.example.ui.theme.bouncyPress
import com.example.ui.theme.rememberHapticController
import com.example.ui.theme.staggeredEntrance
import java.nio.charset.StandardCharsets
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    session: ServerSession,
    preferences: AppPreferences,
    folders: List<VaultFolder>,
    onSyncNow: () -> Unit,
    onLockVault: () -> Unit,
    onSignOut: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onAutoLockChange: (AutoLockOption) -> Unit,
    onClipboardTimeoutChange: (ClipboardTimeoutOption) -> Unit,
    onShowFaviconsChange: (Boolean) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBlockScreenshotsChange: (Boolean) -> Unit = {},
    onBiometricChange: (Boolean) -> Unit = {},
    onExportJson: () -> String = { "{}" },
    onExportCsv: () -> String = { "" },
    onImportBackup: (String) -> Unit = {},
    onBackupFeedback: (String) -> Unit = {},
    activityLogCount: Int = 0,
    onOpenActivityLog: () -> Unit = {},
    onBackupExported: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = rememberHapticController()
    var showFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var pendingExportFormat by remember { mutableStateOf<String?>(null) }

    val biometricHardwareReady = remember(context) {
        BiometricHelper.canAuthenticate(context) && BiometricHelper.findFragmentActivity(context) != null
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val payload = onExportJson()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(StandardCharsets.UTF_8))
            } ?: error("No se pudo abrir el archivo de destino.")
        }.onSuccess {
            onBackupExported("JSON")
            onBackupFeedback("Bóveda exportada en JSON")
        }.onFailure { err ->
            onBackupFeedback(err.message ?: "Error al exportar JSON")
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val payload = onExportCsv()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(payload.toByteArray(StandardCharsets.UTF_8))
            } ?: error("No se pudo abrir el archivo de destino.")
        }.onSuccess {
            onBackupExported("CSV")
            onBackupFeedback("Bóveda exportada en CSV")
        }.onFailure { err ->
            onBackupFeedback(err.message ?: "Error al exportar CSV")
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use {
                it.readText()
            } ?: error("No se pudo leer el archivo seleccionado.")
        }.onSuccess { text ->
            onImportBackup(text)
        }.onFailure { err ->
            onBackupFeedback(err.message ?: "Error al leer el archivo")
        }
    }

    if (pendingExportFormat != null) {
        val fmt = pendingExportFormat!!
        AlertDialog(
            onDismissRequest = { pendingExportFormat = null },
            title = { Text("Exportar bóveda ($fmt)") },
            text = {
                Text(
                    "El archivo $fmt se guardará sin cifrar para que puedas respaldarlo o moverlo a otro gestor. Guárdalo en un lugar seguro y bórralo cuando termines."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        pendingExportFormat = null
                        if (fmt == "JSON") {
                            exportJsonLauncher.launch("trazos-respaldo.json")
                        } else {
                            exportCsvLauncher.launch("trazos-respaldo.csv")
                        }
                    },
                    shape = CircleShape
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tap()
                        pendingExportFormat = null
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showFolderDialog) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFolderDialog = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Tus carpetas",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("Nueva carpeta") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(
                        onClick = {
                            if (newFolderName.isNotBlank()) {
                                haptics.confirm()
                                onCreateFolder(newFolderName)
                                newFolderName = ""
                            }
                        },
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Crear carpeta")
                    }
                }
                if (folders.isEmpty()) {
                    Text(
                        text = "Aún no tienes carpetas creadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    folders.forEach { folder ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                                }
                                IconButton(
                                    onClick = {
                                        haptics.heavy()
                                        onDeleteFolder(folder.id)
                                    }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar carpeta")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Cerrar sesión") },
            text = { Text("Tus claves seguirán a salvo en tu nube, pero se quitarán de este teléfono.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.heavy()
                        showSignOutDialog = false
                        onSignOut()
                    }
                ) {
                    Text("Salir", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tap()
                        showSignOutDialog = false
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    val lastSyncLabel = remember(session.lastSyncEpochMs) {
        if (session.lastSyncEpochMs <= 0L) "Sin actualizar aún"
        else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(session.lastSyncEpochMs))
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bottomInset = LocalBottomNavInset.current +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(scrollBehavior.nestedScrollConnection)
    ) {
        MediumTopAppBar(
            title = {
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            scrollBehavior = scrollBehavior,
            windowInsets = WindowInsets.statusBars,
            colors = TopAppBarDefaults.mediumTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomInset + 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
            ) {
                // Account Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier
                        .staggeredEntrance(1)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                color = if (session.isDemoMode) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                shape = ScallopShape(lobes = 8, depthFraction = 0.08f),
                                modifier = Modifier.size(50.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = if (session.isDemoMode) MaterialTheme.colorScheme.secondary else EmeraldSuccess
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (session.isDemoMode) "Vista previa con ejemplos" else "Conectado a tu nube",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = session.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Text(
                            text = "${session.serverUrl}\nActualizado: $lastSyncLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val syncInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    onSyncNow()
                                },
                                shape = CircleShape,
                                interactionSource = syncInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .bouncyPress(syncInteraction)
                                    .testTag("settings_sync_button")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Actualizar")
                            }
                            val foldersInteraction = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = {
                                    haptics.tap()
                                    showFolderDialog = true
                                },
                                shape = CircleShape,
                                interactionSource = foldersInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .bouncyPress(foldersInteraction)
                                    .testTag("settings_folders_button")
                            ) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Carpetas (${folders.size})")
                            }
                        }
                    }
                }
            }

            // Activity Log Card
            item {
                val activityInteraction = remember { MutableInteractionSource() }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .staggeredEntrance(1)
                        .fillMaxWidth()
                        .bouncyPress(activityInteraction)
                        .clickable(
                            interactionSource = activityInteraction,
                            indication = null,
                            onClick = {
                                haptics.tap()
                                onOpenActivityLog()
                            }
                        )
                        .testTag("settings_activity_log_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Registro de actividad",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (activityLogCount == 0) {
                                    "Historial de accesos, cambios y sincronizaciones"
                                } else {
                                    "$activityLogCount evento(s) registrados localmente"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Abrir registro de actividad",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Security Preferences
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .staggeredEntrance(2)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Privacidad y comodidad", style = MaterialTheme.typography.titleMedium)

                        Text(
                            text = "Cerrar automáticamente al salir de la app",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AutoLockOption.entries.forEach { option ->
                                FilterChip(
                                    selected = preferences.autoLock == option,
                                    onClick = {
                                        haptics.tap()
                                        onAutoLockChange(option)
                                    },
                                    label = {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    shape = CircleShape
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Text(
                            text = "Borrar contraseñas copiadas tras",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ClipboardTimeoutOption.entries.forEach { option ->
                                FilterChip(
                                    selected = preferences.clipboardTimeout == option,
                                    onClick = {
                                        haptics.tap()
                                        onClipboardTimeoutChange(option)
                                    },
                                    label = {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    shape = CircleShape
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Logotipos de páginas web", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "Muestra los iconos de cada sitio en tu lista",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.showFavicons,
                                onCheckedChange = { checked ->
                                    haptics.tap()
                                    onShowFaviconsChange(checked)
                                }
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text("Desbloqueo biométrico", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = if (biometricHardwareReady) {
                                            "Abre la bóveda con huella o rostro"
                                        } else {
                                            "Configura biometría en los ajustes de tu teléfono"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = preferences.biometricEnabled,
                                enabled = biometricHardwareReady || preferences.biometricEnabled,
                                onCheckedChange = { checked ->
                                    haptics.tap()
                                    if (!checked) {
                                        onBiometricChange(false)
                                    } else {
                                        val activity = BiometricHelper.findFragmentActivity(context)
                                        if (activity != null) {
                                            BiometricHelper.authenticate(
                                                activity = activity,
                                                title = "Activar desbloqueo biométrico",
                                                subtitle = "Confirma tu identidad para activar la biometría",
                                                negativeText = "Cancelar",
                                                onSuccess = {
                                                    haptics.confirm()
                                                    onBiometricChange(true)
                                                },
                                                onError = { msg -> onBackupFeedback(msg) }
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("settings_biometric_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ScreenshotMonitor,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text("Proteger contra capturas", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "Bloquea capturas y vista previa en recientes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = preferences.blockScreenshots,
                                onCheckedChange = { checked ->
                                    haptics.tap()
                                    onBlockScreenshotsChange(checked)
                                },
                                modifier = Modifier.testTag("settings_screenshot_switch")
                            )
                        }
                    }
                }
            }

            // Autocompletado y passkeys
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .staggeredEntrance(3)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Autocompletado y passkeys", style = MaterialTheme.typography.titleMedium)

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptics.tap()
                                        runCatching {
                                            val intent = Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(intent)
                                        }.onFailure {
                                            onBackupFeedback("No se pudo abrir los ajustes de autocompletado")
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Autocompletado", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "Rellena usuarios y contraseñas en otras apps",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptics.tap()
                                        runCatching {
                                            val intent = Intent(Settings.ACTION_CREDENTIAL_PROVIDER).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            context.startActivity(intent)
                                        }.onFailure {
                                            onBackupFeedback("No se pudo abrir los ajustes de passkeys")
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Passkeys", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "Crea y usa passkeys desde Trazos",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Appearance Material 3 Expressive
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .staggeredEntrance(3)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Estilo y color", style = MaterialTheme.typography.titleMedium)
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = preferences.themeMode == mode,
                                    onClick = {
                                        haptics.tap()
                                        onThemeModeChange(mode)
                                    },
                                    label = {
                                        Text(
                                            text = mode.label,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    shape = CircleShape
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Colores de tu fondo (Material You)", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = "Combina la app con los tonos de tu teléfono",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = preferences.dynamicColor,
                                    onCheckedChange = { checked ->
                                        haptics.tap()
                                        onDynamicColorChange(checked)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Backup & Import Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .staggeredEntrance(3)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Respaldo e importación", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Exporta tus claves en formato compatible con Bitwarden o importa un respaldo JSON / CSV.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    haptics.tap()
                                    pendingExportFormat = "JSON"
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_export_json_button")
                            ) {
                                Text("Exportar JSON")
                            }
                            FilledTonalButton(
                                onClick = {
                                    haptics.tap()
                                    pendingExportFormat = "CSV"
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_export_csv_button")
                            ) {
                                Text("Exportar CSV")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                haptics.tap()
                                importBackupLauncher.launch(
                                    arrayOf("application/json", "text/csv", "text/comma-separated-values", "text/plain", "*/*")
                                )
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_import_backup_button")
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Importar bóveda (JSON / CSV)")
                        }
                    }
                }
            }

            // Session actions
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.staggeredEntrance(4)
                ) {
                    val lockInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onLockVault()
                        },
                        shape = CircleShape,
                        interactionSource = lockInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .bouncyPress(lockInteraction)
                            .testTag("settings_lock_button")
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bloquear ahora")
                    }

                    val signOutInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            haptics.heavy()
                            showSignOutDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        shape = CircleShape,
                        interactionSource = signOutInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .bouncyPress(signOutInteraction)
                            .testTag("settings_signout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cerrar sesión")
                    }
                }
            }
        }
        }
    }
}
