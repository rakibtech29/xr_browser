package com.rakibtech.xrbrowser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rakibtech.xrbrowser.data.model.ConnectionLogEntry
import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogCategory
import com.rakibtech.xrbrowser.data.model.LogLevel
import com.rakibtech.xrbrowser.ui.components.MonoMetaChip
import com.rakibtech.xrbrowser.ui.components.StatusPill
import com.rakibtech.xrbrowser.ui.theme.AlertCoral
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBadgeStyle
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.SignalAmber

private enum class LogFilter(val label: String) {
    ALL("All"),
    ERRORS("Errors"),
    LEAKS("Leaks"),
    PROXY("Proxy"),
    HTTP("HTTP"),
    WEBRTC("WebRTC"),
    TESTS("Tests"),
}

@Composable
fun LogsScreen(
    onNotify: (String) -> Unit,
    onOpenSidebar: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val entries by ConnectionLogStore.entries.collectAsStateWithLifecycle()
    var activeFilter by remember { mutableStateOf(LogFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val okCount by remember(entries) { derivedStateOf { entries.count { it.level == LogLevel.OK } } }
    val errorCount by remember(entries) { derivedStateOf { entries.count { it.level == LogLevel.ERROR } } }
    val leakCount by remember(entries) {
        derivedStateOf { entries.count { it.level == LogLevel.LEAK || it.level == LogLevel.WARN } }
    }

    val filteredEntries by remember(entries, activeFilter, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            entries.filter { entry ->
                val matchesFilter = when (activeFilter) {
                    LogFilter.ALL -> true
                    LogFilter.ERRORS -> entry.level == LogLevel.ERROR
                    LogFilter.LEAKS -> entry.level == LogLevel.LEAK || entry.level == LogLevel.WARN
                    LogFilter.PROXY -> entry.category == LogCategory.PROXY
                    LogFilter.HTTP -> entry.category == LogCategory.HTTP
                    LogFilter.WEBRTC -> entry.category == LogCategory.WEBRTC
                    LogFilter.TESTS -> entry.category == LogCategory.TEST
                }
                if (!matchesFilter) return@filter false
                if (q.isEmpty()) return@filter true
                entry.title.lowercase().contains(q) ||
                    entry.detail.lowercase().contains(q) ||
                    entry.targetHost?.lowercase()?.contains(q) == true ||
                    entry.profileName?.lowercase()?.contains(q) == true ||
                    entry.statusCode?.toString()?.contains(q) == true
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
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                            modifier = Modifier.testTag("open_sidebar_btn_logs"),
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Open menu")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = CyberCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Connection Logs",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "Live proxy tunnels, errors & WebRTC/IP leak alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = {
                                if (filteredEntries.isEmpty()) {
                                    onNotify("No logs to copy")
                                } else {
                                    copyToClipboard(
                                        context = context,
                                        label = "XR Browser Logs",
                                        text = ConnectionLogStore.formatForExport(filteredEntries),
                                    )
                                    onNotify("Copied ${filteredEntries.size} log entries")
                                }
                            },
                            modifier = Modifier.testTag("copy_logs_btn"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy logs")
                        }
                        IconButton(
                            onClick = {
                                ConnectionLogStore.clear()
                                onNotify("Connection logs cleared")
                            },
                            modifier = Modifier.testTag("clear_logs_btn"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear logs",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            item {
                LogsSummaryCard(
                    total = entries.size,
                    okCount = okCount,
                    errorCount = errorCount,
                    leakCount = leakCount,
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter by host, status, error or profile") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logs_search_input"),
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LogFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("log_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                item {
                    LogsEmptyState(hasAny = entries.isNotEmpty())
                }
            } else {
                items(
                    items = filteredEntries,
                    key = { it.id },
                ) { entry ->
                    LogEntryCard(
                        entry = entry,
                        onCopy = {
                            copyToClipboard(
                                context = context,
                                label = "XR Log Entry",
                                text = ConnectionLogStore.formatForExport(listOf(entry)),
                            )
                            onNotify("Copied log entry")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LogsSummaryCard(
    total: Int,
    okCount: Int,
    errorCount: Int,
    leakCount: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LogStatCol("$total", "Events", MaterialTheme.colorScheme.onSurface)
            LogStatCol("$okCount", "OK", ElectricMint)
            LogStatCol("$errorCount", "Errors", AlertCoral)
            LogStatCol("$leakCount", "Warn/Leak", SignalAmber)
        }
    }
}

@Composable
private fun LogStatCol(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LogEntryCard(
    entry: ConnectionLogEntry,
    onCopy: () -> Unit,
) {
    val levelColor = logLevelColor(entry.level)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
            .testTag("log_entry_${entry.id}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (entry.level == LogLevel.ERROR || entry.level == LogLevel.LEAK) {
                levelColor.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(label = entry.level.label, color = levelColor)
                    MonoMetaChip(text = entry.category.label, tint = CyberCyan)
                    entry.latencyMs?.let {
                        MonoMetaChip(text = "${it}ms", tint = ElectricMint)
                    }
                    entry.statusCode?.let {
                        MonoMetaChip(
                            text = "HTTP $it",
                            tint = if (it in 200..399) ElectricMint else AlertCoral,
                        )
                    }
                }
                Text(
                    text = ConnectionLogStore.formatTimestamp(entry.timestampMs),
                    style = MonoBadgeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (entry.detail.isNotBlank()) {
                Text(
                    text = entry.detail,
                    style = MonoBodyStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            entry.profileName?.let { profile ->
                Text(
                    text = "Profile: $profile",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LogsEmptyState(hasAny: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                tint = CyberCyan,
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = if (hasAny) "No logs match your filter" else "No connection logs yet",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Launch a profile, visit a site like BrowserLeaks, or run a proxy Ping Test to capture live tunnels, HTTP errors, and WebRTC/IP leak checks.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun logLevelColor(level: LogLevel): Color = when (level) {
    LogLevel.OK -> ElectricMint
    LogLevel.INFO -> CyberCyan
    LogLevel.WARN -> SignalAmber
    LogLevel.ERROR -> AlertCoral
    LogLevel.LEAK -> SignalAmber
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
