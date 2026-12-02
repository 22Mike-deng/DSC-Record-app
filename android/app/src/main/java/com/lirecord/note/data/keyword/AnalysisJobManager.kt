package com.lirecord.note.data.keyword

import com.lirecord.note.data.local.datastore.ModelConfigStore
import com.lirecord.note.domain.model.KeywordCategory
import com.lirecord.note.domain.model.KeywordKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 后台分析任务队列。
 *
 * - 任务跑在自己的作用域里，退出页面/关闭弹窗都不会中断；
 * - 允许多条同时提交，各自独立推进；
 * - 状态与结果落库（[AnalysisJobRepository]），重启应用后历史仍在；
 * - 运行中的分段进度只放内存，避免频繁写库。
 */
class AnalysisJobManager(
    private val analyzer: KeywordAnalyzer,
    private val modelConfigStore: ModelConfigStore,
    private val repository: AnalysisJobRepository,
    private val foreground: AnalysisForeground = NoopAnalysisForeground,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runners = mutableMapOf<String, Job>()

    /** 正在跑的任务数：前台服务据此决定何时收通知、何时自停。 */
    private val _activeCount = MutableStateFlow(0)
    val activeCount: StateFlow<Int> = _activeCount.asStateFlow()

    /** 内存里的实时进度：jobId -> (已完成段, 总段数)。 */
    private val liveProgress = MutableStateFlow<Map<String, Pair<Int, Int>>>(emptyMap())

    val jobs: StateFlow<List<AnalysisJob>> = combine(
        repository.observe(),
        liveProgress,
    ) { stored, live ->
        stored.map { job ->
            val progress = live[job.id] ?: return@map job
            job.copy(
                status = AnalysisJobStatus.RUNNING,
                completedChunks = progress.first,
                totalChunks = progress.second,
            )
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // 上次进程被杀时留下的"分析中"任务，启动即标为中断
        scope.launch { repository.recoverInterrupted() }
    }

    fun submit(
        prompt: String,
        kinds: Set<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>>,
    ): String {
        val jobId = UUID.randomUUID().toString()
        val preview = prompt.trim().replace(Regex("\\s+"), " ").take(40)
        val job = AnalysisJob(
            id = jobId,
            prompt = prompt,
            promptPreview = preview,
            kinds = kinds,
            createdAt = System.currentTimeMillis(),
        )

        runners[jobId] = scope.launch {
            _activeCount.update { it + 1 }
            // 一有任务就挂前台身份，避免切后台后被系统限流/回收
            foreground.start()
            try {
                repository.upsert(job)
                repository.upsert(
                    job.copy(status = AnalysisJobStatus.RUNNING, startedAt = System.currentTimeMillis()),
                )

                val config = modelConfigStore.current()
                val groups = analyzer.analyze(
                    config = config,
                    prompt = prompt,
                    kinds = kinds.toList(),
                    customCategories = customCategories,
                    onProgress = { done, total ->
                        liveProgress.update { it + (jobId to (done to total)) }
                    },
                ).getOrThrow()

                repository.upsert(
                    job.copy(
                        status = AnalysisJobStatus.SUCCESS,
                        startedAt = job.createdAt,
                        finishedAt = System.currentTimeMillis(),
                        groups = groups,
                        completedChunks = liveProgress.value[jobId]?.second ?: 1,
                        totalChunks = liveProgress.value[jobId]?.second ?: 1,
                    ),
                )
            } catch (cancelled: CancellationException) {
                repository.upsert(
                    job.copy(
                        status = AnalysisJobStatus.CANCELLED,
                        finishedAt = System.currentTimeMillis(),
                    ),
                )
                throw cancelled
            } catch (error: Exception) {
                repository.upsert(
                    job.copy(
                        status = AnalysisJobStatus.FAILED,
                        finishedAt = System.currentTimeMillis(),
                        error = error.message ?: "分析失败",
                    ),
                )
            } finally {
                liveProgress.update { it - jobId }
                runners.remove(jobId)
                val remaining = _activeCount.updateAndGet { (it - 1).coerceAtLeast(0) }
                if (remaining == 0) foreground.stop()
            }
        }
        return jobId
    }

    fun cancel(jobId: String) {
        runners.remove(jobId)?.cancel()
    }

    fun remove(jobId: String) {
        runners.remove(jobId)?.cancel()
        liveProgress.update { it - jobId }
        scope.launch { repository.delete(jobId) }
    }

    fun clearFinished() {
        scope.launch { repository.clearFinished() }
    }

    /** 导入后从历史里移除，避免重复导入。 */
    fun markImported(jobId: String) {
        scope.launch { repository.delete(jobId) }
    }

    suspend fun findJob(jobId: String): AnalysisJob? = repository.find(jobId)
}
