package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityAction
import com.example.data.local.ActivityCategory
import com.example.data.model.ActivityLogEntry
import com.example.data.model.ActivityLogFilter
import com.example.ui.components.EmptyVaultState
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.rememberHapticController
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityLogScreen(
    logs: List<ActivityLogEntry>,
    existingCipherIds: Set<String>,
    onBack: () -> Unit,
    onOpenCipher: (String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController()
    var selectedFilter by remember { mutableStateOf(ActivityLogFilter.ALL) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filteredLogs = remember(logs, selectedFilter) {
        when (selectedFilter) {
            ActivityLogFilter.ALL -> logs
            ActivityLogFilter.CREDENTIALS -> logs.filter {
                it.category == ActivityCategory.CREDENTIAL ||
                    it.category == ActivityCategory.FOLDER ||
                    it.category == ActivityCategory.BACKUP
            }
            ActivityLogFilter.AUTH -> logs.filter { it.category == ActivityCategory.AUTH }
            ActivityLogFilter.SYNC -> logs.filter { it.category == ActivityCategory.SYNC }
        }
    }

    val groupedLogs = remember(filteredLogs) {
        groupActivityByDay(filteredLogs)
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Limpiar registro de actividad") },
            text = {
                Text("Se borrará el historial local de modificaciones, inicios de sesión y sincronizaciones en este teléfono.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.heavy()
                        showClearDialog = false
                        onClearLogs()
                    },
                    modifier = Modifier.testTag("activity_clear_confirm_button")
                ) {
                    Text("Limpiar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tap()
                        showClearDialog = false
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(scrollBehavior.nestedScrollConnection)
    ) {
        MediumTopAppBar(
            title = {
                Text(
                    text = "Registro de actividad",
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = { PlainTooltip { Text("Volver") } },
                    state = rememberTooltipState()
                ) {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onBack()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("activity_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                }
            },
            actions = {
                if (logs.isNotEmpty()) {
                    TooltipBox(
                        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                        tooltip = { PlainTooltip { Text("Limpiar historial") } },
                        state = rememberTooltipState()
                    ) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                showClearDialog = true
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("activity_clear_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Limpiar historial")
                        }
                    }
                }
            },
            scrollBehavior = scrollBehavior,
            windowInsets = WindowInsets.statusBars,
            colors = TopAppBarDefaults.mediumTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ActivityLogFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = {
                        haptics.tap()
                        selectedFilter = filter
                    },
                    label = {
                        Text(
                            text = filter.label,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    shape = CircleShape,
                    modifier = Modifier.testTag("activity_filter_${filter.name.lowercase()}")
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (filteredLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = navBottom + 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyVaultState(
                        title = "Sin actividad registrada",
                        subtitle = if (selectedFilter == ActivityLogFilter.ALL) {
                            "Aquí verás modificaciones a tus credenciales, accesos y eventos de sincronización."
                        } else {
                            "No hay eventos recientes en la categoría \"${selectedFilter.label}\"."
                        }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 8.dp,
                        bottom = navBottom + 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxSize()
                ) {
                    groupedLogs.forEach { (dayLabel, dayItems) ->
                        item(key = "header_$dayLabel") {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                            )
                        }

                        items(dayItems, key = { it.id }, contentType = { "activity_row" }) { entry ->
                            val canOpenCipher = entry.cipherId != null && entry.cipherId in existingCipherIds
                            ActivityLogCard(
                                entry = entry,
                                canOpenCipher = canOpenCipher,
                                onOpenCipher = {
                                    entry.cipherId?.let(onOpenCipher)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogCard(
    entry: ActivityLogEntry,
    canOpenCipher: Boolean,
    onOpenCipher: () -> Unit
) {
    val haptics = rememberHapticController()
    val visual = activityVisualFor(entry)
    val timeLabel = remember(entry.timestampMs) {
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(entry.timestampMs))
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canOpenCipher) {
                    Modifier.clickable {
                        haptics.tap()
                        onOpenCipher()
                    }
                } else Modifier
            )
            .testTag("activity_item_${entry.action.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = visual.containerColor,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = null,
                        tint = visual.iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (entry.detail.isNotBlank()) {
                    Text(
                        text = entry.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val hasStatusPill = !entry.isSuccess || entry.isOfflineQueued || canOpenCipher
                if (hasStatusPill) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!entry.isSuccess) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "Error",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        } else if (entry.isOfflineQueued) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "En cola offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        if (canOpenCipher) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                shape = CircleShape
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = entry.cipherName?.takeIf { it.isNotBlank() } ?: "Abrir credencial",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class ActivityVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val iconTint: Color
)

@Composable
internal fun activityVisualFor(entry: ActivityLogEntry): ActivityVisual {
    if (!entry.isSuccess) {
        return ActivityVisual(
            icon = if (entry.action == ActivityAction.SYNC_FAILED) Icons.Rounded.CloudOff else Icons.Rounded.ErrorOutline,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            iconTint = MaterialTheme.colorScheme.onErrorContainer
        )
    }
    return when (entry.action) {
        ActivityAction.LOGIN_SUCCESS,
        ActivityAction.UNLOCK_PASSWORD -> ActivityVisual(
            icon = Icons.Rounded.LockOpen,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer
        )
        ActivityAction.UNLOCK_BIOMETRIC -> ActivityVisual(
            icon = Icons.Rounded.Fingerprint,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer
        )
        ActivityAction.LOGIN_2FA_REQUIRED -> ActivityVisual(
            icon = Icons.Rounded.Key,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer
        )
        ActivityAction.DEMO_STARTED -> ActivityVisual(
            icon = Icons.Rounded.History,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer
        )
        ActivityAction.LOCK_VAULT -> ActivityVisual(
            icon = Icons.Rounded.Lock,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ActivityAction.CIPHER_CREATED -> ActivityVisual(
            icon = Icons.Rounded.AddCircleOutline,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = EmeraldSuccess
        )
        ActivityAction.CIPHER_UPDATED -> ActivityVisual(
            icon = Icons.Rounded.Edit,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer
        )
        ActivityAction.CIPHER_FAVORITED -> ActivityVisual(
            icon = Icons.Rounded.Star,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer
        )
        ActivityAction.CIPHER_UNFAVORITED -> ActivityVisual(
            icon = Icons.Rounded.StarBorder,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ActivityAction.CIPHER_SOFT_DELETED -> ActivityVisual(
            icon = Icons.Rounded.DeleteOutline,
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            iconTint = MaterialTheme.colorScheme.onErrorContainer
        )
        ActivityAction.CIPHER_RESTORED -> ActivityVisual(
            icon = Icons.Rounded.RestoreFromTrash,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer
        )
        ActivityAction.CIPHER_HARD_DELETED -> ActivityVisual(
            icon = Icons.Rounded.DeleteForever,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            iconTint = MaterialTheme.colorScheme.onErrorContainer
        )
        ActivityAction.ATTACHMENT_UPLOADED -> ActivityVisual(
            icon = Icons.Rounded.AttachFile,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer
        )
        ActivityAction.ATTACHMENT_DELETED -> ActivityVisual(
            icon = Icons.Rounded.DeleteOutline,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ActivityAction.FOLDER_CREATED,
        ActivityAction.FOLDER_DELETED -> ActivityVisual(
            icon = Icons.Rounded.Folder,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer
        )
        ActivityAction.SYNC_COMPLETED -> ActivityVisual(
            icon = Icons.Rounded.CloudDone,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = EmeraldSuccess
        )
        ActivityAction.CONFLICT_RESOLVED -> ActivityVisual(
            icon = Icons.AutoMirrored.Rounded.MergeType,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            iconTint = MaterialTheme.colorScheme.onTertiaryContainer
        )
        ActivityAction.BACKUP_EXPORTED,
        ActivityAction.BACKUP_IMPORTED -> ActivityVisual(
            icon = Icons.Rounded.UploadFile,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            iconTint = MaterialTheme.colorScheme.onSecondaryContainer
        )
        else -> ActivityVisual(
            icon = Icons.Rounded.Sync,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun groupActivityByDay(entries: List<ActivityLogEntry>): List<Pair<String, List<ActivityLogEntry>>> {
    if (entries.isEmpty()) return emptyList()
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)

    val cal = Calendar.getInstance()
    val grouped = linkedMapOf<String, MutableList<ActivityLogEntry>>()
    for (entry in entries) {
        cal.timeInMillis = entry.timestampMs
        val label = when {
            isSameDay(cal, today) -> "Hoy"
            isSameDay(cal, yesterday) -> "Ayer"
            else -> dateFormat.format(Date(entry.timestampMs))
        }
        grouped.getOrPut(label) { mutableListOf() }.add(entry)
    }
    return grouped.entries.map { it.key to it.value }
}

private fun isSameDay(a: Calendar, b: Calendar): Boolean =
    a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
