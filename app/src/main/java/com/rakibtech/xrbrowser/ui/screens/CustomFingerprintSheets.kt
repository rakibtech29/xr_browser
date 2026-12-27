package com.rakibtech.xrbrowser.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rakibtech.xrbrowser.data.model.CustomFingerprintEntity
import com.rakibtech.xrbrowser.data.model.DeviceCategory
import com.rakibtech.xrbrowser.data.model.DeviceFingerprintJson
import com.rakibtech.xrbrowser.data.model.FingerprintJsonResult
import com.rakibtech.xrbrowser.data.model.FingerprintVault
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle

private enum class AddFpTab(val label: String) {
    MANUAL("Manual"),
    JSON("JSON"),
}

@Composable
fun AddCustomFingerprintSheet(
    onSaveManual: (CustomFingerprintEntity) -> Unit,
    onImportJson: (List<CustomFingerprintEntity>) -> Unit,
) {
    var activeTab by remember { mutableStateOf(AddFpTab.MANUAL) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Add Device Fingerprint",
            style = MaterialTheme.typography.headlineSmall,
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            AddFpTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(idx, AddFpTab.entries.size),
                    icon = {
                        Icon(
                            if (tab == AddFpTab.MANUAL) Icons.Rounded.EditNote else Icons.Rounded.DataObject,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("add_fp_tab_${tab.name.lowercase()}"),
                )
            }
        }

        when (activeTab) {
            AddFpTab.MANUAL -> ManualFingerprintForm(onSave = onSaveManual)
            AddFpTab.JSON -> JsonFingerprintForm(onImport = onImportJson)
        }
    }
}

@Composable
private fun ManualFingerprintForm(
    onSave: (CustomFingerprintEntity) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var vendorTag by remember { mutableStateOf("Custom Build") }
    var category by remember { mutableStateOf(DeviceCategory.ANDROID) }
    var osName by remember { mutableStateOf("Android") }
    var osVersion by remember { mutableStateOf("15") }
    var browserName by remember { mutableStateOf("Chrome") }
    var browserVersion by remember { mutableStateOf("134.0") }
    var userAgent by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("Linux armv8l") }
    var widthText by remember { mutableStateOf("412") }
    var heightText by remember { mutableStateOf("915") }
    var dprText by remember { mutableStateOf("3.0") }
    var coresText by remember { mutableStateOf("8") }
    var memoryText by remember { mutableStateOf("8") }
    var touchText by remember { mutableStateOf("5") }
    var webglVendor by remember { mutableStateOf("Qualcomm") }
    var webglRenderer by remember { mutableStateOf("Adreno (TM) 750") }
    var timezone by remember { mutableStateOf("America/New_York") }
    var language by remember { mutableStateOf("en-US") }
    var isDesktop by remember { mutableStateOf(false) }
    var realismText by remember { mutableStateOf("96") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; errorMsg = null },
            label = { Text("Device Name *") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("manual_fp_name_input"),
        )

        OutlinedTextField(
            value = vendorTag,
            onValueChange = { vendorTag = it },
            label = { Text("Vendor / Label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            "Category",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DeviceCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = {
                        category = cat
                        val desktop = cat in setOf(DeviceCategory.MACOS, DeviceCategory.WINDOWS, DeviceCategory.LINUX)
                        isDesktop = desktop
                        osName = cat.label
                        platform = when (cat) {
                            DeviceCategory.IOS -> "iPhone"
                            DeviceCategory.MACOS, DeviceCategory.TABLET -> "MacIntel"
                            DeviceCategory.WINDOWS -> "Win32"
                            DeviceCategory.LINUX -> "Linux x86_64"
                            DeviceCategory.ANDROID -> "Linux armv8l"
                        }
                        if (desktop) {
                            widthText = "1920"; heightText = "1080"; dprText = "1.0"; touchText = "0"
                        } else {
                            widthText = "412"; heightText = "915"; dprText = "3.0"; touchText = "5"
                        }
                    },
                    label = { Text(cat.label) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = osName,
                onValueChange = { osName = it },
                label = { Text("OS") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = osVersion,
                onValueChange = { osVersion = it },
                label = { Text("Version") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = browserName,
                onValueChange = { browserName = it },
                label = { Text("Browser") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = browserVersion,
                onValueChange = { browserVersion = it },
                label = { Text("Ver") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = userAgent,
            onValueChange = { userAgent = it; errorMsg = null },
            label = { Text("User-Agent *") },
            textStyle = MonoBodyStyle,
            minLines = 2,
            maxLines = 4,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("manual_fp_ua_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = platform,
                onValueChange = { platform = it },
                label = { Text("Platform") },
                singleLine = true,
                modifier = Modifier.weight(1.4f),
            )
            OutlinedTextField(
                value = touchText,
                onValueChange = { touchText = it.filter(Char::isDigit).take(2) },
                label = { Text("Touch") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.6f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = widthText,
                onValueChange = { widthText = it.filter(Char::isDigit).take(4) },
                label = { Text("Width") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it.filter(Char::isDigit).take(4) },
                label = { Text("Height") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = dprText,
                onValueChange = { dprText = it.take(5) },
                label = { Text("DPR") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(0.8f),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = coresText,
                onValueChange = { coresText = it.filter(Char::isDigit).take(3) },
                label = { Text("CPU Cores") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = memoryText,
                onValueChange = { memoryText = it.filter(Char::isDigit).take(3) },
                label = { Text("RAM (GB)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = realismText,
                onValueChange = { realismText = it.filter(Char::isDigit).take(3) },
                label = { Text("Score %") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.9f),
            )
        }

        OutlinedTextField(
            value = webglVendor,
            onValueChange = { webglVendor = it },
            label = { Text("WebGL Vendor") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = webglRenderer,
            onValueChange = { webglRenderer = it },
            label = { Text("WebGL Renderer") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            "Default Timezone",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

        Text(
            "Default Language",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Desktop Viewport Mode", style = MaterialTheme.typography.titleSmall)
            Switch(checked = isDesktop, onCheckedChange = { isDesktop = it })
        }

        errorMsg?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                if (name.isBlank()) {
                    errorMsg = "Enter a device name."
                    return@Button
                }
                if (userAgent.isBlank()) {
                    errorMsg = "Enter a User-Agent string."
                    return@Button
                }
                onSave(
                    CustomFingerprintEntity(
                        name = name.trim(),
                        vendorTag = vendorTag.trim().ifBlank { "Custom Print" },
                        category = category,
                        osName = osName.trim().ifBlank { category.label },
                        osVersion = osVersion.trim().ifBlank { "15" },
                        browserName = browserName.trim().ifBlank { "Chrome" },
                        browserVersion = browserVersion.trim().ifBlank { "134.0" },
                        userAgent = userAgent.trim(),
                        platform = platform.trim().ifBlank { "Linux armv8l" },
                        screenWidth = widthText.toIntOrNull()?.coerceIn(240, 7680) ?: 412,
                        screenHeight = heightText.toIntOrNull()?.coerceIn(240, 4320) ?: 915,
                        devicePixelRatio = dprText.toFloatOrNull()?.coerceIn(1f, 5f) ?: 3f,
                        hardwareConcurrency = (coresText.toIntOrNull()?.coerceIn(2, 32) ?: 8).let { if (it > 2 && it % 2 == 1) it - 1 else it },
                        deviceMemoryGb = when (val raw = memoryText.toIntOrNull() ?: 8) {
                            in Int.MIN_VALUE..1 -> 1
                            2 -> 2
                            3, 4 -> 4
                            else -> 8
                        },
                        webglVendor = webglVendor.trim().ifBlank { "Google Inc." },
                        webglRenderer = webglRenderer.trim().ifBlank { "ANGLE Generic" },
                        defaultTimezone = timezone,
                        defaultLanguage = language,
                        touchPoints = touchText.toIntOrNull()?.coerceIn(0, 20) ?: 0,
                        isDesktop = isDesktop,
                        realismScore = realismText.toIntOrNull()?.coerceIn(50, 100) ?: 96,
                    ),
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_manual_fp_btn"),
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Save Fingerprint to Vault")
        }
    }
}

@Composable
private fun JsonFingerprintForm(
    onImport: (List<CustomFingerprintEntity>) -> Unit,
) {
    var jsonInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var previewCount by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Single Object or Array",
                        style = MaterialTheme.typography.titleSmall,
                        color = CyberCyan,
                    )
                    Text(
                        "Required: name, userAgent. Optional: category, screen, WebGL, CPU, RAM, timezone, language.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        jsonInput = DeviceFingerprintJson.sampleTemplate
                        errorMsg = null
                        previewCount = 1
                    },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("load_json_template_btn"),
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Template")
                }
            }
        }

        OutlinedTextField(
            value = jsonInput,
            onValueChange = {
                jsonInput = it
                errorMsg = null
                previewCount = when (val res = DeviceFingerprintJson.parse(it)) {
                    is FingerprintJsonResult.Success -> res.items.size
                    is FingerprintJsonResult.Error -> 0
                }
            },
            label = { Text("Fingerprint JSON") },
            placeholder = {
                Text(
                    "{\n  \"name\": \"Custom Pixel 9\",\n  \"userAgent\": \"Mozilla/5.0 ...\"\n}",
                    style = MonoBodyStyle,
                )
            },
            textStyle = MonoBodyStyle,
            minLines = 8,
            maxLines = 14,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("json_fp_input"),
        )

        if (previewCount > 0 && errorMsg == null) {
            Text(
                text = "Valid JSON • Ready to import $previewCount fingerprint${if (previewCount == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        errorMsg?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Button(
            onClick = {
                when (val result = DeviceFingerprintJson.parse(jsonInput)) {
                    is FingerprintJsonResult.Success -> onImport(result.items)
                    is FingerprintJsonResult.Error -> errorMsg = result.message
                }
            },
            enabled = jsonInput.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("import_json_fp_btn"),
        ) {
            Icon(Icons.Rounded.DataObject, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (previewCount > 1) "Import $previewCount Fingerprints" else "Import Fingerprint JSON",
            )
        }
    }
}
