package com.lirecord.note.data.local.relation

import androidx.room.ColumnInfo

/** 类别分布查询行：`SELECT category, COUNT(*) AS count FROM skills GROUP BY category`。 */
data class SkillCategoryRow(
    val category: String,
    @ColumnInfo(name = "count") val count: Int,
)
