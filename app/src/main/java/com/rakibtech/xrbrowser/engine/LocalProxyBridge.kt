package com.rakibtech.xrbrowser.engine

import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyType
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLSocketFactory

/**
 * Loopback-only local HTTP proxy bridge (127.0.0.1:<ephemeral>).
 *
 * Android WebView's ProxyController cannot reliably send Proxy-Authorization headers
 * for HTTPS CONNECT tunnels and does not support SOCKS5 username/password authentication.
 * This bridge accepts unauthenticated local requests from WebView and forwards them
 * upstream using full HTTP/HTTPS Basic Proxy-Auth or RFC 1929 SOCKS5 authentication.
 */
class LocalProxyBridge {
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private val running = AtomicBoolean(false)
    @Volatile
    private var activeProxy: ProxyConfig? = null

    val localPort: Int
        get() = serverSocket?.localPort ?: -1

    val isRunning: Boolean
        get() = running.get() && serverSocket?.isClosed == false

    @Synchronized
    fun start(proxy: ProxyConfig): Int {
        activeProxy = proxy
        if (isRunning) {
            return localPort
        }

        val server = ServerSocket(0, 64, InetAddress.getLoopbackAddress())
        serverSocket = server
        val pool = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "xr-proxy-bridge").apply { isDaemon = true }
        }
        executor = pool
        running.set(true)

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
        running.set(false)
        activeProxy = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { executor?.shutdownNow() }
        executor = null
    }

    private fun handleClient(client: Socket) {
        val upstreamConfig = activeProxy ?: run {
            closeQuietly(client)
            return
        }
        var upstream: Socket? = null
        try {
            client.soTimeout = 30_000
            val clientIn = BufferedInputStream(client.getInputStream())
            val clientOut = BufferedOutputStream(client.getOutputStream())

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
                upstream = connectUpstream(upstreamConfig, destHost, destPort)

                if (upstreamConfig.type == ProxyType.SOCKS5) {
                    // Already tunneled directly to destination via SOCKS5
                    clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                    clientOut.flush()
                    bridgeBiDirectional(client, clientIn, clientOut, upstream)
                } else {
                    // Forward CONNECT request with Proxy-Authorization to upstream HTTP/HTTPS proxy
                    val upstreamOut = BufferedOutputStream(upstream.getOutputStream())
                    val upstreamIn = BufferedInputStream(upstream.getInputStream())
                    val connectReq = buildString {
                        append("CONNECT ").append(destHost).append(":").append(destPort).append(" HTTP/1.1\r\n")
                        append("Host: ").append(destHost).append(":").append(destPort).append("\r\n")
                        if (upstreamConfig.hasAuth) {
                            append("Proxy-Authorization: ").append(basicAuthHeader(upstreamConfig)).append("\r\n")
                        }
                        append("Proxy-Connection: keep-alive\r\n\r\n")
                    }
                    upstreamOut.write(connectReq.toByteArray(StandardCharsets.ISO_8859_1))
                    upstreamOut.flush()

                    val respHeader = readHttpHeader(upstreamIn)
                    if (respHeader == null) {
                        sendError(clientOut, 502, "Bad Gateway", "Upstream proxy closed connection")
                        return
                    }
                    val respText = String(respHeader, StandardCharsets.ISO_8859_1)
                    val firstLine = respText.substringBefore("\r\n")
                    if (firstLine.contains(" 200")) {
                        clientOut.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                        clientOut.flush()
                        bridgeBiDirectional(client, clientIn, clientOut, upstream, upstreamIn, upstreamOut)
                    } else {
                        clientOut.write(respHeader)
                        clientOut.flush()
                    }
                }
            } else {
                // Plain HTTP request forwarding
                val (destHost, destPort, relativePath) = parseAbsoluteHttpTarget(target, lines)
                upstream = connectUpstream(upstreamConfig, destHost, destPort)
                val upstreamOut = BufferedOutputStream(upstream.getOutputStream())
                val upstreamIn = BufferedInputStream(upstream.getInputStream())

                if (upstreamConfig.type == ProxyType.SOCKS5) {
                    val rewritten = buildString {
                        append(method).append(" ").append(relativePath).append(" ").append(version).append("\r\n")
                        for (i in 1 until lines.size) {
                            val line = lines[i]
                            if (line.startsWith("Proxy-Connection:", ignoreCase = true) ||
                                line.startsWith("Proxy-Authorization:", ignoreCase = true)
                            ) continue
                            if (line.startsWith("Connection:", ignoreCase = true)) continue
                            append(line).append("\r\n")
                        }
                        append("Connection: close\r\n\r\n")
                    }
                    upstreamOut.write(rewritten.toByteArray(StandardCharsets.ISO_8859_1))
                } else {
                    val rewritten = buildString {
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
                        append("Connection: close\r\n\r\n")
                    }
                    upstreamOut.write(rewritten.toByteArray(StandardCharsets.ISO_8859_1))
                }
                upstreamOut.flush()
                bridgeBiDirectional(client, clientIn, clientOut, upstream, upstreamIn, upstreamOut)
            }
        } catch (e: Exception) {
            runCatching {
                val out = BufferedOutputStream(client.getOutputStream())
                sendError(out, 502, "Proxy Error", e.javaClass.simpleName)
            }
        } finally {
            closeQuietly(upstream)
            closeQuietly(client)
        }
    }

    private fun connectUpstream(proxy: ProxyConfig, destHost: String, destPort: Int): Socket {
        val rawSocket = Socket()
        rawSocket.tcpNoDelay = true
        rawSocket.connect(InetSocketAddress(proxy.host, proxy.port), 12_000)
        rawSocket.soTimeout = 30_000

        return when (proxy.type) {
            ProxyType.HTTP -> rawSocket
            ProxyType.HTTPS -> {
                val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                sslFactory.createSocket(rawSocket, proxy.host, proxy.port, true)
            }
            ProxyType.SOCKS5 -> {
                performSocks5Handshake(rawSocket, proxy, destHost, destPort)
                rawSocket
            }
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
            pump(clientIn, upstreamOut)
            runCatching { upstream.shutdownOutput() }
        }
        pump(upstreamIn, clientOut)
        runCatching { client.shutdownOutput() }
        runCatching { clientToUpstream.get() }
    }

    private fun pump(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(16_384)
        try {
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
                output.flush()
            }
        } catch (_: Exception) {
            // Normal stream EOF / reset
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
            val host = clean.substring(1, closeBracket)
            val port = clean.substring(closeBracket + 1).removePrefix(":").toIntOrNull() ?: defaultPort
            return host to port
        }
        val idx = clean.lastIndexOf(':')
        return if (idx > 0) {
            clean.substring(0, idx) to (clean.substring(idx + 1).toIntOrNull() ?: defaultPort)
        } else {
            clean to defaultPort
        }
    }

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
        val header = "HTTP/1.1 $code $reason\r\nContent-Type: text/plain\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(StandardCharsets.ISO_8859_1))
        out.write(body)
        out.flush()
    }

    private fun closeQuietly(socket: Socket?) {
        runCatching { socket?.close() }
    }

    companion object {
        fun basicAuthHeader(proxy: ProxyConfig): String {
            val creds = "${proxy.username}:${proxy.password}".toByteArray(StandardCharsets.UTF_8)
            val encoded = Base64.encodeToString(creds, Base64.NO_WRAP)
            return "Basic $encoded"
        }

        /**
         * Performs full RFC 1928 + RFC 1929 SOCKS5 handshake with optional username/password auth.
         */
        fun performSocks5Handshake(
            socket: Socket,
            proxy: ProxyConfig,
            destHost: String,
            destPort: Int,
        ) {
            val output = BufferedOutputStream(socket.getOutputStream())
            val input = BufferedInputStream(socket.getInputStream())

            // Greeting
            if (proxy.hasAuth) {
                output.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            } else {
                output.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            output.flush()

            val ver = input.read()
            val method = input.read()
            if (ver != 0x05) throw IllegalStateException("Not a SOCKS5 proxy (got version $ver)")
            if (method == 0xFF) throw IllegalStateException("SOCKS5 proxy rejected auth methods")

            // RFC 1929 Username/Password auth
            if (method == 0x02) {
                val uBytes = proxy.username.toByteArray(StandardCharsets.UTF_8)
                val pBytes = proxy.password.toByteArray(StandardCharsets.UTF_8)
                output.write(0x01)
                output.write(uBytes.size)
                output.write(uBytes)
                output.write(pBytes.size)
                output.write(pBytes)
                output.flush()

                val authVer = input.read()
                val status = input.read()
                if (authVer != 0x01 || status != 0x00) {
                    throw IllegalStateException("SOCKS5 authentication failed (code $status)")
                }
            }

            // CONNECT request using domain name (ATYP = 0x03) so DNS resolves via the proxy!
            val hostBytes = destHost.toByteArray(StandardCharsets.UTF_8)
            output.write(0x05)
            output.write(0x01) // CONNECT
            output.write(0x00) // RSV
            output.write(0x03) // DOMAINNAME
            output.write(hostBytes.size)
            output.write(hostBytes)
            output.write((destPort shr 8) and 0xFF)
            output.write(destPort and 0xFF)
            output.flush()

            val repVer = input.read()
            val repCode = input.read()
            input.read() // RSV
            val atyp = input.read()
            if (repVer != 0x05 || repCode != 0x00) {
                throw IllegalStateException("SOCKS5 connect failed (code $repCode)")
            }
            when (atyp) {
                0x01 -> skipExactly(input, 4) // IPv4
                0x04 -> skipExactly(input, 16) // IPv6
                0x03 -> {
                    val len = input.read()
                    if (len > 0) skipExactly(input, len)
                }
            }
            skipExactly(input, 2) // bound port
        }

        private fun skipExactly(input: InputStream, count: Int) {
            var remaining = count
            while (remaining > 0) {
                val b = input.read()
                if (b == -1) throw IllegalStateException("Unexpected EOF during SOCKS5 handshake")
                remaining--
            }
        }
    }
}
