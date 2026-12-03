package com.lirecord.note.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lirecord.note.domain.model.RecordType

/**
 * 创作记录表。字段、外键与索引见《03-数据库设计》6。
 *
 * - 分类外键 `NO ACTION`：有记录的分类不允许删除。
 * - 专辑外键 `SET NULL`：删除专辑仅解除关联。
 */
@Entity(
    tableName = "creation_records",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onUpdate = ForeignKey.CASCADE,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["album_id"],
            onUpdate = ForeignKey.CASCADE,
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(name = "idx_records_type_updated", value = ["record_type", "updated_at", "id"]),
        Index(name = "idx_records_type_pinned", value = ["record_type", "pinned_at"]),
        Index(name = "idx_records_category_updated", value = ["category_id", "updated_at"]),
        Index(name = "idx_records_album_updated", value = ["album_id", "updated_at"]),
        Index(name = "idx_records_created", value = ["created_at"]),
    ],
)
data class CreationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "record_type") val recordType: RecordType,
    val title: String,
    @ColumnInfo(name = "content_url") val contentUrl: String,
    /**
     * 首图之外的其他图片链接，JSON 数组字符串；空串表示只有一张图。
     * 保留 [contentUrl] 作为首图，既有搜索、预览与列表逻辑无需改动。
     */
    @ColumnInfo(name = "image_urls", defaultValue = "") val imageUrls: String = "",
    val prompt: String,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    @ColumnInfo(name = "album_id") val albumId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    /** 置顶时间；null 表示未置顶。列表按「置顶优先，其次更新时间」排序。 */
    @ColumnInfo(name = "pinned_at") val pinnedAt: Long? = null,
)
