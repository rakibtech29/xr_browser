package com.rakibtech.xrbrowser

import com.rakibtech.xrbrowser.data.model.ConnectionLogStore
import com.rakibtech.xrbrowser.data.model.LogLevel
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyParser
import com.rakibtech.xrbrowser.data.model.ProxyType
import com.rakibtech.xrbrowser.engine.LocalProxyBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

class LocalProxyBridgeTest {

    @Test
    fun `parses host port user pass format accurately`() {
        val parsed = ProxyParser.parse("proxy.example.com:1000:demo-region-IT:secret:pass", ProxyType.HTTP)
        assertNotNull(parsed)
        assertEquals("proxy.example.com", parsed!!.host)
        assertEquals(1000, parsed.port)
        assertEquals("demo-region-IT", parsed.username)
        assertEquals("secret:pass", parsed.password)
        assertEquals(ProxyType.HTTP, parsed.type)
    }

    @Test
    fun `http connect bridge sends basic auth and tunnels traffic`() {
        val pool = Executors.newCachedThreadPool()
        val capturedAuth = AtomicReference<String?>()
        val mockUpstream = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val bridge = LocalProxyBridge()

        try {
            pool.execute {
                mockUpstream.accept().use { s ->
                    s.soTimeout = 5000
                    val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1))
                    var line = reader.readLine()
                    while (!line.isNullOrEmpty()) {
                        if (line.startsWith("Proxy-Authorization:", ignoreCase = true)) {
                            capturedAuth.set(line.substringAfter(":").trim())
                        }
                        line = reader.readLine()
                    }
                    val out = s.getOutputStream()
                    out.write("HTTP/1.1 200 Connection established\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                    out.flush()
                    val ping = reader.readLine()
                    out.write("PONG:$ping\n".toByteArray(StandardCharsets.UTF_8))
                    out.flush()
                }
            }

            val proxy = ProxyConfig(
                label = "Test HTTP",
                type = ProxyType.HTTP,
                host = "127.0.0.1",
                port = mockUpstream.localPort,
                username = "alice",
                password = "pw",
            )
            val bridgePort = bridge.start(proxy)

            Socket("127.0.0.1", bridgePort).use { client ->
                client.soTimeout = 5000
                val out = client.getOutputStream()
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1))
                out.write("CONNECT browserleaks.com:443 HTTP/1.1\r\nHost: browserleaks.com:443\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                out.flush()

                val status = reader.readLine()
                assertEquals("HTTP/1.1 200 Connection Established", status)
                // Consume blank line
                reader.readLine()

                out.write("hello\n".toByteArray(StandardCharsets.UTF_8))
                out.flush()
                assertEquals("PONG:hello", reader.readLine())
            }

            assertEquals(LocalProxyBridge.basicAuthHeader(proxy), capturedAuth.get())
        } finally {
            bridge.stop()
            mockUpstream.close()
            pool.shutdownNow()
        }
    }

    @Test
    fun `http connect 407 reports clear error and returns 502`() {
        val pool = Executors.newCachedThreadPool()
        val mockUpstream = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val bridge = LocalProxyBridge()
        val reportedError = AtomicReference<String?>()

        try {
            pool.execute {
                mockUpstream.accept().use { s ->
                    s.soTimeout = 5000
                    val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1))
                    while (!reader.readLine().isNullOrEmpty()) { /* drain */ }
                    val out = s.getOutputStream()
                    out.write("HTTP/1.1 407 Proxy Authentication Required\r\nProxy-Authenticate: Basic realm=\"test\"\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                    out.flush()
                }
            }

            bridge.onError = { reportedError.set(it) }
            val proxy = ProxyConfig(
                label = "Test 407",
                type = ProxyType.HTTP,
                host = "127.0.0.1",
                port = mockUpstream.localPort,
                username = "bad",
                password = "creds",
            )
            val bridgePort = bridge.start(proxy)

            Socket("127.0.0.1", bridgePort).use { client ->
                client.soTimeout = 5000
                val out = client.getOutputStream()
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1))
                out.write("CONNECT browserleaks.com:443 HTTP/1.1\r\nHost: browserleaks.com:443\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                out.flush()

                val status = reader.readLine()
                assertTrue("Expected 502 status, got $status", status.startsWith("HTTP/1.1 502"))
            }

            assertTrue(
                "Expected 407 error detail, got ${reportedError.get()}",
                reportedError.get()?.contains("407") == true,
            )
        } finally {
            bridge.stop()
            mockUpstream.close()
            pool.shutdownNow()
        }
    }

    @Test
    fun `socks5 bridge authenticates and preserves immediate post-handshake bytes`() {
        val pool = Executors.newCachedThreadPool()
        val mockSocks = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val bridge = LocalProxyBridge()

        try {
            pool.execute {
                mockSocks.accept().use { s ->
                    s.soTimeout = 5000
                    val inp = s.getInputStream()
                    val out = s.getOutputStream()

                    // Greeting: VER, NMETHODS, METHODS...
                    val ver = inp.read()
                    val nMethods = inp.read()
                    val methods = ByteArray(nMethods) { inp.read().toByte() }
                    assertEquals(0x05, ver)
                    assertTrue(methods.contains(0x02))
                    out.write(byteArrayOf(0x05, 0x02))
                    out.flush()

                    // RFC 1929 auth
                    assertEquals(0x01, inp.read())
                    val uLen = inp.read()
                    val user = ByteArray(uLen) { inp.read().toByte() }.toString(StandardCharsets.UTF_8)
                    val pLen = inp.read()
                    val pass = ByteArray(pLen) { inp.read().toByte() }.toString(StandardCharsets.UTF_8)
                    assertEquals("suser", user)
                    assertEquals("spass", pass)
                    out.write(byteArrayOf(0x01, 0x00))
                    out.flush()

                    // CONNECT request
                    assertEquals(0x05, inp.read())
                    assertEquals(0x01, inp.read())
                    inp.read() // RSV
                    val atyp = inp.read()
                    assertEquals(0x03, atyp)
                    val dLen = inp.read()
                    val host = ByteArray(dLen) { inp.read().toByte() }.toString(StandardCharsets.UTF_8)
                    val port = (inp.read() shl 8) or inp.read()
                    assertEquals("browserleaks.com", host)
                    assertEquals(443, port)

                    // Send reply AND immediate payload in the SAME packet to catch any buffering bug
                    val reply = byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 80) +
                        "IMMEDIATE_OK\n".toByteArray(StandardCharsets.UTF_8)
                    out.write(reply)
                    out.flush()
                }
            }

            val proxy = ProxyConfig(
                label = "Test SOCKS5",
                type = ProxyType.SOCKS5,
                host = "127.0.0.1",
                port = mockSocks.localPort,
                username = "suser",
                password = "spass",
            )
            val bridgePort = bridge.start(proxy)

            Socket("127.0.0.1", bridgePort).use { client ->
                client.soTimeout = 5000
                val out = client.getOutputStream()
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1))
                out.write("CONNECT browserleaks.com:443 HTTP/1.1\r\nHost: browserleaks.com:443\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                out.flush()

                assertEquals("HTTP/1.1 200 Connection Established", reader.readLine())
                reader.readLine() // blank
                assertEquals("IMMEDIATE_OK", reader.readLine())
            }
        } finally {
            bridge.stop()
            mockSocks.close()
            pool.shutdownNow()
        }
    }

    @Test
    fun `connection logs capture tunnel events without exposing passwords`() {
        ConnectionLogStore.clear()
        val pool = Executors.newCachedThreadPool()
        val mockUpstream = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val bridge = LocalProxyBridge()

        try {
            pool.execute {
                mockUpstream.accept().use { s ->
                    s.soTimeout = 5000
                    val reader = BufferedReader(InputStreamReader(s.getInputStream(), StandardCharsets.ISO_8859_1))
                    while (!reader.readLine().isNullOrEmpty()) { /* drain */ }
                    val out = s.getOutputStream()
                    out.write("HTTP/1.1 407 Proxy Authentication Required\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                    out.flush()
                }
            }

            val secretPass = "super_secret_pw_99"
            val proxy = ProxyConfig(
                label = "Secret Test",
                type = ProxyType.HTTP,
                host = "127.0.0.1",
                port = mockUpstream.localPort,
                username = "tester",
                password = secretPass,
            )
            val port = bridge.start(proxy, profileName = "EU Profile")

            Socket("127.0.0.1", port).use { client ->
                client.soTimeout = 5000
                val out = client.getOutputStream()
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1))
                out.write("CONNECT browserleaks.com:443 HTTP/1.1\r\nHost: browserleaks.com:443\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                out.flush()
                reader.readLine()
            }

            val logs = ConnectionLogStore.entries.value
            assertTrue("Expected ERROR log entry", logs.any { it.level == LogLevel.ERROR && it.statusCode == 407 })
            assertTrue("Expected profile name tag", logs.any { it.profileName == "EU Profile" })
            val exported = ConnectionLogStore.formatForExport(logs)
            assertFalse("Logs must never expose proxy password", exported.contains(secretPass))
        } finally {
            bridge.stop()
            mockUpstream.close()
            pool.shutdownNow()
        }
    }
}
