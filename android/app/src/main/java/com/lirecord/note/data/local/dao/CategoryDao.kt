package com.lirecord.note.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lirecord.note.data.local.entity.CategoryEntity
import com.lirecord.note.data.local.relation.CategoryCountRow
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY id ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    /** 记录数量通过 SQL 聚合计算，不维护计数字段。 */
    @Query(
        """
        SELECT c.*, (SELECT COUNT(*) FROM creation_records r WHERE r.category_id = c.id) AS record_count
        FROM categories c
        ORDER BY c.id ASC
        """,
    )
    fun observeAllWithCount(): Flow<List<CategoryCountRow>>

    @Query("SELECT * FROM categories WHERE id = :id")
    fun observeById(id: Long): Flow<CategoryEntity?>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    /** 列排序规则为 NOCASE，同名判断不区分 ASCII 大小写。 */
    @Query("SELECT * FROM categories WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): CategoryEntity?

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllForBackup(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
