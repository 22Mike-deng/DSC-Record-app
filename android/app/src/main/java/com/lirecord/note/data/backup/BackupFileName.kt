package com.lirecord.note.data.backup

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 备份文件名规则：`DSC-Record-<名称>-<yyyy-MM-dd-HH>.lirecord.json`。
 *
 * 名称来自记录标题、分类名或专辑名，非法字符会被替换成短横线，
 * 避免不同系统的文件选择器拒绝写入。
 */
object BackupFileName {

    private val TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH")
    private val ILLEGAL = Regex("""[\\/:*?"<>|\r\n\t]""")
    private val BLANKS = Regex("\\s+")

    fun suggest(
        scope: BackupScope,
        label: String?,
        now: LocalDateTime = LocalDateTime.now(),
    ): String {
        val fallback = when (scope) {
            BackupScope.All -> "备份"
            is BackupScope.SingleRecord -> "记录"
            is BackupScope.Category -> "分类"
            is BackupScope.Album -> "专辑"
        }
        val safeName = sanitize(label).ifBlank { fallback }
        return "DSC-Record-$safeName-${now.format(TIME_FORMAT)}.lirecord.json"
    }

    fun sanitize(label: String?): String =
        ILLEGAL.replace(label.orEmpty(), "-")
            .let { BLANKS.replace(it, "-") }
            .trim('-', ' ')
            .take(40)
}
