package com.lirecord.note.domain.model

import java.time.Instant

/**
 * 一条创作记录。仅保存链接与文字，不保存媒体文件（D-05）。
 */
data class CreationRecord(
    val id: Long,
    val type: RecordType,
    val title: String,
    val contentUrl: String,
    val prompt: String,
    val categoryId: Long,
    val albumId: Long?,
    val createdAt: Instant,
    val updatedAt: Instant,
)

/**
 * 记录 + 分类/专辑名称，用于列表与详情展示。
 */
data class RecordDetails(
    val record: CreationRecord,
    val category: Category,
    val album: Album?,
)

/**
 * 编辑页提交的数据。
 */
data class RecordInput(
    val type: RecordType,
    val title: String,
    val contentUrl: String,
    val prompt: String,
    val categoryId: Long?,
    val albumId: Long?,
)

/**
 * 顶部统计：总记录数、图片数、视频数。
 */
data class RecordCounts(
    val total: Int = 0,
    val images: Int = 0,
    val videos: Int = 0,
)
