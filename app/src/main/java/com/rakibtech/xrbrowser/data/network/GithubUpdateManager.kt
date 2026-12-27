package com.rakibtech.xrbrowser.data.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.rakibtech.xrbrowser.BuildConfig
import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class GithubReleaseInfo(
    val tagName: String,
    val version: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkName: String?,
    val apkUrl: String?,
    val apkSizeBytes: Long,
) {
    val hasApkAsset: Boolean
        get() = !apkUrl.isNullOrBlank()
}

sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState
    data object NeedsRepo : UpdateCheckState
    data object Checking : UpdateCheckState
    data class UpToDate(val currentVersion: String, val repoSlug: String) : UpdateCheckState
    data class UpdateAvailable(
        val release: GithubReleaseInfo,
        val currentVersion: String,
        val repoSlug: String,
    ) : UpdateCheckState
    data class Error(val message: String, val repoSlug: String) : UpdateCheckState
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(
        val fileName: String,
        val version: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Double,
        val etaSeconds: Long?,
    ) : DownloadState {
        val progress: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }
    data class Completed(
        val file: File,
        val totalBytes: Long,
        val version: String,
        val fileName: String,
    ) : DownloadState
    data object Cancelled : DownloadState
    data class Error(val message: String) : DownloadState
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object PermissionRequired : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

class GithubUpdateManager {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Volatile
    private var activeCall: Call? = null

    suspend fun checkLatestRelease(
        rawRepo: String = DEFAULT_GITHUB_REPO,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        val repoSlug = parseRepoSlug(rawRepo)
            ?: return@withContext UpdateCheckState.Error(
                "Invalid configured GitHub repository.",
                rawRepo,
            )

        val apiUrl = "https://api.github.com/repos/$repoSlug/releases/latest"
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "XR-Browser/$currentVersion")
            .build()

        return@withContext try {
            httpClient.newCall(request).execute().use { response ->
                when (response.code) {
                    404 -> {
                        val msg = "No GitHub release found for $repoSlug (check repo name or publish a release)."
                        ConnectionLogStore.warn(LogCategory.HTTP, "Update check 404", msg, targetHost = "api.github.com")
                        UpdateCheckState.Error(msg, repoSlug)
                    }
                    403, 429 -> {
                        val msg = "GitHub API rate limit reached. Try again later."
                        ConnectionLogStore.warn(LogCategory.HTTP, "Update check rate limited", msg, targetHost = "api.github.com", statusCode = response.code)
                        UpdateCheckState.Error(msg, repoSlug)
                    }
                    in 200..299 -> {
                        val body = response.body?.string().orEmpty()
                        val release = parseReleaseJson(body)
                            ?: return@withContext UpdateCheckState.Error("Invalid GitHub release response.", repoSlug)

                        val cmp = compareVersions(release.version, currentVersion)
                        if (cmp > 0) {
                            ConnectionLogStore.ok(
                                category = LogCategory.HTTP,
                                title = "Update available: v${release.version}",
                                detail = "Current v$currentVersion • $repoSlug",
                                targetHost = "api.github.com",
                                statusCode = 200,
                            )
                            UpdateCheckState.UpdateAvailable(release, currentVersion, repoSlug)
                        } else {
                            ConnectionLogStore.info(
                                category = LogCategory.HTTP,
                                title = "App up to date (v$currentVersion)",
                                detail = "Latest on $repoSlug: v${release.version}",
                                targetHost = "api.github.com",
                            )
                            UpdateCheckState.UpToDate(currentVersion, repoSlug)
                        }
                    }
                    else -> {
                        val msg = "GitHub returned HTTP ${response.code}."
                        ConnectionLogStore.error(LogCategory.HTTP, "Update check failed", msg, targetHost = "api.github.com", statusCode = response.code)
                        UpdateCheckState.Error(msg, repoSlug)
                    }
                }
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage?.take(120) ?: "Unable to reach GitHub."
            ConnectionLogStore.error(LogCategory.HTTP, "Update check error", msg, targetHost = "api.github.com")
            UpdateCheckState.Error(msg, repoSlug)
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: GithubReleaseInfo,
        onProgress: (DownloadState) -> Unit,
    ): DownloadState = withContext(Dispatchers.IO) {
        val url = release.apkUrl
            ?: return@withContext DownloadState.Error("No APK file found in this GitHub release.")
        val safeFileName = (release.apkName ?: "xr-browser-${release.version}.apk")
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .let { if (it.endsWith(".apk", ignoreCase = true)) it else "$it.apk" }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean older APKs to save storage
        updatesDir.listFiles()?.forEach { file ->
            if (file.name != safeFileName && file.name != "$safeFileName.part") {
                runCatching { file.delete() }
            }
        }
        val partFile = File(updatesDir, "$safeFileName.part")
        val targetFile = File(updatesDir, safeFileName)
        runCatching { if (partFile.exists()) partFile.delete() }

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "XR-Browser/${BuildConfig.VERSION_NAME}")
            .build()

        val call = httpClient.newCall(request)
        activeCall = call

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val msg = "Download failed (HTTP ${response.code})."
                    ConnectionLogStore.error(LogCategory.HTTP, "APK download failed", msg, statusCode = response.code)
                    return@withContext DownloadState.Error(msg)
                }
                val body = response.body
                    ?: return@withContext DownloadState.Error("Empty response from server.")

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                var downloadedBytes = 0L
                val buffer = ByteArray(16_384)
                var lastEmitTimeNs = System.nanoTime()
                var lastSampleBytes = 0L
                var smoothedSpeed = 0.0

                onProgress(
                    DownloadState.Downloading(
                        fileName = safeFileName,
                        version = release.version,
                        downloadedBytes = 0L,
                        totalBytes = totalBytes,
                        speedBytesPerSec = 0.0,
                        etaSeconds = null,
                    ),
                )

                FileOutputStream(partFile).use { fos ->
                    body.byteStream().use { input ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            downloadedBytes += read

                            val nowNs = System.nanoTime()
                            val elapsedSec = (nowNs - lastEmitTimeNs) / 1_000_000_000.0
                            if (elapsedSec >= 0.15) {
                                val instantSpeed = (downloadedBytes - lastSampleBytes) / max(elapsedSec, 0.001)
                                smoothedSpeed = if (smoothedSpeed == 0.0) {
                                    instantSpeed
                                } else {
                                    smoothedSpeed * 0.65 + instantSpeed * 0.35
                                }
                                lastEmitTimeNs = nowNs
                                lastSampleBytes = downloadedBytes

                                val remaining = (totalBytes - downloadedBytes).coerceAtLeast(0L)
                                val eta = if (totalBytes > 0L && smoothedSpeed > 1.0) {
                                    (remaining / smoothedSpeed).toLong()
                                } else {
                                    null
                                }
                                onProgress(
                                    DownloadState.Downloading(
                                        fileName = safeFileName,
                                        version = release.version,
                                        downloadedBytes = downloadedBytes,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = smoothedSpeed,
                                        etaSeconds = eta,
                                    ),
                                )
                            }
                        }
                        fos.flush()
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                val finalSize = targetFile.length().coerceAtLeast(downloadedBytes)
                ConnectionLogStore.ok(
                    category = LogCategory.HTTP,
                    title = "Downloaded $safeFileName",
                    detail = "${formatBytes(finalSize)} ready to install (v${release.version})",
                )
                DownloadState.Completed(
                    file = targetFile,
                    totalBytes = finalSize,
                    version = release.version,
                    fileName = safeFileName,
                )
            }
        } catch (_: CancellationException) {
            runCatching { partFile.delete() }
            DownloadState.Cancelled
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            if (call.isCanceled()) {
                DownloadState.Cancelled
            } else {
                val msg = e.localizedMessage?.take(120) ?: "Download interrupted."
                ConnectionLogStore.error(LogCategory.HTTP, "APK download error", msg)
                DownloadState.Error(msg)
            }
        } finally {
            if (activeCall === call) activeCall = null
        }
    }

    fun cancelDownload() {
        runCatching { activeCall?.cancel() }
    }

    fun installApk(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) {
            return InstallLaunchResult.Failed("Downloaded APK file not found.")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsIntent)
            }
            return InstallLaunchResult.PermissionRequired
        }
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.Launched
        }.getOrElse { err ->
            InstallLaunchResult.Failed(err.localizedMessage ?: "Unable to launch package installer.")
        }
    }

    companion object {
        // Set your GitHub repository slug here (owner/repo)
        const val DEFAULT_GITHUB_REPO = "rakibtech29/xr_browser"

        private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

        fun parseRepoSlug(rawInput: String): String? {
            val trimmed = rawInput.trim()
                .removeSuffix("/")
                .removeSuffix(".git")
            if (trimmed.isBlank()) return null

            val candidate = if (trimmed.contains("github.com/", ignoreCase = true)) {
                val after = trimmed.substringAfter("github.com/").substringBefore("?").substringBefore("#")
                val parts = after.split("/").filter { it.isNotBlank() }
                if (parts.size >= 2) "${parts[0]}/${parts[1]}" else return null
            } else {
                trimmed
            }
            return candidate.takeIf { REPO_SLUG_REGEX.matches(it) }
        }

        fun normalizeVersion(raw: String): String =
            raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore("-")
                .substringBefore("+")
                .trim()

        fun compareVersions(remote: String, current: String): Int {
            val rParts = normalizeVersion(remote).split(".").map { it.toIntOrNull() ?: 0 }
            val cParts = normalizeVersion(current).split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = max(rParts.size, cParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (r != c) return r.compareTo(c)
            }
            return 0
        }

        fun parseReleaseJson(jsonBody: String): GithubReleaseInfo? {
            val obj = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return null
            val tagName = obj.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
            val version = normalizeVersion(tagName)
            val title = obj.optString("name").ifBlank { tagName }
            val notes = obj.optString("body").trim()
            val htmlUrl = obj.optString("html_url")
            val publishedAt = obj.optString("published_at").substringBefore("T")

            var apkName: String? = null
            var apkUrl: String? = null
            var apkSize = 0L
            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkName = name
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            return GithubReleaseInfo(
                tagName = tagName,
                version = version,
                title = title,
                notes = notes,
                htmlUrl = htmlUrl,
                publishedAt = publishedAt,
                apkName = apkName,
                apkUrl = apkUrl,
                apkSizeBytes = apkSize,
            )
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
                mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
                kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
                else -> "$bytes B"
            }
        }

        fun formatSpeed(bytesPerSec: Double): String {
            if (bytesPerSec <= 1.0) return "0 KB/s"
            val kb = bytesPerSec / 1024.0
            val mb = kb / 1024.0
            return when {
                mb >= 1.0 -> String.format(Locale.US, "%.2f MB/s", mb)
                else -> String.format(Locale.US, "%.0f KB/s", kb)
            }
        }

        fun formatEta(seconds: Long?): String {
            if (seconds == null || seconds < 0L) return "Calculating..."
            return when {
                seconds >= 3600L -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
                seconds >= 60L -> "${seconds / 60}m ${seconds % 60}s left"
                else -> "${seconds}s left"
            }
        }
    }
}
