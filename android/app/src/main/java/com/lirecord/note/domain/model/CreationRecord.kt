package com.lirecord.note.domain.model

import java.time.Instant

/**
 * 一条创作记录。仅保存链接与文字，不保存媒体文件（D-05）。
 */
data class CreationRecord(
    val id: Long,
    val type: RecordType,
    val title: String,
    /** 首图 / 视频页链接；图片记录多图时这里存第一张。 */
    val contentUrl: String,
    /** 首图之外的其他图片，最多 [MAX_IMAGES] - 1 张。视频记录恒为空。 */
    val imageUrls: List<String> = emptyList(),
    val prompt: String,
    val categoryId: Long,
    val albumId: Long?,
    val createdAt: Instant,
    val updatedAt: Instant,
    /** 置顶时间；null 表示未置顶。列表按「置顶优先，其次更新时间」排序。 */
    val pinnedAt: Instant? = null,
) {
    /** 一条记录的全部图片：首图在前。视频记录只含 contentUrl。 */
    val allImageUrls: List<String>
        get() = listOf(contentUrl) + imageUrls

    val isPinned: Boolean get() = pinnedAt != null
}

/** 每条类型（图片 / 视频）最多可置顶的记录数。 */
const val MAX_PINNED = 10

/** 单条图片记录的图片数量上限。 */
const val MAX_IMAGES = 5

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
    /** 首图之外的图片，仅图片类型有效。 */
    val imageUrls: List<String> = emptyList(),
)

/**
 * 顶部统计：总记录数、图片数、视频数。
 */
data class RecordCounts(
    val total: Int = 0,
    val images: Int = 0,
    val videos: Int = 0,
)
