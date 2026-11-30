package com.lirecord.note.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** `image_urls` 列的编解码，兼容迁移后的空串与损坏内容。 */
class RecordImageUrlsTest {

    @Test
    fun `空串解码为空列表`() {
        assertTrue(RecordImageUrls.decode("").isEmpty())
        assertTrue(RecordImageUrls.decode("   ").isEmpty())
    }

    @Test
    fun `编解码可往返`() {
        val urls = listOf("https://a.com/2.jpg", "https://a.com/3.jpg")
        assertEquals(urls, RecordImageUrls.decode(RecordImageUrls.encode(urls)))
    }

    @Test
    fun `空列表编码为空串`() {
        assertEquals("", RecordImageUrls.encode(emptyList()))
    }

    @Test
    fun `损坏内容不会崩溃`() {
        assertTrue(RecordImageUrls.decode("not-a-json").isEmpty())
        assertTrue(RecordImageUrls.decode("[1,2,3]").isEmpty())
    }
}
