package com.lirecord.note.domain.model

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [PromptFilter] 的边界行为（基础用例见 PromptFilterTest）。
 *
 * 这里专门钉死「客户端过滤」带来的语义：不用 SQL LIKE，所以 `%` `_` `\` 都是普通字符；
 * 空白（含全角空格、换行、Tab）都分词；非 ASCII 同样折叠大小写；
 * 标题与正文拼在一起时不会跨字段拼出一个假命中。
 */
class PromptFilterEdgeCaseTest {

    private fun prompt(id: Long, title: String, text: String) = Prompt(
        id = id,
        kind = KeywordKind.IMAGE,
        categoryCode = "PORTRAIT",
        title = title,
        prompt = text,
        createdAt = Instant.ofEpochMilli(1_700_000_000_000),
        updatedAt = Instant.ofEpochMilli(1_700_000_000_000),
    )

    private val boundary = prompt(id = 1L, title = "雨夜街景", text = "霓虹灯牌，湿润路面")
    private val percent = prompt(id = 2L, title = "", text = "100% 纯棉，_下划线_，C:\\path\\to\\file")
    private val cyrillic = prompt(id = 3L, title = "ПРИВЕТ", text = "мир и труд")
    private val all = listOf(boundary, percent, cyrillic)

    @Test
    fun `词项不会被跨字段拼出来的假命中`() {
        // 标题「…街景」+ 换行 + 正文「霓虹…」：连读的「街景霓虹」不应命中
        assertTrue(PromptFilter.filter(all, "街景霓虹").isEmpty())
        assertEquals(listOf(boundary), PromptFilter.filter(all, "街景 霓虹"))
    }

    @Test
    fun `换行与 Tab 同样是分词符`() {
        assertEquals(listOf(boundary), PromptFilter.filter(all, "雨夜\n霓虹"))
        assertEquals(listOf(boundary), PromptFilter.filter(all, "雨夜\t霓虹"))
        assertEquals(listOf(boundary), PromptFilter.filter(all, "  雨夜  \u3000 霓虹  "))
    }

    @Test
    fun `只有空白的查询等同空查询`() {
        listOf(" ", "　", "\t\n ", "  \n  ").forEach { blank ->
            assertEquals("查询：<$blank>", all, PromptFilter.filter(all, blank))
            assertTrue("查询：<$blank>", PromptFilter.terms(blank).isEmpty())
        }
    }

    @Test
    fun `百分号下划线反斜杠都是普通字符`() {
        assertEquals(listOf(percent), PromptFilter.filter(all, "%"))
        assertEquals(listOf(percent), PromptFilter.filter(all, "_下划线_"))
        assertEquals(listOf(percent), PromptFilter.filter(all, "C:\\path"))
        // 空格分词后再按字面量比对：`%` 与 `100` 都要在正文里出现
        assertEquals(listOf(percent), PromptFilter.filter(all, "100% 纯棉"))
        // SQL LIKE 里 `%` 能匹配任意串，客户端过滤只认字面量：没有第二个 `%` 就不该命中
        assertTrue(PromptFilter.filter(all, "100% ~").isEmpty())
    }

    @Test
    fun `非 ASCII 大小写双向折叠`() {
        assertEquals(listOf(cyrillic), PromptFilter.filter(all, "привет"))
        assertEquals(listOf(cyrillic), PromptFilter.filter(all, "ПРИВЕТ"))
        assertEquals(listOf(cyrillic), PromptFilter.filter(all, "Мир"))
        assertEquals(listOf(cyrillic), PromptFilter.filter(all, "пРИВЕТ мир"))
    }

    @Test
    fun `词项全部取自小写查询`() {
        assertEquals(listOf("abc", "déf"), PromptFilter.terms("ABC  DéF"))
        val terms = PromptFilter.terms("Ärger \u3000 雨夜")
        assertEquals(listOf("ärger", "雨夜"), terms)
        assertTrue(terms.all { it == it.lowercase() })
    }

    @Test
    fun `matches 对空词项恒为真`() {
        assertTrue(PromptFilter.matches(boundary, emptyList()))
        assertFalse(PromptFilter.matches(boundary, listOf("雨夜", "不存在的词")))
        assertTrue(PromptFilter.matches(boundary, listOf("雨夜", "霓虹")))
    }

    @Test
    fun `命中多条时保持原有顺序`() {
        val first = prompt(10L, "AAA", "共同词 alpha")
        val second = prompt(11L, "", "共同词 beta")
        val result = PromptFilter.filter(listOf(first, second, boundary), "共同词")
        assertEquals(listOf(first, second), result)
    }

    @Test
    fun `单字查询也能命中`() {
        assertEquals(listOf(boundary), PromptFilter.filter(all, "霓"))
        assertEquals(listOf(percent), PromptFilter.filter(all, "棉"))
    }
}
