package cn.luoluna.sweven.ai.net

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaviconSupportTest {

    @Test
    fun normalizeHttpUrl_handlesBareDomainAndWhitespace() {
        assertEquals("https://example.com/", FaviconSupport.normalizeHttpUrl("  example.com  ")?.toString())
        assertEquals("https://api.deepseek.com/v1", FaviconSupport.normalizeHttpUrl("https://api.deepseek.com/v1")?.toString())
        assertEquals("http://192.168.1.10:8080/v1", FaviconSupport.normalizeHttpUrl("http://192.168.1.10:8080/v1")?.toString())
        assertNull(FaviconSupport.normalizeHttpUrl(""))
        assertNull(FaviconSupport.normalizeHttpUrl("https://exa mple.com"))
    }

    @Test
    fun looksLikeSiteOrImageInput_acceptsDomainDataUriAndRejectsGarbage() {
        assertTrue(FaviconSupport.looksLikeSiteOrImageInput("openai.com"))
        assertTrue(FaviconSupport.looksLikeSiteOrImageInput("https://example.com/logo.png"))
        assertTrue(FaviconSupport.looksLikeSiteOrImageInput("data:image/png;base64,AAAA"))
        assertFalse(FaviconSupport.looksLikeSiteOrImageInput("not a url"))
        assertFalse(FaviconSupport.looksLikeSiteOrImageInput(""))
    }

    @Test
    fun rootHostOf_handlesCommonSuffixes() {
        assertEquals("deepseek.com", FaviconSupport.rootHostOf("api.deepseek.com"))
        assertEquals("bigmodel.cn", FaviconSupport.rootHostOf("open.bigmodel.cn"))
        assertEquals("example.com.cn", FaviconSupport.rootHostOf("api.example.com.cn"))
        assertEquals("example.co.uk", FaviconSupport.rootHostOf("api.sub.example.co.uk"))
        assertEquals("192.168.1.1", FaviconSupport.rootHostOf("192.168.1.1"))
    }

    @Test
    fun sitePagesFor_derivesOriginAndRootDomainWithoutGoogle() {
        val pages = FaviconSupport.sitePagesFor("https://api.deepseek.com/v1", maxSites = 4).map { it.toString() }
        assertEquals("https://api.deepseek.com/", pages[0])
        assertTrue(pages.contains("https://deepseek.com/"))
        assertTrue(pages.contains("https://www.deepseek.com/"))
        assertFalse(pages.any { it.contains("google") })
    }

    @Test
    fun parseIconLinks_resolvesRelativeBaseAndPrioritizesIcons() {
        val html = """
            <html><head>
              <base href="https://example.com/app/">
              <link rel="shortcut icon" href="../favicon.ico">
              <link rel="icon" type="image/svg+xml" href="/logo.svg">
              <link rel="apple-touch-icon" sizes="180x180" href="icons/apple.png">
              <link rel="icon" type="image/png" sizes="32x32" href="/static/icon32.png">
              <link rel="mask-icon" href="/mask.svg">
            </head></html>
        """.trimIndent()
        val links = FaviconSupport.parseIconLinks(html, "https://example.com/page")
        assertTrue("apple-touch-icon should resolve relative to base href, got $links", links.contains("https://example.com/app/icons/apple.png"))
        assertTrue(links.contains("https://example.com/favicon.ico"))
        assertTrue(links.contains("https://example.com/static/icon32.png"))
        assertTrue(links.indexOf("https://example.com/app/icons/apple.png") < links.indexOf("https://example.com/favicon.ico"))
        assertFalse(links.any { it.endsWith(".svg") })
    }

    @Test
    fun parseIconLinks_handlesUnquotedAttrsEntitiesAndDataUri() {
        val html = """
            <LINK REL="ICON" HREF='/img/a&amp;b.png'>
            <link rel=icon href=/plain.ico>
            <link rel="icon" href="data:image/png;base64,AAAA">
        """.trimIndent()
        val links = FaviconSupport.parseIconLinks(html, "https://foo.bar/")
        assertEquals("https://foo.bar/img/a&b.png", links[0])
        assertEquals("https://foo.bar/plain.ico", links[1])
        assertEquals("data:image/png;base64,AAAA", links[2])
    }

    @Test
    fun extractIcoCandidates_extractsEmbeddedPngInLargerSizeOrder() {
        val smallPng = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A, 1, 2)
        val largePng = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A, 3, 4, 5, 6)

        val ico = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 1, 0, 2, 0))
            // Entry 1: 16x16
            write(byteArrayOf(16, 16, 0, 0, 1, 0, 32, 0))
            write(le(smallPng.size.toLong(), 4))
            write(le(38L, 4))
            // Entry 2: 64x64
            write(byteArrayOf(64, 64, 0, 0, 1, 0, 32, 0))
            write(le(largePng.size.toLong(), 4))
            write(le(38L + smallPng.size, 4))
            write(smallPng)
            write(largePng)
        }.toByteArray()

        val extracted = FaviconSupport.extractIcoCandidates(ico)
        assertEquals(2, extracted.size)
        assertTrue(extracted[0].contentEquals(largePng))
        assertTrue(extracted[1].contentEquals(smallPng))
    }

    @Test
    fun regression_appsbStyleInlineXIcon_extractedLocallyAndNeverSentToOkHttp() {
        // 复刻 https://api.appsb.top/v1 返回的真实 HTML：<link rel="icon" href="data:image/x-icon;base64,AAABAAM...">
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A)
        val b64 = java.util.Base64.getEncoder().encodeToString(png)
        val html = """<link rel="icon" href="data:image/x-icon;base64,$b64">"""

        val links = FaviconSupport.parseIconLinks(html, "https://api.appsb.top/v1")
        assertEquals(1, links.size)
        assertTrue(links[0].startsWith("data:image/x-icon;base64,"))

        // 内联链接绝不能走 OkHttp：isHttpUrl 必须为 false
        assertFalse(FaviconSupport.isHttpUrl(links[0]))
        assertFalse(FaviconSupport.isHttpUrl("blob:https://example.com/123"))
        assertFalse(FaviconSupport.isHttpUrl("javascript:alert(1)"))

        // 能本地解码出正确字节
        val bytes = FaviconSupport.firstInlineImageBytes(links)
        assertNotNull(bytes)
        assertTrue(bytes!!.contentEquals(png))
    }

    @Test
    fun isHttpUrl_rejectsNonHttpSchemesAndInvalidUrls() {
        assertTrue(FaviconSupport.isHttpUrl("https://example.com/favicon.ico"))
        assertTrue(FaviconSupport.isHttpUrl("  http://example.com/a.png  "))
        assertFalse(FaviconSupport.isHttpUrl("data:image/png;base64,AAAA"))
        assertFalse(FaviconSupport.isHttpUrl("ftp://example.com/a.png"))
        assertFalse(FaviconSupport.isHttpUrl(""))
        assertFalse(FaviconSupport.isHttpUrl("http://bad host/x.png"))
    }

    @Test
    fun looksLikeHtml_detectsHtmlDespiteOctetStream() {
        assertTrue(FaviconSupport.looksLikeHtml("application/octet-stream", "<html><head></head></html>".toByteArray()))
        assertFalse(FaviconSupport.looksLikeHtml("image/png", byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())))
        assertNotNull(FaviconSupport.decodeHtml("中文".toByteArray(Charsets.UTF_8), "text/html; charset=utf-8"))
    }

    private fun le(value: Long, count: Int): ByteArray =
        ByteArray(count) { i -> ((value ushr (8 * i)) and 0xFF).toByte() }
}
