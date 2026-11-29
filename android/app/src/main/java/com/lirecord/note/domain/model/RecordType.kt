package com.lirecord.note.domain.model

/**
 * 记录类型。创建后不可修改（见《01-需求规格说明书》6.4）。
 */
enum class RecordType {
    IMAGE,
    VIDEO;

    val displayName: String
        get() = when (this) {
            IMAGE -> "图片"
            VIDEO -> "视频"
        }

    val routeSegment: String
        get() = name.lowercase()

    companion object {
        fun fromRoute(value: String?): RecordType? = when (value?.lowercase()) {
            "image" -> IMAGE
            "video" -> VIDEO
            else -> null
        }

        fun fromStored(value: String): RecordType = when (value) {
            "VIDEO" -> VIDEO
            else -> IMAGE
        }
    }
}
