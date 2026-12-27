package com.rakibtech.xrbrowser.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogLevel
import com.rakibtech.xrbrowser.data.network.DownloadState
import com.rakibtech.xrbrowser.data.network.GithubUpdateManager
import com.rakibtech.xrbrowser.ui.components.AboutAppDialog
import com.rakibtech.xrbrowser.ui.components.AppSidebarDrawerContent
import com.rakibtech.xrbrowser.ui.components.DownloadProgressDialog
import com.rakibtech.xrbrowser.ui.components.UpdateCheckDialog
import com.rakibtech.xrbrowser.ui.components.VeilAdaptiveShell
import com.rakibtech.xrbrowser.ui.components.VeilTopTab
import com.rakibtech.xrbrowser.ui.screens.BrowserScreen
import com.rakibtech.xrbrowser.ui.screens.FingerprintsScreen
import com.rakibtech.xrbrowser.ui.screens.LogsScreen
import com.rakibtech.xrbrowser.ui.screens.ProfileEditorScreen
import com.rakibtech.xrbrowser.ui.screens.ProfilesScreen
import com.rakibtech.xrbrowser.ui.screens.ProxiesScreen
import com.rakibtech.xrbrowser.ui.screens.VaultSettingsScreen
import com.rakibtech.xrbrowser.ui.viewmodel.VeilViewModel
import kotlinx.coroutines.launch

object VeilRoutes {
    const val PROFILES = "profiles"
    const val FINGERPRINTS = "fingerprints"
    const val PROXIES = "proxies"
    const val LOGS = "logs"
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
    val updateCheckState by viewModel.updateCheckState.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showAboutDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val logEntries by ConnectionLogStore.entries.collectAsStateWithLifecycle()
    val logsAlertCount = remember(logEntries) {
        logEntries.count { it.level == LogLevel.ERROR || it.level == LogLevel.LEAK }
    }
    val openSidebar: () -> Unit = { scope.launch { drawerState.open() } }
    val navigateTopTab: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(VeilRoutes.PROFILES) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isTopLevel = currentRoute in setOf(
        VeilRoutes.PROFILES,
        VeilRoutes.FINGERPRINTS,
        VeilRoutes.PROXIES,
        VeilRoutes.LOGS,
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
                    onOpenSidebar = openSidebar,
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
                    onOpenSidebar = openSidebar,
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
                    onOpenSidebar = openSidebar,
                )
            }

            composable(VeilRoutes.LOGS) {
                LogsScreen(
                    onNotify = { viewModel.notifyMessage(it) },
                    onOpenSidebar = openSidebar,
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
                    onOpenSidebar = openSidebar,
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
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                AppSidebarDrawerContent(
                    currentRoute = currentRoute,
                    profileCount = uiState.profiles.size,
                    proxyCount = uiState.proxies.size,
                    onlineProxyCount = uiState.onlineProxyCount,
                    logsAlertCount = logsAlertCount,
                    githubRepo = GithubUpdateManager.DEFAULT_GITHUB_REPO,
                    updateState = updateCheckState,
                    onNavigateProfiles = {
                        scope.launch { drawerState.close() }
                        navigateTopTab(VeilRoutes.PROFILES)
                    },
                    onNavigateLogs = {
                        scope.launch { drawerState.close() }
                        navigateTopTab(VeilRoutes.LOGS)
                    },
                    onOpenCheckUpdate = {
                        scope.launch { drawerState.close() }
                        showUpdateDialog = true
                        viewModel.checkForUpdate()
                    },
                    onOpenAbout = {
                        scope.launch { drawerState.close() }
                        showAboutDialog = true
                    },
                )
            },
        ) {
            VeilAdaptiveShell(
                currentRoute = currentRoute,
                onSelectTab = { tab: VeilTopTab -> navigateTopTab(tab.route) },
                snackbarHostState = snackbarHostState,
                logsAlertCount = logsAlertCount,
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
        }
    } else {
        mainContent()
    }

    if (showAboutDialog) {
        AboutAppDialog(
            githubRepo = GithubUpdateManager.DEFAULT_GITHUB_REPO,
            onCheckUpdate = {
                showUpdateDialog = true
                viewModel.checkForUpdate()
            },
            onDismiss = { showAboutDialog = false },
        )
    }

    if (showUpdateDialog) {
        UpdateCheckDialog(
            githubRepo = GithubUpdateManager.DEFAULT_GITHUB_REPO,
            state = updateCheckState,
            onRecheck = { viewModel.checkForUpdate() },
            onStartDownload = { release ->
                showUpdateDialog = false
                viewModel.startUpdateDownload(release)
            },
            onDismiss = { showUpdateDialog = false },
        )
    }

    if (downloadState != DownloadState.Idle) {
        DownloadProgressDialog(
            state = downloadState,
            onCancel = { viewModel.cancelUpdateDownload() },
            onInstall = { completed -> viewModel.installDownloadedUpdate(completed) },
            onDismiss = { viewModel.dismissDownloadWindow() },
        )
    }
}
