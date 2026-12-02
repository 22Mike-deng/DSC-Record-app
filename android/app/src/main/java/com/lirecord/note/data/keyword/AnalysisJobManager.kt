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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * 后台分析任务队列。
 *
 * - 任务跑在自己的作用域里，退出页面/关闭弹窗都不会中断；
 * - 允许多条同时提交，各自独立推进；
 * - 结果留在内存里，供「任务栏」随时查看并导入，导入后不影响其他任务。
 *
 * 注意：进程被系统杀掉后任务会丢失（结果没有落库），这是有意的取舍：
 * 关键词本身会入库，任务只是过程。
 */
class AnalysisJobManager(
    private val analyzer: KeywordAnalyzer,
    private val modelConfigStore: ModelConfigStore,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runners = mutableMapOf<String, Job>()

    private val _jobs = MutableStateFlow<List<AnalysisJob>>(emptyList())
    val jobs: StateFlow<List<AnalysisJob>> = _jobs.asStateFlow()

    fun submit(
        prompt: String,
        kinds: Set<KeywordKind>,
        customCategories: Map<KeywordKind, List<KeywordCategory>>,
    ): String {
        val jobId = UUID.randomUUID().toString()
        val preview = prompt.trim().replace(Regex("\\s+"), " ").take(40)
        val job = AnalysisJob(
            id = jobId,
            promptPreview = preview,
            kinds = kinds,
            createdAt = System.currentTimeMillis(),
        )
        _jobs.update { it + job }

        runners[jobId] = scope.launch {
            update(jobId) {
                it.copy(status = AnalysisJobStatus.RUNNING, startedAt = System.currentTimeMillis())
            }
            val config = modelConfigStore.current()
            try {
                val groups = analyzer.analyze(
                    config = config,
                    prompt = prompt,
                    kinds = kinds.toList(),
                    customCategories = customCategories,
                    onProgress = { done, total ->
                        update(jobId) { it.copy(completedChunks = done, totalChunks = total) }
                    },
                ).getOrThrow()

                update(jobId) {
                    it.copy(
                        status = AnalysisJobStatus.SUCCESS,
                        groups = groups,
                        finishedAt = System.currentTimeMillis(),
                    )
                }
            } catch (cancelled: CancellationException) {
                update(jobId) {
                    it.copy(status = AnalysisJobStatus.CANCELLED, finishedAt = System.currentTimeMillis())
                }
                throw cancelled
            } catch (error: Exception) {
                update(jobId) {
                    it.copy(
                        status = AnalysisJobStatus.FAILED,
                        error = error.message ?: "分析失败",
                        finishedAt = System.currentTimeMillis(),
                    )
                }
            } finally {
                runners.remove(jobId)
            }
        }
        return jobId
    }

    fun cancel(jobId: String) {
        runners.remove(jobId)?.cancel()
        update(jobId) { job ->
            if (job.isRunning) {
                job.copy(status = AnalysisJobStatus.CANCELLED, finishedAt = System.currentTimeMillis())
            } else {
                job
            }
        }
    }

    fun remove(jobId: String) {
        runners.remove(jobId)?.cancel()
        _jobs.update { list -> list.filterNot { it.id == jobId } }
    }

    fun clearFinished() {
        _jobs.update { list -> list.filter { it.isRunning } }
    }

    /** 导入后标记为已导入（从任务栏移除，避免重复导入）。 */
    fun markImported(jobId: String) {
        _jobs.update { list -> list.filterNot { it.id == jobId } }
    }

    fun job(jobId: String): AnalysisJob? = _jobs.value.firstOrNull { it.id == jobId }

    private fun update(jobId: String, transform: (AnalysisJob) -> AnalysisJob) {
        _jobs.update { list ->
            list.map { if (it.id == jobId) transform(it) else it }
        }
    }
}
