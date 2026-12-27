package com.rakibtech.xrbrowser.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object ProfileGroups {
    val defaults = listOf("General", "Work", "E-Commerce", "Social", "Research", "QA")
}

object VeilUrls {
    const val LAB_URL = "veil://lab"
    val quickBookmarks = listOf(
        "Fingerprint Lab" to LAB_URL,
        "BrowserLeaks IP" to "https://browserleaks.com/ip",
        "DuckDuckGo" to "https://duckduckgo.com",
        "AmIUnique" to "https://amiunique.org/fingerprint",
        "PixelScan" to "https://pixelscan.net",
        "Whoer" to "https://whoer.net",
    )
}

@Entity(
    tableName = "browser_profiles",
    foreignKeys = [
        ForeignKey(
            entity = ProxyConfig::class,
            parentColumns = ["id"],
            childColumns = ["proxyId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("proxyId")],
)
data class BrowserProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val groupTag: String = "General",
    val accentIndex: Int = 0,
    val isPinned: Boolean = false,
    val proxyId: Long? = null,
    val startUrl: String = VeilUrls.LAB_URL,
    val notes: String = "",
    // Device Fingerprint snapshot (customizable per profile)
    val fingerprintPresetId: String,
    val deviceName: String,
    val deviceCategory: DeviceCategory,
    val osSummary: String,
    val browserSummary: String,
    val userAgent: String,
    val platform: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val devicePixelRatio: Float,
    val hardwareConcurrency: Int,
    val deviceMemoryGb: Int,
    val webglVendor: String,
    val webglRenderer: String,
    val touchPoints: Int,
    val isDesktop: Boolean,
    val realismScore: Int,
    // Anti-detect privacy settings
    val timezone: String,
    val language: String,
    val canvasNoiseEnabled: Boolean = true,
    val canvasNoiseSeed: Long = FingerprintVault.randomNoiseSeed(),
    val audioNoiseEnabled: Boolean = true,
    val audioNoiseSeed: Long = FingerprintVault.randomNoiseSeed(),
    val webRtcMode: WebRtcMode = WebRtcMode.DISABLED,
    val doNotTrack: Boolean = true,
    val blockThirdPartyCookies: Boolean = false,
    // Session metadata
    val cookieCount: Int = 0,
    val launchCount: Int = 0,
    val lastLaunchedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val shortCanvasHash: String
        get() = canvasNoiseSeed.toString(16).uppercase().padStart(8, '0').take(8)

    val resolutionSummary: String
        get() = "${screenWidth}×${screenHeight} @${if (devicePixelRatio % 1f == 0f) devicePixelRatio.toInt() else devicePixelRatio}x"

    companion object {
        fun fromPreset(
            name: String,
            preset: DeviceFingerprint,
            groupTag: String = "General",
            accentIndex: Int = 0,
            proxyId: Long? = null,
            startUrl: String = VeilUrls.LAB_URL,
            isPinned: Boolean = false,
            notes: String = "",
        ): BrowserProfile = BrowserProfile(
            name = name,
            groupTag = groupTag,
            accentIndex = accentIndex,
            isPinned = isPinned,
            proxyId = proxyId,
            startUrl = startUrl,
            notes = notes,
            fingerprintPresetId = preset.id,
            deviceName = preset.name,
            deviceCategory = preset.category,
            osSummary = "${preset.osName} ${preset.osVersion}",
            browserSummary = "${preset.browserName} ${preset.browserVersion}",
            userAgent = preset.userAgent,
            platform = preset.platform,
            screenWidth = preset.screenWidth,
            screenHeight = preset.screenHeight,
            devicePixelRatio = preset.devicePixelRatio,
            hardwareConcurrency = preset.hardwareConcurrency,
            deviceMemoryGb = preset.deviceMemoryGb,
            webglVendor = preset.webglVendor,
            webglRenderer = preset.webglRenderer,
            touchPoints = preset.touchPoints,
            isDesktop = preset.isDesktop,
            realismScore = preset.realismScore,
            timezone = preset.defaultTimezone,
            language = preset.defaultLanguage,
        )
    }
}

data class ProfileWithProxy(
    @Embedded val profile: BrowserProfile,
    @Relation(
        parentColumn = "proxyId",
        entityColumn = "id",
    )
    val proxy: ProxyConfig?,
)
