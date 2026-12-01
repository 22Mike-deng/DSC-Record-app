package com.lirecord.note.data.keyword

import com.lirecord.note.domain.model.KeywordCatalog

/**
 * 批量导入/复制的纯文本解析。
 *
 * 先按行处理（能正确识别 `2、长焦` 这类行首编号），再按逗号/顿号/分号/竖线切分；
 * 自动去除首尾空白、编号前缀、引号与句末标点，并按大小写不敏感去重。
 */
object KeywordImportParser {

    private val INLINE_SEPARATORS = Regex("[,，、;；|]+")
    private val NUMBERING = Regex("^\\s*\\d+\\s*[.．、)）]\\s*")
    private val BULLET = Regex("^\\s*[-*•·]\\s*")
    private val TRAILING = charArrayOf('。', '.', '；', ';', '，', ',', '：', ':')
    private val QUOTES = charArrayOf('"', '\'', '“', '”', '‘', '’', '《', '》', '「', '」')

    /** 单次导入上限，避免误粘一整篇文章。 */
    const val MAX_ITEMS = 300

    /** @return 解析后的去重结果，保持原始顺序。 */
    fun parse(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val seen = LinkedHashMap<String, String>()

        outer@ for (line in raw.lines()) {
            val stripped = stripPrefix(line)
            if (stripped.isBlank()) continue
            for (piece in stripped.split(INLINE_SEPARATORS)) {
                val cleaned = clean(piece)
                if (cleaned.isEmpty()) continue
                val key = cleaned.lowercase()
                if (key !in seen) seen[key] = cleaned
                if (seen.size >= MAX_ITEMS) break@outer
            }
        }
        return seen.values.toList()
    }

    /** 去掉行首编号或项目符号，必须在按顿号切分之前做。 */
    private fun stripPrefix(line: String): String {
        var text = NUMBERING.replace(line, "")
        text = BULLET.replace(text, "")
        return text
    }

    fun clean(piece: String): String {
        var text = piece.trim()
        // 先剥句末标点，再剥引号，最后再剥一次，处理「赛博朋克」。这种组合
        text = text.trimEnd(*TRAILING)
        text = text.trim(*QUOTES)
        text = text.trimEnd(*TRAILING)
        text = text.replace(Regex("\\s{2,}"), " ")
        return text.take(KeywordCatalog.TEXT_MAX).trim()
    }

    /** 统计新增与重复数量，供导入前确认。 */
    fun diff(existing: Collection<String>, incoming: List<String>): ImportDiff {
        val existingSet = existing.map { it.lowercase() }.toSet()
        var duplicate = 0
        val fresh = mutableListOf<String>()
        val seen = HashSet<String>()
        incoming.forEach { item ->
            val key = item.lowercase()
            when {
                key in existingSet || key in seen -> duplicate++
                else -> {
                    seen.add(key)
                    fresh.add(item)
                }
            }
        }
        return ImportDiff(fresh = fresh, duplicate = duplicate)
    }

    /** 把关键词列表拼成可直接粘贴回来的批量导入文本。 */
    fun toBulkText(items: Collection<String>): String = items.joinToString("\n")

    data class ImportDiff(val fresh: List<String>, val duplicate: Int)
}
