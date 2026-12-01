package com.lirecord.note.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 词云库关键词。`(kind, category, text)` 唯一，导入重复项会被数据库直接忽略。
 */
@Entity(
    tableName = "keywords",
    indices = [
        Index(name = "idx_keywords_kind_category", value = ["kind", "category"]),
        Index(name = "idx_keywords_unique", value = ["kind", "category", "text"], unique = true),
    ],
)
data class KeywordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val category: String,
    val text: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)
