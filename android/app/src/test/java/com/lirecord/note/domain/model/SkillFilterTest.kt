package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class SkillFilterTest {

    private fun skill(
        id: Long,
        name: String,
        prompt: String,
        sourceUrl: String? = null,
        category: String = "视频",
    ) = Skill(
        id = id,
        name = name,
        category = category,
        prompt = prompt,
        sourceUrl = sourceUrl,
        favorite = false,
        pinnedAt = null,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )

    private val sample = listOf(
        skill(1, "漫剧老李 Skill", "安装这个skill：https://github.com/a/b.git", "https://github.com/a/b.git"),
        skill(2, "分镜助手", "把脚本拆成分镜，输出表格"),
        skill(3, "Cyberpunk Style", "neon city, rain, cinematic lighting", "git@github.com:c/d.git"),
    )

    @Test
    fun `空查询返回全部`() {
        assertEquals(sample, SkillFilter.filter(sample, ""))
        assertEquals(sample, SkillFilter.filter(sample, "   "))
    }

    @Test
    fun `按名称匹配`() {
        assertEquals(listOf(2L), SkillFilter.filter(sample, "分镜").map { it.id })
    }

    @Test
    fun `按提示词匹配`() {
        assertEquals(listOf(2L), SkillFilter.filter(sample, "表格").map { it.id })
    }

    @Test
    fun `按来源匹配`() {
        assertEquals(listOf(3L), SkillFilter.filter(sample, "github.com:c").map { it.id })
    }

    @Test
    fun `英文匹配忽略大小写`() {
        assertEquals(listOf(3L), SkillFilter.filter(sample, "NEON").map { it.id })
    }

    @Test
    fun `多个词需要全部命中`() {
        assertEquals(listOf(3L), SkillFilter.filter(sample, "neon cinematic").map { it.id })
        assertEquals(emptyList<Skill>(), SkillFilter.filter(sample, "neon 分镜"))
    }

    @Test
    fun `没有命中返回空列表`() {
        assertEquals(emptyList<Skill>(), SkillFilter.filter(sample, "水彩"))
    }

    @Test
    fun `全角空格也作为分隔符`() {
        assertEquals(listOf("neon", "rain"), SkillFilter.terms("Neon\u3000Rain"))
    }
}
