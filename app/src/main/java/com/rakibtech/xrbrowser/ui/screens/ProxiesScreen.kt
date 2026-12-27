package com.rakibtech.xrbrowser.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rakibtech.xrbrowser.R
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyStatus
import com.rakibtech.xrbrowser.data.model.ProxyType
import com.rakibtech.xrbrowser.ui.components.MonoMetaChip
import com.rakibtech.xrbrowser.ui.components.StatusPill
import com.rakibtech.xrbrowser.ui.components.proxyStatusColor
import com.rakibtech.xrbrowser.ui.theme.AlertCoral
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.SignalAmber
import com.rakibtech.xrbrowser.ui.viewmodel.VeilUiState

private enum class ProxyFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    HTTP("HTTP"),
    HTTPS("HTTPS"),
    SOCKS5("SOCKS5"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxiesScreen(
    uiState: VeilUiState,
    onSaveProxy: (ProxyConfig) -> Unit,
    onImportBulk: (String, ProxyType) -> Unit,
    onDeleteProxy: (ProxyConfig) -> Unit,
    onTestProxy: (ProxyConfig) -> Unit,
    onTestAll: () -> Unit,
    onOpenSidebar: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var activeFilter by remember { mutableStateOf(ProxyFilter.ALL) }
    var editingProxy by remember { mutableStateOf<ProxyConfig?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }

    val filteredProxies by remember(uiState.proxies, activeFilter) {
        derivedStateOf {
            uiState.proxies.filter { proxy ->
                when (activeFilter) {
                    ProxyFilter.ALL -> true
                    ProxyFilter.ONLINE -> proxy.lastStatus == ProxyStatus.ONLINE
                    ProxyFilter.HTTP -> proxy.type == ProxyType.HTTP
                    ProxyFilter.HTTPS -> proxy.type == ProxyType.HTTPS
                    ProxyFilter.SOCKS5 -> proxy.type == ProxyType.SOCKS5
                }
            }
        }
    }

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
                            modifier = Modifier.testTag("open_sidebar_btn_proxies"),
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = ElectricMint,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Proxy Vault",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Assign HTTP, HTTPS, or SOCKS5 endpoints per profile",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))

                    OutlinedButton(
                        onClick = { showImportSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("bulk_import_proxies_btn"),
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import")
                    }
                }
            }

            item {
                ProxySummaryBar(
                    total = uiState.proxies.size,
                    online = uiState.onlineProxyCount,
                    assignedProfiles = uiState.proxiedProfileCount,
                    isTestingAll = uiState.isTestingAllProxies,
                    onTestAll = onTestAll,
                    onAddProxy = {
                        editingProxy = null
                        showAddSheet = true
                    },
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProxyFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("proxy_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            if (filteredProxies.isEmpty()) {
                item {
                    ProxiesEmptyState(
                        hasAny = uiState.proxies.isNotEmpty(),
                        onAdd = {
                            editingProxy = null
                            showAddSheet = true
                        },
                        onImport = { showImportSheet = true },
                    )
                }
            } else {
                items(
                    items = filteredProxies,
                    key = { it.id },
                ) { proxy ->
                    ProxyCard(
                        proxy = proxy,
                        assignedCount = uiState.profileCountByProxyId[proxy.id] ?: 0,
                        onTest = { onTestProxy(proxy) },
                        onSwitchToHttp = {
                            onSaveProxy(
                                proxy.copy(
                                    type = ProxyType.HTTP,
                                    lastError = null,
                                ),
                            )
                        },
                        onEdit = {
                            editingProxy = proxy
                            showAddSheet = true
                        },
                        onDelete = { onDeleteProxy(proxy) },
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            ProxyEditorSheet(
                initial = editingProxy,
                onSave = {
                    onSaveProxy(it)
                    showAddSheet = false
                },
            )
        }
    }

    if (showImportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showImportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            ProxyBulkImportSheet(
                onImport = { text, type ->
                    onImportBulk(text, type)
                    showImportSheet = false
                },
            )
        }
    }
}

@Composable
private fun ProxySummaryBar(
    total: Int,
    online: Int,
    assignedProfiles: Int,
    isTestingAll: Boolean,
    onTestAll: () -> Unit,
    onAddProxy: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ProxyStatCol("$total", "Total", MaterialTheme.colorScheme.onSurface)
                ProxyStatCol("$online", "Online", ElectricMint)
                ProxyStatCol("$assignedProfiles", "Assigned", CyberCyan)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onTestAll,
                    enabled = total > 0 && !isTestingAll,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_all_proxies_btn"),
                ) {
                    if (isTestingAll) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, null, Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (isTestingAll) "Testing..." else "Test All")
                }

                Button(
                    onClick = onAddProxy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_proxy_btn"),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Proxy")
                }
            }
        }
    }
}

@Composable
private fun ProxyStatCol(value: String, label: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProxyCard(
    proxy: ProxyConfig,
    assignedCount: Int,
    onTest: () -> Unit,
    onSwitchToHttp: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor = proxyStatusColor(proxy)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("proxy_card_${proxy.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = proxy.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (proxy.hasAuth) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Authenticated proxy",
                                tint = CyberCyan,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = proxy.proxyRuleUri,
                        style = MonoBodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                StatusPill(
                    label = when (proxy.lastStatus) {
                        ProxyStatus.ONLINE -> proxy.lastLatencyMs?.let { "${it}ms" } ?: "ONLINE"
                        ProxyStatus.CHECKING -> "CHECKING"
                        ProxyStatus.OFFLINE -> "OFFLINE"
                        ProxyStatus.UNTESTED -> "UNTESTED"
                    },
                    color = statusColor,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MonoMetaChip(text = proxy.type.label, tint = CyberCyan)
                if (proxy.regionLabel.isNotBlank()) {
                    MonoMetaChip(text = proxy.regionLabel)
                }
                MonoMetaChip(text = "$assignedCount profile${if (assignedCount == 1) "" else "s"}")
                proxy.lastResolvedIp?.let {
                    MonoMetaChip(text = "IP $it", tint = ElectricMint)
                }
            }

            proxy.lastError?.let { err ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (proxy.lastStatus == ProxyStatus.ONLINE) SignalAmber else AlertCoral,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_proxy_${proxy.id}")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit proxy")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_proxy_${proxy.id}")) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete proxy",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (proxy.type == ProxyType.HTTPS && proxy.lastError?.contains("switch type to HTTP", ignoreCase = true) == true) {
                        OutlinedButton(
                            onClick = onSwitchToHttp,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("switch_proxy_http_${proxy.id}"),
                        ) {
                            Text("Use HTTP")
                        }
                    }

                    OutlinedButton(
                        onClick = onTest,
                        enabled = proxy.lastStatus != ProxyStatus.CHECKING,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("test_proxy_${proxy.id}"),
                    ) {
                        if (proxy.lastStatus == ProxyStatus.CHECKING) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Speed, null, Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Ping Test")
                    }
                }
            }
        }
    }
}

@Composable
private fun ProxiesEmptyState(
    hasAny: Boolean,
    onAdd: () -> Unit,
    onImport: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_proxy_node_1798374739852)
    } else {
        null
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AsyncImage(
                model = R.drawable.img_proxy_node_1798374739852,
                contentDescription = "Proxy network nodes illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (hasAny) "No proxies match filter" else "No proxies configured",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Add your HTTP, HTTPS, or SOCKS5 endpoints and test real latency & exit IP before assigning them to profiles.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onImport, shape = RoundedCornerShape(12.dp)) {
                    Text("Paste Import")
                }
                Button(onClick = onAdd, shape = RoundedCornerShape(12.dp)) {
                    Text("Add Proxy")
                }
            }
        }
    }
}

@Composable
private fun ProxyEditorSheet(
    initial: ProxyConfig?,
    onSave: (ProxyConfig) -> Unit,
) {
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var type by remember { mutableStateOf(initial?.type ?: ProxyType.HTTP) }
    var host by remember { mutableStateOf(initial?.host.orEmpty()) }
    var portText by remember { mutableStateOf(initial?.port?.toString().orEmpty()) }
    var username by remember { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember { mutableStateOf(initial?.password.orEmpty()) }
    var region by remember { mutableStateOf(initial?.regionLabel.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (initial == null) "Add Proxy Endpoint" else "Edit Proxy",
            style = MaterialTheme.typography.headlineSmall,
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ProxyType.entries.forEachIndexed { idx, item ->
                SegmentedButton(
                    selected = type == item,
                    onClick = { type = item },
                    shape = SegmentedButtonDefaults.itemShape(idx, ProxyType.entries.size),
                    label = { Text(item.label) },
                )
            }
        }
        Text(
            text = proxyTypeHint(type),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Label (e.g. US Residential #1)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("proxy_label_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = host,
                onValueChange = { host = it.trim(); errorMsg = null },
                label = { Text("Host / IP") },
                singleLine = true,
                modifier = Modifier
                    .weight(2f)
                    .testTag("proxy_host_input"),
            )
            OutlinedTextField(
                value = portText,
                onValueChange = { portText = it.filter(Char::isDigit).take(5); errorMsg = null },
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("proxy_port_input"),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username (optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = region,
            onValueChange = { region = it },
            label = { Text("Region / Tag (optional, e.g. US-NY)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        errorMsg?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
            onClick = {
                val port = portText.toIntOrNull()
                if (host.isBlank()) {
                    errorMsg = "Enter a valid host or IP address."
                    return@Button
                }
                if (port == null || port !in 1..65535) {
                    errorMsg = "Enter a valid port (1–65535)."
                    return@Button
                }
                onSave(
                    (initial ?: ProxyConfig(label = "", host = host, port = port)).copy(
                        label = label.trim().ifBlank { "${type.label} $host" },
                        type = type,
                        host = host.trim(),
                        port = port,
                        username = username.trim(),
                        password = password,
                        regionLabel = region.trim(),
                    ),
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("save_proxy_btn"),
        ) {
            Text("Save & Test Connectivity")
        }
    }
}

@Composable
private fun ProxyBulkImportSheet(
    onImport: (String, ProxyType) -> Unit,
) {
    var rawText by remember { mutableStateOf("") }
    var defaultType by remember { mutableStateOf(ProxyType.HTTP) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Smart Proxy Import", style = MaterialTheme.typography.headlineSmall)
        Text(
            "One per line. Supports host:port, host:port:user:pass, or full URI schemes (http://, https://, socks5://).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ProxyType.entries.forEachIndexed { idx, item ->
                SegmentedButton(
                    selected = defaultType == item,
                    onClick = { defaultType = item },
                    shape = SegmentedButtonDefaults.itemShape(idx, ProxyType.entries.size),
                    label = { Text(item.label) },
                )
            }
        }
        Text(
            text = proxyTypeHint(defaultType),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it },
            placeholder = {
                Text(
                    "http://user:pass@proxy.example.com:8080\nsocks5://127.0.0.1:1080",
                    style = MonoBodyStyle,
                )
            },
            minLines = 5,
            maxLines = 9,
            textStyle = MonoBodyStyle,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bulk_proxy_input"),
        )

        Button(
            onClick = { onImport(rawText, defaultType) },
            enabled = rawText.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("confirm_bulk_import_btn"),
        ) {
            Text("Parse & Import Proxies")
        }
    }
}

private fun proxyTypeHint(type: ProxyType): String = when (type) {
    ProxyType.HTTP -> "Standard proxy for both HTTP & HTTPS sites (uses CONNECT tunnel)."
    ProxyType.HTTPS -> "Only use when the proxy server itself requires TLS on its port."
    ProxyType.SOCKS5 -> "SOCKS5 tunnel with remote DNS resolution and optional auth."
}
