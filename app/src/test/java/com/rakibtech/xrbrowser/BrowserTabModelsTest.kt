package com.rakibtech.xrbrowser

import android.webkit.WebView
import com.rakibtech.xrbrowser.data.model.VeilUrls
import com.rakibtech.xrbrowser.ui.screens.ContextMenuTargetType
import com.rakibtech.xrbrowser.ui.screens.displayHostForUrl
import com.rakibtech.xrbrowser.ui.screens.isHttpUrl
import com.rakibtech.xrbrowser.ui.screens.isOpenableWebUrl
import com.rakibtech.xrbrowser.ui.screens.resolveContextMenuTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserTabModelsTest {

    @Test
    fun `link hit test extracts href and title`() {
        val target = resolveContextMenuTarget(
            hitType = WebView.HitTestResult.SRC_ANCHOR_TYPE,
            hitExtra = "https://example.com/fallback",
            hrefUrl = "https://example.com/article",
            imageSrc = null,
            title = "Example Article",
        )
        assertNotNull(target)
        assertEquals(ContextMenuTargetType.LINK, target!!.type)
        assertEquals("https://example.com/article", target.linkUrl)
        assertEquals("Example Article", target.title)
    }

    @Test
    fun `linked image hit test extracts both href and image src`() {
        val target = resolveContextMenuTarget(
            hitType = WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
            hitExtra = "https://cdn.example.com/photo.jpg",
            hrefUrl = "https://example.com/gallery",
            imageSrc = "https://cdn.example.com/photo.jpg",
            title = "Gallery Photo",
        )
        assertNotNull(target)
        assertEquals(ContextMenuTargetType.IMAGE_LINK, target!!.type)
        assertEquals("https://example.com/gallery", target.linkUrl)
        assertEquals("https://cdn.example.com/photo.jpg", target.imageUrl)
        assertEquals("https://example.com/gallery", target.primaryUrl)
    }

    @Test
    fun `standalone image hit test falls back to extra`() {
        val target = resolveContextMenuTarget(
            hitType = WebView.HitTestResult.IMAGE_TYPE,
            hitExtra = "https://cdn.example.com/banner.png",
            hrefUrl = null,
            imageSrc = null,
            title = null,
        )
        assertNotNull(target)
        assertEquals(ContextMenuTargetType.IMAGE, target!!.type)
        assertEquals("https://cdn.example.com/banner.png", target.imageUrl)
    }

    @Test
    fun `javascript pseudo links and unknown types return null`() {
        assertNull(
            resolveContextMenuTarget(
                hitType = WebView.HitTestResult.SRC_ANCHOR_TYPE,
                hitExtra = "javascript:void(0)",
                hrefUrl = "javascript:void(0)",
                imageSrc = null,
                title = "Toggle",
            ),
        )
        assertNull(
            resolveContextMenuTarget(
                hitType = WebView.HitTestResult.EDIT_TEXT_TYPE,
                hitExtra = null,
                hrefUrl = null,
                imageSrc = null,
                title = null,
            ),
        )
    }

    @Test
    fun `email phone and geo targets resolve properly`() {
        val email = resolveContextMenuTarget(
            WebView.HitTestResult.EMAIL_TYPE,
            "user@example.com",
            null,
            null,
            null,
        )
        assertEquals(ContextMenuTargetType.EMAIL, email?.type)
        assertEquals("user@example.com", email?.linkUrl)

        val phone = resolveContextMenuTarget(
            WebView.HitTestResult.PHONE_TYPE,
            "+15551234567",
            null,
            null,
            null,
        )
        assertEquals(ContextMenuTargetType.PHONE, phone?.type)
        assertEquals("+15551234567", phone?.linkUrl)

        val geo = resolveContextMenuTarget(
            WebView.HitTestResult.GEO_TYPE,
            "23.8103,90.4125",
            null,
            null,
            null,
        )
        assertEquals(ContextMenuTargetType.GEO, geo?.type)
        assertEquals("23.8103,90.4125", geo?.linkUrl)
    }

    @Test
    fun `url classification and host formatting work accurately`() {
        assertTrue(isOpenableWebUrl("https://browserleaks.com/ip"))
        assertTrue(isOpenableWebUrl("http://example.com"))
        assertTrue(isOpenableWebUrl(VeilUrls.LAB_URL))
        assertFalse(isOpenableWebUrl("javascript:alert(1)"))
        assertFalse(isOpenableWebUrl("about:blank"))

        assertTrue(isHttpUrl("https://example.com/a.png"))
        assertFalse(isHttpUrl(VeilUrls.LAB_URL))

        assertEquals("veil://lab", displayHostForUrl(VeilUrls.LAB_URL))
        assertEquals("browserleaks.com", displayHostForUrl("https://www.browserleaks.com/ip"))
    }
}
