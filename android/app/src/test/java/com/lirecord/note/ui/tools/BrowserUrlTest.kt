package com.lirecord.note.ui.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserUrlTest {

    @Test
    fun `省略协议时补成 https`() {
        assertEquals("https://example.com", normalizeBrowserUrl("example.com"))
        assertEquals("https://example.com", normalizeBrowserUrl("  example.com  "))
    }

    @Test
    fun `显式 http 与 https 原样保留`() {
        assertEquals("http://example.com/a", normalizeBrowserUrl("http://example.com/a"))
        assertEquals("https://example.com/a?b=1", normalizeBrowserUrl("https://example.com/a?b=1"))
    }

    @Test
    fun `非网页协议被拒绝`() {
        assertNull(normalizeBrowserUrl("ftp://example.com"))
        assertNull(normalizeBrowserUrl("file:///sdcard/a.jpg"))
        assertNull(normalizeBrowserUrl("javascript://alert(1)"))
    }

    @Test
    fun `空输入与没有主机名被拒绝`() {
        assertNull(normalizeBrowserUrl(""))
        assertNull(normalizeBrowserUrl("   "))
        assertNull(normalizeBrowserUrl("https://"))
    }

    @Test
    fun `带端口与路径的地址可用`() {
        assertEquals(
            "https://example.com:8443/path",
            normalizeBrowserUrl("example.com:8443/path"),
        )
    }
}
