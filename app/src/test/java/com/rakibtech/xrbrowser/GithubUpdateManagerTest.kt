package com.rakibtech.xrbrowser

import com.rakibtech.xrbrowser.data.network.GithubUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GithubUpdateManagerTest {

    @Test
    fun `parseRepoSlug handles owner-repo and full github urls`() {
        assertEquals("owner/xr-browser", GithubUpdateManager.parseRepoSlug("owner/xr-browser"))
        assertEquals("owner/xr-browser", GithubUpdateManager.parseRepoSlug("https://github.com/owner/xr-browser"))
        assertEquals("owner/xr-browser", GithubUpdateManager.parseRepoSlug("https://github.com/owner/xr-browser.git/"))
        assertEquals("owner/xr-browser", GithubUpdateManager.parseRepoSlug("https://github.com/owner/xr-browser/releases"))
        assertNull(GithubUpdateManager.parseRepoSlug("not-a-repo"))
        assertNull(GithubUpdateManager.parseRepoSlug(""))
    }

    @Test
    fun `compareVersions compares semantic versions correctly`() {
        assertTrue(GithubUpdateManager.compareVersions("v1.0.2", "1.0.1") > 0)
        assertTrue(GithubUpdateManager.compareVersions("1.2.0", "1.1.9") > 0)
        assertTrue(GithubUpdateManager.compareVersions("2.0", "1.9.9") > 0)
        assertEquals(0, GithubUpdateManager.compareVersions("v1.0.1", "1.0.1"))
        assertTrue(GithubUpdateManager.compareVersions("1.0.0", "1.0.1") < 0)
    }

    @Test
    fun `formatBytes speed and eta format cleanly`() {
        assertEquals("0 B", GithubUpdateManager.formatBytes(0))
        assertEquals("512 KB", GithubUpdateManager.formatBytes(512L * 1024L))
        assertEquals("12.5 MB", GithubUpdateManager.formatBytes((12.5 * 1024 * 1024).toLong()))
        assertEquals("500 KB/s", GithubUpdateManager.formatSpeed(500.0 * 1024.0))
        assertEquals("2.50 MB/s", GithubUpdateManager.formatSpeed(2.5 * 1024.0 * 1024.0))
        assertEquals("45s left", GithubUpdateManager.formatEta(45))
        assertEquals("2m 5s left", GithubUpdateManager.formatEta(125))
    }
}
