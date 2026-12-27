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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rakibtech.xrbrowser.data.model.VeilUrls
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBadgeStyle
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.SignalAmber

@Composable
fun BrowserTabSwitcherSheet(
    tabs: List<BrowserTab>,
    activeTabId: String,
    accentColor: Color,
    onSelectTab: (String) -> Unit,
    onNewTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseOtherTabs: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Open Tabs (${tabs.size}/$MAX_BROWSER_TABS)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Shared fingerprint, cookies & proxy isolation",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (tabs.size > 1) {
                OutlinedButton(
                    onClick = onCloseOtherTabs,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("tabs_close_others_btn"),
                ) {
                    Text("Close Others", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(tabs, key = { it.id }) { tab ->
                val isActive = tab.id == activeTabId
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isActive) {
                        accentColor.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) accentColor else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab.id) }
                        .testTag("tab_item_${tab.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        tab.rendererCrashed -> SignalAmber.copy(alpha = 0.16f)
                                        tab.url == VeilUrls.LAB_URL -> ElectricMint.copy(alpha = 0.14f)
                                        else -> CyberCyan.copy(alpha = 0.14f)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when {
                                    tab.rendererCrashed -> Icons.Rounded.WarningAmber
                                    tab.url == VeilUrls.LAB_URL -> Icons.Rounded.Shield
                                    else -> Icons.Rounded.Public
                                },
                                contentDescription = null,
                                tint = when {
                                    tab.rendererCrashed -> SignalAmber
                                    tab.url == VeilUrls.LAB_URL -> ElectricMint
                                    else -> CyberCyan
                                },
                                modifier = Modifier.size(18.dp),
                            )
                        }

                        Spacer(Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = tab.title.ifBlank { tab.displayHost },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (tab.isLoading) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(ElectricMint),
                                    )
                                }
                            }
                            Text(
                                text = if (tab.isLoading && !isActive) {
                                    "Loading ${tab.progress}% · ${tab.displayHost}"
                                } else {
                                    tab.displayHost
                                },
                                style = MonoBodyStyle,
                                color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (tab.isLoading) {
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (tab.progress / 100f).coerceIn(0.08f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = if (isActive) accentColor else ElectricMint,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                )
                            }
                        }

                        IconButton(
                            onClick = { onCloseTab(tab.id) },
                            modifier = Modifier.testTag("close_tab_${tab.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close tab",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "OPEN IN NEW TAB",
                style = MaterialTheme.typography.labelSmall,
                color = CyberCyan,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VeilUrls.quickBookmarks.forEach { (label, url) ->
                    FilterChip(
                        selected = false,
                        onClick = { onNewTab(url) },
                        enabled = tabs.size < MAX_BROWSER_TABS,
                        label = { Text(label) },
                    )
                }
            }
        }

        Button(
            onClick = { onNewTab(VeilUrls.LAB_URL) },
            enabled = tabs.size < MAX_BROWSER_TABS,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("new_tab_btn"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (tabs.size < MAX_BROWSER_TABS) "New Tab (Fingerprint Lab)" else "Tab Limit Reached ($MAX_BROWSER_TABS)",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
fun TabCounterButton(
    tabCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("browser_tabs_btn"),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.size(24.dp),
            shape = RoundedCornerShape(6.dp),
            color = Color.Transparent,
            border = BorderStroke(1.8.dp, MaterialTheme.colorScheme.onSurfaceVariant),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (tabCount > 9) "9+" else tabCount.toString(),
                    style = MonoBadgeStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
