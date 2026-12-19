package com.lirecord.note.domain.model

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 无标题提示词在列表 / 展开弹窗里的展示名（[Prompt.displayTitle]）。
 *
 * 卡片高度固定的是 160dp 代码块，标题行只有一行，所以兜底标题必须是「首行 + 截断」，
 * 而不是把整段提示词塞进标题里。
 */
class PromptDisplayTitleTest {

    private fun prompt(title: String = "", text: String = "雨夜街道，霓虹灯牌") = Prompt(
        id = 1L,
        kind = KeywordKind.IMAGE,
        categoryCode = "PORTRAIT",
        title = title,
        prompt = text,
        createdAt = Instant.ofEpochMilli(1_700_000_000_000),
        updatedAt = Instant.ofEpochMilli(1_700_000_000_000),
    )

    @Test
    fun `有标题时直接用标题并去掉首尾空白`() {
        assertEquals("雨夜赛博朋克", prompt(title = "  雨夜赛博朋克  ").displayTitle)
        assertFalse(prompt(title = "雨夜赛博朋克").isUntitled)
    }

    @Test
    fun `无标题时取提示词第一个非空行`() {
        val target = prompt(text = "\n\n第一行：霓虹街景\n第二行：慢推镜头\n  第三行")

        assertEquals("第一行：霓虹街景", target.displayTitle)
        assertTrue(target.isUntitled)
    }

    @Test
    fun `兜底标题最多 40 字并保留可读的单行`() {
        val long = "提".repeat(PROMPT_DISPLAY_TITLE_MAX + 25)

        val title = prompt(text = long).displayTitle

        assertEquals(PROMPT_DISPLAY_TITLE_MAX, title.length)
        assertEquals("提".repeat(PROMPT_DISPLAY_TITLE_MAX), title)
    }

    @Test
    fun `恰好 40 字的首行不被截断`() {
        val exact = "字".repeat(PROMPT_DISPLAY_TITLE_MAX)

        assertEquals(exact, prompt(text = exact).displayTitle)
    }

    @Test
    fun `提示词全是空白时退到未命名提示词`() {
        assertEquals(PROMPT_UNTITLED_FALLBACK, prompt(text = "   \n\t  ").displayTitle)
        assertEquals("未命名提示词", PROMPT_UNTITLED_FALLBACK)
    }

    @Test
    fun `标题只有空白也算无标题`() {
        val target = prompt(title = "   ", text = "只有正文")

        assertTrue(target.isUntitled)
        assertEquals("只有正文", target.displayTitle)
    }

    @Test
    fun `首行缩进不影响兜底标题`() {
        assertEquals("缩进的首行", prompt(text = "    缩进的首行\n第二行").displayTitle)
    }
}
