package com.rakibtech.xrbrowser.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.ViewGroup
import android.net.http.SslError
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.rakibtech.xrbrowser.data.model.AppSettings
import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogCategory
import com.rakibtech.xrbrowser.data.model.ProfileWithProxy
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.VeilUrls
import com.rakibtech.xrbrowser.data.repository.VeilRepository
import com.rakibtech.xrbrowser.engine.CookieIsolationManager
import com.rakibtech.xrbrowser.engine.FingerprintScriptBuilder
import com.rakibtech.xrbrowser.engine.WebViewProxyManager
import com.rakibtech.xrbrowser.ui.components.DeviceIconBadge
import com.rakibtech.xrbrowser.ui.components.StatusPill
import com.rakibtech.xrbrowser.ui.components.proxyStatusColor
import com.rakibtech.xrbrowser.ui.theme.CyberCyan
import com.rakibtech.xrbrowser.ui.theme.ElectricMint
import com.rakibtech.xrbrowser.ui.theme.MonoBadgeStyle
import com.rakibtech.xrbrowser.ui.theme.MonoBodyStyle
import com.rakibtech.xrbrowser.ui.theme.ProfileAccentColors
import com.rakibtech.xrbrowser.ui.theme.SignalAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    profileWithProxy: ProfileWithProxy?,
    settings: AppSettings,
    repository: VeilRepository,
    onClose: () -> Unit,
    onEditProfile: (Long) -> Unit,
    onRotateSeeds: (Long) -> Unit,
    onClearSession: (Long) -> Unit,
) {
    val profile = profileWithProxy?.profile
    val proxy = profileWithProxy?.proxy
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    if (profile == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Profile not found", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onClose) { Text("Back to Profiles") }
            }
        }
        return
    }

    val initialUrl = remember(profile.id) { profile.startUrl.ifBlank { VeilUrls.LAB_URL } }
    val tabs = remember(profile.id) {
        mutableStateListOf(
            BrowserTab(
                title = if (initialUrl == VeilUrls.LAB_URL) "Fingerprint Lab" else "Loading...",
                url = initialUrl,
                desktopMode = profile.isDesktop,
            ),
        )
    }
    var activeTabId by remember(profile.id) { mutableStateOf(tabs.first().id) }
    val webViews = remember(profile.id) { mutableStateMapOf<String, WebView>() }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var addressText by remember(profile.id) { mutableStateOf(activeTab.url) }
    var showInspectorSheet by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var noticeBanner by remember { mutableStateOf<String?>(null) }
    var lastBridgeError by remember(profile.id, proxy?.id, proxy?.type) { mutableStateOf<String?>(null) }
    var lastFrameFailed by remember(profile.id) { mutableStateOf(false) }
    var proxySessionToken by remember(profile.id) { mutableStateOf<Long?>(null) }
    var sessionReady by remember(profile.id, proxy?.id, proxy?.type) { mutableStateOf(false) }
    val consoleLogThrottle = remember(profile.id) { mutableMapOf<String, Long>() }
    val shouldBlockPopups = settings.blockPopups

    val injectionScript = remember(
        profile.id,
        profile.userAgent,
        profile.canvasNoiseSeed,
        profile.audioNoiseSeed,
        profile.canvasNoiseEnabled,
        profile.audioNoiseEnabled,
        profile.webRtcMode,
        profile.timezone,
        profile.language,
    ) {
        FingerprintScriptBuilder.buildInjectionScript(profile)
    }

    fun showTransientBanner(msg: String) {
        noticeBanner = msg
        scope.launch {
            delay(2800)
            if (noticeBanner == msg) noticeBanner = null
        }
    }

    fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index >= 0) {
            tabs[index] = transform(tabs[index])
        }
    }

    fun loadTargetInWebView(webView: WebView, target: String) {
        if (target == VeilUrls.LAB_URL) {
            webView.loadDataWithBaseURL(
                "https://veil.local/lab",
                FingerprintScriptBuilder.buildFingerprintLabHtml(profile, proxy),
                "text/html",
                "UTF-8",
                null,
            )
        } else {
            webView.loadUrl(target)
        }
    }

    fun closeTab(tabId: String) {
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return
        val removed = webViews.remove(tabId)
        safeDestroyWebView(removed)

        if (tabs.size == 1) {
            val fresh = BrowserTab(
                title = "Fingerprint Lab",
                url = VeilUrls.LAB_URL,
                desktopMode = profile.isDesktop,
            )
            tabs[0] = fresh
            activeTabId = fresh.id
            addressText = fresh.url
        } else {
            tabs.removeAt(index)
            if (activeTabId == tabId) {
                val fallbackIndex = (index - 1).coerceAtLeast(0)
                activeTabId = tabs[fallbackIndex].id
            }
        }
    }

    fun openNewTab(rawUrl: String) {
        if (tabs.size >= MAX_BROWSER_TABS) {
            showTransientBanner("Maximum $MAX_BROWSER_TABS tabs reached")
            return
        }
        val target = normalizeUrlOrSearch(rawUrl)
        val newTab = BrowserTab(
            title = if (target == VeilUrls.LAB_URL) "Fingerprint Lab" else "New Tab",
            url = target,
            desktopMode = profile.isDesktop,
        )
        tabs.add(newTab)
        activeTabId = newTab.id
        addressText = target
        showTabSwitcher = false
    }

    fun closeOtherTabs() {
        val keep = activeTabId
        val toRemove = tabs.filter { it.id != keep }.map { it.id }
        toRemove.forEach { id ->
            safeDestroyWebView(webViews.remove(id))
        }
        tabs.removeAll { it.id != keep }
    }

    fun navigateActiveTab(input: String) {
        val target = normalizeUrlOrSearch(input)
        addressText = target
        focusManager.clearFocus()
        updateTab(activeTab.id) {
            it.copy(
                url = target,
                title = if (target == VeilUrls.LAB_URL) "Fingerprint Lab" else it.title,
            )
        }
        webViews[activeTab.id]?.let { wv -> loadTargetInWebView(wv, target) }
    }

    fun createStealthWebView(
        ctx: Context,
        tabId: String,
        desktopMode: Boolean,
        startTarget: String?,
    ): WebView {
        val hasDocumentStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        return WebView(ctx).apply {
            val webView = this
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                @Suppress("DEPRECATION")
                databaseEnabled = true
                useWideViewPort = desktopMode
                loadWithOverviewMode = desktopMode
                builtInZoomControls = true
                displayZoomControls = false
                userAgentString = profile.userAgent
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = !shouldBlockPopups
            }

            runCatching {
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webView, !profile.blockThirdPartyCookies)
                }
            }

            if (hasDocumentStart) {
                runCatching {
                    WebViewCompat.addDocumentStartJavaScript(
                        this,
                        injectionScript,
                        setOf("*"),
                    )
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (url == VeilUrls.LAB_URL || url == "https://veil.local/lab") {
                        updateTab(tabId) { it.copy(url = VeilUrls.LAB_URL, title = "Fingerprint Lab") }
                        if (view != null) loadTargetInWebView(view, VeilUrls.LAB_URL)
                        return true
                    }
                    if (url.startsWith("http://") || url.startsWith("https://")) {
                        // Allow native redirects (301/302/307/meta/JS) inside the WebView
                        return false
                    }
                    if (url.startsWith("intent://")) {
                        runCatching {
                            val intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                            val fallbackUrl = intent.getStringExtra("browser_fallback_url")
                            if (!fallbackUrl.isNullOrBlank()) {
                                view?.loadUrl(fallbackUrl)
                                return true
                            }
                            if (intent.resolveActivity(ctx.packageManager) != null) {
                                ctx.startActivity(intent)
                                return true
                            }
                        }
                        return true
                    }
                    // Handle mailto:, tel:, etc. gracefully without ERR_UNKNOWN_URL_SCHEME
                    runCatching {
                        val externalIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        ctx.startActivity(externalIntent)
                    }.onFailure {
                        showTransientBanner("Unsupported redirect scheme")
                    }
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    lastFrameFailed = false
                    val displayUrl = if (url == "https://veil.local/lab" || url == null) VeilUrls.LAB_URL else url
                    updateTab(tabId) {
                        it.copy(
                            isLoading = true,
                            url = displayUrl,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false,
                        )
                    }
                    if (!hasDocumentStart) {
                        view?.evaluateJavascript(injectionScript, null)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!lastFrameFailed && url != null && url.startsWith("http")) {
                        lastBridgeError = null
                        if (noticeBanner?.startsWith("Proxy ") == true || noticeBanner?.startsWith("Load error:") == true) {
                            noticeBanner = null
                        }
                    }
                    val pageTitle = view?.title?.takeIf { it.isNotBlank() && it != "about:blank" }
                    updateTab(tabId) {
                        it.copy(
                            isLoading = false,
                            progress = 100,
                            title = if (url == "https://veil.local/lab") "Fingerprint Lab" else (pageTitle ?: it.title),
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false,
                        )
                    }
                    if (!hasDocumentStart) {
                        view?.evaluateJavascript(injectionScript, null)
                    }
                    if (url != null && url.startsWith("http") && url != "https://veil.local/lab") {
                        scope.launch {
                            CookieIsolationManager.snapshotUrlCookies(repository, profile.id, url)
                        }
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    super.onReceivedError(view, request, error)
                    val reqUrl = request?.url?.toString().orEmpty()
                    val reqHost = request?.url?.host
                    val desc = error?.description?.toString().orEmpty()
                    val detail = lastBridgeError?.takeIf { it.isNotBlank() } ?: desc
                    if (request?.isForMainFrame == true) {
                        lastFrameFailed = true
                        ConnectionLogStore.error(
                            category = LogCategory.BROWSER,
                            title = "Main-frame error: ${reqHost ?: reqUrl.take(48)}",
                            detail = detail,
                            targetHost = reqHost,
                            profileName = profile.name,
                        )
                        val hint = if (proxy != null) {
                            "Proxy (${proxy.type.label} ${proxy.host}:${proxy.port}): $detail"
                        } else {
                            "Load error: $desc"
                        }
                        noticeBanner = hint
                        updateTab(tabId) { it.copy(isLoading = false) }
                    } else if (desc.contains("PROXY", ignoreCase = true) || desc.contains("TUNNEL", ignoreCase = true)) {
                        ConnectionLogStore.warn(
                            category = LogCategory.PROXY,
                            title = "Subresource proxy error: ${reqHost ?: "unknown"}",
                            detail = desc,
                            targetHost = reqHost,
                            profileName = profile.name,
                        )
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    val code = errorResponse?.statusCode ?: return
                    val reqHost = request?.url?.host
                    val reqUrl = request?.url?.toString().orEmpty()
                    val isMainFrame = request?.isForMainFrame == true
                    if (code >= 400 && (isMainFrame || code == 407 || code == 403 || code == 429 || code >= 500)) {
                        val scopeLabel = if (isMainFrame) "main frame" else "resource"
                        val detail = "${errorResponse.reasonPhrase.orEmpty()} ($scopeLabel)".trim()
                        if (code >= 500 || code == 407) {
                            ConnectionLogStore.error(
                                category = LogCategory.HTTP,
                                title = "HTTP $code: ${reqHost ?: reqUrl.take(48)}",
                                detail = detail,
                                targetHost = reqHost,
                                statusCode = code,
                                profileName = profile.name,
                            )
                        } else {
                            ConnectionLogStore.warn(
                                category = LogCategory.HTTP,
                                title = "HTTP $code: ${reqHost ?: reqUrl.take(48)}",
                                detail = detail,
                                targetHost = reqHost,
                                statusCode = code,
                                profileName = profile.name,
                            )
                        }
                    }
                }

                override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                ) {
                    val urlHost = runCatching { Uri.parse(error?.url.orEmpty()).host }.getOrNull()
                    ConnectionLogStore.error(
                        category = LogCategory.BROWSER,
                        title = "SSL error: ${urlHost ?: error?.url.orEmpty()}",
                        detail = "Primary error code ${error?.primaryError} — blocked for safety",
                        targetHost = urlHost,
                        profileName = profile.name,
                    )
                    handler?.cancel()
                }

                override fun onReceivedHttpAuthRequest(
                    view: WebView?,
                    handler: HttpAuthHandler?,
                    host: String?,
                    realm: String?,
                ) {
                    ConnectionLogStore.warn(
                        category = LogCategory.PROXY,
                        title = "HTTP Auth challenge: ${host ?: "unknown"}",
                        detail = "Realm: ${realm.orEmpty().ifBlank { "default" }}",
                        targetHost = host,
                        statusCode = 407,
                        profileName = profile.name,
                    )
                    if (proxy != null && proxy.hasAuth && host?.contains(proxy.host, ignoreCase = true) == true) {
                        handler?.proceed(proxy.username, proxy.password)
                    } else {
                        super.onReceivedHttpAuthRequest(view, handler, host, realm)
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    ConnectionLogStore.error(
                        category = LogCategory.BROWSER,
                        title = "WebView renderer crashed",
                        detail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && detail != null) {
                            "didCrash=${detail.didCrash()}"
                        } else {
                            "Renderer process terminated"
                        },
                        profileName = profile.name,
                    )
                    webViews.remove(tabId)
                    updateTab(tabId) { it.copy(isLoading = false, rendererCrashed = true) }
                    runCatching {
                        (view?.parent as? ViewGroup)?.removeView(view)
                        view?.destroy()
                    }
                    return true
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    val msg = consoleMessage?.message().orEmpty()
                    val now = System.currentTimeMillis()
                    if (msg.contains("[XR-LEAK-WEBRTC]")) {
                        val last = consoleLogThrottle["leak_webrtc"] ?: 0L
                        if (now - last > 5_000L) {
                            consoleLogThrottle["leak_webrtc"] = now
                            ConnectionLogStore.leak(
                                category = LogCategory.WEBRTC,
                                title = "WebRTC IP leak risk detected",
                                detail = msg.substringAfter("] ").ifBlank { msg },
                                profileName = profile.name,
                            )
                        }
                    } else if (msg.contains("[XR-WEBRTC-BLOCKED]")) {
                        val last = consoleLogThrottle["block_webrtc"] ?: 0L
                        if (now - last > 8_000L) {
                            consoleLogThrottle["block_webrtc"] = now
                            ConnectionLogStore.ok(
                                category = LogCategory.WEBRTC,
                                title = "WebRTC blocked by shield",
                                detail = msg.substringAfter("] ").ifBlank { msg },
                                profileName = profile.name,
                            )
                        }
                    } else if (msg.contains("[XR-WEBRTC-RELAY]")) {
                        val last = consoleLogThrottle["relay_webrtc"] ?: 0L
                        if (now - last > 8_000L) {
                            consoleLogThrottle["relay_webrtc"] = now
                            ConnectionLogStore.info(
                                category = LogCategory.WEBRTC,
                                title = "WebRTC relay mode enforced",
                                detail = "iceTransportPolicy='relay' active",
                                profileName = profile.name,
                            )
                        }
                    }
                    return super.onConsoleMessage(consoleMessage)
                }

                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    updateTab(tabId) {
                        it.copy(progress = newProgress, isLoading = newProgress in 1..99)
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    super.onReceivedTitle(view, title)
                    if (!title.isNullOrBlank() && title != "about:blank") {
                        updateTab(tabId) {
                            it.copy(title = if (it.url == VeilUrls.LAB_URL) "Fingerprint Lab" else title)
                        }
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?,
                ): Boolean {
                    if (!isUserGesture && settings.blockPopups) {
                        showTransientBanner("Blocked unsolicited pop-up")
                        return false
                    }
                    if (tabs.size >= MAX_BROWSER_TABS) {
                        showTransientBanner("Tab limit reached ($MAX_BROWSER_TABS)")
                        return false
                    }
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    val popupTab = BrowserTab(
                        title = "New Window",
                        url = "",
                        desktopMode = desktopMode,
                        isLoading = true,
                    )
                    val popupWebView = createStealthWebView(
                        ctx = ctx,
                        tabId = popupTab.id,
                        desktopMode = desktopMode,
                        startTarget = null,
                    )
                    webViews[popupTab.id] = popupWebView
                    tabs.add(popupTab)
                    activeTabId = popupTab.id
                    transport.webView = popupWebView
                    resultMsg.sendToTarget()
                    return true
                }

                override fun onCloseWindow(window: WebView?) {
                    super.onCloseWindow(window)
                    closeTab(tabId)
                }
            }

            if (startTarget != null) {
                loadTargetInWebView(this, startTarget)
            }
        }
    }

    LaunchedEffect(activeTab.id, activeTab.url) {
        if (activeTab.url.isNotBlank()) {
            addressText = activeTab.url
        }
    }

    LaunchedEffect(activeTab.id, tabs.size) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            webViews.forEach { (id, wv) ->
                runCatching {
                    if (id == activeTab.id) {
                        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                    } else {
                        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_WAIVED, true)
                    }
                }
            }
        }
    }

    LaunchedEffect(
        profile.id,
        proxy?.id,
        proxy?.type,
        proxy?.host,
        proxy?.port,
        proxy?.username,
        proxy?.password,
    ) {
        repository.recordProfileLaunch(profile.id)
        if (settings.clearCacheOnProfileSwitch) {
            CookieIsolationManager.clearLiveSession(webViews[activeTabId], clearCache = true)
        }
        CookieIsolationManager.restoreProfileCookies(repository, profile.id)
        lastBridgeError = null
        val token = WebViewProxyManager.applyProxy(
            proxy = proxy,
            executor = mainExecutor,
            profileName = profile.name,
            onBridgeError = { errMsg ->
                mainExecutor.execute {
                    lastBridgeError = errMsg
                    if (proxy != null) {
                        noticeBanner = "Proxy (${proxy.type.label} ${proxy.host}:${proxy.port}): $errMsg"
                    }
                }
            },
        ) { result ->
            if (proxy != null && !result.applied) {
                noticeBanner = result.message
            } else if (proxy != null) {
                showTransientBanner("Proxy bridge ready: ${proxy.type.label} ${proxy.host}:${proxy.port}")
            }
            sessionReady = true
        }
        proxySessionToken = token
    }

    DisposableEffect(profile.id) {
        onDispose {
            val activeUrl = runCatching { webViews[activeTabId]?.url }.getOrNull()
            if (!activeUrl.isNullOrBlank()) {
                scope.launch {
                    CookieIsolationManager.snapshotUrlCookies(repository, profile.id, activeUrl)
                }
            }
            WebViewProxyManager.clearProxy(mainExecutor, expectedToken = proxySessionToken)
            val viewsToDestroy = webViews.values.toList()
            webViews.clear()
            // Defer destruction to next main-loop tick so AndroidView finishes detaching first
            Handler(Looper.getMainLooper()).post {
                viewsToDestroy.forEach { safeDestroyWebView(it) }
            }
        }
    }

    BackHandler {
        val currentWv = webViews[activeTab.id]
        when {
            showTabSwitcher -> showTabSwitcher = false
            showInspectorSheet -> showInspectorSheet = false
            currentWv != null && currentWv.canGoBack() -> currentWv.goBack()
            tabs.size > 1 -> closeTab(activeTab.id)
            else -> onClose()
        }
    }

    val accent = ProfileAccentColors[profile.accentIndex.mod(ProfileAccentColors.size)]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Top Omnibox Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("browser_close_btn"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close browser")
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (activeTab.url.startsWith("https://") || activeTab.url == VeilUrls.LAB_URL) {
                                Icons.Rounded.Lock
                            } else {
                                Icons.Rounded.Shield
                            },
                            contentDescription = "Connection security",
                            tint = if (activeTab.url == VeilUrls.LAB_URL || activeTab.url.startsWith("https://")) {
                                ElectricMint
                            } else {
                                SignalAmber
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = addressText,
                            onValueChange = { addressText = it },
                            singleLine = true,
                            textStyle = MonoBodyStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigateActiveTab(addressText) }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browser_address_input"),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val wv = webViews[activeTab.id]
                        if (activeTab.isLoading) {
                            wv?.stopLoading()
                        } else if (activeTab.url == VeilUrls.LAB_URL && wv != null) {
                            loadTargetInWebView(wv, VeilUrls.LAB_URL)
                        } else {
                            wv?.reload()
                        }
                    },
                    modifier = Modifier.testTag("browser_reload_btn"),
                ) {
                    Icon(
                        if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = if (activeTab.isLoading) "Stop" else "Reload",
                    )
                }
            }
        }

        AnimatedVisibility(visible = activeTab.isLoading) {
            LinearProgressIndicator(
                progress = { (activeTab.progress / 100f).coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = ElectricMint,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
            )
        }

        noticeBanner?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    )
                    IconButton(
                        onClick = { noticeBanner = null },
                        modifier = Modifier.testTag("dismiss_notice_banner_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss notice",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Active Tab Viewport
        Box(modifier = Modifier.weight(1f)) {
            if (activeTab.rendererCrashed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = SignalAmber,
                                modifier = Modifier.size(36.dp),
                            )
                            Text("Tab renderer reset", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "This tab's renderer stopped unexpectedly. Your other tabs, profile, and proxy remain intact.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = {
                                    updateTab(activeTab.id) {
                                        it.copy(
                                            rendererCrashed = false,
                                            rendererRestartKey = it.rendererRestartKey + 1,
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("renderer_reload_btn"),
                            ) {
                                Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reload Tab")
                            }
                        }
                    }
                }
            } else if (sessionReady) {
                key(profile.id, activeTab.id, activeTab.rendererRestartKey) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val existing = webViews[activeTab.id]
                            if (existing != null) {
                                (existing.parent as? ViewGroup)?.removeView(existing)
                                existing.resumeTimers()
                                existing.onResume()
                                existing
                            } else {
                                createStealthWebView(
                                    ctx = ctx,
                                    tabId = activeTab.id,
                                    desktopMode = activeTab.desktopMode,
                                    startTarget = activeTab.url.ifBlank { VeilUrls.LAB_URL },
                                ).also {
                                    it.resumeTimers()
                                    webViews[activeTab.id] = it
                                }
                            }
                        },
                        update = { view ->
                            view.settings.userAgentString = profile.userAgent
                            view.settings.useWideViewPort = activeTab.desktopMode
                            view.settings.loadWithOverviewMode = activeTab.desktopMode
                            view.settings.javaScriptCanOpenWindowsAutomatically = !settings.blockPopups
                        },
                        onRelease = { view ->
                            // Detach only when switching tabs; actual destroy runs on tab close / screen exit
                            runCatching {
                                view.onPause()
                                (view.parent as? ViewGroup)?.removeView(view)
                            }
                        },
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Initializing isolated stealth session...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Bottom Chrome-Style Stealth Bar with Tab Switcher
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { webViews[activeTab.id]?.goBack() },
                    enabled = activeTab.canGoBack,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }

                IconButton(
                    onClick = { webViews[activeTab.id]?.goForward() },
                    enabled = activeTab.canGoForward,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward")
                }

                IconButton(
                    onClick = { navigateActiveTab(VeilUrls.LAB_URL) },
                    modifier = Modifier.testTag("browser_home_lab_btn"),
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = "Fingerprint Lab")
                }

                IconButton(
                    onClick = {
                        val nextDesktop = !activeTab.desktopMode
                        updateTab(activeTab.id) { it.copy(desktopMode = nextDesktop) }
                        webViews[activeTab.id]?.let { wv ->
                            wv.settings.useWideViewPort = nextDesktop
                            wv.settings.loadWithOverviewMode = nextDesktop
                            wv.reload()
                        }
                    },
                    modifier = Modifier.testTag("browser_desktop_toggle_btn"),
                ) {
                    Icon(
                        if (activeTab.desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.PhoneAndroid,
                        contentDescription = "Toggle viewport mode",
                        tint = if (activeTab.desktopMode) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                TabCounterButton(
                    tabCount = tabs.size,
                    onClick = { showTabSwitcher = true },
                )

                // Profile Identity Pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .clickable { showInspectorSheet = true }
                        .testTag("browser_inspector_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = "Identity inspector",
                            tint = if (proxy != null) proxyStatusColor(proxy) else ElectricMint,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = profile.name.take(8),
                            style = MonoBadgeStyle,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (showTabSwitcher) {
        ModalBottomSheet(
            onDismissRequest = { showTabSwitcher = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            BrowserTabSwitcherSheet(
                tabs = tabs,
                activeTabId = activeTab.id,
                accentColor = accent,
                onSelectTab = { id ->
                    activeTabId = id
                    showTabSwitcher = false
                },
                onNewTab = { url -> openNewTab(url) },
                onCloseTab = { id -> closeTab(id) },
                onCloseOtherTabs = { closeOtherTabs() },
            )
        }
    }

    if (showInspectorSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInspectorSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            IdentityInspectorSheet(
                profile = profile,
                proxy = proxy,
                onSelectBookmark = { url ->
                    showInspectorSheet = false
                    navigateActiveTab(url)
                },
                onOpenBookmarkInNewTab = { url ->
                    showInspectorSheet = false
                    openNewTab(url)
                },
                onRotateSeeds = {
                    onRotateSeeds(profile.id)
                    showInspectorSheet = false
                },
                onClearSession = {
                    onClearSession(profile.id)
                    scope.launch {
                        CookieIsolationManager.clearLiveSession(webViews[activeTab.id], clearCache = true)
                        navigateActiveTab(VeilUrls.LAB_URL)
                    }
                    showInspectorSheet = false
                },
                onEditProfile = {
                    showInspectorSheet = false
                    onEditProfile(profile.id)
                },
            )
        }
    }
}

@Composable
private fun IdentityInspectorSheet(
    profile: BrowserProfile,
    proxy: ProxyConfig?,
    onSelectBookmark: (String) -> Unit,
    onOpenBookmarkInNewTab: (String) -> Unit,
    onRotateSeeds: () -> Unit,
    onClearSession: () -> Unit,
    onEditProfile: () -> Unit,
) {
    val accent = ProfileAccentColors[profile.accentIndex.mod(ProfileAccentColors.size)]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceIconBadge(profile.deviceCategory, accent, sizeDp = 46)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(profile.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${profile.deviceName} • ${profile.realismScore}% Realism",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricMint,
                )
            }
            StatusPill(
                label = if (proxy != null) proxy.type.label else "DIRECT",
                color = if (proxy != null) proxyStatusColor(proxy) else SignalAmber,
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Proxy: ${proxy?.proxyRuleUri ?: "Direct device network"}", style = MonoBodyStyle)
                Text("Canvas Seed: ${profile.shortCanvasHash} • WebRTC: ${profile.webRtcMode.label}", style = MonoBodyStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("GPU: ${profile.webglRenderer}", style = MonoBodyStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("TZ/Locale: ${profile.timezone} • ${profile.language}", style = MonoBodyStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text("QUICK JUMP (CURRENT TAB)", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VeilUrls.quickBookmarks.take(3).forEach { (label, url) ->
                OutlinedButton(
                    onClick = { onSelectBookmark(url) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(label.substringBefore(" "), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Text("OPEN IN NEW TAB", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VeilUrls.quickBookmarks.drop(3).take(3).forEach { (label, url) ->
                OutlinedButton(
                    onClick = { onOpenBookmarkInNewTab(url) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(label.substringBefore(" "), maxLines = 1, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onRotateSeeds, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Rotate")
            }
            OutlinedButton(onClick = onClearSession, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Wipe")
            }
            Button(onClick = onEditProfile, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Edit")
            }
        }
    }
}
