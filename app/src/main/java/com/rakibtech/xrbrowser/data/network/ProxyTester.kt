package com.rakibtech.xrbrowser.data.network

import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyType
import com.rakibtech.xrbrowser.engine.LocalProxyBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocketFactory

data class ProxyCheckResult(
    val reachable: Boolean,
    val latencyMs: Int?,
    val exitIp: String?,
    val errorMessage: String? = null,
)

class ProxyTester {
    suspend fun check(proxyConfig: ProxyConfig): ProxyCheckResult = withContext(Dispatchers.IO) {
        val startedAt = System.nanoTime()
        if (proxyConfig.type == ProxyType.SOCKS5) {
            return@withContext checkSocks5(proxyConfig, startedAt)
        }
        return@withContext checkHttpOrHttps(proxyConfig, startedAt)
    }

    private fun checkSocks5(proxyConfig: ProxyConfig, startedAt: Long): ProxyCheckResult {
        return try {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(proxyConfig.host, proxyConfig.port), 8_000)
                socket.soTimeout = 10_000
                LocalProxyBridge.performSocks5Handshake(socket, proxyConfig, "api.ipify.org", 443)

                val sslSocket = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(socket, "api.ipify.org", 443, true)
                sslSocket.use { tls ->
                    val out = BufferedOutputStream(tls.getOutputStream())
                    val req = "GET /?format=json HTTP/1.1\r\nHost: api.ipify.org\r\nConnection: close\r\n\r\n"
                    out.write(req.toByteArray(StandardCharsets.ISO_8859_1))
                    out.flush()

                    val body = BufferedInputStream(tls.getInputStream()).readBytes().toString(StandardCharsets.UTF_8)
                    val elapsedMs = ((System.nanoTime() - startedAt) / 1_000_000L).toInt().coerceAtLeast(1)
                    val jsonPart = body.substringAfter("\r\n\r\n", "")
                    val ip = runCatching { JSONObject(jsonPart).optString("ip").takeIf { it.isNotBlank() } }.getOrNull()
                    if (ip != null) {
                        ProxyCheckResult(reachable = true, latencyMs = elapsedMs, exitIp = ip)
                    } else {
                        ProxyCheckResult(reachable = true, latencyMs = elapsedMs, exitIp = null)
                    }
                }
            }
        } catch (e: Exception) {
            ProxyCheckResult(
                reachable = false,
                latencyMs = null,
                exitIp = null,
                errorMessage = e.localizedMessage?.take(90) ?: "SOCKS5 handshake failed",
            )
        }
    }

    private fun checkHttpOrHttps(proxyConfig: ProxyConfig, startedAt: Long): ProxyCheckResult {
        return try {
            val javaProxy = Proxy(
                Proxy.Type.HTTP,
                InetSocketAddress(proxyConfig.host, proxyConfig.port),
            )

            val clientBuilder = OkHttpClient.Builder()
                .proxy(javaProxy)
                .connectTimeout(9, TimeUnit.SECONDS)
                .readTimeout(9, TimeUnit.SECONDS)
                .writeTimeout(9, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)

            if (proxyConfig.hasAuth) {
                val credential = Credentials.basic(proxyConfig.username, proxyConfig.password)
                clientBuilder.proxyAuthenticator(Authenticator { _, response ->
                    if (response.header("Proxy-Authorization") != null) return@Authenticator null
                    response.request.newBuilder()
                        .header("Proxy-Authorization", credential)
                        .build()
                })
            }

            val client = clientBuilder.build()
            val request = Request.Builder()
                .url("https://api.ipify.org?format=json")
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val elapsedMs = ((System.nanoTime() - startedAt) / 1_000_000L).toInt().coerceAtLeast(1)
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    val ip = runCatching { JSONObject(body).optString("ip").takeIf { it.isNotBlank() } }.getOrNull()
                    return ProxyCheckResult(
                        reachable = true,
                        latencyMs = elapsedMs,
                        exitIp = ip,
                    )
                }
                if (response.code == 407) {
                    return ProxyCheckResult(
                        reachable = false,
                        latencyMs = elapsedMs,
                        exitIp = null,
                        errorMessage = "Proxy auth failed (HTTP 407) — verify user/pass",
                    )
                }
                return ProxyCheckResult(
                    reachable = false,
                    latencyMs = elapsedMs,
                    exitIp = null,
                    errorMessage = "HTTP ${response.code} via proxy",
                )
            }
        } catch (httpErr: Exception) {
            // Check raw TCP so user knows if host/port is open vs wrong protocol/auth
            try {
                val tcpStart = System.nanoTime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(proxyConfig.host, proxyConfig.port), 5_000)
                }
                val tcpMs = ((System.nanoTime() - tcpStart) / 1_000_000L).toInt().coerceAtLeast(1)
                ProxyCheckResult(
                    reachable = false,
                    latencyMs = tcpMs,
                    exitIp = null,
                    errorMessage = "Port open, tunnel failed (${httpErr.javaClass.simpleName}) — try SOCKS5/HTTP",
                )
            } catch (tcpErr: Exception) {
                ProxyCheckResult(
                    reachable = false,
                    latencyMs = null,
                    exitIp = null,
                    errorMessage = tcpErr.localizedMessage?.take(80) ?: "Connection failed",
                )
            }
        }
    }
}
