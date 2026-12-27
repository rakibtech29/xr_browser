package com.rakibtech.xrbrowser.ui.screens

import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import com.rakibtech.xrbrowser.data.model.VeilUrls
import java.net.URI
import java.net.URLEncoder
import java.util.UUID

const val MAX_BROWSER_TABS = 16
const val MIN_ZOOM_PERCENT = 50
const val MAX_ZOOM_PERCENT = 200
const val ZOOM_STEP_PERCENT = 10

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = VeilUrls.LAB_URL,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val zoomPercent: Int = 100,
    val rendererCrashed: Boolean = false,
    val rendererRestartKey: Int = 0,
) {
    val displayHost: String
        get() = displayHostForUrl(url)
}

enum class ContextMenuTargetType(val badge: String) {
    LINK("LINK"),
    IMAGE_LINK("LINK + IMG"),
    IMAGE("IMAGE"),
    EMAIL("EMAIL"),
    PHONE("PHONE"),
    GEO("MAP"),
}

data class WebContextMenuTarget(
    val type: ContextMenuTargetType,
    val linkUrl: String? = null,
    val imageUrl: String? = null,
    val title: String? = null,
) {
    val primaryUrl: String
        get() = linkUrl ?: imageUrl.orEmpty()
}

data class BrowserBanner(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
    val secondaryActionLabel: String? = null,
    val onSecondaryAction: (() -> Unit)? = null,
)

fun displayHostForUrl(url: String): String = when {
    url == VeilUrls.LAB_URL || url == "https://veil.local/lab" -> "veil://lab"
    url.startsWith("http://") || url.startsWith("https://") ->
        runCatching { URI(url).host?.removePrefix("www.") ?: url }.getOrDefault(url)
    else -> url.ifBlank { "New Tab" }
}

fun isOpenableWebUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.equals(VeilUrls.LAB_URL, ignoreCase = true)
}

fun isHttpUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    return trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
}

fun resolveContextMenuTarget(
    hitType: Int,
    hitExtra: String?,
    hrefUrl: String?,
    imageSrc: String?,
    title: String?,
): WebContextMenuTarget? {
    val cleanExtra = hitExtra?.trim()?.takeIf { it.isNotEmpty() }
    val cleanHref = hrefUrl?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("javascript:", ignoreCase = true) }
    val cleanSrc = imageSrc?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("javascript:", ignoreCase = true) }
    val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }

    return when (hitType) {
        WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
            val link = cleanHref ?: cleanExtra?.takeIf { !it.startsWith("javascript:", ignoreCase = true) }
            if (link == null) null else WebContextMenuTarget(
                type = ContextMenuTargetType.LINK,
                linkUrl = link,
                title = cleanTitle,
            )
        }
        WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
            val link = cleanHref
            val img = cleanSrc ?: cleanExtra
            when {
                link != null && img != null -> WebContextMenuTarget(
                    type = ContextMenuTargetType.IMAGE_LINK,
                    linkUrl = link,
                    imageUrl = img,
                    title = cleanTitle,
                )
                link != null -> WebContextMenuTarget(
                    type = ContextMenuTargetType.LINK,
                    linkUrl = link,
                    title = cleanTitle,
                )
                img != null -> WebContextMenuTarget(
                    type = ContextMenuTargetType.IMAGE,
                    imageUrl = img,
                    title = cleanTitle,
                )
                else -> null
            }
        }
        WebView.HitTestResult.IMAGE_TYPE -> {
            val img = cleanSrc ?: cleanExtra
            if (img == null) null else WebContextMenuTarget(
                type = ContextMenuTargetType.IMAGE,
                imageUrl = img,
                title = cleanTitle,
            )
        }
        WebView.HitTestResult.EMAIL_TYPE -> {
            cleanExtra?.let {
                WebContextMenuTarget(
                    type = ContextMenuTargetType.EMAIL,
                    linkUrl = it,
                    title = it,
                )
            }
        }
        WebView.HitTestResult.PHONE_TYPE -> {
            cleanExtra?.let {
                WebContextMenuTarget(
                    type = ContextMenuTargetType.PHONE,
                    linkUrl = it,
                    title = it,
                )
            }
        }
        WebView.HitTestResult.GEO_TYPE -> {
            cleanExtra?.let {
                WebContextMenuTarget(
                    type = ContextMenuTargetType.GEO,
                    linkUrl = it,
                    title = "Location",
                )
            }
        }
        else -> null
    }
}

fun safeDestroyWebView(view: WebView?) {
    if (view == null) return
    runCatching {
        view.stopLoading()
        view.onPause()
        view.webChromeClient = null
        view.webViewClient = WebViewClient()
        view.setOnLongClickListener(null)
        view.setDownloadListener(null)
        runCatching { view.loadUrl("about:blank") }
        runCatching { view.clearHistory() }
        view.removeAllViews()
        (view.parent as? ViewGroup)?.removeView(view)
        view.destroy()
    }
}

fun scheduleSafeDestroyWebView(view: WebView?, delayMs: Long = 180L) {
    if (view == null) return
    runCatching {
        view.stopLoading()
        view.onPause()
        view.webChromeClient = null
        view.webViewClient = WebViewClient()
        view.setOnLongClickListener(null)
        view.setDownloadListener(null)
        (view.parent as? ViewGroup)?.removeView(view)
    }
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
        {
            runCatching {
                view.removeAllViews()
                view.destroy()
            }
        },
        delayMs,
    )
}

fun normalizeUrlOrSearch(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank() || trimmed.equals(VeilUrls.LAB_URL, ignoreCase = true)) {
        return VeilUrls.LAB_URL
    }
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        return trimmed
    }
    return if (trimmed.contains(".") && !trimmed.contains(" ")) {
        "https://$trimmed"
    } else {
        "https://duckduckgo.com/?q=" + URLEncoder.encode(trimmed, "UTF-8")
    }
}
