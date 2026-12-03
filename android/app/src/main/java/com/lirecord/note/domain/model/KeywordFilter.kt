package com.lirecord.note.domain.model

/**
 * 词云库的模糊搜索。
 *
 * 规则刻意保持简单可预期：
 * - 忽略大小写，按「包含」匹配，不做拼音或错字纠错；
 * - 空格分隔多个词时要求**全部命中**（AND），方便逐步缩小范围；
 * - 空查询返回原列表，由界面决定是否展示搜索态。
 */
object KeywordFilter {

    fun filter(keywords: List<Keyword>, query: String): List<Keyword> {
        val terms = terms(query)
        if (terms.isEmpty()) return keywords
        return keywords.filter { keyword ->
            val text = keyword.text.lowercase()
            terms.all { text.contains(it) }
        }
    }

    /** 把查询串切成小写词项；全角空格也当分隔符。 */
    fun terms(query: String): List<String> = query
        .lowercase()
        .split(Regex("[\\s\u3000]+"))
        .filter { it.isNotEmpty() }
}
