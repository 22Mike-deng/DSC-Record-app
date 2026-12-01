package com.lirecord.note.data.keyword

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordImportParserTest {

    @Test
    fun `按换行与常见分隔符拆分`() {
        val result = KeywordImportParser.parse("赛博朋克\n霓虹灯,浅景深、丁达尔效应；85mm")
        assertEquals(listOf("赛博朋克", "霓虹灯", "浅景深", "丁达尔效应", "85mm"), result)
    }

    @Test
    fun `去掉编号与项目符号`() {
        val result = KeywordImportParser.parse("1. 广角镜头\n2、长焦\n- 柔光\n• 逆光")
        assertEquals(listOf("广角镜头", "长焦", "柔光", "逆光"), result)
    }

    @Test
    fun `忽略大小写去重`() {
        val result = KeywordImportParser.parse("Cyberpunk\ncyberpunk\nCYBERPUNK")
        assertEquals(listOf("Cyberpunk"), result)
    }

    @Test
    fun `去掉引号与句末标点`() {
        assertEquals("赛博朋克", KeywordImportParser.clean("「赛博朋克」。"))
        assertEquals("柔光", KeywordImportParser.clean("\"柔光\""))
    }

    @Test
    fun `空文本返回空列表`() {
        assertTrue(KeywordImportParser.parse("   \n\n ").isEmpty())
    }

    @Test
    fun `超长关键词被截断到上限`() {
        val long = "长".repeat(80)
        val result = KeywordImportParser.parse(long)
        assertEquals(40, result.first().length)
    }

    @Test
    fun `diff 区分新增与重复`() {
        val diff = KeywordImportParser.diff(
            existing = listOf("赛博朋克", "霓虹灯"),
            incoming = listOf("赛博朋克", "浅景深", "浅景深", "逆光"),
        )
        assertEquals(listOf("浅景深", "逆光"), diff.fresh)
        assertEquals(2, diff.duplicate)
    }

    @Test
    fun `批量导出文本可按行重新解析`() {
        val items = listOf("广角", "柔光", "特写")
        val text = KeywordImportParser.toBulkText(items)
        assertEquals(items, KeywordImportParser.parse(text))
    }
}
