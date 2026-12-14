package com.lirecord.note.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lirecord.note.data.local.entity.SkillEntity
import com.lirecord.note.data.local.relation.SkillCategoryRow
import kotlinx.coroutines.flow.Flow

@Dao
interface SkillDao {

    /**
     * 类别过滤。
     *
     * 关键词刻意**不**放进 SQL：SQLite 的 `LIKE` 只对 ASCII 做大小写折叠
     * （`Ärger` 用 `ärger` 搜会被整行丢掉），而且多词 AND 也无法用单个 LIKE 表达。
     * 关键词统一由仓储层的 [com.lirecord.note.domain.model.SkillFilter] 过滤，语义只有一处。
     * 排序固定为「置顶 → 收藏 → 更新时间 → id」，与列表展示顺序一致。
     */
    @Query(
        """
        SELECT * FROM skills
        WHERE (:category IS NULL OR category = :category)
        ORDER BY pinned_at IS NULL, pinned_at DESC, favorite DESC, updated_at DESC, id DESC
        """,
    )
    fun observeSkills(category: String?): Flow<List<SkillEntity>>

    /** 类别 chip 的数据源：按条数降序、同数按名称升序。 */
    @Query(
        """
        SELECT category, COUNT(*) AS count FROM skills
        GROUP BY category
        ORDER BY COUNT(*) DESC, category ASC
        """,
    )
    fun observeCategories(): Flow<List<SkillCategoryRow>>

    @Query("SELECT COUNT(*) FROM skills")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM skills")
    suspend fun countAll(): Int

    @Query("SELECT * FROM skills WHERE id = :id")
    suspend fun getById(id: Long): SkillEntity?

    @Query("SELECT * FROM skills ORDER BY created_at ASC, id ASC")
    suspend fun getAllForBackup(): List<SkillEntity>

    /** 重名检查：名称 + 提示词 + 来源完全一致即视为同一条；[excludeId] 用于编辑时排除自身。 */
    @Query(
        """
        SELECT COUNT(*) FROM skills
        WHERE name = :name
          AND prompt = :prompt
          AND COALESCE(source_url, '') = :sourceUrl
          AND id != :excludeId
        """,
    )
    suspend fun countDuplicate(name: String, prompt: String, sourceUrl: String, excludeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(skill: SkillEntity): Long

    @Update
    suspend fun update(skill: SkillEntity)

    @Query("DELETE FROM skills WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    /** 置顶传当前时间，取消置顶传 null。 */
    @Query("UPDATE skills SET pinned_at = :pinnedAt WHERE id = :id")
    suspend fun setPinnedAt(id: Long, pinnedAt: Long?): Int

    @Query("UPDATE skills SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Int): Int
}
