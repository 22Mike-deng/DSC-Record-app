package com.lirecord.note.domain.model

/**
 * 列表查询条件。所有字段为空表示不限制（见《03-数据库设计》10.2）。
 */
data class RecordQuery(
    val type: RecordType? = null,
    val keyword: String = "",
    val categoryId: Long? = null,
    val albumId: Long? = null,
    val withoutAlbum: Boolean = false,
) {
    val hasKeyword: Boolean get() = keyword.isNotBlank()
    val hasFilter: Boolean get() = categoryId != null || albumId != null || withoutAlbum
}
