package com.rakibtech.xrbrowser.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Entity(tableName = "custom_fingerprints")
data class CustomFingerprintEntity(
    @PrimaryKey val id: String = "custom_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val vendorTag: String = "Custom Print",
    val category: DeviceCategory = DeviceCategory.ANDROID,
    val osName: String = "Android",
    val osVersion: String = "15",
    val browserName: String = "Chrome",
    val browserVersion: String = "134.0",
    val userAgent: String,
    val platform: String = "Linux armv8l",
    val screenWidth: Int = 412,
    val screenHeight: Int = 915,
    val devicePixelRatio: Float = 3f,
    val hardwareConcurrency: Int = 8,
    val deviceMemoryGb: Int = 8,
    val webglVendor: String = "Qualcomm",
    val webglRenderer: String = "Adreno (TM) 750",
    val defaultTimezone: String = "America/New_York",
    val defaultLanguage: String = "en-US",
    val touchPoints: Int = 5,
    val isDesktop: Boolean = false,
    val realismScore: Int = 96,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toDeviceFingerprint(): DeviceFingerprint = DeviceFingerprint(
        id = id,
        name = name,
        vendorTag = vendorTag,
        category = category,
        osName = osName,
        osVersion = osVersion,
        browserName = browserName,
        browserVersion = browserVersion,
        userAgent = userAgent,
        platform = platform,
        screenWidth = screenWidth,
        screenHeight = screenHeight,
        devicePixelRatio = devicePixelRatio,
        hardwareConcurrency = hardwareConcurrency,
        deviceMemoryGb = deviceMemoryGb,
        webglVendor = webglVendor,
        webglRenderer = webglRenderer,
        defaultTimezone = defaultTimezone,
        defaultLanguage = defaultLanguage,
        touchPoints = touchPoints,
        isDesktop = isDesktop,
        isPremium = false,
        realismScore = realismScore.coerceIn(50, 100),
    )

    companion object {
        fun fromDeviceFingerprint(fp: DeviceFingerprint): CustomFingerprintEntity =
            CustomFingerprintEntity(
                id = if (fp.id.startsWith("custom_")) fp.id else "custom_${UUID.randomUUID().toString().take(8)}",
                name = fp.name,
                vendorTag = fp.vendorTag.ifBlank { "Custom Print" },
                category = fp.category,
                osName = fp.osName,
                osVersion = fp.osVersion,
                browserName = fp.browserName,
                browserVersion = fp.browserVersion,
                userAgent = fp.userAgent,
                platform = fp.platform,
                screenWidth = fp.screenWidth,
                screenHeight = fp.screenHeight,
                devicePixelRatio = fp.devicePixelRatio,
                hardwareConcurrency = fp.hardwareConcurrency,
                deviceMemoryGb = fp.deviceMemoryGb,
                webglVendor = fp.webglVendor,
                webglRenderer = fp.webglRenderer,
                defaultTimezone = fp.defaultTimezone,
                defaultLanguage = fp.defaultLanguage,
                touchPoints = fp.touchPoints,
                isDesktop = fp.isDesktop,
                realismScore = fp.realismScore,
            )
    }
}

sealed class FingerprintJsonResult {
    data class Success(val items: List<CustomFingerprintEntity>) : FingerprintJsonResult()
    data class Error(val message: String) : FingerprintJsonResult()
}

object DeviceFingerprintJson {
    val sampleTemplate: String = """
{
  "name": "Galaxy S24 FE Custom",
  "vendorTag": "Samsung Custom",
  "category": "ANDROID",
  "osName": "Android",
  "osVersion": "15",
  "browserName": "Chrome",
  "browserVersion": "134.0",
  "userAgent": "Mozilla/5.0 (Linux; Android 15; SM-S721B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.95 Mobile Safari/537.36",
  "platform": "Linux armv8l",
  "screenWidth": 412,
  "screenHeight": 915,
  "devicePixelRatio": 2.625,
  "hardwareConcurrency": 8,
  "deviceMemoryGb": 8,
  "webglVendor": "ARM",
  "webglRenderer": "Xclipse 940",
  "defaultTimezone": "Europe/London",
  "defaultLanguage": "en-GB",
  "touchPoints": 5,
  "isDesktop": false,
  "realismScore": 97
}
    """.trimIndent()

    fun parse(rawJson: String): FingerprintJsonResult {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) {
            return FingerprintJsonResult.Error("Paste a JSON object or array of fingerprints first.")
        }
        return try {
            val parsed = mutableListOf<CustomFingerprintEntity>()
            if (trimmed.startsWith("[")) {
                val arr = JSONArray(trimmed)
                if (arr.length() == 0) {
                    return FingerprintJsonResult.Error("JSON array is empty.")
                }
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i)
                        ?: return FingerprintJsonResult.Error("Item #${i + 1} is not a valid JSON object.")
                    parsed.add(parseObject(obj, i + 1))
                }
            } else if (trimmed.startsWith("{")) {
                parsed.add(parseObject(JSONObject(trimmed), 1))
            } else {
                return FingerprintJsonResult.Error("JSON must start with '{' (single) or '[' (array).")
            }
            FingerprintJsonResult.Success(parsed)
        } catch (e: IllegalArgumentException) {
            FingerprintJsonResult.Error(e.message ?: "Invalid fingerprint fields.")
        } catch (e: Exception) {
            FingerprintJsonResult.Error("JSON syntax error: ${e.localizedMessage ?: "unable to parse"}")
        }
    }

    private fun parseObject(obj: JSONObject, index: Int): CustomFingerprintEntity {
        val name = obj.optString("name").trim()
        val ua = obj.optString("userAgent", obj.optString("user_agent")).trim()
        if (name.isBlank()) {
            throw IllegalArgumentException("Item #$index is missing required field \"name\".")
        }
        if (ua.isBlank()) {
            throw IllegalArgumentException("Item #$index is missing required field \"userAgent\".")
        }

        val categoryRaw = obj.optString("category", "ANDROID").trim().uppercase()
        val category = runCatching { DeviceCategory.valueOf(categoryRaw) }
            .getOrDefault(DeviceCategory.ANDROID)

        val isDesktop = obj.optBoolean(
            "isDesktop",
            category in setOf(DeviceCategory.MACOS, DeviceCategory.WINDOWS, DeviceCategory.LINUX),
        )
        val defaultPlatform = when (category) {
            DeviceCategory.IOS -> "iPhone"
            DeviceCategory.MACOS, DeviceCategory.TABLET -> "MacIntel"
            DeviceCategory.WINDOWS -> "Win32"
            DeviceCategory.LINUX -> "Linux x86_64"
            DeviceCategory.ANDROID -> "Linux armv8l"
        }

        val width = obj.optInt("screenWidth", if (isDesktop) 1920 else 412).coerceIn(240, 7680)
        val height = obj.optInt("screenHeight", if (isDesktop) 1080 else 915).coerceIn(240, 4320)
        val dpr = obj.optDouble("devicePixelRatio", if (isDesktop) 1.0 else 3.0).toFloat().coerceIn(1f, 5f)
        val rawCores = obj.optInt("hardwareConcurrency", 8).coerceIn(2, 32)
        val cores = if (rawCores > 2 && rawCores % 2 == 1) rawCores - 1 else rawCores
        val rawMemory = obj.optInt("deviceMemoryGb", obj.optInt("deviceMemory", 8)).coerceIn(1, 128)
        val memory = when {
            rawMemory <= 1 -> 1
            rawMemory <= 2 -> 2
            rawMemory <= 4 -> 4
            else -> 8
        }
        val touch = obj.optInt("touchPoints", if (isDesktop) 0 else 5).coerceIn(0, 20)
        val score = obj.optInt("realismScore", 95).coerceIn(50, 100)

        return CustomFingerprintEntity(
            name = name,
            vendorTag = obj.optString("vendorTag", "Custom JSON").trim().ifBlank { "Custom JSON" },
            category = category,
            osName = obj.optString("osName", category.label).trim().ifBlank { category.label },
            osVersion = obj.optString("osVersion", "15").trim().ifBlank { "15" },
            browserName = obj.optString("browserName", "Chrome").trim().ifBlank { "Chrome" },
            browserVersion = obj.optString("browserVersion", "134.0").trim().ifBlank { "134.0" },
            userAgent = ua,
            platform = obj.optString("platform", defaultPlatform).trim().ifBlank { defaultPlatform },
            screenWidth = width,
            screenHeight = height,
            devicePixelRatio = dpr,
            hardwareConcurrency = cores,
            deviceMemoryGb = memory,
            webglVendor = obj.optString("webglVendor", "Google Inc.").trim().ifBlank { "Google Inc." },
            webglRenderer = obj.optString("webglRenderer", "ANGLE Generic").trim().ifBlank { "ANGLE Generic" },
            defaultTimezone = obj.optString("defaultTimezone", obj.optString("timezone", "America/New_York"))
                .trim().ifBlank { "America/New_York" },
            defaultLanguage = obj.optString("defaultLanguage", obj.optString("language", "en-US"))
                .trim().ifBlank { "en-US" },
            touchPoints = touch,
            isDesktop = isDesktop,
            realismScore = score,
        )
    }

    fun toJsonString(fp: DeviceFingerprint): String = JSONObject().apply {
        put("name", fp.name)
        put("vendorTag", fp.vendorTag)
        put("category", fp.category.name)
        put("osName", fp.osName)
        put("osVersion", fp.osVersion)
        put("browserName", fp.browserName)
        put("browserVersion", fp.browserVersion)
        put("userAgent", fp.userAgent)
        put("platform", fp.platform)
        put("screenWidth", fp.screenWidth)
        put("screenHeight", fp.screenHeight)
        put("devicePixelRatio", fp.devicePixelRatio.toDouble())
        put("hardwareConcurrency", fp.hardwareConcurrency)
        put("deviceMemoryGb", fp.deviceMemoryGb)
        put("webglVendor", fp.webglVendor)
        put("webglRenderer", fp.webglRenderer)
        put("defaultTimezone", fp.defaultTimezone)
        put("defaultLanguage", fp.defaultLanguage)
        put("touchPoints", fp.touchPoints)
        put("isDesktop", fp.isDesktop)
        put("realismScore", fp.realismScore)
    }.toString(2)
}
