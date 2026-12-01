package com.lirecord.note.data.keyword

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptChunkerTest {

    @Test
    fun `短提示词不切分`() {
        val text = "赛博朋克夜景，霓虹灯，85mm"
        assertEquals(listOf(text), PromptChunker.split(text))
    }

    @Test
    fun `长提示词按段落切成多段且不丢内容`() {
        val paragraph = "这是用来测试切分的一段提示词内容。".repeat(60) // 约 960 字
        val text = (1..4).joinToString("\n\n") { paragraph }
        val chunks = PromptChunker.split(text, maxChars = 1200)

        assertTrue("应当切成多段，实际 ${chunks.size}", chunks.size >= 3)
        chunks.forEach { assertTrue("每段不能超限：${it.length}", it.length <= 1200) }
        // 拼接回去应包含原文所有句子
        val recombined = chunks.joinToString("")
        assertTrue(recombined.contains("这是用来测试切分的一段提示词内容。"))
        assertEquals(
            paragraph.count { it == '。' } * 4,
            recombined.count { it == '。' },
        )
    }

    @Test
    fun `br 标签会被当成换行`() {
        val text = "第一段<br/>第二段"
        assertEquals(listOf("第一段\n第二段"), PromptChunker.split(text))
    }

    @Test
    fun `单句超长时硬切且不超限`() {
        val text = "长".repeat(5000)
        val chunks = PromptChunker.split(text, maxChars = 1200)
        assertTrue(chunks.size >= 4)
        chunks.forEach { assertTrue(it.length <= 1200) }
        assertEquals(5000, chunks.sumOf { it.length })
    }

    @Test
    fun `空白输入返回空`() {
        assertTrue(PromptChunker.split("   ").isEmpty())
    }
}
