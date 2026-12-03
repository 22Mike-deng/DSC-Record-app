package com.lirecord.note.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lirecord.note.data.local.entity.KeywordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KeywordDao {

    @Query("SELECT * FROM keywords WHERE kind = :kind AND category = :category ORDER BY created_at DESC, id DESC")
    fun observe(kind: String, category: String): Flow<List<KeywordEntity>>

    /** 整个大类的关键词，用于跨子类搜索。 */
    @Query("SELECT * FROM keywords WHERE kind = :kind ORDER BY category, created_at DESC, id DESC")
    fun observeKind(kind: String): Flow<List<KeywordEntity>>

    @Query("SELECT COUNT(*) FROM keywords WHERE kind = :kind AND category = :category")
    fun observeCount(kind: String, category: String): Flow<Int>

    @Query("SELECT text FROM keywords WHERE kind = :kind AND category = :category")
    suspend fun texts(kind: String, category: String): List<String>

    @Query("SELECT * FROM keywords ORDER BY kind, category, created_at")
    suspend fun all(): List<KeywordEntity>

    /** 唯一索引冲突时忽略，返回 -1 表示这条是重复项。 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<KeywordEntity>): List<Long>

    @Query("DELETE FROM keywords WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM keywords WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>): Int

    @Query("DELETE FROM keywords WHERE kind = :kind AND category = :category")
    suspend fun clearCategory(kind: String, category: String): Int
}
