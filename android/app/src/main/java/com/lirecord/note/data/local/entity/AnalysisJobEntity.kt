package com.lirecord.note.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 后台分析任务。落库后重启应用还能看到历史任务与结果，可当"分析记录"回看。
 *
 * 进行中的任务无法跨进程续跑，启动时会被标记为失败（见 AnalysisJobManager.recoverInterrupted）。
 */
@Entity(tableName = "analysis_jobs")
data class AnalysisJobEntity(
    @PrimaryKey val id: String,
    /** 提示词原文，便于回看/再次投递。 */
    val prompt: String,
    @ColumnInfo(name = "prompt_preview") val promptPreview: String,
    /** 大类集合，用逗号分隔的枚举名，如 `IMAGE,VIDEO`。 */
    val kinds: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long? = null,
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null,
    val status: String,
    @ColumnInfo(name = "completed_chunks") val completedChunks: Int = 0,
    @ColumnInfo(name = "total_chunks") val totalChunks: Int = 0,
    /** 结果 JSON，见 AnalysisJobRepository 的编解码。 */
    @ColumnInfo(name = "result_json") val resultJson: String? = null,
    val error: String? = null,
)
