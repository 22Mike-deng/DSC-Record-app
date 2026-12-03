package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class KeywordFilterTest {

    private fun keyword(id: Long, text: String) = Keyword(
        id = id,
        kind = KeywordKind.IMAGE,
        categoryCode = "STYLE",
        text = text,
    )

    private val sample = listOf(
        keyword(1, "赛博朋克夜景"),
        keyword(2, "赛博朋克 霓虹灯"),
        keyword(3, "Cyberpunk Neon"),
        keyword(4, "水墨风"),
    )

    @Test
    fun `空查询返回全部关键词`() {
        assertEquals(sample, KeywordFilter.filter(sample, ""))
        assertEquals(sample, KeywordFilter.filter(sample, "   "))
    }

    @Test
    fun `按包含关系模糊匹配`() {
        val result = KeywordFilter.filter(sample, "朋克")
        assertEquals(listOf(1L, 2L), result.map { it.id })
    }

    @Test
    fun `英文匹配忽略大小写`() {
        val result = KeywordFilter.filter(sample, "cyBER")
        assertEquals(listOf(3L), result.map { it.id })
    }

    @Test
    fun `多个词需要全部命中`() {
        val result = KeywordFilter.filter(sample, "赛博 霓虹")
        assertEquals(listOf(2L), result.map { it.id })
    }

    @Test
    fun `没有命中时返回空列表`() {
        assertEquals(emptyList<Keyword>(), KeywordFilter.filter(sample, "油画"))
    }

    @Test
    fun `全角空格也作为分隔符`() {
        assertEquals(
            listOf("赛博", "霓虹"),
            KeywordFilter.terms("赛博\u3000霓虹"),
        )
    }
}
