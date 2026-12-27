package com.rakibtech.xrbrowser.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.net.URI

enum class ProxyType(val scheme: String, val label: String) {
    HTTP("http", "HTTP"),
    HTTPS("https", "HTTPS"),
    SOCKS5("socks5", "SOCKS5"),
}

enum class ProxyStatus(val label: String) {
    UNTESTED("Untested"),
    CHECKING("Testing"),
    ONLINE("Online"),
    OFFLINE("Unreachable"),
}

@Entity(tableName = "proxies")
data class ProxyConfig(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val type: ProxyType = ProxyType.HTTP,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    val regionLabel: String = "",
    val lastStatus: ProxyStatus = ProxyStatus.UNTESTED,
    val lastLatencyMs: Int? = null,
    val lastResolvedIp: String? = null,
    val lastCheckedAt: Long? = null,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val hasAuth: Boolean
        get() = username.isNotBlank()

    val endpoint: String
        get() = "$host:$port"

    val proxyRuleUri: String
        get() = "${type.scheme}://$host:$port"
}

object ProxyParser {
    /**
     * Parses common proxy formats:
     * - http://user:pass@host:port
     * - socks5://host:port
     * - host:port:user:pass
     * - host:port
     */
    fun parse(rawInput: String, defaultType: ProxyType = ProxyType.HTTP): ProxyConfig? {
        val raw = rawInput.trim()
        if (raw.isBlank()) return null

        return try {
            if (raw.contains("://")) {
                val uri = URI(raw)
                val host = uri.host ?: return null
                val port = if (uri.port in 1..65535) uri.port else return null
                val type = when (uri.scheme?.lowercase()) {
                    "https" -> ProxyType.HTTPS
                    "socks5", "socks" -> ProxyType.SOCKS5
                    else -> ProxyType.HTTP
                }
                val userInfo = uri.userInfo?.split(":", limit = 2)
                val user = userInfo?.getOrNull(0).orEmpty()
                val pass = userInfo?.getOrNull(1).orEmpty()
                ProxyConfig(
                    label = "${type.label} $host",
                    type = type,
                    host = host,
                    port = port,
                    username = user,
                    password = pass,
                )
            } else {
                val parts = raw.split(":", limit = 4)
                if (parts.size < 2) return null
                val host = parts[0].trim()
                val port = parts[1].trim().toIntOrNull() ?: return null
                if (host.isBlank() || port !in 1..65535) return null
                val user = parts.getOrNull(2)?.trim().orEmpty()
                val pass = parts.getOrNull(3)?.trim().orEmpty()
                ProxyConfig(
                    label = "${defaultType.label} $host",
                    type = defaultType,
                    host = host,
                    port = port,
                    username = user,
                    password = pass,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun parseBulk(rawText: String, defaultType: ProxyType = ProxyType.HTTP): List<ProxyConfig> {
        return rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .mapNotNull { parse(it, defaultType) }
    }
}
