package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkillValidatorTest {

    private fun input(
        name: String = "漫剧老李 Skill",
        category: String = "视频",
        prompt: String = "安装这个skill：https://github.com/a/b.git",
        sourceUrl: String? = null,
    ) = SkillInput(name = name, category = category, prompt = prompt, sourceUrl = sourceUrl)

    @Test
    fun `合法输入没有错误`() {
        val errors = SkillValidator.validate(input())
        assertFalse(errors.hasError)
        assertNull(errors.firstMessage)
    }

    @Test
    fun `名称必填`() {
        val errors = SkillValidator.validate(input(name = "   "))
        assertTrue(errors.hasError)
        assertEquals("请输入名称", errors.firstMessage)
    }

    @Test
    fun `名称超长报错`() {
        val errors = SkillValidator.validate(input(name = "长".repeat(SkillCatalog.NAME_MAX + 1)))
        assertEquals("名称不能超过 ${SkillCatalog.NAME_MAX} 个字符", errors.name)
    }

    @Test
    fun `类别必填且提示文案固定`() {
        val errors = SkillValidator.validate(input(category = ""))
        assertEquals("请输入类别", errors.category)
    }

    @Test
    fun `类别超长报错`() {
        val errors = SkillValidator.validate(input(category = "类".repeat(SkillCatalog.CATEGORY_MAX + 1)))
        assertEquals("类别不能超过 ${SkillCatalog.CATEGORY_MAX} 个字符", errors.category)
    }

    @Test
    fun `提示词必填`() {
        val errors = SkillValidator.validate(input(prompt = "  \n  "))
        assertEquals("请输入提示词", errors.prompt)
    }

    @Test
    fun `提示词超长报错`() {
        val errors = SkillValidator.validate(input(prompt = "词".repeat(SkillCatalog.PROMPT_MAX + 1)))
        assertEquals("提示词不能超过 ${SkillCatalog.PROMPT_MAX} 个字符", errors.prompt)
    }

    @Test
    fun `来源超长报错但允许任意协议`() {
        assertNull(SkillValidator.validate(input(sourceUrl = "git@github.com:a/b.git")).source)
        assertNull(SkillValidator.validate(input(sourceUrl = "ssh://git@host/repo")).source)
        val errors = SkillValidator.validate(input(sourceUrl = "a".repeat(SkillCatalog.SOURCE_MAX + 1)))
        assertEquals("来源不能超过 ${SkillCatalog.SOURCE_MAX} 个字符", errors.source)
    }

    @Test
    fun `只有 http 与 https 来源能一键打开`() {
        assertTrue(SkillValidator.isWebSource("https://github.com/a/b.git"))
        assertTrue(SkillValidator.isWebSource("  HTTP://example.com/x "))
        assertFalse(SkillValidator.isWebSource("git@github.com:a/b.git"))
        assertFalse(SkillValidator.isWebSource("ssh://git@host/repo"))
        assertFalse(SkillValidator.isWebSource(""))
    }
}
