package com.rakibtech.xrbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rakibtech.xrbrowser.BuildConfig
import com.rakibtech.xrbrowser.data.network.UpdateCheckState
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBadgeStyle
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.SignalAmber

@Composable
fun AppSidebarDrawerContent(
    currentRoute: String?,
    profileCount: Int,
    proxyCount: Int,
    onlineProxyCount: Int,
    logsAlertCount: Int,
    githubRepo: String,
    updateState: UpdateCheckState,
    onNavigateProfiles: () -> Unit,
    onNavigateLogs: () -> Unit,
    onOpenCheckUpdate: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    ModalDrawerSheet(
        modifier = Modifier
            .fillMaxHeight()
            .width(304.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Brand Header Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    ElectricMint.copy(alpha = 0.14f),
                                    CyberCyan.copy(alpha = 0.08f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ElectricMint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "XR Browser",
                                tint = ElectricMint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "XR Browser",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} • build ${BuildConfig.VERSION_CODE}",
                                style = MonoBadgeStyle,
                                color = ElectricMint,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        DrawerStatPill("$profileCount", "Profiles", MaterialTheme.colorScheme.onSurface)
                        DrawerStatPill("$proxyCount", "Proxies", CyberCyan)
                        DrawerStatPill("$onlineProxyCount", "Online", ElectricMint)
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = "WORKSPACE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            DrawerActionRow(
                icon = Icons.Rounded.Shield,
                iconTint = ElectricMint,
                title = "Profiles",
                subtitle = "Manage isolated browser identities",
                selected = currentRoute == "profiles",
                badgeText = profileCount.toString(),
                badgeColor = ElectricMint,
                testTag = "drawer_profiles_item",
                onClick = onNavigateProfiles,
            )

            DrawerActionRow(
                icon = Icons.Rounded.Terminal,
                iconTint = CyberCyan,
                title = "Connection Logs",
                subtitle = "Proxy tunnels, errors & leak checks",
                selected = currentRoute == "logs",
                badgeText = if (logsAlertCount > 0) logsAlertCount.toString() else null,
                badgeColor = MaterialTheme.colorScheme.error,
                testTag = "drawer_logs_item",
                onClick = onNavigateLogs,
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )

            Text(
                text = "SYSTEM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            val (updateBadge, updateBadgeColor) = when (updateState) {
                is UpdateCheckState.UpdateAvailable -> "v${updateState.release.version}" to ElectricMint
                is UpdateCheckState.UpToDate -> "LATEST" to CyberCyan
                is UpdateCheckState.Checking -> "..." to SignalAmber
                is UpdateCheckState.Error -> "RETRY" to MaterialTheme.colorScheme.error
                else -> "CHECK" to CyberCyan
            }

            DrawerActionRow(
                icon = Icons.Rounded.SystemUpdate,
                iconTint = if (updateState is UpdateCheckState.UpdateAvailable) ElectricMint else CyberCyan,
                title = "Check for Update",
                subtitle = if (githubRepo.isNotBlank()) "GitHub: $githubRepo" else "Connect GitHub repository",
                selected = false,
                badgeText = updateBadge,
                badgeColor = updateBadgeColor,
                testTag = "drawer_check_update_item",
                onClick = onOpenCheckUpdate,
            )

            DrawerActionRow(
                icon = Icons.Rounded.Info,
                iconTint = SignalAmber,
                title = "About",
                subtitle = "App info, engine & version details",
                selected = false,
                badgeText = "v${BuildConfig.VERSION_NAME}",
                badgeColor = SignalAmber,
                testTag = "drawer_about_item",
                onClick = onOpenAbout,
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = "com.rakibtech.xrbrowser",
                style = MonoBodyStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

@Composable
private fun DrawerStatPill(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DrawerActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    selected: Boolean,
    badgeText: String? = null,
    badgeColor: Color = CyberCyan,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (badgeText != null) {
                Spacer(Modifier.width(6.dp))
                StatusPill(label = badgeText, color = badgeColor, showDot = false)
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
