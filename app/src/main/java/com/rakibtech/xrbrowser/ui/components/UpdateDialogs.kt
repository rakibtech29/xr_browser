package com.rakibtech.xrbrowser.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rakibtech.xrbrowser.BuildConfig
import com.rakibtech.xrbrowser.data.network.DownloadState
import com.rakibtech.xrbrowser.data.network.GithubReleaseInfo
import com.rakibtech.xrbrowser.data.network.GithubUpdateManager
import com.rakibtech.xrbrowser.data.network.UpdateCheckState
import com.rakibtech.xrbrowser.ui.theme.AlertCoral
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBadgeStyle
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.SignalAmber

@Composable
fun AboutAppDialog(
    githubRepo: String,
    onCheckUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElectricMint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = ElectricMint, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("XR Browser", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})", style = MonoBadgeStyle, color = ElectricMint)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Text(
                    "Isolated multi-profile anti-detect browser with custom device fingerprints, authenticated HTTP/HTTPS/SOCKS5 proxy bridging, WebRTC leak protection, and live connection diagnostics.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AboutInfoRow("Package", BuildConfig.APPLICATION_ID)
                        AboutInfoRow("Version", BuildConfig.VERSION_NAME)
                        AboutInfoRow("Proxy Engine", "HTTP / HTTPS / SOCKS5 Bridge")
                        AboutInfoRow("GitHub Source", githubRepo.ifBlank { "Not configured" })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (githubRepo.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$githubRepo"))
                                    context.startActivity(intent)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.OpenInNew, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("GitHub")
                        }
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onCheckUpdate()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Updates")
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoBodyStyle, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun UpdateCheckDialog(
    githubRepo: String,
    state: UpdateCheckState,
    onRecheck: () -> Unit,
    onStartDownload: (GithubReleaseInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("update_check_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Check for Update", style = MaterialTheme.typography.headlineSmall)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                StatusPill(label = "Current: v${BuildConfig.VERSION_NAME}", color = CyberCyan, showDot = false)

                when (state) {
                    UpdateCheckState.Idle, UpdateCheckState.NeedsRepo -> {
                        Text(
                            "Ready to check GitHub Releases for $githubRepo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = onRecheck, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Check Now")
                        }
                    }

                    UpdateCheckState.Checking -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = ElectricMint)
                            Spacer(Modifier.width(12.dp))
                            Text("Checking GitHub releases...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    is UpdateCheckState.UpToDate -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElectricMint.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, ElectricMint.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = ElectricMint, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("You're up to date!", style = MaterialTheme.typography.titleSmall, color = ElectricMint)
                                    Text(
                                        "v${state.currentVersion} is the latest on ${state.repoSlug}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        OutlinedButton(onClick = onRecheck, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check Again")
                        }
                    }

                    is UpdateCheckState.UpdateAvailable -> {
                        val rel = state.release
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ElectricMint.copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, ElectricMint.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("New Update Found", style = MaterialTheme.typography.titleSmall, color = ElectricMint)
                                    StatusPill("v${state.currentVersion} → v${rel.version}", ElectricMint, showDot = false)
                                }
                                Text(rel.title, style = MaterialTheme.typography.titleMedium)
                                if (rel.apkSizeBytes > 0L) {
                                    Text(
                                        "APK: ${rel.apkName ?: "release.apk"} • ${GithubUpdateManager.formatBytes(rel.apkSizeBytes)}",
                                        style = MonoBodyStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (rel.notes.isNotBlank()) {
                                    Text(
                                        rel.notes.take(400),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 6,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (rel.hasApkAsset) {
                            Button(
                                onClick = { onStartDownload(rel) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricMint,
                                    contentColor = Color(0xFF042619),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("update_now_btn"),
                            ) {
                                Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Update Now", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                "No .apk asset was attached to this release.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalAmber,
                            )
                        }

                        if (rel.htmlUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(rel.htmlUrl)))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.OpenInNew, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Release Page")
                            }
                        }
                    }

                    is UpdateCheckState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AlertCoral.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, AlertCoral.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = AlertCoral, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        OutlinedButton(onClick = onRecheck, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Retry")
                        }
                    }
                }

                Text(
                    text = "Source: github.com/$githubRepo",
                    style = MonoBadgeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun DownloadProgressDialog(
    state: DownloadState,
    onCancel: () -> Unit,
    onInstall: (DownloadState.Completed) -> Unit,
    onDismiss: () -> Unit,
) {
    val isDownloading = state is DownloadState.Downloading
    Dialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !isDownloading, dismissOnClickOutside = !isDownloading),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("download_progress_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (state) {
                    is DownloadState.Downloading -> {
                        val targetFraction = state.progress
                        val animatedFraction by animateFloatAsState(
                            targetValue = targetFraction ?: 0f,
                            animationSpec = tween(durationMillis = 180),
                            label = "download_progress_fraction",
                        )
                        val percentText = targetFraction?.let { "${(it * 100).toInt()}%" } ?: "..."

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CyberCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Download, null, tint = CyberCyan, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("Downloading Update", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "v${state.version} • ${state.fileName}",
                                        style = MonoBadgeStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            StatusPill(label = percentText, color = ElectricMint, showDot = false)
                        }

                        // Custom styled gradient progress line with glowing head dot
                        StyledDownloadProgressLine(
                            fraction = if (targetFraction != null) animatedFraction else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                        )

                        // Downloaded / Total size & live Internet Speed card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Downloaded",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (state.totalBytes > 0L) {
                                            "${GithubUpdateManager.formatBytes(state.downloadedBytes)} / ${GithubUpdateManager.formatBytes(state.totalBytes)}"
                                        } else {
                                            "${GithubUpdateManager.formatBytes(state.downloadedBytes)} / Unknown"
                                        },
                                        style = MonoBodyStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Speed, null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Speed",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = GithubUpdateManager.formatSpeed(state.speedBytesPerSec),
                                            style = MonoBodyStyle,
                                            color = ElectricMint,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        state.etaSeconds?.let {
                                            MonoMetaChip(text = GithubUpdateManager.formatEta(it), tint = CyberCyan)
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cancel_download_btn"),
                        ) {
                            Text("Cancel Download")
                        }
                    }

                    is DownloadState.Completed -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = ElectricMint, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Download Complete", style = MaterialTheme.typography.titleLarge, color = ElectricMint)
                                Text(
                                    "${state.fileName} (${GithubUpdateManager.formatBytes(state.totalBytes)})",
                                    style = MonoBadgeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        StyledDownloadProgressLine(
                            fraction = 1f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                        )

                        Button(
                            onClick = { onInstall(state) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricMint,
                                contentColor = Color(0xFF042619),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("install_update_btn"),
                        ) {
                            Icon(Icons.Rounded.InstallMobile, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Install Update v${state.version}", fontWeight = FontWeight.Bold)
                        }

                        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                            Text("Close")
                        }
                    }

                    is DownloadState.Error -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = AlertCoral, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Download Failed", style = MaterialTheme.typography.titleMedium, color = AlertCoral)
                                Text(state.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Close")
                        }
                    }

                    DownloadState.Cancelled -> {
                        Text("Download cancelled.", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onDismiss, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("Close")
                        }
                    }

                    DownloadState.Idle -> Unit
                }
            }
        }
    }
}

@Composable
private fun StyledDownloadProgressLine(
    fraction: Float?,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val infiniteTransition = rememberInfiniteTransition(label = "indeterminate_progress")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_offset",
    )

    Canvas(modifier = modifier) {
        val trackHeight = 10.dp.toPx()
        val yOffset = (size.height - trackHeight) / 2f
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        // Track background
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, yOffset),
            size = Size(size.width, trackHeight),
            cornerRadius = radius,
        )

        if (fraction != null) {
            val clamped = fraction.coerceIn(0f, 1f)
            val fillWidth = (size.width * clamped).coerceAtLeast(if (clamped > 0f) trackHeight else 0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(CyberCyan, ElectricMint),
                        startX = 0f,
                        endX = fillWidth,
                    ),
                    topLeft = Offset(0f, yOffset),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = radius,
                )
                // Glowing leading indicator bead
                val cx = fillWidth.coerceIn(trackHeight / 2f, size.width - trackHeight / 2f)
                val cy = size.height / 2f
                drawCircle(
                    color = ElectricMint.copy(alpha = 0.28f),
                    radius = 9.dp.toPx(),
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = Offset(cx, cy),
                )
            }
        } else {
            val segWidth = size.width * 0.35f
            val startX = (size.width * shimmerOffset).coerceAtLeast(0f)
            val endX = (size.width * shimmerOffset + segWidth).coerceAtMost(size.width)
            if (endX > startX) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(CyberCyan.copy(alpha = 0.4f), ElectricMint, CyberCyan.copy(alpha = 0.4f)),
                        startX = startX,
                        endX = endX,
                    ),
                    topLeft = Offset(startX, yOffset),
                    size = Size(endX - startX, trackHeight),
                    cornerRadius = radius,
                )
            }
        }
    }
}
