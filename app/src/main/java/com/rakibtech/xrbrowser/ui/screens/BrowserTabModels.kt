package com.rakibtech.xrbrowser.ui.screens

import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import com.rakibtech.xrbrowser.data.model.VeilUrls
import java.net.URI
import java.net.URLEncoder
import java.util.UUID

const val MAX_BROWSER_TABS = 8

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = VeilUrls.LAB_URL,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val rendererCrashed: Boolean = false,
    val rendererRestartKey: Int = 0,
) {
    val displayHost: String
        get() = when {
            url == VeilUrls.LAB_URL || url == "https://veil.local/lab" -> "veil://lab"
            url.startsWith("http://") || url.startsWith("https://") ->
                runCatching { URI(url).host?.removePrefix("www.") ?: url }.getOrDefault(url)
            else -> url.ifBlank { "New Tab" }
        }
}

fun safeDestroyWebView(view: WebView?) {
    if (view == null) return
    runCatching {
        view.stopLoading()
        view.onPause()
        view.webChromeClient = null
        view.webViewClient = WebViewClient()
        view.removeAllViews()
        (view.parent as? ViewGroup)?.removeView(view)
        view.destroy()
    }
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
