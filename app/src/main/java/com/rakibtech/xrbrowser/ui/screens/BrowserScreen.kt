package com.rakibtech.xrbrowser.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.net.http.SslError
import android.webkit.ConsoleMessage
import com.rakibtech.xrbrowser.BuildConfig
import org.json.JSONTokener
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.rememberUpdatedState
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
import java.util.concurrent.atomic.AtomicBoolean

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
    val assignedProxy = profileWithProxy?.proxy
    // Tools panel toggle: lets the running session bypass its assigned proxy.
    var proxyEnabled by remember(profile?.id) { mutableStateOf(true) }
    val proxy = if (proxyEnabled) assignedProxy else null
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
    var showZoomBar by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var showScrollToTop by remember(activeTab.id) { mutableStateOf(false) }
    var activeContextMenuTarget by remember { mutableStateOf<WebContextMenuTarget?>(null) }
    var noticeBanner by remember { mutableStateOf<BrowserBanner?>(null) }
    var lastBridgeError by remember(profile.id, proxy?.id, proxy?.type) { mutableStateOf<String?>(null) }
    var lastFrameFailed by remember(profile.id) { mutableStateOf(false) }
    var proxySessionToken by remember(profile.id) { mutableStateOf<Long?>(null) }
    var sessionReady by remember(profile.id, proxy?.id, proxy?.type) { mutableStateOf(false) }
    val consoleLogThrottle = remember(profile.id) { mutableMapOf<String, Long>() }
    val stagingWebViews = remember(profile.id) { mutableListOf<WebView>() }
    val latestBlockPopups by rememberUpdatedState(settings.blockPopups)
    val latestActiveTabId by rememberUpdatedState(activeTab.id)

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

    fun showActionBanner(banner: BrowserBanner, autoDismissMs: Long = 5500L) {
        noticeBanner = banner
        scope.launch {
            delay(autoDismissMs)
            if (noticeBanner === banner) noticeBanner = null
        }
    }

    fun showTransientBanner(msg: String) {
        showActionBanner(BrowserBanner(message = msg), autoDismissMs = 2800L)
    }

    fun copyToClipboard(label: String, value: String) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
            showTransientBanner(label)
        }.onFailure {
            showTransientBanner("Could not copy to clipboard")
        }
    }

    fun shareUrl(url: String) {
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share link"))
        }.onFailure {
            showTransientBanner("No app available to share")
        }
    }

    fun launchExternalUri(uriString: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriString)))
        }.onFailure {
            showTransientBanner("No app found to open this link")
        }
    }

    fun enqueueDownload(
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
    ) {
        if (!isHttpUrl(url)) {
            showTransientBanner("Only HTTP/HTTPS downloads are supported")
            return
        }
        runCatching {
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                .ifBlank { "download_${System.currentTimeMillis()}" }
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(fileName)
                setDescription("Downloading via XR Browser")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                if (!mimeType.isNullOrBlank()) {
                    setMimeType(mimeType)
                }
                addRequestHeader("User-Agent", userAgent ?: profile.userAgent)
                runCatching { CookieManager.getInstance().getCookie(url) }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { addRequestHeader("Cookie", it) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                } else {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            ConnectionLogStore.info(
                category = LogCategory.BROWSER,
                title = "Download queued: $fileName",
                detail = url,
                targetHost = runCatching { Uri.parse(url).host }.getOrNull(),
                profileName = profile.name,
            )
            showTransientBanner("Downloading $fileName")
        }.onFailure { err ->
            ConnectionLogStore.error(
                category = LogCategory.BROWSER,
                title = "Download failed",
                detail = err.message ?: "Unable to queue download",
                profileName = profile.name,
            )
            showTransientBanner("Download failed: ${err.message ?: "error"}")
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
        scheduleSafeDestroyWebView(removed)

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

    var openNewTabImpl: ((String, Boolean) -> Unit)? = null

    fun openNewTab(rawUrl: String, inBackground: Boolean = false) {
        openNewTabImpl?.invoke(rawUrl, inBackground)
    }

    fun showBlockedPopupBanner(url: String) {
        val host = displayHostForUrl(url)
        ConnectionLogStore.warn(
            category = LogCategory.BROWSER,
            title = "Pop-up blocked: $host",
            detail = url,
            targetHost = host,
            profileName = profile.name,
        )
        showActionBanner(
            BrowserBanner(
                message = "Pop-up blocked: $host",
                actionLabel = "Open",
                onAction = {
                    noticeBanner = null
                    openNewTab(url, inBackground = false)
                },
                secondaryActionLabel = "BG Tab",
                onSecondaryAction = {
                    noticeBanner = null
                    openNewTab(url, inBackground = true)
                },
            ),
            autoDismissMs = 7000L,
        )
    }

    fun captureBlockedPopupUrl(
        ctx: Context,
        transport: WebView.WebViewTransport,
        resultMsg: Message,
    ) {
        val handled = AtomicBoolean(false)
        val mainHandler = Handler(Looper.getMainLooper())
        lateinit var staging: WebView

        fun cleanupStaging() {
            mainHandler.post {
                if (stagingWebViews.remove(staging)) {
                    scheduleSafeDestroyWebView(staging, delayMs = 250L)
                }
            }
        }

        staging = WebView(ctx).apply {
            val stagingView = this
            stagingView.settings.javaScriptEnabled = true
            stagingView.settings.domStorageEnabled = false
            stagingView.settings.javaScriptCanOpenWindowsAutomatically = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString() ?: return true
                    if (isOpenableWebUrl(url) && handled.compareAndSet(false, true)) {
                        view?.stopLoading()
                        showBlockedPopupBanner(url)
                        cleanupStaging()
                    }
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    if (isOpenableWebUrl(url) && handled.compareAndSet(false, true)) {
                        view?.stopLoading()
                        showBlockedPopupBanner(url!!)
                        cleanupStaging()
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                ): Boolean {
                    cleanupStaging()
                    return true
                }
            }
        }
        stagingWebViews.add(staging)
        transport.webView = staging
        resultMsg.sendToTarget()
        mainHandler.postDelayed({
            if (handled.compareAndSet(false, true)) {
                cleanupStaging()
                showTransientBanner("Blocked unsolicited pop-up")
            }
        }, 4000L)
    }

    fun closeOtherTabs() {
        val keep = activeTabId
        val toRemove = tabs.filter { it.id != keep }.map { it.id }
        toRemove.forEach { id ->
            scheduleSafeDestroyWebView(webViews.remove(id))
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

    fun adjustActiveZoom(delta: Int) {
        val next = (activeTab.zoomPercent + delta).coerceIn(MIN_ZOOM_PERCENT, MAX_ZOOM_PERCENT)
        updateTab(activeTab.id) { it.copy(zoomPercent = next) }
        webViews[activeTab.id]?.let { wv ->
            runCatching {
                wv.settings.textZoom = next
            }
        }
    }

    fun resetActiveZoom() {
        updateTab(activeTab.id) { it.copy(zoomPercent = 100) }
        webViews[activeTab.id]?.let { wv ->
            runCatching {
                wv.settings.textZoom = 100
                var steps = 0
                while (wv.zoomOut() && steps < 12) {
                    steps++
                }
            }
        }
    }

    fun scrollActivePageToTop() {
        webViews[activeTab.id]?.let { wv ->
            runCatching {
                wv.evaluateJavascript("window.scrollTo({top: 0, behavior: 'smooth'});", null)
                wv.postDelayed({ wv.scrollTo(0, 0) }, 220L)
            }
        }
    }

    fun scrollActivePageToBottom() {
        webViews[activeTab.id]?.let { wv ->
            runCatching {
                wv.evaluateJavascript(
                    "window.scrollTo({top: Math.max(document.body?.scrollHeight || 0, document.documentElement?.scrollHeight || 0), behavior: 'smooth'});",
                    null,
                )
                wv.postDelayed({ wv.pageDown(true) }, 220L)
            }
        }
    }

    fun createStealthWebView(
        ctx: Context,
        tabId: String,
        desktopMode: Boolean,
        startTarget: String?,
    ): WebView {
        val hasDocumentStart = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        val initialZoom = tabs.firstOrNull { it.id == tabId }?.zoomPercent ?: 100
        // Desktop toggle: present the matching desktop/mobile variant of this profile.
        val tabProfile = FingerprintScriptBuilder.profileForDesktopMode(profile, desktopMode)
        val tabInjectionScript = if (tabProfile === profile) {
            injectionScript
        } else {
            FingerprintScriptBuilder.buildInjectionScript(tabProfile)
        }
        return WebView(ctx).apply {
            val webView = this
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isLongClickable = true
            isHapticFeedbackEnabled = true
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = true
            isScrollbarFadingEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            isNestedScrollingEnabled = true
            setOnScrollChangeListener { _, _, scrollY, _, _ ->
                if (tabId == latestActiveTabId) {
                    val shouldShow = scrollY > 280
                    if (showScrollToTop != shouldShow) {
                        showScrollToTop = shouldShow
                    }
                }
            }
            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                @Suppress("DEPRECATION")
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                textZoom = initialZoom
                userAgentString = FingerprintScriptBuilder.sanitizeUserAgent(tabProfile.userAgent)
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportMultipleWindows(true)
                // Always deliver window.open/target=_blank to onCreateWindow so our popup policy handles & offers Open/BG buttons
                javaScriptCanOpenWindowsAutomatically = true
            }

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                enqueueDownload(
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimetype,
                )
            }

            setOnLongClickListener { v ->
                val wv = v as? WebView ?: return@setOnLongClickListener false
                val hit = wv.hitTestResult
                val hitType = hit.type
                val hitExtra = hit.extra
                when (hitType) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                    WebView.HitTestResult.IMAGE_TYPE,
                    -> {
                        val resultHandler = Handler(Looper.getMainLooper()) { resultMsg ->
                            val data = resultMsg.data
                            val hrefUrl = data.getString("url")
                            val imageSrc = data.getString("src")
                            val nodeTitle = data.getString("title")
                            val resolved = resolveContextMenuTarget(
                                hitType = hitType,
                                hitExtra = hitExtra,
                                hrefUrl = hrefUrl,
                                imageSrc = imageSrc,
                                title = nodeTitle,
                            )
                            if (resolved != null) {
                                wv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                activeContextMenuTarget = resolved
                            }
                            true
                        }
                        wv.requestFocusNodeHref(Message.obtain(resultHandler))
                        true
                    }
                    WebView.HitTestResult.EMAIL_TYPE,
                    WebView.HitTestResult.PHONE_TYPE,
                    WebView.HitTestResult.GEO_TYPE,
                    -> {
                        val resolved = resolveContextMenuTarget(
                            hitType = hitType,
                            hitExtra = hitExtra,
                            hrefUrl = null,
                            imageSrc = null,
                            title = null,
                        )
                        if (resolved != null) {
                            wv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            activeContextMenuTarget = resolved
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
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
                        tabInjectionScript,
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
                    val isBlank = url.isNullOrBlank() || url == "about:blank"
                    updateTab(tabId) {
                        val displayUrl = when {
                            url == "https://veil.local/lab" -> VeilUrls.LAB_URL
                            isBlank -> it.url.ifBlank { "" }
                            else -> url
                        }
                        it.copy(
                            isLoading = true,
                            url = displayUrl,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false,
                        )
                    }
                    if (!hasDocumentStart) {
                        view?.evaluateJavascript(tabInjectionScript, null)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!lastFrameFailed && url != null && url.startsWith("http")) {
                        lastBridgeError = null
                        val currentMsg = noticeBanner?.message.orEmpty()
                        if (currentMsg.startsWith("Proxy ") || currentMsg.startsWith("Load error:")) {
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
                        view?.evaluateJavascript(tabInjectionScript, null)
                    }
                    if (url != null && url.startsWith("http") && url != "https://veil.local/lab") {
                        val host = runCatching { Uri.parse(url).host.orEmpty().lowercase() }.getOrDefault("")
                        val isMetaSite = host.contains("facebook.com") ||
                            host.contains("fb.com") ||
                            host.contains("instagram.com") ||
                            host.contains("messenger.com")
                        val extraMetaCss = if (isMetaSite) {
                            """
                            html, body {
                                overflow-y: auto !important;
                                height: auto !important;
                                min-height: 100% !important;
                                -webkit-overflow-scrolling: touch !important;
                            }
                            [data-cookiebanner], [role="dialog"], [aria-modal="true"] {
                                padding-bottom: 92px !important;
                            }
                            """
                        } else {
                            ""
                        }
                        val modalScrollFixJs = """
                            (function() {
                                if (document.getElementById('__xr_modal_scroll_fix')) return;
                                var st = document.createElement('style');
                                st.id = '__xr_modal_scroll_fix';
                                st.textContent = `
                                    [role="dialog"], [aria-modal="true"], [data-cookiebanner] {
                                        max-height: 100vh !important;
                                        max-height: 100dvh !important;
                                        overflow-y: auto !important;
                                        -webkit-overflow-scrolling: touch !important;
                                        box-sizing: border-box !important;
                                    }
                                    [role="dialog"] > div, [aria-modal="true"] > div {
                                        max-height: 100vh !important;
                                        max-height: 100dvh !important;
                                        overflow-y: auto !important;
                                        -webkit-overflow-scrolling: touch !important;
                                    }
                                    $extraMetaCss
                                `;
                                (document.head || document.documentElement).appendChild(st);
                            })();
                        """.trimIndent()
                        view?.evaluateJavascript(modalScrollFixJs, null)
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
                        noticeBanner = BrowserBanner(message = hint)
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
                    val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && detail != null) {
                        detail.didCrash()
                    } else {
                        true
                    }
                    ConnectionLogStore.error(
                        category = LogCategory.BROWSER,
                        title = if (didCrash) "WebView renderer crashed" else "WebView renderer terminated by OS",
                        detail = if (didCrash) {
                            "didCrash=true — tap Reload Tab to recover"
                        } else {
                            "didCrash=false (low memory / SIGKILL) — tap Reload Tab to recover"
                        },
                        profileName = profile.name,
                    )
                    webViews.remove(tabId)
                    updateTab(tabId) { it.copy(isLoading = false, rendererCrashed = true) }
                    // Defer destruction outside the WebView callback to avoid aborting Chromium IPC
                    scheduleSafeDestroyWebView(view, delayMs = 100L)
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
                    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                    if (!isUserGesture && latestBlockPopups) {
                        val hitUrl = view?.hitTestResult?.extra?.takeIf { isOpenableWebUrl(it) }
                        if (hitUrl != null) {
                            showBlockedPopupBanner(hitUrl)
                            return false
                        }
                        captureBlockedPopupUrl(ctx, transport, resultMsg)
                        return true
                    }
                    if (tabs.size >= MAX_BROWSER_TABS) {
                        showTransientBanner("Tab limit reached ($MAX_BROWSER_TABS)")
                        return false
                    }
                    val popupTab = BrowserTab(
                        title = if (isDialog) "New Window" else "New Tab",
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
                    popupWebView.resumeTimers()
                    popupWebView.onResume()
                    webViews[popupTab.id] = popupWebView
                    tabs.add(popupTab)
                    activeTabId = popupTab.id
                    transport.webView = popupWebView
                    resultMsg.sendToTarget()
                    ConnectionLogStore.info(
                        category = LogCategory.BROWSER,
                        title = if (isDialog) "New window opened by site" else "New tab opened by site",
                        detail = if (isUserGesture) "User-initiated link/window" else "Auto/redirect (pop-ups allowed)",
                        profileName = profile.name,
                    )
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

    openNewTabImpl = { rawUrl, inBackground ->
        if (tabs.size >= MAX_BROWSER_TABS) {
            showTransientBanner("Maximum $MAX_BROWSER_TABS tabs reached")
        } else {
            val target = normalizeUrlOrSearch(rawUrl)
            val newTab = BrowserTab(
                title = if (target == VeilUrls.LAB_URL) "Fingerprint Lab" else displayHostForUrl(target),
                url = target,
                isLoading = target != VeilUrls.LAB_URL,
                desktopMode = profile.isDesktop,
            )
            if (inBackground) {
                val bgWebView = createStealthWebView(
                    ctx = context,
                    tabId = newTab.id,
                    desktopMode = profile.isDesktop,
                    startTarget = target,
                )
                bgWebView.resumeTimers()
                bgWebView.onResume()
                webViews[newTab.id] = bgWebView
                tabs.add(newTab)
                ConnectionLogStore.info(
                    category = LogCategory.BROWSER,
                    title = "Background tab opened: ${newTab.displayHost}",
                    detail = target,
                    targetHost = newTab.displayHost,
                    profileName = profile.name,
                )
                showActionBanner(
                    BrowserBanner(
                        message = "Opened in background · ${newTab.displayHost}",
                        actionLabel = "Switch",
                        onAction = {
                            activeTabId = newTab.id
                            noticeBanner = null
                        },
                    ),
                    autoDismissMs = 5500L,
                )
            } else {
                tabs.add(newTab)
                activeTabId = newTab.id
                addressText = target
                showTabSwitcher = false
            }
        }
    }

    LaunchedEffect(activeTab.id, activeTab.url) {
        if (activeTab.url.isNotBlank()) {
            addressText = activeTab.url
        }
    }

    LaunchedEffect(activeTab.id, tabs.size, tabs.count { it.isLoading }) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            webViews.forEach { (id, wv) ->
                val tabLoading = tabs.firstOrNull { it.id == id }?.isLoading == true
                runCatching {
                    if (id == activeTab.id || tabLoading) {
                        // Never mark the shared WebView renderer as WAIVED while active or loading
                        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
                    } else {
                        wv.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, false)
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
                        noticeBanner = BrowserBanner(
                            message = "Proxy (${proxy.type.label} ${proxy.host}:${proxy.port}): $errMsg",
                        )
                    }
                }
            },
        ) { result ->
            if (proxy != null && !result.applied) {
                noticeBanner = BrowserBanner(message = result.message)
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
            val viewsToDestroy = webViews.values.toList() + stagingWebViews.toList()
            webViews.clear()
            stagingWebViews.clear()
            // Defer destruction to next main-loop tick so AndroidView finishes detaching first
            Handler(Looper.getMainLooper()).post {
                viewsToDestroy.forEach { safeDestroyWebView(it) }
            }
        }
    }

    fun toggleDesktopMode() {
        // The user agent and the fingerprint script are fixed when a WebView is
        // created, so switching modes rebuilds this tab's WebView on the same URL.
        val nextDesktop = !activeTab.desktopMode
        val tabId = activeTab.id
        val oldView = webViews.remove(tabId)
        val currentUrl = runCatching { oldView?.url }.getOrNull()
            ?.takeIf { it.startsWith("http") && it != "https://veil.local/lab" }
        updateTab(tabId) {
            it.copy(
                desktopMode = nextDesktop,
                url = currentUrl ?: it.url,
                isLoading = false,
                rendererRestartKey = it.rendererRestartKey + 1,
            )
        }
        scheduleSafeDestroyWebView(oldView)
    }

    fun reloadOrStopActiveTab() {
        val wv = webViews[activeTab.id]
        if (activeTab.isLoading) {
            wv?.stopLoading()
        } else if (activeTab.url == VeilUrls.LAB_URL && wv != null) {
            loadTargetInWebView(wv, VeilUrls.LAB_URL)
        } else {
            wv?.reload()
        }
    }

    fun copyPageInfo() {
        val wv = webViews[activeTab.id] ?: return
        val nativeInfo = "app=" + BuildConfig.VERSION_NAME +
            " view=" + wv.width + "x" + wv.height + "px" +
            " density=" + wv.resources.displayMetrics.density +
            " contentHeight=" + wv.contentHeight +
            " viewScrollY=" + wv.scrollY +
            " desktopMode=" + activeTab.desktopMode +
            " textZoom=" + activeTab.zoomPercent +
            " profile=" + profile.deviceName
        wv.evaluateJavascript(PAGE_INFO_JS) { raw ->
            val pageInfo = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull() ?: raw.orEmpty()
            copyToClipboard("Page info copied", nativeInfo + "\n" + pageInfo)
        }
    }

    BackHandler {
        val currentWv = webViews[activeTab.id]
        when {
            activeContextMenuTarget != null -> activeContextMenuTarget = null
            showZoomBar -> showZoomBar = false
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
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Chrome-style toolbar: home, address pill, tools, tab switcher, overflow menu
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { navigateActiveTab(VeilUrls.LAB_URL) },
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("browser_home_lab_btn"),
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = "Home")
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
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
                    onClick = { showToolsDialog = true },
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("browser_tools_btn"),
                ) {
                    Icon(Icons.Rounded.Build, contentDescription = "Tools", modifier = Modifier.size(20.dp))
                }

                TabCounterButton(
                    tabCount = tabs.size,
                    onClick = { showTabSwitcher = true },
                    modifier = Modifier.size(42.dp),
                )

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("browser_menu_btn"),
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Menu")
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            IconButton(
                                onClick = {
                                    showOverflowMenu = false
                                    webViews[activeTab.id]?.goBack()
                                },
                                enabled = activeTab.canGoBack,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                            IconButton(
                                onClick = {
                                    showOverflowMenu = false
                                    webViews[activeTab.id]?.goForward()
                                },
                                enabled = activeTab.canGoForward,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward")
                            }
                            IconButton(
                                onClick = {
                                    showOverflowMenu = false
                                    reloadOrStopActiveTab()
                                },
                                modifier = Modifier.testTag("browser_reload_btn"),
                            ) {
                                Icon(
                                    if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = if (activeTab.isLoading) "Stop" else "Reload",
                                )
                            }
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("New tab") },
                            onClick = {
                                showOverflowMenu = false
                                openNewTab(VeilUrls.LAB_URL)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Desktop site") },
                            trailingIcon = { Checkbox(checked = activeTab.desktopMode, onCheckedChange = null) },
                            onClick = {
                                showOverflowMenu = false
                                toggleDesktopMode()
                            },
                            modifier = Modifier.testTag("browser_desktop_toggle_btn"),
                        )
                        DropdownMenuItem(
                            text = { Text("Tools") },
                            onClick = {
                                showOverflowMenu = false
                                showToolsDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Zoom") },
                            onClick = {
                                showOverflowMenu = false
                                showZoomBar = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Profile: " + profile.name.take(18)) },
                            onClick = {
                                showOverflowMenu = false
                                showInspectorSheet = true
                            },
                            modifier = Modifier.testTag("browser_inspector_pill"),
                        )
                        DropdownMenuItem(
                            text = { Text("Copy page info") },
                            onClick = {
                                showOverflowMenu = false
                                copyPageInfo()
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Close browser") },
                            onClick = {
                                showOverflowMenu = false
                                onClose()
                            },
                            modifier = Modifier.testTag("browser_close_btn"),
                        )
                    }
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

        noticeBanner?.let { banner ->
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
                        text = banner.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    )
                    if (banner.actionLabel != null && banner.onAction != null) {
                        TextButton(
                            onClick = banner.onAction,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("banner_primary_action_btn"),
                        ) {
                            Text(
                                text = banner.actionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricMint,
                            )
                        }
                    }
                    if (banner.secondaryActionLabel != null && banner.onSecondaryAction != null) {
                        TextButton(
                            onClick = banner.onSecondaryAction,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("banner_secondary_action_btn"),
                        ) {
                            Text(
                                text = banner.secondaryActionLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = CyberCyan,
                            )
                        }
                    }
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
                            view.settings.userAgentString = FingerprintScriptBuilder.sanitizeUserAgent(
                                FingerprintScriptBuilder.profileForDesktopMode(profile, activeTab.desktopMode).userAgent,
                            )
                            view.settings.useWideViewPort = true
                            view.settings.loadWithOverviewMode = true
                            view.settings.textZoom = activeTab.zoomPercent
                            view.settings.javaScriptCanOpenWindowsAutomatically = true
                        },
                        onRelease = { view ->
                            // Detach only when switching tabs; keep loading background tabs active
                            runCatching {
                                val stillLoading = tabs.firstOrNull { webViews[it.id] === view }?.isLoading == true
                                if (!stillLoading) {
                                    view.onPause()
                                }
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

            if (sessionReady && !activeTab.rendererCrashed && showZoomBar) {
                BrowserViewportControlsOverlay(
                    zoomPercent = activeTab.zoomPercent,
                    expanded = showZoomBar,
                    showScrollToTop = showScrollToTop,
                    accentColor = accent,
                    onToggleExpanded = { showZoomBar = !showZoomBar },
                    onZoomOut = { adjustActiveZoom(-ZOOM_STEP_PERCENT) },
                    onZoomReset = { resetActiveZoom() },
                    onZoomIn = { adjustActiveZoom(ZOOM_STEP_PERCENT) },
                    onScrollTop = { scrollActivePageToTop() },
                    onScrollBottom = { scrollActivePageToBottom() },
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
        }
    }

    if (showToolsDialog) {
        FakeProfileDialog(
            proxyLabel = assignedProxy?.let { it.type.label + " " + it.host + ":" + it.port },
            proxyEnabled = proxyEnabled,
            onProxyEnabledChange = { enabled ->
                proxyEnabled = enabled
                showTransientBanner(if (enabled) "Proxy on" else "Proxy off: using your real IP")
            },
            onCopy = { label, value -> copyToClipboard("$label copied", value) },
            onDismiss = { showToolsDialog = false },
        )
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
                zoomPercent = activeTab.zoomPercent,
                onZoomOut = { adjustActiveZoom(-ZOOM_STEP_PERCENT) },
                onZoomReset = { resetActiveZoom() },
                onZoomIn = { adjustActiveZoom(ZOOM_STEP_PERCENT) },
                onScrollTop = {
                    showInspectorSheet = false
                    scrollActivePageToTop()
                },
                onScrollBottom = {
                    showInspectorSheet = false
                    scrollActivePageToBottom()
                },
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

    activeContextMenuTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { activeContextMenuTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            BrowserContextMenuSheet(
                target = target,
                accentColor = accent,
                canOpenMoreTabs = tabs.size < MAX_BROWSER_TABS,
                onOpenInNewTab = { url ->
                    activeContextMenuTarget = null
                    openNewTab(url, inBackground = false)
                },
                onOpenInBackgroundTab = { url ->
                    activeContextMenuTarget = null
                    openNewTab(url, inBackground = true)
                },
                onCopyText = { label, value ->
                    activeContextMenuTarget = null
                    copyToClipboard(label, value)
                },
                onShareUrl = { url ->
                    activeContextMenuTarget = null
                    shareUrl(url)
                },
                onDownloadUrl = { url ->
                    activeContextMenuTarget = null
                    enqueueDownload(url = url)
                },
                onLaunchExternal = { uriString ->
                    activeContextMenuTarget = null
                    launchExternalUri(uriString)
                },
            )
        }
    }
}

@Composable
private fun IdentityInspectorSheet(
    profile: BrowserProfile,
    proxy: ProxyConfig?,
    zoomPercent: Int,
    onZoomOut: () -> Unit,
    onZoomReset: () -> Unit,
    onZoomIn: () -> Unit,
    onScrollTop: () -> Unit,
    onScrollBottom: () -> Unit,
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

        ViewportZoomScrollCard(
            zoomPercent = zoomPercent,
            onZoomOut = onZoomOut,
            onZoomReset = onZoomReset,
            onZoomIn = onZoomIn,
            onScrollTop = onScrollTop,
            onScrollBottom = onScrollBottom,
        )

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
