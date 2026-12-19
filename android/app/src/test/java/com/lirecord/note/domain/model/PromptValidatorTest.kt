package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 提示词字段校验：标题可选但有上限、提示词必填且有上限、子类必填。 */
class PromptValidatorTest {

    private fun input(
        title: String = "",
        category: String = "PORTRAIT",
        prompt: String = "雨夜街道，霓虹灯牌",
    ) = PromptInput(
        title = title,
        kind = KeywordKind.IMAGE,
        categoryCode = category,
        prompt = prompt,
    )

    @Test
    fun `标题为空是合法的`() {
        val errors = PromptValidator.validate(input(title = ""))
        assertFalse(errors.hasError)
        assertEquals(PromptValidationErrors.None, errors)
    }

    @Test
    fun `标题只有空白也视为无标题`() {
        assertFalse(PromptValidator.validate(input(title = "   ")).hasError)
    }

    @Test
    fun `标题恰好 60 字合法`() {
        assertFalse(PromptValidator.validate(input(title = "标".repeat(PROMPT_TITLE_MAX))).hasError)
    }

    @Test
    fun `标题超过 60 字被拒绝`() {
        val errors = PromptValidator.validate(input(title = "标".repeat(PROMPT_TITLE_MAX + 1)))
        assertTrue(errors.hasError)
        assertEquals("标题不能超过 60 个字符", errors.title)
        assertEquals("标题不能超过 60 个字符", errors.firstMessage)
    }

    @Test
    fun `提示词为空白被拒绝`() {
        listOf("", "   ", "\n\t ").forEach { raw ->
            val errors = PromptValidator.validate(input(prompt = raw))
            assertTrue("输入：<$raw>", errors.hasError)
            assertEquals("请输入提示词", errors.prompt)
        }
    }

    @Test
    fun `提示词首尾空白不算错误`() {
        assertFalse(PromptValidator.validate(input(prompt = "  第一行\n第二行  ")).hasError)
    }

    @Test
    fun `提示词恰好 20000 字合法`() {
        assertFalse(
            PromptValidator.validate(input(prompt = "提".repeat(PROMPT_TEXT_MAX))).hasError,
        )
    }

    @Test
    fun `提示词超过 20000 字被拒绝`() {
        val errors = PromptValidator.validate(input(prompt = "提".repeat(PROMPT_TEXT_MAX + 1)))
        assertTrue(errors.hasError)
        assertEquals("提示词不能超过 20000 个字符", errors.prompt)
    }

    @Test
    fun `子类为空被拒绝`() {
        val errors = PromptValidator.validate(input(category = "  "))
        assertTrue(errors.hasError)
        assertEquals("请选择子类", errors.category)
    }

    @Test
    fun `多个字段同时错误时优先报提示词`() {
        val errors = PromptValidator.validate(
            input(title = "标".repeat(61), category = "", prompt = ""),
        )
        assertTrue(errors.hasError)
        assertEquals("请输入提示词", errors.firstMessage)
    }
}
