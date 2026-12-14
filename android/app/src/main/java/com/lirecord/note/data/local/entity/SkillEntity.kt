package com.lirecord.note.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Skills 收录表（数据库 v6 新增）。
 *
 * - 类别是自由文本，没有独立类别表：一个 Skill 只有一个类别，用它做过滤足够了。
 * - `favorite` 用 INTEGER 存布尔，Room 的 KSP 生成 schema 时按 `DEFAULT 0` 校验，
 *   因此这里必须标注 defaultValue，和 `MIGRATION_5_6` 的建表语句保持一致。
 */
@Entity(
    tableName = "skills",
    indices = [
        Index(name = "idx_skills_category_updated", value = ["category", "updated_at"]),
        Index(name = "idx_skills_pinned_favorite", value = ["pinned_at", "favorite"]),
    ],
)
data class SkillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val prompt: String,
    @ColumnInfo(name = "source_url") val sourceUrl: String? = null,
    @ColumnInfo(defaultValue = "0") val favorite: Int = 0,
    @ColumnInfo(name = "pinned_at") val pinnedAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
