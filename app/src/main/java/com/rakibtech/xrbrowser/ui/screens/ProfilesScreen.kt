package com.rakibtech.xrbrowser.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rakibtech.xrbrowser.R
import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.ProfileWithProxy
import com.rakibtech.xrbrowser.ui.components.DeviceIconBadge
import com.rakibtech.xrbrowser.ui.components.MonoMetaChip
import com.rakibtech.xrbrowser.ui.components.StatusPill
import com.rakibtech.xrbrowser.ui.components.proxyStatusColor
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBadgeStyle
import com.rakibtech.xrbrowser.ui.theme.ProfileAccentColors
import com.rakibtech.xrbrowser.ui.theme.SignalAmber
import com.rakibtech.xrbrowser.ui.viewmodel.VeilUiState

private enum class ProfileFilter(val label: String) {
    ALL("All"),
    MOBILE("Mobile"),
    DESKTOP("Desktop"),
    PROXIED("Proxied"),
    PINNED("Pinned"),
}

@Composable
fun ProfilesScreen(
    uiState: VeilUiState,
    onLaunchProfile: (Long) -> Unit,
    onCreateProfile: () -> Unit,
    onEditProfile: (Long) -> Unit,
    onDuplicateProfile: (BrowserProfile) -> Unit,
    onTogglePin: (BrowserProfile) -> Unit,
    onRotateSeeds: (Long) -> Unit,
    onClearSession: (Long) -> Unit,
    onDeleteProfile: (BrowserProfile) -> Unit,
    onQuickRandomProfile: () -> Unit,
    onOpenSidebar: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ProfileFilter.ALL) }
    var profileToDelete by remember { mutableStateOf<BrowserProfile?>(null) }

    val filteredProfiles by remember(uiState.profiles, searchQuery, activeFilter) {
        derivedStateOf {
            uiState.profiles.filter { item ->
                val p = item.profile
                val matchesQuery = searchQuery.isBlank() ||
                    p.name.contains(searchQuery, ignoreCase = true) ||
                    p.deviceName.contains(searchQuery, ignoreCase = true) ||
                    p.groupTag.contains(searchQuery, ignoreCase = true) ||
                    (item.proxy?.host?.contains(searchQuery, ignoreCase = true) == true)

                val matchesFilter = when (activeFilter) {
                    ProfileFilter.ALL -> true
                    ProfileFilter.MOBILE -> !p.isDesktop
                    ProfileFilter.DESKTOP -> p.isDesktop
                    ProfileFilter.PROXIED -> p.proxyId != null
                    ProfileFilter.PINNED -> p.isPinned
                }
                matchesQuery && matchesFilter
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
                DashboardHeaderRow(
                    onOpenSidebar = onOpenSidebar,
                    onQuickRandom = onQuickRandomProfile,
                )
            }

            item {
                StealthHeroCard(
                    profileCount = uiState.profiles.size,
                    onlineProxyCount = uiState.onlineProxyCount,
                    totalProxyCount = uiState.proxies.size,
                    avgRealism = uiState.averageRealismScore,
                    onCreateProfile = onCreateProfile,
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profiles_search_input"),
                    placeholder = {
                        Text(
                            "Search profiles, devices, or proxy IP",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProfileFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = activeFilter == filter,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            ),
                            modifier = Modifier.testTag("profile_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            if (filteredProfiles.isEmpty()) {
                item {
                    ProfilesEmptyState(
                        isFiltered = uiState.profiles.isNotEmpty(),
                        onResetOrCreate = {
                            if (uiState.profiles.isNotEmpty()) {
                                searchQuery = ""
                                activeFilter = ProfileFilter.ALL
                            } else {
                                onCreateProfile()
                            }
                        },
                    )
                }
            } else {
                items(
                    items = filteredProfiles,
                    key = { it.profile.id },
                ) { item ->
                    ProfileCard(
                        item = item,
                        onLaunch = { onLaunchProfile(item.profile.id) },
                        onEdit = { onEditProfile(item.profile.id) },
                        onDuplicate = { onDuplicateProfile(item.profile) },
                        onTogglePin = { onTogglePin(item.profile) },
                        onRotateSeeds = { onRotateSeeds(item.profile.id) },
                        onClearSession = { onClearSession(item.profile.id) },
                        onDelete = { profileToDelete = item.profile },
                    )
                }
            }
        }
    }

    profileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            title = { Text("Delete Profile?", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    "\"${target.name}\" and its isolated cookie snapshot will be permanently removed. Assigned proxies remain in your Proxy Vault.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProfile(target)
                        profileToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_delete_profile"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DashboardHeaderRow(
    onOpenSidebar: () -> Unit,
    onQuickRandom: () -> Unit,
) {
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
                modifier = Modifier.testTag("open_sidebar_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Open menu",
                )
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "XR Browser",
                        tint = ElectricMint,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "XR Browser",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "Isolated anti-detect browser workspace",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))

        Surface(
            onClick = onQuickRandom,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
            modifier = Modifier.testTag("quick_random_profile_btn"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Quick random profile",
                    tint = CyberCyan,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Random",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyberCyan,
                )
            }
        }
    }
}

@Composable
private fun StealthHeroCard(
    profileCount: Int,
    onlineProxyCount: Int,
    totalProxyCount: Int,
    avgRealism: Int,
    onCreateProfile: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_stealth_hero_1798374737814)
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
                .aspectRatio(16f / 7.8f),
        ) {
            AsyncImage(
                model = R.drawable.img_stealth_hero_1798374737814,
                contentDescription = "XR Browser stealth dashboard banner",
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
                            colors = listOf(
                                Color(0xF00B0E14),
                                Color(0xD80B0E14),
                                Color(0x450B0E14),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = "SHIELD READY",
                        color = ElectricMint,
                    )
                    StatusPill(
                        label = "$avgRealism% REALISM",
                        color = CyberCyan,
                        showDot = false,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        HeroMetric(value = "$profileCount", label = "Profiles")
                        HeroMetric(
                            value = "$onlineProxyCount/$totalProxyCount",
                            label = "Proxies Live",
                        )
                    }

                    Button(
                        onClick = onCreateProfile,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hero_new_profile_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("New", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFFEDF2F9),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF99A7BD),
        )
    }
}

@Composable
private fun ProfileCard(
    item: ProfileWithProxy,
    onLaunch: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onTogglePin: () -> Unit,
    onRotateSeeds: () -> Unit,
    onClearSession: () -> Unit,
    onDelete: () -> Unit,
) {
    val profile = item.profile
    val proxy = item.proxy
    val accent = ProfileAccentColors[profile.accentIndex.mod(ProfileAccentColors.size)]
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onLaunch() }
            .testTag("profile_card_${profile.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (profile.isPinned) accent.copy(alpha = 0.42f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeviceIconBadge(
                    category = profile.deviceCategory,
                    accentColor = accent,
                    sizeDp = 46,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (profile.isPinned) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Pinned",
                                tint = accent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${profile.deviceName} • ${profile.browserSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("profile_menu_${profile.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Profile options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit profile") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) },
                            onClick = { menuExpanded = false; onEdit() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (profile.isPinned) "Unpin" else "Pin to top") },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null, Modifier.size(18.dp)) },
                            onClick = { menuExpanded = false; onTogglePin() },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate profile") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)) },
                            onClick = { menuExpanded = false; onDuplicate() },
                        )
                        DropdownMenuItem(
                            text = { Text("Rotate noise seeds") },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)) },
                            onClick = { menuExpanded = false; onRotateSeeds() },
                        )
                        DropdownMenuItem(
                            text = { Text("Clear cookies & cache") },
                            leadingIcon = { Icon(Icons.Rounded.CleaningServices, null, Modifier.size(18.dp)) },
                            onClick = { menuExpanded = false; onClearSession() },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = { menuExpanded = false; onDelete() },
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MonoMetaChip(text = profile.groupTag, tint = accent)
                MonoMetaChip(text = profile.osSummary)
                MonoMetaChip(text = "Canvas ${profile.shortCanvasHash}")
                MonoMetaChip(text = "${profile.realismScore}%", tint = ElectricMint)
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val proxyLabel = if (proxy != null) {
                    val lat = proxy.lastLatencyMs?.let { " ${it}ms" }.orEmpty()
                    "${proxy.type.label} ${proxy.host}$lat"
                } else {
                    "DIRECT"
                }
                StatusPill(
                    label = proxyLabel,
                    color = if (proxy != null) proxyStatusColor(proxy) else SignalAmber,
                    modifier = Modifier.weight(1f, fill = false),
                )

                Spacer(Modifier.width(10.dp))

                Button(
                    onClick = onLaunch,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("launch_profile_${profile.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Launch", style = MaterialTheme.typography.labelLarge)
                }
            }

            AnimatedVisibility(visible = profile.launchCount > 0 || profile.cookieCount > 0) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${profile.launchCount} launches",
                        style = MonoBadgeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${profile.cookieCount} cookies isolated",
                        style = MonoBadgeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfilesEmptyState(
    isFiltered: Boolean,
    onResetOrCreate: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (isFiltered) "No matching profiles" else "No browser profiles yet",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (isFiltered) {
                    "Try clearing your search or switching category filters."
                } else {
                    "Create isolated browser profiles with flagship device fingerprints and dedicated proxies."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onResetOrCreate,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("empty_profiles_cta"),
            ) {
                Text(if (isFiltered) "Reset filters" else "Create first profile")
            }
        }
    }
}
