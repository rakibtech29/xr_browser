package com.rakibtech.xrbrowser.data.network

import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogCategory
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
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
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
        val result = when (proxyConfig.type) {
            ProxyType.SOCKS5 -> checkSocks5(proxyConfig, startedAt)
            ProxyType.HTTPS -> checkHttpsProxy(proxyConfig, startedAt)
            ProxyType.HTTP -> checkHttpProxy(proxyConfig, startedAt)
        }
        val endpoint = "${proxyConfig.type.label} ${proxyConfig.host}:${proxyConfig.port}"
        if (result.reachable) {
            ConnectionLogStore.ok(
                category = LogCategory.TEST,
                title = "Ping OK: $endpoint",
                detail = "Exit IP: ${result.exitIp ?: "unknown"}",
                targetHost = proxyConfig.host,
                latencyMs = result.latencyMs,
            )
        } else {
            val isSchemeMismatch = result.errorMessage?.contains("switch type to HTTP", ignoreCase = true) == true
            if (isSchemeMismatch) {
                ConnectionLogStore.warn(
                    category = LogCategory.TEST,
                    title = "Protocol mismatch: $endpoint",
                    detail = result.errorMessage.orEmpty(),
                    targetHost = proxyConfig.host,
                )
            } else {
                ConnectionLogStore.error(
                    category = LogCategory.TEST,
                    title = "Ping failed: $endpoint",
                    detail = result.errorMessage ?: "Unreachable",
                    targetHost = proxyConfig.host,
                    latencyMs = result.latencyMs,
                )
            }
        }
        return@withContext result
    }

    private fun checkSocks5(proxyConfig: ProxyConfig, startedAt: Long): ProxyCheckResult {
        return try {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(proxyConfig.host, proxyConfig.port), 8_000)
                socket.soTimeout = 10_000
                LocalProxyBridge.performSocks5Handshake(socket, proxyConfig, TEST_HOST, 443)

                val sslSocket = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(socket, TEST_HOST, 443, true) as SSLSocket
                sslSocket.use { tls ->
                    tls.startHandshake()
                    val ip = fetchIpOverTlsSocket(tls)
                    val elapsedMs = elapsedMsSince(startedAt)
                    ProxyCheckResult(reachable = true, latencyMs = elapsedMs, exitIp = ip)
                }
            }
        } catch (e: Exception) {
            ProxyCheckResult(
                reachable = false,
                latencyMs = null,
                exitIp = null,
                errorMessage = e.localizedMessage?.take(100) ?: "SOCKS5 handshake failed",
            )
        }
    }

    /** Tests a true TLS-encrypted HTTPS proxy (CONNECT over TLS to proxy host:port). */
    private fun checkHttpsProxy(proxyConfig: ProxyConfig, startedAt: Long): ProxyCheckResult {
        return try {
            Socket().use { raw ->
                raw.tcpNoDelay = true
                raw.connect(InetSocketAddress(proxyConfig.host, proxyConfig.port), 8_000)
                raw.soTimeout = 10_000

                val proxyTls = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(raw, proxyConfig.host, proxyConfig.port, true) as SSLSocket
                proxyTls.use { outer ->
                    outer.startHandshake()
                    val out = BufferedOutputStream(outer.getOutputStream())
                    val input = BufferedInputStream(outer.getInputStream())
                    val connectReq = buildString {
                        append("CONNECT ").append(TEST_HOST).append(":443 HTTP/1.1\r\n")
                        append("Host: ").append(TEST_HOST).append(":443\r\n")
                        append("User-Agent: Mozilla/5.0\r\n")
                        if (proxyConfig.hasAuth) {
                            append("Proxy-Authorization: ").append(LocalProxyBridge.basicAuthHeader(proxyConfig)).append("\r\n")
                        }
                        append("\r\n")
                    }
                    out.write(connectReq.toByteArray(StandardCharsets.ISO_8859_1))
                    out.flush()

                    val statusLine = readHeaderFirstLine(input)
                    val statusCode = statusLine?.let { LocalProxyBridge.parseHttpStatusCode(it) }
                    val elapsedMs = elapsedMsSince(startedAt)
                    if (statusCode == 407) {
                        return ProxyCheckResult(
                            reachable = false,
                            latencyMs = elapsedMs,
                            exitIp = null,
                            errorMessage = "Proxy auth failed (HTTP 407) — verify user/pass",
                        )
                    }
                    if (statusCode == null || statusCode !in 200..299) {
                        return ProxyCheckResult(
                            reachable = false,
                            latencyMs = elapsedMs,
                            exitIp = null,
                            errorMessage = "HTTPS proxy rejected CONNECT: ${statusLine ?: "closed"}",
                        )
                    }

                    val targetTls = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                        .createSocket(outer, TEST_HOST, 443, true) as SSLSocket
                    targetTls.use { inner ->
                        inner.startHandshake()
                        val ip = fetchIpOverTlsSocket(inner)
                        ProxyCheckResult(
                            reachable = true,
                            latencyMs = elapsedMsSince(startedAt),
                            exitIp = ip,
                        )
                    }
                }
            }
        } catch (sslErr: SSLException) {
            // Most residential proxies expose plaintext HTTP CONNECT even for https:// targets.
            val plainHttpCheck = checkHttpProxy(proxyConfig.copy(type = ProxyType.HTTP), startedAt)
            if (plainHttpCheck.reachable) {
                ProxyCheckResult(
                    reachable = false,
                    latencyMs = plainHttpCheck.latencyMs,
                    exitIp = plainHttpCheck.exitIp,
                    errorMessage = "Proxy uses plain HTTP (not TLS-HTTPS) — switch type to HTTP",
                )
            } else {
                ProxyCheckResult(
                    reachable = false,
                    latencyMs = null,
                    exitIp = null,
                    errorMessage = "TLS handshake failed on proxy port — try HTTP or SOCKS5 (${sslErr.javaClass.simpleName})",
                )
            }
        } catch (e: Exception) {
            ProxyCheckResult(
                reachable = false,
                latencyMs = null,
                exitIp = null,
                errorMessage = e.localizedMessage?.take(100) ?: "HTTPS proxy connection failed",
            )
        }
    }

    private fun checkHttpProxy(proxyConfig: ProxyConfig, startedAt: Long): ProxyCheckResult {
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
                .url("https://$TEST_HOST/?format=json")
                .header("Accept", "application/json")
                .header("User-Agent", "Mozilla/5.0")
                .build()

            client.newCall(request).execute().use { response ->
                val elapsedMs = elapsedMsSince(startedAt)
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    val ip = extractIpJson(body)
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
            try {
                val tcpStart = System.nanoTime()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(proxyConfig.host, proxyConfig.port), 5_000)
                }
                val tcpMs = elapsedMsSince(tcpStart)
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
                    errorMessage = tcpErr.localizedMessage?.take(90) ?: "Connection failed",
                )
            }
        }
    }

    private fun fetchIpOverTlsSocket(tls: SSLSocket): String? {
        val out = BufferedOutputStream(tls.getOutputStream())
        val req = "GET /?format=json HTTP/1.1\r\nHost: $TEST_HOST\r\nUser-Agent: Mozilla/5.0\r\nConnection: close\r\n\r\n"
        out.write(req.toByteArray(StandardCharsets.ISO_8859_1))
        out.flush()
        val body = BufferedInputStream(tls.getInputStream()).readBytes().toString(StandardCharsets.UTF_8)
        return extractIpJson(body.substringAfter("\r\n\r\n", body))
    }

    private fun readHeaderFirstLine(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream(256)
        var state = 0
        var count = 0
        while (count < 16_384) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toString(StandardCharsets.ISO_8859_1.name()).substringBefore("\r\n").trim()
            out.write(b)
            count++
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> break
                b == '\r'.code -> 1
                else -> 0
            }
        }
        return out.toString(StandardCharsets.ISO_8859_1.name()).substringBefore("\r\n").trim()
    }

    private fun extractIpJson(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching {
            JSONObject(raw.substring(start, end + 1)).optString("ip").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun elapsedMsSince(startedAtNanos: Long): Int =
        ((System.nanoTime() - startedAtNanos) / 1_000_000L).toInt().coerceAtLeast(1)

    companion object {
        private const val TEST_HOST = "api.ipify.org"
    }
}
