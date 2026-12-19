package com.lirecord.note.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 提示词库表（数据库 v7 新增）。
 *
 * - 整条提示词存在 `prompt` 里，内部换行与缩进原样保留，不拆词；
 * - `title` 为空串表示无标题（界面上用提示词首行兜底显示）；
 * - 子类编码存在 `category` 里，内置目录在 [com.lirecord.note.domain.model.PromptCatalog]，
 *   自定义子类在 DataStore（`lirecord_prompt_categories`），与关键词库完全隔离。
 */
@Entity(
    tableName = "prompts",
    indices = [
        Index(name = "idx_prompts_kind_category_updated", value = ["kind", "category", "updated_at"]),
        Index(name = "idx_prompts_kind_updated", value = ["kind", "updated_at"]),
    ],
)
data class PromptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val category: String,
    val title: String,
    val prompt: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
