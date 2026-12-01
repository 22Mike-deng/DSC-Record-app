package com.lirecord.note.data.keyword

/**
 * 长提示词切分。
 *
 * 模型一次性分析几千字会：响应很慢 → 被判定超时；或者输出预算被吃掉 → 返回空内容。
 * 所以先把提示词按段落/句子切成若干段，逐段分析后合并结果。
 */
object PromptChunker {

    /** 单段最大字符数。经验值：1200 字左右模型能在十几秒内输出完整 JSON。 */
    const val MAX_CHARS = 1200

    fun split(text: String, maxChars: Int = MAX_CHARS): List<String> {
        val normalized = text
            .replace("<br/>", "\n")
            .replace("<br>", "\n")
            .replace("<br />", "\n")
            .trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length <= maxChars) return listOf(normalized)

        val paragraphs = normalized.split(Regex("\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val chunks = mutableListOf<String>()
        val buffer = StringBuilder()

        fun flush() {
            if (buffer.isNotEmpty()) {
                chunks.add(buffer.toString())
                buffer.clear()
            }
        }

        paragraphs.forEach { paragraph ->
            val pieces = if (paragraph.length > maxChars) {
                splitSentences(paragraph, maxChars)
            } else {
                listOf(paragraph)
            }
            pieces.forEach { piece ->
                if (buffer.isNotEmpty() && buffer.length + piece.length + 1 > maxChars) flush()
                if (buffer.isNotEmpty()) buffer.append('\n')
                buffer.append(piece)
            }
        }
        flush()
        return chunks
    }

    /** 段落本身超长时按中文句末标点切，实在不行才硬切。 */
    private fun splitSentences(paragraph: String, maxChars: Int): List<String> {
        val sentences = paragraph.split(Regex("(?<=[。！？!?；;])"))
        val result = mutableListOf<String>()
        val buffer = StringBuilder()
        sentences.forEach { sentence ->
            if (sentence.length > maxChars) {
                if (buffer.isNotEmpty()) {
                    result.add(buffer.toString())
                    buffer.clear()
                }
                sentence.chunked(maxChars).forEach { result.add(it) }
                return@forEach
            }
            if (buffer.isNotEmpty() && buffer.length + sentence.length > maxChars) {
                result.add(buffer.toString())
                buffer.clear()
            }
            buffer.append(sentence)
        }
        if (buffer.isNotEmpty()) result.add(buffer.toString())
        return result.filter { it.isNotBlank() }
    }
}
