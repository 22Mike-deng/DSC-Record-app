package com.lirecord.note.data.keyword

import com.lirecord.note.domain.model.KeywordKind

/** 一次分析任务的状态。 */
enum class AnalysisJobStatus(val label: String) {
    QUEUED("排队中"),
    RUNNING("分析中"),
    SUCCESS("已完成"),
    FAILED("失败"),
    CANCELLED("已取消"),
}

/**
 * 一条后台分析任务。
 *
 * 任务活在 [AnalysisJobManager] 里，不随页面销毁；用户可以先投递多条再去看结果。
 */
data class AnalysisJob(
    val id: String,
    /** 提示词原文，便于回看或再次投递。 */
    val prompt: String,
    val promptPreview: String,
    val kinds: Set<KeywordKind>,
    val createdAt: Long,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val status: AnalysisJobStatus = AnalysisJobStatus.QUEUED,
    val completedChunks: Int = 0,
    val totalChunks: Int = 0,
    val groups: List<AnalyzedGroup> = emptyList(),
    val error: String? = null,
) {
    val isRunning: Boolean
        get() = status == AnalysisJobStatus.RUNNING || status == AnalysisJobStatus.QUEUED

    /** 已耗时（毫秒）：进行中算到现在，结束后算到结束时刻。 */
    fun elapsed(now: Long = System.currentTimeMillis()): Long =
        (finishedAt ?: now) - (startedAt ?: createdAt)

    val totalKeywords: Int get() = groups.sumOf { it.items.size }

    companion object {
        fun labelOf(kinds: Set<KeywordKind>): String =
            if (kinds.isEmpty()) "未选择" else kinds.joinToString("+") { it.label }
    }
}
