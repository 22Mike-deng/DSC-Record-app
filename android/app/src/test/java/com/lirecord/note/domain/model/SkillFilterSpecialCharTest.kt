package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 关键词过滤是**唯一来源**：DAO 不做关键词匹配，`SkillFilter` 直接吃原始 query。
 *
 * 为什么关键词必须留在客户端（而不是 SQL LIKE）：
 * - SQLite 的 `LIKE` 只对 **ASCII** 折叠大小写，`Ärger` 用 `ärger` 搜会被 SQL 整行丢掉，
 *   中文之外的重音字母、全角字母都会踩到；
 * - 多词 AND 也无法用单个 LIKE 表达，把首词塞进 SQL 会让「SQL 语义」与「客户端语义」分叉。
 *
 * 因此这里的断言即端到端行为：`SkillFilter` 命中 = 列表里看得到。
 */
class SkillFilterSpecialCharTest {

    private fun skill(
        id: Long,
        name: String,
        prompt: String = "",
        sourceUrl: String? = null,
    ) = Skill(
        id = id,
        name = name,
        category = "视频",
        prompt = prompt,
        sourceUrl = sourceUrl,
        favorite = false,
        pinnedAt = null,
        createdAt = Instant.EPOCH,
        updatedAt = Instant.EPOCH,
    )

    private val sample = listOf(
        skill(1, "折扣 100% 话术", "让模型强调 100% 生效，不加修饰"),
        skill(2, "下划线命名 a_b 规范", "字段统一用 a_b 形式"),
        skill(3, "路径 C:\\tools\\bin", "Windows 反斜杠路径"),
        skill(4, "普通条目", "没有特殊字符"),
    )

    @Test
    fun `百分号按字面匹配而不是通配符`() {
        assertEquals(listOf(1L), SkillFilter.filter(sample, "100%").map { it.id })
        // 只搜一个 % 时，只应命中真正含百分号的条目，不能把全库都当成命中
        assertEquals(listOf(1L), SkillFilter.filter(sample, "%").map { it.id })
    }

    @Test
    fun `下划线按字面匹配而不是单字符通配`() {
        assertEquals(listOf(2L), SkillFilter.filter(sample, "a_b").map { it.id })
        assertEquals(listOf(2L), SkillFilter.filter(sample, "_").map { it.id })
    }

    @Test
    fun `反斜杠按字面匹配`() {
        assertEquals(listOf(3L), SkillFilter.filter(sample, "C:\\tools").map { it.id })
        assertEquals(listOf(3L), SkillFilter.filter(sample, "\\bin").map { it.id })
    }

    @Test
    fun `特殊字符不会引入额外的转义层`() {
        // 关键词只有一层语义：原文小写后做包含匹配。
        // 若将来又把 keyword 塞回 SQL（需要 escapeLike 预转义），这里会立刻暴露「二次转义」。
        listOf("100%", "a_b", "C:\\tools", "%", "_").forEach { raw ->
            assertEquals(
                "「$raw」的词项必须与原文一致，不应被提前转义",
                listOf(raw.lowercase()),
                SkillFilter.terms(raw),
            )
            SkillFilter.filter(sample, raw).forEach { skill ->
                val haystack = haystackOf(skill)
                assertTrue(
                    "「$raw」命中了 ${skill.name}，但原文里不含该字面量",
                    haystack.contains(raw.lowercase()),
                )
            }
        }
    }

    @Test
    fun `多词组合里含特殊字符仍要求全部命中`() {
        assertEquals(listOf(1L), SkillFilter.filter(sample, "100% 生效").map { it.id })
        assertEquals(emptyList<Skill>(), SkillFilter.filter(sample, "100% 表格").map { it.id })
    }

    @Test
    fun `非 ASCII 大小写可搜到`() {
        // 旧实现把关键词小写后交给 SQL LIKE，SQLite 只折叠 ASCII →「ärger」搜不到「Ärger」。
        // 现在关键词不进 SQL，这条即端到端保证。
        val accented = listOf(skill(9, "Ärger 模板", "输出德语"))
        assertEquals(listOf(9L), SkillFilter.filter(accented, "ärger").map { it.id })
        assertEquals(listOf(9L), SkillFilter.filter(accented, "ÄRGER").map { it.id })
        assertEquals(listOf(9L), SkillFilter.filter(accented, "Ärger").map { it.id })
    }

    /** 与 [SkillFilter.matches] 同构的可搜索文本，用于断言「命中的确有据可查」。 */
    private fun haystackOf(skill: Skill): String = buildString {
        append(skill.name.lowercase())
        append('\n')
        append(skill.prompt.lowercase())
        skill.sourceUrl?.let { append('\n').append(it.lowercase()) }
    }
}
