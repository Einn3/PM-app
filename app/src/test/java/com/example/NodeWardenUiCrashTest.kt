package com.example

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppPreferences
import com.example.data.model.ServerSession
import com.example.data.model.VaultFilter
import com.example.data.model.VaultHealthReport
import com.example.data.repository.DemoVaultFixtures
import com.example.ui.GeneratorUiState
import com.example.ui.VaultUiState
import com.example.ui.screens.CipherDetailScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.HealthScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.M3Transitions.detailEnter
import com.example.ui.theme.M3Transitions.detailParentExit
import com.example.ui.theme.M3Transitions.detailParentPopEnter
import com.example.ui.theme.M3Transitions.detailPopExit
import com.example.ui.theme.NodeWardenTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NodeWardenUiCrashTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `vault screen dynamic emission, search bar, long-press sheet, filter, and detail floating toolbar render cleanly`() {
        val ciphers = DemoVaultFixtures.sampleCiphers()
        val folders = DemoVaultFixtures.sampleFolders()
        val session = ServerSession(
            serverUrl = DemoVaultFixtures.DEMO_SERVER,
            email = DemoVaultFixtures.DEMO_EMAIL,
            isDemoMode = true
        )

        var unlockedState by mutableStateOf(false)
        var vaultStateHolder by mutableStateOf(VaultUiState())

        composeRule.setContent {
            NodeWardenTheme {
                AnimatedContent(
                    targetState = unlockedState,
                    transitionSpec = { M3Transitions.sharedAxisYTransform(forward = true) },
                    label = "root"
                ) { isUnlocked ->
                    if (!isUnlocked) {
                        Box(Modifier.fillMaxSize())
                    } else {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            Scaffold { padding ->
                                val navController = rememberNavController()
                                NavHost(
                                    navController = navController,
                                    startDestination = "vault",
                                    modifier = Modifier.padding(padding)
                                ) {
                                    composable(
                                        route = "vault",
                                        enterTransition = { M3Transitions.fadeThroughEnter() },
                                        exitTransition = { detailParentExit() },
                                        popEnterTransition = { detailParentPopEnter() }
                                    ) {
                                        VaultScreen(
                                            session = session,
                                            state = vaultStateHolder,
                                            showFavicons = false,
                                            isExpandedScreen = false,
                                            onSearchChange = { q ->
                                                vaultStateHolder = vaultStateHolder.copy(searchQuery = q)
                                            },
                                            onFilterChange = { f ->
                                                vaultStateHolder = vaultStateHolder.copy(
                                                    selectedFilter = f,
                                                    filteredCiphers = if (f == VaultFilter.FAVORITES) {
                                                        ciphers.filter { it.favorite }
                                                    } else {
                                                        ciphers
                                                    }
                                                )
                                            },
                                            onFolderChange = {},
                                            onSelectCipher = { navController.navigate("detail/${it.id}") },
                                            onCopyPassword = {},
                                            onCopyTotp = {},
                                            onSync = {},
                                            onLock = {},
                                            onCreateNew = {},
                                            onEditCipher = {},
                                            onToggleFavorite = {},
                                            onSoftDelete = {},
                                            onRestore = {},
                                            onHardDelete = {},
                                            onCopyValue = { _, _, _ -> }
                                        )
                                    }
                                    composable(
                                        route = "detail/{id}",
                                        enterTransition = { detailEnter() },
                                        popExitTransition = { detailPopExit() }
                                    ) { entry ->
                                        val id = entry.arguments?.getString("id")
                                        val cipher = ciphers.first { it.id == id }
                                        CipherDetailScreen(
                                            cipher = cipher,
                                            folderName = null,
                                            serverUrl = session.serverUrl,
                                            showFavicons = false,
                                            isDemoMode = true,
                                            onBack = { navController.popBackStack() },
                                            onEdit = {},
                                            onToggleFavorite = {},
                                            onSoftDelete = {},
                                            onRestore = {},
                                            onHardDelete = {},
                                            onCopy = { _, _, _ -> }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        unlockedState = true
        composeRule.mainClock.advanceTimeBy(100)
        vaultStateHolder = VaultUiState(
            ciphers = ciphers,
            filteredCiphers = ciphers,
            folders = folders,
            totalActiveCount = ciphers.size
        )
        composeRule.waitForIdle()

        // Filter to favorites and back
        composeRule.onNodeWithTag("filter_chip_favorites").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("filter_chip_all").performClick()
        composeRule.waitForIdle()

        // Long press first card to open ModalBottomSheet quick actions, then tap edit action
        val firstCardTag = "cipher_card_${ciphers.first().id}"
        composeRule.onNodeWithTag(firstCardTag).performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Copiar contraseña").assertIsDisplayed()
        composeRule.onNodeWithText("Editar cuenta").performClick()
        composeRule.waitForIdle()

        // Tap visible card to navigate to detail, verify floating pill toolbar actions, and navigate back
        composeRule.onNodeWithTag(firstCardTag).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_favorite_button").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_edit_button").assertIsDisplayed()
        composeRule.onNodeWithTag("delete_cipher_button").assertIsDisplayed()
        composeRule.onNodeWithTag("detail_back_button").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `generator, health wavy progress, and settings bottom sheet render cleanly`() {
        val session = ServerSession(
            serverUrl = DemoVaultFixtures.DEMO_SERVER,
            email = DemoVaultFixtures.DEMO_EMAIL,
            isDemoMode = true
        )
        val ciphers = DemoVaultFixtures.sampleCiphers()
        val folders = DemoVaultFixtures.sampleFolders()
        val report = VaultHealthReport(
            score = 82,
            totalLogins = 5,
            weakCount = 1,
            reusedCount = 0,
            missingTotpCount = 1,
            insecureUrlCount = 0,
            issues = emptyList()
        )

        var tabIndex by mutableStateOf(0)

        composeRule.setContent {
            NodeWardenTheme {
                when (tabIndex) {
                    0 -> GeneratorScreen(
                        state = GeneratorUiState(generated = "PruebaClave!2026"),
                        onUpdate = {},
                        onRegenerate = {},
                        onCopy = {}
                    )
                    1 -> HealthScreen(
                        report = report,
                        onOpenCipher = {}
                    )
                    else -> SettingsScreen(
                        session = session,
                        preferences = AppPreferences(),
                        folders = folders,
                        onSyncNow = {},
                        onLockVault = {},
                        onSignOut = {},
                        onThemeModeChange = {},
                        onDynamicColorChange = {},
                        onAutoLockChange = {},
                        onClipboardTimeoutChange = {},
                        onShowFaviconsChange = {},
                        onCreateFolder = {},
                        onDeleteFolder = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Crear clave").assertIsDisplayed()

        tabIndex = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Chequeo de seguridad").assertIsDisplayed()

        tabIndex = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_folders_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tus carpetas").assertIsDisplayed()
    }

    @Test
    fun `ssh key and extended item types render cleanly in detail and editor screens`() {
        val ciphers = DemoVaultFixtures.sampleCiphers()
        val folders = DemoVaultFixtures.sampleFolders()
        val extendedTypes = listOf(
            com.example.data.model.CipherType.SSH_KEY,
            com.example.data.model.CipherType.WIFI,
            com.example.data.model.CipherType.API_KEY,
            com.example.data.model.CipherType.DATABASE,
            com.example.data.model.CipherType.SOFTWARE_LICENSE,
            com.example.data.model.CipherType.CRYPTO_WALLET,
            com.example.data.model.CipherType.DOCUMENT
        )
        val targets = extendedTypes.map { t -> ciphers.first { it.type == t } }
        var index by mutableStateOf(0)
        var showEditor by mutableStateOf(false)

        composeRule.setContent {
            NodeWardenTheme {
                if (!showEditor) {
                    CipherDetailScreen(
                        cipher = targets[index],
                        folderName = null,
                        serverUrl = DemoVaultFixtures.DEMO_SERVER,
                        showFavicons = false,
                        isDemoMode = true,
                        onBack = {},
                        onEdit = {},
                        onToggleFavorite = {},
                        onSoftDelete = {},
                        onRestore = {},
                        onHardDelete = {},
                        onCopy = { _, _, _ -> }
                    )
                } else {
                    com.example.ui.screens.CipherEditorScreen(
                        existing = targets[index],
                        folders = folders,
                        onCancel = {},
                        onSave = { _, _ -> }
                    )
                }
            }
        }

        targets.indices.forEach { i ->
            index = i
            showEditor = false
            composeRule.waitForIdle()
            composeRule.onNodeWithText(targets[i].name).assertIsDisplayed()
            if (targets[i].attachments.isNotEmpty()) {
                composeRule.onNodeWithText(targets[i].attachments.first().fileName)
                    .performScrollTo()
                    .assertIsDisplayed()
            }

            showEditor = true
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("editor_name_input").assertIsDisplayed()
            composeRule.onNodeWithTag("editor_add_attachment_button")
                .performScrollTo()
                .assertIsDisplayed()
        }
    }
}
