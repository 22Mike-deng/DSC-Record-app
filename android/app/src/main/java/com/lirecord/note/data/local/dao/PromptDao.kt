package com.lirecord.note.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lirecord.note.data.local.entity.PromptEntity
import kotlinx.coroutines.flow.Flow

/**
 * 提示词表访问。
 *
 * 关键词搜索刻意**不**放进 SQL：SQLite 的 `LIKE` 只对 ASCII 折叠大小写，
 * 多词 AND 也无法用单个 LIKE 表达；过滤统一交给
 * [com.lirecord.note.domain.model.PromptFilter] 在内存里完成，语义只有一处。
 */
@Dao
interface PromptDao {

    /** 当前子类的提示词，按更新时间倒序（同时间按 id 倒序，保证顺序稳定）。 */
    @Query(
        """
        SELECT * FROM prompts
        WHERE kind = :kind AND category = :category
        ORDER BY updated_at DESC, id DESC
        """,
    )
    fun observe(kind: String, category: String): Flow<List<PromptEntity>>

    /** 整个大类的提示词，用于跨子类搜索。 */
    @Query(
        """
        SELECT * FROM prompts
        WHERE kind = :kind
        ORDER BY updated_at DESC, id DESC
        """,
    )
    fun observeKind(kind: String): Flow<List<PromptEntity>>

    @Query("SELECT * FROM prompts WHERE id = :id")
    suspend fun getById(id: Long): PromptEntity?

    @Query("SELECT * FROM prompts ORDER BY kind, category, updated_at DESC, id DESC")
    suspend fun getAllForBackup(): List<PromptEntity>

    @Query("SELECT COUNT(*) FROM prompts")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM prompts WHERE kind = :kind AND category = :category")
    suspend fun countCategory(kind: String, category: String): Int

    /** 同子类下提示词完全一致即视为重复；[excludeId] 用于编辑时排除自身。 */
    @Query(
        """
        SELECT COUNT(*) FROM prompts
        WHERE kind = :kind
          AND category = :category
          AND prompt = :prompt
          AND id != :excludeId
        """,
    )
    suspend fun countDuplicate(
        kind: String,
        category: String,
        prompt: String,
        excludeId: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(prompt: PromptEntity): Long

    @Update
    suspend fun update(prompt: PromptEntity)

    @Query("DELETE FROM prompts WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM prompts WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>): Int

    @Query("DELETE FROM prompts WHERE kind = :kind AND category = :category")
    suspend fun clearCategory(kind: String, category: String): Int
}
