package com.rakibtech.xrbrowser.data.model

enum class AppThemeMode(val label: String) {
    DARK("Obsidian"),
    LIGHT("Daylight"),
    SYSTEM("System"),
}

data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val defaultStartUrl: String = VeilUrls.LAB_URL,
    val defaultWebRtcMode: WebRtcMode = WebRtcMode.DISABLED,
    val defaultCanvasNoise: Boolean = true,
    val defaultAudioNoise: Boolean = true,
    val clearCacheOnProfileSwitch: Boolean = true,
    val blockPopups: Boolean = true,
    val githubRepo: String = "",
)
