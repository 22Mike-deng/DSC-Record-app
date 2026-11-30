package com.lirecord.note.data.local.datastore

import kotlinx.serialization.Serializable

/**
 * 一条搜索历史。
 *
 * @property keyword 归一化后的搜索词（首尾无空白、内部连续空白压成单个空格）。
 * @property hitCount 该词被真正搜索过（提交或点选建议）的次数。
 * @property lastUsedAt 最近一次搜索的时间戳（毫秒）。
 */
@Serializable
data class HistoryEntry(
    val keyword: String = "",
    val hitCount: Int = 0,
    val lastUsedAt: Long = 0L,
)

/**
 * 搜索历史的纯逻辑。
 *
 * 这里刻意不依赖 Android Context / DataStore：一是便于单元测试，
 * 二是让 [SearchHistoryStore] 只负责读写、排序与淘汰规则全部收敛到这里。
 */
object SearchHistoryRules {

    /** 最多保留的历史条数，超出按最旧淘汰。 */
    const val MAX_ENTRIES: Int = 50

    /** 首页（搜索框为空时）展示的最近搜索条数。 */
    const val RECENT_LIMIT: Int = 10

    /** 输入过程中展示的匹配建议条数。 */
    const val SUGGESTION_LIMIT: Int = 5

    private val WHITESPACE = Regex("\\s+")

    /** 归一化搜索词：去首尾空白，内部连续空白压成单个空格。 */
    fun normalize(keyword: String): String = keyword.trim().replace(WHITESPACE, " ")

    /**
     * 记一次搜索：同词命中次数 +1 并刷新时间，词表按最近使用倒序截断到 [MAX_ENTRIES]。
     *
     * 归一化后为空（全是空白）时原样返回，不写脏数据。
     * 匹配采用忽略大小写的全等比较，避免 "Neon" 与 "neon" 分成两条。
     */
    fun merge(existing: List<HistoryEntry>, keyword: String, now: Long): List<HistoryEntry> {
        val normalized = normalize(keyword)
        if (normalized.isEmpty()) return existing

        var hitCount = 1
        // 大小写不同但语义相同的旧词条都算同一条，命中次数累加后只保留一条。
        val rest = existing.filterNot { entry ->
            entry.keyword.equals(normalized, ignoreCase = true)
        }
        existing.forEach { entry ->
            if (entry.keyword.equals(normalized, ignoreCase = true)) {
                hitCount += entry.hitCount
            }
        }

        val merged = HistoryEntry(keyword = normalized, hitCount = hitCount, lastUsedAt = now)
        // 新词条放最前再稳定排序：lastUsedAt 相同的情况下也保证刚搜过的词排在最前。
        return (listOf(merged) + rest)
            .sortedByDescending { it.lastUsedAt }
            .take(MAX_ENTRIES)
    }

    /** 最近搜索：命中次数降序，同次数按最近使用时间降序。 */
    fun rankRecent(entries: List<HistoryEntry>, limit: Int = RECENT_LIMIT): List<HistoryEntry> =
        entries
            .sortedWith(
                compareByDescending<HistoryEntry> { it.hitCount }
                    .thenByDescending { it.lastUsedAt },
            )
            .take(limit)

    /**
     * 输入过程中匹配历史词：包含匹配（前缀自然也被包含），
     * 前缀优先，其次命中次数、最近使用时间。与当前输入完全相同的词不再提示。
     */
    fun match(
        entries: List<HistoryEntry>,
        query: String,
        limit: Int = SUGGESTION_LIMIT,
    ): List<HistoryEntry> {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return emptyList()
        return entries
            .filter { entry ->
                entry.keyword.isNotBlank() &&
                    entry.keyword.contains(normalized, ignoreCase = true) &&
                    !entry.keyword.equals(normalized, ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<HistoryEntry> {
                    it.keyword.startsWith(normalized, ignoreCase = true)
                }
                    .thenByDescending { it.hitCount }
                    .thenByDescending { it.lastUsedAt },
            )
            .take(limit)
    }
}
