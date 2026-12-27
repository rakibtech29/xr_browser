package com.rakibtech.xrbrowser.engine

import androidx.webkit.ProxyConfig as WebKitProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogCategory
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicLong

object WebViewProxyManager {
    private var bridge: LocalProxyBridge? = null
    private val sessionCounter = AtomicLong(0L)

    @Volatile
    private var activeSessionToken: Long = 0L

    data class ApplyResult(
        val applied: Boolean,
        val message: String,
        val sessionToken: Long = 0L,
    )

    fun applyProxy(
        proxy: ProxyConfig?,
        executor: Executor = Executor { command -> command.run() },
        profileName: String? = null,
        onBridgeError: ((String) -> Unit)? = null,
        onComplete: (ApplyResult) -> Unit = {},
    ): Long {
        val token = sessionCounter.incrementAndGet()
        activeSessionToken = token

        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            stopBridge()
            val msg = if (proxy == null) "Direct mode" else "Proxy override unsupported on this WebView"
            if (proxy != null) {
                ConnectionLogStore.error(
                    category = LogCategory.PROXY,
                    title = "WebView proxy override unsupported",
                    detail = msg,
                    profileName = profileName,
                )
            }
            onComplete(ApplyResult(applied = false, message = msg, sessionToken = token))
            return token
        }

        val controller = ProxyController.getInstance()
        if (proxy == null) {
            stopBridge()
            ConnectionLogStore.warn(
                category = LogCategory.PROXY,
                title = "Direct connection active",
                detail = "No proxy assigned — sites will see your device IP",
                profileName = profileName,
            )
            runCatching {
                controller.clearProxyOverride(executor) {
                    if (activeSessionToken == token) {
                        onComplete(ApplyResult(applied = true, message = "Direct connection active", sessionToken = token))
                    }
                }
            }.onFailure { err ->
                if (activeSessionToken == token) {
                    onComplete(
                        ApplyResult(
                            applied = false,
                            message = err.localizedMessage ?: "Failed to clear proxy",
                            sessionToken = token,
                        ),
                    )
                }
            }
            return token
        }

        // Route WebView through our loopback authenticated bridge so HTTP/HTTPS CONNECT auth
        // and RFC 1929 SOCKS5 auth both work reliably without Chromium 407 tunnel failures.
        val localPort = runCatching {
            val activeBridge = bridge ?: LocalProxyBridge().also { bridge = it }
            activeBridge.onError = { msg ->
                if (activeSessionToken == token) {
                    onBridgeError?.invoke(msg)
                }
            }
            activeBridge.start(proxy, profileName = profileName)
        }.getOrElse { err ->
            val msg = err.localizedMessage ?: "Failed to start local proxy bridge"
            ConnectionLogStore.error(
                category = LogCategory.PROXY,
                title = "Local bridge failed to start",
                detail = msg,
                targetHost = proxy.host,
                profileName = profileName,
            )
            onComplete(ApplyResult(applied = false, message = msg, sessionToken = token))
            return token
        }

        runCatching {
            val strictConfig = WebKitProxyConfig.Builder()
                .addProxyRule("http://127.0.0.1:$localPort")
                .addBypassRule("veil.local")
                .addBypassRule("localhost")
                .addBypassRule("127.0.0.1")
                .build()
            controller.setProxyOverride(strictConfig, executor) {
                if (activeSessionToken == token) {
                    ConnectionLogStore.ok(
                        category = LogCategory.PROXY,
                        title = "Proxy override applied",
                        detail = "WebView → 127.0.0.1:$localPort → ${proxy.type.label} ${proxy.host}:${proxy.port}",
                        targetHost = proxy.host,
                        profileName = profileName,
                    )
                    onComplete(
                        ApplyResult(
                            applied = true,
                            message = "Routing via ${proxy.type.label} ${proxy.host}:${proxy.port}",
                            sessionToken = token,
                        ),
                    )
                }
            }
        }.onFailure { err ->
            if (activeSessionToken == token) {
                stopBridge()
                val msg = err.localizedMessage ?: "Unable to apply proxy rule"
                ConnectionLogStore.error(
                    category = LogCategory.PROXY,
                    title = "setProxyOverride failed",
                    detail = msg,
                    targetHost = proxy.host,
                    profileName = profileName,
                )
                onComplete(ApplyResult(applied = false, message = msg, sessionToken = token))
            }
        }
        return token
    }

    /** Clears the proxy only if [expectedToken] matches the currently active session (prevents stale onDispose races). */
    fun clearProxy(
        executor: Executor = Executor { command -> command.run() },
        expectedToken: Long? = null,
    ) {
        if (expectedToken != null && expectedToken != activeSessionToken) {
            return
        }
        activeSessionToken = sessionCounter.incrementAndGet()
        stopBridge()
        if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            runCatching {
                ProxyController.getInstance().clearProxyOverride(executor) {}
            }
        }
    }

    private fun stopBridge() {
        runCatching { bridge?.stop() }
        bridge = null
    }
}
