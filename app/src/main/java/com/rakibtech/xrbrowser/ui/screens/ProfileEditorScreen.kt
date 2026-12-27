package com.rakibtech.xrbrowser.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rakibtech.xrbrowser.data.model.AppSettings
import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.DeviceFingerprint
import com.rakibtech.xrbrowser.data.model.FingerprintVault
import com.rakibtech.xrbrowser.data.model.ProfileGroups
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyStatus
import com.rakibtech.xrbrowser.data.model.ProxyType
import com.rakibtech.xrbrowser.data.model.VeilUrls
import com.rakibtech.xrbrowser.data.model.WebRtcMode
import com.rakibtech.xrbrowser.ui.components.DeviceIconBadge
import com.rakibtech.xrbrowser.ui.components.StatusPill
import com.rakibtech.xrbrowser.ui.components.proxyStatusColor
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.ProfileAccentColors
import com.rakibtech.xrbrowser.ui.theme.SignalAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditorScreen(
    existingProfile: BrowserProfile?,
    initialPreset: DeviceFingerprint?,
    availableFingerprints: List<DeviceFingerprint>,
    proxies: List<ProxyConfig>,
    settings: AppSettings,
    onNavigateBack: () -> Unit,
    onQuickAddProxy: (ProxyConfig, (Long) -> Unit) -> Unit,
    onSave: (BrowserProfile) -> Unit,
) {
    val defaultPreset = remember(existingProfile, initialPreset, availableFingerprints) {
        initialPreset
            ?: existingProfile?.let { prof ->
                availableFingerprints.firstOrNull { it.id == prof.fingerprintPresetId }
                    ?: FingerprintVault.findById(prof.fingerprintPresetId)
            }
            ?: availableFingerprints.firstOrNull()
            ?: FingerprintVault.presets.first()
    }

    var name by remember(existingProfile) {
        mutableStateOf(existingProfile?.name ?: "${defaultPreset.name.substringBefore(" ")} Identity")
    }
    var groupTag by remember(existingProfile) { mutableStateOf(existingProfile?.groupTag ?: "General") }
    var accentIndex by remember(existingProfile) { mutableIntStateOf(existingProfile?.accentIndex ?: 0) }
    var startUrl by remember(existingProfile) {
        mutableStateOf(existingProfile?.startUrl ?: settings.defaultStartUrl)
    }
    var isPinned by remember(existingProfile) { mutableStateOf(existingProfile?.isPinned ?: false) }
    var notes by remember(existingProfile) { mutableStateOf(existingProfile?.notes.orEmpty()) }

    var selectedPreset by remember(defaultPreset) { mutableStateOf(defaultPreset) }
    var userAgent by remember(existingProfile, defaultPreset) {
        mutableStateOf(existingProfile?.userAgent ?: defaultPreset.userAgent)
    }
    var timezone by remember(existingProfile, defaultPreset) {
        mutableStateOf(existingProfile?.timezone ?: defaultPreset.defaultTimezone)
    }
    var language by remember(existingProfile, defaultPreset) {
        mutableStateOf(existingProfile?.language ?: defaultPreset.defaultLanguage)
    }
    var selectedProxyId by remember(existingProfile) { mutableStateOf(existingProfile?.proxyId) }

    var canvasNoiseEnabled by remember(existingProfile) {
        mutableStateOf(existingProfile?.canvasNoiseEnabled ?: settings.defaultCanvasNoise)
    }
    var canvasNoiseSeed by remember(existingProfile) {
        mutableLongStateOf(existingProfile?.canvasNoiseSeed ?: FingerprintVault.randomNoiseSeed())
    }
    var audioNoiseEnabled by remember(existingProfile) {
        mutableStateOf(existingProfile?.audioNoiseEnabled ?: settings.defaultAudioNoise)
    }
    var audioNoiseSeed by remember(existingProfile) {
        mutableLongStateOf(existingProfile?.audioNoiseSeed ?: FingerprintVault.randomNoiseSeed())
    }
    var webRtcMode by remember(existingProfile) {
        mutableStateOf(existingProfile?.webRtcMode ?: settings.defaultWebRtcMode)
    }
    var doNotTrack by remember(existingProfile) { mutableStateOf(existingProfile?.doNotTrack ?: true) }
    var blockThirdParty by remember(existingProfile) {
        mutableStateOf(existingProfile?.blockThirdPartyCookies ?: false)
    }

    var showFingerprintPicker by remember { mutableStateOf(false) }
    var showAdvancedUa by remember { mutableStateOf(false) }
    var showQuickProxyDialog by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }

    val selectedAccent = ProfileAccentColors[accentIndex.mod(ProfileAccentColors.size)]
    val selectedProxy = proxies.firstOrNull { it.id == selectedProxyId }

    fun saveNow() {
        if (name.isBlank()) {
            nameError = "Profile name is required"
            return
        }
        val built = BrowserProfile(
            id = existingProfile?.id ?: 0L,
            name = name.trim(),
            groupTag = groupTag,
            accentIndex = accentIndex,
            isPinned = isPinned,
            proxyId = selectedProxyId,
            startUrl = startUrl.trim().ifBlank { VeilUrls.LAB_URL },
            notes = notes.trim(),
            fingerprintPresetId = selectedPreset.id,
            deviceName = selectedPreset.name,
            deviceCategory = selectedPreset.category,
            osSummary = "${selectedPreset.osName} ${selectedPreset.osVersion}",
            browserSummary = "${selectedPreset.browserName} ${selectedPreset.browserVersion}",
            userAgent = userAgent.trim().ifBlank { selectedPreset.userAgent },
            platform = selectedPreset.platform,
            screenWidth = selectedPreset.screenWidth,
            screenHeight = selectedPreset.screenHeight,
            devicePixelRatio = selectedPreset.devicePixelRatio,
            hardwareConcurrency = selectedPreset.hardwareConcurrency,
            deviceMemoryGb = selectedPreset.deviceMemoryGb,
            webglVendor = selectedPreset.webglVendor,
            webglRenderer = selectedPreset.webglRenderer,
            touchPoints = selectedPreset.touchPoints,
            isDesktop = selectedPreset.isDesktop,
            realismScore = selectedPreset.realismScore,
            timezone = timezone,
            language = language,
            canvasNoiseEnabled = canvasNoiseEnabled,
            canvasNoiseSeed = canvasNoiseSeed,
            audioNoiseEnabled = audioNoiseEnabled,
            audioNoiseSeed = audioNoiseSeed,
            webRtcMode = webRtcMode,
            doNotTrack = doNotTrack,
            blockThirdPartyCookies = blockThirdParty,
            cookieCount = existingProfile?.cookieCount ?: 0,
            launchCount = existingProfile?.launchCount ?: 0,
            lastLaunchedAt = existingProfile?.lastLaunchedAt,
            createdAt = existingProfile?.createdAt ?: System.currentTimeMillis(),
        )
        onSave(built)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existingProfile == null) "New Browser Profile" else "Edit Profile",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("editor_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        onClick = ::saveNow,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .height(50.dp)
                            .testTag("save_profile_btn"),
                    ) {
                        Icon(Icons.Rounded.Save, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (existingProfile == null) "Create Profile" else "Save Changes")
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Identity Card
                EditorSection(title = "Identity", icon = Icons.Rounded.Tune) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; nameError = null },
                        label = { Text("Profile Name") },
                        isError = nameError != null,
                        supportingText = nameError?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input"),
                    )

                    Spacer(Modifier.height(6.dp))
                    Text("Group Tag", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfileGroups.defaults.forEach { tag ->
                            FilterChip(
                                selected = groupTag == tag,
                                onClick = { groupTag = tag },
                                label = { Text(tag) },
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Badge Accent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ProfileAccentColors.forEachIndexed { idx, color ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { accentIndex = idx },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (accentIndex == idx) 2.5.dp else 0.dp,
                                            color = if (accentIndex == idx) Color.White else Color.Transparent,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (accentIndex == idx) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = "Selected color",
                                            tint = Color(0xFF0B0E14),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = startUrl,
                        onValueChange = { startUrl = it },
                        label = { Text("Start URL") },
                        textStyle = MonoBodyStyle,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        VeilUrls.quickBookmarks.take(4).forEach { (label, url) ->
                            FilterChip(
                                selected = startUrl == url,
                                onClick = { startUrl = url },
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Pin profile to top", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                    }
                }

                // Fingerprint Card
                EditorSection(title = "Device Fingerprint", icon = Icons.Rounded.Fingerprint) {
                    Surface(
                        onClick = { showFingerprintPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, selectedAccent.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("select_fingerprint_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DeviceIconBadge(selectedPreset.category, selectedAccent, sizeDp = 44)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedPreset.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${selectedPreset.osName} ${selectedPreset.osVersion} • ${selectedPreset.resolutionSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(label = "${selectedPreset.realismScore}%", color = ElectricMint, showDot = false)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showFingerprintPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Change Device")
                        }
                        OutlinedButton(
                            onClick = {
                                canvasNoiseSeed = FingerprintVault.randomNoiseSeed()
                                audioNoiseSeed = FingerprintVault.randomNoiseSeed()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Seeds")
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text("Timezone", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FingerprintVault.commonTimezones.forEach { tz ->
                            FilterChip(
                                selected = timezone == tz,
                                onClick = { timezone = tz },
                                label = { Text(tz) },
                            )
                        }
                    }

                    Text("Language", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FingerprintVault.commonLanguages.forEach { lang ->
                            FilterChip(
                                selected = language == lang,
                                onClick = { language = lang },
                                label = { Text(lang) },
                            )
                        }
                    }

                    Surface(
                        onClick = { showAdvancedUa = !showAdvancedUa },
                        color = Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "Custom User-Agent Override",
                                style = MaterialTheme.typography.labelLarge,
                                color = CyberCyan,
                            )
                            Icon(
                                if (showAdvancedUa) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = CyberCyan,
                            )
                        }
                    }

                    AnimatedVisibility(visible = showAdvancedUa) {
                        OutlinedTextField(
                            value = userAgent,
                            onValueChange = { userAgent = it },
                            label = { Text("User-Agent String") },
                            textStyle = MonoBodyStyle,
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Proxy Routing Card
                EditorSection(title = "Proxy Routing", icon = Icons.Rounded.Language) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (selectedProxy != null) {
                                "${selectedProxy.type.label} • ${selectedProxy.endpoint}"
                            } else {
                                "Direct Connection (No Proxy)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selectedProxy != null) ElectricMint else SignalAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = { showQuickProxyDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("editor_quick_add_proxy"),
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    ProxyOptionRow(
                        title = "Direct Connection",
                        subtitle = "Use device network directly",
                        selected = selectedProxyId == null,
                        badgeLabel = "DIRECT",
                        badgeColor = SignalAmber,
                        onClick = { selectedProxyId = null },
                    )

                    proxies.forEach { proxy ->
                        ProxyOptionRow(
                            title = proxy.label,
                            subtitle = proxy.proxyRuleUri,
                            selected = selectedProxyId == proxy.id,
                            badgeLabel = when (proxy.lastStatus) {
                                ProxyStatus.ONLINE -> proxy.lastLatencyMs?.let { "${it}ms" } ?: "ONLINE"
                                ProxyStatus.OFFLINE -> "OFFLINE"
                                ProxyStatus.CHECKING -> "CHECK"
                                ProxyStatus.UNTESTED -> "UNTESTED"
                            },
                            badgeColor = proxyStatusColor(proxy),
                            onClick = { selectedProxyId = proxy.id },
                        )
                    }
                }

                // Anti-Detect Shields
                EditorSection(title = "Anti-Detect Shields", icon = Icons.Rounded.Fingerprint) {
                    Text("WebRTC Leak Protection", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        WebRtcMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = webRtcMode == mode,
                                onClick = { webRtcMode = mode },
                                shape = SegmentedButtonDefaults.itemShape(idx, WebRtcMode.entries.size),
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Text(
                        webRtcMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(6.dp))
                    EditorSwitchRow(
                        title = "Canvas 2D Noise",
                        subtitle = "Seed ${canvasNoiseSeed.toString(16).uppercase().take(8)}",
                        checked = canvasNoiseEnabled,
                        onCheckedChange = { canvasNoiseEnabled = it },
                    )
                    EditorSwitchRow(
                        title = "AudioContext Noise",
                        subtitle = "Subtle audio buffer perturbation",
                        checked = audioNoiseEnabled,
                        onCheckedChange = { audioNoiseEnabled = it },
                    )
                    EditorSwitchRow(
                        title = "Do Not Track Header",
                        subtitle = "Expose navigator.doNotTrack = \"1\"",
                        checked = doNotTrack,
                        onCheckedChange = { doNotTrack = it },
                    )
                    EditorSwitchRow(
                        title = "Block 3rd-Party Cookies",
                        subtitle = "Tighten cross-site tracking prevention",
                        checked = blockThirdParty,
                        onCheckedChange = { blockThirdParty = it },
                    )
                }

                // Notes
                EditorSection(title = "Notes", icon = Icons.Rounded.Tune) {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Internal notes (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showFingerprintPicker) {
        ModalBottomSheet(
            onDismissRequest = { showFingerprintPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Text("Select Device Fingerprint", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(availableFingerprints, key = { it.id }) { fp ->
                        val isCurrent = fp.id == selectedPreset.id
                        Surface(
                            onClick = {
                                selectedPreset = fp
                                userAgent = fp.userAgent
                                timezone = fp.defaultTimezone
                                language = fp.defaultLanguage
                                showFingerprintPicker = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DeviceIconBadge(fp.category, if (isCurrent) ElectricMint else CyberCyan, sizeDp = 40)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fp.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${fp.osName} ${fp.osVersion} • ${fp.browserName} • ${fp.resolutionSummary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill("${fp.realismScore}%", ElectricMint, showDot = false)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickProxyDialog) {
        ModalBottomSheet(
            onDismissRequest = { showQuickProxyDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            QuickProxyFormSheet(
                onSave = { proxy ->
                    onQuickAddProxy(proxy) { newId ->
                        selectedProxyId = newId
                    }
                    showQuickProxyDialog = false
                },
            )
        }
    }
}

@Composable
private fun QuickProxyFormSheet(onSave: (ProxyConfig) -> Unit) {
    var type by remember { mutableStateOf(ProxyType.HTTP) }
    var host by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Quick Add Proxy", style = MaterialTheme.typography.headlineSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ProxyType.entries.forEachIndexed { idx, t ->
                SegmentedButton(
                    selected = type == t,
                    onClick = { type = t },
                    shape = SegmentedButtonDefaults.itemShape(idx, ProxyType.entries.size),
                    label = { Text(t.label) },
                )
            }
        }
        Text(
            text = when (type) {
                ProxyType.HTTP -> "Standard proxy for both HTTP & HTTPS sites (CONNECT tunnel)."
                ProxyType.HTTPS -> "Only if the proxy server itself uses TLS on its port."
                ProxyType.SOCKS5 -> "SOCKS5 tunnel with remote DNS & optional auth."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = host, onValueChange = { host = it.trim(); error = null }, label = { Text("Host / IP") }, singleLine = true, modifier = Modifier.weight(2f))
            OutlinedTextField(value = portText, onValueChange = { portText = it.filter(Char::isDigit).take(5); error = null }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Button(
            onClick = {
                val port = portText.toIntOrNull()
                if (host.isBlank() || port == null || port !in 1..65535) {
                    error = "Provide a valid host and port (1–65535)."
                    return@Button
                }
                onSave(
                    ProxyConfig(
                        label = label.trim().ifBlank { "${type.label} $host" },
                        type = type,
                        host = host,
                        port = port,
                        username = user.trim(),
                        password = pass,
                    ),
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Save & Assign to Profile")
        }
    }
}

@Composable
private fun EditorSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun ProxyOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    badgeLabel: String,
    badgeColor: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MonoBodyStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            StatusPill(label = badgeLabel, color = badgeColor)
        }
    }
}

@Composable
private fun EditorSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
