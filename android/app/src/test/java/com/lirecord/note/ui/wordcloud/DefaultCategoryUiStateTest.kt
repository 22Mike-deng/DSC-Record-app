package com.lirecord.note.ui.wordcloud

import com.lirecord.note.domain.model.CategoryPins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 两个词云库 UiState 的默认态（纯 JVM 可测，不依赖 Compose / DataStore）：
 * 初值必须是虚拟子类「全部」，且「全部」态展示整个大类的全量列表。
 */
class DefaultCategoryUiStateTest {

    @Test
    fun `关键词 UiState 默认选中全部并展示全量关键词`() {
        val state = WordCloudUiState()

        assertEquals("进入词云库应默认选中「全部」", CategoryPins.ALL_CODE, state.categoryCode)
        assertTrue(state.isAllSelected)
        assertEquals("全部", state.categoryLabel)
        assertFalse("进入时尚未加载完成", state.loaded)
        assertTrue("「全部」态应展示整个大类的关键词", state.visibleKeywords == state.allKeywords)
    }

    @Test
    fun `提示词 UiState 默认选中全部并展示全量提示词`() {
        val state = PromptLibraryUiState()

        assertEquals("进入词云库应默认选中「全部」", CategoryPins.ALL_CODE, state.categoryCode)
        assertTrue(state.isAllSelected)
        assertEquals("全部", state.categoryLabel)
        assertFalse("进入时尚未加载完成", state.loaded)
        assertTrue("「全部」态应展示整个大类的提示词", state.visiblePrompts == state.allPrompts)
    }
}
