package com.rakibtech.xrbrowser.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.rakibtech.xrbrowser.data.model.AppThemeMode
import com.rakibtech.xrbrowser.data.model.WebRtcMode
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.viewmodel.VeilUiState

@Composable
fun VaultSettingsScreen(
    uiState: VeilUiState,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetDefaultStartUrl: (String) -> Unit,
    onSetDefaultWebRtcMode: (WebRtcMode) -> Unit,
    onSetDefaultCanvasNoise: (Boolean) -> Unit,
    onSetDefaultAudioNoise: (Boolean) -> Unit,
    onSetClearCacheOnSwitch: (Boolean) -> Unit,
    onSetBlockPopups: (Boolean) -> Unit,
    onClearAllData: () -> Unit,
    onOpenSidebar: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val settings = uiState.settings
    var startUrlDraft by remember(settings.defaultStartUrl) { mutableStateOf(settings.defaultStartUrl) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    IconButton(
                        onClick = onOpenSidebar,
                        modifier = Modifier.testTag("open_sidebar_btn_vault"),
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = ElectricMint,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Privacy Vault",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Text(
                            text = "Global anti-detect engine defaults & storage hygiene",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                SettingsSectionCard(title = "Appearance") {
                    Text(
                        text = "Interface Theme",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, AppThemeMode.entries.size),
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            item {
                SettingsSectionCard(title = "Default Fingerprint Protections") {
                    Text(
                        text = "Default WebRTC Policy",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        WebRtcMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = settings.defaultWebRtcMode == mode,
                                onClick = { onSetDefaultWebRtcMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, WebRtcMode.entries.size),
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    ToggleSettingRow(
                        title = "Canvas 2D Noise",
                        subtitle = "Inject deterministic per-profile pixel perturbation",
                        checked = settings.defaultCanvasNoise,
                        onCheckedChange = onSetDefaultCanvasNoise,
                        testTag = "toggle_default_canvas",
                    )
                    ToggleSettingRow(
                        title = "AudioContext Noise",
                        subtitle = "Mask audio buffer entropy across profiles",
                        checked = settings.defaultAudioNoise,
                        onCheckedChange = onSetDefaultAudioNoise,
                        testTag = "toggle_default_audio",
                    )
                }
            }

            item {
                SettingsSectionCard(title = "Session Isolation") {
                    OutlinedTextField(
                        value = startUrlDraft,
                        onValueChange = { startUrlDraft = it },
                        label = { Text("Default New Profile Start URL") },
                        textStyle = MonoBodyStyle,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(
                            onClick = { onSetDefaultStartUrl(startUrlDraft) },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Save URL")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ToggleSettingRow(
                        title = "Wipe WebView Cache on Switch",
                        subtitle = "Clear HTTP cache & WebStorage when launching another profile",
                        checked = settings.clearCacheOnProfileSwitch,
                        onCheckedChange = onSetClearCacheOnSwitch,
                        testTag = "toggle_clear_cache_switch",
                    )
                    ToggleSettingRow(
                        title = "Block Unsolicited Pop-ups",
                        subtitle = "Allow user-tapped links & redirects in new tabs while blocking auto-popups",
                        checked = settings.blockPopups,
                        onCheckedChange = onSetBlockPopups,
                        testTag = "toggle_block_popups",
                    )
                }
            }

            item {
                SettingsSectionCard(title = "Local Storage & Hygiene") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = CyberCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "All ${uiState.profiles.size} profiles, ${uiState.proxies.size} proxies, and cookie snapshots stay strictly on this device in encrypted app storage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_all_sessions_btn"),
                    ) {
                        Icon(Icons.Rounded.CleaningServices, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear All Browsing Sessions & Cookies")
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear All Sessions?") },
            text = {
                Text("This clears all saved cookie snapshots, WebStorage, and WebView cache across all profiles. Your profiles and proxies will remain intact.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
