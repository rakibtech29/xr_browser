package com.rakibtech.xrbrowser.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rakibtech.xrbrowser.data.local.SettingsDataStore
import com.rakibtech.xrbrowser.data.local.VeilDatabase
import com.rakibtech.xrbrowser.data.model.AppSettings
import com.rakibtech.xrbrowser.data.model.AppThemeMode
import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.CustomFingerprintEntity
import com.rakibtech.xrbrowser.data.model.DeviceFingerprint
import com.rakibtech.xrbrowser.data.model.FingerprintVault
import com.rakibtech.xrbrowser.data.model.ProfileWithProxy
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyParser
import com.rakibtech.xrbrowser.data.model.ProxyStatus
import com.rakibtech.xrbrowser.data.model.ProxyType
import com.rakibtech.xrbrowser.data.model.WebRtcMode
import com.rakibtech.xrbrowser.data.network.DownloadState
import com.rakibtech.xrbrowser.data.network.GithubReleaseInfo
import com.rakibtech.xrbrowser.data.network.GithubUpdateManager
import com.rakibtech.xrbrowser.data.network.InstallLaunchResult
import com.rakibtech.xrbrowser.data.network.ProxyTester
import com.rakibtech.xrbrowser.data.network.UpdateCheckState
import com.rakibtech.xrbrowser.data.repository.VeilRepository
import com.rakibtech.xrbrowser.engine.CookieIsolationManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VeilUiState(
    val profiles: List<ProfileWithProxy> = emptyList(),
    val proxies: List<ProxyConfig> = emptyList(),
    val customFingerprints: List<DeviceFingerprint> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val isTestingAllProxies: Boolean = false,
    val profileCountByProxyId: Map<Long, Int> = emptyMap(),
) {
    val allFingerprints: List<DeviceFingerprint>
        get() = customFingerprints + FingerprintVault.presets

    val onlineProxyCount: Int
        get() = proxies.count { it.lastStatus == ProxyStatus.ONLINE }

    val proxiedProfileCount: Int
        get() = profiles.count { it.profile.proxyId != null }

    val averageRealismScore: Int
        get() = if (profiles.isEmpty()) 98 else profiles.map { it.profile.realismScore }.average().toInt()
}

class VeilViewModel(application: Application) : AndroidViewModel(application) {
    val repository: VeilRepository

    private val _isTestingAll = MutableStateFlow(false)
    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val updateManager = GithubUpdateManager()
    private val _updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateCheckState: StateFlow<UpdateCheckState> = _updateCheckState.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()
    private var downloadJob: Job? = null

    // Pending preset when user taps "Use Fingerprint" from the Fingerprints tab
    private val _pendingFingerprintPreset = MutableStateFlow<DeviceFingerprint?>(null)
    val pendingFingerprintPreset: StateFlow<DeviceFingerprint?> = _pendingFingerprintPreset.asStateFlow()

    init {
        val db = VeilDatabase.getInstance(application)
        val settingsStore = SettingsDataStore(application)
        repository = VeilRepository(
            profileDao = db.profileDao(),
            proxyDao = db.proxyDao(),
            cookieDao = db.cookieDao(),
            customFingerprintDao = db.customFingerprintDao(),
            settingsDataStore = settingsStore,
            proxyTester = ProxyTester(),
        )
    }

    val uiState: StateFlow<VeilUiState> = combine(
        repository.profilesWithProxy,
        repository.proxies,
        repository.customFingerprints,
        repository.settings,
        _isTestingAll,
    ) { profiles, proxies, customPrints, settings, testingAll ->
        val counts = profiles
            .mapNotNull { it.profile.proxyId }
            .groupingBy { it }
            .eachCount()
        VeilUiState(
            profiles = profiles,
            proxies = proxies,
            customFingerprints = customPrints,
            settings = settings,
            isTestingAllProxies = testingAll,
            profileCountByProxyId = counts,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VeilUiState(),
    )

    fun observeProfile(profileId: Long): Flow<ProfileWithProxy?> =
        repository.observeProfileWithProxy(profileId)

    fun selectPresetForNewProfile(preset: DeviceFingerprint) {
        _pendingFingerprintPreset.value = preset
    }

    fun consumePendingPreset(): DeviceFingerprint? {
        val preset = _pendingFingerprintPreset.value
        _pendingFingerprintPreset.value = null
        return preset
    }

    fun saveProfile(profile: BrowserProfile, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveProfile(profile)
            emitToast(if (profile.id == 0L) "Profile \"${profile.name}\" created" else "Profile updated")
            onSaved(id)
        }
    }

    fun duplicateProfile(profile: BrowserProfile) {
        viewModelScope.launch {
            repository.duplicateProfile(profile)
            emitToast("Cloned with new Canvas & Audio seeds")
        }
    }

    fun rotateProfileSeeds(profileId: Long) {
        viewModelScope.launch {
            repository.rotateProfileFingerprintSeeds(profileId)
            emitToast("Fingerprint noise seeds rotated")
        }
    }

    fun togglePin(profile: BrowserProfile) {
        viewModelScope.launch {
            repository.setProfilePinned(profile.id, !profile.isPinned)
        }
    }

    fun deleteProfile(profile: BrowserProfile) {
        viewModelScope.launch {
            repository.deleteProfile(profile.id)
            emitToast("Deleted \"${profile.name}\"")
        }
    }

    fun clearProfileSession(profileId: Long) {
        viewModelScope.launch {
            repository.clearCookiesForProfile(profileId)
            CookieIsolationManager.clearLiveSession(clearCache = true)
            emitToast("Profile cookies & storage cleared")
        }
    }

    fun clearAllBrowserData() {
        viewModelScope.launch {
            repository.clearAllCookieSnapshots()
            CookieIsolationManager.clearLiveSession(clearCache = true)
            emitToast("All cached sessions & cookies cleared")
        }
    }

    fun recordLaunch(profileId: Long) {
        viewModelScope.launch {
            repository.recordProfileLaunch(profileId)
        }
    }

    fun saveProxy(proxy: ProxyConfig, autoTest: Boolean = true, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.saveProxy(proxy)
            val saved = proxy.copy(id = id)
            emitToast(if (proxy.id == 0L) "Proxy added" else "Proxy updated")
            onSaved(id)
            if (autoTest) {
                val checked = repository.testProxy(saved)
                val statusMsg = if (checked.lastStatus == ProxyStatus.ONLINE) {
                    "Proxy online (${checked.lastLatencyMs} ms)"
                } else {
                    checked.lastError ?: "Proxy unreachable"
                }
                emitToast(statusMsg)
            }
        }
    }

    fun importProxiesBulk(rawText: String, defaultType: ProxyType, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val parsed = ProxyParser.parseBulk(rawText, defaultType)
            if (parsed.isEmpty()) {
                emitToast("No valid proxies found in text")
                onDone(0)
                return@launch
            }
            repository.saveProxiesBulk(parsed)
            emitToast("Imported ${parsed.size} prox${if (parsed.size == 1) "y" else "ies"}")
            onDone(parsed.size)
        }
    }

    fun deleteProxy(proxy: ProxyConfig) {
        viewModelScope.launch {
            repository.deleteProxy(proxy.id)
            emitToast("Removed proxy ${proxy.endpoint}")
        }
    }

    fun testProxy(proxy: ProxyConfig) {
        viewModelScope.launch {
            val updated = repository.testProxy(proxy)
            if (updated.lastStatus == ProxyStatus.ONLINE) {
                val ipSuffix = updated.lastResolvedIp?.let { " • $it" }.orEmpty()
                emitToast("${updated.label}: ${updated.lastLatencyMs} ms$ipSuffix")
            } else {
                emitToast("${updated.label}: ${updated.lastError ?: "Unreachable"}")
            }
        }
    }

    fun testAllProxies() {
        if (_isTestingAll.value) return
        viewModelScope.launch {
            _isTestingAll.value = true
            try {
                repository.testAllProxies()
                emitToast("Finished testing all proxies")
            } finally {
                _isTestingAll.value = false
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDefaultStartUrl(url: String) {
        viewModelScope.launch {
            repository.setDefaultStartUrl(url)
            emitToast("Default start page updated")
        }
    }

    fun setDefaultWebRtcMode(mode: WebRtcMode) {
        viewModelScope.launch { repository.setDefaultWebRtcMode(mode) }
    }

    fun setDefaultCanvasNoise(enabled: Boolean) {
        viewModelScope.launch { repository.setDefaultCanvasNoise(enabled) }
    }

    fun setDefaultAudioNoise(enabled: Boolean) {
        viewModelScope.launch { repository.setDefaultAudioNoise(enabled) }
    }

    fun setClearCacheOnSwitch(enabled: Boolean) {
        viewModelScope.launch { repository.setClearCacheOnSwitch(enabled) }
    }

    fun setBlockPopups(enabled: Boolean) {
        viewModelScope.launch { repository.setBlockPopups(enabled) }
    }

    fun checkForUpdate() {
        _updateCheckState.value = UpdateCheckState.Checking
        viewModelScope.launch {
            _updateCheckState.value = updateManager.checkLatestRelease(GithubUpdateManager.DEFAULT_GITHUB_REPO)
        }
    }

    fun startUpdateDownload(release: GithubReleaseInfo) {
        if (downloadJob?.isActive == true) return
        downloadJob = viewModelScope.launch {
            _downloadState.value = DownloadState.Downloading(
                fileName = release.apkName ?: "xr-browser-${release.version}.apk",
                version = release.version,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes,
                speedBytesPerSec = 0.0,
                etaSeconds = null,
            )
            val finalState = updateManager.downloadApk(getApplication(), release) { progress ->
                _downloadState.value = progress
            }
            _downloadState.value = finalState
            if (finalState is DownloadState.Completed) {
                emitToast("Update v${finalState.version} downloaded")
            } else if (finalState is DownloadState.Error) {
                emitToast(finalState.message)
            }
        }
    }

    fun cancelUpdateDownload() {
        updateManager.cancelDownload()
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = DownloadState.Cancelled
    }

    fun dismissDownloadWindow() {
        if (downloadJob?.isActive != true) {
            _downloadState.value = DownloadState.Idle
        }
    }

    fun installDownloadedUpdate(state: DownloadState.Completed) {
        when (val result = updateManager.installApk(getApplication(), state.file)) {
            InstallLaunchResult.Launched -> emitToast("Opening Android installer...")
            InstallLaunchResult.PermissionRequired ->
                emitToast("Allow 'Install unknown apps' for XR Browser, then tap Install again")
            is InstallLaunchResult.Failed -> emitToast(result.message)
        }
    }

    fun saveCustomFingerprint(entity: CustomFingerprintEntity) {
        viewModelScope.launch {
            repository.saveCustomFingerprint(entity)
            emitToast("Saved \"${entity.name}\" to Fingerprint Vault")
        }
    }

    fun importCustomFingerprints(entities: List<CustomFingerprintEntity>) {
        viewModelScope.launch {
            repository.saveCustomFingerprintsBulk(entities)
            val label = if (entities.size == 1) "1 fingerprint" else "${entities.size} fingerprints"
            emitToast("Imported $label from JSON")
        }
    }

    fun deleteCustomFingerprint(id: String, name: String) {
        viewModelScope.launch {
            repository.deleteCustomFingerprint(id)
            emitToast("Deleted \"$name\"")
        }
    }

    fun notifyMessage(message: String) {
        emitToast(message)
    }

    fun createQuickRandomProfile(onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val pool = uiState.value.allFingerprints.ifEmpty { FingerprintVault.presets }
            val preset = pool.random()
            val settings = uiState.value.settings
            val num = uiState.value.profiles.size + 1
            val profile = BrowserProfile.fromPreset(
                name = "${preset.name.substringBefore(" ")} #$num",
                preset = preset,
                groupTag = "General",
                accentIndex = num % 8,
                startUrl = settings.defaultStartUrl,
            ).copy(
                webRtcMode = settings.defaultWebRtcMode,
                canvasNoiseEnabled = settings.defaultCanvasNoise,
                audioNoiseEnabled = settings.defaultAudioNoise,
            )
            val id = repository.saveProfile(profile)
            emitToast("Generated ${preset.name} profile")
            onCreated(id)
        }
    }

    private fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }
}
