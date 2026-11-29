package com.lirecord.note.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.lirecord.note.data.local.Converters
import com.lirecord.note.data.local.dao.AlbumDao
import com.lirecord.note.data.local.dao.CategoryDao
import com.lirecord.note.data.local.dao.RecordDao
import com.lirecord.note.data.local.entity.AlbumEntity
import com.lirecord.note.data.local.entity.CategoryEntity
import com.lirecord.note.data.local.entity.CreationRecordEntity

/**
 * 本地数据库。`version = 1`，不使用破坏性迁移（《03-数据库设计》13）。
 */
@Database(
    entities = [
        CategoryEntity::class,
        AlbumEntity::class,
        CreationRecordEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class LiRecordDatabase : RoomDatabase() {

    abstract fun recordDao(): RecordDao
    abstract fun categoryDao(): CategoryDao
    abstract fun albumDao(): AlbumDao

    companion object {
        const val NAME = "lirecord.db"

        fun build(context: Context): LiRecordDatabase =
            Room.databaseBuilder(context, LiRecordDatabase::class.java, NAME).build()
    }
}
