package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 提示词搜索的语义约定：忽略大小写（含非 ASCII）、空格 AND、同时匹配标题与正文。
 * 全部在 [PromptFilter] 里完成，SQL 只按大类 / 子类取数。
 */
class PromptFilterTest {

    private fun prompt(
        id: Long = 1L,
        title: String = "",
        text: String = "",
    ) = Prompt(
        id = id,
        kind = KeywordKind.IMAGE,
        categoryCode = "PORTRAIT",
        title = title,
        prompt = text,
        createdAt = Instant.ofEpochMilli(1_700_000_000_000),
        updatedAt = Instant.ofEpochMilli(1_700_000_000_000),
    )

    private val rain = prompt(
        id = 1L,
        title = "雨夜街景",
        text = "雨夜街道，霓虹灯牌，湿润路面 100% 细节 \\ 反光",
    )
    private val portrait = prompt(
        id = 2L,
        title = "PORTRAIT LIGHT",
        text = "cinematic lighting, Ärger mood, 85mm lens",
    )
    private val plain = prompt(
        id = 3L,
        title = "",
        text = "Minimal product photo on white background",
    )
    private val all = listOf(rain, portrait, plain)

    @Test
    fun `空查询原样返回全部`() {
        assertEquals(all, PromptFilter.filter(all, ""))
        assertEquals(all, PromptFilter.filter(all, "   "))
        assertTrue(PromptFilter.terms("").isEmpty())
    }

    @Test
    fun `中文关键词匹配提示词正文`() {
        val result = PromptFilter.filter(all, "霓虹灯牌")
        assertEquals(listOf(rain), result)
    }

    @Test
    fun `匹配标题与提示词两处`() {
        assertEquals(listOf(rain), PromptFilter.filter(all, "雨夜街景"))
        assertEquals(listOf(portrait), PromptFilter.filter(all, "PORTRAIT"))
    }

    @Test
    fun `ASCII 大小写不敏感`() {
        assertEquals(listOf(plain), PromptFilter.filter(all, "MINIMAL"))
        assertEquals(listOf(portrait), PromptFilter.filter(all, "Cinematic"))
    }

    @Test
    fun `非 ASCII 大小写同样不敏感`() {
        assertEquals(listOf(portrait), PromptFilter.filter(all, "ÄRGER"))
        assertEquals(listOf(portrait), PromptFilter.filter(all, "ärger"))
    }

    @Test
    fun `空格分隔的多个词要求全部命中`() {
        assertEquals(listOf(rain), PromptFilter.filter(all, "雨夜 霓虹"))
        // 只有一个词命中不算
        assertTrue(PromptFilter.filter(all, "雨夜 不存在的词").isEmpty())
    }

    @Test
    fun `多词可以分别命中标题与提示词`() {
        // 「雨夜」在正文、「街景」在标题
        assertEquals(listOf(rain), PromptFilter.filter(all, "雨夜 街景"))
    }

    @Test
    fun `全角空格也作为分隔符`() {
        assertEquals(listOf(rain), PromptFilter.filter(all, "雨夜\u3000霓虹"))
    }

    @Test
    fun `百分号下划线反斜杠按字面量匹配而不是通配符`() {
        assertEquals(listOf(rain), PromptFilter.filter(all, "100%"))
        // SQL LIKE 里 `_` 是通配符，这里必须只命中真正含下划线的条目
        assertTrue(PromptFilter.filter(all, "_").isEmpty())
        assertEquals(listOf(rain), PromptFilter.filter(all, "\\ 反光"))
    }

    @Test
    fun `没有任何命中时返回空列表`() {
        assertTrue(PromptFilter.filter(all, "完全不存在的描述").isEmpty())
    }
}
