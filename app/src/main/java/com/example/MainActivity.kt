package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.crypto.QrCodeHelper
import com.example.crypto.ScannedQrPayload
import com.example.crypto.TotpGenerator
import com.example.data.model.AuthState
import com.example.data.model.CipherType
import com.example.data.model.LoginData
import com.example.data.model.ServerSession
import com.example.data.model.VaultCipher
import com.example.data.model.WifiData
import com.example.ui.MainViewModel
import com.example.ui.components.ClipboardCountdownBanner
import com.example.ui.components.QrScannerDialog
import com.example.ui.screens.ActivityLogScreen
import com.example.ui.screens.CipherDetailScreen
import com.example.ui.screens.CipherEditorScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.HealthScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalBottomNavInset
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.M3Transitions.detailEnter
import com.example.ui.theme.M3Transitions.detailParentExit
import com.example.ui.theme.M3Transitions.detailParentPopEnter
import com.example.ui.theme.M3Transitions.detailPopExit
import com.example.ui.theme.M3Transitions.modalEnter
import com.example.ui.theme.M3Transitions.modalPopExit
import com.example.ui.theme.M3Transitions.tabEnter
import com.example.ui.theme.M3Transitions.tabExit
import com.example.ui.theme.NodeWardenTheme
import com.example.ui.theme.rememberHapticController

private object Routes {
    const val VAULT = "vault"
    const val GENERATOR = "generator"
    const val HEALTH = "health"
    const val SETTINGS = "settings"
    const val ACTIVITY_LOG = "activity_log"
    const val DETAIL = "detail/{cipherId}"
    const val EDITOR = "editor?cipherId={cipherId}"

    fun detail(cipherId: String) = "detail/$cipherId"
    fun editor(cipherId: String? = null) =
        if (cipherId == null) "editor" else "editor?cipherId=$cipherId"
}

private data class TopTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val topTabs = listOf(
    TopTab(Routes.VAULT, R.string.nav_vault, Icons.Rounded.Key, Icons.Outlined.Key, "tab_vault"),
    TopTab(Routes.GENERATOR, R.string.nav_generator, Icons.Rounded.AutoFixHigh, Icons.Outlined.AutoFixHigh, "tab_generator"),
    TopTab(Routes.HEALTH, R.string.nav_health, Icons.Rounded.HealthAndSafety, Icons.Outlined.HealthAndSafety, "tab_health"),
    TopTab(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings")
)

private fun tabIndexOf(route: String?): Int =
    topTabs.indexOfFirst { it.route == route }

class MainActivity : FragmentActivity() {

    companion object {
        /** Buscador prellenado (dataset "Buscar en Trazos" del autofill). */
        const val EXTRA_SEARCH_QUERY = "com.example.extra.SEARCH_QUERY"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val authState by viewModel.authState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                intent?.getStringExtra(EXTRA_SEARCH_QUERY)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { viewModel.setSearchQuery(it) }
            }

            LaunchedEffect(preferences.blockScreenshots) {
                if (preferences.blockScreenshots) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> viewModel.onAppPaused()
                        Lifecycle.Event.ON_RESUME -> viewModel.onAppResumed()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            NodeWardenTheme(
                themeMode = preferences.themeMode,
                dynamicColor = preferences.dynamicColor
            ) {
                NodeWardenRoot(
                    authState = authState,
                    biometricEnabled = preferences.biometricEnabled,
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun NodeWardenRoot(
    authState: AuthState,
    biometricEnabled: Boolean,
    viewModel: MainViewModel
) {
    val connectState by viewModel.connectState.collectAsStateWithLifecycle()
    val unlockError by viewModel.unlockError.collectAsStateWithLifecycle()
    val isUnlocking by viewModel.isUnlocking.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AnimatedContent(
            targetState = authState,
            transitionSpec = {
                val forward = targetState is AuthState.Unlocked
                M3Transitions.sharedAxisYTransform(forward = forward)
            },
            label = "authStateTransition"
        ) { state ->
            when (state) {
                AuthState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                AuthState.Unauthenticated -> {
                    ConnectScreen(
                        state = connectState,
                        onServerUrlChange = viewModel::updateServerUrl,
                        onEmailChange = viewModel::updateEmail,
                        onPasswordChange = viewModel::updateMasterPassword,
                        onTwoFactorChange = viewModel::updateTwoFactorCode,
                        onProbeWorker = viewModel::probeWorker,
                        onConnectClick = viewModel::connectAndLogin,
                        onDemoClick = viewModel::enterDemoMode
                    )
                }

                is AuthState.Locked -> {
                    LockScreen(
                        session = state.session,
                        isUnlocking = isUnlocking,
                        errorMessage = unlockError,
                        onUnlock = viewModel::unlockVault,
                        onSignOut = viewModel::signOut,
                        biometricEnabled = biometricEnabled,
                        onBiometricUnlock = viewModel::unlockWithBiometrics
                    )
                }

                is AuthState.Unlocked -> {
                    UnlockedAppShell(
                        session = state.session,
                        viewModel = viewModel,
                        snackbarHostState = snackbarHostState
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlockedAppShell(
    session: ServerSession,
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    val vaultState by viewModel.vaultState.collectAsStateWithLifecycle()
    val generatorState by viewModel.generatorState.collectAsStateWithLifecycle()
    val healthReport by viewModel.healthReport.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val clipboardSecondsLeft by viewModel.clipboardSecondsLeft.collectAsStateWithLifecycle()
    val editorPrefill by viewModel.editorPrefill.collectAsStateWithLifecycle()
    val isAttachmentBusy by viewModel.isAttachmentBusy.collectAsStateWithLifecycle()
    var showVaultQrScanner by remember { mutableStateOf(false) }

    val isTopLevelRoute = topTabs.any { it.route == currentRoute }
    val haptics = rememberHapticController()

    if (showVaultQrScanner) {
        QrScannerDialog(
            title = "Escanear QR para guardar",
            hint = "Escanea un QR Wi-Fi, un 2FA otpauth:// o texto",
            onScanned = { raw ->
                val prefill = when (val parsed = QrCodeHelper.parseScannedQr(raw)) {
                    is ScannedQrPayload.Wifi -> VaultCipher(
                        id = "",
                        type = CipherType.WIFI,
                        name = parsed.ssid.ifBlank { "Red Wi-Fi" },
                        wifi = WifiData(
                            ssid = parsed.ssid,
                            password = parsed.password,
                            securityType = parsed.securityType,
                            hidden = parsed.hidden
                        )
                    )
                    is ScannedQrPayload.Totp -> VaultCipher(
                        id = "",
                        type = CipherType.LOGIN,
                        name = parsed.issuer.ifBlank { parsed.label }.ifBlank { "Cuenta 2FA" },
                        login = LoginData(totp = parsed.secret)
                    )
                    is ScannedQrPayload.RawText -> VaultCipher(
                        id = "",
                        type = CipherType.SECURE_NOTE,
                        name = "Nota escaneada",
                        notes = parsed.text
                    )
                }
                showVaultQrScanner = false
                viewModel.setEditorPrefill(prefill)
                navController.navigate(Routes.editor(null))
            },
            onDismiss = { showVaultQrScanner = false }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavRail = maxWidth >= 600.dp
        val isExpandedScreen = maxWidth >= 840.dp
        val snackbarBottomOffset by animateDpAsState(
            targetValue = if (!useNavRail && isTopLevelRoute) 84.dp else 12.dp,
            animationSpec = ExpressiveMotion.effectsSpring(),
            label = "snackbarOffset"
        )

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = snackbarBottomOffset)
                ) {
                    ClipboardCountdownBanner(
                        secondsLeft = clipboardSecondsLeft,
                        onClearNow = viewModel::clearClipboardNow,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    SnackbarHost(hostState = snackbarHostState)
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedVisibility(
                    visible = useNavRail && isTopLevelRoute,
                    enter = slideInHorizontally(tween(260, easing = M3Transitions.EmphasizedDecelerate)) { -it } +
                        fadeIn(tween(200)),
                    exit = slideOutHorizontally(tween(220, easing = M3Transitions.EmphasizedAccelerate)) { -it } +
                        fadeOut(tween(160))
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.statusBars,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            val label = stringResource(tab.labelRes)
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.14f else 1f,
                                animationSpec = ExpressiveMotion.bouncySpring(),
                                label = "railIconScale_${tab.route}"
                            )
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    haptics.tap()
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    val alertCount = if (tab.route == Routes.HEALTH) healthReport.issues.size else 0
                                    BadgedBox(
                                        badge = {
                                            if (alertCount > 0) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(if (alertCount > 9) "9+" else "$alertCount")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        )
                                    }
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    CompositionLocalProvider(
                        LocalBottomNavInset provides if (!useNavRail) 80.dp else 0.dp
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.VAULT,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            composable(
                                route = Routes.VAULT,
                                enterTransition = {
                                    val fromIdx = tabIndexOf(initialState.destination.route)
                                    val toIdx = tabIndexOf(Routes.VAULT)
                                    if (fromIdx >= 0) tabEnter(forward = toIdx >= fromIdx) else detailParentPopEnter()
                                },
                                exitTransition = {
                                    val toRoute = targetState.destination.route
                                    val toIdx = tabIndexOf(toRoute)
                                    when {
                                        toIdx >= 0 -> tabExit(forward = toIdx >= tabIndexOf(Routes.VAULT))
                                        else -> detailParentExit()
                                    }
                                },
                                popEnterTransition = {
                                    val fromIdx = tabIndexOf(initialState.destination.route)
                                    if (fromIdx >= 0) tabEnter(forward = false) else detailParentPopEnter()
                                },
                                popExitTransition = {
                                    val toIdx = tabIndexOf(targetState.destination.route)
                                    if (toIdx >= 0) tabExit(forward = true) else detailParentExit()
                                }
                            ) {
                                VaultScreen(
                                    session = session,
                                    state = vaultState,
                                    showFavicons = preferences.showFavicons,
                                    isExpandedScreen = isExpandedScreen,
                                    onSearchChange = viewModel::setSearchQuery,
                                    onSortOrderChange = viewModel::setVaultSortOrder,
                                    onFilterChange = viewModel::setFilter,
                                    onFolderChange = viewModel::setFolderFilter,
                                    onSelectCipher = { cipher ->
                                        viewModel.selectCipher(cipher.id)
                                        if (!isExpandedScreen) {
                                            navController.navigate(Routes.detail(cipher.id))
                                        }
                                    },
                                    onCopyPassword = { cipher ->
                                        when (cipher.type) {
                                            com.example.data.model.CipherType.SSH_KEY -> {
                                                val pub = cipher.sshKey?.publicKey.orEmpty()
                                                viewModel.copySensitive("Clave pública SSH", pub, sensitive = false)
                                            }
                                            com.example.data.model.CipherType.WIFI -> {
                                                val pwd = cipher.wifi?.password.orEmpty()
                                                viewModel.copySensitive("Contraseña Wi-Fi", pwd, sensitive = true)
                                            }
                                            com.example.data.model.CipherType.API_KEY -> {
                                                val key = cipher.apiCredential?.apiKey.orEmpty()
                                                viewModel.copySensitive("API Key", key, sensitive = true)
                                            }
                                            com.example.data.model.CipherType.DATABASE -> {
                                                val pwd = cipher.database?.password.orEmpty()
                                                viewModel.copySensitive("Contraseña DB", pwd, sensitive = true)
                                            }
                                            com.example.data.model.CipherType.SOFTWARE_LICENSE -> {
                                                val key = cipher.license?.licenseKey.orEmpty()
                                                viewModel.copySensitive("Licencia", key, sensitive = true)
                                            }
                                            else -> {
                                                val pwd = cipher.login?.password.orEmpty()
                                                viewModel.copySensitive("Contraseña", pwd, sensitive = true)
                                            }
                                        }
                                    },
                                    onCopyTotp = { cipher ->
                                        val secret = cipher.login?.totp.orEmpty()
                                        val code = TotpGenerator.generate(secret)?.code
                                        if (code != null) {
                                            viewModel.copySensitive("Código temporal", code, sensitive = true)
                                        }
                                    },
                                    onSync = viewModel::syncVault,
                                    onLock = viewModel::lockVault,
                                    onCreateNew = { chosenType ->
                                        viewModel.setEditorPrefill(
                                            VaultCipher(id = "", type = chosenType, name = "")
                                        )
                                        navController.navigate(Routes.editor(null))
                                    },
                                    onEditCipher = { cipher ->
                                        viewModel.clearEditorPrefill()
                                        navController.navigate(Routes.editor(cipher.id))
                                    },
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onSoftDelete = { id -> viewModel.softDeleteCipher(id) },
                                    onRestore = viewModel::restoreCipher,
                                    onHardDelete = { id -> viewModel.hardDeleteCipher(id) },
                                    onCopyValue = viewModel::copySensitive,
                                    onScanQrToCreate = { showVaultQrScanner = true },
                                    isAttachmentBusy = isAttachmentBusy,
                                    onUploadAttachment = viewModel::uploadAttachment,
                                    onDownloadAttachment = viewModel::downloadAttachment,
                                    onDeleteAttachment = viewModel::deleteAttachment,
                                    onAttachmentFeedback = viewModel::notifyMessage,
                                    observeCipherActivity = viewModel::observeCipherActivity,
                                    onOpenActivityLog = { navController.navigate(Routes.ACTIVITY_LOG) }
                                )
                            }

                            composable(
                                route = Routes.GENERATOR,
                                enterTransition = {
                                    val fromIdx = tabIndexOf(initialState.destination.route)
                                    val toIdx = tabIndexOf(Routes.GENERATOR)
                                    if (fromIdx >= 0) tabEnter(forward = toIdx >= fromIdx) else detailParentPopEnter()
                                },
                                exitTransition = {
                                    val toIdx = tabIndexOf(targetState.destination.route)
                                    if (toIdx >= 0) tabExit(forward = toIdx >= tabIndexOf(Routes.GENERATOR)) else detailParentExit()
                                }
                            ) {
                                GeneratorScreen(
                                    state = generatorState,
                                    onUpdate = viewModel::updateGenerator,
                                    onRegenerate = viewModel::regeneratePassword,
                                    onCopy = { pwd -> viewModel.copySensitive("Clave nueva", pwd, sensitive = true) }
                                )
                            }

                            composable(
                                route = Routes.HEALTH,
                                enterTransition = {
                                    val fromIdx = tabIndexOf(initialState.destination.route)
                                    val toIdx = tabIndexOf(Routes.HEALTH)
                                    if (fromIdx >= 0) tabEnter(forward = toIdx >= fromIdx) else detailParentPopEnter()
                                },
                                exitTransition = {
                                    val toIdx = tabIndexOf(targetState.destination.route)
                                    if (toIdx >= 0) tabExit(forward = toIdx >= tabIndexOf(Routes.HEALTH)) else detailParentExit()
                                },
                                popEnterTransition = {
                                    val fromIdx = tabIndexOf(initialState.destination.route)
                                    if (fromIdx >= 0) tabEnter(forward = false) else detailParentPopEnter()
                                }
                            ) {
                                HealthScreen(
                                    report = healthReport,
                                    onOpenCipher = { cipher ->
                                        viewModel.selectCipher(cipher.id)
                                        navController.navigate(Routes.detail(cipher.id))
                                    }
                                )
                            }

                            composable(
                                route = Routes.SETTINGS,
                                enterTransition = {
                                    val fromIdx = tabIndexOf(initialState.destination.route)
                                    val toIdx = tabIndexOf(Routes.SETTINGS)
                                    if (fromIdx >= 0) tabEnter(forward = toIdx >= fromIdx) else detailParentPopEnter()
                                },
                                exitTransition = {
                                    val toIdx = tabIndexOf(targetState.destination.route)
                                    if (toIdx >= 0) tabExit(forward = toIdx >= tabIndexOf(Routes.SETTINGS)) else detailParentExit()
                                },
                                popEnterTransition = {
                                    val fromIdx = tabIndexOf(initialState.destination.route)
                                    if (fromIdx >= 0) tabEnter(forward = false) else detailParentPopEnter()
                                }
                            ) {
                                SettingsScreen(
                                    session = session,
                                    preferences = preferences,
                                    folders = vaultState.folders,
                                    onSyncNow = viewModel::syncVault,
                                    onLockVault = viewModel::lockVault,
                                    onSignOut = viewModel::signOut,
                                    onThemeModeChange = viewModel::setThemeMode,
                                    onDynamicColorChange = viewModel::setDynamicColor,
                                    onAutoLockChange = viewModel::setAutoLock,
                                    onClipboardTimeoutChange = viewModel::setClipboardTimeout,
                                    onShowFaviconsChange = viewModel::setShowFavicons,
                                    onCreateFolder = viewModel::createFolder,
                                    onDeleteFolder = viewModel::deleteFolder,
                                    onBlockScreenshotsChange = viewModel::setBlockScreenshots,
                                    onBiometricChange = viewModel::setBiometricUnlockEnabled,
                                    onExportJson = viewModel::buildExportJson,
                                    onExportCsv = viewModel::buildExportCsv,
                                    onImportBackup = viewModel::importBackup,
                                    onBackupFeedback = viewModel::notifyMessage,
                                    activityLogCount = activityLogs.size,
                                    onOpenActivityLog = { navController.navigate(Routes.ACTIVITY_LOG) },
                                    onBackupExported = viewModel::logBackupExport
                                )
                            }

                            composable(
                                route = Routes.ACTIVITY_LOG,
                                enterTransition = { detailEnter() },
                                exitTransition = { detailParentExit() },
                                popEnterTransition = { detailParentPopEnter() },
                                popExitTransition = { detailPopExit() }
                            ) {
                                val existingIds = remember(vaultState.ciphers) {
                                    vaultState.ciphers.mapTo(HashSet(vaultState.ciphers.size)) { it.id }
                                }
                                ActivityLogScreen(
                                    logs = activityLogs,
                                    existingCipherIds = existingIds,
                                    onBack = { navController.popBackStack() },
                                    onOpenCipher = { cipherId ->
                                        viewModel.selectCipher(cipherId)
                                        if (isExpandedScreen) {
                                            navController.popBackStack(Routes.VAULT, inclusive = false)
                                        } else {
                                            navController.navigate(Routes.detail(cipherId))
                                        }
                                    },
                                    onClearLogs = viewModel::clearActivityLogs
                                )
                            }

                            composable(
                                route = Routes.DETAIL,
                                arguments = listOf(navArgument("cipherId") { type = NavType.StringType }),
                                enterTransition = { detailEnter() },
                                exitTransition = { detailParentExit() },
                                popEnterTransition = { detailParentPopEnter() },
                                popExitTransition = { detailPopExit() }
                            ) { backStackEntry ->
                                val cipherId = backStackEntry.arguments?.getString("cipherId")
                                val cipher = vaultState.ciphers.firstOrNull { it.id == cipherId }
                                if (cipher != null) {
                                    val cipherLogs by remember(cipher.id) {
                                        viewModel.observeCipherActivity(cipher.id)
                                    }.collectAsStateWithLifecycle(initialValue = emptyList())
                                    CipherDetailScreen(
                                        cipher = cipher,
                                        folderName = vaultState.folders.firstOrNull { it.id == cipher.folderId }?.name,
                                        serverUrl = session.serverUrl,
                                        showFavicons = preferences.showFavicons,
                                        isDemoMode = session.isDemoMode,
                                        onBack = { navController.popBackStack() },
                                        onEdit = { navController.navigate(Routes.editor(cipher.id)) },
                                        onToggleFavorite = { viewModel.toggleFavorite(cipher) },
                                        onSoftDelete = {
                                            viewModel.softDeleteCipher(cipher.id) {
                                                navController.popBackStack()
                                            }
                                        },
                                        onRestore = { viewModel.restoreCipher(cipher.id) },
                                        onHardDelete = {
                                            viewModel.hardDeleteCipher(cipher.id) {
                                                navController.popBackStack()
                                            }
                                        },
                                        onCopy = viewModel::copySensitive,
                                        isAttachmentBusy = isAttachmentBusy,
                                        onUploadAttachment = { fileName, bytes ->
                                            viewModel.uploadAttachment(cipher.id, fileName, bytes)
                                        },
                                        onDownloadAttachment = { att, onDecrypted ->
                                            viewModel.downloadAttachment(cipher.id, att, onDecrypted)
                                        },
                                        onDeleteAttachment = { attId ->
                                            viewModel.deleteAttachment(cipher.id, attId)
                                        },
                                        onAttachmentFeedback = viewModel::notifyMessage,
                                        activityLogs = cipherLogs,
                                        onViewAllActivity = { navController.navigate(Routes.ACTIVITY_LOG) }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { navController.popBackStack() }
                                }
                            }

                            composable(
                                route = Routes.EDITOR,
                                arguments = listOf(
                                    navArgument("cipherId") {
                                        type = NavType.StringType
                                        nullable = true
                                        defaultValue = null
                                    }
                                ),
                                enterTransition = { modalEnter() },
                                exitTransition = { detailParentExit() },
                                popEnterTransition = { detailParentPopEnter() },
                                popExitTransition = { modalPopExit() }
                            ) { backStackEntry ->
                                val cipherId = backStackEntry.arguments?.getString("cipherId")
                                val existing = vaultState.ciphers.firstOrNull { it.id == cipherId }
                                CipherEditorScreen(
                                    existing = existing,
                                    folders = vaultState.folders,
                                    onCancel = {
                                        viewModel.clearEditorPrefill()
                                        navController.popBackStack()
                                    },
                                    onSave = { updated, isNew ->
                                        viewModel.clearEditorPrefill()
                                        viewModel.saveCipher(updated, isNew) {
                                            navController.popBackStack()
                                        }
                                    },
                                    prefill = if (existing == null) editorPrefill else null,
                                    onSaveWithAttachments = { updated, isNew, pendingAttachments ->
                                        viewModel.clearEditorPrefill()
                                        viewModel.saveCipher(updated, isNew, pendingAttachments) {
                                            navController.popBackStack()
                                        }
                                    },
                                    onDeleteExistingAttachment = existing?.let { target ->
                                        { attId -> viewModel.deleteAttachment(target.id, attId) }
                                    },
                                    onAttachmentFeedback = viewModel::notifyMessage
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !useNavRail && isTopLevelRoute,
                        enter = slideInVertically(tween(260, easing = M3Transitions.EmphasizedDecelerate)) { it } +
                            fadeIn(tween(200)),
                        exit = slideOutVertically(tween(220, easing = M3Transitions.EmphasizedAccelerate)) { it } +
                            fadeOut(tween(160)),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp
                        ) {
                            topTabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                val label = stringResource(tab.labelRes)
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.14f else 1f,
                                    animationSpec = ExpressiveMotion.bouncySpring(),
                                    label = "navIconScale_${tab.route}"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        haptics.tap()
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        val alertCount = if (tab.route == Routes.HEALTH) healthReport.issues.size else 0
                                        BadgedBox(
                                            badge = {
                                                if (alertCount > 0) {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.secondary,
                                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                                    ) {
                                                        Text(if (alertCount > 9) "9+" else "$alertCount")
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = label,
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                            )
                                        }
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
