package com.lirecord.note.data.backup

import kotlinx.serialization.Serializable

/**
 * 备份文件结构（《03-数据库设计》11.1）。
 * 时间统一为 UTC Unix 毫秒，文件顶层记录格式版本。
 */
@Serializable
data class BackupBundle(
    val formatVersion: Int,
    val exportedAt: String,
    val categories: List<BackupCategory> = emptyList(),
    val albums: List<BackupAlbum> = emptyList(),
    val records: List<BackupRecord> = emptyList(),
    /** v2 新增：Skills 提示词。v1 旧备份没有这一段，缺省为空即可正常导入。 */
    val skills: List<BackupSkill> = emptyList(),
    /** v3 新增：提示词库（整段提示词）。v1 / v2 旧备份没有这一段，缺省为空即可正常导入。 */
    val prompts: List<BackupPrompt> = emptyList(),
) {
    companion object {
        /**
         * v1 → v2：增加 skills 段；v2 → v3：增加 prompts 段。
         * 导入时只拒绝「大于当前版本」的文件，旧版本缺省段按空集合处理。
         */
        const val CURRENT_FORMAT_VERSION = 3
        const val SUGGESTED_FILE_NAME = "DSC-Record_备份.lirecord.json"
    }
}

/**
 * 导出范围：整库、单条记录、某个分类、某个专辑。
 *
 * 子集导出仍会带上记录引用到的分类与专辑，保证导入时外键完整。
 */
sealed interface BackupScope {

    data object All : BackupScope

    data class SingleRecord(val recordId: Long) : BackupScope

    data class Category(val categoryId: Long) : BackupScope

    data class Album(val albumId: Long) : BackupScope
}

@Serializable
data class BackupCategory(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupAlbum(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupRecord(
    val id: Long,
    val recordType: String,
    val title: String,
    val contentUrl: String,
    /** 首图之外的图片；旧版备份没有该字段，缺省为空即"只有一张图"。 */
    val imageUrls: List<String> = emptyList(),
    val prompt: String,
    val categoryId: Long,
    val albumId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/**
 * 一条 Skill 的备份形态。
 *
 * 不导出本地自增 ID：导入时按 `(name, prompt, sourceUrl)` 去重，只增不改，
 * 所以 ID 没有跨设备意义。[createdAt] 缺省时按导入时刻补齐。
 */
@Serializable
data class BackupSkill(
    val name: String,
    val category: String,
    val prompt: String,
    val sourceUrl: String? = null,
    val favorite: Boolean = false,
    val pinnedAt: Long? = null,
    val createdAt: Long? = null,
)

/**
 * 一条提示词的备份形态（v3 新增）。
 *
 * 不导出本地自增 ID：导入时按 `(kind, category, prompt)` 去重，只增不改。
 * [title] 为空串表示无标题；[createdAt] 缺省时按导入时刻补齐。
 */
@Serializable
data class BackupPrompt(
    val title: String = "",
    val kind: String,
    val category: String,
    val prompt: String,
    val createdAt: Long? = null,
)

class BackupException(message: String) : Exception(message)
