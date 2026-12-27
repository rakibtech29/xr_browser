package com.rakibtech.xrbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DesktopMac
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.TabletMac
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rakibtech.xrbrowser.data.model.DeviceCategory
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyStatus
import com.rakibtech.xrbrowser.ui.theme.AlertCoral
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBadgeStyle
import com.rakibtech.xrbrowser.ui.theme.SignalAmber

fun deviceCategoryIcon(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.ANDROID -> Icons.Rounded.PhoneAndroid
    DeviceCategory.IOS -> Icons.Rounded.PhoneIphone
    DeviceCategory.MACOS -> Icons.Rounded.LaptopMac
    DeviceCategory.WINDOWS -> Icons.Rounded.Computer
    DeviceCategory.LINUX -> Icons.Rounded.DesktopMac
    DeviceCategory.TABLET -> Icons.Rounded.TabletMac
}

@Composable
fun DeviceIconBadge(
    category: DeviceCategory,
    accentColor: Color,
    modifier: Modifier = Modifier,
    sizeDp: Int = 44,
) {
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = deviceCategoryIcon(category),
            contentDescription = category.label,
            tint = accentColor,
            modifier = Modifier.size((sizeDp * 0.52f).dp),
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MonoBadgeStyle,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun proxyStatusColor(proxy: ProxyConfig?): Color = when {
    proxy == null -> MaterialTheme.colorScheme.outline
    proxy.lastStatus == ProxyStatus.ONLINE -> ElectricMint
    proxy.lastStatus == ProxyStatus.CHECKING -> CyberCyan
    proxy.lastStatus == ProxyStatus.OFFLINE -> AlertCoral
    else -> SignalAmber
}

@Composable
fun MonoMetaChip(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
    ) {
        Text(
            text = text,
            style = MonoBadgeStyle,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
