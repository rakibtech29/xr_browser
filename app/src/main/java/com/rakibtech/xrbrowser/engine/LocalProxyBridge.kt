package com.rakibtech.xrbrowser.engine

import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogCategory
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyType
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Loopback-only local HTTP proxy bridge (127.0.0.1:<ephemeral>).
 *
 * Android WebView's ProxyController cannot reliably send Proxy-Authorization headers
 * for HTTPS CONNECT tunnels and does not support SOCKS5 username/password authentication.
 * This bridge accepts unauthenticated local requests from WebView and forwards them
 * upstream using HTTP/HTTPS Basic Proxy-Auth or RFC 1929 SOCKS5 authentication.
 */
class LocalProxyBridge {
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private val running = AtomicBoolean(false)

    @Volatile
    private var activeProxy: ProxyConfig? = null

    @Volatile
    private var activeProfileName: String? = null

    @Volatile
    var onError: ((String) -> Unit)? = null

    val localPort: Int
        get() = serverSocket?.localPort ?: -1

    val isRunning: Boolean
        get() = running.get() && serverSocket?.isClosed == false

    @Synchronized
    fun start(proxy: ProxyConfig, profileName: String? = null): Int {
        activeProxy = proxy
        activeProfileName = profileName
        if (isRunning) {
            ConnectionLogStore.info(
                category = LogCategory.PROXY,
                title = "Bridge switched upstream",
                detail = "127.0.0.1:$localPort → ${proxy.type.label} ${proxy.host}:${proxy.port}",
                targetHost = proxy.host,
                profileName = profileName,
            )
            return localPort
        }

        // Explicitly bind IPv4 loopback so WebView's http://127.0.0.1:<port> never mismatches ::1.
        val loopbackV4 = InetAddress.getByName("127.0.0.1")
        val server = ServerSocket(0, 128, loopbackV4)
        serverSocket = server
        val pool = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "xr-proxy-bridge").apply { isDaemon = true }
        }
        executor = pool
        running.set(true)

        ConnectionLogStore.ok(
            category = LogCategory.PROXY,
            title = "Bridge listening on 127.0.0.1:${server.localPort}",
            detail = "Upstream ${proxy.type.label} ${proxy.host}:${proxy.port} (auth=${if (proxy.hasAuth) "yes" else "no"})",
            targetHost = proxy.host,
            profileName = profileName,
        )

        pool.execute {
            while (running.get() && !server.isClosed) {
                try {
                    val client = server.accept()
                    client.tcpNoDelay = true
                    pool.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
        return server.localPort
    }

    @Synchronized
    fun stop() {
        val wasRunning = running.getAndSet(false)
        val prevPort = serverSocket?.localPort
        val prevProfile = activeProfileName
        activeProxy = null
        activeProfileName = null
        onError = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { executor?.shutdownNow() }
        executor = null
        if (wasRunning && prevPort != null) {
            ConnectionLogStore.info(
                category = LogCategory.PROXY,
                title = "Bridge stopped",
                detail = "Released 127.0.0.1:$prevPort",
                profileName = prevProfile,
            )
        }
    }

    private fun handleClient(client: Socket) {
        val upstreamConfig = activeProxy ?: run {
            closeQuietly(client)
            return
        }
        val profileName = activeProfileName
        var upstream: Socket? = null
        var clientOut: OutputStream? = null
        var loggedTarget: String? = null
        val startedAt = System.nanoTime()
        try {
            client.soTimeout = HEADER_TIMEOUT_MS
            val clientIn = BufferedInputStream(client.getInputStream())
            val out = BufferedOutputStream(client.getOutputStream())
            clientOut = out

            val headerBytes = readHttpHeader(clientIn) ?: return
            val headerText = String(headerBytes, StandardCharsets.ISO_8859_1)
            val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
            if (lines.isEmpty()) return

            val requestLineParts = lines[0].split(" ")
            if (requestLineParts.size < 3) return
            val method = requestLineParts[0].uppercase()
            val target = requestLineParts[1]
            val version = requestLineParts[2]

            if (method == "CONNECT") {
                val (destHost, destPort) = parseHostPort(target, 443)
                val formattedTarget = formatHostPort(destHost, destPort)
                loggedTarget = formattedTarget
                upstream = connectUpstream(upstreamConfig, destHost, destPort)

                if (upstreamConfig.type == ProxyType.SOCKS5) {
                    val latency = elapsedMsSince(startedAt)
                    ConnectionLogStore.ok(
                        category = LogCategory.PROXY,
                        title = "CONNECT $formattedTarget",
                        detail = "via SOCKS5 ${upstreamConfig.host}:${upstreamConfig.port} → tunnel ready",
                        targetHost = destHost,
                        statusCode = 200,
                        latencyMs = latency,
                        profileName = profileName,
                    )
                    // Already tunneled directly to destination via SOCKS5.
                    out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                    out.flush()
                    client.soTimeout = TUNNEL_TIMEOUT_MS
                    upstream.soTimeout = TUNNEL_TIMEOUT_MS
                    bridgeBiDirectional(client, clientIn, out, upstream)
                } else {
                    val upstreamOut = BufferedOutputStream(upstream.getOutputStream())
                    val upstreamIn = BufferedInputStream(upstream.getInputStream())
                    val connectReq = buildString {
                        append("CONNECT ").append(formattedTarget).append(" HTTP/1.1\r\n")
                        append("Host: ").append(formattedTarget).append("\r\n")
                        append("User-Agent: Mozilla/5.0\r\n")
                        if (upstreamConfig.hasAuth) {
                            append("Proxy-Authorization: ").append(basicAuthHeader(upstreamConfig)).append("\r\n")
                        }
                        append("Proxy-Connection: keep-alive\r\n\r\n")
                    }
                    upstreamOut.write(connectReq.toByteArray(StandardCharsets.ISO_8859_1))
                    upstreamOut.flush()

                    val respHeader = readHttpHeader(upstreamIn)
                    val latency = elapsedMsSince(startedAt)
                    if (respHeader == null) {
                        val msg = "Upstream proxy closed connection during CONNECT"
                        ConnectionLogStore.error(
                            category = LogCategory.PROXY,
                            title = "CONNECT $formattedTarget failed",
                            detail = msg,
                            targetHost = destHost,
                            statusCode = 502,
                            latencyMs = latency,
                            profileName = profileName,
                        )
                        reportError(msg)
                        sendError(out, 502, "Bad Gateway", msg)
                        return
                    }
                    val respText = String(respHeader, StandardCharsets.ISO_8859_1)
                    val firstLine = respText.substringBefore("\r\n").trim()
                    val statusCode = parseHttpStatusCode(firstLine)
                    if (statusCode != null && statusCode in 200..299) {
                        ConnectionLogStore.ok(
                            category = LogCategory.PROXY,
                            title = "CONNECT $formattedTarget",
                            detail = "via ${upstreamConfig.type.label} ${upstreamConfig.host}:${upstreamConfig.port} → $firstLine",
                            targetHost = destHost,
                            statusCode = statusCode,
                            latencyMs = latency,
                            profileName = profileName,
                        )
                        out.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                        out.flush()
                        client.soTimeout = TUNNEL_TIMEOUT_MS
                        upstream.soTimeout = TUNNEL_TIMEOUT_MS
                        bridgeBiDirectional(client, clientIn, out, upstream, upstreamIn, upstreamOut)
                    } else {
                        val msg = if (statusCode == 407) {
                            "Proxy auth rejected (HTTP 407) — verify username/password"
                        } else {
                            "Upstream proxy rejected CONNECT: $firstLine"
                        }
                        ConnectionLogStore.error(
                            category = LogCategory.PROXY,
                            title = "CONNECT $formattedTarget rejected",
                            detail = "$msg (${upstreamConfig.type.label} ${upstreamConfig.host}:${upstreamConfig.port})",
                            targetHost = destHost,
                            statusCode = statusCode ?: 502,
                            latencyMs = latency,
                            profileName = profileName,
                        )
                        reportError(msg)
                        // Return 502 without Proxy-Authenticate so Chromium doesn't prompt for 127.0.0.1 auth.
                        sendError(out, 502, "Bad Gateway", msg)
                    }
                }
            } else {
                // Plain HTTP request forwarding
                val (destHost, destPort, relativePath) = parseAbsoluteHttpTarget(target, lines)
                loggedTarget = destHost
                upstream = connectUpstream(upstreamConfig, destHost, destPort)
                val upstreamOut = BufferedOutputStream(upstream.getOutputStream())
                val upstreamIn = BufferedInputStream(upstream.getInputStream())

                val rewritten = buildString {
                    if (upstreamConfig.type == ProxyType.SOCKS5) {
                        append(method).append(" ").append(relativePath).append(" ").append(version).append("\r\n")
                        for (i in 1 until lines.size) {
                            val line = lines[i]
                            if (line.startsWith("Proxy-Connection:", ignoreCase = true) ||
                                line.startsWith("Proxy-Authorization:", ignoreCase = true) ||
                                line.startsWith("Connection:", ignoreCase = true)
                            ) continue
                            append(line).append("\r\n")
                        }
                    } else {
                        append(lines[0]).append("\r\n")
                        for (i in 1 until lines.size) {
                            val line = lines[i]
                            if (line.startsWith("Proxy-Authorization:", ignoreCase = true) ||
                                line.startsWith("Connection:", ignoreCase = true) ||
                                line.startsWith("Proxy-Connection:", ignoreCase = true)
                            ) continue
                            append(line).append("\r\n")
                        }
                        if (upstreamConfig.hasAuth) {
                            append("Proxy-Authorization: ").append(basicAuthHeader(upstreamConfig)).append("\r\n")
                        }
                    }
                    append("Connection: close\r\n\r\n")
                }
                upstreamOut.write(rewritten.toByteArray(StandardCharsets.ISO_8859_1))
                upstreamOut.flush()
                ConnectionLogStore.info(
                    category = LogCategory.HTTP,
                    title = "$method $destHost${relativePath.take(40)}",
                    detail = "Forwarded via ${upstreamConfig.type.label} ${upstreamConfig.host}:${upstreamConfig.port} (plaintext HTTP)",
                    targetHost = destHost,
                    profileName = profileName,
                )
                client.soTimeout = TUNNEL_TIMEOUT_MS
                upstream.soTimeout = TUNNEL_TIMEOUT_MS
                bridgeBiDirectional(client, clientIn, out, upstream, upstreamIn, upstreamOut)
            }
        } catch (e: Exception) {
            val detail = friendlyErrorMessage(upstreamConfig, e)
            ConnectionLogStore.error(
                category = LogCategory.PROXY,
                title = "Tunnel error${loggedTarget?.let { ": $it" }.orEmpty()}",
                detail = "$detail (${upstreamConfig.type.label} ${upstreamConfig.host}:${upstreamConfig.port})",
                targetHost = loggedTarget?.substringBefore(":"),
                latencyMs = elapsedMsSince(startedAt),
                profileName = profileName,
            )
            reportError(detail)
            runCatching {
                val out = clientOut ?: BufferedOutputStream(client.getOutputStream())
                sendError(out, 502, "Proxy Error", detail)
            }
        } finally {
            closeQuietly(upstream)
            closeQuietly(client)
        }
    }

    private fun elapsedMsSince(startedAtNanos: Long): Int =
        ((System.nanoTime() - startedAtNanos) / 1_000_000L).toInt().coerceAtLeast(1)

    private fun connectUpstream(proxy: ProxyConfig, destHost: String, destPort: Int): Socket {
        val rawSocket = Socket()
        rawSocket.tcpNoDelay = true
        try {
            rawSocket.connect(InetSocketAddress(proxy.host, proxy.port), CONNECT_TIMEOUT_MS)
            rawSocket.soTimeout = HEADER_TIMEOUT_MS

            return when (proxy.type) {
                ProxyType.HTTP -> rawSocket
                ProxyType.HTTPS -> {
                    val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                    val sslSocket = sslFactory.createSocket(rawSocket, proxy.host, proxy.port, true) as SSLSocket
                    sslSocket.soTimeout = HEADER_TIMEOUT_MS
                    sslSocket.startHandshake()
                    sslSocket
                }
                ProxyType.SOCKS5 -> {
                    performSocks5Handshake(rawSocket, proxy, destHost, destPort)
                    rawSocket
                }
            }
        } catch (e: Exception) {
            closeQuietly(rawSocket)
            throw e
        }
    }

    private fun bridgeBiDirectional(
        client: Socket,
        clientIn: InputStream,
        clientOut: OutputStream,
        upstream: Socket,
        upstreamIn: InputStream = upstream.getInputStream(),
        upstreamOut: OutputStream = upstream.getOutputStream(),
    ) {
        val pool = executor ?: return
        val clientToUpstream = pool.submit {
            val errored = pump(clientIn, upstreamOut)
            if (errored) {
                closeQuietly(upstream)
                closeQuietly(client)
            } else {
                shutdownOutputSafely(upstream)
            }
        }
        val upstreamErrored = pump(upstreamIn, clientOut)
        if (upstreamErrored) {
            closeQuietly(client)
            closeQuietly(upstream)
        } else {
            shutdownOutputSafely(client)
        }
        runCatching { clientToUpstream.get() }
    }

    /** Returns true if an I/O error occurred (other than EOF / closed socket). */
    private fun pump(input: InputStream, output: OutputStream): Boolean {
        val buffer = ByteArray(16_384)
        return try {
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
                output.flush()
            }
            false
        } catch (_: Exception) {
            true
        }
    }

    private fun shutdownOutputSafely(socket: Socket) {
        if (socket !is SSLSocket && !socket.isClosed) {
            runCatching { socket.shutdownOutput() }
        }
    }

    private fun readHttpHeader(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream(1024)
        var state = 0
        var count = 0
        while (count < 65_536) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toByteArray()
            out.write(b)
            count++
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> return out.toByteArray()
                b == '\r'.code -> 1
                else -> 0
            }
        }
        return null
    }

    private fun parseHostPort(target: String, defaultPort: Int): Pair<String, Int> {
        val clean = target.trim()
        if (clean.startsWith("[")) {
            val closeBracket = clean.indexOf(']')
            if (closeBracket > 1) {
                val host = clean.substring(1, closeBracket)
                val port = clean.substring(closeBracket + 1).removePrefix(":").toIntOrNull() ?: defaultPort
                return host to port
            }
        }
        val idx = clean.lastIndexOf(':')
        return if (idx > 0) {
            clean.substring(0, idx) to (clean.substring(idx + 1).toIntOrNull() ?: defaultPort)
        } else {
            clean to defaultPort
        }
    }

    private fun formatHostPort(host: String, port: Int): String =
        if (host.contains(":")) "[$host]:$port" else "$host:$port"

    private fun parseAbsoluteHttpTarget(target: String, headerLines: List<String>): Triple<String, Int, String> {
        if (target.startsWith("http://", ignoreCase = true)) {
            val withoutScheme = target.substring(7)
            val slashIdx = withoutScheme.indexOf('/')
            val hostPortPart = if (slashIdx >= 0) withoutScheme.substring(0, slashIdx) else withoutScheme
            val path = if (slashIdx >= 0) withoutScheme.substring(slashIdx) else "/"
            val (host, port) = parseHostPort(hostPortPart, 80)
            return Triple(host, port, path)
        }
        val hostHeader = headerLines.firstOrNull { it.startsWith("Host:", ignoreCase = true) }
            ?.substringAfter(":")?.trim().orEmpty()
        val (host, port) = parseHostPort(hostHeader, 80)
        return Triple(host, port, target)
    }

    private fun sendError(out: OutputStream, code: Int, reason: String, detail: String) {
        val body = "$code $reason: $detail".toByteArray(StandardCharsets.UTF_8)
        val header = "HTTP/1.1 $code $reason\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(StandardCharsets.ISO_8859_1))
        out.write(body)
        out.flush()
    }

    private fun reportError(message: String) {
        onError?.invoke(message)
    }

    private fun friendlyErrorMessage(proxy: ProxyConfig, error: Exception): String {
        return when {
            error is SSLException && proxy.type == ProxyType.HTTPS ->
                "TLS handshake failed on ${proxy.host}:${proxy.port} — try HTTP or SOCKS5"
            !error.message.isNullOrBlank() ->
                error.message!!.take(120)
            else ->
                error.javaClass.simpleName
        }
    }

    private fun closeQuietly(socket: Socket?) {
        runCatching { socket?.close() }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val HEADER_TIMEOUT_MS = 25_000
        private const val TUNNEL_TIMEOUT_MS = 120_000

        private val STATUS_LINE_REGEX = Regex("^HTTP/1\\.[01]\\s+(\\d{3})")

        private const val BASE64_ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

        internal fun parseHttpStatusCode(statusLine: String): Int? =
            STATUS_LINE_REGEX.find(statusLine.trim())?.groupValues?.get(1)?.toIntOrNull()

        /** Pure-Kotlin RFC 4648 Base64 encoder (works identically on API 24+ and plain JVM tests). */
        internal fun encodeBase64(input: ByteArray): String {
            val out = StringBuilder(((input.size + 2) / 3) * 4)
            var i = 0
            while (i < input.size) {
                val b0 = input[i].toInt() and 0xFF
                val b1 = if (i + 1 < input.size) input[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < input.size) input[i + 2].toInt() and 0xFF else 0
                val triple = (b0 shl 16) or (b1 shl 8) or b2
                out.append(BASE64_ALPHABET[(triple shr 18) and 0x3F])
                out.append(BASE64_ALPHABET[(triple shr 12) and 0x3F])
                out.append(if (i + 1 < input.size) BASE64_ALPHABET[(triple shr 6) and 0x3F] else '=')
                out.append(if (i + 2 < input.size) BASE64_ALPHABET[triple and 0x3F] else '=')
                i += 3
            }
            return out.toString()
        }

        fun basicAuthHeader(proxy: ProxyConfig): String {
            val creds = "${proxy.username}:${proxy.password}".toByteArray(StandardCharsets.UTF_8)
            return "Basic ${encodeBase64(creds)}"
        }

        /**
         * Performs full RFC 1928 + RFC 1929 SOCKS5 handshake with optional username/password auth.
         * Reads directly from the unbuffered socket InputStream so zero post-handshake bytes are lost.
         */
        fun performSocks5Handshake(
            socket: Socket,
            proxy: ProxyConfig,
            destHost: String,
            destPort: Int,
        ) {
            val output = BufferedOutputStream(socket.getOutputStream())
            val input = socket.getInputStream()

            // Greeting
            if (proxy.hasAuth) {
                output.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                output.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            output.flush()

            val ver = readByte(input)
            val method = readByte(input)
            if (ver != 0x05) throw IOException("Not a SOCKS5 proxy (got version $ver)")
            if (method == 0xFF) throw IOException("SOCKS5 proxy rejected auth methods")

            // RFC 1929 Username/Password auth
            if (method == 0x02) {
                val uBytes = proxy.username.toByteArray(StandardCharsets.UTF_8)
                val pBytes = proxy.password.toByteArray(StandardCharsets.UTF_8)
                if (uBytes.size > 255 || pBytes.size > 255) {
                    throw IOException("SOCKS5 credentials exceed 255 bytes")
                }
                output.write(0x01)
                output.write(uBytes.size)
                output.write(uBytes)
                output.write(pBytes.size)
                output.write(pBytes)
                output.flush()

                val authVer = readByte(input)
                val status = readByte(input)
                if (authVer != 0x01 || status != 0x00) {
                    throw IOException("SOCKS5 authentication failed (code $status)")
                }
            }

            // CONNECT request using domain name (ATYP = 0x03) so DNS resolves via the proxy
            val hostBytes = destHost.toByteArray(StandardCharsets.UTF_8)
            if (hostBytes.size > 255) {
                throw IOException("Target hostname exceeds 255 bytes")
            }
            output.write(0x05)
            output.write(0x01) // CONNECT
            output.write(0x00) // RSV
            output.write(0x03) // DOMAINNAME
            output.write(hostBytes.size)
            output.write(hostBytes)
            output.write((destPort shr 8) and 0xFF)
            output.write(destPort and 0xFF)
            output.flush()

            val repVer = readByte(input)
            val repCode = readByte(input)
            readByte(input) // RSV
            val atyp = readByte(input)
            if (repVer != 0x05 || repCode != 0x00) {
                throw IOException("SOCKS5 connect failed: ${socks5ReplyDescription(repCode)}")
            }
            when (atyp) {
                0x01 -> skipExactly(input, 4) // IPv4
                0x04 -> skipExactly(input, 16) // IPv6
                0x03 -> {
                    val len = readByte(input)
                    if (len > 0) skipExactly(input, len)
                }
            }
            skipExactly(input, 2) // bound port
        }

        private fun socks5ReplyDescription(code: Int): String = when (code) {
            0x01 -> "general server failure (0x01)"
            0x02 -> "connection not allowed by ruleset (0x02)"
            0x03 -> "network unreachable (0x03)"
            0x04 -> "host unreachable (0x04)"
            0x05 -> "connection refused (0x05)"
            0x06 -> "TTL expired (0x06)"
            0x07 -> "command not supported (0x07)"
            0x08 -> "address type not supported (0x08)"
            else -> "code 0x${code.toString(16)}"
        }

        private fun readByte(input: InputStream): Int {
            val b = input.read()
            if (b == -1) throw IOException("Unexpected EOF during SOCKS5 handshake")
            return b
        }

        private fun skipExactly(input: InputStream, count: Int) {
            var remaining = count
            while (remaining > 0) {
                readByte(input)
                remaining--
            }
        }
    }
}
