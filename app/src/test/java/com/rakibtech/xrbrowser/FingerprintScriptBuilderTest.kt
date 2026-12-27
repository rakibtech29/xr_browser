package com.rakibtech.xrbrowser

import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.FingerprintVault
import com.rakibtech.xrbrowser.engine.FingerprintScriptBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerprintScriptBuilderTest {

    @Test
    fun `deviceMemory is clamped strictly to valid W3C Chromium buckets`() {
        assertEquals(1, FingerprintScriptBuilder.normalizeDeviceMemoryGb(0))
        assertEquals(1, FingerprintScriptBuilder.normalizeDeviceMemoryGb(1))
        assertEquals(2, FingerprintScriptBuilder.normalizeDeviceMemoryGb(2))
        assertEquals(4, FingerprintScriptBuilder.normalizeDeviceMemoryGb(3))
        assertEquals(4, FingerprintScriptBuilder.normalizeDeviceMemoryGb(4))
        assertEquals(8, FingerprintScriptBuilder.normalizeDeviceMemoryGb(6))
        assertEquals(8, FingerprintScriptBuilder.normalizeDeviceMemoryGb(8))
        assertEquals(8, FingerprintScriptBuilder.normalizeDeviceMemoryGb(12))
        assertEquals(8, FingerprintScriptBuilder.normalizeDeviceMemoryGb(16))
        assertEquals(8, FingerprintScriptBuilder.normalizeDeviceMemoryGb(32))
    }

    @Test
    fun `hardwareConcurrency is clamped to valid even core counts`() {
        assertEquals(2, FingerprintScriptBuilder.normalizeHardwareConcurrency(0))
        assertEquals(2, FingerprintScriptBuilder.normalizeHardwareConcurrency(1))
        assertEquals(4, FingerprintScriptBuilder.normalizeHardwareConcurrency(4))
        assertEquals(6, FingerprintScriptBuilder.normalizeHardwareConcurrency(6))
        assertEquals(8, FingerprintScriptBuilder.normalizeHardwareConcurrency(9))
        assertEquals(16, FingerprintScriptBuilder.normalizeHardwareConcurrency(16))
        assertEquals(32, FingerprintScriptBuilder.normalizeHardwareConcurrency(128))
    }

    @Test
    fun `all built-in presets have W3C valid deviceMemory and hardwareConcurrency`() {
        val validBuckets = setOf(1, 2, 4, 8)
        FingerprintVault.presets.forEach { preset ->
            assertTrue("${preset.name} has invalid deviceMemory=${preset.deviceMemoryGb}", preset.deviceMemoryGb in validBuckets)
            assertTrue("${preset.name} has invalid cores=${preset.hardwareConcurrency}", preset.hardwareConcurrency in 2..32 && preset.hardwareConcurrency % 2 == 0)
        }
    }

    @Test
    fun `sanitizeUserAgent removes Android WebView wv token`() {
        val raw = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/134.0.6998.95 Mobile Safari/537.36"
        val clean = FingerprintScriptBuilder.sanitizeUserAgent(raw)
        assertFalse(clean.contains("; wv"))
        assertFalse(clean.contains("Version/4.0 "))
        assertTrue(clean.contains("Chrome/134.0.6998.95"))
    }

    @Test
    fun `chromium profile injects window chrome, userAgentData, and capped deviceMemory`() {
        val preset = FingerprintVault.findById("android_s25_ultra")
        val profile = BrowserProfile.fromPreset(name = "Test Chrome", preset = preset).copy(
            deviceMemoryGb = 16,
            hardwareConcurrency = 9,
        )
        val script = FingerprintScriptBuilder.buildInjectionScript(profile)
        assertTrue(script.contains("Object.defineProperty(window, 'chrome'"))
        assertTrue(script.contains("defineProp(Navigator.prototype, 'userAgentData'"))
        assertTrue(script.contains("defineProp(Navigator.prototype, 'deviceMemory', () => 8);"))
        assertTrue(script.contains("defineProp(Navigator.prototype, 'hardwareConcurrency', () => 8);"))
        assertTrue(script.contains("platform: \"Android\""))
    }

    @Test
    fun `safari and firefox profiles hide window chrome and deviceMemory`() {
        val safariProfile = BrowserProfile.fromPreset(
            name = "Test Safari",
            preset = FingerprintVault.findById("ios_16_pro_max"),
        )
        val safariScript = FingerprintScriptBuilder.buildInjectionScript(safariProfile)
        assertFalse(safariScript.contains("Object.defineProperty(window, 'chrome', {\n                        value: chromeObj"))
        assertTrue(safariScript.contains("() => undefined, 'get deviceMemory'"))

        val firefoxProfile = BrowserProfile.fromPreset(
            name = "Test Firefox",
            preset = FingerprintVault.findById("linux_ubuntu_firefox"),
        )
        val firefoxScript = FingerprintScriptBuilder.buildInjectionScript(firefoxProfile)
        assertTrue(firefoxScript.contains("Non-Chromium profile"))
        assertTrue(firefoxScript.contains("() => undefined, 'get deviceMemory'"))
    }
}
