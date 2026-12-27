package com.rakibtech.xrbrowser.data.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class LogLevel(val label: String) {
    OK("OK"),
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERROR"),
    LEAK("LEAK"),
}

enum class LogCategory(val label: String) {
    PROXY("PROXY"),
    HTTP("HTTP"),
    WEBRTC("WEBRTC"),
    BROWSER("BROWSER"),
    TEST("TEST"),
}

data class ConnectionLogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: LogLevel,
    val category: LogCategory,
    val title: String,
    val detail: String = "",
    val targetHost: String? = null,
    val statusCode: Int? = null,
    val latencyMs: Int? = null,
    val profileName: String? = null,
)

/**
 * Thread-safe in-memory ring buffer for live proxy, browser, error, and leak-shield telemetry.
 * Never stores proxy passwords or raw Proxy-Authorization headers.
 */
object ConnectionLogStore {
    const val MAX_ENTRIES = 500

    private val idCounter = AtomicLong(1L)
    private val lock = Any()
    private val _entries = MutableStateFlow<List<ConnectionLogEntry>>(emptyList())
    val entries: StateFlow<List<ConnectionLogEntry>> = _entries.asStateFlow()

    fun log(
        level: LogLevel,
        category: LogCategory,
        title: String,
        detail: String = "",
        targetHost: String? = null,
        statusCode: Int? = null,
        latencyMs: Int? = null,
        profileName: String? = null,
    ) {
        val entry = ConnectionLogEntry(
            id = idCounter.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            level = level,
            category = category,
            title = title.take(140),
            detail = detail.take(280),
            targetHost = targetHost?.take(120),
            statusCode = statusCode,
            latencyMs = latencyMs,
            profileName = profileName?.take(48),
        )
        synchronized(lock) {
            val current = _entries.value
            val updated = ArrayList<ConnectionLogEntry>(minOf(current.size + 1, MAX_ENTRIES))
            updated.add(entry)
            val keep = (MAX_ENTRIES - 1).coerceAtMost(current.size)
            for (i in 0 until keep) {
                updated.add(current[i])
            }
            _entries.value = updated
        }
    }

    fun ok(
        category: LogCategory,
        title: String,
        detail: String = "",
        targetHost: String? = null,
        statusCode: Int? = null,
        latencyMs: Int? = null,
        profileName: String? = null,
    ) = log(LogLevel.OK, category, title, detail, targetHost, statusCode, latencyMs, profileName)

    fun info(
        category: LogCategory,
        title: String,
        detail: String = "",
        targetHost: String? = null,
        profileName: String? = null,
    ) = log(LogLevel.INFO, category, title, detail, targetHost, null, null, profileName)

    fun warn(
        category: LogCategory,
        title: String,
        detail: String = "",
        targetHost: String? = null,
        statusCode: Int? = null,
        profileName: String? = null,
    ) = log(LogLevel.WARN, category, title, detail, targetHost, statusCode, null, profileName)

    fun error(
        category: LogCategory,
        title: String,
        detail: String = "",
        targetHost: String? = null,
        statusCode: Int? = null,
        latencyMs: Int? = null,
        profileName: String? = null,
    ) = log(LogLevel.ERROR, category, title, detail, targetHost, statusCode, latencyMs, profileName)

    fun leak(
        category: LogCategory,
        title: String,
        detail: String = "",
        targetHost: String? = null,
        profileName: String? = null,
    ) = log(LogLevel.LEAK, category, title, detail, targetHost, null, null, profileName)

    fun clear() {
        synchronized(lock) {
            _entries.value = emptyList()
        }
    }

    fun formatTimestamp(timestampMs: Long): String {
        val formatter = SimpleDateFormat("HH:mm:ss", Locale.US)
        return formatter.format(Date(timestampMs))
    }

    fun formatForExport(list: List<ConnectionLogEntry>): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        return buildString {
            appendLine("# XR Browser Connection & Leak Logs (${list.size} entries)")
            list.forEach { entry ->
                append('[')
                append(formatter.format(Date(entry.timestampMs)))
                append("] [")
                append(entry.level.label)
                append("] [")
                append(entry.category.label)
                append("] ")
                entry.profileName?.let { append("($it) ") }
                append(entry.title)
                if (entry.detail.isNotBlank()) {
                    append(" — ")
                    append(entry.detail)
                }
                entry.latencyMs?.let { append(" [${it}ms]") }
                appendLine()
            }
        }
    }
}
