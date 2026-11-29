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
        const val SUGGESTED_FILE_NAME = "LiRecord_Note_备份.lirecord.json"
    }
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
    val prompt: String,
    val categoryId: Long,
    val albumId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

class BackupException(message: String) : Exception(message)
