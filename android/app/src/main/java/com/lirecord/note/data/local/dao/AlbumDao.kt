package com.lirecord.note.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.lirecord.note.data.local.entity.AlbumEntity
import com.lirecord.note.data.local.relation.AlbumCountRow
import kotlinx.coroutines.flow.Flow

@Dao
interface AlbumDao {

    @Query("SELECT * FROM albums ORDER BY id ASC")
    fun observeAll(): Flow<List<AlbumEntity>>

    @Query(
        """
        SELECT a.*, (SELECT COUNT(*) FROM creation_records r WHERE r.album_id = a.id) AS record_count
        FROM albums a
        ORDER BY a.id ASC
        """,
    )
    fun observeAllWithCount(): Flow<List<AlbumCountRow>>

    @Query("SELECT * FROM albums WHERE id = :id")
    fun observeById(id: Long): Flow<AlbumEntity?>

    @Query("SELECT * FROM albums WHERE id = :id")
    suspend fun getById(id: Long): AlbumEntity?

    @Query("SELECT * FROM albums WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): AlbumEntity?

    @Query("SELECT * FROM albums ORDER BY id ASC")
    suspend fun getAllForBackup(): List<AlbumEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(album: AlbumEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(albums: List<AlbumEntity>): List<Long>

    @Update
    suspend fun update(album: AlbumEntity)

    /** 删除专辑由外键 `ON DELETE SET NULL` 自动把关联记录的 album_id 置空。 */
    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
