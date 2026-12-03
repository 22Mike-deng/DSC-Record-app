package com.lirecord.note.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.lirecord.note.data.local.entity.CreationRecordEntity
import com.lirecord.note.data.local.relation.RecordWithRelations
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordDao {

    /**
     * 组合筛选 + 关键词搜索。
     * 参数为空表示不限制；关键词中的 `%`、`_`、`\` 已在调用前转义，配合 `ESCAPE '\'` 按普通字符匹配。
     */
    @Transaction
    @Query(
        """
        SELECT * FROM creation_records
        WHERE (:type IS NULL OR record_type = :type)
          AND (:categoryId IS NULL OR category_id = :categoryId)
          AND (:albumId IS NULL OR album_id = :albumId)
          AND (:withoutAlbum = 0 OR album_id IS NULL)
          AND (:keyword IS NULL
               OR title LIKE '%' || :keyword || '%' ESCAPE '\'
               OR content_url LIKE '%' || :keyword || '%' ESCAPE '\'
               OR prompt LIKE '%' || :keyword || '%' ESCAPE '\')
        ORDER BY pinned_at IS NULL, pinned_at DESC, updated_at DESC, id DESC
        """,
    )
    fun observeRecords(
        type: String?,
        categoryId: Long?,
        albumId: Long?,
        withoutAlbum: Int,
        keyword: String?,
    ): Flow<List<RecordWithRelations>>

    /** 首页「最近记录」：严格按更新时间，不含置顶排序，避免旧置顶条目挤掉真正的最近记录。 */
    @Transaction
    @Query(
        """
        SELECT * FROM creation_records
        WHERE (:type IS NULL OR record_type = :type)
        ORDER BY updated_at DESC, id DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(type: String?, limit: Int): Flow<List<RecordWithRelations>>

    @Transaction
    @Query("SELECT * FROM creation_records WHERE id = :id")
    fun observeRecord(id: Long): Flow<RecordWithRelations?>

    @Transaction
    @Query("SELECT * FROM creation_records WHERE id = :id")
    suspend fun getRecord(id: Long): RecordWithRelations?

    @Query("SELECT COUNT(*) FROM creation_records")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM creation_records WHERE record_type = :type")
    fun observeCountByType(type: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM creation_records WHERE category_id = :categoryId")
    suspend fun countByCategory(categoryId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(record: CreationRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(records: List<CreationRecordEntity>): List<Long>

    @Update
    suspend fun update(record: CreationRecordEntity)

    @Query("DELETE FROM creation_records WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    /** 备份去重：类型 + 标题 + 链接 + 提示词 + 分类 + 专辑 + 创建时间（《03-数据库设计》11.4）。 */
    @Query(
        """
        SELECT COUNT(*) FROM creation_records
        WHERE record_type = :type
          AND title = :title
          AND content_url = :url
          AND prompt = :prompt
          AND category_id = :categoryId
          AND COALESCE(album_id, -1) = :albumId
          AND created_at = :createdAt
        """,
    )
    suspend fun countIdentical(
        type: String,
        title: String,
        url: String,
        prompt: String,
        categoryId: Long,
        albumId: Long,
        createdAt: Long,
    ): Int

    @Query("SELECT * FROM creation_records ORDER BY created_at ASC, id ASC")
    suspend fun getAllForBackup(): List<CreationRecordEntity>

    /** 某类型当前已置顶数量，用于 10 条上限判断。 */
    @Query("SELECT COUNT(*) FROM creation_records WHERE record_type = :type AND pinned_at IS NOT NULL")
    suspend fun countPinned(type: String): Int

    /** 置顶传当前时间，取消置顶传 null。 */
    @Query("UPDATE creation_records SET pinned_at = :pinnedAt WHERE id = :id")
    suspend fun setPinnedAt(id: Long, pinnedAt: Long?): Int
}
