package com.lirecord.note.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPinsTest {

    private val style = KeywordCategory("STYLE", "风格")
    private val light = KeywordCategory("LIGHT", "光影")
    private val other = KeywordCategory("OTHER", "其他")
    private val custom = KeywordCategory("CUSTOM_AB12", "赛博")

    @Test
    fun `未置顶时保持原顺序`() {
        val list = listOf(style, light, other)
        assertEquals(list, CategoryPins.order(list, { it.code }, emptyList()))
    }

    @Test
    fun `置顶按置顶列表顺序前置且其余保持自然顺序`() {
        val list = listOf(style, light, other, custom)
        val ordered = CategoryPins.order(list, { it.code }, listOf("CUSTOM_AB12", "LIGHT"))
        assertEquals(listOf("CUSTOM_AB12", "LIGHT", "STYLE", "OTHER"), ordered.map { it.code })
    }

    @Test
    fun `未知或已失效的置顶 code 被忽略`() {
        val list = listOf(style, light)
        val ordered = CategoryPins.order(list, { it.code }, listOf("GONE", "LIGHT", "ALSO_GONE"))
        assertEquals(listOf("LIGHT", "STYLE"), ordered.map { it.code })
    }

    @Test
    fun `置顶列表里的重复 code 不会复制出重复项`() {
        val list = listOf(style, light)
        val ordered = CategoryPins.order(list, { it.code }, listOf("LIGHT", "LIGHT"))
        assertEquals(listOf("LIGHT", "STYLE"), ordered.map { it.code })
    }

    @Test
    fun `切换置顶时新置顶排在最前`() {
        val first = CategoryPins.toggle(emptyList(), "STYLE")
        assertEquals(listOf("STYLE"), first)
        val second = CategoryPins.toggle(first, "LIGHT")
        assertEquals(listOf("LIGHT", "STYLE"), second)
        val removed = CategoryPins.toggle(second, "LIGHT")
        assertEquals(listOf("STYLE"), removed)
    }

    @Test
    fun `已在置顶列表中的项再次切换为取消置顶`() {
        assertEquals(listOf("LIGHT"), CategoryPins.toggle(listOf("STYLE", "LIGHT"), "STYLE"))
        assertEquals(emptyList<String>(), CategoryPins.toggle(listOf("STYLE"), "STYLE"))
    }

    @Test
    fun `删除子类时一并清理置顶记录`() {
        assertEquals(listOf("LIGHT"), CategoryPins.without(listOf("STYLE", "LIGHT"), "STYLE"))
        assertEquals(listOf("STYLE"), CategoryPins.without(listOf("STYLE"), "MISSING"))
    }

    @Test
    fun `全部哨兵识别与文案`() {
        assertTrue(CategoryPins.isAll(CategoryPins.ALL_CODE))
        assertFalse(CategoryPins.isAll("STYLE"))
        assertEquals("全部", CategoryPins.ALL_LABEL)
        assertEquals("全部", KeywordCatalog.labelOf(KeywordKind.IMAGE, CategoryPins.ALL_CODE))
        assertEquals("全部", PromptCatalog.labelOf(KeywordKind.VIDEO, CategoryPins.ALL_CODE))
    }

    @Test
    fun `没有置顶时默认选中全部`() {
        assertEquals(
            CategoryPins.ALL_CODE,
            CategoryPins.defaultCode(listOf("STYLE", "LIGHT"), emptyList()),
        )
    }

    @Test
    fun `有置顶时默认选中第一个置顶子类`() {
        assertEquals(
            "LIGHT",
            CategoryPins.defaultCode(listOf("STYLE", "LIGHT", "OTHER"), listOf("LIGHT", "STYLE")),
        )
    }

    @Test
    fun `第一个置顶失效时取下一个仍有效的置顶`() {
        assertEquals(
            "CUSTOM_AB12",
            CategoryPins.defaultCode(
                listOf("STYLE", "CUSTOM_AB12"),
                listOf("GONE", "CUSTOM_AB12", "ALSO_GONE"),
            ),
        )
    }

    @Test
    fun `置顶全部失效时退回全部`() {
        assertEquals(
            CategoryPins.ALL_CODE,
            CategoryPins.defaultCode(listOf("STYLE", "LIGHT"), listOf("GONE", "ALSO_GONE")),
        )
    }

    @Test
    fun `关键词目录合并后置顶子类排最前且自定义仍排在其他之前`() {
        val merged = KeywordCatalog.merge(
            KeywordKind.IMAGE,
            custom = listOf(custom),
            pinned = listOf("OTHER", "CUSTOM_AB12"),
        )
        assertEquals("OTHER", merged.first().code)
        assertEquals("CUSTOM_AB12", merged[1].code)
        assertEquals("STYLE", merged[2].code)
        // 未置顶时自定义仍在「其他」之前
        val natural = KeywordCatalog.merge(KeywordKind.IMAGE, custom = listOf(custom))
        assertEquals("CUSTOM_AB12", natural[natural.size - 2].code)
        assertEquals("OTHER", natural.last().code)
    }

    @Test
    fun `提示词目录合并后置顶子类排最前且自定义仍排在其他之前`() {
        val customPrompt = PromptCategory("CUSTOM_CD34", "赛博")
        val merged = PromptCatalog.merge(
            KeywordKind.IMAGE,
            custom = listOf(customPrompt),
            pinned = listOf("CUSTOM_CD34"),
        )
        assertEquals("CUSTOM_CD34", merged.first().code)
        assertEquals("PORTRAIT", merged[1].code)
        assertEquals("OTHER", merged.last().code)
    }
}
