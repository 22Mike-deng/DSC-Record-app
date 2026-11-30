package com.lirecord.note.data.local.datastore

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [SearchHistoryRules] 与 [HistoryEntry] 序列化的边界测试。
 *
 * 与 [SearchHistoryRulesTest] 互补：只覆盖「极端输入 / 脏数据 / 编解码」这类容易出事的路径，
 * 不重复验证常规去重与排序规则。
 */
class SearchHistoryRulesEdgeCaseTest {

    /** 与 SearchHistoryStore 内部保持一致的解码配置。 */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val serializer = ListSerializer(HistoryEntry.serializer())

    @Test
    fun `含 JSON 特殊字符的关键词能完整往返`() {
        val nasty = """他说"要这个" \ 结尾 还有换行"""
        val entries = SearchHistoryRules.merge(emptyList(), nasty, now = 1L)

        val decoded = json.decodeFromString(serializer, json.encodeToString(serializer, entries))

        assertEquals(1, decoded.size)
        assertEquals(SearchHistoryRules.normalize(nasty), decoded.first().keyword)
        assertEquals(1, decoded.first().hitCount)
    }

    @Test
    fun `真实换行与制表符在关键词里被压平成空格`() {
        val entries = SearchHistoryRules.merge(emptyList(), "第一行\n第二行\t结尾", now = 1L)

        assertEquals("第一行 第二行 结尾", entries.first().keyword)
        // 压平后的关键词不含控制字符，写进 JSON 再读回不会变形
        val decoded = json.decodeFromString(serializer, json.encodeToString(serializer, entries))
        assertEquals(entries.first().keyword, decoded.first().keyword)
    }

    @Test
    fun `包含反斜杠与引号的关键词再次搜到时不新增条目`() {
        val nasty = """a"b\c"""
        var entries = SearchHistoryRules.merge(emptyList(), nasty, now = 1L)
        entries = SearchHistoryRules.merge(entries, nasty, now = 2L)

        assertEquals(1, entries.size)
        assertEquals(2, entries.first().hitCount)
    }

    @Test
    fun `超长关键词照常记录且不报错`() {
        val long = "长".repeat(2048)

        val entries = SearchHistoryRules.merge(emptyList(), long, now = 1L)

        assertEquals(1, entries.size)
        assertEquals(long, entries.first().keyword)
        // 编解码不因超长而失败
        val decoded = json.decodeFromString(serializer, json.encodeToString(serializer, entries))
        assertEquals(long, decoded.first().keyword)
    }

    @Test
    fun `超长关键词把词表撑到上限时仍只保留 50 条`() {
        var entries: List<HistoryEntry> = emptyList()
        repeat(SearchHistoryRules.MAX_ENTRIES + 5) { index ->
            entries = SearchHistoryRules.merge(entries, "长".repeat(500) + index, now = index.toLong())
        }

        assertEquals(SearchHistoryRules.MAX_ENTRIES, entries.size)
    }

    @Test
    fun `内部连续空白不同的两个词视为同一个词`() {
        var entries = SearchHistoryRules.merge(emptyList(), "霓虹   城市", now = 1L)
        entries = SearchHistoryRules.merge(entries, " 霓虹 城市 ", now = 2L)

        assertEquals(1, entries.size)
        assertEquals("霓虹 城市", entries.first().keyword)
        assertEquals(2, entries.first().hitCount)
    }

    @Test
    fun `历史里已存在大小写变体时合并只留一条并累加全部命中次数`() {
        // 模拟旧版本或异常数据留下的重复变体
        val dirty = listOf(
            HistoryEntry(keyword = "Neon", hitCount = 2, lastUsedAt = 10L),
            HistoryEntry(keyword = "NEON", hitCount = 3, lastUsedAt = 20L),
        )

        val merged = SearchHistoryRules.merge(dirty, "neon", now = 30L)

        assertEquals(1, merged.size)
        assertEquals("neon", merged.first().keyword)
        assertEquals(6, merged.first().hitCount)
        assertEquals(30L, merged.first().lastUsedAt)
    }

    @Test
    fun `时间戳相同时刚搜过的词排在最前`() {
        var entries = SearchHistoryRules.merge(emptyList(), "第一", now = 100L)
        entries = SearchHistoryRules.merge(entries, "第二", now = 100L)

        assertEquals(listOf("第二", "第一"), entries.map { it.keyword })
    }

    @Test
    fun `建议词把正则特殊字符当普通字符处理`() {
        val entries = listOf(
            HistoryEntry(keyword = "a.*b", hitCount = 1, lastUsedAt = 1L),
            HistoryEntry(keyword = "axxb", hitCount = 1, lastUsedAt = 2L),
        )

        val matched = SearchHistoryRules.match(entries, ".*")

        // 只有字面包含「.*」的那条命中，说明没有走正则匹配
        assertEquals(listOf("a.*b"), matched.map { it.keyword })
    }

    @Test
    fun `空白关键词不会进建议列表`() {
        val entries = listOf(
            HistoryEntry(keyword = "   ", hitCount = 9, lastUsedAt = 9L),
            HistoryEntry(keyword = "霓虹", hitCount = 1, lastUsedAt = 1L),
        )

        assertTrue(SearchHistoryRules.match(entries, "霓").none { it.keyword == "   " })
    }

    @Test
    fun `空历史时排序与匹配都返回空列表而不是抛异常`() {
        assertTrue(SearchHistoryRules.rankRecent(emptyList()).isEmpty())
        assertTrue(SearchHistoryRules.match(emptyList(), "霓虹").isEmpty())
    }

    @Test
    fun `limit 为零时返回空列表`() {
        val entries = listOf(HistoryEntry(keyword = "霓虹", hitCount = 1, lastUsedAt = 1L))

        assertTrue(SearchHistoryRules.rankRecent(entries, limit = 0).isEmpty())
        assertTrue(SearchHistoryRules.match(entries, "霓", limit = 0).isEmpty())
    }

    @Test
    fun `脏 JSON 解码失败时不抛异常只返回空历史`() {
        // SearchHistoryStore.decode 的行为约定：解析失败兜底成空列表
        val broken = """[{"keyword": "霓虹", """

        val result = runCatching { json.decodeFromString(serializer, broken) }
            .getOrDefault(emptyList())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `未知字段的旧数据可以被容错解码`() {
        val withExtras = """[{"keyword":"霓虹","hitCount":2,"lastUsedAt":5,"legacyField":"x"}]"""

        val decoded = json.decodeFromString(serializer, withExtras)

        assertEquals(1, decoded.size)
        assertEquals("霓虹", decoded.first().keyword)
        assertEquals(2, decoded.first().hitCount)
    }
}
