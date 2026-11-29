package com.lirecord.note.domain.validation

import com.lirecord.note.domain.model.RecordInput
import com.lirecord.note.domain.model.RecordType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordValidatorTest {

    private fun input(
        title: String = "雨夜角色",
        url: String = "https://example.com/artwork/1",
        prompt: String = "cinematic portrait",
        categoryId: Long? = 1L,
    ) = RecordInput(
        type = RecordType.IMAGE,
        title = title,
        contentUrl = url,
        prompt = prompt,
        categoryId = categoryId,
        albumId = null,
    )

    @Test
    fun `合法记录通过校验`() {
        val errors = RecordValidator.validate(input())
        assertFalse(errors.hasError)
        assertNull(errors.firstMessage)
    }

    @Test
    fun `空白标题被拒绝`() {
        val errors = RecordValidator.validate(input(title = "   "))
        assertEquals("请输入标题", errors.title)
    }

    @Test
    fun `标题超过 120 字符被拒绝`() {
        val errors = RecordValidator.validate(input(title = "a".repeat(121)))
        assertNotNull(errors.title)
    }

    @Test
    fun `标题边界 120 字符通过`() {
        val errors = RecordValidator.validate(input(title = "a".repeat(120)))
        assertNull(errors.title)
    }

    @Test
    fun `非 HTTP 链接被拒绝`() {
        assertEquals(
            "请输入有效的 HTTP 或 HTTPS 链接",
            RecordValidator.validate(input(url = "ftp://example.com/a")).contentUrl,
        )
        assertEquals(
            "请输入有效的 HTTP 或 HTTPS 链接",
            RecordValidator.validate(input(url = "example.com/a")).contentUrl,
        )
    }

    @Test
    fun `缺少主机名的链接被拒绝`() {
        assertNotNull(RecordValidator.validate(input(url = "https:///path")).contentUrl)
        assertNotNull(RecordValidator.validate(input(url = "http://.com")).contentUrl)
    }

    @Test
    fun `HTTP 与 HTTPS 均被接受`() {
        assertNull(RecordValidator.validate(input(url = "http://example.com/a")).contentUrl)
        assertNull(RecordValidator.validate(input(url = "HTTPS://Example.com/A")).contentUrl)
    }

    @Test
    fun `提示词保留内部换行且允许长文本`() {
        val prompt = buildString {
            repeat(200) { appendLine("line $it with prompt detail") }
        }
        assertTrue(prompt.length < RecordValidator.PROMPT_MAX)
        assertNull(RecordValidator.validate(input(prompt = prompt)).prompt)
        assertTrue(prompt.contains("\n"))
    }

    @Test
    fun `提示词超过 20000 字符被拒绝`() {
        assertNotNull(
            RecordValidator.validate(input(prompt = "p".repeat(RecordValidator.PROMPT_MAX + 1))).prompt,
        )
    }

    @Test
    fun `未选择分类被拒绝`() {
        assertEquals("请选择分类", RecordValidator.validate(input(categoryId = null)).category)
    }

    @Test
    fun `分类名称长度规则`() {
        assertNotNull(NameValidator.validateCategoryName("   "))
        assertNull(NameValidator.validateCategoryName("a".repeat(40)))
        assertNotNull(NameValidator.validateCategoryName("a".repeat(41)))
    }

    @Test
    fun `专辑名称长度规则`() {
        assertNotNull(NameValidator.validateAlbumName(""))
        assertNull(NameValidator.validateAlbumName("a".repeat(60)))
        assertNotNull(NameValidator.validateAlbumName("a".repeat(61)))
    }
}
