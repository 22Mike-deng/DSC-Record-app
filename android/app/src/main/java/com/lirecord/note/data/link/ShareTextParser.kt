package com.lirecord.note.data.link

/**
 * 从「分享口令」这类夹杂文案的文本里提取链接。
 *
 * 典型输入（抖音口令）：
 * `8.74 复制打开抖音，看看【某某的作品】... https://v.douyin.com/xxxx/ f@B.gB :7pm XMw:/ 08/09`
 *
 * 只做一件事：找到第一个 http(s) 链接，并去掉紧跟在后面的中文标点与括号，
 * 不做短链展开、不做内容校验。空白与全角空格都视为分隔符。
 */
object ShareTextParser {

    // 中文标点与各类括号一律视为链接边界，避免把「链接，谢谢」里的逗号连带吞进来
    private val URL_REGEX = Regex(
        """https?://[^\s\u3000，。；：！？、（）【】「」『』《》〈〉“”‘’"'<>]+""",
        RegexOption.IGNORE_CASE,
    )

    /** URL 结尾常见的中英文标点，分享文案里经常直接连在链接后面。 */
    private const val TRAILING = ".,;:!?，。；：！？、）)】」』》\"'“”‘’<>"

    /**
     * 提取第一个链接。
     *
     * 纯链接输入也返回它自己；没有任何链接时返回 null。
     */
    fun extractFirst(raw: String): String? {
        val candidate = URL_REGEX.find(raw.trim())?.value ?: return null
        return candidate.trimEnd { it in TRAILING }.ifBlank { null }
    }

    /**
     * 输入是否「夹带文案」——即去掉链接后还剩下别的内容。
     * 用来判断这是粘贴的分享口令，而不是用户手动输入的链接，避免自动替换干扰正常输入。
     */
    fun isShareText(raw: String): Boolean {
        val text = raw.trim()
        val url = extractFirst(text) ?: return false
        return text != url
    }

    /** 提取全部链接，按出现顺序去重。 */
    fun extractAll(raw: String): List<String> = URL_REGEX.findAll(raw)
        .map { it.value.trimEnd { ch -> ch in TRAILING } }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
}
