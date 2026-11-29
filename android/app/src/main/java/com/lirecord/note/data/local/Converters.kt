package com.lirecord.note.data.local

import androidx.room.TypeConverter
import com.lirecord.note.domain.model.RecordType

/**
 * 枚举以字符串常量入库，数据库 CHECK 约束（v1 由 Room schema 生成）保证取值合法。
 */
class Converters {

    @TypeConverter
    fun fromRecordType(type: RecordType): String = type.name

    @TypeConverter
    fun toRecordType(value: String): RecordType = RecordType.fromStored(value)
}
