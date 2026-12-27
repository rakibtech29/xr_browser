package com.rakibtech.xrbrowser.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rakibtech.xrbrowser.R
import com.rakibtech.xrbrowser.data.model.CustomFingerprintEntity
import com.rakibtech.xrbrowser.data.model.DeviceCategory
import com.rakibtech.xrbrowser.data.model.DeviceFingerprint
import com.rakibtech.xrbrowser.data.model.DeviceFingerprintJson
import com.rakibtech.xrbrowser.data.model.FingerprintVault
import com.rakibtech.xrbrowser.ui.components.DeviceIconBadge
import com.rakibtech.xrbrowser.ui.components.MonoMetaChip
import com.rakibtech.xrbrowser.ui.components.StatusPill
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.ProfileAccentColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FingerprintsScreen(
    customFingerprints: List<DeviceFingerprint>,
    onUseFingerprint: (DeviceFingerprint) -> Unit,
    onSaveCustomFingerprint: (CustomFingerprintEntity) -> Unit,
    onImportJsonFingerprints: (List<CustomFingerprintEntity>) -> Unit,
    onDeleteCustomFingerprint: (String, String) -> Unit,
    onNotify: (String) -> Unit,
    onOpenSidebar: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember { mutableStateOf<DeviceCategory?>(null) }
    var showCustomOnly by remember { mutableStateOf(false) }
    var inspectedPrint by remember { mutableStateOf<DeviceFingerprint?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }

    val allFingerprints = remember(customFingerprints) {
        customFingerprints + FingerprintVault.presets
    }

    val filteredFingerprints by remember(allFingerprints, selectedCategory, showCustomOnly) {
        derivedStateOf {
            allFingerprints.filter { fp ->
                val matchesCustom = !showCustomOnly || !fp.isPremium
                val matchesCategory = selectedCategory == null || fp.category == selectedCategory
                matchesCustom && matchesCategory
            }
        }
    }

    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = onOpenSidebar,
                            modifier = Modifier.testTag("open_sidebar_btn_prints"),
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = CyberCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Fingerprint Vault",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${FingerprintVault.presets.size} built-in • ${customFingerprints.size} custom",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    Button(
                        onClick = { showAddSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("add_custom_fp_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item {
                FingerprintHeroBanner()
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedCategory == null && !showCustomOnly,
                        onClick = {
                            selectedCategory = null
                            showCustomOnly = false
                        },
                        label = { Text("All (${allFingerprints.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary,
                        ),
                        modifier = Modifier.testTag("fp_filter_all"),
                    )
                    FilterChip(
                        selected = showCustomOnly,
                        onClick = {
                            showCustomOnly = !showCustomOnly
                            if (showCustomOnly) selectedCategory = null
                        },
                        label = { Text("Custom (${customFingerprints.size})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.testTag("fp_filter_custom"),
                    )
                    DeviceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                showCustomOnly = false
                            },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary,
                            ),
                            modifier = Modifier.testTag("fp_filter_${cat.name.lowercase()}"),
                        )
                    }
                }
            }

            if (filteredFingerprints.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "No custom fingerprints yet",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Add your own device fingerprint manually or import one or more via JSON.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { showAddSheet = true },
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Add Manual / JSON")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = filteredFingerprints,
                    key = { it.id },
                ) { fp ->
                    FingerprintCard(
                        fingerprint = fp,
                        onClick = { inspectedPrint = fp },
                        onUse = { onUseFingerprint(fp) },
                    )
                }
            }
        }
    }

    inspectedPrint?.let { fp ->
        ModalBottomSheet(
            onDismissRequest = { inspectedPrint = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            FingerprintDetailSheet(
                fingerprint = fp,
                onCopyJson = {
                    val json = DeviceFingerprintJson.toJsonString(fp)
                    clipboardManager.setText(AnnotatedString(json))
                    onNotify("Copied JSON for \"${fp.name}\"")
                },
                onDeleteCustom = if (!fp.isPremium) {
                    {
                        inspectedPrint = null
                        onDeleteCustomFingerprint(fp.id, fp.name)
                    }
                } else {
                    null
                },
                onUse = {
                    inspectedPrint = null
                    onUseFingerprint(fp)
                },
            )
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            AddCustomFingerprintSheet(
                onSaveManual = { entity ->
                    onSaveCustomFingerprint(entity)
                    showAddSheet = false
                },
                onImportJson = { list ->
                    onImportJsonFingerprints(list)
                    showAddSheet = false
                },
            )
        }
    }
}

@Composable
private fun FingerprintHeroBanner() {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_fingerprint_vault_1798374739041)
    } else {
        null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = Color(0xFF0E141F),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 6.8f),
        ) {
            AsyncImage(
                model = R.drawable.img_fingerprint_vault_1798374739041,
                contentDescription = "Premium device fingerprints illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xF00B0E14), Color(0xBA0B0E14), Color(0x280B0E14)),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                StatusPill(label = "JSON + MANUAL IMPORT", color = ElectricMint)
                Column {
                    Text(
                        text = "Hardware-Consistent Prints",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color(0xFFEDF2F9),
                    )
                    Text(
                        text = "Use built-in flagships or import custom JSON fingerprints.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF99A7BD),
                    )
                }
            }
        }
    }
}

@Composable
private fun FingerprintCard(
    fingerprint: DeviceFingerprint,
    onClick: () -> Unit,
    onUse: () -> Unit,
) {
    val accent = ProfileAccentColors[fingerprint.category.ordinal % ProfileAccentColors.size]

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("fingerprint_card_${fingerprint.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (!fingerprint.isPremium) CyberCyan.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DeviceIconBadge(category = fingerprint.category, accentColor = accent, sizeDp = 44)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = fingerprint.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        if (fingerprint.isPremium) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Premium",
                                tint = ElectricMint,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            StatusPill(label = "CUSTOM", color = CyberCyan, showDot = false)
                        }
                    }
                    Text(
                        text = "${fingerprint.osName} ${fingerprint.osVersion} • ${fingerprint.browserName} ${fingerprint.browserVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(6.dp))
                StatusPill(
                    label = "${fingerprint.realismScore}%",
                    color = ElectricMint,
                    showDot = false,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MonoMetaChip(text = fingerprint.resolutionSummary)
                MonoMetaChip(text = "${fingerprint.hardwareConcurrency}C / ${fingerprint.deviceMemoryGb}GB")
                MonoMetaChip(text = fingerprint.platform, tint = accent)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = fingerprint.webglRenderer,
                    style = MonoBodyStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onUse,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("use_fp_${fingerprint.id}"),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Use", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun FingerprintDetailSheet(
    fingerprint: DeviceFingerprint,
    onCopyJson: () -> Unit,
    onDeleteCustom: (() -> Unit)?,
    onUse: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceIconBadge(
                category = fingerprint.category,
                accentColor = if (fingerprint.isPremium) ElectricMint else CyberCyan,
                sizeDp = 48,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(fingerprint.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${fingerprint.vendorTag} • ${fingerprint.realismScore}% Realism",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (fingerprint.isPremium) ElectricMint else CyberCyan,
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        DetailSpecRow("User-Agent", fingerprint.userAgent)
        DetailSpecRow("Platform & Touch", "${fingerprint.platform} • ${fingerprint.touchPoints} max touch points")
        DetailSpecRow("Screen & DPR", fingerprint.resolutionSummary)
        DetailSpecRow("CPU & RAM", "${fingerprint.hardwareConcurrency} cores • ${fingerprint.deviceMemoryGb} GB memory")
        DetailSpecRow("WebGL Vendor", fingerprint.webglVendor)
        DetailSpecRow("WebGL Renderer", fingerprint.webglRenderer)
        DetailSpecRow("Default Timezone / Locale", "${fingerprint.defaultTimezone} • ${fingerprint.defaultLanguage}")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onCopyJson,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("copy_fp_json_btn"),
            ) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy JSON")
            }

            if (onDeleteCustom != null) {
                OutlinedButton(
                    onClick = onDeleteCustom,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("delete_custom_fp_btn"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete")
                }
            }
        }

        Button(
            onClick = onUse,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sheet_use_fp_btn"),
        ) {
            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Create Profile With This Fingerprint")
        }
    }
}

@Composable
private fun DetailSpecRow(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                style = MonoBodyStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
