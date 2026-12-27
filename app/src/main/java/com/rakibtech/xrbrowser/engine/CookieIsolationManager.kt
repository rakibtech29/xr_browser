package com.rakibtech.xrbrowser.engine

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.rakibtech.xrbrowser.data.repository.VeilRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CookieIsolationManager {

    suspend fun clearLiveSession(webView: WebView? = null, clearCache: Boolean = true) =
        withContext(Dispatchers.Main) {
            runCatching {
                val cookieManager = CookieManager.getInstance()
                cookieManager.removeAllCookies(null)
                cookieManager.flush()
            }
            runCatching {
                WebStorage.getInstance().deleteAllData()
            }
            if (clearCache) {
                runCatching {
                    webView?.clearCache(true)
                    webView?.clearHistory()
                    webView?.clearFormData()
                }
            }
        }

    suspend fun restoreProfileCookies(
        repository: VeilRepository,
        profileId: Long,
    ) {
        val entries = repository.getCookiesForProfile(profileId)
        if (entries.isEmpty()) return
        withContext(Dispatchers.Main) {
            runCatching {
                val cookieManager = CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                entries.forEach { entry ->
                    entry.cookieHeader.split(";")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .forEach { singleCookie ->
                            cookieManager.setCookie(entry.originUrl, singleCookie)
                        }
                }
                cookieManager.flush()
            }
        }
    }

    suspend fun snapshotUrlCookies(
        repository: VeilRepository,
        profileId: Long,
        url: String,
    ) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return
        val origin = runCatching {
            val uri = java.net.URI(url)
            "${uri.scheme}://${uri.host}"
        }.getOrNull() ?: return

        val header = withContext(Dispatchers.Main) {
            runCatching { CookieManager.getInstance().getCookie(origin) }.getOrNull()
        }
        if (!header.isNullOrBlank()) {
            repository.saveCookieSnapshot(profileId, origin, header)
        }
    }
}
