package com.rakibtech.xrbrowser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rakibtech.xrbrowser.ui.components.VeilAdaptiveShell
import com.rakibtech.xrbrowser.ui.components.VeilTopTab
import com.rakibtech.xrbrowser.ui.screens.BrowserScreen
import com.rakibtech.xrbrowser.ui.screens.FingerprintsScreen
import com.rakibtech.xrbrowser.ui.screens.ProfileEditorScreen
import com.rakibtech.xrbrowser.ui.screens.ProfilesScreen
import com.rakibtech.xrbrowser.ui.screens.ProxiesScreen
import com.rakibtech.xrbrowser.ui.screens.VaultSettingsScreen
import com.rakibtech.xrbrowser.ui.viewmodel.VeilViewModel

object VeilRoutes {
    const val PROFILES = "profiles"
    const val FINGERPRINTS = "fingerprints"
    const val PROXIES = "proxies"
    const val VAULT = "vault"
    const val EDITOR = "editor/{profileId}"
    const val BROWSER = "browser/{profileId}"

    fun editor(profileId: Long = 0L) = "editor/$profileId"
    fun browser(profileId: Long) = "browser/$profileId"
}

@Composable
fun VeilAppRoot(viewModel: VeilViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isTopLevel = currentRoute in setOf(
        VeilRoutes.PROFILES,
        VeilRoutes.FINGERPRINTS,
        VeilRoutes.PROXIES,
        VeilRoutes.VAULT,
    )

    val mainContent: @Composable () -> Unit = {
        NavHost(
            navController = navController,
            startDestination = VeilRoutes.PROFILES,
        ) {
            composable(VeilRoutes.PROFILES) {
                ProfilesScreen(
                    uiState = uiState,
                    onLaunchProfile = { id -> navController.navigate(VeilRoutes.browser(id)) },
                    onCreateProfile = { navController.navigate(VeilRoutes.editor(0L)) },
                    onEditProfile = { id -> navController.navigate(VeilRoutes.editor(id)) },
                    onDuplicateProfile = { viewModel.duplicateProfile(it) },
                    onTogglePin = { viewModel.togglePin(it) },
                    onRotateSeeds = { viewModel.rotateProfileSeeds(it) },
                    onClearSession = { viewModel.clearProfileSession(it) },
                    onDeleteProfile = { viewModel.deleteProfile(it) },
                    onQuickRandomProfile = { viewModel.createQuickRandomProfile() },
                )
            }

            composable(VeilRoutes.FINGERPRINTS) {
                FingerprintsScreen(
                    customFingerprints = uiState.customFingerprints,
                    onUseFingerprint = { preset ->
                        viewModel.selectPresetForNewProfile(preset)
                        navController.navigate(VeilRoutes.editor(0L))
                    },
                    onSaveCustomFingerprint = { viewModel.saveCustomFingerprint(it) },
                    onImportJsonFingerprints = { viewModel.importCustomFingerprints(it) },
                    onDeleteCustomFingerprint = { id, name -> viewModel.deleteCustomFingerprint(id, name) },
                    onNotify = { viewModel.notifyMessage(it) },
                )
            }

            composable(VeilRoutes.PROXIES) {
                ProxiesScreen(
                    uiState = uiState,
                    onSaveProxy = { viewModel.saveProxy(it, autoTest = true) },
                    onImportBulk = { text, type -> viewModel.importProxiesBulk(text, type) },
                    onDeleteProxy = { viewModel.deleteProxy(it) },
                    onTestProxy = { viewModel.testProxy(it) },
                    onTestAll = { viewModel.testAllProxies() },
                )
            }

            composable(VeilRoutes.VAULT) {
                VaultSettingsScreen(
                    uiState = uiState,
                    onSetThemeMode = { viewModel.setThemeMode(it) },
                    onSetDefaultStartUrl = { viewModel.setDefaultStartUrl(it) },
                    onSetDefaultWebRtcMode = { viewModel.setDefaultWebRtcMode(it) },
                    onSetDefaultCanvasNoise = { viewModel.setDefaultCanvasNoise(it) },
                    onSetDefaultAudioNoise = { viewModel.setDefaultAudioNoise(it) },
                    onSetClearCacheOnSwitch = { viewModel.setClearCacheOnSwitch(it) },
                    onSetBlockPopups = { viewModel.setBlockPopups(it) },
                    onClearAllData = { viewModel.clearAllBrowserData() },
                )
            }

            composable(
                route = VeilRoutes.EDITOR,
                arguments = listOf(navArgument("profileId") { type = NavType.LongType }),
            ) { entry ->
                val profileId = entry.arguments?.getLong("profileId") ?: 0L
                val existing = remember(profileId, uiState.profiles) {
                    if (profileId == 0L) null else uiState.profiles.firstOrNull { it.profile.id == profileId }?.profile
                }
                val initialPreset = remember(profileId) {
                    if (profileId == 0L) viewModel.consumePendingPreset() else null
                }

                ProfileEditorScreen(
                    existingProfile = existing,
                    initialPreset = initialPreset,
                    availableFingerprints = uiState.allFingerprints,
                    proxies = uiState.proxies,
                    settings = uiState.settings,
                    onNavigateBack = { navController.popBackStack() },
                    onQuickAddProxy = { proxy, onCreated ->
                        viewModel.saveProxy(proxy, autoTest = true, onSaved = onCreated)
                    },
                    onSave = { profile ->
                        viewModel.saveProfile(profile) {
                            navController.popBackStack()
                        }
                    },
                )
            }

            composable(
                route = VeilRoutes.BROWSER,
                arguments = listOf(navArgument("profileId") { type = NavType.LongType }),
            ) { entry ->
                val profileId = entry.arguments?.getLong("profileId") ?: 0L
                val profileFlow = remember(profileId) { viewModel.observeProfile(profileId) }
                val profileWithProxy by profileFlow
                    .collectAsStateWithLifecycle(initialValue = uiState.profiles.firstOrNull { it.profile.id == profileId })

                BrowserScreen(
                    profileWithProxy = profileWithProxy,
                    settings = uiState.settings,
                    repository = viewModel.repository,
                    onClose = { navController.popBackStack() },
                    onEditProfile = { id -> navController.navigate(VeilRoutes.editor(id)) },
                    onRotateSeeds = { viewModel.rotateProfileSeeds(it) },
                    onClearSession = { viewModel.clearProfileSession(it) },
                )
            }
        }
    }

    if (isTopLevel) {
        VeilAdaptiveShell(
            currentRoute = currentRoute,
            onSelectTab = { tab: VeilTopTab ->
                if (currentRoute != tab.route) {
                    navController.navigate(tab.route) {
                        popUpTo(VeilRoutes.PROFILES) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            snackbarHostState = snackbarHostState,
            floatingActionButton = {
                if (currentRoute == VeilRoutes.PROFILES) {
                    FloatingActionButton(
                        onClick = { navController.navigate(VeilRoutes.editor(0L)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_new_profile"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create profile")
                    }
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                mainContent()
            }
        }
    } else {
        mainContent()
    }
}
