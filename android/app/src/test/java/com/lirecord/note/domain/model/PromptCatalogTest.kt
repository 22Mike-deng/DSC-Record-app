package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 提示词库子类目录：三类各自有内置子类、都以「其他」收尾，
 * 自定义子类排在「其他」之前且不与内置编码冲突。
 */
class PromptCatalogTest {

    @Test
    fun `三个大类都有内置子类且以其他收尾`() {
        KeywordKind.entries.forEach { kind ->
            val categories = PromptCatalog.categories(kind)
            assertTrue("${kind.label} 缺少内置子类", categories.isNotEmpty())
            assertEquals("「其他」必须排在最后", "OTHER", categories.last().code)
            assertEquals("其他", categories.last().label)
        }
    }

    @Test
    fun `同一个大类内子类编码不重复`() {
        KeywordKind.entries.forEach { kind ->
            val codes = PromptCatalog.categories(kind).map { it.code }
            assertEquals("${kind.label} 子类编码有重复", codes.size, codes.toSet().size)
        }
    }

    @Test
    fun `自定义子类排在其它之前`() {
        val custom = listOf(PromptCategory("CUSTOM_abc", "赛博朋克"))
        val merged = PromptCatalog.merge(KeywordKind.IMAGE, custom)
        val codes = merged.map { it.code }
        assertEquals("CUSTOM_abc", codes[codes.size - 2])
        assertEquals("OTHER", codes.last())
        assertTrue(PromptCategory("CUSTOM_abc", "赛博朋克") in merged)
    }

    @Test
    fun `自定义编码与内置冲突时丢弃`() {
        val custom = listOf(
            PromptCategory("PORTRAIT", "重复内置"),
            PromptCategory("CUSTOM_abc", "赛博朋克"),
        )
        val merged = PromptCatalog.merge(KeywordKind.IMAGE, custom)
        assertEquals(1, merged.count { it.code == "PORTRAIT" })
        assertEquals("人像", merged.first { it.code == "PORTRAIT" }.label)
        assertTrue(merged.any { it.code == "CUSTOM_abc" })
    }

    @Test
    fun `自定义之间重复编码只保留一条`() {
        val custom = listOf(
            PromptCategory("CUSTOM_abc", "赛博朋克"),
            PromptCategory("CUSTOM_abc", "赛博朋克"),
        )
        val merged = PromptCatalog.merge(KeywordKind.IMAGE, custom)
        assertEquals(1, merged.count { it.code == "CUSTOM_abc" })
    }

    @Test
    fun `没有自定义时直接返回内置列表`() {
        assertEquals(PromptCatalog.video, PromptCatalog.merge(KeywordKind.VIDEO, emptyList()))
    }

    @Test
    fun `labelOf 返回内置标签未知编码原样返回`() {
        assertEquals("人像", PromptCatalog.labelOf(KeywordKind.IMAGE, "PORTRAIT"))
        assertEquals("运镜", PromptCatalog.labelOf(KeywordKind.VIDEO, "CAMERA"))
        assertEquals("工作流", PromptCatalog.labelOf(KeywordKind.COMBO, "WORKFLOW"))
        assertEquals("CUSTOM_x", PromptCatalog.labelOf(KeywordKind.IMAGE, "CUSTOM_x"))
    }

    @Test
    fun `自定义前缀固定为 CUSTOM_`() {
        assertEquals("CUSTOM_", PromptCatalog.CUSTOM_PREFIX)
        assertFalse(PromptCatalog.image.any { it.code.startsWith(PromptCatalog.CUSTOM_PREFIX) })
    }
}
