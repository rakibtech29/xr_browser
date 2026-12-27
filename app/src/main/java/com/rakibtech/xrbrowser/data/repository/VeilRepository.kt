package com.rakibtech.xrbrowser.data.repository

import com.rakibtech.xrbrowser.data.local.CookieDao
import com.rakibtech.xrbrowser.data.local.CustomFingerprintDao
import com.rakibtech.xrbrowser.data.local.ProfileDao
import com.rakibtech.xrbrowser.data.local.ProxyDao
import com.rakibtech.xrbrowser.data.local.SettingsDataStore
import com.rakibtech.xrbrowser.data.model.AppSettings
import com.rakibtech.xrbrowser.data.model.AppThemeMode
import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.CustomFingerprintEntity
import com.rakibtech.xrbrowser.data.model.DeviceFingerprint
import com.rakibtech.xrbrowser.data.model.FingerprintVault
import com.rakibtech.xrbrowser.data.model.ProfileCookieEntry
import com.rakibtech.xrbrowser.data.model.ProfileWithProxy
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyStatus
import com.rakibtech.xrbrowser.data.model.WebRtcMode
import com.rakibtech.xrbrowser.data.network.ProxyTester
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class VeilRepository(
    private val profileDao: ProfileDao,
    private val proxyDao: ProxyDao,
    private val cookieDao: CookieDao,
    private val customFingerprintDao: CustomFingerprintDao,
    private val settingsDataStore: SettingsDataStore,
    private val proxyTester: ProxyTester,
) {
    val profilesWithProxy: Flow<List<ProfileWithProxy>> = profileDao.observeProfilesWithProxy()
    val proxies: Flow<List<ProxyConfig>> = proxyDao.observeAllProxies()
    val settings: Flow<AppSettings> = settingsDataStore.settingsFlow
    val customFingerprints: Flow<List<DeviceFingerprint>> =
        customFingerprintDao.observeAll().map { list -> list.map { it.toDeviceFingerprint() } }

    fun observeProfileWithProxy(id: Long): Flow<ProfileWithProxy?> =
        profileDao.observeProfileWithProxy(id)

    suspend fun getProfileWithProxy(id: Long): ProfileWithProxy? =
        profileDao.getProfileWithProxy(id)

    suspend fun saveProfile(profile: BrowserProfile): Long {
        return if (profile.id == 0L) {
            profileDao.insertProfile(profile)
        } else {
            profileDao.updateProfile(profile)
            profile.id
        }
    }

    suspend fun duplicateProfile(source: BrowserProfile): Long {
        val copy = source.copy(
            id = 0L,
            name = "${source.name} Copy",
            isPinned = false,
            canvasNoiseSeed = FingerprintVault.randomNoiseSeed(),
            audioNoiseSeed = FingerprintVault.randomNoiseSeed(),
            cookieCount = 0,
            launchCount = 0,
            lastLaunchedAt = null,
            createdAt = System.currentTimeMillis(),
        )
        return profileDao.insertProfile(copy)
    }

    suspend fun rotateProfileFingerprintSeeds(profileId: Long) {
        val existing = profileDao.getProfileById(profileId) ?: return
        profileDao.updateProfile(
            existing.copy(
                canvasNoiseSeed = FingerprintVault.randomNoiseSeed(),
                audioNoiseSeed = FingerprintVault.randomNoiseSeed(),
            ),
        )
    }

    suspend fun deleteProfile(profileId: Long) = profileDao.deleteProfileById(profileId)

    suspend fun setProfilePinned(profileId: Long, pinned: Boolean) =
        profileDao.setPinned(profileId, pinned)

    suspend fun recordProfileLaunch(profileId: Long) =
        profileDao.recordLaunch(profileId, System.currentTimeMillis())

    suspend fun saveProxy(proxy: ProxyConfig): Long {
        return if (proxy.id == 0L) {
            proxyDao.insertProxy(proxy)
        } else {
            proxyDao.updateProxy(proxy)
            proxy.id
        }
    }

    suspend fun saveProxiesBulk(proxies: List<ProxyConfig>): List<Long> =
        proxyDao.insertProxies(proxies)

    suspend fun deleteProxy(proxyId: Long) = proxyDao.deleteProxyById(proxyId)

    suspend fun testProxy(proxy: ProxyConfig): ProxyConfig {
        val checking = proxy.copy(lastStatus = ProxyStatus.CHECKING, lastError = null)
        proxyDao.updateProxy(checking)

        val result = proxyTester.check(proxy)
        val updated = proxy.copy(
            lastStatus = if (result.reachable) ProxyStatus.ONLINE else ProxyStatus.OFFLINE,
            lastLatencyMs = result.latencyMs,
            lastResolvedIp = result.exitIp ?: proxy.lastResolvedIp,
            lastCheckedAt = System.currentTimeMillis(),
            lastError = result.errorMessage,
        )
        proxyDao.updateProxy(updated)
        return updated
    }

    suspend fun testAllProxies() {
        val all = proxyDao.getAllProxies()
        all.forEach { testProxy(it) }
    }

    suspend fun getCookiesForProfile(profileId: Long): List<ProfileCookieEntry> =
        cookieDao.getCookiesForProfile(profileId)

    suspend fun saveCookieSnapshot(profileId: Long, originUrl: String, cookieHeader: String) {
        cookieDao.upsertCookie(
            ProfileCookieEntry(
                profileId = profileId,
                originUrl = originUrl,
                cookieHeader = cookieHeader,
            ),
        )
        val total = cookieDao.getCookiesForProfile(profileId)
            .sumOf { entry -> entry.cookieHeader.split(";").count { it.contains("=") } }
        profileDao.updateCookieCount(profileId, total)
    }

    suspend fun clearCookiesForProfile(profileId: Long) {
        cookieDao.clearCookiesForProfile(profileId)
        profileDao.updateCookieCount(profileId, 0)
    }

    suspend fun clearAllCookieSnapshots() {
        cookieDao.clearAllCookies()
    }

    suspend fun saveCustomFingerprint(entity: CustomFingerprintEntity) =
        customFingerprintDao.insert(entity)

    suspend fun saveCustomFingerprintsBulk(entities: List<CustomFingerprintEntity>) =
        customFingerprintDao.insertAll(entities)

    suspend fun deleteCustomFingerprint(id: String) =
        customFingerprintDao.deleteById(id)

    suspend fun setThemeMode(mode: AppThemeMode) = settingsDataStore.setThemeMode(mode)
    suspend fun setDefaultStartUrl(url: String) = settingsDataStore.setDefaultStartUrl(url)
    suspend fun setDefaultWebRtcMode(mode: WebRtcMode) = settingsDataStore.setDefaultWebRtcMode(mode)
    suspend fun setDefaultCanvasNoise(enabled: Boolean) = settingsDataStore.setDefaultCanvasNoise(enabled)
    suspend fun setDefaultAudioNoise(enabled: Boolean) = settingsDataStore.setDefaultAudioNoise(enabled)
    suspend fun setClearCacheOnSwitch(enabled: Boolean) = settingsDataStore.setClearCacheOnSwitch(enabled)
    suspend fun setBlockPopups(enabled: Boolean) = settingsDataStore.setBlockPopups(enabled)
    suspend fun setGithubRepo(repoSlug: String) = settingsDataStore.setGithubRepo(repoSlug)
}
