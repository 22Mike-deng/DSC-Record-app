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
import com.lirecord.note.data.local.dao.AnalysisJobDao
import com.lirecord.note.data.local.dao.KeywordDao
import com.lirecord.note.data.local.entity.AnalysisJobEntity
import com.lirecord.note.data.local.entity.CreationRecordEntity
import com.lirecord.note.data.local.entity.KeywordEntity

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
        KeywordEntity::class,
        AnalysisJobEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class LiRecordDatabase : RoomDatabase() {

    abstract fun recordDao(): RecordDao
    abstract fun categoryDao(): CategoryDao
    abstract fun albumDao(): AlbumDao
    abstract fun keywordDao(): KeywordDao
    abstract fun analysisJobDao(): AnalysisJobDao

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

        /** v2 → v3：新增词云库关键词表。 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `keywords` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`text` TEXT NOT NULL, " +
                        "`created_at` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_keywords_kind_category` ON `keywords` (`kind`, `category`)")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `idx_keywords_unique` ON `keywords` (`kind`, `category`, `text`)",
                )
            }
        }

        /** v3 → v4：新增后台分析任务表，用于持久化分析历史。 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `analysis_jobs` (" +
                        "`id` TEXT NOT NULL, " +
                        "`prompt` TEXT NOT NULL, " +
                        "`prompt_preview` TEXT NOT NULL, " +
                        "`kinds` TEXT NOT NULL, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "`started_at` INTEGER, " +
                        "`finished_at` INTEGER, " +
                        "`status` TEXT NOT NULL, " +
                        "`completed_chunks` INTEGER NOT NULL, " +
                        "`total_chunks` INTEGER NOT NULL, " +
                        "`result_json` TEXT, " +
                        "`error` TEXT, " +
                        "PRIMARY KEY(`id`))",
                )
            }
        }

        /** v4 → v5：记录增加置顶时间，支持图片 / 视频各置顶 10 条。 */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE creation_records ADD COLUMN pinned_at INTEGER")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_records_type_pinned` " +
                        "ON `creation_records` (`record_type`, `pinned_at`)",
                )
            }
        }

        fun build(context: Context): LiRecordDatabase =
            Room.databaseBuilder(context, LiRecordDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
