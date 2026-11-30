package com.lirecord.note.data.local.datastore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 搜索历史的纯逻辑测试：不依赖 Context / DataStore。
 */
class SearchHistoryRulesTest {

    @Test
    fun `归一化去掉首尾空白并压缩连续空白`() {
        assertEquals("霓虹 城市", SearchHistoryRules.normalize("   霓虹   城市  "))
        assertEquals("cinematic light", SearchHistoryRules.normalize("cinematic\t light\n"))
        assertEquals("", SearchHistoryRules.normalize("   "))
    }

    @Test
    fun `首次搜索新建一条历史`() {
        val result = SearchHistoryRules.merge(emptyList(), "霓虹", now = 100L)

        assertEquals(1, result.size)
        assertEquals("霓虹", result.first().keyword)
        assertEquals(1, result.first().hitCount)
        assertEquals(100L, result.first().lastUsedAt)
    }

    @Test
    fun `空白搜索词不写入历史`() {
        val result = SearchHistoryRules.merge(emptyList(), "   \t ", now = 100L)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `重复搜索同一个词只累加命中次数不新增条目`() {
        var entries = SearchHistoryRules.merge(emptyList(), "霓虹", now = 100L)
        entries = SearchHistoryRules.merge(entries, "霓虹", now = 200L)
        entries = SearchHistoryRules.merge(entries, "霓虹", now = 300L)

        assertEquals(1, entries.size)
        assertEquals(3, entries.first().hitCount)
        assertEquals(300L, entries.first().lastUsedAt)
    }

    @Test
    fun `大小写不同视为同一个词`() {
        var entries = SearchHistoryRules.merge(emptyList(), "Neon", now = 100L)
        entries = SearchHistoryRules.merge(entries, "neon", now = 200L)

        assertEquals(1, entries.size)
        assertEquals(2, entries.first().hitCount)
        // 保留用户最近一次输入的大小写
        assertEquals("neon", entries.first().keyword)
    }

    @Test
    fun `历史按最近使用时间倒序返回`() {
        var entries = SearchHistoryRules.merge(emptyList(), "a", now = 100L)
        entries = SearchHistoryRules.merge(entries, "b", now = 200L)
        entries = SearchHistoryRules.merge(entries, "c", now = 300L)

        assertEquals(listOf("c", "b", "a"), entries.map { it.keyword })
    }

    @Test
    fun `超出上限时淘汰最旧的词条`() {
        var entries: List<HistoryEntry> = emptyList()
        val total = SearchHistoryRules.MAX_ENTRIES + 12
        for (index in 0 until total) {
            entries = SearchHistoryRules.merge(entries, "词$index", now = index.toLong())
        }

        assertEquals(SearchHistoryRules.MAX_ENTRIES, entries.size)
        // 最旧的 12 条被淘汰，最新的那条还在
        assertTrue(entries.none { it.keyword == "词0" })
        assertTrue(entries.any { it.keyword == "词${total - 1}" })
        assertEquals("词${total - 1}", entries.first().keyword)
    }

    @Test
    fun `被淘汰的是最久未使用而不是最早创建`() {
        var entries: List<HistoryEntry> = emptyList()
        // 先塞满上限
        for (index in 0 until SearchHistoryRules.MAX_ENTRIES) {
            entries = SearchHistoryRules.merge(entries, "词$index", now = index.toLong())
        }
        // 重新搜一次最旧的那个词，它变成最近使用
        entries = SearchHistoryRules.merge(entries, "词0", now = 10_000L)

        assertEquals("词0", entries.first().keyword)
        assertEquals(2, entries.first().hitCount)

        // 再新增一条，淘汰的应该是最久未使用的「词1」而不是「词0」
        entries = SearchHistoryRules.merge(entries, "新词", now = 10_001L)
        assertEquals(SearchHistoryRules.MAX_ENTRIES, entries.size)
        assertTrue(entries.any { it.keyword == "词0" })
        assertTrue(entries.none { it.keyword == "词1" })
    }

    @Test
    fun `最近搜索按命中次数降序 同次数按最近使用降序`() {
        val entries = listOf(
            HistoryEntry(keyword = "少用", hitCount = 1, lastUsedAt = 900L),
            HistoryEntry(keyword = "常用旧", hitCount = 5, lastUsedAt = 100L),
            HistoryEntry(keyword = "常用新", hitCount = 5, lastUsedAt = 500L),
            HistoryEntry(keyword = "中等", hitCount = 3, lastUsedAt = 300L),
        )

        val ranked = SearchHistoryRules.rankRecent(entries)

        assertEquals(listOf("常用新", "常用旧", "中等", "少用"), ranked.map { it.keyword })
    }

    @Test
    fun `最近搜索最多返回 10 条`() {
        val entries = (0 until 30).map {
            HistoryEntry(keyword = "词$it", hitCount = it, lastUsedAt = it.toLong())
        }

        val ranked = SearchHistoryRules.rankRecent(entries)

        assertEquals(10, ranked.size)
        assertEquals("词29", ranked.first().keyword)
    }

    @Test
    fun `输入为空时不给历史词建议`() {
        val entries = listOf(HistoryEntry("霓虹", 1, 100L))
        assertTrue(SearchHistoryRules.match(entries, "   ").isEmpty())
    }

    @Test
    fun `建议词支持包含匹配`() {
        val entries = listOf(
            HistoryEntry("霓虹城市", 1, 100L),
            HistoryEntry("赛博朋克", 1, 200L),
            HistoryEntry("夜景霓虹", 1, 300L),
        )

        val matched = SearchHistoryRules.match(entries, "霓虹")

        assertEquals(listOf("霓虹城市", "夜景霓虹"), matched.map { it.keyword })
    }

    @Test
    fun `建议词前缀匹配优先于包含匹配`() {
        val entries = listOf(
            HistoryEntry("城市霓虹", 9, 900L),
            HistoryEntry("霓虹城市", 1, 100L),
        )

        val matched = SearchHistoryRules.match(entries, "霓虹")

        assertEquals(listOf("霓虹城市", "城市霓虹"), matched.map { it.keyword })
    }

    @Test
    fun `建议词与当前输入完全相同时不再提示`() {
        val entries = listOf(HistoryEntry("霓虹", 3, 100L))
        assertTrue(SearchHistoryRules.match(entries, "霓虹").isEmpty())
    }

    @Test
    fun `建议词最多 5 条且忽略大小写`() {
        val entries = (0 until 12).map {
            HistoryEntry(keyword = "Neon$it", hitCount = it, lastUsedAt = it.toLong())
        }

        val matched = SearchHistoryRules.match(entries, "NEON")

        assertEquals(SearchHistoryRules.SUGGESTION_LIMIT, matched.size)
        // 前缀命中且命中次数最高的排最前
        assertEquals("Neon11", matched.first().keyword)
    }
}
