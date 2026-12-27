package com.rakibtech.xrbrowser.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rakibtech.xrbrowser.ui.components.StatusPill
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.SignalAmber

@Composable
fun BrowserContextMenuSheet(
    target: WebContextMenuTarget,
    accentColor: Color,
    canOpenMoreTabs: Boolean,
    onOpenInNewTab: (String) -> Unit,
    onOpenInBackgroundTab: (String) -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onShareUrl: (String) -> Unit,
    onDownloadUrl: (String) -> Unit,
    onLaunchExternal: (uriString: String) -> Unit,
) {
    val linkUrl = target.linkUrl
    val imageUrl = target.imageUrl
    val headerIcon = when (target.type) {
        ContextMenuTargetType.LINK -> Icons.Rounded.Link
        ContextMenuTargetType.IMAGE_LINK, ContextMenuTargetType.IMAGE -> Icons.Rounded.Image
        ContextMenuTargetType.EMAIL -> Icons.Rounded.Email
        ContextMenuTargetType.PHONE -> Icons.Rounded.Call
        ContextMenuTargetType.GEO -> Icons.Rounded.LocationOn
    }
    val headerTitle = when {
        !target.title.isNullOrBlank() -> target.title
        target.type == ContextMenuTargetType.IMAGE -> "Image"
        target.type == ContextMenuTargetType.EMAIL -> linkUrl.orEmpty()
        target.type == ContextMenuTargetType.PHONE -> linkUrl.orEmpty()
        target.type == ContextMenuTargetType.GEO -> "Map location"
        else -> displayHostForUrl(target.primaryUrl)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header card showing target URL/title
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            label = target.type.badge,
                            color = when (target.type) {
                                ContextMenuTargetType.IMAGE, ContextMenuTargetType.IMAGE_LINK -> CyberCyan
                                ContextMenuTargetType.LINK -> ElectricMint
                                else -> SignalAmber
                            },
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = target.primaryUrl,
                        style = MonoBodyStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        when (target.type) {
            ContextMenuTargetType.LINK, ContextMenuTargetType.IMAGE_LINK -> {
                if (linkUrl != null) {
                    Text(
                        text = "LINK ACTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricMint,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                    if (isOpenableWebUrl(linkUrl)) {
                        ContextMenuActionRow(
                            icon = Icons.Rounded.AddBox,
                            iconTint = ElectricMint,
                            label = "Open in new tab",
                            subtitle = if (canOpenMoreTabs) "Switch immediately to this page" else "Tab limit reached ($MAX_BROWSER_TABS)",
                            enabled = canOpenMoreTabs,
                            testTag = "ctx_open_new_tab",
                            onClick = { onOpenInNewTab(linkUrl) },
                        )
                        ContextMenuActionRow(
                            icon = Icons.Rounded.Layers,
                            iconTint = CyberCyan,
                            label = "Open in background tab",
                            subtitle = if (canOpenMoreTabs) "Load silently without leaving this page" else "Tab limit reached ($MAX_BROWSER_TABS)",
                            enabled = canOpenMoreTabs,
                            testTag = "ctx_open_bg_tab",
                            onClick = { onOpenInBackgroundTab(linkUrl) },
                        )
                    } else {
                        ContextMenuActionRow(
                            icon = Icons.Rounded.OpenInBrowser,
                            iconTint = SignalAmber,
                            label = "Open externally",
                            subtitle = "Launch matching app for this link",
                            testTag = "ctx_open_external",
                            onClick = { onLaunchExternal(linkUrl) },
                        )
                    }
                    ContextMenuActionRow(
                        icon = Icons.Rounded.ContentCopy,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "Copy link address",
                        testTag = "ctx_copy_link",
                        onClick = { onCopyText("Link copied", linkUrl) },
                    )
                    ContextMenuActionRow(
                        icon = Icons.Rounded.Share,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "Share link",
                        testTag = "ctx_share_link",
                        onClick = { onShareUrl(linkUrl) },
                    )
                    if (isHttpUrl(linkUrl)) {
                        ContextMenuActionRow(
                            icon = Icons.Rounded.Download,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "Download link",
                            testTag = "ctx_download_link",
                            onClick = { onDownloadUrl(linkUrl) },
                        )
                    }
                }

                if (imageUrl != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    ImageContextActions(
                        imageUrl = imageUrl,
                        canOpenMoreTabs = canOpenMoreTabs,
                        onOpenInNewTab = onOpenInNewTab,
                        onOpenInBackgroundTab = onOpenInBackgroundTab,
                        onCopyText = onCopyText,
                        onShareUrl = onShareUrl,
                        onDownloadUrl = onDownloadUrl,
                    )
                }
            }

            ContextMenuTargetType.IMAGE -> {
                if (imageUrl != null) {
                    ImageContextActions(
                        imageUrl = imageUrl,
                        canOpenMoreTabs = canOpenMoreTabs,
                        onOpenInNewTab = onOpenInNewTab,
                        onOpenInBackgroundTab = onOpenInBackgroundTab,
                        onCopyText = onCopyText,
                        onShareUrl = onShareUrl,
                        onDownloadUrl = onDownloadUrl,
                    )
                }
            }

            ContextMenuTargetType.EMAIL -> {
                val email = linkUrl.orEmpty()
                ContextMenuActionRow(
                    icon = Icons.Rounded.Email,
                    iconTint = ElectricMint,
                    label = "Send email",
                    testTag = "ctx_send_email",
                    onClick = {
                        val uri = if (email.startsWith("mailto:", ignoreCase = true)) email else "mailto:$email"
                        onLaunchExternal(uri)
                    },
                )
                ContextMenuActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "Copy email address",
                    testTag = "ctx_copy_email",
                    onClick = { onCopyText("Email copied", email.removePrefix("mailto:")) },
                )
            }

            ContextMenuTargetType.PHONE -> {
                val phone = linkUrl.orEmpty()
                ContextMenuActionRow(
                    icon = Icons.Rounded.Call,
                    iconTint = ElectricMint,
                    label = "Call number",
                    testTag = "ctx_call_phone",
                    onClick = {
                        val uri = if (phone.startsWith("tel:", ignoreCase = true)) phone else "tel:$phone"
                        onLaunchExternal(uri)
                    },
                )
                ContextMenuActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "Copy phone number",
                    testTag = "ctx_copy_phone",
                    onClick = { onCopyText("Phone number copied", phone.removePrefix("tel:")) },
                )
            }

            ContextMenuTargetType.GEO -> {
                val geo = linkUrl.orEmpty()
                ContextMenuActionRow(
                    icon = Icons.Rounded.LocationOn,
                    iconTint = ElectricMint,
                    label = "Open in maps",
                    testTag = "ctx_open_geo",
                    onClick = {
                        val uri = if (geo.startsWith("geo:", ignoreCase = true)) geo else "geo:0,0?q=$geo"
                        onLaunchExternal(uri)
                    },
                )
                ContextMenuActionRow(
                    icon = Icons.Rounded.ContentCopy,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "Copy location",
                    testTag = "ctx_copy_geo",
                    onClick = { onCopyText("Location copied", geo) },
                )
            }
        }
    }
}

@Composable
private fun ImageContextActions(
    imageUrl: String,
    canOpenMoreTabs: Boolean,
    onOpenInNewTab: (String) -> Unit,
    onOpenInBackgroundTab: (String) -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onShareUrl: (String) -> Unit,
    onDownloadUrl: (String) -> Unit,
) {
    Text(
        text = "IMAGE ACTIONS",
        style = MaterialTheme.typography.labelSmall,
        color = CyberCyan,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
    )
    if (isHttpUrl(imageUrl)) {
        ContextMenuActionRow(
            icon = Icons.Rounded.Image,
            iconTint = CyberCyan,
            label = "Open image in new tab",
            enabled = canOpenMoreTabs,
            testTag = "ctx_open_image_new_tab",
            onClick = { onOpenInNewTab(imageUrl) },
        )
        ContextMenuActionRow(
            icon = Icons.Rounded.Layers,
            iconTint = CyberCyan,
            label = "Open image in background tab",
            enabled = canOpenMoreTabs,
            testTag = "ctx_open_image_bg_tab",
            onClick = { onOpenInBackgroundTab(imageUrl) },
        )
        ContextMenuActionRow(
            icon = Icons.Rounded.Download,
            iconTint = ElectricMint,
            label = "Download image",
            subtitle = "Save to Downloads",
            testTag = "ctx_download_image",
            onClick = { onDownloadUrl(imageUrl) },
        )
    }
    ContextMenuActionRow(
        icon = Icons.Rounded.ContentCopy,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        label = "Copy image address",
        testTag = "ctx_copy_image_url",
        onClick = { onCopyText("Image URL copied", imageUrl) },
    )
    if (isHttpUrl(imageUrl)) {
        ContextMenuActionRow(
            icon = Icons.Rounded.Share,
            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            label = "Share image link",
            testTag = "ctx_share_image",
            onClick = { onShareUrl(imageUrl) },
        )
    }
}

@Composable
private fun ContextMenuActionRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    subtitle: String? = null,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.9f else 0.4f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
