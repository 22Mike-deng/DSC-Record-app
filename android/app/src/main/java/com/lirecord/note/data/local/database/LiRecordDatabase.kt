package com.lirecord.note.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.TypeConverters
import com.lirecord.note.data.local.Converters
import com.lirecord.note.data.local.dao.AlbumDao
import com.lirecord.note.data.local.dao.CategoryDao
import com.lirecord.note.data.local.dao.RecordDao
import com.lirecord.note.data.local.entity.AlbumEntity
import com.lirecord.note.data.local.entity.CategoryEntity
import com.lirecord.note.data.local.entity.CreationRecordEntity

/**
 * 本地数据库。不使用破坏性迁移（《03-数据库设计》13）。
 *
 * v1 → v2：创建记录表增加 `image_urls`，用于一条图片记录存多张图（上限 5）。
 */
@Database(
    entities = [
        CategoryEntity::class,
        AlbumEntity::class,
        CreationRecordEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class LiRecordDatabase : RoomDatabase() {

    abstract fun recordDao(): RecordDao
    abstract fun categoryDao(): CategoryDao
    abstract fun albumDao(): AlbumDao

    companion object {
        const val NAME = "lirecord.db"

        /** v1 → v2：只加列并给默认值，已有记录保持不变。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE creation_records ADD COLUMN image_urls TEXT NOT NULL DEFAULT ''",
                )
            }
        }

        fun build(context: Context): LiRecordDatabase =
            Room.databaseBuilder(context, LiRecordDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
