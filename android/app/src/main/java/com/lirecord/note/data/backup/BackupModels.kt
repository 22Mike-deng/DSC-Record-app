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
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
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

class BackupException(message: String) : Exception(message)
