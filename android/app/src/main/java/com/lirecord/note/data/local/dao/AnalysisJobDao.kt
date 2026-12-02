package com.lirecord.note.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.lirecord.note.data.local.entity.AnalysisJobEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AnalysisJobDao {

    /** 最近的在前面；历史太多时只取前 30 条，避免任务栏无限长。 */
    @Query("SELECT * FROM analysis_jobs ORDER BY created_at DESC LIMIT 30")
    fun observeRecent(): Flow<List<AnalysisJobEntity>>

    @Query("SELECT * FROM analysis_jobs WHERE id = :id")
    suspend fun find(id: String): AnalysisJobEntity?

    @Query("SELECT * FROM analysis_jobs WHERE status IN ('QUEUED','RUNNING')")
    suspend fun findUnfinished(): List<AnalysisJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: AnalysisJobEntity)

    @Query("DELETE FROM analysis_jobs WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM analysis_jobs WHERE status NOT IN ('QUEUED','RUNNING')")
    suspend fun clearFinished(): Int

    @Query("DELETE FROM analysis_jobs")
    suspend fun clearAll()
}
