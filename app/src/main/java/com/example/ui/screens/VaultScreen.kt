package com.example.ui.screens

import com.example.ui.components.cipherTypeIcon
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.DockedSearchBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.crypto.TotpGenerator
import com.example.data.model.ActivityLogEntry
import com.example.data.model.CipherType
import com.example.data.model.ServerSession
import com.example.data.model.VaultAttachment
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFilter
import com.example.ui.VaultUiState
import com.example.ui.components.AnimatedCopyIconButton
import com.example.ui.components.CipherAvatar
import com.example.ui.components.EmptyVaultState
import com.example.ui.components.WorkerBadgePill
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalBottomNavInset
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.bouncyPress
import com.example.ui.theme.rememberHapticController
import java.net.URI
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun VaultScreen(
    session: ServerSession,
    state: VaultUiState,
    showFavicons: Boolean,
    isExpandedScreen: Boolean,
    onSearchChange: (String) -> Unit,
    onFilterChange: (VaultFilter) -> Unit,
    onFolderChange: (String?) -> Unit,
    onSelectCipher: (VaultCipher) -> Unit,
    onCopyPassword: (VaultCipher) -> Unit,
    onCopyTotp: (VaultCipher) -> Unit,
    onSync: () -> Unit,
    onLock: () -> Unit,
    onCreateNew: (CipherType) -> Unit,
    onEditCipher: (VaultCipher) -> Unit,
    onToggleFavorite: (VaultCipher) -> Unit,
    onSoftDelete: (String) -> Unit,
    onRestore: (String) -> Unit,
    onHardDelete: (String) -> Unit,
    onCopyValue: (String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onScanQrToCreate: () -> Unit = {},
    isAttachmentBusy: Boolean = false,
    onUploadAttachment: (cipherId: String, fileName: String, bytes: ByteArray) -> Unit = { _, _, _ -> },
    onDownloadAttachment: (cipherId: String, VaultAttachment, onDecrypted: (ByteArray) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteAttachment: (cipherId: String, attachmentId: String) -> Unit = { _, _ -> },
    onAttachmentFeedback: (String) -> Unit = {},
    observeCipherActivity: (String) -> Flow<List<ActivityLogEntry>> = { emptyFlow() },
    onOpenActivityLog: () -> Unit = {}
) {
    val host = remember(session.serverUrl) {
        runCatching { URI(session.serverUrl).host ?: session.serverUrl }.getOrDefault(session.serverUrl)
    }

    val spinAngle: () -> Float = rememberSyncSpinAngle(isSyncing = state.isSyncing)

    val selectedCipher = remember(state.selectedCipherId, state.ciphers) {
        state.ciphers.firstOrNull { it.id == state.selectedCipherId }
    }

    val bottomNavInset = LocalBottomNavInset.current
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val haptics = rememberHapticController()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (isExpandedScreen) {
            Row(modifier = Modifier.fillMaxSize()) {
                VaultListPane(
                    host = host,
                    session = session,
                    state = state,
                    showFavicons = showFavicons,
                    spinAngle = spinAngle,
                    onSearchChange = onSearchChange,
                    onFilterChange = onFilterChange,
                    onFolderChange = onFolderChange,
                    onSelectCipher = onSelectCipher,
                    onCopyPassword = onCopyPassword,
                    onCopyTotp = onCopyTotp,
                    onSync = onSync,
                    onLock = onLock,
                    onEditCipher = onEditCipher,
                    onToggleFavorite = onToggleFavorite,
                    onSoftDelete = onSoftDelete,
                    onRestore = onRestore,
                    onCopyValue = onCopyValue,
                    onScanQrToCreate = onScanQrToCreate,
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                )
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                ) {
                    AnimatedContent(
                        targetState = selectedCipher,
                        transitionSpec = { M3Transitions.fadeThroughTransform() },
                        label = "detailSplitPaneAnim"
                    ) { cipher ->
                        if (cipher != null) {
                            val cipherLogs by remember(cipher.id) {
                                observeCipherActivity(cipher.id)
                            }.collectAsStateWithLifecycle(initialValue = emptyList())
                            CipherDetailContent(
                                cipher = cipher,
                                folderName = state.folders.firstOrNull { it.id == cipher.folderId }?.name,
                                serverUrl = session.serverUrl,
                                showFavicons = showFavicons,
                                isDemoMode = session.isDemoMode,
                                onEdit = { onEditCipher(cipher) },
                                onToggleFavorite = { onToggleFavorite(cipher) },
                                onSoftDelete = { onSoftDelete(cipher.id) },
                                onRestore = { onRestore(cipher.id) },
                                onHardDelete = { onHardDelete(cipher.id) },
                                onCopy = onCopyValue,
                                isAttachmentBusy = isAttachmentBusy,
                                onUploadAttachment = { fileName, bytes ->
                                    onUploadAttachment(cipher.id, fileName, bytes)
                                },
                                onDownloadAttachment = { att, onDecrypted ->
                                    onDownloadAttachment(cipher.id, att, onDecrypted)
                                },
                                onDeleteAttachment = { attId ->
                                    onDeleteAttachment(cipher.id, attId)
                                },
                                onAttachmentFeedback = onAttachmentFeedback,
                                activityLogs = cipherLogs,
                                onViewAllActivity = onOpenActivityLog
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                EmptyVaultState(
                                    title = "Elige una cuenta",
                                    subtitle = "Toca cualquiera de tus tarjetas de la izquierda para ver o copiar sus datos."
                                )
                            }
                        }
                    }
                }
            }
        } else {
            VaultListPane(
                host = host,
                session = session,
                state = state,
                showFavicons = showFavicons,
                spinAngle = spinAngle,
                onSearchChange = onSearchChange,
                onFilterChange = onFilterChange,
                onFolderChange = onFolderChange,
                onSelectCipher = onSelectCipher,
                onCopyPassword = onCopyPassword,
                onCopyTotp = onCopyTotp,
                onSync = onSync,
                onLock = onLock,
                onEditCipher = onEditCipher,
                onToggleFavorite = onToggleFavorite,
                onSoftDelete = onSoftDelete,
                onRestore = onRestore,
                onCopyValue = onCopyValue,
                onScanQrToCreate = onScanQrToCreate,
                modifier = Modifier.fillMaxSize()
            )
        }

        val fabInteraction = remember { MutableInteractionSource() }
        var showTypeMenu by remember { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = bottomNavInset + navBarBottomPadding + 18.dp)
        ) {
            ExtendedFloatingActionButton(
                onClick = {
                    haptics.confirm()
                    showTypeMenu = true
                },
                interactionSource = fabInteraction,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Nueva") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .bouncyPress(fabInteraction, pressedScale = 0.94f)
                    .testTag("add_cipher_fab")
            )
            DropdownMenu(
                expanded = showTypeMenu,
                onDismissRequest = { showTypeMenu = false }
            ) {
                CipherType.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        leadingIcon = { Icon(cipherTypeIcon(option), contentDescription = null) },
                        onClick = {
                            showTypeMenu = false
                            haptics.confirm()
                            onCreateNew(option)
                        },
                        modifier = Modifier.testTag("new_type_${option.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultListPane(
    host: String,
    session: ServerSession,
    state: VaultUiState,
    showFavicons: Boolean,
    spinAngle: () -> Float,
    onSearchChange: (String) -> Unit,
    onFilterChange: (VaultFilter) -> Unit,
    onFolderChange: (String?) -> Unit,
    onSelectCipher: (VaultCipher) -> Unit,
    onCopyPassword: (VaultCipher) -> Unit,
    onCopyTotp: (VaultCipher) -> Unit,
    onSync: () -> Unit,
    onLock: () -> Unit,
    onEditCipher: (VaultCipher) -> Unit,
    onToggleFavorite: (VaultCipher) -> Unit,
    onSoftDelete: (String) -> Unit,
    onRestore: (String) -> Unit,
    onCopyValue: (String, String, Boolean) -> Unit,
    onScanQrToCreate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var folderMenuExpanded by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(false) }
    var recentQueries by remember { mutableStateOf(listOf<String>()) }
    var quickSheetCipherId by remember { mutableStateOf<String?>(null) }

    val selectedFolderName = remember(state.folders, state.selectedFolderId) {
        state.folders.firstOrNull { it.id == state.selectedFolderId }?.name
    }
    val haptics = rememberHapticController()
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var headerOffsetPx by remember { mutableFloatStateOf(0f) }
    val headerHeightRef = remember { FloatArray(1) }
    var snapJob by remember { mutableStateOf<Job?>(null) }

    val isHeaderLockedExpanded = searchExpanded || folderMenuExpanded || state.filteredCiphers.isEmpty()
    val lockedExpandedState by rememberUpdatedState(isHeaderLockedExpanded)

    val isHeaderFullyCollapsed by remember {
        derivedStateOf {
            val maxCollapse = headerHeightRef[0]
            maxCollapse > 0f && headerOffsetPx <= -maxCollapse + 1f
        }
    }

    LaunchedEffect(isHeaderLockedExpanded) {
        if (isHeaderLockedExpanded && headerOffsetPx != 0f) {
            snapJob?.cancel()
            snapJob = launch {
                AnimationState(initialValue = headerOffsetPx).animateTo(
                    targetValue = 0f,
                    animationSpec = ExpressiveMotion.effectsSpring()
                ) {
                    headerOffsetPx = value
                }
            }
        }
    }

    LaunchedEffect(state.selectedFilter, state.selectedFolderId) {
        if (headerOffsetPx != 0f) {
            snapJob?.cancel()
            snapJob = launch {
                AnimationState(initialValue = headerOffsetPx).animateTo(
                    targetValue = 0f,
                    animationSpec = ExpressiveMotion.effectsSpring()
                ) {
                    headerOffsetPx = value
                }
            }
        }
    }

    val headerScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val maxCollapse = headerHeightRef[0]
                if (lockedExpandedState || maxCollapse <= 0f) return Offset.Zero
                val dy = available.y
                if (dy == 0f) return Offset.Zero

                if (snapJob?.isActive == true) {
                    snapJob?.cancel()
                }

                val current = headerOffsetPx.coerceIn(-maxCollapse, 0f)
                if (current != headerOffsetPx) {
                    headerOffsetPx = current
                }

                // Do not collapse the header if the list already fits comfortably on screen
                if (current == 0f && dy < 0f && !listState.canScrollForward && !listState.canScrollBackward) {
                    return Offset.Zero
                }

                val next = (current + dy).coerceIn(-maxCollapse, 0f)
                val consumedY = next - current
                if (consumedY != 0f) {
                    headerOffsetPx = next
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val maxCollapse = headerHeightRef[0]
                if (lockedExpandedState || maxCollapse <= 0f) return Velocity.Zero
                val current = headerOffsetPx.coerceIn(-maxCollapse, 0f)
                if (current < 0f && current > -maxCollapse) {
                    val target = when {
                        available.y > 350f -> 0f
                        available.y < -350f -> -maxCollapse
                        current > -maxCollapse * 0.5f -> 0f
                        else -> -maxCollapse
                    }
                    snapJob?.cancel()
                    snapJob = coroutineScope.launch {
                        AnimationState(initialValue = current).animateTo(
                            targetValue = target,
                            animationSpec = ExpressiveMotion.effectsSpring()
                        ) {
                            headerOffsetPx = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    BackHandler(enabled = searchExpanded) {
        searchExpanded = false
    }

    val quickSheetCipher = remember(quickSheetCipherId, state.ciphers) {
        quickSheetCipherId?.let { id -> state.ciphers.firstOrNull { it.id == id } }
    }

    if (quickSheetCipher != null) {
        CipherQuickActionsSheet(
            cipher = quickSheetCipher,
            serverUrl = session.serverUrl,
            showFavicons = showFavicons,
            isDemoMode = session.isDemoMode,
            onDismiss = { quickSheetCipherId = null },
            onCopyValue = { label, value, sensitive ->
                quickSheetCipherId = null
                onCopyValue(label, value, sensitive)
            },
            onCopyTotp = {
                quickSheetCipherId = null
                onCopyTotp(quickSheetCipher)
            },
            onToggleFavorite = {
                quickSheetCipherId = null
                onToggleFavorite(quickSheetCipher)
            },
            onEdit = {
                quickSheetCipherId = null
                onEditCipher(quickSheetCipher)
            },
            onSoftDelete = {
                quickSheetCipherId = null
                onSoftDelete(quickSheetCipher.id)
            },
            onRestore = {
                quickSheetCipherId = null
                onRestore(quickSheetCipher.id)
            }
        )
    }

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(headerScrollConnection)
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(MaterialTheme.colorScheme.background)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .then(
                    if (isHeaderFullyCollapsed) Modifier.clearAndSetSemantics {} else Modifier
                )
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val fullHeight = placeable.height
                    headerHeightRef[0] = fullHeight.toFloat()
                    val currentOffset = headerOffsetPx.coerceIn(-fullHeight.toFloat(), 0f)
                    val visibleHeight = (fullHeight + currentOffset.roundToInt()).coerceIn(0, fullHeight)
                    layout(placeable.width, visibleHeight) {
                        placeable.placeRelative(0, currentOffset.roundToInt())
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val maxCollapse = headerHeightRef[0]
                        if (maxCollapse > 0f) {
                            val progress = (-headerOffsetPx / maxCollapse).coerceIn(0f, 1f)
                            alpha = (1f - progress * 1.15f).coerceIn(0f, 1f)
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TooltipBox(
                            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                            tooltip = { PlainTooltip { Text("Escanear QR") } },
                            state = rememberTooltipState()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.tap()
                                        onScanQrToCreate()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("vault_scan_qr_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCodeScanner,
                                        contentDescription = "Escanear QR"
                                    )
                                }
                            }
                        }

                        TooltipBox(
                            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                            tooltip = { PlainTooltip { Text("Actualizar claves") } },
                            state = rememberTooltipState()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.confirm()
                                        onSync()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("sync_vault_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sync,
                                        contentDescription = stringResource(R.string.sync_now),
                                        modifier = Modifier.graphicsLayer { rotationZ = spinAngle() }
                                    )
                                }
                            }
                        }

                        TooltipBox(
                            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                            tooltip = { PlainTooltip { Text("Bloquear app") } },
                            state = rememberTooltipState()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = CircleShape
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.confirm()
                                        onLock()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("lock_vault_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = stringResource(R.string.lock_vault),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Mis claves",
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WorkerBadgePill(host = host, isDemoMode = session.isDemoMode)
            AnimatedContent(
                targetState = state.totalActiveCount,
                transitionSpec = { M3Transitions.simpleFadeTransform() },
                label = "countAnim"
            ) { count ->
                Text(
                    text = "$count guardadas",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = !state.isOnline || state.pendingSyncCount > 0
        ) {
            val isOffline = !state.isOnline
            val canTapSync = state.isOnline && state.pendingSyncCount > 0
            Surface(
                color = if (isOffline) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.tertiaryContainer
                },
                contentColor = if (isOffline) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                },
                shape = RoundedCornerShape(14.dp),
                onClick = {
                    if (canTapSync) {
                        haptics.tap()
                        onSync()
                    }
                },
                enabled = canTapSync,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .testTag("offline_sync_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isOffline) Icons.Rounded.CloudOff else Icons.Rounded.CloudQueue,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    val statusLabel = when {
                        isOffline && state.pendingSyncCount > 0 ->
                            "Sin conexión · ${state.pendingSyncCount} cambio(s) en cola local"
                        isOffline ->
                            "Sin conexión · trabajando desde caché cifrada"
                        else ->
                            "${state.pendingSyncCount} cambio(s) pendiente(s) · Toca para sincronizar"
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        DockedSearchBar(
            inputField = {
                SearchBarDefaults.InputField(
                    query = state.searchQuery,
                    onQueryChange = onSearchChange,
                    onSearch = {
                        haptics.tap()
                        val trimmed = state.searchQuery.trim()
                        if (trimmed.isNotBlank()) {
                            recentQueries = (listOf(trimmed) + recentQueries).distinct().take(5)
                        }
                        searchExpanded = false
                    },
                    expanded = searchExpanded,
                    onExpandedChange = { expanded ->
                        if (expanded != searchExpanded) haptics.tap()
                        searchExpanded = expanded
                    },
                    placeholder = { Text(stringResource(R.string.search_placeholder)) },
                    leadingIcon = {
                        if (searchExpanded) {
                            IconButton(onClick = {
                                haptics.tap()
                                searchExpanded = false
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Cerrar búsqueda")
                            }
                        } else {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        }
                    },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = state.searchQuery.isNotEmpty(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            IconButton(onClick = {
                                haptics.tap()
                                onSearchChange("")
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    modifier = Modifier.testTag("vault_search_input")
                )
            },
            expanded = searchExpanded,
            onExpandedChange = { searchExpanded = it },
            shape = RoundedCornerShape(28.dp),
            colors = SearchBarDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            if (state.searchQuery.isBlank()) {
                val suggestions = recentQueries.ifEmpty {
                    state.ciphers.filter { !it.isDeleted }.take(4).map { it.name }
                }
                if (suggestions.isNotEmpty()) {
                    Text(
                        text = if (recentQueries.isNotEmpty()) "Búsquedas recientes" else "Sugerencias rápidas",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    suggestions.forEach { queryText ->
                        ListItem(
                            headlineContent = { Text(queryText) },
                            leadingContent = {
                                Icon(
                                    imageVector = if (recentQueries.isNotEmpty()) Icons.Rounded.History else Icons.Rounded.Search,
                                    contentDescription = null
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                haptics.tap()
                                onSearchChange(queryText)
                            }
                        )
                    }
                }
            } else {
                val instantMatches = state.filteredCiphers.take(4)
                if (instantMatches.isEmpty()) {
                    Text(
                        text = "Sin resultados para \"${state.searchQuery}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    instantMatches.forEach { match ->
                        ListItem(
                            headlineContent = {
                                Text(match.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text(match.primarySubtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingContent = {
                                CipherAvatar(
                                    cipher = match,
                                    serverUrl = session.serverUrl,
                                    showFavicons = showFavicons,
                                    isDemoMode = session.isDemoMode,
                                    size = 38.dp
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                haptics.tap()
                                recentQueries = (listOf(match.name) + recentQueries).distinct().take(5)
                                searchExpanded = false
                                onSelectCipher(match)
                            }
                        )
                    }
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val primaryFilters = listOf(VaultFilter.ALL, VaultFilter.FAVORITES)
            val secondaryFilters = VaultFilter.entries.filterNot { it in primaryFilters }

            items(primaryFilters) { filter ->
                VaultTypeFilterChip(
                    filter = filter,
                    selected = state.selectedFilter == filter,
                    trashCount = state.trashCount,
                    onClick = { onFilterChange(filter) }
                )
            }

            if (state.folders.isNotEmpty() && state.selectedFilter != VaultFilter.TRASH) {
                item(key = "folder_menu_chip") {
                    val folderSelected = state.selectedFolderId != null
                    val folderChipRadius by animateDpAsState(
                        targetValue = if (folderSelected) 24.dp else 12.dp,
                        animationSpec = ExpressiveMotion.bouncySpring(),
                        label = "folderChipRadius"
                    )
                    Box {
                        FilterChip(
                            selected = folderSelected,
                            onClick = {
                                haptics.tap()
                                folderMenuExpanded = true
                            },
                            label = {
                                Text(
                                    text = selectedFolderName ?: "Carpetas",
                                    fontWeight = if (folderSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                selectedTrailingIconColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ),
                            shape = RoundedCornerShape(folderChipRadius),
                            modifier = Modifier.testTag("filter_chip_folders")
                        )

                        DropdownMenu(
                            expanded = folderMenuExpanded,
                            onDismissRequest = { folderMenuExpanded = false },
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Todas las carpetas") },
                                leadingIcon = {
                                    if (state.selectedFolderId == null) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    haptics.tap()
                                    folderMenuExpanded = false
                                    onFolderChange(null)
                                }
                            )
                            state.folders.forEach { folder ->
                                val isCurrent = state.selectedFolderId == folder.id
                                DropdownMenuItem(
                                    text = { Text(folder.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isCurrent) Icons.Rounded.Check else Icons.Rounded.Folder,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        haptics.tap()
                                        folderMenuExpanded = false
                                        onFolderChange(if (isCurrent) null else folder.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            items(secondaryFilters) { filter ->
                VaultTypeFilterChip(
                    filter = filter,
                    selected = state.selectedFilter == filter,
                    trashCount = state.trashCount,
                    onClick = { onFilterChange(filter) }
                )
            }
        }
            }
        }

        val listBottomNavInset = LocalBottomNavInset.current +
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        PullToRefreshBox(
            isRefreshing = state.isSyncing,
            onRefresh = {
                haptics.confirm()
                onSync()
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.filteredCiphers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = listBottomNavInset + 72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyVaultState(
                        title = if (state.searchQuery.isNotBlank()) "No encontramos coincidencias" else stringResource(R.string.empty_vault_title),
                        subtitle = if (state.searchQuery.isNotBlank()) {
                            "Prueba buscando con otro nombre o borra el filtro."
                        } else {
                            stringResource(R.string.empty_vault_subtitle)
                        }
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 6.dp, bottom = listBottomNavInset + 104.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.filteredCiphers, key = { it.id }, contentType = { "cipher_row" }) { item ->
                        SwipeableVaultCipherRow(
                            cipher = item,
                            selected = item.id == state.selectedCipherId,
                            serverUrl = session.serverUrl,
                            showFavicons = showFavicons,
                            isDemoMode = session.isDemoMode,
                            onClick = { onSelectCipher(item) },
                            onLongClick = { quickSheetCipherId = item.id },
                            onCopyPassword = { onCopyPassword(item) },
                            onCopyTotp = { onCopyTotp(item) },
                            onSwipeCopy = {
                                primaryCopyForCipher(item)?.let { (label, value, sensitive) ->
                                    onCopyValue(label, value, sensitive)
                                }
                            },
                            onSwipeTrashOrRestore = {
                                if (item.isDeleted) onRestore(item.id) else onSoftDelete(item.id)
                            },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableVaultCipherRow(
    cipher: VaultCipher,
    selected: Boolean,
    serverUrl: String,
    showFavicons: Boolean,
    isDemoMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopyPassword: () -> Unit,
    onCopyTotp: () -> Unit,
    onSwipeCopy: () -> Unit,
    onSwipeTrashOrRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController()
    val canSwipeCopy = remember(cipher) { primaryCopyForCipher(cipher) != null }
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (canSwipeCopy) {
                        haptics.confirm()
                        onSwipeCopy()
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    haptics.heavy()
                    onSwipeTrashOrRestore()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )
    LaunchedEffect(dismissState.targetValue) {
        if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) {
            haptics.tap()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = canSwipeCopy,
        enableDismissFromEndToStart = true,
        modifier = modifier.clip(RoundedCornerShape(24.dp)),
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.EndToStart -> {
                        if (cipher.isDeleted) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.errorContainer
                    }
                    SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.surfaceContainerLow
                },
                label = "swipeBgColor"
            )
            val contentColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.onPrimaryContainer
                SwipeToDismissBoxValue.EndToStart -> {
                    if (cipher.isDeleted) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onErrorContainer
                }
                SwipeToDismissBoxValue.Settled -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                    else -> Alignment.CenterEnd
                }
            ) {
                if (direction == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = contentColor)
                        Text("Copiar", style = MaterialTheme.typography.labelLarge, color = contentColor)
                    }
                } else if (direction == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (cipher.isDeleted) "Restaurar" else "Papelera",
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor
                        )
                        Icon(
                            imageVector = if (cipher.isDeleted) Icons.Rounded.RestoreFromTrash else Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = contentColor
                        )
                    }
                }
            }
        }
    ) {
        VaultCipherCard(
            cipher = cipher,
            selected = selected,
            serverUrl = serverUrl,
            showFavicons = showFavicons,
            isDemoMode = isDemoMode,
            onClick = onClick,
            onLongClick = onLongClick,
            onCopyPassword = onCopyPassword,
            onCopyTotp = onCopyTotp
        )
    }
}

@Composable
private fun VaultTypeFilterChip(
    filter: VaultFilter,
    selected: Boolean,
    trashCount: Int,
    onClick: () -> Unit
) {
    val haptics = rememberHapticController()
    val chipRadius by animateDpAsState(
        targetValue = if (selected) 24.dp else 12.dp,
        animationSpec = ExpressiveMotion.bouncySpring(),
        label = "chipRadius_${filter.name}"
    )
    val label = if (filter == VaultFilter.TRASH && trashCount > 0) {
        "${filter.label} ($trashCount)"
    } else {
        filter.label
    }
    FilterChip(
        selected = selected,
        onClick = {
            haptics.tap()
            onClick()
        },
        label = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        leadingIcon = when (filter) {
            VaultFilter.FAVORITES -> {
                { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.SSH_KEYS -> {
                { Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.WIFI -> {
                { Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.API_KEYS -> {
                { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.DATABASES -> {
                { Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.LICENSES -> {
                { Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.CRYPTO -> {
                { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.DOCUMENTS -> {
                { Icon(Icons.AutoMirrored.Rounded.Article, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            VaultFilter.TRASH -> {
                { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp)) }
            }
            else -> null
        },
        shape = RoundedCornerShape(chipRadius),
        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VaultCipherCard(
    cipher: VaultCipher,
    selected: Boolean,
    serverUrl: String,
    showFavicons: Boolean,
    isDemoMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopyPassword: () -> Unit,
    onCopyTotp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController()
    val hasTotp = remember(cipher.id, cipher.login?.totp) {
        cipher.type == CipherType.LOGIN &&
            TotpGenerator.isValidSecret(cipher.login?.totp.orEmpty())
    }

    val hasQuickSecret = when (cipher.type) {
        CipherType.LOGIN -> !cipher.login?.password.isNullOrEmpty()
        CipherType.SSH_KEY -> !cipher.sshKey?.publicKey.isNullOrBlank()
        CipherType.WIFI -> !cipher.wifi?.password.isNullOrEmpty()
        CipherType.API_KEY -> !cipher.apiCredential?.apiKey.isNullOrEmpty()
        CipherType.DATABASE -> !cipher.database?.password.isNullOrEmpty()
        CipherType.SOFTWARE_LICENSE -> !cipher.license?.licenseKey.isNullOrEmpty()
        else -> false
    }

    val cardShape = remember(selected) { RoundedCornerShape(if (selected) 30.dp else 22.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = cardShape,
        modifier = modifier
            .fillMaxWidth()
            .bouncyPress(interactionSource, pressedScale = 0.97f)
            .clip(cardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = {
                    haptics.tap()
                    onClick()
                },
                onLongClick = {
                    haptics.heavy()
                    onLongClick()
                }
            )
            .testTag("cipher_card_${cipher.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CipherAvatar(
                cipher = cipher,
                serverUrl = serverUrl,
                showFavicons = showFavicons,
                isDemoMode = isDemoMode,
                size = 50.dp
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = cipher.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (cipher.favorite) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorito",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (cipher.attachments.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "Tiene archivos adjuntos",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = cipher.primarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasTotp) {
                AnimatedCopyIconButton(
                    onCopy = onCopyTotp,
                    contentDescription = "Copiar código temporal",
                    tint = MaterialTheme.colorScheme.tertiary,
                    defaultIcon = Icons.Rounded.Timer,
                    modifier = Modifier.testTag("quick_copy_totp_${cipher.id}")
                )
            }

            if (hasQuickSecret) {
                AnimatedCopyIconButton(
                    onCopy = onCopyPassword,
                    contentDescription = when (cipher.type) {
                        CipherType.SSH_KEY -> "Copiar clave pública SSH"
                        CipherType.WIFI -> "Copiar clave Wi-Fi"
                        CipherType.API_KEY -> "Copiar clave API"
                        CipherType.SOFTWARE_LICENSE -> "Copiar licencia"
                        else -> "Copiar contraseña"
                    },
                    tint = MaterialTheme.colorScheme.primary,
                    defaultIcon = when (cipher.type) {
                        CipherType.SSH_KEY -> Icons.Rounded.Terminal
                        CipherType.SOFTWARE_LICENSE -> Icons.Rounded.ContentCopy
                        else -> Icons.Rounded.Key
                    },
                    modifier = Modifier.testTag("quick_copy_pwd_${cipher.id}")
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CipherQuickActionsSheet(
    cipher: VaultCipher,
    serverUrl: String,
    showFavicons: Boolean,
    isDemoMode: Boolean,
    onDismiss: () -> Unit,
    onCopyValue: (label: String, value: String, sensitive: Boolean) -> Unit,
    onCopyTotp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onSoftDelete: () -> Unit,
    onRestore: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                CipherAvatar(
                    cipher = cipher,
                    serverUrl = serverUrl,
                    showFavicons = showFavicons,
                    isDemoMode = isDemoMode,
                    size = 46.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cipher.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = cipher.primarySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (cipher.type == CipherType.LOGIN && cipher.login != null) {
                if (cipher.login.username.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.AlternateEmail,
                        title = "Copiar usuario",
                        subtitle = cipher.login.username,
                        onClick = { onCopyValue("Usuario", cipher.login.username, false) }
                    )
                }
                if (cipher.login.password.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Key,
                        title = "Copiar contraseña",
                        onClick = { onCopyValue("Contraseña", cipher.login.password, true) }
                    )
                }
                if (cipher.login.totp.isNotBlank() && TotpGenerator.generate(cipher.login.totp) != null) {
                    SheetActionRow(
                        icon = Icons.Rounded.Timer,
                        title = "Copiar código temporal (2FA)",
                        onClick = onCopyTotp
                    )
                }
            } else if (cipher.type == CipherType.CARD && cipher.card != null) {
                if (cipher.card.number.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.CreditCard,
                        title = "Copiar número de tarjeta",
                        onClick = { onCopyValue("Número de tarjeta", cipher.card.number, true) }
                    )
                }
                if (cipher.card.code.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.ContentCopy,
                        title = "Copiar código CVV",
                        onClick = { onCopyValue("CVV", cipher.card.code, true) }
                    )
                }
            } else if (cipher.type == CipherType.SSH_KEY && cipher.sshKey != null) {
                if (cipher.sshKey.publicKey.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Terminal,
                        title = "Copiar clave pública SSH",
                        subtitle = cipher.sshKey.publicKey,
                        onClick = { onCopyValue("Clave pública SSH", cipher.sshKey.publicKey, false) }
                    )
                }
                if (cipher.sshKey.privateKey.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Key,
                        title = "Copiar clave privada SSH",
                        onClick = { onCopyValue("Clave privada SSH", cipher.sshKey.privateKey, true) }
                    )
                }
                if (cipher.sshKey.keyFingerprint.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Fingerprint,
                        title = "Copiar huella (Fingerprint)",
                        subtitle = cipher.sshKey.keyFingerprint,
                        onClick = { onCopyValue("Huella SSH", cipher.sshKey.keyFingerprint, false) }
                    )
                }
            } else if (cipher.type == CipherType.WIFI && cipher.wifi != null) {
                if (cipher.wifi.ssid.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Wifi,
                        title = "Copiar nombre de red (SSID)",
                        subtitle = cipher.wifi.ssid,
                        onClick = { onCopyValue("Red Wi-Fi", cipher.wifi.ssid, false) }
                    )
                }
                if (cipher.wifi.password.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Key,
                        title = "Copiar contraseña Wi-Fi",
                        onClick = { onCopyValue("Contraseña Wi-Fi", cipher.wifi.password, true) }
                    )
                }
            } else if (cipher.type == CipherType.API_KEY && cipher.apiCredential != null) {
                if (cipher.apiCredential.apiKey.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Code,
                        title = "Copiar API Key / Token",
                        onClick = { onCopyValue("API Key", cipher.apiCredential.apiKey, true) }
                    )
                }
                if (cipher.apiCredential.apiSecret.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Key,
                        title = "Copiar API Secret",
                        onClick = { onCopyValue("API Secret", cipher.apiCredential.apiSecret, true) }
                    )
                }
            } else if (cipher.type == CipherType.DATABASE && cipher.database != null) {
                if (cipher.database.host.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Storage,
                        title = "Copiar servidor / host",
                        subtitle = cipher.database.host,
                        onClick = { onCopyValue("Host", cipher.database.host, false) }
                    )
                }
                if (cipher.database.password.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Key,
                        title = "Copiar contraseña DB",
                        onClick = { onCopyValue("Contraseña DB", cipher.database.password, true) }
                    )
                }
            } else if (cipher.type == CipherType.SOFTWARE_LICENSE && cipher.license != null) {
                if (cipher.license.licenseKey.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.WorkspacePremium,
                        title = "Copiar clave de licencia",
                        onClick = { onCopyValue("Licencia", cipher.license.licenseKey, true) }
                    )
                }
            } else if (cipher.type == CipherType.CRYPTO_WALLET && cipher.cryptoWallet != null) {
                if (cipher.cryptoWallet.walletAddress.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.Public,
                        title = "Copiar dirección pública",
                        subtitle = cipher.cryptoWallet.walletAddress,
                        onClick = { onCopyValue("Dirección", cipher.cryptoWallet.walletAddress, false) }
                    )
                }
                if (cipher.cryptoWallet.seedPhrase.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.Rounded.AccountBalanceWallet,
                        title = "Copiar frase semilla",
                        onClick = { onCopyValue("Frase semilla", cipher.cryptoWallet.seedPhrase, true) }
                    )
                }
            } else if (cipher.type == CipherType.DOCUMENT && cipher.document != null) {
                if (cipher.document.documentNumber.isNotBlank()) {
                    SheetActionRow(
                        icon = Icons.AutoMirrored.Rounded.Article,
                        title = "Copiar número de documento",
                        onClick = { onCopyValue("Documento", cipher.document.documentNumber, true) }
                    )
                }
            } else if (cipher.notes.isNotBlank()) {
                SheetActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    title = "Copiar notas",
                    onClick = { onCopyValue("Notas", cipher.notes, true) }
                )
            }

            SheetActionRow(
                icon = if (cipher.favorite) Icons.Rounded.StarBorder else Icons.Rounded.Star,
                title = if (cipher.favorite) "Quitar de favoritos" else "Añadir a favoritos",
                onClick = onToggleFavorite
            )

            if (!cipher.isDeleted) {
                SheetActionRow(
                    icon = Icons.Rounded.Edit,
                    title = if (cipher.type == CipherType.LOGIN) "Editar cuenta" else "Editar elemento",
                    onClick = onEdit
                )
                SheetActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Mover a la papelera",
                    tint = MaterialTheme.colorScheme.error,
                    heavyFeedback = true,
                    onClick = onSoftDelete
                )
            } else {
                SheetActionRow(
                    icon = Icons.Rounded.RestoreFromTrash,
                    title = "Restaurar de la papelera",
                    tint = MaterialTheme.colorScheme.primary,
                    heavyFeedback = true,
                    onClick = onRestore
                )
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    heavyFeedback: Boolean = false,
    onClick: () -> Unit
) {
    val haptics = rememberHapticController()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                if (heavyFeedback) haptics.heavy() else haptics.tap()
                onClick()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = tint
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun primaryCopyForCipher(cipher: VaultCipher): Triple<String, String, Boolean>? = when (cipher.type) {
    CipherType.LOGIN -> {
        val pwd = cipher.login?.password.orEmpty()
        val usr = cipher.login?.username.orEmpty()
        when {
            pwd.isNotBlank() -> Triple("Contraseña", pwd, true)
            usr.isNotBlank() -> Triple("Usuario", usr, false)
            else -> null
        }
    }
    CipherType.CARD -> {
        val num = cipher.card?.number.orEmpty()
        if (num.isNotBlank()) Triple("Número de tarjeta", num, true) else null
    }
    CipherType.SECURE_NOTE -> {
        if (cipher.notes.isNotBlank()) Triple("Notas", cipher.notes, true) else null
    }
    CipherType.IDENTITY -> {
        val email = cipher.identity?.email.orEmpty()
        val phone = cipher.identity?.phone.orEmpty()
        when {
            email.isNotBlank() -> Triple("Correo", email, false)
            phone.isNotBlank() -> Triple("Teléfono", phone, false)
            else -> null
        }
    }
    CipherType.SSH_KEY -> {
        val pub = cipher.sshKey?.publicKey.orEmpty()
        val priv = cipher.sshKey?.privateKey.orEmpty()
        when {
            pub.isNotBlank() -> Triple("Clave pública SSH", pub, false)
            priv.isNotBlank() -> Triple("Clave privada SSH", priv, true)
            else -> null
        }
    }
    CipherType.WIFI -> {
        val pwd = cipher.wifi?.password.orEmpty()
        val ssid = cipher.wifi?.ssid.orEmpty()
        when {
            pwd.isNotBlank() -> Triple("Contraseña Wi-Fi", pwd, true)
            ssid.isNotBlank() -> Triple("Red Wi-Fi", ssid, false)
            else -> null
        }
    }
    CipherType.API_KEY -> {
        val key = cipher.apiCredential?.apiKey.orEmpty()
        val sec = cipher.apiCredential?.apiSecret.orEmpty()
        when {
            key.isNotBlank() -> Triple("API Key", key, true)
            sec.isNotBlank() -> Triple("API Secret", sec, true)
            else -> null
        }
    }
    CipherType.DATABASE -> {
        val pwd = cipher.database?.password.orEmpty()
        val host = cipher.database?.host.orEmpty()
        when {
            pwd.isNotBlank() -> Triple("Contraseña DB", pwd, true)
            host.isNotBlank() -> Triple("Host", host, false)
            else -> null
        }
    }
    CipherType.SOFTWARE_LICENSE -> {
        val key = cipher.license?.licenseKey.orEmpty()
        if (key.isNotBlank()) Triple("Licencia", key, true) else null
    }
    CipherType.CRYPTO_WALLET -> {
        val addr = cipher.cryptoWallet?.walletAddress.orEmpty()
        val seed = cipher.cryptoWallet?.seedPhrase.orEmpty()
        when {
            addr.isNotBlank() -> Triple("Dirección", addr, false)
            seed.isNotBlank() -> Triple("Frase semilla", seed, true)
            else -> null
        }
    }
    CipherType.DOCUMENT -> {
        val num = cipher.document?.documentNumber.orEmpty()
        if (num.isNotBlank()) Triple("Documento", num, true) else null
    }
}

private val NoSpin: () -> Float = { 0f }

/**
 * Returns a lambda instead of a Float so the animated value is only read in the
 * graphicsLayer (draw phase). Returning the Float would invalidate the whole
 * VaultScreen on every frame while syncing.
 */
@Composable
private fun rememberSyncSpinAngle(isSyncing: Boolean): () -> Float {
    if (!isSyncing) return NoSpin
    val infiniteTransition = rememberInfiniteTransition(label = "syncSpin")
    val angle = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinAngle"
    )
    return remember(angle) { { angle.value } }
}
