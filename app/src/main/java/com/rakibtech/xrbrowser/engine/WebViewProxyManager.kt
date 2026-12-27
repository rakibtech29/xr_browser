package com.rakibtech.xrbrowser.engine

import androidx.webkit.ProxyConfig as WebKitProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import java.util.concurrent.Executor

object WebViewProxyManager {
    private var bridge: LocalProxyBridge? = null

    data class ApplyResult(
        val applied: Boolean,
        val message: String,
    )

    fun applyProxy(
        proxy: ProxyConfig?,
        executor: Executor = Executor { command -> command.run() },
        onComplete: (ApplyResult) -> Unit = {},
    ) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            stopBridge()
            onComplete(
                ApplyResult(
                    applied = false,
                    message = if (proxy == null) "Direct mode" else "Proxy override unsupported on this WebView",
                ),
            )
            return
        }

        val controller = ProxyController.getInstance()
        if (proxy == null) {
            stopBridge()
            runCatching {
                controller.clearProxyOverride(executor) {
                    onComplete(ApplyResult(applied = true, message = "Direct connection active"))
                }
            }.onFailure { err ->
                onComplete(ApplyResult(applied = false, message = err.localizedMessage ?: "Failed to clear proxy"))
            }
            return
        }

        // Route WebView through our loopback authenticated bridge so HTTP/HTTPS CONNECT auth
        // and RFC 1929 SOCKS5 auth both work reliably without Chromium 407 tunnel failures.
        val localPort = runCatching {
            val activeBridge = bridge ?: LocalProxyBridge().also { bridge = it }
            activeBridge.start(proxy)
        }.getOrElse { err ->
            onComplete(
                ApplyResult(
                    applied = false,
                    message = err.localizedMessage ?: "Failed to start local proxy bridge",
                ),
            )
            return
        }

        runCatching {
            val strictConfig = WebKitProxyConfig.Builder()
                .addProxyRule("http://127.0.0.1:$localPort")
                .addBypassRule("veil.local")
                .addBypassRule("localhost")
                .addBypassRule("127.0.0.1")
                .build()
            controller.setProxyOverride(strictConfig, executor) {
                onComplete(
                    ApplyResult(
                        applied = true,
                        message = "Routing via ${proxy.type.label} ${proxy.host}:${proxy.port}",
                    ),
                )
            }
        }.onFailure { err ->
            stopBridge()
            onComplete(
                ApplyResult(
                    applied = false,
                    message = err.localizedMessage ?: "Unable to apply proxy rule",
                ),
            )
        }
    }

    fun clearProxy(executor: Executor = Executor { command -> command.run() }) {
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
