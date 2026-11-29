package com.lirecord.note.data.local.relation

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Relation
import com.lirecord.note.data.local.entity.AlbumEntity
import com.lirecord.note.data.local.entity.CategoryEntity
import com.lirecord.note.data.local.entity.CreationRecordEntity

/**
 * 记录 + 分类 + 专辑（可空）的关联查询对象。
 * 查询需配合 `@Transaction`，避免读取期间出现不一致状态。
 */
data class RecordWithRelations(
    @Embedded val record: CreationRecordEntity,
    @Relation(parentColumn = "category_id", entityColumn = "id")
    val category: CategoryEntity,
    @Relation(parentColumn = "album_id", entityColumn = "id")
    val album: AlbumEntity?,
)

data class CategoryCountRow(
    @Embedded val category: CategoryEntity,
    @ColumnInfo(name = "record_count") val recordCount: Int,
)

data class AlbumCountRow(
    @Embedded val album: AlbumEntity,
    @ColumnInfo(name = "record_count") val recordCount: Int,
)
